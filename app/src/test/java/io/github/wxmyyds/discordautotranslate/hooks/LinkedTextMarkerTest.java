package io.github.wxmyyds.discordautotranslate.hooks;

import static org.junit.Assert.*;

import io.github.wxmyyds.discordautotranslate.core.ContentTree;
import io.github.wxmyyds.discordautotranslate.core.GoogleTranslate;
import io.github.wxmyyds.discordautotranslate.core.Http;
import io.github.wxmyyds.discordautotranslate.core.Segments;
import io.github.wxmyyds.discordautotranslate.core.TextExtractor;
import io.github.wxmyyds.discordautotranslate.hooks.ContentNodesTest.*;
import io.github.wxmyyds.discordautotranslate.hooks.EmojiAnchorTest.CustomEmojiContentNode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Natural-language link display text shares exact format-span markers, not URL preservation. */
public class LinkedTextMarkerTest {
    @Before public void setup() { ContentNodeTestProfile.activate(ContentNodesTest.class); }
    @After public void cleanup() { ContentNodeTestProfile.clear(); }
    private static List<Object> list(Object... nodes) { return new ArrayList<>(Arrays.asList(nodes)); }
    private static TextContentNode text(String text) { return new TextContentNode(text); }
    private static LinkContentNode link(Object context, Object... children) { return new LinkContentNode(list(children), context); }
    private static ContentTree tree(Object... nodes) {
        ContentTree tree = ContentTree.compile(list(nodes));
        assertNotNull(tree);
        return tree;
    }
    private static String extract(ContentTree tree) { return TextExtractor.extractTree(tree).text; }
    private static String content(Object node) { return ((TextContentNode) node).getContent(); }
    private static String label(Object node) { return content(((LinkContentNode) node).getContent().get(0)); }
    private static String decodeWeb(String source, String wire) throws Exception {
        Http.ResponseDecoder decoder = new GoogleTranslate.WebRequest(source, "zh-CN").decoder;
        String body = "[[" + org.json.JSONObject.quote(wire) + ",\"en\"]]";
        for (int i = 0; i < body.length(); i++) decoder.accept(body.charAt(i));
        return decoder.finish();
    }
    private static void reject(ContentTree tree, String response, ContentNodes.RejectionReason reason) {
        ContentNodes.Rejection rejection = assertThrows(ContentNodes.Rejection.class,
                () -> ContentNodes.replaceChecked(tree, response));
        assertEquals(reason, rejection.reason);
        assertNull(ContentNodes.replacePlanned(tree, response));
    }

    @Test public void observedRootToLinkLabelSameLineHasExactSpanBoundary() {
        Object context = new Object();
        LinkContentNode link = link(context, text("this guide"));
        ContentTree tree = tree(text("See "), link, text(" now"));
        assertEquals("See <x1>this guide</x1> now", extract(tree));
        assertEquals(3, tree.segmentCount);
        assertTrue(tree.events.get(1).styled);
        List<Object> out = ContentNodes.replaceChecked(tree, "参阅 <x1>本指南</x1> 现在");
        assertEquals("参阅 ", content(out.get(0)));
        assertEquals("本指南", label(out.get(1)));
        assertSame(context, ((LinkContentNode) out.get(1)).component2());
        assertEquals(" 现在", content(out.get(2)));
        assertEquals("参阅 <x1>本指南</x1> 现在", extract(ContentTree.compile(out)));
        assertEquals("this guide", label(link));
        reject(tree, "参阅 本指南 现在", ContentNodes.RejectionReason.STYLE_OPEN);
    }

    @Test public void inlineCodeBeforePlainAndLinkLabelKeepsSingleTokenChain() {
        InlineCodeContentNode code = new InlineCodeContentNode("private");
        ContentTree tree = tree(text("Run"), code, text("See"), link(new Object(), text("guide")), text("Now"));
        assertEquals("Run<keep1/>See<x1>guide</x1>Now", extract(tree));
        List<Object> out = ContentNodes.replaceChecked(tree, "运行<keep1/>参阅<x1>指南</x1>现在");
        assertSame(code, out.get(1));
        assertEquals("参阅", content(out.get(2)));
        assertEquals("指南", label(out.get(3)));
        assertEquals("现在", content(out.get(4)));
    }

    @Test public void webKeepsSeventhStyleBoundToItsLinkBetweenCodeAndTimestamp() throws Exception {
        Object context = new Object(), timestamp = new Object();
        InlineCodeContentNode code = new InlineCodeContentNode("private");
        LinkContentNode original = link(context, text("label"));
        List<Object> nodes = list(text("Compare "));
        for (String word : new String[]{"one", "two", "three", "four", "five", "six"}) {
            nodes.add(new StrongContentNode(list(text(word))));
            nodes.add(text(", "));
        }
        nodes.addAll(list(code, text(", a "), original, text(", and a timestamp "), timestamp, text(" here.")));
        ContentTree tree = tree(nodes.toArray());
        String source = extract(tree);
        assertTrue(source.contains("<keep1/>, a <x7>label</x7>, and a timestamp <keep2/>"));
        String wire = "比较 <span1> 一 </span1>、<span2> 二 </span2>、<span3> 三 </span3>、"
                + "<span4> 四 </span4>、<span5> 五 </span5>、<span6> 六 </span6>、"
                + "<span k=\"1\"></span>、<span7> 标签 </span7> 和时间戳 <span k=\"2\"></span>。";
        String translated = decodeWeb(source, wire);
        assertNull(Segments.plainTextViolation(translated, source));
        List<Object> out = ContentNodes.replaceChecked(tree, translated);
        LinkContentNode rebuilt = (LinkContentNode) out.get(nodes.indexOf(original));
        assertEquals("标签", label(rebuilt));
        assertSame(context, rebuilt.component2());
        assertSame(code, out.get(nodes.indexOf(code)));
        assertSame(timestamp, out.get(nodes.indexOf(timestamp)));
        assertEquals("label", label(original));
    }

    @Test public void sharedLinkInstancesAreMarkedByOccurrenceNotIdentity() {
        Object context = new Object();
        LinkContentNode shared = link(context, text("guide"));
        ContentTree tree = tree(shared, shared);
        assertEquals("<x1>guide</x1><x2>guide</x2>", extract(tree));
        List<Object> out = ContentNodes.replaceChecked(tree, "<x1>指南一</x1><x2>指南二</x2>");
        assertEquals("指南一", label(out.get(0)));
        assertEquals("指南二", label(out.get(1)));
        assertSame(context, ((LinkContentNode) out.get(0)).component2());
        assertSame(context, ((LinkContentNode) out.get(1)).component2());
    }

    @Test public void multipleTextChunksInsideLinkHaveOneMarkerPerSlot() {
        ContentTree tree = tree(link(new Object(), text("First"), text("Second\n\nThird")));
        assertEquals("<x1>First</x1><x2>Second</x2>\n\n<x3>Third</x3>", extract(tree));
        List<Object> out = ContentNodes.replaceChecked(tree, "<x1>第一</x1><x2>第二</x2>\n\n<x3>第三</x3>");
        LinkContentNode rebuilt = (LinkContentNode) out.get(0);
        assertEquals("第一", content(rebuilt.getContent().get(0)));
        assertEquals("第二\n\n第三", content(rebuilt.getContent().get(1)));
    }

    @Test public void nestedStylesDoNotCreateNestedOrDuplicateMarkers() {
        ContentTree tree = tree(new StrongContentNode(list(text("Title "),
                link(new Object(), new EmphasisContentNode(list(text("guide")))), text(" end"))));
        assertEquals("<x1>Title</x1> <x2>guide</x2> <x3>end</x3>", extract(tree));
        List<Object> out = ContentNodes.replaceChecked(tree, "<x1>标题</x1> <x2>指南</x2> <x3>结尾</x3>");
        StrongContentNode strong = (StrongContentNode) out.get(0);
        LinkContentNode rebuilt = (LinkContentNode) strong.getContent().get(1);
        assertEquals("指南", content(((EmphasisContentNode) rebuilt.getContent().get(0)).getContent().get(0)));
    }

    @Test public void urlChunkWithinLabelRemainsAnchorBetweenFlatSpanMarkers() {
        String url = "https://example.invalid/ExactId";
        ContentTree tree = tree(link(new Object(), text("First\n\n" + url + "\n\nLast")));
        assertEquals("<x1>First</x1>\n\n" + url + "\n\n<x2>Last</x2>", extract(tree));
        List<Object> out = ContentNodes.replaceChecked(tree,
                "<x1>第一</x1>\n\n" + url + "\n\n<x2>最后</x2>");
        assertEquals("第一\n\n" + url + "\n\n最后", label(out.get(0)));
    }

    @Test public void linkAroundStyledChildrenKeepsOneMarkerPerTextChunk() {
        Object context = new Object();
        ContentTree tree = tree(link(context, new StrongContentNode(list(text("Bold"))), text(" Tail")));
        assertEquals("<x1>Bold</x1> <x2>Tail</x2>", extract(tree));
        List<Object> out = ContentNodes.replaceChecked(tree, "<x1>加粗</x1> <x2>尾部</x2>");
        LinkContentNode rebuilt = (LinkContentNode) out.get(0);
        assertSame(context, rebuilt.component2());
        assertEquals("加粗", content(((StrongContentNode) rebuilt.getContent().get(0)).getContent().get(0)));
        assertEquals(" 尾部", content(rebuilt.getContent().get(1)));
    }

    @Test public void bareUrlLinksStillHaveNoTextMarkersAndRetainOriginalIdentity() {
        String url = "https://example.invalid/ExactId";
        LinkContentNode link = link(new Object(), text(url));
        ContentTree tree = tree(text("Before"), link, text("After"));
        assertEquals("Before " + url + " After", extract(tree));
        assertEquals(ContentTree.Kind.URL, tree.root.children.get(1).kind);
        assertEquals(2, tree.segmentCount);
        List<Object> out = ContentNodes.replaceChecked(tree, "之前 " + url + " 之后");
        assertSame(link, out.get(1));
    }

    @Test public void repeatedBoldNumbersBeforeStandaloneUrlKeepStyleAndLink() throws Exception {
        String sourceText = String.join(" - ", Collections.nCopies(5, "Rate 1.5 , Speed 2.0 , Capacity 2048"));
        String translatedText = String.join(" - ", Collections.nCopies(5, "比率 1.5、速度 2.0、容量 2048"));
        String url = "https://example.org/details";
        LinkContentNode originalLink = link(new Object(), text(url));
        ContentTree tree = tree(new StrongContentNode(list(text(sourceText))), text("\n"), originalLink);
        String source = extract(tree);
        assertEquals("<x1>" + sourceText + "</x1>\n " + url + " ", source);

        String wire = "<span1> " + translatedText + " </span1>\n <span k=\"1000000\"></span>";
        String translated = decodeWeb(source, wire);
        assertEquals("<x1>" + translatedText + "</x1>\n " + url, translated);
        assertNull(Segments.plainTextViolation(translated, source));
        List<Object> out = ContentNodes.replaceChecked(tree, translated);
        assertEquals(translatedText, content(((StrongContentNode) out.get(0)).getContent().get(0)));
        assertEquals("\n", content(out.get(1)));
        assertSame(originalLink, out.get(2));
    }

    @Test public void labelWithEmojiAndInlineCodePreservesNativeChildren() throws Exception {
        CustomEmojiContentNode emoji = new CustomEmojiContentNode(":party:");
        InlineCodeContentNode code = new InlineCodeContentNode("private");
        ContentTree tree = tree(link(new Object(), text("First"), emoji, code, text("Last")));
        assertEquals("<x1>First</x1><keep1/><keep2/><x2>Last</x2>", extract(tree));
        String translated = decodeWeb(extract(tree), "<span1> 第一 </span1><span k=\"1\"></span>"
                + "<span k=\"2\"></span><span2> 最后 </span2>");
        assertEquals("<x1>第一</x1><keep1/><keep2/><x2>最后</x2>", translated);
        assertNull(Segments.plainTextViolation(translated, extract(tree)));
        List<Object> out = ContentNodes.replaceChecked(tree, translated);
        LinkContentNode rebuilt = (LinkContentNode) out.get(0);
        assertSame(emoji, rebuilt.getContent().get(1));
        assertSame(code, rebuilt.getContent().get(2));
        assertEquals("最后", content(rebuilt.getContent().get(3)));
    }

    @Test public void emptyLinkHasNoTokenAndRightPlainTextGetsExactMarker() {
        TextContentNode first = text("First");
        TextContentNode last = text("Last");
        LinkContentNode empty = link(new Object());
        ContentTree tree = tree(first, empty, last);
        assertEquals("First<x1>Last</x1>", extract(tree));
        assertEquals(2, tree.segmentCount);
        assertEquals(2, tree.events.size());
        assertFalse(tree.events.get(0).styled);
        assertTrue(tree.events.get(1).styled);
        List<Object> out = ContentNodes.replaceChecked(tree, "第一<x1>最后</x1>");
        assertEquals("第一", content(out.get(0)));
        assertSame(empty, out.get(1));
        assertEquals("最后", content(out.get(2)));
        assertEquals("第一<x1>最后</x1>", extract(ContentTree.compile(out)));
        assertEquals("First", first.getContent());
        assertEquals("Last", last.getContent());
        reject(tree, "第一\n最后", ContentNodes.RejectionReason.STYLE_OPEN);
    }

    @Test public void labelMarkerDamageRemainsWholeTreeRejection() {
        ContentTree tree = tree(text("See "), link(new Object(), text("guide")));
        reject(tree, "参阅<x2>指南</x2>", ContentNodes.RejectionReason.STYLE_OPEN);
        reject(tree, "参阅<x1>指南", ContentNodes.RejectionReason.STYLE_CLOSE);
        reject(tree, "参阅<x1></x1>", ContentNodes.RejectionReason.STYLE_EMPTY);
    }

    @Test public void unexpectedNestedStyleTagsCannotLeakIntoLinkedText() {
        ContentTree tree = tree(text("See "), link(new Object(), text("guide")), text(" now"));
        String source = "See <x1>guide</x1> now";
        assertEquals(source, extract(tree));
        for (String response : new String[]{
                "参阅 <x1>本<x2>指南</x2></x1> 现在",
                "参阅 <x1>本<x2>指南</x1> 现在",
                "参阅 <x1>本</x2>指南</x1> 现在",
                "参阅 <x1>本<x1>指南</x1></x1> 现在",
                "参阅 <x1>本<x9/>指南</x1> 现在",
                "参阅 <x1>本<x指南</x1> 现在"
        }) {
            assertNull(response, ContentNodes.replacePlanned(tree, response));
            assertEquals(source, extract(tree));
        }
        List<Object> out = ContentNodes.replaceChecked(tree, "参阅 <x1>本指南</x1> 现在");
        assertEquals("本指南", label(out.get(1)));
        assertEquals("参阅 <x1>本指南</x1> 现在", extract(ContentTree.compile(out)));
    }

    @Test public void sameLinePermutationRebuildsSiblingsInTranslationOrderWithTheirOwnMetadata() {
        Object context = new Object();
        LinkContentNode first = link(context, text("first"));
        StrongContentNode second = new StrongContentNode(list(text("second")));
        List<Object> children = list(text("See "), first, text(" and "), second, text(" now"));
        ContentTree tree = tree(new ParagraphContentNode(children));
        String reply = "参阅 <x2>第二</x2> 和 <x1>第一</x1> 现在";
        List<Object> out = ContentNodes.replaceChecked(tree, reply);
        List<Object> reordered = ((ParagraphContentNode) out.get(0)).getContent();
        assertEquals("第二", content(((StrongContentNode) reordered.get(1)).getContent().get(0)));
        assertEquals("第一", label(reordered.get(3)));
        assertSame(context, ((LinkContentNode) reordered.get(3)).component2());
        // A fresh capture assigns new ids by occurrence, not by the previous translation's ids.
        assertEquals("参阅 <x1>第二</x1> 和 <x2>第一</x2> 现在", extract(ContentTree.compile(out)));
        assertSame(first, children.get(1));
        assertSame(second, children.get(3));
        assertEquals("See <x1>first</x1> and <x2>second</x2> now", extract(tree));
    }

    @Test public void threeWayCycleAndPlainSlotMovementFollowTheOutputRatherThanSourceOrder() throws Exception {
        Object context = new Object();
        ContentTree tree = tree(text("Read"), link(context, text("one")), text("and"),
                new StrongContentNode(list(text("two"))), text("then"),
                new EmphasisContentNode(list(text("three"))));
        String wire = "<span2> 乙 </span2>和<span3>丙</span3>之后参阅<span1>甲</span1>。";
        String translated = decodeWeb(extract(tree), wire);
        assertNull(Segments.plainTextViolation(translated, extract(tree)));
        List<Object> out = ContentNodes.replaceChecked(tree, translated);
        assertEquals("乙", content(((StrongContentNode) out.get(0)).getContent().get(0)));
        assertEquals("和", content(out.get(1)));
        assertEquals("丙", content(((EmphasisContentNode) out.get(2)).getContent().get(0)));
        assertEquals("之后参阅", content(out.get(3)));
        assertEquals("甲", label(out.get(4)));
        assertSame(context, ((LinkContentNode) out.get(4)).component2());
        assertEquals("。", content(out.get(5)));
        assertEquals("Read<x1>one</x1>and<x2>two</x2>then<x3>three</x3>", extract(tree));
    }

    @Test public void movedPlainTextUsesItsNewSideOfTheStyleForSpacing() {
        ContentTree source = tree(text("Before "), link(new Object(), text("guide")));
        List<Object> out = ContentNodes.replaceChecked(source, "<x1>Guide</x1> first");
        assertEquals("Guide", label(out.get(0)));
        assertEquals(" first", content(out.get(1)));
        assertEquals("Before <x1>guide</x1>", extract(source));
    }

    @Test public void ideographicSpaceCannotReplaceMissingPlainText() {
        ContentTree tree = tree(text("Never "), new StrongContentNode(list(text("delete"))),
                text(" "), link(new Object(), text("files")));
        assertEquals("Never <x1>delete</x1> <x2>files</x2>", extract(tree));
        reject(tree, "<x1>删除</x1>\u3000<x2>文件</x2>", ContentNodes.RejectionReason.PARAGRAPH_MISSING);
        reject(tree(text("Before"), new InlineCodeContentNode("native"), text("After")),
                "\u3000<keep1/>之后", ContentNodes.RejectionReason.PARAGRAPH_MISSING);
    }

    @Test public void movedNestedStylesKeepOneWordSeparatorAndTheirLinkContext() {
        Object context = new Object();
        ContentTree tree = tree(link(context, new StrongContentNode(list(text("red"))), text(" car")));
        assertEquals("<x1>red</x1> <x2>car</x2>", extract(tree));
        List<Object> out = ContentNodes.replaceChecked(tree, "<x2>coche</x2> <x1>rojo</x1>");
        LinkContentNode rebuilt = (LinkContentNode) out.get(0);
        assertSame(context, rebuilt.component2());
        assertEquals("coche ", content(rebuilt.getContent().get(0)));
        assertEquals("rojo", content(((StrongContentNode) rebuilt.getContent().get(1)).getContent().get(0)));
        assertEquals("<x1>coche</x1> <x2>rojo</x2>", extract(ContentTree.compile(out)));
        assertEquals("<x1>red</x1> <x2>car</x2>", extract(tree));
    }

    @Test public void movedPlainSlotDoesNotDuplicateAStandaloneSpace() {
        TextContentNode space = text(" ");
        ContentTree tree = tree(new StrongContentNode(list(text("red"))), space, text("car"));
        List<Object> out = ContentNodes.replaceChecked(tree, "coche <x1>rojo</x1>");
        assertEquals("coche", content(out.get(0)));
        assertSame(space, out.get(1));
        assertEquals("coche <x1>rojo</x1>", extract(ContentTree.compile(out)));
    }

    @Test public void multiSlotLinkDoesNotClaimAnAdjacentSiblingsMovedPlainGap() {
        Object context = new Object();
        ContentTree tree = tree(link(context, text("Read "), new StrongContentNode(list(text("now:")))),
                new StrongContentNode(list(text("red"))), text(" car"));
        assertEquals("<x1>Read</x1> <x2>now:</x2><x3>red</x3> car", extract(tree));
        String reply = "<x1>Lee</x1> <x2>ahora:</x2> coche <x3>rojo</x3>";
        List<Object> out = ContentNodes.replaceChecked(tree, reply);
        assertSame(context, ((LinkContentNode) out.get(0)).component2());
        assertEquals(" coche ", content(out.get(1)));
        assertEquals(reply, extract(ContentTree.compile(out)));
        assertNull(ContentNodes.replacePlanned(tree, reply + " extra"));
        assertNull(ContentNodes.replacePlanned(tree,
                "<x1>Lee</x1> <x3>rojo</x3> coche <x2>ahora:</x2>"));
    }

    @Test public void movedPlainAtItemStartKeepsSpacingButNeverTakesTheBulletOrLineBreak() {
        List<Object> item = list(new StrongContentNode(list(text("red"))), text(" car"));
        ContentTree tree = tree(new BulletListContentNode(3L, true, Arrays.asList(item, item)));
        assertEquals("\n• <x1>red</x1> car\n• <x2>red</x2> car", extract(tree));
        List<Object> out = ContentNodes.replaceChecked(tree, "3. coche <x1>rojo</x1>\n4. auto <x2>rojo</x2>");
        BulletListContentNode rebuilt = (BulletListContentNode) out.get(0);
        assertEquals(Long.valueOf(3L), rebuilt.component1());
        assertTrue(rebuilt.component2());
        assertEquals("coche ", content(rebuilt.getItems().get(0).get(0)));
        assertEquals("auto ", content(rebuilt.getItems().get(1).get(0)));
        assertEquals("\n• coche <x1>rojo</x1>\n• auto <x2>rojo</x2>", extract(ContentTree.compile(out)));
        assertNull(ContentNodes.replacePlanned(tree, "• coche <x1>rojo</x1>\n• auto\n<x2>rojo</x2>"));
        assertNull(ContentNodes.replacePlanned(tree, "• coche <x1>rojo</x1>\n\n• auto <x2>rojo</x2>"));
    }

    @Test public void movedPlainAtItemEndCannotTakeTheNextItemsLineBreak() {
        ContentTree tree = tree(new BulletListContentNode(null, false, Arrays.asList(
                list(text("Read "), link(new Object(), text("guide"))),
                list(new StrongContentNode(list(text("Next")))))));
        List<Object> out = ContentNodes.replaceChecked(tree, "• <x1>Guía</x1> primero\n• <x2>Luego</x2>");
        assertEquals("\n• <x1>Guía</x1> primero\n• <x2>Luego</x2>", extract(ContentTree.compile(out)));
        assertNull(ContentNodes.replacePlanned(tree, "• <x1>Guía</x1> pri\nmero\n• <x2>Luego</x2>"));
    }

    @Test public void sharedLinksAndWhitespaceRemainOccurrenceBased() {
        LinkContentNode shared = link(new Object(), text("same"));
        TextContentNode space = text(" ");
        ContentTree source = tree(shared, space, shared);
        List<Object> out = ContentNodes.replaceChecked(source, "<x2>二</x2> <x1>一</x1>");
        assertEquals("二", label(out.get(0)));
        assertSame(space, out.get(1));
        assertEquals("一", label(out.get(2)));
        assertEquals("same", label(shared));
    }

    @Test public void siblingPermutationCannotBorrowAnotherBlockLineOrAnchorInterval() {
        LinkContentNode a = link(new Object(), text("A"));
        StrongContentNode b = new StrongContentNode(list(text("B")));
        String swapped = "<x2>乙</x2><x1>甲</x1>";
        assertNull(ContentNodes.replacePlanned(tree(new ParagraphContentNode(list(a)),
                new ParagraphContentNode(list(b))), swapped));
        assertNull(ContentNodes.replacePlanned(tree(a, text("\n"), b), "<x2>乙</x2>\n<x1>甲</x1>"));
        assertNull(ContentNodes.replacePlanned(tree(a, b), "<x2>乙</x2>\n<x1>甲</x1>"));
        assertNull(ContentNodes.replacePlanned(tree(a, new InlineCodeContentNode("hidden"), b),
                "<x2>乙</x2><keep1/><x1>甲</x1>"));
        assertNull(ContentNodes.replacePlanned(tree(a, new CustomEmojiContentNode(":a:"), b),
                "<x2>乙</x2><keep1/><x1>甲</x1>"));
        assertNull(ContentNodes.replacePlanned(tree(a, link(new Object(), text("https://example.org")), b),
                "<x2>乙</x2>https://example.org<x1>甲</x1>"));
        assertNull(ContentNodes.replacePlanned(tree(a, text("and"), b), swapped));
        assertNull(ContentNodes.replacePlanned(tree(a, b), "extra" + swapped));
        assertNull(ContentNodes.replacePlanned(tree(a, b), "<x2>乙\n丙</x2><x1>甲</x1>"));
    }

    @Test public void listPrefixStaysAtItemStartWhenTheFirstStyleMoves() {
        LinkContentNode a = link(new Object(), text("A"));
        StrongContentNode b = new StrongContentNode(list(text("B")));
        ContentTree source = tree(new BulletListContentNode(3L, true, Arrays.asList(
                list(a, text("and"), b), list(a))));
        List<Object> out = ContentNodes.replaceChecked(source,
                "3. <x2>乙</x2>和<x1>甲</x1>\n4. <x3>另一项</x3>");
        BulletListContentNode rebuilt = (BulletListContentNode) out.get(0);
        assertEquals(Long.valueOf(3L), rebuilt.component1());
        assertEquals("甲", label(rebuilt.getItems().get(0).get(2)));
        assertEquals("另一项", label(rebuilt.getItems().get(1).get(0)));
        assertNull(ContentNodes.replacePlanned(source,
                "3. <x3>另一项</x3>和<x2>乙</x2>\n4. <x1>甲</x1>"));
    }

    @Test public void completeStyleSequenceRejectsMissingDuplicateExtraAndMalformedTags() {
        ContentTree tree = tree(text("See "), link(new Object(), text("first")), text(" and "),
                new StrongContentNode(list(text("second"))), text(" now"));
        String source = "See <x1>first</x1> and <x2>second</x2> now";
        assertEquals(source, extract(tree));
        String[] invalid = {
                "参阅 第一 和 <x2>第二</x2> 现在",
                "参阅 <x1>第一 和 <x2>第二</x2> 现在",
                "参阅 <x1>第一</x1> 和 第二 现在",
                "参阅 <x1>第一</x1><x1>重复</x1> 和 <x2>第二</x2> 现在",
                "参阅 <x1>第一</x1></x1> 和 <x2>第二</x2> 现在",
                "参阅 <x1>第一</x1> 和 <x2>第二</x2><x3>额外</x3> 现在",
                "参阅 <x9>额外</x9><x1>第一</x1> 和 <x2>第二</x2> 现在",
                "参阅 <x1>第一</x1> 和 <x9>额外</x9><x2>第二</x2> 现在",
                "参阅 <x1><x2>第二</x2>第一</x1> 现在",
                "参阅 <x1>第一<x2>第二</x1></x2> 现在",
                "参阅 <x01>第一</x01> 和 <x2>第二</x2> 现在",
                "参阅 <x0>第一</x0> 和 <x2>第二</x2> 现在",
                "参阅 <X1>第一</X1> 和 <x2>第二</x2> 现在",
                "参阅 < x1>第一</ x1> 和 <x2>第二</x2> 现在",
                "参阅 <x1 >第一</x1> 和 <x2>第二</x2> 现在",
                "参阅 <x1/>第一</x1> 和 <x2>第二</x2> 现在",
                "参阅 <x1 attr='bad'>第一</x1> 和 <x2>第二</x2> 现在",
                "参阅 <x1>第一</x1 > 和 <x2>第二</x2> 现在",
                "参阅 <x1>第一</x1> 和 <x2>第二</x2> 现在<x3",
                "参阅 <x1>第一</x1> 和 <x2>第二</x2> 现在</x",
                "参阅 <x1>第一</x1> 和 <x2>第二</x2> 现在<x3/>"
        };
        for (String response : invalid) {
            assertNull(response, ContentNodes.replacePlanned(tree, response));
            assertEquals(source, extract(tree));
        }
        String valid = "参阅 <x1>第一</x1> 和 <x2>第二</x2> 现在";
        List<Object> out = ContentNodes.replaceChecked(tree, valid);
        assertEquals(valid, extract(ContentTree.compile(out)));
        assertEquals("第一", label(out.get(1)));
        assertEquals("第二", content(((StrongContentNode) out.get(3)).getContent().get(0)));
    }

    @Test public void unexpectedStyleTagsAreRejectedWhenThePlanHasNoStyledSlots() {
        ContentTree tree = tree(text("Plain text"));
        assertEquals("Plain text", extract(tree));
        for (String response : new String[]{
                "普通<x1>文本</x1>", "普通<x2>文本</x2>", "普通</x1>文本",
                "普通<x1/>", "普通<x1", "普通</x", "普通<X1>文本</X1>",
                "普通< x1>文本</ x1>", "普通<x0>文本</x0>", "普通<x01>文本</x01>"
        }) {
            assertNull(response, ContentNodes.replacePlanned(tree, response));
            assertEquals("Plain text", extract(tree));
        }
        assertEquals("普通文本", content(ContentNodes.replaceChecked(tree, "普通文本").get(0)));
    }

    @Test public void ordinaryXmlTagNamesAreNotReservedStyleMarkers() {
        ContentTree tree = tree(text("Use <xml> tags and <xylophone> names"));
        String translated = "使用 <xml> 标签和 <xylophone> 名称";
        assertEquals(translated, content(ContentNodes.replaceChecked(tree, translated).get(0)));
    }

    @Test public void headingBoundaryPrecedesLabelMarkerWithoutNativeNewlineInsertion() {
        HeadingContentNode heading = new HeadingContentNode(list(text("Title")), 2);
        Object context = new Object();
        ContentTree tree = tree(heading, link(context, text("guide")));
        assertEquals("Title\n<x1>guide</x1>", extract(tree));
        List<Object> out = ContentNodes.replaceChecked(tree, "标题\n<x1>指南</x1>");
        assertEquals("标题", content(((HeadingContentNode) out.get(0)).getContent().get(0)));
        assertEquals("指南", label(out.get(1)));
        assertSame(context, ((LinkContentNode) out.get(1)).component2());
        assertEquals(2, out.size());
    }
}
