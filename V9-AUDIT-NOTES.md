# MDAuto v9 — detail audit + screens/components (worker 3/3)

Original MDAuto code, text and layout only (Pepsi/Coca-Cola model: same
generic patterns, own implementation). No MacroDroid code, assets,
strings or layouts copied; no artificial padding — every added
component and preference key has a real consumer, named in the code.

## What was added

| File | Change |
|---|---|
| `src/com/mdauto/V9Screens.java` | **New**, ~4,100 lines: 151-key preference registry + all-settings screen, customisable dashboard, swipe-action macro list, categories manager, scenes library/editor + overlay, generic materials browser, widgets & tiles hub, QS tiles 9–14, 5 new widget types + configure activity, auto-backup + widget-refresh receivers, dynamic/pinned shortcut publishing |
| `AndroidManifest.xml` | +8 activities, +6 tile services, +7 receivers (5 widgets, auto-backup, widget refresh). **No new permissions** |
| `res/layout/widget9_*_layout.xml` (5, new) | Slider/progress/text/clock/image widget layouts |
| `res/xml/widget9_*_info.xml` (5, new) | Widget provider info (configure activity, 30-min update) |
| `res/xml/shortcuts.xml` | Third static shortcut (dashboard), labels reuse existing strings |
| `src/com/mdauto/MainActivity.java` | Minimal hooks only (documented below) |
| `FEATURES.md`, `README.md` | v9 sections appended |
| `V9-AUDIT-NOTES.md` | This file |

Not touched: `res/values*`, `assets/`, `libs/`, `build.sh`,
`SettingsExtras.java` (no hook needed there).

### MainActivity hooks (the only edits outside my partition)

1. **Drawer**: grouped entries 8 → 29 (Main: home/macros/templates/new/
   terminal/settings; Tools: dashboard, swipe macro list, categories,
   scenes, widgets & tiles, materials, all settings; Library: template
   catalog, block library, variable inspector, log viewer, permission
   wizard, help center, replay onboarding, self-test; plus the original
   variables/log/blocks/import-export/permissions/about/language/help).
2. **Home tab**: `V9Screens.homeExtras(this)` appended — favourite
   quick-run chips (honours dashboard prefs) + dashboard/scenes/widgets/
   settings links.
3. **Deep links**: intent extras `open=editor&macro_id=…` (from v9
   dashboard/list new/edit) and `open=tiles` (tile long-press) handled in
   `onCreate`/`onNewIntent`.

## Parity table (MacroDroid scan vs MDAuto)

Counts for MDAuto are before → after this partition. "Status" is honest:
parity means the same user-facing capability exists, not the same code
or the same number of internal classes.

| Area | MacroDroid (scan) | MDAuto before → after | Status / notes |
|---|---|---|---|
| Capability catalog | 451 types (222/137/92) | 508 engine ids (222/158/128), 354/357 rows | Beyond scan count; 3 rows infeasible (power/home/dial) |
| Importer conversion | — | 447/451 direct | 4 infeasible placeholders preserved |
| Activities | 222 (+12 aliases) | 32 → **40** (+7 aliases) | By design fewer: per-item config is one schema-driven dialog (508 configs), not 200+ activities. Remaining gap is internal structure, not user capability |
| Services | 111 | 22 → **28** | Same reasoning: one monitor + per-family checkers in-process vs a service per trigger family; + library services (WorkManager/Room) |
| Broadcast receivers | 96 | 21 → **28** | Alarm/boot/widget/backup/refresh + library receivers; per-trigger receivers folded into monitor |
| Content providers | 14 | 2 | FileProvider + AndroidX startup; Shizuku/Firebase/Wear providers not applicable |
| Permissions | 121 | 76 → **76** | No new permission needed for tiles/widgets/alarms (reuse `BIND_QUICK_SETTINGS_TILE` service permission, `SCHEDULE_EXACT_ALARM`, `VIBRATE`, `POST_NOTIFICATIONS`). The other ~45 are signature/privileged, vendor (Samsung/Huawei/…), ads/billing/license, or integration-specific (WireGuard, Locale plugin, AICore) — deliberately not declared; see SCAN-REPORT §6 |
| Defined permissions | 4 | 1 (`com.mdauto.permission.RUN_COMMAND`) | Own run-command gate; others were vendor/integration |
| Preference keys | 151 (+12 drawer) | ~16 user-facing → **151 registry keys** | See settings section below; every key functional |
| Preference screens | 88 | 7 sections → **12 sections** + 508 item-config screens | Scan's 88 includes per-feature config screens; ours are ItemConfig-driven |
| Drawer entries | ~35 grouped | 8 → **29 grouped** | Missing vs scan: template-store account/subscriptions, videos, upgrade/purchase, AI builder, translations screen, remote control — store/cloud/commercial features intentionally out of scope (own presets instead) |
| Bottom tabs | 4 | 5 (Home/Macros/Templates/Termux/Settings) | Termux is the 5th slot by design |
| Dashboard | Dynamic tile dashboard | 6 stat + 6 quick tiles → **customisable dashboard** (stats, clock, battery, favourites, recent runs, categories, quick actions, shell runner; columns/counts/greeting prefs) + home-tab favourite chips | Parity in capability; layout is our own |
| Editor sections | 3 (Triggers/Actions/Constraints) | 3 | Already parity; v9 adds editor prefs (default category/trigger/name template, duplicate suffix, validation) |
| Macro list swipe actions | Swipe actions on cards | None → **configurable swipe left/right** (run/edit/duplicate/delete/toggle/favourite/share/none, threshold pref) + multi-select, sort, grouping, paging, long-press action | Parity |
| Categories | Categories editor | Filter chips only → **categories manager** (create/rename-propagates/colour/enable-all/disable-all/delete-reassign, counts) | Parity |
| Variables UI | Variables manager | Main tab + v8 inspector (typed, magic-text ref) | Already parity; v9 adds hide-values picker pref |
| Action blocks UI | Block list/editor | Main tab + v8 block library (inputs/outputs, import/export) | Already parity |
| Scenes editor | Custom-scene builder (overlay items) | `scene_dialog`/`scene_show` actions only → **scenes library + editor** (title/text/buttons/result variable, duplicate/import/export JSON, overlay preview with dim/width/position/corner/button-style/auto-dismiss prefs, fires `scene_event`) | Partial vs scan: single-card scenes, not a free-form multi-item layout builder with repeating containers |
| Templates catalog | Template store (search/comments/profile/upload) | 158 → **254 bundled templates** (worker 1) + v8 catalog + v9 materials browser counts | Offline catalog parity; no store account/comments/upload by design |
| Permissions center | Per-feature permission screens | Main permissions tab + v8 wizard (20 features, live status, needed-by) | Already parity |
| QS tiles | 17 (1 on/off + 16 macro) | 11 → **17** (14 macro slots + automation on/off + terminal + legacy macro tile) | Count parity; slots 9–14 bind/label/state/add-to-panel in the hub |
| Widgets | 29 widget-info XML (incl. 25 Glance sizes 1×1–5×5) | 4 types → **9 types** (button/toggle/list/legacy + slider/progress/text/clock/image, each with configure screen) | Type parity beyond scan's functional types; not 25 size variants — widgets are resizable (`resizeMode`) instead of fixed-size Glance variants |
| App shortcuts | 3 static | 2 static → **3 static** (macros/terminal/dashboard) + dynamic (favourites, count pref) + pinned per macro | Parity |
| Layout files | 1,458 | 5 → **10** | Framework-view UI built in code; layout count is not a capability |
| Drawables | 4,727 (246 `ic_*`) | 229 → **336** at audit time (worker 1 adding `ic_v9_*`) | Own icon set, growing; pickers scan generically |
| Languages | 36 | 36 (worker 2 deepening) | v9 screens fa/en literals + fallback-lang pref |
| Help | Videos/help screens | 1,112 help files (v8) + searchable help center | Parity in capability |

## Settings: 151 functional keys

`V9Screens.PREFS_TABLE` is the registry: **151 rows, 12 sections**
(appearance 14, macro list 16, editor 14, dashboard 12, engine 16,
notifications 12, backup 12, widgets & tiles 14, scenes 12, terminal
10, privacy 10, advanced 9). Types: bool / choice / int-slider /
string / link-to-existing-picker. The all-settings screen
(`PrefsActivity`) renders sections, per-section rows and full-text
search generically from the table; each row's subtitle names the key
and its consumer.

Honesty rules applied:

- **16 keys are pre-existing** and keep their original storage file and
  consumer: `theme_mode`, `accent_color`, `lang`, `v8_font`,
  `v8_pick_icon/wallpaper/sound`, `automation` (v5 file),
  `default_policy` (v7engine), `profiler_enabled`/`breaker_enabled`
  (v8engine), `heads_up` (v6), `v8_terminal_*` (4). The terminal four
  were previously only written by the v8 settings UI; they now also
  drive the v9 dashboard shell runner (output text size, lines kept,
  completion sound/vibrate) so they do something visible today.
  TerminalActivity itself still doesn't read them (v8 hook, outside my
  partition) — flagged for the integrator.
- **135 keys are new `v9_*`** and every one is read by a consumer in
  `V9Screens.java` (grep-verifiable: each key string occurs in the
  registry and at least once more; the 6 single-occurrence keys are the
  pre-existing link/terminal keys whose consumers live in
  SettingsExtras/V8Screens). Examples of real effects: swipe
  actions/threshold, list sort/grouping/paging, dashboard
  sections/columns, run delay/queue/snapshot, log retention trim,
  notification channel importance/LED, auto-backup alarm + rotation,
  widget refresh alarm + text size/background/labels/tap action, scene
  dim/width/position/auto-dismiss, PIN gate, clipboard auto-clear.
- Changing a key applies immediately where relevant
  (`onPrefChanged`: reschedule backup/widget alarms, refresh widgets,
  rebuild notification channel, republish shortcuts, trim log).

## Generic materials scanning (worker-1 proofing)

No hardcoded material lists in this partition:

- Icons: `R$drawable` reflection, `ic_*` prefix (or all drawables when
  `v9_adv_materials_scan=all`) — worker 1's `ic_v9_*` icons appear
  automatically (89 already present at link-check time).
- Wallpapers: `wp_*` prefix scan (24 at audit time), apply home/lock.
- Sounds: **every** `res/raw` entry via `R$raw` reflection (36 at audit
  time) — unlike the v8 sound picker, which still hardcodes
  `SettingsExtras.SOUND_NAMES` + `EXTRA_SOUNDS` (24). V8Screens is
  outside my partition; recommend the integrator either switch that
  picker to the same scan or route sound picking to
  `MaterialsActivity`.
- Fonts: `assets/fonts/*.ttf|otf` listing with live preview.
- Templates: `TemplatesData.load()` (254 at audit time) with category
  counts; widget image picker scans `wp_*` + `ic_*`.

## Components added (all functional)

- **Tiles 9–14** (`MacroTile9Base`): bind via hub (same
  `tile_macro_<slot>` prefs as v7 slots 1–8), label prefix/state sync/
  toast/vibrate/confirm prefs, run bound macro + fire `tile_tapped`,
  add-to-panel request (API 33+), long-press opens the hub.
- **Slider widget**: variable value as progress bar, −/+ step buttons
  (step/max from configure screen), writes the variable and fires
  `widget_pressed`. (RemoteViews SeekBar isn't reliably interactive;
  step buttons are the honest equivalent.)
- **Progress widget**: variable/max as bar + percent, tap action pref.
- **Text widget**: static text or magic-text/variable value.
- **Clock widget**: `TextClock` with configurable format + date label.
- **Image widget**: any `wp_*`/`ic_*` drawable (generic scan in config),
  defaults to the picked wallpaper.
- **Widget configure activity**: infers type from the provider class;
  variable/macro/image pickers; per-widget prefs cleaned on delete.
- **Auto-backup receiver + alarm**: interval/keep/Wi-Fi-only/exact-alarm
  prefs, writes `files/backups/<template>.json`, rotation, optional
  notification. Backup export honours include-vars/settings/scenes/
  categories, redaction, format/indent, AES-GCM encrypt-by-default
  (password prompt, `V7Engine.BackupCrypto`).
- **Widget-refresh receiver + alarm**: interval pref refreshes v9 + v7
  widgets.
- **Shortcuts**: 3rd static (dashboard); dynamic publishing from
  favourites (count pref), pinned per macro from list/hub.

## Verification done

- `javac -source 8 -target 8` against android-35 `android.jar` +
  existing `build/classes` + `gen` + all `libs/*.jar`:
  **V9Screens.java + MainActivity.java compile clean** (32 V9 classes;
  only source-8/deprecation notes).
- `aapt2 compile --dir res` clean; `aapt2 link` with the real manifest
  + res + library overlays to a throwaway `/tmp` file clean (validates
  manifest references, widget info/layouts, shortcuts; **no final APK
  built**, nothing signed, `build/` untouched).
- Manifest XML parsed: activities 32→40, services 22→28, receivers
  21→28, permissions 76→76, aliases 7, providers 2.
- Registry audit script: 151 rows, section counts as above, every new
  key has ≥2 occurrences (registry + consumer).
- Not done: on-device run (no device here) — swipe gestures, overlay
  scenes, widget placement and tile binding need a visual/device pass.

## Remaining gaps (with reasons)

1. **Activities/services/receivers/layout counts** far below scan —
   deliberate architecture (schema-driven config, in-process checkers,
   code-built UI), not missing user capability. Matching counts would
   be padding.
2. **Permissions 76 vs 121** — the rest are signature/privileged,
   vendor, ads/billing, or third-party-integration permissions a
   clean-room app must not declare.
3. **Scenes** are single-card dialogs, not a free-form multi-item
   layout builder (scan: 228 scene classes). Extending to positioned
   items/repeating containers is a future round.
4. **Drawer 29 vs ~35** — store account, subscriptions, videos,
   upgrade, AI builder, remote-control entries have no MDAuto
   equivalent by design.
5. **Widgets**: 9 resizable types vs 29 fixed-size Glance variants.
6. **Terminal prefs** not yet read by TerminalActivity (v8 hook);
   consumed by the v9 shell runner meanwhile.
7. **V8 sound picker** hardcoded list (24) vs generic scan here (36) —
   integrator fix or reroute to Materials.
8. **V9 screen text** is fa/en literals (like v8 screens); other
   locales get English or the fallback-lang pref. String keys for
   localisation: rows already carry en/fa labels in `PREFS_TABLE`;
   a future pass can move them to `res/values*`.
