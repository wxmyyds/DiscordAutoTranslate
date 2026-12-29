package io.github.wxmyyds.discordautotranslate.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

public class CookieStoreTest {

    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    private static Map<String, List<String>> setCookies(String... values) {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put("Set-Cookie", Arrays.asList(values));
        return map;
    }

    @Test
    public void persistentCookiesSurviveReloadAndSessionCookiesStayInMemoryOnly() throws Exception {
        File file = new File(temp.getRoot(), "dat_cookies.json");
        AtomicLong now = new AtomicLong(1_700_000_000_000L);
        CookieStore writer = new CookieStore(now::get);
        writer.attachFile(file);

        URL url = new URL("https://translate.example.org/translate_a/t");
        writer.saveFromResponse(url, setCookies(
                "NID=abc123; Domain=.example.org; Path=/; Max-Age=3600; Secure",
                "SID=session-only; Path=/translate_a"));

        assertEquals("NID=abc123; SID=session-only", writer.cookieHeader(url));
        assertTrue(file.isFile());

        CookieStore reader = new CookieStore(now::get);
        reader.attachFile(file);
        assertEquals("NID=abc123", reader.cookieHeader(url));
        assertEquals(1, reader.size());
    }

    @Test
    public void domainPathSecureAndExpiryRulesAreEnforced() throws Exception {
        File file = new File(temp.getRoot(), "dat_cookies.json");
        AtomicLong now = new AtomicLong(1_700_000_000_000L);
        CookieStore store = new CookieStore(now::get);
        store.attachFile(file);

        URL origin = new URL("https://translate.example.org/translate_a/t");
        store.saveFromResponse(origin, setCookies(
                "HOST=1; Max-Age=60",
                "DOM=2; Domain=.example.org; Path=/; Max-Age=60; Secure",
                "BAD_DOM=3; Domain=evil.com; Max-Age=60",
                "TLD=4; Domain=.org; Max-Age=60",
                "CRLF=a\r\nb; Path=/; Max-Age=60"));

        assertEquals("HOST=1; DOM=2", store.cookieHeader(origin));
        assertEquals("DOM=2", store.cookieHeader(new URL("https://other.example.org/x")));
        // Secure cookie must not be sent over plain HTTP; HOST default path is /translate_a.
        assertEquals("HOST=1", store.cookieHeader(new URL("http://translate.example.org/translate_a/t")));
        assertNull(store.cookieHeader(new URL("https://evil.com/")));
        // /translate_other does not match HOST's /translate_a path, only DOM's / path.
        assertEquals("DOM=2", store.cookieHeader(new URL("https://translate.example.org/translate_other")));
        assertNull(store.cookieHeader(new URL("http://translate.example.org/translate_other")));

        // Advance past Max-Age=60s and verify expiration & disk pruning.
        now.addAndGet(61_000L);
        assertNull(store.cookieHeader(origin));
        assertEquals(0, store.size());

        CookieStore reloaded = new CookieStore(now::get);
        reloaded.attachFile(file);
        assertNull(reloaded.cookieHeader(origin));
    }

    @Test
    public void maxAgeZeroDeletesExistingCookieFromMemoryAndDisk() throws Exception {
        File file = new File(temp.getRoot(), "dat_cookies.json");
        AtomicLong now = new AtomicLong(1_700_000_000_000L);
        CookieStore store = new CookieStore(now::get);
        store.attachFile(file);

        URL url = new URL("https://translate.example.org/translate_a/t");
        store.saveFromResponse(url, setCookies("NID=old; Path=/; Max-Age=3600"));
        assertEquals("NID=old", store.cookieHeader(url));

        store.saveFromResponse(url, setCookies("NID=; Path=/; Max-Age=0"));
        assertNull(store.cookieHeader(url));

        CookieStore reloaded = new CookieStore(now::get);
        reloaded.attachFile(file);
        assertNull(reloaded.cookieHeader(url));
    }

    @Test
    public void corruptedFileDoesNotCrashAttach() throws Exception {
        File file = new File(temp.getRoot(), "corrupt.json");
        Files.write(file.toPath(), "{not-json".getBytes(StandardCharsets.UTF_8));
        CookieStore store = new CookieStore();
        store.attachFile(file);
        assertEquals(0, store.size());
    }

    @Test
    public void httpTransportSavesSetCookieAndAttachesOnNextRequestWithoutOverridingExplicitCookie()
            throws Exception {
        File file = new File(temp.getRoot(), "http_cookies.json");
        AtomicLong now = new AtomicLong(1_700_000_000_000L);
        CookieStore store = new CookieStore(now::get);
        store.attachFile(file);

        Map<String, String> sentHeaders = new LinkedHashMap<>();
        Map<String, List<String>> responseHeaders = new LinkedHashMap<>();
        responseHeaders.put("Set-Cookie", Collections.singletonList(
                "NID=persisted; Domain=.google.com; Path=/; Max-Age=3600; Secure"));

        Http http = new Http(1000, url -> new FakeCookieConnection(url, responseHeaders, sentHeaders), store);

        // Request 1: receives Set-Cookie from response
        GoogleTranslate.WebRequest web1 = new GoogleTranslate.WebRequest("hi", "zh-CN");
        http.get(Config.GOOGLE_WEB_ENDPOINT + "?" + web1.query, new Http.Headers(),
                new Http.Request(), web1.decoder);
        assertFalse(sentHeaders.containsKey("Cookie"));

        // Request 2 (from a fresh CookieStore reloaded from disk): automatically sends persisted Cookie
        CookieStore reloaded = new CookieStore(now::get);
        reloaded.attachFile(file);
        sentHeaders.clear();
        responseHeaders.clear();
        Http http2 = new Http(1000, url -> new FakeCookieConnection(url, responseHeaders, sentHeaders), reloaded);
        GoogleTranslate.WebRequest web2 = new GoogleTranslate.WebRequest("hi", "zh-CN");
        http2.get(Config.GOOGLE_WEB_ENDPOINT + "?" + web2.query, new Http.Headers(),
                new Http.Request(), web2.decoder);
        assertEquals("NID=persisted", sentHeaders.get("Cookie"));

        // Request 3: explicit Cookie header takes precedence
        sentHeaders.clear();
        Http.Headers explicit = new Http.Headers().add("Cookie", "CUSTOM=1");
        GoogleTranslate.WebRequest web3 = new GoogleTranslate.WebRequest("hi", "zh-CN");
        http2.get(Config.GOOGLE_WEB_ENDPOINT + "?" + web3.query, explicit,
                new Http.Request(), web3.decoder);
        assertEquals("CUSTOM=1", sentHeaders.get("Cookie"));
    }

    private static final class FakeCookieConnection extends HttpURLConnection {
        private final Map<String, List<String>> responseHeaders;
        private final Map<String, String> sentHeaders;
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();

        FakeCookieConnection(URL url, Map<String, List<String>> responseHeaders,
                             Map<String, String> sentHeaders) {
            super(url);
            this.responseHeaders = responseHeaders;
            this.sentHeaders = sentHeaders;
        }

        @Override public void setRequestProperty(String key, String value) {
            sentHeaders.put(key, value);
        }
        @Override public Map<String, List<String>> getHeaderFields() {
            return responseHeaders;
        }
        @Override public void connect() {}
        @Override public boolean usingProxy() { return false; }
        @Override public void disconnect() {}
        @Override public int getResponseCode() { return 200; }
        @Override public OutputStream getOutputStream() { return out; }
        @Override public InputStream getInputStream() {
            return new ByteArrayInputStream("[[\"你好\",\"en\"]]".getBytes(StandardCharsets.UTF_8));
        }
        @Override public InputStream getErrorStream() { return getInputStream(); }
    }
}
