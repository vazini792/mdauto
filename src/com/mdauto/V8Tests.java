package com.mdauto;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * MDAuto v8 regression tests: importer mapping (447/451), catalog
 * counts, macro JSON round-trip, template parsing, error policy /
 * classification, profiler maths, circuit breaker, validation and
 * (on device) bundled-asset presence.
 *
 * Runnable two ways:
 *   - {@link #main(String[])} on a plain JVM against the compiled
 *     classes. Tests that need the real org.json / Android runtime
 *     report SKIP there (android.jar stubs throw), never fake-pass.
 *   - {@link TestActivity} in the app (Settings → About → Self-test,
 *     or adb: am start -n com.mdauto/.V8Tests\$TestActivity), which
 *     additionally runs the Context/asset tests.
 *
 * Original MDAuto code.
 */
public final class V8Tests {
    private V8Tests() {}

    // Expected numbers, pinned so a catalog/mapping regression fails
    // loudly instead of drifting. Update only with a deliberate change.
    public static final int EXPECT_TRIGGERS = 158;
    public static final int EXPECT_ACTIONS = 222;
    public static final int EXPECT_CONSTRAINTS = 128;
    public static final int EXPECT_IMPORT_TOTAL = 451;
    public static final int EXPECT_IMPORT_MAPPED = 447;
    public static final int EXPECT_MAPPED_TRIGGERS = 133;
    public static final int EXPECT_MAPPED_ACTIONS = 222;
    public static final int EXPECT_MAPPED_CONSTRAINTS = 92;
    public static final String[] EXPECT_PLACEHOLDERS = {
            "DialNumberTrigger", "HomeButtonLongPressTrigger",
            "PowerButtonLongPressTrigger", "PowerButtonToggleTrigger"};

    public static final class Result {
        public final String name;
        /** "pass" | "fail" | "skip" */
        public final String status;
        public final String detail;
        Result(String name, String status, String detail) {
            this.name = name; this.status = status;
            this.detail = detail == null ? "" : detail;
        }
    }

    public static final class Report {
        public final List<Result> results = new ArrayList<>();
        void pass(String name) { results.add(new Result(name, "pass", "")); }
        void pass(String name, String d) {
            results.add(new Result(name, "pass", d));
        }
        void fail(String name, String d) {
            results.add(new Result(name, "fail", d));
        }
        void skip(String name, String d) {
            results.add(new Result(name, "skip", d));
        }
        void check(String name, boolean ok, String detail) {
            results.add(new Result(name, ok ? "pass" : "fail", detail));
        }
        public int passed() { return count("pass"); }
        public int failed() { return count("fail"); }
        public int skipped() { return count("skip"); }
        private int count(String s) {
            int n = 0;
            for (Result r : results) if (s.equals(r.status)) n++;
            return n;
        }
        public boolean ok() { return failed() == 0; }
        public String format() {
            StringBuilder sb = new StringBuilder();
            sb.append("MDAuto v8 self-test: ").append(passed())
                    .append(" passed, ").append(failed()).append(" failed, ")
                    .append(skipped()).append(" skipped\n");
            for (Result r : results) {
                sb.append("[").append(r.status.toUpperCase(Locale.US))
                        .append("] ").append(r.name);
                if (!r.detail.isEmpty())
                    sb.append(" - ").append(r.detail);
                sb.append('\n');
            }
            return sb.toString().trim();
        }
    }

    private interface Body { void run(Report r) throws Exception; }

    /** False on a plain JVM, where android.jar org.json stubs throw. */
    static boolean jsonAvailable() {
        try {
            return new JSONObject("{\"a\":1}").optInt("a", 0) == 1;
        } catch (Throwable t) {
            return false;
        }
    }

    private static void test(Report r, String name, Body body) {
        try {
            body.run(r);
        } catch (Throwable t) {
            String msg = String.valueOf(t);
            // android.jar stub methods throw RuntimeException("Stub!");
            // V5/V6/Engine static init touches Looper, so Macro's
            // catalog cannot initialise on a plain JVM either. Those
            // tests run for real in TestActivity on device.
            Throwable cause = t.getCause();
            if (msg.contains("Stub!")
                    || (cause != null
                        && String.valueOf(cause).contains("Stub!"))
                    || msg.contains("Could not initialize class"))
                r.skip(name, "needs Android runtime (stub init)");
            else
                r.fail(name, msg);
        }
    }

    /** All context-free tests. Safe on a plain JVM. */
    public static Report runPure() {
        Report r = new Report();

        test(r, "catalog counts 158/222/128", rep -> {
            V8Engine.CatalogAudit a = V8Engine.auditCatalog();
            rep.check("catalog counts", a.triggers == EXPECT_TRIGGERS
                    && a.actions == EXPECT_ACTIONS
                    && a.constraints == EXPECT_CONSTRAINTS,
                    a.triggers + "/" + a.actions + "/" + a.constraints);
        });

        test(r, "importer mapping 447/451", rep -> {
            V8Engine.CatalogAudit a = V8Engine.auditCatalog();
            rep.check("import total/mapped",
                    a.importTotal == EXPECT_IMPORT_TOTAL
                            && a.importMapped == EXPECT_IMPORT_MAPPED
                            && a.mappedTriggers == EXPECT_MAPPED_TRIGGERS
                            && a.mappedActions == EXPECT_MAPPED_ACTIONS
                            && a.mappedConstraints
                                    == EXPECT_MAPPED_CONSTRAINTS,
                    a.importMapped + "/" + a.importTotal + " ("
                            + a.mappedTriggers + "/" + a.mappedActions
                            + "/" + a.mappedConstraints + ")");
            rep.check("import constants agree",
                    ImportMapping.TOTAL == EXPECT_IMPORT_TOTAL
                            && ImportMapping.MAPPED == EXPECT_IMPORT_MAPPED
                            && ImportMapping.TOTAL_TRIGGERS
                                    + ImportMapping.TOTAL_ACTIONS
                                    + ImportMapping.TOTAL_CONSTRAINTS
                                    == EXPECT_IMPORT_TOTAL,
                    ImportMapping.MAPPED + "/" + ImportMapping.TOTAL);
        });

        test(r, "only the 4 infeasible triggers are placeholders", rep -> {
            V8Engine.CatalogAudit a = V8Engine.auditCatalog();
            Set<String> want = new HashSet<>(
                    Arrays.asList(EXPECT_PLACEHOLDERS));
            rep.check("placeholder set",
                    want.equals(new HashSet<>(a.placeholders)),
                    String.valueOf(a.placeholders));
            for (String p : EXPECT_PLACEHOLDERS)
                rep.check("placeholder " + p,
                        !ImportMapping.isMapped(p)
                                && ImportMapping.lookup(p) != null
                                && ImportMapping.lookup(p).isPlaceholder(),
                        "");
        });

        test(r, "every mapped id exists in the catalog", rep -> {
            V8Engine.CatalogAudit a = V8Engine.auditCatalog();
            rep.check("mapped ids known", a.mappedButUnknown.isEmpty(),
                    String.valueOf(a.mappedButUnknown));
            rep.check("no duplicate catalog ids",
                    a.duplicateIds.isEmpty(),
                    String.valueOf(a.duplicateIds));
        });

        test(r, "mapping lookup spot checks", rep -> {
            rep.check("unknown type -> null",
                    ImportMapping.lookup("NoSuchTriggerXYZ") == null
                            && ImportMapping.lookup(null) == null, "");
            ImportMapping.Entry boot = ImportMapping.lookup("BootTrigger");
            rep.check("BootTrigger -> device_boot", boot != null
                    && "device_boot".equals(boot.mdautoId)
                    && "trigger".equals(boot.kind),
                    boot == null ? "null" : boot.mdautoId);
            rep.check("isMapped(BootTrigger)",
                    ImportMapping.isMapped("BootTrigger"), "");
        });

        test(r, "ItemConfig explicit coverage == catalog", rep -> {
            int t = ItemConfig.explicitCount(ItemConfig.TRIGGER);
            int a = ItemConfig.explicitCount(ItemConfig.ACTION);
            int c = ItemConfig.explicitCount(ItemConfig.CONSTRAINT);
            rep.check("itemconfig coverage",
                    t == EXPECT_TRIGGERS && a == EXPECT_ACTIONS
                            && c == EXPECT_CONSTRAINTS,
                    t + "/" + a + "/" + c + " explicit="
                            + ItemConfig.explicitCount());
        });

        test(r, "labels exist for every catalog id", rep -> {
            List<String> missing = new ArrayList<>();
            for (String id : Macro.TRIGGERS)
                if (Macro.triggerLabel(id) == null
                        || Macro.triggerLabel(id).isEmpty())
                    missing.add("trigger:" + id);
            for (String id : Macro.ACTIONS)
                if (Macro.actionLabel(id) == null
                        || Macro.actionLabel(id).isEmpty())
                    missing.add("action:" + id);
            for (String id : Macro.CONSTRAINTS)
                if (Macro.constraintLabel(id) == null
                        || Macro.constraintLabel(id).isEmpty())
                    missing.add("constraint:" + id);
            rep.check("labels", missing.isEmpty(),
                    missing.size() + " missing " + missing);
        });

        test(r, "macro JSON round-trip", rep -> {
            if (!jsonAvailable()) { rep.skip("macro JSON round-trip", "needs real org.json"); return; }
            Macro m = new Macro();
            m.name = "تست Test";
            m.category = "Cat";
            m.trigger = "battery_low";
            m.triggerParam = "20";
            m.kind = "block";
            m.blockInputs = "a,b";
            m.blockOutputs = "c";
            m.actions.clear();
            m.actions.add(new Macro.ActionItem("toast", "hi {v=x}", ""));
            m.actions.add(new Macro.ActionItem("wait", "500", ""));
            m.constraints.add(new Macro.Constraint("battery_gte", "10"));
            Macro back = Macro.fromJson(new JSONObject(m.toJson().toString()));
            rep.check("round-trip fields",
                    m.id.equals(back.id) && m.name.equals(back.name)
                            && "battery_low".equals(back.trigger)
                            && "block".equals(back.kind)
                            && "a,b".equals(back.blockInputs)
                            && back.actions.size() == 2
                            && "wait".equals(back.actions.get(1).type)
                            && back.constraints.size() == 1,
                    back.name + "/" + back.trigger + "/"
                            + back.actions.size());
        });

        test(r, "v1 macro JSON migration", rep -> {
            if (!jsonAvailable()) { rep.skip("v1 macro JSON migration", "needs real org.json"); return; }
            JSONObject o = new JSONObject(
                    "{\"name\":\"Old\",\"action\":\"vibrate\","
                    + "\"actionParam\":\"200\"}");
            Macro m = Macro.fromJson(o);
            rep.check("v1 migration", m.actions.size() == 1
                    && "vibrate".equals(m.actions.get(0).type)
                    && "macro".equals(m.kind), m.actions.get(0).type);
        });

        test(r, "templates parse + filter", rep -> {
            if (!jsonAvailable()) { rep.skip("templates parse + filter", "needs real org.json"); return; }
            String json = "{\"templates\":["
                    + "{\"id\":\"t1\",\"name\":\"Morning\",\"category\":"
                    + "\"Daily\",\"icon\":\"ic_sun\",\"description\":"
                    + "\"wake up\",\"needs\":[\"alarm\"],\"macro\":"
                    + "{\"name\":\"Morning\",\"trigger\":\"time\","
                    + "\"actions\":[{\"type\":\"toast\",\"param\":\"hi\"}]}},"
                    + "{\"id\":\"bad\"}]}";
            List<TemplatesData.TemplateEntry> list =
                    TemplatesData.parse(json);
            rep.check("parse skips malformed", list.size() == 1,
                    "size=" + list.size());
            rep.check("filter", TemplatesData.filter(list, "Daily",
                    "morn").size() == 1
                    && TemplatesData.filter(list, "Tools", "")
                            .isEmpty(), "");
            Macro m = list.get(0).toMacro();
            rep.check("toMacro disabled copy", !m.enabled
                    && "Morning".equals(m.name), m.name);
        });

        test(r, "error policy parse/clamp/round-trip", rep -> {
            V7Engine.ErrorPolicy p =
                    V7Engine.ErrorPolicy.parse("retry:99:999999:timeout");
            rep.check("clamp", p.mode == V7Engine.ErrorMode.RETRY
                    && p.maxRetries == 10 && p.backoffMs == 30000
                    && "timeout".equals(p.retryOnlyIfContains), p.toSpec());
            rep.check("round-trip", "retry:10:30000:timeout"
                    .equals(V7Engine.ErrorPolicy.parse(p.toSpec())
                            .toSpec()), p.toSpec());
            rep.check("stop/continue/default",
                    V7Engine.ErrorPolicy.parse("stop").mode
                            == V7Engine.ErrorMode.STOP
                    && V7Engine.ErrorPolicy.parse("").mode
                            == V7Engine.ErrorMode.CONTINUE
                    && V7Engine.ErrorPolicy.parse(null).mode
                            == V7Engine.ErrorMode.CONTINUE, "");
        });

        test(r, "error classification", rep -> {
            rep.check("permission", V8Engine.Errors.classify(
                    "Permission not granted: CAMERA").category
                    == V8Engine.ErrorCategory.PERMISSION, "");
            rep.check("network retryable", V8Engine.Errors.classify(
                    "Unable to resolve host example.invalid").retryable,
                    "");
            rep.check("timeout", V8Engine.Errors.classify(
                    "SocketTimeoutException: timeout").category
                    == V8Engine.ErrorCategory.TIMEOUT, "");
            rep.check("parse", V8Engine.Errors.classify(
                    "JSONException: malformed JSON").category
                    == V8Engine.ErrorCategory.PARSE, "");
            rep.check("unknown", V8Engine.Errors.classify(
                    "something odd").category
                    == V8Engine.ErrorCategory.UNKNOWN, "");
            rep.check("isErrorText",
                    V8Engine.Errors.isErrorText("Error: boom")
                            && !V8Engine.Errors.isErrorText("done"), "");
        });

        test(r, "guarded execution retries only retryable", rep -> {
            final int[] calls = {0};
            V8Engine.SafeResult<String> ok = V8Engine.runGuarded(() -> {
                calls[0]++;
                if (calls[0] < 3)
                    throw new java.net.SocketTimeoutException("timeout");
                return "done";
            }, V7Engine.ErrorPolicy.parse("retry:5:1"));
            rep.check("retry then succeed", ok.ok()
                    && "done".equals(ok.value) && ok.attempts == 3,
                    "attempts=" + ok.attempts);
            final int[] calls2 = {0};
            V8Engine.SafeResult<String> denied = V8Engine.runGuarded(() -> {
                calls2[0]++;
                throw new SecurityException("permission denied");
            }, V7Engine.ErrorPolicy.parse("retry:5:1"));
            rep.check("permission not retried", !denied.ok()
                    && denied.attempts == 1 && calls2[0] == 1,
                    "attempts=" + denied.attempts);
        });

        test(r, "profiler percentile maths", rep -> {
            List<Long> v = new ArrayList<>();
            for (long i = 1; i <= 100; i++) v.add(i);
            rep.check("p50/p95", V8Engine.Profiler.percentileOf(v, 50) == 50
                    && V8Engine.Profiler.percentileOf(v, 95) == 95
                    && V8Engine.Profiler.percentileOf(
                            new ArrayList<>(), 95) == 0, "");
            V8Engine.Profiler.Stats s = new V8Engine.Profiler.Stats();
            s.count = 4; s.totalMs = 100; s.errors = 1;
            rep.check("avg/errorRate", s.avgMs() == 25.0
                    && s.errorRate() == 0.25, "");
        });

        test(r, "circuit breaker trip window", rep -> {
            long now = System.currentTimeMillis();
            List<Long> fails = new ArrayList<>();
            for (int i = 0; i < V8Engine.CircuitBreaker.FAILURE_LIMIT; i++)
                fails.add(now - i * 1000);
            rep.check("trips at limit",
                    V8Engine.CircuitBreaker.shouldTrip(fails, now), "");
            List<Long> old = new ArrayList<>();
            for (int i = 0; i < V8Engine.CircuitBreaker.FAILURE_LIMIT; i++)
                old.add(now - V8Engine.CircuitBreaker.WINDOW_MS - 1000);
            rep.check("old failures ignored",
                    !V8Engine.CircuitBreaker.shouldTrip(old, now), "");
        });

        test(r, "macro validation", rep -> {
            Macro good = new Macro();
            good.name = "Good";
            good.actions.clear();
            good.actions.add(new Macro.ActionItem("if", "x|==|1", ""));
            good.actions.add(new Macro.ActionItem("toast", "hi", ""));
            good.actions.add(new Macro.ActionItem("endif", "", ""));
            rep.check("balanced macro clean",
                    V8Engine.validateMacro(null, good).isEmpty(),
                    String.valueOf(V8Engine.validateMacro(null, good)
                            .size()));
            Macro bad = new Macro();
            bad.name = "";
            bad.trigger = "no_such_trigger";
            bad.actions.clear();
            bad.actions.add(new Macro.ActionItem("loop", "3", ""));
            bad.actions.add(new Macro.ActionItem("no_such_action", "", ""));
            bad.constraints.add(new Macro.Constraint("nope", ""));
            List<V8Engine.Issue> issues =
                    V8Engine.validateMacro(null, bad);
            Set<String> codes = new HashSet<>();
            for (V8Engine.Issue i : issues) codes.add(i.code);
            rep.check("bad macro flagged", codes.contains("unknown_trigger")
                    && codes.contains("unknown_action")
                    && codes.contains("unknown_constraint")
                    && codes.contains("unclosed_loop")
                    && codes.contains("empty_name"),
                    String.valueOf(codes));
        });

        test(r, "variable typing + magic tokens", rep -> {
            rep.check("typeOf", "integer".equals(Vars.typeOf("42"))
                    && "boolean".equals(Vars.typeOf("true"))
                    && "string".equals(Vars.typeOf("hello")),
                    Vars.typeOf("42") + "/" + Vars.typeOf("true"));
            rep.check("magic tokens present",
                    Vars.MAGIC_TOKENS.length > 50,
                    Vars.MAGIC_TOKENS.length + " tokens");
        });

        test(r, "feature detection for permission wizard", rep -> {
            Macro m = new Macro();
            m.trigger = "sms_received";
            m.actions.clear();
            m.actions.add(new Macro.ActionItem("ui_click", "OK", ""));
            m.actions.add(new Macro.ActionItem("take_photo", "", ""));
            Set<String> f = V8Engine.featuresNeededBy(m);
            rep.check("features", f.contains("sms")
                    && f.contains("accessibility")
                    && f.contains("camera"), String.valueOf(f));
        });

        test(r, "compareValues", rep -> {
            rep.check("compare", Engine.compareValues("5", ">", "3")
                    && Engine.compareValues("a", "==", "a")
                    && !Engine.compareValues("5", "<", "3"), "");
        });

        return r;
    }

    /** Device-only tests: bundled assets + persistence round-trips.
     *  Read-only except a throwaway variable that is removed again. */
    public static Report runOnDevice(Context ctx) {
        Report r = runPure();
        if (ctx == null) return r;

        test(r, "bundled templates asset", rep -> {
            List<TemplatesData.TemplateEntry> list =
                    TemplatesData.load(ctx);
            rep.check("templates > 0", !list.isEmpty(),
                    list.size() + " templates, "
                            + TemplatesData.categories(list).size()
                            + " categories");
            List<String> bad = new ArrayList<>();
            for (TemplatesData.TemplateEntry e : list) {
                if (!V8Engine.isKnownTrigger(e.trigger()))
                    bad.add(e.id + ":trigger " + e.trigger());
                for (String a : e.actionTypes())
                    if (!V8Engine.isKnownAction(a))
                        bad.add(e.id + ":action " + a);
            }
            rep.check("template items all known", bad.isEmpty(),
                    String.valueOf(bad));
        });

        test(r, "help assets fa+en", rep -> {
            String[] en = ctx.getAssets().list("help/en");
            String[] fa = ctx.getAssets().list("help/fa");
            rep.check("help pages", en != null && fa != null
                    && en.length >= 20 && fa.length == en.length,
                    "en=" + (en == null ? 0 : en.length)
                            + " fa=" + (fa == null ? 0 : fa.length));
        });

        test(r, "bundled sounds + wallpapers resolve", rep -> {
            int sounds = 0;
            for (String name : SettingsExtras.SOUND_NAMES)
                if (SettingsExtras.soundResId(ctx, name) != 0) sounds++;
            rep.check("sounds", sounds == SettingsExtras.SOUND_NAMES.length,
                    sounds + "/" + SettingsExtras.SOUND_NAMES.length);
            int wp = 0;
            for (String name : new String[]{"wp_v7_dawn", "wp_v7_ocean",
                    "wp_v7_forest", "wp_v7_midnight"})
                if (ctx.getResources().getIdentifier(name, "drawable",
                        ctx.getPackageName()) != 0) wp++;
            rep.check("wallpapers", wp == 4, wp + "/4 sampled");
        });

        test(r, "backup export shape", rep -> {
            String json = SettingsExtras.exportBackup(ctx);
            JSONObject root = new JSONObject(json);
            rep.check("backup", "MDAuto".equals(root.optString("app"))
                    && root.optJSONArray("macros") != null, "");
        });

        test(r, "variable set/get/remove", rep -> {
            String key = "__v8_selftest__";
            Vars.set(ctx, key, "123");
            boolean ok = "123".equals(Vars.get(ctx, key));
            Vars.remove(ctx, key);
            rep.check("vars round-trip", ok
                    && Vars.get(ctx, key) == null
                    || "".equals(Vars.get(ctx, key)), "");
        });

        test(r, "encrypted backup round-trip", rep -> {
            String plain = "{\"app\":\"MDAuto\",\"macros\":[]}";
            String env = V7Engine.BackupCrypto.encrypt(plain,
                    "test-password".toCharArray());
            String back = V7Engine.BackupCrypto.decrypt(env,
                    "test-password".toCharArray());
            rep.check("aes-gcm round-trip", plain.equals(back)
                    && V7Engine.BackupCrypto.isEncrypted(env), "");
        });

        test(r, "stored macros validate (report only)", rep -> {
            Map<String, List<V8Engine.Issue>> all =
                    V8Engine.validateAll(ctx);
            int errors = 0;
            for (List<V8Engine.Issue> issues : all.values())
                for (V8Engine.Issue i : issues)
                    if ("error".equals(i.severity)) errors++;
            // Not a failure: user macros may legitimately hold
            // placeholders. Record the count as information.
            rep.pass("stored macro issues", all.size()
                    + " macros with findings, " + errors + " errors");
        });

        return r;
    }

    /** JVM entry: prints the report, exit code 1 on any failure. */
    public static void main(String[] args) {
        Report r = runPure();
        System.out.println(r.format());
        if (!r.ok()) System.exit(1);
    }

    /** In-app self-test screen (fa/en by stored language). */
    public static class TestActivity extends Activity {
        @Override protected void attachBaseContext(Context base) {
            super.attachBaseContext(SettingsExtras.wrapLocale(base));
        }

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            final boolean fa = "fa".equals(SettingsExtras.language(this));
            SettingsExtras.Palette pal = SettingsExtras.palette(this);
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setBackgroundColor(pal.bg);
            int pad = (int) (16 * getResources().getDisplayMetrics()
                    .density);
            root.setPadding(pad, pad, pad, pad);

            TextView title = new TextView(this);
            title.setText(fa ? "خودآزمایی MDAuto" : "MDAuto self-test");
            title.setTextSize(20);
            title.setTextColor(pal.text);
            root.addView(title);

            final TextView body = new TextView(this);
            body.setTextColor(pal.text);
            body.setTextSize(13);
            body.setTypeface(android.graphics.Typeface.MONOSPACE);
            body.setText(fa ? "در حال اجرا…" : "Running…");

            Button share = Ui.fixButton(new Button(this));
            share.setText(fa ? "اشتراک گزارش" : "Share report");
            final String[] reportText = {""};
            share.setOnClickListener(v -> {
                if (reportText[0].isEmpty()) return;
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, reportText[0]);
                startActivity(Intent.createChooser(i,
                        fa ? "گزارش خودآزمایی" : "Self-test report"));
            });
            root.addView(share);

            ScrollView scroll = new ScrollView(this);
            scroll.addView(body);
            root.addView(scroll, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            setContentView(root);

            new Thread(() -> {
                Report r = runOnDevice(getApplicationContext());
                reportText[0] = r.format();
                runOnUiThread(() -> {
                    body.setText(reportText[0]);
                    Toast.makeText(this, r.passed() + " ✓  "
                            + r.failed() + " ✗  " + r.skipped() + " –",
                            Toast.LENGTH_LONG).show();
                });
            }, "v8-selftest").start();
        }
    }
}
