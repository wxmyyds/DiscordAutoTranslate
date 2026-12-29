package io.github.wxmyyds.discordautotranslate.versions;

import org.json.JSONException;
import org.json.JSONObject;

/** Exact bindings for Discord Android 359024. */
final class Discord359024 extends DiscordVersion {
    @Override public int versionCode() { return 359024; }

    @Override void define(Definitions d) throws JSONException {
        messageHooks(d);
        embedHooks(d);
        pollHooks(d);
        forumHooks(d);
        d.section("iconClick", iconClick());
        d.section("types", types());
        d.section("nodeConstructors", nodeConstructors());
        d.section("accessors", accessors());
        d.section("fields", fields());
    }

    private static void messageHooks(Definitions d) throws JSONException {
        d.hook("message.bind",
                method("com.discord.chat.presentation.message.MessageView", "d", false, "void",
                        "com.discord.chat.bridge.Message",
                        "dd.d",
                        "zb.b",
                        "nc.c",
                        "kotlin.jvm.functions.Function0",
                        "boolean",
                        "boolean"),
                new JSONObject()
                        .put("modelArgument", 0)
                        .put("messageIdGetter", "getId")
                        .put("contentGetter", "getContent")
                        .put("editedTimestampGetter", "getEditedTimestamp")
                        .put("referencedMessage", new JSONObject()
                                .put("accessor", "getReferencedMessage")
                                .put("loadedClass", "ya.c")
                                .put("messageField", "a")
                                .put("messageIdGetter", "getId")
                                .put("contentField", "b")
                                .put("messageContentGetter", "getContent")
                                .put("editedTimestampGetter", "getEditedTimestamp"))
                        .put("replyPreviewField", "v")
                        .put("replyPreviewBindingField", "T")
                        .put("replyPreviewTextField", "L"));
        d.hook("message.render",
                method("com.discord.chat.presentation.message.view.MessageContentView", "d", true, "void",
                        "com.discord.chat.presentation.message.view.MessageContentView",
                        "ic.h0",
                        "hb.h",
                        "java.lang.String",
                        "boolean",
                        "boolean",
                        "boolean",
                        "boolean",
                        "boolean",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "l50.b",
                        "l50.b",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function2",
                        "l50.d",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function0",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "int",
                        "int",
                        "boolean",
                        "java.lang.String",
                        "java.lang.String",
                        "java.lang.Integer",
                        "kb.c",
                        "el.i",
                        "java.lang.Float",
                        "boolean",
                        "int",
                        "int"),
                new JSONObject()
                        .put("shadowViewGetter", "getShadowView")
                        .put("identitySource", "argument")
                        .put("viewArgument", 0)
                        .put("contentArgument", 2)
                        .put("messageIdArgument", 3));
        d.hook("message.textConversion",
                method("ay.p", "L0", true, "xm.b",
                        "hb.h",
                        "android.content.Context",
                        "java.lang.String",
                        "boolean",
                        "boolean",
                        "boolean",
                        "boolean",
                        "android.text.TextPaint",
                        "boolean",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "l50.b",
                        "l50.b",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function2",
                        "l50.d",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function0",
                        "kotlin.jvm.functions.Function1",
                        "el.i",
                        "float",
                        "java.lang.Float",
                        "boolean",
                        "hd.j",
                        "int"),
                new JSONObject()
                        .put("contentArgument", 0)
                        .put("contextArgument", 1)
                        .put("messageIdArgument", 2));
    }

    private static void embedHooks(Definitions d) throws JSONException {
        d.hook("embed.bind",
                method("mc.s", "b", false, "void",
                        "ic.h0",
                        "ja.c",
                        "long",
                        "java.lang.String",
                        "int",
                        "int",
                        "int",
                        "boolean",
                        "boolean",
                        "boolean",
                        "boolean",
                        "boolean",
                        "boolean",
                        "bd.p",
                        "bd.p",
                        "cg.b",
                        "g2.h",
                        "android.view.View$OnLongClickListener",
                        "a90.r",
                        "ad.i",
                        "ad.i",
                        "gc.h",
                        "ad.i",
                        "bd.b",
                        "bd.c",
                        "ad.i",
                        "ad.i",
                        "ad.i",
                        "fb.c",
                        "double",
                        "boolean",
                        "boolean",
                        "boolean",
                        "boolean"),
                new JSONObject()
                        .put("enabled", true)
                        .put("inputSource", "arguments")
                        .put("modelArgument", 1)
                        .put("messageIdArgument", 3)
                        .put("host", new JSONObject().put("source", "this")));
    }

    // Both the question and answers enter ay.p.L0 before the host writes text or accessibility.
    private static void pollHooks(Definitions d) throws JSONException {
        d.hook("poll.bind",
                method("bd.y0", "v", false, "void",
                        "ic.i0",
                        "bd.p",
                        "bd.p",
                        "fj.c",
                        "gc.l"),
                new JSONObject()
                        .put("enabled", true)
                        .put("textSource", "structured")
                        .put("accessoryArgument", 0)
                        .put("optionsPath", list("h"))
                        .put("messageIdPath", list("e"))
                        .put("textPath", list("g", "b", "a"))
                        .put("hostPath", list("u"))
                        .put("textViewPath", list("u", "T", "w")));
        d.hook("poll.answerBind",
                method("yc.e", "h", false, "void",
                        "androidx.recyclerview.widget.v1",
                        "int"),
                new JSONObject()
                        .put("enabled", true)
                        .put("holderArgument", 0)
                        .put("positionArgument", 1)
                        .put("itemsPath", list("d"))
                        .put("messageIdPath", list("a"))
                        .put("answerIdPath", list("c", "a"))
                        .put("textPath", list("c", "b", "a"))
                        .put("holderBindingPath", list("u"))
                        .put("textBindingClass", "mb.g0")
                        .put("textViewPath", list("v"))
                        .put("imageBindingClass", "mb.e0")
                        .put("imageViewPath", list("i")));
    }

    // Hermes 98: only the verified 359.24 APK bundle. The older OTA directory may survive upgrades.
    private static void forumHooks(Definitions d) throws JSONException {
        d.hook("forum.assets",
                method("com.facebook.react.bridge.JSBundleLoader$Companion$createAssetLoader$1", "loadScript", false, "java.lang.String",
                        "com.facebook.react.bridge.JSBundleLoaderDelegate"),
                new JSONObject()
                        .put("enabled", true)
                        .put("splitMethod", "loadSplitBundleFromFile")
                        .put("contextField", "$context")
                        .put("pathField", "$assetUrl")
                        .put("bundles", new JSONObject()
                                .put("7d3e812b7f90c8e30b72ef913bb3bbd23b636d17", new JSONObject()
                                        .put("markup", 5797)
                                        .put("react", 19)
                                        .put("native", 17)
                                        .put("jsx", 21)
                                        .put("channels", 5093)
                                        .put("post", 12465)
                                        .put("gridHeader", 12467)
                                        .put("listBody", 12490)
                                        .put("preview", 12493)
                                        .put("beginning", 13497)
                                        .put("header", 14743)
                                        .put("shared", 11818))));
        d.hook("forum.file",
                method("com.facebook.react.bridge.JSBundleLoader$Companion$createFileLoader$1", "loadScript", false, "java.lang.String",
                        "com.facebook.react.bridge.JSBundleLoaderDelegate"),
                new JSONObject().put("pathField", "$fileName").put("enabled", true));
        d.hook("forum.request",
                method("com.discord.device.CacheModule", "getItem", false, "void",
                        "java.lang.String",
                        "com.facebook.react.bridge.Promise"),
                new JSONObject()
                        .put("enabled", true)
                        .put("resolveMethod", "resolve")
                        .put("contextMethod", "getReactApplicationContext")
                        .put("emitMethod", "emitDeviceEvent")
                        .put("nativeModule", "NativeCacheModule"));
    }

    private static JSONObject iconClick() throws JSONException {
        return new JSONObject()
                .put("enabled", true)
                .put("protocol", "constructorProxy")
                .put("spanClass", "uk.d")
                .put("requiredSuperclass", "android.text.style.ClickableSpan")
                .put("interfaces", list("jj.b"))
                .put("constructor", new JSONObject()
                        .put("parameterTypes", list(
                                "java.lang.Integer",
                                "java.lang.Integer",
                                "java.lang.Integer",
                                "java.lang.Boolean",
                                "kotlin.jvm.functions.Function1",
                                "kotlin.jvm.functions.Function1",
                                "int"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "null"),
                                new JSONObject().put("kind", "null"),
                                new JSONObject().put("kind", "null"),
                                new JSONObject().put("kind", "null"),
                                new JSONObject().put("kind", "null"),
                                new JSONObject()
                                        .put("kind", "callback")
                                        .put("interface", "kotlin.jvm.functions.Function1")
                                        .put("method", "invoke")
                                        .put("action", "toggleTranslation"),
                                new JSONObject().put("kind", "integer").put("value", 255))));
    }

    private static JSONObject types() throws JSONException {
        return new JSONObject()
                .put("StructurableText", "hb.h")
                .put("PrimitiveStructurableText", "hb.e")
                .put("AnnotatedStructurableText", "hb.b")
                .put("TextContentNode", "fa.g5")
                .put("UserOrRoleMentionContentNode", "fa.s5")
                .put("StrongContentNode", "fa.a5")
                .put("LHeadingContentNode", "fa.z0")
                .put("StrikethroughContentNode", "fa.x4")
                .put("InlineCodeContentNode", "fa.w0")
                .put("CodeBlockContentNode", "fa.t")
                .put("SubtextContentNode", "fa.d5")
                .put("LinkContentNode", "fa.f1")
                .put("BulletListContentNode", "fa.i")
                .put("HeadingContentNode", "fa.t0")
                .put("SpoilerContentNode", "fa.p4")
                .put("UnicodeEmojiContentNode", "fa.p5")
                .put("CustomEmojiContentNode", "fa.d0")
                .put("ParagraphContentNode", "fa.j4")
                .put("EmphasisContentNode", "fa.j0")
                .put("BlockQuoteContentNode", "fa.f")
                .put("UnderlineContentNode", "fa.m5")
                .put("NewLineContentNode", "fa.g4")
                .put("LineBreakContentNode", "fa.c1")
                .put("RecyclerViewViewHolder", "androidx.recyclerview.widget.v1")
                .put("RecyclerViewLayoutParams", "androidx.recyclerview.widget.d1")
                .put("RecyclerViewAdapter", "androidx.recyclerview.widget.r0")
                .put("RecyclerViewAdapterObservable", "androidx.recyclerview.widget.s0")
                .put("MessageContentViewHolder", "bd.w0")
                .put("Message", "com.discord.chat.bridge.Message")
                .put("GuildId", "com.discord.primitives.GuildId")
                .put("Embed", "ja.c")
                .put("EmbedField", "ja.o")
                .put("RecyclerView", "androidx.recyclerview.widget.RecyclerView")
                .put("MessageAccessoriesView", "com.discord.chat.presentation.message.MessageAccessoriesView")
                .put("MessageView", "com.discord.chat.presentation.message.MessageView");
    }

    private static JSONObject nodeConstructors() throws JSONException {
        return new JSONObject()
                .put("StrongContentNode", new JSONObject()
                        .put("parameterTypes", list("int", "java.util.List"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "integer").put("value", 1),
                                new JSONObject().put("kind", "children"))))
                .put("StrikethroughContentNode", new JSONObject()
                        .put("parameterTypes", list("int", "java.util.List"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "integer").put("value", 1),
                                new JSONObject().put("kind", "children"))))
                .put("SubtextContentNode", new JSONObject()
                        .put("parameterTypes", list("int", "java.util.List"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "integer").put("value", 1),
                                new JSONObject().put("kind", "children"))))
                .put("ParagraphContentNode", new JSONObject()
                        .put("parameterTypes", list("int", "java.util.List"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "integer").put("value", 1),
                                new JSONObject().put("kind", "children"))))
                .put("EmphasisContentNode", new JSONObject()
                        .put("parameterTypes", list("int", "java.util.List"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "integer").put("value", 1),
                                new JSONObject().put("kind", "children"))))
                .put("BlockQuoteContentNode", new JSONObject()
                        .put("parameterTypes", list("int", "java.util.List"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "integer").put("value", 1),
                                new JSONObject().put("kind", "children"))))
                .put("UnderlineContentNode", new JSONObject()
                        .put("parameterTypes", list("int", "java.util.List"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "integer").put("value", 1),
                                new JSONObject().put("kind", "children"))))
                .put("LHeadingContentNode", new JSONObject()
                        .put("parameterTypes", list("int", "int", "java.lang.String", "java.util.List"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "integer").put("value", 7),
                                new JSONObject().put("kind", "field").put("name", "a"),
                                new JSONObject().put("kind", "field").put("name", "b"),
                                new JSONObject().put("kind", "children"))))
                .put("LinkContentNode", new JSONObject()
                        .put("parameterTypes", list(
                                "int",
                                "java.util.List",
                                "fa.a4",
                                "java.lang.Integer",
                                "ab.c",
                                "java.lang.Integer",
                                "java.lang.Boolean",
                                "java.lang.Integer",
                                "java.lang.Boolean",
                                "java.lang.String",
                                "boolean"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "integer").put("value", 1023),
                                new JSONObject().put("kind", "children"),
                                new JSONObject().put("kind", "field").put("name", "b"),
                                new JSONObject().put("kind", "field").put("name", "c"),
                                new JSONObject().put("kind", "field").put("name", "d"),
                                new JSONObject().put("kind", "field").put("name", "e"),
                                new JSONObject().put("kind", "field").put("name", "f"),
                                new JSONObject().put("kind", "field").put("name", "g"),
                                new JSONObject().put("kind", "field").put("name", "h"),
                                new JSONObject().put("kind", "field").put("name", "i"),
                                new JSONObject().put("kind", "field").put("name", "j"))))
                .put("BulletListContentNode", new JSONObject()
                        .put("parameterTypes", list("int", "java.lang.Long", "boolean", "java.util.List"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "integer").put("value", 7),
                                new JSONObject().put("kind", "field").put("name", "a"),
                                new JSONObject().put("kind", "field").put("name", "b"),
                                new JSONObject().put("kind", "children"))))
                .put("HeadingContentNode", new JSONObject()
                        .put("parameterTypes", list("java.util.List", "int", "int"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "children"),
                                new JSONObject().put("kind", "integer").put("value", 3),
                                new JSONObject().put("kind", "field").put("name", "a"))))
                .put("SpoilerContentNode", new JSONObject()
                        .put("parameterTypes", list(
                                "int",
                                "java.util.List",
                                "java.lang.Integer",
                                "java.lang.String",
                                "java.lang.String"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "integer").put("value", 15),
                                new JSONObject().put("kind", "children"),
                                new JSONObject().put("kind", "field").put("name", "b"),
                                new JSONObject().put("kind", "field").put("name", "c"),
                                new JSONObject().put("kind", "field").put("name", "d"))));
    }

    private static JSONObject accessors() throws JSONException {
        return new JSONObject()
                .put("Message", new JSONObject()
                        .put("getId", "getId-3Eiw7ao")
                        .put("getChannelId", "getChannelId-o4g7jtM")
                        .put("getGuildId", "getGuildId-qOKuAAo"))
                .put("GuildId", new JSONObject().put("asString", "toString"))
                .put("RecyclerViewViewHolder", new JSONObject()
                        .put("getBindingAdapterPosition", "f")
                        .put("getAbsoluteAdapterPosition", "e"))
                .put("RecyclerViewAdapterObservable", new JSONObject().put("notifyItemChanged", "d"))
                .put("RecyclerView", new JSONObject()
                        .put("isComputingLayout", "H0")
                        .put("consumePendingUpdates", "F")
                        .put("getAdapter", "getAdapter")
                        .put("getChildCount", "getChildCount")
                        .put("getChildAt", "getChildAt"));
    }

    private static JSONObject fields() throws JSONException {
        return new JSONObject()
                .put("Embed", new JSONObject()
                        .put("getDescription", "j")
                        .put("getTitle", "f")
                        .put("getFields", "g"))
                .put("EmbedField", new JSONObject().put("getName", "c").put("getValue", "d"))
                .put("RecyclerViewViewHolder", new JSONObject()
                        .put("itemView", "a")
                        .put("bindingAdapter", "s")
                        .put("recyclerView", "r"))
                .put("RecyclerViewLayoutParams", new JSONObject().put("viewHolder", "d"))
                .put("RecyclerViewAdapter", new JSONObject().put("observable", "a"))
                .put("RecyclerView", new JSONObject()
                        .put("layoutSuppressed", "d0")
                        .put("interceptRequestLayoutDepth", "b0"))
                .put("MessageContentViewHolder", new JSONObject().put("bindCache", "v"))
                .put("PrimitiveStructurableText", new JSONObject().put("getContent", "a"))
                .put("AnnotatedStructurableText", new JSONObject().put("getContent", "a"))
                .put("TextContentNode", new JSONObject().put("getContent", "a"))
                .put("StrongContentNode", new JSONObject().put("getContent", "a"))
                .put("LHeadingContentNode", new JSONObject().put("getContent", "c"))
                .put("StrikethroughContentNode", new JSONObject().put("getContent", "a"))
                .put("SubtextContentNode", new JSONObject().put("getContent", "a"))
                .put("LinkContentNode", new JSONObject().put("getContent", "a"))
                .put("BulletListContentNode", new JSONObject().put("getItems", "c"))
                .put("HeadingContentNode", new JSONObject().put("getContent", "b"))
                .put("SpoilerContentNode", new JSONObject().put("getContent", "a"))
                .put("UnicodeEmojiContentNode", new JSONObject().put("getEmojiAnchor", "c"))
                .put("CustomEmojiContentNode", new JSONObject().put("getAlt", "c"))
                .put("ParagraphContentNode", new JSONObject().put("getContent", "a"))
                .put("EmphasisContentNode", new JSONObject().put("getContent", "a"))
                .put("BlockQuoteContentNode", new JSONObject().put("getContent", "a"))
                .put("UnderlineContentNode", new JSONObject().put("getContent", "a"));
    }
}
