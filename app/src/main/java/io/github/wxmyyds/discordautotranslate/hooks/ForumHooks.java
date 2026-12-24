package io.github.wxmyyds.discordautotranslate.hooks;

import android.content.Context;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipFile;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;
import io.github.wxmyyds.discordautotranslate.core.HookConfiguration;
import io.github.wxmyyds.discordautotranslate.core.ModuleResources;
import io.github.wxmyyds.discordautotranslate.core.ProjectLog;

/** Metro owns the UI. Only tagged, non-persistent requests cross the Promise boundary. */
public final class ForumHooks {
    private static final String PREFIX = "dat:forum:v1:";
    private static volatile ForumHooks current;
    private final Method context, emit, resolve, split;
    private final HookConfiguration config;
    private final File directory;
    private final String code;
    private volatile WeakReference<Object> react = new WeakReference<>(null);
    private boolean loaded, closing;

    private ForumHooks(Method request, Method assets, HookConfiguration config, File directory,
                       String apk) throws Exception {
        JSONObject spec = config.hook("forum.request");
        JSONObject loader = config.hook("forum.assets");
        this.config = config;
        this.directory = directory;
        split = assets.getParameterTypes()[0].getMethod(loader.getString("splitMethod"),
                String.class, String.class);
        resolve = request.getParameterTypes()[1].getMethod(spec.getString("resolveMethod"), Object.class);
        context = request.getDeclaringClass().getMethod(spec.getString("contextMethod"));
        emit = context.getReturnType().getMethod(spec.getString("emitMethod"), String.class, Object.class);
        try (ZipFile zip = new ZipFile(apk)) {
            java.util.zip.ZipEntry entry = zip.getEntry("assets/forum.js");
            if (entry == null) throw new IOException("Missing forum script");
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    zip.getInputStream(entry), StandardCharsets.UTF_8))) {
                StringBuilder source = new StringBuilder();
                char[] buffer = new char[4096];
                int count;
                while ((count = reader.read(buffer)) != -1) source.append(buffer, 0, count);
                code = source.toString();
            }
        }
    }

    private File scriptFor(String hash, JSONObject modules) throws Exception {
        JSONObject data = new JSONObject().put("modules", modules).put("prefix", PREFIX)
                .put("nativeModule", config.hook("forum.request").getString("nativeModule"));
        File script = new File(directory, "dat-forum-" + config.versionCode() + "-" + hash + ".js");
        File temp = File.createTempFile("dat-forum-", ".tmp", directory);
        try {
            Files.write(temp.toPath(), (code + "(globalThis," + data + ");").getBytes(StandardCharsets.UTF_8));
            if (!temp.setReadOnly()) throw new IOException("Forum script permissions failed");
            Files.move(temp.toPath(), script.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temp.toPath());
        }
        return script;
    }

    public static void install(XposedModule module, ClassLoader cl, HookConfiguration config,
            Set<String> installed, List<XposedInterface.HookHandle> handles, String apk, File directory)
            throws Exception {
        Method request = config.findMethod("forum.request", cl);
        Method assets = config.findMethod("forum.assets", cl);
        Method file = config.findMethod("forum.file", cl);
        if (request == null || assets == null || file == null
                || assets.getParameterTypes()[0] != file.getParameterTypes()[0])
            throw new IllegalStateException("Incomplete forum targets");
        ForumHooks hooks = new ForumHooks(request, assets, config, directory, apk);
        current = hooks;
        for (String id : new String[]{"forum.assets", "forum.file"}) {
            JSONObject spec = config.hook(id);
            Method method = id.equals("forum.assets") ? assets : file;
            Class<?> owner = method.getDeclaringClass();
            Field path = owner.getDeclaredField(spec.getString("pathField"));
            path.setAccessible(true);
            Field ctx = method == assets ? owner.getDeclaredField(spec.getString("contextField")) : null;
            if (ctx != null) ctx.setAccessible(true);
            handles.add(module.hook(method).setId("dat." + id)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept(chain -> {
                        try (HookRuntime.Lease lease = HookRuntime.enter()) {
                            if (lease != null) {
                                Object receiver = chain.getThisObject();
                                try (InputStream stream = openBundle((String) path.get(receiver),
                                        ctx == null ? null : (Context) ctx.get(receiver))) {
                                    hooks.bootstrap(stream, chain.getArg(0));
                                } catch (Exception e) {
                                    ProjectLog.warnOnce("forum.loader", "Forum bootstrap failed: "
                                            + e.getClass().getSimpleName());
                                }
                            }
                            return chain.proceed();
                        }
                    }));
            installed.add(id);
        }
        handles.add(module.hook(request).setId("dat.forum.request")
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE).intercept(chain -> {
                    String input = (String) chain.getArg(0);
                    if (input == null || !input.startsWith(PREFIX)) return chain.proceed();
                    try (HookRuntime.Lease lease = HookRuntime.enter()) {
                        String response = null;
                        try {
                            if (lease != null) {
                                Context react = (Context) hooks.context.invoke(chain.getThisObject());
                                hooks.react = new WeakReference<>(react);
                                String payload = input.substring(PREFIX.length());
                                if ("icons".equals(payload)) {
                                    response = ModuleResources.forumIconsJson(react);
                                } else if (payload.startsWith("diag:")) {
                                    ProjectLog.info("forum.diag " + payload.substring(5));
                                } else {
                                    response = ForumBinding.handle(new JSONObject(payload));
                                    if (response != null) ProjectLog.infoOnce("forum.bound", "Forum binding accepted");
                                }
                            }
                        } catch (Exception error) {
                            ProjectLog.warnOnce("forum.request", "Forum binding rejected: "
                                    + error.getClass().getSimpleName());
                        }
                        try {
                            hooks.resolve.invoke(chain.getArg(1), response);
                        } catch (ReflectiveOperationException e) {
                            ProjectLog.warnOnce("forum.resolve", "Forum delivery failed");
                        }
                        return null;
                    }
                }));
        installed.add("forum.request");
    }

    private static InputStream openBundle(String path, Context context) throws IOException {
        if (context == null) return new FileInputStream(path);
        if (!path.startsWith("assets://")) throw new IOException("Invalid asset URL");
        return context.getAssets().open(path.substring("assets://".length()));
    }

    private synchronized void bootstrap(InputStream stream, Object delegate) throws Exception {
        if (closing) return;
        String hash = ForumBundle.sourceHash(stream);
        JSONObject modules = config.forumModules(hash);
        if (modules == null) {
            ProjectLog.warnOnce("forum.bundle." + hash, "Unknown forum Hermes source: " + hash);
            return;
        }
        File script = scriptFor(hash, modules);
        split.invoke(delegate, script.getAbsolutePath(), "dat-forum.js");
        loaded = true;
        ProjectLog.infoOnce("forum.bootstrap." + hash, "Forum script queued for Hermes source: " + hash);
    }

    static void refresh(String row) {
        ForumHooks hooks = current;
        if (hooks == null) return;
        RenderDispatcher.post(() -> {
            Object context = hooks.react.get();
            if (context == null || current != hooks) return;
            try {
                hooks.emit.invoke(context, PREFIX, row);
            } catch (ReflectiveOperationException error) {
                ProjectLog.warnOnce("forum.refresh", "Forum refresh failed");
            }
        });
    }

    // Metro factories capture JS closures for the lifetime of their React runtime.
    public static boolean prepareReload() {
        ForumHooks hooks = current;
        if (hooks == null) return true;
        synchronized (hooks) {
            if (hooks.loaded) return false;
            hooks.closing = true;
            return true;
        }
    }

    public static void reset() { current = null; }
}
