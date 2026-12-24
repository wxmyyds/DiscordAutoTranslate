package io.github.wxmyyds.discordautotranslate.translate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.util.Log;

import io.github.wxmyyds.discordautotranslate.core.Config;
import io.github.wxmyyds.discordautotranslate.core.Http;
import io.github.wxmyyds.discordautotranslate.core.MemoryPrefs;
import io.github.wxmyyds.discordautotranslate.core.ProjectLog;
import io.github.wxmyyds.discordautotranslate.core.Protocols;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.SSLHandshakeException;

/** Issue 24: real Call -> engine -> HTTP -> strict decoder, with no live service or UI. */
public class ApiTestDiagnosticsTest {
    private static final String CHAT = Config.PROTOCOL_OPENAI_COMPATIBLE;
    private static final String RESPONSES = Config.PROTOCOL_OPENAI_RESPONSES;
    private static final String ANTHROPIC = Config.PROTOCOL_ANTHROPIC_MESSAGES;
    private static final String[] PROTOCOLS = {CHAT, RESPONSES, ANTHROPIC};
    private static final ApiTester.TestKind[] NETWORK_TESTS = {
            ApiTester.TestKind.CONNECTION, ApiTester.TestKind.TRANSLATION};
    private static final String PRIVATE_INPUT = "private DM \"quote\"\\\nnext";
    private static final String PRIVATE_BODY = "private response body 正文";
    private static final String PRIVATE_URL = "https://private.invalid/private-token/v1";
    private static final String PRIVATE_KEY = "private-api-key";
    private static final String PRIVATE_HEADERS = "X-Private-Tenant: private-header-value";
    private static final String PRIVATE_MESSAGE = "private original exception message";
    private final List<Entry> entries = new ArrayList<>();

    @Before
    public void attachCapturedOutputWithSavedLoggingDisabled() {
        ProjectLog.configure(config(CHAT, false, false));
        ProjectLog.attach((priority, tag, message) -> entries.add(new Entry(priority, tag, message)));
    }

    @After
    public void detachAndDisableLogging() {
        ProjectLog.configure(config(CHAT, false, false));
        ProjectLog.attach(null);
    }

    @Test
    public void offlineAndNetworkConfigurationFailuresShowRawMessagesWithoutIo() throws Exception {
        Config.Snapshot[] invalid = {
                Config.invalidSnapshot(),
                Config.read(new MemoryPrefs().put(Config.KEY_PROTOCOL, "invalid-private-protocol")),
                Config.read(new MemoryPrefs().put(Config.KEY_API_URL, "")),
                Config.read(new MemoryPrefs().put(Config.KEY_API_URL, "invalid-private-url")),
                Config.read(new MemoryPrefs().put(Config.KEY_API_URL, "ftp://private.invalid")),
                Config.read(new MemoryPrefs().put(Config.KEY_EXTRA_HEADERS, "private invalid header")),
                Config.read(new MemoryPrefs().put(Config.KEY_MODEL, "")),
                Config.read(new MemoryPrefs().put(Config.KEY_SYSTEM_PROMPT, ""))
        };
        String[] messages = {
                "配置读取失败，请修复设置后重新加载。",
                "配置内容无效，请检查设置后重新保存。",
                "配置内容无效，请检查设置后重新保存。",
                "API URL 必须以 http:// 或 https:// 开头",
                "API URL 必须以 http:// 或 https:// 开头",
                "额外请求头格式无效（第 1 行）",
                "配置内容无效，请检查设置后重新保存。",
                "配置内容无效，请检查设置后重新保存。"
        };
        for (int i = 0; i < invalid.length; i++) {
            Config.Snapshot cfg = invalid[i];
            assertFailure(ApiTester.selfCheck(cfg), ApiTester.TestKind.CONFIGURATION,
                    messages[i], null);
            Harness harness = new Harness(cfg, url -> {
                throw new AssertionError("Configuration failure must not open HTTP");
            });
            for (ApiTester.TestKind kind : NETWORK_TESTS) {
                assertFailure(harness.call(kind, PRIVATE_INPUT), kind, messages[i], null);
                harness.assertReleased(0);
            }
        }
        assertTrue(entries.isEmpty());
    }

    @Test
    public void malformedHttpUrlsFailOfflineAndActualConfigurationWithoutOpeningHttp() throws Exception {
        for (String protocol : PROTOCOLS) {
            String[] invalidUrls = {"https://[bad", "https://[invalid-host/v1",
                    "https:///v1", "https://private.invalid:65536/v1",
                    "https://private.invalid:-2/v1", "https://private.invalid:abc/v1",
                    "https://private.invalid/private path/v1"};
            for (String invalidUrl : invalidUrls) {
                Config.Snapshot cfg = Config.read(new MemoryPrefs()
                        .put(Config.KEY_API_URL, invalidUrl)
                        .put(Config.KEY_PROTOCOL, protocol).put(Config.KEY_STREAMING, false));
                assertFailure(ApiTester.selfCheck(cfg), ApiTester.TestKind.CONFIGURATION,
                        "API 基础地址或协议无效", null);
                Harness harness = new Harness(cfg, url -> {
                    throw new AssertionError("Malformed URL reached connection factory");
                });
                for (ApiTester.TestKind kind : NETWORK_TESTS) {
                    assertFailure(harness.call(kind, PRIVATE_INPUT), kind,
                            "API 基础地址或协议无效", null);
                    harness.assertReleased(0);
                }
            }
        }
    }

    @Test
    public void allHttpErrorsKeepActualStatusAndPreserveRawErrorBody() throws Exception {
        for (String protocol : PROTOCOLS) {
            for (boolean streaming : new boolean[]{false, true}) {
                for (int status : new int[]{400, 401, 403, 404, 429, 500}) {
                    for (ApiTester.TestKind kind : NETWORK_TESTS) {
                        FakeConnection connection = new FakeConnection(PRIVATE_BODY);
                        connection.status = status;
                        Harness harness = new Harness(config(protocol, streaming, false),
                                url -> connection);
                        ApiTester.Result result = harness.call(kind, PRIVATE_INPUT);
                        assertFailure(result, kind, "HTTP " + status, PRIVATE_BODY);
                        harness.assertReleased(1);
                        assertTrue(connection.disconnected);
                    }
                }
            }
        }
    }

    @Test
    public void dnsTlsAndConnectTimeoutShowTransportMessagesWithoutPrivateCauseText() throws Exception {
        IOException[] errors = {new UnknownHostException(PRIVATE_MESSAGE),
                new SSLHandshakeException(PRIVATE_MESSAGE), new SocketTimeoutException(PRIVATE_MESSAGE)};
        for (IOException error : errors) {
            for (ApiTester.TestKind kind : NETWORK_TESTS) {
                Harness harness = new Harness(config(CHAT, false, false), url -> { throw error; });
                String message = error instanceof SocketTimeoutException
                        ? "请求超时（1000ms）"
                        : "网络错误：" + error.getClass().getSimpleName();
                ApiTester.Result result = harness.call(kind, PRIVATE_INPUT);
                assertFailure(result, kind, message, null);
                assertFalse(result.failure.message.contains(PRIVATE_MESSAGE));
                harness.assertReleased(1);
            }
        }
    }

    @Test
    public void readTimeoutAfterHttp200RejectsPartialTextWithStatusForEveryProtocol() throws Exception {
        for (String protocol : PROTOCOLS) {
            for (ApiTester.TestKind kind : NETWORK_TESTS) {
                byte[] prefix = delta(protocol, PRIVATE_BODY).getBytes(StandardCharsets.UTF_8);
                FakeConnection connection = new FakeConnection(new InputStream() {
                    private int offset;
                    @Override public int read() throws IOException {
                        if (offset < prefix.length) return prefix[offset++] & 255;
                        throw new SocketTimeoutException(PRIVATE_MESSAGE);
                    }
                });
                Harness harness = new Harness(config(protocol, true, false), url -> connection);
                assertFailure(harness.call(kind, PRIVATE_INPUT), kind, "请求超时（1000ms）", null);
                harness.assertReleased(1);
                assertTrue(connection.disconnected);
            }
        }
    }

    @Test
    public void unknownRuntimeBeforeAndAfterStatusReturnsTypeNotMessageOrCause() throws Exception {
        for (ApiTester.TestKind kind : NETWORK_TESTS) {
            Harness before = new Harness(config(CHAT, false, false), url -> {
                throw new IllegalStateException(PRIVATE_MESSAGE);
            });
            assertFailure(before.call(kind, PRIVATE_INPUT), kind,
                    "请求失败：IllegalStateException", null);
            before.assertReleased(1);
            FakeConnection connection = new FakeConnection(new InputStream() {
                @Override public int read() { throw new IllegalArgumentException(PRIVATE_MESSAGE); }
            });
            Harness after = new Harness(config(CHAT, false, false), url -> connection);
            assertFailure(after.call(kind, PRIVATE_INPUT), kind,
                    "请求失败：IllegalArgumentException", null);
            after.assertReleased(1);
            assertTrue(connection.disconnected);
        }
    }

    @Test
    public void bothKindsDecodeAllThreeProtocolsInBothModesButOnlyTranslationReturnsText()
            throws Exception {
        for (String protocol : PROTOCOLS) {
            for (boolean streaming : new boolean[]{false, true}) {
                List<FakeConnection> connections = new ArrayList<>();
                Config.Snapshot cfg = config(protocol, streaming, false);
                Harness harness = new Harness(cfg, url -> {
                    assertEquals(PRIVATE_URL + endpointSuffix(protocol), url.toString());
                    FakeConnection connection = new FakeConnection(response(protocol, streaming, " 你好 "));
                    connections.add(connection);
                    return connection;
                });
                // ApiTester owns the probe: private, empty or absent UI input cannot change the request.
                // Same engine and repeated content: every Call must still open a fresh request.
                for (String input : new String[]{PRIVATE_INPUT, "", null, " \n\t"}) {
                    assertSuccess(harness.call(ApiTester.TestKind.CONNECTION, input),
                            ApiTester.TestKind.CONNECTION, null);
                }
                assertSuccess(harness.call(ApiTester.TestKind.TRANSLATION, ApiTester.DEFAULT_TEST_TEXT),
                        ApiTester.TestKind.TRANSLATION, "你好");
                harness.assertReleased(5);
                JSONObject expected = new JSONObject(connections.get(0).output.toString("UTF-8"));
                assertRequest(expected, cfg, ApiTester.DEFAULT_TEST_TEXT);
                for (FakeConnection connection : connections) {
                    JSONObject actual = new JSONObject(connection.output.toString("UTF-8"));
                    assertEquals(expected.toString(), actual.toString());
                    assertRequest(actual, cfg, ApiTester.DEFAULT_TEST_TEXT);
                    assertEquals(streaming ? "text/event-stream" : "application/json",
                            connection.getRequestProperty("Accept"));
                    assertFalse(connection.getUseCaches());
                    assertFalse(connection.getInstanceFollowRedirects());
                    assertEquals("POST", connection.getRequestMethod());
                    assertEquals(1, connection.outputOpens);
                    assertTrue(connection.disconnected);
                }
            }
        }
    }

    @Test
    public void connectionAcceptsWrapperPollutionAndPlaceholderButTranslationRejectsSameResponse()
            throws Exception {
        for (String protocol : PROTOCOLS) {
            for (boolean streaming : new boolean[]{false, true}) {
                for (String text : new String[]{"<translate>你好</translate>", "前言 <translate>你好",
                        "你好</translate>", "XXXX", "<s1>你好</s1>"}) {
                    List<FakeConnection> connections = new ArrayList<>();
                    Config.Snapshot cfg = config(protocol, streaming, false);
                    Harness harness = new Harness(cfg, url -> {
                        FakeConnection connection = new FakeConnection(response(protocol, streaming, text));
                        connections.add(connection);
                        return connection;
                    });
                    assertSuccess(harness.call(ApiTester.TestKind.CONNECTION, PRIVATE_INPUT),
                            ApiTester.TestKind.CONNECTION, null);
                    assertFailure(harness.call(ApiTester.TestKind.TRANSLATION, ApiTester.DEFAULT_TEST_TEXT),
                            ApiTester.TestKind.TRANSLATION,
                            "译文未通过防损坏校验：" + translationViolation(text), null);
                    harness.assertReleased(2);
                    JSONObject connectionBody = new JSONObject(connections.get(0).output.toString("UTF-8"));
                    JSONObject translationBody = new JSONObject(connections.get(1).output.toString("UTF-8"));
                    assertEquals(connectionBody.toString(), translationBody.toString());
                    assertRequest(connectionBody, cfg, ApiTester.DEFAULT_TEST_TEXT);
                    for (FakeConnection connection : connections) {
                        assertEquals(1, connection.outputOpens);
                        assertFalse(connection.getUseCaches());
                        assertFalse(connection.getInstanceFollowRedirects());
                        assertTrue(connection.disconnected);
                    }
                }
            }
        }
    }

    @Test
    public void connectionNeverBypassesJsonStructureModeOrCompletionValidation() throws Exception {
        for (String protocol : PROTOCOLS) {
            for (boolean streaming : new boolean[]{false, true}) {
                assertResponseFailure(protocol, streaming, streaming ? "data: {\n\n" : "{",
                        "响应不是完整合法 JSON");
                for (Object value : new Object[]{42, true, new JSONObject(), new org.json.JSONArray()}) {
                    assertResponseFailure(protocol, streaming, badTextType(protocol, streaming, value),
                            badTextTypeMessage(protocol, streaming, value));
                }
                // Chat SSE null content is explicitly optional, unlike required JSON/text fields.
                if (!streaming || !CHAT.equals(protocol)) {
                    assertResponseFailure(protocol, streaming,
                            badTextType(protocol, streaming, JSONObject.NULL),
                            badTextTypeMessage(protocol, streaming, JSONObject.NULL));
                }
                assertResponseFailure(protocol, streaming, response(protocol, !streaming, PRIVATE_BODY),
                        streaming ? incompleteMessage(protocol) : "响应不是完整合法 JSON");
                assertResponseFailure(protocol, streaming, stopped(protocol, streaming),
                        stoppedMessage(protocol));
                assertResponseFailure(protocol, streaming, errorResponse(protocol, streaming),
                        streaming ? "服务返回流式错误事件"
                                : RESPONSES.equals(protocol) ? "Responses 生成失败或不完整"
                                : "服务返回 JSON 错误响应");
                assertResponseFailure(protocol, streaming, "",
                        streaming ? incompleteMessage(protocol) : "响应体为空");
                assertResponseFailure(protocol, streaming, response(protocol, streaming, " \n\t "),
                        "提取到的译文为空");
                assertResponseFailure(protocol, streaming, response(protocol, streaming, ""),
                        "提取到的译文为空");
            }
            assertResponseFailure(protocol, true, delta(protocol, PRIVATE_BODY),
                    incompleteMessage(protocol));
            String completed = terminal(protocol, PRIVATE_BODY);
            assertResponseFailure(protocol, true, delta(protocol, PRIVATE_BODY)
                            + completed.substring(0, completed.length() - 1),
                    incompleteMessage(protocol));
        }
    }

    @Test
    public void emptyTranslationInputHasStatusZeroAndDoesNotOpenHttp() throws Exception {
        Harness harness = new Harness(config(CHAT, false, false), url -> {
            throw new AssertionError("Empty input opened HTTP");
        });
        for (String input : new String[]{null, "", " \n\t "}) {
            assertFailure(harness.call(ApiTester.TestKind.TRANSLATION, input),
                    ApiTester.TestKind.TRANSLATION, "原文为空，无需翻译", null);
            harness.assertReleased(0);
        }
    }

    @Test
    public void savedLoggingGateControlsOfflineStartHttpAndCompletionAndNeverLogsContent()
            throws Exception {
        for (boolean enabled : new boolean[]{true, false, true}) {
            Config.Snapshot cfg = config(CHAT, false, enabled);
            ProjectLog.configure(cfg);
            entries.clear();
            assertSuccess(ApiTester.selfCheck(cfg), ApiTester.TestKind.CONFIGURATION, null);
            assertEntries(enabled, "api.test.start test=CONFIGURATION protocol=" + CHAT + " streaming=false",
                    "api.test.complete test=CONFIGURATION outcome=SUCCESS");
            for (String protocol : PROTOCOLS) {
                for (boolean streaming : new boolean[]{false, true}) {
                    cfg = config(protocol, streaming, enabled);
                    // Only an explicitly saved snapshot configures the real global log gate.
                    ProjectLog.configure(cfg);
                    entries.clear();
                    List<FakeConnection> connections = new ArrayList<>();
                    Harness harness = new Harness(cfg, url -> {
                        FakeConnection connection = new FakeConnection(response(protocol, streaming, PRIVATE_BODY));
                        connections.add(connection);
                        return connection;
                    });
                    assertSuccess(harness.call(ApiTester.TestKind.TRANSLATION, PRIVATE_INPUT),
                            ApiTester.TestKind.TRANSLATION, PRIVATE_BODY);
                    FakeConnection connection = connections.get(0);
                    assertRequest(new JSONObject(connection.output.toString("UTF-8")), cfg, PRIVATE_INPUT);
                    assertEquals(ANTHROPIC.equals(protocol) ? PRIVATE_KEY : "Bearer " + PRIVATE_KEY,
                            connection.getRequestProperty(ANTHROPIC.equals(protocol) ? "x-api-key" : "Authorization"));
                    assertEquals("private-header-value", connection.getRequestProperty("X-Private-Tenant"));
                    assertEntries(enabled, start(ApiTester.TestKind.TRANSLATION, protocol, streaming),
                            "api.http.response httpStatus=200",
                            "api.test.complete test=TRANSLATION outcome=SUCCESS");
                    harness.assertReleased(1);
                    entries.clear();
                    assertSuccess(harness.call(ApiTester.TestKind.CONNECTION, PRIVATE_INPUT),
                            ApiTester.TestKind.CONNECTION, null);
                    assertEntries(enabled, start(ApiTester.TestKind.CONNECTION, protocol, streaming),
                            "api.http.response httpStatus=200",
                            "api.test.complete test=CONNECTION outcome=SUCCESS");
                    harness.assertReleased(2);
                }
            }
        }
    }

    @Test
    public void unsavedCallLoggingFlagCannotOverrideTheSavedProjectLogGate() throws Exception {
        for (boolean savedEnabled : new boolean[]{false, true}) {
            ProjectLog.configure(config(CHAT, false, savedEnabled));
            entries.clear();
            // The settings form snapshot may disagree with the saved logger configuration.
            Config.Snapshot unsaved = config(CHAT, false, !savedEnabled);
            FakeConnection connection = new FakeConnection(response(CHAT, false, PRIVATE_BODY));
            Harness harness = new Harness(unsaved, url -> connection);
            assertSuccess(harness.call(ApiTester.TestKind.CONNECTION, PRIVATE_INPUT),
                    ApiTester.TestKind.CONNECTION, null);
            assertEntries(savedEnabled, start(ApiTester.TestKind.CONNECTION, CHAT, false),
                    "api.http.response httpStatus=200", "api.test.complete test=CONNECTION outcome=SUCCESS");
            harness.assertReleased(1);
        }
    }

    @Test
    public void capturedFailureLogsIncludeExactUpstreamBodyWhenEnabled()
            throws Exception {
        for (boolean enabled : new boolean[]{false, true}) {
            Config.Snapshot cfg = config(CHAT, false, enabled);
            ProjectLog.configure(cfg);
            for (ApiTester.TestKind kind : NETWORK_TESTS) {
                entries.clear();
                Harness network = new Harness(cfg, url -> { throw new UnknownHostException(PRIVATE_MESSAGE); });
                ApiTester.Result result = network.call(kind, PRIVATE_INPUT);
                assertFailure(result, kind, "网络错误：UnknownHostException", null);
                assertEntries(enabled, start(kind, CHAT, false), completion(result));
                network.assertReleased(1);

                entries.clear();
                Harness unknown = new Harness(cfg, url -> { throw new IllegalStateException(PRIVATE_MESSAGE); });
                result = unknown.call(kind, PRIVATE_INPUT);
                assertFailure(result, kind, "请求失败：IllegalStateException", null);
                assertEntries(enabled, start(kind, CHAT, false), completion(result));
                unknown.assertReleased(1);

                for (int status : new int[]{200, 401, 429, 500}) {
                    entries.clear();
                    FakeConnection connection = new FakeConnection(status == 200
                            ? "{\"error\":{\"message\":" + JSONObject.quote(PRIVATE_BODY) + "}}"
                            : PRIVATE_BODY);
                    connection.status = status;
                    Harness http = new Harness(cfg, url -> connection);
                    result = http.call(kind, PRIVATE_INPUT);
                    assertFailure(result, kind, status == 200
                                    ? "服务返回 JSON 错误响应" : "HTTP " + status,
                            status == 200 ? null : PRIVATE_BODY);
                    if (status == 200) {
                        assertEntries(enabled, start(kind, CHAT, false),
                                "api.http.response httpStatus=200", completion(result));
                    } else {
                        assertEntries(enabled, start(kind, CHAT, false),
                                "api.http.response httpStatus=" + status,
                                "api.upstream.error body=" + PRIVATE_BODY,
                                completion(result));
                    }
                    http.assertReleased(1);
                }
            }
            entries.clear();
            ApiTester.Result offline = ApiTester.selfCheck(Config.invalidSnapshot());
            assertFailure(offline, ApiTester.TestKind.CONFIGURATION,
                    "配置读取失败，请修复设置后重新加载。", null);
            assertEntries(enabled, "api.test.start test=CONFIGURATION protocol=" + CHAT + " streaming=true",
                    completion(offline));
        }
        // A saved invalid configuration is not allowed to leave an earlier enabled gate open.
        ProjectLog.configure(config(CHAT, false, true));
        ProjectLog.configure(Config.read(new MemoryPrefs().put(Config.KEY_LOGGING_ENABLED, true)
                .put(Config.KEY_PROTOCOL, "private invalid protocol")));
        entries.clear();
        ApiTester.selfCheck(Config.invalidSnapshot());
        assertTrue(entries.isEmpty());
    }

    @Test
    public void decoderValidationEmptyAndTimeoutFailuresKeepHttp200InCapturedSafeLogs()
            throws Exception {
        for (boolean enabled : new boolean[]{false, true}) {
            for (String protocol : PROTOCOLS) {
                for (boolean streaming : new boolean[]{false, true}) {
                    Config.Snapshot cfg = config(protocol, streaming, enabled);
                    ProjectLog.configure(cfg);
                    for (String text : new String[]{"", "XXXX", "<translate>" + PRIVATE_BODY,
                            "</translate>" + PRIVATE_BODY}) {
                        for (ApiTester.TestKind kind : NETWORK_TESTS) {
                            entries.clear();
                            FakeConnection connection = new FakeConnection(response(protocol, streaming, text));
                            Harness harness = new Harness(cfg, url -> connection);
                            ApiTester.Result result = harness.call(kind, PRIVATE_INPUT);
                            if (kind == ApiTester.TestKind.CONNECTION && !text.isEmpty()) {
                                assertSuccess(result, kind, null);
                                assertEntries(enabled, start(kind, protocol, streaming),
                                        "api.http.response httpStatus=200",
                                        "api.test.complete test=CONNECTION outcome=SUCCESS");
                            } else {
                                assertFailure(result, kind, text.isEmpty()
                                        ? "提取到的译文为空"
                                        : "译文未通过防损坏校验：" + translationViolation(text), null);
                                assertEntries(enabled, start(kind, protocol, streaming),
                                        "api.http.response httpStatus=200", completion(result));
                            }
                            harness.assertReleased(1);
                        }
                    }
                    for (ApiTester.TestKind kind : NETWORK_TESTS) {
                        for (String body : new String[]{stopped(protocol, streaming),
                                streaming ? delta(protocol, PRIVATE_BODY) : "{"}) {
                            entries.clear();
                            FakeConnection connection = new FakeConnection(body);
                            Harness harness = new Harness(cfg, url -> connection);
                            ApiTester.Result result = harness.call(kind, PRIVATE_INPUT);
                            boolean generationStopped = body.equals(stopped(protocol, streaming));
                            assertFailure(result, kind, generationStopped
                                    ? stoppedMessage(protocol)
                                    : streaming ? incompleteMessage(protocol)
                                    : "响应不是完整合法 JSON", null);
                            assertEntries(enabled, start(kind, protocol, streaming),
                                    "api.http.response httpStatus=200", completion(result));
                            harness.assertReleased(1);
                        }
                        entries.clear();
                        FakeConnection connection = new FakeConnection(new InputStream() {
                            @Override public int read() throws IOException {
                                throw new SocketTimeoutException(PRIVATE_MESSAGE);
                            }
                        });
                        Harness harness = new Harness(cfg, url -> connection);
                        ApiTester.Result result = harness.call(kind, PRIVATE_INPUT);
                        assertFailure(result, kind, "请求超时（1000ms）", null);
                        assertEntries(enabled, start(kind, protocol, streaming),
                                "api.http.response httpStatus=200", completion(result));
                        harness.assertReleased(1);
                    }
                }
            }
        }
    }

    @Test
    public void lengthRatioFailureDoesNotLeakInputResponseCountsOrHashesInResultOrLogs()
            throws Exception {
        String input = PRIVATE_INPUT.repeat(4);
        for (boolean enabled : new boolean[]{false, true}) {
            Config.Snapshot cfg = config(CHAT, false, enabled);
            ProjectLog.configure(cfg);
            entries.clear();
            FakeConnection connection = new FakeConnection(response(CHAT, false, "译"));
            Harness harness = new Harness(cfg, url -> connection);
            ApiTester.Result result = harness.call(ApiTester.TestKind.TRANSLATION, input);
            assertFailure(result, ApiTester.TestKind.TRANSLATION,
                    "译文未通过防损坏校验：译文长度异常（1/" + input.length() + "）：疑似内容丢失",
                    null);
            assertEntries(enabled, start(ApiTester.TestKind.TRANSLATION, CHAT, false),
                    "api.http.response httpStatus=200", completion(result));
            for (Entry entry : entries) {
                assertFalse(entry.message.contains(Integer.toString(input.length())));
                assertFalse(entry.message.contains("1/"));
                assertFalse(entry.message.contains(sha256(input)));
                assertFalse(entry.message.contains(Integer.toString(input.hashCode())));
            }
            harness.assertReleased(1);
        }
    }

    @Test
    public void queuedCancellationKeepsItsTestKindAndCannotAcquireIoOrInterruptCaller()
            throws Exception {
        ProjectLog.configure(config(CHAT, false, true));
        for (ApiTester.TestKind kind : NETWORK_TESTS) {
            entries.clear();
            Harness harness = new Harness(config(CHAT, false, true), url -> {
                throw new AssertionError("Queued cancellation opened HTTP");
            });
            ApiTester.Call call = harness.newCall(kind, PRIVATE_INPUT);
            call.cancel();
            ApiTester.Result result = call.call();
            assertFailure(result, kind, "任务已取消", null);
            assertEntries(true, completion(result));
            assertFalse(Thread.currentThread().isInterrupted());
            harness.assertReleased(0);
        }
    }

    @Test
    public void connectionCancellationDisconnectsActiveIoAndLateCancelCannotInterruptNextJob()
            throws Exception {
        CountDownLatch reading = new CountDownLatch(1);
        CountDownLatch disconnectSignal = new CountDownLatch(1);
        FakeConnection connection = new FakeConnection(new InputStream() {
            @Override public int read() throws IOException {
                reading.countDown();
                while (true) {
                    try {
                        if (!disconnectSignal.await(5, TimeUnit.SECONDS)) {
                            throw new IOException("Controlled read not released");
                        }
                        throw new IOException(PRIVATE_MESSAGE);
                    } catch (InterruptedException ignored) {
                        // The real request handle, not interruption, must release this read.
                    }
                }
            }
        }) {
            @Override public void disconnect() {
                super.disconnect();
                disconnectSignal.countDown();
            }
        };
        Harness harness = new Harness(config(CHAT, true, false), url -> connection);
        ApiTester.Call call = harness.newCall(ApiTester.TestKind.CONNECTION, PRIVATE_INPUT);
        CountDownLatch nextJob = new CountDownLatch(1);
        CountDownLatch releaseNext = new CountDownLatch(1);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<ApiTester.Result> future = executor.submit(call);
            assertTrue(reading.await(2, TimeUnit.SECONDS));
            assertEquals(1, harness.active().size());
            call.cancel();
            assertFailure(future.get(2, TimeUnit.SECONDS), ApiTester.TestKind.CONNECTION,
                    "任务已取消", null);
            harness.assertReleased(1);
            assertTrue(connection.disconnected);
            Field worker = ApiTester.Call.class.getDeclaredField("worker");
            worker.setAccessible(true);
            assertNull(worker.get(call));
            Future<Boolean> next = executor.submit(() -> {
                nextJob.countDown();
                try {
                    return !releaseNext.await(2, TimeUnit.SECONDS);
                } catch (InterruptedException interrupted) {
                    return true;
                }
            });
            assertTrue(nextJob.await(2, TimeUnit.SECONDS));
            call.cancel();
            releaseNext.countDown();
            assertFalse(next.get(2, TimeUnit.SECONDS));
        } finally {
            disconnectSignal.countDown();
            releaseNext.countDown();
            executor.shutdownNow();
        }
    }

    private static Config.Snapshot config(String protocol, boolean streaming, boolean logging) {
        return Config.read(new MemoryPrefs().put(Config.KEY_API_URL, PRIVATE_URL)
                .put(Config.KEY_API_KEY, PRIVATE_KEY).put(Config.KEY_EXTRA_HEADERS, PRIVATE_HEADERS)
                .put(Config.KEY_PROTOCOL, protocol).put(Config.KEY_STREAMING, streaming)
                .put(Config.KEY_LOGGING_ENABLED, logging));
    }

    private static void assertSuccess(ApiTester.Result result, ApiTester.TestKind kind, String text) {
        assertTrue(result.ok);
        assertEquals(kind, result.testKind);
        assertEquals(text, result.translated);
        assertNull(result.failure);
        assertTrue(result.elapsedMs >= 0);
    }

    private static void assertFailure(ApiTester.Result result, ApiTester.TestKind testKind,
                                      String expectedMessage, String upstreamBody) {
        assertFalse(result.ok);
        assertEquals(testKind, result.testKind);
        assertNull(result.translated);
        assertTrue(result.elapsedMs >= 0);
        assertNotNull(result.failure);
        assertEquals(expectedMessage, result.failure.message);
        assertEquals(upstreamBody, result.failure.upstreamErrorBody);
        // Retained failure state carries only the raw message and optional upstream body.
        Set<String> fields = new HashSet<>();
        for (Field field : ApiTester.Failure.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            assertTrue(Modifier.isFinal(field.getModifiers()));
            field.setAccessible(true);
            Object value;
            try {
                value = field.get(result.failure);
            } catch (IllegalAccessException e) {
                throw new AssertionError(e);
            }
            assertFalse(value instanceof Throwable);
            assertTrue(value == null || value instanceof String);
            fields.add(field.getName());
        }
        assertEquals(new HashSet<>(Arrays.asList("message", "upstreamErrorBody")), fields);
    }

    private static void assertResponseFailure(String protocol, boolean streaming, String response,
                                              String expectedMessage) throws Exception {
        for (ApiTester.TestKind testKind : NETWORK_TESTS) {
            FakeConnection connection = new FakeConnection(response);
            Harness harness = new Harness(config(protocol, streaming, false), url -> connection);
            assertFailure(harness.call(testKind, PRIVATE_INPUT), testKind, expectedMessage, null);
            harness.assertReleased(1);
            assertTrue(connection.disconnected);
        }
    }

    private static String incompleteMessage(String protocol) {
        return "流式响应不完整：未收到结束事件（"
                + (RESPONSES.equals(protocol) ? "response.completed"
                : ANTHROPIC.equals(protocol) ? "message_stop" : "[DONE]") + "）";
    }

    private static String stoppedMessage(String protocol) {
        if (RESPONSES.equals(protocol)) return "Responses 生成失败或不完整";
        return ANTHROPIC.equals(protocol)
                ? "生成被截断（stop_reason 非正常结束），译文不完整"
                : "生成被截断（finish_reason 非正常结束），译文不完整";
    }

    private static String translationViolation(String text) {
        if (text.contains(Protocols.WRAPPER_OPEN) || text.contains(Protocols.WRAPPER_CLOSE)) {
            return "译文包含包装标签";
        }
        if (text.contains("<s1>")) return "译文中残留分段标记";
        return "译文含模板占位符";
    }

    private static void assertRequest(JSONObject request, Config.Snapshot cfg, String text)
            throws Exception {
        assertEquals(cfg.model, request.getString("model"));
        assertEquals(cfg.streaming, request.getBoolean("stream"));
        String wrapped = Protocols.WRAPPER_OPEN + text + Protocols.WRAPPER_CLOSE;
        String prompt = Config.defaultSystemPromptFor(cfg.targetLang) + "\n\n" + Protocols.WRAPPER_RULE;
        if (RESPONSES.equals(cfg.protocol)) {
            assertEquals(wrapped, request.getString("input"));
            assertEquals(prompt, request.getString("instructions"));
        } else {
            int user = ANTHROPIC.equals(cfg.protocol) ? 0 : 1;
            assertEquals(wrapped, request.getJSONArray("messages").getJSONObject(user).getString("content"));
            assertEquals("user", request.getJSONArray("messages").getJSONObject(user).getString("role"));
            assertEquals(prompt, user == 0 ? request.getString("system")
                    : request.getJSONArray("messages").getJSONObject(0).getString("content"));
        }
    }

    // Response fixtures describe the wire contracts; all interpretation is production code.
    private static String json(String protocol, String text) {
        String quoted = JSONObject.quote(text);
        if (CHAT.equals(protocol)) return "{\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":" + quoted + "}}]}";
        if (ANTHROPIC.equals(protocol)) return "{\"stop_reason\":\"end_turn\",\"content\":[{\"type\":\"text\",\"text\":" + quoted + "}]}";
        return "{\"status\":\"completed\",\"output\":[{\"id\":\"msg_1\",\"type\":\"message\",\"content\":[{\"type\":\"output_text\",\"text\":" + quoted + "}]}]}";
    }

    private static String delta(String protocol, String text) {
        String quoted = JSONObject.quote(text);
        if (CHAT.equals(protocol)) return "data: {\"choices\":[{\"delta\":{\"content\":" + quoted + "}}]}\n\n";
        if (ANTHROPIC.equals(protocol)) return "event: content_block_delta\ndata: {\"type\":\"content_block_delta\",\"delta\":{\"type\":\"text_delta\",\"text\":" + quoted + "}}\n\n";
        return "event: response.output_text.delta\ndata: {\"type\":\"response.output_text.delta\",\"sequence_number\":0,\"output_index\":0,\"content_index\":0,\"item_id\":\"msg_1\",\"delta\":" + quoted + "}\n\n";
    }

    private static String terminal(String protocol, String text) {
        if (CHAT.equals(protocol)) return "data: [DONE]\n\n";
        if (ANTHROPIC.equals(protocol)) return "event: message_stop\ndata: {\"type\":\"message_stop\"}\n\n";
        return "event: response.completed\ndata: {\"type\":\"response.completed\",\"sequence_number\":1,\"response\":" + json(protocol, text) + "}\n\n";
    }

    private static String response(String protocol, boolean streaming, String text) {
        return streaming ? delta(protocol, text) + terminal(protocol, text) : json(protocol, text);
    }

    private static String badTextTypeMessage(String protocol, boolean streaming, Object value) {
        if (streaming) {
            if (CHAT.equals(protocol)) return "路径 choices.0.delta.content 的值不是字符串";
            if (ANTHROPIC.equals(protocol)) return "路径 delta.text 的值不是字符串";
            return "路径 delta 的值不是字符串";
        }
        if (CHAT.equals(protocol)) return "路径 choices.0.message.content 的值不是字符串";
        if (ANTHROPIC.equals(protocol)) return "路径 content.0.text 的值不是字符串";
        return "路径 content.text 的值不是字符串";
    }

    private static String badTextType(String protocol, boolean streaming, Object value) throws Exception {
        if (streaming) {
            JSONObject frame = new JSONObject(delta(protocol, "text").split("data: ", 2)[1].trim());
            if (CHAT.equals(protocol)) frame.getJSONArray("choices").getJSONObject(0)
                    .getJSONObject("delta").put("content", value);
            else if (ANTHROPIC.equals(protocol)) frame.getJSONObject("delta").put("text", value);
            else frame.put("delta", value);
            return "data: " + frame + "\n\n" + terminal(protocol, "text");
        }
        JSONObject body = new JSONObject(json(protocol, "text"));
        if (CHAT.equals(protocol)) body.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").put("content", value);
        else if (ANTHROPIC.equals(protocol)) body.getJSONArray("content").getJSONObject(0).put("text", value);
        else body.getJSONArray("output").getJSONObject(0).getJSONArray("content")
                .getJSONObject(0).put("text", value);
        return body.toString();
    }

    private static String stopped(String protocol, boolean streaming) throws Exception {
        if (streaming) {
            String event = CHAT.equals(protocol) ? "data: {\"choices\":[{\"finish_reason\":\"length\"}]}\n\n"
                    : ANTHROPIC.equals(protocol) ? "data: {\"type\":\"message_delta\",\"delta\":{\"stop_reason\":\"max_tokens\"}}\n\n"
                    : "data: {\"type\":\"response.incomplete\",\"sequence_number\":1,\"response\":{\"status\":\"incomplete\"}}\n\n";
            return delta(protocol, PRIVATE_BODY) + event;
        }
        JSONObject body = new JSONObject(json(protocol, PRIVATE_BODY));
        if (CHAT.equals(protocol)) body.getJSONArray("choices").getJSONObject(0).put("finish_reason", "length");
        else body.put(ANTHROPIC.equals(protocol) ? "stop_reason" : "status",
                ANTHROPIC.equals(protocol) ? "max_tokens" : "incomplete");
        return body.toString();
    }

    private static String errorResponse(String protocol, boolean streaming) throws Exception {
        if (streaming) return delta(protocol, PRIVATE_BODY) + "event: error\ndata: "
                + JSONObject.quote(PRIVATE_BODY) + "\n\n";
        return new JSONObject(json(protocol, PRIVATE_BODY)).put("error",
                new JSONObject().put("message", PRIVATE_BODY)).toString();
    }

    private static String endpointSuffix(String protocol) {
        return CHAT.equals(protocol) ? "/chat/completions" : ANTHROPIC.equals(protocol) ? "/messages" : "/responses";
    }

    private static String start(ApiTester.TestKind kind, String protocol, boolean streaming) {
        return "api.test.start test=" + kind + " protocol=" + protocol + " streaming=" + streaming;
    }

    private static String completion(ApiTester.Result result) {
        return "api.test.complete test=" + result.testKind + " outcome=FAILURE";
    }

    private void assertEntries(boolean enabled, String... messages) throws Exception {
        assertEquals(enabled ? messages.length : 0, entries.size());
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            assertEquals("DiscordAutoTranslate", entry.tag);
            assertEquals(messages[i], entry.message);
            boolean upstreamBodyLine = entry.message.startsWith("api.upstream.error body=");
            assertEquals(messages[i].contains("outcome=FAILURE") || upstreamBodyLine
                    ? Log.WARN : Log.INFO, entry.priority);
            if (!upstreamBodyLine) for (String secret : new String[]{PRIVATE_INPUT, PRIVATE_BODY, PRIVATE_URL, PRIVATE_KEY,
                    PRIVATE_HEADERS, "private-header-value", PRIVATE_MESSAGE, "private DM",
                    "private response", "private.invalid", ApiTester.DEFAULT_TEST_TEXT}) {
                assertFalse(entry.message.contains(secret));
                assertFalse(entry.message.contains(sha256(secret)));
                assertFalse(entry.message.contains(Integer.toString(secret.hashCode())));
            }
            // Exact full-line assertions also rule out length ratios, counts and extra hashes.
            assertFalse(entry.message.contains("length="));
            assertFalse(entry.message.contains("hash="));
        }
    }

    private static String sha256(String value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) hex.append(String.format(java.util.Locale.US, "%02x", b & 255));
        return hex.toString();
    }

    private interface Factory { HttpURLConnection open(URL url) throws IOException; }

    /** Reflection is only for the existing core-package HTTP seam and ownership observation. */
    private static final class Harness {
        final Config.Snapshot cfg;
        final JsonApiEngine engine;
        final AtomicInteger opens = new AtomicInteger();

        Harness(Config.Snapshot cfg, Factory factory) throws Exception {
            this.cfg = cfg;
            Class<?> type = Class.forName(Http.class.getName() + "$ConnectionFactory");
            Object connections = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type},
                    (proxy, method, args) -> {
                        opens.incrementAndGet();
                        return factory.open((URL) args[0]);
                    });
            Constructor<Http> constructor = Http.class.getDeclaredConstructor(int.class, type);
            constructor.setAccessible(true);
            engine = new JsonApiEngine(cfg, constructor.newInstance(1000, connections));
        }

        ApiTester.Call newCall(ApiTester.TestKind kind, String text) {
            return new ApiTester.Call(engine, kind, text, cfg);
        }

        ApiTester.Result call(ApiTester.TestKind kind, String text) {
            return newCall(kind, text).call();
        }

        Map<?, ?> active() throws Exception {
            Field field = JsonApiEngine.class.getDeclaredField("active");
            field.setAccessible(true);
            return (Map<?, ?>) field.get(engine);
        }

        void assertReleased(int expectedOpens) throws Exception {
            assertEquals(expectedOpens, opens.get());
            assertTrue(active().isEmpty());
        }
    }

    private static class FakeConnection extends HttpURLConnection {
        final InputStream input;
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        int status = 200;
        int outputOpens;
        volatile boolean disconnected;

        FakeConnection(String response) throws IOException {
            this(new ByteArrayInputStream(response.getBytes(StandardCharsets.UTF_8)));
        }

        FakeConnection(InputStream input) throws IOException {
            super(new URL(PRIVATE_URL));
            this.input = input;
        }

        @Override public void connect() { }
        @Override public boolean usingProxy() { return false; }
        @Override public void disconnect() { disconnected = true; }
        @Override public int getResponseCode() { return status; }
        @Override public InputStream getInputStream() { return input; }
        @Override public InputStream getErrorStream() { return input; }
        @Override public OutputStream getOutputStream() { outputOpens++; return output; }
    }

    private static final class Entry {
        final int priority;
        final String tag;
        final String message;

        Entry(int priority, String tag, String message) {
            this.priority = priority;
            this.tag = tag;
            this.message = message;
        }
    }
}
