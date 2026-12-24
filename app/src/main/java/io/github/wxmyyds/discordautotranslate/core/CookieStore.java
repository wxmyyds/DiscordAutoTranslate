package io.github.wxmyyds.discordautotranslate.core;

import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.HttpCookie;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 进程内 + 本地文件持久化的轻量 Cookie 存储。
 *
 * <p>仅用于当前模块自身的 {@link Http} 请求，不依赖也不修改全局
 * {@link java.net.CookieHandler}，避免与 Discord 宿主自身网络栈冲突。
 * 持久化采用临时文件写入 + 原子替换；存储文件尚未配置时仅在内存中保存。</p>
 */
public final class CookieStore {

    private static final int MAX_COOKIES = 256;
    private static final CookieStore SHARED = new CookieStore();

    private static final class Entry {
        final String name;
        final String value;
        final String domain;
        final String path;
        final boolean hostOnly;
        final boolean secure;
        /** Unix 毫秒时间戳；{@code Long.MAX_VALUE} 表示会话级 Cookie（不落盘）。 */
        final long expiresAtMs;

        Entry(String name, String value, String domain, String path,
              boolean hostOnly, boolean secure, long expiresAtMs) {
            this.name = name;
            this.value = value;
            this.domain = domain;
            this.path = path;
            this.hostOnly = hostOnly;
            this.secure = secure;
            this.expiresAtMs = expiresAtMs;
        }

        boolean isPersistent() {
            return expiresAtMs != Long.MAX_VALUE;
        }

        boolean isExpired(long nowMs) {
            return isPersistent() && expiresAtMs <= nowMs;
        }

        String key() {
            return domain + "\0" + path + "\0" + name;
        }

        boolean matches(String host, String reqPath, boolean https) {
            if (secure && !https) return false;
            if (!domainMatches(host)) return false;
            return pathMatches(reqPath);
        }

        private boolean domainMatches(String host) {
            if (hostOnly) return host.equals(domain);
            return host.equals(domain) || host.endsWith("." + domain);
        }

        private boolean pathMatches(String reqPath) {
            if (reqPath.equals(path)) return true;
            if (!reqPath.startsWith(path)) return false;
            return path.endsWith("/") || reqPath.charAt(path.length()) == '/';
        }
    }

    @FunctionalInterface
    interface Clock {
        long nowMs();
    }

    private final Clock clock;
    private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>();
    @Nullable
    private File storageFile;

    public static CookieStore shared() {
        return SHARED;
    }

    CookieStore() {
        this(System::currentTimeMillis);
    }

    CookieStore(Clock clock) {
        this.clock = clock;
    }

    /** 绑定持久化文件路径并加载已有未过期 Cookie；传 null 解绑（不删除文件）。 */
    public synchronized void attachFile(@Nullable File file) {
        if (file == null) {
            storageFile = null;
            return;
        }
        if (storageFile != null && storageFile.equals(file)) {
            return;
        }
        storageFile = file;
        loadLocked();
    }

    /** 清空内存中的 Cookie 并解绑存储文件（用于热重载/测试隔离）；不会删除磁盘文件。 */
    public synchronized void reset() {
        entries.clear();
        storageFile = null;
    }

    /** 构造发往目标 URL 的 {@code Cookie} 请求头；无匹配项时返回 null。 */
    @Nullable
    public synchronized String cookieHeader(URL url) {
        String host = normalizeHost(url.getHost());
        if (host.isEmpty()) return null;
        String reqPath = normalizeRequestPath(url.getPath());
        boolean https = "https".equalsIgnoreCase(url.getProtocol());
        long now = clock.nowMs();
        boolean pruned = pruneExpiredLocked(now);
        StringBuilder out = new StringBuilder();
        for (Entry entry : entries.values()) {
            if (!entry.matches(host, reqPath, https)) continue;
            if (out.length() > 0) out.append("; ");
            out.append(entry.name).append('=').append(entry.value);
        }
        if (pruned) {
            persistLocked();
        }
        return out.length() == 0 ? null : out.toString();
    }

    /** 解析并保存响应头中的所有 {@code Set-Cookie} 值；持久化 Cookie 同步落盘。 */
    public synchronized void saveFromResponse(URL url, @Nullable Map<String, List<String>> headers) {
        if (headers == null || headers.isEmpty()) return;
        List<String> rawHeaders = new ArrayList<>();
        for (Map.Entry<String, List<String>> item : headers.entrySet()) {
            if (item.getKey() != null && "Set-Cookie".equalsIgnoreCase(item.getKey())
                    && item.getValue() != null) {
                rawHeaders.addAll(item.getValue());
            }
        }
        if (rawHeaders.isEmpty()) return;
        saveRawHeadersLocked(url, rawHeaders);
    }

    private void saveRawHeadersLocked(URL url, List<String> rawHeaders) {
        String host = normalizeHost(url.getHost());
        if (host.isEmpty()) return;
        String defaultPath = defaultCookiePath(url.getPath());
        long now = clock.nowMs();
        boolean changed = pruneExpiredLocked(now);
        for (String header : rawHeaders) {
            if (header == null || header.trim().isEmpty()) continue;
            List<HttpCookie> parsed;
            try {
                parsed = HttpCookie.parse(header);
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            for (HttpCookie cookie : parsed) {
                String rawName = cookie.getName();
                String name = rawName == null ? "" : rawName.trim();
                if (name.isEmpty()) continue;
                String value = cookie.getValue() == null ? "" : cookie.getValue();
                if (containsControlChar(name) || containsControlChar(value)) continue;
                String domain;
                boolean hostOnly;
                String rawDomain = cookie.getDomain();
                if (rawDomain == null || rawDomain.trim().isEmpty()) {
                    domain = host;
                    hostOnly = true;
                } else {
                    domain = normalizeDomain(rawDomain);
                    if (domain.isEmpty() || !domainAccepts(host, domain)) {
                        continue;
                    }
                    hostOnly = false;
                }
                String path = cookie.getPath();
                if (path == null || path.isEmpty() || !path.startsWith("/")) {
                    path = defaultPath;
                }
                long maxAge = cookie.getMaxAge();
                long expiresAtMs;
                if (maxAge == 0) {
                    expiresAtMs = 0L;
                } else if (maxAge > 0) {
                    long delta = maxAge > (Long.MAX_VALUE - now) / 1000L
                            ? Long.MAX_VALUE - now : maxAge * 1000L;
                    expiresAtMs = now + delta;
                } else {
                    expiresAtMs = Long.MAX_VALUE;
                }
                Entry entry = new Entry(
                        name,
                        value,
                        domain,
                        path,
                        hostOnly,
                        cookie.getSecure(),
                        expiresAtMs);
                if (entry.isExpired(now)) {
                    if (entries.remove(entry.key()) != null) {
                        changed = true;
                    }
                } else {
                    entries.remove(entry.key());
                    entries.put(entry.key(), entry);
                    trimCapacityLocked();
                    changed = true;
                }
            }
        }
        if (changed) {
            persistLocked();
        }
    }

    private static boolean containsControlChar(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 || c == 0x7f) return true;
        }
        return false;
    }

    private void trimCapacityLocked() {
        while (entries.size() > MAX_COOKIES) {
            Iterator<String> it = entries.keySet().iterator();
            if (!it.hasNext()) break;
            it.next();
            it.remove();
        }
    }

    private boolean pruneExpiredLocked(long now) {
        boolean removed = false;
        Iterator<Map.Entry<String, Entry>> it = entries.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue().isExpired(now)) {
                it.remove();
                removed = true;
            }
        }
        return removed;
    }

    private void loadLocked() {
        File file = storageFile;
        if (file == null || !file.isFile()) return;
        try {
            byte[] bytes = Files.readAllBytes(file.toPath());
            String json = new String(bytes, StandardCharsets.UTF_8);
            JSONArray array = new JSONArray(json);
            long now = clock.nowMs();
            boolean pruned = false;
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj == null) continue;
                String name = obj.optString("name", "");
                String value = obj.optString("value", "");
                String domain = normalizeDomain(obj.optString("domain", ""));
                String path = obj.optString("path", "/");
                long expiresAtMs = obj.optLong("expiresAtMs", 0L);
                if (name.isEmpty() || domain.isEmpty() || !path.startsWith("/")
                        || containsControlChar(name) || containsControlChar(value)
                        || expiresAtMs <= now || expiresAtMs == Long.MAX_VALUE) {
                    pruned = true;
                    continue;
                }
                Entry entry = new Entry(
                        name,
                        value,
                        domain,
                        path,
                        obj.optBoolean("hostOnly", true),
                        obj.optBoolean("secure", false),
                        expiresAtMs);
                entries.putIfAbsent(entry.key(), entry);
                trimCapacityLocked();
            }
            if (pruned) {
                persistLocked();
            }
        } catch (IOException | JSONException e) {
            ProjectLog.warn("cookie.store.load failed: " + e.getClass().getSimpleName());
        }
    }

    private void persistLocked() {
        File file = storageFile;
        if (file == null) return;
        long now = clock.nowMs();
        JSONArray array = new JSONArray();
        for (Entry entry : entries.values()) {
            if (!entry.isPersistent() || entry.isExpired(now)) continue;
            try {
                JSONObject obj = new JSONObject();
                obj.put("name", entry.name);
                obj.put("value", entry.value);
                obj.put("domain", entry.domain);
                obj.put("path", entry.path);
                obj.put("hostOnly", entry.hostOnly);
                obj.put("secure", entry.secure);
                obj.put("expiresAtMs", entry.expiresAtMs);
                array.put(obj);
            } catch (JSONException ignored) {
                // Fields are plain primitives and Strings.
            }
        }
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        File tmp = new File(file.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(array.toString().getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        } catch (IOException e) {
            tmp.delete();
            ProjectLog.warn("cookie.store.save failed: " + e.getClass().getSimpleName());
            return;
        }
        if (!tmp.renameTo(file)) {
            tmp.delete();
            ProjectLog.warn("cookie.store.save rename failed");
        }
    }

    private static String normalizeHost(@Nullable String host) {
        if (host == null) return "";
        String lower = host.trim().toLowerCase(Locale.ROOT);
        while (lower.endsWith(".")) {
            lower = lower.substring(0, lower.length() - 1);
        }
        return lower;
    }

    private static String normalizeDomain(@Nullable String domain) {
        String lower = normalizeHost(domain);
        while (lower.startsWith(".")) {
            lower = lower.substring(1);
        }
        return lower;
    }

    private static boolean domainAccepts(String host, String domain) {
        if (host.equals(domain)) return true;
        // 拒绝顶层单段域名（如 "com"）
        if (domain.indexOf('.') < 0) return false;
        return host.endsWith("." + domain);
    }

    private static String normalizeRequestPath(@Nullable String path) {
        return (path == null || path.isEmpty()) ? "/" : path;
    }

    private static String defaultCookiePath(@Nullable String path) {
        if (path == null || path.isEmpty() || !path.startsWith("/")) return "/";
        int lastSlash = path.lastIndexOf('/');
        if (lastSlash <= 0) return "/";
        return path.substring(0, lastSlash);
    }

    /** 供单元测试检查当前存储条目数。 */
    synchronized int size() {
        return entries.size();
    }
}
