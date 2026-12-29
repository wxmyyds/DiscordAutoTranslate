package io.github.wxmyyds.discordautotranslate.core;

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import io.github.wxmyyds.discordautotranslate.versions.DiscordVersions;

/** Captured 359.24 declarations and binding semantics. Does not load Discord classes. */
public class Discord359024ProfileTest {
    private HookConfiguration config;

    @Before public void load() throws Exception {
        config = DiscordVersions.find(359024).configuration();
    }

    private void target(String id, String owner, String method, boolean isStatic,
                        String result, String... parameters) throws Exception {
        JSONObject target = config.hook(id).getJSONObject("target");
        assertEquals(id, owner, target.getString("class"));
        assertEquals(id, method, target.getString("name"));
        assertEquals(id, isStatic, target.getBoolean("static"));
        assertEquals(id, result, target.getString("returnType"));
        assertEquals(id, parameters.length, target.getInt("parameterCount"));
        JSONObject actual = target.getJSONObject("parameterTypes");
        for (int i = 0; i < parameters.length; i++) {
            assertEquals(id + " parameter " + i, parameters[i], actual.getString(Integer.toString(i)));
        }
    }

    @Test public void exactNativeBindAndConversionSignatures() throws Exception {
        target("message.bind", "com.discord.chat.presentation.message.MessageView", "d", false, "void",
                "com.discord.chat.bridge.Message", "dd.d", "zb.b", "nc.c", "kotlin.jvm.functions.Function0",
                "boolean", "boolean");
        target("message.render", "com.discord.chat.presentation.message.view.MessageContentView", "d", true, "void",
                "com.discord.chat.presentation.message.view.MessageContentView", "ic.h0", "hb.h",
                "java.lang.String", "boolean", "boolean", "boolean", "boolean", "boolean",
                "kotlin.jvm.functions.Function1", "kotlin.jvm.functions.Function1", "l50.b", "l50.b",
                "kotlin.jvm.functions.Function1", "kotlin.jvm.functions.Function2", "l50.d",
                "kotlin.jvm.functions.Function1", "kotlin.jvm.functions.Function1",
                "kotlin.jvm.functions.Function1", "kotlin.jvm.functions.Function0",
                "kotlin.jvm.functions.Function1", "kotlin.jvm.functions.Function1",
                "kotlin.jvm.functions.Function1", "kotlin.jvm.functions.Function1",
                "kotlin.jvm.functions.Function1", "kotlin.jvm.functions.Function1", "int", "int", "boolean",
                "java.lang.String", "java.lang.String", "java.lang.Integer", "kb.c", "el.i", "java.lang.Float",
                "boolean", "int", "int");
        target("message.textConversion", "ay.p", "L0", true, "xm.b",
                "hb.h", "android.content.Context", "java.lang.String", "boolean", "boolean", "boolean",
                "boolean", "android.text.TextPaint", "boolean", "kotlin.jvm.functions.Function1",
                "kotlin.jvm.functions.Function1", "l50.b", "l50.b", "kotlin.jvm.functions.Function1",
                "kotlin.jvm.functions.Function2", "l50.d", "kotlin.jvm.functions.Function1",
                "kotlin.jvm.functions.Function1", "kotlin.jvm.functions.Function1",
                "kotlin.jvm.functions.Function1", "kotlin.jvm.functions.Function1",
                "kotlin.jvm.functions.Function1", "kotlin.jvm.functions.Function1",
                "kotlin.jvm.functions.Function0", "kotlin.jvm.functions.Function1", "el.i", "float",
                "java.lang.Float", "boolean", "hd.j", "int");
        target("embed.bind", "mc.s", "b", false, "void",
                "ic.h0", "ja.c", "long", "java.lang.String", "int", "int", "int", "boolean", "boolean",
                "boolean", "boolean", "boolean", "boolean", "bd.p", "bd.p", "cg.b", "g2.h",
                "android.view.View$OnLongClickListener", "a90.r", "ad.i", "ad.i", "gc.h", "ad.i", "bd.b",
                "bd.c", "ad.i", "ad.i", "ad.i", "fb.c", "double", "boolean", "boolean", "boolean", "boolean");
        target("poll.bind", "bd.y0", "v", false, "void",
                "ic.i0", "bd.p", "bd.p", "fj.c", "gc.l");
        target("poll.answerBind", "yc.e", "h", false, "void",
                "androidx.recyclerview.widget.v1", "int");
    }

    @Test public void messageAndLoadedReplyUseTheirOwnIdentityAndPreviewPath() throws Exception {
        JSONObject bind = config.hook("message.bind");
        assertEquals(0, bind.getInt("modelArgument"));
        assertEquals("getId-3Eiw7ao", config.accessorName("Message", "getId"));
        assertEquals("getChannelId-o4g7jtM", config.accessorName("Message", "getChannelId"));
        assertEquals("getGuildId-qOKuAAo", config.accessorName("Message", "getGuildId"));
        JSONObject reply = bind.getJSONObject("referencedMessage");
        assertEquals("ya.c", reply.getString("loadedClass"));
        assertEquals("a", reply.getString("messageField"));
        assertEquals("b", reply.getString("contentField"));
        assertEquals("v", bind.getString("replyPreviewField"));
        assertEquals("T", bind.getString("replyPreviewBindingField"));
        assertEquals("L", bind.getString("replyPreviewTextField"));
        JSONObject render = config.hook("message.render");
        assertEquals(0, render.getInt("viewArgument"));
        assertEquals(2, render.getInt("contentArgument"));
        assertEquals(3, render.getInt("messageIdArgument"));
        JSONObject convert = config.hook("message.textConversion");
        assertEquals(0, convert.getInt("contentArgument"));
        assertEquals(1, convert.getInt("contextArgument"));
        assertEquals(2, convert.getInt("messageIdArgument"));
    }

    @Test public void recyclerRefreshUsesCurrentHolderCacheAndLayoutGuards() {
        assertEquals("bd.w0", config.typeClass("MessageContentViewHolder"));
        assertEquals("v", config.fieldName("MessageContentViewHolder", "bindCache"));
        assertEquals("androidx.recyclerview.widget.v1", config.typeClass("RecyclerViewViewHolder"));
        assertEquals("androidx.recyclerview.widget.d1", config.typeClass("RecyclerViewLayoutParams"));
        assertEquals("androidx.recyclerview.widget.r0", config.typeClass("RecyclerViewAdapter"));
        assertEquals("androidx.recyclerview.widget.s0", config.typeClass("RecyclerViewAdapterObservable"));
        assertEquals("d", config.accessorName("RecyclerViewAdapterObservable", "notifyItemChanged"));
        assertEquals("H0", config.accessorName("RecyclerView", "isComputingLayout"));
        assertEquals("F", config.accessorName("RecyclerView", "consumePendingUpdates"));
        assertEquals("d0", config.fieldName("RecyclerView", "layoutSuppressed"));
        assertEquals("b0", config.fieldName("RecyclerView", "interceptRequestLayoutDepth"));
    }

    @Test public void cardsUseStructuredContentWithoutGlobalSetterHooks() throws Exception {
        JSONObject embed = config.hook("embed.bind");
        assertEquals("this", embed.getJSONObject("host").getString("source"));
        assertEquals(1, embed.getInt("modelArgument"));
        assertEquals(3, embed.getInt("messageIdArgument"));
        assertEquals("ja.c", config.typeClass("Embed"));
        assertEquals("ja.o", config.typeClass("EmbedField"));
        assertEquals("j", config.fieldName("Embed", "getDescription"));
        assertEquals("f", config.fieldName("Embed", "getTitle"));
        assertEquals("g", config.fieldName("Embed", "getFields"));
        assertEquals("c", config.fieldName("EmbedField", "getName"));
        assertEquals("d", config.fieldName("EmbedField", "getValue"));
        assertEquals("structured", config.hook("poll.bind").getString("textSource"));
        assertNull(config.hook("poll.textSet"));
        assertNull(config.hook("poll.accessibilitySet"));
        assertEquals(9, config.snapshot().getJSONArray("requiredHooks").length());
    }

    @Test public void linkTargetsBreakNodesAndClickCallbackHaveDistinctTypes() throws Exception {
        assertEquals("hb.h", config.typeClass("StructurableText"));
        assertEquals("hb.e", config.typeClass("PrimitiveStructurableText"));
        assertEquals("hb.b", config.typeClass("AnnotatedStructurableText"));
        assertEquals("fa.g5", config.typeClass("TextContentNode"));
        assertEquals("fa.j4", config.typeClass("ParagraphContentNode"));
        assertEquals("fa.g4", config.typeClass("NewLineContentNode"));
        assertEquals("fa.c1", config.typeClass("LineBreakContentNode"));
        assertEquals("fa.f1", config.typeClass("LinkContentNode"));
        JSONObject link = config.nodeConstructor("LinkContentNode");
        JSONArray parameters = link.getJSONArray("parameterTypes");
        assertEquals(11, parameters.length());
        assertEquals("fa.a4", parameters.getString(2));
        assertEquals("ab.c", parameters.getString(4));
        JSONArray sources = link.getJSONArray("arguments");
        assertEquals(1023, sources.getJSONObject(0).getInt("value"));
        assertEquals("children", sources.getJSONObject(1).getString("kind"));
        assertEquals("b", sources.getJSONObject(2).getString("name"));
        assertEquals("d", sources.getJSONObject(4).getString("name"));
        JSONObject icon = config.iconClickConfiguration();
        assertEquals("uk.d", icon.getString("spanClass"));
        assertEquals("jj.b", icon.getJSONArray("interfaces").getString(0));
        JSONArray args = icon.getJSONObject("constructor").getJSONArray("arguments");
        assertEquals(7, args.length());
        assertEquals("null", args.getJSONObject(4).getString("kind"));
        assertEquals("toggleTranslation", args.getJSONObject(5).getString("action"));
        assertEquals(255, args.getJSONObject(6).getInt("value"));
    }
}
