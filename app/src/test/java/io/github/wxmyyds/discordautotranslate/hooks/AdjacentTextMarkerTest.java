package io.github.wxmyyds.discordautotranslate.hooks;

import static org.junit.Assert.*;

import io.github.wxmyyds.discordautotranslate.core.ContentTree;
import io.github.wxmyyds.discordautotranslate.core.TextExtractor;
import io.github.wxmyyds.discordautotranslate.hooks.ContentNodesTest.BulletListContentNode;
import io.github.wxmyyds.discordautotranslate.hooks.ContentNodesTest.InlineCodeContentNode;
import io.github.wxmyyds.discordautotranslate.hooks.ContentNodesTest.StrongContentNode;
import io.github.wxmyyds.discordautotranslate.hooks.ContentNodesTest.TextContentNode;
import io.github.wxmyyds.discordautotranslate.hooks.ContentNodesTest.UserMentionContentNode;
import java.util.Arrays;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Native same-line text splits use the existing exact-span protocol, never a guessed split. */
public class AdjacentTextMarkerTest {
    @Before public void setup() { ContentNodeTestProfile.activate(ContentNodesTest.class); }
    @After public void cleanup() { ContentNodeTestProfile.clear(); }

    /** Unknown timestamp-like leaves must remain opaque; no introspection is needed for alignment. */
    public static final class TimestampLeaf {
        public String getContent() { throw new AssertionError("Do not inspect a retained leaf"); }
    }

    private static TextContentNode text(String value) { return new TextContentNode(value); }
    private static List<Object> nodes(Object... values) { return Arrays.asList(values); }
    private static String content(Object node) { return ((TextContentNode) node).getContent(); }
    private static ContentTree tree(Object... values) {
        ContentTree tree = ContentTree.compile(nodes(values));
        assertNotNull(tree);
        return tree;
    }
    private static String request(ContentTree tree) {
        TextExtractor.Result result = TextExtractor.extractTree(tree);
        assertNotNull(result);
        return result.text;
    }
    private static void missingSpan(ContentTree tree, String response) {
        ContentNodes.Rejection failure = assertThrows(ContentNodes.Rejection.class,
                () -> ContentNodes.replaceChecked(tree, response));
        assertEquals(ContentNodes.RejectionReason.STYLE_OPEN, failure.reason);
        assertNull(ContentNodes.replacePlanned(tree, response));
    }

    @Test public void mentionAndInlineCodeFollowedBySplitListTextHaveExactSpans() {
        UserMentionContentNode mention = new UserMentionContentNode("native-user");
        InlineCodeContentNode code = new InlineCodeContentNode("secret-code");
        TimestampLeaf timestamp = new TimestampLeaf();
        BulletListContentNode nested = new BulletListContentNode(4L, true, Arrays.asList(nodes(
                text("Use "), code, text(" and "), text("timestamp "), timestamp, text(" today."))));
        BulletListContentNode source = new BulletListContentNode(null, false, Arrays.asList(nodes(
                text("Check user "), mention, text(", role "), text("role label"),
                text(" and channel "), text("channel label"), text(" mentions."), nested)));
        ContentTree tree = tree(source);
        String extracted = "\n• Check user <keep1/>, role <x1>role label</x1> and channel "
                + "<x2>channel label</x2> mentions.\n• Use <keep2/> and <x3>timestamp</x3> <keep3/> today.";
        assertEquals(extracted, request(tree));
        assertFalse(extracted.contains("secret-code"));
        assertFalse(extracted.contains("native-user"));
        assertEquals(10, tree.segmentCount);

        String translated = "• 检查用户<keep1/>，角色<x1>角色标签</x1>和频道<x2>频道标签</x2>的提及。"
                + "\n4. 使用<keep2/>以及<x3>时间戳</x3><keep3/>查看今天。";
        List<Object> output = ContentNodes.replaceChecked(tree, translated);
        BulletListContentNode rebuilt = (BulletListContentNode) output.get(0);
        List<Object> item = rebuilt.getItems().get(0);
        assertNull(rebuilt.component1());
        assertFalse(rebuilt.component2());
        assertEquals(1, rebuilt.getItems().size());
        assertSame(mention, item.get(1));
        assertEquals("角色标签", content(item.get(3)));
        assertEquals("频道标签", content(item.get(5)));
        BulletListContentNode rebuiltNested = (BulletListContentNode) item.get(7);
        assertEquals(Long.valueOf(4), rebuiltNested.component1());
        assertTrue(rebuiltNested.component2());
        assertSame(code, rebuiltNested.getItems().get(0).get(1));
        assertSame(timestamp, rebuiltNested.getItems().get(0).get(4));
        assertEquals("时间戳 ", content(rebuiltNested.getItems().get(0).get(3)));
        assertEquals("role label", content(source.getItems().get(0).get(3)));
        assertEquals("timestamp ", content(nested.getItems().get(0).get(3)));
        assertEquals(extracted, request(tree));
        missingSpan(tree, translated.replace("<x1>角色标签</x1>", "角色标签"));
    }

    @Test public void plainRunAfterCodeWorksWithoutAnyNativeStyledContainer() {
        InlineCodeContentNode code = new InlineCodeContentNode("never-send");
        BulletListContentNode source = new BulletListContentNode(null, false, Arrays.asList(nodes(
                text("Use "), code, text(" then "), text("read instructions"))));
        ContentTree tree = tree(source);
        assertEquals("\n• Use <keep1/> then <x1>read instructions</x1>", request(tree));
        List<Object> output = ContentNodes.replaceChecked(tree,
                "• 使用<keep1/>然后<x1>阅读说明</x1>");
        List<Object> item = ((BulletListContentNode) output.get(0)).getItems().get(0);
        assertSame(code, item.get(1));
        assertEquals(" then ", content(source.getItems().get(0).get(2)));
        assertEquals(" 然后 ", content(item.get(2)));
        assertEquals("阅读说明", content(item.get(3)));
        missingSpan(tree, "• 使用<keep1/>然后阅读说明");
    }

    @Test public void sharedTextOccurrencesAndWhitespaceHaveIndependentExactRanges() {
        TextContentNode shared = text("same");
        TextContentNode whitespace = text(" ");
        ContentTree tree = tree(shared, whitespace, shared, shared, shared);
        assertEquals("same <x1>same</x1>same<x2>same</x2>", request(tree));
        assertEquals(4, tree.segmentCount);
        List<Object> output = ContentNodes.replaceChecked(tree, "一<x1>二</x1>三<x2>四</x2>");
        assertEquals("一", content(output.get(0)));
        assertSame(whitespace, output.get(1));
        assertEquals("二", content(output.get(2)));
        assertEquals("三", content(output.get(3)));
        assertEquals("四", content(output.get(4)));
        assertEquals("same", shared.getContent());
        assertEquals("same <x1>same</x1>same<x2>same</x2>", request(tree));
    }

    @Test public void nativeLfAndExistingAnchorsDoNotAddUnnecessaryRanges() {
        InlineCodeContentNode code = new InlineCodeContentNode("hidden");
        ContentTree tree = tree(text("A\n"), text("B"), new ContentNodesTest.NewLineContentNode(),
                text("C"), code, text("D"), new StrongContentNode(nodes(text("E"))), text("F"));
        assertEquals("A\nB\nC<keep1/>D<x1>E</x1>F", request(tree));
        List<Object> output = ContentNodes.replaceChecked(tree, "甲\n乙\n丙<keep1/>丁<x1>戊</x1>己");
        assertEquals("甲\n", content(output.get(0)));
        assertEquals("乙", content(output.get(1)));
        assertSame(code, output.get(4));
        assertEquals("己", content(output.get(7)));
    }

    @Test public void everyListItemStartsItsOwnRunAndNestedListsResetTailState() {
        BulletListContentNode nested = new BulletListContentNode(null, false,
                Arrays.asList(nodes(text("Nested"))));
        BulletListContentNode source = new BulletListContentNode(null, false,
                Arrays.asList(nodes(text("First")), nodes(text("Second"), nested)));
        ContentTree tree = tree(source);
        assertEquals("\n• First\n• Second\n• Nested", request(tree));
        List<Object> output = ContentNodes.replaceChecked(tree, "• 第一\n• 第二\n• 嵌套");
        assertEquals("第二", content(((BulletListContentNode) output.get(0)).getItems().get(1).get(0)));
    }

    @Test public void urlChunkAtEventStartAlreadySeparatesThePreviousPlainSlot() {
        ContentTree tree = tree(text("Before "), text("https://example.com\n\nAfter"), text("tail"));
        assertEquals("Before https://example.com\n\nAfter<x1>tail</x1>", request(tree));
        List<Object> output = ContentNodes.replaceChecked(tree,
                "之前 https://example.com\n\n之后<x1>结尾</x1>");
        assertEquals("之前 ", content(output.get(0)));
        assertEquals("https://example.com\n\n之后", content(output.get(1)));
        assertEquals("结尾", content(output.get(2)));
    }

    @Test public void zeroItemListDoesNotPretendToSeparatePlainTextOccurrences() {
        BulletListContentNode empty = new BulletListContentNode(null, false,
                java.util.Collections.emptyList());
        ContentTree tree = tree(text("First"), empty, text("Last"));
        assertEquals("First<x1>Last</x1>", request(tree));
        List<Object> output = ContentNodes.replaceChecked(tree, "第一<x1>最后</x1>");
        assertSame(empty, output.get(1));
        assertEquals("最后", content(output.get(2)));
        missingSpan(tree, "第一最后");
    }

    @Test public void nullContentTextCannotHideAnOtherwiseUnboundedPlainSlot() {
        TextContentNode empty = text(null);
        ContentTree tree = tree(text("First"), empty, text("Last"));
        assertEquals("First<x1>Last</x1>", request(tree));
        List<Object> output = ContentNodes.replaceChecked(tree, "第一<x1>最后</x1>");
        assertSame(empty, output.get(1));
        assertEquals("最后", content(output.get(2)));
        missingSpan(tree, "第一最后");
    }

    @Test public void markedOccurrenceWithSeveralParagraphsUsesOneSharedSequence() {
        ContentTree tree = tree(text("Prefix "), text("First\n\nSecond"), text(" suffix"));
        assertEquals("Prefix <x1>First</x1>\n\n<x2>Second</x2> suffix", request(tree));
        List<Object> output = ContentNodes.replaceChecked(tree,
                "前缀<x1>第一</x1>\n\n<x2>第二</x2>后缀");
        assertEquals("前缀 ", content(output.get(0)));
        assertEquals("第一\n\n第二", content(output.get(1)));
        assertEquals(" 后缀", content(output.get(2)));
        missingSpan(tree, "前缀第一\n\n第二后缀");
    }
}
