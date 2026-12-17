package com.mdauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.termux.terminal.TerminalBuffer;
import com.termux.terminal.TerminalEmulator;
import com.termux.terminal.TerminalSession;
import com.termux.terminal.TerminalSessionClient;
import com.termux.view.TerminalView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * MDAuto v15 terminal depth layer (own code throughout).
 *
 * Interaction patterns (long-press directional drag, text selection
 * with handles and a floating menu, stepped pinch, two-finger fling,
 * extra-key timing) were studied from the interaction specification
 * in TERMIUS-DEEP-SCAN-V15.md and rebuilt here from scratch on top of
 * the open-source Termux terminal view/emulator. No third-party code,
 * icons, fonts or texts are copied; bundled fonts are OFL files from
 * their official sources.
 */
public final class TerminalV15 {
    private TerminalV15() {}

    // ------------------------------------------------------------------
    // Unified chrome colours (G14): one mapping for hub, terminal,
    // SFTP and dialogs, derived from the active scheme.
    // ------------------------------------------------------------------
    public static int chromeBar(TerminalThemes.Scheme s) { return s.bg; }
    public static int chromeCard(TerminalThemes.Scheme s) {
        return TerminalThemes.mix(s.bg, s.isDark() ? 0xFFFFFFFF : 0xFF000000,
                0.06f);
    }
    public static int chromeText(TerminalThemes.Scheme s) {
        // v17: neutral chrome text/icons; green is accent only.
        return s.text();
    }
    public static int chromeAccent(TerminalThemes.Scheme s) {
        return 0xFF000000 | (s.cursor & 0xFFFFFF);
    }
    public static int chromeSelection(TerminalThemes.Scheme s) {
        return s.selection;
    }

    // ------------------------------------------------------------------
    // Configurable hotkeys (H7)
    // ------------------------------------------------------------------
    public static final String[] HOTKEY_ACTIONS = {
            "close_tab", "tab_left", "tab_right", "clone_tab",
            "quick_connect", "fullscreen", "search_scrollback",
            "new_tab"};
    public static final String[] HOTKEY_LABELS = {
            "Close tab", "Previous tab", "Next tab", "Clone tab",
            "Quick connect", "Fullscreen", "Search scrollback",
            "New tab"};
    private static final int[] HOTKEY_DEFAULTS = {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_PAGE_UP,
            KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_D,
            KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_F,
            KeyEvent.KEYCODE_R, KeyEvent.KEYCODE_T};

    public static int hotkeyCode(Context c, String action) {
        for (int i = 0; i < HOTKEY_ACTIONS.length; i++) {
            if (HOTKEY_ACTIONS[i].equals(action)) {
                return TerminalHub.prefs(c).getInt(
                        "hotkey_" + action, HOTKEY_DEFAULTS[i]);
            }
        }
        return -1;
    }

    /** Action for a hardware key event, or null. Mode: Ctrl or Ctrl+Shift. */
    public static String hotkeyAction(Context c, KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN) return null;
        if (!e.isCtrlPressed()) return null;
        boolean ctrlShift = "ctrl_shift".equals(TerminalHub.prefs(c)
                .getString("hotkey_mode", "ctrl"));
        if (ctrlShift && !e.isShiftPressed()) return null;
        if (!ctrlShift && e.isShiftPressed()
                && e.getKeyCode() != KeyEvent.KEYCODE_TAB) {
            // Plain-Ctrl mode still allows shifted letters to reach the
            // shell as control codes only when they are not bound.
        }
        for (String action : HOTKEY_ACTIONS) {
            if (hotkeyCode(c, action) == e.getKeyCode()) return action;
        }
        return null;
    }

    public static String keyName(int code) {
        String name = KeyEvent.keyCodeToString(code);
        return name == null ? ("KEY " + code)
                : name.replace("KEYCODE_", "");
    }

    // ------------------------------------------------------------------
    // Pattern lock (H25 / L6) — PBKDF2 hash, attempt limit, auto-lock.
    // ------------------------------------------------------------------
    public static boolean hasPattern(Context c) {
        return !TerminalHub.prefs(c).getString("pattern_hash", "").isEmpty();
    }

    public static void setPattern(Context c, String pattern) {
        SharedPreferences p = TerminalHub.prefs(c);
        if (pattern == null || pattern.isEmpty()) {
            p.edit().remove("pattern_hash").remove("pattern_salt").apply();
            return;
        }
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        p.edit()
                .putString("pattern_salt",
                        Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString("pattern_hash", patternDigest(salt, pattern))
                .apply();
    }

    public static boolean checkPattern(Context c, String pattern) {
        SharedPreferences p = TerminalHub.prefs(c);
        String saltText = p.getString("pattern_salt", "");
        String hash = p.getString("pattern_hash", "");
        if (saltText.isEmpty() || hash.isEmpty() || pattern == null)
            return false;
        try {
            byte[] salt = Base64.decode(saltText, Base64.DEFAULT);
            return MessageDigest.isEqual(
                    patternDigest(salt, pattern).getBytes(
                            StandardCharsets.UTF_8),
                    hash.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }

    private static String patternDigest(byte[] salt, String pattern) {
        try {
            PBEKeySpec spec = new PBEKeySpec(pattern.toCharArray(), salt,
                    60000, 256);
            byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
            return Base64.encodeToString(key, Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }

    /** 3x3 pattern pad drawn and handled by our own code. */
    public static class PatternView extends View {
        public interface Listener { void onPattern(String pattern); }
        private final List<Integer> path = new ArrayList<>();
        private float touchX = -1, touchY = -1;
        private Listener listener;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int accent = 0xFF21B568;
        private int dotColor = 0xFF9E9E9E;

        public PatternView(Context c) { super(c); }
        public void setListener(Listener l) { listener = l; }
        public void setColors(int accentColor, int dot) {
            accent = accentColor; dotColor = dot; invalidate();
        }
        public void clear() { path.clear(); touchX = touchY = -1; invalidate(); }

        private float cx(int i) { return getWidth() * (0.2f + 0.3f * (i % 3)); }
        private float cy(int i) { return getHeight() * (0.2f + 0.3f * (i / 3)); }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float r = Math.min(getWidth(), getHeight()) * 0.045f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(r * 0.55f);
            paint.setColor(accent);
            for (int i = 1; i < path.size(); i++) {
                canvas.drawLine(cx(path.get(i - 1)), cy(path.get(i - 1)),
                        cx(path.get(i)), cy(path.get(i)), paint);
            }
            if (!path.isEmpty() && touchX >= 0) {
                int last = path.get(path.size() - 1);
                canvas.drawLine(cx(last), cy(last), touchX, touchY, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 9; i++) {
                boolean used = path.contains(i);
                paint.setColor(used ? accent : dotColor);
                canvas.drawCircle(cx(i), cy(i), used ? r * 1.5f : r, paint);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            touchX = e.getX(); touchY = e.getY();
            float hit = Math.min(getWidth(), getHeight()) * 0.13f;
            if (e.getAction() == MotionEvent.ACTION_DOWN) path.clear();
            if (e.getAction() == MotionEvent.ACTION_DOWN
                    || e.getAction() == MotionEvent.ACTION_MOVE) {
                for (int i = 0; i < 9; i++) {
                    float dx = touchX - cx(i), dy = touchY - cy(i);
                    if (dx * dx + dy * dy < hit * hit && !path.contains(i)) {
                        // Insert skipped middle dot on straight lines.
                        if (!path.isEmpty()) {
                            int last = path.get(path.size() - 1);
                            int mid = middleDot(last, i);
                            if (mid >= 0 && !path.contains(mid)) path.add(mid);
                        }
                        path.add(i);
                        performHapticFeedback(
                                HapticFeedbackConstants.KEYBOARD_TAP);
                    }
                }
                invalidate();
                return true;
            }
            if (e.getAction() == MotionEvent.ACTION_UP
                    || e.getAction() == MotionEvent.ACTION_CANCEL) {
                StringBuilder sb = new StringBuilder();
                for (int i : path) sb.append(i);
                touchX = touchY = -1;
                invalidate();
                if (listener != null && sb.length() > 0)
                    listener.onPattern(sb.toString());
                return true;
            }
            return super.onTouchEvent(e);
        }

        private static int middleDot(int a, int b) {
            int ax = a % 3, ay = a / 3, bx = b % 3, by = b / 3;
            if ((ax + bx) % 2 == 0 && (ay + by) % 2 == 0) {
                int mid = ((ay + by) / 2) * 3 + (ax + bx) / 2;
                if (mid != a && mid != b) return mid;
            }
            return -1;
        }
    }

    /**
     * Pattern gate dialog. In set mode the user draws twice; in unlock
     * mode five wrong attempts lock the pad for 30 seconds.
     */
    public static void showPatternDialog(final Activity activity,
                                         final boolean setMode,
                                         final Runnable onSuccess) {
        final TerminalThemes.Scheme scheme =
                TerminalHub.currentScheme(activity);
        LinearLayout form = new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(activity, 16), dp(activity, 8),
                dp(activity, 16), dp(activity, 8));
        final TextView hint = new TextView(activity);
        hint.setText(setMode ? "Draw a pattern (at least 4 dots)"
                : "Draw your pattern");
        hint.setTextColor(chromeText(scheme));
        hint.setTextSize(14f);
        form.addView(hint);
        final PatternView pad = new PatternView(activity);
        pad.setColors(chromeAccent(scheme), scheme.subText());
        form.addView(pad, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 280)));
        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(setMode ? "Set pattern lock" : "Pattern lock")
                .setView(form)
                .setCancelable(!setMode ? false : true)
                .setNegativeButton("Cancel",
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int w) {
                                if (!setMode) activity.finish();
                            }
                        })
                .show();
        final String[] first = {null};
        final int[] attempts = {0};
        final long[] lockedUntil = {0};
        pad.setListener(new PatternView.Listener() {
            @Override public void onPattern(String pattern) {
                long now = System.currentTimeMillis();
                if (now < lockedUntil[0]) {
                    hint.setText("Too many attempts — wait "
                            + ((lockedUntil[0] - now) / 1000 + 1) + "s");
                    pad.clear();
                    return;
                }
                if (setMode) {
                    if (pattern.length() < 4) {
                        hint.setText("Use at least 4 dots");
                        pad.clear();
                        return;
                    }
                    if (first[0] == null) {
                        first[0] = pattern;
                        hint.setText("Draw it again to confirm");
                        pad.clear();
                    } else if (first[0].equals(pattern)) {
                        setPattern(activity, pattern);
                        TerminalHub.log(activity, "security",
                                "Pattern lock set");
                        dialog.dismiss();
                        if (onSuccess != null) onSuccess.run();
                    } else {
                        first[0] = null;
                        hint.setText("Patterns differ — start again");
                        pad.clear();
                    }
                } else if (checkPattern(activity, pattern)) {
                    TerminalV14.markUnlocked(activity);
                    dialog.dismiss();
                    if (onSuccess != null) onSuccess.run();
                } else {
                    attempts[0]++;
                    if (attempts[0] >= 5) {
                        lockedUntil[0] = now + 30000;
                        attempts[0] = 0;
                        hint.setText("Too many attempts — wait 30s");
                    } else {
                        hint.setText("Wrong pattern ("
                                + attempts[0] + "/5)");
                    }
                    pad.clear();
                }
            }
        });
    }

    static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density
                + 0.5f);
    }

    // ------------------------------------------------------------------
    // Typed snippet variables (D4): {{name}}, {{name:default}},
    // {{name=default}} (legacy), {{name:number:22}},
    // {{name:choice:a|b|c}}.
    // ------------------------------------------------------------------
    public static final class SnippetVar {
        public final String name;
        public final String type; // text | number | choice
        public final String def;
        public final List<String> choices = new ArrayList<>();
        SnippetVar(String name, String type, String def) {
            this.name = name; this.type = type; this.def = def;
        }
    }

    private static final Pattern VAR_PATTERN = Pattern.compile(
            "\\{\\{\\s*([A-Za-z0-9_]+)((?::[^}]*)|(?:=[^}]*))?\\s*\\}\\}");

    public static List<SnippetVar> parseSnippetVars(String script) {
        List<SnippetVar> out = new ArrayList<>();
        if (script == null) return out;
        Matcher m = VAR_PATTERN.matcher(script);
        while (m.find()) {
            String name = m.group(1);
            boolean seen = false;
            for (SnippetVar v : out) if (v.name.equals(name)) seen = true;
            if (seen) continue;
            String rest = m.group(2) == null ? "" : m.group(2);
            String type = "text";
            String def = "";
            List<String> choices = new ArrayList<>();
            if (rest.startsWith("=")) {
                def = rest.substring(1).trim();
            } else if (rest.startsWith(":")) {
                String body = rest.substring(1);
                String[] parts = body.split(":", 2);
                if ("number".equals(parts[0].trim())
                        || "choice".equals(parts[0].trim())
                        || "text".equals(parts[0].trim())) {
                    type = parts[0].trim();
                    def = parts.length > 1 ? parts[1].trim() : "";
                } else {
                    def = body.trim();
                }
            }
            SnippetVar var = new SnippetVar(name, type,
                    "choice".equals(type) ? "" : def);
            if ("choice".equals(type)) {
                for (String choice : def.split("\\|")) {
                    if (!choice.trim().isEmpty())
                        var.choices.add(choice.trim());
                }
            }
            out.add(var);
        }
        return out;
    }

    /** Validation error for a value, or null when valid. */
    public static String validateSnippetVar(SnippetVar var, String value) {
        String v = value == null ? "" : value.trim();
        if ("number".equals(var.type)) {
            if (v.isEmpty()) return var.name + ": a number is required";
            try {
                Double.parseDouble(v);
            } catch (NumberFormatException e) {
                return var.name + ": not a number";
            }
        } else if ("choice".equals(var.type)) {
            if (!var.choices.contains(v))
                return var.name + ": pick one of " + var.choices;
        }
        return null;
    }

    public static String substituteSnippetVars(String script,
                                               Map<String, String> values) {
        Matcher m = VAR_PATTERN.matcher(script);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String value = values.get(m.group(1));
            m.appendReplacement(sb, Matcher.quoteReplacement(
                    value == null ? "" : value));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    // ------------------------------------------------------------------
    // SSH certificates (B13 / L11): parse the OpenSSH certificate blob
    // ourselves; OpenSSH picks up "<key>-cert.pub" automatically and
    // we also pass CertificateFile explicitly.
    // ------------------------------------------------------------------
    public static File certFile(Context c, String identityId) {
        return new File(TerminalHub.keysDir(c), identityId + "-cert.pub");
    }

    public static boolean looksLikeCertificate(String text) {
        if (text == null) return false;
        String t = text.trim();
        return t.contains("-cert-v01@openssh.com")
                && parseCertificate(t) != null;
    }

    /** Parsed certificate summary, or null when invalid. */
    public static String parseCertificate(String text) {
        try {
            String[] parts = text.trim().split("\\s+");
            if (parts.length < 2
                    || !parts[0].contains("-cert-v01@openssh.com"))
                return null;
            byte[] blob = Base64.decode(parts[1], Base64.DEFAULT);
            Reader r = new Reader(blob);
            String type = r.string();
            if (!type.contains("-cert-v01@openssh.com")) return null;
            r.string(); // nonce
            if (type.startsWith("ssh-ed25519")
                    || type.startsWith("sk-ssh-ed25519")) {
                r.string(); // public key
                if (type.startsWith("sk-")) r.string(); // application
            } else if (type.startsWith("ssh-rsa")) {
                r.string(); r.string(); // e, n
            } else if (type.startsWith("ecdsa-")
                    || type.startsWith("sk-ecdsa-")) {
                r.string(); r.string(); // curve, point
                if (type.startsWith("sk-")) r.string();
            } else {
                return type + " certificate";
            }
            long serial = r.u64();
            long certType = r.u32();
            String keyId = r.string();
            byte[] principalsBlob = r.bytes();
            List<String> principals = new ArrayList<>();
            Reader pr = new Reader(principalsBlob);
            while (pr.hasMore()) principals.add(pr.string());
            long validAfter = r.u64();
            long validBefore = r.u64();
            SimpleDateFormat fmt = new SimpleDateFormat(
                    "yyyy-MM-dd HH:mm", Locale.US);
            StringBuilder sb = new StringBuilder();
            sb.append(type).append('\n');
            sb.append(certType == 2 ? "Host certificate"
                    : "User certificate");
            sb.append(" · serial ").append(serial).append('\n');
            if (!keyId.isEmpty()) sb.append("Key ID: ").append(keyId)
                    .append('\n');
            if (!principals.isEmpty())
                sb.append("Principals: ").append(principals).append('\n');
            if (validAfter > 0 && validAfter != Long.MAX_VALUE)
                sb.append("Valid from ")
                        .append(fmt.format(new Date(validAfter * 1000L)))
                        .append('\n');
            if (validBefore > 0 && validBefore != Long.MAX_VALUE
                    && validBefore < 253402300800L)
                sb.append("Valid until ")
                        .append(fmt.format(new Date(validBefore * 1000L)));
            else
                sb.append("No expiry");
            long now = System.currentTimeMillis() / 1000L;
            if (validBefore > 0 && validBefore < now)
                sb.append("\nEXPIRED");
            return sb.toString().trim();
        } catch (Exception e) {
            return null;
        }
    }

    private static final class Reader {
        private final byte[] data;
        private int pos;
        Reader(byte[] data) { this.data = data; }
        boolean hasMore() { return pos < data.length; }
        long u32() {
            long v = ((data[pos] & 0xFFL) << 24)
                    | ((data[pos + 1] & 0xFFL) << 16)
                    | ((data[pos + 2] & 0xFFL) << 8)
                    | (data[pos + 3] & 0xFFL);
            pos += 4;
            return v;
        }
        long u64() {
            long hi = u32();
            long lo = u32();
            return (hi << 32) | lo;
        }
        byte[] bytes() {
            int len = (int) u32();
            if (len < 0 || pos + len > data.length)
                throw new IllegalArgumentException("bad length");
            byte[] out = new byte[len];
            System.arraycopy(data, pos, out, 0, len);
            pos += len;
            return out;
        }
        String string() {
            return new String(bytes(), StandardCharsets.UTF_8);
        }
    }

    // ------------------------------------------------------------------
    // OS detection with explicit consent (A11 / H21). Own badge:
    // a letter in a coloured circle, never a copied logo.
    // ------------------------------------------------------------------
    public static String osBadgeLetter(String os) {
        if (os == null || os.isEmpty()) return "";
        String o = os.toLowerCase(Locale.US);
        if (o.contains("ubuntu")) return "U";
        if (o.contains("debian")) return "D";
        if (o.contains("arch")) return "A";
        if (o.contains("fedora")) return "F";
        if (o.contains("centos") || o.contains("rocky")
                || o.contains("alma") || o.contains("rhel")) return "R";
        if (o.contains("alpine")) return "a";
        if (o.contains("mac") || o.contains("darwin")) return "M";
        if (o.contains("windows")) return "W";
        if (o.contains("freebsd") || o.contains("openbsd")
                || o.contains("netbsd")) return "B";
        if (o.contains("linux")) return "L";
        return o.substring(0, 1).toUpperCase(Locale.US);
    }

    public static int osBadgeColor(String os) {
        String letter = osBadgeLetter(os);
        if (letter.isEmpty()) return 0xFF607D8B;
        int[] palette = {0xFFE95420, 0xFFD70A53, 0xFF1793D1, 0xFF51A2DA,
                0xFFEE0000, 0xFF0D597F, 0xFF555555, 0xFF00ADEF,
                0xFFAB2B28, 0xFFFCC624};
        return palette[Math.abs(letter.hashCode()) % palette.length];
    }

    /** Family name from /etc/os-release + uname output. */
    public static String parseOsFamily(String output) {
        if (output == null) return "";
        String lower = output.toLowerCase(Locale.US);
        String[] ids = {"ubuntu", "debian", "arch", "fedora", "centos",
                "rocky", "almalinux", "rhel", "alpine", "opensuse",
                "suse", "gentoo", "raspbian", "freebsd", "openbsd",
                "netbsd", "darwin", "windows", "linux"};
        for (String id : ids) {
            if (lower.contains("id=\"" + id + "\"")
                    || lower.contains("id=" + id)
                    || lower.contains(id)) {
                if ("darwin".equals(id)) return "macOS";
                if ("almalinux".equals(id)) return "AlmaLinux";
                return id.substring(0, 1).toUpperCase(Locale.US)
                        + id.substring(1);
            }
        }
        return "";
    }

    // ------------------------------------------------------------------
    // Internal ssh-agent (K8) + PQC probe (H20). The agent runs from
    // the embedded bootstrap; keys live only in agent memory with a
    // lifetime, passphrases are asked by ssh-add in the terminal.
    // ------------------------------------------------------------------
    public static File prefixDir(Context c) {
        return new File(c.getFilesDir(), "usr");
    }

    public static String agentSocket(Context c) {
        return TerminalHub.prefs(c).getString("agent_sock", "");
    }

    public interface TextCallback { void onText(String text); }

    /** Run a bootstrap binary, return combined output (blocking). */
    public static String runBootstrap(Context c, String[] argv,
                                      Map<String, String> extraEnv,
                                      int timeoutSec) {
        try {
            File prefix = prefixDir(c);
            ProcessBuilder pb = new ProcessBuilder(argv);
            Map<String, String> env = pb.environment();
            env.put("HOME", TerminalHub.homeDir(c).getAbsolutePath());
            env.put("PREFIX", prefix.getAbsolutePath());
            env.put("PATH", prefix.getAbsolutePath() + "/bin:/system/bin");
            env.put("LD_LIBRARY_PATH", prefix.getAbsolutePath() + "/lib");
            env.put("TMPDIR", prefix.getAbsolutePath() + "/tmp");
            if (extraEnv != null) env.putAll(extraEnv);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            final StringBuilder out = new StringBuilder();
            final BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(),
                            StandardCharsets.UTF_8));
            Thread pump = new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            synchronized (out) {
                                out.append(line).append('\n');
                            }
                        }
                    } catch (Exception ignored) { }
                }
            });
            pump.start();
            boolean done;
            if (Build.VERSION.SDK_INT >= 26) {
                done = process.waitFor(timeoutSec,
                        java.util.concurrent.TimeUnit.SECONDS);
            } else {
                Thread.sleep(Math.min(timeoutSec, 5) * 200L);
                done = true;
                try { process.exitValue(); } catch (Exception e) {
                    done = false;
                }
            }
            if (!done) process.destroy();
            pump.join(1500);
            synchronized (out) { return out.toString().trim(); }
        } catch (Exception e) {
            return "error: " + e.getMessage();
        }
    }

    public static void startAgent(final Context c,
                                  final TextCallback callback) {
        new Thread(new Runnable() {
            @Override public void run() {
                String sshAgent = new File(prefixDir(c),
                        "bin/ssh-agent").getAbsolutePath();
                String out = runBootstrap(c,
                        new String[]{sshAgent, "-s"}, null, 10);
                String sock = "";
                String pid = "";
                for (String line : out.split("\n")) {
                    if (line.startsWith("SSH_AUTH_SOCK=")) {
                        sock = line.substring(14).split(";")[0];
                    } else if (line.startsWith("SSH_AGENT_PID=")) {
                        pid = line.substring(14).split(";")[0];
                    }
                }
                final String result;
                if (!sock.isEmpty()) {
                    TerminalHub.prefs(c).edit()
                            .putString("agent_sock", sock)
                            .putString("agent_pid", pid).apply();
                    TerminalHub.log(c, "agent", "ssh-agent started");
                    result = "Agent running\nSSH_AUTH_SOCK=" + sock
                            + "\nPID " + pid;
                } else {
                    result = "Could not start ssh-agent "
                            + "(install OpenSSH first: pkg install openssh)\n"
                            + out;
                }
                postText(callback, result);
            }
        }).start();
    }

    public static void agentList(final Context c,
                                 final TextCallback callback) {
        new Thread(new Runnable() {
            @Override public void run() {
                String sock = agentSocket(c);
                if (sock.isEmpty()) {
                    postText(callback, "Agent is not running");
                    return;
                }
                Map<String, String> env = new HashMap<>();
                env.put("SSH_AUTH_SOCK", sock);
                String out = runBootstrap(c, new String[]{
                        new File(prefixDir(c), "bin/ssh-add")
                                .getAbsolutePath(), "-l"}, env, 10);
                postText(callback, out.isEmpty()
                        ? "No keys in agent" : out);
            }
        }).start();
    }

    /** Command typed into a terminal so ssh-add can ask a passphrase. */
    public static String agentAddCommand(Context c, File keyFile,
                                         int lifetimeMinutes) {
        StringBuilder cmd = new StringBuilder();
        String sock = agentSocket(c);
        if (!sock.isEmpty())
            cmd.append("export SSH_AUTH_SOCK=")
                    .append(TerminalHub.shellQuote(sock)).append("; ");
        cmd.append("ssh-add");
        if (lifetimeMinutes > 0)
            cmd.append(" -t ").append(lifetimeMinutes * 60);
        cmd.append(' ').append(TerminalHub.shellQuote(
                keyFile.getAbsolutePath())).append('\n');
        return cmd.toString();
    }

    public static void agentClear(final Context c,
                                  final TextCallback callback) {
        new Thread(new Runnable() {
            @Override public void run() {
                String sock = agentSocket(c);
                if (!sock.isEmpty()) {
                    Map<String, String> env = new HashMap<>();
                    env.put("SSH_AUTH_SOCK", sock);
                    runBootstrap(c, new String[]{
                            new File(prefixDir(c), "bin/ssh-add")
                                    .getAbsolutePath(), "-D"}, env, 10);
                }
                TerminalHub.log(c, "agent", "Agent keys removed");
                postText(callback, "All keys removed from agent");
            }
        }).start();
    }

    public static void agentStop(final Context c,
                                 final TextCallback callback) {
        new Thread(new Runnable() {
            @Override public void run() {
                String pid = TerminalHub.prefs(c)
                        .getString("agent_pid", "");
                if (!pid.isEmpty()) {
                    try {
                        android.os.Process.killProcess(
                                Integer.parseInt(pid));
                    } catch (Exception ignored) { }
                }
                TerminalHub.prefs(c).edit().remove("agent_sock")
                        .remove("agent_pid").apply();
                TerminalHub.log(c, "agent", "ssh-agent stopped");
                postText(callback, "Agent stopped");
            }
        }).start();
    }

    /** Probe OpenSSH for post-quantum KEX; caches the result. */
    public static void probePqc(final Context c,
                                final TextCallback callback) {
        new Thread(new Runnable() {
            @Override public void run() {
                String out = runBootstrap(c, new String[]{
                        new File(prefixDir(c), "bin/ssh")
                                .getAbsolutePath(), "-Q", "kex"}, null, 10);
                List<String> pq = new ArrayList<>();
                for (String line : out.split("\n")) {
                    String algo = line.trim();
                    if (algo.contains("sntrup") || algo.contains("mlkem")
                            || algo.contains("kyber"))
                        pq.add(algo);
                }
                TerminalHub.prefs(c).edit()
                        .putString("pqc_algos", join(pq, ","))
                        .putBoolean("pqc_probed", true).apply();
                postText(callback, pq.isEmpty()
                        ? "No post-quantum KEX in this OpenSSH build:\n"
                        + out
                        : "Post-quantum KEX available: " + pq);
            }
        }).start();
    }

    static String join(List<String> items, String sep) {
        StringBuilder sb = new StringBuilder();
        for (String item : items) {
            if (sb.length() > 0) sb.append(sep);
            sb.append(item);
        }
        return sb.toString();
    }

    private static void postText(final TextCallback callback,
                                 final String text) {
        if (callback == null) return;
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() { callback.onText(text); }
        });
    }

    // ------------------------------------------------------------------
    // Diagnostics panel (H35) — local only, shared only by the user.
    // ------------------------------------------------------------------
    public static String diagnosticsText(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append("MDAuto terminal diagnostics (v15)\n");
        sb.append("Android ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT)
                .append(") · ").append(Build.MODEL).append('\n');
        File prefix = prefixDir(c);
        sb.append("Bootstrap: ").append(new File(prefix, "bin/bash")
                .isFile() ? "installed" : "not installed yet").append('\n');
        sb.append("OpenSSH binary: ").append(new File(prefix, "bin/ssh")
                .isFile() ? "present" : "not installed (pkg install openssh)")
                .append('\n');
        sb.append("JSch: bundled (SFTP)\n");
        sb.append("Sessions: ").append(TerminalV14.SESSIONS.size())
                .append(" live\n");
        JSONArray rules = TerminalHub.loadArray(c, "pf_rules");
        int running = 0;
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            if (rule != null && TerminalV14.pfRunning(c,
                    rule.optString("id"))) running++;
        }
        sb.append("Port forwards: ").append(running).append(" running / ")
                .append(rules.length()).append(" rules\n");
        sb.append("Hosts: ").append(TerminalHub.loadHostsMigrated(c)
                .length()).append(" · Identities: ")
                .append(TerminalHub.loadArray(c, "identities").length())
                .append(" · Snippets: ")
                .append(TerminalHub.loadArray(c, "snippets").length())
                .append('\n');
        sb.append("Agent: ").append(agentSocket(c).isEmpty()
                ? "not running" : "running").append('\n');
        SharedPreferences p = TerminalHub.prefs(c);
        sb.append("PQC KEX: ").append(!p.getBoolean("pqc_probed", false)
                ? "not probed yet"
                : p.getString("pqc_algos", "").isEmpty()
                ? "not in this OpenSSH build"
                : p.getString("pqc_algos", "")).append('\n');
        sb.append("Theme: ").append(TerminalHub.currentScheme(c).name)
                .append(" · Font: ")
                .append(p.getString("font_asset", "system mono"))
                .append('\n');
        sb.append("Identity passwords are never stored. "
                + "No diagnostics data is sent anywhere.\n");
        String log = TerminalHub.readLog(c);
        String[] lines = log.split("\n");
        sb.append("\nLast log lines:\n");
        int from = Math.max(0, lines.length - 15);
        for (int i = from; i < lines.length; i++)
            sb.append(lines[i]).append('\n');
        return sb.toString();
    }

    public static void showDiagnostics(final Activity activity) {
        final String text = diagnosticsText(activity);
        ScrollView scroll = new ScrollView(activity);
        TextView view = new TextView(activity);
        view.setText(text);
        view.setTextSize(12f);
        view.setTypeface(android.graphics.Typeface.MONOSPACE);
        view.setPadding(dp(activity, 16), dp(activity, 12),
                dp(activity, 16), dp(activity, 12));
        scroll.addView(view);
        new AlertDialog.Builder(activity)
                .setTitle("Diagnostics")
                .setView(scroll)
                .setPositiveButton("Share log",
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int w) {
                                Intent share = new Intent(
                                        Intent.ACTION_SEND);
                                share.setType("text/plain");
                                share.putExtra(Intent.EXTRA_SUBJECT,
                                        "MDAuto terminal diagnostics");
                                share.putExtra(Intent.EXTRA_TEXT, text);
                                try {
                                    activity.startActivity(
                                            Intent.createChooser(share,
                                                    "Share diagnostics"));
                                } catch (Exception e) {
                                    copy(activity, "diagnostics", text);
                                }
                            }
                        })
                .setNeutralButton("Probe PQC",
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int w) {
                                probePqc(activity, new TextCallback() {
                                    @Override public void onText(String t) {
                                        Toast.makeText(activity, t,
                                                Toast.LENGTH_LONG).show();
                                    }
                                });
                            }
                        })
                .setNegativeButton("Close", null)
                .show();
    }

    static void copy(Context c, String label, String value) {
        ClipboardManager cm = (ClipboardManager)
                c.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null)
            cm.setPrimaryClip(ClipData.newPlainText(label, value));
        Toast.makeText(c, "Copied", Toast.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------------------
    // Help (H34) + onboarding (J7) — our own texts.
    // ------------------------------------------------------------------
    public static final String HELP_TEXT =
            "Terminal gestures\n"
            + "• Long-press (250ms, 500ms in scrollback) arms the "
            + "directional gesture: drag to send arrow keys — farther "
            + "means faster (3 speeds). Release without dragging to "
            + "select text.\n"
            + "• Selection: drag the handles; the floating menu is "
            + "COPY / PASTE / SELECT ALL (PASTE / SELECT / SELECT ALL "
            + "in paste mode) depending on the "
            + "state. On an empty row you get Paste mode.\n"
            + "• Double-tap sends Tab (shell completion).\n"
            + "• Single tap opens a tapped URL menu, otherwise shows "
            + "the keyboard (or reports a mouse click when the program "
            + "asked for mouse reporting).\n"
            + "• Pinch changes the font one step at a time.\n"
            + "• One finger scrolls the scrollback with fling; a "
            + "two-finger fling sends Home / End / Page Up / Page Down.\n\n"
            + "Extra keys\n"
            + "• Keys fire when released; hold to repeat (after 500ms, "
            + "then at the Cursor speed interval). Action keys such as "
            + "Hide, Close, Snippets, SFTP and Fullscreen do not repeat.\n"
            + "• Ctrl / Alt are three-state: off, once, locked. AC "
            + "(autocomplete) stays as you left it.\n\n"
            + "Hosts, keys and data\n"
            + "• Import an ~/.ssh/config from the hosts screen; export "
            + "or import all terminal data as JSON (private keys only "
            + "inside a passphrase-encrypted bundle).\n"
            + "• Identity passwords are never stored — ssh asks in the "
            + "terminal. SSH certificates can be attached to a key in "
            + "the keychain.\n"
            + "• Jump hosts use each hop's own key. The internal "
            + "ssh-agent keeps keys in memory only, with a lifetime.\n\n"
            + "Snippets\n"
            + "• Variables: {{name}}, {{name:default}}, "
            + "{{name:number:22}}, {{name:choice:a|b}}. They are asked "
            + "one by one with a script preview.\n\n"
            + "Privacy\n"
            + "• No account, no cloud sync, no diagnostics upload. "
            + "OS detection runs only when you tap it for a host and "
            + "confirm. Shell history is never imported.";

    public static void showHelp(Activity activity) {
        ScrollView scroll = new ScrollView(activity);
        TextView view = new TextView(activity);
        view.setText(HELP_TEXT);
        view.setTextSize(14f);
        view.setPadding(dp(activity, 16), dp(activity, 12),
                dp(activity, 16), dp(activity, 12));
        scroll.addView(view);
        new AlertDialog.Builder(activity)
                .setTitle("Help & feedback")
                .setView(scroll)
                .setPositiveButton("Share log for a bug report",
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int w) {
                                showDiagnostics(activity);
                            }
                        })
                .setNegativeButton("Close", null)
                .show();
    }

    /** Three-page first-run terminal guide; skippable, re-openable. */
    public static void showOnboarding(final Activity activity,
                                      final Runnable onDone) {
        final String[] pages = {
                "Directional gesture\n\nLong-press the terminal and "
                        + "drag: arrow keys are sent, faster the farther "
                        + "you drag. Release without dragging to select "
                        + "text instead.",
                "Text selection\n\nDrag the handles to adjust. The "
                        + "floating menu offers COPY, PASTE, SELECT and "
                        + "SELECT ALL. Long-press an empty row for Paste "
                        + "mode.",
                "Keys and taps\n\nDouble-tap sends Tab. Pinch steps "
                        + "the font size. A two-finger fling sends Home, "
                        + "End, Page Up or Page Down. Ctrl and Alt can "
                        + "be one-shot or locked."};
        final int[] page = {0};
        final TextView view = new TextView(activity);
        view.setText(pages[0]);
        view.setTextSize(15f);
        view.setPadding(dp(activity, 20), dp(activity, 16),
                dp(activity, 20), dp(activity, 16));
        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Terminal guide 1/3")
                .setView(view)
                .setPositiveButton("Next", null)
                .setNegativeButton("Skip", null)
                .show();
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                TerminalHub.prefs(activity).edit()
                        .putBoolean("onboarding_done", true).apply();
                if (onDone != null) onDone.run();
            }
        });
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        page[0]++;
                        if (page[0] >= pages.length) {
                            dialog.dismiss();
                        } else {
                            view.setText(pages[page[0]]);
                            dialog.setTitle("Terminal guide "
                                    + (page[0] + 1) + "/3");
                            if (page[0] == pages.length - 1)
                                dialog.getButton(
                                        AlertDialog.BUTTON_POSITIVE)
                                        .setText("Done");
                        }
                    }
                });
    }

    // ------------------------------------------------------------------
    // Real Quick Connect (M3): user@host:port with history and host
    // suggestions, reachable from the launcher shortcut and hotkey.
    // ------------------------------------------------------------------
    public interface QuickConnectCallback {
        void onQuickConnect(String label, String command);
    }

    public static void showQuickConnect(final Activity activity,
                                        final QuickConnectCallback cb) {
        LinearLayout form = new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(activity, 16), dp(activity, 8),
                dp(activity, 16), dp(activity, 8));
        final EditText field = new EditText(activity);
        field.setHint("user@host:port");
        field.setSingleLine(true);
        form.addView(field);
        final SharedPreferences prefs = TerminalHub.prefs(activity);
        String history = prefs.getString("quick_history", "");
        if (!history.isEmpty()) {
            TextView title = new TextView(activity);
            title.setText("Recent");
            title.setPadding(0, dp(activity, 10), 0, dp(activity, 4));
            form.addView(title);
            for (final String entry : history.split("\n")) {
                if (entry.trim().isEmpty()) continue;
                Button b = new Button(activity);
                b.setText(entry);
                b.setAllCaps(false);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        field.setText(entry);
                    }
                });
                form.addView(b);
            }
        }
        JSONArray hosts = TerminalHub.loadHostsMigrated(activity);
        if (hosts.length() > 0) {
            TextView title = new TextView(activity);
            title.setText("Saved hosts");
            title.setPadding(0, dp(activity, 10), 0, dp(activity, 4));
            form.addView(title);
            int shown = 0;
            for (int i = 0; i < hosts.length() && shown < 6; i++) {
                JSONObject h = hosts.optJSONObject(i);
                if (h == null) continue;
                final String spec = (h.optString("username").isEmpty()
                        ? "" : h.optString("username") + "@")
                        + h.optString("host")
                        + (h.optInt("port", 22) != 22
                        ? ":" + h.optInt("port", 22) : "");
                Button b = new Button(activity);
                String label = h.optString("label").isEmpty()
                        ? spec : h.optString("label") + "  ·  " + spec;
                b.setText(label);
                b.setAllCaps(false);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        field.setText(spec);
                    }
                });
                form.addView(b);
                shown++;
            }
        }
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(form);
        new AlertDialog.Builder(activity)
                .setTitle("Quick connect")
                .setView(scroll)
                .setPositiveButton("Connect",
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int w) {
                                String spec = field.getText().toString()
                                        .trim();
                                if (spec.isEmpty()) return;
                                JSONObject h = parseQuickSpec(spec);
                                if (h == null) return;
                                List<String> hist = new ArrayList<>();
                                hist.add(spec);
                                for (String old : prefs.getString(
                                        "quick_history", "").split("\n")) {
                                    if (!old.isEmpty()
                                            && !hist.contains(old)
                                            && hist.size() < 8)
                                        hist.add(old);
                                }
                                prefs.edit().putString("quick_history",
                                        join(hist, "\n")).apply();
                                TerminalHub.log(activity, "ssh",
                                        "Quick connect " + spec);
                                cb.onQuickConnect(
                                        h.optString("host"),
                                        TerminalHub.buildConnectCommand(
                                                activity, h));
                            }
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static JSONObject parseQuickSpec(String spec) {
        try {
            JSONObject h = new JSONObject();
            String user = "";
            String rest = spec.trim();
            int at = rest.lastIndexOf('@');
            if (at > 0) {
                user = rest.substring(0, at);
                rest = rest.substring(at + 1);
            }
            int port = 22;
            // IPv6 literal [::1]:2222 support.
            if (rest.startsWith("[")) {
                int close = rest.indexOf(']');
                if (close > 0) {
                    String inside = rest.substring(1, close);
                    String tail = rest.substring(close + 1);
                    if (tail.startsWith(":")) {
                        try {
                            port = Integer.parseInt(tail.substring(1));
                        } catch (NumberFormatException ignored) { }
                    }
                    rest = inside;
                }
            } else {
                int colon = rest.lastIndexOf(':');
                if (colon > 0) {
                    try {
                        port = Integer.parseInt(rest.substring(colon + 1));
                        rest = rest.substring(0, colon);
                    } catch (NumberFormatException ignored) { }
                }
            }
            if (rest.isEmpty()) return null;
            h.put("label", rest);
            h.put("host", rest);
            h.put("username", user);
            h.put("port", port);
            h.put("auth", "password");
            return h;
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Home-screen widget (M5): favourite hosts + live sessions.
    // No sensitive data is shown on the widget.
    // ------------------------------------------------------------------
    public static class HostWidgetProvider extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager manager,
                                       int[] ids) {
            for (int id : ids) updateWidget(c, manager, id);
        }

        public static void refreshAll(Context c) {
            try {
                AppWidgetManager manager = AppWidgetManager.getInstance(c);
                int[] ids = manager.getAppWidgetIds(new ComponentName(c,
                        HostWidgetProvider.class));
                for (int id : ids) updateWidget(c, manager, id);
            } catch (Exception ignored) { }
        }

        private static void updateWidget(Context c,
                                         AppWidgetManager manager, int id) {
            RemoteViews views = new RemoteViews(c.getPackageName(),
                    R.layout.widget_terminal_hosts);
            JSONArray hosts = TerminalHub.loadHostsMigrated(c);
            JSONObject favourite = null;
            JSONObject recent = null;
            for (int i = 0; i < hosts.length(); i++) {
                JSONObject h = hosts.optJSONObject(i);
                if (h == null) continue;
                if (favourite == null && h.optBoolean("favorite"))
                    favourite = h;
                if (recent == null || h.optLong("lastConnected")
                        > recent.optLong("lastConnected")) recent = h;
            }
            JSONObject target = favourite != null ? favourite : recent;
            String label = target == null ? "No hosts yet"
                    : target.optString("label").isEmpty()
                    ? target.optString("host") : target.optString("label");
            int sessions = TerminalV14.SESSIONS.size();
            views.setTextViewText(R.id.widget_host_label, label);
            views.setTextViewText(R.id.widget_session_label,
                    sessions == 0 ? "No live sessions"
                            : sessions + " live session"
                            + (sessions == 1 ? "" : "s"));
            Intent open = new Intent(c, TerminalActivity.class);
            views.setOnClickPendingIntent(R.id.widget_open_terminal,
                    pending(c, open, 7101));
            Intent quick = new Intent(c, TerminalActivity.class);
            quick.putExtra("quick_connect", true);
            views.setOnClickPendingIntent(R.id.widget_quick_connect,
                    pending(c, quick, 7102));
            if (target != null) {
                Intent connect = new Intent(c, TerminalActivity.class);
                connect.putExtra("host_id", target.optString("id"));
                views.setOnClickPendingIntent(R.id.widget_host_label,
                        pending(c, connect, 7103));
            }
            manager.updateAppWidget(id, views);
        }

        private static android.app.PendingIntent pending(Context c,
                                                         Intent intent,
                                                         int code) {
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23)
                flags |= android.app.PendingIntent.FLAG_IMMUTABLE;
            return android.app.PendingIntent.getActivity(c, code, intent,
                    flags);
        }
    }

    // ------------------------------------------------------------------
    // Forward autostart after boot (M8): opt-in, forwards only, never
    // interactive host connections. Sessions are created headless and
    // kept by the foreground service; opening the terminal attaches.
    // ------------------------------------------------------------------
    public static void onBoot(final Context c) {
        if (!TerminalHub.prefs(c).getBoolean("boot_forwards", false))
            return;
        JSONArray rules = TerminalHub.loadArray(c, "pf_rules");
        JSONArray hosts = TerminalHub.loadHostsMigrated(c);
        File prefix = prefixDir(c);
        File bash = new File(prefix, "bin/bash");
        if (!bash.isFile()) return;
        int started = 0;
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            if (rule == null || !rule.optBoolean("autoForwarding"))
                continue;
            if (TerminalV14.pfRunning(c, rule.optString("id"))) continue;
            JSONObject host = TerminalHub.findById(hosts,
                    rule.optString("hostId"));
            if (host == null) continue;
            final String command = TerminalHub.buildForwardCommand(
                    c, rule, host);
            String label = "PF: " + rule.optString("label");
            List<String> env = new ArrayList<>();
            env.add("TERM=xterm-256color");
            env.add("HOME=" + TerminalHub.homeDir(c).getAbsolutePath());
            env.add("PREFIX=" + prefix.getAbsolutePath());
            env.add("PATH=" + prefix.getAbsolutePath()
                    + "/bin:" + prefix.getAbsolutePath()
                    + "/bin/applets:/system/bin");
            env.add("LD_LIBRARY_PATH=" + prefix.getAbsolutePath() + "/lib");
            env.add("TMPDIR=" + prefix.getAbsolutePath() + "/tmp");
            env.add("LANG=en_US.UTF-8");
            env.add("SHELL=" + bash.getAbsolutePath());
            env.add("LD_PRELOAD=" + prefix.getAbsolutePath()
                    + "/lib/libtermux-exec-ld-preload.so");
            try {
                final TerminalSession created = new TerminalSession(
                        bash.getAbsolutePath(),
                        TerminalHub.homeDir(c).getAbsolutePath(),
                        new String[]{bash.getAbsolutePath(), "-l"},
                        env.toArray(new String[0]), 2000,
                        new HeadlessClient(c));
                TerminalV14.SESSIONS.add(created);
                TerminalV14.LABELS.put(created, label);
                new Handler(Looper.getMainLooper()).postDelayed(
                        new Runnable() {
                            @Override public void run() {
                                created.write(command);
                            }
                        }, 1500 + started * 700L);
                started++;
            } catch (Throwable ignored) { }
        }
        if (started > 0) {
            TerminalHub.log(c, "pf", "Boot forwards started: " + started);
            TerminalV14.syncService(c);
            HostWidgetProvider.refreshAll(c);
        }
    }

    private static final class HeadlessClient
            implements TerminalSessionClient {
        private final Context context;
        HeadlessClient(Context c) { context = c.getApplicationContext(); }
        @Override public void onTextChanged(TerminalSession s) { }
        @Override public void onTitleChanged(TerminalSession s) { }
        @Override public void onSessionFinished(TerminalSession s) {
            TerminalV14.SESSIONS.remove(s);
            TerminalV14.LABELS.remove(s);
            TerminalV14.THEMES.remove(s);
            TerminalV14.HOST_IDS.remove(s);
            TerminalV14.syncService(context);
            HostWidgetProvider.refreshAll(context);
        }
        @Override public void onCopyTextToClipboard(TerminalSession s,
                                                    String text) { }
        @Override public void onPasteTextFromClipboard(
                TerminalSession s) { }
        @Override public void onBell(TerminalSession s) { }
        @Override public void onColorsChanged(TerminalSession s) { }
        @Override public void onTerminalCursorStateChange(boolean b) { }
        @Override public void setTerminalShellPid(TerminalSession s,
                                                  int pid) { }
        @Override public Integer getTerminalCursorStyle() { return 0; }
        @Override public void logError(String t, String m) { }
        @Override public void logWarn(String t, String m) { }
        @Override public void logInfo(String t, String m) { }
        @Override public void logDebug(String t, String m) { }
        @Override public void logVerbose(String t, String m) { }
        @Override public void logStackTraceWithMessage(String t, String m,
                                                       Exception e) { }
        @Override public void logStackTrace(String t, Exception e) { }
        @Override public boolean hasLogLevelDebug() { return false; }
        @Override public boolean hasLogLevelVerbose() { return false; }
    }

    // ------------------------------------------------------------------
    // Exact terminal interaction layer (scan section 5).
    //
    // A transparent overlay above the Termux TerminalView owns every
    // touch so the behaviour matches the specification precisely:
    //  - custom long-press timer 250ms (500ms in scrollback),
    //    cancelled by touch-slop movement;
    //  - armed state with live overlay; drag >10dp sends arrow keys
    //    at 3 speeds (900/300/100ms, distance scaled to 110dp,
    //    13dp hysteresis back to centre);
    //  - release without drag starts selection: +/-3 char widths on
    //    text (Copy mode) or a single middle handle on an empty row
    //    (Paste mode);
    //  - Material-style handles, edge auto-scroll every 50ms,
    //    selection colour from the theme;
    //  - floating menu Copy/Paste/Select/Select all, conditional on
    //    mode and clipboard, anchored to the selection rect;
    //  - double-tap = Tab; single tap = URL menu, else mouse report
    //    or keyboard; stepped pinch 1.25/0.8; one-finger row scroll
    //    with remainder + fling; two-finger fling = Home/End/PgUp/
    //    PgDn with a toast.
    // ------------------------------------------------------------------
    public interface InteractionHost {
        TerminalView terminalView();
        TerminalThemes.Scheme scheme();
        void sendKeyCode(int keyCode);
        // Directional-drag arrows are plain arrow keys: no
        // Ctrl/Alt toggle state is applied and the view snaps
        // to the bottom first (reference behaviour).
        void sendArrowKeyCode(int keyCode);
        void pasteFromClipboard();
        boolean clipboardHasText();
        void showKeyboard();
        void fontStep(int direction);
        boolean pinchZoomEnabled();
        boolean twoFingerEnabled();
    }

    public static class InteractionOverlay extends View {
        private final InteractionHost host;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;
        private final int touchSlop;

        // Gesture state
        private float downX, downY, lastX, lastY;
        private long downTime;
        private boolean movedBeyondSlop;
        private boolean armed;
        private boolean dragFired;
        private int dragDir = -1; // shown dir: 0 left 1 right 2 up 3 down
        private int dragLevel = 1;
        private float dragProgress;
        // Arrow-drag detector state (v19, source-derived): ARMED
        // until the dominant axis reaches 10dp, then ACTIVE.
        private boolean dragActive;
        private float anchorX, anchorY;
        private long dragResetTime;
        private float dragPeak = -1f;
        private int dragCurrentDir = -1;
        private float dragPrevDist, dragSuppressed, dragBonus;
        private long dragSpeed1Time;
        private int dragSpeed; // 0..3 -> repeat 0/900/300/100ms
        // Last overlay state actually drawn; redraws are skipped
        // while direction/level/progress are unchanged (the
        // reference only notifies on a change beyond 0.001).
        private int shownDir = -2;
        private int shownLevel = -1;
        private float shownProgress = -1f;
        private int activePointerId;
        private boolean secondPointerSeen;
        private float scrollRemainder;
        private float velocityY;
        private long lastMoveTime;
        private float lastTapX = -10000, lastTapY = -10000;
        private long lastTapTime;
        private Runnable pendingSingleTap;
        private Runnable longPressTimer;
        private Runnable arrowRepeater;
        private Runnable flingRunnable;
        private float flingVelocity;
        private float flingRemainder;

        // Two-finger state
        private float twoStartX, twoStartY, twoLastX, twoLastY;
        private float pinchStartDist, pinchFactor;
        private boolean pinchStepped;
        private long twoStartTime;
        private float twoVelX, twoVelY;
        private long twoLastTime;

        // Selection state (absolute rows: 0 = first screen row,
        // negative = scrollback)
        private boolean selectionActive;
        private boolean pasteMode;
        private int selStartCol, selStartRow, selEndCol, selEndRow;
        private int draggingHandle; // 0 none 1 start 2 end 3 middle
        // v21: grab offset from the handle anchor, kept for the
        // whole drag so the selection edge does not jump to the
        // finger (reference stores the same offset on handle down).
        private float handleGrabDx, handleGrabDy;
        private Runnable autoScrollTicker;
        private int autoScrollDir;
        private final List<RectF> menuRects = new ArrayList<>();
        private final List<String> menuItems = new ArrayList<>();

        private static final Pattern URL_PATTERN = Pattern.compile(
                "(https?://|www\\.)[^\\s<>\"'\\])}]+");

        public InteractionOverlay(Context context, InteractionHost host) {
            super(context);
            this.host = host;
            density = context.getResources().getDisplayMetrics().density;
            touchSlop = ViewConfiguration.get(context)
                    .getScaledTouchSlop();
            setFocusable(false);
        }

        public boolean isSelectionActive() { return selectionActive; }

        public void cancelSelection() {
            if (!selectionActive) return;
            selectionActive = false;
            draggingHandle = 0;
            stopAutoScroll();
            invalidate();
        }

        public String selectedText() {
            TerminalBuffer buffer = buffer();
            if (buffer == null || !selectionActive || pasteMode)
                return null;
            return buffer.getSelectedText(selStartCol, selStartRow,
                    selEndCol, selEndRow);
        }

        private TerminalView view() { return host.terminalView(); }
        private TerminalEmulator emulator() {
            TerminalView v = view();
            return v == null ? null : v.mEmulator;
        }
        private TerminalBuffer buffer() {
            TerminalEmulator e = emulator();
            return e == null ? null : e.getScreen();
        }

        private float cellWidth() {
            float w = reflectFloat("mFontWidth");
            if (w > 0) return w;
            TerminalEmulator e = emulator();
            return e != null && e.mColumns > 0
                    ? (float) getWidth() / e.mColumns : 10f * density;
        }
        private float cellHeight() {
            float h = reflectFloat("mFontLineSpacing");
            if (h > 0) return h;
            TerminalEmulator e = emulator();
            return e != null && e.mRows > 0
                    ? (float) getHeight() / e.mRows : 18f * density;
        }
        private float reflectFloat(String field) {
            try {
                TerminalView v = view();
                if (v == null || v.mRenderer == null) return -1;
                Field f = v.mRenderer.getClass()
                        .getDeclaredField(field);
                f.setAccessible(true);
                Object value = f.get(v.mRenderer);
                return value instanceof Number
                        ? ((Number) value).floatValue() : -1;
            } catch (Exception e) {
                return -1;
            }
        }

        private int colAt(float x) {
            TerminalEmulator e = emulator();
            int cols = e == null ? 80 : e.mColumns;
            int col = (int) (x / cellWidth());
            return Math.max(0, Math.min(cols - 1, col));
        }
        private int visibleRowAt(float y) {
            TerminalEmulator e = emulator();
            int rows = e == null ? 24 : e.mRows;
            float ascent = reflectFloat("mFontLineSpacingAndAscent");
            float top = ascent > 0 ? y - ascent : y;
            int row = (int) (top / cellHeight());
            return Math.max(0, Math.min(rows - 1, row));
        }
        private int absoluteRowAt(float y) {
            TerminalView v = view();
            return visibleRowAt(y) + (v == null ? 0 : v.getTopRow());
        }

        private String rowText(int absoluteRow) {
            TerminalBuffer b = buffer();
            TerminalEmulator e = emulator();
            if (b == null || e == null) return "";
            try {
                return b.getSelectedText(0, absoluteRow, e.mColumns,
                        absoluteRow);
            } catch (Exception ex) {
                return "";
            }
        }

        // ---------------- touch dispatch ----------------

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (emulator() == null) return false;
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    return onDown(event);
                case MotionEvent.ACTION_POINTER_DOWN:
                    return onPointerDown(event);
                case MotionEvent.ACTION_MOVE:
                    return onMove(event);
                case MotionEvent.ACTION_POINTER_UP:
                    return onPointerUp(event);
                case MotionEvent.ACTION_UP:
                    return onUp(event);
                case MotionEvent.ACTION_CANCEL:
                    resetGesture();
                    return true;
                default:
                    return true;
            }
        }

        /**
         * Reference touch lock: from finger-down until release,
         * cancel, or movement beyond touch slop (scroll), the
         * parent may not intercept and the whole terminal area
         * is excluded from system gestures, so an edge drag
         * cannot be stolen by the system back gesture mid-drag.
         */
        private void setGestureLock(boolean locked) {
            ViewGroup parent = (ViewGroup) getParent();
            if (parent != null)
                parent.requestDisallowInterceptTouchEvent(locked);
            if (Build.VERSION.SDK_INT >= 29) {
                List<Rect> rects = new ArrayList<>();
                if (locked)
                    rects.add(new Rect(0, 0, getWidth(), getHeight()));
                setSystemGestureExclusionRects(rects);
            }
        }

        private boolean onDown(MotionEvent event) {
            stopFling();
            setGestureLock(true);
            downX = lastX = event.getX();
            downY = lastY = event.getY();
            downTime = event.getEventTime();
            lastMoveTime = downTime;
            movedBeyondSlop = false;
            armed = false;
            activePointerId = event.getPointerId(0);
            resetDragState();
            secondPointerSeen = false;
            scrollRemainder = 0;
            velocityY = 0;

            if (selectionActive) {
                // Menu first, then handles, else cancel selection.
                String item = menuItemAt(downX, downY);
                if (item != null) {
                    runMenuItem(item);
                    return true;
                }
                int handle = handleAt(downX, downY);
                if (handle != 0) {
                    draggingHandle = handle;
                    float[] a = handleAnchor(handle);
                    handleGrabDx = downX - a[0];
                    handleGrabDy = downY - a[1];
                    return true;
                }
                cancelSelection();
                return true;
            }

            // Double-tap = Tab.
            long now = event.getEventTime();
            float dx = downX - lastTapX, dy = downY - lastTapY;
            if (now - lastTapTime < 350
                    && dx * dx + dy * dy < (48 * density) * (48 * density)) {
                cancelPendingSingle();
                lastTapTime = 0;
                host.sendKeyCode(KeyEvent.KEYCODE_TAB);
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                // Swallow the rest of this tap.
                movedBeyondSlop = true;
                return true;
            }

            // Custom long-press timer: 250ms, 500ms in scrollback.
            final TerminalView v = view();
            long delay = v != null && v.getTopRow() < 0 ? 500 : 250;
            cancelLongPressTimer();
            longPressTimer = new Runnable() {
                @Override public void run() {
                    if (!movedBeyondSlop && !secondPointerSeen
                            && !selectionActive) {
                        armed = true;
                        resetDragState();
                        anchorX = downX;
                        anchorY = downY;
                        performHapticFeedback(
                                HapticFeedbackConstants.LONG_PRESS);
                        setGestureLock(true);
                        invalidate();
                    }
                }
            };
            handler.postDelayed(longPressTimer, delay);
            return true;
        }

        private boolean onPointerDown(MotionEvent event) {
            if (armed && dragActive) {
                // Source rule: a second finger during an active
                // arrow drag is ignored; the drag continues.
                return true;
            }
            secondPointerSeen = true;
            if (armed && !dragActive) {
                // Second finger before dragging cancels the gesture.
                armed = false;
                setGestureLock(false);
                invalidate();
            }
            cancelLongPressTimer();
            if (event.getPointerCount() >= 2) {
                twoStartX = twoLastX = centroidX(event);
                twoStartY = twoLastY = centroidY(event);
                twoStartTime = event.getEventTime();
                twoLastTime = twoStartTime;
                twoVelX = twoVelY = 0;
                pinchStartDist = pointerDistance(event);
                pinchFactor = 1f;
                pinchStepped = false;
            }
            return true;
        }

        private boolean onMove(MotionEvent event) {
            if (draggingHandle != 0) {
                dragHandleTo(event.getX(), event.getY());
                return true;
            }
            if (armed) {
                int idx = event.findPointerIndex(activePointerId);
                if (idx < 0) idx = 0;
                float ax = event.getX(idx), ay = event.getY(idx);
                onArmedDrag(ax, ay, event.getEventTime());
                lastX = ax; lastY = ay;
                lastMoveTime = event.getEventTime();
                return true;
            }
            if (event.getPointerCount() >= 2) {
                onTwoFingerMove(event);
                return true;
            }
            float x = event.getX(), y = event.getY();
            long now = event.getEventTime();
            float totalDx = x - downX, totalDy = y - downY;
            if (!movedBeyondSlop
                    && totalDx * totalDx + totalDy * totalDy
                    > touchSlop * touchSlop) {
                movedBeyondSlop = true;
                cancelLongPressTimer();
                cancelPendingSingle();
                // Scrolling takes over: release the touch lock.
                setGestureLock(false);
            }
            if (movedBeyondSlop) {
                float dy = y - lastY;
                scrollByPixels(dy);
                long dt = Math.max(1, now - lastMoveTime);
                velocityY = dy / dt * 1000f;
            }
            lastX = x; lastY = y; lastMoveTime = now;
            return true;
        }

        private boolean onPointerUp(MotionEvent event) {
            if (armed && dragActive) return true;
            if (event.getPointerCount() == 2) {
                // One finger remains: prevent a jump-scroll.
                int remaining = event.getActionIndex() == 0 ? 1 : 0;
                downX = lastX = event.getX(remaining);
                downY = lastY = event.getY(remaining);
                movedBeyondSlop = true;
            }
            return true;
        }

        private boolean onUp(MotionEvent event) {
            float x = event.getX(), y = event.getY();
            cancelLongPressTimer();
            setGestureLock(false);
            if (draggingHandle != 0) {
                draggingHandle = 0;
                stopAutoScroll();
                invalidate();
                return true;
            }
            if (secondPointerSeen) {
                onTwoFingerUp(event);
                resetGesture();
                return true;
            }
            if (armed) {
                boolean wasDrag = dragFired;
                armed = false;
                stopArrowRepeat();
                invalidate();
                // Release without any arrow speed firing starts
                // selection at the release point; after a drag it
                // only ends the gesture.
                if (!wasDrag) startSelectionAt(x, y);
                resetGesture();
                return true;
            }
            if (!movedBeyondSlop
                    && event.getEventTime() - downTime < 400) {
                // Confirmed single tap after the double-tap window.
                lastTapX = x; lastTapY = y;
                lastTapTime = event.getEventTime();
                final float tapX = x, tapY = y;
                cancelPendingSingle();
                pendingSingleTap = new Runnable() {
                    @Override public void run() { singleTap(tapX, tapY); }
                };
                handler.postDelayed(pendingSingleTap, 320);
            } else if (movedBeyondSlop && Math.abs(velocityY) > 450) {
                startFling(velocityY);
            }
            return true;
        }

        private void resetGesture() {
            setGestureLock(false);
            armed = false;
            resetDragState();
            secondPointerSeen = false;
            cancelLongPressTimer();
            stopArrowRepeat();
            invalidate();
        }

        private void cancelLongPressTimer() {
            if (longPressTimer != null) {
                handler.removeCallbacks(longPressTimer);
                longPressTimer = null;
            }
        }
        private void cancelPendingSingle() {
            if (pendingSingleTap != null) {
                handler.removeCallbacks(pendingSingleTap);
                pendingSingleTap = null;
            }
        }

        // ---------------- armed directional drag ----------------
        //
        // v19: exact source-derived detector behaviour (studied
        // from the reference implementation, own code):
        //  - ARMED on long-press; ACTIVE once the dominant axis
        //    displacement reaches 10dp.
        //  - Distance metric is twice the dominant displacement.
        //    Speed value = (metric - suppressed + bonus) / 110dp;
        //    a fractional part above 0.6 rounds the value up and
        //    adds a permanent 55dp bonus, so a slow steady drag
        //    enters speed 1/2/3 at roughly 33/61/88dp dominant
        //    displacement. Repeat intervals: 900/300/100ms; the
        //    first key fires immediately on entering a speed.
        //  - For 200ms after entering speed 1, further distance
        //    growth is suppressed (subtracted), preventing an
        //    instant ramp to higher speeds.
        //  - Display level from the same value: <1.2 level 1
        //    (single arrow, green fill = value), <2.2 level 2
        //    (double chevron), otherwise level 3 (triple).
        //  - Direction is the dominant axis (ties go vertical).
        //    Changing direction cancels the repeat and zeroes the
        //    speed accumulators.
        //  - Hysteresis: if the metric falls more than 13dp below
        //    its peak, firing pauses, a 100ms cooldown starts and
        //    the anchor re-centres on the finger.
        //  - A second finger cancels only while ARMED; during an
        //    ACTIVE drag it is ignored. Release ends the gesture;
        //    selection starts only if no speed ever fired.

        private void resetDragState() {
            dragFired = false;
            dragDir = -1;
            dragLevel = 1;
            dragProgress = 0f;
            dragActive = false;
            anchorX = anchorY = 0f;
            dragResetTime = 0L;
            dragPeak = -1f;
            dragCurrentDir = -1;
            dragPrevDist = dragSuppressed = dragBonus = 0f;
            dragSpeed1Time = 0L;
            dragSpeed = 0;
            shownDir = -2;
            shownLevel = -1;
            shownProgress = -1f;
            stopArrowRepeat();
        }

        private void invalidateIfShownChanged() {
            if (dragDir == shownDir && dragLevel == shownLevel
                    && Math.abs(dragProgress - shownProgress) <= 0.001f)
                return;
            shownDir = dragDir;
            shownLevel = dragLevel;
            shownProgress = dragProgress;
            invalidate();
        }

        private void onArmedDrag(float x, float y, long now) {
            if (!dragActive) {
                float dominant = Math.max(Math.abs(x - anchorX),
                        Math.abs(y - anchorY));
                if (dominant < 10f * density) return;
                dragActive = true;
            }
            float adx = Math.abs(x - anchorX);
            float ady = Math.abs(y - anchorY);
            float dist = Math.max(adx, ady) * 2f;
            updateDragSpeed(dist, now);
            if (now - dragResetTime < 100) {
                // Hysteresis cooldown: re-anchor on the finger.
                anchorX = x;
                anchorY = y;
                invalidateIfShownChanged();
                return;
            }
            int dir = adx > ady ? (x > anchorX ? 1 : 0)
                    : (y > anchorY ? 3 : 2);
            onShownDirection(dir);
            if (dist >= dragPeak || dragPeak == -1f) {
                dragPeak = dist;
            } else if (Math.abs(dist - dragPeak) > 13f * density) {
                dragResetTime = now;
                dragCurrentDir = -1;
                dragPeak = 0f;
                invalidateIfShownChanged();
                return;
            }
            dragCurrentDir = dir;
            invalidateIfShownChanged();
        }

        private void onShownDirection(int dir) {
            if (dir == dragDir) return;
            dragDir = dir;
            stopArrowRepeat();
            dragPrevDist = dragSuppressed = dragBonus = 0f;
            dragSpeed1Time = 0L;
            dragSpeed = 0;
            dragLevel = 1;
            dragProgress = 0f;
        }

        private void updateDragSpeed(float dist, long now) {
            float prev = dragPrevDist;
            dragPrevDist = dist;
            if (dragSpeed1Time != 0
                    && now - dragSpeed1Time < 200) {
                dragSuppressed += dist - prev;
                return;
            }
            float value = Math.max(
                    (dist - dragSuppressed + dragBonus)
                            / (110f * density), 0f);
            if (value - (float) Math.floor(value) > 0.6f) {
                dragBonus += 55f * density;
                value = (float) Math.ceil(value);
            }
            int speed = Math.max(0, Math.min(3, (int) value));
            setDragSpeed(speed, now);
            dragLevel = value < 1.2f ? 1 : value < 2.2f ? 2 : 3;
            dragProgress = Math.max(0f, Math.min(1f,
                    value - (dragLevel - 1)));
        }

        private void setDragSpeed(int speed, long now) {
            if (speed == dragSpeed) return;
            dragSpeed = speed;
            dragFired = true;
            stopArrowRepeat();
            if (speed > 0) {
                if (dragCurrentDir >= 0) fireArrow(dragCurrentDir);
                scheduleArrowRepeat();
            }
            dragSpeed1Time = speed == 1 ? now : 0L;
        }

        private int arrowKeyCode(int dir) {
            switch (dir) {
                case 0: return KeyEvent.KEYCODE_DPAD_LEFT;
                case 1: return KeyEvent.KEYCODE_DPAD_RIGHT;
                case 2: return KeyEvent.KEYCODE_DPAD_UP;
                default: return KeyEvent.KEYCODE_DPAD_DOWN;
            }
        }

        private void fireArrow(int dir) {
            if (dir < 0) return;
            host.sendArrowKeyCode(arrowKeyCode(dir));
        }

        private long repeatIntervalMs() {
            return dragSpeed <= 1 ? 900
                    : dragSpeed == 2 ? 300 : 100;
        }

        private void scheduleArrowRepeat() {
            stopArrowRepeat();
            arrowRepeater = new Runnable() {
                @Override public void run() {
                    if (!armed || !dragActive
                            || dragCurrentDir < 0
                            || dragSpeed <= 0) return;
                    fireArrow(dragCurrentDir);
                    // Next delay reads the current speed, exactly
                    // like the reference scheduler chain.
                    handler.postDelayed(this, repeatIntervalMs());
                }
            };
            handler.postDelayed(arrowRepeater, repeatIntervalMs());
        }

        private void stopArrowRepeat() {
            if (arrowRepeater != null) {
                handler.removeCallbacks(arrowRepeater);
                arrowRepeater = null;
            }
        }

        // ---------------- scrolling ----------------

        /** Finger dy in px: down = towards older scrollback. */
        private void scrollByPixels(float dyPx) {
            scrollRemainder += dyPx;
            float rowH = cellHeight();
            int rows = (int) (scrollRemainder / rowH);
            if (rows == 0) return;
            scrollRemainder -= rows * rowH;
            scrollRows(-rows);
        }

        private void scrollRows(int deltaTopRow) {
            TerminalEmulator e = emulator();
            TerminalView v = view();
            if (e == null || v == null || deltaTopRow == 0) return;
            if (e.isMouseTrackingActive()) {
                int button = deltaTopRow < 0
                        ? TerminalEmulator.MOUSE_WHEELUP_BUTTON
                        : TerminalEmulator.MOUSE_WHEELDOWN_BUTTON;
                for (int i = 0; i < Math.abs(deltaTopRow); i++)
                    e.sendMouseEvent(button, e.mColumns / 2 + 1,
                            e.mRows / 2 + 1, true);
            } else if (e.isAlternateBufferActive()) {
                int key = deltaTopRow < 0
                        ? KeyEvent.KEYCODE_DPAD_UP
                        : KeyEvent.KEYCODE_DPAD_DOWN;
                for (int i = 0; i < Math.abs(deltaTopRow); i++)
                    host.sendKeyCode(key);
            } else {
                int transcript = e.getScreen().getActiveTranscriptRows();
                int next = Math.max(-transcript,
                        Math.min(0, v.getTopRow() + deltaTopRow));
                v.setTopRow(next);
                v.invalidate();
            }
        }

        private void startFling(float velocityPxPerSec) {
            stopFling();
            flingVelocity = velocityPxPerSec;
            flingRemainder = 0;
            flingRunnable = new Runnable() {
                @Override public void run() {
                    if (Math.abs(flingVelocity) < 60) return;
                    flingRemainder += flingVelocity * 0.010f;
                    float rowH = cellHeight();
                    int rows = (int) (flingRemainder / rowH);
                    if (rows != 0) {
                        flingRemainder -= rows * rowH;
                        scrollRows(-rows);
                    }
                    flingVelocity *= 0.92f;
                    handler.postDelayed(this, 10);
                }
            };
            handler.postDelayed(flingRunnable, 10);
        }

        private void stopFling() {
            if (flingRunnable != null) {
                handler.removeCallbacks(flingRunnable);
                flingRunnable = null;
            }
        }

        // ---------------- two fingers: pinch + fling ----------------

        private float centroidX(MotionEvent e) {
            return (e.getX(0) + e.getX(1)) / 2f;
        }
        private float centroidY(MotionEvent e) {
            return (e.getY(0) + e.getY(1)) / 2f;
        }
        private float pointerDistance(MotionEvent e) {
            float dx = e.getX(0) - e.getX(1);
            float dy = e.getY(0) - e.getY(1);
            return (float) Math.sqrt(dx * dx + dy * dy);
        }

        private void onTwoFingerMove(MotionEvent event) {
            float cx = centroidX(event), cy = centroidY(event);
            long now = event.getEventTime();
            long dt = Math.max(1, now - twoLastTime);
            twoVelX = (cx - twoLastX) / dt * 1000f;
            twoVelY = (cy - twoLastY) / dt * 1000f;
            twoLastX = cx; twoLastY = cy; twoLastTime = now;

            if (host.pinchZoomEnabled() && pinchStartDist > 0) {
                float dist = pointerDistance(event);
                pinchFactor = dist / pinchStartDist;
                if (pinchFactor >= 1.25f) {
                    host.fontStep(1);
                    pinchStepped = true;
                    pinchStartDist = dist;
                    pinchFactor = 1f;
                } else if (pinchFactor <= 0.8f) {
                    host.fontStep(-1);
                    pinchStepped = true;
                    pinchStartDist = dist;
                    pinchFactor = 1f;
                }
            }
        }

        private void onTwoFingerUp(MotionEvent event) {
            if (!host.twoFingerEnabled() || pinchStepped) return;
            float dx = twoLastX - twoStartX;
            float dy = twoLastY - twoStartY;
            float adx = Math.abs(dx), ady = Math.abs(dy);
            float dominant = Math.max(adx, ady);
            float speed = Math.max(Math.abs(twoVelX), Math.abs(twoVelY));
            if (dominant < 48 * density && speed < 600) return;
            int key;
            String name;
            if (adx >= ady) {
                if (dx > 0) { key = KeyEvent.KEYCODE_MOVE_END; name = "End"; }
                else { key = KeyEvent.KEYCODE_MOVE_HOME; name = "Home"; }
            } else {
                if (dy > 0) {
                    key = KeyEvent.KEYCODE_PAGE_DOWN; name = "Page Down";
                } else {
                    key = KeyEvent.KEYCODE_PAGE_UP; name = "Page Up";
                }
            }
            host.sendKeyCode(key);
            Toast.makeText(getContext(), name, Toast.LENGTH_SHORT).show();
        }

        // ---------------- single tap ----------------

        private void singleTap(float x, float y) {
            int col = colAt(x);
            int row = absoluteRowAt(y);
            String text = rowText(row);
            Matcher m = URL_PATTERN.matcher(text);
            while (m.find()) {
                if (col >= m.start() && col < m.end()) {
                    showUrlMenu(m.group());
                    return;
                }
            }
            TerminalEmulator e = emulator();
            if (e != null && e.isMouseTrackingActive()) {
                int visibleRow = visibleRowAt(y);
                e.sendMouseEvent(TerminalEmulator.MOUSE_LEFT_BUTTON,
                        col + 1, visibleRow + 1, true);
                e.sendMouseEvent(TerminalEmulator.MOUSE_LEFT_BUTTON,
                        col + 1, visibleRow + 1, false);
                return;
            }
            host.showKeyboard();
        }

        private void showUrlMenu(final String url) {
            final String target = url.startsWith("www.")
                    ? "https://" + url : url;
            new AlertDialog.Builder(getContext())
                    .setTitle(url)
                    .setItems(new String[]{"Open link", "Copy link"},
                            new DialogInterface.OnClickListener() {
                                @Override public void onClick(
                                        DialogInterface d, int which) {
                                    if (which == 0) {
                                        try {
                                            getContext().startActivity(
                                                    new Intent(
                                                            Intent.ACTION_VIEW,
                                                            Uri.parse(target)));
                                        } catch (Exception ex) {
                                            Toast.makeText(getContext(),
                                                    String.valueOf(
                                                            ex.getMessage()),
                                                    Toast.LENGTH_SHORT)
                                                    .show();
                                        }
                                    } else {
                                        copy(getContext(), "url", target);
                                    }
                                }
                            })
                    .show();
        }

        // ---------------- selection ----------------

        private void startSelectionAt(float x, float y) {
            int col = colAt(x);
            int row = absoluteRowAt(y);
            String text = rowText(row);
            int lastNonEmpty = -1;
            for (int i = text.length() - 1; i >= 0; i--) {
                if (text.charAt(i) != ' ') { lastNonEmpty = i; break; }
            }
            selectionActive = true;
            if (lastNonEmpty >= col) {
                pasteMode = false;
                selStartRow = selEndRow = row;
                selStartCol = Math.max(0, col - 3);
                selEndCol = Math.min(lastNonEmpty, col + 3);
                if (selEndCol < selStartCol) selEndCol = selStartCol;
            } else {
                pasteMode = true;
                selStartRow = selEndRow = row;
                selStartCol = selEndCol = col;
            }
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            invalidate();
        }

        // v21 selection handles, measured from the reference
        // source + screenshots: the handle is the Material
        // text-select handle shape, 21x20dp, a disc whose inner
        // top quadrant is squared off. The anchor is the squared
        // corner: for the start handle the top-right corner sits
        // exactly on the selection start column at the bottom of
        // the start row and the body hangs left/down; for the end
        // handle the top-left corner sits on the selection end
        // column at the bottom of the end row and the body hangs
        // right/down. Near a screen edge the handle flips to the
        // other side instead of clipping (start flips when
        // anchorX - width < 0, end flips when anchorX + width
        // reaches the view width). The middle (paste) handle is
        // 20x24dp: a tip at the column centre on the row bottom
        // over a round body. Colour is the selection colour.
        private float handleW() { return 21f * density; }
        private float handleH() { return 20f * density; }

        /** Anchor point {x, y} of a handle: selection edge column,
         *  bottom of its row. */
        private float[] handleAnchor(int handle) {
            float cellW = cellWidth(), cellH = cellHeight();
            TerminalView v = view();
            int topRow = v == null ? 0 : v.getTopRow();
            if (pasteMode || handle == 3) {
                return new float[]{(selStartCol + 0.5f) * cellW,
                        (selStartRow - topRow + 1) * cellH};
            }
            if (handle == 1) {
                return new float[]{selStartCol * cellW,
                        (selStartRow - topRow + 1) * cellH};
            }
            return new float[]{(selEndCol + 1) * cellW,
                    (selEndRow - topRow + 1) * cellH};
        }

        /** True when the handle body extends left from its anchor
         *  (normal start handle, flipped end handle). */
        private boolean handleExtendsLeft(int handle) {
            float[] a = handleAnchor(handle);
            if (handle == 1) return a[0] - handleW() >= 0;
            return a[0] + handleW() >= getWidth();
        }

        private int handleAt(float x, float y) {
            // Reference hit area: horizontally within one handle
            // width of the body centre (a 42dp-wide band), and
            // vertically from half a handle height above the
            // anchor row bottom to 1.5 handle heights below it.
            if (pasteMode) {
                float[] a = handleAnchor(3);
                float w = 20f * density, h = 24f * density;
                return Math.abs(x - a[0]) < w
                        && y - a[1] > -h / 2f
                        && y - a[1] < h * 1.5f ? 3 : 0;
            }
            for (int handle = 1; handle <= 2; handle++) {
                float[] a = handleAnchor(handle);
                float centreX = a[0] + (handleExtendsLeft(handle)
                        ? -handleW() / 2f : handleW() / 2f);
                float dy = y - a[1];
                if (Math.abs(x - centreX) < handleW()
                        && dy > -handleH() / 2f
                        && dy < handleH() * 1.5f) return handle;
            }
            return 0;
        }

        private void dragHandleTo(float x, float y) {
            // Undo the grab offset first: the anchor follows the
            // finger delta, snapped to whole cells.
            x -= handleGrabDx;
            y -= handleGrabDy;
            int col = colAt(x);
            int row = absoluteRowAt(y);
            TerminalBuffer b = buffer();
            TerminalEmulator e = emulator();
            if (b == null || e == null) return;
            int minRow = -b.getActiveTranscriptRows();
            int maxRow = e.mRows - 1;
            row = Math.max(minRow, Math.min(maxRow, row));
            if (draggingHandle == 3 || pasteMode) {
                selStartCol = selEndCol = col;
                selStartRow = selEndRow = row;
                // Moving the middle handle onto text switches to Copy.
                String text = rowText(row);
                int last = -1;
                for (int i = text.length() - 1; i >= 0; i--) {
                    if (text.charAt(i) != ' ') { last = i; break; }
                }
                if (last >= col) {
                    pasteMode = false;
                    selStartCol = Math.max(0, col - 3);
                    selEndCol = Math.min(last, col + 3);
                    draggingHandle = 2;
                }
            } else if (draggingHandle == 1) {
                // Handles never cross; at least one char stays selected.
                if (row > selEndRow
                        || (row == selEndRow && col > selEndCol)) {
                    row = selEndRow;
                    col = selEndCol;
                }
                selStartCol = col;
                selStartRow = row;
            } else if (draggingHandle == 2) {
                col = colAt(x - 1f);
                if (row < selStartRow
                        || (row == selStartRow && col < selStartCol)) {
                    row = selStartRow;
                    col = selStartCol;
                }
                selEndCol = col;
                selEndRow = row;
            }
            updateAutoScroll(y);
            invalidate();
        }

        private void updateAutoScroll(float y) {
            TerminalEmulator e = emulator();
            TerminalView v = view();
            if (e == null || v == null) return;
            int visible = visibleRowAt(y);
            int dir = 0;
            if (visible <= 0 && v.getTopRow()
                    > -e.getScreen().getActiveTranscriptRows()) dir = -1;
            else if (visible >= e.mRows - 3 && v.getTopRow() < 0) dir = 1;
            if (dir == 0) {
                stopAutoScroll();
                return;
            }
            if (autoScrollTicker != null && autoScrollDir == dir) return;
            stopAutoScroll();
            autoScrollDir = dir;
            autoScrollTicker = new Runnable() {
                @Override public void run() {
                    TerminalView tv = view();
                    TerminalEmulator em = emulator();
                    if (tv == null || em == null
                            || draggingHandle == 0) return;
                    int transcript = em.getScreen()
                            .getActiveTranscriptRows();
                    int next = Math.max(-transcript,
                            Math.min(0, tv.getTopRow() + autoScrollDir));
                    if (next != tv.getTopRow()) {
                        tv.setTopRow(next);
                        tv.invalidate();
                        // Selection edge follows the scroll.
                        if (draggingHandle == 1)
                            selStartRow += autoScrollDir;
                        else if (draggingHandle == 2)
                            selEndRow += autoScrollDir;
                        else {
                            selStartRow += autoScrollDir;
                            selEndRow += autoScrollDir;
                        }
                        invalidate();
                    }
                    handler.postDelayed(this, 50);
                }
            };
            handler.postDelayed(autoScrollTicker, 50);
        }

        private void stopAutoScroll() {
            if (autoScrollTicker != null) {
                handler.removeCallbacks(autoScrollTicker);
                autoScrollTicker = null;
            }
            autoScrollDir = 0;
        }

        // ---------------- floating menu ----------------

        private List<String> currentMenuItems() {
            // v16 screenshot menus: COPY PASTE SELECT ALL on a
            // selection, PASTE SELECT SELECT ALL in paste mode.
            List<String> items = new ArrayList<>();
            if (!pasteMode) items.add("COPY");
            items.add("PASTE");
            if (pasteMode) items.add("SELECT");
            items.add("SELECT ALL");
            return items;
        }

        private RectF selectionRect() {
            float cellW = cellWidth(), cellH = cellHeight();
            TerminalView v = view();
            int topRow = v == null ? 0 : v.getTopRow();
            float left = selStartCol * cellW;
            float right = (selEndCol + 1) * cellW;
            if (selEndRow > selStartRow) {
                left = 0;
                TerminalEmulator e = emulator();
                right = (e == null ? 80 : e.mColumns) * cellW;
            }
            float top = (selStartRow - topRow) * cellH;
            float bottom = (selEndRow - topRow + 1) * cellH;
            return new RectF(left, top, right, bottom);
        }

        private void layoutMenu() {
            menuItems.clear();
            menuRects.clear();
            if (!selectionActive) return;
            menuItems.addAll(currentMenuItems());
            float height = 44 * density;
            float minWidth = 48 * density;
            paint.setTextSize(13 * density);
            paint.setFakeBoldText(true);
            float total = 0;
            float[] widths = new float[menuItems.size()];
            for (int i = 0; i < menuItems.size(); i++) {
                widths[i] = Math.max(minWidth,
                        paint.measureText(menuItems.get(i))
                                + 36 * density);
                total += widths[i];
            }
            RectF sel = selectionRect();
            float x = sel.centerX() - total / 2f;
            x = Math.max(4 * density,
                    Math.min(getWidth() - total - 4 * density, x));
            float y = sel.top - height - 14 * density;
            if (y < 4 * density) y = sel.bottom + 26 * density;
            y = Math.min(getHeight() - height - 4 * density, y);
            float cursor = x;
            for (int i = 0; i < menuItems.size(); i++) {
                menuRects.add(new RectF(cursor, y, cursor + widths[i],
                        y + height));
                cursor += widths[i];
            }
        }

        private String menuItemAt(float x, float y) {
            layoutMenu();
            for (int i = 0; i < menuRects.size(); i++) {
                if (menuRects.get(i).contains(x, y))
                    return menuItems.get(i);
            }
            return null;
        }

        private void runMenuItem(String item) {
            if ("COPY".equals(item)) {
                String text = selectedText();
                if (text != null && !text.isEmpty()) {
                    copy(getContext(), "terminal",
                            normalizeCopied(text));
                }
                cancelSelection();
            } else if ("PASTE".equals(item)) {
                cancelSelection();
                host.pasteFromClipboard();
            } else if ("SELECT".equals(item)) {
                String text = rowText(selStartRow);
                int last = -1;
                for (int i = text.length() - 1; i >= 0; i--) {
                    if (text.charAt(i) != ' ') { last = i; break; }
                }
                pasteMode = false;
                selStartCol = 0;
                selEndCol = Math.max(0, last);
                selEndRow = selStartRow;
                invalidate();
            } else if ("SELECT ALL".equals(item)) {
                TerminalBuffer b = buffer();
                TerminalEmulator e = emulator();
                if (b == null || e == null) return;
                int transcript = b.getActiveTranscriptRows();
                int lastRow = e.mRows - 1;
                while (lastRow > -transcript
                        && rowText(lastRow).trim().isEmpty()) lastRow--;
                pasteMode = false;
                selStartCol = 0;
                selStartRow = -transcript;
                selEndCol = e.mColumns - 1;
                selEndRow = lastRow;
                TerminalView v = view();
                if (v != null) {
                    v.setTopRow(-transcript);
                    v.invalidate();
                }
                invalidate();
            }
        }

        /** Trim trailing row spaces; normalize a copied private key. */
        private String normalizeCopied(String text) {
            String[] lines = text.split("\n", -1);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i].replaceAll("\\s+$", "");
                if (i > 0) sb.append('\n');
                sb.append(line);
            }
            String out = sb.toString().trim();
            if (out.contains("PRIVATE KEY-----")
                    && !out.endsWith("\n")) out += "\n";
            return out;
        }

        // ---------------- drawing ----------------

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            TerminalThemes.Scheme scheme = host.scheme();
            if (selectionActive) drawSelection(canvas, scheme);
            if (armed) drawGestureOverlay(canvas, scheme);
        }

        private void drawSelection(Canvas canvas,
                                   TerminalThemes.Scheme scheme) {
            float cellW = cellWidth(), cellH = cellHeight();
            TerminalView v = view();
            TerminalEmulator e = emulator();
            if (v == null || e == null) return;
            int topRow = v.getTopRow();
            paint.setStyle(Paint.Style.FILL);
            // Solid green highlight like the screenshots (theme
            // accent darkened toward the background).
            paint.setColor((TerminalThemes.mix(scheme.accent(),
                    scheme.bg, 0.22f) & 0xFFFFFF) | 0xE6000000);
            if (!pasteMode) {
                for (int row = selStartRow; row <= selEndRow; row++) {
                    int visible = row - topRow;
                    if (visible < 0 || visible >= e.mRows) continue;
                    int from = row == selStartRow ? selStartCol : 0;
                    int to = row == selEndRow ? selEndCol
                            : e.mColumns - 1;
                    canvas.drawRect(from * cellW, visible * cellH,
                            (to + 1) * cellW, (visible + 1) * cellH,
                            paint);
                }
            }
            // Handles in the selection colour (v21 shape below).
            paint.setColor(TerminalThemes.mix(scheme.accent(),
                    scheme.bg, 0.12f));
            if (pasteMode) {
                drawMiddleHandle(canvas);
            } else {
                drawHandle(canvas, 1);
                drawHandle(canvas, 2);
            }
            drawMenu(canvas, scheme);
        }

        private void drawHandle(Canvas canvas, int handle) {
            // Disc with the inner top quadrant squared off; the
            // squared corner is the anchor. Own path drawing of
            // the measured 21x20dp shape (no copied bitmap).
            float[] a = handleAnchor(handle);
            float w = handleW(), h = handleH(), r = h / 2f;
            boolean left = handleExtendsLeft(handle);
            float cx = a[0] + (left ? -w / 2f : w / 2f);
            float cy = a[1] + r;
            RectF oval = new RectF(cx - r, cy - r, cx + r, cy + r);
            Path path = new Path();
            path.moveTo(cx, a[1]);
            path.lineTo(a[0], a[1]);
            path.lineTo(a[0], cy);
            if (left) {
                // From the right point of the disc, clockwise
                // through bottom and left back to the top point.
                path.arcTo(oval, 0f, 270f);
            } else {
                // Mirror: from the left point counter-clockwise
                // through bottom and right back to the top point.
                path.arcTo(oval, 180f, -270f);
            }
            path.close();
            canvas.drawPath(path, paint);
        }

        private void drawMiddleHandle(Canvas canvas) {
            // 20x24dp: tip on the row bottom at the column centre,
            // round body (r=10dp) below it.
            float[] a = handleAnchor(3);
            float r = 10f * density;
            float cy = a[1] + 14f * density;
            RectF oval = new RectF(a[0] - r, cy - r, a[0] + r, cy + r);
            Path path = new Path();
            path.moveTo(a[0], a[1]);
            path.quadTo(a[0] + r * 0.72f, a[1] + r * 0.55f,
                    a[0] + r, cy);
            path.arcTo(oval, 0f, 180f);
            path.quadTo(a[0] - r * 0.72f, a[1] + r * 0.55f,
                    a[0], a[1]);
            path.close();
            canvas.drawPath(path, paint);
        }

        private void drawMenu(Canvas canvas,
                              TerminalThemes.Scheme scheme) {
            layoutMenu();
            if (menuRects.isEmpty()) return;
            RectF bar = new RectF(menuRects.get(0).left,
                    menuRects.get(0).top,
                    menuRects.get(menuRects.size() - 1).right,
                    menuRects.get(0).bottom);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(TerminalThemes.mix(scheme.bg,
                    scheme.isDark() ? 0xFFFFFFFF : 0xFF000000, 0.10f));
            canvas.drawRoundRect(bar, 8 * density, 8 * density, paint);
            paint.setColor(chromeText(scheme));
            paint.setTextSize(13 * density);
            paint.setFakeBoldText(true);
            paint.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics fm = paint.getFontMetrics();
            for (int i = 0; i < menuRects.size(); i++) {
                RectF rect = menuRects.get(i);
                float baseline = rect.centerY()
                        - (fm.ascent + fm.descent) / 2f;
                canvas.drawText(menuItems.get(i), rect.centerX(),
                        baseline, paint);
            }
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setFakeBoldText(false);
        }

        private void drawGestureOverlay(Canvas canvas,
                                        TerminalThemes.Scheme scheme) {
            // v19: fixed top-right below the top bar, unrelated
            // to the finger position (reference screenshots):
            // ~70dp translucent rounded square, 12dp from the
            // right edge, 8dp from the top of the terminal area.
            // Armed: four light arrows. Dragging: other arrows
            // dim, the active one fills green with progress at
            // level 1 and becomes double/triple chevrons at
            // levels 2/3.
            float size = 70 * density;
            float left = getWidth() - 12 * density - size;
            float top = 8 * density;
            RectF box = new RectF(left, top, left + size, top + size);
            float cx = box.centerX(), cy = box.centerY();
            paint.setStyle(Paint.Style.FILL);
            int surface = TerminalThemes.mix(scheme.bg,
                    scheme.isDark() ? 0xFFFFFFFF : 0xFF000000, 0.13f);
            paint.setColor((surface & 0xFFFFFF) | 0xEB000000);
            canvas.drawRoundRect(box, 16 * density, 16 * density,
                    paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1 * density);
            paint.setColor(scheme.isDark() ? 0x33FFFFFF : 0x33000000);
            canvas.drawRoundRect(box, 16 * density, 16 * density,
                    paint);
            // Arrows: 0 left, 1 right, 2 up, 3 down, centred
            // 22dp from the box centre on each axis.
            float off = 22 * density;
            float[][] centres = {
                    {cx - off, cy}, {cx + off, cy},
                    {cx, cy - off}, {cx, cy + off}};
            int light = scheme.isDark() ? 0xFF8C91A5 : 0xFF5A5E73;
            int dim = scheme.isDark() ? 0xFF3E4357 : 0xFFB9BDCB;
            for (int dir = 0; dir < 4; dir++) {
                if (dir == dragDir) {
                    drawActiveArrow(canvas, scheme,
                            centres[dir][0], centres[dir][1], dir);
                } else {
                    paint.setColor(dragDir < 0 ? light : dim);
                    drawArrowGlyph(canvas, centres[dir][0],
                            centres[dir][1], dir);
                }
            }
            paint.setTextAlign(Paint.Align.LEFT);
        }

        /** One 16dp shaft arrow pointing in dir, centred at x,y. */
        private void drawArrowGlyph(Canvas canvas, float x, float y,
                                    int dir) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.4f * density);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            canvas.save();
            canvas.translate(x, y);
            canvas.rotate(dir == 0 ? 180 : dir == 1 ? 0
                    : dir == 2 ? -90 : 90);
            drawArrowPath(canvas);
            canvas.restore();
        }

        /** Right-pointing 16dp arrow at the origin. */
        private void drawArrowPath(Canvas canvas) {
            float half = 8 * density;
            float head = 5.5f * density;
            Path path = new Path();
            path.moveTo(-half, 0);
            path.lineTo(half, 0);
            path.moveTo(half - head, -head);
            path.lineTo(half, 0);
            path.lineTo(half - head, head);
            canvas.drawPath(path, paint);
        }

        private void drawActiveArrow(Canvas canvas,
                                     TerminalThemes.Scheme scheme,
                                     float x, float y, int dir) {
            int green = chromeAccent(scheme);
            if (dragLevel <= 1) {
                // Grey arrow with the green fill growing from the
                // tail toward the tip with drag progress.
                paint.setColor(scheme.isDark()
                        ? 0xFF7A7F94 : 0xFF8A8FA3);
                drawArrowGlyph(canvas, x, y, dir);
                if (dragProgress > 0f) {
                    canvas.save();
                    canvas.translate(x, y);
                    canvas.rotate(dir == 0 ? 180 : dir == 1 ? 0
                            : dir == 2 ? -90 : 90);
                    float half = 8 * density;
                    canvas.clipRect(-half, -9 * density,
                            -half + dragProgress * 2 * half,
                            9 * density);
                    paint.setColor(green);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(2.4f * density);
                    paint.setStrokeCap(Paint.Cap.ROUND);
                    paint.setStrokeJoin(Paint.Join.ROUND);
                    drawArrowPath(canvas);
                    canvas.restore();
                }
                return;
            }
            // Levels 2/3: double/triple green chevrons inside
            // the same 16dp glyph box.
            paint.setColor(green);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.4f * density);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            canvas.save();
            canvas.translate(x, y);
            canvas.rotate(dir == 0 ? 180 : dir == 1 ? 0
                    : dir == 2 ? -90 : 90);
            int count = dragLevel == 2 ? 2 : 3;
            float step = (count == 2 ? 7.5f : 5.2f) * density;
            float chevHalf = 3.6f * density;
            float arm = 5.5f * density;
            float firstTip = -((count - 1) * step) / 2f + chevHalf;
            for (int i = 0; i < count; i++) {
                float tip = firstTip + i * step;
                Path path = new Path();
                path.moveTo(tip - 2 * chevHalf, -arm);
                path.lineTo(tip, 0);
                path.lineTo(tip - 2 * chevHalf, arm);
                canvas.drawPath(path, paint);
            }
            canvas.restore();
        }
    }
}
