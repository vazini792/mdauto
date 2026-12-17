# MDAuto — Full Scan Report (MacroDroid + Termux) for Clean-Room Reimplementation

**Date:** 2026-12-14 · **Round:** scan only, no APK build · **App:** MDAuto (`com.mdauto`)
**Sources scanned:** MacroDroid 6.3.6 decompile at `~/workspace/macrodroid-termux-merge/decompiled/`
(res/, AndroidManifest.xml, assets/ai yaml catalog + LLM schemas, smali package structure),
attempt2/3/4 reports, `~/workspace/mdauto/FEATURES.md`, Termux official source clone
(attempt2, read-only) + user's decompiled Termux v0.118.3 zip, and our fixture
`~/workspace/your_files/TelegramX-Login.macro`.

**Boundary.** This report is a clean-room inventory: structure, counts, patterns and
interoperability formats described in our own words. No MacroDroid code, strings, icons,
layouts or theme are copied into MDAuto. Feature *names* (trigger/action/constraint class
names) are listed only as an import-mapping inventory. Termux terminal components are
open source (Apache-2.0 / GPLv3) and used with attribution (see `NOTICE`).

---

## خلاصه فارسی (برای کاربر)

اسکن کامل انجام شد؛ این دور فقط بررسی بود و APK جدیدی ساخته نشد تا دور بعد ساخت کامل
بر اساس همین گزارش انجام شود.

- **قابلیت‌ها:** در مجموع **۴۵۱ قابلیت** شمرده شد: ۲۲۲ اکشن، ۱۳۷ تریگر و ۹۲ شرط.
  کاتالوگ کامل و وضعیت هر کدام در `FEATURES.md` است (۹۰ قابلیت در v1+v2 پیاده شده،
  بقیه برنامه‌ریزی‌شده یا نیازمند دسترسی خاص مثل دسترسی‌پذیری، روت یا Shizuku).
- **زبان‌ها:** برنامه مرجع برای **۳۶ زبان** در فهرست رسمی زبان‌هایش دارد (از جمله فارسی)
  و در منابعش ۱۶۶ پوشه values و حدود ۷٬۱۳۲ رشته فارسی در برابر ۸٬۰۸۷ رشته پایه هست.
  برای MDAuto اول فارسی + انگلیسی با پشتیبانی کامل راست‌به‌چپ را می‌سازیم.
- **رابط کاربری:** ناوبری اصلی ۴ تب پایین صفحه (خانه، ماکروها، قالب‌ها، تنظیمات) +
  منوی کشویی کناری با حدود ۳۵ گزینه + داشبورد خانه + ویرایشگر ماکرو با جریان
  «تریگر ← اکشن‌ها ← شرط‌ها». ما همین الگوی چیدمان را با هویت و آیکون‌های خودمان
  بازطراحی می‌کنیم، نه کپی شکل و تم.
- **معماری:** ۲۲۲ اکتیویتی، ۱۱۱ سرویس، ۹۶ رسیور، ۱۴ پرووایدر و ۱۲۱ مجوز. موتور اجرا
  بر پایه سرویس پس‌زمینه، سرویس دسترسی‌پذیری، شنونده نوتیفیکیشن، ویجت‌ها، تایل‌های
  تنظیمات سریع، ساعت Wear OS و برنامه‌های کمکی است.
- **ایمپورت ماکرو و بکاپ MacroDroid:** فرمت `.macro` یک JSON مشخص است و اسکیمای کامل
  فیلدهای هر ۴۵۱ نوع را داخل خود برنامه پیدا کردیم؛ پس نقشه تبدیل همه نوع‌ها به
  MDAuto در همین گزارش آمده. برای تأیید فرمت بکاپ کامل، یک نمونه بکاپ واقعی از
  گوشی شما لازم است.
- **Termux:** ترمینال از دو کتابخانه اپن‌سورس (موتور ترمینال + نمای ترمینال) و یک
  بوت‌استرپ لینوکسی تشکیل شده که `pkg` و پایتون را می‌دهد؛ همان ساختار در MDAuto
  با پکیج خودمان ادامه پیدا می‌کند.
- **برنامه ساخت v3:** اول موتور و مدل داده کامل (متغیرها، شرط‌ها، حلقه و اگر، بلوک
  اکشن)، بعد ایمپورت `.macro`/بکاپ، بعد رابط فارسی/انگلیسی، و سپس قابلیت‌های
  باقی‌مانده کاتالوگ به ترتیب اولویت.

---

## 1. Verified counts (MacroDroid 6.3.6 decompile)

| Area | Count | Source |
|---|---|---|
| Actions / Triggers / Constraints (yaml catalog) | 222 / 137 / 92 = **451** | `decompiled/assets/ai/{actions,triggers,constraints}/*.yaml` |
| Schema class entries (full LLM schema) | 470 (incl. helper types) | `assets/macrodroid-full-llm-schema.yaml` (6,503 lines) |
| Activities / aliases | 222 / 12 | `AndroidManifest.xml` |
| Services | 111 | manifest |
| Broadcast receivers | 96 | manifest |
| Content providers | 14 | manifest |
| `uses-permission` | 121 | manifest |
| Defined permissions | 4 | manifest |
| Layout files | 1,458 in `res/layout` (1,951 across variants) | `res/layout*` |
| Menu files | 55 | `res/menu` |
| Navigation graphs | 1 (4 destinations) | `res/navigation/mobile_navigation.xml` |
| Drawable files | 4,727 (246 `ic_*` in base drawable) | `res/drawable*` |
| Anim / color / raw / font files | 153 / 267 / 169 / 5 (+201 font assets) | `res/`, `assets/fonts` |
| Widget info XML | 29 (incl. 25 Glance sizes 1x1–5x5) | `res/xml/*widget*` |
| Quick-settings tiles | 17 services (1 on/off + 16 macro tiles) | manifest services |
| App shortcuts | 3 | `res/xml/shortcuts.xml` |
| Preference keys | 151 (+12 drawer) across 88 screens | `res/xml/preferences*.xml` |
| Smali classes total | 70,405 across 8 dex roots | `smali*/` |
| Own-package classes visible | ~1,653 under `com/arlosoft` (rest libraries/ads/obfuscated root) | smali package count |

Note: the decompiled tree already contains our attempt-2 edits (a TerminalActivity +
shortcut + one string); counts above are ±that. Class/method names in own code are partly
R8-obfuscated; component class names and the yaml/schema catalog are intact and are the
reliable inventory. ~9,370 classes in one dex use anti-decompile encodings baksmali
drops (attempt2 crash-diagnosis), so smali is **not** a usable source base — another
reason the rewrite is clean-room from behavior/catalog, not transliteration.

### Own-code package structure (pattern only)
Largest own subpackages by visible class count: triggers (728), scene/custom-UI (228),
homescreen (102), widget (100), variables (90), upgrade/billing (36), template store
(31), plugins (30), data (26), utils (22), UI components (20), events (18), Wear OS
(15), action (14+many obfuscated), macro model (14), logging (12), permissions (12),
settings/macrolist/quicksettings/selectable-item-list, actionblock, importexport,
magictext, remotecontrol, rest, ai, appfunctions, logcat, notification, voiceservice,
stopwatch, troubleshooting. Takeaway for our architecture: one module per trigger/action
family, a small core model, separate UI/editor, variables, logging, import/export,
widgets/tiles/wear as satellite modules.

## 2. Languages / i18n scan

- `res/` has 255 directories; 166 are `values*` (locales + size/night/version variants).
- Official per-app language list (`res/xml/locales_config.xml`): **36 locales** —
  en-US, en-GB, ar, bg, bn, ca, cs, de, el, es, **fa**, fr, he, hi, hu, in/id, it,
  iw/he, ja, kk, ko, lt, ms, nl, pl, pt, ro, ru, sk, sv, th, tr, uk, ur, vi, zh-CN, zh-TW.
- String volume: base `values` ≈ 8,087 strings + 18 plurals + 111 arrays;
  `values-fa` ≈ 7,132 strings (≈88% coverage), ar 7,222, de 7,230, es 7,270, fr 7,216,
  ru 7,265, tr 7,236, ur 7,131, zh-CN 7,136. Many other `values-<locale>` folders exist
  beyond the 36 (library strings), so raw folder count overstates app languages.
- RTL: `supportsRtl=true`, `values-ldrtl` present, fa/ar/he/ur shipped.
- Wear icon keyword assets for 35 languages; a translations screen exists in-app.

**MDAuto i18n plan:** ship **fa + en** first with full RTL mirroring, per-app language
picker (AppCompat locales equivalent in our stack), string-resource discipline from day
one (no hardcoded UI text), plurals + number/date formatting via platform APIs, magic-text
tokens stay English (interoperability), then add ar/ur/tr/ru/de/es/fr/zh in that order
using community/own translations — never copying reference translations.

## 3. UI / screens / navigation inventory (patterns, our redesign)

- **Entry:** splash/intro activity → home activity (singleTop, no action bar).
- **Primary navigation:** bottom navigation bar, 4 labeled tabs with filled/outline icon
  selectors: Home, Macros, Templates, Settings; fragment swap via one nav graph
  (start = Home dashboard; deep link to macro list). Material bar caps at 5 — our
  MDAuto already uses the 5th slot pattern for Termux.
- **Drawer:** hamburger opens a side drawer (~35 grouped, alphabetically sorted entries:
  action blocks, AI builder, auto-backup, variables, widgets, videos, help/about…),
  built programmatically from a menu resource into rows.
- **Home dashboard:** toolbar (drawer toggle, title, edit, power/status pill), info/
  upgrade bars, Compose-based tile dashboard (quick-run macros, favourites, stats),
  bottom chrome bars. Tiles are dynamic, not static XML.
- **Macro list:** searchable/filterable card list, categories, favourites, multi-select,
  enable switches, state filter, overflow menu (55 menu files total across app).
- **Editor flow:** edit-macro screen with three stacked sections — Triggers, Actions,
  Constraints — each a reorderable card list with add buttons opening searchable,
  categorized picker screens (add-trigger/action/constraint/condition are separate
  activities); per-item configure dialogs/screens (294 dialog layouts, 76 activity
  layouts, 29 fragment layouts); favourites pinning in pickers; comments, labels,
  disable toggles per item.
- **Satellite screens:** variables manager, action-block list/editor, categories editor,
  notification-channel editor, modes editor, geofence list/map, cell-tower tools,
  stopwatches, system/user log viewers with filters, template store (search, comments,
  profile, subscriptions, upload), plugins list, import/export + selective import,
  auto-backup, settings (151 keys), troubleshooting, translations, videos/help,
  upgrade/purchase, intro/onboarding, password prompt, HTML/JS/Java code editors,
  HTTP-request config, icon picker, directory/file explorer, QR display, remote-control
  settings, AI macro builder.
- **Overlays/scenes:** floating buttons/text, drawer handle overlay, custom scenes
  (user-built overlay UIs), dim/block-touches/animation/edge-light/camera-circle
  overlays, bubble activity, transparent dialogs, swipe triggers.
- **Icon system pattern:** vector drawables, `ic_nav_*` selectors for tabs, per
  trigger/action category icons in pickers, user-selectable macro icons, widget icons.

**MDAuto UI plan (own identity):** keep the proven *layout pattern* (bottom tabs +
drawer for secondary tools + dashboard + three-section editor + categorized pickers)
because it is generic UX, but with our own name, logo, color system, icon set drawn
from scratch, typography and wording. Screens for v3: Home dashboard, Macros,
Templates (own presets), Termux, Settings as tabs; drawer: Action Blocks, Variables,
Logs, Import/Export, Backup, Widgets/Tiles setup, Permissions center, Help/About.
Editor: trigger/action/constraint sections, drag-reorder, search + category chips,
per-item config sheets, test-run button, log peek.

## 4. Architecture scan (reference patterns → our modules)

- **Core service:** a long-lived foreground-capable service coordinates trigger
  registration; dozens of small checker services/receivers per trigger family
  (SMS/call/notification/location/calendar/weather/cell/music/app-running…), alarm
  receivers (interval, day, sunrise/sunset, stopwatch, data-used, email), boot/package-
  replaced receivers, mutex + continue-paused-actions handlers.
- **Accessibility:** two accessibility services (general + UI-interaction) with separate
  configs (`accessibilityservice.xml`, `uiinteractionaccessibilityservice.xml`) powering
  UI click/paste, screen-content triggers, screenshot/OCR checks, global actions.
- **Notification listener:** two variants (pre/post-Oreo) for notification triggers and
  notification-bar buttons.
- **Device admin** (`device_admin.xml`) for lock/failed-login; **overlay** services for
  floating UI; **voice** service/session + recognition trampoline; **Wear OS** data-layer
  listener; **geofencing** transition service; **beacon** (BLE) services; **root**
  (libsu RootService), **Shizuku** provider, **Termux RUN_COMMAND** permission,
  **WireGuard/Amnezia** tunnel control permissions, **Locale/Tasker plugin** host +
  plugin checker, **Firebase** messaging/analytics/remote-config, **WorkManager** jobs,
  **Room** DB, **Glance** widgets, **AppFunctions** service (AI/app-actions schema),
  local-LLM service + AI builder assets, HTTP server/remote-control websocket, REST.
- **Helpers:** separate helper apps pattern for restricted toggles (connectivity/universal
  helpers), Wear companion app, watchface asset.
- **Data:** macro model persisted locally (Room + files), categories, global/local
  variables, action blocks, user icons, logs (system + per-macro + variable), settings,
  auto-backup (local/cloud), template-store account/subscriptions.

**MDAuto v3 architecture plan (modules in one APK, package `com.mdauto`):**
`core-model` (Macro/Trigger/Action/Constraint/Variable/ActionBlock/Category, JSON
persistence + migration), `engine` (trigger registry, constraint evaluator, action
sequencer with if/loop/wait/labels, variable/magic-text resolver, run log, mutex),
`triggers-*` (time, telephony, notification, location, sensors, connectivity, app,
system), `actions-*` (system, media, files, network, UI-interaction, shell/python),
`services` (monitor foreground service, accessibility, notification listener, device
admin, tiles, widgets, boot/alarm receivers), `importer` (MacroDroid .macro/backup +
own JSON), `terminal` (Termux libs + bootstrap manager), `ui` (tabs/drawer/editor/
pickers/settings/permissions center), `i18n` (fa/en). Keep plain-Java/framework build
until size forces AndroidX; every trigger/action = one small class + registry entry +
config schema, mirroring the catalog so coverage is auditable.

## 5. Data model & execution logic (from schema assets)

- **Macro:** name, enabled, completed, GUID, category, description, heading color,
  favourite, exclude-log/logging level, OR-constraints flag, localVariables,
  triggerList (≥1, OR logic), actionList (flat, sequential), constraintList (AND/OR),
  exportedActionBlocks, timestamps/flags (disabled/force/last-edited/cloned/extra).
- **Selectable item (trigger/action/constraint):** `m_classType` (exact, case-sensitive),
  `m_SIGUID`, own constraintList, isOrCondition, isDisabled, comment; actions may carry
  a label for goto. Constraints attach at three levels: macro, trigger, action.
  Conditional execution = If/ElseIf/Else/EndIf marker actions in the flat list with
  constraints inside the If; loops = Loop/EndLoop with break/continue; wait-until-trigger
  nests trigger objects inside an action.
- **Variables:** types 0 Boolean, 1 Integer, 2 String, 3 Decimal, 4 Dictionary,
  5 Array, 6 Color; local vs global; secure flag; dictionary = entries[{key, variable
  {type: StringValue/IntegerValue/DecimalValue/BooleanValue/Dictionary, …value}}] +
  isArray; action-block vars add supportsInput/supportsOutput.
- **Magic text:** `{v=name}` global, `{lv=name}` local, dict/array indexing, ~80 system
  tokens (time/date, sun, device, battery, watch, network, volume, display, location,
  clipboard, foreground app, macro meta) + trigger-specific tokens (notification, SMS,
  call, calendar, geofence, bluetooth, app, file/share/link, webhook, loop iterator,
  scene item). Backslash escaping rules documented in schema.
- **Action blocks:** macro-like reusable units (no triggers/constraints), invoked with
  input/output variable maps (+ dictionary-key maps), bundled recursively in exports.
- **Scenes:** custom overlay UI items (button/text/layouts…) each with type+guid+config,
  repeating containers bound to variables.

## 6. Permissions grouped by feature (121 total)

Telephony/SMS (receive/send/read SMS, call phone, answer, phone state/numbers, call log,
process outgoing), location (coarse/fine/background, foreground-service-location),
connectivity (Wi-Fi state/change, network state/change, Bluetooth legacy+connect/scan/
advertise/privileged, NFC, nearby Wi-Fi), media/camera/mic (camera, record audio,
foreground-service camera/mic, read media audio, flashlight, wallpaper), system control
(write settings/secure/global, system alert window, disable keyguard, kill background,
reorder tasks, expand status bar, DND policy, exact alarms, battery-optimization
exemption, request delete packages, force stop, query all packages, package usage
stats, read logs, dump, superuser), sensors/health (activity recognition, body sensors,
biometric/fingerprint/face/iris vendor set), accounts/sync/calendar/contacts, storage
(legacy + manage external), notifications (post, promoted, C2DM/FCM), billing/license/
ads-id/attribution, vendor quirks (Samsung/Huawei/Honor/Oppo), integrations
(`com.termux.permission.RUN_COMMAND`, WireGuard + Amnezia tunnel control, Shizuku API,
Locale plugin host, Google Photos, AICore bind). **Lesson for MDAuto:** request
permissions per-feature at first use from a Permissions Center, never all upfront;
several are signature/privileged and simply unavailable to us (documented per catalog
row as special/infeasible).

## 7. Termux scan

- **Modules:** `app` (GPLv3 UI), `termux-shared` (mixed licenses, heavy deps — avoid),
  `terminal-emulator` (`com.termux.terminal`, PTY/JNI `libtermux.so`, Apache-2.0),
  `terminal-view` (`com.termux.view`, rendering/selection, Apache-2.0). The embeddable
  pair has almost no dependencies — exactly what MDAuto already embeds.
- **Bootstrap:** per-ABI `libtermux-bootstrap.so` = ELF stub + appended zip
  (arm64: 3,490 entries; bash, coreutils, apt/pkg, termux-exec, SYMLINKS.txt).
  Extracted on first run to `files/usr` + `files/home`; env PREFIX/HOME/PATH/
  LD_LIBRARY_PATH/LD_PRELOAD(termux-exec)/TMPDIR/TERM; packages then install via
  apt/pkg from Termux repos; Python via `pkg install python`. Prefix paths are compiled
  into binaries — solved for us by same-length package name (`com.mdauto`, 10 chars)
  + same-length path patch (9,554 replacements in v2 build, 0 leftovers).
- **Constraints:** targetSdk 28 required to exec extracted binaries (W^X); plugins
  (API/Boot/Widget/Float/Styling/Tasker) share UID in upstream — in MDAuto these become
  built-in features instead (boot receiver, widget, floating terminal later).
- **User's zip:** decompiled v0.118.3 universal (7,797 entries: smali 3,423, jadx
  sources 3,421, resources 951 incl. 4 ABI lib pairs); its arm64 bootstrap is
  byte-identical to the F-Droid beta bootstrap already embedded.

## 8. Import compatibility plan (MacroDroid → MDAuto)

### What we know
- **Single macro `.macro`:** strict JSON object (fixture verified: 21 top-level keys;
  trigger/action/constraint lists; EmptyTrigger; LaunchActivityAction; PauseAction;
  UIInteractionAction with `action` enum + `uiInteractionConfiguration` click-by-text /
  paste variants). Full field schemas for all 451 types are in
  `assets/macrodroid-full-llm-schema.yaml` + per-type yaml — enough to write field
  mappers without guessing.
- **Export wrapper (AI/template exports):** `{macroExportVersion:1, macro:{…},
  globalVariables:[…], userIcons, aiFeedback}`; action blocks inside
  `macro.exportedActionBlocks`; placeholder GUIDs (11223344556677x) remapped on import.
- **Full backup:** structure not present in assets; clues only (export/import/selective-
  import screens, auto-backup, categories/variables/action-blocks/user-icons/settings).
  **Unknowns needing a real sample from the user's phone:** backup file extension/
  container (plain JSON vs zip), top-level keys, settings/categories/global-variables/
  action-blocks/user-icons sections, version field, encryption/password option.

### Parser design (v3)
1. **Sniff:** try JSON parse → classify: single macro (has m_triggerList+m_actionList),
   wrapper (macroExportVersion), backup (array/sections — once sample known), own
   MDAuto JSON, else error with preview. Also accept zip containers defensively.
2. **Map:** `m_classType` → MDAuto ID via Appendix A table (all 451). Per-type field
   mappers generated from schema param definitions (name/type/default/enum), hand-tuned
   for top-50 types first (Empty/Timer/Interval, Notification, SMS, AppLaunched,
   Geofence, Wifi/Bluetooth/Battery/Screen triggers; LaunchActivity, Pause, UIInteraction,
   Notification, Toast/Popup, SetVolume/Brightness, SendSMS, HttpRequest, ShellScript,
   SetVariable, If/Loop/End markers, ActionBlock, RunMacro, File, Intent actions…).
3. **Convert semantics:** flat action list with If/Loop markers → our engine's structured
   nodes (or keep flat markers — engine supports both); constraints at 3 levels preserved;
   magic text `{v=}/{lv=}` + system tokens translated to our resolver (same syntax kept
   for compatibility); variable types incl. dictionary/array/color converted; categories
   created on demand; global variables merged with conflict prompt (keep/overwrite/rename);
   action blocks imported as MDAuto action blocks with GUID remap table.
4. **Fallback:** unmapped/unsupported type → import as **disabled placeholder** action/
   trigger preserving original JSON verbatim + human report listing what needs manual
   setup or special access; macro never silently dropped. Re-export of placeholders
   round-trips original JSON.
5. **Report UI:** import summary (macros, triggers/actions mapped vs placeholder,
   variables, categories, permissions/access needed) before committing; dry-run mode.
6. **Tests:** fixture `TelegramX-Login.macro` must import to: manual trigger →
   launch app → wait → UI click text → wait → UI paste → wait → UI click ×3, and run
   via our accessibility service. Golden-file tests per top-50 type from schema examples.

## 9. v3 build plan (next round, prioritized)

1. **Engine/data-model upgrade:** structured actions (if/else/loop/wait/goto-label),
   action blocks with in/out vars, dictionary/array/color variables, magic-text resolver
   parity (system + trigger tokens), constraint levels, run-log parity, categories.
2. **Importer:** .macro + wrapper + (sample-confirmed) full backup, Appendix-A mapping,
   placeholder fallback, import report UI; export own + .macro-compatible.
3. **UI/i18n:** fa+en, RTL, drawer + dashboard + three-section editor + categorized
   searchable pickers, permissions center, own icon set/theme.
4. **Catalog burn-down:** interval/sunrise/sensor triggers, webhook/HTTP-server trigger,
   file observer, overlay/floating button, widgets + QS tiles, app-shortcut triggers,
   scene-lite overlay builder, Wear companion later; special-access matrix per feature
   (accessibility, notification listener, device admin, overlay, usage access, Shizuku/
   ADB, root, helper-app pattern) with in-app guidance.
5. **Terminal polish:** sessions/tabs, extra-keys config, floating terminal, pkg/python
   first-run wizard, run-python action output variables.

**Risks:** background execution limits (Android 12+ phantom-process/FGS rules),
targetSdk-28 trade-offs (Play policy if ever published; permission behavior),
accessibility/Play policy, OEM battery killers, backup-format unknowns until sample
provided, template-store/cloud features intentionally out of scope (own presets instead).

## Appendix A — Import mapping table (all 451 types)

Proposed MDAuto IDs are our own snake_case names; implementation status per
`FEATURES.md`. Field-level mapping per type comes from the schema yaml at build time.

### Triggers (137)

| MacroDroid `m_classType` | Proposed MDAuto ID |
|---|---|
| `AccessibilityServiceStateTrigger` | `trigger:accessibility_service_state` |
| `ActivityRecognitionTrigger` | `trigger:activity_recognition` |
| `AirplaneModeTrigger` | `trigger:airplane_mode` |
| `AndroidAutoTrigger` | `trigger:android_auto` |
| `AndroidWearTrigger` | `trigger:android_wear` |
| `AppActivityLaunchedTrigger` | `trigger:app_activity_launched` |
| `AppEnabledTrigger` | `trigger:app_enabled` |
| `ApplicationInstalledRemovedTrigger` | `trigger:application_installed_removed` |
| `ApplicationLaunchedTrigger` | `trigger:application_launched` |
| `AssistantActivatedTrigger` | `trigger:assistant_activated` |
| `AutoRotateChangeTrigger` | `trigger:auto_rotate_change` |
| `AutoSyncChangeTrigger` | `trigger:auto_sync_change` |
| `BatteryLevelTrigger` | `trigger:battery_level` |
| `BatterySaverTrigger` | `trigger:battery_saver` |
| `BatteryTemperatureTrigger` | `trigger:battery_temperature` |
| `BluetoothBeaconTrigger` | `trigger:bluetooth_beacon` |
| `BluetoothTrigger` | `trigger:bluetooth` |
| `BootTrigger` | `trigger:boot` |
| `CalendarTrigger` | `trigger:calendar` |
| `CallActiveTrigger` | `trigger:call_active` |
| `CallEndedTrigger` | `trigger:call_ended` |
| `CallMissedTrigger` | `trigger:call_missed` |
| `CameraFlashlightTrigger` | `trigger:camera_flashlight` |
| `CameraInUseTrigger` | `trigger:camera_in_use` |
| `CellConnectionTypeChangeTrigger` | `trigger:cell_connection_type_change` |
| `CellTowerTrigger` | `trigger:cell_tower` |
| `ClipboardChangeTrigger` | `trigger:clipboard_change` |
| `CustomSceneTrigger` | `trigger:custom_scene` |
| `DarkThemeTrigger` | `trigger:dark_theme` |
| `DataOnOffTrigger` | `trigger:data_on_off` |
| `DataSMSReceivedTrigger` | `trigger:data_s_m_s_received` |
| `DataUsedTrigger` | `trigger:data_used` |
| `DayDreamTrigger` | `trigger:day_dream` |
| `DayTrigger` | `trigger:day` |
| `DeviceUnlockedTrigger` | `trigger:device_unlocked` |
| `DialNumberTrigger` | `trigger:dial_number` |
| `DockTrigger` | `trigger:dock` |
| `DrawerOpenCloseTrigger` | `trigger:drawer_open_close` |
| `EmailReceivedTrigger` | `trigger:email_received` |
| `EmptyTrigger` | `trigger:empty` |
| `ExternalPowerTrigger` | `trigger:external_power` |
| `FailedLoginTrigger` | `trigger:failed_login` |
| `FileChangedTrigger` | `trigger:file_changed` |
| `FileOpenedTrigger` | `trigger:file_opened` |
| `FlipDeviceTrigger` | `trigger:flip_device` |
| `FloatingButtonTrigger` | `trigger:floating_button` |
| `FloatingTextClickedTrigger` | `trigger:floating_text_clicked` |
| `FloatingTextShownHiddenTrigger` | `trigger:floating_text_shown_hidden` |
| `FoldAngleTrigger` | `trigger:fold_angle` |
| `GPSEnabledTrigger` | `trigger:g_p_s_enabled` |
| `GeofenceTrigger` | `trigger:geofence` |
| `GoogleAssistantTrigger` | `trigger:google_assistant` |
| `HeadphonesTrigger` | `trigger:headphones` |
| `HomeAssistantStateTrigger` | `trigger:home_assistant_state` |
| `HomeButtonLongPressTrigger` | `trigger:home_button_long_press` |
| `HotspotTrigger` | `trigger:hotspot` |
| `HttpServerTrigger` | `trigger:http_server` |
| `IncomingCallTrigger` | `trigger:incoming_call` |
| `IncomingSMSTrigger` | `trigger:incoming_s_m_s` |
| `IntentReceivedTrigger` | `trigger:intent_received` |
| `IpAddressChangeTrigger` | `trigger:ip_address_change` |
| `KeyboardOpenCloseTrigger` | `trigger:keyboard_open_close` |
| `LightSensorTrigger` | `trigger:light_sensor` |
| `LinkOpenedTrigger` | `trigger:link_opened` |
| `LocationTrigger` | `trigger:location` |
| `LogcatTrigger` | `trigger:logcat` |
| `MacroDroidEnabledTrigger` | `trigger:macro_droid_enabled` |
| `MacroDroidIconLongPressShortcutTrigger` | `trigger:macro_droid_icon_long_press_shortcut` |
| `MacroDroidInitialisedTrigger` | `trigger:macro_droid_initialised` |
| `MacroEnabledTrigger` | `trigger:macro_enabled` |
| `MacroErrorTrigger` | `trigger:macro_error` |
| `MacroFinishedTrigger` | `trigger:macro_finished` |
| `McpTrigger` | `trigger:mcp` |
| `MediaButtonPressedTrigger` | `trigger:media_button_pressed` |
| `MediaButtonV2Trigger` | `trigger:media_button_v2` |
| `MediaTrackChangedTrigger` | `trigger:media_track_changed` |
| `MicrophoneRecordingTrigger` | `trigger:microphone_recording` |
| `ModeEnterExitTrigger` | `trigger:mode_enter_exit` |
| `MqttMessageTrigger` | `trigger:mqtt_message` |
| `MusicPlayingTrigger` | `trigger:music_playing` |
| `NFCStateTrigger` | `trigger:n_f_c_state` |
| `NFCTrigger` | `trigger:n_f_c` |
| `NetworkRoamingChangedTrigger` | `trigger:network_roaming_changed` |
| `NetworkTransportChangeTrigger` | `trigger:network_transport_change` |
| `NotificationButtonTrigger` | `trigger:notification_button` |
| `NotificationTrigger` | `trigger:notification` |
| `OrientationTrigger` | `trigger:orientation` |
| `OutgoingCallTrigger` | `trigger:outgoing_call` |
| `PhotoTakenTrigger` | `trigger:photo_taken` |
| `PowerButtonLongPressTrigger` | `trigger:power_button_long_press` |
| `PowerButtonToggleTrigger` | `trigger:power_button_toggle` |
| `PriorityModeTrigger` | `trigger:priority_mode` |
| `ProcessTextTrigger` | `trigger:process_text` |
| `ProximityTrigger` | `trigger:proximity` |
| `QuickSettingsTileTrigger` | `trigger:quick_settings_tile` |
| `RegularIntervalTrigger` | `trigger:regular_interval` |
| `SMSSentTrigger` | `trigger:s_m_s_sent` |
| `ScreenContentTrigger` | `trigger:screen_content` |
| `ScreenOnOffTrigger` | `trigger:screen_on_off` |
| `ScreenshotContentTrigger` | `trigger:screenshot_content` |
| `SensorTrigger` | `trigger:sensor` |
| `ShakeDeviceTrigger` | `trigger:shake_device` |
| `ShareFileTrigger` | `trigger:share_file` |
| `ShareTextTrigger` | `trigger:share_text` |
| `ShizukuStoppedTrigger` | `trigger:shizuku_stopped` |
| `ShortcutTrigger` | `trigger:shortcut` |
| `SignalOnOffTrigger` | `trigger:signal_on_off` |
| `SilentModeTrigger` | `trigger:silent_mode` |
| `SimChangeTrigger` | `trigger:sim_change` |
| `SleepTrigger` | `trigger:sleep` |
| `SpotifyTrigger` | `trigger:spotify` |
| `StopwatchTrigger` | `trigger:stopwatch` |
| `SunriseSunsetTrigger` | `trigger:sunrise_sunset` |
| `SwipeTrigger` | `trigger:swipe` |
| `SystemLogTrigger` | `trigger:system_log` |
| `SystemSettingTrigger` | `trigger:system_setting` |
| `SystemTimeTrigger` | `trigger:system_time` |
| `TimerTrigger` | `trigger:timer` |
| `ToastTrigger` | `trigger:toast` |
| `UIClickTrigger` | `trigger:u_i_click` |
| `USBTetheringTrigger` | `trigger:u_s_b_tethering` |
| `UsbDeviceConnectionTrigger` | `trigger:usb_device_connection` |
| `VariableTrigger` | `trigger:variable` |
| `VolumeButtonTrigger` | `trigger:volume_button` |
| `VolumeLongPressTrigger` | `trigger:volume_long_press` |
| `VpnTrigger` | `trigger:vpn` |
| `WearOSComplicationClickTrigger` | `trigger:wear_o_s_complication_click` |
| `WearOsActivityTrigger` | `trigger:wear_os_activity` |
| `WearOsFallDetectedTrigger` | `trigger:wear_os_fall_detected` |
| `WearOsWatchStateTrigger` | `trigger:wear_os_watch_state` |
| `WeatherTrigger` | `trigger:weather` |
| `WebHook2wayTrigger` | `trigger:web_hook2way` |
| `WebHookTrigger` | `trigger:web_hook` |
| `WiFiConnectionTrigger` | `trigger:wi_fi_connection` |
| `WidgetPressedTrigger` | `trigger:widget_pressed` |
| `WifiSSIDTrigger` | `trigger:wifi_s_s_i_d` |
| `WorkProfileTrigger` | `trigger:work_profile` |

### Actions (222)

| MacroDroid `m_classType` | Proposed MDAuto ID |
|---|---|
| `AccessibilityServiceAction` | `action:accessibility_service` |
| `ActionBlockAction` | `action:action_block` |
| `AddCalendarEntryAction` | `action:add_calendar_entry` |
| `AiGenerateMediaAction` | `action:ai_generate_media` |
| `AiLlmQueryAction` | `action:ai_llm_query` |
| `AmbientDisplayAction` | `action:ambient_display` |
| `AndroidShortcutsAction` | `action:android_shortcuts` |
| `AndroidWearAction` | `action:android_wear` |
| `AnimationOverlayAction` | `action:animation_overlay` |
| `AnswerCallAction` | `action:answer_call` |
| `ArrayManipulationAction` | `action:array_manipulation` |
| `AuthenticateUserAction` | `action:authenticate_user` |
| `BatterySaverAction` | `action:battery_saver` |
| `BlockTouchesAction` | `action:block_touches` |
| `BluetoothTetheringAction` | `action:bluetooth_tethering` |
| `BreakFromLoopAction` | `action:break_from_loop` |
| `BubbleNotificationAction` | `action:bubble_notification` |
| `CameraFlashLightAction` | `action:camera_flash_light` |
| `CameraNotificationCircleAction` | `action:camera_notification_circle` |
| `CancelActiveMacroAction` | `action:cancel_active_macro` |
| `CaptureNextClickXYAction` | `action:capture_next_click_x_y` |
| `CarModeAction` | `action:car_mode` |
| `CheckImageOnScreenAction` | `action:check_image_on_screen` |
| `CheckPixelColorAction` | `action:check_pixel_color` |
| `CheckTextInScreenshotAction` | `action:check_text_in_screenshot` |
| `CheckTextOnScreenAction` | `action:check_text_on_screen` |
| `ClearAppDataAction` | `action:clear_app_data` |
| `ClearCallLogAction` | `action:clear_call_log` |
| `ClearDialogAction` | `action:clear_dialog` |
| `ClearDictionaryArrayEntryAction` | `action:clear_dictionary_array_entry` |
| `ClearLogAction` | `action:clear_log` |
| `ClearNotificationsAction` | `action:clear_notifications` |
| `ClearVariablesAction` | `action:clear_variables` |
| `ClipboardAction` | `action:clipboard` |
| `CloseApplicationAction` | `action:close_application` |
| `ConfigureAppNotificationsAction` | `action:configure_app_notifications` |
| `ConfigureWidgetButtonAction` | `action:configure_widget_button` |
| `ConfirmDialogAction` | `action:confirm_dialog` |
| `ConfirmNextAction` | `action:confirm_next` |
| `ConnectivityCheckAction` | `action:connectivity_check` |
| `ContactViaAppAction` | `action:contact_via_app` |
| `ContinueLoopAction` | `action:continue_loop` |
| `ControlMediaAction` | `action:control_media` |
| `CreateChartAction` | `action:create_chart` |
| `CustomSceneAction` | `action:custom_scene` |
| `DarkThemeAction` | `action:dark_theme` |
| `DayDreamAction` | `action:day_dream` |
| `DeleteVariableAction` | `action:delete_variable` |
| `DimScreenAction` | `action:dim_screen` |
| `DisableAppAction` | `action:disable_app` |
| `DisableCameraAction` | `action:disable_camera` |
| `DisableCategoryAction` | `action:disable_category` |
| `DisableMacroAction` | `action:disable_macro` |
| `DisableMacroDroidAction` | `action:disable_macro_droid` |
| `DisableTriggerAction` | `action:disable_trigger` |
| `DisplayDensityAction` | `action:display_density` |
| `EdgeLightingAction` | `action:edge_lighting` |
| `ElseAction` | `action:else` |
| `ElseIfConditionAction` | `action:else_if_condition` |
| `ElseIfConfirmedThenAction` | `action:else_if_confirmed_then` |
| `EncryptDecryptTextAction` | `action:encrypt_decrypt_text` |
| `EndIfAction` | `action:end_if` |
| `EndLoopAction` | `action:end_loop` |
| `ExpandCollapseStatusBarAction` | `action:expand_collapse_status_bar` |
| `ExportMacrosAction` | `action:export_macros` |
| `FileOperationAllFilesAction` | `action:file_operation_all_files` |
| `FloatingButtonConfigureAction` | `action:floating_button_configure` |
| `FloatingTextAction` | `action:floating_text` |
| `FontScaleAction` | `action:font_scale` |
| `ForceLocationUpdateAction` | `action:force_location_update` |
| `ForceMacroRunAction` | `action:force_macro_run` |
| `ForceScreenRotationAction` | `action:force_screen_rotation` |
| `ForwardSMSAction` | `action:forward_s_m_s` |
| `GenerateQRCodeAction` | `action:generate_q_r_code` |
| `GetCalendarEventsAction` | `action:get_calendar_events` |
| `GetContactsAction` | `action:get_contacts` |
| `GetDataUsedAction` | `action:get_data_used` |
| `GetInstalledAppsAction` | `action:get_installed_apps` |
| `GetLightLevelAction` | `action:get_light_level` |
| `GetNotificationsAction` | `action:get_notifications` |
| `GetTextByViewIdAction` | `action:get_text_by_view_id` |
| `GetUiLayoutAction` | `action:get_ui_layout` |
| `HeadsUpNotificationsAction` | `action:heads_up_notifications` |
| `HideSceneAction` | `action:hide_scene` |
| `HomeAssistantCallAction` | `action:home_assistant_call` |
| `HttpRequestAction` | `action:http_request` |
| `HttpServerResponseAction` | `action:http_server_response` |
| `IfConditionAction` | `action:if_condition` |
| `IfConfirmedThenAction` | `action:if_confirmed_then` |
| `ImageDescriptionAction` | `action:image_description` |
| `ImmersiveModeAction` | `action:immersive_mode` |
| `ImportMacrosAction` | `action:import_macros` |
| `InputKeyEventAction` | `action:input_key_event` |
| `InvertColoursAction` | `action:invert_colours` |
| `IterateDictionaryAction` | `action:iterate_dictionary` |
| `JavaAction` | `action:java` |
| `JavaScriptAction` | `action:java_script` |
| `JsonOutputAction` | `action:json_output` |
| `JsonParseAction` | `action:json_parse` |
| `KeepAwakeAction` | `action:keep_awake` |
| `KillBackgroundAppAction` | `action:kill_background_app` |
| `LaunchActivityAction` | `action:launch_activity` |
| `LaunchAppActivityAction` | `action:launch_app_activity` |
| `LaunchHomeScreenAction` | `action:launch_home_screen` |
| `LaunchShortcutAction` | `action:launch_shortcut` |
| `LogAction` | `action:log` |
| `LoopAction` | `action:loop` |
| `MacroDroidDrawerAction` | `action:macro_droid_drawer` |
| `MacroDroidNotificationTextAction` | `action:macro_droid_notification_text` |
| `MacroDroidSettingAction` | `action:macro_droid_setting` |
| `MakeCallAction` | `action:make_call` |
| `McpResponseAction` | `action:mcp_response` |
| `MessageDialogAction` | `action:message_dialog` |
| `MqttPublishAction` | `action:mqtt_publish` |
| `MuteMicrophoneAction` | `action:mute_microphone` |
| `MutexAction` | `action:mutex` |
| `MutexEndAction` | `action:mutex_end` |
| `NotificationAction` | `action:notification` |
| `NotificationInteractionAction` | `action:notification_interaction` |
| `NotificationReplyAction` | `action:notification_reply` |
| `OCRAction` | `action:o_c_r` |
| `OpenCallLogAction` | `action:open_call_log` |
| `OpenFileAction` | `action:open_file` |
| `OpenLastPhotoAction` | `action:open_last_photo` |
| `OpenMacroDroidLogAction` | `action:open_macro_droid_log` |
| `OpenWebPageAction` | `action:open_web_page` |
| `OptionDialogAction` | `action:option_dialog` |
| `OverlayDialogAction` | `action:overlay_dialog` |
| `PauseAction` | `action:pause` |
| `PinUnlockAction` | `action:pin_unlock` |
| `PlaySoundAction` | `action:play_sound` |
| `PressBackAction` | `action:press_back` |
| `ProofreadingAction` | `action:proofreading` |
| `ReadFileAction` | `action:read_file` |
| `ReadQRCodeAction` | `action:read_q_r_code` |
| `ReadScreenContentsAction` | `action:read_screen_contents` |
| `ReadScreenshotContentsAction` | `action:read_screenshot_contents` |
| `ReadSoundLevelAction` | `action:read_sound_level` |
| `RebootAction` | `action:reboot` |
| `RecordMicrophoneAction` | `action:record_microphone` |
| `RecordVideoAction` | `action:record_video` |
| `RefreshWidgetAction` | `action:refresh_widget` |
| `RejectCallAction` | `action:reject_call` |
| `ReplaceSelectedTextAction` | `action:replace_selected_text` |
| `RestoreNotificationsAction` | `action:restore_notifications` |
| `RewriteTextAction` | `action:rewrite_text` |
| `SamsungRoutinesAction` | `action:samsung_routines` |
| `SayTimeAction` | `action:say_time` |
| `ScreenOnAction` | `action:screen_on` |
| `SecureSettingsAction` | `action:secure_settings` |
| `SelectionDialogAction` | `action:selection_dialog` |
| `SendDataSMSAction` | `action:send_data_s_m_s` |
| `SendEmailAction` | `action:send_email` |
| `SendIntentAction` | `action:send_intent` |
| `SendSMSAction` | `action:send_s_m_s` |
| `SensorReadAction` | `action:sensor_read` |
| `SetAirplaneModeAction` | `action:set_airplane_mode` |
| `SetAlarmClockAction` | `action:set_alarm_clock` |
| `SetAutoRotateAction` | `action:set_auto_rotate` |
| `SetAutoSyncAction` | `action:set_auto_sync` |
| `SetBluetoothAction` | `action:set_bluetooth` |
| `SetBrightnessAction` | `action:set_brightness` |
| `SetDataAction` | `action:set_data` |
| `SetDigitalAssistantAction` | `action:set_digital_assistant` |
| `SetGPSAction` | `action:set_g_p_s` |
| `SetHotspotAction` | `action:set_hotspot` |
| `SetKeyboardAction` | `action:set_keyboard` |
| `SetKeyguardAction` | `action:set_keyguard` |
| `SetLanguageAction` | `action:set_language` |
| `SetLocationModeAction` | `action:set_location_mode` |
| `SetLocationUpdateRateAction` | `action:set_location_update_rate` |
| `SetMacroDroidIconAction` | `action:set_macro_droid_icon` |
| `SetModeAction` | `action:set_mode` |
| `SetNFCAction` | `action:set_n_f_c` |
| `SetNotificationBarIconAction` | `action:set_notification_bar_icon` |
| `SetNotificationSoundAction` | `action:set_notification_sound` |
| `SetPriorityMode` | `action:set_priority_mode` |
| `SetQuickSettingsStateAction` | `action:set_quick_settings_state` |
| `SetRingtoneAction` | `action:set_ringtone` |
| `SetScreenTimeoutAction` | `action:set_screen_timeout` |
| `SetVariableAction` | `action:set_variable` |
| `SetVibrateAction` | `action:set_vibrate` |
| `SetVolumeAction` | `action:set_volume` |
| `SetWallpaperAction` | `action:set_wallpaper` |
| `SetWifiAction` | `action:set_wifi` |
| `ShareLocationAction` | `action:share_location` |
| `ShareTextAction` | `action:share_text` |
| `ShellScriptAction` | `action:shell_script` |
| `ShowVolumePopupAction` | `action:show_volume_popup` |
| `SilentModeVibrateOffAction` | `action:silent_mode_vibrate_off` |
| `SpeakTextAction` | `action:speak_text` |
| `SpeakerPhoneAction` | `action:speaker_phone` |
| `StopWatchAction` | `action:stop_watch` |
| `SummariseMacrosAction` | `action:summarise_macros` |
| `SummariseTextAction` | `action:summarise_text` |
| `SyncAccountAction` | `action:sync_account` |
| `SystemSettingAction` | `action:system_setting` |
| `TakePictureAction` | `action:take_picture` |
| `TakeScreenshotAction` | `action:take_screenshot` |
| `TerminateRunningAction` | `action:terminate_running` |
| `TextManipulationAction` | `action:text_manipulation` |
| `ToastAction` | `action:toast` |
| `TranscribeAudioAction` | `action:transcribe_audio` |
| `TranslateTextAction` | `action:translate_text` |
| `UDPCommandAction` | `action:u_d_p_command` |
| `UIInteractionAction` | `action:u_i_interaction` |
| `USBTetheringAction` | `action:u_s_b_tethering` |
| `UpdateClipboardAction` | `action:update_clipboard` |
| `UploadPhotoAction` | `action:upload_photo` |
| `VibrateAction` | `action:vibrate` |
| `VoiceInputAction` | `action:voice_input` |
| `VoiceSearchAction` | `action:voice_search` |
| `VolumeIncrementDecrementAction` | `action:volume_increment_decrement` |
| `WaitUntilTriggerAction` | `action:wait_until_trigger` |
| `WearOsComplicationAction` | `action:wear_os_complication` |
| `WearOsDashboardAction` | `action:wear_os_dashboard` |
| `WearOsNotificationAction` | `action:wear_os_notification` |
| `WearOsPromptAction` | `action:wear_os_prompt` |
| `WebHook2wayResponseAction` | `action:web_hook2way_response` |
| `WhatsAppAction` | `action:whats_app` |
| `WifiSSIDScanAction` | `action:wifi_s_s_i_d_scan` |
| `WriteToFileAction` | `action:write_to_file` |

### Constraints (92)

| MacroDroid `m_classType` | Proposed MDAuto ID |
|---|---|
| `AccessibilityServiceStateConstraint` | `constraint:accessibility_service_state` |
| `ActionBlockInvocationMethodConstraint` | `constraint:action_block_invocation_method` |
| `ActiveApplicationConstraint` | `constraint:active_application` |
| `AirplaneModeConstraint` | `constraint:airplane_mode` |
| `AmbientDisplayStateConstraint` | `constraint:ambient_display_state` |
| `AndroidAutoConstraint` | `constraint:android_auto` |
| `AppEnabledConstraint` | `constraint:app_enabled` |
| `ApplicationInstalledConstraint` | `constraint:application_installed` |
| `AutoRotateConstraint` | `constraint:auto_rotate` |
| `AutoSyncConstraint` | `constraint:auto_sync` |
| `BatteryLevelConstraint` | `constraint:battery_level` |
| `BatterySaverStateConstraint` | `constraint:battery_saver_state` |
| `BatteryTemperatureConstraint` | `constraint:battery_temperature` |
| `BluetoothConstraint` | `constraint:bluetooth` |
| `BrightnessConstraint` | `constraint:brightness` |
| `CalendarConstraint` | `constraint:calendar` |
| `CameraCircleShowingConstraint` | `constraint:camera_circle_showing` |
| `CameraInUseConstraint` | `constraint:camera_in_use` |
| `CategoryEnabledConstraint` | `constraint:category_enabled` |
| `CellTowerConstraint` | `constraint:cell_tower` |
| `ClipboardConstraint` | `constraint:clipboard` |
| `CompareValueConstraint` | `constraint:compare_value` |
| `CustomSceneConstraint` | `constraint:custom_scene` |
| `DarkThemeConstraint` | `constraint:dark_theme` |
| `DataOnOffConstraint` | `constraint:data_on_off` |
| `DataUsedConstraint` | `constraint:data_used` |
| `DayOfMonthConstraint` | `constraint:day_of_month` |
| `DayOfWeekConstraint` | `constraint:day_of_week` |
| `DeviceLockedConstraint` | `constraint:device_locked` |
| `DeviceOrientationConstraint` | `constraint:device_orientation` |
| `DrawerStateConstraint` | `constraint:drawer_state` |
| `EdgeLightShowingConstraint` | `constraint:edge_light_showing` |
| `ExternalPowerConstraint` | `constraint:external_power` |
| `FaceUpDownConstraint` | `constraint:face_up_down` |
| `FloatingButtonConstraint` | `constraint:floating_button` |
| `FloatingTextConstraint` | `constraint:floating_text` |
| `FoldAngleConstraint` | `constraint:fold_angle` |
| `GPSEnabledConstraint` | `constraint:g_p_s_enabled` |
| `GeofenceConstraint` | `constraint:geofence` |
| `HeadphonesConnectionConstraint` | `constraint:headphones_connection` |
| `HomeAssistantStateConstraint` | `constraint:home_assistant_state` |
| `InCallConstraint` | `constraint:in_call` |
| `InvocationMethodConstraint` | `constraint:invocation_method` |
| `IpAddressConstraint` | `constraint:ip_address` |
| `IsAdbHackedConstraint` | `constraint:is_adb_hacked` |
| `IsRoamingConstraint` | `constraint:is_roaming` |
| `IsRootedConstraint` | `constraint:is_rooted` |
| `KeyboardShowingConstraint` | `constraint:keyboard_showing` |
| `LastRunTimeConstraint` | `constraint:last_run_time` |
| `LauncherIsInForegroundConstraint` | `constraint:launcher_is_in_foreground` |
| `LightLevelConstraint` | `constraint:light_level` |
| `LocationModeConstraint` | `constraint:location_mode` |
| `LogicConstraint` | `constraint:logic` |
| `MacroDroidVariableConstraint` | `constraint:macro_droid_variable` |
| `MacroEnabledConstraint` | `constraint:macro_enabled` |
| `MacroRunningConstraint` | `constraint:macro_running` |
| `MicrophoneRecordingConstraint` | `constraint:microphone_recording` |
| `ModeConstraint` | `constraint:mode` |
| `MonthOfYearConstraint` | `constraint:month_of_year` |
| `MqttTopicValueConstraint` | `constraint:mqtt_topic_value` |
| `MusicActiveConstraint` | `constraint:music_active` |
| `NFCStateConstraint` | `constraint:n_f_c_state` |
| `NotificationPresentConstraint` | `constraint:notification_present` |
| `NotificationVolumeConstraint` | `constraint:notification_volume` |
| `PhoneRingingConstraint` | `constraint:phone_ringing` |
| `PriorityModeConstraint` | `constraint:priority_mode` |
| `ProximitySensorConstraint` | `constraint:proximity_sensor` |
| `QuickTileStateConstraint` | `constraint:quick_tile_state` |
| `RoamingOnOffConstraint` | `constraint:roaming_on_off` |
| `ScreenOnOffConstraint` | `constraint:screen_on_off` |
| `SensorValueConstraint` | `constraint:sensor_value` |
| `ShizukuStateConstraint` | `constraint:shizuku_state` |
| `SignalOnOffConstraint` | `constraint:signal_on_off` |
| `SpeakerPhoneConstraint` | `constraint:speaker_phone` |
| `SpeakingTextConstraint` | `constraint:speaking_text` |
| `StopWatchConstraint` | `constraint:stop_watch` |
| `SunsetSunriseConstraint` | `constraint:sunset_sunrise` |
| `SystemSettingConstraint` | `constraint:system_setting` |
| `TimeOfDayConstraint` | `constraint:time_of_day` |
| `TimeSinceBootConstraint` | `constraint:time_since_boot` |
| `TorchConstraint` | `constraint:torch` |
| `TriggerEnabledConstraint` | `constraint:trigger_enabled` |
| `TriggerThatInvokedConstraint` | `constraint:trigger_that_invoked` |
| `USBTetheringConstraint` | `constraint:u_s_b_tethering` |
| `UsbDeviceConnectedConstraint` | `constraint:usb_device_connected` |
| `VolumeConstraint` | `constraint:volume` |
| `VolumeLevelConstraint` | `constraint:volume_level` |
| `VpnConstraint` | `constraint:vpn` |
| `WearOsWatchConstraint` | `constraint:wear_os_watch` |
| `WifiConstraint` | `constraint:wifi` |
| `WifiHotSpotConstraint` | `constraint:wifi_hot_spot` |
| `WorkProfileConstraint` | `constraint:work_profile` |
