package com.mdauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.system.Os;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.KeyPair;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.SftpATTRS;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Vector;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * MDAuto terminal hub: drawer-style navigation over Hosts, Terminals,
 * SFTP, Port Forwarding, Snippets, Keychain, Known Hosts, Themes,
 * Settings and Logs. Own code and texts, patterned on the structure and
 * logic catalogued in TERMIUS-SCAN-REPORT.md (drawer sections, group
 * inheritance, 64 colour schemes, 9 settings categories, extra-key
 * groups). No third-party code, assets or fonts are copied.
 *
 * Data lives in SharedPreferences "terminal_settings" (same store as
 * v9.4, so hosts migrate in place):
 *   hosts[]        {id,label,host,port,username,auth,key,identityId,
 *                   groupId,jumpId,startup,env,theme,notes,tags,
 *                   favorite,lastConnected,uses,connType,proxy}
 *   groups[]       {id,label,username,port,identityId,key,theme,notes}
 *   identities[]   {id,label,username,keyType,publicKey,created}
 *   pf_rules[]     {id,label,type,hostId,bindAddr,bindPort,destHost,
 *                   destPort,running}
 *   snippets[]     {id,label,script,packageId,closeAfterRun}
 *   snippet_packages[] {id,label}
 *   custom_keys[]  {label,text}
 *   favorite_themes (comma separated names)
 * Private keys are files in files/terminal_keys/<id>.key (0600),
 * public keys beside them as <id>.pub. Passwords are never stored:
 * ssh/sftp prompt in the terminal, or the SFTP password field is used
 * only for that one JSch session and discarded.
 *
 * The hub is opened from TerminalActivity with startActivityForResult;
 * connect/run actions return a shell command in the result intent
 * (hub_command / hub_label / hub_new_session / hub_theme) which the
 * terminal executes in a new or the current session.
 */
public final class TerminalHub {
    private TerminalHub() {}

    public static final String PREFS = "terminal_settings";

    // ------------------------------------------------------------------
    // Shared data helpers
    // ------------------------------------------------------------------

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static JSONArray loadArray(Context c, String key) {
        try {
            return new JSONArray(prefs(c).getString(key, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    public static void saveArray(Context c, String key, JSONArray a) {
        prefs(c).edit().putString(key, a.toString()).apply();
    }

    public static JSONObject findById(JSONArray a, String id) {
        if (id == null || id.isEmpty()) return null;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return o;
        }
        return null;
    }

    public static int indexById(JSONArray a, String id) {
        if (id == null) return -1;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return i;
        }
        return -1;
    }

    public static String newId() {
        return "id" + System.currentTimeMillis() + "_"
                + (int) (Math.random() * 100000);
    }

    /** Give v9.4 hosts (no id) stable ids so references survive. */
    public static JSONArray loadHostsMigrated(Context c) {
        JSONArray hosts = loadArray(c, "hosts");
        boolean changed = false;
        for (int i = 0; i < hosts.length(); i++) {
            JSONObject h = hosts.optJSONObject(i);
            if (h == null) continue;
            try {
                if (h.optString("id").isEmpty()) {
                    h.put("id", newId() + "_" + i);
                    changed = true;
                }
                if (!h.has("auth")) {
                    h.put("auth", h.optString("key").isEmpty()
                            ? "password" : "key");
                    changed = true;
                }
                if (!h.has("connType")) { h.put("connType", "ssh"); changed = true; }
            } catch (JSONException ignored) { }
        }
        if (changed) saveArray(c, "hosts", hosts);
        return hosts;
    }

    public static File homeDir(Context c) {
        return new File(c.getFilesDir(), "home");
    }

    public static File keysDir(Context c) {
        File d = new File(c.getFilesDir(), "terminal_keys");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static File identityKeyFile(Context c, String identityId) {
        return new File(keysDir(c), identityId + ".key");
    }

    public static File identityPubFile(Context c, String identityId) {
        return new File(keysDir(c), identityId + ".pub");
    }

    public static void chmod(File f, int mode) {
        try { Os.chmod(f.getAbsolutePath(), mode); } catch (Exception ignored) { }
    }

    public static String readFile(File f) {
        try {
            FileInputStream in = new FileInputStream(f);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean writeFile(File f, String text) {
        try {
            File parent = f.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            FileOutputStream out = new FileOutputStream(f);
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.close();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Categorised session log, shared with TerminalActivity. */
    public static void log(Context c, String category, String message) {
        SharedPreferences p = prefs(c);
        if (!p.getBoolean("logs_enabled", true)) return;
        String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                .format(new Date());
        String line = stamp + "  [" + category + "] " + message;
        String existing = readLog(c);
        String updated = existing.isEmpty() ? line : existing + "\n" + line;
        int max = p.getInt("logs_max_lines", 500);
        if (max < 50) max = 50;
        String[] lines = updated.split("\n");
        if (lines.length > max) {
            StringBuilder sb = new StringBuilder();
            for (int i = lines.length - max; i < lines.length; i++) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(lines[i]);
            }
            updated = sb.toString();
        }
        if (p.getBoolean("logs_encrypt", false)) {
            String encrypted = encryptLog(updated);
            if (encrypted != null) {
                p.edit().putString("session_log", encrypted).apply();
                return;
            }
        }
        p.edit().putString("session_log", updated).apply();
    }

    /** Session log text, decrypting when encrypted at rest. */
    public static String readLog(Context c) {
        String stored = prefs(c).getString("session_log", "");
        if (stored.startsWith("enc1:")) {
            String plain = decryptLog(stored.substring(5));
            return plain != null ? plain : "";
        }
        return stored;
    }

    private static javax.crypto.SecretKey logKey() throws Exception {
        java.security.KeyStore ks =
                java.security.KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (!ks.containsAlias("mdauto_terminal_log")) {
            android.security.keystore.KeyGenParameterSpec spec =
                    new android.security.keystore.KeyGenParameterSpec.Builder(
                            "mdauto_terminal_log",
                            android.security.keystore.KeyProperties
                                    .PURPOSE_ENCRYPT
                                    | android.security.keystore.KeyProperties
                                    .PURPOSE_DECRYPT)
                            .setBlockModes(android.security.keystore
                                    .KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(android.security.keystore
                                    .KeyProperties.ENCRYPTION_PADDING_NONE)
                            .build();
            javax.crypto.KeyGenerator gen = javax.crypto.KeyGenerator
                    .getInstance(android.security.keystore.KeyProperties
                            .KEY_ALGORITHM_AES, "AndroidKeyStore");
            gen.init(spec);
            gen.generateKey();
        }
        return (javax.crypto.SecretKey) ks.getKey("mdauto_terminal_log",
                null);
    }

    private static String encryptLog(String plain) {
        try {
            javax.crypto.Cipher cipher = javax.crypto.Cipher
                    .getInstance("AES/GCM/NoPadding");
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, logKey());
            byte[] iv = cipher.getIV();
            byte[] body = cipher.doFinal(
                    plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + body.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(body, 0, out, iv.length, body.length);
            return "enc1:" + Base64.encodeToString(out, Base64.NO_WRAP);
        } catch (Exception e) {
            return null;
        }
    }

    private static String decryptLog(String encoded) {
        try {
            byte[] raw = Base64.decode(encoded, Base64.DEFAULT);
            byte[] iv = new byte[12];
            System.arraycopy(raw, 0, iv, 0, 12);
            javax.crypto.Cipher cipher = javax.crypto.Cipher
                    .getInstance("AES/GCM/NoPadding");
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE, logKey(),
                    new javax.crypto.spec.GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(raw, 12, raw.length - 12),
                    StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    public static TerminalThemes.Scheme currentScheme(Context c) {
        SharedPreferences p = prefs(c);
        if (p.getBoolean("theme_auto_system", false)) {
            int mode = c.getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            boolean night = mode
                    == android.content.res.Configuration.UI_MODE_NIGHT_YES;
            return TerminalV14.schemeByName(c,
                    night ? "MDAuto Dark" : "MDAuto Light");
        }
        String name = p.getString("theme_id", null);
        if (name == null) {
            name = TerminalThemes.legacyName(p.getInt("theme", 0));
            p.edit().putString("theme_id", name).apply();
        }
        return TerminalV14.schemeByName(c, name);
    }

    public static String shellQuote(String v) {
        return "'" + v.replace("'", "'\\''") + "'";
    }

    // ------------------------------------------------------------------
    // Host resolution (group inheritance) + ssh command building
    // ------------------------------------------------------------------

    /** Copy of host with empty fields inherited from its group/identity. */
    public static JSONObject resolveHost(Context c, JSONObject host) {
        JSONObject r = new JSONObject();
        try {
            JSONArray names = host.names();
            if (names != null) {
                for (int i = 0; i < names.length(); i++) {
                    String k = names.optString(i);
                    r.put(k, host.opt(k));
                }
            }
            // Group inheritance, walking nested parent groups outward:
            // the closest group wins, empty host fields inherit.
            JSONArray groups = loadArray(c, "groups");
            String groupId = host.optString("groupId");
            java.util.Set<String> seenGroups = new java.util.HashSet<>();
            while (!groupId.isEmpty() && seenGroups.add(groupId)) {
                JSONObject group = findById(groups, groupId);
                if (group == null) break;
                inherit(r, group, "username");
                inherit(r, group, "identityId");
                inherit(r, group, "key");
                inherit(r, group, "theme");
                inherit(r, group, "auth");
                inherit(r, group, "proxy");
                inherit(r, group, "proxyAuth");
                inherit(r, group, "jumpId");
                inherit(r, group, "charset");
                inherit(r, group, "fontAsset");
                inherit(r, group, "cursorBlink");
                inherit(r, group, "backspace");
                inherit(r, group, "agentForward");
                inherit(r, group, "compressionHost");
                inherit(r, group, "startupSnippetId");
                if (r.optInt("port", 0) <= 0 && group.optInt("port", 0) > 0)
                    r.put("port", group.optInt("port"));
                if (r.optInt("fontSizePx", 0) <= 0
                        && group.optInt("fontSizePx", 0) > 0)
                    r.put("fontSizePx", group.optInt("fontSizePx"));
                // Environment: group lines first, host lines override.
                String groupEnv = group.optString("env").trim();
                if (!groupEnv.isEmpty()) {
                    String hostEnv = r.optString("env").trim();
                    r.put("env", hostEnv.isEmpty() ? groupEnv
                            : groupEnv + "\n" + hostEnv);
                }
                // Startup: group command runs before the host command.
                String groupStartup = group.optString("startup").trim();
                if (!groupStartup.isEmpty()) {
                    String hostStartup = r.optString("startup").trim();
                    r.put("startup", hostStartup.isEmpty() ? groupStartup
                            : groupStartup + "; " + hostStartup);
                }
                if (r.optString("auth").isEmpty()
                        && !r.optString("identityId").isEmpty())
                    r.put("auth", "identity");
                groupId = group.optString("parentId");
            }
            // Startup snippet: its script joins the startup command.
            String snippetId = r.optString("startupSnippetId");
            if (!snippetId.isEmpty()) {
                JSONObject snippet = findById(loadArray(c, "snippets"),
                        snippetId);
                if (snippet != null) {
                    String script = snippet.optString("script").trim()
                            .replace("\n", "; ");
                    String startup = r.optString("startup").trim();
                    r.put("startup", startup.isEmpty() ? script
                            : startup + "; " + script);
                }
            }
            JSONObject identity = findById(loadArray(c, "identities"),
                    r.optString("identityId"));
            if (identity != null) {
                if (r.optString("username").isEmpty())
                    r.put("username", identity.optString("username"));
                r.put("identityLabel", identity.optString("label"));
            }
            if (r.optInt("port", 0) <= 0) r.put("port", 22);
        } catch (JSONException ignored) { }
        return r;
    }

    private static void inherit(JSONObject r, JSONObject from, String key)
            throws JSONException {
        if (r.optString(key).isEmpty() && !from.optString(key).isEmpty())
            r.put(key, from.optString(key));
    }

    /** Key file path for a resolved host, or "" for password auth. */
    public static String keyPathFor(Context c, JSONObject resolved) {
        String auth = resolved.optString("auth", "password");
        if ("identity".equals(auth) && !resolved.optString("identityId").isEmpty()) {
            File f = identityKeyFile(c, resolved.optString("identityId"));
            return f.getAbsolutePath();
        }
        if ("key".equals(auth)) return resolved.optString("key");
        if (!resolved.optString("identityId").isEmpty())
            return identityKeyFile(c, resolved.optString("identityId"))
                    .getAbsolutePath();
        return resolved.optString("key");
    }

    private static String sshOptions(Context c, JSONObject resolved) {
        SharedPreferences p = prefs(c);
        StringBuilder o = new StringBuilder();
        boolean strict = p.getBoolean("strict_host_key", false);
        o.append(" -o StrictHostKeyChecking=")
                .append(strict ? "yes" : "accept-new");
        int keepAlive = p.getInt("keepalive_interval", 60);
        int keepCount = p.getInt("keepalive_count", 1);
        if (keepAlive > 0) {
            o.append(" -o ServerAliveInterval=").append(keepAlive);
            o.append(" -o ServerAliveCountMax=").append(Math.max(1, keepCount));
        }
        int timeout = p.getInt("connect_timeout", 15);
        if (timeout > 0) o.append(" -o ConnectTimeout=").append(timeout);
        String compressionHost = resolved.optString("compressionHost");
        if ("on".equals(compressionHost)
                || (compressionHost.isEmpty()
                && p.getBoolean("compression", false)))
            o.append(" -C");
        String agentHost = resolved.optString("agentForward");
        if ("on".equals(agentHost)
                || (agentHost.isEmpty()
                && p.getBoolean("agent_forwarding", false)))
            o.append(" -A");
        // SSH certificate attached to the identity (v15): OpenSSH
        // also finds "<key>-cert.pub" by itself; be explicit.
        String identityId = resolved.optString("identityId");
        if (!identityId.isEmpty()) {
            File cert = TerminalV15.certFile(c, identityId);
            if (cert.isFile())
                o.append(" -o CertificateFile=")
                        .append(shellQuote(cert.getAbsolutePath()));
        }
        // Post-quantum KEX only when probed present in this OpenSSH.
        if (p.getBoolean("pqc_enabled", false)
                && !p.getString("pqc_algos", "").isEmpty()) {
            String first = p.getString("pqc_algos", "").split(",")[0];
            o.append(" -o KexAlgorithms=").append(first)
                    .append(",curve25519-sha256");
        }
        String proxy = resolved.optString("proxy");
        if (!proxy.isEmpty()) {
            // socks5://host:port, socks4://host:port, http://host:port
            String kind = "5";
            String hp = proxy;
            if (proxy.startsWith("socks4://")) { kind = "4"; hp = proxy.substring(9); }
            else if (proxy.startsWith("socks5://")) { hp = proxy.substring(9); }
            else if (proxy.startsWith("http://")) { kind = "connect"; hp = proxy.substring(7); }
            int colon = hp.lastIndexOf(':');
            String ph = colon > 0 ? hp.substring(0, colon) : hp;
            String pp = colon > 0 ? hp.substring(colon + 1) : "1080";
            String proxyAuth = resolved.optString("proxyAuth");
            String pc;
            if (!proxyAuth.isEmpty()) {
                // Authenticated proxy: ncat supports --proxy-auth.
                String type = "connect".equals(kind) ? "http"
                        : "socks" + kind;
                pc = "ncat --proxy-type " + type + " --proxy " + ph + ":"
                        + pp + " --proxy-auth " + proxyAuth + " %h %p";
            } else {
                pc = "nc -X " + kind + " -x " + ph + ":" + pp + " %h %p";
            }
            o.append(" -o ProxyCommand=").append(shellQuote(pc));
        }
        return o.toString();
    }

    private static String jumpSpec(Context c, JSONObject resolved) {
        // Chain: jumpId plus optional comma-separated jumpChain ids,
        // applied left to right as ssh -J a,b,c.
        List<String> ids = new ArrayList<>();
        if (!resolved.optString("jumpId").isEmpty())
            ids.add(resolved.optString("jumpId"));
        for (String extra : resolved.optString("jumpChain").split(","))
            if (!extra.trim().isEmpty()) ids.add(extra.trim());
        StringBuilder spec = new StringBuilder();
        for (String id : ids) {
            JSONObject jump = findById(loadHostsMigrated(c), id);
            if (jump == null) continue;
            JSONObject jr = resolveHost(c, jump);
            String user = jr.optString("username");
            if (spec.length() > 0) spec.append(',');
            spec.append(user.isEmpty() ? "" : user + "@")
                    .append(jr.optString("host"));
            if (jr.optInt("port", 22) != 22)
                spec.append(':').append(jr.optInt("port", 22));
        }
        return spec.toString();
    }

    private static List<String> jumpIds(JSONObject resolved) {
        List<String> ids = new ArrayList<>();
        if (!resolved.optString("jumpId").isEmpty())
            ids.add(resolved.optString("jumpId"));
        for (String extra : resolved.optString("jumpChain").split(","))
            if (!extra.trim().isEmpty()) ids.add(extra.trim());
        return ids;
    }

    /**
     * Nested ProxyCommand chain where every hop uses its own key
     * (and certificate) with IdentitiesOnly. Plain -J cannot carry
     * per-hop keys, so when any hop has a key we build:
     *   ssh -i keyN -W %h:%p hopN
     *       -o ProxyCommand='ssh -i keyN-1 -W hopN:port hopN-1 ...'
     * Returns "" when no hop has a key (plain -J is enough).
     */
    private static String jumpProxyCommand(Context c, JSONObject resolved) {
        List<String> ids = jumpIds(resolved);
        if (ids.isEmpty()) return "";
        boolean anyKey = false;
        for (String id : ids) {
            JSONObject jump = findById(loadHostsMigrated(c), id);
            if (jump != null
                    && !keyPathFor(c, resolveHost(c, jump)).isEmpty())
                anyKey = true;
        }
        if (!anyKey) return "";
        return hopCommand(c, ids, "%h", "%p");
    }

    private static String hopCommand(Context c, List<String> ids,
                                     String destHost, String destPort) {
        if (ids.isEmpty()) return "";
        String lastId = ids.get(ids.size() - 1);
        JSONObject jump = findById(loadHostsMigrated(c), lastId);
        if (jump == null) return "";
        JSONObject jr = resolveHost(c, jump);
        StringBuilder cmd = new StringBuilder("ssh");
        String key = keyPathFor(c, jr);
        if (!key.isEmpty()) {
            cmd.append(" -i ").append(shellQuote(key))
                    .append(" -o IdentitiesOnly=yes");
            String identityId = jr.optString("identityId");
            if (!identityId.isEmpty()) {
                File cert = TerminalV15.certFile(c, identityId);
                if (cert.isFile())
                    cmd.append(" -o CertificateFile=")
                            .append(shellQuote(cert.getAbsolutePath()));
            }
        }
        cmd.append(" -o StrictHostKeyChecking=accept-new");
        cmd.append(" -p ").append(jr.optInt("port", 22));
        if (ids.size() > 1) {
            String inner = hopCommand(c,
                    ids.subList(0, ids.size() - 1),
                    jr.optString("host"),
                    String.valueOf(jr.optInt("port", 22)));
            if (!inner.isEmpty())
                cmd.append(" -o ProxyCommand=").append(shellQuote(inner));
        }
        cmd.append(" -W ").append(destHost).append(':').append(destPort);
        String user = jr.optString("username");
        cmd.append(' ').append(shellQuote(
                (user.isEmpty() ? "" : user + "@")
                        + jr.optString("host")));
        return cmd.toString();
    }

    /**
     * Shell command that connects to a host in the local terminal.
     * Installs OpenSSH (and netcat for proxies) via pkg when missing.
     * Password/passphrase are prompted by ssh itself, never stored.
     */
    public static String buildConnectCommand(Context c, JSONObject host) {
        JSONObject r = resolveHost(c, host);
        String type = r.optString("connType", "ssh");
        String hostName = r.optString("host");
        String user = r.optString("username");
        int port = r.optInt("port", 22);
        StringBuilder cmd = new StringBuilder();
        if ("local".equals(type)) {
            String startup = r.optString("startup");
            cmd.append(startup.isEmpty() ? "exec $SHELL -l" : startup);
            return cmd.append('\n').toString();
        }
        if ("telnet".equals(type)) {
            cmd.append("command -v telnet >/dev/null 2>&1 || pkg install -y inetutils; ");
            cmd.append("telnet ").append(shellQuote(hostName)).append(' ')
                    .append(port == 22 ? 23 : port).append('\n');
            return cmd.toString();
        }
        if ("mosh".equals(type)) {
            cmd.append("command -v mosh >/dev/null 2>&1 || pkg install -y mosh; ");
            if (!r.optString("proxy").isEmpty())
                cmd.append("command -v nc >/dev/null 2>&1 || pkg install -y netcat-openbsd; ");
            StringBuilder sshCmd = new StringBuilder("ssh -p " + port);
            sshCmd.append(sshOptions(c, r));
            String moshKey = keyPathFor(c, r);
            if (!moshKey.isEmpty())
                sshCmd.append(" -i ").append(shellQuote(moshKey))
                        .append(" -o IdentitiesOnly=yes");
            String moshJump = jumpSpec(c, r);
            if (!moshJump.isEmpty())
                sshCmd.append(" -J ").append(shellQuote(moshJump));
            cmd.append("mosh --ssh=").append(shellQuote(sshCmd.toString()));
            cmd.append(' ').append(shellQuote(user + "@" + hostName));
            String moshRemote = remoteCommand(r);
            if (!moshRemote.isEmpty())
                cmd.append(" -- ").append(shellQuote(moshRemote));
            return cmd.append('\n').toString();
        }
        cmd.append("command -v ssh >/dev/null 2>&1 || pkg install -y openssh; ");
        if (!r.optString("proxyAuth").isEmpty())
            cmd.append("command -v ncat >/dev/null 2>&1 || pkg install -y nmap; ");
        else if (!r.optString("proxy").isEmpty())
            cmd.append("command -v nc >/dev/null 2>&1 || pkg install -y netcat-openbsd; ");
        cmd.append("ssh").append(sshOptions(c, r));
        cmd.append(" -p ").append(port);
        String key = keyPathFor(c, r);
        String auth = r.optString("auth", "password");
        if (!key.isEmpty()) {
            cmd.append(" -i ").append(shellQuote(key));
            cmd.append(" -o IdentitiesOnly=yes");
        }
        if ("password".equals(auth))
            cmd.append(" -o PreferredAuthentications=password,keyboard-interactive");
        String jumpProxy = jumpProxyCommand(c, r);
        if (!jumpProxy.isEmpty()) {
            cmd.append(" -o ProxyCommand=").append(shellQuote(jumpProxy));
        } else {
            String jump = jumpSpec(c, r);
            if (!jump.isEmpty())
                cmd.append(" -J ").append(shellQuote(jump));
        }
        // Environment + startup command run on the remote side.
        String remoteText = remoteCommand(r);
        if (!remoteText.isEmpty()) {
            cmd.append(" -t ").append(shellQuote(user + "@" + hostName));
            cmd.append(' ').append(shellQuote(remoteText));
        } else {
            cmd.append(' ').append(shellQuote(user + "@" + hostName));
        }
        return cmd.append('\n').toString();
    }

    /**
     * Remote-side command from charset, env, backspace and startup,
     * ending in a login shell. Empty when nothing is configured.
     */
    public static String remoteCommand(JSONObject r) {
        String env = r.optString("env").trim();
        String startup = r.optString("startup").trim();
        String charset = r.optString("charset").trim();
        String backspace = r.optString("backspace").trim();
        if (env.isEmpty() && startup.isEmpty() && charset.isEmpty()
                && backspace.isEmpty())
            return "";
        StringBuilder remote = new StringBuilder();
        if (!charset.isEmpty())
            remote.append("export LANG=").append(charset)
                    .append(" LC_ALL=").append(charset).append("; ");
        for (String line : env.split("\n")) {
            line = line.trim();
            if (line.contains("="))
                remote.append("export ").append(line).append("; ");
        }
        if ("ctrl-h".equals(backspace))
            remote.append("stty erase ^H 2>/dev/null; ");
        else if ("del".equals(backspace))
            remote.append("stty erase ^? 2>/dev/null; ");
        if (!startup.isEmpty()) remote.append(startup).append("; ");
        remote.append("exec ${SHELL:-/bin/sh} -l");
        return remote.toString();
    }

    /** ssh -N forwarding command for a port-forwarding rule. */
    public static String buildForwardCommand(Context c, JSONObject rule,
                                             JSONObject host) {
        JSONObject r = resolveHost(c, host);
        String type = rule.optString("type", "local");
        String bindAddr = rule.optString("bindAddr", "127.0.0.1");
        if (bindAddr.isEmpty()) bindAddr = "127.0.0.1";
        int bindPort = rule.optInt("bindPort", 0);
        StringBuilder cmd = new StringBuilder();
        cmd.append("command -v ssh >/dev/null 2>&1 || pkg install -y openssh; ");
        cmd.append("echo ").append(shellQuote("Port forwarding "
                + rule.optString("label") + " (" + type + ") - Ctrl-C to stop"));
        cmd.append("; ssh -N").append(sshOptions(c, r));
        cmd.append(" -p ").append(r.optInt("port", 22));
        String key = keyPathFor(c, r);
        if (!key.isEmpty())
            cmd.append(" -i ").append(shellQuote(key))
                    .append(" -o IdentitiesOnly=yes");
        String jumpProxy = jumpProxyCommand(c, r);
        if (!jumpProxy.isEmpty()) {
            cmd.append(" -o ProxyCommand=").append(shellQuote(jumpProxy));
        } else {
            String jump = jumpSpec(c, r);
            if (!jump.isEmpty())
                cmd.append(" -J ").append(shellQuote(jump));
        }
        cmd.append(" -o ExitOnForwardFailure=yes");
        if ("dynamic".equals(type)) {
            cmd.append(" -D ").append(bindAddr).append(':').append(bindPort);
        } else if ("remote".equals(type)) {
            cmd.append(" -R ").append(bindAddr).append(':').append(bindPort)
                    .append(':').append(rule.optString("destHost"))
                    .append(':').append(rule.optInt("destPort", 22));
        } else {
            cmd.append(" -L ").append(bindAddr).append(':').append(bindPort)
                    .append(':').append(rule.optString("destHost"))
                    .append(':').append(rule.optInt("destPort", 22));
        }
        cmd.append(' ').append(shellQuote(r.optString("username") + "@"
                + r.optString("host")));
        return TerminalV14.wrapForwardCommand(c, rule.optString("id"),
                cmd.toString());
    }

    /** Interactive sftp session command (fallback / terminal mode). */
    public static String buildSftpCommand(Context c, JSONObject host) {
        JSONObject r = resolveHost(c, host);
        StringBuilder cmd = new StringBuilder();
        cmd.append("command -v sftp >/dev/null 2>&1 || pkg install -y openssh; ");
        cmd.append("sftp").append(sshOptions(c, r));
        cmd.append(" -P ").append(r.optInt("port", 22));
        String key = keyPathFor(c, r);
        if (!key.isEmpty())
            cmd.append(" -i ").append(shellQuote(key))
                    .append(" -o IdentitiesOnly=yes");
        String jumpProxy = jumpProxyCommand(c, r);
        if (!jumpProxy.isEmpty()) {
            cmd.append(" -o ProxyCommand=").append(shellQuote(jumpProxy));
        } else {
            String jump = jumpSpec(c, r);
            if (!jump.isEmpty())
                cmd.append(" -J ").append(shellQuote(jump));
        }
        cmd.append(' ').append(shellQuote(r.optString("username") + "@"
                + r.optString("host")));
        return cmd.append('\n').toString();
    }

    public static void touchHost(Context c, String hostId) {
        JSONArray hosts = loadHostsMigrated(c);
        JSONObject h = findById(hosts, hostId);
        if (h == null) return;
        try {
            h.put("lastConnected", System.currentTimeMillis());
            h.put("uses", h.optInt("uses", 0) + 1);
        } catch (JSONException ignored) { }
        saveArray(c, "hosts", hosts);
    }

    // ------------------------------------------------------------------
    // Base activity: themed programmatic UI helpers
    // ------------------------------------------------------------------

    public static abstract class Base extends Activity {
        protected SharedPreferences prefs;
        protected TerminalThemes.Scheme scheme;
        protected final Handler handler = new Handler(Looper.getMainLooper());

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            prefs = prefs(this);
            scheme = currentScheme(this);
            if (!prefs.getBoolean("allow_screenshots", true)
                    && System.currentTimeMillis()
                    > TerminalV14.screenshotAllowedUntil)
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            checkPinGate();
            if (Build.VERSION.SDK_INT >= 21) {
                getWindow().setStatusBarColor(scheme.bar());
                getWindow().setNavigationBarColor(scheme.bar());
            }
        }

        /** PIN gate for hub/SFTP/serial when a PIN is set. */
        protected void checkPinGate() {
            if (TerminalV14.isUnlocked()) return;
            if (TerminalV15.hasPattern(this)) {
                TerminalV15.showPatternDialog(this, false, null);
                return;
            }
            if (!TerminalV14.hasPin(this)) return;
            LinearLayout form = new LinearLayout(this);
            form.setOrientation(LinearLayout.VERTICAL);
            form.setPadding(dp(16), dp(8), dp(16), dp(8));
            final EditText pinField = new EditText(this);
            pinField.setHint(s(R.string.v14_pin_enter));
            pinField.setInputType(InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            form.addView(pinField);
            final AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle(s(R.string.v14_pin_lock))
                    .setView(form)
                    .setCancelable(false)
                    .setPositiveButton(s(R.string.term_done), null)
                    .setNegativeButton(s(R.string.term_cancel),
                            new DialogInterface.OnClickListener() {
                                @Override public void onClick(
                                        DialogInterface d, int w) {
                                    finish();
                                }
                            })
                    .show();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (TerminalV14.checkPin(Base.this,
                                    pinField.getText().toString()
                                            .trim())) {
                                TerminalV14.markUnlocked(Base.this);
                                dialog.dismiss();
                            } else {
                                toast(s(R.string.v14_pin_wrong));
                            }
                        }
                    });
        }

        /**
         * v17: terminal hub chrome is always LTR (drawer left,
         * actions right), even when the app language is Persian
         * RTL — mirroring reversed the bars in v16.
         */
        @Override public void setContentView(android.view.View view) {
            if (view != null)
                view.setLayoutDirection(
                        android.view.View.LAYOUT_DIRECTION_LTR);
            super.setContentView(view);
        }

        protected int dp(float v) {
            return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
        }

        protected String s(int resId) { return getString(resId); }

        protected GradientDrawable pill(int color, float radiusDp) {
            GradientDrawable d = new GradientDrawable();
            d.setColor(color);
            d.setCornerRadius(dp(radiusDp));
            return d;
        }

        protected TextView text(String value, float size, int color, boolean bold) {
            TextView t = new TextView(this);
            t.setText(value);
            t.setTextSize(size);
            t.setTextColor(color);
            t.setIncludeFontPadding(true);
            if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
            return t;
        }

        protected Button button(String label, boolean accent) {
            Button b = Ui.fixButton(new Button(this));
            b.setText(label);
            b.setTextColor(accent ? Color.WHITE : scheme.text());
            b.setTextSize(13f);
            b.setAllCaps(false);
            b.setFocusable(false);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setPadding(dp(12), 0, dp(12), 0);
            b.setBackground(pill(accent ? scheme.accent() : scheme.surface(), 8));
            return b;
        }

        protected EditText field(LinearLayout parent, String hint, String value) {
            EditText e = new EditText(this);
            e.setHint(hint);
            e.setText(value == null ? "" : value);
            e.setTextColor(scheme.text());
            e.setHintTextColor(scheme.subText());
            e.setTextSize(14f);
            e.setSingleLine(true);
            e.setBackground(pill(scheme.surface(), 8));
            e.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(4), 0, dp(4));
            parent.addView(e, lp);
            return e;
        }

        protected EditText multiField(LinearLayout parent, String hint,
                                      String value, int lines) {
            EditText e = field(parent, hint, value);
            e.setSingleLine(false);
            e.setMinLines(lines);
            e.setGravity(Gravity.TOP);
            e.setTypeface(Typeface.MONOSPACE);
            return e;
        }

        protected TextView sectionTitle(LinearLayout parent, String value) {
            TextView t = text(value.toUpperCase(Locale.US), 12f,
                    scheme.subText(), true);
            t.setPadding(0, dp(14), 0, dp(6));
            parent.addView(t);
            return t;
        }

        protected LinearLayout card(LinearLayout parent) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(pill(scheme.surface(), 10));
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            row.setMinimumHeight(dp(56));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(4), 0, dp(4));
            parent.addView(row, lp);
            return row;
        }

        protected LinearLayout cardTexts(LinearLayout row, String title,
                                         String detail) {
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(Ui.ellipsize(
                    text(title, 15f, scheme.text(), false), 1));
            if (detail != null && !detail.isEmpty())
                texts.addView(Ui.ellipsize(
                        text(detail, 12f, scheme.subText(), false), 2));
            row.addView(texts, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            return texts;
        }

        protected Button cardButton(LinearLayout row, String label,
                                    boolean accent,
                                    View.OnClickListener listener) {
            Button b = button(label, accent);
            b.setOnClickListener(listener);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(48));
            lp.setMarginStart(dp(8));
            row.addView(b, lp);
            return b;
        }

        protected void confirm(String title, final Runnable action) {
            new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMessage(s(R.string.term_delete_confirm))
                    .setPositiveButton(s(R.string.term_delete),
                            new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    action.run();
                                }
                            })
                    .setNegativeButton(s(R.string.term_cancel), null)
                    .show();
        }

        protected void toast(String message) {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        }

        protected void copyText(String label, String value) {
            ClipboardManager cm = (ClipboardManager)
                    getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(label, value));
            toast(s(R.string.term_copied));
        }

        /** Spinner with themed text; returns it already added to parent. */
        protected Spinner spinner(LinearLayout parent, List<String> items,
                                  int selected) {
            Spinner sp = new Spinner(this);
            ArrayAdapter<String> adapter = new ArrayAdapter<String>(this,
                    android.R.layout.simple_spinner_item, items) {
                @Override public View getView(int pos, View convert,
                                              ViewGroup parentView) {
                    View v = super.getView(pos, convert, parentView);
                    if (v instanceof TextView)
                        ((TextView) v).setTextColor(scheme.text());
                    return v;
                }
            };
            adapter.setDropDownViewResource(
                    android.R.layout.simple_spinner_dropdown_item);
            sp.setAdapter(adapter);
            if (selected >= 0 && selected < items.size()) sp.setSelection(selected);
            sp.setBackground(pill(scheme.surface(), 8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
            lp.setMargins(0, dp(4), 0, dp(4));
            parent.addView(sp, lp);
            return sp;
        }

        protected CheckBox check(LinearLayout parent, String label,
                                 boolean checked,
                                 CheckBox.OnCheckedChangeListener listener) {
            CheckBox box = new CheckBox(this);
            box.setText(label);
            box.setTextColor(scheme.text());
            box.setTextSize(14f);
            box.setChecked(checked);
            if (listener != null) box.setOnCheckedChangeListener(listener);
            parent.addView(box);
            return box;
        }

        protected AlertDialog formDialog(String title, LinearLayout content,
                                         String positive,
                                         DialogInterface.OnClickListener onOk) {
            ScrollView scroll = new ScrollView(this);
            content.setBackgroundColor(scheme.bar());
            content.setPadding(dp(16), dp(8), dp(16), dp(12));
            scroll.addView(content);
            AlertDialog.Builder b = new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setView(scroll)
                    .setNegativeButton(s(R.string.term_cancel), null);
            if (positive != null) b.setPositiveButton(positive, onOk);
            return b.show();
        }

        protected LinearLayout form() {
            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            return content;
        }
    }

    // ------------------------------------------------------------------
    // Hub activity: drawer navigation + sections
    // ------------------------------------------------------------------

    public static class HubActivity extends Base {
        private static final String[] SECTIONS = {
                "hosts", "terminals", "sftp", "pf", "snippets",
                "keychain", "known", "themes", "settings", "logs"};
        private String section = "hosts";
        private LinearLayout drawer;
        private LinearLayout content;
        private TextView headerTitle;
        private String query = "";
        private int hostSort = 0; // 0 name, 1 recent, 2 favorites
        private String logFilter = "all";
        // v14 state
        private boolean multiSelect = false;
        private final java.util.Set<String> selectedIds =
                new java.util.HashSet<>();
        private String tagFilter = "";
        private boolean snippetSortName = false;
        private boolean themeFavOnly = false;
        private String pendingExportText = "";
        private String pendingExportName = "mdauto-terminal.json";
        // v15 list unification + tablet detail pane
        private String genericMultiSection = "";
        private final java.util.Set<String> genericSelected =
                new java.util.HashSet<>();
        private int listSort = 0; // 0 name, 1 date
        private LinearLayout detailPane;
        private String detailTitle = "";
        private String detailText = "";
        private boolean pendingCloseAfter = false;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String start = getIntent() != null
                    ? getIntent().getStringExtra("section") : null;
            if (start != null) section = start;
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.HORIZONTAL);
            root.setBackgroundColor(scheme.bg);
            Ui.applyRtl(root);

            drawer = new LinearLayout(this);
            drawer.setOrientation(LinearLayout.VERTICAL);
            drawer.setBackgroundColor(scheme.bar());
            drawer.setPadding(dp(8), dp(12), dp(8), dp(12));
            ScrollView drawerScroll = new ScrollView(this);
            drawerScroll.addView(drawer);
            // Below 600dp the permanent 168dp drawer left only
            // 128-219dp of content; use a 56dp icon rail there so
            // content keeps >=240dp at 360dp. Full drawer >=600dp.
            root.addView(drawerScroll, new LinearLayout.LayoutParams(
                    dp(Ui.screenWidthDp(this) < 600 ? 56 : 168),
                    ViewGroup.LayoutParams.MATCH_PARENT));

            LinearLayout right = new LinearLayout(this);
            right.setOrientation(LinearLayout.VERTICAL);
            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setBackgroundColor(scheme.bar());
            header.setPadding(dp(12), 0, dp(8), 0);
            headerTitle = Ui.ellipsize(text("", 17f, scheme.text(), true), 1);
            header.addView(headerTitle, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button back = button(s(R.string.term_close), false);
            back.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { finish(); }
            });
            header.addView(back, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)));
            right.addView(header, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));

            ScrollView scroll = new ScrollView(this);
            content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(12), dp(8), dp(12), dp(16));
            scroll.addView(content);
            int widthDp = Ui.screenWidthDp(this);
            if (widthDp >= 600) {
                // Tablet two-pane: list (max ~405dp) + detail pane.
                LinearLayout split = new LinearLayout(this);
                split.setOrientation(LinearLayout.HORIZONTAL);
                split.addView(scroll, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
                ScrollView detailScroll = new ScrollView(this);
                detailScroll.setBackgroundColor(scheme.bar());
                detailPane = new LinearLayout(this);
                detailPane.setOrientation(LinearLayout.VERTICAL);
                detailPane.setPadding(dp(16), dp(12), dp(16), dp(16));
                detailScroll.addView(detailPane);
                split.addView(detailScroll, new LinearLayout.LayoutParams(
                        dp(widthDp >= 840 ? 405 : 320),
                        ViewGroup.LayoutParams.MATCH_PARENT));
                right.addView(split, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            } else {
                right.addView(scroll, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            }
            root.addView(right, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            setContentView(root);
            render();
        }

        private String sectionTitle(String key) {
            if ("hosts".equals(key)) return s(R.string.term_hosts);
            if ("terminals".equals(key)) return s(R.string.term_terminals);
            if ("sftp".equals(key)) return s(R.string.term_sftp);
            if ("pf".equals(key)) return s(R.string.term_port_forwarding);
            if ("snippets".equals(key)) return s(R.string.term_snippets);
            if ("keychain".equals(key)) return s(R.string.term_keychain);
            if ("known".equals(key)) return s(R.string.term_known_hosts);
            if ("themes".equals(key)) return s(R.string.term_themes);
            if ("settings".equals(key)) return s(R.string.term_settings);
            return s(R.string.term_logs);
        }

        private int sectionCount(String key) {
            if ("hosts".equals(key)) return loadHostsMigrated(this).length();
            if ("pf".equals(key)) return loadArray(this, "pf_rules").length();
            if ("snippets".equals(key)) return loadArray(this, "snippets").length();
            if ("keychain".equals(key)) return loadArray(this, "identities").length();
            if ("themes".equals(key)) return TerminalThemes.ALL.length;
            if ("known".equals(key)) return knownHostLines().size();
            return -1;
        }

        private void renderDrawer() {
            drawer.removeAllViews();
            boolean rail = Ui.screenWidthDp(this) < 600;
            if (!rail) {
                TextView title = Ui.ellipsize(text(
                        s(R.string.term_hub_title), 16f,
                        scheme.text(), true), 1);
                title.setPadding(dp(8), 0, 0, dp(10));
                drawer.addView(title);
            }
            for (final String key : SECTIONS) {
                int count = sectionCount(key);
                String label = sectionTitle(key)
                        + (count >= 0 ? "  (" + count + ")" : "");
                // Icon rail: first letter/glyph only, full title in
                // the content description + header.
                Button b = button(rail ? railGlyph(key) : label,
                        key.equals(section));
                b.setContentDescription(label);
                b.setGravity(rail ? Gravity.CENTER
                        : Gravity.START | Gravity.CENTER_VERTICAL);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        section = key;
                        query = "";
                        render();
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(48));
                lp.setMargins(0, dp(2), 0, dp(2));
                drawer.addView(b, lp);
            }
            // Bottom of the drawer: Settings is a section above;
            // Support & feedback sits under it (v15, J2).
            boolean railMode = Ui.screenWidthDp(this) < 600;
            Button support = button(railMode ? "?"
                    : s(R.string.v15_help_feedback), false);
            support.setContentDescription(s(R.string.v15_help_feedback));
            support.setGravity(railMode ? Gravity.CENTER
                    : Gravity.START | Gravity.CENTER_VERTICAL);
            support.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    TerminalV15.showHelp(HubActivity.this);
                }
            });
            LinearLayout.LayoutParams slp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
            slp2.setMargins(0, dp(10), 0, dp(2));
            drawer.addView(support, slp2);
            Button diag = button(railMode ? "ⓘ"
                    : s(R.string.v15_diagnostics), false);
            diag.setContentDescription(s(R.string.v15_diagnostics));
            diag.setGravity(railMode ? Gravity.CENTER
                    : Gravity.START | Gravity.CENTER_VERTICAL);
            diag.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    TerminalV15.showDiagnostics(HubActivity.this);
                }
            });
            drawer.addView(diag, slp2);
        }

        private String railGlyph(String key) {
            if ("hosts".equals(key)) return "⌂";
            if ("terminals".equals(key)) return ">_";
            if ("sftp".equals(key)) return "⇅";
            if ("pf".equals(key)) return "⇄";
            if ("snippets".equals(key)) return "✂";
            if ("keychain".equals(key)) return "⚿";
            if ("known".equals(key)) return "✓";
            if ("themes".equals(key)) return "◐";
            if ("settings".equals(key)) return "⚙";
            return "☰";
        }

        private void render() {
            scheme = currentScheme(this);
            renderDrawer();
            headerTitle.setText(sectionTitle(section));
            content.removeAllViews();
            if ("hosts".equals(section)) renderHosts();
            else if ("terminals".equals(section)) renderTerminals();
            else if ("sftp".equals(section)) renderSftpPicker();
            else if ("pf".equals(section)) renderForwarding();
            else if ("snippets".equals(section)) renderSnippets();
            else if ("keychain".equals(section)) renderKeychain();
            else if ("known".equals(section)) renderKnownHosts();
            else if ("themes".equals(section)) renderThemes();
            else if ("settings".equals(section)) renderSettings();
            else renderLogs();
            if ("settings".equals(section) && !query.isEmpty())
                filterSettingsRows();
            renderDetail();
        }

        /** Tablet detail pane content (list + detail, J6). */
        private void renderDetail() {
            if (detailPane == null) return;
            detailPane.removeAllViews();
            TextView title = text(detailTitle.isEmpty()
                    ? sectionTitle(section) : detailTitle,
                    17f, scheme.text(), true);
            detailPane.addView(title);
            TextView body = text(detailText.isEmpty()
                    ? "Select an item to see its details here."
                    : detailText, 13f, scheme.subText(), false);
            body.setPadding(0, dp(8), 0, dp(8));
            detailPane.addView(body);
            Button help = button(s(R.string.v15_help_feedback), false);
            help.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    TerminalV15.showHelp(HubActivity.this);
                }
            });
            detailPane.addView(help, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        }

        private void setDetail(String title, String text) {
            detailTitle = title;
            detailText = text;
            renderDetail();
        }

        /** Settings search: hide rows that do not match (J3). */
        private void filterSettingsRows() {
            String q = query.toLowerCase(Locale.US);
            for (int i = 1; i < content.getChildCount(); i++) {
                View child = content.getChildAt(i);
                String text = viewText(child).toLowerCase(Locale.US);
                if (!text.isEmpty() && !text.contains(q))
                    child.setVisibility(View.GONE);
            }
        }

        private String viewText(View view) {
            StringBuilder sb = new StringBuilder();
            if (view instanceof TextView)
                sb.append(((TextView) view).getText()).append(' ');
            if (view instanceof ViewGroup) {
                ViewGroup group = (ViewGroup) view;
                for (int i = 0; i < group.getChildCount(); i++)
                    sb.append(viewText(group.getChildAt(i)));
            }
            return sb.toString();
        }

        // ---- v15 unified list bar: Search + Sort + multi-select ----
        private void listBar(final String sectionKey,
                             final List<String> allIds,
                             final Runnable deleteSelected) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            content.addView(row);
            Button sort = button(listSort == 0
                    ? s(R.string.term_sort_name)
                    : s(R.string.v14_sort_date), false);
            sort.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    listSort = (listSort + 1) % 2;
                    render();
                }
            });
            row.addView(sort, new LinearLayout.LayoutParams(
                    0, dp(40), 1f));
            final boolean active = sectionKey.equals(genericMultiSection);
            Button multi = button(s(R.string.v14_multi_select)
                    + (active ? " (" + genericSelected.size() + ")" : ""),
                    active);
            multi.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (active) {
                        genericMultiSection = "";
                        genericSelected.clear();
                    } else {
                        genericMultiSection = sectionKey;
                        genericSelected.clear();
                    }
                    render();
                }
            });
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    0, dp(40), 1f);
            mlp.setMarginStart(dp(8));
            row.addView(multi, mlp);
            if (active) {
                // Contextual bar order: Delete / Edit / More, then
                // Clear selections / Select all.
                LinearLayout bar = new LinearLayout(this);
                bar.setOrientation(LinearLayout.HORIZONTAL);
                content.addView(bar);
                Button delete = button(s(R.string.term_delete), false);
                delete.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (genericSelected.isEmpty()) return;
                        confirm(String.format(
                                        s(R.string.v14_selected_count),
                                        genericSelected.size()),
                                new Runnable() {
                                    @Override public void run() {
                                        deleteSelected.run();
                                        genericSelected.clear();
                                        genericMultiSection = "";
                                        render();
                                    }
                                });
                    }
                });
                bar.addView(delete, new LinearLayout.LayoutParams(
                        0, dp(42), 1f));
                Button clear = button(s(R.string.v15_clear_selection),
                        false);
                clear.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        genericSelected.clear();
                        render();
                    }
                });
                LinearLayout.LayoutParams clp =
                        new LinearLayout.LayoutParams(0, dp(42), 1f);
                clp.setMarginStart(dp(8));
                bar.addView(clear, clp);
                Button all = button(s(R.string.v15_select_all), false);
                all.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        genericSelected.addAll(allIds);
                        render();
                    }
                });
                LinearLayout.LayoutParams alp =
                        new LinearLayout.LayoutParams(0, dp(42), 1f);
                alp.setMarginStart(dp(8));
                bar.addView(all, alp);
            }
        }

        private boolean genericMultiActive(String sectionKey) {
            return sectionKey.equals(genericMultiSection);
        }

        private void genericCheckBox(LinearLayout row, final String id) {
            CheckBox box = new CheckBox(this);
            box.setChecked(genericSelected.contains(id));
            box.setOnCheckedChangeListener(
                    new CheckBox.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(
                                android.widget.CompoundButton b,
                                boolean checked) {
                            if (checked) genericSelected.add(id);
                            else genericSelected.remove(id);
                            render();
                        }
                    });
            row.addView(box);
        }

        /** Sort a JSON array by label or created/lastConnected. */
        private JSONArray sortedArray(JSONArray array) {
            List<JSONObject> list = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o != null) list.add(o);
            }
            Collections.sort(list, new Comparator<JSONObject>() {
                @Override public int compare(JSONObject a, JSONObject b) {
                    if (listSort == 1) {
                        long da = Math.max(a.optLong("created"),
                                a.optLong("lastConnected"));
                        long db = Math.max(b.optLong("created"),
                                b.optLong("lastConnected"));
                        return Long.compare(db, da);
                    }
                    return a.optString("label").compareToIgnoreCase(
                            b.optString("label"));
                }
            });
            JSONArray out = new JSONArray();
            for (JSONObject o : list) out.put(o);
            return out;
        }

        private EditText searchField() {
            EditText e = field(content, s(R.string.term_search), query);
            e.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence a, int b,
                                                        int c, int d) { }
                @Override public void onTextChanged(CharSequence a, int b,
                                                    int c, int d) { }
                @Override public void afterTextChanged(Editable a) {
                    String q = a.toString();
                    if (!q.equals(query)) {
                        query = q;
                        // Re-render list only, keeping focus in the field:
                        // simplest correct approach is a full render and
                        // refocus is lost, so debounce via handler instead.
                        handler.removeCallbacksAndMessages("search");
                        handler.postAtTime(new Runnable() {
                            @Override public void run() { render(); }
                        }, "search", android.os.SystemClock.uptimeMillis() + 600);
                    }
                }
            });
            return e;
        }

        private boolean matches(String haystack) {
            return query.isEmpty() || haystack.toLowerCase(Locale.US)
                    .contains(query.toLowerCase(Locale.US));
        }

        private void emptyNote(String message) {
            TextView t = text(message, 14f, scheme.subText(), false);
            t.setPadding(0, dp(14), 0, dp(4));
            content.addView(t);
        }

        private Button actionButton(String label, boolean accent,
                                    View.OnClickListener listener) {
            Button b = button(label, accent);
            b.setOnClickListener(listener);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
            lp.setMargins(0, dp(4), 0, dp(4));
            content.addView(b, lp);
            return b;
        }

        /**
         * Return a host connection with its per-session display
         * settings (theme/font/cursor/charset) — these apply to the
         * new session only and never overwrite the global settings.
         */
        private void finishWithHostCommand(String label, String command,
                                           JSONObject resolved) {
            Intent result = new Intent();
            result.putExtra("hub_command", command);
            result.putExtra("hub_label", label);
            result.putExtra("hub_new_session", true);
            if (!resolved.optString("id").isEmpty())
                result.putExtra("hub_host_id", resolved.optString("id"));
            if (!resolved.optString("theme").isEmpty())
                result.putExtra("hub_theme", resolved.optString("theme"));
            if (resolved.optInt("fontSizePx", 0) > 0)
                result.putExtra("hub_font_size",
                        resolved.optInt("fontSizePx"));
            if (!resolved.optString("fontAsset").isEmpty())
                result.putExtra("hub_font_asset",
                        resolved.optString("fontAsset"));
            if (!resolved.optString("cursorBlink").isEmpty())
                result.putExtra("hub_cursor_blink",
                        resolved.optString("cursorBlink"));
            if (!resolved.optString("charset").isEmpty())
                result.putExtra("hub_charset",
                        resolved.optString("charset"));
            setResult(RESULT_OK, result);
            finish();
        }

        /** Return a command to TerminalActivity and close the hub. */
        private void finishWithCommand(String label, String command,
                                       boolean newSession, String theme) {
            Intent result = new Intent();
            result.putExtra("hub_command", command);
            result.putExtra("hub_label", label);
            result.putExtra("hub_new_session", newSession);
            if (pendingCloseAfter) {
                result.putExtra("hub_close_after", true);
                pendingCloseAfter = false;
            }
            if (theme != null && !theme.isEmpty())
                result.putExtra("hub_theme", theme);
            setResult(RESULT_OK, result);
            finish();
        }

        // ---------------- Hosts + groups ----------------

        private void renderHosts() {
            searchField();
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            content.addView(actions);
            Button addHost = button("+ " + s(R.string.term_add_host), true);
            addHost.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { hostEditor(null); }
            });
            actions.addView(addHost, new LinearLayout.LayoutParams(0, dp(48), 1f));
            Button addGroup = button("+ " + s(R.string.term_add_group), false);
            addGroup.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { groupEditor(null); }
            });
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(0, dp(48), 1f);
            glp.setMarginStart(dp(8));
            actions.addView(addGroup, glp);

            // v14: data export/import + ssh config import
            LinearLayout dataRow = new LinearLayout(this);
            dataRow.setOrientation(LinearLayout.HORIZONTAL);
            content.addView(dataRow);
            Button exportData = button(s(R.string.v14_export_data), false);
            exportData.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { exportDataDialog(); }
            });
            dataRow.addView(exportData,
                    new LinearLayout.LayoutParams(0, dp(44), 1f));
            Button importData = button(s(R.string.v14_import_data), false);
            importData.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    pickDocument(4103);
                }
            });
            LinearLayout.LayoutParams idlp =
                    new LinearLayout.LayoutParams(0, dp(44), 1f);
            idlp.setMarginStart(dp(8));
            dataRow.addView(importData, idlp);
            Button sshConfig = button(s(R.string.v14_ssh_config_import),
                    false);
            sshConfig.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sshConfigDialog();
                }
            });
            LinearLayout.LayoutParams sclp =
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
            sclp.setMargins(0, dp(6), 0, 0);
            content.addView(sshConfig, sclp);

            // Tag filter chips + multi-select toggle
            java.util.Set<String> allTags = new java.util.TreeSet<>();
            JSONArray tagHosts = loadHostsMigrated(this);
            for (int i = 0; i < tagHosts.length(); i++) {
                JSONObject th = tagHosts.optJSONObject(i);
                if (th == null) continue;
                for (String tag : th.optString("tags").split("[,\\s]+"))
                    if (!tag.trim().isEmpty()) allTags.add(tag.trim());
            }
            if (!allTags.isEmpty()) {
                LinearLayout tagRow = new LinearLayout(this);
                tagRow.setOrientation(LinearLayout.HORIZONTAL);
                HorizontalScrollView tagScroll =
                        new HorizontalScrollView(this);
                tagScroll.setHorizontalScrollBarEnabled(false);
                tagScroll.addView(tagRow);
                content.addView(tagScroll);
                Button allTag = button(s(R.string.v14_all_tags),
                        tagFilter.isEmpty());
                allTag.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        tagFilter = "";
                        render();
                    }
                });
                tagRow.addView(allTag, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));
                for (final String tag : allTags) {
                    Button chip = button(tag, tag.equals(tagFilter));
                    chip.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            tagFilter = tag.equals(tagFilter) ? "" : tag;
                            render();
                        }
                    });
                    LinearLayout.LayoutParams chipLp =
                            new LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.WRAP_CONTENT,
                                    dp(38));
                    chipLp.setMarginStart(dp(6));
                    tagRow.addView(chip, chipLp);
                }
            }
            Button multi = button(s(R.string.v14_multi_select)
                    + (multiSelect ? " (" + selectedIds.size() + ")" : ""),
                    multiSelect);
            multi.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    multiSelect = !multiSelect;
                    if (!multiSelect) selectedIds.clear();
                    render();
                }
            });
            LinearLayout.LayoutParams mlp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
            mlp2.setMargins(0, dp(6), 0, 0);
            content.addView(multi, mlp2);
            if (multiSelect && !selectedIds.isEmpty()) {
                LinearLayout bulkRow = new LinearLayout(this);
                bulkRow.setOrientation(LinearLayout.HORIZONTAL);
                content.addView(bulkRow);
                Button bulkDelete = button(
                        s(R.string.v14_bulk_delete), false);
                bulkDelete.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        confirm(String.format(
                                        s(R.string.v14_selected_count),
                                        selectedIds.size()),
                                new Runnable() {
                                    @Override public void run() {
                                        JSONArray hosts =
                                                loadHostsMigrated(
                                                        HubActivity.this);
                                        JSONArray kept = new JSONArray();
                                        for (int i = 0;
                                             i < hosts.length(); i++) {
                                            JSONObject h = hosts
                                                    .optJSONObject(i);
                                            if (h != null && !selectedIds
                                                    .contains(h.optString(
                                                            "id")))
                                                kept.put(h);
                                        }
                                        saveArray(HubActivity.this,
                                                "hosts", kept);
                                        selectedIds.clear();
                                        multiSelect = false;
                                        render();
                                    }
                                });
                    }
                });
                bulkRow.addView(bulkDelete,
                        new LinearLayout.LayoutParams(0, dp(44), 1f));
                Button bulkMove = button(s(R.string.v14_bulk_move), false);
                bulkMove.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        bulkMoveDialog();
                    }
                });
                LinearLayout.LayoutParams bmlp =
                        new LinearLayout.LayoutParams(0, dp(44), 1f);
                bmlp.setMarginStart(dp(8));
                bulkRow.addView(bulkMove, bmlp);
            }

            Button sort = button(hostSort == 0 ? s(R.string.term_sort_name)
                    : hostSort == 1 ? s(R.string.term_sort_recent)
                    : s(R.string.term_sort_favorites), false);
            sort.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    hostSort = (hostSort + 1) % 3;
                    render();
                }
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
            slp.setMargins(0, dp(6), 0, 0);
            content.addView(sort, slp);

            // Quick connect
            final EditText quick = field(content,
                    s(R.string.term_quick_connect), "");
            Button quickGo = button(s(R.string.term_connect), false);
            quickGo.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    String spec = quick.getText().toString().trim();
                    if (spec.isEmpty()) return;
                    try {
                        JSONObject h = new JSONObject();
                        String user = "";
                        String rest = spec;
                        int at = spec.lastIndexOf('@');
                        if (at > 0) {
                            user = spec.substring(0, at);
                            rest = spec.substring(at + 1);
                        }
                        int port = 22;
                        int colon = rest.lastIndexOf(':');
                        if (colon > 0) {
                            try {
                                port = Integer.parseInt(rest.substring(colon + 1));
                                rest = rest.substring(0, colon);
                            } catch (NumberFormatException ignored) { }
                        }
                        h.put("label", rest);
                        h.put("host", rest);
                        h.put("username", user);
                        h.put("port", port);
                        h.put("auth", "password");
                        log(HubActivity.this, "ssh", "Quick connect " + spec);
                        String history = prefs.getString(
                                "quick_history", "");
                        java.util.List<String> hist =
                                new java.util.ArrayList<>();
                        hist.add(spec);
                        for (String old : history.split("\n"))
                            if (!old.isEmpty() && !hist.contains(old)
                                    && hist.size() < 8)
                                hist.add(old);
                        StringBuilder histText = new StringBuilder();
                        for (String entry : hist) {
                            if (histText.length() > 0)
                                histText.append('\n');
                            histText.append(entry);
                        }
                        prefs.edit().putString("quick_history",
                                histText.toString()).apply();
                        finishWithCommand(rest,
                                buildConnectCommand(HubActivity.this, h),
                                true, "");
                    } catch (JSONException ignored) { }
                }
            });
            content.addView(quickGo, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
            String quickHistory = prefs.getString("quick_history", "");
            if (!quickHistory.isEmpty()) {
                sectionTitle(content, s(R.string.v14_quick_history));
                for (final String entry : quickHistory.split("\n")) {
                    if (entry.trim().isEmpty()) continue;
                    LinearLayout hRow = card(content);
                    cardTexts(hRow, entry, "");
                    cardButton(hRow, s(R.string.term_connect), false,
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    quick.setText(entry);
                                    quickGo.performClick();
                                }
                            });
                }
            }

            JSONArray groups = loadArray(this, "groups");
            if (groups.length() > 0) {
                sectionTitle(content, s(R.string.term_group));
                for (int i = 0; i < groups.length(); i++) {
                    final JSONObject g = groups.optJSONObject(i);
                    if (g == null) continue;
                    LinearLayout row = card(content);
                    int members = 0;
                    JSONArray all = loadHostsMigrated(this);
                    for (int j = 0; j < all.length(); j++) {
                        JSONObject h = all.optJSONObject(j);
                        if (h != null && g.optString("id")
                                .equals(h.optString("groupId"))) members++;
                    }
                    cardTexts(row, g.optString("label"),
                            members + " · " + g.optString("username")
                                    + (g.optInt("port", 0) > 0
                                    ? ":" + g.optInt("port") : ""));
                    cardButton(row, s(R.string.term_edit), false,
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    groupEditor(g);
                                }
                            });
                    cardButton(row, s(R.string.term_delete), false,
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    confirm(g.optString("label"),
                                            new Runnable() {
                                                @Override public void run() {
                                                    JSONArray gs = loadArray(
                                                            HubActivity.this, "groups");
                                                    int idx = indexById(gs,
                                                            g.optString("id"));
                                                    if (idx >= 0) gs.remove(idx);
                                                    saveArray(HubActivity.this,
                                                            "groups", gs);
                                                    log(HubActivity.this, "hosts",
                                                            "Group deleted: "
                                                                    + g.optString("label"));
                                                    render();
                                                }
                                            });
                                }
                            });
                }
            }

            JSONArray hosts = loadHostsMigrated(this);
            List<JSONObject> list = new ArrayList<>();
            for (int i = 0; i < hosts.length(); i++) {
                JSONObject h = hosts.optJSONObject(i);
                if (h == null) continue;
                String hay = h.optString("label") + " " + h.optString("host")
                        + " " + h.optString("username") + " "
                        + h.optString("tags");
                if (!tagFilter.isEmpty()
                        && !(" " + h.optString("tags").replace(',', ' ')
                        + " ").contains(" " + tagFilter + " "))
                    continue;
                if (matches(hay)) list.add(h);
            }
            Collections.sort(list, new Comparator<JSONObject>() {
                @Override public int compare(JSONObject a, JSONObject b) {
                    if (hostSort == 1)
                        return Long.compare(b.optLong("lastConnected"),
                                a.optLong("lastConnected"));
                    if (hostSort == 2) {
                        int f = Boolean.compare(b.optBoolean("favorite"),
                                a.optBoolean("favorite"));
                        if (f != 0) return f;
                    }
                    String la = a.optString("label").isEmpty()
                            ? a.optString("host") : a.optString("label");
                    String lb = b.optString("label").isEmpty()
                            ? b.optString("host") : b.optString("label");
                    return la.compareToIgnoreCase(lb);
                }
            });
            sectionTitle(content, s(R.string.term_hosts));
            if (list.isEmpty()) {
                emptyNote(s(R.string.term_no_hosts));
                emptyNote(s(R.string.v14_export_desc));
            }
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm",
                    Locale.US);
            for (final JSONObject h : list) {
                JSONObject r = resolveHost(this, h);
                LinearLayout row = card(content);
                String label = h.optString("label").isEmpty()
                        ? h.optString("host") : h.optString("label");
                if (!h.optString("os").isEmpty())
                    label = "[" + TerminalV15.osBadgeLetter(
                            h.optString("os")) + "] " + label;
                if (!h.optString("icon").isEmpty())
                    label = h.optString("icon") + " " + label;
                if (h.optBoolean("favorite")) label = "★ " + label;
                long last = h.optLong("lastConnected");
                String detail = r.optString("username") + "@"
                        + h.optString("host") + ":" + r.optInt("port", 22)
                        + " · " + h.optString("connType", "ssh").toUpperCase(Locale.US)
                        + " · " + (last > 0
                        ? s(R.string.term_last_connected) + " "
                        + fmt.format(new Date(last))
                        : s(R.string.term_never_connected));
                if (!h.optString("tags").isEmpty())
                    detail += " · " + h.optString("tags");
                detail += " · " + h.optInt("uses", 0) + " "
                        + s(R.string.v14_uses);
                if (!h.optString("notes").isEmpty())
                    detail += "\n" + h.optString("notes");
                if (multiSelect) {
                    CheckBox box = new CheckBox(this);
                    box.setChecked(selectedIds.contains(
                            h.optString("id")));
                    box.setOnCheckedChangeListener(
                            new CheckBox.OnCheckedChangeListener() {
                                @Override public void onCheckedChanged(
                                        android.widget.CompoundButton b,
                                        boolean checked) {
                                    if (checked)
                                        selectedIds.add(h.optString("id"));
                                    else
                                        selectedIds.remove(
                                                h.optString("id"));
                                    render();
                                }
                            });
                    row.addView(box);
                }
                cardTexts(row, label, detail);
                cardButton(row, s(R.string.term_connect), true,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                connectHost(h);
                            }
                        });
                cardButton(row, "⋮", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { hostMenu(h); }
                });
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        JSONObject rr = resolveHost(HubActivity.this, h);
                        setDetail(h.optString("label").isEmpty()
                                ? h.optString("host")
                                : h.optString("label"),
                                rr.optString("username") + "@"
                                + h.optString("host") + ":"
                                + rr.optInt("port", 22) + "\n"
                                + h.optString("connType", "ssh")
                                .toUpperCase(Locale.US)
                                + (h.optString("os").isEmpty() ? ""
                                : "\nOS: " + h.optString("os"))
                                + (h.optString("tags").isEmpty() ? ""
                                : "\nTags: " + h.optString("tags"))
                                + (h.optString("notes").isEmpty() ? ""
                                : "\n" + h.optString("notes")));
                    }
                });
            }
        }

        /** OS detection only after explicit consent (A11/H21). */
        private void detectOs(final JSONObject h) {
            if (!prefs.getBoolean("detect_os_consent", true)) {
                toast("OS detection is off in Settings");
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle(s(R.string.v15_detect_os))
                    .setMessage("Run one read-only command on "
                            + h.optString("host")
                            + " (cat /etc/os-release; uname -s) over "
                            + "SSH with your key, and store only the OS "
                            + "family for the badge? Nothing else is "
                            + "read or sent.")
                    .setPositiveButton(s(R.string.term_connect),
                            new DialogInterface.OnClickListener() {
                                @Override public void onClick(
                                        DialogInterface d, int w) {
                                    detectOsRun(h);
                                }
                            })
                    .setNegativeButton(s(R.string.term_cancel), null)
                    .show();
        }

        private void detectOsRun(final JSONObject h) {
            toast("…");
            new Thread(new Runnable() {
                @Override public void run() {
                    JSONObject r = resolveHost(HubActivity.this, h);
                    String key = keyPathFor(HubActivity.this, r);
                    java.util.List<String> argv = new ArrayList<>();
                    argv.add(new File(TerminalV15.prefixDir(
                            HubActivity.this), "bin/ssh")
                            .getAbsolutePath());
                    argv.add("-o");
                    argv.add("BatchMode=yes");
                    argv.add("-o");
                    argv.add("StrictHostKeyChecking=accept-new");
                    argv.add("-o");
                    argv.add("ConnectTimeout=12");
                    argv.add("-p");
                    argv.add(String.valueOf(r.optInt("port", 22)));
                    if (!key.isEmpty()) {
                        argv.add("-i");
                        argv.add(key);
                        argv.add("-o");
                        argv.add("IdentitiesOnly=yes");
                    }
                    String jumpProxy = jumpProxyCommand(
                            HubActivity.this, r);
                    if (!jumpProxy.isEmpty()) {
                        argv.add("-o");
                        argv.add("ProxyCommand=" + jumpProxy);
                    } else {
                        String jump = jumpSpec(HubActivity.this, r);
                        if (!jump.isEmpty()) {
                            argv.add("-J");
                            argv.add(jump);
                        }
                    }
                    argv.add(r.optString("username") + "@"
                            + h.optString("host"));
                    argv.add("cat /etc/os-release 2>/dev/null; "
                            + "uname -s; sw_vers 2>/dev/null; "
                            + "ver 2>/dev/null");
                    final String out = TerminalV15.runBootstrap(
                            HubActivity.this,
                            argv.toArray(new String[0]), null, 20);
                    final String family = TerminalV15.parseOsFamily(out);
                    handler.post(new Runnable() {
                        @Override public void run() {
                            if (family.isEmpty()) {
                                toast("OS not detected (key auth "
                                        + "needed?): " + out);
                                log(HubActivity.this, "hosts",
                                        "OS detection failed for "
                                                + h.optString("host"));
                                return;
                            }
                            JSONArray hosts = loadHostsMigrated(
                                    HubActivity.this);
                            JSONObject target = findById(hosts,
                                    h.optString("id"));
                            if (target != null) {
                                try { target.put("os", family); }
                                catch (JSONException ignored) { }
                                saveArray(HubActivity.this, "hosts",
                                        hosts);
                            }
                            log(HubActivity.this, "hosts",
                                    "OS detected: " + family + " for "
                                            + h.optString("host"));
                            toast(family);
                            render();
                        }
                    });
                }
            }).start();
        }

        private void connectHost(JSONObject h) {
            JSONObject r = resolveHost(this, h);
            String label = h.optString("label").isEmpty()
                    ? h.optString("host") : h.optString("label");
            touchHost(this, h.optString("id"));
            if ("serial".equals(r.optString("connType"))) {
                log(this, "session", "Serial host opened: " + label);
                Intent i = new Intent(this,
                        TerminalService.SerialActivity.class);
                i.putExtra("host_id", h.optString("id"));
                startActivity(i);
                return;
            }
            log(this, "ssh", "Connect " + r.optString("username") + "@"
                    + h.optString("host") + ":" + r.optInt("port", 22)
                    + " (" + label + ")");
            finishWithHostCommand(label, buildConnectCommand(this, h), r);
        }

        private void hostMenu(final JSONObject h) {
            final String label = h.optString("label").isEmpty()
                    ? h.optString("host") : h.optString("label");
            String[] items = {
                    s(R.string.term_connect),
                    s(R.string.term_sftp) + " (JSch)",
                    s(R.string.term_sftp_terminal),
                    s(R.string.term_edit),
                    s(R.string.term_duplicate),
                    (h.optBoolean("favorite") ? "★ " : "☆ ")
                            + s(R.string.term_favorite),
                    s(R.string.v15_detect_os),
                    s(R.string.term_delete)};
            new AlertDialog.Builder(this)
                    .setTitle(label)
                    .setItems(items, new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) {
                            switch (which) {
                                case 0: connectHost(h); break;
                                case 1: openSftp(h); break;
                                case 2:
                                    touchHost(HubActivity.this, h.optString("id"));
                                    finishWithCommand(label + " SFTP",
                                            buildSftpCommand(HubActivity.this, h),
                                            true, "");
                                    break;
                                case 3: hostEditor(h); break;
                                case 4: duplicateHost(h); break;
                                case 5: toggleFavorite(h); break;
                                case 6: detectOs(h); break;
                                case 7:
                                    confirm(label, new Runnable() {
                                        @Override public void run() {
                                            JSONArray hosts = loadHostsMigrated(
                                                    HubActivity.this);
                                            int idx = indexById(hosts,
                                                    h.optString("id"));
                                            if (idx >= 0) hosts.remove(idx);
                                            saveArray(HubActivity.this,
                                                    "hosts", hosts);
                                            log(HubActivity.this, "hosts",
                                                    "Host deleted: "
                                                            + h.optString("host"));
                                            render();
                                        }
                                    });
                                    break;
                                default: break;
                            }
                        }
                    })
                    .show();
        }

        private void duplicateHost(JSONObject h) {
            try {
                JSONObject copy = new JSONObject(h.toString());
                copy.put("id", newId());
                copy.put("label", (h.optString("label").isEmpty()
                        ? h.optString("host") : h.optString("label")) + " copy");
                copy.remove("lastConnected");
                copy.put("uses", 0);
                JSONArray hosts = loadHostsMigrated(this);
                hosts.put(copy);
                saveArray(this, "hosts", hosts);
                log(this, "hosts", "Host duplicated: " + copy.optString("label"));
                render();
            } catch (JSONException ignored) { }
        }

        private void toggleFavorite(JSONObject h) {
            JSONArray hosts = loadHostsMigrated(this);
            JSONObject target = findById(hosts, h.optString("id"));
            if (target == null) return;
            try {
                target.put("favorite", !target.optBoolean("favorite"));
            } catch (JSONException ignored) { }
            saveArray(this, "hosts", hosts);
            TerminalV14.refreshHostShortcuts(this);
            render();
        }

        private void openSftp(JSONObject h) {
            Intent i = new Intent(this, SftpActivity.class);
            i.putExtra("host_id", h.optString("id"));
            startActivity(i);
        }

        private List<String> labelsOf(JSONArray a, String noneLabel) {
            List<String> out = new ArrayList<>();
            out.add(noneLabel);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                out.add(o != null ? o.optString("label") : "?");
            }
            return out;
        }

        private int selectedIndex(JSONArray a, String id) {
            int idx = indexById(a, id);
            return idx >= 0 ? idx + 1 : 0;
        }

        private String idAt(JSONArray a, int spinnerPos) {
            if (spinnerPos <= 0 || spinnerPos > a.length()) return "";
            JSONObject o = a.optJSONObject(spinnerPos - 1);
            return o != null ? o.optString("id") : "";
        }

        private void hostEditor(final JSONObject existing) {
            final JSONArray groups = loadArray(this, "groups");
            final JSONArray identities = loadArray(this, "identities");
            final JSONArray allHosts = loadHostsMigrated(this);
            LinearLayout form = form();
            final EditText label = field(form, s(R.string.term_label),
                    existing != null ? existing.optString("label") : "");
            final EditText host = field(form, s(R.string.term_host_address),
                    existing != null ? existing.optString("host") : "");
            final EditText port = field(form, s(R.string.term_port),
                    existing != null && existing.optInt("port", 0) > 0
                            ? String.valueOf(existing.optInt("port")) : "");
            port.setInputType(InputType.TYPE_CLASS_NUMBER);
            TextView inherit = text(s(R.string.term_inherits), 11f,
                    scheme.subText(), false);
            form.addView(inherit);
            final EditText username = field(form, s(R.string.term_username),
                    existing != null ? existing.optString("username") : "");

            sectionTitle(form, s(R.string.term_connection_type));
            List<String> connTypes = new ArrayList<>();
            connTypes.add(s(R.string.term_conn_ssh));
            connTypes.add(s(R.string.term_conn_telnet));
            connTypes.add(s(R.string.term_conn_local));
            connTypes.add(s(R.string.term_conn_mosh));
            connTypes.add(s(R.string.v14_serial));
            String[] connValues = {"ssh", "telnet", "local", "mosh",
                    "serial"};
            int connSel = 0;
            if (existing != null) {
                for (int i = 0; i < connValues.length; i++)
                    if (connValues[i].equals(existing.optString("connType", "ssh")))
                        connSel = i;
            }
            final Spinner connSpinner = spinner(form, connTypes, connSel);

            sectionTitle(form, s(R.string.term_group));
            final Spinner groupSpinner = spinner(form,
                    labelsOf(groups, s(R.string.term_no_group)),
                    existing != null
                            ? selectedIndex(groups, existing.optString("groupId")) : 0);

            sectionTitle(form, s(R.string.term_auth_type));
            List<String> authTypes = new ArrayList<>();
            authTypes.add(s(R.string.term_auth_password));
            authTypes.add(s(R.string.term_auth_key));
            authTypes.add(s(R.string.term_auth_identity));
            String[] authValues = {"password", "key", "identity"};
            int authSel = 0;
            if (existing != null) {
                for (int i = 0; i < authValues.length; i++)
                    if (authValues[i].equals(existing.optString("auth", "password")))
                        authSel = i;
            }
            final Spinner authSpinner = spinner(form, authTypes, authSel);
            final EditText keyPath = field(form, s(R.string.term_key_path),
                    existing != null ? existing.optString("key") : "");
            sectionTitle(form, s(R.string.term_identity));
            final Spinner identitySpinner = spinner(form,
                    labelsOf(identities, s(R.string.term_no_group)),
                    existing != null ? selectedIndex(identities,
                            existing.optString("identityId")) : 0);

            sectionTitle(form, s(R.string.term_jump_host));
            final Spinner jumpSpinner = spinner(form,
                    labelsOf(allHosts, s(R.string.term_no_group)),
                    existing != null
                            ? selectedIndex(allHosts, existing.optString("jumpId")) : 0);
            final EditText proxy = field(form, s(R.string.term_proxy),
                    existing != null ? existing.optString("proxy") : "");
            final EditText proxyAuth = field(form,
                    s(R.string.v14_proxy_auth),
                    existing != null ? existing.optString("proxyAuth") : "");
            sectionTitle(form, s(R.string.term_jump_host) + " 2 / 3");
            TextView jumpNote = text("Order: jump 1, then 2, then 3. Each hop uses its own key and certificate.", 11f, scheme.subText(), false);
            form.addView(jumpNote);
            final Spinner jump2Spinner = spinner(form,
                    labelsOf(allHosts, s(R.string.term_no_group)), 0);
            final Spinner jump3Spinner = spinner(form,
                    labelsOf(allHosts, s(R.string.term_no_group)), 0);
            if (existing != null) {
                String[] chain = existing.optString("jumpChain")
                        .split(",");
                if (chain.length > 0)
                    jump2Spinner.setSelection(
                            selectedIndex(allHosts, chain[0].trim()));
                if (chain.length > 1)
                    jump3Spinner.setSelection(
                            selectedIndex(allHosts, chain[1].trim()));
            }
            final EditText startup = field(form,
                    s(R.string.term_startup_command),
                    existing != null ? existing.optString("startup") : "");
            sectionTitle(form, s(R.string.v14_startup_snippet));
            final JSONArray snippetList = loadArray(this, "snippets");
            final Spinner startupSnippetSpinner = spinner(form,
                    labelsOf(snippetList, s(R.string.v14_no_snippet)),
                    existing != null ? selectedIndex(snippetList,
                            existing.optString("startupSnippetId")) : 0);
            final EditText env = multiField(form, s(R.string.term_env_vars),
                    existing != null ? existing.optString("env") : "", 2);

            sectionTitle(form, s(R.string.term_theme_override));
            final List<TerminalThemes.Scheme> hostSchemes =
                    TerminalV14.allSchemes(this);
            List<String> themeNames = new ArrayList<>();
            themeNames.add(s(R.string.term_use_global_theme));
            int themeSel = 0;
            for (int i = 0; i < hostSchemes.size(); i++) {
                themeNames.add(hostSchemes.get(i).name);
                if (existing != null && hostSchemes.get(i).name.equals(
                        existing.optString("theme")))
                    themeSel = i + 1;
            }
            final Spinner themeSpinner = spinner(form, themeNames, themeSel);

            final EditText icon = field(form, s(R.string.v14_os_icon),
                    existing != null ? existing.optString("icon") : "");
            final EditText osField = field(form,
                    "OS family (badge, e.g. Ubuntu)",
                    existing != null ? existing.optString("os") : "");
            final EditText charset = field(form, s(R.string.v14_charset),
                    existing != null ? existing.optString("charset") : "");
            final EditText hostFontSize = field(form,
                    s(R.string.v14_host_font_size),
                    existing != null && existing.optInt("fontSizePx", 0) > 0
                            ? String.valueOf(existing.optInt("fontSizePx"))
                            : "");
            hostFontSize.setInputType(InputType.TYPE_CLASS_NUMBER);
            sectionTitle(form, s(R.string.v14_host_font));
            final String[][] hostFonts = {
                    {s(R.string.term_use_global_theme), ""},
                    {"JetBrains Mono", "fonts/JetBrainsMono-Variable.ttf"},
                    {"Noto Sans Mono", "fonts/NotoSansMono-Variable.ttf"},
                    {"Cascadia Code", "fonts/CascadiaCode.ttf"},
                    {"Fira Code", "fonts/FiraCode.ttf"},
                    {"IBM Plex Mono", "fonts/IBMPlexMono.ttf"},
                    {"Source Code Pro", "fonts/SourceCodePro.ttf"},
                    {"Roboto Mono", "fonts/RobotoMono.ttf"},
                    {"Inconsolata", "fonts/Inconsolata.ttf"},
                    {"Vazirmatn", "fonts/Vazirmatn-Variable.ttf"},
                    {"System monospace", "mono"},
                    {"System serif", "serif"},
                    {"System sans", "sans"}};
            List<String> hostFontNames = new ArrayList<>();
            int hostFontSel = 0;
            for (int i = 0; i < hostFonts.length; i++) {
                hostFontNames.add(hostFonts[i][0]);
                if (existing != null && hostFonts[i][1].equals(
                        existing.optString("fontAsset")))
                    hostFontSel = i;
            }
            final Spinner hostFontSpinner = spinner(form, hostFontNames,
                    hostFontSel);
            sectionTitle(form, s(R.string.v14_cursor_blink_host));
            List<String> blinkNames = new ArrayList<>();
            blinkNames.add(s(R.string.term_use_global_theme));
            blinkNames.add("On");
            blinkNames.add("Off");
            int blinkSel = 0;
            if (existing != null) {
                if ("on".equals(existing.optString("cursorBlink")))
                    blinkSel = 1;
                else if ("off".equals(existing.optString("cursorBlink")))
                    blinkSel = 2;
            }
            final Spinner blinkSpinner = spinner(form, blinkNames, blinkSel);
            sectionTitle(form, s(R.string.v14_backspace));
            List<String> backspaceNames = new ArrayList<>();
            backspaceNames.add(s(R.string.term_use_global_theme));
            backspaceNames.add("DEL (^?)");
            backspaceNames.add("Ctrl-H (^H)");
            int backspaceSel = 0;
            if (existing != null) {
                if ("del".equals(existing.optString("backspace")))
                    backspaceSel = 1;
                else if ("ctrl-h".equals(existing.optString("backspace")))
                    backspaceSel = 2;
            }
            final Spinner backspaceSpinner = spinner(form, backspaceNames,
                    backspaceSel);
            final CheckBox agentForward = check(form,
                    s(R.string.v14_agent_forward_host),
                    existing != null && "on".equals(
                            existing.optString("agentForward")), null);
            final CheckBox compressionHost = check(form,
                    s(R.string.v14_compression_host),
                    existing != null && "on".equals(
                            existing.optString("compressionHost")), null);
            final EditText serialBaud = field(form,
                    s(R.string.v14_serial_baud),
                    existing != null
                            ? String.valueOf(existing.optInt(
                            "serialBaud", 115200)) : "115200");
            serialBaud.setInputType(InputType.TYPE_CLASS_NUMBER);
            final EditText tags = field(form, s(R.string.term_tags),
                    existing != null ? existing.optString("tags") : "");
            final EditText notes = multiField(form, s(R.string.term_notes),
                    existing != null ? existing.optString("notes") : "", 2);
            final CheckBox favorite = check(form, s(R.string.term_favorite),
                    existing != null && existing.optBoolean("favorite"), null);

            final String[] connVals = connValues;
            final String[] authVals = authValues;
            formDialog(existing == null ? s(R.string.term_add_host)
                            : s(R.string.term_edit), form, s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            String hostValue = host.getText().toString().trim();
                            String conn = connVals[connSpinner
                                    .getSelectedItemPosition()];
                            if (hostValue.isEmpty()
                                    && !"local".equals(conn)
                                    && !"serial".equals(conn)) {
                                toast(s(R.string.term_required_fields));
                                return;
                            }
                            int portValue = 0;
                            try {
                                portValue = Integer.parseInt(
                                        port.getText().toString().trim());
                            } catch (NumberFormatException ignored) { }
                            if (portValue < 0 || portValue > 65535) {
                                toast(s(R.string.term_required_fields));
                                return;
                            }
                            try {
                                JSONObject e = existing != null
                                        ? new JSONObject(existing.toString())
                                        : new JSONObject();
                                if (e.optString("id").isEmpty())
                                    e.put("id", newId());
                                e.put("label", label.getText().toString().trim());
                                e.put("host", hostValue);
                                e.put("port", portValue);
                                e.put("username",
                                        username.getText().toString().trim());
                                e.put("connType", conn);
                                e.put("groupId", idAt(groups,
                                        groupSpinner.getSelectedItemPosition()));
                                e.put("auth", authVals[authSpinner
                                        .getSelectedItemPosition()]);
                                e.put("key", keyPath.getText().toString().trim());
                                e.put("identityId", idAt(identities,
                                        identitySpinner.getSelectedItemPosition()));
                                String jumpId = idAt(allHosts,
                                        jumpSpinner.getSelectedItemPosition());
                                if (jumpId.equals(e.optString("id"))) jumpId = "";
                                e.put("jumpId", jumpId);
                                e.put("proxy", proxy.getText().toString().trim());
                                e.put("proxyAuth", proxyAuth.getText()
                                        .toString().trim());
                                StringBuilder chain = new StringBuilder();
                                String j2 = idAt(allHosts, jump2Spinner
                                        .getSelectedItemPosition());
                                String j3 = idAt(allHosts, jump3Spinner
                                        .getSelectedItemPosition());
                                if (!j2.isEmpty()
                                        && !j2.equals(e.optString("id")))
                                    chain.append(j2);
                                if (!j3.isEmpty()
                                        && !j3.equals(e.optString("id"))) {
                                    if (chain.length() > 0)
                                        chain.append(',');
                                    chain.append(j3);
                                }
                                e.put("jumpChain", chain.toString());
                                e.put("startup",
                                        startup.getText().toString().trim());
                                e.put("startupSnippetId",
                                        idAt(snippetList,
                                                startupSnippetSpinner
                                                        .getSelectedItemPosition()));
                                e.put("env", env.getText().toString().trim());
                                int tp = themeSpinner.getSelectedItemPosition();
                                e.put("theme", tp <= 0 ? ""
                                        : hostSchemes.get(tp - 1).name);
                                e.put("icon", icon.getText().toString()
                                        .trim());
                                e.put("os", osField.getText().toString().trim());
                                e.put("charset", charset.getText()
                                        .toString().trim());
                                int fontPx = 0;
                                try {
                                    fontPx = Integer.parseInt(hostFontSize
                                            .getText().toString().trim());
                                } catch (NumberFormatException ignored) { }
                                e.put("fontSizePx", fontPx);
                                e.put("fontAsset", hostFonts[hostFontSpinner
                                        .getSelectedItemPosition()][1]);
                                int blinkPos = blinkSpinner
                                        .getSelectedItemPosition();
                                e.put("cursorBlink", blinkPos == 1 ? "on"
                                        : blinkPos == 2 ? "off" : "");
                                int bsPos = backspaceSpinner
                                        .getSelectedItemPosition();
                                e.put("backspace", bsPos == 1 ? "del"
                                        : bsPos == 2 ? "ctrl-h" : "");
                                e.put("agentForward",
                                        agentForward.isChecked()
                                                ? "on" : "");
                                e.put("compressionHost",
                                        compressionHost.isChecked()
                                                ? "on" : "");
                                int baud = 115200;
                                try {
                                    baud = Integer.parseInt(serialBaud
                                            .getText().toString().trim());
                                } catch (NumberFormatException ignored) { }
                                e.put("serialBaud", baud);
                                e.put("tags", tags.getText().toString().trim());
                                e.put("notes", notes.getText().toString().trim());
                                e.put("favorite", favorite.isChecked());
                                JSONArray hosts = loadHostsMigrated(
                                        HubActivity.this);
                                int idx = indexById(hosts, e.optString("id"));
                                if (idx >= 0) hosts.put(idx, e);
                                else hosts.put(e);
                                saveArray(HubActivity.this, "hosts", hosts);
                                TerminalV14.refreshHostShortcuts(
                                        HubActivity.this);
                                log(HubActivity.this, "hosts", "Host saved: "
                                        + e.optString("username") + "@" + hostValue);
                                render();
                            } catch (JSONException ex) {
                                toast(String.valueOf(ex.getMessage()));
                            }
                        }
                    });
        }

        private void groupEditor(final JSONObject existing) {
            final JSONArray identities = loadArray(this, "identities");
            final JSONArray allGroups = loadArray(this, "groups");
            LinearLayout form = form();
            final EditText label = field(form, s(R.string.term_group_name),
                    existing != null ? existing.optString("label") : "");
            final EditText username = field(form, s(R.string.term_username),
                    existing != null ? existing.optString("username") : "");
            final EditText port = field(form, s(R.string.term_port),
                    existing != null && existing.optInt("port", 0) > 0
                            ? String.valueOf(existing.optInt("port")) : "");
            port.setInputType(InputType.TYPE_CLASS_NUMBER);
            sectionTitle(form, s(R.string.term_identity));
            final Spinner identitySpinner = spinner(form,
                    labelsOf(identities, s(R.string.term_no_group)),
                    existing != null ? selectedIndex(identities,
                            existing.optString("identityId")) : 0);
            final EditText keyPath = field(form, s(R.string.term_key_path),
                    existing != null ? existing.optString("key") : "");
            sectionTitle(form, s(R.string.term_theme_override));
            List<String> themeNames = new ArrayList<>();
            themeNames.add(s(R.string.term_use_global_theme));
            for (TerminalThemes.Scheme sc : TerminalThemes.ALL)
                themeNames.add(sc.name);
            int themeSel = 0;
            if (existing != null && !existing.optString("theme").isEmpty())
                themeSel = TerminalThemes.indexOf(existing.optString("theme")) + 1;
            final Spinner themeSpinner = spinner(form, themeNames, themeSel);
            sectionTitle(form, s(R.string.v14_parent_group));
            final Spinner parentSpinner = spinner(form,
                    labelsOf(allGroups, s(R.string.v14_no_parent)),
                    existing != null ? selectedIndex(allGroups,
                            existing.optString("parentId")) : 0);
            TextView inheritNote = text(s(R.string.v14_env_group_note),
                    11f, scheme.subText(), false);
            form.addView(inheritNote);
            final EditText groupProxy = field(form, s(R.string.term_proxy),
                    existing != null ? existing.optString("proxy") : "");
            final EditText groupProxyAuth = field(form,
                    s(R.string.v14_proxy_auth),
                    existing != null ? existing.optString("proxyAuth") : "");
            final EditText groupStartup = field(form,
                    s(R.string.term_startup_command),
                    existing != null ? existing.optString("startup") : "");
            final EditText groupEnv = multiField(form,
                    s(R.string.term_env_vars),
                    existing != null ? existing.optString("env") : "", 2);
            final EditText groupCharset = field(form,
                    s(R.string.v14_charset),
                    existing != null ? existing.optString("charset") : "");
            sectionTitle(form, s(R.string.v14_startup_snippet));
            final JSONArray groupSnippets = loadArray(this, "snippets");
            final Spinner groupSnippetSpinner = spinner(form,
                    labelsOf(groupSnippets, s(R.string.v14_no_snippet)),
                    existing != null ? selectedIndex(groupSnippets,
                            existing.optString("startupSnippetId")) : 0);
            final EditText notes = multiField(form, s(R.string.term_notes),
                    existing != null ? existing.optString("notes") : "", 2);
            formDialog(existing == null ? s(R.string.term_add_group)
                            : s(R.string.term_edit), form, s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            if (label.getText().toString().trim().isEmpty()) {
                                toast(s(R.string.term_required_fields));
                                return;
                            }
                            try {
                                JSONObject e = existing != null
                                        ? new JSONObject(existing.toString())
                                        : new JSONObject();
                                if (e.optString("id").isEmpty())
                                    e.put("id", newId());
                                e.put("label", label.getText().toString().trim());
                                e.put("username",
                                        username.getText().toString().trim());
                                int pv = 0;
                                try {
                                    pv = Integer.parseInt(
                                            port.getText().toString().trim());
                                } catch (NumberFormatException ignored) { }
                                e.put("port", pv);
                                e.put("identityId", idAt(identities,
                                        identitySpinner.getSelectedItemPosition()));
                                e.put("key", keyPath.getText().toString().trim());
                                int tp = themeSpinner.getSelectedItemPosition();
                                e.put("theme", tp <= 0 ? ""
                                        : TerminalThemes.ALL[tp - 1].name);
                                String parentId = idAt(allGroups,
                                        parentSpinner
                                                .getSelectedItemPosition());
                                if (parentId.equals(e.optString("id")))
                                    parentId = "";
                                e.put("parentId", parentId);
                                e.put("proxy", groupProxy.getText()
                                        .toString().trim());
                                e.put("proxyAuth", groupProxyAuth.getText()
                                        .toString().trim());
                                e.put("startup", groupStartup.getText()
                                        .toString().trim());
                                e.put("env", groupEnv.getText().toString()
                                        .trim());
                                e.put("charset", groupCharset.getText()
                                        .toString().trim());
                                e.put("startupSnippetId",
                                        idAt(groupSnippets,
                                                groupSnippetSpinner
                                                        .getSelectedItemPosition()));
                                e.put("notes", notes.getText().toString().trim());
                                JSONArray groups = loadArray(
                                        HubActivity.this, "groups");
                                int idx = indexById(groups, e.optString("id"));
                                if (idx >= 0) groups.put(idx, e);
                                else groups.put(e);
                                saveArray(HubActivity.this, "groups", groups);
                                log(HubActivity.this, "hosts",
                                        "Group saved: " + e.optString("label"));
                                render();
                            } catch (JSONException ex) {
                                toast(String.valueOf(ex.getMessage()));
                            }
                        }
                    });
        }

        // ---------------- Terminals (sessions) ----------------

        private void renderTerminals() {
            searchField();
            actionButton("+ " + s(R.string.term_new_session), true,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            finishWithCommand(s(R.string.term_local_session),
                                    "", true, "");
                        }
                    });
            sectionTitle(content, s(R.string.term_sessions));
            if (!TerminalV14.SESSIONS.isEmpty()) {
                emptyNote(s(R.string.v14_tap_switch));
                List<String> labels = TerminalV14.sessionLabels();
                for (int i = 0; i < labels.size(); i++) {
                    if (!matches(labels.get(i))) continue;
                    final int index = i;
                    LinearLayout row = card(content);
                    cardTexts(row, labels.get(i),
                            s(R.string.term_running));
                    cardButton(row, s(R.string.term_connect), true,
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    if (TerminalV14.host != null)
                                        TerminalV14.host
                                                .onExternalSwitch(index);
                                    else
                                        TerminalV14.pendingSwitch = index;
                                    finish();
                                }
                            });
                    cardButton(row, s(R.string.term_close), false,
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    closeLiveSession(index);
                                    render();
                                }
                            });
                    row.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (TerminalV14.host != null)
                                TerminalV14.host.onExternalSwitch(index);
                            else
                                TerminalV14.pendingSwitch = index;
                            finish();
                        }
                    });
                    row.setOnLongClickListener(
                            new View.OnLongClickListener() {
                                @Override public boolean onLongClick(
                                        View v) {
                                    closeLiveSession(index);
                                    render();
                                    return true;
                                }
                            });
                }
            } else {
                String snapshot = prefs.getString("session_snapshot", "");
                if (snapshot.isEmpty()) {
                    emptyNote(s(R.string.term_local_session));
                } else {
                    for (String line : snapshot.split("\n")) {
                        if (line.trim().isEmpty()) continue;
                        LinearLayout row = card(content);
                        cardTexts(row, line, s(R.string.term_running));
                    }
                }
            }
            sectionTitle(content, s(R.string.term_hosts));
            JSONArray hosts = loadHostsMigrated(this);
            List<JSONObject> recent = new ArrayList<>();
            for (int i = 0; i < hosts.length(); i++) {
                JSONObject h = hosts.optJSONObject(i);
                if (h != null && h.optLong("lastConnected") > 0) recent.add(h);
            }
            Collections.sort(recent, new Comparator<JSONObject>() {
                @Override public int compare(JSONObject a, JSONObject b) {
                    return Long.compare(b.optLong("lastConnected"),
                            a.optLong("lastConnected"));
                }
            });
            if (recent.isEmpty()) emptyNote(s(R.string.term_never_connected));
            for (final JSONObject h : recent) {
                String label = h.optString("label").isEmpty()
                        ? h.optString("host") : h.optString("label");
                if (!matches(label + " " + h.optString("host"))) continue;
                LinearLayout row = card(content);
                cardTexts(row, label, h.optString("username") + "@"
                        + h.optString("host"));
                cardButton(row, s(R.string.term_connect), true,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                connectHost(h);
                            }
                        });
            }
        }

        private void closeLiveSession(int index) {
            if (TerminalV14.host != null) {
                TerminalV14.host.onExternalClose(index);
            } else if (index >= 0
                    && index < TerminalV14.SESSIONS.size()) {
                com.termux.terminal.TerminalSession s =
                        TerminalV14.SESSIONS.remove(index);
                TerminalV14.LABELS.remove(s);
                TerminalV14.THEMES.remove(s);
                TerminalV14.HOST_IDS.remove(s);
                s.finishIfRunning();
                TerminalV14.syncService(this);
            }
        }

        // ---------------- SFTP host picker ----------------

        private void renderSftpPicker() {
            emptyNote(s(R.string.term_sftp_pick_host));
            searchField();
            JSONArray hosts = loadHostsMigrated(this);
            boolean any = false;
            for (int i = 0; i < hosts.length(); i++) {
                final JSONObject h = hosts.optJSONObject(i);
                if (h == null) continue;
                if (!"ssh".equals(h.optString("connType", "ssh"))) continue;
                String label = h.optString("label").isEmpty()
                        ? h.optString("host") : h.optString("label");
                if (!matches(label + " " + h.optString("host"))) continue;
                any = true;
                LinearLayout row = card(content);
                cardTexts(row, label, h.optString("username") + "@"
                        + h.optString("host") + ":" + h.optInt("port", 22));
                cardButton(row, s(R.string.term_sftp), true,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                openSftp(h);
                            }
                        });
                cardButton(row, s(R.string.term_sftp_terminal), false,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                String l = h.optString("label").isEmpty()
                                        ? h.optString("host")
                                        : h.optString("label");
                                finishWithCommand(l + " SFTP",
                                        buildSftpCommand(HubActivity.this, h),
                                        true, "");
                            }
                        });
            }
            if (!any) emptyNote(s(R.string.term_no_hosts));
        }

        // ---------------- Port forwarding ----------------

        private void renderForwarding() {
            actionButton("+ " + s(R.string.v15_pf_wizard), true,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            ruleWizard(new JSONObject(), 0);
                        }
                    });
            actionButton("+ " + s(R.string.term_add_rule), false,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { ruleEditor(null); }
                    });
            searchField();
            // Unified running view: real pid state from /proc.
            JSONArray allRules = loadArray(this, "pf_rules");
            List<JSONObject> runningRules = new ArrayList<>();
            for (int i = 0; i < allRules.length(); i++) {
                JSONObject rule = allRules.optJSONObject(i);
                if (rule != null && TerminalV14.pfRunning(this,
                        rule.optString("id"))) runningRules.add(rule);
            }
            if (!runningRules.isEmpty()) {
                sectionTitle(content, s(R.string.v15_running_forwards)
                        + " (" + runningRules.size() + ")");
                for (final JSONObject rule : runningRules) {
                    LinearLayout row = card(content);
                    cardTexts(row, rule.optString("label"),
                            rule.optString("type", "local")
                                    .toUpperCase(Locale.US) + " · "
                                    + rule.optString("bindAddr",
                                    "127.0.0.1") + ":"
                                    + rule.optInt("bindPort")
                                    + " · pid " + TerminalV14.pfPid(
                                    this, rule.optString("id")));
                    cardButton(row, s(R.string.term_stop), false,
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    stopRule(rule);
                                }
                            });
                }
                actionButton(s(R.string.v15_stop_all), false,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                for (JSONObject rule : runningRules)
                                    stopRule(rule);
                            }
                        });
            }
            JSONArray rules = sortedArray(loadArray(this, "pf_rules"));
            List<String> ruleIds = new ArrayList<>();
            for (int i = 0; i < rules.length(); i++) {
                JSONObject rule = rules.optJSONObject(i);
                if (rule != null) ruleIds.add(rule.optString("id"));
            }
            listBar("pf", ruleIds, new Runnable() {
                @Override public void run() {
                    JSONArray kept = new JSONArray();
                    JSONArray current = loadArray(HubActivity.this,
                            "pf_rules");
                    for (int i = 0; i < current.length(); i++) {
                        JSONObject rule = current.optJSONObject(i);
                        if (rule != null && !genericSelected.contains(
                                rule.optString("id"))) kept.put(rule);
                    }
                    saveArray(HubActivity.this, "pf_rules", kept);
                }
            });
            JSONArray hosts = loadHostsMigrated(this);
            boolean any = false;
            for (int i = 0; i < rules.length(); i++) {
                final JSONObject rule = rules.optJSONObject(i);
                if (rule == null) continue;
                if (!matches(rule.optString("label") + " "
                        + rule.optString("destHost"))) continue;
                any = true;
                JSONObject host = findById(hosts, rule.optString("hostId"));
                String hostLabel = host != null
                        ? (host.optString("label").isEmpty()
                        ? host.optString("host") : host.optString("label"))
                        : "?";
                String type = rule.optString("type", "local");
                String spec;
                if ("dynamic".equals(type)) {
                    spec = "SOCKS " + rule.optString("bindAddr", "127.0.0.1")
                            + ":" + rule.optInt("bindPort");
                } else {
                    spec = rule.optString("bindAddr", "127.0.0.1") + ":"
                            + rule.optInt("bindPort") + " -> "
                            + rule.optString("destHost") + ":"
                            + rule.optInt("destPort");
                }
                final boolean running = TerminalV14.pfRunning(this,
                        rule.optString("id"));
                LinearLayout row = card(content);
                if (genericMultiActive("pf"))
                    genericCheckBox(row, rule.optString("id"));
                cardTexts(row, rule.optString("label") + "  ("
                                + type.toUpperCase(Locale.US) + ")",
                        spec + " · " + hostLabel + " · "
                                + (running
                                ? s(R.string.term_running)
                                : s(R.string.term_stopped))
                                + (rule.optBoolean("autoForwarding")
                                ? " · auto" : ""));
                cardButton(row, running ? s(R.string.term_stop)
                                : s(R.string.term_start), true,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                if (running) stopRule(rule);
                                else startRule(rule);
                            }
                        });
                cardButton(row, "⋮", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { ruleMenu(rule); }
                });
            }
            if (!any) emptyNote(s(R.string.term_no_rules));
        }

        private void startRule(JSONObject rule) {
            JSONObject host = findById(loadHostsMigrated(this),
                    rule.optString("hostId"));
            if (host == null) {
                toast(s(R.string.term_no_hosts));
                return;
            }
            JSONArray rules = loadArray(this, "pf_rules");
            JSONObject target = findById(rules, rule.optString("id"));
            if (target != null) {
                try { target.put("running", true); }
                catch (JSONException ignored) { }
                saveArray(this, "pf_rules", rules);
            }
            log(this, "pf", "Forwarding started: " + rule.optString("label")
                    + " (" + rule.optString("type") + ")");
            finishWithCommand("PF: " + rule.optString("label"),
                    buildForwardCommand(this, rule, host), true, "");
        }

        private void stopRule(final JSONObject rule) {
            new Thread(new Runnable() {
                @Override public void run() {
                    final boolean stopped = TerminalV14.pfStop(
                            HubActivity.this, rule.optString("id"));
                    handler.post(new Runnable() {
                        @Override public void run() {
                            JSONArray rules = loadArray(HubActivity.this,
                                    "pf_rules");
                            JSONObject target = findById(rules,
                                    rule.optString("id"));
                            if (target != null) {
                                try {
                                    target.put("running", !stopped);
                                } catch (JSONException ignored) { }
                                saveArray(HubActivity.this, "pf_rules",
                                        rules);
                            }
                            log(HubActivity.this, "pf",
                                    "Forwarding stopped: "
                                            + rule.optString("label"));
                            toast(stopped
                                    ? s(R.string.v14_pf_stopped_real)
                                    : s(R.string.v14_pf_not_running));
                            render();
                        }
                    });
                }
            }).start();
        }

        private void ruleMenu(final JSONObject rule) {
            String[] items = {s(R.string.term_start), s(R.string.term_stop),
                    s(R.string.term_edit), s(R.string.term_duplicate),
                    s(R.string.term_delete)};
            new AlertDialog.Builder(this)
                    .setTitle(rule.optString("label"))
                    .setItems(items, new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) {
                            JSONArray rules = loadArray(HubActivity.this, "pf_rules");
                            JSONObject target = findById(rules,
                                    rule.optString("id"));
                            switch (which) {
                                case 0: startRule(rule); break;
                                case 1:
                                    stopRule(rule);
                                    break;
                                case 2: ruleEditor(rule); break;
                                case 3:
                                    try {
                                        JSONObject copy = new JSONObject(
                                                rule.toString());
                                        copy.put("id", newId());
                                        copy.put("label",
                                                rule.optString("label") + " copy");
                                        copy.put("running", false);
                                        rules.put(copy);
                                        saveArray(HubActivity.this,
                                                "pf_rules", rules);
                                        render();
                                    } catch (JSONException ignored) { }
                                    break;
                                case 4:
                                    confirm(rule.optString("label"),
                                            new Runnable() {
                                                @Override public void run() {
                                                    JSONArray rs = loadArray(
                                                            HubActivity.this,
                                                            "pf_rules");
                                                    int idx = indexById(rs,
                                                            rule.optString("id"));
                                                    if (idx >= 0) rs.remove(idx);
                                                    saveArray(HubActivity.this,
                                                            "pf_rules", rs);
                                                    render();
                                                }
                                            });
                                    break;
                                default: break;
                            }
                        }
                    })
                    .show();
        }

        /**
         * Four-step forwarding wizard (C10): type -> bind -> middle
         * host -> destination/label, with validation and a summary.
         * The single form stays for quick edits.
         */
        private void ruleWizard(final JSONObject draft, final int step) {
            final JSONArray hosts = loadHostsMigrated(this);
            LinearLayout form = form();
            final String[] typeValues = {"local", "remote", "dynamic"};
            if (step == 0) {
                sectionTitle(form, "1/4 · " + s(R.string.term_rule_type));
                List<String> types = new ArrayList<>();
                types.add(s(R.string.term_pf_local));
                types.add(s(R.string.term_pf_remote));
                types.add(s(R.string.term_pf_dynamic));
                int sel = 0;
                for (int i = 0; i < typeValues.length; i++)
                    if (typeValues[i].equals(draft.optString("type",
                            "local"))) sel = i;
                final Spinner typeSpinner = spinner(form, types, sel);
                TextView note = text("Local: reach a remote service "
                        + "locally · Remote: expose a local service · "
                        + "Dynamic: SOCKS proxy", 12f, scheme.subText(),
                        false);
                form.addView(note);
                formDialog(s(R.string.v15_pf_wizard), form, "Next",
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int w) {
                                try {
                                    draft.put("type", typeValues[
                                            typeSpinner
                                                    .getSelectedItemPosition()]);
                                } catch (JSONException ignored) { }
                                ruleWizard(draft, 1);
                            }
                        });
            } else if (step == 1) {
                sectionTitle(form, "2/4 · Bind");
                final EditText bindAddr = field(form,
                        s(R.string.term_bind_address),
                        draft.optString("bindAddr", "127.0.0.1"));
                final EditText bindPort = field(form,
                        s(R.string.term_bind_port),
                        draft.optInt("bindPort", 0) > 0
                                ? String.valueOf(draft.optInt("bindPort"))
                                : "");
                bindPort.setInputType(InputType.TYPE_CLASS_NUMBER);
                formDialog(s(R.string.v15_pf_wizard), form, "Next",
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int w) {
                                int port = 0;
                                try {
                                    port = Integer.parseInt(bindPort
                                            .getText().toString().trim());
                                } catch (NumberFormatException ignored) { }
                                if (port < 1 || port > 65535) {
                                    toast(s(R.string.term_required_fields));
                                    ruleWizard(draft, 1);
                                    return;
                                }
                                try {
                                    draft.put("bindAddr", bindAddr.getText()
                                            .toString().trim().isEmpty()
                                            ? "127.0.0.1" : bindAddr.getText()
                                            .toString().trim());
                                    draft.put("bindPort", port);
                                } catch (JSONException ignored) { }
                                ruleWizard(draft, 2);
                            }
                        });
            } else if (step == 2) {
                sectionTitle(form, "3/4 · " + s(R.string.term_hosts));
                final Spinner hostSpinner = spinner(form,
                        labelsOf(hosts, s(R.string.term_no_group)),
                        selectedIndex(hosts, draft.optString("hostId")));
                formDialog(s(R.string.v15_pf_wizard), form, "Next",
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int w) {
                                String hostId = idAt(hosts, hostSpinner
                                        .getSelectedItemPosition());
                                if (hostId.isEmpty()) {
                                    toast(s(R.string.term_no_hosts));
                                    ruleWizard(draft, 2);
                                    return;
                                }
                                try { draft.put("hostId", hostId); }
                                catch (JSONException ignored) { }
                                ruleWizard(draft, 3);
                            }
                        });
            } else {
                sectionTitle(form, "4/4 · Destination");
                final boolean dynamic = "dynamic".equals(
                        draft.optString("type", "local"));
                final EditText label = field(form,
                        s(R.string.term_label), draft.optString("label"));
                final EditText destHost = dynamic ? null : field(form,
                        s(R.string.term_dest_host),
                        draft.optString("destHost"));
                final EditText destPort = dynamic ? null : field(form,
                        s(R.string.term_dest_port),
                        draft.optInt("destPort", 0) > 0
                                ? String.valueOf(draft.optInt("destPort"))
                                : "");
                if (destPort != null)
                    destPort.setInputType(InputType.TYPE_CLASS_NUMBER);
                final CheckBox autoForward = check(form,
                        s(R.string.v14_auto_forward),
                        draft.optBoolean("autoForwarding"), null);
                JSONObject host = findById(hosts, draft.optString("hostId"));
                String summary = draft.optString("type", "local")
                        .toUpperCase(Locale.US) + " · "
                        + draft.optString("bindAddr", "127.0.0.1") + ":"
                        + draft.optInt("bindPort") + " via "
                        + (host == null ? "?"
                        : host.optString("label").isEmpty()
                        ? host.optString("host")
                        : host.optString("label"))
                        + (dynamic ? " · SOCKS" : "");
                TextView summaryView = text(summary, 13f,
                        scheme.subText(), false);
                summaryView.setPadding(0, dp(8), 0, dp(8));
                form.addView(summaryView);
                formDialog(s(R.string.v15_pf_wizard), form,
                        s(R.string.term_save),
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int w) {
                                int dpv = 0;
                                if (destPort != null) {
                                    try {
                                        dpv = Integer.parseInt(destPort
                                                .getText().toString()
                                                .trim());
                                    } catch (NumberFormatException
                                            ignored) { }
                                }
                                if (label.getText().toString().trim()
                                        .isEmpty()
                                        || (!dynamic && (destHost.getText()
                                        .toString().trim().isEmpty()
                                        || dpv < 1 || dpv > 65535))) {
                                    toast(s(R.string.term_required_fields));
                                    ruleWizard(draft, 3);
                                    return;
                                }
                                try {
                                    if (draft.optString("id").isEmpty())
                                        draft.put("id", newId());
                                    draft.put("label", label.getText()
                                            .toString().trim());
                                    draft.put("destHost", dynamic ? ""
                                            : destHost.getText().toString()
                                            .trim());
                                    draft.put("destPort", dpv);
                                    draft.put("autoForwarding",
                                            autoForward.isChecked());
                                    draft.put("created",
                                            System.currentTimeMillis());
                                    JSONArray rules = loadArray(
                                            HubActivity.this, "pf_rules");
                                    int idx = indexById(rules,
                                            draft.optString("id"));
                                    if (idx >= 0) rules.put(idx, draft);
                                    else rules.put(draft);
                                    saveArray(HubActivity.this,
                                            "pf_rules", rules);
                                    log(HubActivity.this, "pf",
                                            "Rule saved (wizard): "
                                                    + draft.optString(
                                                    "label"));
                                    render();
                                } catch (JSONException ex) {
                                    toast(String.valueOf(
                                            ex.getMessage()));
                                }
                            }
                        });
            }
        }

        private void ruleEditor(final JSONObject existing) {
            final JSONArray hosts = loadHostsMigrated(this);
            LinearLayout form = form();
            final EditText label = field(form, s(R.string.term_label),
                    existing != null ? existing.optString("label") : "");
            sectionTitle(form, s(R.string.term_rule_type));
            List<String> types = new ArrayList<>();
            types.add(s(R.string.term_pf_local));
            types.add(s(R.string.term_pf_remote));
            types.add(s(R.string.term_pf_dynamic));
            String[] typeValues = {"local", "remote", "dynamic"};
            int typeSel = 0;
            if (existing != null) {
                for (int i = 0; i < typeValues.length; i++)
                    if (typeValues[i].equals(existing.optString("type", "local")))
                        typeSel = i;
            }
            final Spinner typeSpinner = spinner(form, types, typeSel);
            sectionTitle(form, s(R.string.term_hosts));
            final Spinner hostSpinner = spinner(form,
                    labelsOf(hosts, s(R.string.term_no_group)),
                    existing != null
                            ? selectedIndex(hosts, existing.optString("hostId")) : 0);
            TextView typeNote = text(
                    "Local: reach a remote service locally · "
                            + "Remote: expose a local service remotely · "
                            + "Dynamic: SOCKS proxy (destination fields "
                            + "ignored)", 11f, scheme.subText(), false);
            form.addView(typeNote);
            final EditText bindAddr = field(form, s(R.string.term_bind_address),
                    existing != null ? existing.optString("bindAddr", "127.0.0.1")
                            : "127.0.0.1");
            final EditText bindPort = field(form, s(R.string.term_bind_port),
                    existing != null && existing.optInt("bindPort", 0) > 0
                            ? String.valueOf(existing.optInt("bindPort")) : "");
            bindPort.setInputType(InputType.TYPE_CLASS_NUMBER);
            final EditText destHost = field(form, s(R.string.term_dest_host),
                    existing != null ? existing.optString("destHost") : "");
            final EditText destPort = field(form, s(R.string.term_dest_port),
                    existing != null && existing.optInt("destPort", 0) > 0
                            ? String.valueOf(existing.optInt("destPort")) : "");
            destPort.setInputType(InputType.TYPE_CLASS_NUMBER);
            final CheckBox autoForward = check(form,
                    s(R.string.v14_auto_forward),
                    existing != null
                            && existing.optBoolean("autoForwarding"), null);
            TextView bindWarn = text(s(R.string.v14_bind_warn), 11f,
                    scheme.subText(), false);
            form.addView(bindWarn);
            final String[] typeVals = typeValues;
            formDialog(existing == null ? s(R.string.term_add_rule)
                            : s(R.string.term_edit), form, s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            String type = typeVals[typeSpinner
                                    .getSelectedItemPosition()];
                            String hostId = idAt(hosts,
                                    hostSpinner.getSelectedItemPosition());
                            int bp = 0, dpv = 0;
                            try {
                                bp = Integer.parseInt(
                                        bindPort.getText().toString().trim());
                            } catch (NumberFormatException ignored) { }
                            try {
                                dpv = Integer.parseInt(
                                        destPort.getText().toString().trim());
                            } catch (NumberFormatException ignored) { }
                            if (label.getText().toString().trim().isEmpty()
                                    || hostId.isEmpty() || bp < 1 || bp > 65535
                                    || (!"dynamic".equals(type)
                                    && (destHost.getText().toString().trim()
                                    .isEmpty() || dpv < 1 || dpv > 65535))) {
                                toast(s(R.string.term_required_fields));
                                return;
                            }
                            try {
                                JSONObject e = existing != null
                                        ? new JSONObject(existing.toString())
                                        : new JSONObject();
                                if (e.optString("id").isEmpty())
                                    e.put("id", newId());
                                e.put("label", label.getText().toString().trim());
                                e.put("type", type);
                                e.put("hostId", hostId);
                                e.put("bindAddr",
                                        bindAddr.getText().toString().trim());
                                e.put("bindPort", bp);
                                e.put("destHost",
                                        destHost.getText().toString().trim());
                                e.put("destPort", dpv);
                                e.put("autoForwarding",
                                        autoForward.isChecked());
                                JSONArray rules = loadArray(
                                        HubActivity.this, "pf_rules");
                                int idx = indexById(rules, e.optString("id"));
                                if (idx >= 0) rules.put(idx, e);
                                else rules.put(e);
                                saveArray(HubActivity.this, "pf_rules", rules);
                                log(HubActivity.this, "pf", "Rule saved: "
                                        + e.optString("label"));
                                render();
                            } catch (JSONException ex) {
                                toast(String.valueOf(ex.getMessage()));
                            }
                        }
                    });
        }

        // ---------------- Snippets + packages ----------------

        private void renderSnippets() {
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            content.addView(actions);
            Button add = button("+ " + s(R.string.term_add_snippet), true);
            add.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { snippetEditor(null); }
            });
            actions.addView(add, new LinearLayout.LayoutParams(0, dp(48), 1f));
            Button addPkg = button("+ " + s(R.string.term_add_package), false);
            addPkg.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { packageEditor(null); }
            });
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, dp(48), 1f);
            plp.setMarginStart(dp(8));
            actions.addView(addPkg, plp);
            searchField();
            Button fromHistory = button(s(R.string.v14_command_history),
                    false);
            fromHistory.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    List<String> history = TerminalV14
                            .autocompleteCandidates(HubActivity.this, "");
                    if (history.isEmpty()) {
                        toast(s(R.string.term_no_log_entries));
                        return;
                    }
                    final String[] items =
                            history.toArray(new String[0]);
                    new AlertDialog.Builder(HubActivity.this)
                            .setTitle(s(R.string.v14_command_history))
                            .setItems(items,
                                    new DialogInterface.OnClickListener() {
                                        @Override public void onClick(
                                                DialogInterface d,
                                                int which) {
                                            try {
                                                JSONObject sn =
                                                        new JSONObject();
                                                sn.put("label", items[which]
                                                        .length() > 30
                                                        ? items[which]
                                                        .substring(0, 30)
                                                        : items[which]);
                                                sn.put("script",
                                                        items[which]);
                                                snippetEditor(sn);
                                            } catch (JSONException
                                                    ignored) { }
                                        }
                                    })
                            .show();
                }
            });
            content.addView(fromHistory, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
            Button sortSnippets = button(s(R.string.v14_snippet_sort),
                    snippetSortName);
            sortSnippets.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    snippetSortName = !snippetSortName;
                    render();
                }
            });
            content.addView(sortSnippets, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));

            JSONArray packages = loadArray(this, "snippet_packages");
            if (packages.length() > 0) {
                sectionTitle(content, s(R.string.term_package));
                for (int i = 0; i < packages.length(); i++) {
                    final JSONObject p = packages.optJSONObject(i);
                    if (p == null) continue;
                    LinearLayout row = card(content);
                    int count = 0;
                    JSONArray all = loadArray(this, "snippets");
                    for (int j = 0; j < all.length(); j++) {
                        JSONObject sn = all.optJSONObject(j);
                        if (sn != null && p.optString("id")
                                .equals(sn.optString("packageId"))) count++;
                    }
                    cardTexts(row, p.optString("label"), String.valueOf(count));
                    cardButton(row, s(R.string.term_edit), false,
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    packageEditor(p);
                                }
                            });
                    cardButton(row, s(R.string.term_delete), false,
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    confirm(p.optString("label"),
                                            new Runnable() {
                                                @Override public void run() {
                                                    JSONArray ps = loadArray(
                                                            HubActivity.this,
                                                            "snippet_packages");
                                                    int idx = indexById(ps,
                                                            p.optString("id"));
                                                    if (idx >= 0) ps.remove(idx);
                                                    saveArray(HubActivity.this,
                                                            "snippet_packages", ps);
                                                    render();
                                                }
                                            });
                                }
                            });
                }
            }

            JSONArray snippets = sortedArray(loadArray(this, "snippets"));
            List<String> snippetIds = new ArrayList<>();
            for (int i = 0; i < snippets.length(); i++) {
                JSONObject sn = snippets.optJSONObject(i);
                if (sn != null) snippetIds.add(sn.optString("id"));
            }
            listBar("snippets", snippetIds, new Runnable() {
                @Override public void run() {
                    JSONArray kept = new JSONArray();
                    JSONArray current = loadArray(HubActivity.this,
                            "snippets");
                    for (int i = 0; i < current.length(); i++) {
                        JSONObject sn = current.optJSONObject(i);
                        if (sn != null && !genericSelected.contains(
                                sn.optString("id"))) kept.put(sn);
                    }
                    saveArray(HubActivity.this, "snippets", kept);
                }
            });
            sectionTitle(content, s(R.string.term_snippets));
            List<JSONObject> snippetList = new ArrayList<>();
            for (int i = 0; i < snippets.length(); i++) {
                JSONObject sn = snippets.optJSONObject(i);
                if (sn != null) snippetList.add(sn);
            }
            if (snippetSortName) {
                Collections.sort(snippetList,
                        new Comparator<JSONObject>() {
                            @Override public int compare(JSONObject a,
                                                           JSONObject b) {
                                return a.optString("label")
                                        .compareToIgnoreCase(
                                                b.optString("label"));
                            }
                        });
            }
            boolean any = false;
            for (final JSONObject sn : snippetList) {
                if (!matches(sn.optString("label") + " "
                        + sn.optString("script"))) continue;
                any = true;
                JSONObject pkg = findById(packages, sn.optString("packageId"));
                LinearLayout row = card(content);
                if (genericMultiActive("snippets"))
                    genericCheckBox(row, sn.optString("id"));
                String script = sn.optString("script");
                cardTexts(row, sn.optString("label"),
                        (pkg != null ? pkg.optString("label") + " · " : "")
                                + (script.length() > 60
                                ? script.substring(0, 60) + "…" : script));
                cardButton(row, s(R.string.term_run), true,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                runSnippet(sn, false);
                            }
                        });
                cardButton(row, "⋮", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { snippetMenu(sn); }
                });
            }
            if (!any) emptyNote(s(R.string.term_no_snippets));
        }

        private void snippetMenu(final JSONObject sn) {
            String[] items = {s(R.string.term_run_current_session),
                    s(R.string.term_run_new_session),
                    s(R.string.v14_run_multi), s(R.string.term_edit),
                    s(R.string.term_duplicate), s(R.string.term_copy),
                    s(R.string.term_delete)};
            new AlertDialog.Builder(this)
                    .setTitle(sn.optString("label"))
                    .setItems(items, new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) {
                            switch (which) {
                                case 0: runSnippet(sn, false); break;
                                case 1: runSnippet(sn, true); break;
                                case 2: runSnippetMultiHost(sn); break;
                                case 3: snippetEditor(sn); break;
                                case 4:
                                    try {
                                        JSONObject copy = new JSONObject(
                                                sn.toString());
                                        copy.put("id", newId());
                                        copy.put("label",
                                                sn.optString("label") + " copy");
                                        JSONArray all = loadArray(
                                                HubActivity.this, "snippets");
                                        all.put(copy);
                                        saveArray(HubActivity.this,
                                                "snippets", all);
                                        render();
                                    } catch (JSONException ignored) { }
                                    break;
                                case 5:
                                    copyText("snippet", sn.optString("script"));
                                    break;
                                case 6:
                                    confirm(sn.optString("label"),
                                            new Runnable() {
                                                @Override public void run() {
                                                    JSONArray all = loadArray(
                                                            HubActivity.this,
                                                            "snippets");
                                                    int idx = indexById(all,
                                                            sn.optString("id"));
                                                    if (idx >= 0) all.remove(idx);
                                                    saveArray(HubActivity.this,
                                                            "snippets", all);
                                                    render();
                                                }
                                            });
                                    break;
                                default: break;
                            }
                        }
                    })
                    .show();
        }

        /**
         * Typed snippet variables (D4), asked one by one with a
         * script preview: {{name}}, {{name:default}},
         * {{name:number:22}}, {{name:choice:a|b}}.
         */
        private void runSnippet(final JSONObject sn,
                                final boolean newSession) {
            final String script = sn.optString("script");
            List<TerminalV15.SnippetVar> vars =
                    TerminalV15.parseSnippetVars(script);
            if (vars.isEmpty()) {
                dispatchSnippet(sn, script, newSession);
                return;
            }
            promptSnippetVar(sn, script, vars, 0,
                    new java.util.HashMap<String, String>(), newSession);
        }

        private void promptSnippetVar(final JSONObject sn,
                                      final String script,
                                      final List<TerminalV15.SnippetVar> vars,
                                      final int index,
                                      final Map<String, String> values,
                                      final boolean newSession) {
            if (index >= vars.size()) {
                dispatchSnippet(sn,
                        TerminalV15.substituteSnippetVars(script, values),
                        newSession);
                return;
            }
            final TerminalV15.SnippetVar var = vars.get(index);
            LinearLayout form = form();
            String preview = TerminalV15.substituteSnippetVars(script,
                    values);
            TextView previewView = text(preview, 12f, scheme.subText(),
                    false);
            previewView.setTypeface(Typeface.MONOSPACE);
            previewView.setBackground(pill(scheme.surface(), 8));
            previewView.setPadding(dp(12), dp(10), dp(12), dp(10));
            form.addView(previewView);
            sectionTitle(form, var.name + " (" + (index + 1) + "/"
                    + vars.size() + " · " + var.type + ")");
            final EditText field;
            if ("choice".equals(var.type)) {
                field = null;
                for (final String choice : var.choices) {
                    Button b = button(choice, false);
                    b.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            values.put(var.name, choice);
                            promptSnippetVar(sn, script, vars, index + 1,
                                    values, newSession);
                        }
                    });
                    LinearLayout.LayoutParams lp =
                            new LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    dp(44));
                    lp.setMargins(0, dp(3), 0, dp(3));
                    form.addView(b, lp);
                }
            } else {
                field = field(form, var.name, var.def);
                if ("number".equals(var.type))
                    field.setInputType(InputType.TYPE_CLASS_NUMBER
                            | InputType.TYPE_NUMBER_FLAG_DECIMAL
                            | InputType.TYPE_NUMBER_FLAG_SIGNED);
            }
            final TextView error = text("", 12f, 0xFFE53935, false);
            form.addView(error);
            boolean last = index == vars.size() - 1;
            final AlertDialog dialog = formDialog(sn.optString("label"),
                    form, last ? s(R.string.term_run) : "Next", null);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (field == null) {
                                error.setText("Pick a value");
                                return;
                            }
                            String value = field.getText().toString();
                            String problem = TerminalV15
                                    .validateSnippetVar(var, value);
                            if (problem != null) {
                                error.setText(problem);
                                return;
                            }
                            values.put(var.name, value.trim());
                            dialog.dismiss();
                            promptSnippetVar(sn, script, vars, index + 1,
                                    values, newSession);
                        }
                    });
        }

        private void dispatchSnippet(JSONObject sn, String script,
                                     boolean newSession) {
            String command = script.endsWith("\n") ? script
                    : script + "\n";
            String mode = sn.optString("closeAfterMode",
                    sn.optBoolean("closeAfterRun") ? "exit" : "none");
            if ("exit".equals(mode)) {
                command += "exit\n";
            } else if ("close_tab".equals(mode)) {
                // Marker line: the terminal closes this tab when it
                // appears, without killing the shell with exit first.
                command += "echo __MDAUTO_DONE_$?\n";
                pendingCloseAfter = true;
            }
            log(this, "snippets", "Snippet run: " + sn.optString("label")
                    + (newSession ? " (new session)"
                    : " (current session)"));
            finishWithCommand(sn.optString("label"), command, newSession,
                    "");
        }

        private void snippetEditor(final JSONObject existing) {
            final JSONArray packages = loadArray(this, "snippet_packages");
            LinearLayout form = form();
            final EditText label = field(form, s(R.string.term_label),
                    existing != null ? existing.optString("label") : "");
            sectionTitle(form, s(R.string.term_package));
            final Spinner pkgSpinner = spinner(form,
                    labelsOf(packages, s(R.string.term_no_package)),
                    existing != null ? selectedIndex(packages,
                            existing.optString("packageId")) : 0);
            final EditText script = multiField(form,
                    s(R.string.term_snippet_script),
                    existing != null ? existing.optString("script") : "", 5);
            sectionTitle(form, s(R.string.v15_close_after_mode));
            List<String> closeModes = new ArrayList<>();
            closeModes.add("Do nothing");
            closeModes.add("Close tab when done");
            closeModes.add("Send exit");
            String[] closeValues = {"none", "close_tab", "exit"};
            int closeSel = 0;
            if (existing != null) {
                String mode = existing.optString("closeAfterMode",
                        existing.optBoolean("closeAfterRun")
                                ? "exit" : "none");
                for (int i = 0; i < closeValues.length; i++)
                    if (closeValues[i].equals(mode)) closeSel = i;
            }
            final Spinner closeSpinner = spinner(form, closeModes,
                    closeSel);
            final String[] closeVals = closeValues;
            TextView varHint = text(s(R.string.v15_var_hint), 11f,
                    scheme.subText(), false);
            form.addView(varHint);
            formDialog(existing == null ? s(R.string.term_add_snippet)
                            : s(R.string.term_edit), form, s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            if (label.getText().toString().trim().isEmpty()
                                    || script.getText().toString().trim()
                                    .isEmpty()) {
                                toast(s(R.string.term_required_fields));
                                return;
                            }
                            try {
                                JSONObject e = existing != null
                                        ? new JSONObject(existing.toString())
                                        : new JSONObject();
                                if (e.optString("id").isEmpty())
                                    e.put("id", newId());
                                e.put("label", label.getText().toString().trim());
                                e.put("packageId", idAt(packages,
                                        pkgSpinner.getSelectedItemPosition()));
                                e.put("script", script.getText().toString());
                                e.put("closeAfterMode", closeVals[
                                        closeSpinner
                                                .getSelectedItemPosition()]);
                                e.put("closeAfterRun", "exit".equals(
                                        closeVals[closeSpinner
                                                .getSelectedItemPosition()]));
                                JSONArray all = loadArray(
                                        HubActivity.this, "snippets");
                                int idx = indexById(all, e.optString("id"));
                                if (idx >= 0) all.put(idx, e);
                                else all.put(e);
                                saveArray(HubActivity.this, "snippets", all);
                                log(HubActivity.this, "snippets",
                                        "Snippet saved: " + e.optString("label"));
                                render();
                            } catch (JSONException ex) {
                                toast(String.valueOf(ex.getMessage()));
                            }
                        }
                    });
        }

        private void packageEditor(final JSONObject existing) {
            LinearLayout form = form();
            final EditText label = field(form, s(R.string.term_label),
                    existing != null ? existing.optString("label") : "");
            formDialog(existing == null ? s(R.string.term_add_package)
                            : s(R.string.term_edit), form, s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            if (label.getText().toString().trim().isEmpty()) {
                                toast(s(R.string.term_required_fields));
                                return;
                            }
                            try {
                                JSONObject e = existing != null
                                        ? new JSONObject(existing.toString())
                                        : new JSONObject();
                                if (e.optString("id").isEmpty())
                                    e.put("id", newId());
                                e.put("label", label.getText().toString().trim());
                                JSONArray all = loadArray(HubActivity.this,
                                        "snippet_packages");
                                int idx = indexById(all, e.optString("id"));
                                if (idx >= 0) all.put(idx, e);
                                else all.put(e);
                                saveArray(HubActivity.this,
                                        "snippet_packages", all);
                                render();
                            } catch (JSONException ex) {
                                toast(String.valueOf(ex.getMessage()));
                            }
                        }
                    });
        }

        // ---------------- Keychain / identities ----------------

        private void renderKeychain() {
            actionButton("+ " + s(R.string.term_generate_key), true,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            generateKeyDialog();
                        }
                    });
            actionButton(s(R.string.term_paste_key), false,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            pasteKeyDialog();
                        }
                    });
            actionButton(s(R.string.term_import_key), false,
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                            pick.addCategory(Intent.CATEGORY_OPENABLE);
                            pick.setType("*/*");
                            try {
                                startActivityForResult(pick, 4101);
                            } catch (Exception e) {
                                toast(String.valueOf(e.getMessage()));
                            }
                        }
                    });
            searchField();
            JSONArray identities = sortedArray(loadArray(this,
                    "identities"));
            List<String> identityIds = new ArrayList<>();
            for (int i = 0; i < identities.length(); i++) {
                JSONObject idn = identities.optJSONObject(i);
                if (idn != null) identityIds.add(idn.optString("id"));
            }
            listBar("keychain", identityIds, new Runnable() {
                @Override public void run() {
                    JSONArray kept = new JSONArray();
                    JSONArray current = loadArray(HubActivity.this,
                            "identities");
                    for (int i = 0; i < current.length(); i++) {
                        JSONObject idn = current.optJSONObject(i);
                        if (idn == null) continue;
                        if (genericSelected.contains(
                                idn.optString("id"))) {
                            identityKeyFile(HubActivity.this,
                                    idn.optString("id")).delete();
                            identityPubFile(HubActivity.this,
                                    idn.optString("id")).delete();
                            TerminalV15.certFile(HubActivity.this,
                                    idn.optString("id")).delete();
                        } else {
                            kept.put(idn);
                        }
                    }
                    saveArray(HubActivity.this, "identities", kept);
                }
            });
            boolean any = false;
            for (int i = 0; i < identities.length(); i++) {
                final JSONObject idn = identities.optJSONObject(i);
                if (idn == null) continue;
                if (!matches(idn.optString("label") + " "
                        + idn.optString("username"))) continue;
                any = true;
                LinearLayout row = card(content);
                if (genericMultiActive("keychain"))
                    genericCheckBox(row, idn.optString("id"));
                int attached = attachedHosts(idn.optString("id")).size();
                boolean hasCert = TerminalV15.certFile(this,
                        idn.optString("id")).isFile();
                cardTexts(row, idn.optString("label"),
                        idn.optString("username") + " · "
                                + idn.optString("keyType")
                                + (hasCert ? " · cert" : "") + "\n"
                                + identityFingerprint(idn) + " · "
                                + attached + " "
                                + s(R.string.v14_key_attached));
                cardButton(row, s(R.string.term_public_key), false,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                showPublicKey(idn);
                            }
                        });
                cardButton(row, "⋮", false, new View.OnClickListener() {
                    @Override public void onClick(View v) { identityMenu(idn); }
                });
            }
            if (!any) emptyNote(s(R.string.term_no_identities));
        }

        @Override protected void onActivityResult(int requestCode,
                                                  int resultCode, Intent data) {
            super.onActivityResult(requestCode, resultCode, data);
            if (resultCode == RESULT_OK && data != null
                    && data.getData() != null && requestCode >= 4102
                    && requestCode <= 4106) {
                try {
                    if (requestCode == 4102) {
                        OutputStream out = getContentResolver()
                                .openOutputStream(data.getData());
                        if (out != null) {
                            out.write(pendingExportText.getBytes(
                                    StandardCharsets.UTF_8));
                            out.close();
                        }
                        toast(s(R.string.v14_export_done));
                        log(this, "hosts", "Exported "
                                + pendingExportName);
                    } else if (requestCode == 4103) {
                        importBundleDialog(readUriText(data.getData()));
                    } else if (requestCode == 4104) {
                        sshConfigPreview(TerminalV14.parseSshConfig(
                                readUriText(data.getData())));
                    } else if (requestCode == 4105) {
                        JSONObject themeJson = new JSONObject(
                                readUriText(data.getData()));
                        TerminalThemes.Scheme imported =
                                TerminalV14.schemeFromJson(themeJson);
                        if (imported == null) {
                            toast(s(R.string.term_required_fields));
                        } else {
                            JSONArray customs = loadArray(this,
                                    "custom_themes");
                            JSONArray kept = new JSONArray();
                            for (int i = 0; i < customs.length(); i++) {
                                JSONObject o = customs.optJSONObject(i);
                                if (o != null && !imported.name.equals(
                                        o.optString("name")))
                                    kept.put(o);
                            }
                            kept.put(TerminalV14.schemeToJson(imported));
                            saveArray(this, "custom_themes", kept);
                            toast(s(R.string.term_theme_applied) + ": "
                                    + imported.name);
                            render();
                        }
                    } else if (requestCode == 4106) {
                        String incoming = readUriText(data.getData());
                        String existing = readFile(knownHostsFile());
                        StringBuilder merged =
                                new StringBuilder(existing);
                        int addedLines = 0;
                        for (String line : incoming.split("\n")) {
                            String trimmed = line.trim();
                            if (!trimmed.isEmpty()
                                    && !existing.contains(trimmed)) {
                                merged.append(trimmed).append('\n');
                                addedLines++;
                            }
                        }
                        writeFile(knownHostsFile(), merged.toString());
                        chmod(knownHostsFile(), 0600);
                        log(this, "known-hosts", "known_hosts import: "
                                + addedLines + " lines");
                        toast(addedLines + "");
                        render();
                    }
                } catch (Exception e) {
                    toast(String.valueOf(e.getMessage()));
                }
                return;
            }
            if (requestCode == 4101 && resultCode == RESULT_OK && data != null
                    && data.getData() != null) {
                try {
                    InputStream in = getContentResolver()
                            .openInputStream(data.getData());
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while (in != null && (n = in.read(buf)) > 0)
                        out.write(buf, 0, n);
                    if (in != null) in.close();
                    final String keyText = new String(out.toByteArray(),
                            StandardCharsets.UTF_8);
                    LinearLayout form = form();
                    final EditText labelField = field(form,
                            s(R.string.term_label), "Imported key");
                    final EditText userField = field(form,
                            s(R.string.term_username), "");
                    formDialog(s(R.string.term_import_key), form,
                            s(R.string.term_save),
                            new DialogInterface.OnClickListener() {
                                @Override public void onClick(
                                        DialogInterface d, int w) {
                                    saveIdentity(labelField.getText()
                                                    .toString().trim()
                                                    .isEmpty()
                                                    ? "Imported key"
                                                    : labelField.getText()
                                                    .toString().trim(),
                                            userField.getText().toString()
                                                    .trim(),
                                            keyText, "");
                                }
                            });
                } catch (Exception e) {
                    toast(String.valueOf(e.getMessage()));
                }
            }
        }

        private void identityMenu(final JSONObject idn) {
            String[] items = {s(R.string.term_public_key),
                    "Private key options…",
                    s(R.string.v15_certificate) + "…",
                    s(R.string.v14_key_share_public),
                    s(R.string.v14_key_export_private),
                    s(R.string.v14_key_attached),
                    s(R.string.term_fingerprint),
                    s(R.string.term_edit),
                    s(R.string.term_delete)};
            new AlertDialog.Builder(this)
                    .setTitle(idn.optString("label"))
                    .setItems(items, new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) {
                            if (which == 0) {
                                showPublicKey(idn);
                            } else if (which == 1) {
                                keyOptionsDialog(idn);
                            } else if (which == 2) {
                                certificateDialog(idn);
                            } else if (which == 3) {
                                sharePublicKeyFile(idn);
                            } else if (which == 4) {
                                exportPrivateKey(idn);
                            } else if (which == 5) {
                                showAttachedHosts(idn);
                            } else if (which == 6) {
                                copyText("fingerprint",
                                        identityFingerprint(idn));
                            } else if (which == 7) {
                                identityEditor(idn);
                            } else {
                                confirm(idn.optString("label"), new Runnable() {
                                    @Override public void run() {
                                        JSONArray all = loadArray(
                                                HubActivity.this, "identities");
                                        int idx = indexById(all,
                                                idn.optString("id"));
                                        if (idx >= 0) all.remove(idx);
                                        saveArray(HubActivity.this,
                                                "identities", all);
                                        identityKeyFile(HubActivity.this,
                                                idn.optString("id")).delete();
                                        identityPubFile(HubActivity.this,
                                                idn.optString("id")).delete();
                                        TerminalV15.certFile(
                                                HubActivity.this,
                                                idn.optString("id"))
                                                .delete();
                                        log(HubActivity.this, "keychain",
                                                "Identity deleted: "
                                                        + idn.optString("label"));
                                        render();
                                    }
                                });
                            }
                        }
                    })
                    .show();
        }

        private void showPublicKey(JSONObject idn) {
            String pub = idn.optString("publicKey");
            if (pub.isEmpty())
                pub = readFile(identityPubFile(this, idn.optString("id"))).trim();
            final String value = pub;
            LinearLayout form = form();
            TextView fp = text(s(R.string.term_fingerprint) + " "
                    + identityFingerprint(idn), 12f, scheme.subText(),
                    false);
            form.addView(fp);
            TextView t = text(value.isEmpty() ? "—" : value, 12f,
                    scheme.text(), false);
            t.setTypeface(Typeface.MONOSPACE);
            form.addView(t);
            formDialog(s(R.string.term_public_key), form, s(R.string.term_copy),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            copyText("public-key", value);
                        }
                    });
        }

        /** Reveal gate: pattern/PIN when set, else explicit confirm. */
        private void revealGate(final Runnable onAllowed) {
            if (TerminalV14.isUnlocked()) {
                onAllowed.run();
            } else if (TerminalV15.hasPattern(this)) {
                TerminalV15.showPatternDialog(this, false, onAllowed);
            } else if (TerminalV14.hasPin(this)) {
                checkPinGate();
                // checkPinGate unlocks asynchronously; ask again.
                toast(s(R.string.v14_pin_enter));
            } else {
                new AlertDialog.Builder(this)
                        .setTitle(s(R.string.v15_reveal))
                        .setMessage("Show the private key on screen? "
                                + "It hides again after 30 seconds.")
                        .setPositiveButton(s(R.string.v15_reveal),
                                new DialogInterface.OnClickListener() {
                                    @Override public void onClick(
                                            DialogInterface d, int w) {
                                        onAllowed.run();
                                    }
                                })
                        .setNegativeButton(s(R.string.term_cancel), null)
                        .show();
            }
        }

        /**
         * Key menus in the studied order (B12): private
         * Copy/Reveal/Conceal/Replace/Delete, public Reveal/Conceal,
         * passphrase note (passphrases are never stored).
         */
        private void keyOptionsDialog(final JSONObject idn) {
            LinearLayout form = form();
            sectionTitle(form, "Private key");
            final TextView privView = text("••••••••", 11f,
                    scheme.text(), false);
            privView.setTypeface(Typeface.MONOSPACE);
            form.addView(privView);
            LinearLayout privRow = new LinearLayout(this);
            privRow.setOrientation(LinearLayout.HORIZONTAL);
            form.addView(privRow);
            final Runnable[] hidePriv = new Runnable[1];
            hidePriv[0] = new Runnable() {
                @Override public void run() {
                    privView.setText("••••••••");
                }
            };
            Button copyPriv = button(s(R.string.term_copy), false);
            copyPriv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    revealGate(new Runnable() {
                        @Override public void run() {
                            copyText("private-key", readFile(
                                    identityKeyFile(HubActivity.this,
                                            idn.optString("id"))));
                        }
                    });
                }
            });
            privRow.addView(copyPriv, new LinearLayout.LayoutParams(
                    0, dp(42), 1f));
            Button revealPriv = button(s(R.string.v15_reveal), false);
            revealPriv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    revealGate(new Runnable() {
                        @Override public void run() {
                            privView.setText(readFile(identityKeyFile(
                                    HubActivity.this,
                                    idn.optString("id"))));
                            handler.removeCallbacks(hidePriv[0]);
                            handler.postDelayed(hidePriv[0], 30000);
                        }
                    });
                }
            });
            privRow.addView(revealPriv, new LinearLayout.LayoutParams(
                    0, dp(42), 1f));
            Button concealPriv = button(s(R.string.v15_conceal), false);
            concealPriv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    handler.removeCallbacks(hidePriv[0]);
                    privView.setText("••••••••");
                }
            });
            privRow.addView(concealPriv, new LinearLayout.LayoutParams(
                    0, dp(42), 1f));
            LinearLayout privRow2 = new LinearLayout(this);
            privRow2.setOrientation(LinearLayout.HORIZONTAL);
            form.addView(privRow2);
            Button replacePriv = button("Replace", false);
            replacePriv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    replaceKeyDialog(idn);
                }
            });
            privRow2.addView(replacePriv, new LinearLayout.LayoutParams(
                    0, dp(42), 1f));
            Button deletePriv = button(s(R.string.term_delete), false);
            deletePriv.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    confirm(idn.optString("label"), new Runnable() {
                        @Override public void run() {
                            identityKeyFile(HubActivity.this,
                                    idn.optString("id")).delete();
                            identityPubFile(HubActivity.this,
                                    idn.optString("id")).delete();
                            TerminalV15.certFile(HubActivity.this,
                                    idn.optString("id")).delete();
                            JSONArray all = loadArray(HubActivity.this,
                                    "identities");
                            JSONObject target = findById(all,
                                    idn.optString("id"));
                            if (target != null) {
                                try {
                                    target.put("publicKey", "");
                                    target.put("keyType", "none");
                                } catch (JSONException ignored) { }
                                saveArray(HubActivity.this,
                                        "identities", all);
                            }
                            log(HubActivity.this, "keychain",
                                    "Key deleted: "
                                            + idn.optString("label"));
                            render();
                        }
                    });
                }
            });
            privRow2.addView(deletePriv, new LinearLayout.LayoutParams(
                    0, dp(42), 1f));

            sectionTitle(form, s(R.string.term_public_key));
            final String pub = idn.optString("publicKey").isEmpty()
                    ? readFile(identityPubFile(this,
                    idn.optString("id"))).trim()
                    : idn.optString("publicKey");
            final TextView pubView = text("••••••••", 11f,
                    scheme.text(), false);
            pubView.setTypeface(Typeface.MONOSPACE);
            form.addView(pubView);
            LinearLayout pubRow = new LinearLayout(this);
            pubRow.setOrientation(LinearLayout.HORIZONTAL);
            form.addView(pubRow);
            Button revealPub = button(s(R.string.v15_reveal), false);
            revealPub.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    pubView.setText(pub.isEmpty() ? "—" : pub);
                }
            });
            pubRow.addView(revealPub, new LinearLayout.LayoutParams(
                    0, dp(42), 1f));
            Button concealPub = button(s(R.string.v15_conceal), false);
            concealPub.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    pubView.setText("••••••••");
                }
            });
            pubRow.addView(concealPub, new LinearLayout.LayoutParams(
                    0, dp(42), 1f));

            sectionTitle(form, "Passphrase");
            TextView passNote = text("Passphrases are never stored; "
                    + "ssh asks in the terminal. Nothing to reveal "
                    + "or delete.", 12f, scheme.subText(), false);
            form.addView(passNote);
            formDialog(idn.optString("label"), form,
                    s(R.string.term_done), null);
        }

        private void replaceKeyDialog(final JSONObject idn) {
            LinearLayout form = form();
            final EditText key = multiField(form,
                    s(R.string.term_paste_key), "", 6);
            formDialog("Replace key · " + idn.optString("label"), form,
                    s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int w) {
                            String keyText = key.getText().toString()
                                    .trim();
                            if (!keyText.contains("PRIVATE KEY")) {
                                toast(s(R.string.term_required_fields));
                                return;
                            }
                            File keyFile = identityKeyFile(
                                    HubActivity.this,
                                    idn.optString("id"));
                            writeFile(keyFile, keyText + "\n");
                            chmod(keyFile, 0600);
                            String pub = "";
                            String type = "key";
                            try {
                                JSch jsch = new JSch();
                                KeyPair loaded = KeyPair.load(jsch,
                                        keyFile.getAbsolutePath());
                                byte[] blob = loaded.getPublicKeyBlob();
                                loaded.dispose();
                                if (blob != null) {
                                    type = keyTypeOf(blob);
                                    pub = type + " " + Base64
                                            .encodeToString(blob,
                                                    Base64.NO_WRAP)
                                            + " " + idn.optString(
                                            "username");
                                }
                            } catch (Exception ignored) { }
                            if (!pub.isEmpty()) {
                                writeFile(identityPubFile(
                                        HubActivity.this,
                                        idn.optString("id")), pub + "\n");
                                chmod(identityPubFile(HubActivity.this,
                                        idn.optString("id")), 0644);
                            }
                            JSONArray all = loadArray(HubActivity.this,
                                    "identities");
                            JSONObject target = findById(all,
                                    idn.optString("id"));
                            if (target != null) {
                                try {
                                    target.put("publicKey", pub);
                                    target.put("keyType", type);
                                } catch (JSONException ignored) { }
                                saveArray(HubActivity.this,
                                        "identities", all);
                            }
                            log(HubActivity.this, "keychain",
                                    "Key replaced: "
                                            + idn.optString("label")
                                            + " (certificate may no "
                                            + "longer match)");
                            toast(s(R.string.term_done));
                            render();
                        }
                    });
        }

        /** SSH certificate attach / inspect / remove (B13/L11). */
        private void certificateDialog(final JSONObject idn) {
            LinearLayout form = form();
            File cert = TerminalV15.certFile(this, idn.optString("id"));
            if (cert.isFile()) {
                String info = TerminalV15.parseCertificate(
                        readFile(cert));
                TextView infoView = text(info == null
                        ? "Certificate file present" : info, 12f,
                        scheme.text(), false);
                infoView.setTypeface(Typeface.MONOSPACE);
                form.addView(infoView);
                Button remove = button(
                        s(R.string.v15_remove_certificate), false);
                remove.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        TerminalV15.certFile(HubActivity.this,
                                idn.optString("id")).delete();
                        log(HubActivity.this, "keychain",
                                "Certificate removed: "
                                        + idn.optString("label"));
                        toast(s(R.string.term_done));
                        render();
                    }
                });
                form.addView(remove, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
            }
            final EditText certField = multiField(form,
                    "Paste *-cert.pub content", "", 4);
            formDialog(s(R.string.v15_certificate) + " · "
                            + idn.optString("label"), form,
                    s(R.string.v15_add_certificate),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int w) {
                            String text = certField.getText().toString()
                                    .trim();
                            if (text.isEmpty()) return;
                            String info = TerminalV15
                                    .parseCertificate(text);
                            if (info == null) {
                                toast("Not a valid SSH certificate");
                                return;
                            }
                            File certFile = TerminalV15.certFile(
                                    HubActivity.this,
                                    idn.optString("id"));
                            writeFile(certFile, text + "\n");
                            chmod(certFile, 0644);
                            log(HubActivity.this, "keychain",
                                    "Certificate attached: "
                                            + idn.optString("label"));
                            toast(info);
                            render();
                        }
                    });
        }

        /** Full identity edit (B1): label, username, key attach /
         * detach / replace, fingerprint, attached hosts. */
        private void identityEditor(final JSONObject existing) {
            LinearLayout form = form();
            final EditText label = field(form, s(R.string.term_label),
                    existing.optString("label"));
            final EditText username = field(form,
                    s(R.string.term_username),
                    existing.optString("username"));
            TextView fp = text(s(R.string.term_fingerprint) + " "
                    + identityFingerprint(existing) + "\n"
                    + existing.optString("keyType") + " · "
                    + attachedHosts(existing.optString("id")).size()
                    + " " + s(R.string.v14_key_attached)
                    + (TerminalV15.certFile(this,
                    existing.optString("id")).isFile()
                    ? " · certificate attached" : ""),
                    12f, scheme.subText(), false);
            form.addView(fp);
            List<String> attached = attachedHosts(
                    existing.optString("id"));
            if (!attached.isEmpty()) {
                TextView hostsView = text(String.valueOf(attached),
                        12f, scheme.subText(), false);
                form.addView(hostsView);
            }
            Button keyOptions = button("Private key options…", false);
            keyOptions.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    keyOptionsDialog(existing);
                }
            });
            form.addView(keyOptions, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
            Button cert = button(s(R.string.v15_certificate) + "…",
                    false);
            cert.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    certificateDialog(existing);
                }
            });
            form.addView(cert, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
            // Attach a copy of another identity's key, or detach.
            JSONArray all = loadArray(this, "identities");
            List<String> others = new ArrayList<>();
            final List<String> otherIds = new ArrayList<>();
            others.add("Keep current key");
            otherIds.add("");
            for (int i = 0; i < all.length(); i++) {
                JSONObject other = all.optJSONObject(i);
                if (other == null || other.optString("id").equals(
                        existing.optString("id"))) continue;
                others.add("Copy key from " + other.optString("label"));
                otherIds.add(other.optString("id"));
            }
            others.add("Detach key (delete key files)");
            otherIds.add("__detach__");
            sectionTitle(form, "Attached key");
            final Spinner keySpinner = spinner(form, others, 0);
            formDialog(s(R.string.term_edit), form, s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int w) {
                            JSONArray identities = loadArray(
                                    HubActivity.this, "identities");
                            JSONObject target = findById(identities,
                                    existing.optString("id"));
                            if (target == null) return;
                            try {
                                target.put("label", label.getText()
                                        .toString().trim());
                                target.put("username", username.getText()
                                        .toString().trim());
                            } catch (JSONException ignored) { }
                            String choice = otherIds.get(keySpinner
                                    .getSelectedItemPosition());
                            if ("__detach__".equals(choice)) {
                                identityKeyFile(HubActivity.this,
                                        existing.optString("id"))
                                        .delete();
                                identityPubFile(HubActivity.this,
                                        existing.optString("id"))
                                        .delete();
                                TerminalV15.certFile(HubActivity.this,
                                        existing.optString("id"))
                                        .delete();
                                try {
                                    target.put("publicKey", "");
                                    target.put("keyType", "none");
                                } catch (JSONException ignored) { }
                            } else if (!choice.isEmpty()) {
                                JSONObject source = findById(identities,
                                        choice);
                                String priv = readFile(identityKeyFile(
                                        HubActivity.this, choice));
                                if (!priv.isEmpty()) {
                                    File dest = identityKeyFile(
                                            HubActivity.this,
                                            existing.optString("id"));
                                    writeFile(dest, priv);
                                    chmod(dest, 0600);
                                    String pub = readFile(
                                            identityPubFile(
                                                    HubActivity.this,
                                                    choice));
                                    writeFile(identityPubFile(
                                            HubActivity.this,
                                            existing.optString("id")),
                                            pub);
                                    if (source != null) {
                                        try {
                                            target.put("publicKey",
                                                    source.optString(
                                                            "publicKey"));
                                            target.put("keyType",
                                                    source.optString(
                                                            "keyType"));
                                        } catch (JSONException ignored) { }
                                    }
                                }
                            }
                            saveArray(HubActivity.this, "identities",
                                    identities);
                            log(HubActivity.this, "keychain",
                                    "Identity edited: "
                                            + label.getText().toString()
                                            .trim());
                            render();
                        }
                    });
        }

        private void generateKeyDialog() {
            LinearLayout form = form();
            final EditText label = field(form, s(R.string.term_label), "");
            final EditText username = field(form, s(R.string.term_username), "");
            sectionTitle(form, s(R.string.term_key_type));
            List<String> types = new ArrayList<>();
            types.add("Ed25519");
            types.add("RSA 2048");
            types.add("RSA 3072");
            types.add("RSA 4096");
            types.add("ECDSA 256");
            types.add("ECDSA 384");
            types.add("ECDSA 521");
            final Spinner typeSpinner = spinner(form, types, 0);
            final EditText passphrase = field(form,
                    "Passphrase (optional)", "");
            passphrase.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            formDialog(s(R.string.term_generate_key), form,
                    s(R.string.term_generate_key),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            final String lbl = label.getText().toString().trim()
                                    .isEmpty() ? "Key"
                                    : label.getText().toString().trim();
                            final String user = username.getText().toString()
                                    .trim();
                            final int typePos = typeSpinner
                                    .getSelectedItemPosition();
                            final String pass = passphrase.getText().toString();
                            toast("…");
                            new Thread(new Runnable() {
                                @Override public void run() {
                                    String error = null;
                                    String priv = "";
                                    String pub = "";
                                    String typeName = "";
                                    try {
                                        JSch jsch = new JSch();
                                        KeyPair kp;
                                        if (typePos >= 1 && typePos <= 3) {
                                            int[] rsaSizes = {2048, 3072,
                                                    4096};
                                            kp = KeyPair.genKeyPair(jsch,
                                                    KeyPair.RSA,
                                                    rsaSizes[typePos - 1]);
                                        } else if (typePos >= 4) {
                                            int[] ecSizes = {256, 384, 521};
                                            kp = KeyPair.genKeyPair(jsch,
                                                    KeyPair.ECDSA,
                                                    ecSizes[typePos - 4]);
                                        } else {
                                            kp = KeyPair.genKeyPair(jsch,
                                                    KeyPair.ED25519);
                                        }
                                        ByteArrayOutputStream privOut =
                                                new ByteArrayOutputStream();
                                        if (pass.isEmpty())
                                            kp.writePrivateKey(privOut);
                                        else
                                            kp.writePrivateKey(privOut,
                                                    pass.getBytes(
                                                            StandardCharsets.UTF_8));
                                        priv = new String(privOut.toByteArray(),
                                                StandardCharsets.UTF_8);
                                        ByteArrayOutputStream pubOut =
                                                new ByteArrayOutputStream();
                                        kp.writePublicKey(pubOut,
                                                user.isEmpty() ? lbl : user);
                                        pub = new String(pubOut.toByteArray(),
                                                StandardCharsets.UTF_8).trim();
                                        typeName = kp.getKeyTypeString();
                                        kp.dispose();
                                    } catch (Exception e) {
                                        error = String.valueOf(e.getMessage());
                                    }
                                    final String err = error;
                                    final String privF = priv;
                                    final String pubF = pub;
                                    final String typeF = typeName;
                                    handler.post(new Runnable() {
                                        @Override public void run() {
                                            if (err != null) {
                                                toast(err);
                                                log(HubActivity.this, "keychain",
                                                        "Key generation failed: "
                                                                + err);
                                            } else {
                                                saveIdentity(lbl, user, privF,
                                                        pubF, typeF);
                                            }
                                        }
                                    });
                                }
                            }).start();
                        }
                    });
        }

        private void pasteKeyDialog() {
            LinearLayout form = form();
            final EditText label = field(form, s(R.string.term_label), "");
            final EditText username = field(form, s(R.string.term_username), "");
            final EditText key = multiField(form, s(R.string.term_paste_key),
                    "", 6);
            formDialog(s(R.string.term_paste_key), form, s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            String keyText = key.getText().toString().trim();
                            if (!keyText.contains("PRIVATE KEY")) {
                                toast(s(R.string.term_required_fields));
                                return;
                            }
                            saveIdentity(label.getText().toString().trim()
                                            .isEmpty() ? "Key"
                                            : label.getText().toString().trim(),
                                    username.getText().toString().trim(),
                                    keyText + "\n", "");
                        }
                    });
        }

        private void saveIdentity(String label, String username,
                                  String privateKey, String publicKey) {
            saveIdentity(label, username, privateKey, publicKey, "");
        }

        private void saveIdentity(String label, String username,
                                  String privateKey, String publicKey,
                                  String keyType) {
            String id = newId();
            File keyFile = identityKeyFile(this, id);
            if (!writeFile(keyFile, privateKey)) {
                toast("write failed");
                return;
            }
            chmod(keyFile, 0600);
            String pub = publicKey == null ? "" : publicKey.trim();
            if (pub.isEmpty()) {
                // Derive the public key with JSch when possible.
                try {
                    JSch jsch = new JSch();
                    KeyPair loaded = KeyPair.load(jsch,
                            keyFile.getAbsolutePath());
                    byte[] blob = loaded.getPublicKeyBlob();
                    loaded.dispose();
                    if (blob != null) {
                        pub = keyTypeOf(blob) + " "
                                + Base64.encodeToString(blob, Base64.NO_WRAP)
                                + " " + (username.isEmpty() ? label : username);
                    }
                } catch (Exception ignored) { }
            }
            if (!pub.isEmpty()) {
                File pubFile = identityPubFile(this, id);
                writeFile(pubFile, pub + "\n");
                chmod(pubFile, 0644);
            }
            String type = keyType;
            if (type == null || type.isEmpty()) {
                type = pub.contains(" ") ? pub.substring(0, pub.indexOf(' '))
                        : "key";
            }
            try {
                JSONObject e = new JSONObject();
                e.put("id", id);
                e.put("label", label);
                e.put("username", username);
                e.put("keyType", type);
                e.put("publicKey", pub);
                e.put("created", System.currentTimeMillis());
                JSONArray all = loadArray(this, "identities");
                all.put(e);
                saveArray(this, "identities", all);
                log(this, "keychain", "Identity saved: " + label
                        + " (" + type + ")");
            } catch (JSONException ignored) { }
            render();
        }

        private String keyTypeOf(byte[] blob) {
            try {
                int len = ((blob[0] & 0xFF) << 24) | ((blob[1] & 0xFF) << 16)
                        | ((blob[2] & 0xFF) << 8) | (blob[3] & 0xFF);
                return new String(blob, 4, len, StandardCharsets.UTF_8);
            } catch (Exception e) {
                return "ssh-key";
            }
        }

        // ---------------- Known hosts ----------------

        private File knownHostsFile() {
            return new File(homeDir(this), ".ssh/known_hosts");
        }

        private List<String> knownHostLines() {
            List<String> out = new ArrayList<>();
            String text = readFile(knownHostsFile());
            for (String line : text.split("\n")) {
                if (!line.trim().isEmpty() && !line.trim().startsWith("#"))
                    out.add(line.trim());
            }
            return out;
        }

        private String fingerprintOf(String base64Key) {
            try {
                byte[] raw = Base64.decode(base64Key, Base64.DEFAULT);
                byte[] digest = MessageDigest.getInstance("SHA-256")
                        .digest(raw);
                return "SHA256:" + Base64.encodeToString(digest,
                        Base64.NO_WRAP | Base64.NO_PADDING);
            } catch (Exception e) {
                return "?";
            }
        }

        private void renderKnownHosts() {
            check(content, s(R.string.term_strict_host_key),
                    prefs.getBoolean("strict_host_key", false),
                    new CheckBox.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(
                                android.widget.CompoundButton b, boolean checked) {
                            prefs.edit().putBoolean("strict_host_key", checked)
                                    .apply();
                            log(HubActivity.this, "known-hosts",
                                    "Strict host key " + (checked ? "on" : "off"));
                        }
                    });
            LinearLayout knownActions = new LinearLayout(this);
            knownActions.setOrientation(LinearLayout.HORIZONTAL);
            content.addView(knownActions);
            Button knownImport = button(s(R.string.v14_known_import),
                    false);
            knownImport.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    pickDocument(4106);
                }
            });
            knownActions.addView(knownImport,
                    new LinearLayout.LayoutParams(0, dp(44), 1f));
            Button knownExport = button(s(R.string.v14_known_export),
                    false);
            knownExport.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    pendingExportText = readFile(knownHostsFile());
                    pendingExportName = "known_hosts";
                    createDocument(pendingExportName);
                }
            });
            LinearLayout.LayoutParams kelp =
                    new LinearLayout.LayoutParams(0, dp(44), 1f);
            kelp.setMarginStart(dp(8));
            knownActions.addView(knownExport, kelp);
            searchField();
            List<String> lines = knownHostLines();
            if (listSort == 0) Collections.sort(lines);
            else Collections.sort(lines, Collections.reverseOrder());
            listBar("known", lines, new Runnable() {
                @Override public void run() {
                    List<String> kept = new ArrayList<>();
                    for (String l : knownHostLines())
                        if (!genericSelected.contains(l)) kept.add(l);
                    StringBuilder sb = new StringBuilder();
                    for (String l : kept) sb.append(l).append('\n');
                    writeFile(knownHostsFile(), sb.toString());
                    chmod(knownHostsFile(), 0600);
                    log(HubActivity.this, "known-hosts",
                            "Entries deleted: " + genericSelected.size());
                }
            });
            emptyNote("Hashed entries (|1|…) cannot be turned back "
                    + "into a host name; they can only be viewed by "
                    + "fingerprint or deleted.");
            boolean any = false;
            for (final String line : lines) {
                String[] parts = line.split("\\s+");
                if (parts.length < 3) continue;
                String hostPart = parts[0];
                boolean hashed = hostPart.startsWith("|1|");
                // Marker lines (@cert-authority etc.) shift fields by one.
                int offset = hostPart.startsWith("@") ? 1 : 0;
                if (parts.length < 3 + offset) continue;
                final String hostName = parts[offset];
                String keyType = parts[offset + 1];
                String keyData = parts[offset + 2];
                if (!matches(hostName + " " + keyType)) continue;
                any = true;
                LinearLayout row = card(content);
                if (genericMultiActive("known"))
                    genericCheckBox(row, line);
                String marker = offset == 1 ? parts[0] + " " : "";
                String comment = parts.length > offset + 3
                        ? " · " + parts[offset + 3] : "";
                cardTexts(row, marker + (hashed
                                || hostName.startsWith("|1|")
                                ? "(hashed host)" : hostName),
                        keyType + " · " + s(R.string.term_fingerprint) + " "
                                + fingerprintOf(keyData) + comment);
                cardButton(row, s(R.string.term_edit), false,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                editKnownHost(line);
                            }
                        });
                if (!hostName.startsWith("|1|") && offset == 0) {
                    cardButton(row, "+ " + s(R.string.term_hosts), false,
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    try {
                                        JSONObject h = new JSONObject();
                                        String name = hostName;
                                        int port = 22;
                                        if (name.startsWith("[")
                                                && name.contains("]:")) {
                                            int close = name.indexOf("]:");
                                            try {
                                                port = Integer.parseInt(name
                                                        .substring(close + 2));
                                            } catch (NumberFormatException ignored) { }
                                            name = name.substring(1, close);
                                        }
                                        h.put("label", name);
                                        h.put("host", name);
                                        h.put("port", port);
                                        h.put("username", "");
                                        h.put("auth", "password");
                                        hostEditor(h);
                                    } catch (JSONException ignored) { }
                                }
                            });
                }
                cardButton(row, s(R.string.term_delete), false,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                confirm(hostName, new Runnable() {
                                    @Override public void run() {
                                        List<String> kept = new ArrayList<>();
                                        for (String l : knownHostLines())
                                            if (!l.equals(line)) kept.add(l);
                                        StringBuilder sb = new StringBuilder();
                                        for (String l : kept)
                                            sb.append(l).append('\n');
                                        writeFile(knownHostsFile(),
                                                sb.toString());
                                        log(HubActivity.this, "known-hosts",
                                                "Entry deleted: " + hostName);
                                        render();
                                    }
                                });
                            }
                        });
            }
            if (!any) emptyNote(s(R.string.term_known_hosts_empty));
        }

        // ---------------- Themes ----------------

        private void renderThemes() {
            LinearLayout themeActions = new LinearLayout(this);
            themeActions.setOrientation(LinearLayout.HORIZONTAL);
            content.addView(themeActions);
            Button newTheme = button("+ " + s(R.string.v14_custom_theme),
                    true);
            newTheme.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    themeEditor(null);
                }
            });
            themeActions.addView(newTheme,
                    new LinearLayout.LayoutParams(0, dp(44), 1f));
            Button importTheme = button(s(R.string.v14_theme_import),
                    false);
            importTheme.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    pickDocument(4105);
                }
            });
            LinearLayout.LayoutParams itlp =
                    new LinearLayout.LayoutParams(0, dp(44), 1f);
            itlp.setMarginStart(dp(8));
            themeActions.addView(importTheme, itlp);
            Button favOnly = button(s(R.string.v14_theme_fav_only),
                    themeFavOnly);
            favOnly.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    themeFavOnly = !themeFavOnly;
                    render();
                }
            });
            content.addView(favOnly, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
            searchField();
            Button themeSort = button(listSort == 0
                    ? s(R.string.term_sort_name) + " A-Z"
                    : s(R.string.term_sort_name) + " Z-A", false);
            themeSort.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    listSort = (listSort + 1) % 2;
                    render();
                }
            });
            content.addView(themeSort, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
            String favorites = prefs.getString("favorite_themes", "");
            String current = currentScheme(this).name;
            List<TerminalThemes.Scheme> schemes =
                    new ArrayList<>(TerminalV14.allSchemes(this));
            Collections.sort(schemes,
                    new Comparator<TerminalThemes.Scheme>() {
                        @Override public int compare(
                                TerminalThemes.Scheme a,
                                TerminalThemes.Scheme b) {
                            return listSort == 0
                                    ? a.name.compareToIgnoreCase(b.name)
                                    : b.name.compareToIgnoreCase(a.name);
                        }
                    });
            for (final TerminalThemes.Scheme sc : schemes) {
                if (!matches(sc.name)) continue;
                boolean isFav = ("," + favorites + ",")
                        .contains("," + sc.name + ",");
                if (themeFavOnly && !isFav) continue;
                final boolean fav = ("," + favorites + ",")
                        .contains("," + sc.name + ",");
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setBackground(pill(sc.bg, 10));
                row.setPadding(dp(12), dp(10), dp(12), dp(10));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, dp(4), 0, dp(4));
                content.addView(row, lp);

                LinearLayout head = new LinearLayout(this);
                head.setOrientation(LinearLayout.HORIZONTAL);
                head.setGravity(Gravity.CENTER_VERTICAL);
                TextView name = Ui.ellipsize(text(sc.name
                                + (sc.name.equals(current) ? "   ✓" : ""),
                        15f, sc.fg, true), 1);
                head.addView(name, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                Button favBtn = button(fav ? "★" : "☆", false);
                favBtn.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        String favs = prefs.getString("favorite_themes", "");
                        List<String> list = new ArrayList<>();
                        for (String f : favs.split(","))
                            if (!f.isEmpty()) list.add(f);
                        if (list.contains(sc.name)) list.remove(sc.name);
                        else list.add(sc.name);
                        StringBuilder sb = new StringBuilder();
                        for (String f : list) {
                            if (sb.length() > 0) sb.append(',');
                            sb.append(f);
                        }
                        prefs.edit().putString("favorite_themes", sb.toString())
                                .apply();
                        render();
                    }
                });
                LinearLayout.LayoutParams favLp =
                        new LinearLayout.LayoutParams(dp(48), dp(48));
                favLp.setMarginStart(dp(8));
                head.addView(favBtn, favLp);
                row.addView(head);

                TextView preview = text(
                        "$ ssh user@host\nWelcome to MDAuto terminal 0123",
                        12f, sc.fg, false);
                preview.setTypeface(Typeface.MONOSPACE);
                preview.setPadding(0, dp(6), 0, dp(6));
                row.addView(preview);

                Ui.Flow dots = new Ui.Flow(this, 32);
                for (int color : sc.ansi) {
                    View dot = new View(this);
                    GradientDrawable circle = new GradientDrawable();
                    circle.setShape(GradientDrawable.OVAL);
                    circle.setColor(color);
                    dot.setBackground(circle);
                    LinearLayout.LayoutParams dlp =
                            new LinearLayout.LayoutParams(dp(14), dp(14));
                    dlp.setMarginEnd(dp(4));
                    dots.addView(dot, dlp);
                }
                row.addView(dots);
                LinearLayout themeRowActions = new LinearLayout(this);
                themeRowActions.setOrientation(LinearLayout.HORIZONTAL);
                Button exportTheme = button(s(R.string.v14_theme_export),
                        false);
                exportTheme.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        pendingExportText = TerminalV14
                                .schemeToJson(sc).toString();
                        pendingExportName = sc.name.replaceAll(
                                "[^A-Za-z0-9]+", "_") + ".json";
                        createDocument(pendingExportName);
                    }
                });
                themeRowActions.addView(exportTheme,
                        new LinearLayout.LayoutParams(0, dp(40), 1f));
                boolean isCustom = findById(loadArray(this,
                        "custom_themes"), sc.name) != null
                        || customThemeByName(sc.name) != null;
                if (isCustom) {
                    Button editTheme = button(s(R.string.term_edit),
                            false);
                    editTheme.setOnClickListener(
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    themeEditor(sc);
                                }
                            });
                    LinearLayout.LayoutParams etlp =
                            new LinearLayout.LayoutParams(0, dp(40), 1f);
                    etlp.setMarginStart(dp(8));
                    themeRowActions.addView(editTheme, etlp);
                    Button deleteTheme = button(s(R.string.term_delete),
                            false);
                    deleteTheme.setOnClickListener(
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    confirm(sc.name, new Runnable() {
                                        @Override public void run() {
                                            JSONArray customs = loadArray(
                                                    HubActivity.this,
                                                    "custom_themes");
                                            JSONArray kept =
                                                    new JSONArray();
                                            for (int i = 0;
                                                 i < customs.length();
                                                 i++) {
                                                JSONObject o = customs
                                                        .optJSONObject(i);
                                                if (o != null
                                                        && !sc.name.equals(
                                                        o.optString(
                                                                "name")))
                                                    kept.put(o);
                                            }
                                            saveArray(HubActivity.this,
                                                    "custom_themes", kept);
                                            render();
                                        }
                                    });
                                }
                            });
                    LinearLayout.LayoutParams dtlp =
                            new LinearLayout.LayoutParams(0, dp(40), 1f);
                    dtlp.setMarginStart(dp(8));
                    themeRowActions.addView(deleteTheme, dtlp);
                }
                row.addView(themeRowActions);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        prefs.edit().putString("theme_id", sc.name).apply();
                        log(HubActivity.this, "themes",
                                "Theme applied: " + sc.name);
                        toast(s(R.string.term_theme_applied) + ": " + sc.name);
                        render();
                    }
                });
            }
        }

        // ---------------- Settings (9 categories) ----------------

        private void settingCheck(String label, final String key,
                                  boolean def) {
            check(content, label, prefs.getBoolean(key, def),
                    new CheckBox.OnCheckedChangeListener() {
                        @Override public void onCheckedChanged(
                                android.widget.CompoundButton b, boolean checked) {
                            prefs.edit().putBoolean(key, checked).apply();
                            log(HubActivity.this, "settings",
                                    key + "=" + checked);
                        }
                    });
        }

        private void settingChoice(String label, final String key,
                                   final String[] values, String def) {
            sectionTitle(content, label);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            HorizontalScrollView scroll = new HorizontalScrollView(this);
            scroll.setHorizontalScrollBarEnabled(false);
            scroll.addView(row);
            content.addView(scroll);
            String current = prefs.getString(key, def);
            for (final String value : values) {
                Button b = button(value, value.equals(current));
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        prefs.edit().putString(key, value).apply();
                        log(HubActivity.this, "settings", key + "=" + value);
                        render();
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
                lp.setMarginEnd(dp(8));
                row.addView(b, lp);
            }
        }

        private void settingNumber(String label, final String key, int def,
                                   int min, int max) {
            final TextView valueLabel = text(label + ": "
                    + prefs.getInt(key, def), 14f, scheme.text(), false);
            valueLabel.setPadding(0, dp(10), 0, 0);
            content.addView(valueLabel);
            SeekBar bar = new SeekBar(this);
            bar.setMax(max - min);
            bar.setProgress(Math.max(0, Math.min(max - min,
                    prefs.getInt(key, def) - min)));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar sb,
                                                        int progress,
                                                        boolean fromUser) {
                    int value = min + progress;
                    valueLabel.setText(label + ": " + value);
                    if (fromUser)
                        prefs.edit().putInt(key, value).apply();
                }
                @Override public void onStartTrackingTouch(SeekBar sb) { }
                @Override public void onStopTrackingTouch(SeekBar sb) {
                    log(HubActivity.this, "settings",
                            key + "=" + prefs.getInt(key, def));
                }
            });
            content.addView(bar);
        }

        private void unsupportedNote(String label) {
            TextView t = text(label + " — "
                    + s(R.string.term_unsupported_note), 13f,
                    scheme.subText(), false);
            t.setPadding(0, dp(8), 0, 0);
            content.addView(t);
        }

        private void renderSettings() {
            searchField();
            // Terminal
            sectionTitle(content, s(R.string.term_settings_terminal));
            settingChoice(s(R.string.term_terminal_type), "term_type",
                    new String[]{"xterm-256color", "xterm", "screen-256color",
                            "tmux-256color", "linux", "vt100"},
                    "xterm-256color");
            settingNumber(s(R.string.term_scrollback), "scrollback_rows",
                    2000, 100, 20000);
            settingChoice(s(R.string.term_encoding), "term_locale",
                    new String[]{"en_US.UTF-8", "fa_IR.UTF-8", "C.UTF-8",
                            "ar_EG.UTF-8", "ru_RU.UTF-8"},
                    "en_US.UTF-8");
            settingCheck(s(R.string.term_autocomplete), "autocomplete", true);
            settingCheck(s(R.string.term_pinch_zoom), "pinch_zoom", true);
            settingCheck(s(R.string.term_keep_screen_on), "keep_screen_on",
                    false);
            settingCheck("Experimental keyboard (char-based input)",
                    "char_based_input", false);
            settingCheck("Back button sends Escape", "back_escape", false);

            // Appearance
            sectionTitle(content, s(R.string.term_settings_appearance));
            Button themes = button(s(R.string.term_themes) + ": "
                    + currentScheme(this).name, false);
            themes.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    section = "themes";
                    render();
                }
            });
            content.addView(themes, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            sectionTitle(content, s(R.string.term_font_family));
            final String[][] fonts = {
                    {"System monospace", ""},
                    {"JetBrains Mono", "fonts/JetBrainsMono-Variable.ttf"},
                    {"Noto Sans Mono", "fonts/NotoSansMono-Variable.ttf"},
                    {"Cascadia Code", "fonts/CascadiaCode.ttf"},
                    {"Fira Code", "fonts/FiraCode.ttf"},
                    {"IBM Plex Mono", "fonts/IBMPlexMono.ttf"},
                    {"Source Code Pro", "fonts/SourceCodePro.ttf"},
                    {"Roboto Mono", "fonts/RobotoMono.ttf"},
                    {"Inconsolata", "fonts/Inconsolata.ttf"},
                    {"Vazirmatn", "fonts/Vazirmatn-Variable.ttf"},
                    {"Noto Sans", "fonts/NotoSans-Variable.ttf"},
                    {"Noto Naskh Arabic", "fonts/NotoNaskhArabic-Variable.ttf"},
                    {"System serif", "serif"},
                    {"System sans", "sans"}};
            String currentFont = prefs.getString("font_asset", "");
            LinearLayout fontRow = new LinearLayout(this);
            fontRow.setOrientation(LinearLayout.HORIZONTAL);
            HorizontalScrollView fontScroll = new HorizontalScrollView(this);
            fontScroll.setHorizontalScrollBarEnabled(false);
            fontScroll.addView(fontRow);
            content.addView(fontScroll);
            for (final String[] font : fonts) {
                Button b = button(font[0], font[1].equals(currentFont));
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        prefs.edit().putString("font_asset", font[1]).apply();
                        log(HubActivity.this, "settings",
                                "font=" + font[0]);
                        render();
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
                lp.setMarginEnd(dp(8));
                fontRow.addView(b, lp);
            }
            TextView fontPreview = text(
                    "AaBbCc 0123 {}[]() -> != ==  ssh user@host",
                    14f, scheme.text(), false);
            try {
                if (currentFont.startsWith("fonts/"))
                    fontPreview.setTypeface(
                            android.graphics.Typeface.createFromAsset(
                                    getAssets(), currentFont));
                else
                    fontPreview.setTypeface(Typeface.MONOSPACE);
            } catch (Exception ignored) {
                fontPreview.setTypeface(Typeface.MONOSPACE);
            }
            fontPreview.setPadding(0, dp(6), 0, dp(6));
            content.addView(fontPreview);
            final TextView sizeLabel = text(s(R.string.term_font_size) + ": "
                    + (int) prefs.getFloat("font_size_px", 36f) + "px",
                    14f, scheme.text(), false);
            sizeLabel.setPadding(0, dp(10), 0, 0);
            content.addView(sizeLabel);
            SeekBar sizeBar = new SeekBar(this);
            sizeBar.setMax(84);
            sizeBar.setProgress((int) prefs.getFloat("font_size_px", 36f) - 12);
            sizeBar.setOnSeekBarChangeListener(
                    new SeekBar.OnSeekBarChangeListener() {
                        @Override public void onProgressChanged(SeekBar sb,
                                                                int progress,
                                                                boolean fromUser) {
                            int px = 12 + progress;
                            sizeLabel.setText(s(R.string.term_font_size)
                                    + ": " + px + "px");
                            if (fromUser)
                                prefs.edit().putFloat("font_size_px", px)
                                        .apply();
                        }
                        @Override public void onStartTrackingTouch(SeekBar sb) { }
                        @Override public void onStopTrackingTouch(SeekBar sb) { }
                    });
            content.addView(sizeBar);
            sectionTitle(content, s(R.string.term_cursor_style));
            LinearLayout cursorRow = new LinearLayout(this);
            cursorRow.setOrientation(LinearLayout.HORIZONTAL);
            content.addView(cursorRow);
            String[] cursorNames = {"Block", "Underline", "Bar"};
            for (int i = 0; i < cursorNames.length; i++) {
                final int value = i;
                Button b = button(cursorNames[i],
                        prefs.getInt("cursor_style", 0) == i);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        prefs.edit().putInt("cursor_style", value).apply();
                        render();
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
                lp.setMarginEnd(dp(8));
                cursorRow.addView(b, lp);
            }
            settingCheck(s(R.string.term_cursor_blink), "cursor_blink", true);
            settingNumber(s(R.string.term_cursor_speed), "cursor_speed",
                    125, 10, 500);
            settingCheck(s(R.string.v14_swipe_cursor), "swipe_cursor",
                    true);

            // Keyboard
            sectionTitle(content, s(R.string.term_settings_keyboard));
            settingCheck(s(R.string.term_extra_keys_bar), "extra_keys", true);
            settingChoice(s(R.string.term_ctrl_alt_behavior), "ctrl_alt_mode",
                    new String[]{s(R.string.term_ctrl_alt_oneshot),
                            s(R.string.term_ctrl_alt_lock)},
                    s(R.string.term_ctrl_alt_oneshot));
            sectionTitle(content, s(R.string.term_bell));
            String[] bellValues = {"off", "sound", "vibrate", "both"};
            String[] bellLabels = {s(R.string.term_bell_off),
                    s(R.string.term_bell_sound), s(R.string.term_bell_vibrate),
                    s(R.string.term_bell_both)};
            String bellCurrent = prefs.getString("bell_mode",
                    prefs.getBoolean("bell", true) ? "sound" : "off");
            LinearLayout bellRow = new LinearLayout(this);
            bellRow.setOrientation(LinearLayout.HORIZONTAL);
            HorizontalScrollView bellScroll = new HorizontalScrollView(this);
            bellScroll.setHorizontalScrollBarEnabled(false);
            bellScroll.addView(bellRow);
            content.addView(bellScroll);
            for (int i = 0; i < bellValues.length; i++) {
                final String value = bellValues[i];
                Button b = button(bellLabels[i], value.equals(bellCurrent));
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        prefs.edit().putString("bell_mode", value)
                                .putBoolean("bell", !"off".equals(value))
                                .apply();
                        render();
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
                lp.setMarginEnd(dp(8));
                bellRow.addView(b, lp);
            }
            Button customize = button(s(R.string.term_extra_keys_customize),
                    false);
            customize.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { customKeysDialog(); }
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
            clp.setMargins(0, dp(8), 0, 0);
            content.addView(customize, clp);
            String[] actionValues = {"none", "font_up", "font_down",
                    "toggle_keys", "paste", "autocomplete", "new_session"};
            String[] actionLabels = {s(R.string.v14_act_none),
                    s(R.string.v14_act_font_up),
                    s(R.string.v14_act_font_down),
                    s(R.string.v14_act_toggle_keys),
                    s(R.string.v14_act_paste),
                    s(R.string.v14_act_autocomplete),
                    s(R.string.v14_act_new_session)};
            actionChoice(s(R.string.v14_volume_up), "volume_up_action",
                    actionValues, actionLabels, "none");
            actionChoice(s(R.string.v14_volume_down),
                    "volume_down_action", actionValues, actionLabels,
                    "none");
            actionChoice(s(R.string.v14_shake), "shake_action",
                    actionValues, actionLabels, "none");

            // Connection
            sectionTitle(content, s(R.string.term_settings_connection));
            settingNumber(s(R.string.term_keepalive_interval),
                    "keepalive_interval", 60, 0, 600);
            settingNumber(s(R.string.term_keepalive_count),
                    "keepalive_count", 1, 1, 30);
            settingNumber(s(R.string.term_connect_timeout),
                    "connect_timeout", 15, 1, 120);
            settingCheck(s(R.string.term_compression), "compression", false);
            settingCheck(s(R.string.term_agent_forwarding),
                    "agent_forwarding", false);
            settingCheck(s(R.string.term_strict_host_key),
                    "strict_host_key", false);
            settingCheck("Post-quantum KEX (when probed present)",
                    "pqc_enabled", false);
            Button pqcProbe = button("Probe OpenSSH KEX algorithms",
                    false);
            pqcProbe.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    TerminalV15.probePqc(HubActivity.this,
                            new TerminalV15.TextCallback() {
                                @Override public void onText(String t) {
                                    toast(t);
                                    render();
                                }
                            });
                }
            });
            content.addView(pqcProbe, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            settingCheck("Allow OS detection when I tap it on a host",
                    "detect_os_consent", true);
            settingCheck(s(R.string.v15_boot_forwards),
                    "boot_forwards", false);
            Button agentButton = button(s(R.string.v15_agent)
                    + (TerminalV15.agentSocket(this).isEmpty()
                    ? "" : " ✓"), false);
            agentButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    agentDialog();
                }
            });
            content.addView(agentButton, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            unsupportedNote(s(R.string.v14_unsupported_yubikey));
            TextView historyNote = text("Shell-history import is not "
                    + "offered (privacy). SSH certificates are in the "
                    + "keychain.", 12f, scheme.subText(), false);
            content.addView(historyNote);

            // SFTP
            sectionTitle(content, s(R.string.term_settings_sftp));
            final EditText downloadDir = field(content,
                    s(R.string.term_sftp_download_dir),
                    prefs.getString("sftp_download_dir",
                            new File(homeDir(this), "Downloads")
                                    .getAbsolutePath()));
            Button saveDir = button(s(R.string.term_save), false);
            saveDir.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    prefs.edit().putString("sftp_download_dir",
                            downloadDir.getText().toString().trim()).apply();
                    toast(s(R.string.term_save));
                }
            });
            content.addView(saveDir, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
            Button viewPrivate = button(s(R.string.v14_private_view),
                    false);
            viewPrivate.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    privateDataDialog();
                }
            });
            content.addView(viewPrivate, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
            Button clearPrivate = button(s(R.string.term_sftp_clear_private),
                    false);
            clearPrivate.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    File dir = new File(getFilesDir(), "sftp_private");
                    deleteRecursive(dir);
                    log(HubActivity.this, "sftp", "Private data cleared");
                    toast(s(R.string.term_done));
                }
            });
            content.addView(clearPrivate, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));

            // Notifications
            sectionTitle(content, s(R.string.term_settings_notifications));
            settingCheck(s(R.string.v14_session_notification),
                    "session_notification", true);
            settingCheck(s(R.string.v14_dynamic_shortcuts),
                    "dynamic_shortcuts", true);
            Button notif = button(s(R.string.term_settings_notifications),
                    false);
            notif.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    try {
                        Intent i = new Intent(
                                Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                        i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                        startActivity(i);
                    } catch (Exception e) {
                        toast(String.valueOf(e.getMessage()));
                    }
                }
            });
            content.addView(notif, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));

            // Security
            sectionTitle(content, s(R.string.term_settings_security));
            settingCheck(s(R.string.term_app_lock), "app_lock", false);
            Button pinButton = button(s(R.string.v14_pin_set)
                    + (TerminalV14.hasPin(this) ? " ✓" : ""), false);
            pinButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { pinDialog(); }
            });
            content.addView(pinButton, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            Button patternButton = button(s(R.string.v15_pattern_lock)
                    + (TerminalV15.hasPattern(this) ? " ✓" : ""), false);
            patternButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (TerminalV15.hasPattern(HubActivity.this)) {
                        new AlertDialog.Builder(HubActivity.this)
                                .setTitle(s(R.string.v15_pattern_lock))
                                .setItems(new String[]{"Change pattern",
                                                "Remove pattern"},
                                        new DialogInterface
                                                .OnClickListener() {
                                            @Override public void onClick(
                                                    DialogInterface d,
                                                    int which) {
                                                if (which == 0) {
                                                    TerminalV15
                                                            .showPatternDialog(
                                                                    HubActivity.this,
                                                                    true,
                                                                    new Runnable() {
                                                                        @Override public void run() {
                                                                            render();
                                                                        }
                                                                    });
                                                } else {
                                                    TerminalV15.setPattern(
                                                            HubActivity.this,
                                                            "");
                                                    render();
                                                }
                                            }
                                        })
                                .show();
                    } else {
                        TerminalV15.showPatternDialog(HubActivity.this,
                                true, new Runnable() {
                                    @Override public void run() {
                                        render();
                                    }
                                });
                    }
                }
            });
            content.addView(patternButton,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            settingChoice("Auto-lock after (minutes, 0 = never)",
                    "auto_lock_min",
                    new String[]{"0", "1", "5", "15"}, "0");
            Button hotkeysButton = button(s(R.string.v15_hotkeys),
                    false);
            hotkeysButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    hotkeysDialog();
                }
            });
            content.addView(hotkeysButton, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            settingCheck("Allow screenshots & screen recording",
                    "allow_screenshots", true);
            settingNumber(s(R.string.v14_screenshot_timer),
                    "screenshot_timer_min", 0, 0, 120);
            unsupportedNote(s(R.string.v14_unsupported_cloud));
            unsupportedNote(s(R.string.v14_unsupported_team));
            TextView diagNote = text(
                    s(R.string.v15_no_diagnostics_sent) + ". "
                            + s(R.string.v15_password_never_stored) + ".",
                    12f, scheme.subText(), false);
            diagNote.setPadding(0, dp(8), 0, dp(8));
            content.addView(diagNote);
            Button helpButton = button(s(R.string.v15_help_feedback),
                    false);
            helpButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    TerminalV15.showHelp(HubActivity.this);
                }
            });
            content.addView(helpButton, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            Button guideButton = button(s(R.string.v15_onboarding),
                    false);
            guideButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    TerminalV15.showOnboarding(HubActivity.this, null);
                }
            });
            content.addView(guideButton, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            Button diagButton = button(s(R.string.v15_diagnostics),
                    false);
            diagButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    TerminalV15.showDiagnostics(HubActivity.this);
                }
            });
            content.addView(diagButton, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            Button clearLogs = button(s(R.string.term_clear_logs), false);
            clearLogs.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    prefs.edit().remove("session_log").apply();
                    toast(s(R.string.term_done));
                }
            });
            content.addView(clearLogs, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
            Button clearKeys = button(s(R.string.term_clear_keys), false);
            clearKeys.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    confirm(s(R.string.term_clear_keys), new Runnable() {
                        @Override public void run() {
                            saveArray(HubActivity.this, "identities",
                                    new JSONArray());
                            deleteRecursive(keysDir(HubActivity.this));
                            log(HubActivity.this, "keychain",
                                    "All identities deleted");
                            render();
                        }
                    });
                }
            });
            content.addView(clearKeys, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));

            // Logs
            sectionTitle(content, s(R.string.term_settings_logs));
            settingCheck(s(R.string.term_logs_enable), "logs_enabled", true);
            settingCheck(s(R.string.v14_logs_encrypt), "logs_encrypt",
                    false);
            settingNumber(s(R.string.term_logs_max_lines), "logs_max_lines",
                    500, 50, 5000);
            Button export = button(s(R.string.term_logs_export), false);
            export.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { exportLogs(); }
            });
            content.addView(export, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));

            // Data (export/import) + appearance extras
            sectionTitle(content, s(R.string.v14_data));
            Button exportData = button(s(R.string.v14_export_data), false);
            exportData.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    exportDataDialog();
                }
            });
            content.addView(exportData, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            Button importData = button(s(R.string.v14_import_data), false);
            importData.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    pickDocument(4103);
                }
            });
            content.addView(importData, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            Button sshConfig = button(s(R.string.v14_ssh_config_import),
                    false);
            sshConfig.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sshConfigDialog();
                }
            });
            content.addView(sshConfig, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            settingCheck(s(R.string.v14_theme_auto), "theme_auto_system",
                    false);

            // About
            sectionTitle(content, s(R.string.term_settings_about));
            TextView about = text(s(R.string.term_about_text) + "\n\n"
                    + "MDAuto 15.0 · "
                    + TerminalV14.allSchemes(this).size()
                    + " themes", 13f, scheme.subText(), false);
            content.addView(about);
            Button licenses = button(s(R.string.term_licenses), false);
            licenses.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    LinearLayout form = form();
                    TextView t = text(
                            "Termux terminal-emulator / terminal-view"
                                    + " — Apache License 2.0\n"
                                    + "JSch (mwiede fork) — BSD-style license\n"
                                    + "JetBrains Mono, Noto Sans Mono,"
                                    + " Cascadia Code, Fira Code,"
                                    + " IBM Plex Mono, Source Code Pro,"
                                    + " Roboto Mono, Inconsolata,"
                                    + " Vazirmatn, Noto Sans,"
                                    + " Noto Naskh Arabic"
                                    + " — SIL Open Font License 1.1\n"
                                    + "OpenSSH / Mosh / Telnet run inside the"
                                    + " embedded Termux bootstrap (their own"
                                    + " licenses apply).",
                            13f, scheme.text(), false);
                    form.addView(t);
                    formDialog(s(R.string.term_licenses), form,
                            s(R.string.term_done), null);
                }
            });
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
            alp.setMargins(0, dp(8), 0, dp(12));
            content.addView(licenses, alp);
        }

        /** Configurable hotkeys (H7): mode + per-action key. */
        private void hotkeysDialog() {
            LinearLayout form = form();
            sectionTitle(form, "Mode");
            List<String> modes = new ArrayList<>();
            modes.add("Ctrl + key");
            modes.add("Ctrl + Shift + key");
            final Spinner modeSpinner = spinner(form, modes,
                    "ctrl_shift".equals(prefs.getString("hotkey_mode",
                            "ctrl")) ? 1 : 0);
            for (int i = 0; i < TerminalV15.HOTKEY_ACTIONS.length; i++) {
                final String action = TerminalV15.HOTKEY_ACTIONS[i];
                Button b = button(TerminalV15.HOTKEY_LABELS[i] + ": Ctrl+"
                        + TerminalV15.keyName(TerminalV15.hotkeyCode(
                        this, action)), false);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        final List<String> names = new ArrayList<>();
                        final List<Integer> codes = new ArrayList<>();
                        for (int c = android.view.KeyEvent.KEYCODE_A;
                             c <= android.view.KeyEvent.KEYCODE_Z; c++) {
                            names.add(TerminalV15.keyName(c));
                            codes.add(c);
                        }
                        int[] extra = {
                                android.view.KeyEvent.KEYCODE_PAGE_UP,
                                android.view.KeyEvent.KEYCODE_PAGE_DOWN,
                                android.view.KeyEvent.KEYCODE_TAB,
                                android.view.KeyEvent.KEYCODE_SPACE};
                        for (int c : extra) {
                            names.add(TerminalV15.keyName(c));
                            codes.add(c);
                        }
                        new AlertDialog.Builder(HubActivity.this)
                                .setTitle(action)
                                .setItems(names.toArray(new String[0]),
                                        new DialogInterface
                                                .OnClickListener() {
                                            @Override public void onClick(
                                                    DialogInterface d,
                                                    int which) {
                                                prefs.edit().putInt(
                                                        "hotkey_" + action,
                                                        codes.get(which))
                                                        .apply();
                                                toast(names.get(which));
                                            }
                                        })
                                .show();
                    }
                });
                LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                dp(44));
                lp.setMargins(0, dp(3), 0, dp(3));
                form.addView(b, lp);
            }
            Button restore = button("Restore defaults", false);
            restore.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    SharedPreferences.Editor editor = prefs.edit();
                    for (String action : TerminalV15.HOTKEY_ACTIONS)
                        editor.remove("hotkey_" + action);
                    editor.remove("hotkey_mode").apply();
                    toast(s(R.string.term_done));
                }
            });
            form.addView(restore, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
            formDialog(s(R.string.v15_hotkeys), form,
                    s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int w) {
                            prefs.edit().putString("hotkey_mode",
                                    modeSpinner.getSelectedItemPosition()
                                            == 1 ? "ctrl_shift" : "ctrl")
                                    .apply();
                            render();
                        }
                    });
        }

        /** Internal ssh-agent panel (K8). */
        private void agentDialog() {
            LinearLayout form = form();
            final TextView status = text(TerminalV15.agentSocket(this)
                    .isEmpty() ? "Agent is not running"
                    : "Agent running\n" + TerminalV15.agentSocket(this),
                    13f, scheme.text(), false);
            form.addView(status);
            TextView warn = text("Keys stay in agent memory only, "
                    + "with a lifetime. Agent forwarding lets a remote "
                    + "host use your agent while connected — enable it "
                    + "only for hosts you trust.", 12f, scheme.subText(),
                    false);
            form.addView(warn);
            String[] labels = {"Start agent", "List keys",
                    "Remove all keys", "Stop agent"};
            for (int i = 0; i < labels.length; i++) {
                final int which = i;
                Button b = button(labels[i], false);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        TerminalV15.TextCallback cb =
                                new TerminalV15.TextCallback() {
                                    @Override public void onText(
                                            String t) {
                                        status.setText(t);
                                        toast(t);
                                    }
                                };
                        if (which == 0)
                            TerminalV15.startAgent(HubActivity.this, cb);
                        else if (which == 1)
                            TerminalV15.agentList(HubActivity.this, cb);
                        else if (which == 2)
                            TerminalV15.agentClear(HubActivity.this, cb);
                        else
                            TerminalV15.agentStop(HubActivity.this, cb);
                    }
                });
                LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                dp(44));
                lp.setMargins(0, dp(3), 0, dp(3));
                form.addView(b, lp);
            }
            sectionTitle(form, "Add identity key (asks passphrase "
                    + "in terminal, 60 min lifetime)");
            JSONArray identities = loadArray(this, "identities");
            for (int i = 0; i < identities.length(); i++) {
                final JSONObject idn = identities.optJSONObject(i);
                if (idn == null) continue;
                Button b = button(idn.optString("label"), false);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        finishWithCommand("ssh-agent",
                                TerminalV15.agentAddCommand(
                                        HubActivity.this,
                                        identityKeyFile(HubActivity.this,
                                                idn.optString("id")),
                                        60),
                                true, "");
                    }
                });
                LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                dp(44));
                lp.setMargins(0, dp(3), 0, dp(3));
                form.addView(b, lp);
            }
            formDialog(s(R.string.v15_agent), form,
                    s(R.string.term_done), null);
        }

        private void deleteRecursive(File f) {
            if (f == null || !f.exists()) return;
            if (f.isDirectory()) {
                File[] children = f.listFiles();
                if (children != null)
                    for (File child : children) deleteRecursive(child);
            }
            f.delete();
        }

        private void customKeysDialog() {
            LinearLayout form = form();
            JSONArray keys = loadArray(this, "custom_keys");
            for (int i = 0; i < keys.length(); i++) {
                final JSONObject k = keys.optJSONObject(i);
                if (k == null) continue;
                LinearLayout row = card(form);
                cardTexts(row, k.optString("label"), k.optString("text"));
                final int keyIndex = i;
                cardButton(row, "↑", false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        moveCustomKey(keyIndex, -1);
                    }
                });
                cardButton(row, "↓", false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        moveCustomKey(keyIndex, 1);
                    }
                });
                cardButton(row, s(R.string.term_delete), false,
                        new View.OnClickListener() {
                            @Override public void onClick(View v) {
                                JSONArray all = loadArray(HubActivity.this,
                                        "custom_keys");
                                for (int j = 0; j < all.length(); j++) {
                                    JSONObject o = all.optJSONObject(j);
                                    if (o != null && k.optString("label")
                                            .equals(o.optString("label"))
                                            && k.optString("text")
                                            .equals(o.optString("text"))) {
                                        all.remove(j);
                                        break;
                                    }
                                }
                                saveArray(HubActivity.this, "custom_keys", all);
                                toast(s(R.string.term_done));
                            }
                        });
            }
            sectionTitle(form, s(R.string.term_custom_key_add));
            final EditText label = field(form,
                    s(R.string.term_custom_key_label), "");
            final EditText textField = field(form,
                    s(R.string.term_custom_key_text), "");
            formDialog(s(R.string.term_extra_keys_customize), form,
                    s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            String lbl = label.getText().toString().trim();
                            String txt = textField.getText().toString();
                            if (lbl.isEmpty() || txt.isEmpty()) return;
                            try {
                                JSONObject e = new JSONObject();
                                e.put("label", lbl);
                                e.put("text", txt);
                                JSONArray all = loadArray(HubActivity.this,
                                        "custom_keys");
                                all.put(e);
                                saveArray(HubActivity.this, "custom_keys", all);
                                log(HubActivity.this, "keyboard",
                                        "Custom key added: " + lbl);
                                toast(s(R.string.term_done));
                            } catch (JSONException ignored) { }
                        }
                    });
        }

        private void exportLogs() {
            String logText = readLog(this);
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_SUBJECT, "MDAuto terminal logs");
            share.putExtra(Intent.EXTRA_TEXT, logText);
            try {
                startActivity(Intent.createChooser(share,
                        s(R.string.term_logs_export)));
            } catch (Exception e) {
                copyText("terminal-log", logText);
            }
        }

        // ---------------- v14: data, config, themes, security --------

        private void pickDocument(int requestCode) {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("*/*");
            try {
                startActivityForResult(pick, requestCode);
            } catch (Exception e) {
                toast(String.valueOf(e.getMessage()));
            }
        }

        private void createDocument(String name) {
            Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            create.addCategory(Intent.CATEGORY_OPENABLE);
            create.setType("application/json");
            create.putExtra(Intent.EXTRA_TITLE, name);
            try {
                startActivityForResult(create, 4102);
            } catch (Exception e) {
                // Fall back to sharing the text.
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_SUBJECT, name);
                share.putExtra(Intent.EXTRA_TEXT, pendingExportText);
                try {
                    startActivity(Intent.createChooser(share, name));
                } catch (Exception ignored) {
                    copyText(name, pendingExportText);
                }
            }
        }

        private String readUriText(Uri uri) throws Exception {
            InputStream in = getContentResolver().openInputStream(uri);
            if (in == null) throw new Exception("no stream");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }

        private void exportDataDialog() {
            LinearLayout form = form();
            TextView desc = text(s(R.string.v14_export_desc), 13f,
                    scheme.subText(), false);
            form.addView(desc);
            final CheckBox includeKeys = check(form,
                    s(R.string.v14_include_keys), false, null);
            final EditText passphrase = field(form,
                    s(R.string.v14_bundle_passphrase), "");
            passphrase.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            formDialog(s(R.string.v14_export_data), form,
                    s(R.string.term_export),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int w) {
                            try {
                                JSONObject bundle = TerminalV14
                                        .buildBundle(HubActivity.this,
                                                includeKeys.isChecked(),
                                                passphrase.getText()
                                                        .toString());
                                pendingExportText = bundle.toString(2);
                                pendingExportName =
                                        "mdauto-terminal.json";
                                createDocument(pendingExportName);
                            } catch (Exception e) {
                                toast(String.valueOf(e.getMessage()));
                            }
                        }
                    });
        }

        private void importBundleDialog(final String text) {
            final JSONObject bundle;
            try {
                bundle = new JSONObject(text);
            } catch (JSONException e) {
                toast(String.valueOf(e.getMessage()));
                return;
            }
            if (!TerminalV14.isBundle(bundle)) {
                toast(s(R.string.term_required_fields));
                return;
            }
            LinearLayout form = form();
            TextView summary = text(TerminalV14.bundleSummary(this,
                    bundle), 13f, scheme.text(), false);
            summary.setTypeface(Typeface.MONOSPACE);
            form.addView(summary);
            final CheckBox replace = check(form,
                    s(R.string.v14_import_replace), false, null);
            TextView mergeNote = text(s(R.string.v14_import_merge), 12f,
                    scheme.subText(), false);
            form.addView(mergeNote);
            final EditText passphrase = field(form,
                    s(R.string.v14_bundle_passphrase), "");
            passphrase.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            formDialog(s(R.string.v14_import_data), form,
                    s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int w) {
                            try {
                                String report = TerminalV14.applyBundle(
                                        HubActivity.this, bundle,
                                        replace.isChecked(),
                                        passphrase.getText().toString());
                                TerminalV14.refreshHostShortcuts(
                                        HubActivity.this);
                                toast(s(R.string.v14_import_done)
                                        + " (" + report + ")");
                                render();
                            } catch (Exception e) {
                                toast(String.valueOf(e.getMessage()));
                            }
                        }
                    });
        }

        private void sshConfigDialog() {
            String[] items = {s(R.string.v14_ssh_config_home),
                    s(R.string.v14_ssh_config_file),
                    s(R.string.v14_ssh_config_paste)};
            new AlertDialog.Builder(this)
                    .setTitle(s(R.string.v14_ssh_config_import))
                    .setItems(items, new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int which) {
                            if (which == 0) {
                                File config = new File(homeDir(
                                        HubActivity.this),
                                        ".ssh/config");
                                String text = readFile(config);
                                if (text.trim().isEmpty())
                                    toast("~/.ssh/config — 0");
                                else
                                    sshConfigPreview(TerminalV14
                                            .parseSshConfig(text));
                            } else if (which == 1) {
                                pickDocument(4104);
                            } else {
                                LinearLayout form = form();
                                final EditText paste = multiField(form,
                                        s(R.string.v14_ssh_config_paste),
                                        "", 8);
                                formDialog(
                                        s(R.string.v14_ssh_config_import),
                                        form, s(R.string.term_save),
                                        new DialogInterface
                                                .OnClickListener() {
                                            @Override public void onClick(
                                                    DialogInterface dd,
                                                    int w) {
                                                sshConfigPreview(
                                                        TerminalV14
                                                                .parseSshConfig(
                                                                        paste.getText()
                                                                                .toString()));
                                            }
                                        });
                            }
                        }
                    })
                    .show();
        }

        private void sshConfigPreview(final List<JSONObject> parsed) {
            if (parsed.isEmpty()) {
                toast(String.format(s(R.string.v14_hosts_found), 0));
                return;
            }
            LinearLayout form = form();
            TextView count = text(String.format(
                    s(R.string.v14_hosts_found), parsed.size()), 14f,
                    scheme.text(), true);
            form.addView(count);
            final List<CheckBox> boxes = new ArrayList<>();
            for (JSONObject h : parsed) {
                boxes.add(check(form, h.optString("label") + " — "
                                + h.optString("username") + "@"
                                + h.optString("host") + ":"
                                + h.optInt("port", 22),
                        true, null));
            }
            formDialog(s(R.string.v14_ssh_config_import), form,
                    s(R.string.v14_import_hosts),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int w) {
                            JSONArray hosts = loadHostsMigrated(
                                    HubActivity.this);
                            // First pass: add hosts so jump specs can
                            // resolve to ids in the second pass.
                            Map<String, String> byLabel =
                                    new java.util.HashMap<>();
                            for (int i = 0; i < hosts.length(); i++) {
                                JSONObject h = hosts.optJSONObject(i);
                                if (h != null)
                                    byLabel.put(h.optString("label"),
                                            h.optString("id"));
                            }
                            List<JSONObject> added = new ArrayList<>();
                            for (int i = 0; i < parsed.size(); i++) {
                                if (!boxes.get(i).isChecked()) continue;
                                JSONObject h = parsed.get(i);
                                try {
                                    String keyPath = h.optString("key");
                                    if (keyPath.startsWith("$HOME/"))
                                        h.put("key", new File(
                                                homeDir(HubActivity.this),
                                                keyPath.substring(6))
                                                .getAbsolutePath());
                                } catch (JSONException ignored) { }
                                hosts.put(h);
                                added.add(h);
                                byLabel.put(h.optString("label"),
                                        h.optString("id"));
                            }
                            for (JSONObject h : added) {
                                try {
                                    String jumpSpec = h.optString(
                                            "jumpSpec");
                                    if (!jumpSpec.isEmpty()) {
                                        String first = jumpSpec
                                                .split(",")[0].trim();
                                        String alias = first.contains("@")
                                                ? first.substring(
                                                first.indexOf('@') + 1)
                                                : first;
                                        alias = alias.split(":")[0];
                                        String jumpId = byLabel.get(alias);
                                        if (jumpId != null)
                                            h.put("jumpId", jumpId);
                                        h.remove("jumpSpec");
                                    }
                                    String proxyCommand = h.optString(
                                            "proxyCommand");
                                    if (!proxyCommand.isEmpty()) {
                                        // Keep the original command in
                                        // notes; map nc-style proxies.
                                        h.put("notes", h.optString("notes")
                                                + "\nProxyCommand "
                                                + proxyCommand);
                                        h.remove("proxyCommand");
                                    }
                                } catch (JSONException ignored) { }
                            }
                            saveArray(HubActivity.this, "hosts", hosts);
                            TerminalV14.refreshHostShortcuts(
                                    HubActivity.this);
                            log(HubActivity.this, "hosts",
                                    "SSH config import: " + added.size()
                                            + " hosts");
                            toast(String.format(
                                    s(R.string.v14_hosts_found),
                                    added.size()));
                            render();
                        }
                    });
        }

        private void bulkMoveDialog() {
            final JSONArray groups = loadArray(this, "groups");
            List<String> labels = labelsOf(groups,
                    s(R.string.term_no_group));
            new AlertDialog.Builder(this)
                    .setTitle(s(R.string.v14_bulk_move))
                    .setItems(labels.toArray(new String[0]),
                            new DialogInterface.OnClickListener() {
                                @Override public void onClick(
                                        DialogInterface d, int which) {
                                    String groupId = idAt(groups, which);
                                    JSONArray hosts = loadHostsMigrated(
                                            HubActivity.this);
                                    for (int i = 0; i < hosts.length();
                                         i++) {
                                        JSONObject h = hosts
                                                .optJSONObject(i);
                                        if (h != null && selectedIds
                                                .contains(h.optString(
                                                        "id"))) {
                                            try {
                                                h.put("groupId", groupId);
                                            } catch (JSONException
                                                    ignored) { }
                                        }
                                    }
                                    saveArray(HubActivity.this, "hosts",
                                            hosts);
                                    selectedIds.clear();
                                    multiSelect = false;
                                    render();
                                }
                            })
                    .show();
        }

        private void runSnippetMultiHost(final JSONObject sn) {
            final JSONArray hosts = loadHostsMigrated(this);
            if (hosts.length() == 0) {
                toast(s(R.string.term_no_hosts));
                return;
            }
            LinearLayout form = form();
            final List<CheckBox> boxes = new ArrayList<>();
            for (int i = 0; i < hosts.length(); i++) {
                JSONObject h = hosts.optJSONObject(i);
                if (h == null) continue;
                boxes.add(check(form,
                        h.optString("label").isEmpty()
                                ? h.optString("host")
                                : h.optString("label"),
                        false, null));
            }
            formDialog(s(R.string.v14_run_multi), form,
                    s(R.string.term_run),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int w) {
                            // Build one command that ssh-runs the
                            // snippet on each chosen host in turn.
                            StringBuilder cmd = new StringBuilder();
                            int chosen = 0;
                            for (int i = 0; i < boxes.size(); i++) {
                                if (!boxes.get(i).isChecked()) continue;
                                JSONObject h = hosts.optJSONObject(i);
                                if (h == null) continue;
                                JSONObject r = resolveHost(
                                        HubActivity.this, h);
                                String key = keyPathFor(
                                        HubActivity.this, r);
                                cmd.append("echo ")
                                        .append(shellQuote("== "
                                                + h.optString("label")
                                                + " =="))
                                        .append("; ssh -p ")
                                        .append(r.optInt("port", 22));
                                if (!key.isEmpty())
                                    cmd.append(" -i ")
                                            .append(shellQuote(key))
                                            .append(" -o IdentitiesOnly=yes");
                                cmd.append(' ').append(shellQuote(
                                                r.optString("username")
                                                        + "@" + h.optString(
                                                        "host")))
                                        .append(' ').append(shellQuote(
                                                sn.optString("script")))
                                        .append("; ");
                                chosen++;
                            }
                            if (chosen == 0) return;
                            log(HubActivity.this, "snippets",
                                    "Snippet on " + chosen + " hosts: "
                                            + sn.optString("label"));
                            finishWithCommand(sn.optString("label"),
                                    cmd.append('\n').toString(), true,
                                    "");
                        }
                    });
        }

        private List<String> attachedHosts(String identityId) {
            List<String> out = new ArrayList<>();
            JSONArray hosts = loadHostsMigrated(this);
            for (int i = 0; i < hosts.length(); i++) {
                JSONObject h = hosts.optJSONObject(i);
                if (h == null) continue;
                JSONObject r = resolveHost(this, h);
                if (identityId.equals(r.optString("identityId")))
                    out.add(h.optString("label").isEmpty()
                            ? h.optString("host") : h.optString("label"));
            }
            return out;
        }

        private String identityFingerprint(JSONObject idn) {
            String pub = idn.optString("publicKey");
            if (pub.isEmpty())
                pub = readFile(identityPubFile(this,
                        idn.optString("id"))).trim();
            String[] parts = pub.split("\\s+");
            if (parts.length < 2) return "SHA256:?";
            return fingerprintOf(parts[1]);
        }

        private void sharePublicKeyFile(JSONObject idn) {
            String pub = idn.optString("publicKey");
            if (pub.isEmpty())
                pub = readFile(identityPubFile(this,
                        idn.optString("id"))).trim();
            pendingExportText = pub + "\n";
            pendingExportName = idn.optString("label")
                    .replaceAll("[^A-Za-z0-9]+", "_") + ".pub";
            createDocument(pendingExportName);
        }

        private void exportPrivateKey(final JSONObject idn) {
            LinearLayout form = form();
            TextView warn = text(s(R.string.v14_key_export_warn), 13f,
                    scheme.text(), false);
            form.addView(warn);
            formDialog(s(R.string.v14_key_export_private), form,
                    s(R.string.term_export),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int w) {
                            pendingExportText = readFile(
                                    identityKeyFile(HubActivity.this,
                                            idn.optString("id")));
                            pendingExportName = idn.optString("label")
                                    .replaceAll("[^A-Za-z0-9]+", "_")
                                    + ".key";
                            log(HubActivity.this, "keychain",
                                    "Private key exported: "
                                            + idn.optString("label"));
                            createDocument(pendingExportName);
                        }
                    });
        }

        private void showAttachedHosts(JSONObject idn) {
            List<String> attached = attachedHosts(idn.optString("id"));
            LinearLayout form = form();
            TextView t = text(attached.isEmpty()
                            ? s(R.string.v14_key_no_hosts)
                            : joinLines(attached),
                    14f, scheme.text(), false);
            form.addView(t);
            formDialog(s(R.string.v14_key_attached), form,
                    s(R.string.term_done), null);
        }

        private String joinLines(List<String> lines) {
            StringBuilder sb = new StringBuilder();
            for (String line : lines) {
                if (sb.length() > 0) sb.append('\n');
                sb.append("• ").append(line);
            }
            return sb.toString();
        }

        private void editKnownHost(final String line) {
            LinearLayout form = form();
            final EditText edited = multiField(form, "known_hosts",
                    line, 3);
            formDialog(s(R.string.term_known_hosts), form,
                    s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int w) {
                            List<String> kept = new ArrayList<>();
                            for (String l : knownHostLines())
                                kept.add(l.equals(line)
                                        ? edited.getText().toString()
                                        .trim() : l);
                            StringBuilder sb = new StringBuilder();
                            for (String l : kept)
                                if (!l.isEmpty())
                                    sb.append(l).append('\n');
                            writeFile(knownHostsFile(), sb.toString());
                            chmod(knownHostsFile(), 0600);
                            render();
                        }
                    });
        }

        private JSONObject customThemeByName(String name) {
            JSONArray customs = loadArray(this, "custom_themes");
            for (int i = 0; i < customs.length(); i++) {
                JSONObject o = customs.optJSONObject(i);
                if (o != null && name.equals(o.optString("name")))
                    return o;
            }
            return null;
        }

        private void themeEditor(final TerminalThemes.Scheme existing) {
            TerminalThemes.Scheme base = existing != null ? existing
                    : currentScheme(this);
            LinearLayout form = form();
            final EditText name = field(form, s(R.string.term_label),
                    existing != null ? existing.name : "My theme");
            final EditText bg = field(form, s(R.string.v14_color_bg),
                    TerminalV14.hex(base.bg));
            final EditText fg = field(form, s(R.string.v14_color_fg),
                    TerminalV14.hex(base.fg));
            final EditText cursor = field(form,
                    s(R.string.v14_color_cursor),
                    TerminalV14.hex(base.cursor));
            final EditText selection = field(form,
                    s(R.string.v14_color_selection),
                    TerminalV14.hex(base.selection));
            final EditText[] ansiFields = new EditText[16];
            String[] ansiNames = {"black", "red", "green", "yellow",
                    "blue", "magenta", "cyan", "white", "brightBlack",
                    "brightRed", "brightGreen", "brightYellow",
                    "brightBlue", "brightMagenta", "brightCyan",
                    "brightWhite"};
            for (int i = 0; i < 16; i++) {
                ansiFields[i] = field(form, "ANSI " + ansiNames[i],
                        TerminalV14.hex(base.ansi[i]));
            }
            final TerminalThemes.Scheme baseScheme = base;
            formDialog(s(R.string.v14_theme_edit), form,
                    s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int w) {
                            String themeName = name.getText().toString()
                                    .trim();
                            if (themeName.isEmpty()) {
                                toast(s(R.string.term_required_fields));
                                return;
                            }
                            int[] ansi = new int[16];
                            for (int i = 0; i < 16; i++)
                                ansi[i] = TerminalV14.parseColor(
                                        ansiFields[i].getText()
                                                .toString(),
                                        baseScheme.ansi[i]);
                            TerminalThemes.Scheme scheme =
                                    new TerminalThemes.Scheme(themeName,
                                            TerminalV14.parseColor(
                                                    bg.getText().toString(),
                                                    baseScheme.bg),
                                            TerminalV14.parseColor(
                                                    fg.getText().toString(),
                                                    baseScheme.fg),
                                            TerminalV14.parseColor(
                                                    cursor.getText()
                                                            .toString(),
                                                    baseScheme.cursor),
                                            TerminalV14.parseColor(
                                                    selection.getText()
                                                            .toString(),
                                                    baseScheme.selection),
                                            baseScheme.ui, ansi);
                            JSONArray customs = loadArray(
                                    HubActivity.this, "custom_themes");
                            JSONArray kept = new JSONArray();
                            for (int i = 0; i < customs.length(); i++) {
                                JSONObject o = customs.optJSONObject(i);
                                if (o != null && !themeName.equals(
                                        o.optString("name"))
                                        && (existing == null
                                        || !existing.name.equals(
                                        o.optString("name"))))
                                    kept.put(o);
                            }
                            kept.put(TerminalV14.schemeToJson(scheme));
                            saveArray(HubActivity.this, "custom_themes",
                                    kept);
                            prefs.edit().putString("theme_id", themeName)
                                    .apply();
                            log(HubActivity.this, "themes",
                                    "Custom theme saved: " + themeName);
                            render();
                        }
                    });
        }

        private void actionChoice(String label, final String key,
                                  final String[] values,
                                  String[] labels, String def) {
            sectionTitle(content, label);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            HorizontalScrollView scroll = new HorizontalScrollView(this);
            scroll.setHorizontalScrollBarEnabled(false);
            scroll.addView(row);
            content.addView(scroll);
            String current = prefs.getString(key, def);
            for (int i = 0; i < values.length; i++) {
                final String value = values[i];
                Button b = button(labels[i], value.equals(current));
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        prefs.edit().putString(key, value).apply();
                        log(HubActivity.this, "settings",
                                key + "=" + value);
                        render();
                    }
                });
                LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                dp(44));
                lp.setMarginEnd(dp(8));
                row.addView(b, lp);
            }
        }

        private void privateDataDialog() {
            File dir = new File(getFilesDir(), "sftp_private");
            StringBuilder sb = new StringBuilder(dir.getAbsolutePath());
            File[] files = dir.listFiles();
            if (files == null || files.length == 0) {
                sb.append("\n—");
            } else {
                for (File f : files)
                    sb.append('\n').append(f.getName()).append("  ")
                            .append(f.length()).append(" B");
            }
            LinearLayout form = form();
            TextView t = text(sb.toString(), 13f, scheme.text(), false);
            t.setTypeface(Typeface.MONOSPACE);
            form.addView(t);
            formDialog(s(R.string.v14_private_view), form,
                    s(R.string.term_done), null);
        }

        private void pinDialog() {
            LinearLayout form = form();
            final EditText pin = field(form, s(R.string.v14_pin_new), "");
            pin.setInputType(InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            if (TerminalV14.hasPin(this)) {
                Button remove = button(s(R.string.v14_pin_remove), false);
                remove.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        TerminalV14.setPin(HubActivity.this, "");
                        toast(s(R.string.term_done));
                        render();
                    }
                });
                form.addView(remove, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
            }
            formDialog(s(R.string.v14_pin_lock), form,
                    s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int w) {
                            String value = pin.getText().toString()
                                    .trim();
                            if (value.length() < 4
                                    || value.length() > 8) {
                                toast(s(R.string.term_required_fields));
                                return;
                            }
                            TerminalV14.setPin(HubActivity.this, value);
                            toast(s(R.string.term_done));
                            render();
                        }
                    });
        }

        private void moveCustomKey(int index, int delta) {
            JSONArray keys = loadArray(this, "custom_keys");
            int target = index + delta;
            if (index < 0 || index >= keys.length() || target < 0
                    || target >= keys.length())
                return;
            try {
                JSONObject a = keys.getJSONObject(index);
                JSONObject b = keys.getJSONObject(target);
                keys.put(index, b);
                keys.put(target, a);
                saveArray(this, "custom_keys", keys);
                toast(s(R.string.term_done));
            } catch (JSONException ignored) { }
        }

        // ---------------- Logs ----------------

        private void renderLogs() {
            searchField();
            String[] filters = {"all", "ssh", "hosts", "pf", "snippets",
                    "keychain", "known-hosts", "themes", "settings", "sftp",
                    "session", "keyboard"};
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            HorizontalScrollView scroll = new HorizontalScrollView(this);
            scroll.setHorizontalScrollBarEnabled(false);
            scroll.addView(row);
            content.addView(scroll);
            for (final String filter : filters) {
                Button b = button("all".equals(filter)
                        ? s(R.string.term_log_filter_all) : filter,
                        filter.equals(logFilter));
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        logFilter = filter;
                        render();
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
                lp.setMarginEnd(dp(8));
                row.addView(b, lp);
            }
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            content.addView(actions);
            Button copy = button(s(R.string.term_copy), false);
            copy.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    copyText("terminal-log", readLog(HubActivity.this));
                }
            });
            actions.addView(copy, new LinearLayout.LayoutParams(0, dp(48), 1f));
            Button export = button(s(R.string.term_export), false);
            export.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { exportLogs(); }
            });
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, dp(48), 1f);
            elp.setMarginStart(dp(8));
            actions.addView(export, elp);
            Button clear = button(s(R.string.term_clear_logs), false);
            clear.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    prefs.edit().remove("session_log").apply();
                    render();
                }
            });
            LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(0, dp(48), 1f);
            clp2.setMarginStart(dp(8));
            actions.addView(clear, clp2);

            String logText = readLog(this);
            StringBuilder shown = new StringBuilder();
            for (String line : logText.split("\n")) {
                if (line.isEmpty()) continue;
                if (!"all".equals(logFilter)
                        && !line.contains("[" + logFilter + "]")) continue;
                if (!matches(line)) continue;
                if (shown.length() > 0) shown.append('\n');
                shown.append(line);
            }
            TextView t = text(shown.length() == 0
                            ? s(R.string.term_no_log_entries)
                            : shown.toString(),
                    12f, scheme.text(), false);
            t.setTypeface(Typeface.MONOSPACE);
            t.setPadding(0, dp(10), 0, 0);
            t.setTextIsSelectable(true);
            content.addView(t);
        }
    }

    // ------------------------------------------------------------------
    // SFTP file browser (JSch ChannelSftp)
    // ------------------------------------------------------------------

    public static class SftpActivity extends Base {
        private JSONObject host;
        private JSONObject resolved;
        private Session session;
        private ChannelSftp channel;
        private String remoteDir = ".";
        private LinearLayout content;
        private TextView pathText;
        private TextView statusText;
        private ProgressBar progress;
        private EditText passwordField;
        private EditText passphraseField;
        private boolean connected;
        // v14
        private Session jumpSession;
        private int sortMode = 0; // 0 name, 1 date, 2 size
        private String filterText = "";
        private List<ChannelSftp.LsEntry> lastEntries =
                new ArrayList<>();
        private LinearLayout entriesBox;
        private EditText pathField;
        // v15 multi-select + transfer queue
        private boolean multiMode = false;
        private final java.util.Set<String> selectedNames =
                new java.util.HashSet<>();
        private boolean showHidden = false;
        private LinearLayout queueBox;
        private TextView queueStatus;
        private final List<Transfer> transferQueue = new ArrayList<>();
        private boolean queueRunning = false;
        private boolean stopQueue = false;
        // Clipboard survives across SFTP sessions (files copied to a
        // private temp folder first, then pasted by upload).
        private static final List<File> sftpClipboard = new ArrayList<>();
        private static String sftpClipboardLabel = "";

        private static final class Transfer {
            String kind; // download upload paste copy delete
            String label;
            String remotePath;
            File localFile;
            Uri uri;
            boolean isDir;
            String state = "pending"; // pending active done failed canceled
            int percent;
            volatile boolean cancelled;
            String error = "";
        }

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String hostId = getIntent() != null
                    ? getIntent().getStringExtra("host_id") : null;
            host = findById(loadHostsMigrated(this), hostId);
            if (host == null) {
                toast(s(R.string.term_no_hosts));
                finish();
                return;
            }
            resolved = resolveHost(this, host);
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setBackgroundColor(scheme.bg);

            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setBackgroundColor(scheme.bar());
            header.setPadding(dp(12), 0, dp(8), 0);
            String label = host.optString("label").isEmpty()
                    ? host.optString("host") : host.optString("label");
            header.addView(text("SFTP · " + label, 16f, scheme.text(), true),
                    new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button close = button(s(R.string.term_close), false);
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { finish(); }
            });
            header.addView(close, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)));
            root.addView(header, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));

            ScrollView scroll = new ScrollView(this);
            content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(12), dp(10), dp(12), dp(16));
            scroll.addView(content);
            root.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            setContentView(root);
            renderConnect();
        }

        private void renderConnect() {
            content.removeAllViews();
            TextView info = text(resolved.optString("username") + "@"
                            + host.optString("host") + ":"
                            + resolved.optInt("port", 22),
                    14f, scheme.subText(), false);
            content.addView(info);
            passwordField = field(content, s(R.string.term_sftp_password), "");
            passwordField.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            passphraseField = field(content, "Key passphrase (optional)", "");
            passphraseField.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            statusText = text("", 13f, scheme.subText(), false);
            content.addView(statusText);
            progress = new ProgressBar(this);
            progress.setVisibility(View.GONE);
            content.addView(progress);
            Button connect = button(s(R.string.term_sftp_connect), true);
            connect.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { connect(); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
            lp.setMargins(0, dp(8), 0, 0);
            content.addView(connect, lp);
        }

        private void setBusy(final boolean busy, final String status) {
            handler.post(new Runnable() {
                @Override public void run() {
                    if (progress != null)
                        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
                    if (statusText != null && status != null)
                        statusText.setText(status);
                }
            });
        }

        private void connect() {
            final String password = passwordField.getText().toString();
            final String passphrase = passphraseField.getText().toString();
            setBusy(true, "…");
            new Thread(new Runnable() {
                @Override public void run() {
                    String error = null;
                    try {
                        JSch jsch = new JSch();
                        File known = new File(homeDir(SftpActivity.this),
                                ".ssh/known_hosts");
                        if (known.isFile())
                            jsch.setKnownHosts(known.getAbsolutePath());
                        String key = keyPathFor(SftpActivity.this, resolved);
                        if (!key.isEmpty()) {
                            if (passphrase.isEmpty()) jsch.addIdentity(key);
                            else jsch.addIdentity(key, passphrase);
                        }
                        int timeout = prefs.getInt("connect_timeout", 15);
                        String targetHost = host.optString("host");
                        int targetPort = resolved.optInt("port", 22);
                        // Jump host: tunnel through it with a local
                        // port forward, then connect to 127.0.0.1.
                        String jumpId = resolved.optString("jumpId");
                        if (!jumpId.isEmpty()) {
                            JSONObject jumpHost = findById(
                                    loadHostsMigrated(SftpActivity.this),
                                    jumpId);
                            if (jumpHost != null) {
                                JSONObject jr = resolveHost(
                                        SftpActivity.this, jumpHost);
                                String jumpKey = keyPathFor(
                                        SftpActivity.this, jr);
                                if (!jumpKey.isEmpty())
                                    jsch.addIdentity(jumpKey);
                                jumpSession = jsch.getSession(
                                        jr.optString("username"),
                                        jumpHost.optString("host"),
                                        jr.optInt("port", 22));
                                if (!password.isEmpty())
                                    jumpSession.setPassword(password);
                                configureSession(jumpSession);
                                jumpSession.connect(
                                        Math.max(1, timeout) * 1000);
                                int localPort = jumpSession
                                        .setPortForwardingL(0, targetHost,
                                                targetPort);
                                targetHost = "127.0.0.1";
                                targetPort = localPort;
                            }
                        }
                        session = jsch.getSession(
                                resolved.optString("username"),
                                targetHost, targetPort);
                        if (jumpSession != null)
                            session.setHostKeyAlias(
                                    host.optString("host"));
                        if (!password.isEmpty()) session.setPassword(password);
                        applyProxy(session, resolved);
                        configureSession(session);
                        session.connect(Math.max(1, timeout) * 1000);
                        channel = (ChannelSftp) session.openChannel("sftp");
                        channel.connect(Math.max(1, timeout) * 1000);
                        remoteDir = channel.pwd();
                        connected = true;
                        touchHost(SftpActivity.this, host.optString("id"));
                        log(SftpActivity.this, "sftp", "SFTP connected: "
                                + host.optString("host"));
                    } catch (Exception e) {
                        error = String.valueOf(e.getMessage());
                        log(SftpActivity.this, "sftp",
                                "SFTP failed: " + error);
                    }
                    final String err = error;
                    handler.post(new Runnable() {
                        @Override public void run() {
                            setBusy(false, err);
                            if (err == null) renderBrowser();
                            else toast(err);
                        }
                    });
                }
            }).start();
        }

        private void configureSession(Session s) throws Exception {
            java.util.Properties config = new java.util.Properties();
            boolean strict = prefs.getBoolean("strict_host_key", false);
            config.put("StrictHostKeyChecking", strict ? "yes" : "ask");
            if (prefs.getBoolean("compression", false))
                config.put("compression.s2c",
                        "zlib@openssh.com,zlib,none");
            s.setConfig(config);
            s.setUserInfo(hostKeyUserInfo());
            int keepAlive = prefs.getInt("keepalive_interval", 60);
            if (keepAlive > 0) {
                s.setServerAliveInterval(keepAlive * 1000);
                s.setServerAliveCountMax(Math.max(1,
                        prefs.getInt("keepalive_count", 1)));
            }
        }

        private void applyProxy(Session s, JSONObject resolved) {
            String proxy = resolved.optString("proxy");
            if (proxy.isEmpty()) return;
            String kind = "socks5";
            String hp = proxy;
            if (proxy.startsWith("socks4://")) {
                kind = "socks4"; hp = proxy.substring(9);
            } else if (proxy.startsWith("socks5://")) {
                hp = proxy.substring(9);
            } else if (proxy.startsWith("http://")) {
                kind = "http"; hp = proxy.substring(7);
            }
            int colon = hp.lastIndexOf(':');
            String ph = colon > 0 ? hp.substring(0, colon) : hp;
            int pp = 1080;
            try {
                pp = Integer.parseInt(hp.substring(colon + 1));
            } catch (Exception ignored) { }
            String auth = resolved.optString("proxyAuth");
            String proxyUser = "";
            String proxyPass = "";
            if (auth.contains(":")) {
                proxyUser = auth.substring(0, auth.indexOf(':'));
                proxyPass = auth.substring(auth.indexOf(':') + 1);
            }
            try {
                if ("http".equals(kind)) {
                    com.jcraft.jsch.ProxyHTTP proxyHttp =
                            new com.jcraft.jsch.ProxyHTTP(ph, pp);
                    if (!proxyUser.isEmpty())
                        proxyHttp.setUserPasswd(proxyUser, proxyPass);
                    s.setProxy(proxyHttp);
                } else if ("socks4".equals(kind)) {
                    com.jcraft.jsch.ProxySOCKS4 proxy4 =
                            new com.jcraft.jsch.ProxySOCKS4(ph, pp);
                    if (!proxyUser.isEmpty())
                        proxy4.setUserPasswd(proxyUser, proxyPass);
                    s.setProxy(proxy4);
                } else {
                    com.jcraft.jsch.ProxySOCKS5 proxy5 =
                            new com.jcraft.jsch.ProxySOCKS5(ph, pp);
                    if (!proxyUser.isEmpty())
                        proxy5.setUserPasswd(proxyUser, proxyPass);
                    s.setProxy(proxy5);
                }
            } catch (Exception ignored) { }
        }

        /**
         * Host-key approval: JSch asks on the connect thread; show the
         * fingerprint dialog on the UI thread and block until answered.
         * Trusted keys are appended to known_hosts by JSch itself.
         */
        private com.jcraft.jsch.UserInfo hostKeyUserInfo() {
            return new com.jcraft.jsch.UserInfo() {
                @Override public String getPassphrase() { return null; }
                @Override public String getPassword() { return null; }
                @Override public boolean promptPassword(String message) {
                    return false;
                }
                @Override public boolean promptPassphrase(String message) {
                    return false;
                }
                @Override public boolean promptYesNo(final String message) {
                    final boolean[] answer = {false};
                    final java.util.concurrent.CountDownLatch latch =
                            new java.util.concurrent.CountDownLatch(1);
                    handler.post(new Runnable() {
                        @Override public void run() {
                            boolean changed = message != null
                                    && message.toLowerCase(Locale.US)
                                    .contains("changed");
                            new AlertDialog.Builder(SftpActivity.this)
                                    .setTitle(changed
                                            ? s(R.string.v14_host_key_changed)
                                            : s(R.string.v14_host_key_verify))
                                    .setMessage(message)
                                    .setPositiveButton(
                                            s(R.string.v14_host_key_trust),
                                            new DialogInterface
                                                    .OnClickListener() {
                                                @Override public void onClick(
                                                        DialogInterface d,
                                                        int w) {
                                                    answer[0] = true;
                                                    latch.countDown();
                                                }
                                            })
                                    .setNegativeButton(
                                            s(R.string.term_cancel),
                                            new DialogInterface
                                                    .OnClickListener() {
                                                @Override public void onClick(
                                                        DialogInterface d,
                                                        int w) {
                                                    answer[0] = false;
                                                    latch.countDown();
                                                }
                                            })
                                    .setOnCancelListener(
                                            new DialogInterface
                                                    .OnCancelListener() {
                                                @Override public void onCancel(
                                                        DialogInterface d) {
                                                    latch.countDown();
                                                }
                                            })
                                    .show();
                        }
                    });
                    try {
                        latch.await(120,
                                java.util.concurrent.TimeUnit.SECONDS);
                    } catch (InterruptedException ignored) { }
                    return answer[0];
                }
                @Override public void showMessage(String message) {
                    final String text = message;
                    handler.post(new Runnable() {
                        @Override public void run() { toast(text); }
                    });
                }
            };
        }

        private void renderBrowser() {
            content.removeAllViews();
            LinearLayout pathRow = new LinearLayout(this);
            pathRow.setOrientation(LinearLayout.HORIZONTAL);
            pathRow.setGravity(Gravity.CENTER_VERTICAL);
            content.addView(pathRow);
            pathField = new EditText(this);
            pathField.setText(remoteDir);
            pathField.setTextColor(scheme.text());
            pathField.setHintTextColor(scheme.subText());
            pathField.setTextSize(13f);
            pathField.setSingleLine(true);
            pathField.setTypeface(Typeface.MONOSPACE);
            pathField.setBackground(pill(scheme.surface(), 8));
            pathField.setPadding(dp(12), dp(10), dp(12), dp(10));
            pathRow.addView(pathField, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button goPath = button(s(R.string.v14_sftp_go), true);
            goPath.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    String target = pathField.getText().toString().trim();
                    if (!target.isEmpty()) {
                        remoteDir = target;
                        listDir();
                    }
                }
            });
            LinearLayout.LayoutParams gplp =
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, dp(46));
            gplp.setMarginStart(dp(8));
            pathRow.addView(goPath, gplp);
            pathText = text(remoteDir, 13f, scheme.subText(), false);
            pathText.setTypeface(Typeface.MONOSPACE);
            pathText.setVisibility(View.GONE);
            content.addView(pathText);
            final EditText filter = field(content,
                    s(R.string.v14_sftp_filter), filterText);
            filter.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence a,
                                                        int b, int c,
                                                        int d) { }
                @Override public void onTextChanged(CharSequence a, int b,
                                                    int c, int d) { }
                @Override public void afterTextChanged(Editable a) {
                    filterText = a.toString();
                    showEntries(lastEntries);
                }
            });
            final Button sortButton = button(sortLabel(), false);
            sortButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sortMode = (sortMode + 1) % 4;
                    sortButton.setText(sortLabel());
                    showEntries(lastEntries);
                }
            });
            content.addView(sortButton, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
            statusText = text("", 13f, scheme.subText(), false);
            content.addView(statusText);
            progress = new ProgressBar(this);
            progress.setVisibility(View.GONE);
            content.addView(progress);

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            content.addView(actions);
            Button up = button(s(R.string.term_sftp_up), false);
            up.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if ("/".equals(remoteDir)) return;
                    int slash = remoteDir.lastIndexOf('/');
                    remoteDir = slash <= 0 ? "/"
                            : remoteDir.substring(0, slash);
                    listDir();
                }
            });
            actions.addView(up, new LinearLayout.LayoutParams(0, dp(48), 1f));
            Button upload = button(s(R.string.term_sftp_upload), true);
            upload.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    pick.addCategory(Intent.CATEGORY_OPENABLE);
                    pick.setType("*/*");
                    pick.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    try {
                        startActivityForResult(pick, 4201);
                    } catch (Exception e) {
                        toast(String.valueOf(e.getMessage()));
                    }
                }
            });
            LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(0, dp(48), 1f);
            ulp.setMarginStart(dp(8));
            actions.addView(upload, ulp);
            Button mkdir = button(s(R.string.term_sftp_new_folder), false);
            mkdir.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { mkdirDialog(); }
            });
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, dp(48), 1f);
            mlp.setMarginStart(dp(8));
            actions.addView(mkdir, mlp);
            // v15 multi-select action bar
            LinearLayout multiRow = new LinearLayout(this);
            multiRow.setOrientation(LinearLayout.HORIZONTAL);
            content.addView(multiRow);
            Button multiToggle = button(s(R.string.v14_multi_select)
                    + (multiMode ? " (" + selectedNames.size() + ")" : ""),
                    multiMode);
            multiToggle.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    multiMode = !multiMode;
                    if (!multiMode) selectedNames.clear();
                    renderBrowser();
                }
            });
            multiRow.addView(multiToggle, new LinearLayout.LayoutParams(
                    0, dp(42), 1f));
            Button hiddenToggle = button(showHidden
                    ? "Hidden: on" : "Hidden: off", showHidden);
            hiddenToggle.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showHidden = !showHidden;
                    renderBrowser();
                }
            });
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                    0, dp(42), 1f);
            hlp.setMarginStart(dp(8));
            multiRow.addView(hiddenToggle, hlp);
            if (multiMode) {
                LinearLayout bar = new LinearLayout(this);
                bar.setOrientation(LinearLayout.HORIZONTAL);
                content.addView(bar);
                String[] labels = {"Copy", "Download", "Delete",
                        s(R.string.v15_select_all),
                        s(R.string.v15_clear_selection)};
                for (int i = 0; i < labels.length; i++) {
                    final int which = i;
                    Button b = button(labels[i], false);
                    b.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (which == 0) copySelected();
                            else if (which == 1) downloadSelected();
                            else if (which == 2) deleteSelected();
                            else if (which == 3) {
                                for (ChannelSftp.LsEntry e : lastEntries)
                                    selectedNames.add(e.getFilename());
                                renderBrowser();
                            } else {
                                selectedNames.clear();
                                renderBrowser();
                            }
                        }
                    });
                    LinearLayout.LayoutParams blp =
                            new LinearLayout.LayoutParams(0, dp(42), 1f);
                    if (i > 0) blp.setMarginStart(dp(6));
                    bar.addView(b, blp);
                }
            }
            if (!sftpClipboard.isEmpty()) {
                Button paste = button("Paste " + sftpClipboard.size()
                        + " item(s) from " + sftpClipboardLabel, true);
                paste.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        pasteClipboard();
                    }
                });
                content.addView(paste, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
            }
            // Transfer queue panel
            sectionTitle(content, s(R.string.v15_sftp_queue));
            queueStatus = text("", 12f, scheme.subText(), false);
            content.addView(queueStatus);
            queueBox = new LinearLayout(this);
            queueBox.setOrientation(LinearLayout.VERTICAL);
            content.addView(queueBox);
            renderQueue();
            entriesBox = new LinearLayout(this);
            entriesBox.setOrientation(LinearLayout.VERTICAL);
            content.addView(entriesBox);
            listDir();
        }

        private String sortLabel() {
            String name = sortMode == 1 ? s(R.string.v14_sort_date)
                    : sortMode == 2 ? s(R.string.v14_sort_size)
                    : sortMode == 3 ? "type"
                    : s(R.string.v14_sort_name);
            return String.format(s(R.string.v14_sftp_sort), name);
        }

        private String joinRemote(String name) {
            return remoteDir.endsWith("/") ? remoteDir + name
                    : remoteDir + "/" + name;
        }

        private void listDir() {
            if (!connected || channel == null) return;
            setBusy(true, remoteDir);
            if (pathText != null) pathText.setText(remoteDir);
            new Thread(new Runnable() {
                @Override public void run() {
                    List<ChannelSftp.LsEntry> entries = new ArrayList<>();
                    String error = null;
                    try {
                        channel.cd(remoteDir);
                        remoteDir = channel.pwd();
                        Vector<?> raw = channel.ls(".");
                        for (Object o : raw) {
                            if (o instanceof ChannelSftp.LsEntry) {
                                ChannelSftp.LsEntry e =
                                        (ChannelSftp.LsEntry) o;
                                if (!".".equals(e.getFilename())
                                        && !"..".equals(e.getFilename()))
                                    entries.add(e);
                            }
                        }
                        // Sorting/filtering happens in showEntries.
                    } catch (Exception e) {
                        error = String.valueOf(e.getMessage());
                    }
                    final List<ChannelSftp.LsEntry> list = entries;
                    final String err = error;
                    handler.post(new Runnable() {
                        @Override public void run() {
                            setBusy(false, err);
                            if (pathText != null) pathText.setText(remoteDir);
                            if (pathField != null)
                                pathField.setText(remoteDir);
                            lastEntries = list;
                            showEntries(list);
                        }
                    });
                }
            }).start();
        }

        private void showEntries(List<ChannelSftp.LsEntry> entries) {
            if (entriesBox == null) return;
            entriesBox.removeAllViews();
            List<ChannelSftp.LsEntry> shown = new ArrayList<>();
            for (ChannelSftp.LsEntry e : entries) {
                if (!showHidden && e.getFilename().startsWith("."))
                    continue;
                if (filterText.isEmpty() || e.getFilename()
                        .toLowerCase(Locale.US).contains(
                                filterText.toLowerCase(Locale.US)))
                    shown.add(e);
            }
            Collections.sort(shown,
                    new Comparator<ChannelSftp.LsEntry>() {
                        @Override public int compare(
                                ChannelSftp.LsEntry a,
                                ChannelSftp.LsEntry b) {
                            boolean da = a.getAttrs().isDir();
                            boolean db = b.getAttrs().isDir();
                            if (da != db) return da ? -1 : 1;
                            if (sortMode == 1)
                                return Integer.compare(
                                        b.getAttrs().getMTime(),
                                        a.getAttrs().getMTime());
                            if (sortMode == 2)
                                return Long.compare(
                                        b.getAttrs().getSize(),
                                        a.getAttrs().getSize());
                            if (sortMode == 3) {
                                String ea = extension(a.getFilename());
                                String eb = extension(b.getFilename());
                                int byType = ea.compareToIgnoreCase(eb);
                                if (byType != 0) return byType;
                            }
                            return a.getFilename().compareToIgnoreCase(
                                    b.getFilename());
                        }
                    });
            if (shown.isEmpty()) {
                TextView empty = text("—", 14f, scheme.subText(), false);
                entriesBox.addView(empty);
                return;
            }
            SimpleDateFormat dateFmt = new SimpleDateFormat(
                    "yyyy-MM-dd HH:mm", Locale.US);
            for (final ChannelSftp.LsEntry entry : shown) {
                final SftpATTRS attrs = entry.getAttrs();
                LinearLayout row = card(entriesBox);
                if (multiMode) {
                    CheckBox box = new CheckBox(this);
                    box.setChecked(selectedNames.contains(
                            entry.getFilename()));
                    box.setOnCheckedChangeListener(
                            new CheckBox.OnCheckedChangeListener() {
                                @Override public void onCheckedChanged(
                                        android.widget.CompoundButton b,
                                        boolean checked) {
                                    if (checked)
                                        selectedNames.add(
                                                entry.getFilename());
                                    else
                                        selectedNames.remove(
                                                entry.getFilename());
                                }
                            });
                    row.addView(box);
                }
                row.setOnLongClickListener(
                        new View.OnLongClickListener() {
                            @Override public boolean onLongClick(View v) {
                                multiMode = true;
                                selectedNames.add(entry.getFilename());
                                renderBrowser();
                                return true;
                            }
                        });
                String detail = (attrs.isDir() ? "dir"
                        : humanSize(attrs.getSize()))
                        + " · " + attrs.getPermissionsString()
                        + " · " + dateFmt.format(
                        new Date(attrs.getMTime() * 1000L));
                cardTexts(row, (attrs.isDir() ? "📁 " : "📄 ")
                        + entry.getFilename(), detail);
                if (attrs.isDir()) {
                    cardButton(row, s(R.string.term_sftp_up) + " ›", true,
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    remoteDir = joinRemote(
                                            entry.getFilename());
                                    listDir();
                                }
                            });
                } else {
                    cardButton(row, s(R.string.term_sftp_download), true,
                            new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    download(entry.getFilename());
                                }
                            });
                }
                cardButton(row, "⋮", false, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        entryMenu(entry);
                    }
                });
            }
        }

        private String humanSize(long bytes) {
            if (bytes < 1024) return bytes + " B";
            if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
            if (bytes < 1024L * 1024 * 1024)
                return String.format(Locale.US, "%.1f MB",
                        bytes / 1048576.0);
            return String.format(Locale.US, "%.2f GB",
                    bytes / 1073741824.0);
        }

        private void entryMenu(final ChannelSftp.LsEntry entry) {
            final boolean isDir = entry.getAttrs().isDir();
            String[] items = isDir
                    ? new String[]{s(R.string.term_sftp_rename),
                    s(R.string.v14_sftp_details),
                    s(R.string.term_sftp_delete),
                    s(R.string.v14_sftp_recursive),
                    "Copy path", "Select"}
                    : new String[]{s(R.string.v14_sftp_edit),
                    s(R.string.term_sftp_download),
                    s(R.string.term_sftp_rename),
                    s(R.string.v14_sftp_details),
                    s(R.string.term_sftp_delete),
                    "Copy path", "Select"};
            new AlertDialog.Builder(this)
                    .setTitle(entry.getFilename())
                    .setItems(items, new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int which) {
                            int extraBase = isDir ? 4 : 5;
                            if (which == extraBase) {
                                copyText("path", joinRemote(
                                        entry.getFilename()));
                                return;
                            }
                            if (which == extraBase + 1) {
                                multiMode = true;
                                selectedNames.add(entry.getFilename());
                                renderBrowser();
                                return;
                            }
                            if (isDir) {
                                if (which == 0) renameDialog(entry);
                                else if (which == 1) detailsDialog(entry);
                                else if (which == 2)
                                    confirm(entry.getFilename(),
                                            new Runnable() {
                                                @Override public void run() {
                                                    deleteEntry(entry);
                                                }
                                            });
                                else
                                    confirm(entry.getFilename(),
                                            new Runnable() {
                                                @Override public void run() {
                                                    deleteRecursiveRemote(
                                                            joinRemote(entry
                                                                    .getFilename()));
                                                }
                                            });
                            } else {
                                if (which == 0) editRemoteText(entry);
                                else if (which == 1)
                                    download(entry.getFilename());
                                else if (which == 2) renameDialog(entry);
                                else if (which == 3) detailsDialog(entry);
                                else
                                    confirm(entry.getFilename(),
                                            new Runnable() {
                                                @Override public void run() {
                                                    deleteEntry(entry);
                                                }
                                            });
                            }
                        }
                    })
                    .show();
        }

        private void detailsDialog(final ChannelSftp.LsEntry entry) {
            SftpATTRS attrs = entry.getAttrs();
            LinearLayout form = form();
            TextView info = text(entry.getFilename() + "\n"
                            + humanSize(attrs.getSize()) + " · "
                            + attrs.getPermissionsString() + "\n"
                            + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",
                            Locale.US).format(
                            new Date(attrs.getMTime() * 1000L))
                            + "\nuid " + attrs.getUId(),
                    13f, scheme.text(), false);
            info.setTypeface(Typeface.MONOSPACE);
            form.addView(info);
            final EditText chmodField = field(form,
                    s(R.string.v14_sftp_chmod),
                    Integer.toOctalString(attrs.getPermissions()
                            & 0777));
            formDialog(s(R.string.v14_sftp_details), form,
                    s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d,
                                                      int w) {
                            final String octal = chmodField.getText()
                                    .toString().trim();
                            runSftp(new SftpTask() {
                                @Override public String run()
                                        throws Exception {
                                    int mode = Integer.parseInt(octal, 8);
                                    channel.chmod(mode, joinRemote(
                                            entry.getFilename()));
                                    return "chmod " + octal + " "
                                            + entry.getFilename();
                                }
                            });
                        }
                    });
        }

        private void editRemoteText(final ChannelSftp.LsEntry entry) {
            setBusy(true, entry.getFilename());
            new Thread(new Runnable() {
                @Override public void run() {
                    String text = null;
                    String error = null;
                    try {
                        if (entry.getAttrs().getSize() > 512 * 1024)
                            throw new Exception("File too large to edit"
                                    + " (512 KB limit)");
                        InputStream in = channel.get(joinRemote(
                                entry.getFilename()));
                        ByteArrayOutputStream out =
                                new ByteArrayOutputStream();
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                        in.close();
                        text = new String(out.toByteArray(),
                                StandardCharsets.UTF_8);
                    } catch (Exception e) {
                        error = String.valueOf(e.getMessage());
                    }
                    final String loaded = text;
                    final String err = error;
                    handler.post(new Runnable() {
                        @Override public void run() {
                            setBusy(false, err);
                            if (err != null) {
                                toast(err);
                                return;
                            }
                            LinearLayout form = form();
                            final EditText editor = multiField(form,
                                    entry.getFilename(), loaded, 14);
                            formDialog(s(R.string.v14_sftp_edit) + " · "
                                            + entry.getFilename(),
                                    form, s(R.string.term_save),
                                    new DialogInterface
                                            .OnClickListener() {
                                        @Override public void onClick(
                                                DialogInterface d, int w) {
                                            final String updated = editor
                                                    .getText().toString();
                                            runSftp(new SftpTask() {
                                                @Override public String run()
                                                        throws Exception {
                                                    OutputStream out =
                                                            channel.put(
                                                                    joinRemote(
                                                                            entry.getFilename()));
                                                    out.write(updated
                                                            .getBytes(
                                                                    StandardCharsets.UTF_8));
                                                    out.close();
                                                    return "saved "
                                                            + entry.getFilename();
                                                }
                                            });
                                        }
                                    });
                        }
                    });
                }
            }).start();
        }

        private void deleteRecursiveRemote(final String path) {
            runSftp(new SftpTask() {
                @Override public String run() throws Exception {
                    deleteRecursiveRemoteInner(path);
                    return "deleted " + path;
                }
            });
        }

        private void deleteRecursiveRemoteInner(String path)
                throws Exception {
            Vector<?> raw = channel.ls(path);
            for (Object o : raw) {
                if (!(o instanceof ChannelSftp.LsEntry)) continue;
                ChannelSftp.LsEntry e = (ChannelSftp.LsEntry) o;
                String name = e.getFilename();
                if (".".equals(name) || "..".equals(name)) continue;
                String child = path.endsWith("/") ? path + name
                        : path + "/" + name;
                if (e.getAttrs().isDir())
                    deleteRecursiveRemoteInner(child);
                else
                    channel.rm(child);
            }
            channel.rmdir(path);
        }

        private com.jcraft.jsch.SftpProgressMonitor progressMonitor(
                final String label) {
            return new com.jcraft.jsch.SftpProgressMonitor() {
                private long total;
                private long done;
                @Override public void init(int op, String src,
                                           String dest, long max) {
                    total = max;
                    done = 0;
                }
                @Override public boolean count(long count) {
                    done += count;
                    if (total > 0) {
                        final int percent =
                                (int) (done * 100 / total);
                        handler.post(new Runnable() {
                            @Override public void run() {
                                if (statusText != null)
                                    statusText.setText(label + " "
                                            + percent + "%");
                            }
                        });
                    }
                    return true;
                }
                @Override public void end() { }
            };
        }

        private void renameDialog(final ChannelSftp.LsEntry entry) {
            LinearLayout form = form();
            final EditText name = field(form, s(R.string.term_label),
                    entry.getFilename());
            formDialog(s(R.string.term_sftp_rename), form,
                    s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            final String newName = name.getText().toString()
                                    .trim();
                            if (newName.isEmpty()) return;
                            runSftp(new SftpTask() {
                                @Override public String run() throws Exception {
                                    channel.rename(
                                            joinRemote(entry.getFilename()),
                                            joinRemote(newName));
                                    return "renamed";
                                }
                            });
                        }
                    });
        }

        private void mkdirDialog() {
            LinearLayout form = form();
            final EditText name = field(form,
                    s(R.string.term_sftp_new_folder), "");
            formDialog(s(R.string.term_sftp_new_folder), form,
                    s(R.string.term_save),
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) {
                            final String dirName = name.getText().toString()
                                    .trim();
                            if (dirName.isEmpty()) return;
                            runSftp(new SftpTask() {
                                @Override public String run() throws Exception {
                                    channel.mkdir(joinRemote(dirName));
                                    return "mkdir " + dirName;
                                }
                            });
                        }
                    });
        }

        private void deleteEntry(final ChannelSftp.LsEntry entry) {
            runSftp(new SftpTask() {
                @Override public String run() throws Exception {
                    if (entry.getAttrs().isDir())
                        channel.rmdir(joinRemote(entry.getFilename()));
                    else
                        channel.rm(joinRemote(entry.getFilename()));
                    return "deleted " + entry.getFilename();
                }
            });
        }

        private String extension(String name) {
            int dot = name.lastIndexOf('.');
            return dot >= 0 ? name.substring(dot + 1) : "";
        }

        // ---- v15 transfer queue (F12/F13) ----
        private void enqueue(Transfer transfer) {
            synchronized (transferQueue) {
                transferQueue.add(transfer);
            }
            renderQueue();
            processQueue();
        }

        private void renderQueue() {
            if (queueBox == null) return;
            handler.post(new Runnable() {
                @Override public void run() {
                    if (queueBox == null) return;
                    queueBox.removeAllViews();
                    int done = 0, pending = 0, failed = 0, canceled = 0;
                    synchronized (transferQueue) {
                        for (final Transfer t : transferQueue) {
                            if ("done".equals(t.state)) done++;
                            else if ("failed".equals(t.state)) failed++;
                            else if ("canceled".equals(t.state))
                                canceled++;
                            else pending++;
                            LinearLayout row = card(queueBox);
                            cardTexts(row, t.kind + " · " + t.label,
                                    t.state + (t.percent > 0
                                            ? " · " + t.percent + "%" : "")
                                            + (t.error.isEmpty() ? ""
                                            : " · " + t.error));
                            if ("pending".equals(t.state)
                                    || "active".equals(t.state)) {
                                cardButton(row,
                                        s(R.string.v15_sftp_cancel),
                                        false,
                                        new View.OnClickListener() {
                                            @Override public void onClick(
                                                    View v) {
                                                t.cancelled = true;
                                                if ("pending".equals(
                                                        t.state))
                                                    t.state = "canceled";
                                                renderQueue();
                                            }
                                        });
                            }
                        }
                    }
                    if (queueStatus != null)
                        queueStatus.setText(done + " done · " + pending
                                + " pending/active · " + failed
                                + " failed · " + canceled + " canceled");
                    updateTransferNotification(done, pending, failed);
                }
            });
        }

        private void updateTransferNotification(int done, int pending,
                                                int failed) {
            try {
                android.app.NotificationManager nm =
                        (android.app.NotificationManager) getSystemService(
                                Context.NOTIFICATION_SERVICE);
                if (nm == null) return;
                if (pending == 0 && done == 0 && failed == 0) return;
                if (Build.VERSION.SDK_INT >= 26) {
                    nm.createNotificationChannel(
                            new android.app.NotificationChannel(
                                    "mdauto_sftp_transfers",
                                    "SFTP transfers",
                                    android.app.NotificationManager
                                            .IMPORTANCE_LOW));
                }
                android.app.Notification.Builder builder =
                        Build.VERSION.SDK_INT >= 26
                                ? new android.app.Notification.Builder(
                                this, "mdauto_sftp_transfers")
                                : new android.app.Notification.Builder(
                                this);
                builder.setSmallIcon(android.R.drawable
                                .stat_sys_download)
                        .setContentTitle("SFTP transfers")
                        .setContentText(done + " done · " + pending
                                + " pending · " + failed + " failed")
                        .setOngoing(pending > 0)
                        .setAutoCancel(pending == 0);
                nm.notify(4713, builder.build());
            } catch (Exception ignored) { }
        }

        private void processQueue() {
            synchronized (transferQueue) {
                if (queueRunning) return;
                queueRunning = true;
                stopQueue = false;
            }
            new Thread(new Runnable() {
                @Override public void run() {
                    while (true) {
                        Transfer next = null;
                        synchronized (transferQueue) {
                            for (Transfer t : transferQueue) {
                                if ("pending".equals(t.state)) {
                                    next = t;
                                    break;
                                }
                            }
                            if (next == null) {
                                queueRunning = false;
                                break;
                            }
                            next.state = "active";
                        }
                        renderQueue();
                        try {
                            if (next.cancelled || stopQueue) {
                                next.state = "canceled";
                            } else {
                                runTransfer(next);
                                next.state = next.cancelled
                                        ? "canceled" : "done";
                                next.percent = 100;
                            }
                        } catch (Exception e) {
                            next.state = next.cancelled
                                    ? "canceled" : "failed";
                            next.error = String.valueOf(e.getMessage());
                            log(SftpActivity.this, "sftp",
                                    "Transfer failed: " + next.label
                                            + " " + next.error);
                        }
                        renderQueue();
                    }
                    handler.post(new Runnable() {
                        @Override public void run() {
                            listDir();
                        }
                    });
                }
            }).start();
        }

        /** Conflict choice: 0 keep both, 1 replace, 2 stop. */
        private int askConflict(final String name) {
            final int[] choice = {0};
            final java.util.concurrent.CountDownLatch latch =
                    new java.util.concurrent.CountDownLatch(1);
            handler.post(new Runnable() {
                @Override public void run() {
                    new AlertDialog.Builder(SftpActivity.this)
                            .setTitle(name + " already exists")
                            .setItems(new String[]{
                                            s(R.string.v15_keep_both),
                                            s(R.string.v15_replace),
                                            s(R.string.v15_stop_transfer)},
                                    new DialogInterface.OnClickListener() {
                                        @Override public void onClick(
                                                DialogInterface d,
                                                int which) {
                                            choice[0] = which;
                                            latch.countDown();
                                        }
                                    })
                            .setCancelable(false)
                            .show();
                }
            });
            try {
                latch.await(120, java.util.concurrent.TimeUnit.SECONDS);
            } catch (InterruptedException ignored) { }
            return choice[0];
        }

        private File keepBothFile(File dest) {
            if (!dest.exists()) return dest;
            String name = dest.getName();
            int dot = name.lastIndexOf('.');
            String base = dot > 0 ? name.substring(0, dot) : name;
            String ext = dot > 0 ? name.substring(dot) : "";
            for (int i = 1; i < 100; i++) {
                File candidate = new File(dest.getParentFile(),
                        base + " (" + i + ")" + ext);
                if (!candidate.exists()) return candidate;
            }
            return dest;
        }

        private String keepBothRemote(String remotePath)
                throws Exception {
            String candidate = remotePath;
            for (int i = 1; i < 100; i++) {
                try {
                    channel.stat(candidate);
                } catch (Exception e) {
                    return candidate;
                }
                int slash = remotePath.lastIndexOf('/');
                String dir = slash >= 0
                        ? remotePath.substring(0, slash + 1) : "";
                String name = slash >= 0
                        ? remotePath.substring(slash + 1) : remotePath;
                int dot = name.lastIndexOf('.');
                String base = dot > 0 ? name.substring(0, dot) : name;
                String ext = dot > 0 ? name.substring(dot) : "";
                candidate = dir + base + " (" + i + ")" + ext;
            }
            return candidate;
        }

        private boolean remoteExists(String remotePath) {
            try {
                channel.stat(remotePath);
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        private com.jcraft.jsch.SftpProgressMonitor queueMonitor(
                final Transfer transfer) {
            return new com.jcraft.jsch.SftpProgressMonitor() {
                private long total;
                private long done;
                @Override public void init(int op, String src,
                                           String dest, long max) {
                    total = max;
                    done = 0;
                }
                @Override public boolean count(long count) {
                    done += count;
                    if (total > 0) {
                        int percent = (int) (done * 100 / total);
                        if (percent != transfer.percent) {
                            transfer.percent = percent;
                            renderQueue();
                        }
                    }
                    return !transfer.cancelled;
                }
                @Override public void end() { }
            };
        }

        private void runTransfer(Transfer t) throws Exception {
            if ("download".equals(t.kind) || "copy".equals(t.kind)) {
                File dest = t.localFile;
                if (dest.exists() && "download".equals(t.kind)) {
                    int choice = askConflict(dest.getName());
                    if (choice == 2) {
                        stopQueue = true;
                        t.cancelled = true;
                        return;
                    }
                    if (choice == 0) dest = keepBothFile(dest);
                }
                if (t.isDir) {
                    downloadRecursive(t.remotePath, dest, t);
                } else {
                    if (dest.getParentFile() != null)
                        dest.getParentFile().mkdirs();
                    channel.get(t.remotePath, dest.getAbsolutePath(),
                            queueMonitor(t));
                }
                if ("copy".equals(t.kind) && !t.cancelled) {
                    synchronized (sftpClipboard) {
                        sftpClipboard.add(dest);
                    }
                }
                log(this, "sftp", t.kind + " " + t.label + " -> "
                        + dest.getAbsolutePath());
            } else if ("upload".equals(t.kind)) {
                String dest = t.remotePath;
                if (remoteExists(dest)) {
                    int choice = askConflict(t.label);
                    if (choice == 2) {
                        stopQueue = true;
                        t.cancelled = true;
                        return;
                    }
                    if (choice == 0) dest = keepBothRemote(dest);
                }
                InputStream in = getContentResolver()
                        .openInputStream(t.uri);
                if (in == null) throw new Exception("no stream");
                channel.put(in, dest, queueMonitor(t));
                in.close();
                log(this, "sftp", "uploaded " + t.label);
            } else if ("paste".equals(t.kind)) {
                uploadRecursive(t.localFile, t.remotePath, t);
                log(this, "sftp", "pasted " + t.label);
            } else if ("delete".equals(t.kind)) {
                if (t.isDir) deleteRecursiveRemoteInner(t.remotePath);
                else channel.rm(t.remotePath);
                log(this, "sftp", "deleted " + t.label);
            }
        }

        private void downloadRecursive(String remote, File local,
                                       Transfer t) throws Exception {
            if (t.cancelled) return;
            local.mkdirs();
            Vector<?> raw = channel.ls(remote);
            for (Object o : raw) {
                if (t.cancelled) return;
                if (!(o instanceof ChannelSftp.LsEntry)) continue;
                ChannelSftp.LsEntry e = (ChannelSftp.LsEntry) o;
                String name = e.getFilename();
                if (".".equals(name) || "..".equals(name)) continue;
                String childRemote = remote.endsWith("/")
                        ? remote + name : remote + "/" + name;
                File childLocal = new File(local, name);
                if (e.getAttrs().isDir()) {
                    downloadRecursive(childRemote, childLocal, t);
                } else {
                    channel.get(childRemote,
                            childLocal.getAbsolutePath(), queueMonitor(t));
                }
            }
        }

        private void uploadRecursive(File local, String remote,
                                     Transfer t) throws Exception {
            if (t.cancelled) return;
            if (local.isDirectory()) {
                if (!remoteExists(remote)) channel.mkdir(remote);
                File[] children = local.listFiles();
                if (children != null) {
                    for (File child : children) {
                        uploadRecursive(child,
                                remote + "/" + child.getName(), t);
                        if (t.cancelled) return;
                    }
                }
            } else {
                String dest = remote;
                if (remoteExists(dest)) {
                    int choice = askConflict(local.getName());
                    if (choice == 2) {
                        stopQueue = true;
                        t.cancelled = true;
                        return;
                    }
                    if (choice == 0) dest = keepBothRemote(dest);
                }
                InputStream in = new FileInputStream(local);
                channel.put(in, dest, queueMonitor(t));
                in.close();
            }
        }

        private ChannelSftp.LsEntry entryByName(String name) {
            for (ChannelSftp.LsEntry e : lastEntries)
                if (e.getFilename().equals(name)) return e;
            return null;
        }

        private void downloadSelected() {
            String dirPath = prefs.getString("sftp_download_dir",
                    new File(homeDir(this), "Downloads")
                            .getAbsolutePath());
            for (String name : selectedNames) {
                ChannelSftp.LsEntry e = entryByName(name);
                Transfer t = new Transfer();
                t.kind = "download";
                t.label = name;
                t.remotePath = joinRemote(name);
                t.localFile = new File(dirPath, name);
                t.isDir = e != null && e.getAttrs().isDir();
                enqueue(t);
            }
            toast(selectedNames.size() + " queued");
        }

        private void copySelected() {
            synchronized (sftpClipboard) {
                sftpClipboard.clear();
            }
            sftpClipboardLabel = host != null
                    ? host.optString("label").isEmpty()
                    ? host.optString("host") : host.optString("label")
                    : "SFTP";
            File dir = new File(getFilesDir(), "sftp_clipboard/"
                    + System.currentTimeMillis());
            dir.mkdirs();
            for (String name : selectedNames) {
                ChannelSftp.LsEntry e = entryByName(name);
                Transfer t = new Transfer();
                t.kind = "copy";
                t.label = name;
                t.remotePath = joinRemote(name);
                t.localFile = new File(dir, name);
                t.isDir = e != null && e.getAttrs().isDir();
                enqueue(t);
            }
            toast("Copying " + selectedNames.size()
                    + " item(s) — Paste appears when done");
        }

        private void pasteClipboard() {
            List<File> files;
            synchronized (sftpClipboard) {
                files = new ArrayList<>(sftpClipboard);
            }
            for (File file : files) {
                Transfer t = new Transfer();
                t.kind = "paste";
                t.label = file.getName();
                t.localFile = file;
                t.remotePath = joinRemote(file.getName());
                t.isDir = file.isDirectory();
                enqueue(t);
            }
            toast(files.size() + " queued for paste");
        }

        private void deleteSelected() {
            final List<String> names = new ArrayList<>(selectedNames);
            confirm(names.size() + " item(s)", new Runnable() {
                @Override public void run() {
                    for (String name : names) {
                        ChannelSftp.LsEntry e = entryByName(name);
                        Transfer t = new Transfer();
                        t.kind = "delete";
                        t.label = name;
                        t.remotePath = joinRemote(name);
                        t.isDir = e != null && e.getAttrs().isDir();
                        enqueue(t);
                    }
                    selectedNames.clear();
                }
            });
        }

        private void download(final String fileName) {
            String dirPath = prefs.getString("sftp_download_dir",
                    new File(homeDir(this), "Downloads")
                            .getAbsolutePath());
            ChannelSftp.LsEntry e = entryByName(fileName);
            Transfer t = new Transfer();
            t.kind = "download";
            t.label = fileName;
            t.remotePath = joinRemote(fileName);
            t.localFile = new File(dirPath, fileName);
            t.isDir = e != null && e.getAttrs().isDir();
            enqueue(t);
            toast(fileName + " queued");
        }

        private interface SftpTask {
            String run() throws Exception;
        }

        private void runSftp(final SftpTask task) {
            setBusy(true, "…");
            new Thread(new Runnable() {
                @Override public void run() {
                    String result;
                    try {
                        result = task.run();
                        log(SftpActivity.this, "sftp", result);
                    } catch (Exception e) {
                        result = String.valueOf(e.getMessage());
                        log(SftpActivity.this, "sftp", "Error: " + result);
                    }
                    final String message = result;
                    handler.post(new Runnable() {
                        @Override public void run() {
                            setBusy(false, message);
                            toast(message);
                            listDir();
                        }
                    });
                }
            }).start();
        }

        @Override protected void onActivityResult(int requestCode,
                                                  int resultCode,
                                                  Intent data) {
            super.onActivityResult(requestCode, resultCode, data);
            if (requestCode != 4201 || resultCode != RESULT_OK
                    || data == null) return;
            List<Uri> uris = new ArrayList<>();
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount();
                     i++) {
                    Uri uri = data.getClipData().getItemAt(i).getUri();
                    if (uri != null) uris.add(uri);
                }
            } else if (data.getData() != null) {
                uris.add(data.getData());
            }
            for (Uri uri : uris) {
                String name = "upload.bin";
                android.database.Cursor cursor = null;
                try {
                    cursor = getContentResolver().query(uri, null, null,
                            null, null);
                    if (cursor != null && cursor.moveToFirst()) {
                        int idx = cursor.getColumnIndex(
                                android.provider.OpenableColumns
                                        .DISPLAY_NAME);
                        if (idx >= 0 && cursor.getString(idx) != null)
                            name = cursor.getString(idx);
                    }
                } catch (Exception ignored) {
                } finally {
                    if (cursor != null) cursor.close();
                }
                Transfer t = new Transfer();
                t.kind = "upload";
                t.label = name;
                t.uri = uri;
                t.remotePath = joinRemote(name);
                enqueue(t);
            }
            if (!uris.isEmpty())
                toast(uris.size() + " upload(s) queued");
        }

        @Override protected void onDestroy() {
            connected = false;
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        if (channel != null) channel.disconnect();
                    } catch (Exception ignored) { }
                    try {
                        if (session != null) session.disconnect();
                    } catch (Exception ignored) { }
                    try {
                        if (jumpSession != null) jumpSession.disconnect();
                    } catch (Exception ignored) { }
                }
            }).start();
            super.onDestroy();
        }
    }
}
