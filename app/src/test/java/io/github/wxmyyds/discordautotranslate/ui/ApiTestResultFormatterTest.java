package io.github.wxmyyds.discordautotranslate.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import io.github.wxmyyds.discordautotranslate.R;
import io.github.wxmyyds.discordautotranslate.core.Config;
import io.github.wxmyyds.discordautotranslate.core.MemoryPrefs;
import io.github.wxmyyds.discordautotranslate.translate.ApiTester;

/** Exercises the sole production formatter with observable, injectable resource resolution. */
public class ApiTestResultFormatterTest {
    private static final String PRIVATE_TEXT = "sk-secret https://secret.invalid raw-response-body";

    @Test
    public void successConceptsAndTranslationAreSelectedByRealTestKind() throws Exception {
        RecordingStrings configuration = new RecordingStrings();
        ApiTester.Result offline = ApiTester.selfCheck(Config.read(null));
        ApiTestResultFormatter.format(offline, configuration);
        configuration.assertCalls(new Call(R.string.result_configuration_success, offline.elapsedMs));

        RecordingStrings connection = new RecordingStrings();
        ApiTestResultFormatter.format(result(ApiTester.TestKind.CONNECTION, PRIVATE_TEXT, 17L, null),
                connection);
        connection.assertCalls(new Call(R.string.result_connection_success, 17L));
        assertFalse(connection.outputContains(PRIVATE_TEXT));

        RecordingStrings translation = new RecordingStrings();
        ApiTestResultFormatter.format(result(ApiTester.TestKind.TRANSLATION, "你好", 23L, null),
                translation);
        translation.assertCalls(new Call(R.string.result_translation_success, 23L),
                new Call(R.string.result_translation, "你好"));
    }

    @Test
    public void failureShowsOnlyTestKindElapsedAndRawOriginalMessage() throws Exception {
        RecordingStrings strings = new RecordingStrings();
        String output = ApiTestResultFormatter.format(
                result(ApiTester.TestKind.TRANSLATION, PRIVATE_TEXT, 13L,
                        failure("响应不是完整合法 JSON", null)), strings);
        strings.assertCalls(
                new Call(R.string.result_kind_translation),
                new Call(R.string.result_test_failure,
                        RecordingStrings.resolved(R.string.result_kind_translation), 13L));
        assertTrue(output.endsWith("\n响应不是完整合法 JSON"));
        assertFalse(output.contains(PRIVATE_TEXT));
    }

    @Test
    public void upstreamErrorBodyIsPassedThroughUnmodified() throws Exception {
        String body = "{\"error\":{\"message\":\"model not found\"}}\nraw detail";
        RecordingStrings strings = new RecordingStrings();
        ApiTestResultFormatter.format(
                result(ApiTester.TestKind.CONNECTION, null, 8L, failure("HTTP 404", body)), strings);
        Call upstream = strings.calls.get(strings.calls.size() - 1);
        assertEquals(R.string.result_upstream_error, upstream.resource);
        assertEquals(Arrays.asList(body), upstream.args);
    }

    @Test
    public void everyTestKindUsesItsLocalizedFailureLabel() throws Exception {
        int[] resources = {R.string.result_kind_configuration, R.string.result_kind_connection,
                R.string.result_kind_translation};
        ApiTester.TestKind[] kinds = ApiTester.TestKind.values();
        for (int i = 0; i < kinds.length; i++) {
            RecordingStrings strings = new RecordingStrings();
            ApiTestResultFormatter.format(result(kinds[i], null, 0L, failure("任务已取消", null)),
                    strings);
            strings.assertCalls(
                    new Call(resources[i]),
                    new Call(R.string.result_test_failure,
                            RecordingStrings.resolved(resources[i]), 0L));
        }
    }

    @Test
    public void offlineConfigurationFailureShowsRawMessageAndNoDraftContent() {
        RecordingStrings strings = new RecordingStrings();
        ApiTester.Result offline = ApiTester.selfCheck(Config.read(new MemoryPrefs()
                .put(Config.KEY_API_URL, PRIVATE_TEXT).put(Config.KEY_API_KEY, PRIVATE_TEXT)
                .put(Config.KEY_EXTRA_HEADERS, PRIVATE_TEXT)));
        assertFalse(offline.ok);
        String output = ApiTestResultFormatter.format(offline, strings);
        strings.assertCalls(
                new Call(R.string.result_kind_configuration),
                new Call(R.string.result_test_failure,
                        RecordingStrings.resolved(R.string.result_kind_configuration),
                        offline.elapsedMs));
        assertTrue(output.endsWith("\n" + offline.failure.message));
        assertFalse(output.contains(PRIVATE_TEXT));
    }

    private static ApiTester.Failure failure(String message, String upstreamBody) throws Exception {
        Constructor<ApiTester.Failure> constructor = ApiTester.Failure.class.getDeclaredConstructor(
                String.class, String.class);
        constructor.setAccessible(true);
        return constructor.newInstance(message, upstreamBody);
    }

    private static ApiTester.Result result(ApiTester.TestKind kind, String translated, long elapsed,
                                          ApiTester.Failure failure) throws Exception {
        Constructor<ApiTester.Result> constructor = ApiTester.Result.class.getDeclaredConstructor(
                ApiTester.TestKind.class, String.class, long.class, ApiTester.Failure.class);
        constructor.setAccessible(true);
        return constructor.newInstance(kind, translated, elapsed, failure);
    }

    private static final class Call {
        final int resource;
        final List<Object> args;

        Call(int resource, Object... args) {
            this.resource = resource;
            this.args = Arrays.asList(args);
        }
    }

    private static final class RecordingStrings implements ApiTestResultFormatter.Strings {
        private final List<Call> calls = new ArrayList<>();

        @Override
        public String get(int resource, Object... args) {
            calls.add(new Call(resource, args));
            return "localized#" + resource + Arrays.toString(args);
        }

        static String resolved(int resource) {
            return "localized#" + resource + "[]";
        }

        void assertCalls(Call... expected) {
            assertEquals("resource call count", expected.length, calls.size());
            for (int index = 0; index < expected.length; index++) {
                assertEquals("resource at " + index, expected[index].resource, calls.get(index).resource);
                assertEquals("arguments at " + index,
                        expected[index].args, calls.get(index).args);
            }
        }

        boolean outputContains(String value) {
            return calls.stream().anyMatch(call -> call.args.toString().contains(value));
        }
    }
}
