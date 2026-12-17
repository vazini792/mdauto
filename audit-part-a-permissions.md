# MDAuto v11 — Audit Part A: Permissions, Manifest Components, Architecture & Grant Logic

**Date:** 2026-12-14 · **Scope:** evidence-based study of patterns only. No MacroDroid code, text, icons, layouts or assets are copied into MDAuto; component/permission *names* are inventoried for interoperability and gap analysis, and every recommendation is to rebuild the pattern with MDAuto's own code/branding (Pepsi/Coca-Cola rule).

**Sources actually inspected**

- Decompiled MacroDroid 6.3.6 tree: `~/workspace/macrodroid-termux-merge/decompiled/` — `AndroidManifest.xml` (188,461 bytes), `apktool.yml` (versionName 6.3.6, versionCode 903000007, minSdk 24, targetSdk 36), `res/xml/{accessibilityservice,uiinteractionaccessibilityservice,device_admin}.xml`, smali package inventory for `permissions/`, `helper/`, `shizuku/` (names and a small number of public-Android grant strings only; own code is partly R8-obfuscated and ~9,370 classes in one dex use anti-decompile encodings, per `SCAN-REPORT.md`).
- APK: `~/workspace/browser_downloads/sess-1678658281/browser-download-20261213T230216.596524532Z-1-MacroDroid-Pro-6.3.6-Arm64-v8a.apk` (85 MB on disk; note this is a modified build per project memory — different signer, ads component removed — so signer/Pro conclusions must not be drawn from it; manifest structure is the evidence used here).
- Existing project docs: `~/workspace/mdauto/SCAN-REPORT.md` (794 lines), `FEATURES.md` (499 lines).
- Current MDAuto: `~/workspace/mdauto/AndroidManifest.xml` (48,010 bytes, package `com.mdauto`, versionName 10.0 / versionCode 14, minSdk 24, **targetSdk 28**), `src/com/mdauto/*.java` (42 files, ~49,983 lines), `res/xml/` accessibility/device-admin configs.

**Headline counts**

| Measure | MacroDroid 6.3.6 | MDAuto current | Gap |
|---|---|---|---|
| uses-permission | **121** | **77** | 54 MacroDroid perms not declared by MDAuto; 10 MDAuto perms not in MacroDroid (67 shared) |
| Defined `<permission>` | 4 (all signature) | 1 (`com.mdauto.permission.RUN_COMMAND`, protectionLevel **normal**) | MDAuto's defined perm is weaker than it should be |
| Activities / aliases | 222 / 12 | 43 / 7 | mostly per-item config screens vs MDAuto's generic config dialogs |
| Services | 111 | 28 | 85 own + 26 library vs 24 own + 4 library |
| Receivers | 96 | 28 | 78 own + 18 library vs 20 own + 8 library |
| Providers | 14 (0 own-named, all library) | 2 | Shizuku/FileProvider/Glance/startup pattern |
| uses-feature | 20 (19 required=false + 1 required=true entry) | 7 (all required=false) | MDAuto declares usb.host/nfc/proximity/light instead |
| `<queries>` entries | 33 | 0 | package-visibility declarations missing |
| uses-library / uses-native-library | 11 / 35 (all required=false) | 0 / 0 | optional-library pattern absent |
| targetSdk | 36 | 28 | deliberate (Termux exec W^X), but changes permission behaviour — see §7 |

Per-permission verdict over all 121 MacroDroid permissions (detail in §5): **Implemented 41 · Partial 37 · Missing 43**. Of the 43 missing, roughly half are *correctly* missing (ads/billing/license/GMS/vendor-biometric/library quirks MDAuto deliberately omits); the functionally important missing set is much smaller and is ranked in §8.

---

## 1. MacroDroid manifest components — counts, categories, names

Application element pattern: custom `Application` class, `allowBackup=false` with `dataExtractionRules` + `fullBackupContent`, `largeHeap=true`, `supportsRtl=true`, `requestLegacyExternalStorage=true`, per-app `localeConfig`, `networkSecurityConfig`, `enableOnBackInvokedCallback=false`, AndroidX `CoreComponentFactory`. Lesson: backup/extraction rules and network config are explicit, not defaults.

### 1.1 Activities: 222 (164 own-package, 58 library) + 12 aliases

Exported split: 29 exported=true, 166 false, 27 unspecified (library defaults). Own activities by subpackage (pattern = one config activity per feature family, not one giant editor):

- `action` 36 — per-action config screens (HTML/JS/Java editors, SMS, HTTP request, email OAuth, take-picture, OCR picture, pause, …)
- `triggers` 19 — per-trigger config (timer, day-of-week/month, interval, location chooser ×2 incl. OSM, NFC scan, widget configure, logcat config, …)
- root 12 — launcher, password prompt, shortcut dispatch, export/import, forum, wiki, mode select, force-run/disable-macro select, notification-bar configure, dummy, shortcut
- `templatestore` 7, `settings` 7 (preferences, categories, notification channels, modes, email servers, drawer prefs, notification-bar prefs), `scene` 5 (designer/preview/display/dialog/list), `homescreen` 4, `selectableitemlist` 4 (add trigger/action/constraint/condition pickers), `logging` 4, `celltowers` 4, `variables` 3, `upgrade` 3, `geofences` 3, **`permissions` 3** (see §4), `drawer` 3, `widget` 3, `advert` 2, `quicksettings` 2, `ai` 2, `editscreen` 2, `actionblock` 2, `plugins` 2, `firebase` 2, `clipboard` 2, `utils` 2, `remotecontrol` 2, and singletons: intro, terminal, bubble, transparent-dialog, java helper, Google-Assistant dispatch, stopwatch, troubleshooting, stopclub, file explorer, videos, selective import, file handler, keep-accessibility-running, translations, privacy, free-version, confirmation, logcat, bug-reporting, auto-backup, Wear add-macro, **Shizuku binder nudge**, directory selection.
- Library activities (58): ads SDKs (Bytedance 19, Yandex, InMobi, …), FirebaseUI 12, Google sign-in/billing, Glance, biometric-compat, Splitties permission fallback. MDAuto correctly has none of the ads/FirebaseUI set.
- Exported entry points worth pattern-copying: intro/launcher (MAIN/LAUNCHER), deep links (`macrodroid://macroList`, Google-Assistant dispatch, template-store https links, stopclub), shortcut dispatch (browsable, `macrodroid/macro` mime), file-handler proxy (24 VIEW intent-filters for macro/backup file types), QS-tile preferences long-press activity.
- 12 activity-aliases, all exported: 9 trigger aliases, 2 file-handler aliases, 1 terminal alias — alias pattern used for alternate entry points/icons without duplicating activities.

### 1.2 Services: 111 (85 own, 26 library)

Exported: 33 true / 76 false / 2 unspecified. Only one non-default process (`:llm` for the local-LLM service) — i.e. the engine is single-process; isolation is by component, not process.

Own services by family:

- `triggers.services` 25 — SMS sent/received detectors, location trigger, NFC, phone-state monitor, music detector, query-UI + query-UI-screenshot, running-application (usage-stats), calendar checker, weather, detected-activities, incoming/outgoing/call-ended checkers, incoming-SMS checker, Locale-plugin checker, floating button/text, view-id overlay, call off-hook, **general accessibility service**, Wear data-layer listener, **notification listener ×2** (pre-Oreo and Oreo variants, enabled by bool resources).
- `action.services` 19 — upload photo/location/message, send email, camera-video recording (FGS type `camera|microphone`), read sound level (`microphone`), special-use video (`specialUse`), file-operation ×3 (legacy / v21 SAF / all-files variants — a three-tier storage pattern), Wi-Fi hotspot, replay touches, block touches, always-on-DND condition provider, animation/edge-light/camera-circle overlays, transparent overlay dialog, **UI-interaction accessibility service**.
- `triggers.services.quicksettings` **17 QS tiles** (1 on/off + 16 macro tiles), all `enabled=false` by default and enabled programmatically when configured — important pattern: tiles exist in manifest but stay hidden until used.
- `voiceservice` 3 (voice interaction service + session + recognition trampoline), `celltowers` 2, `drawer` 2 (overlay handle + drawer overlay), and singletons: core `MacroDroidService` (FGS `specialUse`, not exported), AppFunctions service, link-opened custom-tabs, local LLM (`:llm`), widget-pressed, swipe trigger, SMS output job, replay-UI-interactions, dim overlay, scene overlay display, logcat button, custom drawer handle, power-menu Controls provider, photo job, geofence transition, FCM messaging, remote-control websocket (`specialUse` FGS).
- Library services (26): Google/Firebase (7+2), AltBeacon beacon+scan jobs (FGS `location`), WorkManager, libsu root service (`com.topjohnwu.superuser`), CameraX, Glance remote-views, Room multi-instance invalidation, ML Kit, AppMetrica, credentials, crashguard.

Special-bind services (system-bound, permission-guarded): 2 accessibility (`BIND_ACCESSIBILITY_SERVICE`), 2 notification listener (`BIND_NOTIFICATION_LISTENER_SERVICE`), 17 QS tiles (`BIND_QUICK_SETTINGS_TILE`), voice (`BIND_VOICE_INTERACTION`), controls (`BIND_CONTROLS`), condition provider (`BIND_CONDITION_PROVIDER_SERVICE`), AppFunctions (`BIND_APP_FUNCTION_SERVICE`), job services (`BIND_JOB_SERVICE`), remote-views (`BIND_REMOTEVIEWS`).

### 1.3 Receivers: 96 (78 own, 18 library)

Exported 49 / not 47. Categories:

- **Widgets 27 own** — 6 classic widget providers (custom + 5 colour/bar variants) + 25 Glance size variants (1×1…5×5) + pinned receiver. Widget count is inflated by size variants, not distinct features.
- `triggers` 27 — alarm receivers (generic, sunrise/sunset, day, interval, data-used, email, stopwatch, system-time), location/weather request, media-button, notification-bar button, cell coverage, calendar check, Wi-Fi scan, invoke-macro, shortcut trigger, incoming-SMS, sleep, plus boot (`StartupReceiver`, BOOT_COMPLETED) and package-replaced at root.
- `action` 9 — SMS retry/result, stop-recording, wait-until-trigger timeout, persistent-notification reshow, Wear action, keep-awake finished, UI-notification press, Locale setting-complete.
- **Helper-app receivers** — `helper.RESULT`, and a log receiver listening for three helper log actions (main helper, connectivity helper, v21 system-setting helper). This is the separate-helper-APK pattern for restricted toggles (§4.9).
- **Device admin receiver** (`BIND_DEVICE_ADMIN`, DEVICE_ADMIN_ENABLED/DISABLED, `device_admin.xml` meta-data: watch-login + force-lock + disable-camera).
- External-control receivers: set-variable (`SET_VARIABLE`), enable/disable MacroDroid, shortcut trigger, Android-Wear action — all exported with custom actions and **no permission guard** (a pattern to improve on, not copy blindly: MDAuto's RUN_COMMAND receiver is at least permission-guarded, though only `normal` level).
- Library receivers: WorkManager (3), Glance (3), Firebase IID (guarded by C2DM SEND), Play asset-packs (guarded by INSTALL_PACKAGES — note: this is a *component guard*, MacroDroid does **not** declare REQUEST_INSTALL_PACKAGES), profile installer + WorkManager diagnostics (guarded by DUMP), AltBeacon startup, biometric device-unlocked (BOOT/QUICKBOOT), crashguard scheduler/power/network.

### 1.4 Providers: 14 (all library-named)

AndroidX startup, FileProvider, **ShizukuProvider** (`rikka.shizuku`), image cropper, FirebaseUI, LeakCanary plumber, AdMob, Yandex, biometric-compat, ML Kit, AppMetrica, Firebase, Facebook ads, Picasso. Pattern: providers are almost entirely library initialisation/file-sharing; the only functionally significant ones for MDAuto are FileProvider and ShizukuProvider.

### 1.5 Defined permissions (4, all signature)

`permission.MAPS_RECEIVE`, `permission.ASSISTANT`, Locale host `…locale.sdk.host.permission.internal`, `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. All signature-level: only same-signer apps (helpers/companion) or the app itself can hold them.

### 1.6 Queries (33) and optional libraries

`<queries>` declares package visibility for: TTS service + 4 TTS packages, speech recognition, Samsung Routines package, GET_CONTENT/IMAGE_CAPTURE/VIEW-browsable/CustomTabs/INSERT/DIAL intents, Play billing bind + vending package, accessibility-service intent, AICore package, Maps package, MAIN intent, **5 root-manager packages** (Magisk, SuperSU variants — root detection), VK install referrer, Android Auto connection provider, Facebook. Plus 11 `uses-library` and 35 `uses-native-library`, every one `required=false` (camera extensions, AppFunctions, Soter, Amazon Privacy Sandbox, AdServices, window extensions/sidecar, legacy HTTP, test runners). Pattern: declare visibility/optionality explicitly; never hard-depend on vendor/Google libraries.

### 1.7 Uses-feature (20)

Telephony, bluetooth, wifi, camera (+autofocus/any/front/flash), microphone, location (+gps/network), portrait/landscape screen, touchscreen, bluetooth_le, npu, fingerprint, heartrate sensor — essentially all `required=false` so the app installs on tablets/Chromebooks/Wear-adjacent devices and degrades per feature.

---

## 2. Architecture / layers (pattern study)

1. **Core engine service** — one long-lived foreground-capable service coordinates trigger registration; dozens of small checker services/receivers per trigger family feed it; alarm receivers handle time-based firing; boot + package-replaced receivers re-arm everything; mutex and continue-paused-actions handlers manage concurrency/waits. FGS types are declared per service (`specialUse` core/remote/video, `camera|microphone`, `microphone`, `location` beacon).
2. **Accessibility layer (two services, deliberately split)** — a *general* service (notification/window events, filter key events, fingerprint gestures, screenshot, retrieve window content) and a *UI-interaction* service (click/focus/long-click/window events, gestures, touch exploration, screenshot, include-not-important-views). Splitting lets users enable only the less invasive one; each has its own config XML and description. A keep-accessibility-running activity and an accessibility-info activity support the enablement flow (OEM killers).
3. **Notification layer** — listener service (two API variants) for notification triggers/buttons; condition-provider service for always-on DND; notification-policy access for DND toggling.
4. **Overlay/scene layer** — floating button/text, drawer handle + drawer, custom scenes, dim/block-touches/animation/edge-light/camera-circle overlays, bubble activity, transparent dialogs, swipe-edge service. All gated on SYSTEM_ALERT_WINDOW.
5. **Satellite surfaces** — 17 QS tiles (disabled until configured), 29 widget infos, app shortcuts, Wear OS data-layer + complication, voice-interaction/assistant, power-menu Controls, AppFunctions (AI app-actions), process-text/share/link entry points.
6. **Privileged layer (ladder, in order of preference)** — normal APIs → special app-ops (overlay/write-settings/usage/DND/battery/exact-alarm) → device admin → accessibility → ADB-granted development permissions → Shizuku (provider + API permission + binder-nudge activity) → root (libsu RootService, root-manager detection via queries) → separate helper APKs (connectivity/universal/system-setting helpers communicating by broadcast result/log actions) → vendor integrations (Samsung Routines, WireGuard/Amnezia tunnel control, Termux RUN_COMMAND, Locale/Tasker plugin host).
7. **Data layer** — Room DB + files: macros, categories, global/local variables, action blocks, scenes, user icons, logs (system/per-macro/variable), settings (151 preference keys), auto-backup; template-store account/subscriptions and Firebase remote config/messaging on top (MDAuto intentionally offline here).
8. **Permission layer** — a dedicated `permissions` package (12 classes by scan) with three activities (§4.1) plus per-feature checks at configure-time and run-time; missing-permission entries are modelled as data (`MissingPermissions`/`MissingPermissionEntry`), i.e. the app computes *which* access a macro needs and presents a checklist, rather than failing silently.

MDAuto's corresponding layers today: `MonitorService` (single FGS, no declared type), two accessibility services (`MDAutoAccessibilityService` + `V5$WatcherAccessibilityService`), one notification listener, `Extras$OverlayService`, 17 QS tiles (Macro/Terminal + Tile1–8 + Automation + Tile9–14), 9 widget receivers, two device-admin receivers, privileged ladder in `V5` (su → rish → plain, with explanatory failure text), storage tiers in `V6`. Structurally recognisable; the gaps are in grant UX, typed FGS, Shizuku API, helper pattern, and per-item missing-access modelling (§6–§8).

---

## 3. Grant taxonomy (how each class is actually obtained)

| Class | Mechanism | Timing pattern in MacroDroid | MDAuto today |
|---|---|---|---|
| Normal | Install-time, no prompt | Declared broadly (121 includes ~55 normal/vendor/library) | 77 declared |
| Dangerous runtime | `requestPermissions` dialog; rationale; permanent-deny → app-details | Per-feature at configure/first-use via PermissionRequestActivity; import-time checklist | Wizard cards + centre bulk request + basic CAMERA/POST_NOTIFICATIONS at start |
| Special app-op | Settings screen per app (overlay, write-settings, usage, DND, battery, exact-alarm, all-files, notification listener, accessibility) | Explained in context, deep-linked with package URI where supported, re-checked on resume | Centre (10 rows) + wizard (20 cards), re-checked on resume in wizard |
| Device admin | `ACTION_ADD_DEVICE_ADMIN` with explanation extra | When lock/failed-login/camera-disable feature configured | Centre row does this correctly; wizard card only opens generic security settings and reports status as unknown |
| Development (ADB-grantable) | `adb shell pm grant <pkg> <perm>` from a computer; survives until uninstall | In-context explanation with exact command (evidenced for WRITE_SECURE_SETTINGS; DUMP+PACKAGE_USAGE_STATS named for mic/camera app-ops detection; forum guide linked) | Perms declared (WRITE_SECURE_SETTINGS, READ_LOGS) but **no in-app command/guidance/check** |
| Signature/privileged | Never grantable to a normal app; root/Shizuku/helper/device-owner only | Feature still offered, routed through privileged ladder | Same ladder (su/rish), failure text explains |
| App-defined (other apps) | Normal perm + target app's own opt-in (Termux external-apps, WireGuard remote control, Shizuku API request) | Declared + integration-specific handshake | Termux declared; WireGuard/Amnezia/Shizuku-API absent |
| Vendor | Normal perm, only meaningful on that OEM | Declared defensively, feature-detected | Mostly omitted (acceptable) |

---

## 4. Special-access flows in detail

### 4.1 Permission request architecture
Three dedicated activities: `PermissionRequestActivity` (single-feature request trampoline), `MacroImportPermissionsActivity` and `ImportPermissionsActivity` (checklist of everything an imported macro/backup needs, before/at import). Combined with `MissingPermissions`/`MissingPermissionEntry` model classes, the pattern is: *compute needed access from the macro definition → present named checklist with per-item grant buttons → re-check on return*. MDAuto has the inverse mapping only as substring heuristics (`V8Engine.featuresNeededBy`: sms/call/location/camera/… keyword matching over item ids) feeding wizard card ordering — no import-time checklist, no per-item exact permission list, and several feature ids (notification_listener, battery, write_settings partly) are never produced by the heuristic.

### 4.2 Accessibility
Two services (§2.2), each user-enabled in Accessibility settings; `BIND_ACCESSIBILITY_SERVICE` is the component guard, and MacroDroid additionally lists it in uses-permission (redundant). Enablement support: accessibility-info activity, keep-running activity (OEM battery-killer guidance), Samsung shortcut permission. Grant logic: check enabled-services setting / service instance, deep-link to Accessibility settings, degrade UI-interaction features with explanation. MDAuto: two services with configs (main: window state/content, no gestures; watcher: +click/notification events, gestures, screenshot, filter-key-events) — close in capability; centre/wizard deep-link and status via running-instance/secure-setting. Gaps: no fingerprint-gesture or touch-exploration flags, no keep-running/OEM guidance, descriptions share one string.

### 4.3 Notification listener
Two service variants gated by bool resources (pre/post-Oreo). User enables in Notification-access settings; enables notification triggers, dismiss/reply/click actions, notification-bar buttons. MDAuto: single listener, centre+wizard rows with secure-setting check — equivalent for modern Android.

### 4.4 Device admin
One receiver, policies watch-login + force-lock + disable-camera. Requested with explanation when lock/failed-login features are used; status via `isAdminActive`. MDAuto: **two** admin receivers (HelperActivities force-lock only; V5 force-lock+watch-login+disable-camera) — duplicate admins confuse the system UI and uninstall flow; consolidate to one with the full policy set. Centre flow is correct; wizard flow is not (generic security settings, status unknown).

### 4.5 Overlay (SYSTEM_ALERT_WINDOW)
Special app-op; `canDrawOverlays` check, `ACTION_MANAGE_OVERLAY_PERMISSION` with package URI, requested when floating/scene/drawer features configured. MDAuto equivalent in centre+wizard+action checks. Missing companion: `HIDE_OVERLAY_WINDOWS` (newer Android) for screenshot/UI-check cleanliness.

### 4.6 Usage stats (PACKAGE_USAGE_STATS)
Special app-op; `ACTION_USAGE_ACCESS_SETTINGS`, AppOps `OPSTR_GET_USAGE_STATS` check. Powers app-launched/foreground detection and data-used; combined with ADB-granted DUMP for app-ops dumps (mic/camera-in-use). MDAuto equivalent polling in MonitorService; no DUMP, so app-ops-dump triggers are heuristic.

### 4.7 Write settings (WRITE_SETTINGS)
Special app-op; `Settings.System.canWrite`, `ACTION_MANAGE_WRITE_SETTINGS` + package URI. Brightness/timeout/rotation/ringtone. MDAuto equivalent, with in-action fallback messages. Distinct from WRITE_SECURE_SETTINGS/WRITE_GLOBAL_SETTINGS (ADB/privileged, §4.11).

### 4.8 Battery optimisation, exact alarm, DND, all-files
- Battery: `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` + direct `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` dialog with package URI; `isIgnoringBatteryOptimizations` check. MDAuto centre does exactly this; wizard instead opens the generic list (`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`) — unify on the direct dialog.
- Exact alarm: `SCHEDULE_EXACT_ALARM`, `canScheduleExactAlarms`, `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` + package URI (API31+; note targetSdk 36 makes this opt-in by default, targetSdk 28 MDAuto is auto-granted on many devices — behaviour will change if targetSdk rises). MDAuto centre+wizard+Engine fallback: equivalent.
- DND: `ACCESS_NOTIFICATION_POLICY`, `isNotificationPolicyAccessGranted`, policy-access settings. MDAuto equivalent.
- All-files: `MANAGE_EXTERNAL_STORAGE`, `ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION` (evidenced in permission smali), plus three file-operation service tiers (legacy/SAF/all-files). MDAuto: V6 storage flow implements request + fallback, but neither centre nor wizard has an all-files card, so users only find it via terminal-storage setup.

### 4.9 Install/delete packages
MacroDroid declares **REQUEST_DELETE_PACKAGES** (uninstall with user confirmation) and does **not** declare REQUEST_INSTALL_PACKAGES; the only INSTALL_PACKAGES reference guards the Play asset-pack receiver. So even MacroDroid cannot silently install; install actions go through the system installer UI. MDAuto declares REQUEST_DELETE_PACKAGES (no flow found) and no install permission — parity in declaration, gap in delete flow and in the per-app "install unknown apps" special-access guidance if an install-APK action is added (that is `ACTION_MANAGE_UNKNOWN_APP_SOURCES`, an app-op, not a uses-permission).

### 4.10 Shizuku / root / helper apps
- **Shizuku:** `moe.shizuku.manager.permission.API_V23` uses-permission + `rikka.shizuku.ShizukuProvider` + a binder-nudge activity (prompts to start Shizuku when binder is dead). Grant logic: check binder alive → `requestPermission` runtime-style dialog inside Shizuku → run privileged APIs/user-service. MDAuto: **no provider, no API permission, no request flow**; only `rish` shell if the user exported it, plus state detection polling. This is the single biggest privileged-access gap.
- **Root:** libsu RootService + `ACCESS_SUPERUSER` convention + root-manager package queries for detection; prompt at first su use. MDAuto: direct `su -c` exec ladder, rooted-constraint detection; no root service, no manager detection queries.
- **Helper APKs:** separate small apps (connectivity helper, universal helper, v21 system-setting helper) holding permissions/targetSdk that the main app cannot, communicating via broadcast result/log actions (`helper.RESULT`, three `*.LOG_MESSAGE` actions) and package-URI install prompts (`package:…connectivityhelper`). MDAuto has no helper pattern — relevant if targetSdk ever rises (a low-targetSdk helper could preserve Termux exec / legacy toggles while main app modernises, or vice versa).

### 4.11 ADB grants
Development-protection permissions MacroDroid declares so `pm grant` can work: WRITE_SECURE_SETTINGS, READ_LOGS, DUMP (and PACKAGE_USAGE_STATS app-op). Evidence: in-context message naming the exact `adb shell pm grant … WRITE_SECURE_SETTINGS` command for ambient-display; mic-trigger message naming DUMP + PACKAGE_USAGE_STATS; a linked forum guide for the "ADB hack". Pattern: feature works degraded without it, exact command shown at failure/configure time, grant persists across reboots/updates (not uninstall). MDAuto declares WRITE_SECURE_SETTINGS + READ_LOGS (grantable) but shows no command, has no DUMP/WRITE_GLOBAL_SETTINGS declaration (not grantable), and no "ADB-granted?" status check (`checkSelfPermission` would suffice) in centre/wizard.

---

## 5. All 121 MacroDroid permissions — feature, grant timing/flow, MDAuto verdict

Verdict key: **Implemented** = declared (or component equivalent) with a usable request/check flow; **Partial** = declared but no/weak flow, heuristic equivalent, or privileged-ladder only; **Missing** = not declared and no equivalent (many are intentional omissions — see note column).

| # | Permission | Feature it enables | Grant class / timing / flow | MDAuto | Gap note |
|---|---|---|---|---|---|
| 1 | `android.permission.DUMP` | App-ops/logcat/microphone-recording & camera-in-use detection via dumpsys | Privileged/development; ADB `pm grant` only, asked in context of those triggers | **Missing** | Not declared, so ADB grant impossible; logcat limited to own lines |
| 2 | `com.android.vending.CHECK_LICENSE` | Play license check (legacy) | Normal, install-time; Play only | **Missing** | Intentional: no Play licensing |
| 3 | `com.android.vending.BILLING` | In-app purchases / Pro upgrade | Normal, install-time | **Missing** | Intentional: no billing |
| 4 | `android.permission.CAMERA` | Take photo/video, QR/OCR, camera-in-use, flashlight-adjacent | Dangerous runtime, per-feature first use | **Implemented** | Declared; wizard+centre request; basic request at start |
| 5 | `android.permission.FOREGROUND_SERVICE_CAMERA` | Camera FGS type (video recording service) | Normal (API34 typed FGS), install-time; needs CAMERA at start | **Partial** | Declared but no manifest foregroundServiceType on own services |
| 6 | `android.permission.RECEIVE_BOOT_COMPLETED` | Restart engine/triggers after boot | Normal, install-time | **Implemented** | BootReceiver + WorkManager reschedule |
| 7 | `android.permission.WAKE_LOCK` | Keep CPU awake for waits/keep-awake action | Normal, install-time | **Implemented** | Declared and used |
| 8 | `android.permission.RECEIVE_SMS` | SMS-received trigger | Dangerous runtime, per-feature | **Implemented** | SmsReceiver guarded by BROADCAST_SMS |
| 9 | `android.permission.CALL_PHONE` | Make call action | Dangerous runtime, per-feature | **Implemented** | Wizard phone card |
| 10 | `android.permission.ACCESS_COARSE_LOCATION` | Geofence/location/weather/cell, Wi-Fi SSID | Dangerous runtime; foreground first | **Implemented** | Wizard location card |
| 11 | `android.permission.ACCESS_FINE_LOCATION` | Precise geofence/location trigger | Dangerous runtime; foreground first | **Implemented** | Wizard location card |
| 12 | `android.permission.BLUETOOTH` | Legacy BT state/connection (pre-API31) | Normal legacy, install-time | **Implemented** | Declared (no maxSdk cap) |
| 13 | `android.permission.BLUETOOTH_ADMIN` | Legacy BT toggle/discovery (pre-API31) | Normal legacy | **Partial** | Declared; modern toggle still privileged on new Android |
| 14 | `android.permission.VIBRATE` | Vibrate action/patterns | Normal | **Implemented** |  |
| 15 | `android.permission.SET_WALLPAPER` | Set wallpaper action | Normal | **Implemented** |  |
| 16 | `android.permission.WRITE_SETTINGS` | Brightness/timeout/rotation/ringtone system settings | Special app-op; Settings.ACTION_MANAGE_WRITE_SETTINGS per-feature | **Implemented** | Centre+wizard rows, canWrite check, in-action fallback |
| 17 | `android.permission.SEND_SMS` | Send SMS action | Dangerous runtime | **Implemented** | Wizard SMS card |
| 18 | `android.permission.PROCESS_OUTGOING_CALLS` | Outgoing-call trigger (legacy) | Dangerous runtime, deprecated API29+ | **Partial** | Declared; no wizard card; modern path is phone-state/accessibility |
| 19 | `android.permission.INTERNET` | HTTP/webhook/email/template store/remote control | Normal | **Implemented** |  |
| 20 | `android.permission.DISABLE_KEYGUARD` | Keyguard lock/unlock actions (legacy) | Normal | **Partial** | Declared; real lock via device-admin/accessibility |
| 21 | `android.permission.CHANGE_WIFI_STATE` | Wi-Fi toggle/connect actions | Normal (toggle restricted API29+) | **Implemented** | Declared; toggle may open settings on modern Android |
| 22 | `android.permission.READ_CONTACTS` | Contact lookup / call/SMS by name | Dangerous runtime | **Implemented** | Wizard + ConfigDialog contact picker request |
| 23 | `android.permission.ACCESS_WIFI_STATE` | Wi-Fi connected/SSID trigger | Normal | **Implemented** | SSID still needs location on modern Android |
| 24 | `android.permission.CHANGE_CONFIGURATION` | Locale/configuration actions (privileged path) | Signature|privileged; not user-grantable | **Missing** | Not declared; locale action opens settings |
| 25 | `android.permission.MODIFY_AUDIO_SETTINGS` | Volume/ringer/audio routing actions | Normal | **Implemented** |  |
| 26 | `android.permission.READ_PHONE_STATE` | Call state/ringing triggers, SIM/cell info | Dangerous runtime | **Implemented** | Wizard phone card |
| 27 | `android.permission.READ_PHONE_NUMBERS` | Own number / SIM number variables | Dangerous runtime (API26+) | **Partial** | In centre runtime list, not in wizard phone card |
| 28 | `android.permission.MODIFY_PHONE_STATE` | Mobile-data/call privileged toggles | Signature|privileged; root/Shizuku/helper only | **Missing** | Privileged ladder only (su/rish) |
| 29 | `android.permission.RECORD_AUDIO` | Record audio, sound-level, voice triggers | Dangerous runtime; FGS-mic for background | **Implemented** | Wizard microphone card |
| 30 | `android.permission.GET_ACCOUNTS` | Account triggers/email account pickers (legacy) | Dangerous runtime (legacy) | **Partial** | Declared; no request flow |
| 31 | `android.permission.USE_CREDENTIALS` | Legacy account auth | Normal, deprecated/removed | **Missing** | Obsolete; correctly omitted |
| 32 | `android.permission.NFC` | NFC tag trigger/action | Normal | **Implemented** | NfcActivity exported for NDEF/TAG |
| 33 | `android.permission.CHANGE_NETWORK_STATE` | Connectivity/data toggles | Normal (data toggle privileged in practice) | **Partial** | Declared; data toggle via privileged ladder |
| 34 | `android.permission.ACCESS_NETWORK_STATE` | Connectivity trigger/constraint | Normal | **Implemented** |  |
| 35 | `android.permission.READ_SYNC_SETTINGS` | Auto-sync state trigger/constraint | Normal | **Partial** | Declared; no wizard |
| 36 | `android.permission.WRITE_SYNC_SETTINGS` | Auto-sync toggle action | Normal | **Partial** | Declared; no wizard |
| 37 | `android.permission.KILL_BACKGROUND_PROCESSES` | Kill-background-apps action | Normal | **Partial** | Declared; effect limited on modern Android |
| 38 | `android.permission.SYSTEM_ALERT_WINDOW` | Floating button/text, scenes, drawer, dim/block overlays | Special app-op; ACTION_MANAGE_OVERLAY_PERMISSION per-feature | **Implemented** | Centre+wizard, canDrawOverlays checks in actions |
| 39 | `android.permission.REORDER_TASKS` | Bring app/macro to front | Normal | **Partial** | Declared; background-start limits remain |
| 40 | `android.permission.BIND_ACCESSIBILITY_SERVICE` | Guard for the 2 accessibility services (not a user grant) | Signature system bind; user enables service in Accessibility settings | **Implemented** | Equivalent: both MDA accessibility services carry this component permission; uses-permission copy unnecessary |
| 41 | `android.permission.QUERY_ADVANCED_PROTECTION_MODE` | Advanced Protection state (newer Android) | Normal/signature-adjacent, install-time | **Missing** | Not declared |
| 42 | `android.permission.UPDATE_DEVICE_STATS` | Battery/device-stats privileged reads | Signature|privileged | **Missing** |  |
| 43 | `android.permission.GET_TASKS` | Foreground/running app detection (legacy) | Normal, deprecated; replaced by usage-stats/accessibility | **Partial** | Equivalent via UsageStats + accessibility watcher |
| 44 | `android.permission.READ_CALL_LOG` | Missed-call/call-log triggers & variables | Dangerous runtime | **Implemented** | Wizard phone card |
| 45 | `android.permission.WRITE_CALL_LOG` | Clear/edit call log action | Dangerous runtime | **Partial** | Declared; not in wizard/centre runtime list |
| 46 | `android.permission.FLASHLIGHT` | Torch action (legacy) | Normal | **Implemented** | Camera torch path |
| 47 | `android.permission.STATUS_BAR_SERVICE` | Status-bar/notification-shade privileged control | Signature|privileged | **Missing** | Shade via accessibility global action only |
| 48 | `android.permission.EXPAND_STATUS_BAR` | Expand/collapse notification shade | Normal (legacy) | **Partial** | Declared; accessibility path is the working one |
| 49 | `android.permission.READ_CALENDAR` | Calendar triggers/constraints | Dangerous runtime | **Implemented** | Wizard calendar card |
| 50 | `android.permission.WRITE_CALENDAR` | Add calendar event action | Dangerous runtime | **Implemented** | Wizard calendar card |
| 51 | `com.google.android.providers.gsf.permission.READ_GSERVICES` | Google services config reads (library) | Normal, Google-defined | **Missing** | Library-only; omitted with GMS |
| 52 | `android.permission.ACCESS_SUPERUSER` | Root detection / superuser prompt convention (fake perm) | No Android grant; root manager prompt at first su use | **Partial** | su ladder exists; no declaration/root-service |
| 53 | `android.permission.PACKAGE_USAGE_STATS` | App-launched/foreground-app, data-used, app-ops checks | Special app-op; ACTION_USAGE_ACCESS_SETTINGS per-feature | **Implemented** | Centre+wizard AppOps check; MonitorService polling |
| 54 | `com.google.android.apps.photos.permission.GOOGLE_PHOTOS` | Google Photos integration (library) | Normal, Google-defined | **Missing** | No Photos integration |
| 55 | `com.google.android.c2dm.permission.RECEIVE` | FCM/C2DM push (remote control, template store) | Normal, Google-defined | **Missing** | No FCM; webhook/local server instead |
| 56 | `com.google.android.gms.permission.ACTIVITY_RECOGNITION` | Activity recognition via Play services | Normal, Google-defined; GMS consent | **Partial** | Platform ACTIVITY_RECOGNITION equivalent declared |
| 57 | `com.android.alarm.permission.SET_ALARM` | Set alarm-clock action (com.android.alarm.permission.SET_ALARM) | Normal | **Partial** | MDA declares android.permission.SET_ALARM (wrong namespace) — fix to com.android.alarm.permission.SET_ALARM |
| 58 | `android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Reliable background triggers; exemption prompt | Special; ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS dialog | **Implemented** | Centre row uses direct request; wizard uses list settings (weaker) |
| 59 | `android.permission.ACCESS_NOTIFICATION_POLICY` | DND toggle / priority-mode trigger | Special; ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS | **Implemented** | Centre+wizard isNotificationPolicyAccessGranted check |
| 60 | `android.permission.BROADCAST_PACKAGE_REPLACED` | Notify other packages replaced (legacy) | Signature|privileged-ish legacy | **Partial** | Own MY_PACKAGE_REPLACED receiver covers self-update |
| 61 | `android.permission.WRITE_SECURE_SETTINGS` | Airplane/GPS/secure-setting/ambient/accessibility-toggle writes | Development; ADB pm grant / Shizuku / root, explained in-context | **Partial** | Declared (ADB-grantable) but no in-app ADB-grant guidance/check UI |
| 62 | `android.permission.WRITE_GLOBAL_SETTINGS` | Global-settings writes | Signature|privileged|development variants; ADB/Shizuku/root | **Missing** | Not declared, so ADB path closed; secure-settings ladder only |
| 63 | `android.permission.USE_FINGERPRINT` | Fingerprint auth (pre-API28) | Normal legacy | **Implemented** | Declared maxSdk 27 + USE_BIOMETRIC |
| 64 | `com.android.launcher.permission.INSTALL_SHORTCUT` | Legacy launcher shortcut install | Normal legacy, launcher-defined | **Partial** | Pinned/dynamic shortcuts API equivalent exists |
| 65 | `android.permission.ANSWER_PHONE_CALLS` | Answer/reject call actions | Dangerous runtime API26+ | **Partial** | Declared; not in wizard/centre runtime list |
| 66 | `android.permission.FOREGROUND_SERVICE` | Core monitor/engine FGS | Normal; API34 also needs typed FGS perms | **Implemented** | MonitorService (no declared type — see FGS_* rows) |
| 67 | `android.permission.SET_VOLUME_KEY_LONG_PRESS_LISTENER` | Volume long-press trigger (privileged listener) | Signature|privileged | **Missing** | Accessibility key filtering heuristic only |
| 68 | `android.permission.ACCESS_BACKGROUND_LOCATION` | Background geofence/location triggers | Dangerous runtime, incremental after foreground, API29+; settings 'Allow all the time' API30+ | **Partial** | Declared; centre row only opens app-details, no incremental request, wizard omits it |
| 69 | `android.permission.REQUEST_DELETE_PACKAGES` | Uninstall-app action (user-confirm dialog) | Normal special; per-action system dialog | **Partial** | Declared; no wizard/flow evidence |
| 70 | `android.permission.READ_LOGS` | Logcat trigger | Development; ADB pm grant / Shizuku / root | **Partial** | Declared (ADB-grantable); no grant guidance UI; own-lines fallback |
| 71 | `oppo.permission.OPPO_COMPONENT_SAFE` | Oppo/ColorOS component-safe quirk | Vendor normal | **Missing** | Vendor quirk omitted |
| 72 | `android.permission.FORCE_STOP_PACKAGES` | Force-stop app action | Signature|privileged; Shizuku/root/helper | **Partial** | Privileged ladder attempt; not declared |
| 73 | `com.huawei.permission.external_app_settings.USE_COMPONENT` | Huawei external-app-settings component quirk | Vendor | **Missing** | Vendor quirk omitted |
| 74 | `android.permission.BLUETOOTH_PRIVILEGED` | Privileged BT toggles/pairing | Signature|privileged | **Missing** |  |
| 75 | `android.permission.ACTIVITY_RECOGNITION` | Activity-recognition trigger (GMS + platform variants) | Dangerous runtime API29+ | **Implemented** | Platform perm declared; GMS variant missing (see gms row) |
| 76 | `android.permission.BODY_SENSORS` | Heart-rate/body-sensor triggers | Dangerous runtime | **Implemented** | Wizard sensors card |
| 77 | `android.permission.QUERY_ALL_PACKAGES` | App picker/launcher/drawer, app triggers | Normal special (Play-restricted); install-time | **Implemented** | Declared; app picker uses it |
| 78 | `android.permission.READ_SMS` | Read SMS inbox / SMS variables | Dangerous runtime | **Implemented** | Wizard SMS card |
| 79 | `com.termux.permission.RUN_COMMAND` | Run command in external Termux (com.termux.permission.RUN_COMMAND) | Normal, Termux-defined; also needs Termux allow-external-apps | **Partial** | Declared + own com.mdauto RUN_COMMAND receiver; embedded terminal is primary path |
| 80 | `android.permission.BLUETOOTH_CONNECT` | BT connect/state actions API31+ | Dangerous runtime API31+ | **Implemented** | Wizard bluetooth card |
| 81 | `android.permission.BLUETOOTH_SCAN` | BLE beacon/scan triggers API31+ | Dangerous runtime API31+ (neverForLocation flag possible) | **Implemented** | Wizard card; no usesPermissionFlags=neverForLocation |
| 82 | `android.permission.BLUETOOTH_ADVERTISE` | BLE advertising actions API31+ | Dangerous runtime API31+ | **Partial** | Declared; not requested in wizard |
| 83 | `com.samsung.accessibility.permission.ACCESSIBILITY_SHORTCUT_USE` | Samsung accessibility-shortcut quirk | Vendor | **Missing** | Vendor quirk omitted |
| 84 | `android.permission.SCHEDULE_EXACT_ALARM` | Exact time/interval/sunrise triggers API31+ | Special app-op; ACTION_REQUEST_SCHEDULE_EXACT_ALARM, canScheduleExactAlarms check | **Implemented** | Centre+wizard; Engine falls back if not granted |
| 85 | `com.google.android.gms.permission.AD_ID` | Advertising ID (ads SDK) | Normal, Google-defined | **Missing** | Intentional: no ads |
| 86 | `android.permission.POST_NOTIFICATIONS` | Macro/persistent notifications API33+ | Dangerous runtime API33+, asked early/per-feature | **Implemented** | Basic request + wizard notifications card |
| 87 | `android.permission.READ_MEDIA_AUDIO` | Read audio media / music triggers API33+ | Dangerous runtime API33+ | **Partial** | Declared; storage flow requests it, wizard storage card only images |
| 88 | `android.permission.NEARBY_WIFI_DEVICES` | Wi-Fi scan/peer triggers API33+ | Dangerous runtime API33+ (neverForLocation possible) | **Partial** | Declared; never requested |
| 89 | `com.wireguard.android.permission.CONTROL_TUNNELS` | WireGuard tunnel start/stop actions (2 rows: WireGuard + Amnezia) | Normal, app-defined; target app must allow remote control | **Missing** | No VPN-tunnel integration |
| 90 | `org.amnezia.awg.permission.CONTROL_TUNNELS` | AmneziaWG tunnel start/stop actions | Normal, app-defined; target app remote-control opt-in | **Missing** | No VPN-tunnel integration |
| 91 | `android.permission.HIDE_OVERLAY_WINDOWS` | Hide other overlays (screenshot/UI checks, newer Android) | Signature|privileged-ish | **Missing** | Not declared |
| 92 | `android.permission.FOREGROUND_SERVICE_SPECIAL_USE` | Core/remote-control/video special-use FGS API34+ | Normal typed FGS; Play declaration needed | **Partial** | Declared; no service declares specialUse type |
| 93 | `android.permission.WRITE_EXTERNAL_STORAGE` | Legacy file actions | Dangerous runtime legacy; scoped storage API29+ | **Partial** | Declared maxSdk 28; all-files/media paths carry modern case |
| 94 | `android.permission.MANAGE_EXTERNAL_STORAGE` | All-files file actions / terminal shared storage | Special; ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION | **Partial** | V6 storage flow has it; wizard/centre omit all-files card |
| 95 | `android.permission.POST_PROMOTED_NOTIFICATIONS` | Promoted/live notifications (newer Android) | Normal special | **Missing** |  |
| 96 | `com.samsung.android.app.routines.permission.READ_ROUTINE_INFO` | Samsung Routines integration | Vendor normal | **Missing** | No Samsung Routines integration |
| 97 | `android.permission.FOREGROUND_SERVICE_MICROPHONE` | Sound-level/record FGS type API34+ | Normal typed FGS; needs RECORD_AUDIO | **Partial** | Declared; no typed service |
| 98 | `android.permission.READ_BASIC_PHONE_STATE` | Basic phone-state without full READ_PHONE_STATE (newer) | Normal/dangerous variant | **Missing** | Uses READ_PHONE_STATE instead |
| 99 | `android.permission.FOREGROUND_SERVICE_LOCATION` | Location/geofence/beacon FGS type API34+ | Normal typed FGS; needs location | **Partial** | Declared; no typed service |
| 100 | `com.huawei.permission.USE_FACERECOGNITION` | Face auth vendor variants (Huawei/Honor + platform) | Normal vendor/platform legacy | **Missing** | BiometricPrompt USE_BIOMETRIC covers modern path |
| 101 | `android.permission.USE_FACERECOGNITION` | Face auth vendor variants (Huawei/Honor + platform) | Normal vendor/platform legacy | **Missing** | BiometricPrompt USE_BIOMETRIC covers modern path |
| 102 | `com.hihonor.permission.USE_FACERECOGNITION` | Face auth vendor variants (Huawei/Honor + platform) | Normal vendor/platform legacy | **Missing** | BiometricPrompt USE_BIOMETRIC covers modern path |
| 103 | `oppo.permission.USE_FACE` | Face auth vendor variants (Oppo/Samsung + platform) | Normal vendor/platform legacy | **Missing** | As above |
| 104 | `com.samsung.android.providers.context.permission.WRITE_USE_APP_FEATURE_SURVEY` | Samsung context-survey library quirk | Vendor | **Missing** | Library quirk omitted |
| 105 | `com.samsung.android.camera.iris.permission.USE_IRIS` | Iris auth (Samsung + platform) | Normal vendor/platform legacy | **Missing** |  |
| 106 | `com.samsung.android.bio.face.permission.USE_FACE` | Face auth vendor variants (Oppo/Samsung + platform) | Normal vendor/platform legacy | **Missing** | As above |
| 107 | `com.fingerprints.service.ACCESS_FINGERPRINT_MANAGER` | Fingerprint vendor library | Vendor | **Missing** |  |
| 108 | `android.permission.USE_IRIS` | Iris auth (Samsung + platform) | Normal vendor/platform legacy | **Missing** |  |
| 109 | `android.permission.USE_FACE_AUTHENTICATION` | Face authentication platform legacy | Normal legacy | **Missing** |  |
| 110 | `android.permission.USE_FACE` | Face auth vendor variants (Oppo/Samsung + platform) | Normal vendor/platform legacy | **Missing** | As above |
| 111 | `android.permission.USE_BIOMETRIC` | Biometric auth action/constraint | Normal | **Implemented** | AuthActivity/biometric helper |
| 112 | `android.permission.QUICKBOOT_POWERON` | Quick-boot restart of engine (HTC/vendor) | Vendor normal | **Partial** | BOOT_COMPLETED covers standard case |
| 113 | `com.soter.permission.ACCESS_SOTER_KEYSTORE` | Soter keystore (biometric library, Tencent/vendor) | Vendor | **Missing** | Library omitted |
| 114 | `com.google.android.apps.aicore.service.BIND_SERVICE` | Google AICore on-device AI bind | Normal, Google-defined | **Missing** | No AICore; own AI actions differ |
| 115 | `com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE` | Play install referrer | Normal, Google-defined | **Missing** | No Play referrer |
| 116 | `android.permission.ACCESS_ADSERVICES_ATTRIBUTION` | Ads attribution API | Normal | **Missing** | Intentional: no ads |
| 117 | `android.permission.ACCESS_ADSERVICES_AD_ID` | Ads ID via AdServices | Normal | **Missing** | Intentional: no ads |
| 118 | `com.arlosoft.macrodroid.com.twofortyfouram.locale.sdk.host.permission.internal` | Locale/Tasker plugin host internal permission (signature) | Signature defined+used; plugin handshake | **Missing** | No Locale plugin host protocol |
| 119 | `com.amazon.privacypass.ATTEST` | Amazon Privacy Sandbox attestation (ads library) | Normal vendor | **Missing** | Ads library omitted |
| 120 | `com.arlosoft.macrodroid.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | AndroidX dynamic-receiver guard (signature, self-defined) | Signature defined+used | **Partial** | Exported flags set explicitly; no equivalent defined perm |
| 121 | `moe.shizuku.manager.permission.API_V23` | Shizuku API access (moe.shizuku.manager.permission.API_V23) | Normal, Shizuku-defined; runtime request via Shizuku API + binder | **Partial** | rish shell ladder only; no ShizukuProvider/API request flow |

**Counts: Implemented 41 · Partial 37 · Missing 43 (total 121).**

Missing-set triage: intentional/correct omissions ≈ 26 (billing, license, AD_ID, AdServices ×2, Amazon attestation, GMS services/photos/C2DM/AICore/install-referrer/GServices, vendor biometric set ×10, Oppo/Huawei/Samsung quirks ×4, USE_CREDENTIALS, Soter, Locale-host signature perm). Functionally relevant missing ≈ 17: DUMP, WRITE_GLOBAL_SETTINGS, MODIFY_PHONE_STATE, FORCE_STOP_PACKAGES (declaration), STATUS_BAR_SERVICE, SET_VOLUME_KEY_LONG_PRESS_LISTENER, CHANGE_CONFIGURATION, UPDATE_DEVICE_STATS, QUERY_ADVANCED_PROTECTION_MODE, HIDE_OVERLAY_WINDOWS, POST_PROMOTED_NOTIFICATIONS, READ_BASIC_PHONE_STATE, WireGuard + Amnezia CONTROL_TUNNELS, Samsung Routines, Shizuku-adjacent declaration is Partial not Missing, QUICKBOOT_POWERON. Most of these are signature/privileged and only become real via Shizuku/root/helper — declaring them alone changes nothing except ADB-grantability for the development subset (DUMP, WRITE_GLOBAL_SETTINGS).

Partial-set pattern: 37 partials are dominated by (a) declared-but-never-requested runtime perms (ANSWER_PHONE_CALLS, WRITE_CALL_LOG, READ_PHONE_NUMBERS in wizard, BLUETOOTH_ADVERTISE, NEARBY_WIFI_DEVICES, GET_ACCOUNTS), (b) typed-FGS perms declared with no typed service (5), (c) privileged features routed through su/rish without Shizuku API (FORCE_STOP, ACCESS_SUPERUSER, API_V23, READ_LOGS/WRITE_SECURE without ADB guidance), (d) background-location and all-files flows that exist but are buried.

---

## 6. Current MDAuto manifest — 77 permissions and components

Declared uses-permissions (77, in manifest order):

1. `android.permission.INTERNET`
2. `android.permission.USE_FINGERPRINT` (maxSdk 27)
3. `android.permission.VIBRATE`
4. `android.permission.CAMERA`
5. `android.permission.FLASHLIGHT`
6. `android.permission.RECEIVE_BOOT_COMPLETED`
7. `android.permission.ACCESS_WIFI_STATE`
8. `android.permission.CHANGE_WIFI_STATE`
9. `android.permission.ACCESS_NETWORK_STATE`
10. `android.permission.WAKE_LOCK`
11. `android.permission.FOREGROUND_SERVICE`
12. `android.permission.POST_NOTIFICATIONS`
13. `android.permission.SCHEDULE_EXACT_ALARM`
14. `android.permission.SEND_SMS`
15. `android.permission.RECEIVE_SMS`
16. `android.permission.CALL_PHONE`
17. `android.permission.READ_PHONE_STATE`
18. `android.permission.PROCESS_OUTGOING_CALLS`
19. `android.permission.BLUETOOTH`
20. `android.permission.BLUETOOTH_ADMIN`
21. `android.permission.BLUETOOTH_CONNECT`
22. `android.permission.ACCESS_FINE_LOCATION`
23. `android.permission.ACCESS_COARSE_LOCATION`
24. `android.permission.ACCESS_BACKGROUND_LOCATION`
25. `android.permission.READ_CALENDAR`
26. `android.permission.WRITE_CALENDAR`
27. `android.permission.READ_CONTACTS`
28. `android.permission.RECORD_AUDIO`
29. `android.permission.NFC`
30. `android.permission.MODIFY_AUDIO_SETTINGS`
31. `android.permission.ACCESS_NOTIFICATION_POLICY`
32. `android.permission.PACKAGE_USAGE_STATS`
33. `android.permission.SYSTEM_ALERT_WINDOW`
34. `android.permission.WRITE_SETTINGS`
35. `android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
36. `android.permission.SET_WALLPAPER`
37. `android.permission.READ_EXTERNAL_STORAGE` (maxSdk 32)
38. `android.permission.WRITE_EXTERNAL_STORAGE` (maxSdk 28)
39. `android.permission.KILL_BACKGROUND_PROCESSES`
40. `android.permission.QUERY_ALL_PACKAGES`
41. `android.permission.READ_CALL_LOG`
42. `android.permission.READ_SMS`
43. `android.permission.READ_MEDIA_IMAGES`
44. `android.permission.BODY_SENSORS`
45. `android.permission.ACTIVITY_RECOGNITION`
46. `android.permission.BLUETOOTH_SCAN`
47. `android.permission.SET_ALARM`
48. `android.permission.USE_BIOMETRIC`
49. `android.permission.WRITE_SYNC_SETTINGS`
50. `android.permission.READ_SYNC_SETTINGS`
51. `android.permission.CHANGE_NETWORK_STATE`
52. `android.permission.USE_FULL_SCREEN_INTENT`
53. `android.permission.READ_PHONE_NUMBERS`
54. `android.permission.ANSWER_PHONE_CALLS`
55. `android.permission.WRITE_CALL_LOG`
56. `android.permission.READ_LOGS`
57. `android.permission.WRITE_SECURE_SETTINGS`
58. `com.mdauto.permission.RUN_COMMAND`
59. `android.permission.MANAGE_EXTERNAL_STORAGE`
60. `android.permission.READ_MEDIA_VIDEO`
61. `android.permission.READ_MEDIA_AUDIO`
62. `android.permission.BLUETOOTH_ADVERTISE`
63. `android.permission.NEARBY_WIFI_DEVICES`
64. `android.permission.DISABLE_KEYGUARD`
65. `android.permission.REORDER_TASKS`
66. `android.permission.EXPAND_STATUS_BAR`
67. `android.permission.GET_ACCOUNTS`
68. `android.permission.WRITE_CONTACTS`
69. `android.permission.REQUEST_DELETE_PACKAGES`
70. `android.permission.HIGH_SAMPLING_RATE_SENSORS`
71. `android.permission.FOREGROUND_SERVICE_LOCATION`
72. `android.permission.FOREGROUND_SERVICE_CAMERA`
73. `android.permission.FOREGROUND_SERVICE_MICROPHONE`
74. `android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK`
75. `android.permission.FOREGROUND_SERVICE_DATA_SYNC`
76. `android.permission.FOREGROUND_SERVICE_SPECIAL_USE`
77. `com.termux.permission.RUN_COMMAND`

Shared with MacroDroid: 67. MDAuto-only (10): `READ_EXTERNAL_STORAGE` (maxSdk 32), `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `WRITE_CONTACTS`, `USE_FULL_SCREEN_INTENT`, `HIGH_SAMPLING_RATE_SENSORS`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `FOREGROUND_SERVICE_DATA_SYNC`, `android.permission.SET_ALARM` (wrong namespace — see §5 #57), `com.mdauto.permission.RUN_COMMAND` (self-defined, also the one defined permission, protectionLevel normal — should be signature). MacroDroid-only: 54 (the Missing 43 + 10 Partial-but-undeclared privileged/equivalent declarations + BIND_ACCESSIBILITY_SERVICE, which MDAuto carries as a component guard rather than a uses-permission).

Components: 43 activities (Main, Crash, TerminalHub/SFTP, Terminal, helper dialog/photo/NFC/voice/auth/JS/video, scene, share/process-text/link/assist targets, QR, immersive, shortcut ×2, storage-permission, widget-config ×2, scan, onboarding, **permission wizard**, catalog, block library, variable inspector, log viewer, settings, help, picker, tests, map, prefs, dashboard, macro list, categories, scenes, materials, widgets/tiles), 7 icon aliases (all MAIN/LAUNCHER — icon-switching pattern), 28 services (Monitor, 2 accessibility, notification listener, overlay, dream, 17 QS tiles, macro-list remote-views, Room/WorkManager ×4), 28 receivers (boot, power, SMS, 2 device-admin, alarm, 9 widgets, run-command, Wear, system-change, WorkManager ×8, auto-backup, widget-refresh), 2 providers (scan FileProvider, AndroidX startup). No `<queries>`, no uses-library, 7 uses-feature. Application: `allowBackup=true` (MacroDroid: false + extraction rules), cleartext traffic allowed, legacy external storage, extractNativeLibs.

Notable manifest defects vs the studied pattern: (1) no `foregroundServiceType` on any own service despite 6 typed-FGS permissions; (2) two device-admin receivers; (3) SET_ALARM wrong namespace; (4) defined RUN_COMMAND permission at normal level (any app can hold it and invoke the receiver); (5) BLUETOOTH/BLUETOOTH_ADMIN without maxSdk 30 cap, BLUETOOTH_SCAN/NEARBY_WIFI_DEVICES without `neverForLocation` flag; (6) no queries for TTS/speech/root-managers/browser; (7) QS tiles all enabled by default (MacroDroid: disabled until configured).

---

## 7. Existing MDAuto permission wizard / flows in src

1. **MainActivity permissions centre** (`showPermissions`, ~line 2660): runtime aggregate row (18 base + BT connect/scan API31+ + media-images/post-notifications API33+ = up to 22) with granted count, bulk `requestAllRuntimePermissions`, app-details deep link; then 9 special rows — accessibility (running-instance check), notification listener (secure-setting check), usage (AppOps check), overlay, write-settings, battery (direct request dialog), exact alarm, DND, device admin (correct ADD_DEVICE_ADMIN + explanation), background location (app-details only). Status re-read on screen build.
2. **V8Screens.PermissionWizardActivity**: 20 feature cards (notifications, accessibility, notification listener, overlay, write settings, battery, exact alarm, SMS, phone, location, camera, microphone, calendar, contacts, bluetooth, storage, usage, DND, sensors, device admin), each fa/en title+body, live granted state (device-admin always "managed in system settings"/unknown), runtime Grant button or Open-settings button, "needed by: <macro names>" from `V8Engine.featureUsage`, needed-first ordering, focus-extra deep link, refresh on resume and on permission result. Onboarding step 3 links into it ("permissions, only when needed").
3. **Basic early request**: CAMERA + POST_NOTIFICATIONS (API33+) via `requestBasicPermissions` — the only upfront ask; everything else is per-feature, matching the studied pattern.
4. **In-context requests**: ConfigDialog contact picker requests READ_CONTACTS at tap time; V6 `StoragePermissionActivity` requests storage/media set then creates terminal symlinks; V6 all-files settings flow; V5 action-level fallbacks open the exact settings screen (accessibility/notification-listener/usage/overlay/device-admin) or return explanatory text (Shizuku/root/ADB) instead of failing silently; Engine/V4/V5 check `canWrite`/`canDrawOverlays`/`canScheduleExactAlarms` before acting.
5. **Privileged ladder** (V5): root `su` → Shizuku `rish` → plain shell, with failure text naming the missing rung; Shizuku/root state triggers/constraints via polling/detection.

Wizard/centre inconsistencies: battery (direct dialog vs list), device admin (correct flow vs generic settings + unknown status), background location and all-files absent from wizard, several declared runtime perms absent from both (ANSWER_PHONE_CALLS, WRITE_CALL_LOG, BLUETOOTH_ADVERTISE, NEARBY_WIFI_DEVICES, READ_MEDIA_AUDIO/VIDEO in wizard storage card), no ADB-grant card, no Shizuku/root card, no import-time checklist, heuristic feature mapping can both over-ask (any "time" item → exact alarm) and under-ask (notification-listener/battery never inferred).

**targetSdk caveat:** MDAuto targetSdk 28 vs MacroDroid 36 changes grant behaviour materially — exact-alarm auto-grant, background-location and all-files enforcement, FGS type enforcement, notification permission, package visibility, and overlay/background-start restrictions are all stricter at 36. Several "Implemented" verdicts above are implemented *at targetSdk 28*; a targetSdk raise (e.g. for Play) re-opens typed-FGS, exact-alarm, background-location, and queries work. Conversely MacroDroid at 36 must request things MDAuto currently gets by legacy behaviour.

---

## 8. Top gaps for v11 (ranked)

1. **Shizuku API integration** — declare `moe.shizuku.manager.permission.API_V23`, add ShizukuProvider (from official Shizuku API library), binder-alive check + `requestPermission` flow + binder-nudge screen pattern. Unlocks force-stop, clear-data, disable-app, secure/global settings, logcat, app-ops without root. Currently rish-only.
2. **ADB-grant guidance + declarations** — add DUMP and WRITE_GLOBAL_SETTINGS declarations; add an "ADB grants" card (centre + wizard) showing per-perm granted state and the exact `adb shell pm grant com.mdauto …` commands with copy button, shown in-context when a feature needs it (logcat, secure settings, mic/camera app-ops).
3. **Import-time missing-access checklist** — model missing access per macro (exact permission/app-op list per item type, replacing substring heuristics), present at import and in macro editor, mirroring the PermissionRequest/ImportPermissions pattern with MDAuto's own UI.
4. **Typed foreground services** — set `foregroundServiceType` per service (specialUse monitor, location, camera|microphone, microphone, mediaPlayback, dataSync) so the 6 declared FGS perms are real and targetSdk-raise-safe.
5. **Wizard completeness/consistency** — add cards: background location (incremental request), all-files, ADB grants, Shizuku/root status, answer-calls/call-log, nearby-Wi-Fi/BT-advertise; fix battery to direct dialog, device-admin to ADD_DEVICE_ADMIN + real status; single device-admin receiver.
6. **Manifest hygiene** — fix SET_ALARM namespace, RUN_COMMAND protectionLevel→signature, BLUETOOTH maxSdk caps + neverForLocation flags, add `<queries>` (TTS, speech, browser, root managers, Termux/WireGuard packages), QS tiles disabled-until-configured, allowBackup/extraction rules decision.
7. **VPN tunnel integrations** — WireGuard/Amnezia CONTROL_TUNNELS declarations + tunnel start/stop actions (normal perms, target-app opt-in).
8. **Helper-app option** — evaluate a small helper APK pattern (broadcast result/log protocol, signature permission) for restricted toggles and as targetSdk insurance; only if Shizuku/ADB routes prove insufficient.
9. **Accessibility parity details** — fingerprint-gesture/touch-exploration flags where useful, keep-running/OEM guidance screen, distinct service descriptions.
10. **Newer-Android declarations** — HIDE_OVERLAY_WINDOWS, POST_PROMOTED_NOTIFICATIONS, READ_BASIC_PHONE_STATE, QUERY_ADVANCED_PROTECTION_MODE: declare + feature-detect, low cost.

Deliberately not gaps: ads/billing/license/GMS/vendor-biometric permissions (43-missing set is mostly this), template-store/Firebase components, Glance 25-size widget inflation.

---

## 9. Method note

Counts were produced by parsing both manifests programmatically (121/77 uses-permission; 222/12/111/96/14 vs 43/7/28/28/2 components) and cross-checking `SCAN-REPORT.md`/`FEATURES.md`; component categories are from manifest class-name packages; grant flows are from manifest guards, config XMLs, permission-package inventory, and public Android grant mechanics, plus MDAuto source inspection (`MainActivity`, `V8Screens`, `V8Engine`, `V5`, `V6`, `ConfigDialog`, `Engine`). Where smali was obfuscated, this report says "pattern" rather than claiming exact internal logic. No verbatim MacroDroid code, strings, or assets are reproduced; the only literal commands are public Android `pm grant` forms with MDAuto's own package name.
