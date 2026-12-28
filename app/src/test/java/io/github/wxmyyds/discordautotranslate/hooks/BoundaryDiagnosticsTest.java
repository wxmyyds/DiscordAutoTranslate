package io.github.wxmyyds.discordautotranslate.hooks;

import static org.junit.Assert.*;

import io.github.wxmyyds.discordautotranslate.core.ContentTree;
import io.github.wxmyyds.discordautotranslate.core.TextExtractor;
import io.github.wxmyyds.discordautotranslate.hooks.ContentNodesTest.*;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import java.util.Arrays;
import java.util.List;

/** Diagnostics describe real failed alignment runs, never source or response strings. */
public class BoundaryDiagnosticsTest {
    @Before public void setup() {
        ContentNodeTestProfile.activate(ContentNodesTest.class, OpaqueNodeTranslationTest.class,
                EmojiAnchorTest.class, BoundaryDiagnosticsTest.class);
    }
    @After public void cleanup() { ContentNodeTestProfile.clear(); }

    private static TextContentNode text(String value) { return new TextContentNode(value); }
    private static String content(Object node) { return ((TextContentNode) node).getContent(); }
    private static ContentTree tree(Object... nodes) {
        ContentTree tree = ContentTree.compile(Arrays.asList(nodes));
        assertNotNull(tree);
        return tree;
    }
    private static String extract(ContentTree tree) {
        TextExtractor.Result result = TextExtractor.extractTree(tree);
        assertNotNull(result);
        return result.text;
    }
    private static ContentNodes.Rejection rejected(ContentTree tree, String translated,
                                                     ContentNodes.RejectionReason reason) {
        ContentNodes.Rejection rejection = assertThrows(ContentNodes.Rejection.class,
                () -> ContentNodes.replaceChecked(tree, translated));
        assertEquals(reason, rejection.reason);
        assertEquals(reason.name(), rejection.getMessage());
        assertNull(rejection.getCause());
        assertNull(ContentNodes.replacePlanned(tree, translated));
        return rejection;
    }
    private static ContentNodes.Rejection lineCount(ContentTree tree, String translated,
                                                      int expected, int actual) {
        ContentNodes.Rejection rejection = rejected(tree, translated, ContentNodes.RejectionReason.LINE_COUNT);
        assertEquals(expected, rejection.expected);
        assertEquals(actual, rejection.actual);
        assertFalse(rejection.structure.isEmpty());
        return rejection;
    }

    @Test public void rootSameLineUsesExactMarkerInsteadOfAmbiguityDiagnostic() {
        TextContentNode first = text("private-source-a");
        TextContentNode space = text(" ");
        TextContentNode second = text("private-source-b");
        ContentTree tree = tree(first, space, second);
        assertEquals("private-source-a <x1>private-source-b</x1>", extract(tree));
        assertFalse(tree.events.get(0).styled);
        assertTrue(tree.events.get(2).styled);
        assertTrue(tree.events.get(0).containers.isEmpty());
        assertTrue(tree.events.get(2).containers.isEmpty());
        List<Object> out = ContentNodes.replaceChecked(tree, "第一 <x1>第二</x1>");
        assertEquals("第一", content(out.get(0)));
        assertSame(space, out.get(1));
        assertEquals("第二", content(out.get(2)));
        assertEquals("第一 <x1>第二</x1>", extract(ContentTree.compile(out)));
        ContentNodes.Rejection missing = rejected(tree, "私密译文", ContentNodes.RejectionReason.STYLE_OPEN);
        assertEquals("", missing.structure);
        assertFalse(missing.toString().contains("private-source"));
        assertFalse(missing.toString().contains("私密译文"));
        assertEquals("private-source-a", first.getContent());
        assertEquals("private-source-b", second.getContent());
    }

    @Test public void nestedCapturedContainerPathIsImmutableAndPreservesEventStream() {
        TextContentNode first = text("first");
        ParagraphContentNode nested = new ParagraphContentNode(Arrays.asList(first,
                new StrongContentNode(Arrays.asList(text("second")))));
        ContentTree tree = tree(nested);
        assertEquals(2, tree.events.size());
        assertEquals(ContentTree.EventKind.NODE, tree.events.get(0).kind);
        assertFalse(tree.events.get(0).styled);
        assertTrue(tree.events.get(1).styled);
        assertEquals(1, tree.events.get(0).containers.size());
        assertEquals(2, tree.events.get(1).containers.size());
        assertSame(tree.root.children.get(0), tree.events.get(0).containers.get(0));
        assertSame(tree.events.get(0).containers.get(0), tree.events.get(1).containers.get(0));
        assertThrows(UnsupportedOperationException.class, () -> tree.events.get(1).containers.clear());
        assertEquals("first<x1>second</x1>", extract(tree));
    }

    @Test public void inlineCodeAndOpaqueGapUsesMarkerBoundaryAndKeepsNativeIdentity() {
        InlineCodeContentNode code = new InlineCodeContentNode("credential-secret");
        OpaqueNodeTranslationTest.ChannelMentionContentNode mention =
                new OpaqueNodeTranslationTest.ChannelMentionContentNode(
                        Arrays.asList(text("hidden-name")));
        TextContentNode first = text("first");
        TextContentNode second = text("second");
        ContentTree tree = tree(first, code, mention, second);
        TextExtractor.Result request = TextExtractor.extractTree(tree);
        assertNotNull(request);
        assertEquals("first<keep1/><keep2/>second", request.text);
        assertEquals(2, request.segmentCount);
        assertEquals(2, request.textNodeCount);
        assertEquals(2, request.opaqueNodeCount);
        assertFalse(request.text.contains("credential-secret"));
        assertFalse(request.text.contains("hidden-name"));

        List<Object> output = ContentNodes.replaceChecked(tree, "第一<keep1/><keep2/>第二");
        assertEquals(4, output.size());
        assertEquals("第一", content(output.get(0)));
        assertSame(code, output.get(1));
        assertSame(mention, output.get(2));
        assertEquals("第二", content(output.get(3)));
        assertEquals("first", first.getContent());
        assertEquals("second", second.getContent());
        assertEquals("credential-secret", code.getContent());

        assertEquals("", rejected(tree, "译文", ContentNodes.RejectionReason.RETAINED_MARKER).structure);
        assertEquals("", rejected(tree, "第一<keep1/>第二",
                ContentNodes.RejectionReason.RETAINED_MARKER).structure);
    }

    @Test public void otherRejectionsDoNotAcquireUnrelatedStructureAndSuccessRemainsUnchanged() {
        ContentTree styled = tree(new StrongContentNode(Arrays.asList(text("first"))));
        assertEquals("", rejected(styled, "译文", ContentNodes.RejectionReason.STYLE_OPEN).structure);
        ContentTree lines = tree(text("first"), text("\n"), text("second"));
        assertEquals("first\nsecond", extract(lines));
        List<Object> output = ContentNodes.replaceChecked(lines, "一\n二");
        assertEquals("一", content(output.get(0)));
        assertEquals("二", content(output.get(2)));
    }

    @Test public void lineCountDiagnosticNamesCapturedHeadingBoundaryWithoutText() {
        ContentTree tree = tree(new HeadingContentNode(Arrays.asList(text("private-title")), 1),
                text("private-body"));
        ContentNodes.Rejection rejection = lineCount(tree, "私密译文", 2, 1);
        assertTrue(rejection.structure.contains("runSlots=2 firstSlot=0 lastSlot=1"));
        assertTrue(rejection.structure.contains("firstPath=HeadingContentNode"));
        assertTrue(rejection.structure.contains("lastGapHeadingBreaks=1"));
        assertFalse(rejection.structure.contains("private-"));
        assertFalse(rejection.structure.contains("私密译文"));
    }

    @Test public void siblingContainerLineCountDiagnosticUsesCapturedPathsAndSourceLf() {
        ContentTree tree = tree(new ParagraphContentNode(Arrays.asList(text("private-first"))),
                text("\n"), new ParagraphContentNode(Arrays.asList(
                        new ParagraphContentNode(Arrays.asList(text("private-second"))))));
        assertEquals("private-first\nprivate-second", extract(tree));
        ContentNodes.Rejection rejection = lineCount(tree, "私密合并译文", 2, 1);
        assertTrue(rejection.structure.contains("firstPath=ParagraphContentNode "));
        assertTrue(rejection.structure.contains("lastPath=ParagraphContentNode/ParagraphContentNode "));
        assertTrue(rejection.structure.contains("firstStyled=false"));
        assertTrue(rejection.structure.contains("lastStyled=false"));
        assertTrue(rejection.structure.contains("lastSourceLfBefore=1"));
        assertTrue(rejection.structure.contains("lastGapWhitespaceNodes=1"));
        assertTrue(rejection.structure.contains("lastGapHeadingBreaks=0"));
        assertFalse(rejection.structure.contains("private-"));
        assertFalse(rejection.structure.contains("私密合并译文"));
    }

    @Test public void lineCountLocalRunMapsToGlobalSlotsAfterInlineCodeAnchor() {
        ContentTree tree = tree(text("Prefix"), new InlineCodeContentNode("secret-code"),
                text("First"), text("\n"), text("Second"));
        assertEquals("Prefix<keep1/>First\nSecond", extract(tree));
        ContentNodes.Rejection rejection = lineCount(tree, "之前<keep1/>私密合并译文", 2, 1);
        assertTrue(rejection.structure.contains("intervalSlots=2 runSlots=2 firstSlot=1 lastSlot=2"));
        assertTrue(rejection.structure.contains("firstGapInlineCode=1"));
        assertTrue(rejection.structure.contains("lastSourceLfBefore=1"));
        assertTrue(rejection.structure.contains("lastGapHeadingBreaks=0"));
        assertFalse(rejection.structure.contains("secret-code"));
        assertFalse(rejection.structure.contains("私密合并译文"));
    }

    @Test public void lineCountRunMapsAfterStyleIntervalAndEarlierParagraph() {
        ContentTree tree = tree(new StrongContentNode(Arrays.asList(text("private-style-title"))),
                text("First"), text("\n\n"), text("Second"), text("\n"), text("Third"));
        ContentNodes.Rejection rejection = lineCount(tree, "<x1>样式</x1>第一\n\n合并", 2, 1);
        assertTrue(rejection.structure.contains("intervalSlots=3 runSlots=2 firstSlot=2 lastSlot=3"));
        assertTrue(rejection.structure.contains("firstSourceLfBefore=2"));
        assertTrue(rejection.structure.contains("lastSourceLfBefore=1"));
        assertFalse(rejection.structure.contains("private-style-title"));
        assertFalse(rejection.structure.contains("合并"));
    }

    @Test public void opaqueAnchorLineCountDiagnosticReportsKindsNotRetainedContents() {
        OpaqueNodeTranslationTest.ChannelMentionContentNode mention =
                new OpaqueNodeTranslationTest.ChannelMentionContentNode(
                        Arrays.asList(text("hidden-name")));
        ContentTree tree = tree(text("private-first"), mention, text("private-second"),
                text("\n"), text("private-third"));
        assertEquals("private-first<keep1/>private-second\nprivate-third", extract(tree));
        ContentNodes.Rejection rejection = lineCount(tree, "第一<keep1/>私密合并译文", 2, 1);
        assertTrue(rejection.structure.contains("intervalSlots=2 runSlots=2 firstSlot=1 lastSlot=2"));
        assertTrue(rejection.structure.contains("firstGapInlineCode=0"));
        assertTrue(rejection.structure.contains("firstGapOpaque=1"));
        assertTrue(rejection.structure.contains("ChannelMentionContentNode"));
        assertTrue(rejection.structure.contains("lastGapOpaque=0"));
        assertTrue(rejection.structure.contains("lastSourceLfBefore=1"));
        assertFalse(rejection.structure.contains("hidden-name"));
        assertFalse(rejection.structure.contains("private-"));
        assertFalse(rejection.structure.contains("私密合并译文"));
    }

    @Test public void urlIntervalLineCountMapsToGlobalSlotsWithoutAnchorValue() {
        String url = "https://private.invalid/token-secret";
        ContentTree tree = tree(text("before"),
                new LinkContentNode(Arrays.asList(text(url)), new Object()),
                text("private-first"), text("\n"), text("private-second"));
        assertEquals("before " + url + " private-first\nprivate-second", extract(tree));
        ContentNodes.Rejection rejection = lineCount(tree, "之前 " + url + " 私密合并译文", 2, 1);
        assertTrue(rejection.structure.contains("intervalSlots=2 runSlots=2 firstSlot=1 lastSlot=2"));
        assertTrue(rejection.structure.contains("firstGapUrls=1"));
        assertTrue(rejection.structure.contains("lastSourceLfBefore=1"));
        assertFalse(rejection.structure.contains("token-secret"));
        assertFalse(rejection.structure.contains("https://"));
        assertFalse(rejection.structure.contains("private-"));
        assertFalse(rejection.structure.contains("私密合并译文"));
    }

    @Test public void missingParagraphBetweenUrlsCountsOnlyTheNormalizedResponseGap() {
        String first = "https://first.invalid/token-secret", second = "https://second.invalid/private";
        ContentTree tree = tree(text("private-first"), new LinkContentNode(Arrays.asList(text(first)), new Object()),
                text("private-middle"), new LinkContentNode(Arrays.asList(text(second)), new Object()),
                text("private-last"));
        ContentNodes.Rejection missing = rejected(tree, "私密译文 " + first + " \t\r\n " + second + " 尾部",
                ContentNodes.RejectionReason.PARAGRAPH_MISSING);
        assertEquals(1, missing.expected);
        assertEquals(0, missing.actual);
        String structure = missing.structure;
        assertTrue(structure.contains("intervalSlots=1 intervalStart=1 intervalEnd=2"));
        assertTrue(structure.contains("intervalChars=4 intervalNonWhitespace=0 intervalLf=1"));
        assertTrue(structure.contains("leftDelimiter=URL leftSourceSlot=1 rightDelimiter=URL rightSourceSlot=2"));
        assertTrue(structure.contains("firstGapUrls=1"));
        assertFalse(structure.contains("private"));
        assertFalse(structure.contains("https://"));
        assertFalse(structure.contains("token-secret"));
        assertFalse(structure.contains("私密译文"));
    }

    @Test public void emptyGapBeforeReorderedStyleReportsItsOriginalSlotNotItsOutputPosition() {
        String url = "https://private.invalid/secret";
        ContentTree tree = tree(text("before"), new LinkContentNode(Arrays.asList(text(url)), new Object()),
                text("private-middle\n"), new StrongContentNode(Arrays.asList(text("first"))),
                new StrongContentNode(Arrays.asList(text("second"))));
        String structure = rejected(tree, "之前与中间 " + url + "<x2>私密译文</x2><x1>第一</x1>",
                ContentNodes.RejectionReason.PARAGRAPH_MISSING).structure;
        assertTrue(structure.contains("intervalSlots=1 intervalStart=1 intervalEnd=2"));
        assertTrue(structure.contains("intervalChars=0 intervalNonWhitespace=0 intervalLf=0"));
        assertTrue(structure.contains("leftDelimiter=URL leftSourceSlot=1 rightDelimiter=STYLE rightSourceSlot=3"));
        assertFalse(structure.contains("private"));
        assertFalse(structure.contains("私密译文"));
    }

    @Test public void missingTailAfterReorderedStyleUsesFinalBoundaryAndActualLeftSourceSlot() {
        ContentTree tree = tree(new StrongContentNode(Arrays.asList(text("first"))),
                new StrongContentNode(Arrays.asList(text("second"))), text("\nprivate-tail"));
        String structure = rejected(tree, "<x2>第二</x2><x1>第一</x1>",
                ContentNodes.RejectionReason.PARAGRAPH_MISSING).structure;
        assertTrue(structure.contains("intervalSlots=1 intervalStart=2 intervalEnd=3"));
        assertTrue(structure.contains("leftDelimiter=STYLE leftSourceSlot=0 rightDelimiter=FINAL rightSourceSlot=3"));
    }

    @Test public void missingSecondParagraphCountsCodePointsWithoutLoggingTheSurvivingText() {
        String structure = rejected(tree(text("private-first\n\nprivate-second")), "甲 \n\uD840\uDC00",
                ContentNodes.RejectionReason.PARAGRAPH_MISSING).structure;
        assertTrue(structure.contains("intervalChars=4 intervalNonWhitespace=2 intervalLf=1"));
        assertTrue(structure.contains("leftDelimiter=START leftSourceSlot=0 rightDelimiter=FINAL rightSourceSlot=2"));
        assertFalse(structure.contains("private-"));
        assertFalse(structure.contains("甲"));
    }

    @Test public void missingGapNamesCodeAndEmojiWithoutTheirValues() {
        ContentTree tree = tree(new InlineCodeContentNode("private-code"), text("private-middle"),
                new EmojiAnchorTest.CustomEmojiContentNode(42L, ":private_name:"));
        String structure = rejected(tree, "<keep1/>:private_name:",
                ContentNodes.RejectionReason.PARAGRAPH_MISSING).structure;
        assertTrue(structure.contains("leftDelimiter=INLINE_CODE leftSourceSlot=0 rightDelimiter=EMOJI rightSourceSlot=1"));
        assertFalse(structure.contains("private"));
        assertFalse(structure.contains("<keep"));
    }

    @Test public void listLineCountDiagnosticKeepsCapturedListPathDepthAndItemBoundary() {
        BulletListContentNode list = new BulletListContentNode(null, false,
                Arrays.asList(Arrays.asList(text("private-first"), text("\n"), text("private-second"))));
        ContentTree tree = tree(list);
        assertEquals("\n• private-first\nprivate-second", extract(tree));
        ContentNodes.Rejection rejection = lineCount(tree, "• 私密合并译文", 2, 1);
        assertTrue(rejection.structure.contains("firstPath=BulletListContentNode "));
        assertTrue(rejection.structure.contains("lastPath=BulletListContentNode "));
        assertTrue(rejection.structure.contains("firstListDepth=1"));
        assertTrue(rejection.structure.contains("lastListDepth=1"));
        assertTrue(rejection.structure.contains("firstGapListStarts=1"));
        assertTrue(rejection.structure.contains("firstGapItemStarts=1"));
        assertTrue(rejection.structure.contains("lastGapItemStarts=0"));
        assertTrue(rejection.structure.contains("lastSourceLfBefore=1"));
        assertFalse(rejection.structure.contains("private-"));
        assertFalse(rejection.structure.contains("私密合并译文"));
    }

    public static final class UnknownOne { }
    public static final class UnknownTwo { }
    public static final class UnknownThree { }
    public static final class UnknownFour { }
    public static final class UnknownFive { }

    @Test public void gapTypesAreExplicitlyBoundedButCountsAreNotDropped() {
        ContentTree tree = tree(text("private-first"), new UnknownOne(), new UnknownTwo(),
                new UnknownThree(), new UnknownFour(), new UnknownFive(), text("private-second"),
                text("\n"), text("private-third"));
        assertEquals("private-first<keep1/><keep2/><keep3/><keep4/><keep5/>private-second\nprivate-third",
                extract(tree));
        ContentNodes.Rejection rejection = lineCount(tree,
                "第一<keep1/><keep2/><keep3/><keep4/><keep5/>私密合并译文", 2, 1);
        String structure = rejection.structure;
        assertTrue(structure.contains("intervalSlots=2 runSlots=2 firstSlot=1 lastSlot=2"));
        assertTrue(structure.contains("firstGapOpaque=5"));
        assertTrue(structure.contains("firstGapTypesTruncated=true"));
        assertTrue(structure.contains("lastGapOpaque=0"));
        assertTrue(structure.contains("lastGapTypesTruncated=false"));
        assertTrue(structure.contains("UnknownOne"));
        assertFalse(structure.contains("UnknownFive"));
        assertFalse(structure.contains("private-"));
        assertFalse(structure.contains("私密合并译文"));
    }
}
