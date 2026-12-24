package io.github.wxmyyds.discordautotranslate.translate;

import androidx.annotation.Nullable;

import java.util.concurrent.Callable;

import io.github.wxmyyds.discordautotranslate.core.Config;
import io.github.wxmyyds.discordautotranslate.core.ProjectLog;
import io.github.wxmyyds.discordautotranslate.core.TranslationException;

/** Settings tests share the production request, decoder and cancellation owner. */
public final class ApiTester {
    public enum TestKind { CONFIGURATION, CONNECTION, TRANSLATION }

    /** Raw failure message plus the unmodified non-2xx HTTP error body for settings-test display. */
    public static final class Failure {
        public final String message;
        @Nullable public final String upstreamErrorBody;

        private Failure(String message, @Nullable String upstreamErrorBody) {
            this.message = message;
            this.upstreamErrorBody = upstreamErrorBody;
        }

        private static Failure from(Throwable failure) {
            String body = failure instanceof JsonApiEngine.UpstreamHttpException
                    ? ((JsonApiEngine.UpstreamHttpException) failure).responseBody : null;
            return new Failure(originalMessage(failure), body);
        }

        private static Failure cancelled() {
            return new Failure("任务已取消", null);
        }

        private static String originalMessage(Throwable failure) {
            return TranslationException.originalMessage(failure);
        }
    }

    public static final class Result {
        public final boolean ok;
        @Nullable public final String translated;
        public final long elapsedMs;
        public final TestKind testKind;
        @Nullable public final Failure failure;

        private Result(TestKind testKind, @Nullable String translated, long elapsedMs,
                       @Nullable Failure failure) {
            this.ok = failure == null;
            this.translated = failure == null && testKind == TestKind.TRANSLATION
                    ? translated : null;
            this.elapsedMs = elapsedMs;
            this.testKind = testKind;
            this.failure = failure;
        }
    }

    /** Fixed request probe; quoting/newlines also exercise request JSON escaping. */
    public static final String DEFAULT_TEST_TEXT = "Hello, \"world\"\\\nThis is a test.";

    private ApiTester() {}

    /** Create before executor submission so cancellation also covers queued work. */
    public static Call newCall(Config.Snapshot cfg, TestKind testKind, String text) {
        return new Call(new JsonApiEngine(cfg), testKind, text, cfg);
    }

    /** One-shot owner; page cancellation actively disconnects HTTP I/O. */
    public static final class Call implements Callable<Result> {
        private final JsonApiEngine engine;
        private final TestKind testKind;
        private final String text;
        private final String protocol;
        private final boolean streaming;
        private boolean used;
        private boolean cancelled;
        @Nullable private Thread worker;

        Call(JsonApiEngine engine, TestKind testKind, String text, Config.Snapshot cfg) {
            if (testKind != TestKind.CONNECTION && testKind != TestKind.TRANSLATION) {
                throw new IllegalArgumentException("Network tests require a network test kind");
            }
            this.engine = engine;
            this.testKind = testKind;
            this.text = testKind == TestKind.CONNECTION ? DEFAULT_TEST_TEXT : text;
            this.protocol = diagnosticProtocol(cfg.protocol);
            this.streaming = Config.isModelProtocol(cfg.protocol) && cfg.streaming;
        }

        @Override
        public Result call() {
            long start = System.nanoTime();
            synchronized (this) {
                if (used) throw new IllegalStateException("API test calls cannot be reused");
                used = true;
                if (cancelled) {
                    Result result = new Result(testKind, null, elapsed(start), Failure.cancelled());
                    logResult(result);
                    return result;
                }
                // Publish before registration; cancel interrupts the pre-attach gap.
                worker = Thread.currentThread();
            }
            ProjectLog.info("api.test.start test=" + testKind + " protocol=" + protocol
                    + " streaming=" + streaming);
            Result result;
            try {
                JsonApiEngine.Exchange exchange = engine.execute(text,
                        testKind == TestKind.TRANSLATION);
                result = new Result(testKind, exchange.translated, elapsed(start), null);
            } catch (Exception failure) {
                result = new Result(testKind, null, elapsed(start), Failure.from(failure));
            } finally {
                synchronized (this) {
                    // Always release ownership, including Errors handled by the Future boundary.
                    worker = null;
                }
            }
            synchronized (this) {
                if (cancelled) {
                    result = new Result(testKind, null, elapsed(start), Failure.cancelled());
                }
            }
            logResult(result);
            return result;
        }

        public synchronized void cancel() {
            cancelled = true;
            if (worker != null) engine.cancel(worker);
        }
    }

    /** Offline check consumes the same configuration validation, without network I/O. */
    public static Result selfCheck(Config.Snapshot cfg) {
        long start = System.nanoTime();
        ProjectLog.info("api.test.start test=CONFIGURATION protocol="
                + diagnosticProtocol(cfg.protocol) + " streaming="
                + (Config.isModelProtocol(cfg.protocol) && cfg.streaming));
        Result result;
        try {
            JsonApiEngine.validateConfig(cfg);
            result = new Result(TestKind.CONFIGURATION, null, elapsed(start), null);
        } catch (Exception failure) {
            result = new Result(TestKind.CONFIGURATION, null, elapsed(start), Failure.from(failure));
        }
        logResult(result);
        return result;
    }

    private static long elapsed(long start) {
        return (System.nanoTime() - start) / 1_000_000L;
    }

    private static String diagnosticProtocol(String protocol) {
        return Config.isValidProtocol(protocol) ? protocol : "INVALID";
    }

    private static void logResult(Result result) {
        if (result.ok) {
            ProjectLog.info("api.test.complete test=" + result.testKind + " outcome=SUCCESS");
        } else {
            ProjectLog.warn("api.test.complete test=" + result.testKind + " outcome=FAILURE");
        }
    }
}
