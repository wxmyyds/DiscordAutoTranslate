package io.github.wxmyyds.discordautotranslate.versions;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import io.github.wxmyyds.discordautotranslate.core.HookConfiguration;

/** A version owns its exact native and Metro bindings. */
public abstract class DiscordVersion {
    public abstract int versionCode();
    abstract void define(Definitions definitions) throws JSONException;

    public final HookConfiguration configuration() throws JSONException {
        Definitions definitions = new Definitions();
        define(definitions);
        return HookConfiguration.fromDefinitions(definitions.root.put("versionCode", versionCode()), versionCode());
    }

    /** Build the in-memory descriptors consumed by the shared hooks, without serialized profiles. */
    static final class Definitions {
        private final JSONObject hooks = new JSONObject();
        private final JSONArray required = new JSONArray();
        private final JSONObject root;

        Definitions() throws JSONException {
            root = new JSONObject().put("schemaVersion", 1).put("hooks", hooks).put("requiredHooks", required);
        }

        void hook(String id, JSONObject target, JSONObject behavior) throws JSONException {
            if (hooks.has(id)) throw new IllegalArgumentException("Duplicate hook: " + id);
            hooks.put(id, behavior.put("target", target));
            required.put(id);
        }

        void section(String key, JSONObject metadata) throws JSONException {
            if (root.has(key)) throw new IllegalArgumentException("Duplicate section: " + key);
            root.put(key, metadata);
        }
    }

    static JSONObject method(String owner, String name, boolean isStatic, String result,
                             String... parameters) throws JSONException {
        JSONObject types = new JSONObject();
        for (int i = 0; i < parameters.length; i++) types.put(Integer.toString(i), parameters[i]);
        return new JSONObject().put("class", owner).put("name", name).put("static", isStatic)
                .put("returnType", result).put("parameterCount", parameters.length).put("parameterTypes", types);
    }

    static JSONArray list(Object... items) {
        JSONArray array = new JSONArray();
        for (Object item : items) array.put(item);
        return array;
    }
}
