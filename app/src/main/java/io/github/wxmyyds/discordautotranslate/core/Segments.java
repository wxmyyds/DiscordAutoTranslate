package io.github.wxmyyds.discordautotranslate.core;

import androidx.annotation.Nullable;

import java.util.regex.Pattern;

/**
 * 单一文本翻译输入的防损坏校验（含格式与保留叶节点定位标记）。
 *
 * <p>引擎与渲染层共用 {@link #hasSegmentMarkers} 拒绝残留分段标记，
 * 不修复损坏的标记。{@link #plainTextViolation} 还检查空文本、
 * 包装标签、模板占位符与长度比例异常，不把损坏内容送进节点树。</p>
 */
public final class Segments {

    /** 段内夹带的标记碎片（开/闭均算）：协议被破坏，会把标记泄漏成字面量。 */
    private static final Pattern STRAY_MARKER = Pattern.compile("</?s\\s*\\d");

    /**
     * 模型幻觉出的模板占位符（如 {@code XXXXXX}）。
     *
     * <p>实测小模型在长重复文本上会输出 {@code SENSENOVA_..._HHMMSS_XXXXXX}
     * 这类占位符；正常译文不会出现 4 个以上连续大写 X。</p>
     */
    private static final Pattern PLACEHOLDER_RUN = Pattern.compile("X{4,}");

    private Segments() {
    }

    /** 检测开/闭分段标记及未闭合碎片；只拒绝，不修复。 */
    public static boolean hasSegmentMarkers(@Nullable String text) {
        return text != null && STRAY_MARKER.matcher(text).find();
    }

    /**
     * 译文的防损坏校验：非空、无包装标签与旧分段标记、原样保留结构定位、长度比例合理。
     *
     * <p>单链路在引擎侧返回前调用：复读刷屏（长度
     * 暴涨）、内容大面积丢失（长度骤减）、标记泄漏与模板占位符都在这里
     * 拦下，判失败由用户手动重试。</p>
     *
     * <p>长度比例只对较长的原文（≥40 字符）生效：正常中英互译长度在
     * 0.25×～3× 之间，复读刷屏会明显超出，内容丢失会明显不足；
     * 过短的文本比例噪声太大，不做校验。</p>
     *
     * @return 违规描述；合格返回 null
     */
    @Nullable
    public static String plainTextViolation(@Nullable String translated, String source) {
        if (translated == null || translated.trim().isEmpty()) {
            return "译文为空";
        }
        if (translated.contains(Protocols.WRAPPER_OPEN)
                || translated.contains(Protocols.WRAPPER_CLOSE)) {
            return "译文包含包装标签";
        }
        if (hasSegmentMarkers(translated)) {
            return "译文中残留分段标记";
        }
        if (PLACEHOLDER_RUN.matcher(translated).find()) {
            return "译文含模板占位符";
        }
        try {
            TranslationMarkers expected = TranslationMarkers.parse(source);
            TranslationMarkers actual = TranslationMarkers.parse(translated);
            if (!expected.retained.equals(actual.retained)) {
                ProjectLog.info("translation.validation rejected reason=RETAINED_MARKER expected="
                        + expected.retained.size() + " actual=" + actual.retained.size());
                return "保留节点定位标记无效";
            }
            if (!expected.stylePositions.equals(actual.stylePositions)) {
                ProjectLog.info("translation.validation rejected reason=STYLE_POSITION expected="
                        + expected.stylePositions.size() + " actual=" + actual.stylePositions.size());
                return "样式标记无效";
            }
        } catch (TranslationMarkers.Invalid invalid) {
            ProjectLog.info("translation.validation rejected reason=SYNTAX fault=" + invalid.fault.name());
            return invalid.getMessage();
        }
        String sourceWithoutKeep = TranslationMarkers.withoutMarkers(source);
        String translationWithoutKeep = TranslationMarkers.withoutMarkers(translated);
        if (translationWithoutKeep.trim().isEmpty()) return "译文为空";
        int n = sourceWithoutKeep.length();
        if (n >= 40) {
            int m = translationWithoutKeep.length();
            if (m * 5 < n) {
                return "译文长度异常（" + m + "/" + n + "）：疑似内容丢失";
            }
            if (m > n * 3) {
                return "译文长度异常（" + m + "/" + n + "）：疑似复读";
            }
        }
        return null;
    }
}
