package io.github.wxmyyds.discordautotranslate.core;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Locale;

/**
 * 传统翻译协议（Google 网页端免 Key 接口 / Google Cloud Translation v2 API）。
 *
 * <p>端点均固定内置，不接受用户自定义 URL；支持自动语言检测（{@code sl=auto} 或省略
 * {@code source}）与多语言目标代码映射。保留节点定位标记与格式标签不走 LLM 提示词，
 * 译文在返回后仍通过 {@link Segments#plainTextViolation} 统一校验。</p>
 */
public final class GoogleTranslate {

    /** 浏览器 User-Agent：Google 网页端接口会对 Android 默认 Dalvik UA 返回 302 sorry 验证页。 */
    public static final String WEB_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36";

    /** 当前可用的免 Key 网页端客户端标识；{@code gtx} 已持续触发 429 风控。 */
    public static final String WEB_CLIENT = "dict-chrome-ex";
    public static final String WEB_ACCEPT = "application/json, text/plain, */*";
    public static final String WEB_ACCEPT_LANGUAGE = "zh-CN,zh;q=0.9,en;q=0.8";

    private GoogleTranslate() {}

    /** 将设置页保存的目标语言值映射为 Google 翻译语言代码；不识别的语言直接拒绝。 */
    public static String targetLanguageCode(@Nullable String targetLang) throws TranslationException {
        if (targetLang == null || targetLang.trim().isEmpty()) {
            throw new TranslationException("目标语言未配置");
        }
        String value = targetLang.trim();
        switch (value) {
            case "简体中文": return "zh-CN";
            case "繁體中文": return "zh-TW";
            case "English": return "en";
            case "日本語": return "ja";
            case "한국어": return "ko";
            case "Русский": return "ru";
            case "Українська": return "uk";
            case "Español": return "es";
            case "Français": return "fr";
            case "Deutsch": return "de";
            case "Português": return "pt";
            case "Italiano": return "it";
            case "العربية": return "ar";
            case "فارسی": return "fa";
            case "हिन्दी": return "hi";
            case "বাংলা": return "bn";
            case "ไทย": return "th";
            case "עברית": return "iw";
            case "Ελληνικά": return "el";
            case "Tiếng Việt": return "vi";
            case "Türkçe": return "tr";
            case "Bahasa Indonesia": return "id";
            default:
                String lower = value.toLowerCase(Locale.ROOT);
                if (lower.matches("[a-z]{2,3}(-[a-z0-9]{2,4})?")) {
                    return value;
                }
                throw new TranslationException("Google 翻译不支持目标语言：" + value);
        }
    }

    /** 一次网页请求只捕获一次 URL 位置，查询串和对应的响应解码器共享这份映射。 */
    public static final class WebRequest {
        public final String query;
        public final Http.ResponseDecoder decoder;

        public WebRequest(String text, String targetLang) throws TranslationException {
            if (text == null || text.trim().isEmpty()) {
                throw new TranslationException("原文为空，无需翻译");
            }
            String tl = targetLanguageCode(targetLang);
            GoogleWebMarkers markers = new GoogleWebMarkers(text);
            query = "client=" + WEB_CLIENT + "&sl=auto&tl=" + encode(tl)
                    + "&q=" + encode(markers.wire);
            decoder = new BufferDecoder(body -> extractWebText(body, markers));
        }
    }

    /** 构造 Google Cloud Translation v2 JSON 请求体（省略 source 即自动检测）。 */
    public static String apiJsonBody(String text, String targetLang) throws TranslationException {
        if (text == null || text.trim().isEmpty()) {
            throw new TranslationException("原文为空，无需翻译");
        }
        String tl = targetLanguageCode(targetLang);
        try {
            JSONObject body = new JSONObject();
            body.put("q", text);
            body.put("target", tl);
            body.put("format", "text");
            return body.toString();
        } catch (JSONException e) {
            throw new TranslationException("构造 Google API 请求体失败：" + e.getMessage(), e);
        }
    }

    /** Google Cloud Translation v2 端点（带 key 查询参数）。 */
    public static String apiEndpoint(String apiKey) throws TranslationException {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new TranslationException("Google 翻译 API 密钥未配置");
        }
        return Config.GOOGLE_API_ENDPOINT + "?key=" + encode(apiKey.trim());
    }

    /** 创建 Google Cloud Translation v2 响应解码器。 */
    public static Http.ResponseDecoder createApiDecoder() {
        return new BufferDecoder(GoogleTranslate::extractApiText);
    }

    /** 每次只提交一个自动检测源语言的查询，响应必须是唯一的 [译文, 来源语言] 对。 */
    static String extractWebText(String json, GoogleWebMarkers markers)
            throws TranslationException {
        Object parsed;
        try {
            parsed = JsonPath.parse(json);
        } catch (TranslationException invalid) {
            ProjectLog.info("google.web.rejected stage=json");
            throw invalid;
        }
        if (!(parsed instanceof JSONArray root) || root.length() != 1
                || !(root.opt(0) instanceof JSONArray pair) || pair.length() != 2
                || !(pair.opt(1) instanceof String language) || BlankLines.isBlank(language)) {
            ProjectLog.info("google.web.rejected stage=pair");
            throw parseError("Google 网页翻译响应应只包含一组译文和来源语言");
        }
        Object value = pair.opt(0);
        if (value != JSONObject.NULL && !(value instanceof String)) {
            ProjectLog.info("google.web.rejected stage=textType");
            throw parseError("Google 网页翻译返回的译文不是字符串");
        }
        String translated = value == JSONObject.NULL ? null : (String) value;
        if (BlankLines.isBlank(translated)) {
            ProjectLog.info("google.web.rejected stage=blank");
            throw parseError("Google 网页翻译返回空译文");
        }
        try {
            return markers.decode(translated);
        } catch (TranslationException invalid) {
            String fault = invalid instanceof TranslationMarkers.Invalid marker
                    ? marker.fault.name() : "PROTECTED_MARKER";
            ProjectLog.info("google.web.rejected stage=markup fault=" + fault);
            throw invalid;
        }
    }

    /** 解析 Google Cloud Translation v2 响应：{@code {"data":{"translations":[{"translatedText":"..."}]}}}。 */
    public static String extractApiText(String json) throws TranslationException {
        Object parsed = JsonPath.parse(json);
        if (!(parsed instanceof JSONObject)) {
            throw parseError("Google 翻译 API 响应不是 JSON 对象");
        }
        JSONObject root = (JSONObject) parsed;
        Object rawData = root.opt("data");
        if (!(rawData instanceof JSONObject)) {
            throw parseError("Google 翻译 API 响应缺少 data 对象");
        }
        Object rawList = ((JSONObject) rawData).opt("translations");
        if (!(rawList instanceof JSONArray)) {
            throw parseError("Google 翻译 API 响应缺少 translations 数组");
        }
        JSONArray list = (JSONArray) rawList;
        if (list.length() == 0) {
            throw parseError("Google 翻译 API 返回空译文列表");
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < list.length(); i++) {
            Object item = list.opt(i);
            if (!(item instanceof JSONObject)) {
                throw parseError("Google 翻译 API 译文项不是对象");
            }
            Object text = ((JSONObject) item).opt("translatedText");
            if (!(text instanceof String)) {
                throw parseError("Google 翻译 API 缺少 translatedText");
            }
            if (i > 0) out.append('\n');
            out.append((String) text);
        }
        return out.toString();
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    private static TranslationException parseError(String message) {
        return new TranslationException(message);
    }

    @FunctionalInterface
    private interface Extractor {
        String extract(String body) throws TranslationException;
    }

    private static final class BufferDecoder implements Http.ResponseDecoder {
        private final Extractor extractor;
        private final StringBuilder body = new StringBuilder();

        BufferDecoder(Extractor extractor) {
            this.extractor = extractor;
        }

        @Override public String acceptType() { return "application/json"; }
        @Override public boolean isComplete() { return false; }

        @Override
        public void accept(char value) throws TranslationException {
            if (body.length() >= SseReader.MAX_RESPONSE_CHARS) {
                throw parseError("Google 翻译响应超出大小限制");
            }
            body.append(value);
        }

        @Override
        public String finish() throws TranslationException {
            return extractor.extract(body.toString());
        }
    }
}
