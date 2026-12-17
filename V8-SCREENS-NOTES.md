# MDAuto v8 — screens / engine depth / regression tests

Original MDAuto code, text and layout only. Framework views, painted
from `SettingsExtras.palette()`, Persian/English via the same
`t(en, fa)` pattern as MainActivity. **No existing file was edited** —
three new source files plus this note; the integrator wires manifest +
MainActivity hooks below.

| File | Lines | What |
|---|---:|---|
| `src/com/mdauto/V8Screens.java` | ~3,600 | 9 activities (below) + shared `Base` scaffold/widgets |
| `src/com/mdauto/V8Engine.java` | ~995 | Profiler, error classification/journal, guarded execution, circuit breaker, macro/catalog validation, feature detection |
| `src/com/mdauto/V8Tests.java` | ~600 | Regression suite: `main()` for JVM + `TestActivity` for device |

## Screens (`V8Screens.*Activity`)

1. **OnboardingActivity** — 6-step first-run flow (welcome + live
   catalog counts → language fa/en + all-languages → how a macro works
   → permissions overview into the wizard → starter templates with
   one-tap install + catalog → terminal/Python), progress dots,
   back/skip/next, state saved across rotation, completion in pref
   `v8_onboarding_done`. Replay mode via extra `v8_no_main=true`.
2. **PermissionWizardActivity** — 20 per-feature cards (notifications,
   accessibility, notification listener, overlay, write-settings,
   battery optimisation, exact alarm, SMS, phone, location, camera,
   microphone, calendar, contacts, Bluetooth, files/media, usage
   access, DND, body sensors/activity, device admin). Each shows what
   it unlocks, **live granted/missing status** (runtime check,
   `Settings.Secure` listener/accessibility lists, `canDrawOverlays`,
   `Settings.System.canWrite`, `PowerManager`, `AlarmManager`,
   AppOps usage, DND policy), the exact system screen or runtime
   request that grants it, and **which of the user's own macros need
   it** (`V8Engine.featureUsage`, needed-by cards sorted first).
   Status refreshes on resume. Extra `v8_feature` focuses a feature.
3. **CatalogActivity** — bundled template store (offline, no account):
   search, category chips with counts (158 templates / 17 categories
   today), sort by name/category/action-count, detail dialog (trigger,
   ordered action labels, needs), install added switched off,
   already-installed ✓ marker. **Installed segment**: search/category
   filter, enable switch, run-now via `V8Engine.runMacroProfiled`,
   duplicate, delete.
4. **BlockLibraryActivity** — action-block library over
   `V7Engine.BlockLibrary`: search, create/edit name/category/inputs/
   outputs, validation warnings, usage count, duplicate/delete, JSON
   export (share) / import (paste or SAF file), action-list editor
   (searchable add-action picker over all 222 actions, remove,
   move up/down). Adopts store-only blocks on open and syncs back to
   the store after every change so `run_block` resolves by name.
5. **VariableInspectorActivity** — typed inspector over
   `V7Engine.inspectVariables`: search name/value, type-filter chips
   with counts, sort name/size/type, add/edit (JSON pretty-printed,
   live `Vars.typeOf`), copy, delete, clear-all, export, and a
   magic-text reference (all 93 `Vars.MAGIC_TOKENS`, tap to copy).
6. **LogViewerActivity** — detailed exec logs + coarse history +
   error journal in one viewer: status filter chips with counts
   (all/OK/errors/stopped/history/journal), search across
   macro/trigger/summary, per-run detail (per-action timing, changed
   variables, profiler stats), performance report dialog (profiler
   on/off), export as text or JSON via share sheet **or SAF file**,
   clear-all.
7. **SettingsActivity** — sectioned settings with back-stack:
   **Appearance** (light/dark/system, 8 accent swatches, entry rows to
   the four pickers), **Language** (all 36 bundled locales),
   **Terminal** (font-size slider 8–32sp with live sample, scrollback
   500/2000/5000/10000, bell + vibrate switches, open terminal),
   **Backup** (export file/share, import file/paste with merge vs
   replace, AES-256-GCM encrypted export/import via
   `V7Engine.BackupCrypto`), **Permissions** (needed-features summary
   + wizard + app page), **Engine** (default error-policy picker,
   profiler switch, circuit-breaker switch, validation health check
   with findings dialog), **About & licences** (version, live catalog
   audit, template/language counts, non-affiliation note, open-source
   licence list mirroring `NOTICE`, self-test / help / replay
   onboarding entries). Deep-link extra `v8_section`.
8. **HelpActivity** — searchable help center reading
   `assets/help/{fa,en}/*.md` (25 pages each today; falls back to
   `help/fa.md`/`help/en.md`), fa/en toggle, full-text search with
   match snippets, markdown-lite renderer (headings, lists, quotes,
   code blocks). Deep-link extra `v8_help_page` (file name).
9. **PickerActivity** (`v8_picker_kind` = font|sound|icon|wallpaper;
   result `v8_picked`, also persisted `v8_pick_<kind>`):
   - **Font**: system families with fa/en preview, bundled
     `assets/fonts/*.ttf|otf` auto-discovered when the materials
     agent ships them (**none exist yet** — the screen says so
     honestly instead of faking a list), user font file via SAF
     copied to `files/fonts/` and validated with
     `Typeface.createFromFile`. Choice in pref `v8_font`
     (`system|sans|sans-bold|serif|monospace|asset:<file>|file:<file>`).
   - **Sound**: all 24 bundled tones (12 `SettingsExtras` + 12 v7
     `mdauto_v7_*` in `res/raw`), ▶ preview, tap to choose default.
   - **Icon**: every `ic_*` drawable enumerated via `R$drawable`
     reflection (229 drawables today), 5-column grid, tap to choose.
   - **Wallpaper**: 12 `wp_v7_*` wallpapers (+ any future `wp_*`),
     full-screen preview, apply home/lock/both via `WallpaperManager`
     bitmap render at desired size.

## Engine depth (`V8Engine`)

- **Profiler** — per-macro and per-action-type timing stats persisted
  to `v8_profile.json`: count, errors, total/avg/min/max, and **real
  p50/p95** over the last 200 retained samples per key.
  `recordExecLog` feeds a whole run; `slowest` / `mostErrorProne` /
  `formatReport(fa)` power the log viewer. Switchable
  (`v8engine` prefs `profiler_enabled`, default on).
- **Error handling** — `Errors.classify(String|Throwable)` into
  PERMISSION / NETWORK / TIMEOUT / FILE / PARSE / NOT_FOUND /
  SECURITY / STATE / UNKNOWN with retryable flag and bilingual
  title + fix hint; persisted error journal (`v8_errors.json`, 300
  rows, newest first) with per-category summary.
- **Guarded execution** — `runGuarded(Callable, ErrorPolicy)` retries
  only retryable categories (permission/parse/security never retry,
  even under RETRY), honouring backoff + `retryOnlyIfContains`.
- **Circuit breaker** — 5 failed runs of one macro inside 10 min
  pauses it for 15 min (prefs-backed, survives process death);
  success resets. `runMacroProfiled(ctx, macro, vars)` = breaker gate
  + `V7Engine.runMacroDetailed` + profiler + error journal in one
  call (null return = cooling down, logged to `LogStore`).
- **Validation** — `validateMacro` (unknown trigger/action/constraint
  ids, imported placeholders, unbalanced if/loop, empty name/actions,
  missing run_macro/run_block targets, block-interface problems) with
  bilingual messages; `validateAll` over store + block library;
  `auditCatalog()` recomputes catalog/import numbers from live data.
- **Feature detection** — `featuresNeededBy(macro)` /
  `featureUsage(ctx)` map item ids to the wizard's feature ids.

## Regression tests (`V8Tests`)

Pinned expectations: catalog **158 triggers / 222 actions / 128
constraints**, importer mapping **447/451** (133/222/92), exactly the
4 infeasible placeholder triggers (DialNumber, HomeButtonLongPress,
PowerButtonToggle, PowerButtonLongPress), every mapped id exists in
the catalog, no duplicate ids, ItemConfig explicit coverage
158/222/128 (=508), labels for every id, macro JSON round-trip, v1
migration, template parse/filter, error-policy clamp/round-trip,
error classification, guarded-retry behaviour, profiler percentiles,
circuit-breaker window, macro validation, variable typing/magic
tokens, feature detection, `Engine.compareValues`. Device run adds:
bundled templates asset (all template item ids known), help assets
fa=en page count, bundled sounds/wallpapers resolve, backup shape,
variable round-trip, encrypted-backup round-trip, stored-macro
validation report.

Run on JVM: `java -cp <classes>:build/classes:<android.jar>:libs/*
com.mdauto.V8Tests` (exit 1 on failure). On device:
`am start -n com.mdauto/.V8Tests\$TestActivity` or Settings → About →
Self-test; report is shareable.

## Verification done

- `javac -source 8 -target 8` against `android-35/android.jar` +
  existing `build/classes` + all `libs/*.jar`: **all 3 files compile
  clean** (33 classes; only the usual source-8/deprecation notes).
- JVM test run, plain: **21 passed, 0 failed, 11 skipped**. Skips are
  honest: `android.jar` org.json stubs throw, and V5/V6/Engine static
  init touches `Looper`, so `Macro`'s catalog cannot initialise on a
  plain JVM.
- JVM test run with a `/tmp`-only `Looper`/`Handler` shadow ahead of
  android.jar (verification harness, not shipped): **36 passed,
  0 failed, 3 skipped** (the 3 org.json tests). This executes the
  catalog/mapping regression for real: 158/222/128, 447/451
  (133/222/92), placeholder set exact, mapped ids all known,
  ItemConfig 508, labels complete.
- Not done: on-device run (no device here) — `TestActivity` covers
  the asset/persistence tests there; screens need a visual pass.

## Manifest entries needed (integrator)

Inside `<application>`, all `exported="false"` (onboarding/catalog
may stay false; they are launched in-app):

```xml
<activity android:name=".V8Screens$OnboardingActivity" android:exported="false" android:label="MDAuto" />
<activity android:name=".V8Screens$PermissionWizardActivity" android:exported="false" android:label="MDAuto permissions" />
<activity android:name=".V8Screens$CatalogActivity" android:exported="false" android:label="MDAuto catalog" />
<activity android:name=".V8Screens$BlockLibraryActivity" android:exported="false" android:label="MDAuto blocks" />
<activity android:name=".V8Screens$VariableInspectorActivity" android:exported="false" android:label="MDAuto variables" />
<activity android:name=".V8Screens$LogViewerActivity" android:exported="false" android:label="MDAuto log" />
<activity android:name=".V8Screens$SettingsActivity" android:exported="false" android:label="MDAuto settings" />
<activity android:name=".V8Screens$HelpActivity" android:exported="false" android:label="MDAuto help" />
<activity android:name=".V8Screens$PickerActivity" android:exported="false" android:label="MDAuto picker" />
<activity android:name=".V8Tests$TestActivity" android:exported="false" android:label="MDAuto self-test" />
```

No new permissions: runtime requests reuse already-declared ones;
wallpaper uses declared `SET_WALLPAPER`. Note `build.sh` currently
packages `assets/help/{en,fa}/*.md` + `templates.json` — if the
materials agent adds `assets/fonts/*`, the zip step must include
`assets/fonts/*` too or the font picker will (correctly) show none.

## MainActivity / integrator hooks needed

1. **First run**: in `MainActivity.onCreate`, before building UI:
   `if (!V8Screens.onboarded(this)) { startActivity(V8Screens.onboardingIntent(this)); finish(); return; }`
   (Onboarding opens MainActivity itself when done/skipped.)
2. **Drawer/nav entries**: point existing drawer items (or add rows)
   at `V8Screens.catalogIntent / blockLibraryIntent /
   variableInspectorIntent / logViewerIntent / settingsIntent /
   helpIntent / permissionWizardIntent(this, null)`. The v8 settings
   screen can replace `showSettings()`; help can replace `showHelp()`;
   log/variables likewise — old code can stay as fallback.
3. **Profiled runs**: replace flat-macro test-run / run-now calls with
   `V8Engine.runMacroProfiled(...)` (off main thread), and/or call
   `V8Engine.Profiler.recordExecLog(ctx, log)` +
   `V8Engine.Errors.record(...)` wherever an `ExecLog` is produced.
   Gate trigger firing in Engine/MonitorService with
   `V8Engine.CircuitBreaker.allow(ctx, macro.id)` if the breaker
   should also cover flow-marker macros.
4. **Terminal prefs**: `TerminalActivity` should read
   `mdauto_ui` prefs `v8_terminal_font_sp` (int, default 14),
   `v8_terminal_scrollback` (int, default 2000), `v8_terminal_bell`
   (bool, default true), `v8_terminal_vibrate` (bool, default false),
   and optionally `v8_font` for its typeface.
5. **Chosen font/icon/sound**: macro editor / notification code may
   read `v8_font`, `v8_pick_icon`, `v8_pick_sound`,
   `v8_pick_wallpaper` from `mdauto_ui` prefs; picker callers that
   want the value immediately should `startActivityForResult` and
   read extra `v8_picked`.

## String keys for localisation (optional)

Screens already work with fa/en literals. `V8Screens.str()` first
looks up these keys by name in `res/values*`, so the localisation
agent can add them (36 locales) without code changes; until then
fa/en literals show. Keys (`V8Screens.STRING_KEYS`):

`v8_onboarding_title, v8_welcome, v8_next, v8_back, v8_skip,
v8_finish, v8_permissions_wizard, v8_catalog, v8_install,
v8_installed, v8_block_library, v8_variable_inspector,
v8_log_viewer, v8_settings, v8_help_center, v8_font_picker,
v8_sound_picker, v8_icon_picker, v8_wallpaper_picker, v8_search,
v8_export, v8_about_licenses, v8_self_test`

Existing keys reused by name where the screens overlap MainActivity
concepts are the literals' equivalents (`tab_templates`,
`drawer_variables`, `drawer_log`, `drawer_blocks`, `drawer_permissions`,
`tab_settings`, `search_hint`, `clear_log`, …) — integrator may swap
literals for `R.string.*` if desired; not required for function.

## New prefs / files introduced

- `mdauto_ui`: `v8_onboarding_done`, `v8_font`, `v8_pick_<kind>`,
  `v8_terminal_font_sp`, `v8_terminal_scrollback`, `v8_terminal_bell`,
  `v8_terminal_vibrate`.
- `v8engine`: `profiler_enabled`, `breaker_enabled`,
  `cb_fails_<macroId>`, `cb_until_<macroId>`.
- Files: `v8_profile.json`, `v8_errors.json`, `files/fonts/*`
  (user-added fonts). All capped/self-contained; deleting them only
  resets profiler/journal/user fonts.
