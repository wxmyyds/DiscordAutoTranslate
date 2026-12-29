package io.github.wxmyyds.discordautotranslate.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

import io.github.wxmyyds.discordautotranslate.versions.DiscordVersion;
import io.github.wxmyyds.discordautotranslate.versions.DiscordVersions;

/** Every registered version builds a valid in-memory configuration; this cannot verify host signatures. */
public class HookProfileInventoryTest {
    @Test
    public void unknownVersionReturnsNullWithoutFallback() {
        assertNull(DiscordVersions.find(999999));
        assertNull(DiscordVersions.find(0));
    }

    @Test
    public void shippedBodyRenderersDeclarePrivateShadowGetter() throws Exception {
        for (DiscordVersion impl : DiscordVersions.all()) {
            int version = impl.versionCode();
            HookConfiguration config = impl.configuration();
            JSONObject render = config.hook("message.render");
            assertNotNull("Body render metadata missing for " + version, render);
            assertTrue("Shadow getter must be an explicit string for " + version,
                    render.get("shadowViewGetter") instanceof String);
            assertEquals("Private native shadow getter for " + version, "getShadowView",
                    render.getString("shadowViewGetter"));
        }
    }

    @Test
    public void everyRegisteredVersionDeclaresUniqueVersionAndAllInstalledHooks() throws Exception {
        Set<String> common = Set.of("message.bind", "message.render", "message.textConversion",
                "embed.bind", "poll.bind", "poll.answerBind",
                "forum.assets", "forum.file", "forum.request");
        DiscordVersion[] versions = DiscordVersions.all();
        assertTrue("No registered Discord versions", versions.length > 0);
        Set<Integer> seenVersions = new HashSet<>();
        for (DiscordVersion impl : versions) {
            int version = impl.versionCode();
            assertTrue("Duplicate versionCode: " + version, seenVersions.add(version));
            HookConfiguration config = impl.configuration();
            assertEquals(version, config.versionCode());
            JSONObject root = config.snapshot();
            JSONObject hooks = root.getJSONObject("hooks");
            Set<String> supported = new HashSet<>(common);
            if ("raw".equals(hooks.getJSONObject("poll.bind").getString("textSource"))) {
                supported.add("poll.textSet");
                supported.add("poll.accessibilitySet");
            }
            Set<String> configured = new HashSet<>();
            hooks.keys().forEachRemaining(configured::add);
            assertEquals(supported, configured);
            for (String id : configured) {
                JSONObject target = hooks.getJSONObject(id).getJSONObject("target");
                String context = version + " " + id;
                assertTrue(context, target.get("name") instanceof String);
                assertFalse(context, target.getString("name").isEmpty());
                assertFalse(context, target.has("namePrefix"));
                assertFalse(context, target.has("minParameterCount"));
                assertFalse(context, target.has("selection"));
                assertTrue(context, target.get("parameterCount") instanceof Integer);
                int count = target.getInt("parameterCount");
                assertTrue(context, count >= 0);
                assertTrue(context, target.get("static") instanceof Boolean);
                JSONObject types = target.getJSONObject("parameterTypes");
                assertEquals(context, count, types.length());
                Iterator<String> keys = types.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    int index = Integer.parseInt(key);
                    assertEquals(context, Integer.toString(index), key);
                    assertTrue(context, index >= 0 && index < count);
                    assertTrue(context, types.get(key) instanceof String);
                    String type = types.getString(key);
                    assertFalse(context, type.isEmpty());
                    assertFalse(context, type.contains("*"));
                }
            }
            JSONArray required = root.getJSONArray("requiredHooks");
            Set<String> ids = new HashSet<>();
            for (int i = 0; i < required.length(); i++) {
                String id = required.getString(i);
                assertTrue("Duplicate required hook: " + id, ids.add(id));
                assertNotNull(config.hook(id));
                assertTrue(config.isEnabled(id));
            }
            assertEquals(supported, ids);
            assertTrue(config.hasAllRequiredHooks(supported));
            Set<String> incomplete = new HashSet<>(supported);
            incomplete.remove("message.bind");
            assertFalse(config.hasAllRequiredHooks(incomplete));
        }
    }
}
