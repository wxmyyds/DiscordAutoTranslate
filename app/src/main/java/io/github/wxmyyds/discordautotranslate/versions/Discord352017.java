package io.github.wxmyyds.discordautotranslate.versions;

import org.json.JSONException;
import org.json.JSONObject;

/** Exact bindings for Discord Android 352017. */
final class Discord352017 extends DiscordVersion {
    @Override public int versionCode() { return 352017; }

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
                method("com.discord.chat.presentation.message.MessageView", "f", false, "void",
                        "com.discord.chat.bridge.Message",
                        "ga.c",
                        "d9.b",
                        "r9.c",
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
                                .put("loadedClass", "c8.c")
                                .put("messageField", "a")
                                .put("messageIdGetter", "getId")
                                .put("contentField", "b")
                                .put("messageContentGetter", "getContent")
                                .put("editedTimestampGetter", "getEditedTimestamp"))
                        .put("replyPreviewField", "v")
                        .put("replyPreviewBindingField", "P")
                        .put("replyPreviewTextField", "H"));
        d.hook("message.render",
                method("com.discord.chat.presentation.message.view.MessageContentView", "c", true, "void",
                        "com.discord.chat.presentation.message.view.MessageContentView",
                        "m9.f0",
                        "l8.h",
                        "java.lang.String",
                        "boolean",
                        "boolean",
                        "boolean",
                        "boolean",
                        "boolean",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "l10.b",
                        "l10.b",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function2",
                        "l10.d",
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
                        "o8.c",
                        "uh.i",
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
                method("kl.b", "B0", true, "oj.c",
                        "l8.h",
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
                        "l10.b",
                        "l10.b",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function2",
                        "l10.d",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function0",
                        "kotlin.jvm.functions.Function1",
                        "uh.i",
                        "float",
                        "java.lang.Float",
                        "boolean",
                        "int"),
                new JSONObject()
                        .put("contentArgument", 0)
                        .put("contextArgument", 1)
                        .put("messageIdArgument", 2));
    }

    private static void embedHooks(Definitions d) throws JSONException {
        d.hook("embed.bind",
                method("q9.q", "b", false, "void",
                        "m9.f0",
                        "n7.c",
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
                        "ea.n",
                        "ea.n",
                        "cb.i0",
                        "ag.c",
                        "android.view.View$OnLongClickListener",
                        "a50.r",
                        "af.m",
                        "af.m",
                        "k9.g",
                        "af.m",
                        "ea.b",
                        "ea.c",
                        "af.m",
                        "af.m",
                        "af.m",
                        "j8.c",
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

    private static void pollHooks(Definitions d) throws JSONException {
        d.hook("poll.bind",
                method("ea.r0", "v", false, "void",
                        "m9.g0",
                        "ea.n",
                        "ea.n",
                        "k9.l"),
                new JSONObject()
                        .put("enabled", true)
                        .put("textSource", "raw")
                        .put("accessoryArgument", 0)
                        .put("optionsPath", list("h"))
                        .put("messageIdPath", list("e"))
                        .put("textPath", list("g", "b", "a"))
                        .put("hostPath", list("u"))
                        .put("textViewPath", list("u", "P", "w")));
        d.hook("poll.answerBind",
                method("ba.h", "f", false, "void",
                        "k3.k1",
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
                        .put("textBindingClass", "q8.f0")
                        .put("textViewPath", list("v"))
                        .put("imageBindingClass", "q8.d0")
                        .put("imageViewPath", list("i")));
        d.hook("poll.textSet",
                method("android.widget.TextView", "setText", false, "void",
                        "java.lang.CharSequence"),
                new JSONObject().put("enabled", true).put("contentArgument", 0));
        d.hook("poll.accessibilitySet",
                method("android.view.View", "setContentDescription", false, "void",
                        "java.lang.CharSequence"),
                new JSONObject().put("enabled", true).put("contentArgument", 0));
    }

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
                                .put("600274016f47c33dfe810789afd40a81318f4c34", new JSONObject()
                                        .put("markup", 5738)
                                        .put("react", 19)
                                        .put("native", 17)
                                        .put("jsx", 21)
                                        .put("channels", 4855)
                                        .put("post", 13129)
                                        .put("gridHeader", 13131)
                                        .put("listBody", 13152)
                                        .put("preview", 13153)
                                        .put("beginning", 13421)
                                        .put("header", 14046)
                                        .put("shared", 14053))
                                .put("35c3e2d61efe0eba0547251a6e3be9851b983cf0", new JSONObject()
                                        .put("markup", 5770)
                                        .put("react", 19)
                                        .put("native", 17)
                                        .put("jsx", 21)
                                        .put("channels", 4885)
                                        .put("post", 13160)
                                        .put("gridHeader", 13162)
                                        .put("listBody", 13183)
                                        .put("preview", 13184)
                                        .put("beginning", 13452)
                                        .put("header", 14077)
                                        .put("shared", 14084))));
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
                .put("spanClass", "lh.d")
                .put("requiredSuperclass", "android.text.style.ClickableSpan")
                .put("interfaces", list("zf.b"))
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
                .put("StructurableText", "l8.h")
                .put("PrimitiveStructurableText", "l8.e")
                .put("AnnotatedStructurableText", "l8.b")
                .put("TextContentNode", "j7.e5")
                .put("UserOrRoleMentionContentNode", "j7.q5")
                .put("StrongContentNode", "j7.y4")
                .put("LHeadingContentNode", "j7.w0")
                .put("StrikethroughContentNode", "j7.v4")
                .put("InlineCodeContentNode", "j7.t0")
                .put("CodeBlockContentNode", "j7.r")
                .put("SubtextContentNode", "j7.b5")
                .put("LinkContentNode", "j7.c1")
                .put("BulletListContentNode", "j7.i")
                .put("HeadingContentNode", "j7.q0")
                .put("SpoilerContentNode", "j7.m4")
                .put("UnicodeEmojiContentNode", "j7.n5")
                .put("CustomEmojiContentNode", "j7.b0")
                .put("ParagraphContentNode", "j7.g4")
                .put("EmphasisContentNode", "j7.g0")
                .put("BlockQuoteContentNode", "j7.f")
                .put("UnderlineContentNode", "j7.k5")
                .put("NewLineContentNode", "j7.d4")
                .put("LineBreakContentNode", "j7.z0")
                .put("RecyclerViewViewHolder", "k3.k1")
                .put("RecyclerViewLayoutParams", "k3.u0")
                .put("RecyclerViewAdapter", "k3.m0")
                .put("RecyclerViewAdapterObservable", "k3.n0")
                .put("MessageContentViewHolder", "ea.p0")
                .put("Message", "com.discord.chat.bridge.Message")
                .put("GuildId", "com.discord.primitives.GuildId")
                .put("Embed", "n7.c")
                .put("EmbedField", "n7.o")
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
                                "j7.x3",
                                "java.lang.Integer",
                                "e8.c",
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
                        .put("isComputingLayout", "R")
                        .put("consumePendingUpdates", "o")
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
                        .put("layoutSuppressed", "U")
                        .put("interceptRequestLayoutDepth", "S"))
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
