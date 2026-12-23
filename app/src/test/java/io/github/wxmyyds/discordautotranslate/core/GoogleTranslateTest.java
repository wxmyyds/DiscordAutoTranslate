package io.github.wxmyyds.discordautotranslate.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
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
                fail("Expected CONFIG error for: " + invalid);
            } catch (TranslationException expected) {
                assertEquals(TranslationException.Kind.CONFIG, expected.kind());
            }
        }
    }

    @Test
    public void webFormBodyUsesAutoDetectAndUrlEncodesPayload() throws Exception {
        String form = GoogleTranslate.webFormBody("Hello & world\nLine 2", "简体中文");
        assertTrue(form.startsWith("client=gtx&sl=auto&tl=zh-CN&dt=t&q="));
        assertTrue(form.contains("Hello+%26+world%0ALine+2"));

        String withKeep = GoogleTranslate.webFormBody("Check <keep1/> and <keep12/>", "简体中文");
        assertTrue(withKeep.contains("%3Ck1%2F%3E"));
        assertTrue(withKeep.contains("%3Ck12%2F%3E"));
        assertFalse(withKeep.contains("keep1"));
        assertEquals("检查 <keep1/> 和 <keep12/>",
                GoogleTranslate.extractWebText("[[[\"检查 <k1/> 和 <k12/>\",\"Check <k1/> and <k12/>\"]]]"));
    }

    @Test
    public void webResponseConcatenatesMultipleSentenceSegments() throws Exception {
        String body = "[[[\"你好，\",\"Hello, \",null,null,10],"
                + "[\"世界！\",\"world!\",null,null,10],"
                + "[null,null,\"Nǐ hǎo, shìjiè!\"]],null,\"en\"]";
        assertEquals("你好，世界！", GoogleTranslate.extractWebText(body));
    }

    @Test
    public void webResponseRejectsInvalidShapes() {
        for (String bad : new String[]{"{}", "[]", "[{}]", "[[\"not-array\"]]", "[[[123,\"src\"]]]"}) {
            try {
                GoogleTranslate.extractWebText(bad);
                fail("Expected parse failure for: " + bad);
            } catch (TranslationException expected) {
                assertEquals(TranslationException.Kind.PARSE, expected.kind());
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
                fail("Expected CONFIG error for empty key");
            } catch (TranslationException expected) {
                assertEquals(TranslationException.Kind.CONFIG, expected.kind());
            }
        }
        for (String bad : new String[]{"[]", "{}", "{\"data\":{}}",
                "{\"data\":{\"translations\":[]}}", "{\"data\":{\"translations\":[{}]}}"}) {
            try {
                GoogleTranslate.extractApiText(bad);
                fail("Expected parse failure for: " + bad);
            } catch (TranslationException expected) {
                assertEquals(TranslationException.Kind.PARSE, expected.kind());
            }
        }
    }
}
