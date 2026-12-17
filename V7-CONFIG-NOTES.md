# MDAuto v7 module A — per-item configuration UI

New files only; no existing file was edited.

- `src/com/mdauto/ItemConfig.java` — pure-logic typed schema registry
  (no Android imports): field types, encode/decode to the existing
  engine param strings, validation, en/fa summary sentences,
  duplicate/disable/reorder helpers.
- `src/com/mdauto/ConfigDialog.java` — programmatic dialog builder
  (no AndroidX, no layout XML, matching MainActivity's style) with
  typed widgets, pickers, live summary preview, advanced-raw mode,
  and a test-action callback.
- This file.

Boundary: original code/text only. The generic
trigger/action/constraint configuration pattern was studied; nothing
is copied from any other app.

## Coverage

Explicit typed schemas for **every current engine item id**:
158/158 triggers, 222/222 actions, 128/128 constraints
(`ItemConfig.coverage(kind)`, `explicitCount()` = 508). This exceeds
the "top 100 individually" requirement; the generic typed fallback
(below) covers future/unknown ids and imported placeholders.

Field types: `TEXT`, `MULTILINE`, `PASSWORD`, `EMAIL`, `URL`,
`NUMBER`, `DECIMAL`, `SLIDER`, `TOGGLE`, `SINGLE_PICKER`,
`MULTI_PICKER`, `APP_PICKER`, `CONTACT_PICKER`, `FILE_PICKER`,
`COLOR_PICKER`, `TIME_PICKER`, `DATE_PICKER`, plus `VARIABLE`
(existing variables + `{magic}` tokens) and `MACRO_PICKER`
(macros/action blocks from `Store`).

Examples of the typed treatment: battery/volume/brightness sliders,
`time`/`set_alarm` time pickers, `calendar_add` date+time+duration,
`day_of_week`/`day_of_month`/`month` multi-pickers, `open_app` /
`app_launched` / `foreground_app` app picker, `send_sms`/`make_call`
contact picker, file actions file browser, `edge_light` /
`camera_circle` / `check_pixel_color` colour picker, on/off/toggle
single pickers, comparison-operator pickers for
`var_compare`/`if`/`if_condition`/`variable_changed`, sensor pickers,
stream pickers, sound picker (bundled tones, editable for file paths).

## Param encoding (unchanged, byte-compatible)

Inspected in `Macro.java`, `Engine.java`, `V5.java`, `V6.java`:

- Trigger: one string, `Macro.triggerParam`.
- Action: two strings, `ActionItem.param` + `param2`.
- Constraint: one string, `Constraint.param`.
- Sub-fields are joined per item with `|` (most), `,` (lists,
  `lat,lon,radius`, days), `\n` (`regex_replace` param2), ` `
  (calendar date + time), `-` (time range, random min-max), or `""`
  (unit suffix, e.g. interval `30s`). Each schema field declares its
  exact joiner, mirroring the existing `Macro.*ParamHint` texts and
  the engine `split()` calls.
- Empty trailing sub-fields are dropped on encode (engine treats
  missing and empty the same); empty leading/middle segments are
  preserved (`|text` = SMS trigger with no sender filter).
- The last sub-field keeps separator characters verbatim on decode,
  so free text containing `|` round-trips.
- `Schema.encode(Map)` → `{param, param2}`;
  `Schema.decode(param, param2)` → field values for pre-filling;
  `Schema.validate(values, fa)` → error strings.

Safety: the dialog computes a decode→encode→decode round-trip; if a
typed edit would lose information (exotic forms such as the
comma-list form of `random`, the condition form of `if`, stream form
of `volume_increment`), it opens in **Advanced (raw)** mode with a
note instead of silently mangling the value. The raw switch is
always available.

## Generic typed fallback

For ids without an explicit schema (future ids, import placeholders),
`ItemConfig.schemaFor(kind, id)` infers a typed field from the
existing `Macro` param hint: percent → slider, on/off → picker,
package → app picker, phone → contact picker, path/file → file
picker, `#RRGGBB`/colour → colour picker, `HH:MM` → time picker,
variable → variable picker, URL/password/number/multiline likewise,
else text. Unknown ids with no hint keep both raw text fields so
nothing is lost.

## Summary sentences (en/fa)

`ItemConfig.summarize(macro, fa)` and
`ItemConfig.itemSummary(kind, id, param, param2, fa)`, with an
optional `LabelProvider` so MainActivity can pass its own fa labels
(core fa labels are also built in; V5/V6 fa labels are used
automatically; remaining labels fall back to English inside a
Persian sentence frame).

- en: `When Time of day (Time: 08:30), then Show message
  (Message: Good morning); Vibrate (Vibrate: 500 ms). Only if
  Wi-Fi connected.`
- fa: `وقتی ساعت روز (ساعت: 08:30)، آنگاه نمایش پیام (متن: Good
  morning); لرزش (مدت: 500 ms). فقط اگر وای‌فای متصل است.`

Passwords are masked (`•••`) in summaries. The dialog shows the
item summary live as fields change.

## Test-action callback

`ConfigDialog.TestCallback.onTest(kind, id, param, param2)` receives
the currently edited, encoded values. Default behaviour
(`ConfigDialog.defaultTestCallback(activity, ownerMacro)`):

- action → runs just that action via `Engine.execute` on a throwaway
  macro (constraints bypassed, like the existing Test run);
- constraint → evaluates now via `Engine.evalConstraint` on a
  background thread and toasts holds / does not hold;
- trigger → runs the owner macro with the edited trigger parameter
  (owner not mutated); `showTrigger` wires this automatically.

Pass `Options.test(...)` to override, `Options.showTest = false` to
hide the button.

## Duplicate / disable / reorder (pure logic)

- `ItemConfig.duplicateAction(list, i)` / `duplicateConstraint` —
  insert a copy after `i`, return new index.
- `ItemConfig.move(list, from, to)` (clamped), `swap(list, i, j)`.
- `ItemConfig.setActionDisabled(list, i, bool)` /
  `setConstraintDisabled(...)`.

Disable encoding: the model has no per-item enabled flag, so a
disabled item's type gets a `disabled:` prefix. Verified against the
current engine: an unknown action returns `Unknown action: …` and
the macro continues (`Engine.runAction2` default), and an unknown
constraint passes (`Engine.constraintOk` default), so disabled items
are inert with **no shared-file change**. Costs/caveats: one
`Unknown action` log line per run; flow markers
(`if`/`else`/`loop`/…) refuse to disable (engine matches them by
type); pickers/labels should display `ItemConfig.baseType(type)`
with a disabled marker (`itemSummary` already does). If a real
`enabled` flag is later added to `Macro.ActionItem`/`Constraint`,
these helpers are the single place to swap the encoding.

## Integration into MainActivity editor (exact calls)

All calls below were compile-checked against the current tree.
No new permissions, resources, or manifest entries are needed
(`READ_CONTACTS` and `QUERY_ALL_PACKAGES` are already declared;
contact/app pickers degrade to manual entry without them).

1. Add an options factory (uses MainActivity's existing private fa
   label methods and palette fields):

```java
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
```

2. Trigger section: replace the `triggerParamField` creation
   (currently `field(Macro.triggerParamHint(...), editing.triggerParam)`
   plus its hint text) with a summary line + configure button, and
   set `triggerParamField = null;` (`captureEditor()` already
   null-checks it, so it will not overwrite the dialog's value):

```java
triggerParamField = null;
content.addView(text(ItemConfig.itemSummary(ItemConfig.TRIGGER,
        editing.trigger, editing.triggerParam, "", fa,
        configOptions().labels), 13, MUTED, false));
content.addView(actionButton(t("Configure trigger",
        "پیکربندی تریگر"), v -> {
    captureEditor();
    ConfigDialog.showTrigger(this, editing, configOptions(),
            () -> showTab());
}));
```

   Also, after picking a new trigger type in the existing
   `pickCategorized(...)` callback, optionally open the config
   dialog immediately instead of only `showTab()`.

3. Actions: replace the body of `editActionDialog(a, done)` with:

```java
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
```

   This keeps the existing Change-type flow and adds typed fields +
   Test. The add-action flow already calls `editActionDialog`, so it
   picks this up unchanged. Action-block editor shares
   `addActionCards`, so it benefits too.

4. Constraints: replace the body of `editConstraintDialog(con, done)`
   with:

```java
private void editConstraintDialog(final Macro.Constraint con,
                                  final Runnable done) {
    ConfigDialog.showConstraint(this, con, configOptions(), done);
}
```

5. Optional editor/card upgrades (pure-logic helpers, no engine
   change): in `addActionCards`, replace the hand-rolled
   up/down/copy code with `ItemConfig.move(actions, idx, idx - 1)`,
   `ItemConfig.move(actions, idx, idx + 1)`,
   `ItemConfig.duplicateAction(actions, idx)`, and add a
   Disable/Enable small button calling
   `ItemConfig.setActionDisabled(actions, idx,
   !ItemConfig.isDisabledType(a.type))` (toast if it returns false —
   flow marker). Show `ItemConfig.itemSummary(ItemConfig.ACTION,
   a.type, a.param, a.param2, fa, configOptions().labels)` on the
   card instead of raw `a.param`/`a.param2` lines. Same for
   constraint cards with `duplicateConstraint` /
   `setConstraintDisabled` / `move`.

6. Optional macro list: replace the hand-built summary in the macro
   card with `ItemConfig.summarize(m, fa, configOptions().labels)`.

Build: nothing to change — `build.sh` already compiles
`find src gen -name '*.java'`, so both new files are picked up
automatically.

## Verification done

- `javac -source 8 -target 8 -encoding UTF-8` against
  `macrodroid-termux-merge/tools/android-35/android.jar` +
  existing `build/classes`: **both files compile clean** (only the
  usual bootstrap-classpath warnings).
- JVM logic test (stub `Macro`/`V5`/`V6` generated from the real
  source id lists, since the android.jar stub throws on
  `Looper.getMainLooper`): explicit coverage 158/158, 222/222,
  128/128; every explicit id exists in the real `Macro` lists; no
  duplicate field keys; 40+ decode→encode round-trips byte-identical
  (pipe/comma/newline/space/dash/suffix joins, leading-empty
  segments, `days=` prefix, free text containing `|`, raw
  `http_request` param2); summary en/fa; duplicate/move/disable
  helpers incl. flow-marker refusal; slider validation. All pass.
- The exact integration calls above compile-checked in a stub
  Activity mirroring MainActivity's private methods/fields.
- Not device-tested (no device in this environment): dialog layout,
  picker behaviour, RTL rendering, and permission flows need an
  on-device pass after integration.

## Honest limits

- File picker is an internal browser returning a real filesystem
  path (starting at `Download/MDAuto`, the engine's relative-path
  base), because engine file actions expect paths, not SAF
  `content://` URIs. Unreadable folders show a note; manual path
  entry always works.
- Contact picker needs `READ_CONTACTS`; without it, it requests the
  permission once and manual entry remains available.
- App picker lists all installed apps (`QUERY_ALL_PACKAGES` already
  declared); the package field stays editable for partial-match
  filters and uninstalled packages.
- A few exotic param forms are raw-mode only (see Safety above);
  the dialog detects them and says so instead of losing data.
- Disabled items log one `Unknown action` line per run until/unless
  a real per-item enabled flag is added to the model.
- Fa field labels cover common field keys; untranslated field labels
  and some item labels fall back to English (sentence frame and
  common labels are Persian; MainActivity's label provider covers
  the rest once integrated).
