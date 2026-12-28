package io.github.wxmyyds.discordautotranslate.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.fail;

import org.json.JSONObject;
import org.junit.Test;

/** Google 网页翻译与 Google Cloud Translation v2 的请求构造与响应解析测试。 */
public class GoogleTranslateTest {

    @Test
    public void targetLanguageCodesMapAllBuiltInLanguagesAndRejectUnknown() throws Exception {
        assertEquals("zh-CN", GoogleTranslate.targetLanguageCode("简体中文"));
        assertEquals("zh-TW", GoogleTranslate.targetLanguageCode("繁體中文"));
        assertEquals("en", GoogleTranslate.targetLanguageCode("English"));
        assertEquals("ja", GoogleTranslate.targetLanguageCode("日本語"));
        assertEquals("ko", GoogleTranslate.targetLanguageCode("한국어"));
        assertEquals("iw", GoogleTranslate.targetLanguageCode("עברית"));
        assertEquals("fr", GoogleTranslate.targetLanguageCode("fr"));
        assertEquals("zh-CN", GoogleTranslate.targetLanguageCode("zh-CN"));

        for (String invalid : new String[]{null, "", "   ", "Klingon Language"}) {
            try {
                GoogleTranslate.targetLanguageCode(invalid);
                fail("Expected config error for: " + invalid);
            } catch (TranslationException expected) {
            }
        }
    }

    @Test
    public void webRequestUsesAutoDetectAndUrlEncodesPayload() throws Exception {
        String form = new GoogleTranslate.WebRequest("Hello & world\nLine 2", "简体中文").form;
        assertTrue(form.startsWith("client=dict-chrome-ex&sl=auto&tl=zh-CN&dt=t&dt=rm&q="));
        assertTrue(form.contains("Hello+%26+world%0ALine+2"));

        String marked = new GoogleTranslate.WebRequest("Check <x1>this</x1> and <keep12/>", "简体中文").form;
        assertTrue(marked.endsWith("&q=Check+%3Cspan+id%3D%221%22%3E+this+%3C%2Fspan%3E+and+"
                + "%3Cspan+k%3D%2212%22%3E%3C%2Fspan%3E"));
    }

    @Test
    public void webFormProtectsRawUrlAnchorsWithWireSpans() throws Exception {
        String form = new GoogleTranslate.WebRequest("Read https://example.com/private-token now", "en").form;
        assertTrue(form.contains("%3Cspan+k%3D%221000000%22%3E%3C%2Fspan%3E"));
        assertFalse(form.contains("example.com%2Fprivate-token"));
    }

    @Test
    public void webDecoderRestoresProtectedUrlAnchorsFromSourceOrder() throws Exception {
        String body = "[[[\"译文 <span k=\\\"1000000\\\"></span> 尾部\",\"wire\"]]]";
        assertEquals("译文 https://example.com/private-token 尾部",
                GoogleTranslate.extractWebText(body,
                        new GoogleWebMarkers("Read https://example.com/private-token now")));
    }

    @Test
    public void onlyOutsideStyleTokensBecomeAnchorsAtTheirExactSourceOffsets() throws Exception {
        String source = "<x1>Open settings.json now</x1> settings.json<keep1/>"
                + "<x2>settings.json file</x2> https://example.org/a<x3>Next</x3>";
        GoogleWebMarkers markers = new GoogleWebMarkers(source);
        assertEquals("<span id=\"1\"> Open settings.json now </span> <span k=\"1000000\"></span>"
                + "<span k=\"1\"></span><span id=\"2\"> settings.json file </span> "
                + "<span k=\"1000001\"></span><span id=\"3\"> Next </span>", markers.wire);
        assertEquals(source, markers.decode(markers.wire));
    }

    @Test
    public void aSubstringInAnEarlierNonUrlTokenCannotStealTheAnchor() throws Exception {
        GoogleWebMarkers markers = new GoogleWebMarkers("Read (https://example.org) then https://example.org");
        assertEquals("Read (https://example.org) then <span k=\"1000000\"></span>", markers.wire);
    }

    @Test
    public void missingStyleCloseBeforeUrlCannotConsumeTheAnchorClose() throws Exception {
        GoogleWebMarkers markers = new GoogleWebMarkers("<x1>repeated 1.5</x1> https://example.org");
        String damaged = "<span id=\"1\"> repeated 1.5 - repeated 1.5\n <span k=\"1000000\"></span>";
        TranslationMarkers.Invalid error = assertThrows(TranslationMarkers.Invalid.class,
                () -> markers.decode(damaged));
        assertEquals(TranslationMarkers.Fault.ANCHOR_ORDER, error.fault);
    }

    @Test
    public void webDecodesAfterJoiningPiecesAndRemovesAtMostOneInnerPaddingSpace() throws Exception {
        String body = "[[[\"检查 <span id=\\\"2\\\">  甲 </\"],[\"span>和<span id=\\\"1\\\">乙</span>\"],"
                + "[\" <span k=\\\"1\\\"></span>。\"]]]";
        assertEquals("检查 <x2> 甲</x2>和<x1>乙</x1> <keep1/>。", GoogleTranslate.extractWebText(body,
                new GoogleWebMarkers("Check <x1>first</x1> and <x2>second</x2> <keep1/>")));
        String special = "A < B & C, 0 < x < 10 and 0<i<n <x1>$1 \\ & \"text\"\nnext</x1> <keep2/>";
        GoogleWebMarkers markers = new GoogleWebMarkers(special);
        assertEquals(special, markers.decode(markers.wire));
    }

    @Test
    public void webRejectsCollisionsAndBrokenTagsWithoutRepair() throws Exception {
        GoogleWebMarkers markers = new GoogleWebMarkers("hello");
        for (String bad : new String[]{"<span id=\"1\">literal</span>", "<span k=\"1\"></span>",
                "<x1>bad</x2>", "<x1>outer<x2>inner</x2></x1>", "<keep01/>", "<keep1000000/>"}) {
            assertThrows(bad, TranslationException.class, () -> new GoogleTranslate.WebRequest(bad, "en"));
        }
        for (String bad : new String[]{"<span id=\"1\">  </span>", "<span id=\"1\">missing", "</span>",
                "<span id=\"1\">outer<span id=\"2\">inner</span></span>", "<span id=\"1\">a</span><span id=\"1\">b</span>",
                "<span id=\"1\">a<span k=\"1\"></span></span>", "<span id=\"01\">a</span>", "<SPAN id=\"1\">a</span>",
                "<span k=\"1\">changed</span>", "<span k=\"1\"/>", "<span k=\"1000000\"></span>",
                "<i i=\"1\">old</i>", "<x1>raw</x1>", "<keep1/>"}) {
            assertThrows(bad, TranslationException.class, () -> markers.decode(bad));
        }
    }

    @Test
    public void cloudApiDoesNotUseWebMarkupOrDecodeLiteralAliases() throws Exception {
        String text = "<x1>hello</x1> <keep1/> <k2/>";
        assertEquals(text, new JSONObject(GoogleTranslate.apiJsonBody(text, "en")).getString("q"));
        assertEquals(text, GoogleTranslate.extractApiText("{\"data\":{\"translations\":[{\"translatedText\":"
                + JSONObject.quote(text) + "}]}}"));
    }

    @Test
    public void webResponseConcatenatesMultipleSentenceSegments() throws Exception {
        String body = "[[[\"你好，\",\"Hello, \",null,null,10],"
                + "[\"世界！\",\"world!\",null,null,10],"
                + "[null,null,\"Nǐ hǎo, shìjiè!\"]],null,\"en\"]";
        assertEquals("你好，世界！", GoogleTranslate.extractWebText(body, new GoogleWebMarkers("Hello, world!")));
    }

    @Test
    public void webResponseRejectsInvalidShapes() {
        for (String bad : new String[]{"{}", "[]", "[{}]", "[[\"not-array\"]]", "[[[123,\"src\"]]]"}) {
            try {
                GoogleTranslate.extractWebText(bad, new GoogleWebMarkers("hello"));
                fail("Expected parse failure for: " + bad);
            } catch (TranslationException expected) {
            }
        }
    }

    @Test
    public void apiRequestAndResponseHandleCloudTranslationV2() throws Exception {
        JSONObject req = new JSONObject(GoogleTranslate.apiJsonBody("Hello world", "日本語"));
        assertEquals("Hello world", req.getString("q"));
        assertEquals("ja", req.getString("target"));
        assertEquals("text", req.getString("format"));
        assertFalse(req.has("source"));

        assertEquals(Config.GOOGLE_API_ENDPOINT + "?key=abc%2B123",
                GoogleTranslate.apiEndpoint(" abc+123 "));

        String resp = "{\"data\":{\"translations\":[{\"translatedText\":\"こんにちは世界\"}]}}";
        assertEquals("こんにちは世界", GoogleTranslate.extractApiText(resp));
    }

    @Test
    public void apiEndpointRequiresKeyAndResponseRejectsInvalidShapes() {
        for (String empty : new String[]{null, "", "   "}) {
            try {
                GoogleTranslate.apiEndpoint(empty);
                fail("Expected config error for empty key");
            } catch (TranslationException expected) {
            }
        }
        for (String bad : new String[]{"[]", "{}", "{\"data\":{}}",
                "{\"data\":{\"translations\":[]}}", "{\"data\":{\"translations\":[{}]}}"}) {
            try {
                GoogleTranslate.extractApiText(bad);
                fail("Expected parse failure for: " + bad);
            } catch (TranslationException expected) {
            }
        }
    }
}
