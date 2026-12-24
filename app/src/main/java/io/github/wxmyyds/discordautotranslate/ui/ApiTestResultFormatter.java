package io.github.wxmyyds.discordautotranslate.ui;

import java.util.Objects;

import io.github.wxmyyds.discordautotranslate.R;
import io.github.wxmyyds.discordautotranslate.translate.ApiTester;

/** Sole localized settings-test presentation, including unmodified upstream HTTP error bodies. */
final class ApiTestResultFormatter {
    @FunctionalInterface
    interface Strings {
        String get(int resource, Object... args);
    }

    private ApiTestResultFormatter() {}

    static String format(ApiTester.Result result, Strings strings) {
        if (result.ok) {
            switch (result.testKind) {
                case CONFIGURATION:
                    return strings.get(R.string.result_configuration_success, result.elapsedMs);
                case CONNECTION:
                    return strings.get(R.string.result_connection_success, result.elapsedMs);
                case TRANSLATION:
                    return strings.get(R.string.result_translation_success, result.elapsedMs)
                            + strings.get(R.string.result_translation,
                                    Objects.requireNonNull(result.translated));
                default:
                    throw new AssertionError(result.testKind);
            }
        }
        ApiTester.Failure failure = Objects.requireNonNull(result.failure);
        StringBuilder message = new StringBuilder(strings.get(R.string.result_test_failure,
                strings.get(testKindResource(result.testKind)), result.elapsedMs));
        message.append('\n').append(failure.message);
        if (failure.upstreamErrorBody != null && !failure.upstreamErrorBody.isEmpty()) {
            message.append(strings.get(R.string.result_upstream_error, failure.upstreamErrorBody));
        }
        return message.toString();
    }

    private static int testKindResource(ApiTester.TestKind testKind) {
        switch (testKind) {
            case CONFIGURATION: return R.string.result_kind_configuration;
            case CONNECTION: return R.string.result_kind_connection;
            case TRANSLATION: return R.string.result_kind_translation;
            default: throw new AssertionError(testKind);
        }
    }
}
