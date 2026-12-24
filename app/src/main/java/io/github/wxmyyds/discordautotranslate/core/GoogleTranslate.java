package io.github.wxmyyds.discordautotranslate.core;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    public static final long WEB_COOLDOWN_INITIAL_MS = 5L * 60L * 1000L;
    public static final long WEB_COOLDOWN_MAX_MS = 60L * 60L * 1000L;

    /** 进程内保存的风控冷却（5 分钟起指数增长，成功请求后复位）。 */
    private static final Object WEB_COOLDOWN_LOCK = new Object();
    private static long webCooldownUntilMs;
    private static long webCooldownMs = WEB_COOLDOWN_INITIAL_MS;

    private GoogleTranslate() {}

    /** 响应 Content-Type 的媒体类型是否与 {@code expected} 前缀一致（忽略 charset 参数）。 */
    public static boolean contentTypeMatches(@Nullable String contentType, String expected) {
        if (contentType == null) {
            return false;
        }
        int semicolon = contentType.indexOf(';');
        String mediaType = (semicolon < 0 ? contentType : contentType.substring(0, semicolon))
                .trim().toLowerCase(Locale.ROOT);
        return !mediaType.isEmpty() && mediaType.startsWith(expected.toLowerCase(Locale.ROOT));
    }

    /** 进入风控冷却；不重试且不请求 {@code /sorry/} 验证页。返回本次冷却时长（毫秒）。 */
    public static long enterWebCooldown() {
        return enterWebCooldownAt(System.currentTimeMillis());
    }

    static long enterWebCooldownAt(long nowMs) {
        synchronized (WEB_COOLDOWN_LOCK) {
            webCooldownUntilMs = nowMs + webCooldownMs;
            long wait = webCooldownMs;
            webCooldownMs = Math.min(webCooldownMs * 2L, WEB_COOLDOWN_MAX_MS);
            return wait;
        }
    }

    public static boolean webCooldownActive() {
        return webCooldownRemainingMs() > 0L;
    }

    public static long webCooldownRemainingMs() {
        return webCooldownRemainingAt(System.currentTimeMillis());
    }

    static long webCooldownRemainingAt(long nowMs) {
        synchronized (WEB_COOLDOWN_LOCK) {
            return Math.max(0L, webCooldownUntilMs - nowMs);
        }
    }

    /** 清除冷却并复位退避；成功响应、配置恢复与测试清理共用。 */
    public static void resetWebCooldown() {
        synchronized (WEB_COOLDOWN_LOCK) {
            webCooldownUntilMs = 0L;
            webCooldownMs = WEB_COOLDOWN_INITIAL_MS;
        }
    }

    /** 3xx 重定向到 Google 风控或验证页时返回 true。 */
    public static boolean isRiskRedirect(int status, @Nullable String location) {
        if (status < 300 || status >= 400 || location == null) {
            return false;
        }
        String lower = location.toLowerCase(Locale.ROOT);
        return lower.contains("/sorry/") || lower.contains("google.com/sorry")
                || lower.contains("/captcha");
    }

    /** 响应正文是否为 Google 风控/验证页（含 HTTP 200 伪装 HTML）。 */
    public static boolean isRiskBody(@Nullable String body) {
        if (body == null) {
            return false;
        }
        String trimmed = body.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!lower.contains("<html") && !lower.contains("<!doctype html")
                && !lower.contains("<title")) {
            return false;
        }
        return lower.contains("/sorry/")
                || lower.contains("unusual traffic")
                || lower.contains("异常流量")
                || lower.contains("<title>sorry")
                || lower.contains("sorry...")
                || lower.contains("captcha");
    }

    /**
     * 仅作用于 Google 传统翻译请求/响应层的内部标记编解码：
     * Google 会把英文单词 {@code keep} 翻译成「保持」（如 {@code <keep8/>} → {@code <保持8/>}），
     * 因此在发给 Google 前编码为无英文语义的 {@code <kN/>}，响应解码时还原为 {@code <keepN/>}。
     */
    private static final Pattern KEEP_MARKER = Pattern.compile("<keep([1-9][0-9]*)/>");
    private static final Pattern GOOGLE_KEEP_MARKER = Pattern.compile("<k([1-9][0-9]*)/>");

    static String encodeMarkers(String text) {
        return KEEP_MARKER.matcher(text).replaceAll("<k$1/>");
    }

    static String decodeMarkers(String text) {
        Matcher matcher = GOOGLE_KEEP_MARKER.matcher(text);
        if (!matcher.find()) return text;
        return matcher.replaceAll("<keep$1/>");
    }

    /** 将设置页保存的目标语言值映射为 Google 翻译语言代码；不识别的语言直接拒绝。 */
    public static String targetLanguageCode(@Nullable String targetLang) throws TranslationException {
        if (targetLang == null || targetLang.trim().isEmpty()) {
            throw new TranslationException(TranslationException.Kind.CONFIG, "目标语言未配置");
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
                throw new TranslationException(TranslationException.Kind.CONFIG,
                        "Google 翻译不支持目标语言：" + value);
        }
    }

    /** 构造 Google 网页端 {@code translate_a/single} 表单请求体（自动检测源语言）。 */
    public static String webFormBody(String text, String targetLang) throws TranslationException {
        if (text == null || text.trim().isEmpty()) {
            throw new TranslationException(TranslationException.Kind.EMPTY, "原文为空，无需翻译");
        }
        String tl = targetLanguageCode(targetLang);
        return "client=" + WEB_CLIENT + "&sl=auto&tl=" + encode(tl)
                + "&dt=t&dt=rm&q=" + encode(encodeMarkers(text));
    }

    /** 构造 Google Cloud Translation v2 JSON 请求体（省略 source 即自动检测）。 */
    public static String apiJsonBody(String text, String targetLang) throws TranslationException {
        if (text == null || text.trim().isEmpty()) {
            throw new TranslationException(TranslationException.Kind.EMPTY, "原文为空，无需翻译");
        }
        String tl = targetLanguageCode(targetLang);
        try {
            JSONObject body = new JSONObject();
            body.put("q", encodeMarkers(text));
            body.put("target", tl);
            body.put("format", "text");
            return body.toString();
        } catch (JSONException e) {
            throw new TranslationException(TranslationException.Kind.CONFIG,
                    "构造 Google API 请求体失败：" + e.getMessage(), e);
        }
    }

    /** Google Cloud Translation v2 端点（带 key 查询参数）。 */
    public static String apiEndpoint(String apiKey) throws TranslationException {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new TranslationException(TranslationException.Kind.CONFIG,
                    "Google 翻译 API 密钥未配置");
        }
        return Config.GOOGLE_API_ENDPOINT + "?key=" + encode(apiKey.trim());
    }

    /** 创建 Google 网页端响应解码器（拼接外层数组第 0 项中的每段译文）。 */
    public static Http.ResponseDecoder createWebDecoder() {
        return new BufferDecoder(GoogleTranslate::extractWebText, true);
    }

    /** 创建 Google Cloud Translation v2 响应解码器。 */
    public static Http.ResponseDecoder createApiDecoder() {
        return new BufferDecoder(GoogleTranslate::extractApiText, false);
    }

    /** 解析 {@code translate_a/single} 返回的嵌套数组：{@code [[["译文","原文",...], ...], ...]}。 */
    public static String extractWebText(String json) throws TranslationException {
        Object parsed = JsonPath.parse(json);
        if (!(parsed instanceof JSONArray)) {
            throw parseError("Google 网页翻译响应不是 JSON 数组");
        }
        JSONArray root = (JSONArray) parsed;
        Object first = root.opt(0);
        if (!(first instanceof JSONArray)) {
            throw parseError("Google 网页翻译响应缺少译文数组");
        }
        JSONArray sentences = (JSONArray) first;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < sentences.length(); i++) {
            Object item = sentences.opt(i);
            if (!(item instanceof JSONArray)) {
                throw parseError("Google 网页翻译片段结构无效");
            }
            JSONArray pair = (JSONArray) item;
            Object piece = pair.opt(0);
            if (piece == null || piece == JSONObject.NULL) {
                continue;
            }
            if (!(piece instanceof String)) {
                throw parseError("Google 网页翻译片段文本不是字符串");
            }
            out.append((String) piece);
        }
        return decodeMarkers(out.toString());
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
        return decodeMarkers(out.toString());
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    private static TranslationException parseError(String message) {
        return new TranslationException(TranslationException.Kind.PARSE,
                TranslationException.Reason.RESPONSE_INVALID, message);
    }

    @FunctionalInterface
    private interface Extractor {
        String extract(String body) throws TranslationException;
    }

    private static final class BufferDecoder implements Http.ResponseDecoder {
        private final Extractor extractor;
        private final boolean web;
        private final StringBuilder body = new StringBuilder();
        private boolean risk;
        @Nullable private String contentType;

        BufferDecoder(Extractor extractor, boolean web) {
            this.extractor = extractor;
            this.web = web;
        }

        @Override public String acceptType() { return "application/json"; }
        @Override public void responseContentType(@Nullable String contentType) {
            this.contentType = contentType;
        }
        @Override public boolean isComplete() { return risk; }

        @Override
        public void accept(char value) throws TranslationException {
            if (body.length() >= SseReader.MAX_RESPONSE_CHARS) {
                throw parseError("Google 翻译响应超出大小限制");
            }
            body.append(value);
            if (web && !risk && (body.length() & 0xff) == 0
                    && isRiskBody(body.toString())) {
                risk = true;
            }
        }

        @Override
        public String finish() throws TranslationException {
            String text = body.toString();
            if (web && (risk || isRiskBody(text))) {
                enterWebCooldown();
                throw new TranslationException(TranslationException.Kind.RATE_LIMIT,
                        TranslationException.Reason.RATE_LIMITED,
                        "Google 网页翻译响应为风控验证页", 0, null);
            }
            if (web && contentType != null
                    && !contentTypeMatches(contentType, "application/json")) {
                enterWebCooldown();
                throw new TranslationException(TranslationException.Kind.RATE_LIMIT,
                        TranslationException.Reason.RATE_LIMITED,
                        "Google 网页翻译响应 Content-Type 异常：" + contentType, 0, null);
            }
            return extractor.extract(text);
        }
    }
}
