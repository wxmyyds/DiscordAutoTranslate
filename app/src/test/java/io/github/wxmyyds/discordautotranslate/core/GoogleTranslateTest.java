package io.github.wxmyyds.discordautotranslate.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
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
        String query = new GoogleTranslate.WebRequest("Hello & world\nLine 2", "简体中文").query;
        assertTrue(query.startsWith("client=dict-chrome-ex&sl=auto&tl=zh-CN&q="));
        assertTrue(query.contains("Hello+%26+world%0ALine+2"));

        String markedQuery = new GoogleTranslate.WebRequest("Check <x1>this</x1> and <keep12/>", "简体中文").query;
        assertTrue(markedQuery.endsWith("&q=Check+%3Cspan1%3E+this+%3C%2Fspan1%3E+and+"
                + "%3Cspan+k%3D%2212%22%3E%3C%2Fspan%3E"));
    }

    @Test
    public void webQueryProtectsRawUrlAnchorsWithWireSpans() throws Exception {
        String query = new GoogleTranslate.WebRequest("Read https://example.com/private-token now", "en").query;
        assertTrue(query.contains("%3Cspan+k%3D%221000000%22%3E%3C%2Fspan%3E"));
        assertFalse(query.contains("example.com%2Fprivate-token"));
    }

    @Test
    public void webDecoderRestoresProtectedUrlAnchorsFromSourceOrder() throws Exception {
        String body = "[[\"译文 <span k=\\\"1000000\\\"></span> 尾部\",\"en\"]]";
        assertEquals("译文 https://example.com/private-token 尾部",
                GoogleTranslate.extractWebText(body,
                        new GoogleWebMarkers("Read https://example.com/private-token now")));
    }

    @Test
    public void onlyOutsideStyleTokensBecomeAnchorsAtTheirExactSourceOffsets() throws Exception {
        String source = "<x1>Open settings.json now</x1> settings.json<keep1/>"
                + "<x2>settings.json file</x2> https://example.org/a<x3>Next</x3>";
        GoogleWebMarkers markers = new GoogleWebMarkers(source);
        assertEquals("<span1> Open settings.json now </span1> <span k=\"1000000\"></span>"
                + "<span k=\"1\"></span><span2> settings.json file </span2> "
                + "<span k=\"1000001\"></span><span3> Next </span3>", markers.wire);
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
        String damaged = "<span1> repeated 1.5 - repeated 1.5\n <span k=\"1000000\"></span>";
        TranslationMarkers.Invalid error = assertThrows(TranslationMarkers.Invalid.class,
                () -> markers.decode(damaged));
        assertEquals(TranslationMarkers.Fault.ANCHOR_ORDER, error.fault);
    }

    @Test
    public void webDecodesStylesAndRemovesAtMostOneInnerPaddingSpace() throws Exception {
        String wire = "检查 <span2>  甲 </span2>和<span1>乙</span1> <span k=\"1\"></span>。";
        String body = "[[" + JSONObject.quote(wire) + ",\"en\"]]";
        assertEquals("检查 <x2> 甲</x2>和<x1>乙</x1> <keep1/>。", GoogleTranslate.extractWebText(body,
                new GoogleWebMarkers("Check <x1>first</x1> and <x2>second</x2> <keep1/>")));
        String special = "A < B & C, 0 < x < 10 and 0<i<n <x1>$1 \\ & \"text\"\nnext</x1> <keep2/>";
        GoogleWebMarkers markers = new GoogleWebMarkers(special);
        assertEquals(special, markers.decode(markers.wire));
    }

    @Test
    public void webRoundTripsDenseStylesAndNeverInfersTheOnlyMissingNumber() throws Exception {
        // Six lines, 24 styles and nine protected leaves. Link labels are styles, not URL anchors.
        String source = """
                <x1>a</x1>, <x2>b</x2>, <x3>c</x3>, <x4>d</x4>, <x5>e</x5>, <x6>f</x6>, <keep1/>, a <x7>label</x7>, and <keep2/>.
                <x8>a</x8>, <x9>b</x9>, <x10>c</x10>, <x11>d</x11>, and <keep3/>.
                <x12>a</x12>, <x13>b</x13>, <x14>c</x14>, <x15>d</x15>, and <keep4/>.
                • <x16>a</x16>, <x17>b</x17>, <x18>c</x18>, <x19>d</x19>, <keep5/>, and <x20>label</x20>.
                • See <keep6/> and <keep7/>.
                <x21>a</x21>, <x22>b</x22>, <x23>c</x23>, <x24>d</x24>, <keep8/>, and <keep9/>.
                """;
        GoogleWebMarkers markers = new GoogleWebMarkers(source);
        assertTrue(markers.wire.contains("<span k=\"1\"></span>, a <span7> label </span7>, and <span k=\"2\"></span>"));
        assertTrue(markers.wire.contains("<span24> d </span24>"));
        String reply = markers.wire.replace("label", "标签");
        String translated = markers.decode(reply);
        assertEquals(source.replace("label", "标签"), translated);
        assertNull(Segments.plainTextViolation(translated, source));
        for (String bad : new String[]{"<span> id=\"7\">标签</span>", "<span>标签</span>",
                "<span>标签</span7>", "<span7>标签</span>", "<span7>标签</span17>", "<span id=\"7\">标签</span>"}) {
            String damaged = reply.replace("<span7> 标签 </span7>", bad);
            assertThrows(TranslationMarkers.Invalid.class, () -> markers.decode(damaged));
        }
    }

    @Test
    public void webRejectsCollisionsAndBrokenTagsWithoutRepair() throws Exception {
        GoogleWebMarkers markers = new GoogleWebMarkers("hello");
        for (String bad : new String[]{"<span1>literal</span1>", "</span1>", "<span>literal</span>",
                "<span id=\"1\">literal</span>", "<span k=\"1\"></span>",
                "<x1>bad</x2>", "<x1>outer<x2>inner</x2></x1>", "<keep01/>", "<keep1000000/>"}) {
            assertThrows(bad, TranslationException.class, () -> new GoogleTranslate.WebRequest(bad, "en"));
        }
        for (String bad : new String[]{"<span1>  </span1>", "<span1>missing", "</span1>", "</span>",
                "<span1>outer<span2>inner</span2></span1>", "<span1>a</span1><span1>b</span1>",
                "<span1>a<span k=\"1\"></span></span1>", "<span01>a</span01>", "<SPAN1>a</span1>",
                "<span0>a</span0>", "<span1>a</span10>", "<span id=\"1\">a</span>",
                "<span k=\"1\">changed</span>", "<span k=\"1\"/>", "<span k=\"1000000\"></span>",
                "<i i=\"1\">old</i>", "<x1>raw</x1>", "<keep1/>"}) {
            assertThrows(bad, TranslationException.class, () -> markers.decode(bad));
        }
    }

    @Test
    public void webResponseAcceptsTranslateAtShape() throws Exception {
        assertEquals("你好", GoogleTranslate.extractWebText("[[\"你好\",\"en\"]]",
                new GoogleWebMarkers("hello")));
    }

    @Test
    public void cloudApiDoesNotUseWebMarkupOrDecodeLiteralAliases() throws Exception {
        String text = "<x1>hello</x1> <keep1/> <k2/>";
        assertEquals(text, new JSONObject(GoogleTranslate.apiJsonBody(text, "en")).getString("q"));
        assertEquals(text, GoogleTranslate.extractApiText("{\"data\":{\"translations\":[{\"translatedText\":"
                + JSONObject.quote(text) + "}]}}"));
    }

    @Test
    public void webResponsePreservesLineBreaksAndExcludesDetectedLanguage() throws Exception {
        String body = "[[\"你好，世界！\\n\\n再见。\",\"en\"]]";
        assertEquals("你好，世界！\n\n再见。", GoogleTranslate.extractWebText(body,
                new GoogleWebMarkers("Hello, world!\n\nGoodbye.")));
    }

    @Test
    public void webResponseRejectsInvalidShapes() throws Exception {
        GoogleWebMarkers markers = new GoogleWebMarkers("hello");
        for (String bad : new String[]{"{}", "[]", "[{}]", "[[]]", "[[\"not-array\"]]",
                "[[123,\"en\"]]", "[[null,\"en\"]]", "[[\"\",\"en\"]]", "[[\" \",\"en\"]]",
                "[[\"译文\",null]]", "[[\"译文\",42]]", "[[\"译文\",\" \"]]", "[[\"译文\",\"en\",0]]",
                "[[\"译文\",\"en\"],[\"另一条\",\"en\"]]", "[[[\"译文\",\"hello\"]],null,\"en\"]"}) {
            assertThrows(bad, TranslationException.class, () -> GoogleTranslate.extractWebText(bad, markers));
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
