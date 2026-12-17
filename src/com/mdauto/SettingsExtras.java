package com.mdauto;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.media.MediaPlayer;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Settings parity extras (MDAuto v5 materials): light/dark theme choice,
 * accent colour, supported-language list, bundled sounds, and full
 * backup/restore of macros + variables + settings as one JSON document.
 *
 * Everything here is UI-free so the coordinator can wire it into the
 * Settings screen without this file touching MainActivity:
 *   - Theme: {@link #palette(Context)} returns the colours to paint with;
 *     {@link #setThemeMode(Context, String)} persists the choice, then the
 *     activity recreates itself. Existing hardcoded colours in MainActivity
 *     match the dark palette below, so dark mode is unchanged.
 *   - Accent: {@link #ACCENTS}/{@link #ACCENT_NAMES} for a picker row;
 *     palette().accent already reflects the stored choice.
 *   - Language: {@link #wrapLocale(Context)} generalises the current
 *     en/fa-only attachBaseContext to every bundled locale.
 *   - Sounds: {@link #SOUND_NAMES} are res/raw resources; the play_sound
 *     action can accept these names via {@link #playSound(Context, String)}.
 *   - Backup: {@link #exportBackup(Context)} /
 *     {@link #restoreBackup(Context, String, boolean)}.
 *
 * Preferences live in the existing "mdauto_ui" file (same file MainActivity
 * uses for "lang"), so a backup captures UI settings in one place.
 * Original MDAuto code.
 */
public final class SettingsExtras {
    private SettingsExtras() {}

    public static final String PREFS = "mdauto_ui";
    public static final String KEY_THEME = "theme_mode";
    public static final String KEY_ACCENT = "accent_color";
    public static final String KEY_LANG = "lang";

    public static final String THEME_SYSTEM = "system";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";

    /** Accent presets (own palette). Index 0 is the current brand teal. */
    public static final int[] ACCENTS = {
            0xFF2EC4B6, 0xFF4EA8DE, 0xFF7B6FD6, 0xFFE76F9B,
            0xFFF4A261, 0xFFA7C957, 0xFFFFD166, 0xFFFF7A72};
    public static final String[] ACCENT_NAMES = {
            "Teal", "Sky", "Violet", "Rose", "Amber", "Leaf", "Sun", "Coral"};

    /** Bundled UI languages: code, then display name in that language. */
    public static final String[][] LANGUAGES = {
            {"en", "English"}, {"en-GB", "English (UK)"},
            {"en-US", "English (US)"}, {"fa", "فارسی"},
            {"ar", "العربية"}, {"bg", "Български"}, {"bn", "বাংলা"},
            {"ca", "Català"}, {"cs", "Čeština"}, {"de", "Deutsch"},
            {"el", "Ελληνικά"}, {"es", "Español"}, {"fr", "Français"},
            {"he", "עברית"}, {"hi", "हिन्दी"}, {"hu", "Magyar"},
            {"id", "Bahasa Indonesia"}, {"it", "Italiano"},
            {"ja", "日本語"}, {"kk", "Қазақша"}, {"ko", "한국어"},
            {"lt", "Lietuvių"}, {"ms", "Bahasa Melayu"},
            {"nl", "Nederlands"}, {"pl", "Polski"}, {"pt", "Português"},
            {"ro", "Română"}, {"ru", "Русский"}, {"sk", "Slovenčina"},
            {"sv", "Svenska"}, {"th", "ไทย"}, {"tr", "Türkçe"},
            {"uk", "Українська"}, {"ur", "اردو"}, {"vi", "Tiếng Việt"},
            {"zh-CN", "简体中文"}, {"zh-TW", "繁體中文"}};

    /** Bundled original tones in res/raw (synthesised for MDAuto). */
    public static final String[] SOUND_NAMES = {
            "mdauto_chime_soft", "mdauto_chime_bright", "mdauto_bell_gentle",
            "mdauto_alarm_rise", "mdauto_alarm_pulse", "mdauto_notify_pop",
            "mdauto_notify_two_tone", "mdauto_success", "mdauto_warning",
            "mdauto_morning", "mdauto_tick", "mdauto_done"};
    public static final String[] SOUND_LABELS = {
            "Soft chime", "Bright chime", "Gentle bell", "Rising alarm",
            "Pulsing alarm", "Pop", "Two-tone", "Success", "Warning",
            "Morning melody", "Tick", "Done"};

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---------------- theme / accent ----------------

    public static String themeMode(Context ctx) {
        String m = prefs(ctx).getString(KEY_THEME, THEME_DARK);
        if (THEME_LIGHT.equals(m) || THEME_SYSTEM.equals(m)) return m;
        return THEME_DARK;
    }

    public static void setThemeMode(Context ctx, String mode) {
        if (!THEME_LIGHT.equals(mode) && !THEME_SYSTEM.equals(mode)) {
            mode = THEME_DARK;
        }
        prefs(ctx).edit().putString(KEY_THEME, mode).apply();
    }

    /** Resolved dark/light after applying the system setting if chosen. */
    public static boolean isDark(Context ctx) {
        String m = themeMode(ctx);
        if (THEME_LIGHT.equals(m)) return false;
        if (THEME_DARK.equals(m)) return true;
        int night = ctx.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int accent(Context ctx) {
        return prefs(ctx).getInt(KEY_ACCENT, ACCENTS[0]);
    }

    public static void setAccent(Context ctx, int argb) {
        prefs(ctx).edit().putInt(KEY_ACCENT, argb).apply();
    }

    /** Colour set the UI should paint with right now. */
    public static final class Palette {
        public final boolean dark;
        public final int bg, card, card2, text, muted, accent, accentDark, danger;
        Palette(boolean dark, int bg, int card, int card2, int text,
                int muted, int accent, int accentDark, int danger) {
            this.dark = dark; this.bg = bg; this.card = card; this.card2 = card2;
            this.text = text; this.muted = muted; this.accent = accent;
            this.accentDark = accentDark; this.danger = danger;
        }
        /** Readable foreground on a filled accent surface. */
        public int onAccent() {
            double lum = (0.299 * Color.red(accent)
                    + 0.587 * Color.green(accent)
                    + 0.114 * Color.blue(accent)) / 255.0;
            return lum > 0.6 ? 0xFF10201D : 0xFFFFFFFF;
        }
    }

    public static Palette palette(Context ctx) {
        int accent = accent(ctx);
        // v11: dynamic colour from the wallpaper palette (Android 12+).
        if (V11.dynamicColor(ctx)
                && android.os.Build.VERSION.SDK_INT >= 31) {
            try {
                accent = ctx.getColor(
                        android.R.color.system_accent1_200);
            } catch (Exception ignored) {}
        }
        if (isDark(ctx) && V11.amoled(ctx)) {
            // v11: AMOLED true-black palette.
            return new Palette(true, 0xFF000000, 0xFF0A0A0A, 0xFF141414,
                    0xFFEDF2F4, 0xFF9FB0BC, accent, 0xFF0B2E2A,
                    0xFFFF7A72);
        }
        if (isDark(ctx)) {
            // Matches MainActivity's current hardcoded dark colours.
            return new Palette(true, 0xFF0F1419, 0xFF182028, 0xFF1F2A34,
                    0xFFEDF2F4, 0xFF9FB0BC, accent, 0xFF0B2E2A, 0xFFFF7A72);
        }
        return new Palette(false, 0xFFF4F7F8, 0xFFFFFFFF, 0xFFE8EFF1,
                0xFF17242B, 0xFF5C707C, accent, 0xFFD9F2EE, 0xFFC0392B);
    }

    // ---------------- language ----------------

    public static String language(Context ctx) {
        String lang = prefs(ctx).getString(KEY_LANG, "en");
        for (String[] l : LANGUAGES) if (l[0].equals(lang)) return lang;
        return "en";
    }

    public static void setLanguage(Context ctx, String code) {
        for (String[] l : LANGUAGES) {
            if (l[0].equals(code)) {
                prefs(ctx).edit().putString(KEY_LANG, code).apply();
                return;
            }
        }
    }

    /**
     * Wrap a base context with the stored language (any bundled locale,
     * with correct layout direction). Drop-in for attachBaseContext:
     * {@code super.attachBaseContext(SettingsExtras.wrapLocale(base));}
     */
    public static Context wrapLocale(Context base) {
        Locale loc = Locale.forLanguageTag(language(base));
        Locale.setDefault(loc);
        Configuration cfg = new Configuration(
                base.getResources().getConfiguration());
        cfg.setLocale(loc);
        cfg.setLayoutDirection(loc);
        return base.createConfigurationContext(cfg);
    }

    // ---------------- bundled sounds ----------------

    public static int soundResId(Context ctx, String name) {
        if (name == null) return 0;
        String n = name.trim().toLowerCase(Locale.US);
        for (String s : SOUND_NAMES) {
            if (s.equals(n) || s.equals("mdauto_" + n)) {
                return ctx.getResources().getIdentifier(
                        s, "raw", ctx.getPackageName());
            }
        }
        return 0;
    }

    private static MediaPlayer player;

    /** Play a bundled tone by name (with or without the mdauto_ prefix). */
    public static synchronized boolean playSound(Context ctx, String name) {
        int res = soundResId(ctx, name);
        if (res == 0) return false;
        stopSound();
        try {
            player = MediaPlayer.create(ctx.getApplicationContext(), res);
            if (player == null) return false;
            player.setOnCompletionListener(mp -> {
                synchronized (SettingsExtras.class) {
                    if (player == mp) player = null;
                }
                mp.release();
            });
            player.start();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static synchronized void stopSound() {
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
            player.release();
            player = null;
        }
    }

    // ---------------- backup / restore ----------------

    /** Outcome of {@link #restoreBackup}. */
    public static final class RestoreResult {
        public int macros, variables;
        public boolean settingsApplied;
        public String error = "";
        public boolean ok() { return error.isEmpty(); }
    }

    /**
     * Full MDAuto backup as pretty JSON: macros (including action blocks),
     * variables, and settings (UI prefs + extras prefs such as widget/tile
     * macro choices). Superset of Store.exportJson, which stays valid for
     * macro-only import.
     */
    public static String exportBackup(Context ctx) {
        try {
            JSONObject root = new JSONObject();
            root.put("app", "MDAuto");
            root.put("kind", "backup");
            root.put("version", 1);
            root.put("exportedAt", System.currentTimeMillis());
            JSONArray arr = new JSONArray();
            for (Macro m : Store.load(ctx)) arr.put(m.toJson());
            root.put("macros", arr);
            JSONObject vars = new JSONObject();
            for (Map.Entry<String, String> e : Vars.all(ctx).entrySet()) {
                vars.put(e.getKey(), e.getValue());
            }
            root.put("variables", vars);
            JSONObject settings = new JSONObject();
            settings.put("ui", prefsToJson(prefs(ctx)));
            settings.put("extras", prefsToJson(
                    ctx.getSharedPreferences("extras", Context.MODE_PRIVATE)));
            root.put("settings", settings);
            return root.toString(2);
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Restore a backup made by {@link #exportBackup} (also accepts a plain
     * Store export). With replace=false macros/variables merge in and id
     * collisions get fresh ids; with replace=true the current macros and
     * variables are swapped for the backup's. Settings, when present, are
     * applied either way (caller should recreate the activity afterwards).
     */
    public static synchronized RestoreResult restoreBackup(
            Context ctx, String text, boolean replace) {
        RestoreResult r = new RestoreResult();
        try {
            JSONObject root = new JSONObject(text.trim());
            if (root.has("app") && !"MDAuto".equals(root.optString("app"))) {
                r.error = "not an MDAuto backup";
                return r;
            }
            JSONArray arr = root.optJSONArray("macros");
            if (arr == null) {
                r.error = "no macros in backup";
                return r;
            }
            List<Macro> incoming = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) incoming.add(Macro.fromJson(o));
            }
            List<Macro> all = replace
                    ? new ArrayList<Macro>() : Store.load(ctx);
            Set<String> ids = new HashSet<>();
            for (Macro m : all) ids.add(m.id);
            for (Macro m : incoming) {
                if (ids.contains(m.id)) m.id = UUID.randomUUID().toString();
                ids.add(m.id);
                all.add(m);
                r.macros++;
            }
            Store.save(ctx, all);

            JSONObject vars = root.optJSONObject("variables");
            if (replace) {
                for (String name
                        : new ArrayList<>(Vars.all(ctx).keySet())) {
                    Vars.remove(ctx, name);
                }
            }
            if (vars != null) {
                Iterator<String> it = vars.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    Vars.set(ctx, k, vars.optString(k, ""));
                    r.variables++;
                }
            }

            JSONObject settings = root.optJSONObject("settings");
            if (settings != null) {
                applyPrefsJson(prefs(ctx), settings.optJSONObject("ui"));
                applyPrefsJson(ctx.getSharedPreferences(
                        "extras", Context.MODE_PRIVATE),
                        settings.optJSONObject("extras"));
                r.settingsApplied = true;
            }
            return r;
        } catch (Exception e) {
            r.error = String.valueOf(e.getMessage());
            return r;
        }
    }

    /** Write {@link #exportBackup} to a file; returns false on failure. */
    public static boolean writeBackupFile(Context ctx, File out) {
        String json = exportBackup(ctx);
        if (json.isEmpty()) return false;
        try (FileOutputStream fos = new FileOutputStream(out)) {
            fos.write(json.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // Typed pref dump: {"key": {"t": "s|i|l|b|f", "v": value}, ...}
    private static JSONObject prefsToJson(SharedPreferences p) throws Exception {
        JSONObject out = new JSONObject();
        for (Map.Entry<String, ?> e : p.getAll().entrySet()) {
            if ("draft_macro_json".equals(e.getKey())) continue;
            Object v = e.getValue();
            JSONObject entry = new JSONObject();
            if (v instanceof String) { entry.put("t", "s"); entry.put("v", v); }
            else if (v instanceof Integer) { entry.put("t", "i"); entry.put("v", v); }
            else if (v instanceof Long) { entry.put("t", "l"); entry.put("v", v); }
            else if (v instanceof Boolean) { entry.put("t", "b"); entry.put("v", v); }
            else if (v instanceof Float) { entry.put("t", "f"); entry.put("v", v); }
            else continue;
            out.put(e.getKey(), entry);
        }
        return out;
    }

    private static void applyPrefsJson(SharedPreferences p, JSONObject in) {
        if (in == null) return;
        SharedPreferences.Editor ed = p.edit();
        Iterator<String> it = in.keys();
        while (it.hasNext()) {
            String k = it.next();
            JSONObject entry = in.optJSONObject(k);
            if (entry == null) continue;
            String t = entry.optString("t", "s");
            if ("i".equals(t)) ed.putInt(k, entry.optInt("v"));
            else if ("l".equals(t)) ed.putLong(k, entry.optLong("v"));
            else if ("b".equals(t)) ed.putBoolean(k, entry.optBoolean("v"));
            else if ("f".equals(t)) ed.putFloat(k, (float) entry.optDouble("v"));
            else ed.putString(k, entry.optString("v", ""));
        }
        ed.apply();
    }
}
