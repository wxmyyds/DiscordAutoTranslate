package io.github.wxmyyds.discordautotranslate.hooks;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import io.github.wxmyyds.discordautotranslate.core.Segments;
import io.github.wxmyyds.discordautotranslate.core.TextExtractor;
import io.github.wxmyyds.discordautotranslate.hooks.ContentNodesTest.AnnotatedStructurableText;
import io.github.wxmyyds.discordautotranslate.hooks.ContentNodesTest.TextContentNode;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

/** Native emoji are retained per occurrence. Literal glyphs and names in prose are not anchors. */
public class EmojiAnchorTest {
    @Before public void setup() { ContentNodeTestProfile.activate(ContentNodesTest.class); }
    @After public void cleanup() { ContentNodeTestProfile.clear(); }

    public static final class UnicodeEmojiContentNode {
        private final String content;
        int reads;

        UnicodeEmojiContentNode(String content) { this.content = content; }
        public String getContent() { reads++; return content; }
    }

    public static final class CustomEmojiContentNode {
        private final String alt;
        int reads;

        CustomEmojiContentNode(String alt) { this.alt = alt; }
        public String getAlt() { reads++; return alt; }
    }

    private static List<Object> list(Object... nodes) {
        return Arrays.asList(nodes);
    }

    @Test
    public void ordinaryWordsMatchingTheCustomEmojiAltAreNotExtraEmoji() {
        CustomEmojiContentNode emoji = new CustomEmojiContentNode("projectx");
        TextExtractor.Result plan = TextExtractor.extract(new AnnotatedStructurableText(list(
                new TextContentNode("Added ProjectX "), emoji,
                new TextContentNode("\n\nUse projectx here\nSelect projectx again"))));
        assertNotNull(plan);
        String reply = plan.text.replace("Added ProjectX", "新增项目")
                .replace("Use projectx here", "这里使用 projectx")
                .replace("Select projectx again", "再次选择 projectx");
        List<Object> out = ContentNodes.replaceChecked(plan.tree, reply);
        assertSame(emoji, out.get(1));
        assertEquals("新增项目 ", ((TextContentNode) out.get(0)).getContent());
        assertEquals("\n\n这里使用 projectx\n再次选择 projectx", ((TextContentNode) out.get(2)).getContent());
        assertEquals("新增项目 <keep1/>\n\n这里使用 projectx\n再次选择 projectx", reply);
    }

    @Test
    public void trailingNativeEmojiSurvivesWhenTheProviderOmitsLiteralGlyphs() {
        UnicodeEmojiContentNode emoji = new UnicodeEmojiContentNode("😭");
        TextExtractor.Result plan = TextExtractor.extract(new AnnotatedStructurableText(list(
                new TextContentNode("Already out of credits "), emoji)));
        assertNotNull(plan);
        String reply = plan.text.replace("Already out of credits", "余额已用完").replace("😭", "").trim();
        List<Object> out = ContentNodes.replaceChecked(plan.tree, reply);
        assertEquals("余额已用完 ", ((TextContentNode) out.get(0)).getContent());
        assertSame(emoji, out.get(1));
        assertEquals("余额已用完 <keep1/>", reply);
    }

    @Test public void repeatedInstancesAndMissingLabelsStillHaveDistinctPositions() {
        UnicodeEmojiContentNode unicode = new UnicodeEmojiContentNode("📢");
        CustomEmojiContentNode custom = new CustomEmojiContentNode(null);
        TextExtractor.Result plan = TextExtractor.extract(new AnnotatedStructurableText(list(
                new TextContentNode("Before"), unicode, custom, unicode, new TextContentNode("After"))));
        assertNotNull(plan);
        assertEquals("Before<keep1/><keep2/><keep3/>After", plan.text);
        assertEquals(2, plan.segmentCount);
        List<Object> out = ContentNodes.replaceChecked(plan.tree, "之前<keep1/><keep2/><keep3/>之后");
        assertEquals("之前", ((TextContentNode) out.get(0)).getContent());
        assertSame(unicode, out.get(1));
        assertSame(custom, out.get(2));
        assertSame(unicode, out.get(3));
        assertEquals("之后", ((TextContentNode) out.get(4)).getContent());
        assertEquals(0, unicode.reads);
        assertEquals(0, custom.reads);
    }

    @Test public void literalNamesAndGlyphsInTextAreNotConvertedToMarkers() {
        CustomEmojiContentNode custom = new CustomEmojiContentNode(":wave:");
        UnicodeEmojiContentNode unicode = new UnicodeEmojiContentNode("😭");
        TextExtractor.Result plan = TextExtractor.extract(new AnnotatedStructurableText(list(
                new TextContentNode("Write :wave: and 😭"), custom, unicode)));
        assertNotNull(plan);
        assertEquals("Write :wave: and 😭<keep1/><keep2/>", plan.text);
        List<Object> out = ContentNodes.replaceChecked(plan.tree, "输入 :wave: 和 😭<keep1/><keep2/>");
        assertEquals("输入 :wave: 和 😭", ((TextContentNode) out.get(0)).getContent());
        assertSame(custom, out.get(1));
        assertSame(unicode, out.get(2));
    }

    @Test public void missingDuplicateReorderedAndLiteralSubstituteMarkersRejectTheEntireResult() {
        TextContentNode first = new TextContentNode("Before");
        TextContentNode last = new TextContentNode("After");
        UnicodeEmojiContentNode emoji = new UnicodeEmojiContentNode("📢");
        CustomEmojiContentNode custom = new CustomEmojiContentNode(":party:");
        List<Object> nodes = list(first, emoji, custom, last);
        TextExtractor.Result plan = TextExtractor.extract(new AnnotatedStructurableText(nodes));
        assertNotNull(plan);
        for (String reply : new String[]{"之前之后", "之前\n之后", "之前📢:party:之后",
                "之前<keep1/>之后", "之前<keep1/><keep1/>之后", "之前<keep2/><keep1/>之后",
                "之前<keep1/><keep2/><keep3/>之后", "之前<keep1/><keep2>之后"}) {
            assertNotNull(Segments.plainTextViolation(reply, plan.text));
            assertNull(ContentNodes.replacePlanned(plan.tree, reply));
        }
        assertEquals("Before", first.getContent());
        assertEquals("After", last.getContent());
        assertSame(emoji, nodes.get(1));
        assertSame(custom, nodes.get(2));
    }
}
