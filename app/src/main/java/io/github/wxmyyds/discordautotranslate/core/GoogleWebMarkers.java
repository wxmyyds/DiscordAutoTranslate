package io.github.wxmyyds.discordautotranslate.core;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Request-local Google Web markup and the exact URL occurrences hidden from the provider. */
final class GoogleWebMarkers {
    // Google split <span id="7"> into <span> id="7"> before a link label.
    // Keep the occurrence in both tag names so no attribute can spill into the translation.
    // Google dropped the closing italic tag on repeated numeric text before a URL.
    // Reserve the old tag, not the comparison variable in "0 < i < n".
    private static final TranslationMarkers.Syntax WEB = new TranslationMarkers.Syntax(
            Pattern.compile("<\\s*(?:/\\s*)?(?:(span(?=\\s+k))|span(?![A-Za-z_])"
                    + "|i(?=\\s*(?:i\\s*=|[/>])))", Pattern.CASE_INSENSITIVE),
            "<span([1-9][0-9]*)>|<span k=\"([1-9][0-9]*)\"></span>", id -> "</span" + id + ">");
    private static final Pattern PLAIN_TOKEN = Pattern.compile("\\S+");
    // Keep URL anchors outside the generated retained id space.
    private static final int URL_ID_BASE = 1_000_000;

    final String wire;
    private final List<String> urls = new ArrayList<>();

    GoogleWebMarkers(String source) throws TranslationException {
        if (WEB.prefix.matcher(source).find()) throw new TranslationException("原文与网页翻译标记冲突");
        StringBuilder out = new StringBuilder(source.length());
        int cursor = 0;
        for (TranslationMarkers.Span span : TranslationMarkers.parse(source).spans()) {
            appendPlain(out, source, cursor, span.start);
            if (span.content == null) {
                if (span.id >= URL_ID_BASE) throw new TranslationException("保留节点编号与 URL 定位标记冲突");
                appendAnchor(out, span.id);
            } else {
                out.append("<span").append(span.id).append("> ").append(span.content)
                        .append(" </span").append(span.id).append('>');
            }
            cursor = span.end;
        }
        appendPlain(out, source, cursor, source.length());
        wire = out.toString();
    }

    /** The source plan emits URL anchors outside styles. Never search for a token in rewritten text. */
    private void appendPlain(StringBuilder out, String source, int start, int end) {
        if (start == end) return;
        Matcher tokens = PLAIN_TOKEN.matcher(source).region(start, end);
        int cursor = start;
        while (tokens.find()) {
            String token = tokens.group();
            if (!TextExtractor.isUrlLike(token)) continue;
            out.append(source, cursor, tokens.start());
            appendAnchor(out, URL_ID_BASE + urls.size());
            urls.add(token);
            cursor = tokens.end();
        }
        out.append(source, cursor, end);
    }

    private static void appendAnchor(StringBuilder out, int id) {
        out.append("<span k=\"").append(id).append("\"></span>");
    }

    String decode(String text) throws TranslationException {
        // Never accept a raw canonical marker as a substitute for a lost wire tag.
        if (TranslationMarkers.hasReservedPrefix(text)) throw new TranslationException("网页翻译标记无效");
        StringBuilder out = new StringBuilder(text.length());
        int cursor = 0, nextUrl = 0;
        for (TranslationMarkers.Span span : WEB.read(text, Integer.MAX_VALUE).spans()) {
            out.append(text, cursor, span.start);
            if (span.content != null) {
                // Google may already have consumed one or both padding spaces.
                String value = span.content;
                int from = value.startsWith(" ") ? 1 : 0;
                int to = value.endsWith(" ") ? value.length() - 1 : value.length();
                out.append("<x").append(span.id).append('>').append(value, from, to)
                        .append("</x").append(span.id).append('>');
            } else if (span.id < URL_ID_BASE) {
                out.append("<keep").append(span.id).append("/>");
            } else {
                // Check occurrence ids before identical URLs become indistinguishable, including Primitive text.
                if (span.id - URL_ID_BASE != nextUrl || nextUrl >= urls.size())
                    throw new TranslationException("网页翻译 URL 定位标记无效");
                out.append(urls.get(nextUrl++));
            }
            cursor = span.end;
        }
        if (nextUrl != urls.size()) throw new TranslationException("网页翻译 URL 定位标记缺失");
        return out.append(text, cursor, text.length()).toString();
    }
}
