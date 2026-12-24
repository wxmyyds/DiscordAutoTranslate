package io.github.wxmyyds.discordautotranslate.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** {@link Segments} 的共用标记拒绝谓词与纯文本防损坏校验。 */
public class SegmentsTest {

    @Test
    public void hasSegmentMarkersDetectsOpeningClosingAndIncompleteTags() {
        for (String text : new String[]{"<s1>你好</s1>", "译文里残留</s2>字面量",
                "<s1>你好", "<s 12 >文本", "</s 12 >", "前言 <s3", "</s4",
                "<s999999999999999999999999>文本"}) {
            assertTrue(text, Segments.hasSegmentMarkers(text));
            assertNotNull(text, Segments.plainTextViolation(text, "hello world"));
        }
    }

    @Test
    public void hasSegmentMarkersLeavesPlainTextUntouched() {
        assertFalse(Segments.hasSegmentMarkers(null));
        assertFalse(Segments.hasSegmentMarkers(""));
        assertFalse(Segments.hasSegmentMarkers("你好世界"));
        assertFalse(Segments.hasSegmentMarkers("<strong>hello</strong>"));
    }

    @Test
    public void plainTextViolationRejectsWrapperTagsWithoutRepairOrPrivateDetails() {
        for (String text : new String[]{"<translate>你好</translate>", "<translate>",
                "</translate>", "前言 <translate>你好</translate> 后语",
                "https://private.invalid/?token=secret <translate>Bearer private-key"}) {
            assertEquals("译文包含包装标签", Segments.plainTextViolation(text, "hello"));
        }
        assertEquals("译文包含包装标签",
                Segments.plainTextViolation("<translate><s1>XXXX<keep2/>", "hello<keep1/>"));
        assertNull(Segments.plainTextViolation("你好", "hello"));
        // Only the exact request wrapper tags are rejected; no new fuzzy tag repair/detection.
        assertNull(Segments.plainTextViolation("<trans", "hello"));
        assertNull(Segments.plainTextViolation("<strong>你好</strong>", "hello"));
    }

    @Test
    public void plainTextViolationChecksEmptyTextBeforeOtherValidation() {
        for (String text : new String[]{null, "", " \n\t "}) {
            assertEquals("译文为空", Segments.plainTextViolation(text, "hello<keep1/>"));
        }
    }

    @Test
    public void plainTextViolationLengthBoundariesAreInclusive() {
        String source = repeat('a', 40);
        assertNull(Segments.plainTextViolation(repeat('b', 8), source));
        assertNotNull(Segments.plainTextViolation(repeat('b', 7), source));
        assertNull(Segments.plainTextViolation(repeat('b', 120), source));
        assertNotNull(Segments.plainTextViolation(repeat('b', 121), source));
        assertNull(Segments.plainTextViolation(repeat('b', 121), repeat('a', 39)));
        // 正常英译中紧凑长句（如 116 英文字符 → 27 汉字，约 0.23x）不得误拒。
        assertNull(Segments.plainTextViolation(
                "即使这不是科学家跨学科教学的历史记录，也是可以想象的。",
                "Even if it's not a historical record of scientists teaching across disciplines, it's something that can be imagined."));
    }

    @Test
    public void plainTextViolationPlaceholderBoundaryAndNullAreRejected() {
        assertNull(Segments.plainTextViolation("XXX", "hello"));
        assertNotNull(Segments.plainTextViolation("XXXX", "hello"));
        assertNotNull(Segments.plainTextViolation(null, "hello"));
    }

    private static String repeat(char value, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            out.append(value);
        }
        return out.toString();
    }

    @Test
    public void plainTextViolationGuardsForSinglePath() {
        // 单链路引擎在返回译文前调用该校验：任何一项不过都判失败，
        // 由用户点图标重试，绝不把损坏内容送进节点树。
        assertNotNull("残留标记必须拦截",
                Segments.plainTextViolation("译文里残留</s2>字面量", "hello world"));
        assertNotNull("模板占位符必须拦截",
                Segments.plainTextViolation("SENSENOVA_6_8_FLASH_LITE_XXXXXX", "hello world"));
        assertNotNull("空译文必须拦截",
                Segments.plainTextViolation("  ", "hello world"));

        // 长度比例校验只对 ≥40 字符的原文生效。
        StringBuilder source = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            source.append("paragraph ").append(i).append(' ');
        }
        String longSource = source.toString();
        assertTrue(longSource.length() >= 40);
        StringBuilder flood = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            flood.append(longSource); // 10 倍长度：复读刷屏
        }
        assertNotNull("复读（长度暴涨）必须拦截",
                Segments.plainTextViolation(flood.toString(), longSource));
        assertNotNull("内容大面积丢失必须拦截",
                Segments.plainTextViolation("丢了", longSource));

        assertNull("正常译文必须放行",
                Segments.plainTextViolation("你好世界", "hello world"));
        assertNull("短原文不做比例校验",
                Segments.plainTextViolation("很长很长的译文比原文还长好几倍", "hi"));
    }
}
