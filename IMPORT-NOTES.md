# MDAuto Importer — notes for the integrator

Clean-room interoperability importer: parses the user's own exported
macro/backup JSON and converts it to MDAuto's own macro model. No
third-party code, strings or assets; only item type names (`m_classType`),
field names and the user's own data are read.

## Files

| File | What |
|---|---|
| `src/com/mdauto/Importer.java` | Parser + converters + `ImportResult` report object |
| `src/com/mdauto/ImportMapping.java` | Generated 451-row mapping table (see below) |
| `tools/test_import.py` | Simulation test (mirrors conversion rules, driven by the real mapping table) |
| `IMPORT-NOTES.md` | This file |

Nothing else was edited. `MainActivity`/`Engine`/`Macro`/manifest wiring is
the integrator's job.

## API

```java
// Dry run / report preview (no storage touched):
Importer.ImportResult preview = Importer.parse(jsonString);

// Parse + save (macros appended via Store, variables merged via Vars).
// Call off the UI thread (file IO).
Importer.ImportResult result = Importer.importFromJson(context, jsonString);

result.ok();                 // error == null && macrosImported > 0
result.summary();            // one-line counts for a dialog
result.details;              // List<String> human notes (losses, assumptions)
result.macros;               // List<Macro> as imported (fresh ids)
result.variables;            // Map<String,String> merged globals
result.categories;           // List<String>
result.guidRemap;            // source GUID (string) -> new macro id
result.converted();          // triggers+actions+constraints converted
result.placeholders;         // inert placeholder items
result.failed;               // items not imported at all
result.sourceKind;           // single | wrapper | backup | array | mdauto | unknown
result.error;                // null on success
```

Reading the picked file into a `String` (SAF/`ACTION_OPEN_DOCUMENT`, share
intent, etc.) is the integrator's job; the importer takes JSON text only
(zip containers are **not** handled — see Unknowns).

### Accepted inputs (sniffed)

1. **Single macro** — object with `m_triggerList`/`m_actionList`
   (the `.macro` fixture format).
2. **Export wrapper** — `{macroExportVersion, macro, globalVariables,
   userIcons, aiFeedback, ...}`; `macro` may be an object or array;
   `exportedActionBlocks` inside a macro are imported as macros in
   category `Action Blocks`.
3. **Full backup (best-effort)** — object with sections under any of
   `macros`/`macroList`/`m_macros`/`macroArray`/`allMacros`,
   `categories`/`categoryList`/`m_categories`,
   `globalVariables`/`variables`/`m_globalVariables`,
   `actionBlocks`/`exportedActionBlocks`; `settings`/`userIcons` counted
   in `details` and ignored. If no known section matches, one level of
   nesting is scanned for arrays of macro-like objects; otherwise the
   report lists the top-level keys found.
4. **Bare array** of macro objects (mixed foreign/MDAuto items allowed).
5. **MDAuto's own export** — `{app, version, macros, variables}` or a
   single own-format macro; imported via `Macro.fromJson` with fresh ids.

## Mapping coverage

`ImportMapping.java` was **generated programmatically** from Appendix A of
`SCAN-REPORT.md` (parse every table row, then apply a curated override
table mapping a type to an existing MDAuto ID only where semantics match an
implemented engine feature, validated against `Macro.TRIGGERS/ACTIONS/
CONSTRAINTS`). Do not hand-edit rows; regenerate the same way.
`tools/test_import.py` cross-checks the table against Appendix A and
against the live ID arrays in `Macro.java`.

| Kind | Types | Mapped to MDAuto ID | Placeholder |
|---|---|---|---|
| Triggers | 137 | 57 | 80 |
| Actions | 222 | 108 | 114 |
| Constraints | 92 | 41 | 51 |
| **Total** | **451** | **206** | **245** |

(v4 counts, against 86 trigger / 126 action / 78 constraint IDs in
`Macro.java`. If the engine grows new IDs, add overrides and regenerate
— the test will flag stale targets.)

- **Placeholder** = imported as an inert item of type `placeholder`
  (not in `Macro.ACTIONS`): `param` = original `m_classType`,
  `param2` = original JSON verbatim. The engine reports it as an unknown
  action and skips unknown constraints, so it can never run anything, and
  the original can be inspected/re-exported. Unknown future types (not in
  the table) also become placeholders.
- Some mapped types are **dynamic**: the table holds the nominal ID and
  the hand mapper picks the variant from fields (screen on/off,
  charger on/off, battery above/below, UI click/paste/set-text/global,
  HTTP GET vs request, launch app vs activity, sunrise vs sunset,
  if/loop conditions, …). A mapped type whose variant can't be expressed
  (e.g. Wi-Fi *toggle*, coordinate click, unsupported text-manipulation
  mode) degrades to a placeholder with a `details` note instead of
  guessing.

## Hand-tuned field mappers (204 class types)

`Importer.HAND_TUNED` lists them; the test asserts ≥50 and that all are
mapped. The remaining mapped types (AppActivityLaunched, Location
triggers) use the generic known-field mapper.

- **Triggers (30):** Empty→manual, SystemTime→time (+day filter becomes a
  `day_of_week` constraint), BatteryLevel→battery_low/high,
  ExternalPower→charger_on/off, WiFiConnection/WifiSSID→wifi_on/off (+SSID),
  ScreenOnOff, IncomingSMS→sms_received (`sender|contains`),
  Incoming/Outgoing/Ended call, Notification→notification_posted
  (`package|contains`), ApplicationLaunched→app_launched,
  Bluetooth→connected/disconnected (+device), Headphones, Shake,
  LightSensor→light_above/below, Proximity→near/far,
  Geofence→location_enter/exit (`lat,lon,radius`), Calendar→calendar_soon,
  NFC→nfc_tag, AirplaneMode, Boot→device_boot,
  RegularInterval→interval (min; sec/hour converted),
  SunriseSunset→sunrise/sunset (+offset), WebHook→webhook
  (`port|path|token`, local endpoint — cloud URL won't work, noted),
  FileChanged→file_changed, WidgetPressed→widget_tapped,
  QuickSettingsTile→tile_tapped, FloatingButton→floating_button.
- **Actions (59):** LaunchActivity/LaunchAppActivity→open_app/open_activity,
  Pause→wait (sec+ms), UIInteraction→ui_click (text or `id:viewId`) /
  ui_paste / ui_set_text / global_action, Toast, Notification (title+body
  joined), Vibrate, CameraFlashLight→flashlight, OpenWebPage→open_url,
  HttpRequest→http_get/http_request (method, headers, body, response var),
  ShellScript→shell (+output var; root request noted, not honoured),
  SetVolume/SetBrightness (percent, fraction form handled),
  SetScreenTimeout, SetWifi/SetBluetooth/SetPriorityMode→wifi_toggle/
  bluetooth_toggle/dnd (toggle-only → placeholder), SendSMS, MakeCall,
  SendEmail (`subject|body`), SpeakText→tts, Clipboard/UpdateClipboard
  (get vs set), TakeScreenshot, TakePicture, RecordMicrophone,
  SetWallpaper, AddCalendarEntry, GetContacts, WriteToFile (append mode),
  ReadFile, FileOperationAllFiles→file_delete/file_copy/zip/unzip
  (move/rename → copy, noted), JsonParse, TextManipulation (regex replace
  only), SetVariable→set_var/math (expression), Message/Confirm/Option
  dialog→dialog (options lost, noted), PlaySound, ControlMedia,
  PressBack/LaunchHomeScreen/ExpandCollapseStatusBar→global_action,
  ForceMacroRun→run_macro, ActionBlock→run_block, DisableMacro,
  IfCondition→if, Else/EndIf, ElseIf→else+if pair, Loop→loop
  (count / while / foreach), EndLoop, Break/ContinueLoop,
  IterateDictionary→loop foreach, ArrayManipulation/
  ClearDictionaryArrayEntry→var_op, FloatingButtonConfigure→
  floating_button, CustomScene→scene_dialog (text/buttons only).
- **Constraints (8):** BatteryLevel→battery_gte/lte, Wifi→wifi_connected/
  disconnected, ScreenOnOff, ExternalPower→charging/not_charging,
  TimeOfDay→time_range, DayOfWeek→day_of_week,
  MacroDroidVariable/CompareValue→var_compare (`name|op|value`).

## Semantics & lossy conversions (all noted in `result.details`)

- **GUID remap:** every macro/action-block gets a fresh UUID;
  `m_GUID` → new id is in `guidRemap`, and run-macro/action-block/
  disable-macro references resolve through it (name fallback, noted).
  Item `m_SIGUID`s are dropped. Re-importing appends duplicates.
- **One trigger per macro:** first convertible trigger wins; extra (OR)
  triggers are preserved as placeholder actions. No convertible trigger →
  imported **disabled** with a manual trigger.
- **Disabled items:** disabled actions → placeholders (MDAuto actions have
  no per-action enabled flag); disabled triggers/constraints skipped.
- **Per-item constraints** (on a trigger/action) can't be enforced;
  preserved as one placeholder action before the item. Macro-level OR
  constraints become AND (stricter), noted.
- **Variables:** types 0 Boolean, 1 Integer, 2 String, 3 Decimal,
  4 Dictionary, 5 Array, 6 Color → `Vars` strings (`true/false`, number,
  text, JSON object/array text, `#AARRGGBB`). Dictionary entries
  (`entries[{key, variable{...}}]`, nested dicts stay nested JSON) and
  arrays (ordered by numeric key) handled. **Locals are flattened to
  globals**, renamed on value conflict (`name_MacroName` /
  `name_imported`), and `{v=name}`/`{lv=name}` rewritten to `{name}`
  (dictionary indexing `{v=name[key]}` degrades to `{name}`, noted).
  On save, a variable colliding with an existing global of a different
  value is renamed and references rewritten — existing variables are
  never silently overwritten. Secure-flagged variables import as plain
  variables, noted. Names are sanitised to `[A-Za-z0-9_]`.
- **Categories:** macro `m_category` kept as-is; backup category lists
  collected into `result.categories` (no separate category store exists;
  macros carry the string).
- **Dropped, noted:** description (truncated into `details`), user icons,
  settings, favourite/heading colour, shell root flag, long-click
  (becomes click), action-block input/output mapping (flattened globals).

## Unknowns / needs a real sample

1. **Full-backup container**: extension, zip vs plain JSON, exact section
   keys, version field, encryption — all unconfirmed (per SCAN-REPORT §8).
   The sniffer is defensive but a real backup from the user's phone is
   needed to confirm. Zip input is not handled yet (API takes JSON text).
2. **Field names** beyond the fixture (Empty/LaunchActivity/Pause/
   UIInteraction are fixture-verified) are best-effort candidate lists
   (`m_text`/`text`/`m_message`/…); the per-type schema yaml mentioned in
   the scan report is not in this project. Golden-file samples per type
   would let each mapper be pinned down.
3. **Numeric enum codes** (HTTP method, comparison operator, media mode,
   day-of-week numbering, on/off option lists) are guessed only where
   noted in `details`; string forms are handled exactly.
4. **Magic-text system tokens** other than `{v=}`/`{lv=}` are left as-is;
   MDAuto resolves `{date} {time} {datetime} {battery} {now}` and leaves
   unknown tokens untouched, so foreign tokens show literally until the
   resolver grows parity.
5. Variable object shape (exact key spellings for name/type/value/entries)
   is sniffed across several spellings; confirm with a wrapper/backup
   sample containing dictionary/array/color variables.

## Test

```
$ python3 tools/test_import.py
mapping table: 451 entries {...}; mapped to MDAuto IDs: 206 {...}; placeholder: 245
engine IDs: { trigger: 86, action: 126, constraint: 78 }; all mapped targets valid
hand-tuned field mappers: 204 class types
fixture: TelegramX-Login.macro
  ... manual trigger, 11 actions:
  open_app, wait, ui_click, wait, ui_paste, wait, ui_click, wait,
  ui_click, wait, ui_click   (0 placeholders)
synthetic wrapper: OK (magic text, dict/array/color vars, if/else/loop,
  unmapped + disabled placeholders)
synthetic backup: OK (macros/categories/globalVariables sniffed)
ALL TESTS PASSED
```

The Python test *simulates* conversion (mirrored rules, real mapping
table); it does not execute the Java. Compile check performed:

```
javac -source 8 -target 8 -cp android-35/android.jar:build/classes \
  src/com/mdauto/ImportMapping.java src/com/mdauto/Importer.java   # OK
```

A full-tree compile at the same moment failed only in a sibling's
in-progress `Engine.java` (illegal escape), unrelated to these files.

## v4 importer expansion

Direct conversion rose from 99/451 to **206/451**: 57 triggers, 108
actions and 41 constraints. 107 additional class types were mapped after
checking field semantics against the scanned schema; 204 mapped types now
have hand-tuned field mappers (the two remaining generic-only types are
the app-activity-launched and location triggers). The import summary now
includes `206/451` direct type coverage.

Variant handling added for battery temperature, battery saver, app
install/remove/update, NFC/GPS/USB/dock, dark theme, auto-rotate, ringer
mode, overall data state, VPN, flip/orientation, generic sensors,
variable change, macro finished/error, intent received, clipboard,
active/missed calls, and the v4 action/constraint families listed in
README.md/FEATURES.md. Existing shell import now distinguishes normal,
root and Shizuku variants; category enable/disable/toggle, status-bar
expand/collapse, Wi-Fi SSID constraints and arbitrary value comparison
are also converted.

Some variants remain approximations and are noted in `result.details`
(for example not-connected-to-SSID, not-active foreground app, IP
not-match, DND not-in-mode, macro/category toggle where only a one-way
state can be represented, and multi-app notification configuration).
MQTT/Home Assistant field names are best-effort because exact schema
entries were not found under those class names during the scan.

`tools/test_import.py` now also builds a synthetic v4 macro covering
battery-temperature trigger, JavaScript, notification click, typed send
intent, root shell, category enable, SSID/value/system-setting/day-of-
month constraints, and asserts zero placeholders for that macro.

## v5 importer expansion

Direct conversion rose from 206/451 to **402/451**: **123/137 triggers,
190/222 actions, 89/92 constraints**; 49 types remain placeholders.
196 additional class types were mapped onto the new v5 engine IDs (and a
few pre-existing equivalents: HttpServer/WebHook2way → `webhook`,
GetLightLevel → `sensor_read`, KeepAwake → `screen_wake`, OpenFile →
`send_intent` VIEW, OverlayDialog → `scene_dialog`, SelectionDialog →
`dialog`, WhatsApp → `contact_via_app`, LocationMode → `system_setting`
secure:location_mode, PhoneRinging → `in_call`). All 196 have hand-tuned
field mappers, for **400 hand-tuned types** total (the two generic-only
types remain AppActivityLaunched and Location). The import summary shows
`402/451` direct type coverage via `ImportMapping.MAPPED/TOTAL`.

Field-mapping notes (all losses noted in `result.details` where they
occur): on/off state comes from explicit boolean/string fields first;
option-list integers (0 = on/enable, 1 = off) are only used for actions
that require a concrete state, never guessed for triggers/constraints
(empty = either). `LogicConstraint` builds a real AND/OR/NOT expression
over its converted nested constraints (unconvertible leaf → whole logic
constraint becomes a placeholder; nested logic is inlined; leaf params
with spaces are flagged). AI text actions (query/rewrite/summarise/
proofread/translate) import with placeholder endpoint/model and
`{ai_api_key}` for the user to fill, since those were app settings, not
macro fields. Wear/AndroidWear types import as intent-bridge
`wear_event`/`wear_send` (no Wearable Data Layer). Assistant, email,
activity-recognition, sleep, Android Auto, notification-button and
logcat conversions inherit the engine heuristics/limits documented in
V5-ENGINE-NOTES.md. `SetKeyguard` unlock variant, like other unsupported
variants, degrades to a placeholder instead of guessing.

Remaining 49 placeholders: triggers Day, DialNumber (infeasible),
FileOpened, FloatingTextClicked/ShownHidden, HomeButtonLongPress
(infeasible), MacroDroidIconLongPressShortcut, PowerButtonToggle/
LongPress (infeasible), PriorityMode, ScreenshotContent, Shortcut,
Stopwatch, Timer (14); actions AiGenerateMedia, CancelActiveMacro,
CheckImageOnScreen, CheckPixelColor, CheckTextInScreenshot, ClearDialog,
ClearLog, ConfigureWidgetButton, ConfirmNext, ElseIfConfirmedThen,
ExportMacros, HeadsUpNotifications, HttpServerResponse, IfConfirmedThen,
ImageDescription, ImportMacros, JsonOutput, Log, OpenMacroDroidLog,
RestoreNotifications, SetLocationUpdateRate, SetMacroDroidIcon,
SetNotificationBarIcon, SetNotificationSound, ShareLocation,
ShowVolumePopup, SummariseMacros, TerminateRunning, TranscribeAudio,
VolumeIncrementDecrement, WaitUntilTrigger, WebHook2wayResponse (32);
constraints AutoSync, NotificationVolume, SpeakerPhone (3).

`tools/test_import.py` now parses engine IDs from Macro.java + V5.java,
asserts 402 mapped (123/190/89) and 400 hand-tuned, keeps the
TelegramX-Login fixture (11 actions, 0 placeholders), wrapper (placeholder
example is now TranscribeAudio, since Reboot converts), backup and v4
synthetics, and adds a v5 synthetic (toast trigger, airplane mode, mutex,
reboot, AI text, logic-OR constraint, placeholder preservation).
