package com.mdauto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.system.Os;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.termux.terminal.KeyHandler;
import com.termux.terminal.TerminalColors;
import com.termux.terminal.TerminalEmulator;
import com.termux.terminal.TerminalSession;
import com.termux.terminal.TerminalSessionClient;
import com.termux.view.TerminalView;
import com.termux.view.TerminalViewClient;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Host activity embedding the real Termux terminal libraries
 * (terminal-emulator + terminal-view from termux/termux-app, Apache 2.0)
 * inside MacroDroid.
 *
 * Deployment assumptions (coordinator's architecture decision):
 *  - Host package renamed to com.termux and targetSdk lowered to 28, so the
 *    bootstrap's hardcoded prefix /data/data/com.termux/files/usr is real and
 *    extracted binaries may exec (no W^X denial).
 *  - Bootstrap zips shipped as assets "bootstrap-<abi>.zip" for all 4 ABIs
 *    (assets/bootstrap-<abi>.zip in the APK). Fallback: libtermux-bootstrap.so
 *    in the native library dir (ELF with appended zip, opened via ZipFile).
 *  - libtermux.so shipped in lib/arm64-v8a/ (loaded by
 *    com.termux.terminal.JNI's static initializer: System.loadLibrary("termux")).
 *  - Manifest entry needed:
 *      <activity android:name="com.arlosoft.macrodroid.terminal.TerminalActivity"
 *                android:exported="false"
 *                android:configChanges="orientation|screenSize|keyboard|keyboardHidden"
 *                android:windowSoftInputMode="adjustResize"/>
 *
 * First run: extracts the bootstrap (3,490 entries) on a background thread
 * with a progress UI, recreates SYMLINKS.txt symlinks, chmod 0700 on
 * bin/*, libexec/*, lib/apt/apt-helper, lib/apt/methods/*, renames
 * usr-staging -> usr, creates files/home and etc/termux/termux.env.
 * Then starts $PREFIX/bin/bash -l in a full-screen TerminalView with an
 * extra-keys row. If bootstrap/bash is unavailable, falls back to
 * /system/bin/sh so the terminal still opens.
 *
 * Optional intent extras: "shell", "cwd", "prefix", "home", "args" (String[],
 * full argv including argv[0]).
 */
public class TerminalActivity extends Activity
        implements TerminalViewClient, TerminalSessionClient,
        TerminalV14.SessionHost, TerminalV15.InteractionHost {

    private static final String TAG = "MDAutoTerminal";
    /** Universal build: full Termux bootstrap per ABI, selected at runtime. */
    private static String bootstrapAsset() {
        for (String abi : android.os.Build.SUPPORTED_ABIS) {
            if ("arm64-v8a".equals(abi) || "armeabi-v7a".equals(abi)
                    || "x86_64".equals(abi) || "x86".equals(abi)) {
                return "bootstrap-" + abi + ".zip";
            }
        }
        return "bootstrap-arm64-v8a.zip";
    }
    private static final String TERMUX_VERSION = "0.118.0";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private TerminalView terminalView;
    private TerminalSession session; // currently displayed session
    // Live sessions live in TerminalV14's store so they survive leaving
    // this activity while the foreground service is running.
    private final List<TerminalSession> sessions = TerminalV14.SESSIONS;
    private final Map<TerminalSession, String> sessionLabels =
            TerminalV14.LABELS;
    private final Map<TerminalSession, String> sessionThemes =
            TerminalV14.THEMES;
    private final Map<TerminalSession, Integer> sessionFontPx =
            new HashMap<>();
    private final Map<TerminalSession, String> sessionFontAsset =
            new HashMap<>();
    private final Map<TerminalSession, String> sessionCursorBlink =
            new HashMap<>();
    private boolean autoForwardDone = false;
    private boolean closeAllRequested = false;
    private LinearLayout sessionTabs;
    private LinearLayout topBar;
    private TextView titleText;
    private TextView subtitleText;
    private LinearLayout selectionBar;
    private LinearLayout extraKeysContainer;
    private final List<Button> chromeButtons = new ArrayList<>();
    private final List<Button> extraKeyButtons = new ArrayList<>();
    private TextView statusText;
    private ProgressBar progressBar;
    private LinearLayout rootLayout;
    private Button ctrlButton;
    private Button altButton;
    private boolean ctrlDown;
    private boolean altDown;
    // v15: three-state modifiers 0=off 1=once 2=locked; AC persists.
    private int ctrlState;
    private int altState;
    private TerminalV15.InteractionOverlay interactionOverlay;
    private boolean fullscreen;
    private float pinchAccum = 1f;
    private final java.util.Set<TerminalSession> closeAfterSessions =
            new java.util.HashSet<>();
    private long lastMarkerCheck;
    private float fontSizePx = 36f;
    private boolean destroyed;
    private ToneGenerator toneGenerator;

    // ---- Persisted terminal settings (SharedPreferences "terminal_settings") ----
    private SharedPreferences prefs;
    private String themeName = "MDAuto Dark";
    private int fontFamily = 0; // 0 monospace, 1 serif, 2 sans
    private int cursorStyle = TerminalEmulator.TERMINAL_CURSOR_STYLE_BLOCK;
    private boolean bellEnabled = true;
    private boolean extraKeysVisible = true;
    private boolean keepScreenOn = false;
    private int scrollbackRows = 2000;
    private String bellMode = "sound"; // off|sound|vibrate|both
    private boolean ctrlAltLock = false;
    private boolean pinchZoom = true;
    private boolean charBasedInput = false;
    private boolean backEscape = false;
    private boolean cursorBlink = true;
    private String fontAsset = "";
    private LinearLayout extraKeysRow;
    private boolean hubResultPending = false;
    // v16 terminal chrome (patterned on the user's screenshots):
    // back chevron + session pills with X + new + SFTP on top;
    // wand/***/{}/clip/shift-tab/Ctrl/keyboard-or-... at the bottom.
    private HorizontalScrollView sessionScroll;
    private View activePill;
    private LinearLayout expandedPanel;
    private LinearLayout aiCard;
    private LinearLayout aiResultRow;
    private EditText aiInput;
    private EditText aiResult;
    private TextView aiTitle;
    private TextView aiNote;
    private IconView aiGenerate;
    private final List<Button> aiButtons = new ArrayList<>();
    private final List<IconView> chromeIcons = new ArrayList<>();
    private boolean keyboardVisible;
    private boolean panelExpanded;
    private boolean aiCardOpen;
    private FrameLayout ctrlCell;
    private LinearLayout ctrlBox;
    private TextView ctrlLabel;
    private View ctrlUnderline;
    private IconView gearIcon;
    private TextView altBarLabel;
    private View altBarUnderline;
    private TextView altPanelLabel;
    private View altUnderline;
    private FrameLayout rightCell;
    private IconView rightKeyboardIcon;
    private TextView rightDots;
    private int maxRootHeight;
    private int lastRootWidth;
    private int lastRootHeight;

    /**
     * Active colour scheme from the 64-scheme engine in TerminalThemes
     * (own code; palettes studied from TERMIUS-SCAN-REPORT.md).
     */
    private TerminalThemes.Scheme theme() {
        if (session != null) {
            String perSession = sessionThemes.get(session);
            if (perSession != null && !perSession.isEmpty())
                return TerminalV14.schemeByName(this, perSession);
        }
        if (prefs != null
                && prefs.getBoolean("theme_auto_system", false))
            return TerminalHub.currentScheme(this);
        return TerminalV14.schemeByName(this, themeName);
    }

    private TerminalThemes.Scheme themeFor(TerminalSession s) {
        if (s != null) {
            String perSession = sessionThemes.get(s);
            if (perSession != null && !perSession.isEmpty())
                return TerminalV14.schemeByName(this, perSession);
        }
        return TerminalV14.schemeByName(this, themeName);
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void loadSettings() {
        prefs = getSharedPreferences("terminal_settings", Context.MODE_PRIVATE);
        themeName = prefs.getString("theme_id", null);
        if (themeName == null) {
            themeName = TerminalThemes.legacyName(prefs.getInt("theme", 0));
            prefs.edit().putString("theme_id", themeName).apply();
        }
        fontFamily = prefs.getInt("font_family", 0);
        fontSizePx = prefs.getFloat("font_size_px", 36f);
        cursorStyle = prefs.getInt("cursor_style",
                TerminalEmulator.TERMINAL_CURSOR_STYLE_BLOCK);
        bellEnabled = prefs.getBoolean("bell", true);
        extraKeysVisible = prefs.getBoolean("extra_keys", true);
        keepScreenOn = prefs.getBoolean("keep_screen_on", false);
        scrollbackRows = prefs.getInt("scrollback_rows", 2000);
        bellMode = prefs.getString("bell_mode",
                bellEnabled ? "sound" : "off");
        bellEnabled = !"off".equals(bellMode);
        ctrlAltLock = getString(R.string.term_ctrl_alt_lock).equals(
                prefs.getString("ctrl_alt_mode", ""));
        pinchZoom = prefs.getBoolean("pinch_zoom", true);
        charBasedInput = prefs.getBoolean("char_based_input", false);
        backEscape = prefs.getBoolean("back_escape", false);
        cursorBlink = prefs.getBoolean("cursor_blink", true);
        fontAsset = prefs.getString("font_asset", "");
    }

    private Typeface currentTypeface() {
        String asset = fontAsset;
        if (session != null && sessionFontAsset.containsKey(session))
            asset = sessionFontAsset.get(session);
        if (asset != null && asset.startsWith("fonts/")) {
            try {
                return Typeface.createFromAsset(getAssets(), asset);
            } catch (Exception ignored) { }
        }
        if ("serif".equals(asset)) return Typeface.SERIF;
        if ("sans".equals(asset)) return Typeface.SANS_SERIF;
        if ("mono".equals(asset)) return Typeface.MONOSPACE;
        if (fontAsset != null && fontAsset.startsWith("fonts/")) {
            try {
                return Typeface.createFromAsset(getAssets(), fontAsset);
            } catch (Exception ignored) { }
        }
        if ("serif".equals(fontAsset) || fontFamily == 1) return Typeface.SERIF;
        if ("sans".equals(fontAsset) || fontFamily == 2)
            return Typeface.SANS_SERIF;
        return Typeface.MONOSPACE;
    }

    private void applyKeepScreenOn() {
        if (keepScreenOn) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    /** Push the active theme into the shared color scheme, every live
     *  session emulator, and all chrome views. Selection rendering in the
     *  terminal inverts theme fg/bg, so it follows automatically. */
    private void applyTheme() {
        TerminalThemes.Scheme t = theme();
        int[] defaults = TerminalColors.COLOR_SCHEME.mDefaultColors;
        System.arraycopy(t.ansi, 0, defaults, 0, 16);
        defaults[256] = t.fg;     // COLOR_INDEX_FOREGROUND
        defaults[257] = t.bg;     // COLOR_INDEX_BACKGROUND
        defaults[258] = t.cursor; // COLOR_INDEX_CURSOR
        for (TerminalSession s : sessions) applyThemeToSession(s);
        if (rootLayout != null) rootLayout.setBackgroundColor(t.bg);
        if (topBar != null) topBar.setBackgroundColor(t.bg);
        if (sessionTabs != null)
            sessionTabs.setBackgroundColor(Color.TRANSPARENT);
        if (extraKeysContainer != null)
            extraKeysContainer.setBackgroundColor(Color.TRANSPARENT);
        updateChromeColors(t);
        if (selectionBar != null)
            selectionBar.setBackgroundColor(0xFF000000 | t.selection);
        if (terminalView != null) {
            terminalView.setBackgroundColor(t.bg);
            terminalView.setTerminalCursorBlinkerRate(cursorBlink ? 500 : 0);
            terminalView.setTerminalCursorBlinkerState(cursorBlink, true);
            terminalView.onScreenUpdated();
        }
        if (titleText != null) titleText.setTextColor(t.text());
        if (subtitleText != null) subtitleText.setTextColor(t.subText());
        if (statusText != null) statusText.setTextColor(t.text());
        for (Button b : chromeButtons) {
            b.setTextColor(t.text());
            b.setBackground(pillDrawable(t.surface(), 8));
        }
        for (Button b : extraKeyButtons) {
            b.setTextColor(t.text());
            b.setBackgroundColor(Color.TRANSPARENT);
        }
        for (IconView icon : chromeIcons) {
            icon.setIconColor(t.text());
            if ("chrome".equals(icon.getTag()))
                icon.setBackground(pillDrawable(t.surface(), 12));
        }
        updateModifierButtons();
        if (interactionOverlay != null) interactionOverlay.invalidate();
        refreshSessionTabs();
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(t.bar());
            getWindow().setNavigationBarColor(t.bar());
        }
    }

    private void applyThemeToSession(TerminalSession s) {
        if (s == null) return;
        TerminalEmulator emulator = s.getEmulator();
        if (emulator == null) return; // onEmulatorSet reapplies once created
        TerminalThemes.Scheme t = themeFor(s);
        int[] current = emulator.mColors.mCurrentColors;
        System.arraycopy(t.ansi, 0, current, 0, 16);
        current[256] = t.fg;
        current[257] = t.bg;
        current[258] = t.cursor;
        emulator.setCursorStyle();
    }

    private GradientDrawable pillDrawable(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    /** Timestamped, categorised session event log (shared store). */
    private void logEvent(String message) {
        if (prefs == null) return;
        TerminalHub.log(this, "session", message);
    }

    // Resolved in onCreate.
    private String prefixPath;
    private String homePath;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadSettings();
        setTitle(getString(R.string.term_hub_title));
        if (!prefs.getBoolean("allow_screenshots", true)
                && System.currentTimeMillis()
                > TerminalV14.screenshotAllowedUntil)
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        checkAppLock();

        // getFilesDir() == /data/data/com.termux/files once host is renamed;
        // using it (instead of a hardcoded path) keeps the /system/bin/sh
        // fallback working even if the rename has not happened yet.
        File filesDir = getFilesDir();
        prefixPath = extra("prefix", new File(filesDir, "usr").getAbsolutePath());
        homePath = extra("home", new File(filesDir, "home").getAbsolutePath());

        buildUi();
        setContentView(rootLayout);
        applyTheme();
        applyKeepScreenOn();
        TerminalV14.host = this;
        requestNotificationPermission();

        final File prefixDir = new File(prefixPath);
        if (isBootstrapInstalled(prefixDir)) {
            // v21: install/repair the dpkg .deb-path wrapper and
            // scrub visible branding before any session starts;
            // idempotent and preserves home/installed data.
            TerminalV21.ensure(this, prefixPath, homePath);
            if (!sessions.isEmpty()) {
                // Reattach to sessions kept alive by the service.
                for (TerminalSession s : sessions)
                    s.updateTerminalSessionClient(this);
                int active = prefs.getInt("active_session_index",
                        sessions.size() - 1);
                if (active < 0 || active >= sessions.size())
                    active = sessions.size() - 1;
                session = sessions.get(active);
                terminalView.attachSession(session);
                applyTheme();
                refreshSessionTabs();
                TerminalV14.syncService(this);
            } else {
                startSession();
            }
            handleLaunchExtras(getIntent());
            startAutoForwards();
        } else {
            logEvent("Bootstrap install started");
            statusText.setText("Installing terminal bootstrap…\n(first run only, ~3,490 files)");
            progressBar.setVisibility(View.VISIBLE);
            new Thread(new Runnable() {
                @Override public void run() {
                    String error = null;
                    try {
                        extractBootstrap(prefixDir);
                    } catch (Exception e) {
                        Log.e(TAG, "bootstrap extraction failed", e);
                        error = String.valueOf(e.getMessage());
                    }
                    final String err = error;
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            if (destroyed) return;
                            progressBar.setVisibility(View.GONE);
                            logEvent(err == null ? "Bootstrap install finished"
                                    : "Bootstrap install failed: " + err);
                            if (err != null) {
                                Toast.makeText(TerminalActivity.this,
                                        "Bootstrap failed: " + err + " — using /system/bin/sh",
                                        Toast.LENGTH_LONG).show();
                            }
                            if (err == null)
                                TerminalV21.ensure(TerminalActivity.this,
                                        prefixPath, homePath);
                            if (sessions.isEmpty()) startSession();
                            handleLaunchExtras(getIntent());
                            startAutoForwards();
                        }
                    });
                }
            }, "bootstrap-extract").start();
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && prefs.getBoolean("session_notification", true)
                && checkSelfPermission(
                android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    android.Manifest.permission.POST_NOTIFICATIONS}, 4712);
        }
    }

    /** Dynamic-shortcut host, shared text and pending switch. */
    private void handleLaunchExtras(Intent intent) {
        if (intent != null) {
            String hostId = intent.getStringExtra("host_id");
            if (hostId != null && !hostId.isEmpty()) {
                JSONObject host = TerminalHub.findById(
                        TerminalHub.loadHostsMigrated(this), hostId);
                if (host != null) {
                    JSONObject r = TerminalHub.resolveHost(this, host);
                    String label = host.optString("label").isEmpty()
                            ? host.optString("host")
                            : host.optString("label");
                    TerminalHub.touchHost(this, hostId);
                    final TerminalSession created = startSession(label);
                    if (created != null) {
                        TerminalV14.HOST_IDS.put(created, hostId);
                        if (!r.optString("theme").isEmpty())
                            sessionThemes.put(created,
                                    r.optString("theme"));
                        final String command = TerminalHub
                                .buildConnectCommand(this, host);
                        mainHandler.postDelayed(new Runnable() {
                            @Override public void run() {
                                if (!destroyed) created.write(command);
                            }
                        }, 1200);
                        applyTheme();
                    }
                }
            }
        }
        if (intent != null
                && intent.getBooleanExtra("quick_connect", false)) {
            intent.removeExtra("quick_connect");
            mainHandler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (!destroyed) showQuickConnect();
                }
            }, 600);
        }
        if (prefs != null
                && !prefs.getBoolean("onboarding_done", false)) {
            mainHandler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (!destroyed && prefs != null
                            && !prefs.getBoolean("onboarding_done", false))
                        TerminalV15.showOnboarding(
                                TerminalActivity.this, null);
                }
            }, 900);
        }
        if (TerminalV14.pendingSwitch >= 0) {
            int index = TerminalV14.pendingSwitch;
            TerminalV14.pendingSwitch = -1;
            switchSession(index);
        }
        if (TerminalV14.pendingText != null) {
            String text = TerminalV14.pendingText;
            TerminalV14.pendingText = null;
            onExternalText(text);
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleLaunchExtras(intent);
    }

    /** Start auto-forwarding rules that are not already running. */
    private void startAutoForwards() {
        if (autoForwardDone) return;
        autoForwardDone = true;
        JSONArray rules = TerminalHub.loadArray(this, "pf_rules");
        JSONArray hosts = TerminalHub.loadHostsMigrated(this);
        int delay = 1600;
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            if (rule == null || !rule.optBoolean("autoForwarding"))
                continue;
            if (TerminalV14.pfRunning(this, rule.optString("id")))
                continue;
            JSONObject host = TerminalHub.findById(hosts,
                    rule.optString("hostId"));
            if (host == null) continue;
            final String label = "PF: " + rule.optString("label");
            final String command = TerminalHub.buildForwardCommand(
                    this, rule, host);
            mainHandler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (destroyed) return;
                    TerminalSession created = startSession(label);
                    if (created != null) {
                        final TerminalSession target = created;
                        mainHandler.postDelayed(new Runnable() {
                            @Override public void run() {
                                if (!destroyed) target.write(command);
                            }
                        }, 900);
                    }
                }
            }, delay);
            delay += 700;
            TerminalHub.log(this, "pf", "Auto-forward started: "
                    + rule.optString("label"));
        }
    }

    // ---- TerminalV14.SessionHost (hub rows / notification / share) ----
    @Override public void onExternalSwitch(int index) {
        switchSession(index);
    }

    @Override public void onExternalClose(int index) {
        if (index >= 0 && index < sessions.size())
            closeSession(sessions.get(index));
    }

    @Override public void onExternalCloseAll() {
        closeAllRequested = true;
        List<TerminalSession> copy = new ArrayList<>(sessions);
        for (TerminalSession s : copy) s.finishIfRunning();
        sessions.clear();
        sessionLabels.clear();
        sessionThemes.clear();
        TerminalV14.HOST_IDS.clear();
        session = null;
        TerminalV14.syncService(this);
        if (!destroyed) finish();
    }

    @Override public void onExternalText(String text) {
        if (text == null || text.isEmpty()) return;
        if (session == null) startSession();
        if (session != null) {
            session.write(text);
            if (terminalView != null) terminalView.requestFocus();
            Toast.makeText(this, getString(R.string.v14_share_terminal),
                    Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Terminal gate: PIN when set (biometric as alternative when app
     * lock is also on), otherwise the optional biometric prompt.
     */
    private void checkAppLock() {
        if (TerminalV15.hasPattern(this) && !TerminalV14.isUnlocked()) {
            TerminalV15.showPatternDialog(this, false, null);
            return;
        }
        if (TerminalV14.hasPin(this) && !TerminalV14.isUnlocked()) {
            LinearLayout form = new LinearLayout(this);
            form.setOrientation(LinearLayout.VERTICAL);
            form.setPadding(dp(16), dp(8), dp(16), dp(8));
            final EditText pinField = new EditText(this);
            pinField.setHint(getString(R.string.v14_pin_enter));
            pinField.setInputType(InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            form.addView(pinField);
            AlertDialog.Builder builder = new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.v14_pin_lock))
                    .setView(form)
                    .setCancelable(false)
                    .setPositiveButton(getString(R.string.term_done),
                            null)
                    .setNegativeButton(getString(R.string.term_cancel),
                            new DialogInterface.OnClickListener() {
                                @Override public void onClick(
                                        DialogInterface d, int w) {
                                    finish();
                                }
                            });
            if (prefs.getBoolean("app_lock", false)
                    && Build.VERSION.SDK_INT >= 28) {
                builder.setNeutralButton(
                        getString(R.string.term_app_lock),
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int w) {
                                biometricUnlock();
                            }
                        });
            }
            final AlertDialog dialog = builder.show();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (TerminalV14.checkPin(
                                    TerminalActivity.this,
                                    pinField.getText().toString()
                                            .trim())) {
                                TerminalV14.markUnlocked(
                                        TerminalActivity.this);
                                dialog.dismiss();
                            } else {
                                Toast.makeText(TerminalActivity.this,
                                        getString(R.string.v14_pin_wrong),
                                        Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
            return;
        }
        if (!prefs.getBoolean("app_lock", false)) return;
        biometricUnlock();
    }

    private void biometricUnlock() {
        if (Build.VERSION.SDK_INT < 28) return;
        try {
            android.hardware.biometrics.BiometricPrompt prompt =
                    new android.hardware.biometrics.BiometricPrompt.Builder(this)
                            .setTitle(getString(R.string.term_hub_title))
                            .setSubtitle(getString(R.string.term_app_lock))
                            .setNegativeButton(getString(R.string.term_cancel),
                                    getMainExecutor(),
                                    new DialogInterface.OnClickListener() {
                                        @Override public void onClick(
                                                DialogInterface d, int w) {
                                            finish();
                                        }
                                    })
                            .build();
            prompt.authenticate(new android.os.CancellationSignal(),
                    getMainExecutor(),
                    new android.hardware.biometrics.BiometricPrompt
                            .AuthenticationCallback() {
                        @Override public void onAuthenticationSucceeded(
                                android.hardware.biometrics
                                        .BiometricPrompt
                                        .AuthenticationResult result) {
                            TerminalV14.markUnlocked(
                                    TerminalActivity.this);
                        }
                        @Override public void onAuthenticationError(
                                int errorCode, CharSequence errString) {
                            // 10 = user canceled, 13 = negative button
                            if (errorCode != 10 && errorCode != 13) {
                                Toast.makeText(TerminalActivity.this,
                                        String.valueOf(errString),
                                        Toast.LENGTH_LONG).show();
                                finish();
                            }
                        }
                    });
        } catch (Exception e) {
            Log.w(TAG, "biometric lock unavailable", e);
        }
    }

    /** Open the terminal hub (drawer sections) for a result command. */
    private void openHub(String section) {
        Intent intent = new Intent(this, TerminalHub.HubActivity.class);
        intent.putExtra("section", section);
        hubResultPending = true;
        startActivityForResult(intent, 4301);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode,
                                    Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != 4301) return;
        hubResultPending = false;
        loadSettings();
        applyTheme();
        applyKeepScreenOn();
        rebuildExtraKeys();
        if (terminalView != null) {
            terminalView.setTextSize((int) fontSizePx);
            terminalView.setTypeface(currentTypeface());
        }
        if (resultCode != RESULT_OK || data == null) return;
        boolean closeAfter = data.getBooleanExtra("hub_close_after", false);
        String command = data.getStringExtra("hub_command");
        String label = data.getStringExtra("hub_label");
        boolean newSession = data.getBooleanExtra("hub_new_session", true);
        if (command == null) command = "";
        if (newSession || session == null) {
            final TerminalSession created = startSession(
                    label != null && !label.isEmpty() ? label : null);
            if (created == null) return;
            // Per-session display settings from the host/group: they
            // apply to this session only, global settings stay intact.
            String hubHostId = data.getStringExtra("hub_host_id");
            if (hubHostId != null && !hubHostId.isEmpty())
                TerminalV14.HOST_IDS.put(created, hubHostId);
            String themeOverride = data.getStringExtra("hub_theme");
            if (themeOverride != null && !themeOverride.isEmpty())
                sessionThemes.put(created, themeOverride);
            int hostFontPx = data.getIntExtra("hub_font_size", 0);
            if (hostFontPx > 0) sessionFontPx.put(created, hostFontPx);
            String hostFontAsset = data.getStringExtra("hub_font_asset");
            if (hostFontAsset != null && !hostFontAsset.isEmpty())
                sessionFontAsset.put(created, hostFontAsset);
            String hostBlink = data.getStringExtra("hub_cursor_blink");
            if (hostBlink != null && !hostBlink.isEmpty())
                sessionCursorBlink.put(created, hostBlink);
            applySessionDisplay(created);
            if (closeAfter) closeAfterSessions.add(created);
            applyTheme();
            if (!command.isEmpty()) {
                final String cmd = command;
                mainHandler.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (!destroyed) created.write(cmd);
                    }
                }, 1200);
            }
        } else if (!command.isEmpty()) {
            if (closeAfter) closeAfterSessions.add(session);
            session.write(command);
            if (terminalView != null) terminalView.requestFocus();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        TerminalV14.host = this;
        registerShake();
        if (prefs != null && !hubResultPending) {
            loadSettings();
            applyTheme();
            applyKeepScreenOn();
            if (terminalView != null) {
                terminalView.setTextSize((int) fontSizePx);
                terminalView.setTypeface(currentTypeface());
                terminalView.setTerminalCursorBlinkerRate(
                        cursorBlink ? 500 : 0);
                terminalView.setTerminalCursorBlinkerState(cursorBlink, true);
            }
        }
    }

    @Override
    protected void onPause() {
        unregisterShake();
        super.onPause();
    }

    private void buildUi() {
        TerminalThemes.Scheme t = theme();
        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(t.bg);
        // v17: terminal chrome is ALWAYS LTR, even in Persian RTL.
        // v16 inherited RTL, which mirrored both bars (back button
        // on the right, download/+ on the left, wand on the right).
        rootLayout.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        // Single top chrome row: back chevron, session pills
        // (active green tint, each with its own X), +, SFTP,
        // settings gear and the corner three-dot menu.
        rootLayout.addView(buildTopBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        statusText = new TextView(this);
        statusText.setTextColor(t.text());
        statusText.setTextSize(14f);
        statusText.setPadding(dp(16), dp(12), dp(16), dp(8));
        statusText.setVisibility(View.GONE);
        rootLayout.addView(statusText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setIndeterminate(false);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);
        rootLayout.addView(progressBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Themed text-selection toolbar, kept hidden: the overlay
        // floating COPY/PASTE/SELECT ALL menu replaces it.
        rootLayout.addView(buildSelectionBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(38)));

        terminalView = new TerminalView(this, null);
        terminalView.setTerminalViewClient(this);
        terminalView.setBackgroundColor(t.bg);
        // Order matters: TerminalView's constructor leaves mRenderer null;
        // setTextSize() creates it (null-guarded upstream), while
        // setTypeface() dereferences mRenderer.mTextSize unguarded and
        // NPEs if called first. Same order as upstream Termux.
        terminalView.setTextSize((int) fontSizePx);
        terminalView.setTypeface(currentTypeface());
        terminalView.setFocusable(true);
        terminalView.setFocusableInTouchMode(true);
        // v15 interaction layer owns every touch on the terminal:
        // long-press directional drag, selection handles + floating
        // menu, double-tap Tab, stepped pinch, two-finger fling.
        FrameLayout terminalFrame = new FrameLayout(this);
        terminalFrame.addView(terminalView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        interactionOverlay = new TerminalV15.InteractionOverlay(this, this);
        terminalFrame.addView(interactionOverlay,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
        rootLayout.addView(terminalFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // v16 "Convert text to command with AI" card (hidden until
        // the wand key is tapped), above the extra-keys bar.
        rootLayout.addView(buildAiCard(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        rootLayout.addView(buildExtraKeysRow(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // Keep the keyboard/... cell in sync when the user shows or
        // hides the soft keyboard outside our own toggle (system
        // gesture, IME back key, tapping the terminal, ...).
        rootLayout.getViewTreeObserver().addOnGlobalLayoutListener(
                new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override public void onGlobalLayout() {
                        int w = rootLayout.getWidth();
                        int h = rootLayout.getHeight();
                        if (w != lastRootWidth) {
                            lastRootWidth = w;
                            maxRootHeight = h;
                            lastRootHeight = h;
                            return;
                        }
                        if (h > maxRootHeight) maxRootHeight = h;
                        int previous = lastRootHeight;
                        lastRootHeight = h;
                        if (aiCardOpen || panelExpanded
                                || previous <= 0) return;
                        // Only a large height jump counts as the
                        // IME opening/closing (avoids first-layout
                        // and panel/card resizes flipping the cell).
                        if (h < previous * 0.85f && !keyboardVisible) {
                            keyboardVisible = true;
                            updateRightCell();
                        } else if (h > previous * 1.18f
                                && keyboardVisible) {
                            keyboardVisible = false;
                            updateRightCell();
                        }
                    }
                });
    }

    private View buildTopBar() {
        TerminalThemes.Scheme t = theme();
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        topBar.setBackgroundColor(t.bg);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(6), dp(2), dp(2), dp(2));

        // Back chevron in a rounded button. It only detaches this
        // screen: sessions keep running (see detachTerminal()).
        // Long-press opens the hosts hub.
        IconView back = chromeIconButton(IconView.BACK, "Back",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        detachTerminal();
                    }
                });
        back.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                openHub("hosts");
                return true;
            }
        });
        topBar.addView(back, chromeButtonParams());

        sessionTabs = new LinearLayout(this);
        sessionTabs.setOrientation(LinearLayout.HORIZONTAL);
        sessionTabs.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        sessionTabs.setGravity(Gravity.CENTER_VERTICAL);
        sessionTabs.setPadding(dp(2), 0, dp(6), 0);
        sessionScroll = new HorizontalScrollView(this);
        sessionScroll.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        sessionScroll.setHorizontalScrollBarEnabled(false);
        // v18: never clip a pill's rounded end / X at the scroll
        // edge; end padding keeps a gap before the + button.
        sessionScroll.setClipToPadding(false);
        sessionScroll.addView(sessionTabs);
        topBar.addView(sessionScroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        // + : new session. Long-press: full menu (hosts, snippets,
        // settings, paste, themes, SFTP, logs, ...).
        final IconView plus = chromeIconButton(IconView.PLUS,
                "New session", new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        startSession();
                    }
                });
        plus.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                showOverflowMenu(plus);
                return true;
            }
        });
        topBar.addView(plus, chromeButtonParams());

        // Download icon: SFTP. Long-press: full menu.
        final IconView download = chromeIconButton(IconView.DOWNLOAD,
                getString(R.string.term_sftp),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        openHub("sftp");
                    }
                });
        download.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                showOverflowMenu(download);
                return true;
            }
        });
        topBar.addView(download, chromeButtonParams());

        // v17: settings gear, ALWAYS directly visible in the top
        // chrome (v16 hid it inside the expanded panel, replacing
        // Ctrl). It never replaces or hides any other control.
        final IconView gear = chromeIconButton(IconView.GEAR,
                getString(R.string.term_settings),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        openHub("settings");
                    }
                });
        gearIcon = gear;
        gear.setPadding(dp(7), dp(12), dp(7), dp(12));
        gear.setBackgroundColor(Color.TRANSPARENT);
        gear.setTag("gear"); // not a pill button; keep transparent
        topBar.addView(gear, chromeSmallButtonParams(dp(36)));

        // v17: corner three-dot menu, ALWAYS visible (v16 only had
        // it on long-press of +/download). Opens the full overflow:
        // hosts, snippets, settings, themes, SFTP, logs, history,
        // autocomplete, quick connect, help, diagnostics, ...
        TextView dots = new TextView(this);
        dots.setText("\u22EE");
        dots.setTextSize(18f);
        dots.setTextColor(t.text());
        dots.setGravity(Gravity.CENTER);
        dots.setContentDescription("More options");
        dots.setClickable(true);
        dots.setFocusable(false);
        final TextView dotsRef = dots;
        dots.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showOverflowMenu(dotsRef);
            }
        });
        topBar.addView(dots, chromeSmallButtonParams(dp(34)));
        refreshSessionTabs();
        return topBar;
    }

    private LinearLayout.LayoutParams chromeButtonParams() {
        // v18: back/+/download shrunk to the gear's scale (the
        // gear size was correct; these three were too big and
        // squeezed/clipped the session pill). 34x38dp rounded
        // button, glyph drawn in a 22dp content box (see
        // chromeIconButton padding), matching the gear glyph.
        // Width budget (dp): top padding 6+2, back/plus/download
        // 3x(34+4 margins)=114, gear 36, dots 34 = 192 fixed, so
        // the pill viewport is 128/168/219dp at 320/360/411dp
        // screen widths and the pill name truncates to fit it
        // (see sessionPill), keeping the X fully inside.
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                dp(34), dp(38));
        lp.setMargins(dp(2), 0, dp(2), 0);
        return lp;
    }

    private LinearLayout.LayoutParams chromeSmallButtonParams(int width) {
        // Gear (36dp, unchanged) and three-dot (34dp): full 48dp
        // touch height, no side margins eating pill space.
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                width, dp(48));
        lp.setMargins(0, 0, 0, 0);
        return lp;
    }

    /** Rounded dark icon button for the top chrome (own drawn icons). */
    private IconView chromeIconButton(int type, String description,
                                      View.OnClickListener listener) {
        IconView icon = new IconView(this, type);
        icon.setIconColor(theme().text());
        icon.setBackground(pillDrawable(theme().surface(), 12));
        // v18: glyph content box 22x22dp inside the 34x38dp
        // button, the same scale as the (unchanged) gear glyph.
        // The gear caller overwrites this with its own padding.
        icon.setPadding(dp(6), dp(8), dp(6), dp(8));
        icon.setTag("chrome");
        icon.setContentDescription(description);
        icon.setClickable(true);
        icon.setFocusable(false);
        if (listener != null) icon.setOnClickListener(listener);
        chromeIcons.add(icon);
        return icon;
    }

    /**
     * Leave the terminal screen WITHOUT closing any session: the
     * foreground service keeps every shell running and reopening
     * the terminal reattaches to the same sessions. A session ends
     * only from its pill X, the exit command, or an explicit
     * close/stop-all action.
     */
    private void detachTerminal() {
        hideKeyboardOnly();
        TerminalV14.syncService(this);
        if (!sessions.isEmpty())
            logEvent("Terminal detached, " + sessions.size()
                    + " session(s) keep running");
        finish();
    }

    @Override public void onBackPressed() {
        if (aiCardOpen) {
            closeAiCard();
            return;
        }
        if (panelExpanded) {
            panelExpanded = false;
            if (expandedPanel != null)
                expandedPanel.setVisibility(View.GONE);
            keyboardVisible = false;
            updateRightCell();
            return;
        }
        if (interactionOverlay != null
                && interactionOverlay.isSelectionActive()) {
            interactionOverlay.cancelSelection();
            return;
        }
        // Back never kills the session: detach the UI only.
        detachTerminal();
    }

    private Button addChromeButton(LinearLayout row, String label,
                                   View.OnClickListener listener) {
        TerminalThemes.Scheme t = theme();
        Button b = Ui.fixButton(new Button(this));
        b.setText(label);
        b.setTextColor(t.text());
        b.setTextSize(13f);
        b.setAllCaps(false);
        b.setFocusable(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(10), 0, dp(10), 0);
        b.setBackground(pillDrawable(t.surface(), 8));
        if (listener != null) b.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        lp.setMargins(dp(2), 0, dp(2), 0);
        row.addView(b, lp);
        chromeButtons.add(b);
        return b;
    }

    private void showOverflowMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 16, 0, getString(R.string.term_hosts));
        menu.getMenu().add(0, 17, 1, getString(R.string.term_snippets));
        menu.getMenu().add(0, 18, 2, getString(R.string.term_settings));
        menu.getMenu().add(0, 1, 3, "Paste");
        menu.getMenu().add(0, 2, 4, "Copy selection");
        menu.getMenu().add(0, 3, 5, "Install Python");
        menu.getMenu().add(0, 4, 6, "Font larger");
        menu.getMenu().add(0, 5, 7, "Font smaller");
        menu.getMenu().add(0, 6, 8, "Close session");
        menu.getMenu().add(0, 7, 9, getString(R.string.term_themes));
        menu.getMenu().add(0, 8, 10, getString(R.string.term_sftp));
        menu.getMenu().add(0, 9, 11, getString(R.string.term_logs));
        menu.getMenu().add(0, 10, 12,
                getString(R.string.v14_command_history));
        menu.getMenu().add(0, 11, 13,
                getString(R.string.term_autocomplete));
        menu.getMenu().add(0, 12, 14,
                getString(R.string.v15_quick_connect));
        menu.getMenu().add(0, 13, 15,
                getString(R.string.v15_help_feedback));
        menu.getMenu().add(0, 14, 16,
                getString(R.string.v15_onboarding));
        menu.getMenu().add(0, 15, 17,
                getString(R.string.v15_diagnostics));
        menu.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override public boolean onMenuItemClick(android.view.MenuItem item) {
                switch (item.getItemId()) {
                    case 16: openHub("hosts"); return true;
                    case 17: openHub("snippets"); return true;
                    case 18: openHub("settings"); return true;
                    case 1: pasteFromClipboard(); return true;
                    case 2: copySelection(); return true;
                    case 3: runPythonWizard(); return true;
                    case 4: adjustFontSize(2f); return true;
                    case 5: adjustFontSize(-2f); return true;
                    case 6: closeCurrentSession(); return true;
                    case 7: openHub("themes"); return true;
                    case 8: openHub("sftp"); return true;
                    case 9: openHub("logs"); return true;
                    case 10: showCommandHistory(); return true;
                    case 11: showAutocomplete(); return true;
                    case 12: showQuickConnect(); return true;
                    case 13: TerminalV15.showHelp(
                            TerminalActivity.this); return true;
                    case 14: TerminalV15.showOnboarding(
                            TerminalActivity.this, null); return true;
                    case 15: TerminalV15.showDiagnostics(
                            TerminalActivity.this); return true;
                    default: return false;
                }
            }
        });
        menu.show();
    }

    private void adjustFontSize(float deltaPx) {
        fontSizePx = Math.max(12f, Math.min(96f, fontSizePx + deltaPx));
        if (terminalView != null) terminalView.setTextSize((int) fontSizePx);
        prefs.edit().putFloat("font_size_px", fontSizePx).apply();
        logEvent("Font size set to " + (int) fontSizePx + "px");
    }

    private View buildSelectionBar() {
        TerminalThemes.Scheme t = theme();
        selectionBar = new LinearLayout(this);
        selectionBar.setOrientation(LinearLayout.HORIZONTAL);
        selectionBar.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        selectionBar.setBackgroundColor(t.accent());
        selectionBar.setGravity(Gravity.CENTER_VERTICAL);
        selectionBar.setVisibility(View.GONE); // v15 floating menu replaces this bar
        addSelectionButton("COPY", new View.OnClickListener() {
            @Override public void onClick(View v) { copySelection(); }
        });
        addSelectionButton("PASTE", new View.OnClickListener() {
            @Override public void onClick(View v) { pasteFromClipboard(); }
        });
        addSelectionButton("SELECT", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Toast.makeText(TerminalActivity.this,
                        "Drag the handles to adjust the selection",
                        Toast.LENGTH_SHORT).show();
            }
        });
        addSelectionButton("SELECT ALL", new View.OnClickListener() {
            @Override public void onClick(View v) { copyAllText(); }
        });
        addSelectionButton("DONE", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (terminalView != null) terminalView.stopTextSelectionMode();
            }
        });
        return selectionBar;
    }

    private void addSelectionButton(String label, View.OnClickListener listener) {
        Button b = Ui.fixButton(new Button(this));
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(13f);
        b.setAllCaps(false);
        b.setFocusable(false);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setOnClickListener(listener);
        selectionBar.addView(b, new LinearLayout.LayoutParams(0, dp(38), 1f));
    }

    private void copySelection() {
        String text = terminalView != null ? terminalView.getSelectedText() : null;
        if (text == null || text.isEmpty()) {
            Toast.makeText(this, "No text selected", Toast.LENGTH_SHORT).show();
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("terminal", text));
        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
        if (terminalView != null) terminalView.stopTextSelectionMode();
    }

    private void copyAllText() {
        TerminalEmulator emulator = session != null ? session.getEmulator() : null;
        if (emulator == null) return;
        String text = emulator.getScreen().getTranscriptText();
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && text != null)
            cm.setPrimaryClip(ClipData.newPlainText("terminal", text));
        Toast.makeText(this, "All text copied", Toast.LENGTH_SHORT).show();
        if (terminalView != null) terminalView.stopTextSelectionMode();
    }

    @Override public void pasteFromClipboard() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
            CharSequence text = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
            if (text != null && session != null) session.write(text.toString());
        }
        if (terminalView != null) terminalView.requestFocus();
    }

    private void updateSubtitle() {
        if (subtitleText == null) return;
        if (session == null) {
            subtitleText.setText("No session");
            return;
        }
        String label = sessionLabels.get(session);
        if (label == null) label = "Local session " + (sessions.indexOf(session) + 1);
        String title = session.getTitle();
        subtitleText.setText(title != null && !title.isEmpty()
                ? label + "  ·  " + title : label);
    }

    // ------------------------------------------------------------------
    // Session tabs row: switch / new / close sessions, Python wizard
    // ------------------------------------------------------------------

    private void refreshSessionTabs() {
        if (sessionTabs == null) return;
        TerminalThemes.Scheme t = theme();
        sessionTabs.removeAllViews();
        activePill = null;
        if (sessions.isEmpty()) {
            sessionTabs.addView(sessionPill(null, "Local session",
                    false, false));
        }
        for (int i = 0; i < sessions.size(); i++) {
            final int index = i;
            final TerminalSession tabSession = sessions.get(i);
            String label = sessionLabels.get(tabSession);
            if (label == null) label = "Local session " + (i + 1);
            boolean active = tabSession == session;
            LinearLayout pill = sessionPill(tabSession, label, active,
                    true);
            pill.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    switchSession(index);
                }
            });
            pill.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    tabMenu(tabSession, v);
                    return true;
                }
            });
            sessionTabs.addView(pill);
            if (active) activePill = pill;
        }
        if (prefs != null) {
            StringBuilder snapshot = new StringBuilder();
            for (int i = 0; i < sessions.size(); i++) {
                String l = sessionLabels.get(sessions.get(i));
                if (l == null) l = "Local session " + (i + 1);
                if (snapshot.length() > 0) snapshot.append('\n');
                snapshot.append(l);
            }
            int active = session != null ? sessions.indexOf(session) : -1;
            // v23: persist label + host + theme per session, so a
            // renamed pill (and its host/theme) survives restart
            // of the activity/process snapshot.
            JSONArray meta = new JSONArray();
            for (int i = 0; i < sessions.size(); i++) {
                TerminalSession s = sessions.get(i);
                JSONObject entry = new JSONObject();
                try {
                    String l = sessionLabels.get(s);
                    entry.put("label", l != null ? l
                            : "Local session " + (i + 1));
                    String hid = TerminalV14.HOST_IDS.get(s);
                    entry.put("hostId", hid != null ? hid : "");
                    String th = sessionThemes.get(s);
                    entry.put("theme", th != null ? th : "");
                } catch (JSONException ignored) { }
                meta.put(entry);
            }
            prefs.edit().putString("session_snapshot", snapshot.toString())
                    .putString("session_meta", meta.toString())
                    .putInt("active_session_index", active).apply();
        }
        if (sessionScroll != null && activePill != null) {
            final View pill = activePill;
            sessionScroll.post(new Runnable() {
                @Override public void run() {
                    sessionScroll.smoothScrollTo(
                            Math.max(0, pill.getLeft() - dp(8)), 0);
                }
            });
        }
        updateSubtitle();
    }

    /**
     * One session pill: small session mark, name, and a small X at
     * the end. The X is the only pill control that closes (kills)
     * that session; tapping the pill body just switches to it.
     * Active pill = green tint with green text, inactive = dark.
     */
    private LinearLayout sessionPill(final TerminalSession tabSession,
                                     String label, boolean active,
                                     boolean closable) {
        TerminalThemes.Scheme t = theme();
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        int bg = active
                ? TerminalThemes.mix(t.bg, t.accent(), 0.30f)
                : t.surface();
        // v18: fully rounded both ends (radius = half height).
        pill.setBackground(pillDrawable(bg, 19));
        pill.setPadding(dp(10), 0, dp(4), 0);
        pill.setClickable(true);
        pill.setFocusable(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
        lp.setMargins(dp(2), 0, dp(2), 0);
        pill.setLayoutParams(lp);

        IconView mark = new IconView(this, IconView.SESSION);
        mark.setIconColor(active ? t.accent() : t.subText());
        pill.addView(mark, new LinearLayout.LayoutParams(dp(14), dp(14)));

        TextView name = new TextView(this);
        name.setText(label);
        name.setTextSize(14f);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        // v18: truncate the name so the whole pill (incl. X with
        // its padding) fits the scroll viewport instead of being
        // clipped square by the + button. Fixed chrome = 192dp
        // (see chromeButtonParams); pill overhead = tabs padding
        // 2+6, pill margins 4, pill padding 10+4, mark 14, name
        // padding 6+2, close ~19 = 67dp. Name max is therefore
        // width-259: 61dp at 320, 101dp at 360, 152dp at 411
        // (capped 160). "Local session 1" fits at 360/411 and
        // ellipsizes at 320 with the X still fully inside.
        float widthDp = getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density;
        int nameMaxDp = (int) Math.max(48,
                Math.min(160, widthDp - 259));
        name.setMaxWidth(dp(nameMaxDp));
        name.setTextColor(active ? t.accent() : t.subText());
        name.setPadding(dp(6), 0, dp(2), 0);
        pill.addView(name);

        if (closable && tabSession != null) {
            TextView close = new TextView(this);
            close.setText("✕");
            close.setTextSize(12f);
            close.setGravity(Gravity.CENTER);
            close.setTextColor(active ? t.accent() : t.subText());
            close.setContentDescription("Close session");
            close.setClickable(true);
            close.setFocusable(false);
            close.setPadding(dp(5), dp(10), dp(5), dp(10));
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    // The X closes/kills only this session.
                    closeSession(tabSession);
                }
            });
            pill.addView(close);
        }
        return pill;
    }

    /**
     * v23 session-pill menu, patterned on the reference terminal's
     * tab popup (studied from its source, reimplemented with own
     * code/icons): long-press on a pill (with haptic) opens a
     * 230dp rounded (20dp) dark card under the pill; tap still
     * switches, the pill X still closes. Items, in order:
     * Duplicate, Connect via SFTP, Change theme, Rename,
     * Show guide, Close. Item rows: 20dp horizontal / 10dp
     * vertical padding, 16dp icon, 10dp gap, 10dp spacing,
     * card vertical padding 10dp, elevation 3dp.
     */
    private void tabMenu(final TerminalSession target, View anchor) {
        if (target == null || anchor == null) return;
        anchor.performHapticFeedback(
                android.view.HapticFeedbackConstants.LONG_PRESS);
        TerminalThemes.Scheme t = themeFor(target);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        int cardBg = TerminalThemes.mix(t.bg,
                t.isDark() ? 0xFFFFFFFF : 0xFF000000,
                t.isDark() ? 0.10f : 0.04f);
        card.setBackground(pillDrawable(cardBg, 20));
        card.setPadding(0, dp(10), 0, dp(10));
        card.setElevation(dp(3));

        final android.widget.PopupWindow popup =
                new android.widget.PopupWindow(card, dp(230),
                        ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(
                new android.graphics.drawable.ColorDrawable(
                        Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setElevation(dp(3));

        int[] icons = {IconView.DUPLICATE, IconView.FOLDER,
                IconView.PALETTE, IconView.EDIT, IconView.GUIDE,
                IconView.CLOSE};
        int[] labels = {R.string.v23_duplicate,
                R.string.v23_connect_sftp, R.string.v23_change_theme,
                R.string.v23_rename, R.string.v23_show_guide,
                R.string.v23_close};
        for (int i = 0; i < labels.length; i++) {
            final int which = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(20), dp(10), dp(20), dp(10));
            row.setClickable(true);
            row.setFocusable(false);
            android.util.TypedValue ripple =
                    new android.util.TypedValue();
            if (getTheme().resolveAttribute(
                    android.R.attr.selectableItemBackground,
                    ripple, true))
                row.setBackgroundResource(ripple.resourceId);
            IconView icon = new IconView(this, icons[i]);
            icon.setIconColor(t.subText());
            row.addView(icon, new LinearLayout.LayoutParams(
                    dp(16), dp(16)));
            TextView text = new TextView(this);
            text.setText(labels[i]);
            text.setTextSize(16f);
            text.setTextColor(t.subText());
            text.setSingleLine(true);
            LinearLayout.LayoutParams textLp =
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
            textLp.setMarginStart(dp(10));
            row.addView(text, textLp);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    popup.dismiss();
                    onTabMenuItem(target, which);
                }
            });
            LinearLayout.LayoutParams rowLp =
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) rowLp.topMargin = dp(10);
            card.addView(row, rowLp);
        }
        // Under the pill, left edges aligned, clamped on screen.
        int[] loc = new int[2];
        anchor.getLocationOnScreen(loc);
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int xOff = 0;
        if (loc[0] + dp(230) > screenW - dp(8))
            xOff = (screenW - dp(8)) - (loc[0] + dp(230));
        if (loc[0] + xOff < dp(8)) xOff = dp(8) - loc[0];
        popup.showAsDropDown(anchor, xOff, dp(6));
    }

    private void onTabMenuItem(TerminalSession target, int which) {
        switch (which) {
            case 0: duplicateSession(target); break;
            case 1: connectViaSftp(target); break;
            case 2: changeSessionTheme(target); break;
            case 3: renameSession(target); break;
            case 4:
                TerminalV15.showOnboarding(this, null);
                break;
            default: closeSession(target); break;
        }
    }

    /** Saved host behind a session, by stored id, else by label. */
    private JSONObject hostForSession(TerminalSession target) {
        JSONArray hosts = TerminalHub.loadHostsMigrated(this);
        String hostId = TerminalV14.HOST_IDS.get(target);
        if (hostId != null && !hostId.isEmpty()) {
            JSONObject byId = TerminalHub.findById(hosts, hostId);
            if (byId != null) return byId;
        }
        String label = sessionLabels.get(target);
        if (label == null) return null;
        String base = label;
        for (String suffix : new String[]{" SFTP", " copy",
                " (clone)"})
            if (base.endsWith(suffix))
                base = base.substring(0,
                        base.length() - suffix.length());
        for (int i = 0; i < hosts.length(); i++) {
            JSONObject h = hosts.optJSONObject(i);
            if (h == null) continue;
            if (base.equals(h.optString("label"))
                    || base.equals(h.optString("host"))
                    || base.equals(h.optString("username") + "@"
                            + h.optString("host")))
                return h;
        }
        return null;
    }

    /**
     * Duplicate: a new session of the same kind — the same saved
     * host reconnected (same label, theme and display settings),
     * or another local shell for a local session.
     */
    private void duplicateSession(TerminalSession target) {
        if (target == null) return;
        String label = sessionLabels.get(target);
        JSONObject host = hostForSession(target);
        final TerminalSession created = startSession(label);
        if (created == null) return;
        if (sessionThemes.containsKey(target))
            sessionThemes.put(created, sessionThemes.get(target));
        if (sessionFontPx.containsKey(target))
            sessionFontPx.put(created, sessionFontPx.get(target));
        if (sessionFontAsset.containsKey(target))
            sessionFontAsset.put(created,
                    sessionFontAsset.get(target));
        if (sessionCursorBlink.containsKey(target))
            sessionCursorBlink.put(created,
                    sessionCursorBlink.get(target));
        if (host != null) {
            TerminalV14.HOST_IDS.put(created, host.optString("id"));
            TerminalHub.touchHost(this, host.optString("id"));
            final String command =
                    TerminalHub.buildConnectCommand(this, host);
            mainHandler.postDelayed(new Runnable() {
                @Override public void run() {
                    if (!destroyed) created.write(command);
                }
            }, 1200);
        }
        applySessionDisplay(created);
        applyTheme();
        refreshSessionTabs();
        logEvent("Session duplicated: "
                + (label != null ? label : "local session"));
    }

    /**
     * Connect via SFTP: the SFTP browser for this session's host.
     * A local session has no host, so it opens the app's SFTP
     * host picker instead.
     */
    private void connectViaSftp(TerminalSession target) {
        JSONObject host = hostForSession(target);
        if (host != null
                && "ssh".equals(host.optString("connType", "ssh"))) {
            Intent intent = new Intent(this,
                    TerminalHub.SftpActivity.class);
            intent.putExtra("host_id", host.optString("id"));
            startActivity(intent);
            logEvent("SFTP opened for session host: "
                    + host.optString("host"));
        } else {
            openHub("sftp");
        }
    }

    /** Change theme: per-session scheme picker (this pill only). */
    private void changeSessionTheme(final TerminalSession target) {
        final TerminalThemes.Scheme[] all = TerminalThemes.ALL;
        String current = sessionThemes.get(target);
        if (current == null || current.isEmpty()) current = themeName;
        String[] names = new String[all.length];
        int checked = -1;
        for (int i = 0; i < all.length; i++) {
            names[i] = all[i].name;
            if (all[i].name.equals(current)) checked = i;
        }
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.v23_change_theme))
                .setSingleChoiceItems(names, checked,
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int which) {
                                sessionThemes.put(target,
                                        all[which].name);
                                applyThemeToSession(target);
                                applyTheme();
                                refreshSessionTabs();
                                logEvent("Session theme: "
                                        + all[which].name);
                                d.dismiss();
                            }
                        })
                .setNegativeButton(getString(R.string.term_cancel),
                        null)
                .show();
    }

    /** Rename: pill label, persisted in the session snapshot. */
    private void renameSession(final TerminalSession target) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(16), dp(8), dp(16), dp(8));
        final EditText nameField = new EditText(this);
        String label = sessionLabels.get(target);
        if (label == null)
            label = "Local session " + (sessions.indexOf(target) + 1);
        nameField.setText(label);
        nameField.setSelection(nameField.getText().length());
        nameField.setSingleLine(true);
        form.addView(nameField);
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.v23_rename))
                .setView(form)
                .setPositiveButton(getString(R.string.term_save),
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int w) {
                                String name = nameField.getText()
                                        .toString().trim();
                                if (!name.isEmpty()) {
                                    sessionLabels.put(target, name);
                                    // refreshSessionTabs persists
                                    // label/host/theme snapshot.
                                    refreshSessionTabs();
                                    TerminalV14.syncService(
                                            TerminalActivity.this);
                                    logEvent("Session renamed: "
                                            + name);
                                }
                            }
                        })
                .setNegativeButton(getString(R.string.term_cancel),
                        null)
                .show();
    }

    /** Apply a session's own font size/face/cursor-blink/theme. */
    private void applySessionDisplay(TerminalSession target) {
        if (terminalView == null || target == null) return;
        Integer px = sessionFontPx.get(target);
        terminalView.setTextSize(px != null ? px : (int) fontSizePx);
        terminalView.setTypeface(currentTypeface());
        String blink = sessionCursorBlink.get(target);
        boolean blinkOn = blink == null ? cursorBlink
                : "on".equals(blink);
        terminalView.setTerminalCursorBlinkerRate(blinkOn ? 500 : 0);
        terminalView.setTerminalCursorBlinkerState(blinkOn, true);
    }

    private void switchSession(int index) {
        if (index < 0 || index >= sessions.size()) return;
        session = sessions.get(index);
        terminalView.attachSession(session);
        applySessionDisplay(session);
        applyTheme();
        terminalView.onScreenUpdated();
        refreshSessionTabs();
        terminalView.requestFocus();
    }

    private void closeCurrentSession() {
        if (session != null) closeSession(session);
    }

    private void closeSession(TerminalSession closing) {
        if (closing == null) return;
        boolean wasCurrent = closing == session;
        sessions.remove(closing);
        sessionLabels.remove(closing);
        sessionThemes.remove(closing);
        TerminalV14.HOST_IDS.remove(closing);
        sessionFontPx.remove(closing);
        sessionFontAsset.remove(closing);
        sessionCursorBlink.remove(closing);
        closing.finishIfRunning(); // onSessionFinished also handles removal
        TerminalV14.syncService(this);
        if (sessions.isEmpty()) {
            session = null;
            if (!destroyed) finish();
        } else if (wasCurrent) {
            switchSession(sessions.size() - 1);
        }
        refreshSessionTabs();
    }

    /** Python wizard: type the install command into the current session
     *  (creating one first if needed) so the user sees the progress. */
    private void runPythonWizard() {
        if (session == null) {
            startSession();
            if (session == null) return;
            // Give the login shell a moment to reach its prompt.
            mainHandler.postDelayed(new Runnable() {
                @Override public void run() { sendPythonInstall(); }
            }, 1200);
        } else {
            sendPythonInstall();
        }
        terminalView.requestFocus();
    }

    /** Current input prefix from the last transcript line. */
    private String currentPrefix() {
        try {
            TerminalEmulator emulator = session != null
                    ? session.getEmulator() : null;
            if (emulator == null) return "";
            String transcript = emulator.getScreen()
                    .getTranscriptText();
            if (transcript == null) return "";
            String[] lines = transcript.split("\n");
            for (int i = lines.length - 1; i >= 0; i--) {
                String line = lines[i].trim();
                if (line.isEmpty()) continue;
                int prompt = Math.max(line.lastIndexOf("$ "),
                        line.lastIndexOf("# "));
                String input = prompt >= 0
                        ? line.substring(prompt + 2).trim() : "";
                return input;
            }
        } catch (Exception ignored) { }
        return "";
    }

    private void showAutocomplete() {
        final String prefix = currentPrefix();
        List<String> candidates = TerminalV14
                .autocompleteCandidates(this, prefix);
        if (candidates.isEmpty()) {
            sendKey(KeyEvent.KEYCODE_TAB);
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.term_autocomplete))
                .setItems(candidates.toArray(new String[0]),
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int which) {
                                // Re-read to get the chosen text.
                                List<String> list = TerminalV14
                                        .autocompleteCandidates(
                                                TerminalActivity.this,
                                                prefix);
                                if (which < list.size() && session != null) {
                                    String chosen = list.get(which);
                                    if (!prefix.isEmpty()
                                            && chosen.startsWith(prefix)) {
                                        session.write(chosen.substring(
                                                prefix.length()));
                                    } else if (!prefix.isEmpty()) {
                                        session.write("\u0015" + chosen);
                                    } else {
                                        session.write(chosen);
                                    }
                                    terminalView.requestFocus();
                                }
                            }
                        })
                .setNegativeButton("TAB",
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int w) {
                                sendKey(KeyEvent.KEYCODE_TAB);
                            }
                        })
                .show();
    }

    private void showCommandHistory() {
        List<String> candidates = TerminalV14
                .autocompleteCandidates(this, "");
        if (candidates.isEmpty()) {
            Toast.makeText(this, getString(R.string.term_no_log_entries),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        final String[] items = candidates.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.v14_command_history))
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d,
                                                  int which) {
                        if (session != null) {
                            session.write(items[which]);
                            terminalView.requestFocus();
                        }
                    }
                })
                .show();
    }

    /** Run a configured volume/shake action; true when handled. */
    private boolean runConfiguredAction(String action) {
        if (action == null || "none".equals(action)) return false;
        if ("font_up".equals(action)) adjustFontSize(2f);
        else if ("font_down".equals(action)) adjustFontSize(-2f);
        else if ("toggle_keys".equals(action)) {
            extraKeysVisible = !extraKeysVisible;
            if (extraKeysContainer != null)
                extraKeysContainer.setVisibility(
                        extraKeysVisible && !aiCardOpen
                                ? View.VISIBLE : View.GONE);
            prefs.edit().putBoolean("extra_keys", extraKeysVisible)
                    .apply();
        } else if ("paste".equals(action)) pasteFromClipboard();
        else if ("autocomplete".equals(action)) showAutocomplete();
        else if ("new_session".equals(action)) startSession();
        else return false;
        return true;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && prefs != null) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP
                    && runConfiguredAction(prefs.getString(
                    "volume_up_action", "none")))
                return true;
            if (event.getKeyCode() == KeyEvent.KEYCODE_VOLUME_DOWN
                    && runConfiguredAction(prefs.getString(
                    "volume_down_action", "none")))
                return true;
            // v15 configurable hotkeys (Ctrl or Ctrl+Shift mode).
            String hotkey = TerminalV15.hotkeyAction(this, event);
            if (hotkey != null && runHotkey(hotkey)) return true;
            // A hardware key closes an active selection.
            if (interactionOverlay != null
                    && interactionOverlay.isSelectionActive()
                    && event.getKeyCode() != KeyEvent.KEYCODE_CTRL_LEFT
                    && event.getKeyCode() != KeyEvent.KEYCODE_CTRL_RIGHT
                    && event.getKeyCode() != KeyEvent.KEYCODE_ALT_LEFT
                    && event.getKeyCode() != KeyEvent.KEYCODE_ALT_RIGHT
                    && event.getKeyCode() != KeyEvent.KEYCODE_SHIFT_LEFT
                    && event.getKeyCode() != KeyEvent.KEYCODE_SHIFT_RIGHT)
                interactionOverlay.cancelSelection();
        }
        return super.dispatchKeyEvent(event);
    }

    private boolean runHotkey(String action) {
        if ("close_tab".equals(action)) {
            closeCurrentSession();
        } else if ("tab_left".equals(action)) {
            if (sessions.size() > 1) {
                int i = sessions.indexOf(session);
                switchSession((i - 1 + sessions.size()) % sessions.size());
            }
        } else if ("tab_right".equals(action)) {
            if (sessions.size() > 1) {
                int i = sessions.indexOf(session);
                switchSession((i + 1) % sessions.size());
            }
        } else if ("clone_tab".equals(action)) {
            cloneCurrentSession();
        } else if ("quick_connect".equals(action)) {
            showQuickConnect();
        } else if ("fullscreen".equals(action)) {
            toggleFullscreen();
        } else if ("search_scrollback".equals(action)) {
            searchScrollback();
        } else if ("new_tab".equals(action)) {
            startSession();
        } else {
            return false;
        }
        return true;
    }

    private void cloneCurrentSession() {
        if (session != null) duplicateSession(session);
    }

    private void toggleFullscreen() {
        fullscreen = !fullscreen;
        int vis = fullscreen ? View.GONE : View.VISIBLE;
        if (topBar != null) topBar.setVisibility(vis);
        if (aiCard != null && aiCardOpen) aiCard.setVisibility(vis);
        if (extraKeysContainer != null)
            extraKeysContainer.setVisibility(
                    fullscreen || !extraKeysVisible || aiCardOpen
                            ? View.GONE : View.VISIBLE);
        if (terminalView != null) terminalView.requestFocus();
    }

    private void showQuickConnect() {
        TerminalV15.showQuickConnect(this,
                new TerminalV15.QuickConnectCallback() {
                    @Override public void onQuickConnect(String label,
                                                         String command) {
                        final TerminalSession created =
                                startSession(label);
                        if (created != null) {
                            mainHandler.postDelayed(new Runnable() {
                                @Override public void run() {
                                    if (!destroyed)
                                        created.write(command);
                                }
                            }, 900);
                        }
                    }
                });
    }

    /** Find text in the scrollback and jump to its row. */
    private void searchScrollback() {
        final EditText field = new EditText(this);
        field.setHint("Search scrollback");
        field.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("Search scrollback")
                .setView(field)
                .setPositiveButton("Find",
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(
                                    DialogInterface d, int w) {
                                String needle = field.getText()
                                        .toString().trim()
                                        .toLowerCase(Locale.US);
                                if (needle.isEmpty() || session == null
                                        || session.getEmulator() == null)
                                    return;
                                com.termux.terminal.TerminalBuffer buffer =
                                        session.getEmulator().getScreen();
                                int transcript =
                                        buffer.getActiveTranscriptRows();
                                int rows = session.getEmulator().mRows;
                                int cols = session.getEmulator().mColumns;
                                for (int row = rows - 1;
                                     row >= -transcript; row--) {
                                    String text = buffer.getSelectedText(
                                            0, row, cols, row);
                                    if (text != null && text.toLowerCase(
                                            Locale.US).contains(needle)) {
                                        terminalView.setTopRow(
                                                Math.max(-transcript,
                                                        Math.min(0, row)));
                                        terminalView.invalidate();
                                        Toast.makeText(
                                                TerminalActivity.this,
                                                text.trim(),
                                                Toast.LENGTH_SHORT).show();
                                        return;
                                    }
                                }
                                Toast.makeText(TerminalActivity.this,
                                        "Not found", Toast.LENGTH_SHORT)
                                        .show();
                            }
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // Shake detection for the configured shake action.
    private android.hardware.SensorManager sensorManager;
    private android.hardware.SensorEventListener shakeListener;
    private long lastShakeAt = 0;

    private void registerShake() {
        if (prefs == null || "none".equals(prefs.getString(
                "shake_action", "none")))
            return;
        try {
            sensorManager = (android.hardware.SensorManager)
                    getSystemService(Context.SENSOR_SERVICE);
            if (sensorManager == null) return;
            android.hardware.Sensor accel = sensorManager
                    .getDefaultSensor(
                            android.hardware.Sensor.TYPE_ACCELEROMETER);
            if (accel == null) return;
            shakeListener =
                    new android.hardware.SensorEventListener() {
                        @Override public void onSensorChanged(
                                android.hardware.SensorEvent e) {
                            float x = e.values[0];
                            float y = e.values[1];
                            float z = e.values[2];
                            double magnitude = Math.sqrt(
                                    x * x + y * y + z * z);
                            long now = System.currentTimeMillis();
                            if (magnitude > 22
                                    && now - lastShakeAt > 1200) {
                                lastShakeAt = now;
                                runConfiguredAction(prefs.getString(
                                        "shake_action", "none"));
                            }
                        }
                        @Override public void onAccuracyChanged(
                                android.hardware.Sensor s, int accuracy) {
                        }
                    };
            sensorManager.registerListener(shakeListener, accel,
                    android.hardware.SensorManager.SENSOR_DELAY_UI);
        } catch (Exception ignored) { }
    }

    private void unregisterShake() {
        try {
            if (sensorManager != null && shakeListener != null)
                sensorManager.unregisterListener(shakeListener);
        } catch (Exception ignored) { }
        shakeListener = null;
    }

    private void sendPythonInstall() {
        if (session != null)
            session.write("pkg update && pkg install -y python\n");
    }

    // ------------------------------------------------------------------
    // Extra keys row (programmatic, no resources)
    // ------------------------------------------------------------------

    /**
     * Single flat 38dp accessory row above the keyboard: 48dp-wide 13sp
     * text keys in groups of four, horizontally scrollable, with pinned
     * "more" (3-column key grid popup) and "customize" (settings) buttons
     * at the right edge. Latched CTRL/ALT show in teal.
     */
    /**
     * v16 extra-keys bar, patterned on the screenshots: one flat
     * row of seven equal cells — wand (AI card), *** (snippets),
     * {} (autocomplete), paperclip (SFTP), shift/tab two-line,
     * Ctrl underlined, and the keyboard/... cell at the right in
     * a slightly darker segment. The ... state expands the grid
     * panel below the bar (arrows, Alt/Tab/Insert/Delete,
     * Home/PgUp/PgDn/End, symbol rows, then every remaining key).
     */
    private View buildExtraKeysRow() {
        extraKeysContainer = new LinearLayout(this);
        extraKeysContainer.setOrientation(LinearLayout.VERTICAL);
        extraKeysContainer.setBackgroundColor(Color.TRANSPARENT);
        extraKeysContainer.setVisibility(extraKeysVisible ? View.VISIBLE : View.GONE);
        populateExtraKeys();
        return extraKeysContainer;
    }

    /** Rebuild the bar after hub settings/custom keys changed. */
    private void rebuildExtraKeys() {
        if (extraKeysContainer == null) return;
        extraKeysContainer.removeAllViews();
        extraKeyButtons.clear();
        // Bar icons are recreated below; top-chrome icons (tagged)
        // stay registered for theme updates.
        chromeIcons.removeIf(icon -> icon.getTag() == null);
        ctrlButton = null;
        altButton = null;
        extraKeysContainer.setVisibility(
                extraKeysVisible && !aiCardOpen
                        ? View.VISIBLE : View.GONE);
        populateExtraKeys();
        applyTheme();
    }

    /**
     * Default key order (64 keys) kept in the expanded panel below
     * the screenshot rows, so no key from earlier versions is lost:
     * Shift+Tab, Ctrl, Esc, /, arrows, Alt, Tab, Insert, Delete,
     * Home, PgUp, PgDn, End, symbols, F1-F12, Ctrl combos.
     */
    private static final String[] DEFAULT_KEY_ORDER = {
            "⇧TAB", "CTRL", "ESC", "/", "←", "↑", "↓", "→", "ALT",
            "TAB", "INS", "DEL", "HOME", "PGUP", "PGDN", "END",
            "|", "\\", "?", "-", "|", ":", ";", "!", "~", "@", "$", "*",
            "^", "%", "=", "`", "<", ">", "(", ")", "{", "}", "[", 
            "]", "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8",
            "F9", "F10", "F11", "F12", "^_", "^W", "^R", "^XX",
            "^C", "^L", "^S", "^Z", "^X", "^G", "^N", "^P"};

    /** The 15 action keys that never repeat when held. */
    private static boolean isActionKey(String label) {
        return "Hide".equals(label) || "Close".equals(label)
                || "Snippets".equals(label) || "SFTP".equals(label)
                || "QC".equals(label) || "ALT".equals(label)
                || "CTRL".equals(label) || "Arrows".equals(label)
                || "HOME".equals(label) || "END".equals(label)
                || "Fullscreen".equals(label) || "AC".equals(label)
                || "Paste_password".equals(label)
                || "AI".equals(label) || "⇧TAB".equals(label);
    }

    private LinearLayout.LayoutParams cellParams() {
        // v18: 44dp cells (was 50) in the scrollable row, so
        // wand/***/{}/clip/shift-tab/Ctrl/Alt = 7x44 = 308dp fit
        // fully before the fixed 48dp keyboard cell at 360dp
        // (viewport 312dp) and 411dp; at 320dp Alt scrolls fully
        // into view thanks to the row end padding below.
        return new LinearLayout.LayoutParams(dp(44), dp(44));
    }

    private FrameLayout barCell(String description,
                                View.OnClickListener listener,
                                View.OnLongClickListener longListener) {
        FrameLayout cell = new FrameLayout(this);
        cell.setClickable(true);
        cell.setFocusable(false);
        cell.setContentDescription(description);
        if (listener != null) cell.setOnClickListener(listener);
        if (longListener != null) cell.setOnLongClickListener(longListener);
        return cell;
    }

    private TextView cellLabel(String text, float sizeSp) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(sizeSp);
        label.setTextColor(theme().text());
        label.setGravity(Gravity.CENTER);
        label.setIncludeFontPadding(false);
        return label;
    }

    private void addCentered(FrameLayout cell, View child,
                             int widthDp, int heightDp) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                dp(widthDp), dp(heightDp), Gravity.CENTER);
        cell.addView(child, lp);
    }

    private void populateExtraKeys() {
        TerminalThemes.Scheme t = theme();
        // v17 bottom bar (always LTR): a horizontally scrollable
        // row of 50dp keys on the left and the fixed keyboard/...
        // cell at the right end. First keys match the reference
        // screenshots (wand, ***, {}, paperclip, shift/tab, Ctrl);
        // scrolling reveals Alt, Esc, Tab, arrows and every other
        // previous key, so nothing is hidden or removed.
        LinearLayout barRow = new LinearLayout(this);
        barRow.setOrientation(LinearLayout.HORIZONTAL);
        barRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        barRow.setGravity(Gravity.CENTER_VERTICAL);
        barRow.setBackgroundColor(barSurface(t));
        extraKeysContainer.setLayoutDirection(
                View.LAYOUT_DIRECTION_LTR);
        extraKeysContainer.addView(barRow,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));

        extraKeysRow = new LinearLayout(this);
        extraKeysRow.setOrientation(LinearLayout.HORIZONTAL);
        extraKeysRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        extraKeysRow.setGravity(Gravity.CENTER_VERTICAL);
        // v18: end padding so the last keys scroll fully clear
        // of the fixed keyboard cell instead of ending clipped
        // underneath it (Alt was half-cut in v17).
        extraKeysRow.setPadding(0, 0, dp(16), 0);
        HorizontalScrollView keyScroll = new HorizontalScrollView(this);
        keyScroll.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        keyScroll.setHorizontalScrollBarEnabled(false);
        keyScroll.setClipToPadding(false);
        keyScroll.addView(extraKeysRow);
        barRow.addView(keyScroll, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        // Wand: Convert text to command with AI card.
        FrameLayout wand = barCell("Convert text to command with AI",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        showAiCard();
                    }
                }, null);
        IconView wandIcon = new IconView(this, IconView.WAND);
        wandIcon.setIconColor(t.text());
        chromeIcons.add(wandIcon);
        addCentered(wand, wandIcon, 24, 24);
        extraKeysRow.addView(wand, cellParams());

        // *** : snippets (long-press: command history).
        FrameLayout stars = barCell(getString(R.string.term_snippets),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        openHub("snippets");
                    }
                }, new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) {
                        showCommandHistory();
                        return true;
                    }
                });
        TextView starsLabel = cellLabel("***", 15f);
        starsLabel.setTypeface(Typeface.DEFAULT_BOLD);
        addCentered(stars, starsLabel, 44, 40);
        extraKeysRow.addView(stars, cellParams());

        // {} : autocomplete (long-press: command history).
        FrameLayout braces = barCell(
                getString(R.string.term_autocomplete),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        showAutocomplete();
                    }
                }, new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) {
                        showCommandHistory();
                        return true;
                    }
                });
        addCentered(braces, cellLabel("{}", 15f), 44, 40);
        extraKeysRow.addView(braces, cellParams());

        // Paperclip: SFTP attach/upload (long-press: paste).
        FrameLayout clip = barCell(getString(R.string.term_sftp),
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        openHub("sftp");
                    }
                }, new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) {
                        pasteFromClipboard();
                        return true;
                    }
                });
        IconView clipIcon = new IconView(this, IconView.CLIP);
        clipIcon.setIconColor(t.text());
        chromeIcons.add(clipIcon);
        addCentered(clip, clipIcon, 22, 22);
        extraKeysRow.addView(clip, cellParams());

        // shift over tab, two lines: Shift+Tab (long-press: Tab).
        FrameLayout shiftTab = barCell("Shift Tab",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        sendNamedKey("\u21e7TAB");
                    }
                }, new View.OnLongClickListener() {
                    @Override public boolean onLongClick(View v) {
                        sendKey(KeyEvent.KEYCODE_TAB);
                        return true;
                    }
                });
        TextView shiftTabLabel = cellLabel("shift\ntab", 12.5f);
        shiftTabLabel.setLineSpacing(0f, 0.95f);
        addCentered(shiftTab, shiftTabLabel, 44, 40);
        extraKeysRow.addView(shiftTab, cellParams());

        // Ctrl underlined (three-state). It stays visible and
        // functional in every state; the settings gear lives in
        // the top chrome now and never replaces Ctrl.
        ctrlCell = barCell("Ctrl", new View.OnClickListener() {
            @Override public void onClick(View v) {
                ctrlState = (ctrlState + 1) % 3;
                updateModifierButtons();
                if (terminalView != null)
                    terminalView.requestFocus();
            }
        }, null);
        ctrlBox = new LinearLayout(this);
        ctrlBox.setOrientation(LinearLayout.VERTICAL);
        ctrlBox.setGravity(Gravity.CENTER);
        ctrlLabel = cellLabel("Ctrl", 14.5f);
        ctrlBox.addView(ctrlLabel);
        ctrlUnderline = new View(this);
        ctrlUnderline.setBackgroundColor(t.subText());
        LinearLayout.LayoutParams underLp =
                new LinearLayout.LayoutParams(dp(24), dp(2));
        underLp.topMargin = dp(3);
        ctrlBox.addView(ctrlUnderline, underLp);
        addCentered(ctrlCell, ctrlBox, 44, 40);
        extraKeysRow.addView(ctrlCell, cellParams());

        // Alt underlined (three-state), next in the scroll row.
        FrameLayout altCell = barCell("Alt", new View.OnClickListener() {
            @Override public void onClick(View v) {
                altState = (altState + 1) % 3;
                updateModifierButtons();
                if (terminalView != null)
                    terminalView.requestFocus();
            }
        }, null);
        LinearLayout altBox = new LinearLayout(this);
        altBox.setOrientation(LinearLayout.VERTICAL);
        altBox.setGravity(Gravity.CENTER);
        altBarLabel = cellLabel("Alt", 14.5f);
        altBox.addView(altBarLabel);
        altBarUnderline = new View(this);
        altBarUnderline.setBackgroundColor(t.subText());
        LinearLayout.LayoutParams altUnderLp =
                new LinearLayout.LayoutParams(dp(20), dp(2));
        altUnderLp.topMargin = dp(3);
        altBox.addView(altBarUnderline, altUnderLp);
        addCentered(altCell, altBox, 44, 40);
        extraKeysRow.addView(altCell, cellParams());

        // Every remaining previous key stays in the scroll row:
        // Esc, Tab, arrows, then the rest of the 64-key default
        // order (navigation, symbols, F1-F12, Ctrl combos), AC
        // and user custom keys.
        java.util.LinkedHashSet<String> scrollKeys =
                new java.util.LinkedHashSet<>();
        scrollKeys.add("ESC");
        scrollKeys.add("TAB");
        scrollKeys.add("\u2190");
        scrollKeys.add("\u2191");
        scrollKeys.add("\u2193");
        scrollKeys.add("\u2192");
        for (String label : DEFAULT_KEY_ORDER) {
            if ("\u21e7TAB".equals(label) || "CTRL".equals(label)
                    || "ALT".equals(label)) continue;
            scrollKeys.add(label);
        }
        if (prefs != null && prefs.getBoolean("autocomplete", true))
            scrollKeys.add("AC");
        for (final String label : scrollKeys) {
            Button b = extraKeyButton(extraKeysRow, label);
            b.setTextSize(label.length() == 1
                    && "\u2190\u2191\u2193\u2192".contains(label)
                    ? 18f : 13f);
            b.setLayoutParams(new LinearLayout.LayoutParams(
                    dp(44), dp(44)));
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sendNamedKey(label);
                }
            });
            if (!isActionKey(label)) {
                addRepeat(b, new Runnable() {
                    @Override public void run() {
                        sendNamedKey(label);
                    }
                });
            }
        }
        try {
            org.json.JSONArray custom = new org.json.JSONArray(
                    prefs != null ? prefs.getString("custom_keys", "[]")
                            : "[]");
            for (int i = 0; i < custom.length(); i++) {
                org.json.JSONObject k = custom.optJSONObject(i);
                final String text = k != null
                        ? k.optString("text") : "";
                Button b = extraKeyButton(extraKeysRow,
                        k != null ? k.optString("label") : "?");
                b.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)));
                b.setMinWidth(dp(44));
                b.setPadding(dp(8), 0, dp(8), 0);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (session != null) session.write(text);
                        if (terminalView != null)
                            terminalView.requestFocus();
                    }
                });
            }
        } catch (Exception ignored) { }

        // Fixed right cell: keyboard icon when the soft keyboard
        // is hidden; ... when it is shown (tap expands the grid
        // panel); teal ... while expanded (tap collapses).
        // Long-press opens the full more-keys dialog.
        rightCell = barCell("Keyboard", new View.OnClickListener() {
            @Override public void onClick(View v) {
                onRightCellClick();
            }
        }, new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                showMoreKeys();
                return true;
            }
        });
        rightCell.setBackgroundColor(rightSurface(t));
        rightKeyboardIcon = new IconView(this, IconView.KEYBOARD);
        rightKeyboardIcon.setIconColor(t.text());
        chromeIcons.add(rightKeyboardIcon);
        addCentered(rightCell, rightKeyboardIcon, 26, 22);
        rightDots = cellLabel("\u2022\u2022\u2022", 15f);
        rightDots.setVisibility(View.GONE);
        addCentered(rightCell, rightDots, 44, 40);
        barRow.addView(rightCell, new LinearLayout.LayoutParams(
                dp(48), dp(44)));

        expandedPanel = buildExpandedPanel();
        expandedPanel.setVisibility(panelExpanded
                ? View.VISIBLE : View.GONE);
        extraKeysContainer.addView(expandedPanel,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
        updateModifierButtons();
        updateRightCell();
    }

    private int barSurface(TerminalThemes.Scheme t) {
        return TerminalThemes.mix(t.bg,
                t.isDark() ? 0xFFFFFFFF : 0xFF000000, 0.09f);
    }

    private int rightSurface(TerminalThemes.Scheme t) {
        return TerminalThemes.mix(t.bg,
                t.isDark() ? 0xFFFFFFFF : 0xFF000000, 0.045f);
    }

    /** Expanded extra-keys grid (screenshot rows first). */
    private LinearLayout buildExpandedPanel() {
        TerminalThemes.Scheme t = theme();
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        panel.setBackgroundColor(barSurface(t));

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(6), dp(2), dp(6), dp(10));

        String[][] rows = {
                {"←", "↑", "↓", "→"},
                {"Alt", "Tab", "Insert", "Delete"},
                {"Home", "Pg Up", "Pg Dn", "End"},
                {"|", "\\", "?", "-"},
                {"|", ":", ";", "!"},
                {"~", "@", "$", "*"}};
        for (String[] rowLabels : rows) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (final String label : rowLabels) {
                row.addView(panelKey(label), new LinearLayout.LayoutParams(
                        0, dp(50), 1f));
            }
            grid.addView(row);
        }

        TextView more = cellLabel("More keys", 11f);
        more.setTextColor(t.subText());
        more.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        more.setPadding(dp(10), dp(8), 0, dp(2));
        grid.addView(more);

        // Every remaining default key (F-keys, Ctrl combos, ...),
        // the AC key and user custom keys stay reachable here.
        List<String> rest = new ArrayList<>();
        for (String label : DEFAULT_KEY_ORDER) rest.add(label);
        if (prefs != null && prefs.getBoolean("autocomplete", true))
            rest.add("AC");
        addPanelKeyRows(grid, rest, 5, 44, 13f);
        try {
            org.json.JSONArray custom = new org.json.JSONArray(
                    prefs != null ? prefs.getString("custom_keys", "[]")
                            : "[]");
            if (custom.length() > 0) {
                TextView customTitle = cellLabel("Custom keys", 11f);
                customTitle.setTextColor(t.subText());
                customTitle.setGravity(
                        Gravity.START | Gravity.CENTER_VERTICAL);
                customTitle.setPadding(dp(10), dp(8), 0, dp(2));
                grid.addView(customTitle);
                LinearLayout row = null;
                for (int i = 0; i < custom.length(); i++) {
                    if (i % 5 == 0) {
                        row = new LinearLayout(this);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        grid.addView(row);
                    }
                    org.json.JSONObject k = custom.optJSONObject(i);
                    final String text = k != null
                            ? k.optString("text") : "";
                    Button b = extraKeyButton(row,
                            k != null ? k.optString("label") : "?");
                    b.setLayoutParams(new LinearLayout.LayoutParams(
                            0, dp(44), 1f));
                    b.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            if (session != null) session.write(text);
                            if (terminalView != null)
                                terminalView.requestFocus();
                        }
                    });
                }
            }
        } catch (Exception ignored) { }

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(grid);
        panel.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(336)));
        return panel;
    }

    private void addPanelKeyRows(LinearLayout grid, List<String> labels,
                                 int columns, int heightDp, float sizeSp) {
        LinearLayout row = null;
        for (int i = 0; i < labels.size(); i++) {
            if (i % columns == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(row);
            }
            final String label = labels.get(i);
            Button b = extraKeyButton(row, label);
            b.setTextSize(sizeSp);
            b.setLayoutParams(new LinearLayout.LayoutParams(
                    0, dp(heightDp), 1f));
            if ("CTRL".equals(label)) ctrlButton = b;
            if ("ALT".equals(label)) altButton = b;
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    sendNamedKey(label);
                }
            });
            if (!isActionKey(label)) {
                addRepeat(b, new Runnable() {
                    @Override public void run() {
                        sendNamedKey(label);
                    }
                });
            }
        }
    }

    /** One flat key in the expanded grid; Alt is underlined. */
    private View panelKey(final String label) {
        TerminalThemes.Scheme t = theme();
        boolean arrow = label.length() == 1
                && "←↑↓→".contains(label);
        FrameLayout cell = barCell(label, new View.OnClickListener() {
            @Override public void onClick(View v) {
                sendNamedKey(label);
            }
        }, null);
        if ("Alt".equals(label)) {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setGravity(Gravity.CENTER);
            altPanelLabel = cellLabel("Alt", 15f);
            box.addView(altPanelLabel);
            altUnderline = new View(this);
            altUnderline.setBackgroundColor(t.subText());
            LinearLayout.LayoutParams lp =
                    new LinearLayout.LayoutParams(dp(24), dp(2));
            lp.topMargin = dp(3);
            box.addView(altUnderline, lp);
            addCentered(cell, box, 56, 48);
        } else {
            addCentered(cell, cellLabel(label, arrow ? 20f : 15f),
                    72, 44);
        }
        if (!isActionKey(label.toUpperCase(Locale.US))) {
            // Hold-to-repeat for arrows/symbols, like the bar keys.
            final boolean[] fired = {false};
            final Runnable[] repeater = new Runnable[1];
            repeater[0] = new Runnable() {
                @Override public void run() {
                    fired[0] = true;
                    sendNamedKey(label);
                    int interval = prefs != null ? Math.max(20,
                            prefs.getInt("cursor_speed", 125)) : 125;
                    mainHandler.postDelayed(repeater[0], interval);
                }
            };
            cell.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View v,
                                                 MotionEvent event) {
                    if (event.getAction() == MotionEvent.ACTION_DOWN) {
                        fired[0] = false;
                        mainHandler.postDelayed(repeater[0], 500);
                        return false;
                    }
                    if (event.getAction() == MotionEvent.ACTION_UP
                            || event.getAction()
                            == MotionEvent.ACTION_CANCEL) {
                        mainHandler.removeCallbacks(repeater[0]);
                        return fired[0];
                    }
                    return false;
                }
            });
        }
        return cell;
    }

    // ---- keyboard / ... / expanded-panel state machine ----

    private void onRightCellClick() {
        if (panelExpanded) {
            // Teal ... : collapse the panel; keyboard stays hidden
            // and the cell becomes the keyboard icon again.
            panelExpanded = false;
            if (expandedPanel != null)
                expandedPanel.setVisibility(View.GONE);
            keyboardVisible = false;
        } else if (keyboardVisible) {
            // ... : hide the soft keyboard, expand the grid panel.
            panelExpanded = true;
            if (expandedPanel != null)
                expandedPanel.setVisibility(View.VISIBLE);
            hideKeyboardOnly();
            keyboardVisible = false;
        } else {
            // Keyboard icon: show the soft keyboard; cell -> ...
            showTerminalKeyboard();
        }
        updateRightCell();
    }

    private void updateRightCell() {
        if (rightDots == null || rightKeyboardIcon == null) return;
        boolean dots = keyboardVisible || panelExpanded;
        rightDots.setVisibility(dots ? View.VISIBLE : View.GONE);
        rightKeyboardIcon.setVisibility(dots ? View.GONE : View.VISIBLE);
        rightDots.setTextColor(panelExpanded
                ? theme().accent() : theme().text());
        if (rightCell != null)
            rightCell.setContentDescription(panelExpanded
                    ? "Collapse extra keys"
                    : keyboardVisible ? "Expand extra keys"
                    : "Show keyboard");
        // v17: Ctrl stays visible/functional while the panel is
        // expanded; the settings gear is in the top chrome.
        if (ctrlBox != null)
            ctrlBox.setVisibility(View.VISIBLE);
        if (ctrlCell != null)
            ctrlCell.setContentDescription("Ctrl");
    }

    private void showTerminalKeyboard() {
        if (terminalView == null) return;
        terminalView.requestFocus();
        InputMethodManager imm = (InputMethodManager)
                getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null)
            imm.showSoftInput(terminalView,
                    InputMethodManager.SHOW_IMPLICIT);
        keyboardVisible = true;
        updateRightCell();
    }

    private void hideKeyboardOnly() {
        InputMethodManager imm = (InputMethodManager)
                getSystemService(Context.INPUT_METHOD_SERVICE);
        View focus = getCurrentFocus();
        if (imm != null && focus != null)
            imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
        else if (imm != null && terminalView != null)
            imm.hideSoftInputFromWindow(
                    terminalView.getWindowToken(), 0);
    }

    // ---- Convert text to command with AI card ----

    private View buildAiCard() {
        TerminalThemes.Scheme t = theme();
        aiCard = new LinearLayout(this);
        aiCard.setOrientation(LinearLayout.VERTICAL);
        aiCard.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        aiCard.setBackground(pillDrawable(aiCardColor(t), 20));
        aiCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins(dp(10), dp(4), dp(10), dp(4));
        aiCard.setLayoutParams(cardLp);
        aiCard.setVisibility(View.GONE);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        aiTitle = new TextView(this);
        aiTitle.setText("Convert text to command with AI");
        aiTitle.setTextSize(16.5f);
        aiTitle.setTextColor(t.accent());
        titleRow.addView(aiTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = new TextView(this);
        close.setText("✕");
        close.setTextSize(13f);
        close.setTextColor(t.accent());
        close.setGravity(Gravity.CENTER);
        close.setContentDescription("Close");
        close.setClickable(true);
        close.setFocusable(false);
        close.setPadding(dp(10), dp(6), dp(2), dp(6));
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closeAiCard(); }
        });
        titleRow.addView(close);
        aiCard.addView(titleRow);

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams inputRowLp =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        inputRowLp.topMargin = dp(12);
        inputRow.setLayoutParams(inputRowLp);

        aiInput = new EditText(this);
        aiInput.setHint("example: monitor disk usage");
        aiInput.setHintTextColor(TerminalThemes.mix(t.accent(), t.bg,
                0.35f));
        aiInput.setTextColor(0xFFFFFFFF);
        aiInput.setTextSize(14.5f);
        aiInput.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        aiInput.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        aiInput.setSingleLine(true);
        aiInput.setBackground(pillDrawable(aiFieldColor(t), 10));
        aiInput.setPadding(dp(14), 0, dp(14), 0);
        aiInput.setImeOptions(android.view.inputmethod.EditorInfo
                .IME_ACTION_DONE);
        aiInput.setOnEditorActionListener(
                new TextView.OnEditorActionListener() {
                    @Override public boolean onEditorAction(
                            TextView v, int actionId, KeyEvent event) {
                        generateAiCommand();
                        return true;
                    }
                });
        inputRow.addView(aiInput, new LinearLayout.LayoutParams(
                0, dp(48), 1f));

        aiGenerate = new IconView(this, IconView.WAND);
        aiGenerate.setIconColor(t.accent());
        aiGenerate.setBackground(pillDrawable(aiFieldColor(t), 10));
        aiGenerate.setContentDescription("Generate command");
        // Small wand glyph centred in the button, not filling it.
        aiGenerate.setPadding(dp(14), dp(12), dp(14), dp(12));
        aiGenerate.setClickable(true);
        aiGenerate.setFocusable(false);
        aiGenerate.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                generateAiCommand();
            }
        });
        LinearLayout.LayoutParams genLp = new LinearLayout.LayoutParams(
                dp(52), dp(48));
        genLp.leftMargin = dp(8);
        inputRow.addView(aiGenerate, genLp);
        aiCard.addView(inputRow);

        // Editable result + insert/run/copy. Nothing is auto-run:
        // the command lands in the terminal for review first.
        aiResultRow = new LinearLayout(this);
        aiResultRow.setOrientation(LinearLayout.VERTICAL);
        aiResultRow.setVisibility(View.GONE);
        LinearLayout.LayoutParams resultLp =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        resultLp.topMargin = dp(12);
        aiResultRow.setLayoutParams(resultLp);
        aiResult = new EditText(this);
        aiResult.setTextSize(13.5f);
        aiResult.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        aiResult.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        aiResult.setTypeface(Typeface.MONOSPACE);
        aiResult.setTextColor(0xFFFFFFFF);
        aiResult.setBackground(pillDrawable(
                TerminalThemes.mix(t.bg, t.accent(), 0.18f), 10));
        aiResult.setPadding(dp(12), dp(9), dp(12), dp(9));
        aiResult.setSingleLine(false);
        aiResult.setMaxLines(3);
        aiResultRow.addView(aiResult, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionsLp =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsLp.topMargin = dp(10);
        actions.setLayoutParams(actionsLp);
        actions.addView(aiActionButton("Insert", new View.OnClickListener() {
            @Override public void onClick(View v) {
                insertAiCommand(false);
            }
        }));
        actions.addView(aiActionButton("Run", new View.OnClickListener() {
            @Override public void onClick(View v) {
                insertAiCommand(true);
            }
        }));
        actions.addView(aiActionButton("Copy", new View.OnClickListener() {
            @Override public void onClick(View v) {
                String command = aiResult.getText().toString().trim();
                if (command.isEmpty()) return;
                ClipboardManager cm = (ClipboardManager)
                        getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(
                        ClipData.newPlainText("command", command));
                Toast.makeText(TerminalActivity.this, "Copied",
                        Toast.LENGTH_SHORT).show();
            }
        }));
        aiResultRow.addView(actions);
        aiCard.addView(aiResultRow);

        aiNote = new TextView(this);
        aiNote.setText("On-device conversion (Persian / English) · "
                + "review the command before running it");
        aiNote.setTextSize(10.5f);
        aiNote.setTextColor(TerminalThemes.mix(t.accent(), t.bg, 0.25f));
        aiNote.setPadding(0, dp(10), 0, 0);
        aiCard.addView(aiNote);
        return aiCard;
    }

    private Button aiActionButton(String label,
                                  View.OnClickListener listener) {
        Button b = Ui.fixButton(new Button(this));
        b.setText(label);
        b.setTextSize(13.5f);
        b.setAllCaps(false);
        b.setFocusable(false);
        b.setTextColor(theme().accent());
        b.setBackground(pillDrawable(aiFieldColor(theme()), 10));
        b.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, dp(38), 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        b.setLayoutParams(lp);
        aiButtons.add(b);
        return b;
    }

    private int aiCardColor(TerminalThemes.Scheme t) {
        return TerminalThemes.mix(t.bg, t.accent(), 0.30f);
    }

    private int aiFieldColor(TerminalThemes.Scheme t) {
        return TerminalThemes.mix(t.bg, t.accent(), 0.42f);
    }

    private void showAiCard() {
        if (aiCard == null) return;
        aiCardOpen = true;
        panelExpanded = false;
        if (expandedPanel != null)
            expandedPanel.setVisibility(View.GONE);
        aiCard.setVisibility(View.VISIBLE);
        if (extraKeysContainer != null)
            extraKeysContainer.setVisibility(View.GONE);
        aiInput.requestFocus();
        InputMethodManager imm = (InputMethodManager)
                getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null)
            imm.showSoftInput(aiInput,
                    InputMethodManager.SHOW_IMPLICIT);
        keyboardVisible = true;
        updateRightCell();
    }

    private void closeAiCard() {
        aiCardOpen = false;
        if (aiCard != null) aiCard.setVisibility(View.GONE);
        if (extraKeysContainer != null)
            extraKeysContainer.setVisibility(
                    extraKeysVisible && !fullscreen
                            ? View.VISIBLE : View.GONE);
        showTerminalKeyboard();
    }

    private void generateAiCommand() {
        String request = aiInput != null
                ? aiInput.getText().toString().trim() : "";
        if (request.isEmpty()) {
            Toast.makeText(this,
                    "Describe the command, e.g. monitor disk usage",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        String command = TerminalV16.convert(request);
        aiResult.setText(command);
        aiResult.setSelection(command.length());
        aiResultRow.setVisibility(View.VISIBLE);
        logEvent("AI card converted a request to a command");
    }

    private void insertAiCommand(boolean run) {
        String command = aiResult != null
                ? aiResult.getText().toString().trim() : "";
        if (command.isEmpty()) {
            generateAiCommand();
            command = aiResult.getText().toString().trim();
            if (command.isEmpty()) return;
        }
        if (session == null) startSession();
        if (session != null) {
            session.write(command + (run ? "\n" : ""));
            logEvent(run ? "AI command inserted and run"
                    : "AI command inserted for review");
        }
        closeAiCard();
    }

    /** Recolour the v16 chrome from the active theme. */
    private void updateChromeColors(TerminalThemes.Scheme t) {
        if (extraKeysRow != null) {
            extraKeysRow.setBackgroundColor(barSurface(t));
            if (extraKeysRow.getParent() instanceof View)
                ((View) extraKeysRow.getParent())
                        .setBackgroundColor(barSurface(t));
            if (extraKeysRow.getParent() instanceof View
                    && ((View) extraKeysRow.getParent()).getParent()
                            instanceof View)
                ((View) ((View) extraKeysRow.getParent()).getParent())
                        .setBackgroundColor(barSurface(t));
        }
        if (expandedPanel != null)
            expandedPanel.setBackgroundColor(barSurface(t));
        if (rightCell != null)
            rightCell.setBackgroundColor(rightSurface(t));
        if (aiCard != null)
            aiCard.setBackground(pillDrawable(aiCardColor(t), 20));
        if (aiTitle != null) aiTitle.setTextColor(t.accent());
        if (aiInput != null) {
            aiInput.setBackground(pillDrawable(aiFieldColor(t), 10));
            aiInput.setHintTextColor(
                    TerminalThemes.mix(t.accent(), t.bg, 0.35f));
        }
        if (aiGenerate != null) {
            aiGenerate.setIconColor(t.accent());
            aiGenerate.setBackground(pillDrawable(aiFieldColor(t), 10));
        }
        if (aiResult != null)
            aiResult.setBackground(pillDrawable(
                    TerminalThemes.mix(t.bg, t.accent(), 0.18f), 10));
        if (aiNote != null)
            aiNote.setTextColor(
                    TerminalThemes.mix(t.accent(), t.bg, 0.25f));
        for (Button b : aiButtons) {
            b.setTextColor(t.accent());
            b.setBackground(pillDrawable(aiFieldColor(t), 10));
        }
        updateModifierButtons();
        updateRightCell();
    }

    /**
     * Own drawn chrome icons (no third-party assets): back
     * chevron, plus, download, magic wand, paperclip, keyboard,
     * settings gear and the session mark.
     */
    static final class IconView extends View {
        static final int BACK = 1;
        static final int PLUS = 2;
        static final int DOWNLOAD = 3;
        static final int WAND = 4;
        static final int CLIP = 5;
        static final int KEYBOARD = 6;
        static final int GEAR = 7;
        static final int SESSION = 8;
        // v23 session-pill menu icons (own drawn glyphs).
        static final int DUPLICATE = 9;
        static final int FOLDER = 10;
        static final int PALETTE = 11;
        static final int EDIT = 12;
        static final int GUIDE = 13;
        static final int CLOSE = 14;

        private final int type;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int color = 0xFFFFFFFF;

        IconView(Context context, int type) {
            super(context);
            this.type = type;
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        void setIconColor(int color) {
            this.color = color;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            // v17: glyph occupies only the padded content box and
            // is drawn smaller/thinner (white/light-gray, ~20-24dp)
            // instead of filling its button in bright green.
            float w = getWidth() - getPaddingLeft() - getPaddingRight();
            float h = getHeight() - getPaddingTop() - getPaddingBottom();
            float cx = getPaddingLeft() + w / 2f;
            float cy = getPaddingTop() + h / 2f;
            float u = Math.min(w, h) / 24f;
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.7f * u);
            Path path = new Path();
            switch (type) {
                case BACK:
                    path.moveTo(cx + 3.2f * u, cy - 6.4f * u);
                    path.lineTo(cx - 3.2f * u, cy);
                    path.lineTo(cx + 3.2f * u, cy + 6.4f * u);
                    canvas.drawPath(path, paint);
                    break;
                case PLUS:
                    canvas.drawLine(cx - 6f * u, cy, cx + 6f * u, cy,
                            paint);
                    canvas.drawLine(cx, cy - 6f * u, cx, cy + 6f * u,
                            paint);
                    break;
                case DOWNLOAD:
                    canvas.drawLine(cx, cy - 7f * u, cx, cy + 2.6f * u,
                            paint);
                    path.moveTo(cx - 4.4f * u, cy - 1.4f * u);
                    path.lineTo(cx, cy + 3f * u);
                    path.lineTo(cx + 4.4f * u, cy - 1.4f * u);
                    canvas.drawPath(path, paint);
                    canvas.drawLine(cx - 6f * u, cy + 7f * u,
                            cx + 6f * u, cy + 7f * u, paint);
                    break;
                case WAND:
                    paint.setStrokeWidth(2f * u);
                    canvas.drawLine(cx - 5.5f * u, cy + 6.5f * u,
                            cx + 2.5f * u, cy - 1.5f * u, paint);
                    paint.setStrokeWidth(1.5f * u);
                    sparkle(canvas, cx - 5.5f * u, cy - 5f * u, 2.6f * u);
                    sparkle(canvas, cx + 1.5f * u, cy - 7f * u, 2f * u);
                    sparkle(canvas, cx + 6.5f * u, cy - 0.5f * u, 2.3f * u);
                    break;
                case CLIP:
                    canvas.save();
                    canvas.rotate(35f, cx, cy);
                    RectF outer = new RectF(cx - 3.8f * u,
                            cy - 7.5f * u, cx + 3.8f * u, cy + 7.5f * u);
                    canvas.drawRoundRect(outer, 3.8f * u, 3.8f * u,
                            paint);
                    RectF inner = new RectF(cx - 1.7f * u,
                            cy - 4.5f * u, cx + 1.7f * u, cy + 5f * u);
                    canvas.drawRoundRect(inner, 2f * u, 2f * u, paint);
                    canvas.restore();
                    break;
                case KEYBOARD: {
                    RectF rect = new RectF(cx - 9f * u, cy - 6f * u,
                            cx + 9f * u, cy + 6f * u);
                    canvas.drawRoundRect(rect, 2f * u, 2f * u, paint);
                    paint.setStyle(Paint.Style.FILL);
                    for (int row = 0; row < 2; row++) {
                        for (int col = 0; col < 6; col++) {
                            canvas.drawCircle(
                                    cx + (-7.5f + col * 3f) * u,
                                    cy + (-3.2f + row * 3.4f) * u,
                                    0.85f * u, paint);
                        }
                    }
                    canvas.drawRect(cx - 4.5f * u, cy + 3.4f * u,
                            cx + 4.5f * u, cy + 4.9f * u, paint);
                    break;
                }
                case GEAR: {
                    for (int i = 0; i < 8; i++) {
                        double angle = Math.PI * i / 4d;
                        float x1 = cx + (float) Math.cos(angle)
                                * 5.4f * u;
                        float y1 = cy + (float) Math.sin(angle)
                                * 5.4f * u;
                        float x2 = cx + (float) Math.cos(angle)
                                * 7.8f * u;
                        float y2 = cy + (float) Math.sin(angle)
                                * 7.8f * u;
                        paint.setStrokeWidth(2.2f * u);
                        canvas.drawLine(x1, y1, x2, y2, paint);
                    }
                    paint.setStrokeWidth(1.9f * u);
                    canvas.drawCircle(cx, cy, 4.9f * u, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx, cy, 1.6f * u, paint);
                    break;
                }
                case SESSION: {
                    canvas.drawCircle(cx, cy, 5.6f * u, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx, cy, 1.8f * u, paint);
                    for (int i = 0; i < 3; i++) {
                        double angle = -Math.PI / 2d
                                + i * 2d * Math.PI / 3d;
                        canvas.drawCircle(
                                cx + (float) Math.cos(angle) * 8.4f * u,
                                cy + (float) Math.sin(angle) * 8.4f * u,
                                1.3f * u, paint);
                    }
                    break;
                }
                case DUPLICATE: {
                    // Two chasing circular arrows.
                    RectF arc = new RectF(cx - 7f * u, cy - 7f * u,
                            cx + 7f * u, cy + 7f * u);
                    canvas.drawArc(arc, -60f, 130f, false, paint);
                    canvas.drawArc(arc, 120f, 130f, false, paint);
                    path.moveTo(cx + 7.6f * u, cy - 4.6f * u);
                    path.lineTo(cx + 3.4f * u, cy - 5.2f * u);
                    path.lineTo(cx + 6.2f * u, cy - 1.4f * u);
                    canvas.drawPath(path, paint);
                    Path path2 = new Path();
                    path2.moveTo(cx - 7.6f * u, cy + 4.6f * u);
                    path2.lineTo(cx - 3.4f * u, cy + 5.2f * u);
                    path2.lineTo(cx - 6.2f * u, cy + 1.4f * u);
                    canvas.drawPath(path2, paint);
                    break;
                }
                case FOLDER: {
                    paint.setStyle(Paint.Style.FILL);
                    Path folder = new Path();
                    folder.moveTo(cx - 8f * u, cy - 5.5f * u);
                    folder.lineTo(cx - 2.5f * u, cy - 5.5f * u);
                    folder.lineTo(cx - 0.5f * u, cy - 3.2f * u);
                    folder.lineTo(cx + 8f * u, cy - 3.2f * u);
                    folder.lineTo(cx + 8f * u, cy + 6f * u);
                    folder.lineTo(cx - 8f * u, cy + 6f * u);
                    folder.close();
                    canvas.drawPath(folder, paint);
                    break;
                }
                case PALETTE: {
                    canvas.drawCircle(cx, cy, 7.6f * u, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx - 3.6f * u, cy - 2.6f * u,
                            1.5f * u, paint);
                    canvas.drawCircle(cx + 0.4f * u, cy - 4.4f * u,
                            1.5f * u, paint);
                    canvas.drawCircle(cx + 4f * u, cy - 1.6f * u,
                            1.5f * u, paint);
                    canvas.drawCircle(cx - 4.2f * u, cy + 2.4f * u,
                            1.5f * u, paint);
                    canvas.drawCircle(cx + 3.2f * u, cy + 3.8f * u,
                            2f * u, paint);
                    break;
                }
                case EDIT: {
                    path.moveTo(cx - 6.8f * u, cy + 6.8f * u);
                    path.lineTo(cx - 5.4f * u, cy + 2.2f * u);
                    path.lineTo(cx + 4.4f * u, cy - 7.6f * u);
                    path.lineTo(cx + 7.6f * u, cy - 4.4f * u);
                    path.lineTo(cx - 2.2f * u, cy + 5.4f * u);
                    path.close();
                    canvas.drawPath(path, paint);
                    canvas.drawLine(cx + 2.6f * u, cy - 5.8f * u,
                            cx + 5.8f * u, cy - 2.6f * u, paint);
                    break;
                }
                case GUIDE: {
                    canvas.drawCircle(cx, cy, 7.8f * u, paint);
                    RectF q = new RectF(cx - 3f * u, cy - 5f * u,
                            cx + 3f * u, cy + 1.4f * u);
                    canvas.drawArc(q, 180f, 235f, false, paint);
                    canvas.drawLine(cx + 0.2f * u, cy + 1.2f * u,
                            cx + 0.2f * u, cy + 2.8f * u, paint);
                    paint.setStyle(Paint.Style.FILL);
                    canvas.drawCircle(cx + 0.2f * u, cy + 5.4f * u,
                            1.3f * u, paint);
                    break;
                }
                case CLOSE:
                    canvas.drawLine(cx - 5.4f * u, cy - 5.4f * u,
                            cx + 5.4f * u, cy + 5.4f * u, paint);
                    canvas.drawLine(cx + 5.4f * u, cy - 5.4f * u,
                            cx - 5.4f * u, cy + 5.4f * u, paint);
                    break;
                default:
                    break;
            }
        }

        private void sparkle(Canvas canvas, float x, float y, float r) {
            canvas.drawLine(x - r, y, x + r, y, paint);
            canvas.drawLine(x, y - r, x, y + r, paint);
        }
    }

    /** Grouped more-keys grid: F1-F20, Ctrl combos, symbols, navigation. */
    private void showMoreKeys() {
        TerminalThemes.Scheme t = theme();
        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setBackgroundColor(t.surface());
        grid.setPadding(dp(8), dp(8), dp(8), dp(8));

        // Action row (15 keys, never repeat): Hide, Close, Snippets,
        // SFTP, QC, Alt, Ctrl, Arrows, Home, End, Fullscreen, AC,
        // Paste, Shift+Tab, Settings. Paste_password/AI are not
        // offered: passwords are never stored and there is no AI
        // account in MDAuto.
        addKeyGroup(grid, holder, "Actions",
                new String[]{"Hide", "Close", "Snippets", "SFTP", "QC",
                        "ALT", "CTRL", "Arrows", "HOME", "END",
                        "Fullscreen", "AC", "PASTE", "⇧TAB", "⚙"},
                null);
        addKeyGroup(grid, holder, "Control",
                new String[]{"ESC", "TAB", "ENTER", "BKSP", "INS",
                        "DEL", "⇧TAB", "PASTE", "Hide", "Close",
                        "Snippets", "SFTP"},
                null);
        addKeyGroup(grid, holder, "← ↑ ↓ →",
                new String[]{"←", "→", "↑", "↓", "HOME", "END",
                        "PGUP", "PGDN"},
                null);
        addKeyGroup(grid, holder, "F1–F20", fKeyLabels(), null);
        addKeyGroup(grid, holder, "Symbols",
                new String[]{"|", "/", ":", "-", "_", "&", "~", "+",
                        "=", ";", "$", "*", "^", "@", "%", "#", "!",
                        "`", "<", ">", "(", ")", "{", "}", "[", "]",
                        "'", ".", "\\", "?"},
                null);
        addKeyGroup(grid, holder, "CTRL", ctrlComboLabels(), null);
        try {
            org.json.JSONArray custom = new org.json.JSONArray(
                    prefs != null ? prefs.getString("custom_keys", "[]")
                            : "[]");
            if (custom.length() > 0) {
                String[] labels = new String[custom.length()];
                String[] texts = new String[custom.length()];
                for (int i = 0; i < custom.length(); i++) {
                    org.json.JSONObject k = custom.optJSONObject(i);
                    labels[i] = k != null ? k.optString("label") : "?";
                    texts[i] = k != null ? k.optString("text") : "";
                }
                addKeyGroup(grid, holder,
                        getString(R.string.term_custom_key_add), labels,
                        texts);
            }
        } catch (Exception ignored) { }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(grid);
        holder[0] = new AlertDialog.Builder(this)
                .setTitle(getString(R.string.term_more_keys))
                .setView(scroll)
                .setNegativeButton(getString(R.string.term_close), null)
                .show();
    }

    private String[] fKeyLabels() {
        String[] labels = new String[20];
        for (int i = 0; i < 20; i++) labels[i] = "F" + (i + 1);
        return labels;
    }

    private String[] ctrlComboLabels() {
        // 19 common Ctrl combinations from the scan.
        return new String[]{"^_", "^XX", "^Z", "^R", "^G", "^A",
                "^B", "^X", "^F", "^P", "^N", "^C", "^H", "^S", "^Q",
                "^U", "^W", "^L", "^D"};
    }

    private void addKeyGroup(LinearLayout grid, final AlertDialog[] holder,
                             String title, final String[] labels,
                             final String[] texts) {
        TerminalThemes.Scheme t = theme();
        TextView header = new TextView(this);
        header.setText(title);
        header.setTextColor(t.subText());
        header.setTextSize(12f);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        header.setPadding(dp(4), dp(10), 0, dp(4));
        grid.addView(header);
        LinearLayout currentRow = null;
        for (int i = 0; i < labels.length; i++) {
            if (i % 5 == 0) {
                currentRow = new LinearLayout(this);
                currentRow.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(currentRow);
            }
            final int index = i;
            Button b = Ui.fixButton(new Button(this));
            b.setText(labels[i]);
            b.setTextColor(t.text());
            b.setTextSize(13f);
            b.setAllCaps(false);
            b.setFocusable(false);
            b.setBackground(pillDrawable(t.bar(), 6));
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    if (texts != null) {
                        if (session != null) session.write(texts[index]);
                        if (terminalView != null) terminalView.requestFocus();
                    } else {
                        sendNamedKey(labels[index]);
                    }
                }
            });
            LinearLayout.LayoutParams lp =
                    new LinearLayout.LayoutParams(0, dp(44), 1f);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            currentRow.addView(b, lp);
        }
    }

    /** Send a key by its extra-keys label (F-keys, Ctrl combos, nav). */
    private void sendNamedKey(String label) {
        // v15 action keys (never repeat).
        if ("Hide".equals(label) || "⌨↓".equals(label)) {
            hideKeyboardOnly();
            keyboardVisible = false;
            updateRightCell();
            return;
        }
        if ("Alt".equals(label)) label = "ALT";
        else if ("Tab".equals(label)) label = "TAB";
        else if ("Insert".equals(label)) label = "INS";
        else if ("Delete".equals(label)) label = "DEL";
        else if ("Home".equals(label)) label = "HOME";
        else if ("End".equals(label)) label = "END";
        else if ("Pg Up".equals(label)) label = "PGUP";
        else if ("Pg Dn".equals(label)) label = "PGDN";
        if ("Close".equals(label)) { closeCurrentSession(); return; }
        if ("Snippets".equals(label)) { openHub("snippets"); return; }
        if ("QC".equals(label)) { showQuickConnect(); return; }
        if ("Fullscreen".equals(label)) { toggleFullscreen(); return; }
        if ("AC".equals(label)) { showAutocomplete(); return; }
        if ("AI".equals(label)) { showAiCard(); return; }
        if ("⚙".equals(label)) { openHub("settings"); return; }
        if ("CTRL".equals(label)) {
            ctrlState = (ctrlState + 1) % 3;
            updateModifierButtons();
            return;
        }
        if ("ALT".equals(label)) {
            altState = (altState + 1) % 3;
            updateModifierButtons();
            return;
        }
        if ("Arrows".equals(label)) {
            // Arrow cluster as its own small dialog.
            final AlertDialog[] holder = new AlertDialog[1];
            LinearLayout grid = new LinearLayout(this);
            grid.setOrientation(LinearLayout.VERTICAL);
            grid.setPadding(dp(8), dp(8), dp(8), dp(8));
            addKeyGroup(grid, holder, "← ↑ ↓ →",
                    new String[]{"←", "↑", "↓", "→", "HOME", "END",
                            "PGUP", "PGDN"}, null);
            holder[0] = new AlertDialog.Builder(this)
                    .setTitle("Arrows").setView(grid)
                    .setNegativeButton("Close", null).show();
            return;
        }
        if ("^_".equals(label)) {
            if (session != null) session.write("\u001f");
            clearModifiers();
            if (terminalView != null) terminalView.requestFocus();
            return;
        }
        if ("^XX".equals(label)) {
            if (session != null) session.write("\u0018\u0018");
            clearModifiers();
            if (terminalView != null) terminalView.requestFocus();
            return;
        }
        if (label.startsWith("F") && label.length() <= 3) {
            try {
                int n = Integer.parseInt(label.substring(1));
                if (n >= 1 && n <= 12) {
                    int[] codes = {KeyEvent.KEYCODE_F1, KeyEvent.KEYCODE_F2,
                            KeyEvent.KEYCODE_F3, KeyEvent.KEYCODE_F4,
                            KeyEvent.KEYCODE_F5, KeyEvent.KEYCODE_F6,
                            KeyEvent.KEYCODE_F7, KeyEvent.KEYCODE_F8,
                            KeyEvent.KEYCODE_F9, KeyEvent.KEYCODE_F10,
                            KeyEvent.KEYCODE_F11, KeyEvent.KEYCODE_F12};
                    sendKey(codes[n - 1]);
                    return;
                }
                // F13-F20: xterm shifted-function sequences.
                String[] seq = {"\u001b[1;2P", "\u001b[1;2Q", "\u001b[1;2R",
                        "\u001b[1;2S", "\u001b[15;2~", "\u001b[17;2~",
                        "\u001b[18;2~", "\u001b[19;2~"};
                if (n >= 13 && n <= 20 && session != null) {
                    session.write(seq[n - 13]);
                    clearModifiers();
                    if (terminalView != null) terminalView.requestFocus();
                    return;
                }
            } catch (NumberFormatException ignored) { }
        }
        if (label.startsWith("^") && label.length() == 2) {
            char c = label.charAt(1);
            if (c == '\\') {
                if (session != null) session.write("\u001c");
                clearModifiers();
                if (terminalView != null) terminalView.requestFocus();
            } else {
                writeControl(Character.toLowerCase(c));
            }
            return;
        }
        int code = -1;
        if ("←".equals(label)) code = KeyEvent.KEYCODE_DPAD_LEFT;
        else if ("↑".equals(label)) code = KeyEvent.KEYCODE_DPAD_UP;
        else if ("↓".equals(label)) code = KeyEvent.KEYCODE_DPAD_DOWN;
        else if ("→".equals(label)) code = KeyEvent.KEYCODE_DPAD_RIGHT;
        else if ("HOME".equals(label)) code = KeyEvent.KEYCODE_MOVE_HOME;
        else if ("END".equals(label)) code = KeyEvent.KEYCODE_MOVE_END;
        else if ("PGUP".equals(label)) code = KeyEvent.KEYCODE_PAGE_UP;
        else if ("PGDN".equals(label)) code = KeyEvent.KEYCODE_PAGE_DOWN;
        else if ("INS".equals(label)) code = KeyEvent.KEYCODE_INSERT;
        else if ("DEL".equals(label)) code = KeyEvent.KEYCODE_FORWARD_DEL;
        else if ("BKSP".equals(label)) code = KeyEvent.KEYCODE_DEL;
        else if ("ESC".equals(label)) code = KeyEvent.KEYCODE_ESCAPE;
        else if ("TAB".equals(label)) code = KeyEvent.KEYCODE_TAB;
        else if ("ENTER".equals(label)) code = KeyEvent.KEYCODE_ENTER;
        else if ("⇧TAB".equals(label)) {
            if (session != null) session.write("\u001b[Z");
            clearModifiers();
            if (terminalView != null) terminalView.requestFocus();
            return;
        } else if ("SFTP".equals(label)) {
            openHub("sftp");
            return;
        } else if ("PASTE".equals(label)) {
            pasteFromClipboard();
            return;
        } else if ("⌨↓".equals(label)) {
            InputMethodManager imm = (InputMethodManager)
                    getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && terminalView != null)
                imm.hideSoftInputFromWindow(
                        terminalView.getWindowToken(), 0);
            return;
        }
        if (code >= 0) {
            sendKey(code);
        } else if (session != null) {
            if (altDown) session.write("\u001b");
            session.write(label);
            clearModifiers();
            if (terminalView != null) terminalView.requestFocus();
        }
    }

    private void writeControl(char c) {
        if (session != null) session.write(String.valueOf((char) (c - 'a' + 1)));
        clearModifiers();
        if (terminalView != null) terminalView.requestFocus();
    }

    private Button baseButton(LinearLayout row, String label) {
        TerminalThemes.Scheme t = theme();
        Button b = Ui.fixButton(new Button(this));
        b.setText(label);
        b.setTextColor(t.text());
        b.setTextSize(13f);
        b.setAllCaps(false);
        b.setBackground(pillDrawable(t.surface(), 16));
        b.setFocusable(false); // keep keyboard focus on the TerminalView
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(14), 0, dp(14), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        lp.setMargins(dp(3), 0, dp(3), 0);
        row.addView(b, lp);
        return b;
    }

    /** Flat 44dp-wide accessory key (v18 cell width). */
    private Button extraKeyButton(LinearLayout row, String label) {
        TerminalThemes.Scheme t = theme();
        Button b = Ui.fixButton(new Button(this));
        b.setText(label);
        b.setTextColor(t.text());
        b.setTextSize(13f);
        b.setAllCaps(false);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setFocusable(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        row.addView(b, new LinearLayout.LayoutParams(dp(44), dp(44)));
        extraKeyButtons.add(b);
        return b;
    }

    private void addKeyButton(LinearLayout row, String label, final int keyCode) {
        Button b = extraKeyButton(row, label);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { sendKey(keyCode); }
        });
        addRepeat(b, new Runnable() {
            @Override public void run() { sendKey(keyCode); }
        });
    }

    /**
     * Extra-key timing: a normal tap fires on release (UP) through
     * the click listener. Holding for 500ms fires the first repeat,
     * then repeats every Cursor-speed ms (default 125) until release.
     * When a repeat fired, the release click is suppressed.
     */
    private void addRepeat(final Button button, final Runnable action) {
        final boolean[] fired = {false};
        final Runnable[] repeater = new Runnable[1];
        repeater[0] = new Runnable() {
            @Override public void run() {
                fired[0] = true;
                action.run();
                int interval = prefs != null
                        ? Math.max(20, prefs.getInt("cursor_speed", 125))
                        : 125;
                mainHandler.postDelayed(repeater[0], interval);
            }
        };
        button.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    fired[0] = false;
                    mainHandler.postDelayed(repeater[0], 500);
                    return false;
                }
                if (event.getAction() == MotionEvent.ACTION_UP
                        || event.getAction() == MotionEvent.ACTION_CANCEL) {
                    mainHandler.removeCallbacks(repeater[0]);
                    // Suppress the click when holding already fired.
                    return fired[0];
                }
                return false;
            }
        });
    }

    private void addTextButton(LinearLayout row, final String text) {
        Button b = extraKeyButton(row, text);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (session != null) {
                    if (altDown) session.write("\u001b");
                    session.write(text);
                    clearModifiers();
                }
                terminalView.requestFocus();
            }
        });
        addRepeat(b, new Runnable() {
            @Override public void run() {
                if (session != null) session.write(text);
            }
        });
    }

    /** Ctrl/Alt three-state toggle: off -> once -> locked -> off. */
    private Button addToggleButton(LinearLayout row, String label,
                                   final boolean isCtrl) {
        final Button b = extraKeyButton(row, label);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (isCtrl) ctrlState = (ctrlState + 1) % 3;
                else altState = (altState + 1) % 3;
                updateModifierButtons();
                if (terminalView != null) terminalView.requestFocus();
            }
        });
        return b;
    }

    private void updateModifierButtons() {
        TerminalThemes.Scheme t = theme();
        ctrlDown = ctrlState > 0;
        altDown = altState > 0;
        if (ctrlButton != null) {
            ctrlButton.setBackgroundColor(ctrlState == 2 ? t.accent()
                    : ctrlState == 1 ? t.modifier()
                    : Color.TRANSPARENT);
            ctrlButton.setText(ctrlState == 2 ? "CTRL•" : "CTRL");
        }
        if (altButton != null) {
            altButton.setBackgroundColor(altState == 2 ? t.accent()
                    : altState == 1 ? t.modifier()
                    : Color.TRANSPARENT);
            altButton.setText(altState == 2 ? "ALT•" : "ALT");
        }
        // v16 bar Ctrl (underlined) + expanded-panel Alt.
        if (ctrlLabel != null) {
            ctrlLabel.setText(ctrlState == 2 ? "Ctrl•" : "Ctrl");
            ctrlLabel.setTextColor(ctrlState > 0
                    ? t.accent() : t.text());
            ctrlLabel.setTypeface(ctrlState == 2
                    ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (ctrlUnderline != null)
            ctrlUnderline.setBackgroundColor(ctrlState > 0
                    ? t.accent() : t.subText());
        if (altPanelLabel != null) {
            altPanelLabel.setText(altState == 2 ? "Alt•" : "Alt");
            altPanelLabel.setTextColor(altState > 0
                    ? t.accent() : t.text());
            altPanelLabel.setTypeface(altState == 2
                    ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (altUnderline != null)
            altUnderline.setBackgroundColor(altState > 0
                    ? t.accent() : t.subText());
        // v17 scroll-row Alt (underlined, next to Ctrl).
        if (altBarLabel != null) {
            altBarLabel.setText(altState == 2 ? "Alt\u2022" : "Alt");
            altBarLabel.setTextColor(altState > 0
                    ? t.accent() : t.text());
            altBarLabel.setTypeface(altState == 2
                    ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (altBarUnderline != null)
            altBarUnderline.setBackgroundColor(altState > 0
                    ? t.accent() : t.subText());
    }

    /** One-shot modifiers clear after use; locked ones stay. */
    private void clearModifiers() {
        boolean changed = false;
        if (ctrlState == 1) { ctrlState = 0; changed = true; }
        if (altState == 1) { altState = 0; changed = true; }
        if (changed) updateModifierButtons();
        else { ctrlDown = ctrlState > 0; altDown = altState > 0; }
    }

    /** Send a special key through KeyHandler so app-cursor/keypad modes work. */
    private void sendKey(int keyCode) {
        if (session == null) { terminalView.requestFocus(); return; }
        int keyMod = 0;
        if (ctrlDown) keyMod |= KeyHandler.KEYMOD_CTRL;
        if (altDown) keyMod |= KeyHandler.KEYMOD_ALT;
        TerminalEmulator emulator = session.getEmulator();
        boolean cursorApp = emulator != null && emulator.isCursorKeysApplicationMode();
        boolean keypadApp = emulator != null && emulator.isKeypadApplicationMode();
        String code = KeyHandler.getCode(keyCode, keyMod, cursorApp, keypadApp);
        if (code != null) session.write(code);
        clearModifiers();
        terminalView.requestFocus();
    }

    // ------------------------------------------------------------------
    // Session startup
    // ------------------------------------------------------------------

    private TerminalSession startSession() {
        return startSession(null);
    }

    private TerminalSession startSession(String label) {
        if (destroyed) return null;
        if (progressBar != null && progressBar.getVisibility() == View.VISIBLE) {
            Toast.makeText(this, "Installing bootstrap, please wait",
                    Toast.LENGTH_SHORT).show();
            return null;
        }
        new File(homePath).mkdirs();
        new File(prefixPath, "tmp").mkdirs();

        File bash = new File(prefixPath, "bin/bash");
        boolean haveBash = bash.isFile();
        String defaultShell = haveBash ? bash.getAbsolutePath() : "/system/bin/sh";
        String shell = extra("shell", defaultShell);
        boolean usingBash = shell.endsWith("/bash") || shell.equals("bash");

        // TerminalSession/JNI passes args verbatim as argv to execvp(cmd, argv),
        // so argv[0] must be included. "-l" makes bash a login shell (sources
        // $PREFIX/etc/profile etc.).
        String[] args = getIntent().getStringArrayExtra("args");
        if (args == null) {
            args = usingBash ? new String[]{shell, "-l"} : new String[]{shell};
        }
        String cwd = extra("cwd", homePath);
        if (!new File(cwd).isDirectory()) cwd = homePath;

        String path = prefixPath + "/bin:" + prefixPath + "/bin/applets:/system/bin";
        List<String> env = new ArrayList<>();
        env.add("TERM=" + prefs.getString("term_type", "xterm-256color"));
        env.add("COLORTERM=truecolor");
        env.add("HOME=" + homePath);
        env.add("PREFIX=" + prefixPath);
        env.add("PATH=" + path);
        env.add("LD_LIBRARY_PATH=" + prefixPath + "/lib");
        env.add("TMPDIR=" + prefixPath + "/tmp");
        env.add("LANG=" + prefs.getString("term_locale", "en_US.UTF-8"));
        env.add("SHELL=" + shell);
        env.add("ANDROID_DATA=/data");
        env.add("ANDROID_ROOT=/system");
        env.add("ANDROID_STORAGE=/storage");
        env.add("EXTERNAL_STORAGE=/sdcard");
        env.add("MDAUTO_VERSION=24.0");
        env.add("MDAUTO__PREFIX=" + prefixPath);
        env.add("MDAUTO__HOME=" + homePath);
        env.add("TERMUX_VERSION=" + TERMUX_VERSION);
        env.add("TERMUX_APP__PACKAGE_NAME=com.mdauto");
        String agentSock = TerminalV15.agentSocket(this);
        if (!agentSock.isEmpty())
            env.add("SSH_AUTH_SOCK=" + agentSock);
        env.add("TERMUX_APP__VERSION_NAME=" + TERMUX_VERSION);
        env.add("PYTHONHOME=" + prefixPath);
        env.add("LD_PRELOAD=" + prefixPath + "/lib/libtermux-exec-ld-preload.so");
        env.add("TERMUX__PREFIX=" + prefixPath);
        env.add("TERMUX__HOME=" + homePath);
        env.add("TERMUX__ROOTFS=" + new File(prefixPath).getParent());
        if (Build.VERSION.SDK_INT >= 0) {
            env.add("ANDROID__BUILD_VERSION_SDK=" + Build.VERSION.SDK_INT);
        }

        statusText.setVisibility(View.GONE);
        TerminalSession created;
        try {
            created = new TerminalSession(shell, cwd, args,
                    env.toArray(new String[0]), scrollbackRows, this);
        } catch (Throwable t) {
            // e.g. UnsatisfiedLinkError if libtermux.so missing/wrong ABI.
            Log.e(TAG, "failed to create terminal session", t);
            statusText.setVisibility(View.VISIBLE);
            statusText.setText("Failed to start terminal: " + t
                    + "\n(libtermux.so missing or wrong ABI?)");
            logEvent("Session start failed: " + t);
            return null;
        }
        if (!sessions.contains(created)) sessions.add(created);
        if (label != null) sessionLabels.put(created, label);
        session = created;
        applyThemeToSession(created);
        terminalView.attachSession(session);
        refreshSessionTabs();
        TerminalV14.syncService(this);
        logEvent("Session started: "
                + (label != null ? label : "Local session " + sessions.size()));
        terminalView.requestFocus();
        InputMethodManager imm =
                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(terminalView, InputMethodManager.SHOW_IMPLICIT);
        keyboardVisible = true;
        updateRightCell();
        return created;
    }

    private String extra(String key, String fallback) {
        String v = getIntent() != null ? getIntent().getStringExtra(key) : null;
        return v != null ? v : fallback;
    }

    // ------------------------------------------------------------------
    // Hosts manager (SSH connections; password is prompted in-terminal
    // and never stored — connect runs through the local shell)
    // ------------------------------------------------------------------

    private JSONArray loadHosts() {
        try {
            return new JSONArray(prefs.getString("hosts", "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private void saveHosts(JSONArray hosts) {
        prefs.edit().putString("hosts", hosts.toString()).apply();
    }

    private void showHosts() {
        TerminalThemes.Scheme t = theme();
        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackgroundColor(t.bar());
        content.setPadding(dp(12), dp(8), dp(12), dp(12));

        Button add = dialogButton(content, "+ Add host", true);
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                showHostEditor(-1, null);
            }
        });

        JSONArray hosts = loadHosts();
        if (hosts.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No saved hosts yet. Add one to connect over SSH.");
            empty.setTextColor(t.subText());
            empty.setTextSize(14f);
            empty.setPadding(0, dp(12), 0, dp(4));
            content.addView(empty);
        }
        for (int i = 0; i < hosts.length(); i++) {
            final int index = i;
            final JSONObject host = hosts.optJSONObject(i);
            if (host == null) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(pillDrawable(t.surface(), 8));
            row.setPadding(dp(12), dp(8), dp(8), dp(8));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView label = new TextView(this);
            String labelText = host.optString("label");
            label.setText(labelText.isEmpty() ? host.optString("host") : labelText);
            label.setTextColor(t.text());
            label.setTextSize(16f);
            TextView detail = new TextView(this);
            detail.setText(host.optString("username") + "@" + host.optString("host")
                    + ":" + host.optInt("port", 22));
            detail.setTextColor(t.subText());
            detail.setTextSize(12f);
            texts.addView(label);
            texts.addView(detail);
            row.addView(texts, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button connect = smallDialogButton(row, "Connect", true);
            connect.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    connectToHost(host);
                }
            });
            Button edit = smallDialogButton(row, "Edit", false);
            edit.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    showHostEditor(index, host);
                }
            });
            Button delete = smallDialogButton(row, "Delete", false);
            delete.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    JSONArray updated = new JSONArray();
                    JSONArray all = loadHosts();
                    for (int j = 0; j < all.length(); j++) {
                        if (j != index) updated.put(all.optJSONObject(j));
                    }
                    saveHosts(updated);
                    logEvent("Host deleted: " + host.optString("host"));
                    if (holder[0] != null) holder[0].dismiss();
                    showHosts();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(6), 0, 0);
            content.addView(row, lp);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        holder[0] = new AlertDialog.Builder(this)
                .setTitle("Hosts")
                .setView(scroll)
                .setNegativeButton("Close", null)
                .show();
    }

    private void showHostEditor(final int index, JSONObject existing) {
        TerminalThemes.Scheme t = theme();
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackgroundColor(t.bar());
        content.setPadding(dp(16), dp(8), dp(16), dp(8));
        final EditText label = hostField(content, "Label (optional)",
                existing != null ? existing.optString("label") : "");
        final EditText host = hostField(content, "Host or IP",
                existing != null ? existing.optString("host") : "");
        final EditText port = hostField(content, "Port",
                existing != null ? String.valueOf(existing.optInt("port", 22)) : "22");
        port.setInputType(InputType.TYPE_CLASS_NUMBER);
        final EditText username = hostField(content, "Username",
                existing != null ? existing.optString("username") : "");
        final EditText keyPath = hostField(content, "Identity key path (optional)",
                existing != null ? existing.optString("key") : "");
        final EditText notes = hostField(content, "Notes (optional)",
                existing != null ? existing.optString("notes") : "");

        new AlertDialog.Builder(this)
                .setTitle(index < 0 ? "Add host" : "Edit host")
                .setView(content)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String hostValue = host.getText().toString().trim();
                        String userValue = username.getText().toString().trim();
                        int portValue;
                        try {
                            portValue = Integer.parseInt(
                                    port.getText().toString().trim());
                        } catch (NumberFormatException e) {
                            portValue = -1;
                        }
                        if (hostValue.isEmpty() || userValue.isEmpty()
                                || portValue < 1 || portValue > 65535) {
                            Toast.makeText(TerminalActivity.this,
                                    "Host, username and a valid port are required",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        try {
                            JSONObject entry = new JSONObject();
                            entry.put("label", label.getText().toString().trim());
                            entry.put("host", hostValue);
                            entry.put("port", portValue);
                            entry.put("username", userValue);
                            entry.put("key", keyPath.getText().toString().trim());
                            entry.put("notes", notes.getText().toString().trim());
                            JSONArray hosts = loadHosts();
                            if (index >= 0 && index < hosts.length()) {
                                hosts.put(index, entry);
                            } else {
                                hosts.put(entry);
                            }
                            saveHosts(hosts);
                            logEvent("Host saved: " + userValue + "@" + hostValue
                                    + ":" + portValue);
                        } catch (JSONException e) {
                            Log.e(TAG, "could not save host", e);
                        }
                        showHosts();
                    }
                })
                .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { showHosts(); }
                })
                .show();
    }

    private EditText hostField(LinearLayout parent, String hint, String value) {
        TerminalThemes.Scheme t = theme();
        EditText field = new EditText(this);
        field.setHint(hint);
        field.setText(value);
        field.setTextColor(t.text());
        field.setHintTextColor(t.subText());
        field.setTextSize(14f);
        field.setSingleLine(true);
        parent.addView(field, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return field;
    }

    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    /**
     * Connect in a new local session: install OpenSSH via pkg if the ssh
     * binary is missing, then run ssh. The password/passphrase is prompted
     * by ssh in the terminal itself and is never stored.
     */
    private void connectToHost(JSONObject host) {
        String label = host.optString("label");
        String hostName = host.optString("host");
        String username = host.optString("username");
        int port = host.optInt("port", 22);
        String key = host.optString("key");
        if (label.isEmpty()) label = hostName;
        final TerminalSession created = startSession(label);
        if (created == null) return;
        if (!host.optString("id").isEmpty())
            TerminalV14.HOST_IDS.put(created, host.optString("id"));
        StringBuilder command = new StringBuilder();
        command.append("command -v ssh >/dev/null 2>&1 || pkg install -y openssh; ");
        command.append("ssh -o StrictHostKeyChecking=accept-new -p ").append(port);
        if (!key.isEmpty()) command.append(" -i ").append(shellQuote(key));
        command.append(' ').append(shellQuote(username + "@" + hostName));
        command.append('\n');
        final String shellCommand = command.toString();
        logEvent("SSH connect: " + username + "@" + hostName + ":" + port
                + " (" + label + ")");
        // Give the login shell a moment to reach its prompt.
        mainHandler.postDelayed(new Runnable() {
            @Override public void run() {
                if (!destroyed) created.write(shellCommand);
            }
        }, 1200);
    }

    // ------------------------------------------------------------------
    // Terminal settings (theme, font, cursor, bell, bars, scrollback)
    // ------------------------------------------------------------------

    private Button dialogButton(LinearLayout parent, String label, boolean accent) {
        TerminalThemes.Scheme t = theme();
        Button b = Ui.fixButton(new Button(this));
        b.setText(label);
        b.setTextColor(accent ? Color.WHITE : t.text());
        b.setTextSize(14f);
        b.setAllCaps(false);
        b.setFocusable(false);
        b.setBackground(pillDrawable(accent ? t.accent() : t.surface(), 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.setMargins(0, dp(4), 0, dp(4));
        parent.addView(b, lp);
        return b;
    }

    private Button smallDialogButton(LinearLayout parent, String label, boolean accent) {
        TerminalThemes.Scheme t = theme();
        Button b = Ui.fixButton(new Button(this));
        b.setText(label);
        b.setTextColor(accent ? Color.WHITE : t.text());
        b.setTextSize(13f);
        b.setAllCaps(false);
        b.setFocusable(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(10), 0, dp(10), 0);
        b.setBackground(pillDrawable(accent ? t.accent() : t.bar(), 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
        lp.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(b, lp);
        return b;
    }

    private TextView sectionTitle(LinearLayout parent, String text) {
        TerminalThemes.Scheme t = theme();
        TextView title = new TextView(this);
        title.setText(text);
        title.setTextColor(t.subText());
        title.setTextSize(12f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(14), 0, dp(4));
        parent.addView(title);
        return title;
    }

    private void showSettings() {
        TerminalThemes.Scheme t = theme();
        final AlertDialog[] holder = new AlertDialog[1];
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackgroundColor(t.bar());
        content.setPadding(dp(16), dp(4), dp(16), dp(16));

        sectionTitle(content, "THEME");
        for (int i = 0; i < TerminalThemes.ALL.length; i++) {
            final int index = i;
            final TerminalThemes.Scheme candidate = TerminalThemes.ALL[i];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(pillDrawable(t.surface(), 8));
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            int[] dots = {candidate.bg, candidate.fg, candidate.accent(),
                    candidate.ansi[1], candidate.ansi[2]};
            for (int dotColor : dots) {
                View dot = new View(this);
                GradientDrawable circle = new GradientDrawable();
                circle.setShape(GradientDrawable.OVAL);
                circle.setColor(dotColor);
                dot.setBackground(circle);
                LinearLayout.LayoutParams dlp =
                        new LinearLayout.LayoutParams(dp(16), dp(16));
                dlp.setMarginEnd(dp(6));
                row.addView(dot, dlp);
            }
            TextView name = new TextView(this);
            name.setText(candidate.name + (candidate.name.equals(themeName) ? "   ✓" : ""));
            name.setTextColor(t.text());
            name.setTextSize(14f);
            row.addView(name, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    themeName = candidate.name;
                    prefs.edit().putString("theme_id", themeName).apply();
                    applyTheme();
                    logEvent("Theme changed: " + candidate.name);
                    if (holder[0] != null) holder[0].dismiss();
                    showSettings();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, dp(3), 0, dp(3));
            content.addView(row, lp);
        }

        sectionTitle(content, "FONT");
        LinearLayout fontRow = new LinearLayout(this);
        fontRow.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(fontRow);
        String[] families = {"Monospace", "Serif", "Sans"};
        for (int i = 0; i < families.length; i++) {
            final int index = i;
            Button b = smallDialogButton(fontRow, families[i], fontFamily == i);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    fontFamily = index;
                    prefs.edit().putInt("font_family", fontFamily).apply();
                    // setTextSize first: setTypeface needs the renderer it creates.
                    terminalView.setTextSize((int) fontSizePx);
                    terminalView.setTypeface(currentTypeface());
                    logEvent("Font family changed");
                    if (holder[0] != null) holder[0].dismiss();
                    showSettings();
                }
            });
        }
        LinearLayout sizeRow = new LinearLayout(this);
        sizeRow.setOrientation(LinearLayout.HORIZONTAL);
        sizeRow.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(sizeRow);
        Button smaller = smallDialogButton(sizeRow, "A-", false);
        smaller.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                adjustFontSize(-2f);
                if (holder[0] != null) holder[0].dismiss();
                showSettings();
            }
        });
        TextView sizeLabel = new TextView(this);
        sizeLabel.setText("  Size " + (int) fontSizePx + "px  ");
        sizeLabel.setTextColor(t.text());
        sizeLabel.setTextSize(14f);
        sizeRow.addView(sizeLabel);
        Button larger = smallDialogButton(sizeRow, "A+", false);
        larger.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                adjustFontSize(2f);
                if (holder[0] != null) holder[0].dismiss();
                showSettings();
            }
        });

        sectionTitle(content, "CURSOR STYLE");
        LinearLayout cursorRow = new LinearLayout(this);
        cursorRow.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(cursorRow);
        String[] cursorNames = {"Block", "Underline", "Bar"};
        int[] cursorValues = {TerminalEmulator.TERMINAL_CURSOR_STYLE_BLOCK,
                TerminalEmulator.TERMINAL_CURSOR_STYLE_UNDERLINE,
                TerminalEmulator.TERMINAL_CURSOR_STYLE_BAR};
        for (int i = 0; i < cursorNames.length; i++) {
            final int value = cursorValues[i];
            Button b = smallDialogButton(cursorRow, cursorNames[i],
                    cursorStyle == value);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    cursorStyle = value;
                    prefs.edit().putInt("cursor_style", cursorStyle).apply();
                    for (TerminalSession s : sessions) {
                        TerminalEmulator emulator = s.getEmulator();
                        if (emulator != null) emulator.setCursorStyle();
                    }
                    if (terminalView != null) terminalView.onScreenUpdated();
                    logEvent("Cursor style changed");
                    if (holder[0] != null) holder[0].dismiss();
                    showSettings();
                }
            });
        }

        sectionTitle(content, "OPTIONS");
        addSettingCheckBox(content, "Terminal bell", bellEnabled,
                new CheckBox.OnCheckedChangeListener() {
                    @Override public void onCheckedChanged(
                            android.widget.CompoundButton b, boolean checked) {
                        bellEnabled = checked;
                        prefs.edit().putBoolean("bell", checked).apply();
                        logEvent("Bell " + (checked ? "on" : "off"));
                    }
                });
        addSettingCheckBox(content, "Extra-keys bar", extraKeysVisible,
                new CheckBox.OnCheckedChangeListener() {
                    @Override public void onCheckedChanged(
                            android.widget.CompoundButton b, boolean checked) {
                        extraKeysVisible = checked;
                        prefs.edit().putBoolean("extra_keys", checked).apply();
                        if (extraKeysContainer != null)
                            extraKeysContainer.setVisibility(
                                    checked && !aiCardOpen
                                            ? View.VISIBLE : View.GONE);
                        logEvent("Extra-keys bar " + (checked ? "shown" : "hidden"));
                    }
                });
        addSettingCheckBox(content, "Keep screen on", keepScreenOn,
                new CheckBox.OnCheckedChangeListener() {
                    @Override public void onCheckedChanged(
                            android.widget.CompoundButton b, boolean checked) {
                        keepScreenOn = checked;
                        prefs.edit().putBoolean("keep_screen_on", checked).apply();
                        applyKeepScreenOn();
                        logEvent("Keep screen on " + (checked ? "on" : "off"));
                    }
                });

        sectionTitle(content, "SCROLLBACK (NEW SESSIONS)");
        LinearLayout scrollRow = new LinearLayout(this);
        scrollRow.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(scrollRow);
        int[] scrollChoices = {500, 2000, 5000, 10000};
        for (int choice : scrollChoices) {
            final int value = choice;
            Button b = smallDialogButton(scrollRow, String.valueOf(value),
                    scrollbackRows == value);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    scrollbackRows = value;
                    prefs.edit().putInt("scrollback_rows", value).apply();
                    logEvent("Scrollback set to " + value + " rows");
                    if (holder[0] != null) holder[0].dismiss();
                    showSettings();
                }
            });
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        holder[0] = new AlertDialog.Builder(this)
                .setTitle("Terminal settings")
                .setView(scroll)
                .setPositiveButton("Done", null)
                .show();
    }

    private void addSettingCheckBox(LinearLayout parent, String label, boolean checked,
                                    CheckBox.OnCheckedChangeListener listener) {
        TerminalThemes.Scheme t = theme();
        CheckBox box = new CheckBox(this);
        box.setText(label);
        box.setTextColor(t.text());
        box.setTextSize(14f);
        box.setChecked(checked);
        box.setOnCheckedChangeListener(listener);
        parent.addView(box);
    }

    // ------------------------------------------------------------------
    // Session logs viewer
    // ------------------------------------------------------------------

    private void showLogs() {
        TerminalThemes.Scheme t = theme();
        final String log = prefs.getString("session_log", "");
        TextView text = new TextView(this);
        text.setText(log.isEmpty() ? "No log entries yet." : log);
        text.setTextColor(t.text());
        text.setTextSize(12f);
        text.setTypeface(Typeface.MONOSPACE);
        text.setPadding(dp(16), dp(12), dp(16), dp(12));
        text.setBackgroundColor(t.bar());
        ScrollView scroll = new ScrollView(this);
        scroll.addView(text);
        new AlertDialog.Builder(this)
                .setTitle("Session logs")
                .setView(scroll)
                .setPositiveButton("Copy", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        ClipboardManager cm = (ClipboardManager)
                                getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null)
                            cm.setPrimaryClip(ClipData.newPlainText("terminal-log", log));
                        Toast.makeText(TerminalActivity.this, "Logs copied",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Clear", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        prefs.edit().remove("session_log").apply();
                        Toast.makeText(TerminalActivity.this, "Logs cleared",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    // ------------------------------------------------------------------
    // Bootstrap extraction (reimplemented installer semantics)
    // ------------------------------------------------------------------

    private boolean isBootstrapInstalled(File prefixDir) {
        // bin/bash presence is a stronger signal than a non-empty dir: a
        // crashed partial extraction must be redone, not trusted.
        return new File(prefixDir, "bin/bash").isFile();
    }

    private void extractBootstrap(File prefixDir) throws Exception {
        File filesDir = prefixDir.getParentFile();
        File staging = new File(filesDir, "usr-staging");
        deleteRecursively(staging);
        deleteRecursively(prefixDir);
        if (!staging.mkdirs()) throw new IOException("cannot create " + staging);
        new File(homePath).mkdirs();

        ZipFile zip = openBootstrapZip();
        List<String[]> symlinks = new ArrayList<>();
        try {
            int total = zip.size();
            int done = 0;
            byte[] buffer = new byte[32768];
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                done++;
                if ((done & 0x7F) == 0 || done == total) {
                    final int pct = total > 0 ? (int) (done * 100L / total) : 100;
                    final int d = done, t = total;
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            progressBar.setProgress(pct);
                            statusText.setText("Installing terminal bootstrap… "
                                    + d + "/" + t + " files (" + pct + "%)");
                        }
                    });
                }
                // Zip-slip guard: entries must stay inside staging.
                File target = new File(staging, name);
                String stagingPath = staging.getCanonicalPath();
                if (!target.getCanonicalPath().startsWith(stagingPath + File.separator)
                        && !target.getCanonicalPath().equals(stagingPath)) {
                    throw new IOException("bootstrap entry escapes staging: " + name);
                }
                if (name.equals("SYMLINKS.txt")) {
                    BufferedReader r = new BufferedReader(new InputStreamReader(
                            zip.getInputStream(entry), "UTF-8"));
                    try {
                        String line;
                        while ((line = r.readLine()) != null) {
                            // Format: target←./relative/link/path (U+2190)
                            int sep = line.indexOf('\u2190');
                            if (sep < 0) throw new IOException("malformed symlink line: " + line);
                            String linkTarget = line.substring(0, sep);
                            String linkPath = line.substring(sep + 1);
                            symlinks.add(new String[]{linkTarget, linkPath});
                            File parent = new File(staging, linkPath).getParentFile();
                            if (parent != null) parent.mkdirs();
                        }
                    } finally {
                        r.close();
                    }
                } else if (entry.isDirectory()) {
                    target.mkdirs();
                } else {
                    File parent = target.getParentFile();
                    if (parent != null) parent.mkdirs();
                    InputStream in = zip.getInputStream(entry);
                    FileOutputStream out = new FileOutputStream(target);
                    try {
                        int n;
                        while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                    } finally {
                        out.close();
                        in.close();
                    }
                    if (name.startsWith("bin/") || name.startsWith("libexec/")
                            || name.equals("lib/apt/apt-helper")
                            || name.startsWith("lib/apt/methods/")) {
                        Os.chmod(target.getAbsolutePath(), 0700);
                    }
                }
            }
        } finally {
            zip.close();
        }

        if (symlinks.isEmpty()) throw new IOException("no SYMLINKS.txt in bootstrap");
        for (String[] link : symlinks) {
            File linkFile = new File(staging, link[1]);
            File parent = linkFile.getParentFile();
            if (parent != null) parent.mkdirs();
            if (linkFile.exists() || isSymlink(linkFile)) linkFile.delete();
            Os.symlink(link[0], linkFile.getAbsolutePath());
        }

        new File(staging, "tmp").mkdirs();
        writeTermuxEnv(staging);

        if (!staging.renameTo(prefixDir)) {
            throw new IOException("rename usr-staging -> usr failed");
        }
        Log.i(TAG, "bootstrap installed to " + prefixDir
                + " (" + symlinks.size() + " symlinks)");
    }

    /**
     * Bootstrap source, in order:
     *  1. assets/bootstrap-<abi>.zip (universal packaging, ABI selected via Build.SUPPORTED_ABIS) — copied to
     *     cacheDir first because ZipFile needs a real file for random access.
     *  2. libtermux-bootstrap.so in nativeLibraryDir (ELF + appended zip;
     *     ZipFile finds entries via the end-of-central-directory record).
     */
    private ZipFile openBootstrapZip() throws IOException {
        final String asset = bootstrapAsset();
        try {
            InputStream in = getAssets().open(asset);
            File cached = new File(getCacheDir(), asset);
            FileOutputStream out = new FileOutputStream(cached);
            try {
                byte[] buffer = new byte[32768];
                int n;
                while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            } finally {
                out.close();
                in.close();
            }
            return new ZipFile(cached);
        } catch (IOException assetError) {
            Log.w(TAG, "asset " + asset + " unavailable ("
                    + assetError.getMessage() + "), trying libtermux-bootstrap.so");
            File so = new File(getApplicationInfo().nativeLibraryDir,
                    "libtermux-bootstrap.so");
            if (!so.isFile()) {
                throw new IOException("no bootstrap: asset " + asset
                        + " missing and " + so + " not found");
            }
            return new ZipFile(so);
        }
    }

    /** etc/termux/termux.env: sourced by some Termux scripts/login. */
    private void writeTermuxEnv(File prefixDir) {
        try {
            File dir = new File(prefixDir, "etc/termux");
            dir.mkdirs();
            File envFile = new File(dir, "termux.env");
            FileOutputStream out = new FileOutputStream(envFile);
            try {
                String content =
                        "MDAUTO__PREFIX=" + prefixPath + "\n"
                        + "MDAUTO__HOME=" + homePath + "\n"
                        + "TERMUX__PREFIX=" + prefixPath + "\n"
                        + "TERMUX__HOME=" + homePath + "\n"
                        + "TERMUX_VERSION=" + TERMUX_VERSION + "\n"
                        + "PREFIX=" + prefixPath + "\n"
                        + "HOME=" + homePath + "\n";
                out.write(content.getBytes("UTF-8"));
            } finally {
                out.close();
            }
        } catch (IOException e) {
            Log.w(TAG, "could not write termux.env", e); // non-fatal
        }
    }

    private static boolean isSymlink(File f) {
        try {
            return !f.getAbsolutePath().equals(f.getCanonicalPath());
        } catch (IOException e) {
            return false;
        }
    }

    private static void deleteRecursively(File f) {
        if (f == null) return;
        // Do not follow symlinks into targets.
        if (isSymlink(f)) { f.delete(); return; }
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteRecursively(k);
        f.delete();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        if (TerminalV14.host == this) TerminalV14.host = null;
        // v16: leaving/back always detaches; sessions keep running
        // until their X, exit, or an explicit close/stop-all.
        boolean keepAlive = !sessions.isEmpty() && !closeAllRequested;
        if (keepAlive) {
            // Sessions stay in the store; the foreground service keeps
            // the process (and shells) alive with its notification.
            TerminalV14.syncService(this);
            logEvent("Terminal closed, " + sessions.size()
                    + " session(s) kept alive");
        } else {
            for (TerminalSession s : sessions) s.finishIfRunning();
            sessions.clear();
            sessionLabels.clear();
            sessionThemes.clear();
            TerminalV14.syncService(this);
        }
        session = null;
        if (toneGenerator != null) {
            toneGenerator.release();
            toneGenerator = null;
        }
        super.onDestroy();
    }

    // ---- TerminalSessionClient ----
    @Override public void onTextChanged(TerminalSession s) {
        if (terminalView != null && s == session) {
            terminalView.onScreenUpdated();
            if (interactionOverlay != null)
                interactionOverlay.invalidate();
        }
        // Snippet close-after-run: the marker line ends the tab.
        if (closeAfterSessions.contains(s)
                && System.currentTimeMillis() - lastMarkerCheck > 400) {
            lastMarkerCheck = System.currentTimeMillis();
            TerminalEmulator emulator = s.getEmulator();
            if (emulator != null) {
                String text = emulator.getScreen().getTranscriptText();
                if (text != null && text.contains("__MDAUTO_DONE_")) {
                    closeAfterSessions.remove(s);
                    final TerminalSession target = s;
                    mainHandler.postDelayed(new Runnable() {
                        @Override public void run() {
                            if (!destroyed) closeSession(target);
                        }
                    }, 600);
                }
            }
        }
    }
    @Override public void onTitleChanged(TerminalSession s) {
        if (s == session) updateSubtitle();
    }
    @Override public void onSessionFinished(TerminalSession s) {
        String label = sessionLabels.remove(s);
        sessionThemes.remove(s);
        TerminalV14.HOST_IDS.remove(s);
        TerminalV14.syncService(this);
        logEvent("Session finished: " + (label != null ? label : "local session"));
        sessions.remove(s);
        if (destroyed) return;
        if (sessions.isEmpty()) {
            session = null;
            finish();
        } else if (s == session) {
            switchSession(sessions.size() - 1);
        } else {
            refreshSessionTabs();
        }
    }
    @Override public void onCopyTextToClipboard(TerminalSession s, String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("terminal", text));
    }
    @Override public void onPasteTextFromClipboard(TerminalSession s) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip()
                && cm.getPrimaryClip().getItemCount() > 0) {
            CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
            if (t != null && session != null) session.write(t.toString());
        }
    }
    @Override public void onBell(TerminalSession s) {
        if ("off".equals(bellMode)) return;
        if ("vibrate".equals(bellMode) || "both".equals(bellMode)) {
            try {
                Vibrator vibrator = (Vibrator)
                        getSystemService(Context.VIBRATOR_SERVICE);
                if (vibrator != null) vibrator.vibrate(80);
            } catch (Exception ignored) { }
            if ("vibrate".equals(bellMode)) return;
        }
        try {
            if (toneGenerator == null) {
                toneGenerator = new ToneGenerator(
                        AudioManager.STREAM_NOTIFICATION, 60);
            }
            toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 150);
        } catch (RuntimeException e) {
            Log.w(TAG, "bell tone failed", e);
        }
    }
    @Override public void onColorsChanged(TerminalSession s) {
        if (terminalView != null && s == session) terminalView.onScreenUpdated();
    }
    @Override public void onTerminalCursorStateChange(boolean state) { }
    @Override public void setTerminalShellPid(TerminalSession s, int pid) {
        Log.i(TAG, "shell pid=" + pid);
    }
    @Override public Integer getTerminalCursorStyle() { return cursorStyle; }
    @Override public boolean hasLogLevelDebug() { return false; }
    @Override public boolean hasLogLevelVerbose() { return false; }

    // ---- TerminalViewClient ----
    @Override public float onScale(float scale) {
        if (!pinchZoom) return 1.0f;
        // Stepped pinch: >=1.25 one font step up, <=0.8 one down.
        pinchAccum = scale;
        if (pinchAccum >= 1.25f) {
            fontStep(1);
            return 1.0f;
        }
        if (pinchAccum <= 0.8f) {
            fontStep(-1);
            return 1.0f;
        }
        return scale;
    }

    // ---- TerminalV15.InteractionHost ----
    @Override public TerminalView terminalView() { return terminalView; }
    @Override public TerminalThemes.Scheme scheme() { return theme(); }
    @Override public void sendKeyCode(int keyCode) { sendKey(keyCode); }
    @Override public void sendArrowKeyCode(int keyCode) {
        // Directional-drag arrows (reference behaviour): snap
        // back to the bottom of the scrollback first, then send
        // the plain arrow key for the current cursor mode
        // (normal vs application). Up/Down are therefore shell
        // history / cursor keys, never scrollback or PageUp/
        // PageDown; Ctrl/Alt toggles do not modify them and
        // repeats do not churn focus or modifier UI.
        if (session == null) return;
        if (terminalView != null && terminalView.getTopRow() < 0) {
            terminalView.setTopRow(0);
            terminalView.invalidate();
        }
        TerminalEmulator emulator = session.getEmulator();
        boolean cursorApp = emulator != null
                && emulator.isCursorKeysApplicationMode();
        boolean keypadApp = emulator != null
                && emulator.isKeypadApplicationMode();
        String code = KeyHandler.getCode(keyCode, 0,
                cursorApp, keypadApp);
        if (code != null) session.write(code);
    }
    @Override public boolean clipboardHasText() {
        ClipboardManager cm = (ClipboardManager)
                getSystemService(Context.CLIPBOARD_SERVICE);
        return cm != null && cm.hasPrimaryClip()
                && cm.getPrimaryClip().getItemCount() > 0
                && cm.getPrimaryClip().getItemAt(0)
                .coerceToText(this) != null
                && cm.getPrimaryClip().getItemAt(0)
                .coerceToText(this).length() > 0;
    }
    @Override public void showKeyboard() {
        showTerminalKeyboard();
    }
    @Override public void fontStep(int direction) {
        adjustFontSize(direction > 0 ? 2f : -2f);
    }
    @Override public boolean pinchZoomEnabled() { return pinchZoom; }
    @Override public boolean twoFingerEnabled() {
        return prefs == null || prefs.getBoolean("swipe_cursor", true);
    }
    @Override public void onSingleTapUp(MotionEvent e) {
        if (panelExpanded) {
            panelExpanded = false;
            if (expandedPanel != null)
                expandedPanel.setVisibility(View.GONE);
        }
        showTerminalKeyboard();
    }
    @Override public boolean shouldBackButtonBeMappedToEscape() {
        // v16: Back always detaches the UI (session keeps running),
        // never sends Escape and never kills the session.
        return false;
    }
    @Override public boolean shouldEnforceCharBasedInput() { return charBasedInput; }
    @Override public boolean shouldUseCtrlSpaceWorkaround() { return false; }
    @Override public boolean isTerminalViewSelected() { return true; }
    @Override public void copyModeChanged(boolean copyMode) {
        // v15: selection is our overlay with theme colour, handles
        // and a floating menu anchored to the selection rect.
        if (selectionBar != null) selectionBar.setVisibility(View.GONE);
    }
    @Override public boolean onKeyDown(int keyCode, KeyEvent e, TerminalSession s) { return false; }
    @Override public boolean onKeyUp(int keyCode, KeyEvent e) {
        // One-shot CTRL/ALT from the extra-keys row applies to the next
        // hardware/IME key, then clears (TerminalView reads readControlKey/
        // readAltKey while handling the key down).
        clearModifiers();
        return false;
    }
    @Override public boolean onLongPress(MotionEvent e) {
        // The v15 overlay owns long-press; never start the built-in
        // selection (which inverts fg/bg instead of the theme colour).
        return true;
    }
    @Override public boolean readControlKey() { return ctrlDown; }
    @Override public boolean readAltKey() { return altDown; }
    @Override public boolean readShiftKey() { return false; }
    @Override public boolean readFnKey() { return false; }
    @Override public boolean onCodePoint(int codePoint, boolean ctrlDownArg, TerminalSession s) {
        return false;
    }
    @Override public void onEmulatorSet() {
        // Emulator may be created after the session starts (on first size);
        // make sure it carries the active theme + cursor style.
        applyThemeToSession(session);
        if (terminalView != null) terminalView.onScreenUpdated();
    }

    // ---- Logger callbacks (shared by both client interfaces) ----
    @Override public void logError(String tag, String msg) { Log.e(tag, msg); }
    @Override public void logWarn(String tag, String msg) { Log.w(tag, msg); }
    @Override public void logInfo(String tag, String msg) { Log.i(tag, msg); }
    @Override public void logDebug(String tag, String msg) { Log.d(tag, msg); }
    @Override public void logVerbose(String tag, String msg) { Log.v(tag, msg); }
    @Override public void logStackTraceWithMessage(String tag, String msg, Exception e) {
        Log.e(tag, msg, e);
    }
    @Override public void logStackTrace(String tag, Exception e) { Log.e(tag, "", e); }
}
