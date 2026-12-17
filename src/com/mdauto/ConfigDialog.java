package com.mdauto;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * MDAuto v7 module A: per-item configuration dialog.
 *
 * Builds a typed editor from an ItemConfig.Schema (sliders, toggles,
 * single/multi pickers, app/contact/file/colour/time/date/variable/
 * macro pickers, text/number fields) and returns the exact
 * param/param2 strings the existing engine already parses. An
 * "Advanced (raw)" switch always exposes the underlying strings, and
 * the dialog starts in raw mode automatically when a typed round-trip
 * would lose information, so no existing macro value can be silently
 * mangled. Original MDAuto code, programmatic views only (matching
 * MainActivity's no-AndroidX, no-layout-XML style).
 */
public final class ConfigDialog {
    private ConfigDialog() {}

    public interface ResultCallback {
        void onResult(String param, String param2);
    }

    /** "Test this item" hook. Receives the currently edited values,
     *  encoded. See defaultTestCallback() for the built-in behaviour. */
    public interface TestCallback {
        void onTest(int kind, String id, String param, String param2);
    }

    public interface ChangeTypeCallback {
        void onChangeType(String param, String param2);
    }

    interface ValueCallback { void onValue(String value); }

    /** Colours; defaults match MainActivity's dark slate/teal palette.
     *  MainActivity can pass its live SettingsExtras palette values. */
    public static final class Style {
        public int bg = 0xFF0F1419, card = 0xFF182028,
                card2 = 0xFF1F2A34, accent = 0xFF2EC4B6,
                onAccent = 0xFF10201D, text = 0xFFEDF2F4,
                muted = 0xFF9FB0BC, danger = 0xFFFF7A72;
        public static Style light() {
            Style s = new Style();
            s.bg = 0xFFF4F7F8; s.card = 0xFFFFFFFF; s.card2 = 0xFFE3EBEE;
            s.text = 0xFF14202A; s.muted = 0xFF5A6B76;
            s.onAccent = 0xFFFFFFFF; s.danger = 0xFFC0392B;
            return s;
        }
    }

    public static final class Options {
        public boolean fa = false;
        public Style style = new Style();
        public ItemConfig.LabelProvider labels = null;
        public TestCallback test = null;          // null = default
        public ChangeTypeCallback changeType = null;
        public boolean showTest = true;
        public Options fa(boolean v) { fa = v; return this; }
        public Options labels(ItemConfig.LabelProvider p) {
            labels = p; return this;
        }
        public Options test(TestCallback t) { test = t; return this; }
        public Options changeType(ChangeTypeCallback c) {
            changeType = c; return this;
        }
    }

    // ================= entry points =================

    public static void show(final Activity activity, final int kind,
                            final String id, String param, String param2,
                            Options options,
                            final ResultCallback result) {
        new Session(activity, kind, id, param, param2,
                options == null ? new Options() : options, result)
                .show();
    }

    /** Edit an action in place; done runs after OK (not on cancel). */
    public static void showAction(final Activity activity,
                                  final Macro.ActionItem item,
                                  Options options, final Runnable done) {
        show(activity, ItemConfig.ACTION, item.type, item.param,
                item.param2, options, (param, param2) -> {
                    item.param = param;
                    item.param2 = param2;
                    if (done != null) done.run();
                });
    }

    /** Edit a macro's trigger parameter in place. */
    public static void showTrigger(final Activity activity,
                                   final Macro macro, Options options,
                                   final Runnable done) {
        Options o = options == null ? new Options() : options;
        if (o.test == null) o.test = defaultTestCallback(activity, macro);
        show(activity, ItemConfig.TRIGGER, macro.trigger,
                macro.triggerParam, "", o, (param, param2) -> {
                    macro.triggerParam = param;
                    if (done != null) done.run();
                });
    }

    /** Edit one trigger item's parameter in place (v12 multi-trigger). */
    public static void showTriggerItem(final Activity activity,
            final Macro.TriggerItem item, Options options,
            final Runnable done) {
        show(activity, ItemConfig.TRIGGER, item.type, item.param, "",
                options, (param, param2) -> {
                    item.param = param;
                    if (done != null) done.run();
                });
    }

    public static final int REQ_PLUGIN_EDIT = 12912;
    private static Session pendingPluginSession;

    /** MainActivity forwards onActivityResult here for plugin edits
     *  launched from a config dialog. Returns true when consumed. */
    public static boolean handlePluginResult(int requestCode,
            int resultCode, android.content.Intent data) {
        if (requestCode != REQ_PLUGIN_EDIT) return false;
        String config = V12PluginWear.handleEditResult(resultCode, data);
        Session session = pendingPluginSession;
        pendingPluginSession = null;
        if (config != null && session != null) {
            ValueWidget w = session.widgets.get("config");
            if (w != null) w.set(config);
            if (session.rawParam != null)
                session.rawParam.setText(config);
            session.updatePreview();
            toast(session.activity, session.t(
                    "Plugin configured: "
                            + V12PluginWear.blurbFromConfig(config),
                    "افزونه پیکربندی شد: "
                            + V12PluginWear.blurbFromConfig(config)));
        }
        return true;
    }

    /** Edit a constraint in place. */
    public static void showConstraint(final Activity activity,
                                      final Macro.Constraint con,
                                      Options options,
                                      final Runnable done) {
        show(activity, ItemConfig.CONSTRAINT, con.type, con.param, "",
                options, (param, param2) -> {
                    con.param = param;
                    if (done != null) done.run();
                });
    }

    /**
     * Built-in test behaviour:
     *  - action: run just that action via Engine.execute on a
     *    throwaway macro (constraints bypassed, as with Test run);
     *  - constraint: evaluate it now on a background thread and toast
     *    the result;
     *  - trigger: run the owner macro (if given) with the edited
     *    trigger parameter, without mutating the owner.
     */
    public static TestCallback defaultTestCallback(
            final Activity activity, final Macro owner) {
        return (kind, id, param, param2) -> {
            if (kind == ItemConfig.ACTION) {
                Macro tmp = new Macro();
                tmp.name = "Test: " + ItemConfig.label(kind, id, false);
                tmp.trigger = "manual";
                tmp.actions.clear();
                tmp.actions.add(new Macro.ActionItem(
                        ItemConfig.baseType(id), param, param2));
                Engine.execute(activity, tmp);
                toast(activity, "Testing action…");
            } else if (kind == ItemConfig.CONSTRAINT) {
                new Thread(() -> {
                    String msg;
                    try {
                        boolean ok = Engine.evalConstraint(activity,
                                ItemConfig.baseType(id), param);
                        msg = (ok ? "Constraint holds: "
                                : "Constraint does not hold: ")
                                + ItemConfig.label(kind, id, false);
                    } catch (Exception e) {
                        msg = "Constraint error: " + e.getMessage();
                    }
                    final String m = msg;
                    new Handler(Looper.getMainLooper()).post(
                            () -> toast(activity, m));
                }, "mdauto-config-test").start();
            } else if (owner != null) {
                Macro tmp = new Macro();
                tmp.id = owner.id;
                tmp.name = owner.name;
                tmp.category = owner.category;
                tmp.kind = owner.kind;
                tmp.trigger = ItemConfig.baseType(id);
                tmp.triggerParam = param;
                tmp.actions.clear();
                tmp.actions.addAll(owner.actions);
                tmp.constraints.clear();
                tmp.constraints.addAll(owner.constraints);
                Engine.execute(activity, tmp);
                toast(activity, "Test running macro…");
            } else {
                toast(activity, "No macro to test this trigger with");
            }
        };
    }

    static void toast(Activity a, String msg) {
        Toast.makeText(a, msg, Toast.LENGTH_LONG).show();
    }

    // ================= session =================

    private interface ValueWidget {
        String get();
        void set(String value);
    }

    private static final class Session {
        final Activity activity;
        final int kind;
        final String id;
        final Options options;
        final Style style;
        final ResultCallback result;
        final ItemConfig.Schema schema;
        final Map<String, ValueWidget> widgets = new LinkedHashMap<>();
        LinearLayout fieldsBox, rawBox;
        EditText rawParam, rawParam2;
        Switch rawSwitch;
        TextView preview, errorView;
        AlertDialog dialog;
        boolean rawMode = false;
        boolean syncing = false;

        Session(Activity activity, int kind, String id, String param,
                String param2, Options options, ResultCallback result) {
            this.activity = activity;
            this.kind = kind;
            this.id = id == null ? "" : id;
            this.options = options;
            this.style = options.style == null ? new Style()
                    : options.style;
            this.result = result;
            this.schema = V12Config.schemaFor(kind, this.id);
            // Start raw when typed editing would lose information.
            Map<String, String> decoded = schema.decode(param, param2);
            String[] roundTrip = schema.encode(decoded);
            Map<String, String> decoded2 =
                    schema.decode(roundTrip[0], roundTrip[1]);
            boolean lossy = !decoded.equals(decoded2)
                    || (schema.fields.isEmpty()
                        && ((param != null && !param.isEmpty())
                            || (param2 != null && !param2.isEmpty())));
            build(param == null ? "" : param,
                    param2 == null ? "" : param2, decoded, lossy);
        }

        String t(String en, String fa) { return options.fa ? fa : en; }
        int dp(int v) {
            return Math.round(v * activity.getResources()
                    .getDisplayMetrics().density);
        }

        void build(String param, String param2,
                   Map<String, String> decoded, boolean lossy) {
            LinearLayout root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(dp(18), dp(10), dp(18), dp(10));
            if (options.fa || Ui.isRtl(activity))
                root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

            String title = options.labels != null
                    ? options.labels.label(kind,
                            ItemConfig.baseType(id), options.fa)
                    : ItemConfig.label(kind, id, options.fa);
            root.addView(Ui.ellipsize(
                    text(title, 18, style.text, true), 2));
            root.addView(text(id + (schema.explicit ? ""
                    : t("  (generic editor)", "  (ویرایشگر عمومی)")),
                    12, style.muted, false));

            preview = Ui.ellipsize(text("", 13, style.accent, false), 2);
            preview.setPadding(0, dp(8), 0, dp(4));
            root.addView(preview);
            errorView = text("", 13, style.danger, false);
            root.addView(errorView);

            if ("plugin_action".equals(ItemConfig.baseType(id))
                    || "plugin_condition".equals(
                            ItemConfig.baseType(id))) {
                root.addView(button(t("Choose plugin…",
                        "انتخاب افزونه…"), v -> {
                    pendingPluginSession = this;
                    V12PluginWear.showPluginPickerAndEdit(activity,
                            kind == ItemConfig.CONSTRAINT
                                    ? "condition" : "setting",
                            currentParams()[0], REQ_PLUGIN_EDIT);
                }));
            }

            ScrollView scroll = new ScrollView(activity);
            LinearLayout scrollBox = new LinearLayout(activity);
            scrollBox.setOrientation(LinearLayout.VERTICAL);

            fieldsBox = new LinearLayout(activity);
            fieldsBox.setOrientation(LinearLayout.VERTICAL);
            if (schema.fields.isEmpty()) {
                fieldsBox.addView(text(t("No parameters needed.",
                        "پارامتری لازم نیست."), 14, style.muted, false));
            }
            for (ItemConfig.Field f : schema.fields) {
                fieldsBox.addView(text(f.label(options.fa)
                        + (f.required ? " *" : ""), 14, style.text,
                        true));
                String hint = f.hintEn;
                if (hint == null || hint.isEmpty())
                    hint = hintFor(f);
                if (hint != null && !hint.isEmpty()
                        && !hint.startsWith("No parameter"))
                    fieldsBox.addView(text(hint, 12, style.muted,
                            false));
                ValueWidget w = buildWidget(f);
                widgets.put(f.key, w);
                String initial = decoded.get(f.key);
                if (initial == null || initial.isEmpty())
                    initial = f.defaultValue;
                w.set(initial == null ? "" : initial);
            }
            scrollBox.addView(fieldsBox);

            rawBox = new LinearLayout(activity);
            rawBox.setOrientation(LinearLayout.VERTICAL);
            rawBox.addView(text(t("Parameter", "پارامتر"), 14,
                    style.text, true));
            rawParam = edit(param, true);
            rawBox.addView(rawParam);
            if (kind == ItemConfig.ACTION) {
                rawBox.addView(text(t("Parameter 2", "پارامتر ۲"), 14,
                        style.text, true));
                rawParam2 = edit(param2, true);
                rawBox.addView(rawParam2);
            }
            rawBox.setVisibility(View.GONE);
            scrollBox.addView(rawBox);
            scroll.addView(scrollBox);
            root.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    Ui.cappedHeight(activity, 420, 0.55f)));

            LinearLayout rawRow = new LinearLayout(activity);
            rawRow.setOrientation(LinearLayout.HORIZONTAL);
            rawRow.setGravity(Gravity.CENTER_VERTICAL);
            rawSwitch = new Switch(activity);
            rawSwitch.setText(t("Advanced (raw parameter)",
                    "پیشرفته (پارامتر خام)"));
            rawSwitch.setTextColor(style.muted);
            rawSwitch.setOnCheckedChangeListener((v, checked) -> {
                if (!syncing) setRawMode(checked);
            });
            rawRow.addView(rawSwitch);
            root.addView(rawRow);
            if (lossy) {
                errorView.setText(t(
                        "This value uses a form the typed editor cannot "
                        + "represent exactly, so raw editing is shown.",
                        "این مقدار با ویرایشگر تایپ‌دار دقیق نمایش داده "
                        + "نمی‌شود؛ ویرایش خام نشان داده شده است."));
                syncing = true;
                rawSwitch.setChecked(true);
                syncing = false;
                setRawMode(true);
            }

            // Wrapped weighted rows: Test/Change type, then
            // Cancel/OK on phones; never squeezed at 320dp.
            Ui.ButtonBar buttons = new Ui.ButtonBar(activity);
            if (options.showTest) {
                buttons.addView(button(t("Test", "آزمایش"), v -> test()));
            }
            if (options.changeType != null) {
                buttons.addView(button(t("Change type", "تغییر نوع"),
                        v -> {
                            String[] p = currentParams();
                            dialog.dismiss();
                            options.changeType.onChangeType(p[0], p[1]);
                        }));
            }
            buttons.addView(button(t("Cancel", "لغو"),
                    v -> dialog.dismiss()));
            Button ok = button(t("OK", "تأیید"), v -> ok());
            ok.setTextColor(style.onAccent);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(8));
            bg.setColor(style.accent);
            ok.setBackground(bg);
            buttons.addView(ok);
            root.addView(buttons);

            dialog = new AlertDialog.Builder(activity)
                    .setView(root).create();
            updatePreview();
        }

        String hintFor(ItemConfig.Field f) {
            // Reuse the existing per-item hint text for the field's
            // target string; it documents the exact engine format.
            if (kind == ItemConfig.TRIGGER)
                return Macro.triggerParamHint(ItemConfig.baseType(id));
            if (kind == ItemConfig.CONSTRAINT)
                return Macro.constraintParamHint(
                        ItemConfig.baseType(id));
            String[] h = Macro.actionParamHints(ItemConfig.baseType(id));
            return f.target == ItemConfig.PARAM2 ? h[1] : h[0];
        }

        void show() {
            dialog.show();
            if (dialog.getWindow() != null)
                dialog.getWindow().setBackgroundDrawable(
                        new ColorDrawable(style.bg));
        }

        void setRawMode(boolean raw) {
            if (raw == rawMode && rawBox.getVisibility()
                    == (raw ? View.VISIBLE : View.GONE)) {
                rawMode = raw;
                return;
            }
            if (raw) {
                String[] p = currentParams();
                rawParam.setText(p[0]);
                if (rawParam2 != null) rawParam2.setText(p[1]);
            } else {
                Map<String, String> values = schema.decode(
                        rawParam.getText().toString(),
                        rawParam2 == null ? ""
                                : rawParam2.getText().toString());
                for (Map.Entry<String, ValueWidget> e
                        : widgets.entrySet()) {
                    String v = values.get(e.getKey());
                    e.getValue().set(v == null ? "" : v);
                }
            }
            rawMode = raw;
            fieldsBox.setVisibility(raw ? View.GONE : View.VISIBLE);
            rawBox.setVisibility(raw ? View.VISIBLE : View.GONE);
            updatePreview();
        }

        Map<String, String> currentValues() {
            Map<String, String> values = new LinkedHashMap<>();
            for (Map.Entry<String, ValueWidget> e : widgets.entrySet())
                values.put(e.getKey(), e.getValue().get());
            return values;
        }

        String[] currentParams() {
            if (rawMode) {
                return new String[]{rawParam.getText().toString(),
                        rawParam2 == null ? ""
                                : rawParam2.getText().toString()};
            }
            return schema.encode(currentValues());
        }

        void updatePreview() {
            if (preview == null) return;
            String[] p = currentParams();
            preview.setText(ItemConfig.itemSummary(kind, id, p[0], p[1],
                    options.fa, options.labels));
        }

        boolean validateOrShow() {
            if (rawMode) { errorView.setText(""); return true; }
            List<String> errors = schema.validate(currentValues(),
                    options.fa);
            if (errors.isEmpty()) { errorView.setText(""); return true; }
            StringBuilder sb = new StringBuilder();
            for (String e : errors) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(e);
            }
            errorView.setText(sb.toString());
            return false;
        }

        void ok() {
            if (!validateOrShow()) return;
            String[] p = currentParams();
            dialog.dismiss();
            if (result != null) result.onResult(p[0], p[1]);
        }

        void test() {
            if (!validateOrShow()) return;
            String[] p = currentParams();
            TestCallback cb = options.test != null ? options.test
                    : defaultTestCallback(activity, null);
            cb.onTest(kind, id, p[0], p[1]);
        }

        // ---------- small view helpers ----------
        TextView text(String s, int sp, int color, boolean bold) {
            TextView v = new TextView(activity);
            v.setText(s);
            v.setTextSize(sp);
            v.setTextColor(color);
            if (bold) v.setTypeface(android.graphics.Typeface.DEFAULT,
                    android.graphics.Typeface.BOLD);
            v.setIncludeFontPadding(true);
            v.setPadding(0, dp(4), 0, dp(2));
            return v;
        }

        EditText edit(String value, boolean multiline) {
            EditText e = new EditText(activity);
            e.setText(value == null ? "" : value);
            e.setTextColor(style.text);
            e.setHintTextColor(style.muted);
            e.setInputType(InputType.TYPE_CLASS_TEXT
                    | (multiline
                            ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
            if (multiline) e.setMinLines(2);
            e.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b,
                        int c) {}
                public void afterTextChanged(Editable s) {
                    updatePreview();
                }
            });
            return e;
        }

        Button button(String label, View.OnClickListener click) {
            Button b = Ui.fixButton(new Button(activity));
            b.setText(label);
            b.setTextColor(style.accent);
            b.setAllCaps(false);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(8));
            bg.setColor(style.card2);
            b.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginStart(dp(6));
            lp.topMargin = dp(6);
            b.setLayoutParams(lp);
            b.setOnClickListener(click);
            return b;
        }

        // ---------- typed field widgets ----------
        ValueWidget buildWidget(final ItemConfig.Field f) {
            switch (f.type) {
                case SLIDER: return sliderWidget(f);
                case TOGGLE: return toggleWidget(f);
                case SINGLE_PICKER: return singleWidget(f);
                case MULTI_PICKER: return multiWidget(f);
                case APP_PICKER: return pickerTextWidget(f,
                        t("Choose app", "انتخاب برنامه"),
                        cb -> pickApp(f.multi, cb));
                case CONTACT_PICKER: return pickerTextWidget(f,
                        t("Choose contact", "انتخاب مخاطب"),
                        cb -> pickContact(f.contactReturnsName, cb));
                case FILE_PICKER: return pickerTextWidget(f,
                        t("Browse", "مرور فایل‌ها"),
                        cb -> pickFile(cb));
                case VARIABLE: return pickerTextWidget(f,
                        t("Choose variable", "انتخاب متغیر"),
                        cb -> pickVariable(cb));
                case MACRO_PICKER: return pickerTextWidget(f,
                        t("Choose macro", "انتخاب ماکرو"),
                        cb -> pickMacro(cb));
                case COLOR_PICKER: return colorWidget(f);
                case TIME_PICKER: return timeWidget(f);
                case DATE_PICKER: return dateWidget(f);
                default: return textWidget(f);
            }
        }

        private interface PickerLauncher { void launch(ValueCallback cb); }

        ValueWidget textWidget(final ItemConfig.Field f) {
            final EditText e = edit("", f.type
                    == ItemConfig.FieldType.MULTILINE);
            switch (f.type) {
                case NUMBER:
                    e.setInputType(InputType.TYPE_CLASS_NUMBER
                            | InputType.TYPE_NUMBER_FLAG_SIGNED);
                    break;
                case DECIMAL:
                    e.setInputType(InputType.TYPE_CLASS_NUMBER
                            | InputType.TYPE_NUMBER_FLAG_SIGNED
                            | InputType.TYPE_NUMBER_FLAG_DECIMAL);
                    break;
                case PASSWORD:
                    e.setInputType(InputType.TYPE_CLASS_TEXT
                            | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                    break;
                case EMAIL:
                    e.setInputType(InputType.TYPE_CLASS_TEXT
                            | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
                    break;
                case URL:
                    e.setInputType(InputType.TYPE_CLASS_TEXT
                            | InputType.TYPE_TEXT_VARIATION_URI);
                    break;
                default: break;
            }
            fieldsBox.addView(e);
            return new ValueWidget() {
                public String get() { return e.getText().toString(); }
                public void set(String v) { e.setText(v); }
            };
        }

        /** Editable text + a picker button that fills it. Keeping the
         *  text editable preserves partial-match filters (e.g. a
         *  package substring) and values for uninstalled apps. */
        ValueWidget pickerTextWidget(final ItemConfig.Field f,
                                     String buttonLabel,
                                     final PickerLauncher launcher) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            final EditText e = edit("", false);
            row.addView(e, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(button(buttonLabel, v -> launcher.launch(
                    value -> {
                        if (f.multi
                                && !e.getText().toString().trim()
                                        .isEmpty()) {
                            e.setText(e.getText().toString().trim()
                                    + "," + value);
                        } else {
                            e.setText(value);
                        }
                        updatePreview();
                    })));
            fieldsBox.addView(row);
            return new ValueWidget() {
                public String get() { return e.getText().toString(); }
                public void set(String v) { e.setText(v); }
            };
        }

        ValueWidget sliderWidget(final ItemConfig.Field f) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            final SeekBar seek = new SeekBar(activity);
            final int steps = (int) Math.max(1,
                    Math.round((f.max - f.min) / f.step));
            seek.setMax(steps);
            final EditText number = edit("", false);
            number.setInputType(InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_FLAG_SIGNED
                    | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            number.setLayoutParams(new LinearLayout.LayoutParams(dp(84),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            final TextView unit = Ui.ellipsize(
                    text(f.unit, 13, style.muted, false), 1);
            unit.setMaxWidth(dp(64));
            final boolean[] updating = {false};
            seek.setOnSeekBarChangeListener(
                    new SeekBar.OnSeekBarChangeListener() {
                        public void onProgressChanged(SeekBar s,
                                int progress, boolean fromUser) {
                            if (updating[0]) return;
                            updating[0] = true;
                            double v = f.min + progress * f.step;
                            number.setText(ItemConfig.trimNum(v));
                            updating[0] = false;
                            updatePreview();
                        }
                        public void onStartTrackingTouch(SeekBar s) {}
                        public void onStopTrackingTouch(SeekBar s) {}
                    });
            number.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b,
                        int c) {}
                public void afterTextChanged(Editable s) {
                    if (updating[0]) return;
                    Double v = ItemConfig.tryNum(s.toString());
                    if (v == null) return;
                    updating[0] = true;
                    int progress = (int) Math.round(
                            (v - f.min) / f.step);
                    seek.setProgress(Math.max(0,
                            Math.min(steps, progress)));
                    updating[0] = false;
                }
            });
            row.addView(seek, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(number);
            if (!f.unit.isEmpty()) row.addView(unit);
            fieldsBox.addView(row);
            return new ValueWidget() {
                public String get() {
                    return number.getText().toString().trim();
                }
                public void set(String v) {
                    Double n = ItemConfig.tryNum(v == null ? "" : v);
                    if (n == null) n = ItemConfig.tryNum(f.defaultValue);
                    if (n == null) n = f.min;
                    number.setText(ItemConfig.trimNum(n));
                }
            };
        }

        ValueWidget toggleWidget(final ItemConfig.Field f) {
            final Switch sw = new Switch(activity);
            sw.setText(f.label(options.fa));
            sw.setTextColor(style.text);
            sw.setOnCheckedChangeListener((v, checked) ->
                    updatePreview());
            fieldsBox.addView(sw);
            return new ValueWidget() {
                public String get() {
                    return sw.isChecked() ? f.trueValue : f.falseValue;
                }
                public void set(String v) {
                    sw.setChecked(f.trueValue.equals(v));
                }
            };
        }

        ValueWidget singleWidget(final ItemConfig.Field f) {
            final List<String> values = new ArrayList<>(
                    Arrays.asList(f.options));
            List<String> labels = new ArrayList<>();
            for (String o : values) {
                labels.add(o.isEmpty()
                        ? (options.fa ? f.emptyLabelFa
                                : f.emptyLabelEn)
                        : ItemConfig.optionLabel(o, options.fa));
            }
            final Spinner spinner = new Spinner(activity);
            ArrayAdapter<String> adapter = new ArrayAdapter<>(activity,
                    android.R.layout.simple_spinner_item, labels);
            adapter.setDropDownViewResource(
                    android.R.layout.simple_spinner_dropdown_item);
            spinner.setAdapter(adapter);
            fieldsBox.addView(spinner);
            final EditText custom = f.editable ? edit("", false) : null;
            if (custom != null) {
                custom.setHint(t("…or type a custom value",
                        "…یا مقدار دلخواه بنویسید"));
                fieldsBox.addView(custom);
            }
            spinner.setOnItemSelectedListener(
                    new android.widget.AdapterView
                            .OnItemSelectedListener() {
                        public void onItemSelected(
                                android.widget.AdapterView<?> parent,
                                View view, int pos, long id) {
                            if (custom != null)
                                custom.setText(values.get(pos));
                            updatePreview();
                        }
                        public void onNothingSelected(
                                android.widget.AdapterView<?> parent) {}
                    });
            return new ValueWidget() {
                public String get() {
                    if (custom != null)
                        return custom.getText().toString().trim();
                    int pos = spinner.getSelectedItemPosition();
                    return pos >= 0 && pos < values.size()
                            ? values.get(pos) : "";
                }
                public void set(String v) {
                    int pos = values.indexOf(v == null ? "" : v);
                    if (pos >= 0) spinner.setSelection(pos);
                    if (custom != null) custom.setText(v == null
                            ? "" : v);
                }
            };
        }

        ValueWidget multiWidget(final ItemConfig.Field f) {
            LinearLayout box = new LinearLayout(activity);
            box.setOrientation(LinearLayout.VERTICAL);
            final List<CheckBox> boxes = new ArrayList<>();
            for (String o : f.options) {
                CheckBox cb = new CheckBox(activity);
                cb.setText(ItemConfig.optionLabel(o, options.fa));
                cb.setTextColor(style.text);
                cb.setTag(o);
                cb.setOnCheckedChangeListener((v, checked) ->
                        updatePreview());
                boxes.add(cb);
                box.addView(cb);
            }
            // Long lists (day of month) get their own scroll area.
            if (f.options.length > 8) {
                ScrollView sv = new ScrollView(activity);
                sv.addView(box);
                fieldsBox.addView(sv, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(180)));
            } else {
                fieldsBox.addView(box);
            }
            return new ValueWidget() {
                public String get() {
                    StringBuilder sb = new StringBuilder();
                    for (CheckBox cb : boxes) {
                        if (!cb.isChecked()) continue;
                        if (sb.length() > 0) sb.append(",");
                        sb.append(cb.getTag());
                    }
                    return sb.toString();
                }
                public void set(String v) {
                    List<String> selected = v == null || v.isEmpty()
                            ? Collections.<String>emptyList()
                            : Arrays.asList(v.split(","));
                    for (CheckBox cb : boxes)
                        cb.setChecked(selected.contains(
                                String.valueOf(cb.getTag()).trim())
                                || selected.contains(cb.getTag()));
                }
            };
        }

        ValueWidget colorWidget(final ItemConfig.Field f) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            final View swatch = new View(activity);
            swatch.setLayoutParams(new LinearLayout.LayoutParams(dp(40),
                    dp(40)));
            final EditText e = edit("", false);
            e.setHint("#RRGGBB");
            e.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b,
                        int c) {}
                public void afterTextChanged(Editable s) {
                    paintSwatch(swatch, s.toString());
                }
            });
            row.addView(swatch);
            row.addView(e, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(button(t("Pick colour", "انتخاب رنگ"),
                    v -> pickColor(e.getText().toString(), value -> {
                        e.setText(value);
                        updatePreview();
                    })));
            fieldsBox.addView(row);
            return new ValueWidget() {
                public String get() { return e.getText().toString()
                        .trim().toUpperCase(Locale.US); }
                public void set(String v) { e.setText(v); }
            };
        }

        void paintSwatch(View swatch, String hex) {
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(6));
            try {
                bg.setColor(Color.parseColor(hex.trim()));
            } catch (Exception ignored) {
                bg.setColor(style.card2);
            }
            bg.setStroke(dp(1), style.muted);
            swatch.setBackground(bg);
        }

        ValueWidget timeWidget(final ItemConfig.Field f) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            final EditText e = edit("", false);
            e.setHint("HH:MM");
            row.addView(e, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(button(t("Pick time", "انتخاب ساعت"), v -> {
                int[] hm = parseTime(e.getText().toString());
                new TimePickerDialog(activity, (view, hour, minute) -> {
                    e.setText(String.format(Locale.US, "%02d:%02d",
                            hour, minute));
                    updatePreview();
                }, hm[0], hm[1], true).show();
            }));
            if (!f.required) {
                row.addView(button(t("Clear", "پاک کردن"), v -> {
                    e.setText("");
                    updatePreview();
                }));
            }
            fieldsBox.addView(row);
            return new ValueWidget() {
                public String get() { return e.getText().toString()
                        .trim(); }
                public void set(String v) { e.setText(v); }
            };
        }

        int[] parseTime(String v) {
            try {
                String[] p = v.trim().split(":");
                return new int[]{Integer.parseInt(p[0]),
                        Integer.parseInt(p[1])};
            } catch (Exception e) {
                Calendar c = Calendar.getInstance();
                return new int[]{c.get(Calendar.HOUR_OF_DAY),
                        c.get(Calendar.MINUTE)};
            }
        }

        ValueWidget dateWidget(final ItemConfig.Field f) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            final EditText e = edit("", false);
            e.setHint("yyyy-MM-dd");
            row.addView(e, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(button(t("Pick date", "انتخاب تاریخ"), v -> {
                Calendar c = Calendar.getInstance();
                try {
                    String[] p = e.getText().toString().trim()
                            .split("-");
                    c.set(Integer.parseInt(p[0]),
                            Integer.parseInt(p[1]) - 1,
                            Integer.parseInt(p[2]));
                } catch (Exception ignored) {}
                new DatePickerDialog(activity, (view, year, month,
                        day) -> {
                    e.setText(String.format(Locale.US,
                            "%04d-%02d-%02d", year, month + 1, day));
                    updatePreview();
                }, c.get(Calendar.YEAR), c.get(Calendar.MONTH),
                        c.get(Calendar.DAY_OF_MONTH)).show();
            }));
            fieldsBox.addView(row);
            return new ValueWidget() {
                public String get() { return e.getText().toString()
                        .trim(); }
                public void set(String v) { e.setText(v); }
            };
        }

        // ---------- pickers ----------
        /** Searchable list dialog; rows are {primary, secondary,
         *  value}. */
        void showSearchList(String title, final List<String[]> rows,
                            final ValueCallback cb) {
            LinearLayout box = new LinearLayout(activity);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(16), dp(8), dp(16), dp(8));
            if (options.fa)
                box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            final EditText search = edit("", false);
            search.setHint(t("Search…", "جستجو…"));
            box.addView(search);
            ScrollView scroll = new ScrollView(activity);
            final LinearLayout list = new LinearLayout(activity);
            list.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(list);
            box.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                Ui.cappedHeight(activity, 420, 0.55f)));
            final AlertDialog picker = new AlertDialog.Builder(activity)
                    .setTitle(title).setView(box)
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .create();
            final Runnable[] refresh = new Runnable[1];
            refresh[0] = () -> {
                list.removeAllViews();
                String q = search.getText().toString().trim()
                        .toLowerCase(Locale.US);
                int shown = 0;
                for (final String[] row : rows) {
                    if (!q.isEmpty()
                            && !row[0].toLowerCase(Locale.US).contains(q)
                            && !row[1].toLowerCase(Locale.US)
                                    .contains(q))
                        continue;
                    if (++shown > 300) break;
                    TextView item = text(row[0]
                            + (row[1].isEmpty() ? ""
                                    : "\n" + row[1]),
                            14, style.text, false);
                    item.setPadding(dp(12), dp(10), dp(12), dp(10));
                    item.setMinimumHeight(dp(48));
                    item.setOnClickListener(v -> {
                        picker.dismiss();
                        cb.onValue(row[2]);
                    });
                    list.addView(item);
                }
                if (shown == 0)
                    list.addView(text(t("Nothing found.",
                            "چیزی یافت نشد."), 14, style.muted, false));
            };
            search.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int a,
                        int b, int c) {}
                public void onTextChanged(CharSequence s, int a, int b,
                        int c) {}
                public void afterTextChanged(Editable s) {
                    refresh[0].run();
                }
            });
            refresh[0].run();
            picker.show();
            if (picker.getWindow() != null)
                picker.getWindow().setBackgroundDrawable(
                        new ColorDrawable(style.bg));
        }

        private List<String[]> appCache = null;

        void pickApp(boolean multi, final ValueCallback cb) {
            if (appCache != null) {
                showSearchList(t("Choose app", "انتخاب برنامه"),
                        appCache, cb);
                return;
            }
            toast(activity, t("Loading apps…", "در حال بارگذاری…"));
            new Thread(() -> {
                PackageManager pm = activity.getPackageManager();
                List<String[]> rows = new ArrayList<>();
                for (ApplicationInfo ai
                        : pm.getInstalledApplications(0)) {
                    rows.add(new String[]{
                            String.valueOf(ai.loadLabel(pm)),
                            ai.packageName, ai.packageName});
                }
                Collections.sort(rows, (a, b) -> a[0]
                        .compareToIgnoreCase(b[0]));
                appCache = rows;
                new Handler(Looper.getMainLooper()).post(() ->
                        showSearchList(t("Choose app",
                                "انتخاب برنامه"), rows, cb));
            }, "mdauto-app-picker").start();
        }

        void pickContact(final boolean returnName,
                         final ValueCallback cb) {
            if (activity.checkSelfPermission(
                    Manifest.permission.READ_CONTACTS)
                    != PackageManager.PERMISSION_GRANTED) {
                activity.requestPermissions(new String[]{
                        Manifest.permission.READ_CONTACTS}, 0x4D43);
                toast(activity, t(
                        "Contacts permission needed; grant it, then "
                        + "tap again (or type the number).",
                        "مجوز مخاطبین لازم است؛ آن را بدهید و دوباره "
                        + "بزنید (یا شماره را بنویسید)."));
                return;
            }
            new Thread(() -> {
                List<String[]> rows = new ArrayList<>();
                Cursor cursor = null;
                try {
                    cursor = activity.getContentResolver().query(
                            ContactsContract.CommonDataKinds.Phone
                                    .CONTENT_URI,
                            new String[]{
                                    ContactsContract.CommonDataKinds
                                            .Phone.DISPLAY_NAME,
                                    ContactsContract.CommonDataKinds
                                            .Phone.NUMBER},
                            null, null,
                            ContactsContract.CommonDataKinds.Phone
                                    .DISPLAY_NAME + " ASC");
                    java.util.Set<String> seen =
                            new java.util.HashSet<>();
                    while (cursor != null && cursor.moveToNext()) {
                        String name = cursor.getString(0);
                        String number = cursor.getString(1);
                        if (name == null) name = "";
                        if (number == null) number = "";
                        String key = name + "|" + number;
                        if (!seen.add(key)) continue;
                        rows.add(new String[]{name, number,
                                returnName ? name : number});
                    }
                } catch (Exception ignored) {
                } finally {
                    if (cursor != null) cursor.close();
                }
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (rows.isEmpty()) {
                        toast(activity, t("No contacts found.",
                                "مخاطبی یافت نشد."));
                    } else {
                        showSearchList(t("Choose contact",
                                "انتخاب مخاطب"), rows, cb);
                    }
                });
            }, "mdauto-contact-picker").start();
        }

        void pickVariable(ValueCallback cb) {
            List<String[]> rows = new ArrayList<>();
            for (Map.Entry<String, String> e
                    : Vars.all(activity).entrySet()) {
                String v = e.getValue();
                rows.add(new String[]{e.getKey(),
                        v.length() > 60 ? v.substring(0, 60) + "…" : v,
                        e.getKey()});
            }
            for (String token : Vars.MAGIC_TOKENS)
                rows.add(new String[]{"{" + token + "}",
                        t("system value", "مقدار سیستمی"), token});
            showSearchList(t("Choose variable", "انتخاب متغیر"),
                    rows, cb);
        }

        void pickMacro(ValueCallback cb) {
            List<String[]> rows = new ArrayList<>();
            for (Macro m : Store.load(activity))
                rows.add(new String[]{m.name,
                        "block".equals(m.kind)
                                ? t("action block", "بلوک عملیاتی")
                                : ItemConfig.label(
                                        ItemConfig.TRIGGER, m.trigger,
                                        options.fa),
                        m.name});
            if (rows.isEmpty()) {
                toast(activity, t("No macros yet.",
                        "هنوز ماکرویی نیست."));
                return;
            }
            showSearchList(t("Choose macro", "انتخاب ماکرو"), rows, cb);
        }

        /** Internal file browser returning a real filesystem path,
         *  which is what the engine's file actions expect (a SAF
         *  content:// URI would not be). Starts at Download/MDAuto,
         *  the engine's relative-path base. */
        void pickFile(ValueCallback cb) {
            File start = new File(Environment
                    .getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_DOWNLOADS), "MDAuto");
            if (!start.isDirectory())
                start = Environment.getExternalStoragePublicDirectory(
                        Environment.DIRECTORY_DOWNLOADS);
            if (start == null || !start.isDirectory())
                start = activity.getFilesDir();
            showFileBrowser(start, cb);
        }

        void showFileBrowser(final File dir, final ValueCallback cb) {
            LinearLayout box = new LinearLayout(activity);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(16), dp(8), dp(16), dp(8));
            box.addView(text(dir.getAbsolutePath(), 12, style.muted,
                    false));
            ScrollView scroll = new ScrollView(activity);
            LinearLayout list = new LinearLayout(activity);
            list.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(list);
            box.addView(scroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                Ui.cappedHeight(activity, 420, 0.55f)));
            final AlertDialog browser = new AlertDialog.Builder(activity)
                    .setTitle(t("Choose file or folder",
                            "انتخاب فایل یا پوشه"))
                    .setView(box)
                    .setPositiveButton(t("Use this folder",
                            "استفاده از این پوشه"),
                            (d, w) -> cb.onValue(dir.getAbsolutePath()))
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .create();
            File parent = dir.getParentFile();
            if (parent != null) {
                TextView up = text("..  (" + parent.getName() + ")",
                        15, style.accent, true);
                up.setPadding(dp(8), dp(8), dp(8), dp(8));
                up.setOnClickListener(v -> {
                    browser.dismiss();
                    showFileBrowser(parent, cb);
                });
                list.addView(up);
            }
            File[] files = dir.listFiles();
            if (files == null || files.length == 0) {
                list.addView(text(t(
                        "Empty or not readable. You can also type a "
                        + "path manually (relative = Download/MDAuto).",
                        "خالی است یا خوانده نمی‌شود. مسیر را دستی هم "
                        + "می‌توانید بنویسید."),
                        13, style.muted, false));
            } else {
                Arrays.sort(files, (a, b) -> {
                    if (a.isDirectory() != b.isDirectory())
                        return a.isDirectory() ? -1 : 1;
                    return a.getName().compareToIgnoreCase(b.getName());
                });
                for (final File file : files) {
                    TextView item = text((file.isDirectory()
                            ? "▸ " : "") + file.getName(),
                            15, style.text, file.isDirectory());
                    item.setPadding(dp(12), dp(10), dp(12), dp(10));
                    item.setMinimumHeight(dp(48));
                    item.setOnClickListener(v -> {
                        browser.dismiss();
                        if (file.isDirectory())
                            showFileBrowser(file, cb);
                        else
                            cb.onValue(file.getAbsolutePath());
                    });
                    list.addView(item);
                }
            }
            browser.show();
            if (browser.getWindow() != null)
                browser.getWindow().setBackgroundDrawable(
                        new ColorDrawable(style.bg));
        }

        void pickColor(String initial, final ValueCallback cb) {
            LinearLayout box = new LinearLayout(activity);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(16), dp(8), dp(16), dp(8));
            final View previewSwatch = new View(activity);
            previewSwatch.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
            box.addView(previewSwatch);
            final EditText hex = edit(initial == null
                    || initial.isEmpty() ? "#2EC4B6" : initial, false);
            box.addView(hex);
            final int[] rgb = new int[3];
            try {
                int c = Color.parseColor(hex.getText().toString()
                        .trim());
                rgb[0] = Color.red(c);
                rgb[1] = Color.green(c);
                rgb[2] = Color.blue(c);
            } catch (Exception ignored) {
                rgb[0] = 46; rgb[1] = 196; rgb[2] = 182;
            }
            String[] names = {"R", "G", "B"};
            final boolean[] updating = {false};
            for (int i = 0; i < 3; i++) {
                final int channel = i;
                LinearLayout row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.addView(text(names[i], 14, style.text, true));
                SeekBar seek = new SeekBar(activity);
                seek.setMax(255);
                seek.setProgress(rgb[i]);
                seek.setOnSeekBarChangeListener(
                        new SeekBar.OnSeekBarChangeListener() {
                            public void onProgressChanged(SeekBar s,
                                    int progress, boolean fromUser) {
                                if (updating[0]) return;
                                rgb[channel] = progress;
                                String value = String.format(Locale.US,
                                        "#%02X%02X%02X", rgb[0], rgb[1],
                                        rgb[2]);
                                updating[0] = true;
                                hex.setText(value);
                                updating[0] = false;
                                paintSwatch(previewSwatch, value);
                            }
                            public void onStartTrackingTouch(
                                    SeekBar s) {}
                            public void onStopTrackingTouch(
                                    SeekBar s) {}
                        });
                row.addView(seek, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                box.addView(row);
            }
            String[] presets = {"#2EC4B6", "#F4A261", "#8ECAE6",
                    "#E76F9B", "#B8A9E8", "#A7C957", "#FFD166",
                    "#6FB3E0", "#FF7A72", "#FFFFFF", "#000000",
                    "#808080"};
            LinearLayout presetRow = new LinearLayout(activity);
            presetRow.setOrientation(LinearLayout.HORIZONTAL);
            for (final String preset : presets) {
                View sw = new View(activity);
                LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(dp(26), dp(26));
                lp.setMarginEnd(dp(4));
                sw.setLayoutParams(lp);
                paintSwatch(sw, preset);
                sw.setOnClickListener(v -> {
                    hex.setText(preset);
                    paintSwatch(previewSwatch, preset);
                });
                presetRow.addView(sw);
            }
            box.addView(presetRow);
            paintSwatch(previewSwatch, hex.getText().toString());
            new AlertDialog.Builder(activity)
                    .setTitle(t("Pick colour", "انتخاب رنگ"))
                    .setView(box)
                    .setPositiveButton(t("OK", "تأیید"), (d, w) -> {
                        String value = hex.getText().toString().trim()
                                .toUpperCase(Locale.US);
                        if (!value.startsWith("#")) value = "#" + value;
                        cb.onValue(value);
                    })
                    .setNegativeButton(t("Cancel", "لغو"), null)
                    .show();
        }
    }
}
