package io.github.wxmyyds.discordautotranslate.versions;

import org.json.JSONException;
import org.json.JSONObject;

/** Exact bindings for Discord Android 340013. */
final class Discord340013 extends DiscordVersion {
    @Override public int versionCode() { return 340013; }

    @Override void define(Definitions d) throws JSONException {
        messageHooks(d);
        embedHooks(d);
        pollHooks(d);
        forumHooks(d);
        d.section("iconClick", iconClick());
        d.section("members", members());
        d.section("accessors", accessors());
        d.section("fields", fields());
        d.section("types", types());
    }

    private static void messageHooks(Definitions d) throws JSONException {
        d.hook("message.bind",
                method("com.discord.chat.presentation.message.MessageView", "setMessage", false, "void",
                        "com.discord.chat.bridge.Message",
                        "com.discord.chat.presentation.root.MessageContext",
                        "com.discord.chat.presentation.events.ChatEventHandler",
                        "com.discord.chat.presentation.message.view.botuikit.ComponentProvider",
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
                                .put("loadedClass", "com.discord.chat.bridge.referencedmessage.LoadedReferencedMessage")
                                .put("messageField", "message")
                                .put("messageIdGetter", "getId")
                                .put("contentField", "systemContent")
                                .put("messageContentGetter", "getContent")
                                .put("editedTimestampGetter", "getEditedTimestamp"))
                        .put("replyPreviewField", "replyPreview")
                        .put("replyPreviewBindingField", "binding")
                        .put("replyPreviewTextField", "replyText"));
        d.hook("message.render",
                method("com.discord.chat.presentation.message.view.MessageContentView", "setMessageContent-hYrISQc", false, "void",
                        "com.discord.chat.presentation.message.messagepart.MessageMargins",
                        "com.discord.chat.bridge.structurabletext.StructurableText",
                        "java.lang.String",
                        "boolean",
                        "boolean",
                        "boolean",
                        "boolean",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function3",
                        "kotlin.jvm.functions.Function4",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function2",
                        "kotlin.jvm.functions.Function6",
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
                        "com.discord.chat.bridge.truncation.Truncation",
                        "com.discord.theme.DiscordThemeObject",
                        "java.lang.Float",
                        "boolean"),
                new JSONObject()
                        .put("shadowViewGetter", "getShadowView")
                        .put("identitySource", "argument")
                        .put("contentArgument", 1)
                        .put("messageIdArgument", 2));
        d.hook("message.textConversion",
                method("com.discord.chat.presentation.textutils.TextUtilsKt", "toSpannable", true, "com.facebook.drawee.span.DraweeSpanStringBuilder",
                        "com.discord.chat.bridge.structurabletext.StructurableText",
                        "android.content.Context",
                        "java.lang.String",
                        "boolean",
                        "boolean",
                        "boolean",
                        "boolean",
                        "android.graphics.Paint",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function3",
                        "kotlin.jvm.functions.Function4",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function2",
                        "kotlin.jvm.functions.Function6",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function1",
                        "kotlin.jvm.functions.Function0",
                        "kotlin.jvm.functions.Function1",
                        "boolean",
                        "com.discord.theme.DiscordThemeObject",
                        "float",
                        "java.lang.Float",
                        "boolean"),
                new JSONObject()
                        .put("contentArgument", 0)
                        .put("contextArgument", 1)
                        .put("messageIdArgument", 2));
    }

    private static void embedHooks(Definitions d) throws JSONException {
        d.hook("embed.bind",
                method("com.discord.chat.presentation.message.viewholder.EmbedViewHolder", "bind", false, "void",
                        "com.discord.chat.presentation.events.ChatEventHandler",
                        "com.discord.chat.presentation.message.messagepart.EmbedMessageAccessory",
                        "int",
                        "int",
                        "kotlin.jvm.functions.Function0",
                        "com.discord.chat.bridge.spoiler.SpoilerConfig",
                        "kotlin.jvm.functions.Function2",
                        "android.view.View$OnLongClickListener",
                        "double"),
                new JSONObject()
                        .put("enabled", true)
                        .put("inputSource", "accessory")
                        .put("accessoryArgument", 1)
                        .put("host", new JSONObject().put("source", "field").put("field", "itemView")));
    }

    private static void pollHooks(Definitions d) throws JSONException {
        d.hook("poll.bind",
                method("com.discord.chat.presentation.message.viewholder.PollViewHolder", "bind", false, "void",
                        "com.discord.chat.presentation.message.messagepart.PollMessageAccessory",
                        "kotlin.jvm.functions.Function3",
                        "kotlin.jvm.functions.Function3",
                        "kotlin.jvm.functions.Function8"),
                new JSONObject()
                        .put("enabled", true)
                        .put("textSource", "raw")
                        .put("accessoryArgument", 0)
                        .put("optionsPath", list("answers"))
                        .put("messageIdPath", list("messageId"))
                        .put("textPath", list("data", "question", "text"))
                        .put("hostPath", list("pollView"))
                        .put("textViewPath", list("pollView", "binding", "questionText")));
        d.hook("poll.answerBind",
                method("com.discord.chat.presentation.message.view.polls.PollAnswerAdapter", "onBindViewHolder", false, "void",
                        "com.discord.chat.presentation.message.view.polls.PollAnswerViewHolder",
                        "int"),
                new JSONObject()
                        .put("enabled", true)
                        .put("holderArgument", 0)
                        .put("positionArgument", 1)
                        .put("itemsPath", list("items"))
                        .put("messageIdPath", list("messageId"))
                        .put("answerIdPath", list("answer", "answerId"))
                        .put("textPath", list("answer", "pollMedia", "text"))
                        .put("holderBindingPath", list("binding"))
                        .put("textBindingClass", "com.discord.chat.databinding.PollTextAndImageAnswerViewBinding")
                        .put("textViewPath", list("label"))
                        .put("imageBindingClass", "com.discord.chat.databinding.PollImageOnlyAnswerViewBinding")
                        .put("imageViewPath", list("image")));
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
                                .put("81093651d0f9165fb59db2f51585253a61cc1aec", new JSONObject()
                                        .put("markup", 4122)
                                        .put("react", 31)
                                        .put("native", 27)
                                        .put("jsx", 33)
                                        .put("channels", 1348)
                                        .put("post", 11116)
                                        .put("gridHeader", 11118)
                                        .put("listBody", 11139)
                                        .put("preview", 11140)
                                        .put("beginning", 11499)
                                        .put("header", 10076)
                                        .put("shared", 10084))
                                .put("dc3ee5cf2fb9cce8a42b7f653406f4ca0c9951c7", new JSONObject()
                                        .put("markup", 4122)
                                        .put("react", 31)
                                        .put("native", 27)
                                        .put("jsx", 33)
                                        .put("channels", 1348)
                                        .put("post", 11116)
                                        .put("gridHeader", 11118)
                                        .put("listBody", 11139)
                                        .put("preview", 11140)
                                        .put("beginning", 11499)
                                        .put("header", 10076)
                                        .put("shared", 10084))));
        d.hook("forum.file",
                method("com.facebook.react.bridge.JSBundleLoader$Companion$createFileLoader$1", "loadScript", false, "java.lang.String",
                        "com.facebook.react.bridge.JSBundleLoaderDelegate"),
                new JSONObject().put("pathField", "$fileName").put("enabled", true));
        d.hook("forum.request",
                method("com.discord.cache.CacheModule", "getItem", false, "void",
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
                .put("spanClass", "com.discord.span.utilities.spannable.ClickableSpan")
                .put("requiredSuperclass", "android.text.style.ClickableSpan")
                .put("interfaces", list("com.discord.react_gesture_handler.nested_touch.NestedClickableSpan"))
                .put("constructor", new JSONObject()
                        .put("parameterTypes", list(
                                "com.discord.react_gesture_handler.nested_touch.NestedClickableSpan$TouchPriority",
                                "java.lang.Integer",
                                "java.lang.Integer",
                                "java.lang.Integer",
                                "float",
                                "java.lang.Boolean",
                                "kotlin.jvm.functions.Function1",
                                "kotlin.jvm.functions.Function1",
                                "int",
                                "kotlin.jvm.internal.DefaultConstructorMarker"))
                        .put("arguments", list(
                                new JSONObject().put("kind", "null"),
                                new JSONObject().put("kind", "null"),
                                new JSONObject().put("kind", "null"),
                                new JSONObject().put("kind", "null"),
                                new JSONObject().put("kind", "float").put("value", 0),
                                new JSONObject().put("kind", "null"),
                                new JSONObject().put("kind", "null"),
                                new JSONObject()
                                        .put("kind", "callback")
                                        .put("interface", "kotlin.jvm.functions.Function1")
                                        .put("method", "invoke")
                                        .put("action", "toggleTranslation"),
                                new JSONObject().put("kind", "integer").put("value", 127),
                                new JSONObject().put("kind", "null"))));
    }

    private static JSONObject members() throws JSONException {
        return new JSONObject()
                .put("getEmbed", "getEmbed")
                .put("getContent", "getContent")
                .put("getItems", "getItems")
                .put("getEmojiAnchor", "getSurrogate")
                .put("getAlt", "getAlt")
                .put("getDescription", "getDescription")
                .put("getTitle", "getTitle")
                .put("getFields", "getFields")
                .put("getName", "getName")
                .put("getValue", "getValue");
    }

    private static JSONObject accessors() throws JSONException {
        return new JSONObject()
                .put("EmbedMessageAccessory", new JSONObject().put("getMessageId", "getMessageId-3Eiw7ao"))
                .put("Message", new JSONObject()
                        .put("getId", "getId-3Eiw7ao")
                        .put("getChannelId", "getChannelId-o4g7jtM")
                        .put("getGuildId", "getGuildId-qOKuAAo"))
                .put("GuildId", new JSONObject().put("asString", "toString"))
                .put("RecyclerViewViewHolder", new JSONObject()
                        .put("getBindingAdapterPosition", "getBindingAdapterPosition")
                        .put("getAbsoluteAdapterPosition", "getAbsoluteAdapterPosition"))
                .put("RecyclerViewAdapterObservable", new JSONObject().put("notifyItemChanged", "d"))
                .put("RecyclerView", new JSONObject()
                        .put("isComputingLayout", "isComputingLayout")
                        .put("consumePendingUpdates", "consumePendingUpdateOperations")
                        .put("getAdapter", "getAdapter")
                        .put("getChildCount", "getChildCount")
                        .put("getChildAt", "getChildAt"));
    }

    private static JSONObject fields() throws JSONException {
        return new JSONObject()
                .put("MessageContentViewHolder", new JSONObject().put("bindCache", "lastMessageContent"))
                .put("RecyclerViewViewHolder", new JSONObject()
                        .put("itemView", "itemView")
                        .put("bindingAdapter", "mBindingAdapter")
                        .put("recyclerView", "mOwnerRecyclerView"))
                .put("RecyclerViewLayoutParams", new JSONObject().put("viewHolder", "d"))
                .put("RecyclerViewAdapter", new JSONObject().put("observable", "mObservable"))
                .put("RecyclerView", new JSONObject()
                        .put("layoutSuppressed", "mLayoutSuppressed")
                        .put("interceptRequestLayoutDepth", "mInterceptRequestLayoutDepth"));
    }

    private static JSONObject types() throws JSONException {
        return new JSONObject()
                .put("MessageContentViewHolder", "com.discord.chat.presentation.message.viewholder.MessageContentViewHolder")
                .put("EmbedMessageAccessory", "com.discord.chat.presentation.message.messagepart.EmbedMessageAccessory")
                .put("Embed", "com.discord.chat.bridge.embed.Embed")
                .put("EmbedField", "com.discord.chat.bridge.embed.EmbedField")
                .put("StructurableText", "com.discord.chat.bridge.structurabletext.StructurableText")
                .put("PrimitiveStructurableText", "com.discord.chat.bridge.structurabletext.PrimitiveStructurableText")
                .put("AnnotatedStructurableText", "com.discord.chat.bridge.structurabletext.AnnotatedStructurableText")
                .put("Message", "com.discord.chat.bridge.Message")
                .put("GuildId", "com.discord.primitives.GuildId")
                .put("TextContentNode", "com.discord.chat.bridge.contentnode.TextContentNode")
                .put("StrongContentNode", "com.discord.chat.bridge.contentnode.StrongContentNode")
                .put("LHeadingContentNode", "com.discord.chat.bridge.contentnode.LHeadingContentNode")
                .put("StrikethroughContentNode", "com.discord.chat.bridge.contentnode.StrikethroughContentNode")
                .put("InlineCodeContentNode", "com.discord.chat.bridge.contentnode.InlineCodeContentNode")
                .put("CodeBlockContentNode", "com.discord.chat.bridge.contentnode.CodeBlockContentNode")
                .put("SubtextContentNode", "com.discord.chat.bridge.contentnode.SubtextContentNode")
                .put("LinkContentNode", "com.discord.chat.bridge.contentnode.LinkContentNode")
                .put("BulletListContentNode", "com.discord.chat.bridge.contentnode.BulletListContentNode")
                .put("HeadingContentNode", "com.discord.chat.bridge.contentnode.HeadingContentNode")
                .put("SpoilerContentNode", "com.discord.chat.bridge.contentnode.SpoilerContentNode")
                .put("UnicodeEmojiContentNode", "com.discord.chat.bridge.contentnode.UnicodeEmojiContentNode")
                .put("CustomEmojiContentNode", "com.discord.chat.bridge.contentnode.CustomEmojiContentNode")
                .put("ParagraphContentNode", "com.discord.chat.bridge.contentnode.ParagraphContentNode")
                .put("EmphasisContentNode", "com.discord.chat.bridge.contentnode.EmphasisContentNode")
                .put("BlockQuoteContentNode", "com.discord.chat.bridge.contentnode.BlockQuoteContentNode")
                .put("UnderlineContentNode", "com.discord.chat.bridge.contentnode.UnderlineContentNode")
                .put("NewLineContentNode", "com.discord.chat.bridge.contentnode.NewLineContentNode")
                .put("LineBreakContentNode", "com.discord.chat.bridge.contentnode.LineBreakContentNode")
                .put("RecyclerView", "androidx.recyclerview.widget.RecyclerView")
                .put("RecyclerViewViewHolder", "androidx.recyclerview.widget.RecyclerView$ViewHolder")
                .put("RecyclerViewLayoutParams", "androidx.recyclerview.widget.RecyclerView$LayoutParams")
                .put("RecyclerViewAdapter", "androidx.recyclerview.widget.RecyclerView$Adapter")
                .put("RecyclerViewAdapterObservable", "androidx.recyclerview.widget.RecyclerView$AdapterDataObservable")
                .put("MessageAccessoriesView", "com.discord.chat.presentation.message.MessageAccessoriesView")
                .put("MessageView", "com.discord.chat.presentation.message.MessageView");
    }
}
