package com.mdauto;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.ImageView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * MDAuto v4 main UI. Original clean-room design: bottom tabs
 * (Home / Macros / Templates / Termux / Settings), a side drawer for
 * secondary tools, a tile dashboard, card macro list, and a three-section
 * editor (Trigger / Actions / Constraints) with searchable, categorised
 * pickers. All views and icons are drawn in code; no copied assets.
 * Persian (fa, RTL) and English (en) via string resources + a persisted
 * in-app language choice.
 *
 * Integration hooks (see also the marked methods):
 *  - importMacroJson(String): reflectively calls
 *    Importer.importFromJson(Context, String) when that class exists,
 *    otherwise falls back to Store.importJson. No compile-time dependency.
 *  - onPythonWizard(): placeholder hook for a future first-run wizard.
 *  - Action blocks use the engine model (Macro kind="block" in Store).
 */
public class MainActivity extends Activity {
    // ---- own palette: deep slate + teal (dark default); light/system
    // theme and accent colour come from SettingsExtras.palette() ----
    private int BG = 0xFF0F1419;
    private int CARD = 0xFF182028;
    private int CARD2 = 0xFF1F2A34;
    private int ACCENT = 0xFF2EC4B6;
    private int ACCENT_DARK = 0xFF0B2E2A;
    private int TEXT = 0xFFEDF2F4;
    private int MUTED = 0xFF9FB0BC;
    private int DANGER = 0xFFFF7A72;
    private int ON_ACCENT = 0xFF10201D;

    private void applyPalette() {
        SettingsExtras.Palette pal = SettingsExtras.palette(this);
        BG = pal.bg; CARD = pal.card; CARD2 = pal.card2;
        ACCENT = pal.accent; ACCENT_DARK = pal.accentDark;
        TEXT = pal.text; MUTED = pal.muted; DANGER = pal.danger;
        ON_ACCENT = pal.onAccent();
    }

    /** New v5 UI strings: Persian when fa, English otherwise (the 202
     *  resource strings cover all 36 locales; these rows are not yet in
     *  res/values-*, so other locales see English here). */
    private String t(String en, String faText) { return fa ? faText : en; }
    private static final int[] CATEGORY_COLORS = {
            0xFF2EC4B6, 0xFFF4A261, 0xFF8ECAE6, 0xFFE76F9B,
            0xFFB8A9E8, 0xFFA7C957, 0xFFFFD166, 0xFF6FB3E0};

    private static final String PREFS = "mdauto_ui";
    private static final int REQ_EXPORT = 41;
    private static final int REQ_IMPORT = 42;
    private static final int REQ_BACKUP_EXPORT = 43;
    private static final int REQ_BACKUP_RESTORE = 44;

    private boolean fa;
    private LinearLayout content;
    private LinearLayout navBar;
    private TextView titleView;
    private TextView subtitleView;
    private View searchButton;
    private View plusButton;
    private FrameLayout drawerOverlay;
    private LinearLayout drawerPanel;
    private String currentTab = "home";
    private Macro editing;
    private EditText nameField, categoryField, triggerParamField;
    private EditText searchField;
    private String macroSearch = "";
    private String templateSearch = "";
    private String categoryFilter = "";
    private String templateCategoryFilter = "";
    // Action-block editor state (editingBlockMacro declared with blocks)
    private EditText blockNameField;

    // ================= language =================

    @Override protected void attachBaseContext(Context base) {
        // All 36 bundled locales.
        super.attachBaseContext(SettingsExtras.wrapLocale(base));
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    /** Switch UI language, persist it, keep any editor draft, recreate. */
    private void setLanguage(String lang) {
        captureEditor();
        SettingsExtras.setLanguage(this, lang);
        SharedPreferences.Editor e = prefs().edit();
        if (editing != null && "editor".equals(currentTab))
            e.putString("draft_macro_json", editing.toJson().toString());
        else
            e.remove("draft_macro_json");
        e.apply();
        recreate();
    }

    private String s(int resId) { return getString(resId); }

    // ================= lifecycle / chrome =================

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!V8Screens.onboarded(this)) { startActivity(V8Screens.onboardingIntent(this)); finish(); return; }
        fa = "fa".equals(SettingsExtras.language(this));
        applyPalette();
        try { requestBasicPermissions(); } catch (Throwable ignored) {}
        try { Engine.scheduleAlarms(this); } catch (Throwable ignored) {}
        try { MonitorService.start(this); } catch (Throwable ignored) {}
        handleRunMacroIntent(getIntent());
        if ("log".equals(getIntent().getStringExtra("open_tab")))
            currentTab = "log";
        // v9 hook: open a macro in the editor (dashboard/list new+edit)
        if ("editor".equals(getIntent().getStringExtra("open"))) {
            String mid = getIntent().getStringExtra("macro_id");
            Macro target = mid == null ? null : Store.byNameOrId(this, mid);
            if (target != null) { editing = target; currentTab = "editor"; }
        }

        // Restore an editor draft saved across a language switch.
        String draft = prefs().getString("draft_macro_json", null);
        if (draft != null) {
            prefs().edit().remove("draft_macro_json").apply();
            try {
                editing = Macro.fromJson(new JSONObject(draft));
                currentTab = "editor";
            } catch (Exception ignored) { editing = null; }
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        String langCode = SettingsExtras.language(this);
        boolean rtl = "fa".equals(langCode) || "ar".equals(langCode)
                || "ur".equals(langCode) || "he".equals(langCode);
        root.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL
                : View.LAYOUT_DIRECTION_LTR);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(buildTopBar());

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(10), dp(16), dp(20));
        scroll.addView(content);
        column.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        navBar = buildBottomTabs();
        column.addView(navBar);
        root.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        drawerOverlay = buildDrawer();
        drawerOverlay.setVisibility(View.GONE);
        root.addView(drawerOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
        showTab();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleRunMacroIntent(intent);
        if (intent != null && "log".equals(intent.getStringExtra("open_tab"))) {
            intent.removeExtra("open_tab");
            go("log");
        }
        // v9 hook: editor deep link + tile long-press hub
        if (intent != null && "editor".equals(intent.getStringExtra("open"))) {
            String mid = intent.getStringExtra("macro_id");
            intent.removeExtra("open"); intent.removeExtra("macro_id");
            Macro target = mid == null ? null : Store.byNameOrId(this, mid);
            if (target != null) { editing = target; go("editor"); }
        }
        if (intent != null && "tiles".equals(intent.getStringExtra("open"))) {
            intent.removeExtra("open");
            startActivity(V9Screens.widgetsTilesIntent(this));
        }
    }

    /** Pinned shortcut / external RUN_MACRO intent. */
    private void handleRunMacroIntent(Intent intent) {
        if (intent == null || !"com.mdauto.RUN_MACRO".equals(intent.getAction()))
            return;
        String id = intent.getStringExtra("macro_id");
        intent.setAction(null);
        intent.removeExtra("macro_id");
        Macro target = id == null ? null : Store.byNameOrId(this, id);
        if (target == null) {
            toast("Macro not found");
            return;
        }
        V6.onShortcutTapped(this, target);
        Engine.execute(this, target);
        toast(target.name);
    }

    @Override protected void onResume() {
        super.onResume();
        // Refresh data-backed screens (incl. permission status after a trip
        // to system Settings); never rebuild the editor under the user.
        if (!"editor".equals(currentTab) && !"blockEditor".equals(currentTab))
            showTab();
    }

    @Override protected void onPause() {
        super.onPause();
        captureEditor();
    }

    @Override public void onBackPressed() {
        if (drawerOverlay != null
                && drawerOverlay.getVisibility() == View.VISIBLE) {
            closeDrawer();
        } else if ("editor".equals(currentTab)) {
            captureEditor();
            editing = null;
            go("macros");
        } else if ("blockEditor".equals(currentTab)) {
            editingBlockMacro = null;
            go("blocks");
        } else if (!"home".equals(currentTab)) {
            go("home");
        } else {
            super.onBackPressed();
        }
    }

    private View buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(CARD);
        bar.setPadding(dp(6), dp(10), dp(10), dp(10));

        View drawerBtn = iconButton(IconView.MENU, TEXT, v -> openDrawer());
        bar.addView(drawerBtn);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titleView = text(s(R.string.app_name), 20, TEXT, true);
        subtitleView = text("", 12, MUTED, false);
        titles.addView(titleView);
        titles.addView(subtitleView);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMarginStart(dp(6));
        bar.addView(titles, tp);

        searchButton = iconButton(IconView.SEARCH, MUTED, v -> {
            if (searchField != null) {
                searchField.requestFocus();
                searchField.setSelection(searchField.getText().length());
            }
        });
        bar.addView(searchButton);
        plusButton = iconButton(IconView.PLUS, ACCENT, v -> newMacro());
        bar.addView(plusButton);
        return bar;
    }

    private LinearLayout buildBottomTabs() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(CARD);
        nav.setPadding(dp(4), dp(4), dp(4), dp(6));
        Object[][] tabs = {
                {"home", IconView.HOME, R.string.tab_home},
                {"macros", IconView.BOLT, R.string.tab_macros},
                {"templates", IconView.GRID, R.string.tab_templates},
                {"termux", IconView.TERMINAL, R.string.tab_termux},
                {"settings", IconView.GEAR, R.string.tab_settings}};
        for (Object[] tab : tabs) {
            final String key = (String) tab[0];
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setTag(key);
            item.setPadding(dp(2), dp(6), dp(2), dp(4));
            item.setMinimumHeight(dp(52));
            IconView icon = new IconView(this, (Integer) tab[1], MUTED);
            item.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));
            TextView label = Ui.ellipsize(
                    text(s((Integer) tab[2]), 11, MUTED, false), 1);
            label.setGravity(Gravity.CENTER);
            item.addView(label);
            item.setOnClickListener(v -> {
                if ("termux".equals(key)) {
                    startActivity(new Intent(this, TerminalActivity.class));
                } else {
                    go(key);
                }
            });
            nav.addView(item, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return nav;
    }

    private FrameLayout buildDrawer() {
        FrameLayout overlay = new FrameLayout(this);
        View scrim = new View(this);
        scrim.setBackgroundColor(0x99000000);
        scrim.setOnClickListener(v -> closeDrawer());
        overlay.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView panelScroll = new ScrollView(this);
        panelScroll.setBackgroundColor(CARD2);
        drawerPanel = new LinearLayout(this);
        drawerPanel.setOrientation(LinearLayout.VERTICAL);
        drawerPanel.setPadding(dp(14), dp(18), dp(14), dp(18));
        panelScroll.addView(drawerPanel);
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(
                Math.min(dp(300), Math.round(
                        getResources().getDisplayMetrics().widthPixels
                                * 0.85f)),
                ViewGroup.LayoutParams.MATCH_PARENT);
        pp.gravity = Gravity.START;
        overlay.addView(panelScroll, pp);
        return overlay;
    }

    private void refreshDrawer() {
        drawerPanel.removeAllViews();
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        IconView logo = new IconView(this, IconView.LOGO, ACCENT);
        header.addView(logo, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout ht = new LinearLayout(this);
        ht.setOrientation(LinearLayout.VERTICAL);
        ht.addView(text(s(R.string.app_name), 20, TEXT, true));
        ht.addView(text(s(R.string.drawer_subtitle), 12, MUTED, false));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.setMarginStart(dp(10));
        header.addView(ht, hp);
        drawerPanel.addView(header);
        drawerPanel.addView(divider());

        Object[][] items = {
                {"variables", IconView.SLIDERS, R.string.drawer_variables},
                {"log", IconView.LIST, R.string.drawer_log},
                {"blocks", IconView.BLOCKS, R.string.drawer_blocks},
                {"importexport", IconView.IMPORT, R.string.drawer_import_export},
                {"permissions", IconView.SHIELD, R.string.drawer_permissions},
                {"about", IconView.INFO, R.string.drawer_about}};
        for (Object[] item : items) {
            final String key = (String) item[0];
            drawerPanel.addView(drawerRow((Integer) item[1],
                    s((Integer) item[2]), key.equals(currentTab),
                    v -> go(key)));
        }
        // v9 hook: grouped drawer parity (tabs + v8 screens + v9 screens)
        drawerPanel.addView(divider());
        drawerPanel.addView(text(t("Main", "اصلی"), 12, MUTED, true));
        drawerPanel.addView(drawerRow(IconView.HOME, s(R.string.tab_home),
                "home".equals(currentTab), v -> go("home")));
        drawerPanel.addView(drawerRow(IconView.BOLT, s(R.string.tab_macros),
                "macros".equals(currentTab), v -> go("macros")));
        drawerPanel.addView(drawerRow(IconView.GRID,
                s(R.string.tab_templates), "templates".equals(currentTab),
                v -> go("templates")));
        drawerPanel.addView(drawerRow(IconView.PLUS,
                s(R.string.quick_new_macro), false,
                v -> { closeDrawer(); newMacro(); }));
        drawerPanel.addView(drawerRow(IconView.TERMINAL,
                s(R.string.tab_termux), false,
                v -> { closeDrawer(); openTerminal(); }));
        drawerPanel.addView(drawerRow(IconView.GEAR, s(R.string.tab_settings),
                "settings".equals(currentTab), v -> go("settings")));
        drawerPanel.addView(divider());
        drawerPanel.addView(text(t("Tools", "ابزارها"), 12, MUTED, true));
        drawerPanel.addView(drawerRow(IconView.HOME,
                t("Dashboard", "داشبورد"), false,
                v -> { closeDrawer();
                        startActivity(V9Screens.dashboardIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.LIST,
                t("Macro list (swipe)", "فهرست ماکروها (کشیدن)"), false,
                v -> { closeDrawer();
                        startActivity(V9Screens.macroListIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.GRID,
                t("Categories", "دسته‌ها"), false,
                v -> { closeDrawer();
                        startActivity(V9Screens.categoriesIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.BLOCKS,
                t("Scenes", "صحنه‌ها"), false,
                v -> { closeDrawer();
                        startActivity(V9Screens.scenesIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.GRID,
                t("Widgets & tiles", "ویجت و تایل"), false,
                v -> { closeDrawer();
                        startActivity(V9Screens.widgetsTilesIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.CHECK,
                t("Materials", "مواد"), false,
                v -> { closeDrawer();
                        startActivity(V9Screens.materialsIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.GEAR,
                t("All settings (151)", "همه تنظیمات (۱۵۱)"), false,
                v -> { closeDrawer();
                        startActivity(V9Screens.prefsIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.GRID,
                t("App clone", "کلون برنامه‌ها"), false,
                v -> { closeDrawer();
                        startActivity(AppClone.intent(this)); }));
        drawerPanel.addView(divider());
        drawerPanel.addView(text(t("Library", "کتابخانه"), 12, MUTED, true));
        drawerPanel.addView(drawerRow(IconView.GRID,
                t("Template catalog", "کاتالوگ قالب‌ها"), false,
                v -> { closeDrawer();
                        startActivity(V8Screens.catalogIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.BLOCKS,
                t("Action-block library", "کتابخانه بلوک‌ها"), false,
                v -> { closeDrawer();
                        startActivity(V8Screens.blockLibraryIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.SLIDERS,
                t("Variable inspector", "بازرس متغیرها"), false,
                v -> { closeDrawer(); startActivity(
                        V8Screens.variableInspectorIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.LIST,
                t("Log viewer", "نمایش گزارش"), false,
                v -> { closeDrawer();
                        startActivity(V8Screens.logViewerIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.SHIELD,
                t("Permission wizard", "راهنمای دسترسی‌ها"), false,
                v -> { closeDrawer(); startActivity(
                        V8Screens.permissionWizardIntent(this, null)); }));
        drawerPanel.addView(drawerRow(IconView.INFO,
                t("Help center", "مرکز راهنما"), false,
                v -> { closeDrawer();
                        startActivity(V8Screens.helpIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.PLAY,
                t("Replay onboarding", "بازپخش شروع"), false,
                v -> { closeDrawer();
                        Intent i = V8Screens.onboardingIntent(this);
                        i.putExtra("v8_no_main", true);
                        startActivity(i); }));
        drawerPanel.addView(drawerRow(IconView.CHECK,
                t("Self-test", "خودآزمایی"), false,
                v -> { closeDrawer(); startActivity(new Intent(this,
                        V8Tests.TestActivity.class)); }));
        drawerPanel.addView(divider());
        drawerPanel.addView(text(t("v12 tools", "ابزارهای نسخه ۱۲"),
                12, MUTED, true));
        drawerPanel.addView(drawerRow(IconView.SHIELD,
                t("Shizuku status", "وضعیت Shizuku"), false,
                v -> { closeDrawer();
                        V12Shizuku.showStatusDialog(this); }));
        drawerPanel.addView(drawerRow(IconView.BELL,
                t("Wear watch", "ساعت Wear"), false,
                v -> { closeDrawer();
                        V12PluginWear.showWearDialog(this); }));
        drawerPanel.addView(drawerRow(IconView.BLOCKS,
                t("Scene editor (multi-item)",
                        "ویرایشگر صحنه (چندآیتمی)"), false,
                v -> { closeDrawer(); startActivity(
                        V12Scenes.editorIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.GRID,
                t("Widget designer", "طراح ویجت"), false,
                v -> { closeDrawer(); startActivity(
                        V12Widgets.designerIntent(this)); }));
        drawerPanel.addView(drawerRow(IconView.PLUS,
                t("Plugin picker (Locale/Tasker)",
                        "انتخاب افزونه (Locale/Tasker)"), false,
                v -> { closeDrawer();
                        V12PluginWear.showPluginPickerAndEdit(this,
                                "setting", "",
                                ConfigDialog.REQ_PLUGIN_EDIT); }));
        drawerPanel.addView(drawerRow(IconView.GEAR,
                t("v12 settings", "تنظیمات نسخه ۱۲"), false,
                v -> go("settings")));
        drawerPanel.addView(drawerRow(IconView.GLOBE,
                t("Translations", "ترجمه‌ها"), false,
                v -> { closeDrawer();
                        V12Settings.showTranslations(this); }));
        drawerPanel.addView(divider());
        String langName = SettingsExtras.language(this);
        for (String[] l : SettingsExtras.LANGUAGES)
            if (l[0].equals(langName)) langName = l[1];
        drawerPanel.addView(drawerRow(IconView.GLOBE,
                s(R.string.drawer_language) + ": " + langName,
                false, v -> go("settings")));
        drawerPanel.addView(drawerRow(IconView.INFO,
                t("Help", "راهنما"), "help".equals(currentTab),
                v -> go("help")));
    }

    private View drawerRow(int iconKind, String label, boolean selected,
                           View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setMinimumHeight(dp(48));
        row.setBackground(rounded(selected ? ACCENT_DARK : Color.TRANSPARENT,
                12, 0));
        IconView icon = new IconView(this, iconKind,
                selected ? ACCENT : MUTED);
        row.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView t = Ui.ellipsize(
                text(label, 16, selected ? TEXT : MUTED, selected), 1);
        LinearLayout.LayoutParams lp = Ui.weighted();
        lp.setMarginStart(dp(14));
        row.addView(t, lp);
        row.setOnClickListener(listener);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, dp(2), 0, dp(2));
        row.setLayoutParams(rp);
        return row;
    }

    private void openDrawer() {
        refreshDrawer();
        drawerOverlay.setVisibility(View.VISIBLE);
        drawerOverlay.setAlpha(0f);
        drawerOverlay.animate().alpha(1f).setDuration(160).start();
    }

    private void closeDrawer() {
        drawerOverlay.setVisibility(View.GONE);
    }

    private void go(String tab) {
        captureEditor();
        closeDrawer();
        currentTab = tab;
        showTab();
    }

    private void newMacro() {
        editing = new Macro();
        // v13: new-macro empty trigger/action settings.
        if (V12Settings.bool(this, "v12_new_macro_empty_trigger",
                false)) {
            editing.triggers.clear();
            editing.trigger = "";
            editing.triggerParam = "";
        }
        if (V12Settings.bool(this, "v12_new_macro_empty_action",
                false))
            editing.actions.clear();
        go("editor");
    }

    private void showTab() {
        if (content == null) return;
        searchField = null;
        content.removeAllViews();
        refreshChrome();
        switch (currentTab) {
            case "macros": showMacros(); break;
            case "templates": showTemplates(); break;
            case "settings": showSettings(); break;
            case "editor": showEditor(); break;
            case "variables": showVariables(); break;
            case "log": showLog(); break;
            case "blocks": showBlocks(); break;
            case "blockEditor": showBlockEditor(); break;
            case "importexport": showImportExport(); break;
            case "permissions": showPermissions(); break;
            case "about": showAbout(); break;
            case "help": showHelp(); break;
            default: showHome(); break;
        }
    }

    private void refreshChrome() {
        String title;
        String subtitle = "";
        boolean searchable = false;
        boolean showPlus = false;
        switch (currentTab) {
            case "macros":
                title = s(R.string.tab_macros); searchable = true;
                showPlus = true; break;
            case "templates":
                title = s(R.string.tab_templates); searchable = true; break;
            case "settings": title = s(R.string.tab_settings); break;
            case "editor": title = s(R.string.editor_title); break;
            case "variables": title = s(R.string.drawer_variables); break;
            case "log": title = s(R.string.drawer_log); break;
            case "blocks": title = s(R.string.drawer_blocks);
                showPlus = true; break;
            case "blockEditor": title = s(R.string.edit_block); break;
            case "importexport": title = s(R.string.drawer_import_export);
                break;
            case "permissions": title = s(R.string.permissions_title); break;
            case "about": title = s(R.string.drawer_about); break;
            case "help": title = t("Help", "راهنما"); break;
            default:
                title = s(R.string.app_name);
                int total = 0;
                long enabled = 0;
                for (Macro m : Store.load(this)) {
                    if ("block".equals(m.kind)) continue;
                    total++;
                    if (m.enabled) enabled++;
                }
                subtitle = getString(R.string.home_subtitle,
                        total, (int) enabled);
                showPlus = true;
                break;
        }
        titleView.setText(title);
        subtitleView.setText(subtitle);
        subtitleView.setVisibility(subtitle.isEmpty() ? View.GONE
                : View.VISIBLE);
        searchButton.setVisibility(searchable ? View.VISIBLE : View.GONE);
        plusButton.setVisibility(showPlus ? View.VISIBLE : View.GONE);
        plusButton.setOnClickListener(v -> {
            if ("blocks".equals(currentTab)) newBlock();
            else newMacro();
        });
        for (int i = 0; i < navBar.getChildCount(); i++) {
            LinearLayout item = (LinearLayout) navBar.getChildAt(i);
            boolean selected = currentTab.equals(item.getTag());
            int color = selected ? ACCENT : MUTED;
            ((IconView) item.getChildAt(0)).setColor(color);
            ((TextView) item.getChildAt(1)).setTextColor(color);
            item.setBackground(rounded(selected ? ACCENT_DARK
                    : Color.TRANSPARENT, 14, 0));
        }
    }

    // ================= Home dashboard =================

    private void showHome() {
        List<Macro> macros = new ArrayList<>();
        for (Macro m : Store.load(this))
            if (!"block".equals(m.kind)) macros.add(m);
        long enabled = 0;
        for (Macro m : macros) if (m.enabled) enabled++;
        boolean terminalReady = new File(getFilesDir(), "usr/bin/bash").exists();
        boolean pythonReady = new File(getFilesDir(), "usr/bin/python").exists()
                || new File(getFilesDir(), "usr/bin/python3").exists();

        // Stat + quick tiles: shared card grid (8dp gaps, equal
        // widths/heights, 2 cols on phones, 3-4 at >=600dp).
        List<View> statTiles = new ArrayList<>();
        statTiles.add(statTile(IconView.BOLT,
                String.valueOf(macros.size()),
                s(R.string.tile_macros), v -> go("macros")));
        statTiles.add(statTile(IconView.CHECK, String.valueOf(enabled),
                s(R.string.tile_enabled), v -> go("macros")));
        statTiles.add(statTile(IconView.SLIDERS,
                String.valueOf(Vars.all(this).size()),
                s(R.string.tile_variables), v -> go("variables")));
        statTiles.add(statTile(IconView.LIST,
                String.valueOf(LogStore.list(this).size()),
                s(R.string.tile_log), v -> go("log")));
        statTiles.add(statTile(IconView.TERMINAL,
                terminalReady ? s(R.string.state_ready)
                        : s(R.string.state_not_ready),
                s(R.string.tile_terminal), v -> openTerminal()));
        statTiles.add(statTile(IconView.PYTHON,
                pythonReady ? s(R.string.state_installed)
                        : s(R.string.state_not_installed),
                s(R.string.tile_python), v -> onPythonWizard()));
        content.addView(tileGrid(statTiles));

        content.addView(section(s(R.string.quick_actions)));
        List<View> quickTiles = new ArrayList<>();
        quickTiles.add(quickTile(IconView.PLUS,
                s(R.string.quick_new_macro), v -> newMacro()));
        quickTiles.add(quickTile(IconView.IMPORT,
                s(R.string.quick_import), v -> go("importexport")));
        quickTiles.add(quickTile(IconView.TERMINAL,
                s(R.string.quick_terminal), v -> openTerminal()));
        quickTiles.add(quickTile(IconView.PYTHON,
                s(R.string.quick_python_wizard),
                v -> onPythonWizard()));
        quickTiles.add(quickTile(IconView.SHIELD,
                s(R.string.quick_permissions),
                v -> go("permissions")));
        quickTiles.add(quickTile(IconView.GRID,
                s(R.string.tab_templates), v -> go("templates")));
        // v26: cloned-apps list entry on Home (also in the drawer),
        // so existing clones are visible and runnable at a glance.
        int cloneCount = 0;
        try { cloneCount = AppClone.cloneCount(this); }
        catch (Throwable ignored) {}
        quickTiles.add(quickTile(IconView.GRID,
                t("App clone", "کلون برنامه‌ها")
                        + (cloneCount > 0
                                ? " (" + cloneCount + ")" : ""),
                v -> startActivity(AppClone.intent(this))));
        content.addView(tileGrid(quickTiles));

        // v9 hook: favourite quick-run chips + v9 screen links
        try { content.addView(V9Screens.homeExtras(this)); } catch (Throwable ignored) {}
        content.addView(card(s(R.string.services_title),
                getString(R.string.services_body,
                        s(MDAutoAccessibilityService.isRunning()
                                ? R.string.state_on : R.string.state_off),
                        s(notificationAccessGranted()
                                ? R.string.state_on : R.string.state_off))));
    }

    private void openTerminal() {
        startActivity(new Intent(this, TerminalActivity.class));
    }

    /**
     * HOOK: Python first-run wizard placeholder. A future wizard can replace
     * this dialog with guided steps (bootstrap check, pkg install python,
     * verification). For now it reports status and offers the next step.
     */
    private void onPythonWizard() {
        boolean terminalReady = new File(getFilesDir(), "usr/bin/bash").exists();
        boolean pythonReady = new File(getFilesDir(), "usr/bin/python").exists()
                || new File(getFilesDir(), "usr/bin/python3").exists();
        String body = !terminalReady ? s(R.string.python_wizard_terminal_first)
                : pythonReady ? s(R.string.python_wizard_ready)
                : s(R.string.python_wizard_not_ready);
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(s(R.string.python_wizard_title))
                .setMessage(body)
                .setNegativeButton(s(R.string.cancel), null)
                .setPositiveButton(s(R.string.open_terminal),
                        (d, w) -> openTerminal());
        if (pythonReady)
            b.setNeutralButton(s(R.string.run_python_hello), (d, w) -> {
                Macro m = new Macro();
                m.name = "Python hello";
                m.actions.clear();
                m.actions.add(new Macro.ActionItem("python",
                        "print('Hello from MDAuto Python')", ""));
                Engine.execute(this, m);
                toast(s(R.string.running));
            });
        b.show();
    }

    private LinearLayout tileRow(View a, View b) {
        List<View> pair = new ArrayList<>();
        pair.add(a);
        pair.add(b);
        LinearLayout grid = Ui.grid(this, pair, 2, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(Ui.CARD_GAP_DP);
        grid.setLayoutParams(lp);
        return grid;
    }

    private LinearLayout tileGrid(List<View> tiles) {
        LinearLayout grid = Ui.grid(this, tiles,
                Ui.dashboardColumns(this, 0), true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(Ui.CARD_GAP_DP);
        grid.setLayoutParams(lp);
        return grid;
    }

    private View statTile(int icon, String value, String label,
                          View.OnClickListener listener) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(rounded(CARD, 16, 0));
        tile.setPadding(dp(12), dp(10), dp(12), dp(10));
        tile.setMinimumHeight(dp(88));
        IconView iv = new IconView(this, icon, ACCENT);
        tile.addView(iv, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView v = Ui.centered(Ui.ellipsize(
                text(value, 20, TEXT, true), 1));
        v.setPadding(0, dp(6), 0, dp(2));
        tile.addView(v);
        tile.addView(Ui.centered(Ui.ellipsize(
                text(label, 12, MUTED, false), 2)));
        tile.setOnClickListener(listener);
        return tile;
    }

    private View quickTile(int icon, String label,
                           View.OnClickListener listener) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.HORIZONTAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setBackground(rounded(CARD2, 16, 0));
        tile.setPadding(dp(12), dp(12), dp(12), dp(12));
        tile.setMinimumHeight(dp(56));
        IconView iv = new IconView(this, icon, ACCENT);
        tile.addView(iv, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView t = Ui.ellipsize(text(label, 14, TEXT, true), 2);
        LinearLayout.LayoutParams lp = Ui.weighted();
        lp.setMarginStart(dp(10));
        tile.addView(t, lp);
        tile.setOnClickListener(listener);
        return tile;
    }

    // ================= Macro list =================

    private void showMacros() {
        searchField = field(s(R.string.search_macros_hint), macroSearch);
        content.addView(searchField);
        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(categoryChips(categories(), categoryFilter, picked -> {
            categoryFilter = picked;
            showTab();
        }));
        content.addView(listBox);
        searchField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a,
                                                    int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a,
                                                int b, int c) {
                macroSearch = s.toString();
                refreshMacroList(listBox);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        refreshMacroList(listBox);
        content.addView(actionButton(s(R.string.action_new_macro),
                v -> newMacro()));
    }

    private interface CategoryPick { void onPick(String category); }

    private View categoryChips(List<String> cats, String selected,
                               CategoryPick pick) {
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(2), 0, dp(2));
        List<String> all = new ArrayList<>();
        all.add("");
        all.addAll(cats);
        for (String cat : all) {
            boolean sel = cat.equals(selected);
            TextView chip = text(cat.isEmpty() ? s(R.string.category_all)
                    : cat, 13, sel ? BG : MUTED, sel);
            chip.setGravity(Gravity.CENTER);
            chip.setMinimumHeight(dp(40));
            chip.setPadding(dp(14), dp(8), dp(14), dp(8));
            chip.setBackground(rounded(sel ? ACCENT : CARD, 20, 0));
            chip.setOnClickListener(v -> pick.onPick(cat));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(8));
            row.addView(chip, lp);
        }
        hsv.addView(row);
        return hsv;
    }

    private List<String> categories() {
        Set<String> set = new LinkedHashSet<>();
        for (Macro m : Store.load(this))
            if (!"block".equals(m.kind) && m.category != null
                    && !m.category.trim().isEmpty())
                set.add(m.category.trim());
        return new ArrayList<>(set);
    }

    private int categoryColor(String category, String fallbackKey) {
        String key = (category != null && !category.trim().isEmpty())
                ? category.trim() : (fallbackKey == null ? "" : fallbackKey);
        return CATEGORY_COLORS[Math.abs(key.hashCode())
                % CATEGORY_COLORS.length];
    }

    private void refreshMacroList(LinearLayout listBox) {
        listBox.removeAllViews();
        List<Macro> macros = new ArrayList<>();
        for (Macro m : Store.load(this))
            if (!"block".equals(m.kind)) macros.add(m);
        String q = macroSearch.trim().toLowerCase(Locale.US);
        int shown = 0;
        SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.US);
        for (Macro m : macros) {
            if (!categoryFilter.isEmpty() && !categoryFilter.equals(
                    m.category == null ? "" : m.category.trim()))
                continue;
            if (!q.isEmpty() && !(m.name.toLowerCase(Locale.US).contains(q)
                    || (m.category != null
                        && m.category.toLowerCase(Locale.US).contains(q))
                    || triggerLabel(m.trigger).toLowerCase(Locale.US)
                        .contains(q)
                    || Macro.triggerLabel(m.trigger).toLowerCase(Locale.US)
                        .contains(q)))
                continue;
            shown++;
            listBox.addView(macroCard(m, fmt));
        }
        if (shown == 0)
            listBox.addView(card(s(R.string.no_macros_title),
                    macros.isEmpty() ? s(R.string.no_macros_body)
                            : s(R.string.no_results_body)));
    }

    private View macroCard(final Macro m, SimpleDateFormat fmt) {
        int stripeColor = categoryColor(m.category, m.name);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.HORIZONTAL);
        outer.setBackground(rounded(CARD, 16, 0));
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.setMargins(0, dp(4), 0, dp(4));
        outer.setLayoutParams(olp);

        View stripe = new View(this);
        stripe.setBackground(rounded(stripeColor, 16, 0));
        outer.addView(stripe, new LinearLayout.LayoutParams(
                dp(6), ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(12), dp(14), dp(12));
        outer.addView(body, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(initialBadge(m.name, stripeColor));
        LinearLayout headText = new LinearLayout(this);
        headText.setOrientation(LinearLayout.VERTICAL);
        headText.addView(Ui.ellipsize(text(m.name, 17, TEXT, true), 1));
        if (m.category != null && !m.category.trim().isEmpty())
            headText.addView(text(m.category.trim(), 12, stripeColor, true));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hlp.setMarginStart(dp(12));
        head.addView(headText, hlp);
        Switch sw = new Switch(this);
        sw.setChecked(m.enabled);
        sw.setOnCheckedChangeListener((btn, checked) -> {
            m.enabled = checked;
            Store.update(this, m);
            Engine.scheduleAlarms(this);
            MonitorService.start(this);
        });
        head.addView(sw);
        body.addView(head);

        StringBuilder summary = new StringBuilder();
        summary.append(triggerLabel(m.trigger));
        if (m.triggerParam != null && !m.triggerParam.isEmpty())
            summary.append(" (").append(m.triggerParam).append(")");
        summary.append("  ->  ");
        for (int i = 0; i < m.actions.size(); i++) {
            if (i > 0) summary.append(" -> ");
            summary.append(actionLabel(m.actions.get(i).type));
        }
        TextView sum = Ui.ellipsize(
                text(summary.toString(), 14, MUTED, false), 2);
        sum.setPadding(0, dp(8), 0, dp(2));
        body.addView(sum);

        if (!m.constraints.isEmpty()) {
            StringBuilder ct = new StringBuilder();
            for (int i = 0; i < m.constraints.size(); i++) {
                if (i > 0) ct.append(", ");
                ct.append(constraintLabel(m.constraints.get(i).type));
                if (!m.constraints.get(i).param.isEmpty())
                    ct.append(" ").append(m.constraints.get(i).param);
            }
            body.addView(text(getString(R.string.macro_only_if,
                    ct.toString()), 13, MUTED, false));
        }
        if (m.lastRun > 0)
            body.addView(text(getString(R.string.macro_last_run,
                    fmt.format(new Date(m.lastRun)), m.lastResult),
                    12, MUTED, false));

        Ui.ButtonBar row = new Ui.ButtonBar(this);
        row.addView(smallButton(s(R.string.action_run), v -> {
            Engine.execute(this, m);
            toast(getString(R.string.running_macro, m.name));
        }));
        row.addView(smallButton(s(R.string.action_edit), v -> {
            editing = m;
            go("editor");
        }));
        row.addView(smallButton(s(R.string.action_copy), v -> {
            Macro copy = Macro.fromJson(m.toJson());
            copy.id = UUID.randomUUID().toString();
            copy.name = m.name + s(R.string.copy_suffix);
            Store.add(this, copy);
            Engine.scheduleAlarms(this);
            showTab();
        }));
        row.addView(smallButton(s(R.string.action_delete), v ->
                new AlertDialog.Builder(this)
                        .setTitle(s(R.string.delete_confirm_title))
                        .setMessage(getString(R.string.delete_confirm_body,
                                m.name))
                        .setPositiveButton(s(R.string.action_delete),
                                (d, w) -> {
                                    Store.delete(this, m.id);
                                    Engine.scheduleAlarms(this);
                                    showTab();
                                })
                        .setNegativeButton(s(R.string.cancel), null)
                        .show()));
        body.addView(row);
        outer.setOnClickListener(v -> {
            editing = m;
            go("editor");
        });
        return outer;
    }

    private View initialBadge(String name, int color) {
        String letter = "?";
        if (name != null && !name.trim().isEmpty())
            letter = name.trim().substring(0, 1).toUpperCase(Locale.US);
        TextView badge = text(letter, 18, BG, true);
        badge.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(color);
        badge.setBackground(bg);
        badge.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(42)));
        return badge;
    }

    // ================= Editor (Trigger / Actions / Constraints) =================

    private ConfigDialog.Options configOptions() {
        ConfigDialog.Options o = new ConfigDialog.Options()
            .fa(fa)
            .labels((kind, id, f) -> kind == 0 ? triggerLabel(id)
                    : kind == 1 ? actionLabel(id) : constraintLabel(id));
        o.style.bg = BG; o.style.card = CARD; o.style.card2 = CARD2;
        o.style.accent = ACCENT; o.style.onAccent = ON_ACCENT;
        o.style.text = TEXT; o.style.muted = MUTED; o.style.danger = DANGER;
        return o;
    }

    private void captureEditor() {
        if (editing == null || !"editor".equals(currentTab)) return;
        if (nameField != null) editing.name = nameField.getText().toString();
        if (categoryField != null)
            editing.category = categoryField.getText().toString().trim();
        if (triggerParamField != null)
            editing.triggerParam = triggerParamField.getText().toString();
    }

    private View sectionHeader(int number, int color, String title,
                               String subtitle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(18), 0, dp(8));
        TextView badge = text(String.valueOf(number), 15, BG, true);
        badge.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(color);
        badge.setBackground(bg);
        badge.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
        row.addView(badge);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(title, 18, TEXT, true));
        texts.addView(text(subtitle, 12, MUTED, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginStart(dp(12));
        row.addView(texts, lp);
        return row;
    }

    private void showEditor() {
        if (editing == null) editing = new Macro();
        nameField = field(s(R.string.editor_name_hint), editing.name);
        content.addView(nameField);
        categoryField = field(s(R.string.editor_category_hint),
                editing.category);
        content.addView(categoryField);

        // --- Section 1: triggers (v12 multi-trigger + groups) ---
        content.addView(sectionHeader(1, CATEGORY_COLORS[2],
                s(R.string.section_trigger), s(R.string.section_trigger_sub)));
        editing.allTriggers(); // reconcile legacy mirror
        triggerParamField = null;
        for (int gi = 0; gi < editing.triggerGroups.size(); gi++) {
            final int groupIdx = gi;
            Macro.TriggerGroup group = editing.triggerGroups.get(gi);
            LinearLayout grow = new LinearLayout(this);
            grow.setOrientation(LinearLayout.HORIZONTAL);
            grow.addView(text((group.name == null || group.name.isEmpty()
                    ? t("Group ", "گروه ") + (gi + 1) : group.name)
                    + " · " + ("all".equals(group.logic)
                            ? t("ALL triggers (AND)", "همه تریگرها (AND)")
                            : t("ANY trigger (OR)", "هر تریگر (OR)")),
                    14, ACCENT, true));
            grow.addView(smallButton(t("Toggle AND/OR",
                    "تغییر AND/OR"), v -> {
                captureEditor();
                group.logic = "all".equals(group.logic) ? "any" : "all";
                showTab();
            }));
            content.addView(grow);
            for (int i = 0; i < editing.triggers.size(); i++) {
                final int idx = i;
                Macro.TriggerItem item = editing.triggers.get(i);
                if (item.group != gi) continue;
                LinearLayout c = cardLayout();
                c.addView(text((item.disabled ? "○ " : "▶ ")
                        + triggerLabel(item.type), 16, TEXT, true));
                c.addView(text(ItemConfig.itemSummary(
                        ItemConfig.TRIGGER, item.type,
                        V12Config.stripExtras(item.param), "", fa,
                        configOptions().labels), 13, MUTED, false));
                if (!item.constraints.isEmpty())
                    c.addView(text(t("Trigger constraints: ",
                            "محدودیت‌های تریگر: ")
                            + item.constraints.size()
                            + (item.constraintsOr ? " (OR)" : " (AND)"),
                            12, MUTED, false));
                Ui.ButtonBar row = new Ui.ButtonBar(this);
                row.addView(smallButton(s(R.string.action_edit), v -> {
                    captureEditor();
                    ConfigDialog.showTriggerItem(this,
                            editing.triggers.get(idx), configOptions(),
                            () -> {
                                editing.syncLegacy();
                                showTab();
                            });
                }));
                row.addView(smallButton(t("Change type",
                        "تغییر نوع"), v -> {
                    captureEditor();
                    pickCategorized(s(R.string.choose_trigger),
                            Macro.TRIGGERS, 0, key -> {
                                editing.triggers.get(idx).type = key;
                                editing.syncLegacy();
                                showTab();
                            });
                }));
                row.addView(smallButton(t("Constraints",
                        "محدودیت‌ها"), v -> {
                    captureEditor();
                    Macro.TriggerItem it = editing.triggers.get(idx);
                    editConstraintList(it.constraints,
                            () -> it.constraintsOr,
                            val -> it.constraintsOr = val);
                }));
                c.addView(row);
                Ui.ButtonBar row2 = new Ui.ButtonBar(this);
                row2.addView(smallButton(item.disabled
                        ? t("Enable", "فعال") : t("Disable", "غیرفعال"),
                        v -> {
                            captureEditor();
                            item.disabled = !item.disabled;
                            showTab();
                        }));
                if (editing.triggerGroups.size() > 1)
                    row2.addView(smallButton(t("Next group",
                            "گروه بعد"), v -> {
                        captureEditor();
                        item.group = (item.group + 1)
                                % editing.triggerGroups.size();
                        showTab();
                    }));
                if (editing.triggers.size() > 1)
                    row2.addView(smallButton(s(R.string.remove), v -> {
                        captureEditor();
                        editing.removeTrigger(item.id);
                        showTab();
                    }));
                c.addView(row2);
                content.addView(c);
            }
            content.addView(actionButton(t("Add trigger to group ",
                    "افزودن تریگر به گروه ") + (gi + 1), v -> {
                captureEditor();
                pickCategorized(s(R.string.choose_trigger),
                        Macro.TRIGGERS, 0, key -> {
                            Macro.TriggerItem added =
                                    editing.addTrigger(key, "", groupIdx);
                            ConfigDialog.showTriggerItem(this, added,
                                    configOptions(), () -> showTab());
                        });
            }));
        }
        content.addView(actionButton(t("Add trigger group",
                "افزودن گروه تریگر"), v -> {
            captureEditor();
            editing.triggerGroups.add(new Macro.TriggerGroup(
                    "Group " + (editing.triggerGroups.size() + 1), "any"));
            showTab();
        }));
        content.addView(actionButton(
                t("Groups combine: ", "ترکیب گروه‌ها: ")
                        + ("all".equals(editing.triggerLogic)
                                ? t("ALL groups (AND)", "همه گروه‌ها (AND)")
                                : t("ANY group (OR)", "هر گروه (OR)"))
                        + t(" — tap to toggle", " — برای تغییر بزنید"),
                v -> {
                    captureEditor();
                    editing.triggerLogic = "all".equals(
                            editing.triggerLogic) ? "any" : "all";
                    showTab();
                }));
        if ("all".equals(editing.triggerLogic)
                || editing.triggerGroups.stream()
                        .anyMatch(g -> "all".equals(g.logic)))
            content.addView(actionButton(
                    t("AND latch window: ", "پنجره انتظار AND: ")
                            + editing.triggerWindowSeconds
                            + t("s — tap to cycle", " ثانیه — برای تغییر بزنید"),
                    v -> {
                        captureEditor();
                        int[] windows = {60, 300, 900, 3600, 0};
                        int cur = editing.triggerWindowSeconds;
                        int next = windows[0];
                        for (int i = 0; i < windows.length; i++)
                            if (windows[i] == cur)
                                next = windows[(i + 1) % windows.length];
                        editing.triggerWindowSeconds = next;
                        showTab();
                    }));

        // --- Section 2: actions ---
        content.addView(sectionHeader(2, ACCENT,
                s(R.string.section_actions), s(R.string.section_actions_sub)));
        addActionCards(editing.actions, () -> showTab());
        content.addView(actionButton(s(R.string.add_action), v -> {
            captureEditor();
            pickCategorized(s(R.string.choose_action), Macro.ACTIONS, 1,
                    key -> {
                        Macro.ActionItem a =
                                new Macro.ActionItem(key, "", "");
                        editing.actions.add(a);
                        editActionDialog(a, () -> showTab());
                    });
        }));

        // --- Section 3: constraints ---
        content.addView(sectionHeader(3, CATEGORY_COLORS[1],
                s(R.string.section_constraints),
                s(R.string.section_constraints_sub)));
        for (int i = 0; i < editing.constraints.size(); i++) {
            final int idx = i;
            Macro.Constraint con = editing.constraints.get(i);
            LinearLayout c = cardLayout();
            c.addView(text(constraintLabel(con.type)
                    + (con.param.isEmpty() ? "" : ": " + con.param),
                    15, TEXT, false));
            Ui.ButtonBar row = new Ui.ButtonBar(this);
            row.addView(smallButton(s(R.string.action_edit), v -> {
                captureEditor();
                editConstraintDialog(editing.constraints.get(idx),
                        () -> showTab());
            }));
            row.addView(smallButton(s(R.string.remove), v -> {
                captureEditor();
                editing.constraints.remove(idx);
                showTab();
            }));
            c.addView(row);
            content.addView(c);
        }
        content.addView(actionButton(s(R.string.add_constraint), v -> {
            captureEditor();
            pickCategorized(s(R.string.choose_constraint),
                    Macro.CONSTRAINTS, 2, key -> {
                        Macro.Constraint con =
                                new Macro.Constraint(key, "");
                        editing.constraints.add(con);
                        editConstraintDialog(con, () -> showTab());
                    });
        }));

        content.addView(actionButton(
                t("Macro constraints combine: ",
                        "ترکیب محدودیت‌های ماکرو: ")
                        + (editing.constraintsOr ? "OR" : "AND")
                        + t(" — tap to toggle", " — برای تغییر بزنید"),
                v -> {
                    captureEditor();
                    editing.constraintsOr = !editing.constraintsOr;
                    showTab();
                }));

        // --- Local variables (v12) ---
        content.addView(section(t("Local variables",
                "متغیرهای محلی")));
        for (int i = 0; i < editing.localVars.size(); i++) {
            final int idx = i;
            Macro.LocalVar lv = editing.localVars.get(i);
            LinearLayout c = cardLayout();
            c.addView(text("{lv=" + lv.name + "} = " + lv.value
                    + " (" + lv.type + ")", 14, TEXT, false));
            c.addView(smallButton(s(R.string.remove), v -> {
                captureEditor();
                editing.localVars.remove(idx);
                showTab();
            }));
            content.addView(c);
        }
        content.addView(actionButton(t("Add local variable",
                "افزودن متغیر محلی"), v -> {
            captureEditor();
            final EditText input = field("name=value", "");
            new AlertDialog.Builder(this)
                    .setTitle(t("Local variable", "متغیر محلی"))
                    .setMessage(t("name=value (value may be empty)",
                            "نام=مقدار (مقدار می‌تواند خالی باشد)"))
                    .setView(input)
                    .setPositiveButton("OK", (d, w) -> {
                        String spec = input.getText().toString().trim();
                        int eq = spec.indexOf('=');
                        String name = eq >= 0
                                ? spec.substring(0, eq).trim() : spec;
                        String value = eq >= 0
                                ? spec.substring(eq + 1) : "";
                        if (!name.isEmpty()) {
                            editing.declareLocal(name, "string", value);
                            showTab();
                        }
                    })
                    .setNegativeButton(s(R.string.cancel), null)
                    .show();
        }));

        content.addView(actionButton(s(R.string.save_macro), v -> {
            captureEditor();
            editing.name = editing.name.trim();
            if (editing.name.isEmpty()) editing.name = s(R.string.untitled_macro);
            if (editing.actions.isEmpty())
                editing.actions.add(new Macro.ActionItem("toast", "", ""));
            editing.syncLegacy();
            Store.update(this, editing);
            Engine.scheduleAlarms(this);
            MonitorService.start(this);
            editing = null;
            go("macros");
            toast(s(R.string.saved));
        }));
        content.addView(actionButton(s(R.string.test_run), v -> {
            captureEditor();
            Engine.execute(this, editing);
            toast(s(R.string.test_running));
        }));
        content.addView(actionButton(s(R.string.cancel), v -> {
            editing = null;
            go("macros");
        }));
    }

    /** Ordered action cards with edit / reorder / remove; shared by the
     *  macro editor and the action-block editor. */
    private void addActionCards(final List<Macro.ActionItem> actions,
                                final Runnable refresh) {
        for (int i = 0; i < actions.size(); i++) {
            final int idx = i;
            Macro.ActionItem a = actions.get(i);
            LinearLayout c = cardLayout();
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            TextView num = text(String.valueOf(i + 1), 13, BG, true);
            num.setGravity(Gravity.CENTER);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(ACCENT);
            num.setBackground(bg);
            num.setLayoutParams(new LinearLayout.LayoutParams(
                    dp(26), dp(26)));
            head.addView(num);
            TextView label = text(actionLabel(a.type), 15, TEXT, true);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.setMarginStart(dp(10));
            head.addView(label, llp);
            c.addView(head);
            if (!a.param.isEmpty())
                c.addView(text(a.param, 13, MUTED, false));
            if (!a.param2.isEmpty())
                c.addView(text(a.param2, 13, MUTED, false));
            Ui.ButtonBar row = new Ui.ButtonBar(this);
            row.addView(smallButton(s(R.string.action_edit), v -> {
                captureEditor();
                captureBlockName();
                editActionDialog(actions.get(idx), refresh);
            }));
            row.addView(smallButton(s(R.string.move_up), v -> {
                captureEditor();
                captureBlockName();
                if (idx > 0) {
                    Macro.ActionItem t = actions.remove(idx);
                    actions.add(idx - 1, t);
                    refresh.run();
                }
            }));
            row.addView(smallButton(s(R.string.move_down), v -> {
                captureEditor();
                captureBlockName();
                if (idx < actions.size() - 1) {
                    Macro.ActionItem t = actions.remove(idx);
                    actions.add(idx + 1, t);
                    refresh.run();
                }
            }));
            row.addView(smallButton(s(R.string.action_copy), v -> {
                captureEditor();
                captureBlockName();
                Macro.ActionItem src = actions.get(idx);
                actions.add(idx + 1, new Macro.ActionItem(
                        src.type, src.param, src.param2));
                refresh.run();
            }));
            row.addView(smallButton(s(R.string.remove), v -> {
                captureEditor();
                captureBlockName();
                actions.remove(idx);
                refresh.run();
            }));
            c.addView(row);
            // v13: long-press an action card to configure it.
            if (V12Settings.bool(this, "v12_long_press_configure",
                    true))
                c.setOnLongClickListener(v -> {
                    captureEditor();
                    captureBlockName();
                    editActionDialog(actions.get(idx), refresh);
                    return true;
                });
            Ui.ButtonBar row2 = new Ui.ButtonBar(this);
            row2.addView(smallButton(t("Constraints (",
                    "محدودیت‌ها (") + a.constraints.size() + ")", v -> {
                captureEditor();
                captureBlockName();
                Macro.ActionItem act = actions.get(idx);
                editConstraintList(act.constraints,
                        () -> act.constraintsOr,
                        val -> act.constraintsOr = val);
            }));
            row2.addView(smallButton(a.disabled
                    ? t("Enable action", "فعال‌کردن اکشن")
                    : t("Disable action", "غیرفعال‌کردن اکشن"), v -> {
                captureEditor();
                captureBlockName();
                a.disabled = !a.disabled;
                refresh.run();
            }));
            c.addView(row2);
            if (a.disabled)
                c.addView(text(t("[disabled]", "[غیرفعال]"),
                        12, DANGER, true));
            if (!a.constraints.isEmpty())
                c.addView(text(t("Action constraints: ",
                        "محدودیت‌های اکشن: ") + a.constraints.size()
                        + (a.constraintsOr ? " (OR)" : " (AND)"),
                        12, MUTED, false));
            content.addView(c);
        }
    }

    private interface PickCallback { void onPick(String key); }

    /**
     * Searchable picker dialog with category group headers.
     * kind: 0 = trigger, 1 = action, 2 = constraint. IDs come from
     * Macro.TRIGGERS / ACTIONS / CONSTRAINTS; unknown future IDs still
     * show under "Other" with their raw label.
     */
    private void pickCategorized(String title, final String[] keys,
                                 final int kind, final PickCallback cb) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(8));
        final EditText search = field(s(R.string.search_hint), "");
        box.addView(search);
        ScrollView scroll = new ScrollView(this);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Ui.cappedHeight(this, 440, 0.62f)));
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title).setView(box)
                .setNegativeButton(s(R.string.cancel), null).create();
        Runnable refresh = () -> {
            list.removeAllViews();
            String q = search.getText().toString().trim()
                    .toLowerCase(Locale.US);
            Map<Integer, List<String>> groups = new LinkedHashMap<>();
            for (String k : keys) {
                // v13: hide root actions when show_root is off.
                if (kind == 1 && !V12Settings.bool(this,
                        "v12_show_root", true)
                        && (k.contains("root")
                                || "privileged_shell".equals(k)
                                || "disable_app".equals(k)
                                || "clear_app_data_privileged"
                                        .equals(k)))
                    continue;
                String label = labelFor(kind, k);
                String enLabel = kind == 0 ? Macro.triggerLabel(k)
                        : kind == 1 ? Macro.actionLabel(k)
                        : Macro.constraintLabel(k);
                if (!q.isEmpty()
                        && !label.toLowerCase(Locale.US).contains(q)
                        && !enLabel.toLowerCase(Locale.US).contains(q)
                        && !k.contains(q))
                    continue;
                int cat = categoryFor(kind, k);
                List<String> group = groups.get(cat);
                if (group == null) {
                    group = new ArrayList<>();
                    groups.put(cat, group);
                }
                group.add(k);
            }
            if (groups.isEmpty())
                list.addView(text(s(R.string.no_items_match),
                        14, MUTED, false));
            for (Map.Entry<Integer, List<String>> e : groups.entrySet()) {
                TextView header = text(s(e.getKey()), 13, ACCENT, true);
                header.setPadding(0, dp(14), 0, dp(4));
                list.addView(header);
                for (final String k : e.getValue()) {
                    TextView row = text(labelFor(kind, k), 16, TEXT, false);
                    row.setPadding(dp(8), dp(11), dp(8), dp(11));
                    row.setBackground(rounded(CARD, 10, 0));
                    LinearLayout.LayoutParams lp =
                            new LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.setMargins(0, dp(3), 0, dp(3));
                    row.setLayoutParams(lp);
                    row.setOnClickListener(v -> {
                        dialog.dismiss();
                        cb.onPick(k);
                    });
                    list.addView(row);
                }
            }
        };
        refresh.run();
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a,
                                                    int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a,
                                                int b, int c) {
                refresh.run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        dialog.show();
    }

    private String labelFor(int kind, String key) {
        return kind == 0 ? triggerLabel(key)
                : kind == 1 ? actionLabel(key) : constraintLabel(key);
    }

    /** Own grouping of the existing engine IDs for the pickers. */
    private int categoryFor(int kind, String k) {
        String v6cat = V6.category(kind, k);
        if (v6cat != null) {
            int res = getResources().getIdentifier("cat_" + v6cat,
                    "string", getPackageName());
            if (res != 0) return res;
        }
        String v5cat = V5.category(kind, k);
        if (v5cat != null) {
            int res = getResources().getIdentifier("cat_" + v5cat,
                    "string", getPackageName());
            if (res != 0) return res;
        }
        if (kind == 0) {
            switch (k) {
                case "manual": case "time":
                    return R.string.cat_manual_time;
                case "battery_low": case "battery_high": case "charger_on":
                case "charger_off": case "screen_on": case "screen_off":
                    return R.string.cat_device_battery;
                case "wifi_on": case "wifi_off": case "bluetooth_connected":
                case "bluetooth_disconnected": case "airplane_on":
                case "airplane_off":
                    return R.string.cat_connectivity;
                case "sms_received": case "call_incoming":
                case "call_outgoing": case "call_ended":
                    return R.string.cat_phone_messages;
                case "notification_posted": case "app_launched":
                    return R.string.cat_apps_notifications;
                case "headset_plugged": case "headset_unplugged":
                case "shake": case "light_above": case "light_below":
                case "proximity_near": case "proximity_far":
                    return R.string.cat_sensors;
                case "location_enter": case "location_exit":
                case "calendar_soon": case "nfc_tag":
                    return R.string.cat_location_calendar;
                case "device_boot": case "file_changed":
                case "widget_tapped": case "tile_tapped":
                case "floating_button":
                    return R.string.cat_system;
                case "interval": case "sunrise": case "sunset":
                    return R.string.cat_manual_time;
                case "webhook":
                    return R.string.cat_connectivity;                case "variable_changed": case "macro_finished": case "macro_error":
                    return R.string.cat_manual_time;
                case "battery_temp_above": case "battery_temp_below": case "battery_temp_changed": case "battery_saver_on": case "battery_saver_off": case "device_unlocked": case "dark_theme_on": case "dark_theme_off": case "auto_rotate_on": case "auto_rotate_off": case "ringer_silent": case "ringer_vibrate": case "ringer_normal": case "ringer_not_silent": case "dock_connected": case "dock_disconnected": case "usb_connected": case "usb_disconnected": case "torch_on": case "torch_off":
                    return R.string.cat_device_battery;
                case "nfc_on": case "nfc_off": case "mobile_data_on": case "mobile_data_off": case "data_on": case "data_off": case "vpn_on": case "vpn_off":
                    return R.string.cat_connectivity;
                case "call_active": case "call_missed":
                    return R.string.cat_phone_messages;
                case "app_installed": case "app_removed": case "app_updated": case "clipboard_changed":
                    return R.string.cat_apps_notifications;
                case "flip_face_up": case "flip_face_down": case "orientation_portrait": case "orientation_landscape": case "sensor_threshold":
                    return R.string.cat_sensors;
                case "gps_on": case "gps_off": case "photo_taken":
                    return R.string.cat_location_calendar;
                case "intent_received":
                    return R.string.cat_system;

                default:
                    return R.string.cat_other;
            }
        }
        if (kind == 2) {
            switch (k) {
                case "time_range": case "day_of_week":
                    return R.string.cat_manual_time;
                case "battery_gte": case "battery_lte": case "charging":
                case "not_charging":
                    return R.string.cat_device_battery;
                case "wifi_connected": case "wifi_disconnected":
                    return R.string.cat_connectivity;
                case "screen_on": case "screen_off":
                    return R.string.cat_screen_ui;
                case "var_compare":
                    return R.string.cat_variables_logic;                case "day_of_month": case "month": case "daytime": case "time_since_boot_gte": case "time_since_boot_lte":
                    return R.string.cat_manual_time;
                case "device_locked": case "device_unlocked": case "battery_temp_gte": case "battery_temp_lte": case "battery_temp_eq": case "battery_saver": case "battery_saver_off": case "dark_theme": case "light_theme": case "auto_rotate": case "auto_rotate_off": case "torch_on": case "torch_off": case "auto_brightness":
                    return R.string.cat_device_battery;
                case "bt_connected": case "bt_disconnected": case "headphones_connected": case "headphones_disconnected": case "airplane_mode": case "airplane_off": case "mobile_data": case "mobile_data_off": case "data_available": case "data_unavailable": case "roaming": case "not_roaming": case "roaming_setting": case "roaming_setting_off": case "vpn_active": case "vpn_inactive": case "nfc_on": case "nfc_off": case "ssid_match": case "ip_match":
                    return R.string.cat_connectivity;
                case "in_call": case "not_in_call":
                    return R.string.cat_phone_messages;
                case "app_installed": case "app_not_installed": case "app_enabled": case "app_disabled": case "foreground_app":
                    return R.string.cat_apps_notifications;
                case "gps_on": case "gps_off": case "calendar_busy": case "calendar_free":
                    return R.string.cat_location_calendar;
                case "volume_gte": case "volume_lte": case "volume_eq": case "brightness_gte": case "brightness_lte": case "brightness_eq": case "dnd_on": case "dnd_off": case "music_active": case "music_inactive": case "ringer_mode_is":
                    return R.string.cat_display_sound;
                case "compare_value":
                    return R.string.cat_variables_logic;
                case "macro_enabled": case "macro_disabled":
                    return R.string.cat_macro_control;
                case "system_setting": case "accessibility_on": case "accessibility_off":
                    return R.string.cat_system;

                default:
                    return R.string.cat_other;
            }
        }
        switch (k) {
            case "toast": case "vibrate": case "flashlight": case "volume":
            case "notification": case "tts": case "dialog":
                return R.string.cat_display_sound;
            case "open_app": case "open_activity": case "open_url":
            case "http_get": case "http_request": case "email":
                return R.string.cat_apps_web;
            case "shell": case "python": case "privileged_shell": case "plugin_action":
                return R.string.cat_terminal_code;
            case "send_sms": case "make_call":
                return R.string.cat_phone_messages;
            case "wifi_toggle": case "bluetooth_toggle": case "brightness":
            case "screen_timeout": case "lock_screen": case "dnd":
            case "set_wallpaper":
                return R.string.cat_device_settings;
            case "screenshot": case "ui_click": case "ui_set_text":
            case "ui_paste": case "global_action":
                return R.string.cat_screen_ui;
            case "file_write": case "file_read": case "file_delete":
            case "file_copy": case "zip": case "unzip": case "json_parse":
            case "regex_replace":
                return R.string.cat_files_data;
            case "clipboard": case "clipboard_get": case "set_var":
            case "math": case "datetime_format": case "random":
            case "if_condition": case "contacts_lookup":
            case "calendar_add":
                return R.string.cat_variables_logic;
            case "record_audio": case "take_photo": case "play_sound":
            case "media_control":
                return R.string.cat_media;
            case "wait": case "repeat_previous": case "stop_macro":
            case "run_macro": case "enable_macro": case "disable_macro":
            case "run_block":
                return R.string.cat_macro_control;
            case "if": case "else": case "endif": case "loop":
            case "end_loop": case "break_loop": case "continue_loop":
            case "var_op":
                return R.string.cat_variables_logic;
            case "scene_dialog": case "floating_button":
                return R.string.cat_screen_ui;                case "say_time": case "voice_input": case "speakerphone": case "mute_mic": case "floating_text": case "hide_floating": case "ringer_mode": case "silent_vibrate": case "set_ringtone":
                    return R.string.cat_display_sound;
                case "share_text": case "contact_via_app": case "home_assistant": case "mqtt_publish": case "udp_send": case "connectivity_check":
                    return R.string.cat_apps_web;
                case "javascript": case "termux_command": case "root_shell": case "shizuku_shell":
                    return R.string.cat_terminal_code;
                case "forward_sms": case "open_call_log":
                    return R.string.cat_phone_messages;
                case "auto_rotate": case "auto_sync": case "screen_wake": case "dim_screen": case "expand_notifications": case "kill_background": case "app_notification_settings": case "set_alarm": case "stopwatch": case "sync_now": case "tile_state": case "widget_refresh": case "create_shortcut":
                    return R.string.cat_device_settings;
                case "key_event": case "read_screen": case "check_text_screen": case "notification_clear": case "notification_dismiss": case "notification_click": case "get_notifications": case "biometric_auth":
                    return R.string.cat_screen_ui;
                case "installed_apps": case "wifi_scan": case "data_used": case "sensor_read": case "sound_level": case "force_location": case "encrypt_text": case "decrypt_text": case "get_calendar": case "qr_generate":
                    return R.string.cat_files_data;
                case "clear_variables": case "delete_var":
                    return R.string.cat_variables_logic;
                case "open_last_photo": case "record_video":
                    return R.string.cat_media;
                case "enable_category": case "disable_category":
                    return R.string.cat_macro_control;
                case "send_intent":
                    return R.string.cat_system;

            default:
                return R.string.cat_other;
        }
    }

    private interface BoolGetter { boolean get(); }
    private interface BoolSetter { void set(boolean v); }

    /** Functional per-item constraint list editor (trigger/action). */
    private void editConstraintList(
            final java.util.List<Macro.Constraint> list,
            final BoolGetter orGetter, final BoolSetter orSetter) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(8));
        ScrollView scroll = new ScrollView(this);
        LinearLayout items = new LinearLayout(this);
        items.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(items);
        box.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Ui.cappedHeight(this, 400, 0.58f)));
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(t("Constraints", "محدودیت‌ها"))
                .setView(box)
                .setPositiveButton(t("Done", "تمام"), (d, w) -> showTab())
                .create();
        Runnable[] refreshBox = new Runnable[1];
        refreshBox[0] = () -> {
            items.removeAllViews();
            items.addView(actionButton(
                    t("Combine: ", "ترکیب: ")
                            + (orGetter.get() ? "OR" : "AND")
                            + t(" — tap to toggle",
                                    " — برای تغییر بزنید"),
                    v -> {
                        orSetter.set(!orGetter.get());
                        refreshBox[0].run();
                    }));
            for (int i = 0; i < list.size(); i++) {
                final int idx = i;
                Macro.Constraint con = list.get(i);
                LinearLayout c = cardLayout();
                c.addView(text((con.disabled ? "○ " : "▶ ")
                        + (con.negate ? "NOT " : "")
                        + constraintLabel(con.type)
                        + (con.param.isEmpty() ? ""
                                : ": " + V12Config.stripExtras(con.param)),
                        14, TEXT, false));
                Ui.ButtonBar row = new Ui.ButtonBar(this);
                row.addView(smallButton(s(R.string.action_edit), v -> {
                    dialog.dismiss();
                    editConstraintDialog(list.get(idx), () -> {
                        editConstraintList(list, orGetter, orSetter);
                    });
                }));
                row.addView(smallButton(con.negate ? "NOT ✓" : "NOT",
                        v -> {
                            con.negate = !con.negate;
                            refreshBox[0].run();
                        }));
                row.addView(smallButton(con.disabled
                        ? t("Enable", "فعال") : t("Disable", "غیرفعال"),
                        v -> {
                            con.disabled = !con.disabled;
                            refreshBox[0].run();
                        }));
                row.addView(smallButton(s(R.string.remove), v -> {
                    list.remove(idx);
                    refreshBox[0].run();
                }));
                c.addView(row);
                items.addView(c);
            }
            items.addView(actionButton(s(R.string.add_constraint),
                    v -> {
                        dialog.dismiss();
                        pickCategorized(s(R.string.choose_constraint),
                                Macro.CONSTRAINTS, 2, key -> {
                                    Macro.Constraint con =
                                            new Macro.Constraint(key, "");
                                    list.add(con);
                                    editConstraintDialog(con, () ->
                                            editConstraintList(list,
                                                    orGetter, orSetter));
                                });
                    }));
        };
        refreshBox[0].run();
        dialog.show();
    }

    private void editActionDialog(final Macro.ActionItem a,
                                  final Runnable done) {
        ConfigDialog.Options o = configOptions()
            .changeType((param, param2) -> {
                a.param = param;
                a.param2 = param2;
                pickCategorized(s(R.string.choose_action),
                        Macro.ACTIONS, 1, key -> {
                            a.type = key;
                            editActionDialog(a, done);
                        });
            });
        ConfigDialog.showAction(this, a, o, done);
    }

    private void editConstraintDialog(final Macro.Constraint con,
                                      final Runnable done) {
        ConfigDialog.showConstraint(this, con, configOptions(), done);
    }

    // ---- localised labels (own Persian wording; English from Macro) ----

    private String triggerLabel(String t) {
        if (!fa) return Macro.triggerLabel(t);
        switch (t) {
            case "manual": return "دستی (دکمه اجرا)";
            case "time": return "ساعت روز";
            case "battery_low": return "باتری کمتر از درصد";
            case "battery_high": return "باتری بیشتر از درصد";
            case "charger_on": return "شارژر وصل شد";
            case "charger_off": return "شارژر جدا شد";
            case "wifi_on": return "وای‌فای وصل شد";
            case "wifi_off": return "وای‌فای قطع شد";
            case "screen_on": return "صفحه روشن شد";
            case "screen_off": return "صفحه خاموش شد";
            case "sms_received": return "پیامک رسید";
            case "call_incoming": return "تماس ورودی";
            case "call_outgoing": return "تماس خروجی";
            case "call_ended": return "تماس تمام شد";
            case "notification_posted": return "اعلان آمد";
            case "app_launched": return "برنامه اجرا شد";
            case "bluetooth_connected": return "دستگاه بلوتوث وصل شد";
            case "bluetooth_disconnected": return "دستگاه بلوتوث جدا شد";
            case "headset_plugged": return "هدفون وصل شد";
            case "headset_unplugged": return "هدفون جدا شد";
            case "shake": return "دستگاه تکان خورد";
            case "light_above": return "نور بیشتر از لوکس";
            case "light_below": return "نور کمتر از لوکس";
            case "proximity_near": return "نزدیکی: نزدیک";
            case "proximity_far": return "نزدیکی: دور";
            case "location_enter": return "ورود به شعاع مکانی";
            case "location_exit": return "خروج از شعاع مکانی";
            case "calendar_soon": return "رویداد تقویم نزدیک است";
            case "nfc_tag": return "برچسب NFC خوانده شد";
            case "airplane_on": return "حالت پرواز روشن شد";
            case "airplane_off": return "حالت پرواز خاموش شد";
            case "device_boot": return "دستگاه روشن شد";
            case "interval": return "هر چند دقیقه";
            case "sunrise": return "طلوع خورشید";
            case "sunset": return "غروب خورشید";
            case "webhook": return "درخواست وب‌هوک رسید";
            case "file_changed": return "فایل تغییر کرد";
            case "widget_tapped": return "ویجت زده شد";
            case "tile_tapped": return "کاشی تنظیمات سریع زده شد";
            case "floating_button": return "دکمه شناور زده شد";
            case "battery_temp_above": return "دمای باتری بیشتر از درجه";
            case "battery_temp_below": return "دمای باتری کمتر از درجه";
            case "battery_saver_on": return "صرفه‌جویی باتری روشن شد";
            case "battery_saver_off": return "صرفه‌جویی باتری خاموش شد";
            case "device_unlocked": return "دستگاه باز شد";
            case "app_installed": return "برنامه نصب شد";
            case "app_removed": return "برنامه حذف شد";
            case "app_updated": return "برنامه به‌روز شد";
            case "nfc_on": return "NFC روشن شد";
            case "nfc_off": return "NFC خاموش شد";
            case "gps_on": return "مکان‌یابی (GPS) روشن شد";
            case "gps_off": return "مکان‌یابی (GPS) خاموش شد";
            case "usb_connected": return "USB وصل شد";
            case "usb_disconnected": return "USB جدا شد";
            case "dark_theme_on": return "تم تیره روشن شد";
            case "dark_theme_off": return "تم تیره خاموش شد";
            case "auto_rotate_on": return "چرخش خودکار روشن شد";
            case "auto_rotate_off": return "چرخش خودکار خاموش شد";
            case "ringer_silent": return "حالت زنگ: بی‌صدا شد";
            case "ringer_vibrate": return "حالت زنگ: لرزش شد";
            case "ringer_normal": return "حالت زنگ: عادی شد";
            case "dock_connected": return "داک وصل شد";
            case "dock_disconnected": return "داک جدا شد";
            case "mobile_data_on": return "داده همراه روشن شد";
            case "mobile_data_off": return "داده همراه خاموش شد";
            case "vpn_on": return "VPN وصل شد";
            case "vpn_off": return "VPN قطع شد";
            case "flip_face_up": return "دستگاه رو به بالا برگشت";
            case "flip_face_down": return "دستگاه رو به پایین برگشت";
            case "orientation_portrait": return "جهت صفحه عمودی شد";
            case "orientation_landscape": return "جهت صفحه افقی شد";
            case "sensor_threshold": return "حسگر به آستانه رسید";
            case "photo_taken": return "عکس گرفته شد";
            case "torch_on": return "چراغ‌قوه روشن شد";
            case "torch_off": return "چراغ‌قوه خاموش شد";
            case "variable_changed": return "متغیر تغییر کرد";
            case "macro_finished": return "ماکرو تمام شد";
            case "macro_error": return "خطای ماکرو رخ داد";
            case "intent_received": return "اینتنت رسید";
            case "clipboard_changed": return "کلیپ‌بورد تغییر کرد";
            case "call_active": return "تماس فعال شد";
            case "call_missed": return "تماس از دست رفت";
            case "data_on": return "اتصال داده روشن شد";
            case "data_off": return "اتصال داده قطع شد";
            case "ringer_not_silent": return "حالت زنگ از بی‌صدا خارج شد";
            case "battery_temp_changed": return "دمای باتری تغییر کرد";
            default: {
                String v6 = V6.labelFa(0, t);
                if (v6 != null) return v6;
                String v5 = V5.labelFa(0, t);
                return v5 != null ? v5 : Macro.triggerLabel(t);
            }
        }
    }

    private String actionLabel(String a) {
        if (!fa) return Macro.actionLabel(a);
        switch (a) {
            case "toast": return "نمایش پیام";
            case "vibrate": return "لرزش";
            case "flashlight": return "چراغ‌قوه روشن/خاموش";
            case "open_app": return "باز کردن برنامه";
            case "open_activity": return "باز کردن اکتیویتی برنامه";
            case "open_url": return "باز کردن نشانی وب";
            case "http_get": return "درخواست HTTP GET";
            case "http_request": return "درخواست HTTP (POST/PUT/...)";
            case "shell": return "دستور شل";
            case "python": return "اسکریپت پایتون";
            case "volume": return "تنظیم صدای رسانه (درصد)";
            case "notification": return "اعلان";
            case "wait": return "صبر (ثانیه)";
            case "clipboard": return "کپی در کلیپ‌بورد";
            case "clipboard_get": return "کلیپ‌بورد به متغیر";
            case "tts": return "خواندن متن با صدا";
            case "send_sms": return "ارسال پیامک";
            case "make_call": return "برقراری تماس";
            case "wifi_toggle": return "وای‌فای روشن/خاموش";
            case "bluetooth_toggle": return "بلوتوث روشن/خاموش";
            case "brightness": return "روشنایی صفحه (درصد)";
            case "screen_timeout": return "زمان خاموشی صفحه";
            case "lock_screen": return "قفل صفحه";
            case "screenshot": return "اسکرین‌شات";
            case "ui_click": return "کلیک روی عنصر رابط کاربری";
            case "ui_set_text": return "پر کردن فیلد متنی";
            case "ui_paste": return "چسباندن در فیلد";
            case "global_action": return "عمل سراسری (برگشت/خانه/...)";
            case "set_wallpaper": return "تنظیم پس‌زمینه";
            case "record_audio": return "ضبط صدا";
            case "take_photo": return "گرفتن عکس (برنامه دوربین)";
            case "email": return "نوشتن ایمیل";
            case "calendar_add": return "افزودن رویداد تقویم";
            case "contacts_lookup": return "جستجوی مخاطب";
            case "file_write": return "نوشتن فایل";
            case "file_read": return "خواندن فایل به متغیر";
            case "file_delete": return "حذف فایل";
            case "file_copy": return "کپی فایل";
            case "zip": return "فشرده‌سازی فایل/پوشه";
            case "unzip": return "باز کردن آرشیو";
            case "json_parse": return "خواندن مسیر JSON";
            case "regex_replace": return "جایگزینی با regex";
            case "math": return "عبارت ریاضی";
            case "datetime_format": return "تاریخ/زمان به متغیر";
            case "random": return "مقدار تصادفی به متغیر";
            case "play_sound": return "پخش صدا";
            case "media_control": return "پخش/مکث/بعدی/قبلی رسانه";
            case "dnd": return "مزاحم نشوید روشن/خاموش";
            case "set_var": return "تنظیم متغیر";
            case "dialog": return "نمایش گفتگو (تأیید/لغو)";
            case "repeat_previous": return "تکرار اکشن قبلی";
            case "if_condition": return "اگر شرط برقرار نبود، بعدی را رد کن";
            case "stop_macro": return "توقف ماکرو";
            case "run_macro": return "اجرای ماکروی دیگر";
            case "enable_macro": return "روشن کردن ماکرو";
            case "disable_macro": return "خاموش کردن ماکرو";
            case "if": return "اگر (شروع شرط)";
            case "else": return "وگرنه";
            case "endif": return "پایان اگر";
            case "loop": return "حلقه (شروع تکرار)";
            case "end_loop": return "پایان حلقه";
            case "break_loop": return "خروج از حلقه";
            case "continue_loop": return "ادامه حلقه";
            case "run_block": return "اجرای بلوک اکشن";
            case "var_op": return "عملیات روی متغیر";
            case "scene_dialog": return "گفتگوی صحنه";
            case "floating_button": return "دکمه شناور";
            case "say_time": return "خواندن ساعت با صدا";
            case "voice_input": return "ورودی صوتی به متغیر";
            case "forward_sms": return "بازارسال پیامک";
            case "speakerphone": return "بلندگوی تماس روشن/خاموش";
            case "mute_mic": return "بی‌صدا کردن میکروفون";
            case "open_call_log": return "باز کردن سابقه تماس‌ها";
            case "clear_variables": return "پاک کردن متغیرها";
            case "delete_var": return "حذف متغیر";
            case "enable_category": return "روشن کردن دسته";
            case "disable_category": return "خاموش کردن دسته";
            case "auto_rotate": return "چرخش خودکار روشن/خاموش";
            case "auto_sync": return "همگام‌سازی خودکار روشن/خاموش";
            case "screen_wake": return "بیدار کردن صفحه";
            case "dim_screen": return "کم‌نور کردن صفحه";
            case "expand_notifications": return "باز کردن پنل اعلان‌ها";
            case "key_event": return "رویداد کلید";
            case "read_screen": return "خواندن متن صفحه به متغیر";
            case "check_text_screen": return "بررسی متن روی صفحه";
            case "notification_clear": return "پاک کردن اعلان‌ها";
            case "notification_dismiss": return "بستن اعلان";
            case "get_notifications": return "گرفتن اعلان‌ها به متغیر";
            case "floating_text": return "متن شناور";
            case "hide_floating": return "پنهان کردن شناور";
            case "kill_background": return "بستن برنامه‌های پس‌زمینه";
            case "app_notification_settings": return "اعلان برنامه روشن/خاموش یا تنظیمات";
            case "installed_apps": return "برنامه‌های نصب‌شده به متغیر";
            case "send_intent": return "ارسال اینتنت";
            case "share_text": return "اشتراک‌گذاری متن";
            case "open_last_photo": return "باز کردن آخرین عکس";
            case "biometric_auth": return "احراز هویت بیومتریک";
            case "set_alarm": return "تنظیم زنگ ساعت";
            case "stopwatch": return "کرنومتر";
            case "sync_now": return "همگام‌سازی اکنون";
            case "set_ringtone": return "تنظیم زنگ تماس";
            case "tile_state": return "وضعیت کاشی تنظیمات سریع";
            case "widget_refresh": return "تازه‌سازی ویجت";
            case "connectivity_check": return "بررسی اتصال به متغیر";
            case "wifi_scan": return "اسکن وای‌فای به متغیر";
            case "data_used": return "حجم داده مصرفی به متغیر";
            case "sensor_read": return "خواندن حسگر به متغیر";
            case "sound_level": return "سطح صدای محیط به متغیر";
            case "force_location": return "دریافت اجباری مکان به متغیر";
            case "encrypt_text": return "رمزگذاری متن به متغیر";
            case "decrypt_text": return "رمزگشایی متن به متغیر";
            case "javascript": return "جاوااسکریپت";
            case "udp_send": return "ارسال UDP";
            case "mqtt_publish": return "انتشار MQTT";
            case "home_assistant": return "هوم اسیستنت";
            case "contact_via_app": return "تماس با مخاطب از راه برنامه";
            case "termux_command": return "دستور ترموکس";
            case "root_shell": return "شل روت";
            case "shizuku_shell": return "شل شیزوکو";
            case "privileged_shell": return "شل ممتاز (Shizuku/روت)";
            case "plugin_action": return "اکشن افزونه (Locale/Tasker)";
            case "create_shortcut": return "ساخت میانبر";
            case "record_video": return "ضبط ویدیو";
            case "get_calendar": return "رویدادهای تقویم به متغیر";
            case "ringer_mode": return "تنظیم حالت زنگ";
            case "qr_generate": return "ساخت کد QR";
            case "notification_click": return "کلیک روی اعلان";
            case "silent_vibrate": return "لرزش در حالت بی‌صدا";
            default: {
                String v6 = V6.labelFa(1, a);
                if (v6 != null) return v6;
                String v5 = V5.labelFa(1, a);
                return v5 != null ? v5 : Macro.actionLabel(a);
            }
        }
    }

    private String constraintLabel(String c) {
        if (!fa) return Macro.constraintLabel(c);
        switch (c) {
            case "time_range": return "ساعت بین";
            case "battery_gte": return "باتری دست‌کم درصد";
            case "battery_lte": return "باتری حداکثر درصد";
            case "wifi_connected": return "وای‌فای وصل است";
            case "wifi_disconnected": return "وای‌فای وصل نیست";
            case "screen_on": return "صفحه روشن است";
            case "screen_off": return "صفحه خاموش است";
            case "charging": return "در حال شارژ";
            case "not_charging": return "در حال شارژ نیست";
            case "var_compare": return "مقایسه متغیر";
            case "day_of_week": return "روز هفته";
            case "plugin_condition": return "شرط افزونه (Locale/Tasker)";
            case "shizuku_state": return "وضعیت Shizuku";
            case "wear_connected": return "ساعت متصل است";
            case "device_locked": return "دستگاه قفل است";
            case "device_unlocked": return "دستگاه باز است";
            case "bt_connected": return "بلوتوث وصل است";
            case "headphones_connected": return "هدفون وصل است";
            case "airplane_mode": return "حالت پرواز روشن است";
            case "mobile_data": return "داده همراه روشن است";
            case "roaming": return "رومینگ فعال است";
            case "vpn_active": return "VPN فعال است";
            case "nfc_on": return "NFC روشن است";
            case "gps_on": return "مکان‌یابی (GPS) روشن است";
            case "app_installed": return "برنامه نصب است";
            case "app_enabled": return "برنامه فعال است";
            case "in_call": return "در حال تماس";
            case "music_active": return "موسیقی در حال پخش است";
            case "volume_gte": return "صدا دست‌کم درصد";
            case "volume_lte": return "صدا حداکثر درصد";
            case "brightness_gte": return "روشنایی دست‌کم درصد";
            case "brightness_lte": return "روشنایی حداکثر درصد";
            case "dnd_on": return "مزاحم نشوید روشن است";
            case "dark_theme": return "تم تیره روشن است";
            case "auto_rotate": return "چرخش خودکار روشن است";
            case "torch_on": return "چراغ‌قوه روشن است";
            case "battery_temp_gte": return "دمای باتری دست‌کم درجه";
            case "battery_saver": return "صرفه‌جویی باتری روشن است";
            case "compare_value": return "مقایسه مقدار";
            case "foreground_app": return "برنامه پیش‌زمینه";
            case "calendar_busy": return "تقویم مشغول است";
            case "time_since_boot_gte": return "زمان از روشن‌شدن دست‌کم";
            case "macro_enabled": return "ماکرو روشن است";
            case "system_setting": return "تنظیم سیستم";
            case "accessibility_on": return "دسترس‌پذیری روشن است";
            case "day_of_month": return "روز ماه";
            case "month": return "ماه";
            case "daytime": return "روز یا شب";
            case "ssid_match": return "نام وای‌فای (SSID) مطابقت دارد";
            case "ip_match": return "نشانی IP مطابقت دارد";
            case "bt_disconnected": return "بلوتوث وصل نیست";
            case "headphones_disconnected": return "هدفون وصل نیست";
            case "airplane_off": return "حالت پرواز خاموش است";
            case "mobile_data_off": return "داده همراه خاموش است";
            case "data_available": return "اتصال داده در دسترس است";
            case "data_unavailable": return "اتصال داده وجود ندارد";
            case "not_roaming": return "رومینگ فعال نیست";
            case "roaming_setting": return "تنظیم رومینگ داده روشن است";
            case "roaming_setting_off": return "تنظیم رومینگ داده خاموش است";
            case "vpn_inactive": return "VPN فعال نیست";
            case "nfc_off": return "NFC خاموش است";
            case "gps_off": return "مکان‌یابی (GPS) خاموش است";
            case "app_not_installed": return "برنامه نصب نیست";
            case "app_disabled": return "برنامه غیرفعال است";
            case "not_in_call": return "در حال تماس نیست";
            case "music_inactive": return "موسیقی در حال پخش نیست";
            case "volume_eq": return "صدای رسانه برابر درصد است";
            case "brightness_eq": return "روشنایی برابر درصد است";
            case "auto_brightness": return "روشنایی خودکار روشن است";
            case "dnd_off": return "مزاحم نشوید خاموش است";
            case "light_theme": return "تم روشن فعال است";
            case "auto_rotate_off": return "چرخش خودکار خاموش است";
            case "torch_off": return "چراغ‌قوه خاموش است";
            case "battery_temp_lte": return "دمای باتری حداکثر درجه است";
            case "battery_temp_eq": return "دمای باتری برابر درجه است";
            case "battery_saver_off": return "صرفه‌جویی باتری خاموش است";
            case "calendar_free": return "اکنون رویداد تقویمی نیست";
            case "time_since_boot_lte": return "زمان از روشن‌شدن حداکثر دقیقه است";
            case "macro_disabled": return "ماکرو خاموش است";
            case "accessibility_off": return "سرویس دسترس‌پذیری خاموش است";
            case "ringer_mode_is": return "حالت زنگ برابر است";
            default: {
                String v6 = V6.labelFa(2, c);
                if (v6 != null) return v6;
                String v5 = V5.labelFa(2, c);
                return v5 != null ? v5 : Macro.constraintLabel(c);
            }
        }
    }

    // ================= Variables =================

    private void showVariables() {
        content.addView(card(s(R.string.variables_help_title),
                s(R.string.variables_help_body)));
        Map<String, String> vars = Vars.all(this);
        if (vars.isEmpty())
            content.addView(card(s(R.string.no_variables_title),
                    s(R.string.no_variables_body)));
        for (Map.Entry<String, String> e : vars.entrySet()) {
            LinearLayout c = cardLayout();
            c.addView(text("{" + e.getKey() + "}", 16, TEXT, true));
            c.addView(text(e.getValue(), 14, MUTED, false));
            Ui.ButtonBar row = new Ui.ButtonBar(this);
            row.addView(smallButton(s(R.string.action_edit),
                    v -> variableDialog(e.getKey(), e.getValue())));
            row.addView(smallButton(s(R.string.action_delete), v -> {
                Vars.remove(this, e.getKey());
                showTab();
            }));
            c.addView(row);
            content.addView(c);
        }
        content.addView(actionButton(s(R.string.add_variable),
                v -> variableDialog("", "")));
    }

    private void variableDialog(final String name, String value) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(8));
        final EditText nameF = field(s(R.string.variable_name_hint), name);
        final EditText valueF = field(s(R.string.variable_value_hint), value);
        valueF.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        box.addView(nameF);
        box.addView(valueF);
        new AlertDialog.Builder(this)
                .setTitle(name.isEmpty() ? s(R.string.add_variable)
                        : s(R.string.edit_variable))
                .setView(box)
                .setPositiveButton(s(R.string.ok), (d, w) -> {
                    String n = nameF.getText().toString().trim()
                            .replaceAll("[^A-Za-z0-9_]", "_");
                    if (n.isEmpty()) {
                        toast(s(R.string.variable_name_empty));
                        return;
                    }
                    if (!name.isEmpty() && !name.equals(n))
                        Vars.remove(this, name);
                    Vars.set(this, n, valueF.getText().toString());
                    showTab();
                })
                .setNegativeButton(s(R.string.cancel), null)
                .show();
    }

    // ================= Log =================

    private void showLog() {
        content.addView(section(s(R.string.log_title)));
        List<LogStore.Entry> entries = LogStore.list(this);
        if (entries.isEmpty())
            content.addView(card(s(R.string.log_empty_title),
                    s(R.string.log_empty_body)));
        SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm:ss",
                Locale.US);
        for (LogStore.Entry e : entries) {
            LinearLayout c = cardLayout();
            c.addView(text(fmt.format(new Date(e.time)) + "  " + e.macro
                    + "  (" + triggerLabel(e.trigger) + ")",
                    14, TEXT, true));
            c.addView(text(e.result, 13, MUTED, false));
            content.addView(c);
        }
        if (!entries.isEmpty())
            content.addView(actionButton(s(R.string.clear_log), v -> {
                LogStore.clear(this);
                showTab();
            }));
    }

    // ================= Templates (local catalog, assets/templates.json) =================

    /** Bundled catalog (68 templates); hardcoded starters only as a
     *  fallback if the asset is somehow missing from the APK. */
    private List<TemplatesData.TemplateEntry> templateCatalog() {
        List<TemplatesData.TemplateEntry> entries = TemplatesData.load(this);
        if (!entries.isEmpty()) return entries;
        List<TemplatesData.TemplateEntry> fallback = new ArrayList<>();
        String[][] starters = {
                {"Low battery warning", "battery_low", "20", "Alerts",
                        "notification", "Battery is low: {battery}%"},
                {"Morning greeting", "time", "08:00", "Daily",
                        "notification", "Good morning! {date}"},
                {"Shake flashlight", "shake", "18", "Tools",
                        "flashlight", ""}};
        for (String[] st : starters) {
            try {
                JSONObject macro = new JSONObject();
                macro.put("name", st[0]);
                macro.put("category", st[3]);
                macro.put("trigger", st[1]);
                macro.put("triggerParam", st[2]);
                macro.put("enabled", false);
                macro.put("kind", "macro");
                org.json.JSONArray acts = new org.json.JSONArray();
                JSONObject a = new JSONObject();
                a.put("type", st[4]); a.put("param", st[5]); a.put("param2", "");
                acts.put(a);
                macro.put("actions", acts);
                macro.put("constraints", new org.json.JSONArray());
                fallback.add(new TemplatesData.TemplateEntry(
                        st[0], st[0], st[3], "", "", new ArrayList<String>(),
                        macro));
            } catch (Exception ignored) {}
        }
        return fallback;
    }

    private void showTemplates() {
        List<TemplatesData.TemplateEntry> catalog = templateCatalog();
        content.addView(text(s(R.string.templates_subtitle) + " ("
                + catalog.size() + ")", 13, MUTED, false));
        searchField = field(s(R.string.search_templates_hint),
                templateSearch);
        content.addView(searchField);
        content.addView(categoryChips(TemplatesData.categories(catalog),
                templateCategoryFilter, picked -> {
                    templateCategoryFilter = picked;
                    showTab();
                }));
        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(listBox);
        searchField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a,
                                                    int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a,
                                                int b, int c) {
                templateSearch = s.toString();
                refreshTemplateList(listBox);
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        refreshTemplateList(listBox);
    }

    private void refreshTemplateList(LinearLayout listBox) {
        listBox.removeAllViews();
        List<TemplatesData.TemplateEntry> shown = TemplatesData.filter(
                templateCatalog(), templateCategoryFilter, templateSearch);
        for (final TemplatesData.TemplateEntry t : shown) {
            int color = categoryColor(t.category, t.name);
            LinearLayout outer = new LinearLayout(this);
            outer.setOrientation(LinearLayout.HORIZONTAL);
            outer.setBackground(rounded(CARD, 16, 0));
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            olp.setMargins(0, dp(4), 0, dp(4));
            outer.setLayoutParams(olp);
            View stripe = new View(this);
            stripe.setBackground(rounded(color, 16, 0));
            outer.addView(stripe, new LinearLayout.LayoutParams(
                    dp(6), ViewGroup.LayoutParams.MATCH_PARENT));
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(14), dp(12), dp(14), dp(12));
            outer.addView(body, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            int iconRes = t.iconResId(this);
            if (iconRes != 0) {
                ImageView iv = new ImageView(this);
                iv.setImageResource(iconRes);
                iv.setColorFilter(color);
                head.addView(iv, new LinearLayout.LayoutParams(
                        dp(30), dp(30)));
            } else {
                head.addView(initialBadge(t.name, color));
            }
            LinearLayout headText = new LinearLayout(this);
            headText.setOrientation(LinearLayout.VERTICAL);
            headText.addView(Ui.ellipsize(
                    text(t.name, 16, TEXT, true), 2));
            headText.addView(Ui.ellipsize(
                    text(t.category, 12, color, true), 1));
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            hlp.setMarginStart(dp(12));
            head.addView(headText, hlp);
            body.addView(head);
            if (!t.description.isEmpty()) {
                TextView desc = text(t.description, 14, MUTED, false);
                desc.setPadding(0, dp(8), 0, dp(2));
                body.addView(desc);
            }
            StringBuilder sb = new StringBuilder(triggerLabel(t.trigger()));
            if (!t.triggerParam().isEmpty())
                sb.append(" (").append(t.triggerParam()).append(")");
            sb.append("  ->  ");
            List<String> acts = t.actionTypes();
            for (int i = 0; i < acts.size(); i++) {
                if (i > 0) sb.append(" -> ");
                sb.append(actionLabel(acts.get(i)));
            }
            TextView sum = text(sb.toString(), 13, MUTED, false);
            sum.setPadding(0, dp(4), 0, dp(2));
            body.addView(sum);
            if (!t.needs.isEmpty()) {
                StringBuilder nb = new StringBuilder(
                        t("Needs: ", "نیازها: "));
                for (int i = 0; i < t.needs.size(); i++) {
                    if (i > 0) nb.append(", ");
                    nb.append(t.needs.get(i));
                }
                body.addView(text(nb.toString(), 12, MUTED, false));
            }
            Ui.ButtonBar row = new Ui.ButtonBar(this);
            row.addView(smallButton(s(R.string.action_add_macro), v -> {
                // Added disabled: review/edit placeholders before enabling.
                Store.add(this, t.toMacro());
                Engine.scheduleAlarms(this);
                MonitorService.start(this);
                toast(getString(R.string.added_macro, t.name));
            }));
            row.addView(smallButton(s(R.string.use_and_edit), v -> {
                editing = t.toMacro();
                go("editor");
            }));
            body.addView(row);
            listBox.addView(outer);
        }
        if (shown.isEmpty())
            listBox.addView(card(s(R.string.no_macros_title),
                    s(R.string.no_results_body)));
    }

    // ================= Action blocks =================
    // Blocks are Macro records with kind="block" in Store (engine model):
    // no trigger, invoked by the run_block action by name/id, with
    // blockInputs/blockOutputs variable names. This screen is UI over
    // that model; blocks are excluded from the macro list/counts above.

    private Macro editingBlockMacro;
    private EditText blockInputsField, blockOutputsField;

    private List<Macro> loadBlocks() {
        List<Macro> out = new ArrayList<>();
        for (Macro m : Store.load(this))
            if ("block".equals(m.kind)) out.add(m);
        return out;
    }

    private void newBlock() {
        editingBlockMacro = new Macro();
        editingBlockMacro.kind = "block";
        editingBlockMacro.name = "";
        editingBlockMacro.actions.clear();
        go("blockEditor");
    }

    private void captureBlockName() {
        if (editingBlockMacro == null
                || !"blockEditor".equals(currentTab))
            return;
        if (blockNameField != null)
            editingBlockMacro.name = blockNameField.getText().toString();
        if (blockInputsField != null)
            editingBlockMacro.blockInputs =
                    blockInputsField.getText().toString().trim();
        if (blockOutputsField != null)
            editingBlockMacro.blockOutputs =
                    blockOutputsField.getText().toString().trim();
    }

    private void showBlocks() {
        content.addView(text(s(R.string.blocks_desc), 13, MUTED, false));
        List<Macro> blocks = loadBlocks();
        if (blocks.isEmpty())
            content.addView(card(s(R.string.blocks_empty_title),
                    s(R.string.blocks_empty_body)));
        for (final Macro block : blocks) {
            LinearLayout c = cardLayout();
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.addView(initialBadge(block.name,
                    categoryColor("", block.name)));
            LinearLayout headText = new LinearLayout(this);
            headText.setOrientation(LinearLayout.VERTICAL);
            headText.addView(text(block.name, 16, TEXT, true));
            headText.addView(text(getString(R.string.block_actions_count,
                    block.actions.size()), 12, MUTED, false));
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            hlp.setMarginStart(dp(12));
            head.addView(headText, hlp);
            c.addView(head);
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < block.actions.size(); j++) {
                if (j > 0) sb.append(" -> ");
                sb.append(actionLabel(block.actions.get(j).type));
            }
            if (sb.length() > 0)
                c.addView(text(sb.toString(), 13, MUTED, false));
            if (block.blockInputs != null
                    && !block.blockInputs.trim().isEmpty())
                c.addView(text("in: " + block.blockInputs, 12, MUTED,
                        false));
            if (block.blockOutputs != null
                    && !block.blockOutputs.trim().isEmpty())
                c.addView(text("out: " + block.blockOutputs, 12, MUTED,
                        false));
            Ui.ButtonBar row = new Ui.ButtonBar(this);
            row.addView(smallButton(s(R.string.run_block), v -> {
                Engine.execute(this, block);
                toast(getString(R.string.running_macro, block.name));
            }));
            row.addView(smallButton(s(R.string.use_in_macro), v -> {
                Macro m = new Macro();
                m.name = block.name;
                m.actions.clear();
                for (Macro.ActionItem a : block.actions)
                    m.actions.add(new Macro.ActionItem(
                            a.type, a.param, a.param2));
                editing = m;
                go("editor");
            }));
            row.addView(smallButton(s(R.string.action_edit), v -> {
                // Edit a copy so Cancel leaves the stored block untouched.
                editingBlockMacro = Macro.fromJson(block.toJson());
                go("blockEditor");
            }));
            row.addView(smallButton(s(R.string.action_copy), v -> {
                Macro copy = Macro.fromJson(block.toJson());
                copy.id = UUID.randomUUID().toString();
                copy.name = block.name + s(R.string.copy_suffix);
                Store.add(this, copy);
                showTab();
            }));
            row.addView(smallButton(s(R.string.action_delete), v ->
                    new AlertDialog.Builder(this)
                            .setTitle(s(R.string.delete_block_title))
                            .setMessage(getString(
                                    R.string.delete_confirm_body,
                                    block.name))
                            .setPositiveButton(s(R.string.action_delete),
                                    (d, w) -> {
                                        Store.delete(this, block.id);
                                        showTab();
                                    })
                            .setNegativeButton(s(R.string.cancel), null)
                            .show()));
            c.addView(row);
            content.addView(c);
        }
        content.addView(actionButton(s(R.string.new_block),
                v -> newBlock()));
    }

    private void showBlockEditor() {
        if (editingBlockMacro == null) {
            newBlock();
            return;
        }
        blockNameField = field(s(R.string.block_name_hint),
                editingBlockMacro.name);
        content.addView(blockNameField);
        blockInputsField = field(s(R.string.block_inputs_hint),
                editingBlockMacro.blockInputs);
        content.addView(blockInputsField);
        blockOutputsField = field(s(R.string.block_outputs_hint),
                editingBlockMacro.blockOutputs);
        content.addView(blockOutputsField);
        content.addView(sectionHeader(1, ACCENT, s(R.string.section_actions),
                s(R.string.section_actions_sub)));
        addActionCards(editingBlockMacro.actions, () -> showTab());
        content.addView(actionButton(s(R.string.add_action), v -> {
            captureBlockName();
            pickCategorized(s(R.string.choose_action), Macro.ACTIONS, 1,
                    key -> {
                        Macro.ActionItem a =
                                new Macro.ActionItem(key, "", "");
                        editingBlockMacro.actions.add(a);
                        editActionDialog(a, () -> showTab());
                    });
        }));
        content.addView(actionButton(s(R.string.save_block), v -> {
            captureBlockName();
            editingBlockMacro.name = editingBlockMacro.name.trim();
            if (editingBlockMacro.name.isEmpty())
                editingBlockMacro.name = s(R.string.untitled_block);
            editingBlockMacro.kind = "block";
            editingBlockMacro.syncLegacy();
            Store.update(this, editingBlockMacro);
            editingBlockMacro = null;
            go("blocks");
            toast(s(R.string.saved));
        }));
        content.addView(actionButton(s(R.string.cancel), v -> {
            editingBlockMacro = null;
            go("blocks");
        }));
    }

    // ================= Import / Export =================

    private void showImportExport() {
        content.addView(text(s(R.string.import_export_desc), 13, MUTED,
                false));
        content.addView(section(s(R.string.import_title)));
        content.addView(actionButton(s(R.string.import_file), v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            try {
                startActivityForResult(i, REQ_IMPORT);
            } catch (Exception e) {
                toast(s(R.string.no_file_picker));
            }
        }));
        content.addView(actionButton(s(R.string.import_paste), v -> {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(16), dp(8), dp(16), dp(8));
            final EditText paste = field(s(R.string.import_paste_hint), "");
            paste.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            paste.setMinLines(6);
            box.addView(paste);
            new AlertDialog.Builder(this)
                    .setTitle(s(R.string.import_paste))
                    .setView(box)
                    .setPositiveButton(s(R.string.import_title), (d, w) ->
                            importMacroJson(paste.getText().toString()))
                    .setNegativeButton(s(R.string.cancel), null)
                    .show();
        }));
        content.addView(section(s(R.string.export_title)));
        content.addView(card(s(R.string.export_title),
                getString(R.string.export_summary, Store.load(this).size(),
                        Vars.all(this).size())));
        content.addView(actionButton(s(R.string.export_file), v -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE, "mdauto-export.json");
            try {
                startActivityForResult(i, REQ_EXPORT);
            } catch (Exception e) {
                toast(s(R.string.no_file_picker));
            }
        }));
        content.addView(actionButton(s(R.string.export_share), v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_SUBJECT,
                    s(R.string.share_export_subject));
            i.putExtra(Intent.EXTRA_TEXT, Store.exportJson(this));
            try {
                startActivity(Intent.createChooser(i,
                        s(R.string.export_share)));
            } catch (Exception e) {
                toast(s(R.string.no_file_picker));
            }
        }));
        content.addView(actionButton(s(R.string.export_download), v -> {
            try {
                File f = new File(Engine.downloadDir(this),
                        "mdauto-export.json");
                try (FileOutputStream out = new FileOutputStream(f)) {
                    out.write(Store.exportJson(this)
                            .getBytes(StandardCharsets.UTF_8));
                }
                toast(getString(R.string.exported_count,
                        Store.load(this).size()) + ": "
                        + f.getAbsolutePath());
            } catch (Exception e) {
                toast(getString(R.string.export_failed,
                        String.valueOf(e.getMessage())));
            }
        }));
    }

    /**
     * INTEGRATION HOOK: import macro JSON text.
     * If com.mdauto.Importer exists with a public static
     * importFromJson(Context, String) method, it is called reflectively
     * (no compile-time dependency, so this file builds before/after that
     * class lands). Its result object is read defensively: numeric counts
     * and detail lines are pulled from common field/method names
     * (macrosImported/imported/count/... and details/messages/warnings/
     * errors/report), falling back to toString(). Without Importer, the
     * built-in Store.importJson handles MDAuto's own export format.
     */
    private void importMacroJson(String text) {
        if (text == null || text.trim().isEmpty()) {
            toast(getString(R.string.import_failed,
                    s(R.string.import_not_valid)));
            return;
        }
        // v13: parse/import off the UI thread (large backups).
        toast(t("Importing...", "در حال وارد کردن..."));
        new Thread(() -> {
            Object[] holder = new Object[1];
            String[] error = new String[1];
            importMacroJsonSync(text, holder, error);
            runOnUiThread(() -> {
                if (error[0] != null) {
                    showImportReport(getString(R.string.import_failed,
                            error[0]));
                    return;
                }
                Object result = holder[0];
                if (result == null) {
                    int count = Store.importJson(this, text);
                    if (count < 0) {
                        showImportReport(getString(
                                R.string.import_failed,
                                s(R.string.import_not_valid)));
                        return;
                    }
                    afterImport();
                    showImportReport(getString(
                            R.string.imported_count, count));
                    return;
                }
                afterImport();
                showImportReport(describeImportResult(result));
                Object imported = readMember(result, "macros");
                if (imported instanceof java.util.List) {
                    @SuppressWarnings("unchecked")
                    java.util.List<Macro> list =
                            (java.util.List<Macro>) imported;
                    content.post(() -> V11.showImportChecklist(
                            this, list));
                }
            });
        }, "mdauto-import").start();
    }

    private void importMacroJsonSync(String text, Object[] holder,
            String[] error) {
        Object result = null;
        boolean importerPresent = false;
        try {
            Class<?> importer = Class.forName("com.mdauto.Importer");
            Method m = importer.getMethod("importFromJson",
                    Context.class, String.class);
            importerPresent = true;
            result = m.invoke(null, this, text);
        } catch (ClassNotFoundException | NoSuchMethodException e) {
            importerPresent = false;
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            error[0] = String.valueOf(cause.getMessage());
            return;
        }
        holder[0] = importerPresent ? result : null;
    }

    private void afterImport() {
        Engine.scheduleAlarms(this);
        MonitorService.start(this);
        if ("importexport".equals(currentTab)) showTab();
    }

    private void showImportReport(String body) {
        new AlertDialog.Builder(this)
                .setTitle(s(R.string.import_report_title))
                .setMessage(body)
                .setPositiveButton(s(R.string.ok), null)
                .show();
    }

    /** Best-effort human report from an Importer result object. */
    private String describeImportResult(Object result) {
        if (result == null)
            return getString(R.string.imported_count, 0);
        if (result instanceof Number) {
            int n = ((Number) result).intValue();
            return n < 0 ? getString(R.string.import_failed,
                    s(R.string.import_not_valid))
                    : getString(R.string.imported_count, n);
        }
        if (result instanceof String) return (String) result;
        StringBuilder sb = new StringBuilder();
        Object summary = readMember(result, "summary");
        if (summary instanceof String
                && !((String) summary).trim().isEmpty())
            sb.append(summary).append("\n");
        Object error = readMember(result, "error");
        if (error instanceof String && summary == null)
            sb.append(getString(R.string.import_failed, (String) error))
                    .append("\n");
        String[] countNames = summary != null ? new String[0]
                : new String[]{"macrosImported", "importedMacros",
                "imported", "count", "macroCount", "triggersConverted",
                "actionsConverted", "constraintsConverted",
                "variablesImported", "actionBlocksImported",
                "placeholders", "skipped", "failed"};
        for (String name : countNames) {
            Object v = readMember(result, name);
            if (v instanceof Number)
                sb.append(name).append(": ").append(v).append("\n");
        }
        String[] detailNames = {"details", "messages", "warnings",
                "errors", "report", "notes"};
        for (String name : detailNames) {
            Object v = readMember(result, name);
            if (v instanceof Collection) {
                for (Object item : (Collection<?>) v)
                    sb.append(item).append("\n");
            } else if (v instanceof String
                    && !((String) v).trim().isEmpty()) {
                sb.append(v).append("\n");
            }
        }
        Object success = readMember(result, "success");
        if (Boolean.FALSE.equals(success) && sb.length() == 0)
            sb.append(getString(R.string.import_failed,
                    s(R.string.import_not_valid)));
        if (sb.length() == 0) sb.append(String.valueOf(result));
        return sb.toString().trim();
    }

    private Object readMember(Object target, String name) {
        try {
            Field f = target.getClass().getField(name);
            return f.get(target);
        } catch (Exception ignored) {}
        String getter = "get" + Character.toUpperCase(name.charAt(0))
                + name.substring(1);
        try {
            Method m = target.getClass().getMethod(getter);
            return m.invoke(target);
        } catch (Exception ignored) {}
        try {
            Method m = target.getClass().getMethod(name);
            return m.invoke(target);
        } catch (Exception ignored) {}
        return null;
    }

    @Override protected void onActivityResult(int requestCode,
                                              int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (ConfigDialog.handlePluginResult(requestCode, resultCode, data))
            return;
        if (resultCode != RESULT_OK || data == null
                || data.getData() == null)
            return;
        Uri uri = data.getData();
        if (requestCode == REQ_BACKUP_EXPORT) {
            try (OutputStream out =
                         getContentResolver().openOutputStream(uri)) {
                out.write(SettingsExtras.exportBackup(this)
                        .getBytes(StandardCharsets.UTF_8));
                toast(t("Backup exported", "پشتیبان ذخیره شد"));
            } catch (Exception e) {
                toast(getString(R.string.export_failed,
                        String.valueOf(e.getMessage())));
            }
        } else if (requestCode == REQ_BACKUP_RESTORE) {
            try {
                StringBuilder sb = new StringBuilder();
                try (InputStream in =
                             getContentResolver().openInputStream(uri);
                     BufferedReader r = new BufferedReader(
                             new InputStreamReader(in,
                                     StandardCharsets.UTF_8))) {
                    char[] buf = new char[4096];
                    int n;
                    while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
                }
                confirmRestore(sb.toString());
            } catch (Exception e) {
                toast(getString(R.string.import_failed,
                        String.valueOf(e.getMessage())));
            }
        } else if (requestCode == REQ_EXPORT) {
            try (OutputStream out =
                         getContentResolver().openOutputStream(uri)) {
                out.write(Store.exportJson(this)
                        .getBytes(StandardCharsets.UTF_8));
                toast(getString(R.string.exported_count,
                        Store.load(this).size()));
            } catch (Exception e) {
                toast(getString(R.string.export_failed,
                        String.valueOf(e.getMessage())));
            }
        } else if (requestCode == REQ_IMPORT) {
            // v13: read bytes (zip/gzip sniffed by Importer) with a
            // size cap, off the UI thread.
            toast(t("Importing...", "در حال وارد کردن..."));
            new Thread(() -> {
                try {
                    java.io.ByteArrayOutputStream out =
                            new java.io.ByteArrayOutputStream();
                    try (InputStream in = getContentResolver()
                            .openInputStream(uri)) {
                        byte[] buf = new byte[16384];
                        int n;
                        while (in != null && (n = in.read(buf)) > 0) {
                            out.write(buf, 0, n);
                            if (out.size() > 64 * 1024 * 1024)
                                throw new Exception(
                                        "File too large (64 MB limit)");
                        }
                    }
                    Importer.ImportResult result =
                            Importer.importFromBytes(this,
                                    out.toByteArray());
                    runOnUiThread(() -> {
                        afterImport();
                        showImportReport(
                                describeImportResult(result));
                        content.post(() ->
                                V11.showImportChecklist(
                                        this, result.macros));
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> toast(getString(
                            R.string.import_failed,
                            String.valueOf(e.getMessage()))));
                }
            }, "mdauto-import-file").start();
        }
    }

    // v11: adapter so V11 blocks render with MainActivity's own widgets.
    private V11.Ui v11Ui() {
        return new V11.Ui() {
            public View section(String title) {
                return MainActivity.this.section(title);
            }
            public View text(String str, int size, int color, boolean bold) {
                return MainActivity.this.text(str, size, color, bold);
            }
            public View button(String label, View.OnClickListener click) {
                return actionButton(label, click);
            }
            public View choice(String label, boolean selected,
                               View.OnClickListener click) {
                return languageChoice(label, selected, click);
            }
            public void add(View v) { content.addView(v); }
            public int muted() { return MUTED; }
            public void recreate() { MainActivity.this.recreate(); }
        };
    }

    // ================= Permissions centre =================

    private String[] runtimePermissions() {
        List<String> all = new ArrayList<>();
        String[] base = {
                Manifest.permission.CAMERA, Manifest.permission.SEND_SMS,
                Manifest.permission.RECEIVE_SMS, Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                "android.permission.READ_SMS",
                "android.permission.READ_CALL_LOG",
                "android.permission.READ_PHONE_NUMBERS",
                "android.permission.BODY_SENSORS",
                "android.permission.ACTIVITY_RECOGNITION"};
        for (String p : base) all.add(p);
        if (Build.VERSION.SDK_INT >= 31) {
            all.add("android.permission.BLUETOOTH_CONNECT");
            all.add("android.permission.BLUETOOTH_SCAN");
        }
        if (Build.VERSION.SDK_INT >= 33)
            all.add("android.permission.READ_MEDIA_IMAGES");
        if (Build.VERSION.SDK_INT >= 33)
            all.add("android.permission.POST_NOTIFICATIONS");
        return all.toArray(new String[0]);
    }

    private void requestBasicPermissions() {
        if (Build.VERSION.SDK_INT < 23) return;
        List<String> need = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED)
            need.add(Manifest.permission.CAMERA);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(
                "android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED)
            need.add("android.permission.POST_NOTIFICATIONS");
        if (!need.isEmpty())
            requestPermissions(need.toArray(new String[0]), 1);
    }

    private void requestAllRuntimePermissions() {
        List<String> need = new ArrayList<>();
        for (String p : runtimePermissions())
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED)
                need.add(p);
        if (need.isEmpty())
            toast(s(R.string.all_runtime_granted));
        else
            requestPermissions(need.toArray(new String[0]), 2);
    }

    private View permissionRow(int icon, String title, String desc,
                               Boolean granted, String statusText,
                               View.OnClickListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(rounded(CARD, 16, 0));
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(5), 0, dp(5));
        row.setLayoutParams(lp);
        IconView iv = new IconView(this, icon, ACCENT);
        row.addView(iv, new LinearLayout.LayoutParams(dp(26), dp(26)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(title, 16, TEXT, true));
        texts.addView(text(desc, 13, MUTED, false));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(dp(12));
        tlp.setMarginEnd(dp(10));
        row.addView(texts, tlp);
        String pillText = statusText != null ? statusText
                : s(Boolean.TRUE.equals(granted)
                        ? R.string.perm_on : R.string.perm_off);
        TextView pill = text(pillText, 12,
                Boolean.TRUE.equals(granted) ? ON_ACCENT : MUTED, true);
        pill.setPadding(dp(12), dp(5), dp(12), dp(5));
        pill.setBackground(rounded(Boolean.TRUE.equals(granted)
                ? ACCENT : CARD2, 20, 0));
        row.addView(pill);
        if (listener != null) row.setOnClickListener(listener);
        return row;
    }

    private void showPermissions() {
        content.addView(text(s(R.string.permissions_desc), 13, MUTED,
                false));
        String[] runtime = runtimePermissions();
        int grantedCount = 0;
        for (String p : runtime)
            if (checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED)
                grantedCount++;
        content.addView(permissionRow(IconView.SHIELD,
                s(R.string.perm_runtime), s(R.string.perm_runtime_desc),
                grantedCount == runtime.length,
                getString(R.string.perm_runtime_status, grantedCount,
                        runtime.length),
                v -> requestAllRuntimePermissions()));
        content.addView(actionButton(s(R.string.grant_runtime),
                v -> requestAllRuntimePermissions()));
        content.addView(actionButton(s(R.string.app_permissions_page),
                v -> openSettings(new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())))));

        content.addView(permissionRow(IconView.SLIDERS,
                s(R.string.perm_accessibility),
                s(R.string.perm_accessibility_desc),
                MDAutoAccessibilityService.isRunning(), null,
                v -> openSettings(new Intent(
                        Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        content.addView(permissionRow(IconView.BELL,
                s(R.string.perm_notification),
                s(R.string.perm_notification_desc),
                notificationAccessGranted(), null,
                v -> openSettings(new Intent(
                        "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))));
        content.addView(permissionRow(IconView.GRID,
                s(R.string.perm_usage), s(R.string.perm_usage_desc),
                usageAccessGranted(), null,
                v -> openSettings(new Intent(
                        Settings.ACTION_USAGE_ACCESS_SETTINGS))));
        content.addView(permissionRow(IconView.BLOCKS,
                s(R.string.perm_overlay), s(R.string.perm_overlay_desc),
                Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this),
                null,
                v -> openSettings(new Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())))));
        content.addView(permissionRow(IconView.GEAR,
                s(R.string.perm_write_settings),
                s(R.string.perm_write_settings_desc),
                Settings.System.canWrite(this), null,
                v -> openSettings(new Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:" + getPackageName())))));
        content.addView(permissionRow(IconView.BOLT,
                s(R.string.perm_battery_opt),
                s(R.string.perm_battery_opt_desc),
                ignoringBatteryOpt(), null,
                v -> openSettings(new Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())))));
        Boolean exactAlarm = null;
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
            exactAlarm = am != null && am.canScheduleExactAlarms();
        } else {
            exactAlarm = Boolean.TRUE;
        }
        content.addView(permissionRow(IconView.CLOCK,
                s(R.string.perm_exact_alarm),
                s(R.string.perm_exact_alarm_desc), exactAlarm, null,
                v -> {
                    if (Build.VERSION.SDK_INT >= 31)
                        openSettings(new Intent(
                                "android.settings.REQUEST_SCHEDULE_EXACT_ALARM",
                                Uri.parse("package:" + getPackageName())));
                }));
        NotificationManager nm = (NotificationManager)
                getSystemService(NOTIFICATION_SERVICE);
        content.addView(permissionRow(IconView.BELL,
                s(R.string.perm_dnd), s(R.string.perm_dnd_desc),
                nm != null && nm.isNotificationPolicyAccessGranted(), null,
                v -> openSettings(new Intent(
                        Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))));
        DevicePolicyManager dpm = (DevicePolicyManager)
                getSystemService(DEVICE_POLICY_SERVICE);
        ComponentName admin = new ComponentName(this,
                HelperActivities.AdminReceiver.class);
        content.addView(permissionRow(IconView.LOCK,
                s(R.string.perm_device_admin),
                s(R.string.perm_device_admin_desc),
                dpm != null && dpm.isAdminActive(admin), null,
                v -> {
                    Intent i = new Intent(
                            "android.app.action.ADD_DEVICE_ADMIN");
                    i.putExtra("android.app.extra.DEVICE_ADMIN", admin);
                    i.putExtra("android.app.extra.ADD_EXPLANATION",
                            s(R.string.perm_device_admin_explain));
                    openSettings(i);
                }));
        boolean bgLocation = Build.VERSION.SDK_INT < 29
                || checkSelfPermission(
                        "android.permission.ACCESS_BACKGROUND_LOCATION")
                        == PackageManager.PERMISSION_GRANTED;
        content.addView(permissionRow(IconView.GLOBE,
                s(R.string.perm_bg_location),
                s(R.string.perm_bg_location_desc), bgLocation, null,
                v -> V11.requestBgLocation(this, 8111)));
        // v11: all-files, ADB grants, Shizuku, direct battery dialog,
        // real device-admin add/status.
        V11.buildPermissionRows(this, v11Ui());
        V12Settings.buildPermissionRows(this, v11Ui());
        content.addView(actionButton(t("Shizuku status",
                "وضعیت Shizuku"),
                v -> V12Shizuku.showStatusDialog(this)));
    }

    private void openSettings(Intent i) {
        try {
            startActivity(i);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Exception ignored) {}
            toast(s(R.string.settings_page_failed));
        }
    }

    private boolean notificationAccessGranted() {
        try {
            String enabled = Settings.Secure.getString(
                    getContentResolver(), "enabled_notification_listeners");
            return enabled != null && enabled.contains(getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    private boolean usageAccessGranted() {
        try {
            AppOpsManager ops = (AppOpsManager)
                    getSystemService(APP_OPS_SERVICE);
            int mode = ops.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean ignoringBatteryOpt() {
        try {
            PowerManager pm = (PowerManager)
                    getSystemService(POWER_SERVICE);
            return Build.VERSION.SDK_INT < 23
                    || pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    // ================= Settings / About =================

    private void showSettings() {
        // Language: all 36 bundled locales.
        content.addView(section(s(R.string.settings_language)));
        String currentLang = SettingsExtras.language(this);
        List<View> langCells = new ArrayList<>();
        for (int i = 0; i < SettingsExtras.LANGUAGES.length; i++) {
            final String code = SettingsExtras.LANGUAGES[i][0];
            langCells.add(languageChoice(
                    SettingsExtras.LANGUAGES[i][1],
                    code.equals(currentLang),
                    v -> { if (!code.equals(currentLang))
                            setLanguage(code); }));
        }
        content.addView(Ui.grid(this, langCells,
                Ui.screenWidthDp(this) < 600 ? 3 : 6, false));

        // Theme: light / dark / system.
        content.addView(section(t("Theme", "تم")));
        String mode = SettingsExtras.themeMode(this);
        String[][] themes = {
                {SettingsExtras.THEME_LIGHT, t("Light", "روشن")},
                {SettingsExtras.THEME_DARK, t("Dark", "تیره")},
                {SettingsExtras.THEME_SYSTEM, t("System", "سیستم")}};
        List<View> themeCells = new ArrayList<>();
        for (String[] th : themes) {
            final String m = th[0];
            themeCells.add(languageChoice(th[1], m.equals(mode), v -> {
                if (!m.equals(SettingsExtras.themeMode(this))) {
                    SettingsExtras.setThemeMode(this, m);
                    recreate();
                }
            }));
        }
        content.addView(Ui.grid(this, themeCells, 3, false));

        // Accent colour presets.
        content.addView(section(t("Accent colour", "رنگ تأکید")));
        Ui.Flow accentRow = new Ui.Flow(this, 46);
        int currentAccent = SettingsExtras.accent(this);
        for (int i = 0; i < SettingsExtras.ACCENTS.length; i++) {
            final int color = SettingsExtras.ACCENTS[i];
            TextView swatch = text(color == currentAccent ? "✓" : "",
                    16, ON_ACCENT, true);
            swatch.setGravity(Gravity.CENTER);
            swatch.setBackground(rounded(color, 20, 0));
            swatch.setContentDescription(SettingsExtras.ACCENT_NAMES[i]);
            swatch.setOnClickListener(v -> {
                SettingsExtras.setAccent(this, color);
                recreate();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(38), dp(38));
            lp.setMarginEnd(dp(8));
            accentRow.addView(swatch, lp);
        }
        content.addView(accentRow);

        // Bundled sounds: tap to preview; usable in play_sound by name.
        content.addView(section(t("Sounds (tap to preview)",
                "صداها (برای پیش‌نمایش بزنید)")));
        content.addView(text(t(
                "Use these names in the Play sound action, e.g. chime_soft.",
                "این نام‌ها را در اکشن پخش صدا استفاده کنید، مثلاً chime_soft."),
                13, MUTED, false));
        List<View> soundCells = new ArrayList<>();
        for (int i = 0; i < SettingsExtras.SOUND_NAMES.length; i++) {
            final String name = SettingsExtras.SOUND_NAMES[i];
            soundCells.add(smallButton(
                    "▶ " + SettingsExtras.SOUND_LABELS[i],
                    v -> SettingsExtras.playSound(this, name)));
        }
        content.addView(Ui.grid(this, soundCells,
                Ui.screenWidthDp(this) < 600 ? 2 : 3, true));

        // Backup / restore (macros + variables + settings, one JSON).
        content.addView(section(t("Backup / restore",
                "پشتیبان‌گیری / بازیابی")));
        content.addView(actionButton(t("Export full backup (file)",
                "خروجی پشتیبان کامل (فایل)"), v -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE, "mdauto-backup.json");
            try {
                startActivityForResult(i, REQ_BACKUP_EXPORT);
            } catch (Exception e) {
                toast(s(R.string.no_file_picker));
            }
        }));
        content.addView(actionButton(t("Share full backup",
                "اشتراک‌گذاری پشتیبان کامل"), v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_SUBJECT, "MDAuto backup");
            i.putExtra(Intent.EXTRA_TEXT,
                    SettingsExtras.exportBackup(this));
            try {
                startActivity(Intent.createChooser(i,
                        t("Share full backup", "اشتراک‌گذاری پشتیبان")));
            } catch (Exception e) {
                toast(s(R.string.no_file_picker));
            }
        }));
        content.addView(actionButton(t("Restore backup (file)…",
                "بازیابی پشتیبان (فایل)…"), v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            try {
                startActivityForResult(i, REQ_BACKUP_RESTORE);
            } catch (Exception e) {
                toast(s(R.string.no_file_picker));
            }
        }));

        // v11: polling/notify, AMOLED/dynamic/per-surface styles,
        // edge drawer, button bar, secure variables.
        V11.buildSettingsBlock(this, v11Ui());
        V12Settings.buildSettingsBlock(this, v11Ui());
        content.addView(actionButton(t("Shizuku status",
                "وضعیت Shizuku"),
                v -> V12Shizuku.showStatusDialog(this)));
        content.addView(actionButton(t("Wear watch", "ساعت Wear"),
                v -> V12PluginWear.showWearDialog(this)));
        content.addView(actionButton(t("Scene editor (multi-item)",
                "ویرایشگر صحنه (چندآیتمی)"),
                v -> startActivity(V12Scenes.editorIntent(this))));
        content.addView(actionButton(t("Widget designer",
                "طراح ویجت"),
                v -> startActivity(V12Widgets.designerIntent(this))));

        content.addView(section(s(R.string.settings_general)));
        content.addView(actionButton(s(R.string.restart_monitor), v -> {
            MonitorService.start(this);
            Engine.scheduleAlarms(this);
            toast(s(R.string.monitor_restarted));
        }));

        content.addView(section(s(R.string.settings_shortcuts)));
        content.addView(tileRow(
                quickTile(IconView.SHIELD, s(R.string.drawer_permissions),
                        v -> go("permissions")),
                quickTile(IconView.IMPORT,
                        s(R.string.drawer_import_export),
                        v -> go("importexport"))));
        content.addView(tileRow(
                quickTile(IconView.BLOCKS, s(R.string.drawer_blocks),
                        v -> go("blocks")),
                quickTile(IconView.INFO, t("Help", "راهنما"),
                        v -> go("help"))));
        content.addView(card(s(R.string.about_version),
                getString(R.string.about_body, Macro.TRIGGERS.length,
                        Macro.ACTIONS.length)
                        + "\n" + Macro.CONSTRAINTS.length + " "
                        + t("constraints", "شرط") + " · "
                        + templateCatalog().size() + " "
                        + t("templates", "قالب") + " · "
                        + SettingsExtras.LANGUAGES.length + " "
                        + t("languages", "زبان")));
    }

    /** Restore flow: choose merge or replace, then apply + recreate. */
    private void confirmRestore(final String json) {
        new AlertDialog.Builder(this)
                .setTitle(t("Restore backup", "بازیابی پشتیبان"))
                .setMessage(t("Merge keeps your current macros and adds "
                        + "the backup's. Replace swaps macros and "
                        + "variables for the backup's. Settings from the "
                        + "backup are applied either way.",
                        "ادغام ماکروهای فعلی را نگه می‌دارد و پشتیبان را "
                        + "اضافه می‌کند. جایگزینی ماکروها و متغیرها را با "
                        + "پشتیبان عوض می‌کند. تنظیمات پشتیبان در هر دو "
                        + "حالت اعمال می‌شود."))
                .setPositiveButton(t("Merge", "ادغام"),
                        (d, w) -> doRestore(json, false))
                .setNeutralButton(t("Replace", "جایگزینی"),
                        (d, w) -> doRestore(json, true))
                .setNegativeButton(s(R.string.cancel), null)
                .show();
    }

    private void doRestore(String json, boolean replace) {
        SettingsExtras.RestoreResult r =
                SettingsExtras.restoreBackup(this, json, replace);
        if (!r.ok()) {
            toast(t("Restore failed: ", "بازیابی ناموفق: ") + r.error);
            return;
        }
        Engine.scheduleAlarms(this);
        MonitorService.start(this);
        toast(t("Restored ", "بازیابی شد: ") + r.macros + " "
                + t("macros, ", "ماکرو، ") + r.variables + " "
                + t("variables", "متغیر"));
        recreate();
    }

    /** Help screen: assets/help/<lang>.md (fa/en; others fall back to en),
     *  rendered as plain text with light markdown cleanup. */
    private void showHelp() {
        String lang = SettingsExtras.language(this);
        String body = readAssetText("help/" + lang + ".md");
        if (body == null) body = readAssetText("help/en.md");
        if (body == null) body = t("Help is not bundled in this build.",
                "راهنما در این نسخه موجود نیست.");
        for (String block : body.split("\n\n")) {
            String b = block.trim();
            if (b.isEmpty()) continue;
            if (b.startsWith("# ")) {
                TextView h = text(b.substring(2).trim(), 22, TEXT, true);
                h.setPadding(0, dp(10), 0, dp(4));
                content.addView(h);
            } else if (b.startsWith("## ")) {
                content.addView(section(b.substring(3).trim()));
            } else if (b.startsWith("### ")) {
                TextView h = text(b.substring(4).trim(), 16, ACCENT, true);
                h.setPadding(0, dp(10), 0, dp(2));
                content.addView(h);
            } else {
                String clean = b.replace("**", "").replace("`", "");
                TextView tv = text(clean, 14, MUTED, false);
                tv.setPadding(0, dp(2), 0, dp(6));
                content.addView(tv);
            }
        }
    }

    private String readAssetText(String path) {
        try (InputStream in = getAssets().open(path)) {
            java.io.ByteArrayOutputStream buf =
                    new java.io.ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
            return new String(buf.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    private View languageChoice(String label, boolean selected,
                                View.OnClickListener listener) {
        TextView t = Ui.ellipsize(
                text(label, 14, selected ? ON_ACCENT : TEXT, true), 1);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(48));
        t.setPadding(dp(8), dp(8), dp(8), dp(8));
        t.setBackground(rounded(selected ? ACCENT : CARD, 14, 0));
        t.setOnClickListener(listener);
        return t;
    }

    private void showAbout() {
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        IconView logo = new IconView(this, IconView.LOGO, ACCENT);
        head.addView(logo, new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView name = text(s(R.string.app_name), 26, TEXT, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginStart(dp(14));
        head.addView(name, lp);
        content.addView(head);
        content.addView(card(s(R.string.about_version),
                getString(R.string.about_body, Macro.TRIGGERS.length,
                        Macro.ACTIONS.length)));
        content.addView(card(s(R.string.notices_title),
                s(R.string.notices_body)));
        content.addView(actionButton(
                s(R.string.drawer_language) + " ("
                        + SettingsExtras.LANGUAGES.length + ")",
                v -> go("settings")));
        content.addView(actionButton(t("Help", "راهنما"),
                v -> go("help")));
    }

    // ================= UI helpers =================

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int fill, int radiusDp, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        String surface = "editor".equals(currentTab) ? "editor"
                : "home".equals(currentTab) ? "dashboard" : "dialog";
        V12Settings.applyFont(t, surface);
        if (bold) t.setTypeface(t.getTypeface(), Typeface.BOLD);
        t.setIncludeFontPadding(true);
        t.setPadding(0, dp(2), 0, dp(2));
        return t;
    }

    private TextView section(String s) {
        TextView t = text(s, 18, TEXT, true);
        t.setPadding(0, dp(14), 0, dp(6));
        return t;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(CARD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        lp.setMargins(0, dp(14), 0, dp(10));
        v.setLayoutParams(lp);
        return v;
    }

    private LinearLayout cardLayout() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(CARD, 16, 0));
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(4));
        c.setLayoutParams(lp);
        return c;
    }

    private LinearLayout card(String title, String body) {
        LinearLayout c = cardLayout();
        c.addView(text(title, 16, TEXT, true));
        c.addView(text(body, 14, MUTED, false));
        return c;
    }

    private Button actionButton(String label,
                                View.OnClickListener listener) {
        Button b = Ui.fixButton(new Button(this));
        b.setText(label);
        b.setTextColor(ON_ACCENT);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(rounded(ACCENT, 14, 0));
        b.setPadding(dp(14), dp(10), dp(14), dp(10));
        if (listener != null) b.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(4));
        b.setLayoutParams(lp);
        return b;
    }

    private Button smallButton(String label,
                               View.OnClickListener listener) {
        Button b = Ui.fixButton(new Button(this));
        b.setText(label);
        b.setTextSize(13);
        b.setAllCaps(false);
        b.setTextColor(ACCENT);
        b.setBackground(rounded(ACCENT_DARK, 10, 0));
        b.setPadding(dp(10), dp(6), dp(10), dp(6));
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, dp(2));
        lp.setMarginEnd(dp(8));
        b.setLayoutParams(lp);
        return b;
    }

    private EditText field(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        e.setBackground(rounded(CARD, 12, 0));
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(4));
        e.setLayoutParams(lp);
        return e;
    }

    private View iconButton(int kind, int color,
                            View.OnClickListener listener) {
        FrameLayout wrap = new FrameLayout(this);
        IconView icon = new IconView(this, kind, color);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(
                dp(26), dp(26), Gravity.CENTER);
        wrap.addView(icon, ip);
        wrap.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        wrap.setOnClickListener(listener);
        return wrap;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    // ================= Programmatic icons =================
    // Original line icons drawn with Canvas geometry; no icon fonts,
    // no unicode glyphs, no copied artwork.

    static class IconView extends View {
        static final int HOME = 1, BOLT = 2, GRID = 3, TERMINAL = 4,
                GEAR = 5, MENU = 6, SEARCH = 7, PLUS = 8, PLAY = 9,
                SLIDERS = 10, LIST = 11, BLOCKS = 12, IMPORT = 13,
                SHIELD = 14, INFO = 15, GLOBE = 16, LOCK = 17, BELL = 18,
                CLOCK = 19, PYTHON = 20, CHECK = 21, LOGO = 22;

        private final int kind;
        private int color;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        IconView(Context ctx, int kind, int color) {
            super(ctx);
            this.kind = kind;
            this.color = color;
        }

        void setColor(int color) {
            this.color = color;
            invalidate();
        }

        private float x(float unit) { return unit * getWidth(); }
        private float y(float unit) { return unit * getHeight(); }

        private void line(Canvas c, float x1, float y1, float x2, float y2) {
            c.drawLine(x(x1), y(y1), x(x2), y(y2), paint);
        }

        private void rect(Canvas c, float l, float t, float r, float b,
                          float radius) {
            c.drawRoundRect(new RectF(x(l), y(t), x(r), y(b)),
                    x(radius), y(radius), paint);
        }

        private void circle(Canvas c, float cx, float cy, float r) {
            c.drawCircle(x(cx), y(cy), x(r), paint);
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f, getWidth() * 0.085f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            switch (kind) {
                case HOME:
                    line(c, 0.14f, 0.46f, 0.5f, 0.14f);
                    line(c, 0.5f, 0.14f, 0.86f, 0.46f);
                    line(c, 0.24f, 0.38f, 0.24f, 0.86f);
                    line(c, 0.24f, 0.86f, 0.76f, 0.86f);
                    line(c, 0.76f, 0.86f, 0.76f, 0.38f);
                    rect(c, 0.42f, 0.6f, 0.58f, 0.86f, 0.03f);
                    break;
                case BOLT:
                case LOGO: {
                    if (kind == LOGO) rect(c, 0.06f, 0.06f, 0.94f, 0.94f,
                            0.22f);
                    float s = kind == LOGO ? 0.62f : 1f;
                    float o = (1f - s) / 2f;
                    Path p = new Path();
                    p.moveTo(x(o + 0.58f * s), y(o + 0.08f * s));
                    p.lineTo(x(o + 0.28f * s), y(o + 0.56f * s));
                    p.lineTo(x(o + 0.48f * s), y(o + 0.56f * s));
                    p.lineTo(x(o + 0.4f * s), y(o + 0.92f * s));
                    p.lineTo(x(o + 0.74f * s), y(o + 0.42f * s));
                    p.lineTo(x(o + 0.53f * s), y(o + 0.42f * s));
                    p.close();
                    paint.setStyle(Paint.Style.FILL);
                    c.drawPath(p, paint);
                    break;
                }
                case GRID:
                    rect(c, 0.14f, 0.14f, 0.44f, 0.44f, 0.08f);
                    rect(c, 0.56f, 0.14f, 0.86f, 0.44f, 0.08f);
                    rect(c, 0.14f, 0.56f, 0.44f, 0.86f, 0.08f);
                    rect(c, 0.56f, 0.56f, 0.86f, 0.86f, 0.08f);
                    break;
                case TERMINAL:
                    rect(c, 0.1f, 0.16f, 0.9f, 0.84f, 0.12f);
                    line(c, 0.26f, 0.36f, 0.42f, 0.5f);
                    line(c, 0.42f, 0.5f, 0.26f, 0.64f);
                    line(c, 0.5f, 0.66f, 0.72f, 0.66f);
                    break;
                case GEAR: {
                    circle(c, 0.5f, 0.5f, 0.16f);
                    for (int i = 0; i < 8; i++) {
                        double a = i * Math.PI / 4;
                        line(c, 0.5f + 0.26f * (float) Math.cos(a),
                                0.5f + 0.26f * (float) Math.sin(a),
                                0.5f + 0.38f * (float) Math.cos(a),
                                0.5f + 0.38f * (float) Math.sin(a));
                    }
                    break;
                }
                case MENU:
                    line(c, 0.18f, 0.3f, 0.82f, 0.3f);
                    line(c, 0.18f, 0.5f, 0.82f, 0.5f);
                    line(c, 0.18f, 0.7f, 0.82f, 0.7f);
                    break;
                case SEARCH:
                    circle(c, 0.42f, 0.42f, 0.26f);
                    line(c, 0.62f, 0.62f, 0.86f, 0.86f);
                    break;
                case PLUS:
                    line(c, 0.5f, 0.18f, 0.5f, 0.82f);
                    line(c, 0.18f, 0.5f, 0.82f, 0.5f);
                    break;
                case PLAY: {
                    Path p = new Path();
                    p.moveTo(x(0.3f), y(0.18f));
                    p.lineTo(x(0.8f), y(0.5f));
                    p.lineTo(x(0.3f), y(0.82f));
                    p.close();
                    paint.setStyle(Paint.Style.FILL);
                    c.drawPath(p, paint);
                    break;
                }
                case SLIDERS:
                    line(c, 0.16f, 0.3f, 0.84f, 0.3f);
                    line(c, 0.16f, 0.55f, 0.84f, 0.55f);
                    line(c, 0.16f, 0.8f, 0.84f, 0.8f);
                    paint.setStyle(Paint.Style.FILL);
                    circle(c, 0.62f, 0.3f, 0.09f);
                    circle(c, 0.36f, 0.55f, 0.09f);
                    circle(c, 0.7f, 0.8f, 0.09f);
                    break;
                case LIST:
                    line(c, 0.38f, 0.26f, 0.84f, 0.26f);
                    line(c, 0.38f, 0.5f, 0.84f, 0.5f);
                    line(c, 0.38f, 0.74f, 0.84f, 0.74f);
                    paint.setStyle(Paint.Style.FILL);
                    circle(c, 0.2f, 0.26f, 0.06f);
                    circle(c, 0.2f, 0.5f, 0.06f);
                    circle(c, 0.2f, 0.74f, 0.06f);
                    break;
                case BLOCKS:
                    rect(c, 0.14f, 0.14f, 0.62f, 0.44f, 0.08f);
                    rect(c, 0.38f, 0.56f, 0.86f, 0.86f, 0.08f);
                    line(c, 0.38f, 0.44f, 0.38f, 0.56f);
                    line(c, 0.62f, 0.44f, 0.62f, 0.56f);
                    break;
                case IMPORT:
                    line(c, 0.5f, 0.14f, 0.5f, 0.58f);
                    line(c, 0.32f, 0.42f, 0.5f, 0.6f);
                    line(c, 0.68f, 0.42f, 0.5f, 0.6f);
                    line(c, 0.16f, 0.72f, 0.16f, 0.86f);
                    line(c, 0.16f, 0.86f, 0.84f, 0.86f);
                    line(c, 0.84f, 0.86f, 0.84f, 0.72f);
                    break;
                case SHIELD: {
                    Path p = new Path();
                    p.moveTo(x(0.5f), y(0.1f));
                    p.lineTo(x(0.82f), y(0.22f));
                    p.lineTo(x(0.82f), y(0.5f));
                    p.quadTo(x(0.82f), y(0.78f), x(0.5f), y(0.92f));
                    p.quadTo(x(0.18f), y(0.78f), x(0.18f), y(0.5f));
                    p.lineTo(x(0.18f), y(0.22f));
                    p.close();
                    c.drawPath(p, paint);
                    line(c, 0.36f, 0.5f, 0.47f, 0.62f);
                    line(c, 0.47f, 0.62f, 0.66f, 0.38f);
                    break;
                }
                case INFO:
                    circle(c, 0.5f, 0.5f, 0.38f);
                    line(c, 0.5f, 0.44f, 0.5f, 0.68f);
                    paint.setStyle(Paint.Style.FILL);
                    circle(c, 0.5f, 0.3f, 0.055f);
                    break;
                case GLOBE:
                    circle(c, 0.5f, 0.5f, 0.38f);
                    c.drawOval(new RectF(x(0.32f), y(0.12f), x(0.68f),
                            y(0.88f)), paint);
                    line(c, 0.13f, 0.5f, 0.87f, 0.5f);
                    break;
                case LOCK:
                    rect(c, 0.22f, 0.42f, 0.78f, 0.88f, 0.1f);
                    c.drawArc(new RectF(x(0.32f), y(0.14f), x(0.68f),
                            y(0.56f)), 180, 180, false, paint);
                    paint.setStyle(Paint.Style.FILL);
                    circle(c, 0.5f, 0.65f, 0.07f);
                    break;
                case BELL:
                    c.drawArc(new RectF(x(0.26f), y(0.14f), x(0.74f),
                            y(0.72f)), 180, 180, false, paint);
                    line(c, 0.26f, 0.43f, 0.2f, 0.72f);
                    line(c, 0.74f, 0.43f, 0.8f, 0.72f);
                    line(c, 0.2f, 0.72f, 0.8f, 0.72f);
                    c.drawArc(new RectF(x(0.4f), y(0.72f), x(0.6f),
                            y(0.92f)), 0, 180, false, paint);
                    break;
                case CLOCK:
                    circle(c, 0.5f, 0.5f, 0.38f);
                    line(c, 0.5f, 0.5f, 0.5f, 0.28f);
                    line(c, 0.5f, 0.5f, 0.66f, 0.58f);
                    break;
                case PYTHON:
                    // Two interlocking rounded blocks (abstract mark).
                    rect(c, 0.16f, 0.12f, 0.66f, 0.58f, 0.16f);
                    rect(c, 0.34f, 0.42f, 0.84f, 0.88f, 0.16f);
                    paint.setStyle(Paint.Style.FILL);
                    circle(c, 0.32f, 0.28f, 0.055f);
                    circle(c, 0.68f, 0.72f, 0.055f);
                    break;
                case CHECK:
                    line(c, 0.18f, 0.54f, 0.42f, 0.76f);
                    line(c, 0.42f, 0.76f, 0.84f, 0.26f);
                    break;
                default:
                    circle(c, 0.5f, 0.5f, 0.3f);
                    break;
            }
        }
    }
}
