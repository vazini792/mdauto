# MDAuto v7 — Module C: libraries / components / engine depth

Original MDAuto code only. Open-source libraries are used unmodified
with attribution in `NOTICE` (§6–§10). Nothing copied from MacroDroid;
counts below come from `SCAN-REPORT.md` §1/§4/§6 (inventory only).

New files delivered (no shared file edited except appending to `NOTICE`):

| File | What |
|---|---|
| `src/com/mdauto/V7Components.java` | 8 per-macro QS tiles + automation on/off tile, button/toggle/list widgets + configure activity, dynamic/pinned shortcuts helper, share-target + process-text picker activities |
| `src/com/mdauto/V7Engine.java` | Per-action error policy (continue/stop/retry+backoff), execution-log detail model, variable inspector data, action-block library storage, AES-256-GCM password-encrypted backup |
| `src/com/mdauto/V7Http.java` | OkHttp + Gson HTTP/JSON action helper |
| `src/com/mdauto/V7Scan.java` | ZXing barcode/QR scan activity (camera intent + gallery), own cache FileProvider, QR generation, OCR seam |
| `res/layout/widget_{button,toggle,list,list_item}_layout.xml` | Widget layouts (ids resolved by name in code) |
| `res/xml/widget_{button,toggle,list}_info.xml` | Widget provider info |
| `libs/okhttp-4.12.0.jar`, `libs/okio-jvm-3.6.0.jar`, `libs/kotlin-stdlib-1.8.21.jar`, `libs/annotations-13.0.jar`, `libs/gson-2.10.1.jar` | Downloaded from Maven Central, SHA-1 verified against published checksums (values in `NOTICE`) |

Verification done in this module:

- `javac -source 8 -target 8` against `android-35/android.jar` +
  existing `build/classes` + all `libs/*.jar`: **all 4 new files
  compile clean** (38 classes).
- `d8 --min-api 24` over the new classes + okhttp/okio/kotlin-stdlib/
  gson/zxing: **single `classes.dex`, no errors** (4.16 MB for
  new-code+jars alone). Existing v6 dex is 1.48 MB / 6,263 method-ids;
  new-code+jars dex is 20,490 method-ids (ZXing overlaps both).
  Combined stays far below the 64K method limit, so **no multidex
  change is needed**, but expect roughly +2.5–3 MB dex, almost all of
  it Kotlin-stdlib (the price of OkHttp 4; see §5).
- JVM functional tests (16 checks PASS): AES-GCM backup round-trip
  incl. non-ASCII, wrong-password rejection, random salt/IV, error
  policy parse/clamp/spec round-trip, Gson `jsonPath`
  (nested/array/missing/root-array), pretty-print, flatten, HTTP spec
  splitting with pipes inside a JSON body.
- Live OkHttp request test could **not** run in this sandbox (raw TCP
  to localhost is intercepted by sandbox policy); the transport-error
  path was exercised and correctly captured into `Result.error`.
  Re-test `V7Http.get/postJson` on device / normal JVM at integration.

---

## 1. Manifest audit vs scan

Current `AndroidManifest.xml` (v6) counted directly:

| Area | MDAuto v6 | Scan reference | Gap reading |
|---|---:|---:|---|
| `uses-permission` | **60** (59 android + 1 own) | 121 | see §1.1 |
| Defined `<permission>` | 1 (`RUN_COMMAND`) | 4 | §1.1 |
| `uses-feature` | 6 | — | ok |
| Activities | 18 | 222 | mostly per-item config screens; we use dialogs/programmatic UI — count parity is not a goal |
| Activity-aliases | 7 (icon switcher) | 12 | ok |
| Services | 8 | 111 | per-trigger checker services there; ours are centralised (`MonitorService`, 2 accessibility, notification listener, 2 tiles, overlay, dream) |
| Broadcast receivers | 9 | 96 | many of ours are registered dynamically in `MonitorService` (battery, screen, headset, dock, package added/removed, USB, ringer, NFC adapter, power-save, location providers, airplane) — those don't need manifest entries while the monitor runs |
| Content providers | **0** | 14 | real gap: file sharing, plugin/settings, search suggestions (§1.2) |
| QS tile services | 2 (1 macro + terminal) | 17 (16 macro + 1 on/off) | **v7 adds 8 macro slots + on/off → 11 total** |
| Widget info XML | 1 | 29 (incl. 25 Glance sizes) | **v7 adds button/toggle/list → 4 types**; per-size Glance variants are a Compose/Glance artefact, not needed with RemoteViews resize |
| Static app shortcuts | 2 | 3 | v7 adds dynamic (≤4) + pinned shortcuts in code; add a 3rd static entry (§2.4) |
| Share / process-text targets | present (v5, trigger-only) | present | v7 adds picker + transform-return versions |

### 1.1 Permission gaps

Already declared (60): the full telephony/SMS, location, Bluetooth
(legacy+connect+scan), calendar/contacts, camera/mic, NFC, storage
(legacy+manage+media), notification, exact-alarm, overlay,
write-settings/secure-settings, usage-stats, query-all-packages,
read-logs, biometric, sync, body-sensors/activity-recognition sets.

**Recommended additions** (available to a normal app, map to catalog
features; request at first use from the Permissions Center, per scan
§6 lesson — declaring ≠ requesting):

```xml
    <!-- v7 additions -->
    <uses-permission android:name="android.permission.BLUETOOTH_ADVERTISE" />
    <uses-permission android:name="android.permission.NEARBY_WIFI_DEVICES"
        android:usesPermissionFlags="neverForLocation"
        tools:targetApi="33"
        xmlns:tools="http://schemas.android.com/tools" />
    <uses-permission android:name="android.permission.DISABLE_KEYGUARD" />
    <uses-permission android:name="android.permission.REORDER_TASKS" />
    <uses-permission android:name="android.permission.EXPAND_STATUS_BAR" />
    <uses-permission android:name="android.permission.GET_ACCOUNTS" />
    <uses-permission android:name="android.permission.WRITE_CONTACTS" />
    <uses-permission android:name="android.permission.REQUEST_DELETE_PACKAGES" />
    <uses-permission android:name="android.permission.HIGH_SAMPLING_RATE_SENSORS" />
    <!-- Only needed if targetSdk is raised past 28 (FGS type enforcement
         starts at target 34); harmless to declare now: -->
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_LOCATION" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_CAMERA" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
```

Optional integration permissions (declare only if the feature ships):
`com.termux.permission.RUN_COMMAND` (calling an *external* Termux;
our embedded terminal doesn't need it), WireGuard/Amnezia tunnel
control, Shizuku API, Locale/Tasker plugin host permission.

**Do not add** (signature/privileged or irrelevant; scan §6):
`DUMP`, `FORCE_STOP_PACKAGES`, `WRITE_MEDIA_STORAGE`,
`ACCESS_SUPERUSER` (not a real platform permission), vendor
(Samsung/Huawei/Honor/Oppo) permissions, FCM `C2DM` + billing +
ads-id/attribution, fingerprint/face/iris vendor set (`USE_BIOMETRIC`
already covers it), `USE_FINGERPRINT` (deprecated alias).

Defined permissions: we define 1 of the reference's 4. Sensible own
additions if external automation intents grow:
`com.mdauto.permission.RUN_MACRO` (guard a run-macro receiver) —
only with a receiver that enforces it; not added by this module.

### 1.2 Component gaps beyond this module

- **General FileProvider** — v7 ships `V7Scan$ScanFileProvider`
  (cache/scan only). Sharing arbitrary files (share-file action,
  backup export via intent) still wants a general provider; without
  androidx that means extending the same own-provider pattern with a
  roots whitelist. Recommended next step.
- **Package-replaced / time receivers** — no manifest receiver for
  `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`,
  `DATE_CHANGED`; after an app update or clock change, alarms/monitor
  rely on next manual launch. `Receivers$BootReceiver` currently
  fires `device_boot` unconditionally, so don't just add filters to
  it — add a small dedicated receiver (integrator, ~15 lines) or
  make BootReceiver check the action first.
- **Voice interaction service** (`VoiceInteractionService` +
  recognition) — reference has voice service/session; we have a
  voice *activity* only. Large; document as gap.
- **JobScheduler service** — periodic work rides `MonitorService` +
  alarms; a `JobService` would survive process death better.
- **Search-suggestions / settings / plugin providers**, **autofill
  service**, **print service**, **AppFunctions service** — reference
  has equivalents; none are on the automation critical path.
- **Wear data-layer listener service** — we have a broadcast bridge
  (`V6$WearReceiver`) only; real Wear needs Play-services AARs (same
  blocker as ML Kit, §5).

---

## 2. Manifest snippets to add (exact)

Insert inside `<application>`, after the v6 batch. All classes are
`V7Components$…` / `V7Scan$…` nested classes.

### 2.1 QS tiles — 8 macro slots + automation on/off

```xml
        <!-- v7: per-macro QS tiles (slots 1-8) + automation on/off -->
        <service android:name=".V7Components$Tile1" android:exported="true"
            android:label="MDAuto macro 1" android:icon="@drawable/ic_tile"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
            <meta-data android:name="android.service.quicksettings.ACTIVE_TILE"
                android:value="true" />
        </service>
        <service android:name=".V7Components$Tile2" android:exported="true"
            android:label="MDAuto macro 2" android:icon="@drawable/ic_tile"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
            <meta-data android:name="android.service.quicksettings.ACTIVE_TILE"
                android:value="true" />
        </service>
        <service android:name=".V7Components$Tile3" android:exported="true"
            android:label="MDAuto macro 3" android:icon="@drawable/ic_tile"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
            <meta-data android:name="android.service.quicksettings.ACTIVE_TILE"
                android:value="true" />
        </service>
        <service android:name=".V7Components$Tile4" android:exported="true"
            android:label="MDAuto macro 4" android:icon="@drawable/ic_tile"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
            <meta-data android:name="android.service.quicksettings.ACTIVE_TILE"
                android:value="true" />
        </service>
        <service android:name=".V7Components$Tile5" android:exported="true"
            android:label="MDAuto macro 5" android:icon="@drawable/ic_tile"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
            <meta-data android:name="android.service.quicksettings.ACTIVE_TILE"
                android:value="true" />
        </service>
        <service android:name=".V7Components$Tile6" android:exported="true"
            android:label="MDAuto macro 6" android:icon="@drawable/ic_tile"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
            <meta-data android:name="android.service.quicksettings.ACTIVE_TILE"
                android:value="true" />
        </service>
        <service android:name=".V7Components$Tile7" android:exported="true"
            android:label="MDAuto macro 7" android:icon="@drawable/ic_tile"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
            <meta-data android:name="android.service.quicksettings.ACTIVE_TILE"
                android:value="true" />
        </service>
        <service android:name=".V7Components$Tile8" android:exported="true"
            android:label="MDAuto macro 8" android:icon="@drawable/ic_tile"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
            <meta-data android:name="android.service.quicksettings.ACTIVE_TILE"
                android:value="true" />
        </service>
        <service android:name=".V7Components$AutomationTile" android:exported="true"
            android:label="MDAuto automation" android:icon="@drawable/ic_tile"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
            <meta-data android:name="android.service.quicksettings.ACTIVE_TILE"
                android:value="true" />
        </service>
```

Tile long-press preferences: add to `.MainActivity` (existing entry)
an intent-filter so long-pressing any tile opens the app:

```xml
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE_PREFERENCES" />
            </intent-filter>
```

Binding API: `V7Components.setTileMacro(ctx, slot, nameOrId)`,
`setTileLabelState(...)`, `requestAddTile(ctx, slot)` (API 33+;
older Android = user adds from QS edit screen). Unbound slot tap
falls back to firing `tile_tapped` with `{tile_slot}` set;
`AutomationTile` flips the same `v5`/`automation` flag
`V5.automationEnabled()` reads.

### 2.2 Widgets — button / toggle / list + configure + list service

```xml
        <!-- v7: widgets -->
        <receiver android:name=".V7Components$ButtonWidget" android:exported="true"
            android:label="MDAuto macro button">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
                <action android:name="com.mdauto.V7_WIDGET_RUN" />
            </intent-filter>
            <meta-data android:name="android.appwidget.provider"
                android:resource="@xml/widget_button_info" />
        </receiver>
        <receiver android:name=".V7Components$ToggleWidget" android:exported="true"
            android:label="MDAuto macro toggle">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
                <action android:name="com.mdauto.V7_WIDGET_TOGGLE" />
            </intent-filter>
            <meta-data android:name="android.appwidget.provider"
                android:resource="@xml/widget_toggle_info" />
        </receiver>
        <receiver android:name=".V7Components$ListWidget" android:exported="true"
            android:label="MDAuto macro list">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
                <action android:name="com.mdauto.V7_WIDGET_RUN" />
            </intent-filter>
            <meta-data android:name="android.appwidget.provider"
                android:resource="@xml/widget_list_info" />
        </receiver>
        <service android:name=".V7Components$MacroListService"
            android:exported="false"
            android:permission="android.permission.BIND_REMOTEVIEWS" />
        <activity android:name=".V7Components$WidgetConfigActivity"
            android:exported="true"
            android:label="MDAuto widget macro"
            android:theme="@android:style/Theme.Material.Dialog">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_CONFIGURE" />
            </intent-filter>
        </activity>
```

Button/toggle bind per widget instance via the configure activity
(or `V7Components.setWidgetMacro(ctx, widgetId, ref)`); toggle runs
the macro with `{widget_state}`=on/off; list shows enabled macros
(favourites first) and runs on tap. `V7Components.refreshWidgets(ctx)`
after macro edits.

### 2.3 Share target / process-text / shortcut trampoline / scan

These sit alongside the v5 `ShareActivity`/`ProcessTextActivity`
entries — the picker versions will appear as a second "MDAuto"
entry in share/process-text menus. Recommended: **replace** the v5
manifest entries' class names with the v7 ones (same intent-filters,
superset behaviour), or keep both during transition. Snippets below
are the full v7 entries:

```xml
        <!-- v7: share target with macro picker -->
        <activity android:name=".V7Components$ShareTargetActivity"
            android:exported="true" android:label="MDAuto"
            android:theme="@android:style/Theme.Translucent.NoTitleBar"
            android:excludeFromRecents="true">
            <intent-filter>
                <action android:name="android.intent.action.SEND" />
                <category android:name="android.intent.category.DEFAULT" />
                <data android:mimeType="text/plain" />
            </intent-filter>
            <intent-filter>
                <action android:name="android.intent.action.SEND" />
                <category android:name="android.intent.category.DEFAULT" />
                <data android:mimeType="image/*" />
            </intent-filter>
            <intent-filter>
                <action android:name="android.intent.action.SEND" />
                <category android:name="android.intent.category.DEFAULT" />
                <data android:mimeType="*/*" />
            </intent-filter>
            <intent-filter>
                <action android:name="android.intent.action.SEND_MULTIPLE" />
                <category android:name="android.intent.category.DEFAULT" />
                <data android:mimeType="*/*" />
            </intent-filter>
        </activity>

        <!-- v7: process-text with optional transform macro -->
        <activity android:name=".V7Components$ProcessTextTargetActivity"
            android:exported="true" android:label="MDAuto"
            android:theme="@android:style/Theme.Translucent.NoTitleBar"
            android:excludeFromRecents="true">
            <intent-filter>
                <action android:name="android.intent.action.PROCESS_TEXT" />
                <category android:name="android.intent.category.DEFAULT" />
                <data android:mimeType="text/plain" />
            </intent-filter>
        </activity>

        <!-- v7: dynamic/pinned shortcut trampoline -->
        <activity android:name=".V7Components$ShortcutRunActivity"
            android:exported="true"
            android:theme="@android:style/Theme.Translucent.NoTitleBar"
            android:excludeFromRecents="true" />

        <!-- v7: ZXing barcode/QR scan (camera intent, no CAMERA perm) -->
        <activity android:name=".V7Scan$ScanActivity"
            android:exported="false"
            android:theme="@android:style/Theme.Translucent.NoTitleBar"
            android:excludeFromRecents="true" />
        <provider android:name=".V7Scan$ScanFileProvider"
            android:authorities="com.mdauto.scanfiles"
            android:exported="false"
            android:grantUriPermissions="true" />
```

Share/process-text behaviour: sets `shared_*` / `process_text`
variables and fires the existing `share_received` /
`process_text_received` triggers (v5 parity), then — share: macro
picker (skip via `V7Components.setShareDefaultMacro`); process-text:
if `setProcessTextMacro` is configured and the host allows editing,
runs that macro synchronously (15 s cap) and returns
`{process_text_result}` (fallback `{process_text}`), else returns
the text unchanged.

### 2.4 Third static shortcut (optional, res/xml/shortcuts.xml)

Existing file has 2 entries (`run`, `terminal`); scan counted 3.
Add e.g. a scan shortcut pointing at the trampoline — note static
shortcut intents must target an exported activity:

```xml
    <shortcut
        android:shortcutId="scan"
        android:enabled="true"
        android:icon="@drawable/ic_qr"
        android:shortcutShortLabel="@string/app_name"
        android:shortcutLongLabel="@string/app_name">
        <intent
            android:action="android.intent.action.VIEW"
            android:targetPackage="com.mdauto"
            android:targetClass="com.mdauto.V7Components$ShortcutRunActivity">
            <extra android:name="shortcut_id" android:value="scan" />
        </intent>
    </shortcut>
```

Dynamic shortcuts: call `V7Components.publishDynamicShortcuts(ctx)`
after macro list changes (publishes ≤4 favourite/enabled macros);
`requestPinnedShortcut(ctx, macro)` for a home-screen pin (API 26+).

---

## 3. Engine depth integration (V7Engine)

- **Error policy.** `V7Engine.setPolicy(ctx, macro, actionIndex, policy)`
  / `setDefaultPolicy(ctx, policy)`; spec strings `continue`, `stop`,
  `retry:3:1000:timeout`. Default = continue = current behaviour, so
  nothing changes until a policy is set. Policies are keyed by macro
  id + action index — editor should call `clearPolicies(ctx, macro)`
  when actions are reordered/deleted.
  Engine hook (integrator patch in `Engine.execRange`, default
  branch): replace `runAction(...)` with
  `V7Engine.Outcome o = V7Engine.runActionWithPolicy(ctx, m, i, a, vars);
  appendResult(state.results, a, o.result); state.previous = a;
  if (o.stopMacro) return FLOW_STOP; i++;`
  Failure detection: exception **or** result starting `Error:` /
  `Permission not granted` (how Engine actions report failure).
  `runMacroDetailed(ctx, macro, vars)` is a ready-made flat-macro
  runner (flow markers reported skipped) that also records the
  detailed log — usable for "test run" today without the Engine patch.
- **Execution log.** `ExecLog`/`ActionLog` model persisted to
  `v7_execlog.json` (100 runs, newest first), mirrored into the
  existing `LogStore`. `execLogs(ctx)`, `filterExecLogs(...)`,
  `log.format()` for a detail screen.
- **Variable inspector.** `inspectVariables(ctx, locals)` →
  typed `VarInfo` list (type via `Vars.typeOf`, dict/array entry
  counts, scope), `filterVariables`, `formatVariables`,
  `diffVariables(before, after)`.
- **Action-block library.** Own file `action_blocks.json`:
  `BlockLibrary.list/upsert/delete/duplicate/extractFromMacro/
  validate/usageCount/exportJson/importJson`. Call
  `BlockLibrary.syncToStore(ctx)` after edits so the existing
  `run_block` action resolves library blocks; `adoptFromStore(ctx)`
  migrates blocks currently living in `macros.json`.
- **Encrypted backup.** `BackupCrypto.exportEncrypted(ctx, password)`
  / `importEncrypted(ctx, text, password)`. Format:
  `MDAUTO-ENC1` header + `iterations=` line + base64(salt‖iv‖
  AES-256-GCM ciphertext), key via PBKDF2-HMAC-SHA256 (120k
  iterations). Wrong password → readable exception, no partial
  import. UI must collect the password twice on export and warn
  there is no recovery.

## 4. HTTP/JSON integration (V7Http)

- `V7Http.request/get/postJson/postForm/downloadToFile` (blocking,
  call off main thread — Engine actions already are), `requestAsync`
  for UI. Shared OkHttpClient, 15 s connect / 30 s read, redirects
  on, 512 KB body cap in `Result.body` (use `downloadToFile` beyond).
- Gson: `parse/pretty/isValidJson/toJson/flattenTopLevel`,
  `jsonPath(json, "data.items[0].name")`.
- Action entry point: `V7Http.executeSpec(ctx, spec, vars)` with
  spec `METHOD|url|body|resultVar|jsonPath` (body may contain
  pipes). Sets `http_status/http_body/http_error` plus
  `<resultVar>` and `<resultVar>_value`. Wire as a new action type
  (e.g. `http_request_v7`) or upgrade the existing HTTP actions to
  delegate here; existing `HttpURLConnection` code paths are
  untouched by this module.

## 5. Libraries: what was wired, ML Kit verdict, build.sh changes

Downloaded to `libs/` from Maven Central, SHA-1 verified, Apache-2.0,
attributed in `NOTICE` §6–§10:

| Jar | Size | Classes | Role |
|---|---:|---:|---|
| okhttp-4.12.0.jar | 789,531 | 317 | HTTP client (V7Http) |
| okio-jvm-3.6.0.jar | 359,580 | 107 | OkHttp runtime dep |
| kotlin-stdlib-1.8.21.jar | 1,670,468 | 949 | OkHttp/Okio runtime dep (own code stays Java) |
| annotations-13.0.jar | 17,536 | 32 | compile-time only, exclude from dex |
| gson-2.10.1.jar | 283,367 | 218 | JSON (V7Http) |
| zxing-core-3.5.3.jar | (existing) | 291 | barcode/QR (V7Scan) |

**ML Kit: not feasible in this manual build.** ML Kit
text-recognition/barcode-scanning ship as AARs containing manifest
entries, `classes.jar`, per-ABI native `.so`s, and Play-services
base/task dependencies (themselves AARs). `build.sh` (aapt2 + javac
+ d8) has no AAR handling or manifest merger; hand-merging several
AAR manifests, extracting jni libs for 4 ABIs, and stubbing
Play-services classes would be fragile, add many MB, and still need
on-device Play services for the unbundled variants. Instead:
barcode/QR is fully covered by ZXing core (already integrated;
`V7Scan` adds camera-intent capture + decode passes + gallery), and
OCR stays on the existing terminal/tesseract path (`ocr_image`
action) with `V7Scan.OcrEngine` as the seam for a future ML Kit
implementation if the build ever moves to Gradle.

**build.sh changes needed** (integrator; this module did not edit it):

```diff
 javac -source 8 -target 8 -encoding UTF-8 \
-  -cp $TOOLS/android-35/android.jar:libs/zxing-core-3.5.3.jar -d build/classes @build/sources.txt
+  -cp $TOOLS/android-35/android.jar:libs/zxing-core-3.5.3.jar:libs/okhttp-4.12.0.jar:libs/okio-jvm-3.6.0.jar:libs/kotlin-stdlib-1.8.21.jar:libs/annotations-13.0.jar:libs/gson-2.10.1.jar -d build/classes @build/sources.txt

-d8 --lib $TOOLS/android-35/android.jar --min-api 24 --output build @build/dex-inputs.txt libs/zxing-core-3.5.3.jar
+d8 --lib $TOOLS/android-35/android.jar --min-api 24 --output build @build/dex-inputs.txt libs/zxing-core-3.5.3.jar libs/okhttp-4.12.0.jar libs/okio-jvm-3.6.0.jar libs/kotlin-stdlib-1.8.21.jar libs/gson-2.10.1.jar
```

Notes: `annotations-13.0.jar` is javac-classpath only (not dexed).
No new assets/native libs. If dex size ever matters, the lever is
Kotlin-stdlib: OkHttp 3.12.13 is pure Java (no Kotlin/Okio-jvm
weight) but is from 2019 with old TLS defaults — not recommended;
keep 4.12.0. Also bump `versionCode/versionName` and the output APK
name in build.sh as usual for v7 (integrator's call).

## 6. Integration checklist

1. Add §2 manifest snippets (+ §1.1 permissions if wanted); decide
   replace-vs-coexist for v5 share/process-text entries.
2. Apply build.sh diff (§5); rebuild; confirm single `classes.dex`.
3. Call sites: `publishDynamicShortcuts` + `refreshWidgets` +
   `refreshAllTiles` after macro edits; tile/widget binding UI using
   `setTileMacro`/`setWidgetMacro`; settings for share/process-text
   defaults; error-policy editor field using spec strings;
   log-detail screen from `execLogs`; variable inspector from
   `inspectVariables`; block library screen from `BlockLibrary`
   (+ `syncToStore`); encrypted backup export/import with password
   prompts; HTTP action delegating to `V7Http.executeSpec`; scan
   action launching `V7Scan$ScanActivity` (extras `mode`, `var`).
4. On-device checks: tile add/tap/labels, widget configure/toggle/
   list, share + process-text round-trip, camera scan decode,
   OkHttp against a real endpoint, encrypted backup export→wipe→
   import, wrong-password message.
