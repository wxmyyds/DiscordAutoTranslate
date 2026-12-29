package io.github.wxmyyds.discordautotranslate.hooks;

import io.github.wxmyyds.discordautotranslate.core.ProjectLog;

import android.view.View;
import android.widget.TextView;

import io.github.wxmyyds.discordautotranslate.core.HookConfiguration;
import io.github.wxmyyds.discordautotranslate.core.StateStore;
import io.github.wxmyyds.discordautotranslate.core.TextExtractor;

import org.json.JSONObject;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import io.github.libxposed.api.XposedInterface;
import io.github.libxposed.api.XposedModule;

/** Poll profiles share the native binding/state path; raw profiles additionally use native setters. */
public final class PollHooks {
    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();

    /** One binding owns setter matching and synchronous conversion. A blocked scope must shadow
     *  enclosing bindings and global identities even if the host reuses the very same object. */
    static final class Scope implements AutoCloseable {
        final PollBinding binding;
        final Object original;
        final String key;
        private final Scope previous;
        private final InlineIconInjector.HostScope host;

        Scope(PollBinding binding, Object original, String key, View questionView) {
            this.binding = binding;
            this.original = original;
            this.key = key;
            previous = CURRENT.get();
            boolean question = binding != null && "question".equals(binding.slot);
            host = InlineIconInjector.enterCardHost(questionView, question ? key : null,
                    Collections.singletonList(original), Collections.singletonList(key));
            CURRENT.set(this);
        }

        @Override public void close() {
            if (previous == null) CURRENT.remove(); else CURRENT.set(previous);
            host.close();
        }
    }

    private PollHooks() {}

    public static void install(XposedModule module, ClassLoader cl, HookConfiguration config,
            Set<String> installedHookIds, List<XposedInterface.HookHandle> handles) {
        installSetter(module, cl, config, "poll.textSet", false, handles, installedHookIds);
        installSetter(module, cl, config, "poll.accessibilitySet", true, handles, installedHookIds);
        JSONObject sourceSpec = config.hook("poll.bind");
        boolean structured = sourceSpec != null && "structured".equals(sourceSpec.optString("textSource"));
        installBind(module, cl, config, "poll.bind", false, structured, handles, installedHookIds);
        installBind(module, cl, config, "poll.answerBind", true, structured, handles, installedHookIds);
    }

    private static Method target(HookConfiguration config, String id, ClassLoader cl) {
        Method method = config.findMethod(id, cl);
        if (method == null) throw new IllegalStateException("Configured Poll target unavailable");
        return method;
    }

    private static void installBind(XposedModule module, ClassLoader cl, HookConfiguration config,
            String id, boolean answer, boolean structured, List<XposedInterface.HookHandle> handles,
            Set<String> installedHookIds) {
        if (!config.isEnabled(id)) return;
        Method method = target(config, id, cl);
        JSONObject spec = config.hook(id);
        handles.add(module.hook(method).setId("dat." + id)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept(chain -> {
                    try (HookRuntime.Lease lease = HookRuntime.enter()) {
                        if (lease == null) return chain.proceed();
                        PollBinding binding;
                        Object original;
                        String key;
                        HookBridge bridge = HookBridge.get();
                        View questionView = null;
                        View registeredView = null;
                        String row = null;
                        try {
                            if (!RenderDispatcher.isRerendering()) {
                                Object receiver = PollBinding.receiver(chain.getThisObject(),
                                        chain.getArgs(), spec, answer);
                                if (!(receiver instanceof View))
                                    throw new IllegalStateException("Configured Poll receiver unavailable");
                                RerenderRegistry.unregister((View) receiver);
                                bridge.unbindView((View) receiver);
                                if (!answer) {
                                    questionView = (View) receiver;
                                    if (receiver instanceof TextView title) PollIconTouch.detach(title);
                                    row = PollBinding.questionRow(chain.getArgs(), spec);
                                    if (HookBridge.looksLikeSnowflake(row)) CardState.invalidate(row);
                                }
                            }
                            binding = answer ? PollBinding.answer(chain.getThisObject(), chain.getArgs(), spec, structured)
                                    : PollBinding.question(chain.getThisObject(), chain.getArgs(), spec, structured);
                            if (!(binding.host instanceof View) || !(binding.receiver instanceof View)) {
                                throw new IllegalStateException("Configured Poll views unavailable");
                            }
                            View view = (View) binding.receiver;
                            original = PollBinding.original(binding.text);
                            key = original == null || !HookBridge.looksLikeSnowflake(binding.messageId) ? null
                                    : bridge.pollStateKey(binding.messageId, binding.slot, original);
                            if (RenderDispatcher.isRerendering()) {
                                // An answer's saved adapter position may now name another slot or text.
                                // Never replay it merely because it still belongs to the same poll row.
                                if (!CardState.canReplay(key, bridge.directMessageIdOf(view))) return null;
                                if (!answer) questionView = view;
                            } else {
                                if (key != null) {
                                    registeredView = view;
                                    bridge.bindView(view, key);
                                    RerenderRegistry.register(key, view, chain.getThisObject(), method,
                                            chain.getArgs().toArray());
                                }
                                if (!answer) {
                                    registerCard(binding.messageId, key, original, chain.getArgs(),
                                            spec, config.hook("poll.answerBind"), structured);
                                }
                            }
                        } catch (Throwable failure) {
                            ProjectLog.warnOnce("poll.bind.failed." + answer,
                                    "poll binding failed error=" + failure.getClass().getSimpleName());
                            // Stale positional replays must not reach the native bind with invalid args.
                            if (RenderDispatcher.isRerendering()) return null;
                            if (registeredView != null) {
                                RerenderRegistry.unregister(registeredView);
                                bridge.unbindView(registeredView);
                            }
                            if (row != null) CardState.invalidate(row);
                            try (Scope blocked = new Scope(null, null, null, questionView)) {
                                return chain.proceed();
                            }
                        }
                        try (Scope scope = new Scope(binding, original, key, questionView)) {
                            Object result = chain.proceed();
                            // Both profiles have finished the native write. Only the question owns touch.
                            if (questionView instanceof TextView title) {
                                try {
                                    PollIconTouch.attach(title);
                                } catch (Throwable failure) {
                                    ProjectLog.warnOnce("poll.icon.touch.failed", "poll icon touch installation failed");
                                }
                            }
                            return result;
                        }
                    }
                }));
        installedHookIds.add(id);
        ProjectLog.infoOnce(id + ".target", id + " target=" + method.toGenericString());
    }

    /** Capture every option before native list diff/individual row binding; no per-option producer. */
    private static void registerCard(String row, String titleKey, Object title,
            List<?> args, JSONObject questionSpec, JSONObject answerSpec, boolean structured) throws Exception {
        if (!HookBridge.looksLikeSnowflake(row)) return;
        HookBridge bridge = HookBridge.get();
        List<String> keys = new ArrayList<>();
        List<Object> originals = new ArrayList<>();
        if (titleKey != null) { keys.add(titleKey); originals.add(title); }
        for (Object item : PollBinding.options(args, questionSpec)) {
            String slot = PollBinding.optionSlot(item, row, answerSpec);
            Object original = PollBinding.original(PollBinding.readText(item, answerSpec, structured));
            String key = bridge.pollStateKey(row, slot, original);
            if (key == null) continue;
            keys.add(key);
            originals.add(original);
        }
        CardState.bind(row, titleKey, keys);
        for (int i = 0; i < keys.size(); i++) {
            bridge.onMessageBound(keys.get(i), originals.get(i));
        }
    }

    private static void installSetter(XposedModule module, ClassLoader cl, HookConfiguration config,
            String id, boolean accessibility, List<XposedInterface.HookHandle> handles,
            Set<String> installedHookIds) {
        if (!config.isEnabled(id)) return;
        Method method = target(config, id, cl);
        int contentArgument = config.hook(id).optInt("contentArgument", -1);
        handles.add(module.hook(method).setId("dat." + id)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept(chain -> {
                    try (HookRuntime.Lease lease = HookRuntime.enter()) {
                        if (lease == null) return chain.proceed();
                        Scope scope = CURRENT.get();
                        if (scope == null || scope.key == null || contentArgument < 0
                                || contentArgument >= chain.getArgs().size()
                                || !scope.binding.matches(chain.getThisObject(),
                                        chain.getArg(contentArgument), accessibility)) {
                            return chain.proceed();
                        }
                        Object[] args = chain.getArgs().toArray();
                        try {
                            TextExtractor.Result extracted = TextExtractor.extract(scope.original);
                            StateStore.Entry state = HookBridge.get().matchingState(scope.key, extracted);
                            CharSequence display = HookBridge.get().scopeAllowsDisplay(scope.key)
                                    ? PollTextProjection.display((String) scope.binding.text, state,
                                            CardState.forKey(scope.key))
                                    : (String) scope.binding.text;
                            if (!accessibility && "question".equals(scope.binding.slot)) {
                                android.text.SpannableStringBuilder text =
                                        new android.text.SpannableStringBuilder(display);
                                InlineIconInjector.inject(scope.original, text,
                                        ((View) scope.binding.receiver).getContext(), cl, extracted);
                                display = text;
                            }
                            args[contentArgument] = display;
                        } catch (Throwable failure) {
                            ProjectLog.warnOnce("poll.text.failed", "poll text projection failed error="
                                    + failure.getClass().getSimpleName());
                            return chain.proceed(); // Reject the projection before the one native write.
                        }
                        return chain.proceed(args);
                    }
                }));
        installedHookIds.add(id);
    }
}
