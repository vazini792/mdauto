package com.mdauto;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.AlarmManager;
import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.app.WallpaperManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * MDAuto v8 screens: onboarding, per-feature permission wizard, macro
 * catalog/store, action-block library, variable inspector, log viewer,
 * sectioned settings, searchable help center, and font / sound / icon /
 * wallpaper pickers. Framework views only, painted from
 * {@link SettingsExtras#palette} so theme + accent + language match the
 * rest of the app. Persian/English via the same t(en, fa) pattern as
 * MainActivity; {@link #str} first looks up a v8_* string resource by
 * name so the integrator/localisation agent can move these texts into
 * res/values* without touching this file (keys in V8-SCREENS-NOTES.md).
 *
 * Manifest entries + MainActivity hooks needed: V8-SCREENS-NOTES.md.
 * Original MDAuto code, text and layout.
 */
public final class V8Screens {
    private V8Screens() {}

    public static final String PREFS = "mdauto_ui";
    public static final String KEY_ONBOARDED = "v8_onboarding_done";
    public static final String KEY_FONT = "v8_font";
    public static final String EXTRA_KIND = "v8_picker_kind";
    public static final String EXTRA_PICKED = "v8_picked";
    public static final String EXTRA_FEATURE = "v8_feature";

    /** String-resource keys this file looks up (fallback = literal). */
    public static final String[] STRING_KEYS = {
            "v8_onboarding_title", "v8_welcome", "v8_next", "v8_back",
            "v8_skip", "v8_finish", "v8_permissions_wizard",
            "v8_catalog", "v8_install", "v8_installed",
            "v8_block_library", "v8_variable_inspector",
            "v8_log_viewer", "v8_settings", "v8_help_center",
            "v8_font_picker", "v8_sound_picker", "v8_icon_picker",
            "v8_wallpaper_picker", "v8_search", "v8_export",
            "v8_about_licenses", "v8_self_test"};

    /** True once onboarding was finished or skipped. MainActivity hook:
     *  if (!V8Screens.onboarded(this)) start onboarding instead. */
    public static boolean onboarded(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_ONBOARDED, false);
    }

    public static void setOnboarded(Context ctx, boolean done) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ONBOARDED, done).apply();
    }

    public static Intent onboardingIntent(Context ctx) {
        return new Intent(ctx, OnboardingActivity.class);
    }
    public static Intent permissionWizardIntent(Context ctx,
                                                String feature) {
        Intent i = new Intent(ctx, PermissionWizardActivity.class);
        if (feature != null) i.putExtra(EXTRA_FEATURE, feature);
        return i;
    }
    public static Intent catalogIntent(Context ctx) {
        return new Intent(ctx, CatalogActivity.class);
    }
    public static Intent blockLibraryIntent(Context ctx) {
        return new Intent(ctx, BlockLibraryActivity.class);
    }
    public static Intent variableInspectorIntent(Context ctx) {
        return new Intent(ctx, VariableInspectorActivity.class);
    }
    public static Intent logViewerIntent(Context ctx) {
        return new Intent(ctx, LogViewerActivity.class);
    }
    public static Intent settingsIntent(Context ctx) {
        return new Intent(ctx, SettingsActivity.class);
    }
    public static Intent helpIntent(Context ctx) {
        return new Intent(ctx, HelpActivity.class);
    }
    /** kind: "font" | "sound" | "icon" | "wallpaper".
     *  Result: EXTRA_PICKED = chosen name/value. */
    public static Intent pickerIntent(Context ctx, String kind) {
        Intent i = new Intent(ctx, PickerActivity.class);
        i.putExtra(EXTRA_KIND, kind);
        return i;
    }

    // ==================================================================
    // Shared base + widgets
    // ==================================================================

    public abstract static class Base extends Activity {
        protected SettingsExtras.Palette pal;
        protected boolean fa;
        protected LinearLayout content;

        @Override protected void attachBaseContext(Context base) {
            super.attachBaseContext(SettingsExtras.wrapLocale(base));
        }

        protected void initBase() {
            fa = "fa".equals(SettingsExtras.language(this));
            pal = SettingsExtras.palette(this);
        }

        protected String t(String en, String faText) {
            return fa ? faText : en;
        }

        /** Resource-by-name first (v8_* keys), literal fallback. */
        protected String str(String key, String en, String faText) {
            int id = getResources().getIdentifier(key, "string",
                    getPackageName());
            if (id != 0) {
                try { return getString(id); }
                catch (Exception ignored) {}
            }
            return t(en, faText);
        }

        protected int dp(int v) {
            return (int) (v * getResources().getDisplayMetrics().density);
        }

        protected SharedPreferences prefs() {
            return getSharedPreferences(PREFS, MODE_PRIVATE);
        }

        /** Header (back + title) + scrolling content column. */
        protected LinearLayout scaffold(String title) {
            initBase();
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setBackgroundColor(pal.bg);
            String lang = SettingsExtras.language(this);
            boolean rtl = "fa".equals(lang) || "ar".equals(lang)
                    || "ur".equals(lang) || "he".equals(lang);
            root.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL
                    : View.LAYOUT_DIRECTION_LTR);

            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(dp(8), dp(10), dp(16), dp(10));
            TextView back = new TextView(this);
            back.setText(rtl ? "›" : "‹");
            back.setTextSize(28);
            back.setTextColor(pal.accent);
            back.setPadding(dp(10), 0, dp(10), 0);
            back.setContentDescription(t("Back", "بازگشت"));
            back.setOnClickListener(v -> onBackPressed());
            header.addView(back);
            TextView titleView = new TextView(this);
            titleView.setText(title);
            titleView.setTextSize(20);
            titleView.setTypeface(Typeface.DEFAULT_BOLD);
            titleView.setTextColor(pal.text);
            header.addView(titleView);
            root.addView(header);

            ScrollView scroll = new ScrollView(this);
            content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(16), dp(8), dp(16), dp(24));
            scroll.addView(content);
            root.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            setContentView(root);
            return content;
        }

        protected GradientDrawable rounded(int color, int radiusDp) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(color);
            g.setCornerRadius(dp(radiusDp));
            return g;
        }

        protected LinearLayout card() {
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setBackground(rounded(pal.card, 14));
            c.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(Ui.CARD_GAP_DP);
            c.setLayoutParams(lp);
            return c;
        }

        protected TextView text(String s, float size, int color,
                                boolean bold) {
            TextView v = new TextView(this);
            v.setText(s);
            v.setTextSize(size);
            v.setTextColor(color);
            // Keep font padding: tall Persian glyphs clip without it.
            v.setIncludeFontPadding(true);
            if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
            return v;
        }

        protected TextView sectionTitle(String s) {
            TextView v = text(s, 15, pal.accent, true);
            v.setPadding(0, dp(12), 0, dp(6));
            return v;
        }

        protected Button button(String label, boolean primary,
                                View.OnClickListener click) {
            Button b = Ui.fixButton(new Button(this));
            b.setText(label);
            b.setAllCaps(false);
            b.setTextColor(primary ? pal.onAccent() : pal.text);
            b.setBackground(rounded(primary ? pal.accent : pal.card2, 10));
            b.setPadding(dp(14), dp(6), dp(14), dp(6));
            b.setOnClickListener(click);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(8));
            lp.topMargin = dp(6);
            b.setLayoutParams(lp);
            return b;
        }

        /** Standalone button in a vertical column: full width, 48dp,
         *  8dp gaps to neighbours. A wrap-content button here floats
         *  small at the start edge (dashboard "Manage categories"). */
        protected Button wideButton(String label, boolean primary,
                                    View.OnClickListener click) {
            Button b = button(label, primary, click);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
            lp.setMargins(0, dp(4), 0, dp(4));
            b.setLayoutParams(lp);
            return b;
        }

        protected LinearLayout rowOf(View... views) {
            boolean allButtons = views.length > 0;
            for (View v : views)
                if (!(v instanceof Button)) allButtons = false;
            if (allButtons) {
                // Wrapped weighted rows (v13): Delete/Remove can
                // never be squeezed out at 320dp.
                Ui.ButtonBar bar = new Ui.ButtonBar(this);
                for (View v : views) bar.addView(v);
                return bar;
            }
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            Ui.applyRtl(row);
            for (View v : views) row.addView(v);
            return row;
        }

        protected Ui.ButtonBar buttonBar() {
            return new Ui.ButtonBar(this);
        }

        protected EditText searchField(String hint,
                                       final Runnable onChange) {
            EditText e = new EditText(this);
            e.setHint(hint);
            e.setSingleLine(true);
            e.setTextColor(pal.text);
            e.setHintTextColor(pal.muted);
            e.setBackground(rounded(pal.card, 10));
            e.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(Ui.CARD_GAP_DP);
            e.setLayoutParams(lp);
            e.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b,
                        int c) {}
                public void afterTextChanged(Editable s) {
                    if (onChange != null) onChange.run();
                }
            });
            return e;
        }

        /** Horizontally scrolling chip row; returns the chip container
         *  so callers can rebuild it to move the highlight. */
        protected LinearLayout chipRow() {
            HorizontalScrollView hsv = new HorizontalScrollView(this);
            hsv.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            hsv.addView(row);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(Ui.CARD_GAP_DP);
            hsv.setLayoutParams(lp);
            content.addView(hsv);
            return row;
        }

        protected Button chip(String label, boolean selected,
                              View.OnClickListener click) {
            Button b = Ui.fixButton(new Button(this));
            b.setText(label);
            b.setAllCaps(false);
            b.setTextSize(13);
            b.setTextColor(selected ? pal.onAccent() : pal.muted);
            b.setBackground(rounded(selected ? pal.accent : pal.card, 16));
            b.setPadding(dp(14), dp(6), dp(14), dp(6));
            b.setMinHeight(dp(44));
            b.setMinimumHeight(dp(44));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(8));
            b.setLayoutParams(lp);
            b.setOnClickListener(click);
            return b;
        }

        protected void toast(String s) {
            Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
        }

        protected void shareText(String subject, String body) {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_SUBJECT, subject);
            i.putExtra(Intent.EXTRA_TEXT, body);
            try {
                startActivity(Intent.createChooser(i, subject));
            } catch (Exception e) {
                copyToClipboard(body);
                toast(t("Copied to clipboard", "در حافظه کپی شد"));
            }
        }

        protected void copyToClipboard(String s) {
            ClipboardManager cm = (ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            if (cm != null)
                cm.setPrimaryClip(ClipData.newPlainText("MDAuto", s));
        }

        protected void confirm(String title, String body,
                               Runnable onYes) {
            new AlertDialog.Builder(this)
                    .setTitle(title).setMessage(body)
                    .setPositiveButton(t("Yes", "بله"),
                            (d, w) -> onYes.run())
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        protected String formatTime(long ms) {
            if (ms <= 0) return "—";
            return new SimpleDateFormat("yyyy-MM-dd HH:mm",
                    Locale.US).format(new Date(ms));
        }

        protected int drawableId(String name) {
            if (name == null || name.isEmpty()) return 0;
            return getResources().getIdentifier(name, "drawable",
                    getPackageName());
        }

        protected ImageView iconView(String drawableName, int sizeDp) {
            ImageView iv = new ImageView(this);
            int id = drawableId(drawableName);
            if (id != 0) iv.setImageResource(id);
            iv.setColorFilter(pal.accent);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(sizeDp), dp(sizeDp));
            lp.setMarginEnd(dp(10));
            iv.setLayoutParams(lp);
            return iv;
        }

        /** Open a system settings screen, falling back gracefully. */
        protected boolean openSettings(String action, boolean withPackage) {
            try {
                Intent i = new Intent(action);
                if (withPackage)
                    i.setData(Uri.parse("package:" + getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return true;
            } catch (Exception e) {
                try {
                    startActivity(new Intent(Settings.ACTION_SETTINGS));
                    return true;
                } catch (Exception e2) {
                    toast(t("Could not open system settings",
                            "تنظیمات سیستم باز نشد"));
                    return false;
                }
            }
        }
    }

    // ==================================================================
    // 1. Onboarding
    // ==================================================================

    /**
     * First-run flow: welcome → language → what a macro is →
     * permissions overview (into the wizard) → starter template →
     * terminal/Python → done. Skippable at every step; completion is
     * stored in {@link #KEY_ONBOARDED}. Finishing (or skipping) opens
     * MainActivity unless EXTRA "v8_no_main" is set (replay from
     * settings).
     */
    public static class OnboardingActivity extends Base {
        private int step = 0;
        private static final int STEPS = 6;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            if (saved != null) step = saved.getInt("step", 0);
            show();
        }

        @Override protected void onSaveInstanceState(Bundle out) {
            super.onSaveInstanceState(out);
            out.putInt("step", step);
        }

        private void finishOnboarding() {
            setOnboarded(this, true);
            if (!getIntent().getBooleanExtra("v8_no_main", false)) {
                Intent i = new Intent(this, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(i);
            }
            finish();
        }

        private void show() {
            scaffold(str("v8_onboarding_title", "Welcome to MDAuto",
                    "به MDAuto خوش آمدید"));
            // progress dots
            LinearLayout dots = new LinearLayout(this);
            dots.setOrientation(LinearLayout.HORIZONTAL);
            dots.setGravity(Gravity.CENTER);
            for (int i = 0; i < STEPS; i++) {
                TextView d = text(i == step ? "●" : "○", 14,
                        i == step ? pal.accent : pal.muted, false);
                d.setPadding(dp(3), 0, dp(3), dp(8));
                dots.addView(d);
            }
            content.addView(dots);

            LinearLayout card = card();
            content.addView(card);
            switch (step) {
                case 0: stepWelcome(card); break;
                case 1: stepLanguage(card); break;
                case 2: stepConcept(card); break;
                case 3: stepPermissions(card); break;
                case 4: stepTemplate(card); break;
                default: stepTerminal(card); break;
            }

            Ui.ButtonBar nav = buttonBar();
            if (step > 0)
                nav.addView(button(str("v8_back", "Back", "قبلی"), false,
                        v -> { step--; show(); }));
            nav.addView(button(str("v8_skip", "Skip", "رد کردن"), false,
                    v -> finishOnboarding()));
            boolean last = step == STEPS - 1;
            nav.addView(button(last
                    ? str("v8_finish", "Start using MDAuto", "شروع کنید")
                    : str("v8_next", "Next", "بعدی"), true, v -> {
                if (last) finishOnboarding();
                else { step++; show(); }
            }));
            content.addView(nav);
        }

        private void stepWelcome(LinearLayout card) {
            card.addView(iconView("ic_launcher_bolt", 56));
            card.addView(text(str("v8_welcome",
                    "Automate your phone, your way",
                    "گوشی‌تان را به روش خودتان خودکار کنید"), 20, pal.text,
                    true));
            card.addView(text(t(
                    "MDAuto runs your own rules: when something happens, "
                    + "do these things, only if conditions hold. It also "
                    + "includes a full terminal with Python, so a macro "
                    + "can go as deep as you want.",
                    "MDAuto قوانین خودتان را اجرا می‌کند: وقتی اتفاقی افتاد، "
                    + "این کارها را انجام بده، فقط اگر شرط‌ها برقرار بود. "
                    + "یک ترمینال کامل با پایتون هم دارد تا ماکروها به هر "
                    + "عمقی که می‌خواهید برسند."), 15, pal.muted, false));
            V8Engine.CatalogAudit a = V8Engine.auditCatalog();
            card.addView(text(a.format(fa), 13, pal.accent, false));
        }

        private void stepLanguage(LinearLayout card) {
            card.addView(text(t("Choose your language",
                    "زبان خود را انتخاب کنید"), 18, pal.text, true));
            card.addView(text(t(
                    SettingsExtras.LANGUAGES.length
                    + " languages are bundled; you can change this later "
                    + "in Settings.",
                    SettingsExtras.LANGUAGES.length
                    + " زبان همراه برنامه است؛ بعداً در تنظیمات قابل تغییر است."),
                    14, pal.muted, false));
            LinearLayout chips = new LinearLayout(this);
            chips.setOrientation(LinearLayout.HORIZONTAL);
            String current = SettingsExtras.language(this);
            for (String[] lang : new String[][]{
                    {"fa", "فارسی"}, {"en", "English"}}) {
                final String code = lang[0];
                chips.addView(chip(lang[1], code.equals(current), v -> {
                    SettingsExtras.setLanguage(this, code);
                    recreate();
                }));
            }
            card.addView(chips);
            card.addView(wideButton(t("All languages…", "همه زبان‌ها…"), false,
                    v -> startActivity(settingsIntent(this))));
        }

        private void stepConcept(LinearLayout card) {
            card.addView(text(t("How a macro works", "ماکرو چطور کار می‌کند"),
                    18, pal.text, true));
            String[][] rows = {
                    {"ic_trigger_bolt", t("Trigger — when",
                            "تریگر — چه وقت"),
                     t("Time, battery, Wi-Fi, a message, a shake…",
                            "زمان، باتری، وای‌فای، پیام، تکان دادن…")},
                    {"ic_action_play", t("Actions — what",
                            "اکشن‌ها — چه کاری"),
                     t("Run top to bottom: notify, toggle, type, run code…",
                            "از بالا به پایین اجرا می‌شوند: اعلان، تغییر وضعیت، تایپ، اجرای کد…")},
                    {"ic_check", t("Constraints — only if",
                            "محدودیت‌ها — فقط اگر"),
                     t("Charging, on home Wi-Fi, after 22:00…",
                            "در حال شارژ، روی وای‌فای خانه، بعد از ۲۲:۰۰…")},
                    {"ic_var", t("Variables — remember",
                            "متغیرها — به خاطر بسپار"),
                     t("Use {name} inside any text parameter.",
                            "داخل هر پارامتر متنی از {name} استفاده کنید.")}};
            for (String[] row : rows) {
                LinearLayout line = rowOf(iconView(row[0], 28));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(text(row[1], 15, pal.text, true));
                col.addView(text(row[2], 13, pal.muted, false));
                line.addView(col);
                line.setPadding(0, dp(6), 0, dp(6));
                card.addView(line);
            }
        }

        private void stepPermissions(LinearLayout card) {
            card.addView(text(t("Permissions, only when needed",
                    "دسترسی‌ها، فقط وقتی لازم‌اند"), 18, pal.text, true));
            card.addView(text(t(
                    "MDAuto asks for nothing up front. Each feature "
                    + "explains what it needs and why, and the wizard "
                    + "shows what your own macros actually use. Nothing "
                    + "is granted silently.",
                    "MDAuto از اول هیچ دسترسی‌ای نمی‌خواهد. هر قابلیت "
                    + "توضیح می‌دهد چه می‌خواهد و چرا، و دستیار نشان می‌دهد "
                    + "ماکروهای خودتان واقعاً به چه نیاز دارند. هیچ چیز "
                    + "بی‌صدا فعال نمی‌شود."), 14, pal.muted, false));
            card.addView(wideButton(str("v8_permissions_wizard",
                    "Open permission wizard", "باز کردن دستیار دسترسی‌ها"),
                    true, v -> startActivity(
                            permissionWizardIntent(this, null))));
        }

        private void stepTemplate(LinearLayout card) {
            card.addView(text(t("Start from a template",
                    "از یک قالب شروع کنید"), 18, pal.text, true));
            List<TemplatesData.TemplateEntry> templates =
                    TemplatesData.load(this);
            card.addView(text(t(
                    templates.size() + " ready templates are bundled. "
                    + "They are added switched off, so you can review "
                    + "and edit before enabling.",
                    templates.size() + " قالب آماده همراه برنامه است. "
                    + "خاموش اضافه می‌شوند تا قبل از فعال‌کردن بررسی و "
                    + "ویرایششان کنید."), 14, pal.muted, false));
            int shown = 0;
            for (TemplatesData.TemplateEntry e : templates) {
                if (shown++ >= 3) break;
                LinearLayout line = rowOf(iconView(
                        e.icon.isEmpty() ? "ic_star" : e.icon, 26));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(text(e.name, 14, pal.text, true));
                col.addView(text(e.description, 12, pal.muted, false));
                line.addView(col, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                final TemplatesData.TemplateEntry entry = e;
                line.addView(button(str("v8_install", "Install",
                        "نصب"), false, v -> {
                    Store.add(this, entry.toMacro());
                    toast(t("Added (switched off): ", "اضافه شد (خاموش): ")
                            + entry.name);
                }));
                card.addView(line);
            }
            card.addView(wideButton(str("v8_catalog", "Browse the catalog",
                    "مرور کاتالوگ"), true,
                    v -> startActivity(catalogIntent(this))));
        }

        private void stepTerminal(LinearLayout card) {
            card.addView(text(t("Terminal & Python inside",
                    "ترمینال و پایتون داخل برنامه"), 18, pal.text, true));
            card.addView(text(t(
                    "A real Linux terminal lives in the Termux tab. "
                    + "Macros can run shell and Python, and packages "
                    + "install with pkg. First open may take a moment "
                    + "while the environment unpacks.",
                    "یک ترمینال واقعی لینوکس در زبانه ترمینال است. ماکروها "
                    + "می‌توانند شل و پایتون اجرا کنند و بسته‌ها با pkg "
                    + "نصب می‌شوند. باز شدن اول ممکن است کمی طول بکشد تا "
                    + "محیط آماده شود."), 14, pal.muted, false));
            card.addView(wideButton(t("Open terminal", "باز کردن ترمینال"),
                    false, v -> {
                        try {
                            startActivity(new Intent(this,
                                    TerminalActivity.class));
                        } catch (Exception e) {
                            toast(t("Terminal unavailable",
                                    "ترمینال در دسترس نیست"));
                        }
                    }));
            card.addView(text(t(
                    "You can replay this tour any time from Settings → "
                    + "About.",
                    "این آموزش را هر وقت از تنظیمات ← درباره می‌توانید "
                    + "دوباره ببینید."), 13, pal.muted, false));
        }
    }

    // ==================================================================
    // 2. Permission wizard (per feature)
    // ==================================================================

    /**
     * One card per feature: what it unlocks, which of the user's macros
     * need it, live granted/missing status, and the exact system screen
     * or runtime request that grants it. Feature ids match
     * {@link V8Engine#featuresNeededBy}.
     */
    public static class PermissionWizardActivity extends Base {
        private static final int REQ_RUNTIME = 8101;

        static final class Feature {
            final String id, icon, titleEn, titleFa, bodyEn, bodyFa;
            final String[] runtimePerms;   // may be empty
            final String settingsAction;   // may be null
            final boolean settingsWithPackage;
            Feature(String id, String icon, String tEn, String tFa,
                    String bEn, String bFa, String[] perms,
                    String action, boolean withPkg) {
                this.id = id; this.icon = icon;
                titleEn = tEn; titleFa = tFa; bodyEn = bEn; bodyFa = bFa;
                runtimePerms = perms; settingsAction = action;
                settingsWithPackage = withPkg;
            }
        }

        private Feature[] features() {
            return new Feature[]{
                new Feature("notifications", "ic_bell",
                    "Notifications", "اعلان‌ها",
                    "Show macro notifications; read notifications for "
                    + "notification triggers (listener, below).",
                    "نمایش اعلان ماکروها؛ خواندن اعلان‌ها برای تریگرهای "
                    + "اعلان (شنونده، پایین‌تر).",
                    Build.VERSION.SDK_INT >= 33
                            ? new String[]{Manifest.permission
                                    .POST_NOTIFICATIONS}
                            : new String[]{},
                    Settings.ACTION_APP_NOTIFICATION_SETTINGS, false),
                new Feature("accessibility", "ic_eye",
                    "Accessibility service", "سرویس دسترس‌پذیری",
                    "UI interaction: tap, type, read screen text, "
                    + "app-launched detection.",
                    "تعامل با رابط کاربری: ضربه، تایپ، خواندن متن صفحه، "
                    + "تشخیص باز شدن برنامه‌ها.",
                    new String[]{},
                    Settings.ACTION_ACCESSIBILITY_SETTINGS, false),
                new Feature("notification_listener", "ic_bell",
                    "Notification listener", "شنونده اعلان",
                    "React to other apps' notifications and dismiss them.",
                    "واکنش به اعلان برنامه‌های دیگر و بستن آن‌ها.",
                    new String[]{},
                    "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS",
                    false),
                new Feature("overlay", "ic_widget",
                    "Display over other apps", "نمایش روی برنامه‌های دیگر",
                    "Floating buttons/text and scene dialogs.",
                    "دکمه و متن شناور و گفت‌وگوهای صحنه‌ای.",
                    new String[]{},
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true),
                new Feature("write_settings", "ic_brightness",
                    "Modify system settings", "تغییر تنظیمات سیستم",
                    "Brightness, screen timeout, ringtone and similar.",
                    "روشنایی، زمان خاموشی صفحه، زنگ و مانند آن.",
                    new String[]{},
                    Settings.ACTION_MANAGE_WRITE_SETTINGS, true),
                new Feature("battery", "ic_cat_battery",
                    "Ignore battery optimisation",
                    "نادیده گرفتن بهینه‌سازی باتری",
                    "Keeps time/interval triggers reliable in background.",
                    "تریگرهای زمانی و دوره‌ای را در پس‌زمینه قابل اعتماد "
                    + "نگه می‌دارد.",
                    new String[]{},
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    true),
                new Feature("exact_alarm", "ic_alarm",
                    "Exact alarms", "زنگ‌های دقیق",
                    "Time-of-day and sunrise/sunset triggers fire on time.",
                    "تریگرهای ساعت و طلوع/غروب سر وقت اجرا می‌شوند.",
                    new String[]{},
                    Build.VERSION.SDK_INT >= 31
                            ? Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
                            : null, true),
                new Feature("sms", "ic_sms", "SMS", "پیامک",
                    "Send SMS and react to received messages.",
                    "ارسال پیامک و واکنش به پیام‌های دریافتی.",
                    new String[]{Manifest.permission.SEND_SMS,
                            Manifest.permission.RECEIVE_SMS,
                            Manifest.permission.READ_SMS},
                    null, false),
                new Feature("phone", "ic_call", "Phone", "تلفن",
                    "Make calls and react to call state.",
                    "تماس گرفتن و واکنش به وضعیت تماس.",
                    new String[]{Manifest.permission.CALL_PHONE,
                            Manifest.permission.READ_PHONE_STATE,
                            Manifest.permission.READ_CALL_LOG},
                    null, false),
                new Feature("location", "ic_cat_location",
                    "Location", "موقعیت مکانی",
                    "Geofence enter/exit and location values in macros.",
                    "ورود/خروج از محدوده جغرافیایی و مقادیر موقعیت در "
                    + "ماکروها.",
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION},
                    null, false),
                new Feature("camera", "ic_camera", "Camera", "دوربین",
                    "Take photos, scan QR/barcodes, torch.",
                    "عکس گرفتن، اسکن QR/بارکد، چراغ‌قوه.",
                    new String[]{Manifest.permission.CAMERA},
                    null, false),
                new Feature("microphone", "ic_mic",
                    "Microphone", "میکروفون",
                    "Record audio, voice input, sound level.",
                    "ضبط صدا، ورودی صوتی، سطح صدا.",
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    null, false),
                new Feature("calendar", "ic_calendar",
                    "Calendar", "تقویم",
                    "Calendar triggers and adding events.",
                    "تریگرهای تقویم و افزودن رویداد.",
                    new String[]{Manifest.permission.READ_CALENDAR,
                            Manifest.permission.WRITE_CALENDAR},
                    null, false),
                new Feature("contacts", "ic_cat_phone",
                    "Contacts", "مخاطبین",
                    "Look up contacts by name in macros.",
                    "جست‌وجوی مخاطب با نام در ماکروها.",
                    new String[]{Manifest.permission.READ_CONTACTS},
                    null, false),
                new Feature("bluetooth", "ic_bluetooth",
                    "Bluetooth", "بلوتوث",
                    "Bluetooth connected/disconnected triggers and scans.",
                    "تریگرهای اتصال/قطع بلوتوث و اسکن.",
                    Build.VERSION.SDK_INT >= 31
                            ? new String[]{Manifest.permission
                                            .BLUETOOTH_CONNECT,
                                    Manifest.permission.BLUETOOTH_SCAN}
                            : new String[]{},
                    null, false),
                new Feature("storage", "ic_cat_files",
                    "Files & media", "فایل‌ها و رسانه",
                    "Read/write files and media chosen by macros.",
                    "خواندن/نوشتن فایل و رسانه انتخاب‌شده در ماکروها.",
                    Build.VERSION.SDK_INT >= 33
                            ? new String[]{Manifest.permission
                                    .READ_MEDIA_IMAGES}
                            : new String[]{Manifest.permission
                                    .READ_EXTERNAL_STORAGE},
                    null, false),
                new Feature("usage", "ic_cat_apps",
                    "Usage access", "دسترسی به آمار استفاده",
                    "Foreground-app detection without accessibility.",
                    "تشخیص برنامه پیش‌زمینه بدون دسترس‌پذیری.",
                    new String[]{},
                    Settings.ACTION_USAGE_ACCESS_SETTINGS, false),
                new Feature("dnd", "ic_dnd",
                    "Do Not Disturb access", "دسترسی «مزاحم نشوید»",
                    "Toggle Do Not Disturb from macros.",
                    "روشن/خاموش کردن «مزاحم نشوید» از ماکروها.",
                    new String[]{},
                    Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS,
                    false),
                new Feature("sensors", "ic_cat_sensors",
                    "Body sensors & activity", "حسگرهای بدن و فعالیت",
                    "Heart-rate / step / activity-recognition triggers.",
                    "تریگرهای ضربان قلب، گام و تشخیص فعالیت.",
                    Build.VERSION.SDK_INT >= 29
                            ? new String[]{Manifest.permission.BODY_SENSORS,
                                    Manifest.permission
                                            .ACTIVITY_RECOGNITION}
                            : new String[]{Manifest.permission.BODY_SENSORS},
                    null, false),
                new Feature("device_admin", "ic_lock",
                    "Device admin", "مدیر دستگاه",
                    "Lock the screen instantly from a macro.",
                    "قفل فوری صفحه از ماکرو.",
                    new String[]{},
                    "mdauto:device_admin", false),
                new Feature("all_files", "ic_cat_files",
                    "All-files access", "دسترسی به همه فایل‌ها",
                    "Read/write any file from macros and the terminal.",
                    "خواندن/نوشتن هر فایل از ماکروها و ترمینال.",
                    new String[]{},
                    "mdauto:all_files", false),
                new Feature("bg_location", "ic_cat_location",
                    "Background location", "مکان‌یابی پس‌زمینه",
                    "Geofence and location triggers while the app is closed. "
                    + "Granted step by step: foreground first.",
                    "تریگرهای محدوده جغرافیایی و موقعیت وقتی برنامه بسته است. "
                    + "مرحله‌ای فعال می‌شود: اول پیش‌زمینه.",
                    new String[]{},
                    "mdauto:bg_location", false),
                new Feature("adb_grants", "ic_cat_system",
                    "ADB grants", "مجوزهای ADB",
                    "Secure/global settings, full logcat and app-ops via "
                    + "one-time adb pm grant commands (no root).",
                    "تنظیمات امن/سراسری، لاگ کامل و آمار برنامه‌ها با "
                    + "دستورهای یک‌باره adb pm grant (بدون روت).",
                    new String[]{},
                    "mdauto:adb", false),
                new Feature("shizuku", "ic_cat_system",
                    "Shizuku", "Shizuku",
                    "Privileged actions without root via Shizuku + rish.",
                    "اکشن‌های ویژه بدون روت با Shizuku و rish.",
                    new String[]{},
                    "mdauto:shizuku", false),
            };
        }

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            show();
        }

        @Override protected void onResume() {
            super.onResume();
            if (content != null) show(); // refresh granted states
        }

        private boolean runtimeGranted(String[] perms) {
            for (String p : perms)
                if (checkSelfPermission(p)
                        != PackageManager.PERMISSION_GRANTED) return false;
            return true;
        }

        private boolean secureSettingContains(String key) {
            try {
                String v = Settings.Secure.getString(
                        getContentResolver(), key);
                return v != null && v.contains(getPackageName());
            } catch (Exception e) { return false; }
        }

        /** null = cannot tell / not applicable on this Android. */
        private Boolean granted(Feature f) {
            switch (f.id) {
                case "accessibility":
                    return secureSettingContains(
                            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                case "notification_listener":
                    return secureSettingContains(
                            "enabled_notification_listeners");
                case "overlay":
                    return Build.VERSION.SDK_INT < 23
                            || Settings.canDrawOverlays(this);
                case "write_settings":
                    return Build.VERSION.SDK_INT < 23
                            || Settings.System.canWrite(this);
                case "battery": {
                    PowerManager pm = (PowerManager)
                            getSystemService(POWER_SERVICE);
                    return pm != null && pm.isIgnoringBatteryOptimizations(
                            getPackageName());
                }
                case "exact_alarm": {
                    if (Build.VERSION.SDK_INT < 31) return true;
                    AlarmManager am = (AlarmManager)
                            getSystemService(ALARM_SERVICE);
                    return am != null && am.canScheduleExactAlarms();
                }
                case "usage": {
                    try {
                        AppOpsManager ops = (AppOpsManager)
                                getSystemService(APP_OPS_SERVICE);
                        int mode = ops.checkOpNoThrow(
                                AppOpsManager.OPSTR_GET_USAGE_STATS,
                                android.os.Process.myUid(),
                                getPackageName());
                        return mode == AppOpsManager.MODE_ALLOWED;
                    } catch (Exception e) { return null; }
                }
                case "dnd": {
                    NotificationManager nm = (NotificationManager)
                            getSystemService(NOTIFICATION_SERVICE);
                    return nm != null
                            && nm.isNotificationPolicyAccessGranted();
                }
                case "device_admin":
                    return V11.deviceAdminActive(this);
                case "all_files":
                    return V11.allFilesGranted(this);
                case "bg_location":
                    return V11.bgLocationGranted(this);
                case "adb_grants": {
                    for (String perm : V11.ADB_PERMS)
                        if (!V11.adbGranted(this, perm)) return false;
                    return true;
                }
                case "shizuku":
                    return V11.shizukuInstalled(this) && V11.rishPresent();
                default:
                    if (f.runtimePerms.length == 0) return true;
                    return runtimeGranted(f.runtimePerms);
            }
        }

        private void show() {
            scaffold(str("v8_permissions_wizard", "Permission wizard",
                    "دستیار دسترسی‌ها"));
            String focus = getIntent().getStringExtra(EXTRA_FEATURE);
            Map<String, List<String>> usage =
                    V8Engine.featureUsage(this);
            Feature[] all = features();
            int grantedCount = 0, known = 0;
            for (Feature f : all) {
                Boolean g = granted(f);
                if (g != null) { known++; if (g) grantedCount++; }
            }
            content.addView(text(t(
                    grantedCount + " of " + known
                            + " feature permissions are on. "
                            + "Cards marked with your macro names are "
                            + "needed by macros you already have.",
                    grantedCount + " از " + known
                            + " دسترسی قابلیت فعال است. کارت‌هایی که نام "
                            + "ماکروهایتان رویشان است برای ماکروهای موجود "
                            + "لازم‌اند."), 14, pal.muted, false));

            // Needed-by-my-macros first, then the rest.
            List<Feature> ordered = new ArrayList<>(Arrays.asList(all));
            Collections.sort(ordered, (a, b) -> {
                boolean an = usage.containsKey(a.id)
                        || a.id.equals(focus);
                boolean bn = usage.containsKey(b.id)
                        || b.id.equals(focus);
                return an == bn ? 0 : (an ? -1 : 1);
            });
            for (Feature f : ordered) {
                LinearLayout card = card();
                Boolean g = granted(f);
                LinearLayout head = rowOf(iconView(f.icon, 28));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(text(t(f.titleEn, f.titleFa), 16, pal.text,
                        true));
                col.addView(text(g == null
                        ? t("Managed in system settings",
                                "در تنظیمات سیستم مدیریت می‌شود")
                        : g ? t("● Granted", "● فعال است")
                            : t("○ Not granted", "○ فعال نیست"),
                        13, g != null && g ? pal.accent : pal.danger,
                        false));
                head.addView(col, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(head);
                card.addView(text(t(f.bodyEn, f.bodyFa), 13, pal.muted,
                        false));
                List<String> names = usage.get(f.id);
                if (names != null && !names.isEmpty())
                    card.addView(text(t("Needed by: ", "لازم برای: ")
                            + joinNames(names), 12, pal.accent, false));
                Ui.ButtonBar actions = new Ui.ButtonBar(this);
                if (f.runtimePerms.length > 0
                        && !runtimeGranted(f.runtimePerms)) {
                    final Feature feat = f;
                    actions.addView(button(t("Grant", "فعال کردن"), true,
                            v -> requestPermissions(feat.runtimePerms,
                                    REQ_RUNTIME)));
                }
                if (f.settingsAction != null) {
                    final Feature feat = f;
                    actions.addView(button(t("Open settings",
                            "باز کردن تنظیمات"),
                            f.runtimePerms.length == 0, v -> {
                                String act = feat.settingsAction;
                                if ("mdauto:adb".equals(act))
                                    V11.showAdbDialog(this);
                                else if ("mdauto:shizuku".equals(act))
                                    V11.showShizukuDialog(this);
                                else if (act != null
                                        && act.startsWith("mdauto:"))
                                    V11.openAccess(this, act);
                                else
                                    openSettings(act,
                                            feat.settingsWithPackage);
                            }));
                }
                if (actions.getChildCount() > 0) card.addView(actions);
                content.addView(card);
            }
            content.addView(wideButton(t("App permission page",
                    "صفحه دسترسی‌های برنامه"), false,
                    v -> openSettings(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            true)));
        }

        private String joinNames(List<String> names) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < names.size() && i < 4; i++) {
                if (i > 0) sb.append("، ");
                sb.append(names.get(i));
            }
            if (names.size() > 4)
                sb.append(t(" and ", " و ")).append(names.size() - 4)
                        .append(t(" more", " مورد دیگر"));
            return sb.toString();
        }

        @Override public void onRequestPermissionsResult(int code,
                String[] perms, int[] results) {
            super.onRequestPermissionsResult(code, perms, results);
            show();
        }
    }

    // ==================================================================
    // 3. Macro catalog / store
    // ==================================================================

    /**
     * Bundled template catalog with search, category chips, sorting and
     * install (added switched off, like TemplatesData intends), plus an
     * Installed segment to enable/run/remove what is already there.
     * "Store" here is the offline bundled catalog — no network, no
     * account, nothing leaves the device.
     */
    public static class CatalogActivity extends Base {
        private EditText search;
        private LinearLayout chips, listBox;
        private String category = "";
        private String sort = "name"; // name | category | actions
        private boolean installedTab = false;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            show();
        }

        @Override protected void onResume() {
            super.onResume();
            if (listBox != null) refreshList();
        }

        private void show() {
            scaffold(str("v8_catalog", "Macro catalog", "کاتالوگ ماکروها"));
            Ui.ButtonBar tabs = new Ui.ButtonBar(this);
            tabs.addView(chip(t("Templates", "قالب‌ها"), !installedTab,
                    v -> { installedTab = false; show(); }));
            tabs.addView(chip(str("v8_installed", "Installed", "نصب‌شده‌ها"),
                    installedTab, v -> { installedTab = true; show(); }));
            content.addView(tabs);
            search = searchField(str("v8_search", "Search…", "جست‌وجو…"),
                    this::refreshList);
            content.addView(search);
            chips = chipRow();
            listBox = new LinearLayout(this);
            listBox.setOrientation(LinearLayout.VERTICAL);
            content.addView(listBox);
            refreshChips();
            refreshList();
        }

        private void refreshChips() {
            chips.removeAllViews();
            if (installedTab) {
                chips.addView(chip(t("All", "همه"), category.isEmpty(),
                        v -> { category = ""; refreshChips();
                                refreshList(); }));
                Set<String> cats = new HashSet<>();
                for (Macro m : Store.load(this))
                    if (m.category != null && !m.category.isEmpty())
                        cats.add(m.category);
                List<String> sorted = new ArrayList<>(cats);
                Collections.sort(sorted);
                for (String c : sorted) {
                    final String cat = c;
                    chips.addView(chip(cat, cat.equals(category),
                            v -> { category = cat; refreshChips();
                                    refreshList(); }));
                }
                return;
            }
            List<TemplatesData.TemplateEntry> all = TemplatesData.load(this);
            chips.addView(chip(t("All", "همه") + " (" + all.size() + ")",
                    category.isEmpty(),
                    v -> { category = ""; refreshChips(); refreshList(); }));
            for (String c : TemplatesData.categories(all)) {
                final String cat = c;
                int n = TemplatesData.filter(all, cat, "").size();
                chips.addView(chip(cat + " (" + n + ")",
                        cat.equals(category),
                        v -> { category = cat; refreshChips();
                                refreshList(); }));
            }
            chips.addView(chip(t("Sort: ", "مرتب‌سازی: ")
                    + t(sort, sort), false, v -> {
                sort = "name".equals(sort) ? "category"
                        : "category".equals(sort) ? "actions" : "name";
                refreshChips(); refreshList();
            }));
        }

        private void refreshList() {
            if (listBox == null) return;
            listBox.removeAllViews();
            String q = search == null ? ""
                    : search.getText().toString().trim();
            if (installedTab) refreshInstalled(q);
            else refreshTemplates(q);
        }

        private void refreshTemplates(String q) {
            List<TemplatesData.TemplateEntry> entries =
                    new ArrayList<>(TemplatesData.filter(
                            TemplatesData.load(this), category, q));
            Collections.sort(entries, (a, b) -> {
                if ("category".equals(sort)) {
                    int c = a.category.compareToIgnoreCase(b.category);
                    if (c != 0) return c;
                } else if ("actions".equals(sort)) {
                    int c = Integer.compare(b.actionTypes().size(),
                            a.actionTypes().size());
                    if (c != 0) return c;
                }
                return a.name.compareToIgnoreCase(b.name);
            });
            Set<String> installedNames = new HashSet<>();
            for (Macro m : Store.load(this))
                installedNames.add(m.name.toLowerCase(Locale.US));
            listBox.addView(text(entries.size()
                    + t(" templates", " قالب"), 13, pal.muted, false));
            if (entries.isEmpty())
                listBox.addView(text(t("Nothing matches your search.",
                        "چیزی با جست‌وجوی شما نمی‌خواند."), 14, pal.muted,
                        false));
            for (TemplatesData.TemplateEntry e : entries) {
                LinearLayout card = card();
                LinearLayout head = rowOf(iconView(
                        e.icon.isEmpty() ? "ic_star" : e.icon, 30));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(text(e.name, 16, pal.text, true));
                col.addView(text(e.category + " • "
                        + Macro.triggerLabel(e.trigger()) + " • "
                        + e.actionTypes().size()
                        + t(" actions", " اکشن"), 12, pal.muted, false));
                head.addView(col, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                boolean already = installedNames.contains(
                        e.name.toLowerCase(Locale.US));
                if (already)
                    head.addView(text("✓", 18, pal.accent, true));
                card.addView(head);
                if (!e.description.isEmpty())
                    card.addView(text(e.description, 13, pal.muted, false));
                final TemplatesData.TemplateEntry entry = e;
                card.setOnClickListener(v -> showTemplateDetail(entry));
                Ui.ButtonBar actions = new Ui.ButtonBar(this);
                actions.addView(button(str("v8_install", "Install",
                        "نصب"), true, v -> {
                    Store.add(this, entry.toMacro());
                    toast(t("Added switched off: ",
                            "خاموش اضافه شد: ") + entry.name);
                    refreshList();
                }));
                actions.addView(button(t("Details", "جزئیات"), false,
                        v -> showTemplateDetail(entry)));
                card.addView(actions);
                listBox.addView(card);
            }
        }

        private void showTemplateDetail(TemplatesData.TemplateEntry e) {
            StringBuilder sb = new StringBuilder();
            if (!e.description.isEmpty())
                sb.append(e.description).append("\n\n");
            sb.append(t("Category: ", "دسته: ")).append(e.category)
                    .append('\n');
            sb.append(t("Trigger: ", "تریگر: "))
                    .append(Macro.triggerLabel(e.trigger()));
            if (!e.triggerParam().isEmpty())
                sb.append(" (").append(e.triggerParam()).append(')');
            sb.append("\n\n").append(t("Actions:", "اکشن‌ها:")).append('\n');
            int i = 1;
            for (String a : e.actionTypes())
                sb.append(i++).append(". ").append(Macro.actionLabel(a))
                        .append('\n');
            if (!e.needs.isEmpty()) {
                sb.append('\n').append(t("Needs: ", "نیازها: "));
                for (int j = 0; j < e.needs.size(); j++) {
                    if (j > 0) sb.append("، ");
                    sb.append(e.needs.get(j));
                }
                sb.append('\n');
            }
            sb.append('\n').append(t(
                    "Installed switched off so you can review placeholders "
                    + "before enabling.",
                    "خاموش نصب می‌شود تا قبل از فعال‌کردن، جای‌نگهدارها را "
                    + "بررسی کنید."));
            new AlertDialog.Builder(this)
                    .setTitle(e.name)
                    .setMessage(sb.toString())
                    .setPositiveButton(str("v8_install", "Install", "نصب"),
                            (d, w) -> {
                                Store.add(this, e.toMacro());
                                toast(t("Added switched off: ",
                                        "خاموش اضافه شد: ") + e.name);
                                refreshList();
                            })
                    .setNeutralButton(str("v8_permissions_wizard",
                            "Permissions", "دسترسی‌ها"),
                            (d, w) -> startActivity(
                                    permissionWizardIntent(this, null)))
                    .setNegativeButton(t("Close", "بستن"), null)
                    .show();
        }

        private void refreshInstalled(String q) {
            List<Macro> macros = Store.load(this);
            String needle = q.toLowerCase(Locale.US);
            int shown = 0;
            for (Macro m : macros) {
                if (!category.isEmpty() && !category.equals(m.category))
                    continue;
                if (!needle.isEmpty()
                        && !m.name.toLowerCase(Locale.US).contains(needle)
                        && !(m.category == null ? "" : m.category)
                                .toLowerCase(Locale.US).contains(needle))
                    continue;
                shown++;
                LinearLayout card = card();
                LinearLayout head = rowOf(iconView(
                        "block".equals(m.kind) ? "ic_block"
                                : "ic_trigger_bolt", 28));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(text(m.name, 16, pal.text, true));
                col.addView(text((m.category == null
                        || m.category.isEmpty() ? "—" : m.category)
                        + " • " + Macro.triggerLabel(m.trigger)
                        + " • " + m.actions.size() + t(" actions", " اکشن")
                        + (m.lastRun > 0
                                ? "\n" + t("Last run: ", "آخرین اجرا: ")
                                        + formatTime(m.lastRun)
                                : ""), 12, pal.muted, false));
                head.addView(col, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                Switch sw = new Switch(this);
                sw.setChecked(m.enabled);
                final Macro macro = m;
                sw.setOnCheckedChangeListener((b, on) -> {
                    macro.enabled = on;
                    Store.update(this, macro);
                });
                head.addView(sw);
                card.addView(head);
                Ui.ButtonBar actions = new Ui.ButtonBar(this);
                actions.addView(button(t("Run now", "اجرای فوری"), true,
                        v -> new Thread(() -> {
                            V7Engine.ExecLog log =
                                    V8Engine.runMacroProfiled(
                                            getApplicationContext(), macro,
                                            null);
                            runOnUiThread(() -> toast(log == null
                                    ? t("Paused by circuit breaker",
                                            "به‌علت قطع‌کننده متوقف است")
                                    : log.status + " • "
                                            + log.durationMs() + "ms"));
                        }, "v8-run").start()));
                actions.addView(button(t("Duplicate", "تکثیر"), false,
                        v -> {
                            Macro copy = Macro.fromJson(macro.toJson());
                            copy.id = java.util.UUID.randomUUID()
                                    .toString();
                            copy.name = macro.name
                                    + t(" (copy)", " (رونوشت)");
                            copy.enabled = false;
                            Store.add(this, copy);
                            refreshChips(); refreshList();
                        }));
                actions.addView(button(t("Delete", "حذف"), false,
                        v -> confirm(t("Delete macro?", "ماکرو حذف شود؟"),
                                macro.name, () -> {
                                    Store.delete(this, macro.id);
                                    refreshChips(); refreshList();
                                })));
                card.addView(actions);
                listBox.addView(card);
            }
            if (shown == 0)
                listBox.addView(text(t("No installed macros match.",
                        "ماکروی نصب‌شده‌ای نمی‌خواند."), 14, pal.muted,
                        false));
        }
    }

    // ==================================================================
    // 4. Action-block library
    // ==================================================================

    /**
     * Reusable action blocks (V7Engine.BlockLibrary) with search,
     * create/edit interface, action list editing (add/remove/reorder),
     * validation, usage count, duplicate/delete, JSON export/import,
     * and sync into the macro store so run_block finds them.
     */
    public static class BlockLibraryActivity extends Base {
        private EditText search;
        private LinearLayout listBox;
        private static final int REQ_IMPORT = 8201;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            // Adopt blocks that only exist in the macro store, then
            // mirror the library back so run_block resolves by name.
            V7Engine.BlockLibrary.adoptFromStore(this);
            show();
        }

        @Override protected void onResume() {
            super.onResume();
            if (listBox != null) refreshList();
        }

        private void show() {
            scaffold(str("v8_block_library", "Action-block library",
                    "کتابخانه بلوک‌های اکشن"));
            content.addView(text(t(
                    "Blocks are reusable action sequences with declared "
                    + "inputs/outputs. Call one from any macro with the "
                    + "run-block action.",
                    "بلوک‌ها دنباله‌های اکشن قابل استفادهٔ مجدد با ورودی و "
                    + "خروجی مشخص‌اند. با اکشن «اجرای بلوک» از هر ماکرو "
                    + "صدایشان بزنید."), 13, pal.muted, false));
            search = searchField(str("v8_search", "Search blocks…",
                    "جست‌وجوی بلوک…"), this::refreshList);
            content.addView(search);
            Ui.ButtonBar actions = new Ui.ButtonBar(this);
            actions.addView(button(t("New block", "بلوک جدید"), true,
                    v -> editBlock(null)));
            actions.addView(button(str("v8_export", "Export", "برون‌بری"),
                    false, v -> shareText(
                            t("MDAuto action blocks", "بلوک‌های MDAuto"),
                            V7Engine.BlockLibrary.exportJson(this))));
            actions.addView(button(t("Import", "درون‌بری"), false,
                    v -> importDialog()));
            content.addView(actions);
            listBox = new LinearLayout(this);
            listBox.setOrientation(LinearLayout.VERTICAL);
            content.addView(listBox);
            refreshList();
        }

        private void refreshList() {
            if (listBox == null) return;
            listBox.removeAllViews();
            String q = search == null ? ""
                    : search.getText().toString().trim()
                            .toLowerCase(Locale.US);
            List<Macro> blocks = V7Engine.BlockLibrary.list(this);
            int shown = 0;
            for (Macro b : blocks) {
                if (!q.isEmpty()
                        && !b.name.toLowerCase(Locale.US).contains(q)
                        && !(b.category == null ? "" : b.category)
                                .toLowerCase(Locale.US).contains(q))
                    continue;
                shown++;
                LinearLayout card = card();
                LinearLayout head = rowOf(iconView("ic_block", 28));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(text(b.name, 16, pal.text, true));
                col.addView(text(b.actions.size() + t(" actions", " اکشن")
                        + " • " + t("used by ", "استفاده در ")
                        + V7Engine.BlockLibrary.usageCount(this, b)
                        + t(" macro(s)", " ماکرو")
                        + (b.blockInputs.isEmpty() ? ""
                                : "\n" + t("Inputs: ", "ورودی‌ها: ")
                                        + b.blockInputs)
                        + (b.blockOutputs.isEmpty() ? ""
                                : "\n" + t("Outputs: ", "خروجی‌ها: ")
                                        + b.blockOutputs),
                        12, pal.muted, false));
                head.addView(col, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(head);
                List<String> problems =
                        V7Engine.BlockLibrary.validate(b);
                if (!problems.isEmpty())
                    card.addView(text("⚠ " + problems.get(0), 12,
                            pal.danger, false));
                final Macro block = b;
                Ui.ButtonBar actions = new Ui.ButtonBar(this);
                actions.addView(button(t("Edit", "ویرایش"), true,
                        v -> editBlock(block)));
                actions.addView(button(t("Actions", "اکشن‌ها"), false,
                        v -> editActions(block)));
                actions.addView(button(t("Duplicate", "تکثیر"), false,
                        v -> {
                            V7Engine.BlockLibrary.duplicate(this, block.id);
                            V7Engine.BlockLibrary.syncToStore(this);
                            refreshList();
                        }));
                actions.addView(button(t("Delete", "حذف"), false,
                        v -> confirm(t("Delete block?", "بلوک حذف شود؟"),
                                block.name, () -> {
                                    V7Engine.BlockLibrary.delete(
                                            this, block.id);
                                    Store.delete(this, block.id);
                                    refreshList();
                                })));
                card.addView(actions);
                listBox.addView(card);
            }
            if (shown == 0)
                listBox.addView(text(t(
                        "No blocks yet. Create one, or extract actions "
                        + "from a macro in the editor.",
                        "هنوز بلوکی نیست. یکی بسازید یا از ویرایشگر ماکرو "
                        + "اکشن‌ها را استخراج کنید."), 14, pal.muted, false));
        }

        private EditText field(String hint, String value) {
            EditText e = new EditText(this);
            e.setHint(hint);
            e.setText(value == null ? "" : value);
            e.setSingleLine(true);
            return e;
        }

        private void editBlock(Macro existing) {
            LinearLayout form = new LinearLayout(this);
            form.setOrientation(LinearLayout.VERTICAL);
            int pad = dp(20);
            form.setPadding(pad, dp(8), pad, 0);
            EditText name = field(t("Block name", "نام بلوک"),
                    existing == null ? "" : existing.name);
            EditText category = field(t("Category", "دسته"),
                    existing == null ? "" : existing.category);
            EditText inputs = field(t("Inputs (comma separated)",
                    "ورودی‌ها (با ویرگول)"),
                    existing == null ? "" : existing.blockInputs);
            EditText outputs = field(t("Outputs (comma separated)",
                    "خروجی‌ها (با ویرگول)"),
                    existing == null ? "" : existing.blockOutputs);
            form.addView(name); form.addView(category);
            form.addView(inputs); form.addView(outputs);
            new AlertDialog.Builder(this)
                    .setTitle(existing == null
                            ? t("New block", "بلوک جدید")
                            : t("Edit block", "ویرایش بلوک"))
                    .setView(form)
                    .setPositiveButton(t("Save", "ذخیره"), (d, w) -> {
                        Macro b = existing == null ? new Macro()
                                : existing;
                        b.kind = "block";
                        b.trigger = "manual";
                        b.name = name.getText().toString().trim();
                        if (b.name.isEmpty())
                            b.name = t("Untitled block", "بلوک بی‌نام");
                        b.category = category.getText().toString().trim();
                        b.blockInputs = inputs.getText().toString().trim();
                        b.blockOutputs = outputs.getText().toString()
                                .trim();
                        V7Engine.BlockLibrary.upsert(this, b);
                        V7Engine.BlockLibrary.syncToStore(this);
                        refreshList();
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        /** Simple action-list editor: add (searchable picker), remove,
         *  move up/down. Fine-grained params stay in MainActivity's
         *  editor / ConfigDialog. */
        private void editActions(Macro block) {
            scaffold(block.name);
            content.addView(wideButton(t("‹ Back to library",
                    "‹ بازگشت به کتابخانه"), false, v -> show()));
            for (int i = 0; i < block.actions.size(); i++) {
                final int idx = i;
                Macro.ActionItem a = block.actions.get(i);
                LinearLayout card = card();
                card.addView(text((i + 1) + ". "
                        + Macro.actionLabel(ItemConfig.baseType(a.type)),
                        15, pal.text, true));
                String param = (a.param + (a.param2.isEmpty() ? ""
                        : " | " + a.param2)).trim();
                if (!param.isEmpty())
                    card.addView(text(param, 12, pal.muted, false));
                Ui.ButtonBar actions = new Ui.ButtonBar(this);
                actions.addView(button("↑", false, v -> {
                    if (idx > 0) {
                        Collections.swap(block.actions, idx, idx - 1);
                        saveBlock(block); editActions(block);
                    }
                }));
                actions.addView(button("↓", false, v -> {
                    if (idx < block.actions.size() - 1) {
                        Collections.swap(block.actions, idx, idx + 1);
                        saveBlock(block); editActions(block);
                    }
                }));
                actions.addView(button(t("Remove", "حذف"), false, v -> {
                    block.actions.remove(idx);
                    saveBlock(block); editActions(block);
                }));
                card.addView(actions);
                content.addView(card);
            }
            content.addView(wideButton(t("Add action…", "افزودن اکشن…"), true,
                    v -> pickAction(block)));
        }

        private void saveBlock(Macro block) {
            block.syncLegacy();
            V7Engine.BlockLibrary.upsert(this, block);
            V7Engine.BlockLibrary.syncToStore(this);
        }

        private void pickAction(Macro block) {
            LinearLayout form = new LinearLayout(this);
            form.setOrientation(LinearLayout.VERTICAL);
            EditText searchBox = field(str("v8_search", "Search actions…",
                    "جست‌وجوی اکشن…"), "");
            form.addView(searchBox);
            ScrollView scroll = new ScrollView(this);
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(list);
            form.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    Ui.cappedHeight(this, 360, 0.52f)));
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle(t("Add action", "افزودن اکشن"))
                    .setView(form)
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .create();
            Runnable rebuild = () -> {
                list.removeAllViews();
                String q = searchBox.getText().toString().trim()
                        .toLowerCase(Locale.US);
                int shown = 0;
                for (String id : Macro.ACTIONS) {
                    String label = Macro.actionLabel(id);
                    if (!q.isEmpty()
                            && !label.toLowerCase(Locale.US).contains(q)
                            && !id.contains(q)) continue;
                    if (++shown > 60) break;
                    TextView row = text(label, 15, pal.text, false);
                    row.setPadding(dp(16), dp(10), dp(16), dp(10));
                    final String actionId = id;
                    row.setOnClickListener(v -> {
                        block.actions.add(new Macro.ActionItem(
                                actionId, "", ""));
                        saveBlock(block);
                        dialog.dismiss();
                        editActions(block);
                    });
                    list.addView(row);
                }
            };
            searchBox.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b,
                        int c) {}
                public void afterTextChanged(Editable s) { rebuild.run(); }
            });
            rebuild.run();
            dialog.show();
        }

        private void importDialog() {
            EditText paste = new EditText(this);
            paste.setHint(t("Paste block-library JSON…",
                    "JSON کتابخانه بلوک را بچسبانید…"));
            paste.setMinLines(4);
            new AlertDialog.Builder(this)
                    .setTitle(t("Import blocks", "درون‌بری بلوک‌ها"))
                    .setView(paste)
                    .setPositiveButton(t("Import", "درون‌بری"), (d, w) -> {
                        int n = V7Engine.BlockLibrary.importJson(this,
                                paste.getText().toString());
                        V7Engine.BlockLibrary.syncToStore(this);
                        toast(n < 0
                                ? t("Import failed", "درون‌بری ناموفق بود")
                                : t("Imported ", "درون‌بری شد: ") + n);
                        refreshList();
                    })
                    .setNeutralButton(t("From file…", "از فایل…"), (d, w) -> {
                        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        i.setType("application/json");
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        try {
                            startActivityForResult(i, REQ_IMPORT);
                        } catch (Exception e) {
                            toast(t("No file picker", "انتخاب‌گر فایل نیست"));
                        }
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        @Override protected void onActivityResult(int req, int res,
                                                  Intent data) {
            super.onActivityResult(req, res, data);
            if (req == REQ_IMPORT && res == RESULT_OK && data != null
                    && data.getData() != null) {
                String text = readUriText(data.getData());
                int n = V7Engine.BlockLibrary.importJson(this, text);
                V7Engine.BlockLibrary.syncToStore(this);
                toast(n < 0 ? t("Import failed", "درون‌بری ناموفق بود")
                        : t("Imported ", "درون‌بری شد: ") + n);
                refreshList();
            }
        }

        private String readUriText(Uri uri) {
            try (InputStream in = getContentResolver()
                    .openInputStream(uri)) {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int n;
                while (in != null && (n = in.read(chunk)) > 0)
                    buf.write(chunk, 0, n);
                return new String(buf.toByteArray(),
                        StandardCharsets.UTF_8);
            } catch (Exception e) { return ""; }
        }
    }

    // ==================================================================
    // 5. Variable inspector
    // ==================================================================

    /**
     * Typed variable inspector over V7Engine.inspectVariables: search,
     * type filter, sort, add/edit/delete, JSON pretty view, magic-text
     * token reference (tap to copy), export and clear-all.
     */
    public static class VariableInspectorActivity extends Base {
        private EditText search;
        private LinearLayout chips, listBox;
        private String typeFilter = "";
        private String sort = "name"; // name | size | type

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            show();
        }

        private void show() {
            scaffold(str("v8_variable_inspector", "Variable inspector",
                    "بازرس متغیرها"));
            search = searchField(str("v8_search",
                    "Search name or value…", "جست‌وجوی نام یا مقدار…"),
                    this::refreshList);
            content.addView(search);
            chips = chipRow();
            Ui.ButtonBar actions = new Ui.ButtonBar(this);
            actions.addView(button(t("Add variable", "افزودن متغیر"),
                    true, v -> editVariable(null)));
            actions.addView(button(t("Magic text", "متن جادویی"), false,
                    v -> showMagicTokens()));
            actions.addView(button(str("v8_export", "Export", "برون‌بری"),
                    false, v -> shareText(
                            t("MDAuto variables", "متغیرهای MDAuto"),
                            V7Engine.formatVariables(
                                    V7Engine.inspectVariables(this, null)))));
            actions.addView(button(t("Clear all", "پاک کردن همه"), false,
                    v -> confirm(t("Delete all variables?",
                            "همه متغیرها حذف شوند؟"),
                            t("Macros using them will see empty values.",
                              "ماکروهایی که از آن‌ها استفاده می‌کنند مقدار خالی می‌بینند."),
                            () -> {
                                for (String name : new ArrayList<>(
                                        Vars.all(this).keySet()))
                                    Vars.remove(this, name);
                                refreshChips(); refreshList();
                            })));
            content.addView(actions);
            listBox = new LinearLayout(this);
            listBox.setOrientation(LinearLayout.VERTICAL);
            content.addView(listBox);
            refreshChips();
            refreshList();
        }

        private void refreshChips() {
            chips.removeAllViews();
            List<V7Engine.VarInfo> all =
                    V7Engine.inspectVariables(this, null);
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (V7Engine.VarInfo v : all) {
                Integer n = counts.get(v.type);
                counts.put(v.type, n == null ? 1 : n + 1);
            }
            chips.addView(chip(t("All", "همه") + " (" + all.size() + ")",
                    typeFilter.isEmpty(), v -> {
                        typeFilter = ""; refreshChips(); refreshList();
                    }));
            for (Map.Entry<String, Integer> e : counts.entrySet()) {
                final String type = e.getKey();
                chips.addView(chip(type + " (" + e.getValue() + ")",
                        type.equals(typeFilter), v -> {
                            typeFilter = type;
                            refreshChips(); refreshList();
                        }));
            }
            chips.addView(chip(t("Sort: ", "مرتب‌سازی: ") + sort, false,
                    v -> {
                        sort = "name".equals(sort) ? "size"
                                : "size".equals(sort) ? "type" : "name";
                        refreshChips(); refreshList();
                    }));
        }

        private void refreshList() {
            if (listBox == null) return;
            listBox.removeAllViews();
            String q = search == null ? ""
                    : search.getText().toString();
            List<V7Engine.VarInfo> vars = new ArrayList<>(
                    V7Engine.filterVariables(
                            V7Engine.inspectVariables(this, null),
                            q, typeFilter));
            Collections.sort(vars, (a, b) -> {
                if ("size".equals(sort))
                    return Integer.compare(b.size, a.size);
                if ("type".equals(sort)) {
                    int c = a.type.compareTo(b.type);
                    if (c != 0) return c;
                }
                return a.name.compareToIgnoreCase(b.name);
            });
            if (vars.isEmpty())
                listBox.addView(text(t(
                        "No variables yet. Set one from a macro or add "
                        + "it here.",
                        "هنوز متغیری نیست. از ماکرو تنظیمش کنید یا اینجا "
                        + "اضافه کنید."), 14, pal.muted, false));
            for (V7Engine.VarInfo v : vars) {
                LinearLayout card = card();
                LinearLayout head = rowOf(iconView("ic_var", 26));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(text("{" + v.name + "}", 16, pal.text, true));
                col.addView(text(v.type + " • " + v.scope + " • "
                        + v.size + t(" chars/entries", " نویسه/عضو"),
                        12, pal.muted, false));
                head.addView(col, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(head);
                TextView preview = text(v.preview.isEmpty()
                        ? t("(empty)", "(خالی)") : v.preview,
                        13, pal.muted, false);
                preview.setTypeface(Typeface.MONOSPACE);
                card.addView(preview);
                final V7Engine.VarInfo info = v;
                Ui.ButtonBar actions = new Ui.ButtonBar(this);
                actions.addView(button(t("Edit", "ویرایش"), true,
                        x -> editVariable(info)));
                actions.addView(button(t("Copy", "کپی"), false, x -> {
                    copyToClipboard(info.value);
                    toast(t("Copied", "کپی شد"));
                }));
                actions.addView(button(t("Delete", "حذف"), false,
                        x -> confirm(t("Delete variable?",
                                "متغیر حذف شود؟"), info.name, () -> {
                                    Vars.remove(this, info.name);
                                    refreshChips(); refreshList();
                                })));
                card.addView(actions);
                listBox.addView(card);
            }
        }

        private void editVariable(V7Engine.VarInfo existing) {
            LinearLayout form = new LinearLayout(this);
            form.setOrientation(LinearLayout.VERTICAL);
            int pad = dp(20);
            form.setPadding(pad, dp(8), pad, 0);
            EditText name = new EditText(this);
            name.setHint(t("Name (letters, digits, _)",
                    "نام (حروف، رقم، _)"));
            name.setSingleLine(true);
            if (existing != null) {
                name.setText(existing.name);
                name.setEnabled(false);
            }
            EditText value = new EditText(this);
            value.setHint(t("Value", "مقدار"));
            value.setMinLines(3);
            if (existing != null) value.setText(pretty(existing.value));
            TextView typeView = text("", 12, pal.muted, false);
            value.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b,
                        int c) {}
                public void afterTextChanged(Editable s) {
                    typeView.setText(t("Type: ", "نوع: ")
                            + Vars.typeOf(s.toString().trim()));
                }
            });
            form.addView(name); form.addView(value); form.addView(typeView);
            new AlertDialog.Builder(this)
                    .setTitle(existing == null
                            ? t("Add variable", "افزودن متغیر")
                            : t("Edit variable", "ویرایش متغیر"))
                    .setView(form)
                    .setPositiveButton(t("Save", "ذخیره"), (d, w) -> {
                        String n = name.getText().toString().trim();
                        if (n.isEmpty()) {
                            toast(t("Name is empty", "نام خالی است"));
                            return;
                        }
                        Vars.set(this, n,
                                value.getText().toString().trim());
                        refreshChips(); refreshList();
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        private String pretty(String value) {
            String v = value == null ? "" : value.trim();
            try {
                if (v.startsWith("{"))
                    return new org.json.JSONObject(v).toString(2);
                if (v.startsWith("["))
                    return new org.json.JSONArray(v).toString(2);
            } catch (Exception ignored) {}
            return value == null ? "" : value;
        }

        private void showMagicTokens() {
            LinearLayout form = new LinearLayout(this);
            form.setOrientation(LinearLayout.VERTICAL);
            form.addView(text(t(
                    "Tap a token to copy it. Your own variables shadow "
                    + "magic names.",
                    "برای کپی روی هر نشانه بزنید. متغیرهای خودتان بر "
                    + "نام‌های جادویی اولویت دارند."), 13, pal.muted,
                    false));
            ScrollView scroll = new ScrollView(this);
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            for (String token : Vars.MAGIC_TOKENS) {
                TextView row = text("{" + token + "}", 14, pal.text,
                        false);
                row.setTypeface(Typeface.MONOSPACE);
                row.setPadding(dp(8), dp(8), dp(8), dp(8));
                final String tok = token;
                row.setOnClickListener(v -> {
                    copyToClipboard("{" + tok + "}");
                    toast("{" + tok + "}");
                });
                list.addView(row);
            }
            scroll.addView(list);
            form.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    Ui.cappedHeight(this, 420, 0.55f)));
            new AlertDialog.Builder(this)
                    .setTitle(t("Magic text", "متن جادویی") + " ("
                            + Vars.MAGIC_TOKENS.length + ")")
                    .setView(form)
                    .setPositiveButton(t("Close", "بستن"), null)
                    .show();
        }
    }

    // ==================================================================
    // 6. Log viewer (filters / search / export / profiler)
    // ==================================================================

    /**
     * Detailed exec logs (V7Engine) + coarse run history (LogStore) +
     * error journal (V8Engine.Errors), with status filters, search,
     * per-run detail, profiler report and text/JSON export via share
     * sheet or SAF file.
     */
    public static class LogViewerActivity extends Base {
        private EditText search;
        private LinearLayout chips, listBox;
        private String statusFilter = ""; // "", ok, error, stopped, coarse, errors
        private static final int REQ_EXPORT = 8301;
        private String pendingExport = "";

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            show();
        }

        @Override protected void onResume() {
            super.onResume();
            if (listBox != null) refreshList();
        }

        private void show() {
            scaffold(str("v8_log_viewer", "Log viewer", "مشاهده گزارش"));
            search = searchField(str("v8_search",
                    "Search macro, trigger, result…",
                    "جست‌وجوی ماکرو، تریگر، نتیجه…"), this::refreshList);
            content.addView(search);
            chips = chipRow();
            Ui.ButtonBar actions = new Ui.ButtonBar(this);
            actions.addView(button(t("Performance", "کارایی"), true,
                    v -> showProfiler()));
            actions.addView(button(str("v8_export", "Export", "برون‌بری"),
                    false, v -> exportDialog()));
            actions.addView(button(t("Clear", "پاک کردن"), false,
                    v -> confirm(t("Clear all logs?",
                            "همه گزارش‌ها پاک شوند؟"),
                            t("Run history, detailed logs and the error "
                              + "journal will be emptied.",
                              "تاریخچه اجرا، گزارش‌های جزئی و دفتر خطا خالی می‌شوند."),
                            () -> {
                                V7Engine.clearExecLogs(this);
                                LogStore.clear(this);
                                V8Engine.Errors.clearJournal(this);
                                refreshChips(); refreshList();
                            })));
            content.addView(actions);
            listBox = new LinearLayout(this);
            listBox.setOrientation(LinearLayout.VERTICAL);
            content.addView(listBox);
            refreshChips();
            refreshList();
        }

        private void refreshChips() {
            chips.removeAllViews();
            List<V7Engine.ExecLog> logs = V7Engine.execLogs(this);
            int ok = 0, err = 0, stopped = 0;
            for (V7Engine.ExecLog l : logs) {
                if ("ok".equals(l.status)) ok++;
                else if ("error".equals(l.status)) err++;
                else if ("stopped".equals(l.status)) stopped++;
            }
            String[][] defs = {
                    {"", t("All", "همه") + " (" + logs.size() + ")"},
                    {"ok", t("OK", "موفق") + " (" + ok + ")"},
                    {"error", t("Errors", "خطاها") + " (" + err + ")"},
                    {"stopped", t("Stopped", "متوقف") + " (" + stopped
                            + ")"},
                    {"coarse", t("History", "تاریخچه") + " ("
                            + LogStore.list(this).size() + ")"},
                    {"journal", t("Error journal", "دفتر خطا") + " ("
                            + V8Engine.Errors.journal(this).size() + ")"}};
            for (String[] d : defs) {
                final String key = d[0];
                chips.addView(chip(d[1], key.equals(statusFilter),
                        v -> {
                            statusFilter = key;
                            refreshChips(); refreshList();
                        }));
            }
        }

        private void refreshList() {
            if (listBox == null) return;
            listBox.removeAllViews();
            String q = search == null ? ""
                    : search.getText().toString().trim()
                            .toLowerCase(Locale.US);
            if ("coarse".equals(statusFilter)) { refreshCoarse(q); return; }
            if ("journal".equals(statusFilter)) {
                refreshJournal(q); return;
            }
            List<V7Engine.ExecLog> logs = V7Engine.filterExecLogs(
                    V7Engine.execLogs(this), q, statusFilter);
            // filterExecLogs searches name/id/trigger; also match summary
            if (!q.isEmpty()) {
                List<V7Engine.ExecLog> wider = new ArrayList<>();
                for (V7Engine.ExecLog l : V7Engine.execLogs(this)) {
                    if (!statusFilter.isEmpty()
                            && !statusFilter.equals(l.status)) continue;
                    if (l.macroName.toLowerCase(Locale.US).contains(q)
                            || l.trigger.toLowerCase(Locale.US)
                                    .contains(q)
                            || l.summary.toLowerCase(Locale.US)
                                    .contains(q))
                        wider.add(l);
                }
                logs = wider;
            }
            if (logs.isEmpty()) {
                listBox.addView(text(t(
                        "No runs recorded yet. Test-run a macro and it "
                        + "will appear here with per-action timing.",
                        "هنوز اجرایی ثبت نشده است. یک ماکرو را آزمایشی اجرا "
                        + "کنید تا اینجا با زمان‌بندی هر اکشن دیده شود."),
                        14, pal.muted, false));
                return;
            }
            for (V7Engine.ExecLog log : logs) {
                LinearLayout card = card();
                int color = "ok".equals(log.status) ? pal.accent
                        : pal.danger;
                card.addView(text(log.macroName + "  •  " + log.status
                        + "  •  " + log.durationMs() + "ms",
                        15, color, true));
                card.addView(text(formatTime(log.startedAt) + " • "
                        + Macro.triggerLabel(log.trigger) + " • "
                        + log.actions.size() + t(" actions", " اکشن")
                        + (log.errorCount() > 0
                                ? " • " + log.errorCount()
                                        + t(" errors", " خطا") : ""),
                        12, pal.muted, false));
                if (!log.summary.isEmpty())
                    card.addView(text(preview(log.summary, 220), 12,
                            pal.muted, false));
                final V7Engine.ExecLog entry = log;
                card.setOnClickListener(v -> showLogDetail(entry));
                listBox.addView(card);
            }
        }

        private String preview(String s, int max) {
            String one = s.replace('\n', ' ');
            return one.length() > max ? one.substring(0, max) + "…" : one;
        }

        private void refreshCoarse(String q) {
            int shown = 0;
            for (LogStore.Entry e : LogStore.list(this)) {
                if (!q.isEmpty()
                        && !e.macro.toLowerCase(Locale.US).contains(q)
                        && !e.trigger.toLowerCase(Locale.US).contains(q)
                        && !e.result.toLowerCase(Locale.US).contains(q))
                    continue;
                shown++;
                LinearLayout card = card();
                card.addView(text(e.macro + " • "
                        + Macro.triggerLabel(e.trigger), 14, pal.text,
                        true));
                card.addView(text(formatTime(e.time), 12, pal.muted,
                        false));
                if (!e.result.isEmpty())
                    card.addView(text(preview(e.result, 300), 12,
                            pal.muted, false));
                listBox.addView(card);
            }
            if (shown == 0)
                listBox.addView(text(t("History is empty.",
                        "تاریخچه خالی است."), 14, pal.muted, false));
        }

        private void refreshJournal(String q) {
            Map<String, Integer> summary =
                    V8Engine.Errors.journalSummary(this);
            if (!summary.isEmpty())
                listBox.addView(text(summary.toString(), 12, pal.muted,
                        false));
            int shown = 0;
            for (V8Engine.Errors.JournalEntry e
                    : V8Engine.Errors.journal(this)) {
                if (!q.isEmpty()
                        && !e.macro.toLowerCase(Locale.US).contains(q)
                        && !e.action.toLowerCase(Locale.US).contains(q)
                        && !e.message.toLowerCase(Locale.US).contains(q)
                        && !e.category.toLowerCase(Locale.US).contains(q))
                    continue;
                shown++;
                V8Engine.ClassifiedError c =
                        V8Engine.Errors.classify(e.message);
                LinearLayout card = card();
                card.addView(text(c.title(fa) + " • " + e.macro
                        + (e.action.isEmpty() ? ""
                                : " • " + Macro.actionLabel(e.action)),
                        14, pal.danger, true));
                card.addView(text(formatTime(e.time) + "\n"
                        + preview(e.message, 300) + "\n" + c.hint(fa),
                        12, pal.muted, false));
                listBox.addView(card);
            }
            if (shown == 0)
                listBox.addView(text(t("No errors recorded. ",
                        "خطایی ثبت نشده است."), 14, pal.muted, false));
        }

        private void showLogDetail(V7Engine.ExecLog log) {
            StringBuilder sb = new StringBuilder();
            sb.append(formatTime(log.startedAt)).append(" • ")
                    .append(log.durationMs()).append("ms\n\n");
            sb.append(log.format());
            if (!log.changedVariables.isEmpty())
                sb.append("\n\n").append(t("Variables changed: ",
                        "متغیرهای تغییرکرده: "))
                        .append(log.changedVariables);
            V8Engine.Profiler.Stats stats =
                    V8Engine.Profiler.forMacro(this, log.macroId);
            if (stats != null)
                sb.append("\n\n").append(t("Profile: ", "کارایی: "))
                        .append(stats.format(fa));
            new AlertDialog.Builder(this)
                    .setTitle(log.macroName + " [" + log.status + "]")
                    .setMessage(sb.toString())
                    .setPositiveButton(t("Share", "اشتراک"),
                            (d, w) -> shareText(log.macroName,
                                    sb.toString()))
                    .setNegativeButton(t("Close", "بستن"), null)
                    .show();
        }

        private void showProfiler() {
            String report = V8Engine.Profiler.formatReport(this, fa);
            new AlertDialog.Builder(this)
                    .setTitle(t("Performance report", "گزارش کارایی"))
                    .setMessage(report)
                    .setPositiveButton(t("Share", "اشتراک"),
                            (d, w) -> shareText(
                                    t("MDAuto performance",
                                            "کارایی MDAuto"), report))
                    .setNeutralButton(
                            V8Engine.Profiler.enabled(this)
                                    ? t("Turn profiler off",
                                            "خاموش کردن پروفایلر")
                                    : t("Turn profiler on",
                                            "روشن کردن پروفایلر"),
                            (d, w) -> V8Engine.Profiler.setEnabled(this,
                                    !V8Engine.Profiler.enabled(this)))
                    .setNegativeButton(t("Close", "بستن"), null)
                    .show();
        }

        private String exportText() {
            StringBuilder sb = new StringBuilder();
            sb.append(t("MDAuto log export ", "برون‌بری گزارش MDAuto "))
                    .append(formatTime(System.currentTimeMillis()))
                    .append("\n\n");
            for (V7Engine.ExecLog l : V7Engine.execLogs(this))
                sb.append(l.format()).append("\n---\n");
            sb.append('\n').append(V8Engine.Profiler.formatReport(
                    this, fa));
            return sb.toString();
        }

        private String exportJson() {
            try {
                org.json.JSONObject root = new org.json.JSONObject();
                org.json.JSONArray logs = new org.json.JSONArray();
                for (V7Engine.ExecLog l : V7Engine.execLogs(this))
                    logs.put(l.toJson());
                root.put("execLogs", logs);
                org.json.JSONArray journal = new org.json.JSONArray();
                for (V8Engine.Errors.JournalEntry e
                        : V8Engine.Errors.journal(this))
                    journal.put(e.toJson());
                root.put("errorJournal", journal);
                root.put("exportedAt", System.currentTimeMillis());
                return root.toString(2);
            } catch (Exception e) { return "{}"; }
        }

        private void exportDialog() {
            String[] options = {
                    t("Share as text", "اشتراک متنی"),
                    t("Share as JSON", "اشتراک JSON"),
                    t("Save text to file…", "ذخیره متن در فایل…"),
                    t("Save JSON to file…", "ذخیره JSON در فایل…")};
            new AlertDialog.Builder(this)
                    .setTitle(str("v8_export", "Export log",
                            "برون‌بری گزارش"))
                    .setItems(options, (d, which) -> {
                        switch (which) {
                            case 0:
                                shareText(t("MDAuto log", "گزارش MDAuto"),
                                        exportText());
                                break;
                            case 1:
                                shareText(t("MDAuto log JSON",
                                        "گزارش JSON"), exportJson());
                                break;
                            case 2:
                                pendingExport = exportText();
                                createDocument("mdauto-log.txt",
                                        "text/plain");
                                break;
                            default:
                                pendingExport = exportJson();
                                createDocument("mdauto-log.json",
                                        "application/json");
                                break;
                        }
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        private void createDocument(String name, String mime) {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.setType(mime);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.putExtra(Intent.EXTRA_TITLE, name);
            try {
                startActivityForResult(i, REQ_EXPORT);
            } catch (Exception e) {
                copyToClipboard(pendingExport);
                toast(t("No file picker; copied instead",
                        "انتخاب‌گر فایل نیست؛ کپی شد"));
            }
        }

        @Override protected void onActivityResult(int req, int res,
                                                  Intent data) {
            super.onActivityResult(req, res, data);
            if (req == REQ_EXPORT && res == RESULT_OK && data != null
                    && data.getData() != null) {
                try (OutputStream out = getContentResolver()
                        .openOutputStream(data.getData())) {
                    if (out != null) out.write(pendingExport.getBytes(
                            StandardCharsets.UTF_8));
                    toast(t("Saved", "ذخیره شد"));
                } catch (Exception e) {
                    toast(t("Save failed", "ذخیره ناموفق بود"));
                }
            }
        }
    }

    // ==================================================================
    // 7. Help center (assets/help)
    // ==================================================================

    /**
     * Searchable help center reading the bundled markdown guides from
     * assets/help/{fa,en}/ (falling back to help/fa.md / help/en.md).
     * Search matches titles and body text; pages render with a small
     * markdown-lite renderer (headings, lists, bold, code spans).
     */
    public static class HelpActivity extends Base {
        private EditText search;
        private LinearLayout listBox;
        private String helpLang;
        private List<String[]> pages; // [file, title, body]

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            helpLang = fa ? "fa" : "en";
            String page = getIntent().getStringExtra("v8_help_page");
            if (page != null) {
                loadPages();
                for (String[] p : pages)
                    if (p[0].equals(page)) { showPage(p); return; }
            }
            show();
        }

        private String readAsset(String path) {
            try (InputStream in = getAssets().open(path)) {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int n;
                while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
                return new String(buf.toByteArray(),
                        StandardCharsets.UTF_8);
            } catch (Exception e) { return null; }
        }

        private void loadPages() {
            pages = new ArrayList<>();
            String[] files = null;
            try { files = getAssets().list("help/" + helpLang); }
            catch (Exception ignored) {}
            if (files != null && files.length > 0) {
                List<String> sorted = new ArrayList<>(Arrays.asList(files));
                Collections.sort(sorted, (a, b) -> {
                    // getting-started first, then alphabetical
                    if (a.startsWith("getting-started")) return -1;
                    if (b.startsWith("getting-started")) return 1;
                    return a.compareTo(b);
                });
                for (String f : sorted) {
                    if (!f.endsWith(".md")) continue;
                    String body = readAsset("help/" + helpLang + "/" + f);
                    if (body == null) continue;
                    pages.add(new String[]{f, titleOf(body, f), body});
                }
            }
            if (pages.isEmpty()) {
                String body = readAsset("help/" + helpLang + ".md");
                if (body == null) body = readAsset("help/en.md");
                if (body != null)
                    pages.add(new String[]{helpLang + ".md",
                            t("MDAuto guide", "راهنمای MDAuto"), body});
            }
        }

        private String titleOf(String body, String file) {
            for (String line : body.split("\n")) {
                String s = line.trim();
                if (s.startsWith("# "))
                    return s.substring(2).trim();
                if (!s.isEmpty()) break;
            }
            return file.replace(".md", "").replace('-', ' ');
        }

        private void show() {
            scaffold(str("v8_help_center", "Help center",
                    "مرکز راهنما"));
            Ui.ButtonBar langRow = new Ui.ButtonBar(this);
            langRow.addView(chip("فارسی", "fa".equals(helpLang), v -> {
                helpLang = "fa"; loadPages(); show();
            }));
            langRow.addView(chip("English", "en".equals(helpLang), v -> {
                helpLang = "en"; loadPages(); show();
            }));
            content.addView(langRow);
            search = searchField(str("v8_search", "Search help…",
                    "جست‌وجو در راهنما…"), this::refreshList);
            content.addView(search);
            listBox = new LinearLayout(this);
            listBox.setOrientation(LinearLayout.VERTICAL);
            content.addView(listBox);
            loadPages();
            refreshList();
        }

        private void refreshList() {
            if (listBox == null) return;
            listBox.removeAllViews();
            String q = search == null ? ""
                    : search.getText().toString().trim()
                            .toLowerCase(Locale.US);
            int shown = 0;
            for (String[] p : pages) {
                if (!q.isEmpty()
                        && !p[1].toLowerCase(Locale.US).contains(q)
                        && !p[2].toLowerCase(Locale.US).contains(q))
                    continue;
                shown++;
                LinearLayout card = card();
                LinearLayout head = rowOf(iconView("ic_help", 26));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(text(p[1], 16, pal.text, true));
                col.addView(text(snippet(p[2], q), 12, pal.muted, false));
                head.addView(col, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(head);
                final String[] page = p;
                card.setOnClickListener(v -> showPage(page));
                listBox.addView(card);
            }
            if (shown == 0)
                listBox.addView(text(t("No help page matches.",
                        "صفحه راهنمایی نمی‌خواند."), 14, pal.muted, false));
        }

        private String snippet(String body, String q) {
            String flat = body.replaceAll("[#*`>\\-]", " ")
                    .replaceAll("\\s+", " ").trim();
            if (!q.isEmpty()) {
                int idx = flat.toLowerCase(Locale.US).indexOf(q);
                if (idx > 40) flat = "…" + flat.substring(idx - 40);
            }
            return flat.length() > 140
                    ? flat.substring(0, 140) + "…" : flat;
        }

        private void showPage(String[] page) {
            scaffold(page[1]);
            content.addView(wideButton(t("‹ All help", "‹ همه راهنما"),
                    false, v -> show()));
            renderMarkdown(content, page[2]);
            content.addView(wideButton(t("Share this page",
                    "اشتراک این صفحه"), false,
                    v -> shareText(page[1], page[2])));
        }

        /** Markdown-lite: #/##/### headings, - and 1. lists, > quotes,
         *  ``` code blocks, **bold** and `code` stripped to plain. */
        private void renderMarkdown(LinearLayout into, String md) {
            boolean inCode = false;
            StringBuilder code = new StringBuilder();
            for (String raw : md.split("\n")) {
                String line = raw.trim();
                if (line.startsWith("```")) {
                    if (inCode) {
                        TextView cv = text(code.toString(), 12, pal.text,
                                false);
                        cv.setTypeface(Typeface.MONOSPACE);
                        cv.setBackground(rounded(pal.card, 8));
                        cv.setPadding(dp(10), dp(8), dp(10), dp(8));
                        into.addView(cv);
                        code.setLength(0);
                    }
                    inCode = !inCode;
                    continue;
                }
                if (inCode) { code.append(raw).append('\n'); continue; }
                if (line.isEmpty()) continue;
                if (line.startsWith("### ")) {
                    into.addView(sectionTitle(clean(line.substring(4))));
                } else if (line.startsWith("## ")) {
                    TextView h = text(clean(line.substring(3)), 17,
                            pal.text, true);
                    h.setPadding(0, dp(14), 0, dp(4));
                    into.addView(h);
                } else if (line.startsWith("# ")) {
                    TextView h = text(clean(line.substring(2)), 20,
                            pal.text, true);
                    h.setPadding(0, dp(8), 0, dp(6));
                    into.addView(h);
                } else if (line.startsWith("- ") || line.startsWith("* ")) {
                    TextView li = text("•  " + clean(line.substring(2)),
                            14, pal.text, false);
                    li.setPadding(dp(12), dp(2), dp(4), dp(2));
                    into.addView(li);
                } else if (line.matches("^\\d+[.)] .*")) {
                    TextView li = text(clean(line), 14, pal.text, false);
                    li.setPadding(dp(12), dp(2), dp(4), dp(2));
                    into.addView(li);
                } else if (line.startsWith("> ")) {
                    TextView qv = text(clean(line.substring(2)), 14,
                            pal.muted, false);
                    qv.setPadding(dp(14), dp(4), dp(8), dp(4));
                    qv.setBackground(rounded(pal.card, 8));
                    into.addView(qv);
                } else {
                    TextView p = text(clean(line), 14, pal.text, false);
                    p.setPadding(0, dp(3), 0, dp(3));
                    into.addView(p);
                }
            }
            if (inCode && code.length() > 0) {
                TextView cv = text(code.toString(), 12, pal.text, false);
                cv.setTypeface(Typeface.MONOSPACE);
                into.addView(cv);
            }
        }

        private String clean(String s) {
            return s.replaceAll("\\*\\*([^*]+)\\*\\*", "$1")
                    .replaceAll("`([^`]+)`", "$1")
                    .replaceAll("\\[([^\\]]+)\\]\\([^)]+\\)", "$1")
                    .trim();
        }
    }

    // ==================================================================
    // 8. Settings (sectioned)
    // ==================================================================

    /**
     * Sectioned settings: Appearance / Language / Terminal / Backup /
     * Permissions / Engine / About & licences. Writes through the same
     * prefs the rest of the app reads (SettingsExtras) plus v8_* keys
     * documented in V8-SCREENS-NOTES.md for integrator hooks
     * (terminal font size/scrollback/bell, chosen font/icon/sound).
     */
    public static class SettingsActivity extends Base {
        private String section = ""; // "" = section list
        private static final int REQ_BACKUP_EXPORT = 8401;
        private static final int REQ_BACKUP_IMPORT = 8402;
        private String pendingBackup = "";
        private boolean pendingEncrypted = false;

        public static final String KEY_TERMINAL_FONT_SP =
                "v8_terminal_font_sp";
        public static final String KEY_TERMINAL_SCROLLBACK =
                "v8_terminal_scrollback";
        public static final String KEY_TERMINAL_BELL = "v8_terminal_bell";
        public static final String KEY_TERMINAL_VIBRATE =
                "v8_terminal_vibrate";

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String s = getIntent().getStringExtra("v8_section");
            if (s != null) section = s;
            show();
        }

        @Override public void onBackPressed() {
            if (!section.isEmpty()) { section = ""; show(); }
            else super.onBackPressed();
        }

        private void show() {
            scaffold(str("v8_settings", "Settings", "تنظیمات"));
            switch (section) {
                case "appearance": showAppearance(); break;
                case "language": showLanguage(); break;
                case "terminal": showTerminal(); break;
                case "backup": showBackup(); break;
                case "permissions": showPermissionsSummary(); break;
                case "engine": showEngine(); break;
                case "about": showAbout(); break;
                default: showSections(); break;
            }
        }

        private void sectionRow(String icon, String title, String sub,
                                String key) {
            LinearLayout card = card();
            LinearLayout head = rowOf(iconView(icon, 28));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(text(title, 16, pal.text, true));
            col.addView(text(sub, 12, pal.muted, false));
            head.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            head.addView(text(fa ? "‹" : "›", 22, pal.muted, false));
            card.addView(head);
            card.setOnClickListener(v -> { section = key; show(); });
            content.addView(card);
        }

        private void showSections() {
            String langName = SettingsExtras.language(this);
            for (String[] l : SettingsExtras.LANGUAGES)
                if (l[0].equals(langName)) langName = l[1];
            sectionRow("ic_palette", t("Appearance", "ظاهر"),
                    t("Theme, accent, font, icon, wallpaper, sounds",
                      "پوسته، رنگ، قلم، آیکون، پس‌زمینه، صداها"),
                    "appearance");
            sectionRow("ic_language", t("Language", "زبان"), langName,
                    "language");
            sectionRow("ic_cat_terminal", t("Terminal", "ترمینال"),
                    t("Font size, scrollback, bell, Python",
                      "اندازه قلم، تاریخچه، زنگ، پایتون"), "terminal");
            sectionRow("ic_backup", t("Backup & restore",
                    "پشتیبان و بازیابی"),
                    t("Export, import, encrypted backup",
                      "برون‌بری، درون‌بری، پشتیبان رمزدار"), "backup");
            sectionRow("ic_shield", t("Permissions", "دسترسی‌ها"),
                    t("Per-feature wizard and status",
                      "دستیار هر قابلیت و وضعیت"), "permissions");
            sectionRow("ic_v7_wrench", t("Engine", "موتور اجرا"),
                    t("Error policy, profiler, circuit breaker",
                      "سیاست خطا، پروفایلر، قطع‌کننده"), "engine");
            sectionRow("ic_help", str("v8_about_licenses",
                    "About & licences", "درباره و مجوزها"),
                    t("Version, catalog, open-source notices, self-test",
                      "نسخه، کاتالوگ، مجوزهای متن‌باز، خودآزمایی"),
                    "about");
        }

        private LinearLayout backRow() {
            LinearLayout row = rowOf(button(t("‹ Settings",
                    "‹ تنظیمات"), false,
                    v -> { section = ""; show(); }));
            content.addView(row);
            return row;
        }

        // ---- appearance ----
        private void showAppearance() {
            backRow();
            content.addView(sectionTitle(t("Theme", "پوسته")));
            Ui.ButtonBar themes = buttonBar();
            String mode = SettingsExtras.themeMode(this);
            String[][] defs = {
                    {SettingsExtras.THEME_LIGHT, t("Light", "روشن")},
                    {SettingsExtras.THEME_DARK, t("Dark", "تیره")},
                    {SettingsExtras.THEME_SYSTEM, t("System", "سیستم")}};
            for (String[] d : defs) {
                final String m = d[0];
                themes.addView(chip(d[1], m.equals(mode), v -> {
                    SettingsExtras.setThemeMode(this, m);
                    recreate();
                }));
            }
            content.addView(themes);

            content.addView(sectionTitle(t("Accent colour", "رنگ اصلی")));
            Ui.Flow swatches = new Ui.Flow(this, 48);
            int current = SettingsExtras.accent(this);
            for (int i = 0; i < SettingsExtras.ACCENTS.length; i++) {
                final int color = SettingsExtras.ACCENTS[i];
                TextView sw = text(color == current ? "✓" : "", 16,
                        0xFFFFFFFF, true);
                sw.setGravity(Gravity.CENTER);
                sw.setBackground(rounded(color, 20));
                sw.setContentDescription(SettingsExtras.ACCENT_NAMES[i]);
                LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(dp(40), dp(40));
                lp.setMarginEnd(dp(8));
                sw.setLayoutParams(lp);
                sw.setOnClickListener(v -> {
                    SettingsExtras.setAccent(this, color);
                    recreate();
                });
                swatches.addView(sw);
            }
            content.addView(swatches);

            content.addView(sectionTitle(t("Pickers", "انتخاب‌گرها")));
            pickerRow("ic_v7_book", str("v8_font_picker", "Font",
                    "قلم"), prefs().getString(KEY_FONT,
                    t("System default", "پیش‌فرض سیستم")), "font");
            pickerRow("ic_bell", str("v8_sound_picker", "Sounds",
                    "صداها"), prefs().getString("v8_pick_sound",
                    t("Bundled tones", "صداهای همراه")), "sound");
            pickerRow("ic_star", str("v8_icon_picker", "Icons",
                    "آیکون‌ها"), prefs().getString("v8_pick_icon",
                    t("Bundled icon set", "مجموعه آیکون همراه")), "icon");
            pickerRow("ic_palette", str("v8_wallpaper_picker",
                    "Wallpapers", "پس‌زمینه‌ها"),
                    prefs().getString("v8_pick_wallpaper",
                            t("Bundled wallpapers", "پس‌زمینه‌های همراه")),
                    "wallpaper");
        }

        private void pickerRow(String icon, String title, String sub,
                               String kind) {
            LinearLayout card = card();
            LinearLayout head = rowOf(iconView(icon, 26));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(Ui.ellipsize(text(title, 15, pal.text, true), 1));
            col.addView(Ui.ellipsize(text(sub, 12, pal.muted, false), 2));
            head.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            head.addView(text(fa ? "‹" : "›", 22, pal.muted, false));
            card.addView(head);
            card.setOnClickListener(v ->
                    startActivity(pickerIntent(this, kind)));
            content.addView(card);
        }

        // ---- language ----
        private void showLanguage() {
            backRow();
            String current = SettingsExtras.language(this);
            for (String[] lang : SettingsExtras.LANGUAGES) {
                final String code = lang[0];
                LinearLayout card = card();
                LinearLayout head = rowOf();
                head.addView(text(lang[1], 16, pal.text,
                        code.equals(current)));
                View spacer = new View(this);
                head.addView(spacer, new LinearLayout.LayoutParams(0, 1,
                        1f));
                head.addView(text(code, 12, pal.muted, false));
                if (code.equals(current))
                    head.addView(text("  ✓", 16, pal.accent, true));
                card.addView(head);
                card.setOnClickListener(v -> {
                    SettingsExtras.setLanguage(this, code);
                    recreate();
                });
                content.addView(card);
            }
        }

        // ---- terminal ----
        private void showTerminal() {
            backRow();
            content.addView(text(t(
                    "These preferences are read by the terminal screen "
                    + "(integrator hook, see notes).",
                    "این تنظیمات را صفحه ترمینال می‌خواند (قلاب یکپارچه‌ساز، "
                    + "به یادداشت‌ها نگاه کنید)."), 12, pal.muted, false));
            int fontSp = prefs().getInt(KEY_TERMINAL_FONT_SP, 14);
            final TextView fontLabel = text(t("Font size: ", "اندازه قلم: ")
                    + fontSp + "sp", 15, pal.text, true);
            content.addView(sectionTitle(t("Terminal font",
                    "قلم ترمینال")));
            content.addView(fontLabel);
            SeekBar fontBar = new SeekBar(this);
            fontBar.setMax(24);
            fontBar.setProgress(Math.max(0, fontSp - 8));
            fontBar.setOnSeekBarChangeListener(
                    new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar b, int p,
                                              boolean user) {
                    int sp = p + 8;
                    fontLabel.setText(t("Font size: ", "اندازه قلم: ")
                            + sp + "sp");
                    prefs().edit().putInt(KEY_TERMINAL_FONT_SP, sp)
                            .apply();
                }
                public void onStartTrackingTouch(SeekBar b) {}
                public void onStopTrackingTouch(SeekBar b) {}
            });
            content.addView(fontBar);
            TextView sample = text("$ python3 -c 'print(\"سلام MDAuto\")'",
                    fontSp, pal.text, false);
            sample.setTypeface(Typeface.MONOSPACE);
            sample.setBackground(rounded(pal.card, 8));
            sample.setPadding(dp(10), dp(8), dp(10), dp(8));
            content.addView(sample);

            content.addView(sectionTitle(t("Scrollback lines",
                    "خطوط تاریخچه")));
            Ui.ButtonBar scrollRow = buttonBar();
            int scrollback = prefs().getInt(KEY_TERMINAL_SCROLLBACK, 2000);
            for (int n : new int[]{500, 2000, 5000, 10000}) {
                final int value = n;
                scrollRow.addView(chip(String.valueOf(n),
                        n == scrollback, v -> {
                            prefs().edit().putInt(
                                    KEY_TERMINAL_SCROLLBACK, value).apply();
                            show();
                        }));
            }
            content.addView(scrollRow);

            switchRow(t("Bell sound", "صدای زنگ"),
                    prefs().getBoolean(KEY_TERMINAL_BELL, true),
                    on -> prefs().edit().putBoolean(KEY_TERMINAL_BELL, on)
                            .apply());
            switchRow(t("Vibrate on bell", "لرزش هنگام زنگ"),
                    prefs().getBoolean(KEY_TERMINAL_VIBRATE, false),
                    on -> prefs().edit()
                            .putBoolean(KEY_TERMINAL_VIBRATE, on).apply());

            content.addView(wideButton(t("Open terminal", "باز کردن ترمینال"),
                    true, v -> {
                        try {
                            startActivity(new Intent(this,
                                    TerminalActivity.class));
                        } catch (Exception e) {
                            toast(t("Terminal unavailable",
                                    "ترمینال در دسترس نیست"));
                        }
                    }));
        }

        private interface BoolCallback { void run(boolean on); }

        private void switchRow(String label, boolean checked,
                               BoolCallback cb) {
            LinearLayout card = card();
            LinearLayout head = rowOf();
            head.addView(text(label, 15, pal.text, false),
                    new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Switch sw = new Switch(this);
            sw.setChecked(checked);
            sw.setOnCheckedChangeListener((b, on) -> cb.run(on));
            head.addView(sw);
            card.addView(head);
            content.addView(card);
        }

        // ---- backup ----
        private void showBackup() {
            backRow();
            content.addView(text(t(
                    "A backup contains macros, action blocks, variables "
                    + "and settings as JSON. Encrypted backups use "
                    + "AES-256-GCM with your password.",
                    "پشتیبان شامل ماکروها، بلوک‌ها، متغیرها و تنظیمات به "
                    + "صورت JSON است. پشتیبان رمزدار با رمز شما و "
                    + "AES-256-GCM ساخته می‌شود."), 13, pal.muted, false));
            Ui.ButtonBar actions = new Ui.ButtonBar(this);
            actions.addView(button(t("Export file…", "برون‌بری فایل…"),
                    true, v -> {
                        pendingBackup = SettingsExtras.exportBackup(this);
                        pendingEncrypted = false;
                        createBackupDocument("mdauto-backup.json");
                    }));
            actions.addView(button(t("Share", "اشتراک"), false,
                    v -> shareText(t("MDAuto backup", "پشتیبان MDAuto"),
                            SettingsExtras.exportBackup(this))));
            content.addView(actions);
            Ui.ButtonBar actions2 = new Ui.ButtonBar(this);
            actions2.addView(button(t("Import file…", "درون‌بری فایل…"),
                    true, v -> {
                        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                        i.setType("*/*");
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        try {
                            startActivityForResult(i, REQ_BACKUP_IMPORT);
                        } catch (Exception e) {
                            toast(t("No file picker",
                                    "انتخاب‌گر فایل نیست"));
                        }
                    }));
            actions2.addView(button(t("Paste to import…",
                    "چسباندن برای درون‌بری…"), false,
                    v -> pasteImportDialog()));
            content.addView(actions2);
            content.addView(sectionTitle(t("Encrypted backup",
                    "پشتیبان رمزدار")));
            Ui.ButtonBar actions3 = new Ui.ButtonBar(this);
            actions3.addView(button(t("Export encrypted…",
                    "برون‌بری رمزدار…"), false,
                    v -> passwordDialog(true)));
            actions3.addView(button(t("Import encrypted…",
                    "درون‌بری رمزدار…"), false,
                    v -> passwordDialog(false)));
            content.addView(actions3);
        }

        private void createBackupDocument(String name) {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.setType("application/json");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.putExtra(Intent.EXTRA_TITLE, name);
            try {
                startActivityForResult(i, REQ_BACKUP_EXPORT);
            } catch (Exception e) {
                copyToClipboard(pendingBackup);
                toast(t("No file picker; copied instead",
                        "انتخاب‌گر فایل نیست؛ کپی شد"));
            }
        }

        private void pasteImportDialog() {
            EditText paste = new EditText(this);
            paste.setHint(t("Paste backup JSON…",
                    "JSON پشتیبان را بچسبانید…"));
            paste.setMinLines(5);
            new AlertDialog.Builder(this)
                    .setTitle(t("Import backup", "درون‌بری پشتیبان"))
                    .setView(paste)
                    .setPositiveButton(t("Merge", "ادغام"), (d, w) ->
                            doRestore(paste.getText().toString(), false))
                    .setNeutralButton(t("Replace all", "جایگزینی همه"),
                            (d, w) -> doRestore(
                                    paste.getText().toString(), true))
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        private void doRestore(String json, boolean replace) {
            if (V7Engine.BackupCrypto.isEncrypted(json)) {
                toast(t("This backup is encrypted; use Import "
                        + "encrypted.", "این پشتیبان رمزدار است؛ از "
                        + "«درون‌بری رمزدار» استفاده کنید."));
                return;
            }
            SettingsExtras.RestoreResult r =
                    SettingsExtras.restoreBackup(this, json, replace);
            if (r.ok()) {
                toast(t("Restored ", "بازیابی شد: ") + r.macros
                        + t(" macros, ", " ماکرو، ") + r.variables
                        + t(" variables", " متغیر"));
                recreate();
            } else {
                toast(t("Restore failed: ", "بازیابی ناموفق: ") + r.error);
            }
        }

        private void passwordDialog(boolean export) {
            LinearLayout form = new LinearLayout(this);
            form.setOrientation(LinearLayout.VERTICAL);
            int pad = dp(20);
            form.setPadding(pad, dp(8), pad, 0);
            EditText password = new EditText(this);
            password.setHint(t("Password", "رمز"));
            password.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            form.addView(password);
            EditText paste = null;
            if (!export) {
                paste = new EditText(this);
                paste.setHint(t("Paste encrypted backup…",
                        "پشتیبان رمزدار را بچسبانید…"));
                paste.setMinLines(4);
                form.addView(paste);
            }
            final EditText pasteField = paste;
            new AlertDialog.Builder(this)
                    .setTitle(export
                            ? t("Export encrypted", "برون‌بری رمزدار")
                            : t("Import encrypted", "درون‌بری رمزدار"))
                    .setView(form)
                    .setPositiveButton(export
                            ? t("Export", "برون‌بری")
                            : t("Import", "درون‌بری"), (d, w) -> {
                        char[] pw = password.getText().toString()
                                .toCharArray();
                        if (pw.length == 0) {
                            toast(t("Password is empty", "رمز خالی است"));
                            return;
                        }
                        try {
                            if (export) {
                                pendingBackup = V7Engine.BackupCrypto
                                        .exportEncrypted(this, pw);
                                pendingEncrypted = true;
                                createBackupDocument(
                                        "mdauto-backup-encrypted.json");
                            } else {
                                int n = V7Engine.BackupCrypto
                                        .importEncrypted(this,
                                                pasteField.getText()
                                                        .toString(), pw);
                                toast(t("Imported ", "درون‌بری شد: ") + n
                                        + t(" macros", " ماکرو"));
                                recreate();
                            }
                        } catch (Exception e) {
                            toast(t("Failed: ", "ناموفق: ")
                                    + e.getMessage());
                        } finally {
                            Arrays.fill(pw, '\0');
                        }
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }

        // ---- permissions summary ----
        private void showPermissionsSummary() {
            backRow();
            Map<String, List<String>> usage =
                    V8Engine.featureUsage(this);
            content.addView(text(t(
                    "Your macros currently need " + usage.size()
                    + " permission feature(s). The wizard shows each "
                    + "one with its live status.",
                    "ماکروهای شما فعلاً به " + usage.size()
                    + " قابلیت دسترسی نیاز دارند. دستیار هر کدام را با "
                    + "وضعیت زنده نشان می‌دهد."), 14, pal.muted, false));
            content.addView(wideButton(str("v8_permissions_wizard",
                    "Open permission wizard", "باز کردن دستیار دسترسی‌ها"),
                    true, v -> startActivity(
                            permissionWizardIntent(this, null))));
            content.addView(wideButton(t("App permission page",
                    "صفحه دسترسی‌های برنامه"), false,
                    v -> openSettings(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            true)));
        }

        // ---- engine ----
        private void showEngine() {
            backRow();
            content.addView(sectionTitle(t("Default error policy",
                    "سیاست پیش‌فرض خطا")));
            content.addView(text(t(
                    "What happens when an action fails and has no policy "
                    + "of its own.",
                    "وقتی اکشنی خطا می‌دهد و سیاست خودش را ندارد چه شود."),
                    13, pal.muted, false));
            V7Engine.ErrorPolicy current =
                    V7Engine.defaultPolicy(this);
            Ui.ButtonBar policies = buttonBar();
            String[][] defs = {
                    {"continue", t("Continue", "ادامه بده")},
                    {"stop", t("Stop macro", "توقف ماکرو")},
                    {"retry:2:500", t("Retry ×2", "تلاش دوباره ×۲")},
                    {"retry:3:1000", t("Retry ×3", "تلاش دوباره ×۳")}};
            for (String[] d : defs) {
                final String spec = d[0];
                policies.addView(chip(d[1],
                        spec.equals(current.toSpec()), v -> {
                            V7Engine.setDefaultPolicy(this,
                                    V7Engine.ErrorPolicy.parse(spec));
                            show();
                        }));
            }
            content.addView(policies);

            switchRow(t("Execution profiler", "پروفایلر اجرا"),
                    V8Engine.Profiler.enabled(this),
                    on -> V8Engine.Profiler.setEnabled(this, on));
            switchRow(t("Circuit breaker (pause failing macros)",
                    "قطع‌کننده (توقف ماکروهای پرخطا)"),
                    V8Engine.CircuitBreaker.enabled(this),
                    on -> V8Engine.CircuitBreaker.setEnabled(this, on));

            content.addView(sectionTitle(t("Health check",
                    "بررسی سلامت")));
            Map<String, List<V8Engine.Issue>> issues =
                    V8Engine.validateAll(this);
            int errors = 0, warnings = 0;
            for (List<V8Engine.Issue> list : issues.values())
                for (V8Engine.Issue i : list)
                    if ("error".equals(i.severity)) errors++;
                    else warnings++;
            content.addView(text(t(
                    Store.load(this).size() + " macros, "
                    + V7Engine.BlockLibrary.list(this).size() + " blocks, "
                    + Vars.all(this).size() + " variables. "
                    + errors + " validation errors, " + warnings
                    + " warnings.",
                    Store.load(this).size() + " ماکرو، "
                    + V7Engine.BlockLibrary.list(this).size() + " بلوک، "
                    + Vars.all(this).size() + " متغیر. "
                    + errors + " خطای اعتبارسنجی، " + warnings
                    + " هشدار."), 13, pal.muted, false));
            if (!issues.isEmpty())
                content.addView(wideButton(t("Show findings",
                        "نمایش یافته‌ها"), false, v -> {
                    StringBuilder sb = new StringBuilder();
                    for (Map.Entry<String, List<V8Engine.Issue>> e
                            : issues.entrySet()) {
                        sb.append(e.getKey()).append('\n');
                        for (V8Engine.Issue i : e.getValue())
                            sb.append("  • [").append(i.severity)
                                    .append("] ").append(i.message(fa))
                                    .append('\n');
                    }
                    new AlertDialog.Builder(this)
                            .setTitle(t("Validation findings",
                                    "یافته‌های اعتبارسنجی"))
                            .setMessage(sb.toString())
                            .setPositiveButton(t("Close", "بستن"), null)
                            .show();
                }));
            content.addView(wideButton(str("v8_log_viewer", "Log viewer",
                    "مشاهده گزارش"), false,
                    v -> startActivity(logViewerIntent(this))));
        }

        // ---- about / licences ----
        private void showAbout() {
            backRow();
            String version = "?";
            try {
                PackageInfo info = getPackageManager().getPackageInfo(
                        getPackageName(), 0);
                version = info.versionName + " (" + info.versionCode
                        + ")";
            } catch (Exception ignored) {}
            content.addView(text("MDAuto " + version, 20, pal.text, true));
            V8Engine.CatalogAudit audit = V8Engine.auditCatalog();
            content.addView(text(audit.format(fa) + "\n"
                    + t("Templates: ", "قالب‌ها: ")
                    + TemplatesData.load(this).size() + " • "
                    + t("Languages: ", "زبان‌ها: ")
                    + SettingsExtras.LANGUAGES.length,
                    13, pal.muted, false));
            content.addView(text(t(
                    "MDAuto is an original automation app. It is not "
                    + "affiliated with MacroDroid or ArloSoft; imported "
                    + "macros are converted from your own exported files "
                    + "for interoperability.",
                    "MDAuto یک برنامه خودکارسازی اصیل است و وابستگی‌ای به "
                    + "MacroDroid یا ArloSoft ندارد؛ ماکروهای وارداتی از "
                    + "فایل‌های برون‌بری خودتان برای سازگاری تبدیل می‌شوند."),
                    13, pal.muted, false));

            content.addView(sectionTitle(t("Open-source licences",
                    "مجوزهای متن‌باز")));
            String[][] licences = {
                    {"Termux terminal-emulator / terminal-view",
                     "Apache License 2.0 — github.com/termux/termux-app"},
                    {"Termux bootstrap environment",
                     "GPL-3.0 — github.com/termux/termux-packages"},
                    {"ZXing core 3.5.3",
                     "Apache License 2.0 — QR/barcode decoding"},
                    {"OkHttp 4.12.0 / Okio 3.6.0",
                     "Apache License 2.0 — HTTP actions"},
                    {"Kotlin standard library 1.8.21",
                     "Apache License 2.0 — OkHttp runtime"},
                    {"Gson 2.10.1",
                     "Apache License 2.0 — JSON parsing"},
                    {"MDAuto templates, help, icons, sounds",
                     t("Original MDAuto content",
                       "محتوای اصیل MDAuto")}};
            for (String[] l : licences) {
                LinearLayout card = card();
                card.addView(text(l[0], 14, pal.text, true));
                card.addView(text(l[1], 12, pal.muted, false));
                content.addView(card);
            }
            content.addView(text(t(
                    "Full notices ship in the NOTICE file with the app "
                    + "sources.",
                    "متن کامل مجوزها در فایل NOTICE همراه منابع برنامه است."),
                    12, pal.muted, false));

            Ui.ButtonBar actions = new Ui.ButtonBar(this);
            actions.addView(button(str("v8_self_test", "Self-test",
                    "خودآزمایی"), true, v -> startActivity(new Intent(
                            this, V8Tests.TestActivity.class))));
            actions.addView(button(str("v8_help_center", "Help center",
                    "مرکز راهنما"), false,
                    v -> startActivity(helpIntent(this))));
            actions.addView(button(t("Replay onboarding",
                    "پخش دوباره آموزش"), false, v -> {
                        Intent i = onboardingIntent(this);
                        i.putExtra("v8_no_main", true);
                        startActivity(i);
                    }));
            content.addView(actions);
        }

        @Override protected void onActivityResult(int req, int res,
                                                  Intent data) {
            super.onActivityResult(req, res, data);
            if (res != RESULT_OK || data == null
                    || data.getData() == null) return;
            if (req == REQ_BACKUP_EXPORT) {
                try (OutputStream out = getContentResolver()
                        .openOutputStream(data.getData())) {
                    if (out != null) out.write(pendingBackup.getBytes(
                            StandardCharsets.UTF_8));
                    toast(t("Backup saved", "پشتیبان ذخیره شد"));
                } catch (Exception e) {
                    toast(t("Save failed", "ذخیره ناموفق بود"));
                }
            } else if (req == REQ_BACKUP_IMPORT) {
                String text = "";
                try (InputStream in = getContentResolver()
                        .openInputStream(data.getData())) {
                    ByteArrayOutputStream buf =
                            new ByteArrayOutputStream();
                    byte[] chunk = new byte[8192];
                    int n;
                    while (in != null && (n = in.read(chunk)) > 0)
                        buf.write(chunk, 0, n);
                    text = new String(buf.toByteArray(),
                            StandardCharsets.UTF_8);
                } catch (Exception ignored) {}
                if (text.trim().isEmpty()) {
                    toast(t("Could not read file", "فایل خوانده نشد"));
                    return;
                }
                final String json = text;
                new AlertDialog.Builder(this)
                        .setTitle(t("Import backup", "درون‌بری پشتیبان"))
                        .setMessage(t("Merge with current macros, or "
                                + "replace everything?",
                                "با ماکروهای فعلی ادغام شود یا همه جایگزین "
                                + "شوند؟"))
                        .setPositiveButton(t("Merge", "ادغام"),
                                (d, w) -> doRestore(json, false))
                        .setNeutralButton(t("Replace all",
                                "جایگزینی همه"),
                                (d, w) -> doRestore(json, true))
                        .setNegativeButton(t("Cancel", "لغو"), null)
                        .show();
            }
        }
    }

    // ==================================================================
    // 9. Pickers: font / sound / icon / wallpaper
    // ==================================================================

    /**
     * One picker activity, four kinds (EXTRA_KIND). Every choice is
     * stored in prefs (v8_pick_<kind>, font also KEY_FONT) and returned
     * as EXTRA_PICKED so callers can use startActivityForResult.
     * Fonts come from assets/fonts when the materials agent ships them,
     * plus system families and a user-picked font file copied into
     * files/fonts. Sounds enumerate res/raw tones; icons enumerate
     * res/drawable ic_*; wallpapers the wp_* set plus generated
     * gradients, applied through WallpaperManager.
     */
    public static class PickerActivity extends Base {
        private String kind = "font";
        private MediaPlayer player;
        private static final int REQ_FONT_FILE = 8501;

        /** v7 tones beyond SettingsExtras.SOUND_NAMES (res/raw). */
        private static final String[] EXTRA_SOUNDS = {
                "mdauto_v7_calm_chime", "mdauto_v7_chirp",
                "mdauto_v7_deep_bell", "mdauto_v7_done_triad",
                "mdauto_v7_droplet", "mdauto_v7_error_buzz",
                "mdauto_v7_fanfare", "mdauto_v7_night_tone",
                "mdauto_v7_soft_alarm", "mdauto_v7_sunrise_melody",
                "mdauto_v7_tick_double", "mdauto_v7_urgent_alarm",
                "mdauto_v9_aurora_arpeggio", "mdauto_v9_brook", "mdauto_v9_comet",
                "mdauto_v9_dawn_chorus", "mdauto_v9_ember", "mdauto_v9_festival",
                "mdauto_v9_glacier_bell", "mdauto_v9_harbor", "mdauto_v9_ink_drop",
                "mdauto_v9_jasmine", "mdauto_v9_kite", "mdauto_v9_lantern"};

        private static final String[] WALLPAPERS = {
                "wp_v7_amber", "wp_v7_dawn", "wp_v7_desert", "wp_v7_dusk",
                "wp_v7_forest", "wp_v7_midnight", "wp_v7_mint",
                "wp_v7_ocean", "wp_v7_rose", "wp_v7_slate",
                "wp_v7_teal_wave", "wp_v7_violet"};

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            String k = getIntent().getStringExtra(EXTRA_KIND);
            if (k != null) kind = k;
            show();
        }

        @Override protected void onDestroy() {
            stopPlayer();
            super.onDestroy();
        }

        private void pick(String value) {
            prefs().edit().putString("v8_pick_" + kind, value).apply();
            if ("font".equals(kind))
                prefs().edit().putString(KEY_FONT, value).apply();
            Intent result = new Intent();
            result.putExtra(EXTRA_PICKED, value);
            setResult(RESULT_OK, result);
            toast(t("Selected: ", "انتخاب شد: ") + value);
        }

        private void show() {
            String title;
            switch (kind) {
                case "sound":
                    title = str("v8_sound_picker", "Sounds", "صداها");
                    break;
                case "icon":
                    title = str("v8_icon_picker", "Icons", "آیکون‌ها");
                    break;
                case "wallpaper":
                    title = str("v8_wallpaper_picker", "Wallpapers",
                            "پس‌زمینه‌ها");
                    break;
                default:
                    title = str("v8_font_picker", "Font", "قلم");
                    break;
            }
            scaffold(title);
            switch (kind) {
                case "sound": showSounds(); break;
                case "icon": showIcons(); break;
                case "wallpaper": showWallpapers(); break;
                default: showFonts(); break;
            }
        }

        // ---- fonts ----
        private void showFonts() {
            String sample = t("The quick brown fox 0123456789",
                    "سلام دنیا ۰۱۲۳۴۵۶۷۸۹ — MDAuto");
            String current = prefs().getString(KEY_FONT, "system");
            content.addView(text(t("Current: ", "فعلی: ") + current, 13,
                    pal.muted, false));

            String[][] system = {
                    {"system", t("System default", "پیش‌فرض سیستم")},
                    {"sans", "Sans"}, {"sans-bold", "Sans Bold"},
                    {"serif", "Serif"}, {"monospace", "Monospace"}};
            content.addView(sectionTitle(t("System fonts",
                    "قلم‌های سیستم")));
            for (String[] f : system)
                fontRow(f[0], f[1], typefaceFor(f[0]), sample, current);

            List<String> assetFonts = assetFonts();
            content.addView(sectionTitle(t("Bundled fonts (assets/fonts)",
                    "قلم‌های همراه (assets/fonts)")));
            if (assetFonts.isEmpty())
                content.addView(text(t(
                        "No bundled font files yet. When assets/fonts "
                        + "ships .ttf/.otf files they appear here "
                        + "automatically.",
                        "هنوز فایل قلم همراه نیست. وقتی در assets/fonts "
                        + "فایل .ttf/.otf بیاید خودکار اینجا دیده می‌شود."),
                        13, pal.muted, false));
            for (String name : assetFonts) {
                Typeface tf = null;
                try {
                    tf = Typeface.createFromAsset(getAssets(),
                            "fonts/" + name);
                } catch (Exception ignored) {}
                fontRow("asset:" + name, name, tf, sample, current);
            }

            File userDir = new File(getFilesDir(), "fonts");
            File[] userFonts = userDir.listFiles();
            if (userFonts != null && userFonts.length > 0) {
                content.addView(sectionTitle(t("Your fonts",
                        "قلم‌های شما")));
                for (File f : userFonts) {
                    Typeface tf = null;
                    try { tf = Typeface.createFromFile(f); }
                    catch (Exception ignored) {}
                    fontRow("file:" + f.getName(), f.getName(), tf,
                            sample, current);
                }
            }
            content.addView(wideButton(t("Add font file…",
                    "افزودن فایل قلم…"), true, v -> {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.setType("*/*");
                i.addCategory(Intent.CATEGORY_OPENABLE);
                try {
                    startActivityForResult(i, REQ_FONT_FILE);
                } catch (Exception e) {
                    toast(t("No file picker", "انتخاب‌گر فایل نیست"));
                }
            }));
        }

        private List<String> assetFonts() {
            List<String> out = new ArrayList<>();
            try {
                String[] files = getAssets().list("fonts");
                if (files != null)
                    for (String f : files) {
                        String low = f.toLowerCase(Locale.US);
                        if (low.endsWith(".ttf") || low.endsWith(".otf"))
                            out.add(f);
                    }
            } catch (Exception ignored) {}
            Collections.sort(out);
            return out;
        }

        private Typeface typefaceFor(String id) {
            switch (id) {
                case "sans": return Typeface.SANS_SERIF;
                case "sans-bold":
                    return Typeface.create(Typeface.SANS_SERIF,
                            Typeface.BOLD);
                case "serif": return Typeface.SERIF;
                case "monospace": return Typeface.MONOSPACE;
                default: return Typeface.DEFAULT;
            }
        }

        private void fontRow(String id, String label, Typeface tf,
                             String sample, String current) {
            LinearLayout card = card();
            card.addView(text(label
                    + (id.equals(current) ? "  ✓" : ""), 14,
                    id.equals(current) ? pal.accent : pal.text, true));
            TextView preview = text(sample, 17, pal.text, false);
            if (tf != null) preview.setTypeface(tf);
            card.addView(preview);
            card.setOnClickListener(v -> { pick(id); show(); });
            content.addView(card);
        }

        @Override protected void onActivityResult(int req, int res,
                                                  Intent data) {
            super.onActivityResult(req, res, data);
            if (req != REQ_FONT_FILE || res != RESULT_OK || data == null
                    || data.getData() == null) return;
            try {
                File dir = new File(getFilesDir(), "fonts");
                if (!dir.exists()) dir.mkdirs();
                String name = "font-" + System.currentTimeMillis()
                        + ".ttf";
                File out = new File(dir, name);
                try (InputStream in = getContentResolver()
                        .openInputStream(data.getData());
                     OutputStream os = new FileOutputStream(out)) {
                    byte[] chunk = new byte[8192];
                    int n;
                    while (in != null && (n = in.read(chunk)) > 0)
                        os.write(chunk, 0, n);
                }
                // Validate it really is a font before keeping it.
                Typeface.createFromFile(out);
                pick("file:" + name);
                show();
            } catch (Exception e) {
                toast(t("That file is not a usable font",
                        "آن فایل قلم قابل استفاده‌ای نیست"));
            }
        }

        // ---- sounds ----
        private void showSounds() {
            String current = prefs().getString("v8_pick_sound", "");
            content.addView(text(t(
                    "Tap ▶ to preview, tap the row to choose it as the "
                    + "default macro sound.",
                    "برای پیش‌نمایش ▶ و برای انتخاب به‌عنوان صدای پیش‌فرض "
                    + "ماکرو روی ردیف بزنید."), 13, pal.muted, false));
            List<String[]> sounds = new ArrayList<>();
            for (int i = 0; i < SettingsExtras.SOUND_NAMES.length; i++)
                sounds.add(new String[]{SettingsExtras.SOUND_NAMES[i],
                        SettingsExtras.SOUND_LABELS[i]});
            for (String name : EXTRA_SOUNDS)
                sounds.add(new String[]{name, prettyName(name)});
            for (String[] s : sounds) {
                int res = getResources().getIdentifier(s[0], "raw",
                        getPackageName());
                if (res == 0) continue;
                LinearLayout card = card();
                LinearLayout head = rowOf(iconView("ic_bell", 26));
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.addView(Ui.ellipsize(text(s[1]
                        + (s[0].equals(current) ? "  ✓" : ""), 15,
                        s[0].equals(current) ? pal.accent : pal.text,
                        true), 1));
                col.addView(Ui.ellipsize(
                        text(s[0], 11, pal.muted, false), 1));
                head.addView(col, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                final String name = s[0];
                final int resId = res;
                Button preview = Ui.iconButton(
                        button("▶", true, v -> playRaw(resId)));
                head.addView(preview, new LinearLayout.LayoutParams(
                        dp(48), dp(48)));
                card.addView(head);
                card.setOnClickListener(v -> { pick(name); show(); });
                content.addView(card);
            }
            content.addView(wideButton(t("Stop", "توقف"), false,
                    v -> stopPlayer()));
        }

        private String prettyName(String raw) {
            String s = raw.replace("mdauto_v7_", "")
                    .replace("mdauto_", "").replace('_', ' ');
            return s.isEmpty() ? raw
                    : Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }

        private void playRaw(int resId) {
            stopPlayer();
            try {
                player = MediaPlayer.create(this, resId);
                if (player != null) {
                    player.setOnCompletionListener(mp -> stopPlayer());
                    player.start();
                }
            } catch (Exception ignored) {}
        }

        private void stopPlayer() {
            if (player != null) {
                try { player.stop(); } catch (Exception ignored) {}
                player.release();
                player = null;
            }
            SettingsExtras.stopSound();
        }

        // ---- icons ----
        private void showIcons() {
            String current = prefs().getString("v8_pick_icon", "");
            List<String> icons = drawableNames("ic_");
            content.addView(text(icons.size()
                    + t(" bundled icons. Tap to choose.",
                        " آیکون همراه. برای انتخاب بزنید."),
                    13, pal.muted, false));
            List<View> cells = new ArrayList<>();
            int iconCols = Ui.columnsFor(this, 76, 3, 6);
            for (int i = 0; i < icons.size(); i++) {
                final String name = icons.get(i);
                LinearLayout cell = new LinearLayout(this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setBackground(rounded(
                        name.equals(current) ? pal.accentDark : pal.card,
                        10));
                cell.setPadding(dp(6), dp(10), dp(6), dp(8));
                cell.setMinimumHeight(dp(72));
                ImageView iv = new ImageView(this);
                iv.setImageResource(drawableId(name));
                iv.setColorFilter(pal.accent);
                cell.addView(iv, new LinearLayout.LayoutParams(dp(34),
                        dp(34)));
                TextView label = Ui.centered(Ui.ellipsize(
                        text(name.replace("ic_", ""), 9,
                                pal.muted, false), 1));
                label.setPadding(0, dp(4), 0, 0);
                cell.addView(label);
                cell.setOnClickListener(v -> { pick(name); show(); });
                cells.add(cell);
            }
            content.addView(Ui.grid(this, cells, iconCols, false));
        }

        /** Drawable resource names with a prefix, via R reflection. */
        private List<String> drawableNames(String prefix) {
            List<String> out = new ArrayList<>();
            try {
                Class<?> r = Class.forName(
                        getPackageName() + ".R$drawable");
                for (Field f : r.getFields())
                    if (f.getName().startsWith(prefix))
                        out.add(f.getName());
            } catch (Exception ignored) {}
            Collections.sort(out);
            return out;
        }

        // ---- wallpapers ----
        private void showWallpapers() {
            String current = prefs().getString("v8_pick_wallpaper", "");
            content.addView(text(t(
                    "Tap a wallpaper to preview it full-screen, then "
                    + "apply to home, lock, or both.",
                    "برای پیش‌نمایش تمام‌صفحه روی پس‌زمینه بزنید، بعد روی "
                    + "خانه، قفل یا هر دو اعمال کنید."), 13, pal.muted,
                    false));
            List<String> names = new ArrayList<>();
            for (String w : WALLPAPERS)
                if (drawableId(w) != 0) names.add(w);
            for (String w : drawableNames("wp_"))
                if (!names.contains(w)) names.add(w);
            List<View> cells = new ArrayList<>();
            int wallCols = Ui.columnsFor(this, 110, 2, 4);
            for (int i = 0; i < names.size(); i++) {
                final String name = names.get(i);
                LinearLayout cell = new LinearLayout(this);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setBackground(rounded(pal.card, 12));
                cell.setPadding(dp(6), dp(6), dp(6), dp(8));
                ImageView iv = new ImageView(this);
                iv.setImageResource(drawableId(name));
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                cell.addView(iv, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        Ui.cappedHeight(this, 120, 0.22f)));
                TextView label = Ui.centered(Ui.ellipsize(text(prettyName(
                        name.replace("wp_v7_", "").replace("wp_", ""))
                        + (name.equals(current) ? "  ✓" : ""), 11,
                        name.equals(current) ? pal.accent : pal.muted,
                        false), 1));
                label.setPadding(0, dp(6), 0, 0);
                cell.addView(label);
                cell.setOnClickListener(v -> previewWallpaper(name));
                cells.add(cell);
            }
            content.addView(Ui.grid(this, cells, wallCols, false));
        }

        private void previewWallpaper(String name) {
            ImageView iv = new ImageView(this);
            iv.setImageResource(drawableId(name));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    Ui.cappedHeight(this, 420, 0.55f)));
            new AlertDialog.Builder(this)
                    .setTitle(prettyName(name.replace("wp_v7_", "")))
                    .setView(iv)
                    .setPositiveButton(t("Home + lock", "خانه + قفل"),
                            (d, w) -> applyWallpaper(name, 0))
                    .setNeutralButton(t("Home only", "فقط خانه"),
                            (d, w) -> applyWallpaper(name,
                                    WallpaperManager.FLAG_SYSTEM))
                    .setNegativeButton(t("Lock only", "فقط قفل"),
                            (d, w) -> applyWallpaper(name,
                                    WallpaperManager.FLAG_LOCK))
                    .show();
        }

        private void applyWallpaper(String name, int flags) {
            int res = drawableId(name);
            if (res == 0) return;
            new Thread(() -> {
                String error = null;
                try {
                    WallpaperManager wm = WallpaperManager.getInstance(
                            getApplicationContext());
                    Drawable d = getResources().getDrawable(res, null);
                    int w = Math.max(720, wm.getDesiredMinimumWidth());
                    int h = Math.max(1280, wm.getDesiredMinimumHeight());
                    Bitmap bmp = Bitmap.createBitmap(w, h,
                            Bitmap.Config.ARGB_8888);
                    Canvas canvas = new Canvas(bmp);
                    d.setBounds(0, 0, w, h);
                    d.draw(canvas);
                    if (flags == 0 || Build.VERSION.SDK_INT < 24)
                        wm.setBitmap(bmp);
                    else
                        wm.setBitmap(bmp, null, true, flags);
                    bmp.recycle();
                } catch (Exception e) {
                    error = e.getMessage();
                }
                final String err = error;
                runOnUiThread(() -> {
                    if (err == null) {
                        pick(name);
                        show();
                    } else {
                        toast(t("Could not set wallpaper: ",
                                "پس‌زمینه تنظیم نشد: ") + err);
                    }
                });
            }, "v8-wallpaper").start();
        }
    }
}
