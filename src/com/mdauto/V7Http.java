package com.mdauto;

import android.content.Context;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.FormBody;
import okhttp3.Headers;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * MDAuto v7 HTTP/JSON helper (module C). Original MDAuto code built on
 * two open-source libraries (see NOTICE):
 *   OkHttp 4.12.0 (Apache-2.0) + Okio/Kotlin-stdlib (its runtime deps)
 *   Gson 2.10.1 (Apache-2.0)
 *
 * <p>The core (request/jsonPath/pretty) is Context-free so it can be
 * unit-tested on a JVM; {@link #executeSpec} is the macro-action entry
 * point that reads/writes MDAuto variables. Blocking calls must run
 * off the main thread (Engine already runs actions on a worker).
 */
public final class V7Http {
    private V7Http() {}

    private static volatile OkHttpClient client;
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting().create();
    private static final Gson GSON_COMPACT = new Gson();
    /** Response bodies larger than this are truncated in Result.body
     *  (use downloadToFile for big payloads). */
    public static final int MAX_BODY_CHARS = 512 * 1024;

    public static OkHttpClient client() {
        OkHttpClient c = client;
        if (c == null) {
            synchronized (V7Http.class) {
                if (client == null) {
                    client = new OkHttpClient.Builder()
                            .connectTimeout(15, TimeUnit.SECONDS)
                            .readTimeout(30, TimeUnit.SECONDS)
                            .writeTimeout(30, TimeUnit.SECONDS)
                            .followRedirects(true)
                            .followSslRedirects(true)
                            .build();
                }
                c = client;
            }
        }
        return c;
    }

    /** Replace timeouts (seconds); rebuilds the shared client. */
    public static synchronized void configure(int connectSec, int readSec) {
        client = client().newBuilder()
                .connectTimeout(Math.max(1, connectSec), TimeUnit.SECONDS)
                .readTimeout(Math.max(1, readSec), TimeUnit.SECONDS)
                .build();
    }

    // ==================================================================
    // Request / result model
    // ==================================================================

    public static final class Result {
        public int status = -1;          // HTTP status, -1 on transport error
        public String body = "";
        public boolean bodyTruncated = false;
        public Map<String, String> headers = new LinkedHashMap<>();
        public long elapsedMs = 0;
        public String error = "";        // "" when a response was received
        public String finalUrl = "";

        public boolean ok() { return error.isEmpty() && status >= 200 && status < 300; }

        /** One-line summary in the Engine result-string style. */
        public String summary() {
            if (!error.isEmpty()) return "Error: HTTP " + error;
            return "HTTP " + status + " (" + body.length() + " chars, "
                    + elapsedMs + "ms)";
        }

        public String header(String name) {
            for (Map.Entry<String, String> e : headers.entrySet())
                if (e.getKey().equalsIgnoreCase(name)) return e.getValue();
            return "";
        }
    }

    /**
     * Synchronous request. {@code body} may be null for GET/HEAD/DELETE;
     * {@code contentType} defaults to application/json when a body is
     * present. Never throws: transport failures land in Result.error.
     */
    public static Result request(String method, String url,
                                 Map<String, String> headers,
                                 String body, String contentType) {
        Result r = new Result();
        long start = System.currentTimeMillis();
        try {
            String m = (method == null || method.trim().isEmpty()
                    ? "GET" : method.trim().toUpperCase(Locale.US));
            Request.Builder b = new Request.Builder().url(url.trim());
            if (headers != null)
                for (Map.Entry<String, String> e : headers.entrySet())
                    if (e.getKey() != null && e.getValue() != null)
                        b.header(e.getKey(), e.getValue());
            if (!hasHeader(headers, "User-Agent"))
                b.header("User-Agent", "MDAuto/7 (Android)");
            RequestBody rb = null;
            if (body != null && !"GET".equals(m) && !"HEAD".equals(m)) {
                MediaType mt = MediaType.parse(contentType == null
                        || contentType.trim().isEmpty()
                        ? "application/json; charset=utf-8" : contentType);
                rb = RequestBody.create(body, mt);
            } else if (requiresBody(m)) {
                rb = RequestBody.create("",
                        MediaType.parse("text/plain; charset=utf-8"));
            }
            b.method(m, rb);
            try (Response resp = client().newCall(b.build()).execute()) {
                r.status = resp.code();
                r.finalUrl = resp.request().url().toString();
                Headers hs = resp.headers();
                for (int i = 0; i < hs.size(); i++)
                    r.headers.put(hs.name(i), hs.value(i));
                ResponseBody respBody = resp.body();
                String text = respBody == null ? "" : respBody.string();
                if (text.length() > MAX_BODY_CHARS) {
                    r.body = text.substring(0, MAX_BODY_CHARS);
                    r.bodyTruncated = true;
                } else r.body = text;
            }
        } catch (Exception e) {
            r.error = e.getMessage() == null
                    ? e.getClass().getSimpleName() : e.getMessage();
        }
        r.elapsedMs = System.currentTimeMillis() - start;
        return r;
    }

    private static boolean requiresBody(String m) {
        return "POST".equals(m) || "PUT".equals(m) || "PATCH".equals(m);
    }

    private static boolean hasHeader(Map<String, String> headers, String name) {
        if (headers == null) return false;
        for (String k : headers.keySet())
            if (k != null && k.equalsIgnoreCase(name)) return true;
        return false;
    }

    public static Result get(String url) {
        return request("GET", url, null, null, null);
    }

    public static Result get(String url, Map<String, String> headers) {
        return request("GET", url, headers, null, null);
    }

    /** POST a JSON body built from a map (values stringified as-is;
     *  nested Maps/Lists/Numbers/Booleans pass through Gson). */
    public static Result postJson(String url, Map<String, ?> json,
                                  Map<String, String> headers) {
        return request("POST", url, headers,
                GSON_COMPACT.toJson(json), "application/json; charset=utf-8");
    }

    /** POST application/x-www-form-urlencoded fields. */
    public static Result postForm(String url, Map<String, String> fields,
                                  Map<String, String> headers) {
        Result r = new Result();
        long start = System.currentTimeMillis();
        try {
            FormBody.Builder fb = new FormBody.Builder();
            if (fields != null)
                for (Map.Entry<String, String> e : fields.entrySet())
                    fb.add(e.getKey(), e.getValue() == null ? "" : e.getValue());
            Request.Builder b = new Request.Builder().url(url.trim())
                    .post(fb.build());
            if (headers != null)
                for (Map.Entry<String, String> e : headers.entrySet())
                    b.header(e.getKey(), e.getValue());
            try (Response resp = client().newCall(b.build()).execute()) {
                r.status = resp.code();
                r.finalUrl = resp.request().url().toString();
                ResponseBody respBody = resp.body();
                r.body = respBody == null ? "" : respBody.string();
            }
        } catch (Exception e) {
            r.error = e.getMessage() == null
                    ? e.getClass().getSimpleName() : e.getMessage();
        }
        r.elapsedMs = System.currentTimeMillis() - start;
        return r;
    }

    /** Stream a URL to a file (no body-size cap). Returns the Result;
     *  body holds the destination path on success. */
    public static Result downloadToFile(String url, File dest,
                                        Map<String, String> headers) {
        Result r = new Result();
        long start = System.currentTimeMillis();
        try {
            Request.Builder b = new Request.Builder().url(url.trim());
            if (headers != null)
                for (Map.Entry<String, String> e : headers.entrySet())
                    b.header(e.getKey(), e.getValue());
            try (Response resp = client().newCall(b.build()).execute()) {
                r.status = resp.code();
                r.finalUrl = resp.request().url().toString();
                ResponseBody respBody = resp.body();
                if (respBody == null) throw new IOException("Empty response");
                File parent = dest.getParentFile();
                if (parent != null) parent.mkdirs();
                long total = 0;
                try (InputStream in = respBody.byteStream();
                     OutputStream out = new FileOutputStream(dest)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        total += n;
                    }
                }
                r.body = dest.getAbsolutePath() + " (" + total + " bytes)";
            }
        } catch (Exception e) {
            r.error = e.getMessage() == null
                    ? e.getClass().getSimpleName() : e.getMessage();
        }
        r.elapsedMs = System.currentTimeMillis() - start;
        return r;
    }

    public interface Callback2 { void onResult(Result r); }

    /** Async variant for UI callers; callback runs on an OkHttp thread. */
    public static void requestAsync(final String method, final String url,
            final Map<String, String> headers, final String body,
            final String contentType, final Callback2 cb) {
        new Thread(() -> {
            Result r = request(method, url, headers, body, contentType);
            if (cb != null) cb.onResult(r);
        }, "mdauto-http").start();
    }

    /** Parse "Name: value" lines (one per line) into a header map. */
    public static Map<String, String> parseHeaders(String text) {
        Map<String, String> out = new LinkedHashMap<>();
        if (text == null) return out;
        for (String line : text.split("\\r?\\n")) {
            int colon = line.indexOf(':');
            if (colon <= 0) continue;
            out.put(line.substring(0, colon).trim(),
                    line.substring(colon + 1).trim());
        }
        return out;
    }

    // ==================================================================
    // Gson JSON helpers
    // ==================================================================

    /** Parse or return null (never throws). */
    public static JsonElement parse(String json) {
        if (json == null || json.trim().isEmpty()) return null;
        try { return JsonParser.parseString(json); }
        catch (Exception e) { return null; }
    }

    public static boolean isValidJson(String json) { return parse(json) != null; }

    /** Pretty-print; returns the input unchanged if it is not JSON. */
    public static String pretty(String json) {
        JsonElement el = parse(json);
        return el == null ? (json == null ? "" : json) : GSON.toJson(el);
    }

    public static String toJson(Map<String, ?> map) {
        return GSON_COMPACT.toJson(map);
    }

    /**
     * JSON path-lite: dot-separated keys with [n] array indexes, e.g.
     * {@code data.items[0].name}, {@code [0].id}, {@code user.email}.
     * Returns "" when the path does not resolve. Objects/arrays are
     * returned as compact JSON; primitives as their plain value.
     */
    public static String jsonPath(String json, String path) {
        JsonElement cur = parse(json);
        if (cur == null || path == null) return "";
        for (String token : tokenizePath(path)) {
            if (cur == null || cur.isJsonNull()) return "";
            if (token.startsWith("[")) {
                int idx;
                try {
                    idx = Integer.parseInt(
                            token.substring(1, token.length() - 1));
                } catch (Exception e) { return ""; }
                if (!cur.isJsonArray()) return "";
                JsonArray arr = cur.getAsJsonArray();
                if (idx < 0 || idx >= arr.size()) return "";
                cur = arr.get(idx);
            } else {
                if (!cur.isJsonObject()) return "";
                JsonObject obj = cur.getAsJsonObject();
                if (!obj.has(token)) return "";
                cur = obj.get(token);
            }
        }
        return elementToString(cur);
    }

    private static List<String> tokenizePath(String path) {
        List<String> out = new ArrayList<>();
        String p = path.trim();
        if (p.startsWith("$.")) p = p.substring(2);
        else if (p.equals("$")) return out;
        int i = 0;
        while (i < p.length()) {
            char c = p.charAt(i);
            if (c == '.') { i++; continue; }
            if (c == '[') {
                int close = p.indexOf(']', i);
                if (close < 0) break;
                String inside = p.substring(i + 1, close).trim();
                // Support ['key'] / ["key"] as object access.
                if ((inside.startsWith("'") && inside.endsWith("'"))
                        || (inside.startsWith("\"") && inside.endsWith("\""))) {
                    out.add(inside.substring(1, inside.length() - 1));
                } else out.add("[" + inside + "]");
                i = close + 1;
            } else {
                int j = i;
                while (j < p.length() && p.charAt(j) != '.'
                        && p.charAt(j) != '[') j++;
                out.add(p.substring(i, j));
                i = j;
            }
        }
        return out;
    }

    static String elementToString(JsonElement el) {
        if (el == null || el.isJsonNull()) return "";
        if (el.isJsonPrimitive()) return el.getAsString();
        return GSON_COMPACT.toJson(el);
    }

    /** Top-level object fields as name -> plain value (for the variable
     *  inspector / "extract fields" action option). */
    public static Map<String, String> flattenTopLevel(String json) {
        Map<String, String> out = new LinkedHashMap<>();
        JsonElement el = parse(json);
        if (el == null || !el.isJsonObject()) return out;
        for (Map.Entry<String, JsonElement> e
                : el.getAsJsonObject().entrySet())
            out.put(e.getKey(), elementToString(e.getValue()));
        return out;
    }

    // ==================================================================
    // Macro-action integration
    // ==================================================================

    /**
     * Execute an HTTP action spec and write results to variables.
     * Spec forms (pipe-separated, magic text already substituted by
     * the caller):
     * <pre>
     *   GET|https://example.com/api
     *   POST|https://example.com/api|{"k":"v"}
     *   POST|https://example.com/api|{"k":"v"}|resultVar
     *   GET|https://example.com/api||resultVar|data.items[0].name
     * </pre>
     * The 5th field, when present, is a JSON path extracted from the
     * response into {@code <resultVar>_value}. Always also sets
     * http_status / http_body / http_error variables. Returns the
     * Engine-style result string.
     */
    public static String executeSpec(Context ctx, String spec,
                                     Map<String, String> vars) {
        if (spec == null || spec.trim().isEmpty())
            return "Error: empty HTTP spec (use METHOD|url|body|var|jsonPath)";
        // Split into at most 5 fields; body itself may contain '|'.
        String[] parts = splitSpec(spec);
        String method = parts[0];
        String url = parts.length > 1 ? parts[1].trim() : "";
        String body = parts.length > 2 && !parts[2].isEmpty() ? parts[2] : null;
        String varName = parts.length > 3 ? parts[3].trim() : "";
        String path = parts.length > 4 ? parts[4].trim() : "";
        if (url.isEmpty()) return "Error: HTTP spec has no URL";

        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Accept", "application/json, text/plain, */*");
        Result r = request(method, url, headers, body,
                body != null && isValidJson(body)
                        ? "application/json; charset=utf-8"
                        : "text/plain; charset=utf-8");

        if (ctx != null) {
            Vars.set(ctx, "http_status", String.valueOf(r.status));
            Vars.set(ctx, "http_body", r.body);
            Vars.set(ctx, "http_error", r.error);
            if (!varName.isEmpty()) {
                Vars.set(ctx, varName, r.body);
                if (!path.isEmpty())
                    Vars.set(ctx, varName + "_value", jsonPath(r.body, path));
            }
        }
        if (vars != null) {
            vars.put("http_status", String.valueOf(r.status));
            vars.put("http_body", r.body);
            if (!varName.isEmpty() && !path.isEmpty())
                vars.put(varName + "_value", jsonPath(r.body, path));
        }
        if (!r.error.isEmpty()) return "Error: HTTP " + r.error;
        String extra = "";
        if (!path.isEmpty())
            extra = ", " + path + " = "
                    + V7Engine.preview(jsonPath(r.body, path), 80);
        return r.summary() + extra;
    }

    /** Split METHOD|url|body|var|path where body may contain pipes:
     *  first two fields split normally, then var/path are taken from
     *  the tail only when they look like a var name / path (no spaces,
     *  no braces). Ambiguous specs should use the 2-4 field forms. */
    public static String[] splitSpec(String spec) {
        String[] first = spec.split("\\|", 3);
        if (first.length < 3) return first;
        String rest = first[2];
        // Try to peel "|path" then "|var" off the tail.
        String path = null, var = null;
        int lastPipe = rest.lastIndexOf('|');
        if (lastPipe > 0) {
            String tail = rest.substring(lastPipe + 1).trim();
            if (looksLikeVarOrPath(tail)) {
                String before = rest.substring(0, lastPipe);
                int pipe2 = before.lastIndexOf('|');
                if (pipe2 > 0) {
                    String tail2 = before.substring(pipe2 + 1).trim();
                    if (looksLikeVarName(tail2)) {
                        var = tail2; path = tail;
                        rest = before.substring(0, pipe2);
                    }
                }
                if (var == null && looksLikeVarName(tail)) {
                    var = tail;
                    rest = before;
                }
            }
        }
        List<String> out = new ArrayList<>();
        out.add(first[0]); out.add(first[1]); out.add(rest);
        if (var != null) out.add(var);
        if (path != null) out.add(path);
        return out.toArray(new String[0]);
    }

    private static boolean looksLikeVarName(String s) {
        return s.matches("[A-Za-z_][A-Za-z0-9_]*");
    }

    private static boolean looksLikeVarOrPath(String s) {
        return !s.isEmpty() && !s.contains(" ") && !s.contains("{")
                && !s.contains("}") && !s.contains("\"");
    }

    // Keep OkHttp's async types referenced so shrinking (if ever added)
    // does not drop the callback machinery the async API relies on.
    @SuppressWarnings("unused")
    private static final Class<?>[] KEEP = { Call.class, Callback.class };
}
