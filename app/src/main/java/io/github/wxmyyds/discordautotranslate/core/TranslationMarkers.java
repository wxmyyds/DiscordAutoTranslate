package io.github.wxmyyds.discordautotranslate.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Flat occurrence markers. A style encloses one text chunk, never another native marker. */
public final class TranslationMarkers {
    // An unnumbered variable in `0 < x < 10` or `0<x<10` is not an opening tag.
    // Reserve closing prefixes, numbered/tag-shaped openings (even with spaces),
    // and damaged compact prefixes such as `<x指南`, but not names like `<xml>`.
    static final Syntax CANONICAL = new Syntax(Pattern.compile(
            "<\\s*(?:/\\s*)?(keep)"
                    + "|<\\s*/\\s*x(?![A-Za-z_])"
                    + "|<\\s*x(?=\\s*(?:[0-9>]|/\\s*(?:>|\\z))|\\s+[\\w:-]+\\s*=)"
                    + "|<x(?![A-Za-z_\\s</])", Pattern.CASE_INSENSITIVE),
            "<x([1-9][0-9]*)>|<keep([1-9][0-9]*)/>", id -> "</x" + id + ">");

    private static final Pattern KEEP = Pattern.compile("<keep[1-9][0-9]*/>");
    private static final Pattern STYLE = Pattern.compile("</?x[1-9][0-9]*>");

    public static final class Span {
        public final int start, end, id;
        /** Null only for a retained native leaf. Offsets include both tags. */
        public final String content;

        Span(int start, int end, int id, String content) {
            this.start = start;
            this.end = end;
            this.id = id;
            this.content = content;
        }
    }

    public enum Fault { STYLE_OPEN, STYLE_CLOSE, STYLE_EMPTY, RETAINED_MARKER, ANCHOR_ORDER }

    public static final class Invalid extends TranslationException {
        public final Fault fault;

        Invalid(Fault fault) {
            super(fault == Fault.RETAINED_MARKER ? "保留节点定位标记无效" : "样式标记无效");
            this.fault = fault;
        }
    }

    /** Recognize reserved prefixes separately so a broken tag cannot become ordinary text. */
    static final class Syntax {
        final Pattern prefix;
        private final Pattern tag;
        private final IntFunction<String> close;

        /** Prefix group 1 identifies a retained leaf; exact tag groups 1 and 2 carry style and leaf ids. */
        Syntax(Pattern prefix, String openOrRetained, IntFunction<String> close) {
            this.prefix = prefix;
            tag = Pattern.compile(openOrRetained);
            this.close = close;
        }

        private static Invalid unexpectedPrefix(Matcher match) {
            return new Invalid(match.group(1) != null ? Fault.RETAINED_MARKER : Fault.STYLE_OPEN);
        }

        TranslationMarkers read(String text, int maxStyle) throws Invalid {
            TranslationMarkers result = new TranslationMarkers();
            Matcher next = prefix.matcher(text);
            Matcher exact = tag.matcher(text);
            int cursor = 0;
            while (next.find(cursor)) {
                int start = next.start();
                if (!exact.region(start, text.length()).lookingAt()) {
                    throw unexpectedPrefix(next);
                }
                boolean retained = exact.group(1) == null;
                int id;
                try {
                    id = Integer.parseInt(exact.group(retained ? 2 : 1));
                } catch (NumberFormatException overflow) {
                    throw new Invalid(retained ? Fault.RETAINED_MARKER : Fault.STYLE_OPEN);
                }
                cursor = exact.end();
                String content = null;
                if (retained) {
                    result.retained.add("<keep" + id + "/>");
                } else {
                    if (id > maxStyle || result.stylePositions.put(id, result.retained.size()) != null)
                        throw new Invalid(Fault.STYLE_OPEN);
                    String end = close.apply(id);
                    if (!next.find(cursor)) throw new Invalid(Fault.STYLE_CLOSE);
                    if (next.group(1) != null) throw new Invalid(Fault.ANCHOR_ORDER);
                    if (!text.startsWith(end, next.start())) throw new Invalid(Fault.STYLE_CLOSE);
                    content = text.substring(cursor, next.start());
                    if (BlankLines.isBlank(content)) throw new Invalid(Fault.STYLE_EMPTY);
                    cursor = next.start() + end.length();
                }
                result.spans.add(new Span(start, cursor, id, content));
            }
            if (!result.stylePositions.isEmpty()) checkUnwrapped(text, result.spans);
            return result;
        }

        /** Unwrap adjacent styles only. Even whitespace can bridge a reserved prefix across a leaf. */
        private void checkUnwrapped(String text, List<Span> spans) throws Invalid {
            StringBuilder run = new StringBuilder();
            int cursor = 0;
            for (Span span : spans) {
                run.append(text, cursor, span.start);
                if (span.content == null) {
                    rejectPrefix(run);
                    run.setLength(0);
                } else {
                    run.append(span.content);
                }
                cursor = span.end;
            }
            rejectPrefix(run.append(text, cursor, text.length()));
        }

        private void rejectPrefix(CharSequence run) throws Invalid {
            if (run.length() == 0) return;
            Matcher match = prefix.matcher(run);
            if (match.find()) throw unexpectedPrefix(match);
        }
    }

    private final List<Span> spans = new ArrayList<>();
    // Style id -> number of retained leaves before it. A permutation cannot cross a leaf.
    final Map<Integer, Integer> stylePositions = new HashMap<>();
    final List<String> retained = new ArrayList<>();

    private TranslationMarkers() { }

    /** Read-only view of the parsed occurrences in input order, including retained leaves. */
    List<Span> spans() {
        return Collections.unmodifiableList(spans);
    }

    public static TranslationMarkers parse(String text) throws Invalid {
        return CANONICAL.read(text, Integer.MAX_VALUE);
    }

    /** Only generated tags may use the canonical namespace. */
    public static boolean hasReservedPrefix(String text) {
        return text != null && CANONICAL.prefix.matcher(text).find();
    }

    /** Unique positive ids bounded by the source count give an exact permutation. */
    public static List<Span> matchPlan(String text, int styleCount, List<String> retained) throws Invalid {
        TranslationMarkers parsed = CANONICAL.read(text, styleCount);
        if (!parsed.retained.equals(retained)) throw new Invalid(Fault.RETAINED_MARKER);
        if (parsed.stylePositions.size() != styleCount) throw new Invalid(Fault.STYLE_OPEN);
        List<Span> styles = new ArrayList<>(styleCount);
        for (Span span : parsed.spans) if (span.content != null) styles.add(span);
        return styles;
    }

    /** Analysis only: generated anchor characters are not natural-language text. */
    static String withoutMarkers(String text) {
        return KEEP.matcher(text).replaceAll("");
    }

    /** Detection is not validation: unwrap exact styles and keep adjacent URL/text apart. */
    public static String maskedForDetection(String text) {
        return KEEP.matcher(STYLE.matcher(text).replaceAll("")).replaceAll(" ");
    }
}
