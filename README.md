# MDAuto

Our own Android automation app with an embedded Termux terminal.
Original code and branding, owned by its authors. Inspired by the generic
concept of trigger/action automation apps; no MacroDroid code, assets, or
trade dress is used.

- Package: `com.mdauto` (10 chars, same length as `com.termux`, so the
  bootstrap's hardcoded paths could be same-length patched)
- minSdk 24, targetSdk 28 (required to exec extracted bootstrap binaries)
- arm64-v8a

## Build

`./build.sh` — aapt2 + javac + d8 + zipalign + apksigner, using the
toolchain in `~/workspace/macrodroid-termux-merge/tools` and the Termux
terminal library sources in `attempt2/termux-src/termux-app`.
Signed with `mdauto.keystore` (alias `mdauto`, password `mdauto123` —
change before any public release and keep the keystore safe; updates must
use the same key).

## Structure

- `src/com/mdauto/` — app code: MainActivity (UI), Macro (trigger +
  ordered actions + constraints), Store (JSON persistence, import/export),
  Vars (global variables), LogStore (run history), Engine (trigger
  dispatch + actions), MonitorService (screen/battery/Wi-Fi/Bluetooth/
  headset/airplane/sensors/call/app-launch/calendar/location watcher),
  Receivers (boot/power/SMS), AlarmReceiver, MDAutoAccessibilityService
  (UI click/set-text/paste, screenshot, lock, global actions),
  MDAutoNotificationListener, HelperActivities (dialog/photo/NFC/admin),
  TerminalActivity (terminal host).
- `assets/bootstrap-aarch64.zip` — Termux bootstrap, paths patched
  `com.termux` -> `com.mdauto`.
- `lib/arm64-v8a/libtermux.so` — Termux PTY JNI library.

## v2 features (versionCode 2, versionName 2.0)

Tabs: Home, Macros (search + category filter), Vars, Log, Templates,
Termux, Settings (runtime + special-access permission links,
import/export JSON via file picker or Download/MDAuto).

Model: multiple ordered actions per macro (v1 JSON auto-migrates),
constraints (time range, battery >=/<=, Wi-Fi, screen, charging,
variable compare, day of week), global variables with {var} substitution
plus magic {date} {time} {datetime} {battery} {now}, run log (last 200).

Triggers (32): manual, time, battery below/above (threshold crossing),
charger, Wi-Fi (optional SSID), screen, SMS (sender|text), incoming/
outgoing/ended call, notification posted (package|text), app launched
(UsageStats polling, needs Usage access), Bluetooth connect/disconnect,
headset plug/unplug, shake, light above/below lux (crossing), proximity
near/far, location enter/exit radius, calendar event starting soon,
NFC tag, airplane mode, device boot.

Actions (56): v1 set plus open activity, HTTP request with
method/headers/body + response to variable, shell/Python output to
variable, clipboard get, send SMS, make call, Wi-Fi/Bluetooth toggle
(Android 10+/13+ limits reported in result, settings panel opened),
brightness, screen timeout, lock screen, screenshot, UI click/set-text/
paste and global actions (Accessibility), wallpaper, record audio,
take photo (camera app confirms), email composer, calendar add,
contacts lookup, file write/read/delete/copy, zip/unzip, JSON path,
regex replace, math, date/time format, random, play sound, media
control, Do Not Disturb, set variable, OK/Cancel dialog to variable,
repeat previous action N times, if-condition skip-next, stop macro,
run/enable/disable macro.

Terminal: full Termux terminal emulation, extra-keys row, bootstrap
extraction on first open, `pkg`/`bash`; install Python with
`pkg install python`.

Not device-tested; several features need permissions/special access
granted in the Settings tab (Accessibility, Notification access, Usage
access, modify system settings, DND access, battery exemption, exact
alarms, background location).

See NOTICE for open-source attribution.

## v3 (2026-12-14)

- UI redesign: bottom tabs Home/Macros/Templates/Termux/Settings + drawer
  (Variables, Log, Action Blocks, Import/Export, Permissions, About),
  dashboard tiles, macro cards, 3-section editor, fa+en with RTL.
- Engine: structured If/Else/EndIf + Loop/EndLoop/Break/Continue, action
  blocks with in/out variables, dictionary/array/color variables, 93
  magic-text tokens, scenes-lite dialog action.
- Importer: MacroDroid .macro / export wrapper / best-effort backup JSON,
  451-type mapping table (99 converted, 352 placeholder-preserving),
  import report. See IMPORT-NOTES.md; test: tools/test_import.py.
- New triggers: interval, sunrise/sunset, webhook/HTTP server (LAN, token),
  file changed, widget/tile/floating-button. Widget + QS tiles + overlay
  floating button. Terminal: multi-session tabs + Install Python button.

## v4 (2026-12-14)

Deep clean-room expansion from the scanned feature/UI/logic patterns:
original MDAuto code, icons, text and branding; no reference-app code,
assets or exact text copied. Engine IDs now total 86 triggers, 126
actions and 78 constraints. Catalog status is 218/357 grouped rows
implemented (see FEATURES.md for planned/special/infeasible remainder).

New trigger coverage includes battery temperature/saver, device unlock,
app install/remove/update, NFC/GPS/USB/dock state, dark theme,
auto-rotate, ringer mode, data/VPN state, flip/orientation, generic
sensor thresholds, photo taken, torch, variable changed, macro
finished/error, custom intent received, clipboard, active/missed call.

New action coverage includes say-time, voice input, forward SMS,
speakerphone/mic mute, call log, variable/category control, auto-rotate/
sync, screen wake, dim overlay, notification shade/clear/dismiss/click/
list, screen-text read/check, key events, floating text, kill background
apps, app notification settings, installed apps, typed send-intent,
share text, last photo, device-credential authentication, alarm clock,
stopwatch, sync, ringtone, QS tile state, widget refresh, connectivity,
Wi-Fi scan, data used, sensor/sound/location reads, AES-GCM text
encrypt/decrypt, WebView JavaScript with variable bridge, UDP, minimal
MQTT publish, Home Assistant service call, contact-via-app, embedded and
external Termux command, root (`su`) and Shizuku/`rish` shell hooks,
pinned shortcut creation, video recording, calendar read, ringer mode,
and QR generation through Python + `qrcode` in the embedded terminal.

New constraints include locked/unlocked, Bluetooth/headphones, airplane,
data/roaming/VPN/NFC/GPS, app installed/enabled, in-call, music,
volume/brightness/battery-temperature comparisons, DND, theme,
auto-rotate, torch, battery saver, value comparison, foreground app,
calendar busy/free, time since boot, macro enabled/disabled, system
setting, accessibility state, day/month, sunrise/sunset daytime,
SSID/IP match and ringer mode, including negative variants where useful.

Importer direct conversion expanded from 99/451 to **206/451** raw item
types (57/137 triggers, 108/222 actions, 41/92 constraints), with 204
hand-tuned field mappers and 245 preserved placeholders. Import report
shows direct type coverage. See IMPORT-NOTES.md.

UI: picker categories/order expanded for all new IDs, Persian labels for
new items, RTL retained, shortcut-run intent handling, broader runtime
permission requests and permission-center flow retained from v3.

Not device-tested. Features may require accessibility, notification
access, usage access, overlay, write-settings, DND access, location,
microphone/media, exact alarms, background operation, root/Shizuku, an
installed external Termux with external-apps enabled, or Python packages,
depending on the item. Exact full-backup container compatibility still
needs a real user backup sample.

## v5 (2026-12-14)

Completeness batch, still original MDAuto code/materials (own templates,
icons, sounds, translations, help text; patterns only, no reference-app
code/assets/text). Engine IDs now total **146 triggers, 192 actions and
121 constraints** (+60/+66/+43 in v5, in `V5.java`): app/automation/macro
state, data SMS, SMS sent, notification removed/button, toast, activity,
app enabled, BLE beacon, fold angle, signal/roaming/cell/transport/IP,
hotspot/USB tethering, failed unlock, screen content, UI clicked,
camera/mic in use, music/track/media/volume buttons, assistant,
keyboard, swipe/drawer/scene/share/link/process-text, MQTT, email
(mail-notification heuristic), Home Assistant, Spotify, Android Auto
(car-mode proxy), activity/sleep heuristics, weather (Open-Meteo),
auto-sync, daydream, work profile, system-setting, logcat, modes, data
usage, SIM, accessibility/Shizuku state, MCP server, Wear intent bridge,
run-command intent, calendar-ended; and matching actions/constraints
(privileged ladder root → Shizuku/`rish` → ADB-granted secure settings,
watcher accessibility service, device-admin watcher, logic AND/OR/NOT
constraint tree, AI text via user endpoint, chart, mutex, OCR/Java via
terminal packages). Honest partials are listed in V5-ENGINE-NOTES.md and
FEATURES.md: catalog status **349/357 rows implemented**, 4 planned,
1 special, 3 infeasible.

Materials + settings: 68-template local catalog (`assets/templates.json`,
category filter + search, added disabled for review), 78 own vector
icons, 12 bundled sounds (Settings preview; `play_sound` by name, e.g.
`chime_soft`), 12 UI languages (en/fa/ar/tr/ur/hi/es/de/fr/ru/zh/ja;
202 keys each, not native-reviewed; new v5 settings rows are en/fa with
English fallback elsewhere), in-app help (`assets/help/en.md|fa.md`),
light/dark/system theme, 8 accent colours, full backup/restore
(macros+variables+settings, merge or replace).

Importer direct conversion expanded from 206/451 to **402/451** raw item
types (**123/137 triggers, 190/222 actions, 89/92 constraints**), 400
hand-tuned field mappers, 49 preserved placeholders. See IMPORT-NOTES.md;
test: `python3 tools/test_import.py` (fixture + synthetic wrapper/backup/
v4/v5).

Library: ZXing core 3.5.3 (`libs/zxing-core-3.5.3.jar`, Apache-2.0,
SHA-1 verified against Maven Central) bundled for QR/barcode image
decode (`read_qr` with image path) and QR generation (`qr_generate`);
terminal Python (`pyzbar`/`qrcode`, `tesseract` for OCR) remains a
fallback. See NOTICE.

Not device-tested. Many v5 features need watcher accessibility,
notification access, usage access, overlay, device-admin enrolment,
location/Bluetooth, exact alarms, ADB grants
(`WRITE_SECURE_SETTINGS`/`READ_LOGS`), Shizuku/root, or terminal
packages; each action reports the missing access instead of pretending.
Exact full-backup container compatibility still needs a real user
backup sample.

## v8
Full-depth materials: 6,329 string keys en/fa, 3,436 in 34 other locales,
1,112 help files, functional data assets, 5 open fonts, Rhino/BouncyCastle/
osmdroid/Glide/AndroidX/WorkManager libraries wired to features, Tesseract
eng+fas OCR data, onboarding/permission-wizard/catalog/block-library/
variable-inspector/log-viewer/settings/help/picker screens, profiler +
error journal + circuit breaker. APK 145,724,527 bytes. No padding.

## v9 (detail parity, worker 3/3)

Audit against the MacroDroid scan (settings/drawer/dashboard/editor/
categories/scenes/widgets/tiles) with a parity table in
V9-AUDIT-NOTES.md. Added `V9Screens.java` (~4,100 lines, original code):
a registry of **151 functional preference keys in 12 sections** with a
searchable all-settings screen (every key read by a real consumer),
customisable dashboard, macro list with configurable swipe actions and
multi-select, categories manager, scenes library/editor with overlay
preview, generic materials browser (scans `ic_*`/`wp_*` drawables, all
`res/raw` sounds, `assets/fonts`, templates by prefix — new materials
appear without code changes), widgets & tiles hub, QS tiles 9–14
(**17 tiles total**), five new widget types — slider (variable ±),
progress, text/variable, clock, image — with configure screens
(**9 widget types total**), third static app shortcut plus dynamic/
pinned shortcuts, scheduled auto-backup with rotation and optional
AES-GCM encryption, and a grouped 29-entry drawer. Manifest:
40 activities, 28 services, 28 receivers, **76 permissions (unchanged —
no new permission needed)**. Compile-checked with javac + aapt2
compile/link to a throwaway file; no final APK built in this partition,
not device-tested.
