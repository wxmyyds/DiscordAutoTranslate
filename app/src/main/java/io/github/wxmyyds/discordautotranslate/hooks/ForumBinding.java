package io.github.wxmyyds.discordautotranslate.hooks;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import io.github.wxmyyds.discordautotranslate.core.StateStore;

/** One forum row per thread, never the canonical first message (whose ID can equal the thread ID). */
final class ForumBinding {
    private ForumBinding() {}

    static synchronized String handle(JSONObject input) throws JSONException {
        String thread = input.getString("thread");
        String guild = input.getString("guild");
        if (!HookBridge.looksLikeSnowflake(thread) || !HookBridge.looksLikeSnowflake(guild))
            throw new IllegalArgumentException("Invalid forum identity");
        String row = "forum:" + thread;
        HookBridge bridge = HookBridge.get();
        bridge.rememberMessageLocation(row, new MessageLocation(guild, thread));
        if (!bridge.forumAllowed(row)) return null;
        JSONArray texts = input.getJSONArray("texts");
        boolean list = input.getBoolean("list");
        if (texts.length() == 0 || texts.length() > 64 || (!list && texts.length() != 1))
            throw new IllegalArgumentException("Invalid slots");
        List<String> keys = new ArrayList<>();
        List<Object> sources = new ArrayList<>();
        for (int i = 0; i < texts.length(); i++) {
            Object original = StructurableTextFactory.primitive(texts.getString(i));
            String key = bridge.forumStateKey(row, i, original);
            if (key == null) throw new IllegalArgumentException("Invalid forum source");
            sources.add(original);
            keys.add(key);
        }
        String title = keys.get(0);
        String action = input.getString("action");
        CardState.Card card = CardState.forKey(title);
        if ("bind".equals(action)) {
            // Detail and grid titles do not replace the list's current preview membership.
            if (card == null || (list && !card.keys.equals(keys))) card = CardState.bind(row, title, keys);
            for (int i = 0; i < keys.size(); i++) bridge.onMessageBound(keys.get(i), sources.get(i));
        } else {
            if (card == null || (list && !card.keys.equals(keys))) return null;
            if ("click".equals(action)) bridge.onIconClicked(title);
            else if (!"read".equals(action)) throw new IllegalArgumentException("Unknown forum action");
        }
        JSONArray display = new JSONArray();
        for (int i = 0; i < keys.size(); i++) {
            StateStore.Entry entry = StateStore.get().peek(keys.get(i));
            display.put(PollTextProjection.display(texts.getString(i), entry, card));
        }
        return new JSONObject().put("texts", display).put("original", card.showingOriginal())
                .put("status", card.status().name()).toString();
    }
}
