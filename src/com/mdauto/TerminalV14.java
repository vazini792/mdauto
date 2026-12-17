package com.mdauto;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.IBinder;
import android.util.Base64;

import com.termux.terminal.TerminalSession;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * MDAuto v14 terminal additions (own code and texts): terminal data
 * export/import bundle, ~/.ssh/config parsing, custom themes, PIN lock
 * hashing, dynamic host shortcuts, autocomplete candidates, real
 * port-forward process state, and the live-session store that lets
 * sessions survive leaving TerminalActivity while the foreground
 * service (TerminalService) shows the active-session notification.
 * Nothing here copies third-party code or assets; behaviour is
 * patterned on the logic catalogued in TERMIUS-GAP-AUDIT-V14.md.
 */
public final class TerminalV14 {
    private TerminalV14() {}

    // ------------------------------------------------------------------
    // Terminal data bundle (export / import)
    // ------------------------------------------------------------------

    private static final String[] BUNDLE_ARRAYS = {
            "hosts", "groups", "identities", "pf_rules", "snippets",
            "snippet_packages", "custom_keys", "custom_themes"};
    private static final String[] BUNDLE_SETTING_KEYS = {
            "theme_id", "font_asset", "font_size_px", "font_family",
            "cursor_style", "cursor_blink", "cursor_speed", "bell_mode",
            "extra_keys", "keep_screen_on", "scrollback_rows", "term_type",
            "term_locale", "autocomplete", "pinch_zoom", "char_based_input",
            "back_escape", "ctrl_alt_mode", "keepalive_interval",
            "keepalive_count", "connect_timeout", "compression",
            "agent_forwarding", "strict_host_key", "sftp_download_dir",
            "logs_enabled", "logs_max_lines", "favorite_themes",
            "allow_screenshots", "screenshot_timer_min", "swipe_cursor",
            "volume_up_action", "volume_down_action", "shake_action",
            "session_notification", "theme_auto_system", "logs_encrypt"};

    /**
     * Build the export bundle. Private keys are included only when
     * includeKeys is true, and then only AES-256-GCM encrypted under a
     * PBKDF2 key derived from the passphrase (never in plain text).
     */
    public static JSONObject buildBundle(Context c, boolean includeKeys,
                                         String passphrase)
            throws Exception {
        JSONObject bundle = new JSONObject();
        bundle.put("format", "mdauto-terminal");
        bundle.put("version", 14);
        bundle.put("exportedAt", System.currentTimeMillis());
        for (String key : BUNDLE_ARRAYS)
            bundle.put(key, TerminalHub.loadArray(c, key));
        SharedPreferences p = TerminalHub.prefs(c);
        JSONObject settings = new JSONObject();
        Map<String, ?> all = p.getAll();
        for (String key : BUNDLE_SETTING_KEYS)
            if (all.containsKey(key)) settings.put(key, all.get(key));
        bundle.put("settings", settings);
        File known = new File(TerminalHub.homeDir(c), ".ssh/known_hosts");
        bundle.put("known_hosts", TerminalHub.readFile(known));
        if (includeKeys) {
            if (passphrase == null || passphrase.length() < 4)
                throw new IllegalArgumentException(
                        "A passphrase of at least 4 characters is required"
                                + " to include private keys");
            JSONObject keys = new JSONObject();
            JSONArray identities = TerminalHub.loadArray(c, "identities");
            for (int i = 0; i < identities.length(); i++) {
                JSONObject idn = identities.optJSONObject(i);
                if (idn == null) continue;
                String id = idn.optString("id");
                String priv = TerminalHub.readFile(
                        TerminalHub.identityKeyFile(c, id));
                if (!priv.isEmpty())
                    keys.put(id, encryptText(priv, passphrase));
            }
            bundle.put("encrypted_keys", keys);
        }
        return bundle;
    }

    public static boolean isBundle(JSONObject o) {
        return o != null && "mdauto-terminal".equals(o.optString("format"));
    }

    /** Summary counts for the import preview. */
    public static String bundleSummary(Context c, JSONObject bundle) {
        StringBuilder sb = new StringBuilder();
        for (String key : BUNDLE_ARRAYS) {
            int n = bundle.optJSONArray(key) != null
                    ? bundle.optJSONArray(key).length() : 0;
            if (n > 0) sb.append(key).append(": ").append(n).append('\n');
        }
        String known = bundle.optString("known_hosts");
        int knownLines = 0;
        for (String line : known.split("\n"))
            if (!line.trim().isEmpty()) knownLines++;
        if (knownLines > 0)
            sb.append("known_hosts: ").append(knownLines).append('\n');
        JSONObject keys = bundle.optJSONObject("encrypted_keys");
        if (keys != null && keys.length() > 0)
            sb.append("encrypted_keys: ").append(keys.length()).append('\n');
        return sb.length() == 0 ? "—" : sb.toString().trim();
    }

    /**
     * Apply a bundle. Merge keeps existing entries and adds/replaces by
     * id; replace wipes each array first. Returns a short report.
     * Throws when encrypted keys are present but the passphrase is wrong.
     */
    public static String applyBundle(Context c, JSONObject bundle,
                                     boolean replace, String passphrase)
            throws Exception {
        if (!isBundle(bundle))
            throw new IllegalArgumentException("Not an MDAuto terminal bundle");
        // Decrypt keys first so a wrong passphrase changes nothing.
        Map<String, String> plainKeys = new HashMap<>();
        JSONObject encKeys = bundle.optJSONObject("encrypted_keys");
        if (encKeys != null && encKeys.length() > 0) {
            if (passphrase == null || passphrase.isEmpty())
                throw new IllegalArgumentException(
                        "This bundle contains encrypted private keys;"
                                + " enter its passphrase");
            Iterator<String> it = encKeys.keys();
            while (it.hasNext()) {
                String id = it.next();
                plainKeys.put(id, decryptText(
                        encKeys.optString(id), passphrase));
            }
        }
        int added = 0;
        for (String key : BUNDLE_ARRAYS) {
            JSONArray incoming = bundle.optJSONArray(key);
            if (incoming == null) continue;
            JSONArray target = replace ? new JSONArray()
                    : TerminalHub.loadArray(c, key);
            for (int i = 0; i < incoming.length(); i++) {
                JSONObject item = incoming.optJSONObject(i);
                if (item == null) continue;
                JSONObject copy = new JSONObject(item.toString());
                if (copy.optString("id").isEmpty()
                        && !"custom_keys".equals(key))
                    copy.put("id", TerminalHub.newId() + "_" + i);
                int idx = TerminalHub.indexById(target,
                        copy.optString("id"));
                if (idx >= 0) target.put(idx, copy);
                else { target.put(copy); added++; }
            }
            TerminalHub.saveArray(c, key, target);
        }
        JSONObject settings = bundle.optJSONObject("settings");
        if (settings != null) {
            SharedPreferences.Editor ed = TerminalHub.prefs(c).edit();
            Iterator<String> it = settings.keys();
            while (it.hasNext()) {
                String k = it.next();
                Object v = settings.opt(k);
                if (v instanceof Boolean) ed.putBoolean(k, (Boolean) v);
                else if (v instanceof Integer) ed.putInt(k, (Integer) v);
                else if (v instanceof Double)
                    ed.putFloat(k, ((Double) v).floatValue());
                else if (v instanceof Long) ed.putLong(k, (Long) v);
                else if (v instanceof String) ed.putString(k, (String) v);
            }
            ed.apply();
        }
        String known = bundle.optString("known_hosts");
        if (!known.trim().isEmpty()) {
            File knownFile = new File(TerminalHub.homeDir(c),
                    ".ssh/known_hosts");
            if (replace) {
                TerminalHub.writeFile(knownFile, known);
            } else {
                String existing = TerminalHub.readFile(knownFile);
                StringBuilder merged = new StringBuilder(existing);
                for (String line : known.split("\n")) {
                    String t = line.trim();
                    if (!t.isEmpty() && !existing.contains(t))
                        merged.append(t).append('\n');
                }
                TerminalHub.writeFile(knownFile, merged.toString());
            }
            TerminalHub.chmod(knownFile, 0600);
        }
        for (Map.Entry<String, String> e : plainKeys.entrySet()) {
            File f = TerminalHub.identityKeyFile(c, e.getKey());
            TerminalHub.writeFile(f, e.getValue());
            TerminalHub.chmod(f, 0600);
        }
        TerminalHub.log(c, "hosts", "Terminal bundle imported ("
                + (replace ? "replace" : "merge") + ", " + added
                + " new entries, " + plainKeys.size() + " keys)");
        return added + " new, " + plainKeys.size() + " keys";
    }

    // AES-256-GCM + PBKDF2-HMAC-SHA256, format base64(salt|iv|cipher).
    public static String encryptText(String plain, String passphrase)
            throws Exception {
        SecureRandom random = new SecureRandom();
        byte[] salt = new byte[16];
        byte[] iv = new byte[12];
        random.nextBytes(salt);
        random.nextBytes(iv);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase, salt),
                new GCMParameterSpec(128, iv));
        byte[] body = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
        byte[] out = new byte[salt.length + iv.length + body.length];
        System.arraycopy(salt, 0, out, 0, salt.length);
        System.arraycopy(iv, 0, out, salt.length, iv.length);
        System.arraycopy(body, 0, out, salt.length + iv.length, body.length);
        return Base64.encodeToString(out, Base64.NO_WRAP);
    }

    public static String decryptText(String encoded, String passphrase)
            throws Exception {
        byte[] raw = Base64.decode(encoded, Base64.DEFAULT);
        byte[] salt = new byte[16];
        byte[] iv = new byte[12];
        System.arraycopy(raw, 0, salt, 0, 16);
        System.arraycopy(raw, 16, iv, 0, 12);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase, salt),
                new GCMParameterSpec(128, iv));
        byte[] plain = cipher.doFinal(raw, 28, raw.length - 28);
        return new String(plain, StandardCharsets.UTF_8);
    }

    private static SecretKeySpec deriveKey(String passphrase, byte[] salt)
            throws Exception {
        PBEKeySpec spec = new PBEKeySpec(passphrase.toCharArray(), salt,
                120000, 256);
        byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).getEncoded();
        return new SecretKeySpec(key, "AES");
    }

    // ------------------------------------------------------------------
    // ~/.ssh/config parsing
    // ------------------------------------------------------------------

    /**
     * Parse OpenSSH client config text into host objects. Handles
     * Host blocks with HostName/User/Port/IdentityFile/ProxyJump/
     * ProxyCommand/LocalForward/RemoteForward/DynamicForward notes,
     * "key value" and "key=value", comments, and skips wildcard hosts.
     * Global (pre-Host) values act as defaults for later blocks.
     */
    public static List<JSONObject> parseSshConfig(String text) {
        List<JSONObject> out = new ArrayList<>();
        if (text == null) return out;
        Map<String, String> defaults = new HashMap<>();
        JSONObject current = null;
        List<String> aliases = new ArrayList<>();
        for (String rawLine : text.split("\n")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String key;
            String value;
            int eq = line.indexOf('=');
            int sp = -1;
            for (int i = 0; i < line.length(); i++) {
                if (Character.isWhitespace(line.charAt(i))) { sp = i; break; }
            }
            if (eq > 0 && (sp < 0 || eq < sp)) {
                key = line.substring(0, eq).trim();
                value = line.substring(eq + 1).trim();
            } else if (sp > 0) {
                key = line.substring(0, sp).trim();
                value = line.substring(sp + 1).trim();
            } else {
                continue;
            }
            String k = key.toLowerCase(Locale.US);
            if ("host".equals(k)) {
                if (current != null) finishConfigHost(out, current, aliases,
                        defaults);
                aliases = new ArrayList<>();
                for (String a : value.split("\\s+"))
                    if (!a.isEmpty() && !a.contains("*") && !a.contains("?"))
                        aliases.add(a);
                current = new JSONObject();
                continue;
            }
            if ("match".equals(k)) {
                if (current != null) finishConfigHost(out, current, aliases,
                        defaults);
                current = null;
                aliases = new ArrayList<>();
                continue;
            }
            if (current == null) {
                defaults.put(k, value);
            } else {
                try { current.put(k, value); } catch (JSONException ignored) { }
            }
        }
        if (current != null) finishConfigHost(out, current, aliases, defaults);
        return out;
    }

    private static void finishConfigHost(List<JSONObject> out,
                                         JSONObject block,
                                         List<String> aliases,
                                         Map<String, String> defaults) {
        for (String alias : aliases) {
            try {
                JSONObject h = new JSONObject();
                h.put("id", TerminalHub.newId() + "_" + out.size());
                h.put("label", alias);
                String hostName = firstNonEmpty(block.optString("hostname"),
                        defaults.get("hostname"), alias);
                h.put("host", hostName);
                h.put("username", firstNonEmpty(block.optString("user"),
                        defaults.get("user"), ""));
                int port = 22;
                String portText = firstNonEmpty(block.optString("port"),
                        defaults.get("port"), "");
                try { port = Integer.parseInt(portText); }
                catch (NumberFormatException ignored) { }
                h.put("port", port);
                String identity = firstNonEmpty(
                        block.optString("identityfile"),
                        defaults.get("identityfile"), "");
                if (!identity.isEmpty()) {
                    h.put("key", identity.replaceFirst("^~", "$HOME"));
                    h.put("auth", "key");
                } else {
                    h.put("auth", "password");
                }
                String proxyJump = firstNonEmpty(
                        block.optString("proxyjump"),
                        defaults.get("proxyjump"), "");
                if (!proxyJump.isEmpty())
                    h.put("jumpSpec", proxyJump); // resolved on import
                String proxyCommand = firstNonEmpty(
                        block.optString("proxycommand"),
                        defaults.get("proxycommand"), "");
                if (!proxyCommand.isEmpty())
                    h.put("proxyCommand", proxyCommand);
                StringBuilder notes = new StringBuilder("ssh config import");
                for (String fwd : new String[]{"localforward",
                        "remoteforward", "dynamicforward"}) {
                    String v = block.optString(fwd);
                    if (!v.isEmpty())
                        notes.append('\n').append(fwd).append(' ').append(v);
                }
                h.put("notes", notes.toString());
                h.put("connType", "ssh");
                h.put("favorite", false);
                out.add(h);
            } catch (JSONException ignored) { }
        }
    }

    private static String firstNonEmpty(String a, String b, String fallback) {
        if (a != null && !a.isEmpty()) return a;
        if (b != null && !b.isEmpty()) return b;
        return fallback;
    }

    // ------------------------------------------------------------------
    // Custom themes
    // ------------------------------------------------------------------

    public static List<TerminalThemes.Scheme> allSchemes(Context c) {
        List<TerminalThemes.Scheme> out = new ArrayList<>();
        for (TerminalThemes.Scheme s : TerminalThemes.ALL) out.add(s);
        JSONArray customs = TerminalHub.loadArray(c, "custom_themes");
        for (int i = 0; i < customs.length(); i++) {
            JSONObject o = customs.optJSONObject(i);
            if (o == null) continue;
            TerminalThemes.Scheme s = schemeFromJson(o);
            if (s != null) out.add(s);
        }
        return out;
    }

    public static TerminalThemes.Scheme schemeByName(Context c, String name) {
        if (name != null) {
            for (TerminalThemes.Scheme s : allSchemes(c))
                if (s.name.equals(name)) return s;
        }
        return TerminalThemes.byName(name);
    }

    public static JSONObject schemeToJson(TerminalThemes.Scheme s) {
        JSONObject o = new JSONObject();
        try {
            o.put("name", s.name);
            o.put("bg", hex(s.bg));
            o.put("fg", hex(s.fg));
            o.put("cursor", hex(s.cursor));
            o.put("selection", hex(s.selection));
            o.put("ui", hex(s.ui));
            JSONArray ansi = new JSONArray();
            for (int color : s.ansi) ansi.put(hex(color));
            o.put("ansi", ansi);
        } catch (JSONException ignored) { }
        return o;
    }

    public static TerminalThemes.Scheme schemeFromJson(JSONObject o) {
        try {
            String name = o.optString("name");
            if (name.isEmpty()) return null;
            int[] ansi = new int[16];
            JSONArray arr = o.optJSONArray("ansi");
            TerminalThemes.Scheme base = TerminalThemes.byName("MDAuto Dark");
            for (int i = 0; i < 16; i++) {
                String v = arr != null ? arr.optString(i) : "";
                ansi[i] = v.isEmpty() ? base.ansi[i] : parseColor(v, base.ansi[i]);
            }
            return new TerminalThemes.Scheme(name,
                    parseColor(o.optString("bg"), base.bg),
                    parseColor(o.optString("fg"), base.fg),
                    parseColor(o.optString("cursor"), base.cursor),
                    parseColor(o.optString("selection"), base.selection),
                    parseColor(o.optString("ui"), base.ui),
                    ansi);
        } catch (Exception e) {
            return null;
        }
    }

    public static String hex(int color) {
        return String.format(Locale.US, "#%08X", color);
    }

    public static int parseColor(String value, int fallback) {
        if (value == null) return fallback;
        String v = value.trim();
        try {
            if (v.startsWith("#")) v = v.substring(1);
            if (v.length() == 6) v = "FF" + v;
            if (v.length() == 8)
                return (int) Long.parseLong(v, 16);
        } catch (NumberFormatException ignored) { }
        return fallback;
    }

    // ------------------------------------------------------------------
    // PIN lock (salted SHA-256, never stored in plain text)
    // ------------------------------------------------------------------

    public static boolean hasPin(Context c) {
        return !TerminalHub.prefs(c).getString("pin_hash", "").isEmpty();
    }

    public static void setPin(Context c, String pin) {
        if (pin == null || pin.isEmpty()) {
            TerminalHub.prefs(c).edit().remove("pin_hash")
                    .remove("pin_salt").apply();
            return;
        }
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String saltText = Base64.encodeToString(salt, Base64.NO_WRAP);
        TerminalHub.prefs(c).edit()
                .putString("pin_salt", saltText)
                .putString("pin_hash", pinDigest(saltText, pin))
                .apply();
    }

    public static boolean checkPin(Context c, String pin) {
        SharedPreferences p = TerminalHub.prefs(c);
        String stored = p.getString("pin_hash", "");
        if (stored.isEmpty()) return true;
        return stored.equals(pinDigest(p.getString("pin_salt", ""), pin));
    }

    private static String pinDigest(String salt, String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((salt + ":" + pin)
                    .getBytes(StandardCharsets.UTF_8));
            return Base64.encodeToString(digest, Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }

    // ------------------------------------------------------------------
    // Dynamic launcher shortcuts for favorite hosts
    // ------------------------------------------------------------------

    public static void refreshHostShortcuts(Context c) {
        if (Build.VERSION.SDK_INT < 25) return;
        if (!TerminalHub.prefs(c).getBoolean("dynamic_shortcuts", true))
            return;
        try {
            ShortcutManager manager = (ShortcutManager)
                    c.getSystemService(Context.SHORTCUT_SERVICE);
            if (manager == null) return;
            List<ShortcutInfo> shortcuts = new ArrayList<>();
            JSONArray hosts = TerminalHub.loadHostsMigrated(c);
            for (int i = 0; i < hosts.length() && shortcuts.size() < 4; i++) {
                JSONObject h = hosts.optJSONObject(i);
                if (h == null || !h.optBoolean("favorite")) continue;
                String label = h.optString("label").isEmpty()
                        ? h.optString("host") : h.optString("label");
                if (label.isEmpty()) continue;
                Intent intent = new Intent(c,
                        TerminalService.ShortcutActivity.class);
                intent.setAction(Intent.ACTION_VIEW);
                intent.putExtra("host_id", h.optString("id"));
                shortcuts.add(new ShortcutInfo.Builder(c,
                        "host_" + h.optString("id"))
                        .setShortLabel(label)
                        .setLongLabel(label + " · " + h.optString("host"))
                        .setIcon(Icon.createWithResource(c,
                                R.drawable.ic_launcher_terminal))
                        .setIntent(intent)
                        .build());
            }
            manager.setDynamicShortcuts(shortcuts);
        } catch (Exception ignored) { }
    }

    // ------------------------------------------------------------------
    // Autocomplete candidates (history + hosts + snippets + common)
    // ------------------------------------------------------------------

    private static final String[] COMMON_COMMANDS = {
            "ssh ", "sftp ", "scp ", "ls -la", "cd ", "pwd", "cat ",
            "grep -rn ", "find . -name ", "tar -czf ", "tar -xzf ",
            "curl -O ", "wget ", "pkg install ", "pkg update",
            "python ", "pip install ", "git status", "git pull",
            "git clone ", "docker ps", "systemctl status ", "journalctl -u ",
            "tail -f ", "head -n ", "chmod +x ", "chown ", "mkdir -p ",
            "rm -rf ", "cp -r ", "mv ", "nano ", "vim ", "htop", "top",
            "df -h", "du -sh ", "free -h", "ps aux", "kill ", "ping ",
            "netstat -tulpn", "ss -tulpn", "ip addr", "env", "export ",
            "echo ", "history", "exit", "clear", "tmux", "screen"};

    public static List<String> autocompleteCandidates(Context c,
                                                      String prefix) {
        List<String> out = new ArrayList<>();
        String p = prefix == null ? "" : prefix.trim().toLowerCase(Locale.US);
        // Shell history (most recent first, de-duplicated).
        File history = new File(TerminalHub.homeDir(c), ".bash_history");
        String[] lines = TerminalHub.readFile(history).split("\n");
        for (int i = lines.length - 1; i >= 0 && out.size() < 60; i--) {
            String line = lines[i].trim();
            if (line.length() < 2 || out.contains(line)) continue;
            if (p.isEmpty() || line.toLowerCase(Locale.US).startsWith(p))
                out.add(line);
        }
        JSONArray hosts = TerminalHub.loadHostsMigrated(c);
        for (int i = 0; i < hosts.length(); i++) {
            JSONObject h = hosts.optJSONObject(i);
            if (h == null) continue;
            String cmd = "ssh " + h.optString("username") + "@"
                    + h.optString("host");
            if ((p.isEmpty() || cmd.startsWith(p)) && !out.contains(cmd))
                out.add(cmd);
        }
        JSONArray snippets = TerminalHub.loadArray(c, "snippets");
        for (int i = 0; i < snippets.length(); i++) {
            JSONObject sn = snippets.optJSONObject(i);
            if (sn == null) continue;
            String first = sn.optString("script").split("\n")[0].trim();
            if (first.length() > 1 && (p.isEmpty()
                    || first.toLowerCase(Locale.US).startsWith(p))
                    && !out.contains(first))
                out.add(first);
        }
        for (String cmd : COMMON_COMMANDS) {
            if ((p.isEmpty() || cmd.startsWith(p)) && !out.contains(cmd))
                out.add(cmd);
        }
        return out.size() > 40 ? out.subList(0, 40) : out;
    }

    // ------------------------------------------------------------------
    // Port-forward real process state (pid file per rule)
    // ------------------------------------------------------------------

    public static File pfPidFile(Context c, String ruleId) {
        File dir = new File(c.getFilesDir(), "terminal_pf");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, ruleId + ".pid");
    }

    /** Wrap a forward command so the ssh pid is recorded for stop/state. */
    public static String wrapForwardCommand(Context c, String ruleId,
                                            String command) {
        String body = command.endsWith("\n")
                ? command.substring(0, command.length() - 1) : command;
        // exec the final ssh so the recorded subshell pid IS the ssh
        // pid; killing it really stops the forward.
        int sshAt = body.lastIndexOf("; ssh -N");
        if (sshAt >= 0)
            body = body.substring(0, sshAt) + "; exec ssh -N"
                    + body.substring(sshAt + 8);
        return "( echo $$ > " + TerminalHub.shellQuote(
                pfPidFile(c, ruleId).getAbsolutePath()) + "; "
                + body + " )\n";
    }

    public static int pfPid(Context c, String ruleId) {
        String text = TerminalHub.readFile(pfPidFile(c, ruleId)).trim();
        try { return Integer.parseInt(text); }
        catch (NumberFormatException e) { return -1; }
    }

    /** Truthful running state: pid alive and its cmdline mentions ssh. */
    public static boolean pfRunning(Context c, String ruleId) {
        int pid = pfPid(c, ruleId);
        if (pid <= 0) return false;
        File proc = new File("/proc/" + pid);
        if (!proc.exists()) return false;
        String cmdline = TerminalHub.readFile(new File(proc, "cmdline"))
                .replace('\0', ' ');
        return cmdline.contains("ssh");
    }

    /** Really stop a forward: SIGTERM its process group leader. */
    public static boolean pfStop(Context c, String ruleId) {
        int pid = pfPid(c, ruleId);
        if (pid <= 0) return false;
        try {
            android.os.Process.killProcess(pid);
        } catch (Exception ignored) { }
        // Give it a moment, then verify.
        try { Thread.sleep(250); } catch (InterruptedException ignored) { }
        boolean stopped = !pfRunning(c, ruleId);
        if (stopped) pfPidFile(c, ruleId).delete();
        return stopped;
    }

    // ------------------------------------------------------------------
    // Live session store (sessions survive leaving the activity)
    // ------------------------------------------------------------------

    public interface SessionHost {
        void onExternalSwitch(int index);
        void onExternalClose(int index);
        void onExternalCloseAll();
        void onExternalText(String text);
    }

    public static final List<TerminalSession> SESSIONS = new ArrayList<>();
    public static final Map<TerminalSession, String> LABELS = new HashMap<>();
    public static final Map<TerminalSession, String> THEMES = new HashMap<>();
    /** v23: session -> saved-host id, so the pill menu can duplicate
     *  the same host and open SFTP for that exact host. */
    public static final Map<TerminalSession, String> HOST_IDS =
            new HashMap<>();
    public static SessionHost host;
    /** PIN/biometric unlock valid until this time (epoch ms). */
    public static long unlockedUntil = 0;
    /** Screenshots allowed until this time after an unlock. */
    public static long screenshotAllowedUntil = 0;

    public static boolean isUnlocked() {
        return System.currentTimeMillis() < unlockedUntil;
    }

    public static void markUnlocked(Context c) {
        // v15 auto-lock: 0 = stay unlocked for the process, else
        // 1/5/15 minutes (default 5 when unset in old installs).
        String autoLock = TerminalHub.prefs(c)
                .getString("auto_lock_min", "5");
        int minutes = 5;
        try { minutes = Integer.parseInt(autoLock); }
        catch (NumberFormatException ignored) { }
        unlockedUntil = minutes <= 0 ? Long.MAX_VALUE
                : System.currentTimeMillis() + minutes * 60 * 1000L;
        int timer = TerminalHub.prefs(c)
                .getInt("screenshot_timer_min", 0);
        if (timer > 0)
            screenshotAllowedUntil = System.currentTimeMillis()
                    + timer * 60 * 1000L;
    }
    public static String pendingText;
    public static int pendingSwitch = -1;

    public static List<String> sessionLabels() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < SESSIONS.size(); i++) {
            String label = LABELS.get(SESSIONS.get(i));
            out.add(label != null ? label : "Local session " + (i + 1));
        }
        return out;
    }

    /** Start/stop the foreground service to match live sessions. */
    public static void syncService(Context c) {
        // v16: sessions always keep running after Back/detach, so
        // the foreground service runs whenever a session exists.
        // It stops only when the last session is closed (X, exit,
        // or stop-all).
        Intent intent = new Intent(c, TerminalService.class);
        if (!SESSIONS.isEmpty()) {
            intent.putExtra("labels", sessionLabels()
                    .toArray(new String[0]));
            if (Build.VERSION.SDK_INT >= 26)
                c.startForegroundService(intent);
            else
                c.startService(intent);
        } else {
            c.stopService(intent);
        }
    }
}
