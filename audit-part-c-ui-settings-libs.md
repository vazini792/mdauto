# MDAuto v11 deep study — Audit Part C: UI / settings / libraries

**Date:** 2026-12-14 · **Scope:** screens/navigation/drawer/dashboard/editor arrangement,
settings keys, fonts, themes/colors, widgets/tiles/shortcuts, libraries, languages.
**Sources (evidence):** decompiled reference tree
`~/workspace/macrodroid-termux-merge/decompiled/` (`res/`, `AndroidManifest.xml`, `smali*/`
package inventory only), `~/workspace/mdauto/SCAN-REPORT.md`, `FEATURES.md`,
`V7-COMPONENTS-NOTES.md`, `V8-SCREENS-NOTES.md`, `V8-LIBRARIES-NOTES.md`,
`V9-AUDIT-NOTES.md`, `V9-LIBRARIES-NOTES.md`, `V9-LOCALES-NOTES.md`, and current
`~/workspace/mdauto/` (`src/`, `res/`, `AndroidManifest.xml`, `libs/`, `assets/fonts/`).
**Boundary:** patterns/counts/arrangement only, described in our own words. No verbatim
assets, layouts, icons, theme values or UI texts copied. Key/class/package names are
listed solely as an interoperability/audit inventory. Counts below were re-derived
directly from the trees for this audit; where an earlier note differs, the re-derived
count is stated and the difference flagged.

## 0. Headline counts (re-derived)

| Area | Reference (MacroDroid 6.3.6 decompile) | Current MDAuto (v10.0 manifest, post-v9.4 tree) |
|---|---|---|
| Activities / aliases | 222 / 12 | 43 / 7 |
| Services / receivers / providers | 111 / 96 / 15* | 28 / 28 / 2 |
| `uses-permission` / defined permissions | 121 / 4 | 77 / 1 |
| Layout files | 1,458 in `res/layout`, 1,951 across variants | 10 (all widget layouts; UI built in code) |
| Menu files / navigation graphs | 55 / 1 graph, 4 destinations | 0 / 0 (code-built tabs+drawer) |
| Drawable files | 4,727 across 24 `drawable*` dirs | 336 |
| Anim / color-selector / raw files | 197 / 267 / 169 | 0 / 0 / 36 raw (sounds) |
| Settings keys, main file | **151** in `res/xml/preferences.xml` (see §3) | **151** own registry keys, 12 sections (`V9Screens.PREFS_TABLE`, re-counted 151) |
| Settings keys, satellite files | +28 rows (7 Gmail + 9 notification-bar + 12 overlay-drawer); 176 unique keys total across 4 files | no separate satellite files; equivalents folded into registry/engine or missing (§3.3) |
| Bottom tabs | 4 | 5 (extra terminal tab by design) |
| Drawer entries | 33 menu items in `res/menu/drawer_view.xml` (4 hidden) ≈ 29 visible + upgrade group | 29 rows (6 legacy + 6 Main + 7 Tools + 8 Library + language + help) |
| QS tiles | 17 (1 automation on/off + 16 macro slots) | 17 (14 macro slots + automation + terminal + legacy macro tile) |
| Widget provider-info XML | 29 (26 custom/Glance incl. 25 fixed sizes 1×1–5×5, + custom, bar, standard) | 9 types, resizable |
| Static app shortcuts | 3 (+ Assistant capabilities + share target in same file) | 3 (+ dynamic favourites + pinned per-macro in code) |
| Fonts | 201 TTFs in `assets/fonts` + 5 files in `res/font*` | 5 OFL variable-font families in `assets/fonts` |
| Styles / colors | 1,581 `<style>` in base `values/styles.xml` (incl. library styles), 47 night styles; 1,623 base + 370 night `<color>` (incl. libraries) | 1 app style; palette/accent computed in code (8 accents) |
| Official locales | 36 in `res/xml/locales_config.xml`; 166 `values*` dirs | 36 bundled locales; 38 `values*` dirs (incl. en-GB/en-US/zh variants) |
| Base strings | 8,087 (`values/strings.xml`); fa 7,132 (≈88%) | 6,526 keys in **every** locale dir (re-counted) |
| Smali classes | 70,405 across 8 dex roots; only ~1,653 under own package, 15,959 obfuscated root files | 42 Java files, ~50k lines (own code) |
| Bundled jars | n/a (dex; library inventory §7) | 93 jars in `libs/` + 27 res-overlays |
| Native `.so` | 22 in arm64-v8a only in this decompile (ads/ML/image/QuickJS etc.) | `libtermux.so` × 4 ABIs only |

* SCAN-REPORT said 14 providers; direct manifest count is 15 — minor scan drift,
flagged here. Likewise SCAN-REPORT's “151 (+12 drawer) across 88 screens” is imprecise:
151 is exactly the main `preferences.xml` row count (43 of them are nested
`PreferenceScreen` navigation rows); satellite files add 28 more rows. There are not
88 preference screens in `res/xml` — per-item configuration lives in activities/dialogs.

## 1. Screens / navigation / drawer / dashboard / editor arrangement

### 1.1 Reference arrangement (pattern)
- **Entry:** intro/splash activity → launcher activity → home activity (singleTop,
  no action bar). Separate terminal, bubble, transparent-dialog and password-prompt
  activities sit outside the main shell.
- **Primary navigation:** one navigation graph (`mobile_navigation.xml`), start =
  Home dashboard, deep link to macro list; **4 bottom tabs** — Home, Macros,
  Templates, Settings — fragment swap, filled/outline icon selectors.
- **Drawer (in-app):** hamburger → side drawer from `drawer_view.xml`: upgrade group,
  hidden extras group, troubleshooting, uninstall group, a large alphabetical
  sections group (21 items: action blocks, AI builder, auto-backup, cell towers,
  categories, export/import, forum, geofences, drawer options, modes, notification-bar
  options, plugins, quick-settings options, remote control, shared scenes, stopwatches,
  system log, user log, variables, videos, widgets), then wiki / don't-kill-my-app /
  translations / share group, then accessibility / privacy / version-history group.
  33 items total, 4 `visible=false`.
- **Home dashboard:** toolbar (drawer toggle, title, edit, power/status pill),
  info/upgrade bars, dynamic tile dashboard (quick-run, favourites, stats) — tiles
  generated in code/Compose, not static XML (no `dashboard_*` layouts; 4 `home*`).
- **Macro list:** searchable/filterable card list, categories, favourites, multi-select,
  enable switches, state filter; 55 menu files app-wide support list/editor/settings
  overflow actions.
- **Editor:** edit-macro activity, three stacked sections (Triggers / Actions /
  Constraints), reorderable cards, add-buttons opening separate searchable categorized
  picker activities (add-trigger/action/constraint/condition), per-item configure
  dialogs/screens (294 `dialog_*`, 76 `activity_*`, 29 `fragment_*`, 10 `edit_macro*`
  layouts in base `res/layout`), favourites pinning in pickers, per-item
  comment/label/disable. Action-block list/editor mirror the editor without triggers.
- **Satellite screens (activity-package evidence):** action config 31+1, trigger config
  16, settings 4 (+email/drawer/notification-bar sub-screens), selectable-item pickers 4,
  scene display 4, cell towers 4, variables 3, permissions 3, quick-settings 2,
  quick-run/favourites, template store (search/comments/profile/subscriptions/upload/
  user/report), plugins (+comments), import/export + selective import, AI builder,
  geofences/map, stopwatches, system/user logs (+filters), translations, videos,
  troubleshooting, remote control, HTML/JS/Java editors, HTTP-request config, icon
  picker, file explorer, QR, onboarding, upgrade/purchase, Wear OS, widget custom
  editor/picker. Roughly a third of the 222 activities are library/ads/auth activities
  (e.g. 19 ads-SDK, 12+ Firebase-UI/auth, billing, cropper, barcode scanner), not
  first-party screens — activity count is not a UI-parity target.
- **Overlays/scenes:** floating button/text, edge drawer handle, custom scenes
  (free-form overlay items, repeating containers), dim/block-touches/animation/
  edge-light/camera-circle overlays, bubble activity, swipe triggers. Scene package
  is one of the largest own-code areas (~228 classes in scan).

### 1.2 Current MDAuto arrangement
- **Shell:** single `MainActivity` (3,446 lines) code-built UI: top bar (drawer button,
  title, add), **5 bottom tabs** (Home/Macros/Templates/Termux/Settings), overlay
  drawer panel with scrim + 160 ms fade, back handling editor→home. No fragments,
  no navigation graph, no menu XML — arrangement parity, different mechanism.
- **Drawer:** 29 rows in groups (legacy tools, Main, Tools, Library, language, help),
  each row icon+label+selected state, RTL-aware margins. Missing vs reference drawer:
  upgrade, AI builder, cell towers, forum, geofences entry, modes, notification-bar
  options, plugins, remote control, shared scenes, stopwatches, videos, wiki,
  don't-kill-my-app, translations screen, share/invite, privacy/version-history,
  uninstall, troubleshooting (some exist elsewhere: geofence/cell/stopwatch are
  trigger/action configs, not drawer screens; help center covers wiki/videos role
  offline). Extra vs reference: terminal, swipe macro list, materials, all-settings,
  template catalog, variable inspector, permission wizard, onboarding replay, self-test.
- **Dashboard:** home tab (stats/quick tiles + favourite quick-run chips) plus a
  separate customisable `DashboardActivity` (stats, clock, battery, favourites, recent
  runs, categories, quick actions, shell runner; columns/counts/greeting prefs).
  No edit-mode tile drag/resize grid, no power/status pill equivalent beyond
  automation toggle, no info/upgrade bars (deliberate).
- **Macro list:** card list in main shell + separate swipe-action list activity
  (configurable swipe left/right, multi-select, sort, grouping, paging, long-press
  action, categories manager with rename-propagates/colour/enable-all/delete-reassign).
- **Editor:** three-section editor in main shell (Trigger/Actions/Constraints),
  searchable categorized pickers, one schema-driven config dialog for all 508 engine
  items (`ItemConfig`/`ConfigDialog`, ~3k lines) instead of 200+ config activities;
  action-block editor + block library; editor prefs (default category/trigger/name
  template, duplicate suffix, validation). Gaps: no per-item full-screen editors for
  code/HTTP/HTML beyond helper activities, no favourites pinning parity verified,
  drag-reorder is move controls rather than long-press drag in places, no
  ask-AI bar (deliberate), scenes are single-card not free-form (§8).
- **Satellite activities (43):** terminal + terminal hub/SFTP, dialog/photo/NFC/voice/
  auth/JS/video helpers, scene, share/process-text/assist/link/Qr/immersive,
  shortcut/storage, widget config ×2, scan, onboarding, permission wizard, catalog,
  block library, variable inspector, log viewer, settings, help, picker, self-test,
  map, all-settings, dashboard, macro list, categories, scenes, materials,
  widgets-&-tiles hub, crash reporter. Missing satellite families: template-store
  account/comments/profile/subscriptions/upload, plugins store/comments, AI builder,
  remote-control server UI, Wear OS, translations contribution screen, videos,
  upgrade/purchase, cell-tower/geofence/stopwatch/mode managers as standalone screens,
  notification-channel editor as standalone screen (channel settings exist in prefs).

## 2. Fonts, themes, colors

### 2.1 Reference
- **Fonts:** 201 display TTFs in `assets/fonts` (a font-picker library for scenes/
  floating text/widgets, mostly Latin display faces) + `res/font` heading/body faces
  (3 files + 1 family XML) and a Russian heading variant. Pattern: small set of UI
  faces + large user-facing picker library.
- **Themes:** Material3 + AppCompat + MaterialComponents DayNight bases; own
  `Theme.App` family with per-surface variants (Action/Trigger/Constraint/Dialog/
  Settings) in night styles; `PreferencesTheme`; template/auth themes from libraries.
  User controls: dark-mode list (default `-1` = follow system pattern), AMOLED black
  toggle (default false), and **6 per-surface UI-style lists** (home tiles `BOLD`,
  macro list `tonal`, category `standard`, switch `modern`, edit screens `tonal`,
  action-block list `bold`) + geofence-map dark mode. Dynamic-color/Material-You
  presence is implied by M3 resources (267 color selectors incl. `m3_*`) but no
  explicit user toggle key exists in preferences XML.
- **Colors:** 1,623 base + 370 night color entries including all library palettes —
  own palette is a small subset; do not treat count as design surface.

### 2.2 MDAuto + gap
- **Fonts implemented:** 5 OFL variable families (Vazirmatn, Noto Sans, Noto Naskh
  Arabic, JetBrains Mono, Noto Sans Mono) with license files + `fonts.json`, font
  picker (system families, bundled assets auto-discovered, user SAF font validated),
  terminal font/size settings. **Gap:** picker library is 5 vs 201 — but reference
  faces are largely Latin display fonts with weak Persian coverage; parity should be
  “enough OFL faces per script/use” (display, handwriting, condensed, serif, mono),
  not 201 files. No per-scene/per-widget font-family choice parity verified; no
  heading/body UI font split.
- **Themes implemented:** light/dark/system (default dark), 8 accent presets,
  code palette (bg/card/card2/text/muted/accent/accentDark/danger + onAccent),
  single XML `AppTheme` (Material NoActionBar) as window base. **Partial:** no AMOLED
  true-black variant, no per-surface style variants (tile/list/category/switch/editor/
  block-list styles), no dynamic color from wallpaper, no map dark-mode toggle
  (osmdroid map follows app palette only), switch appearance is framework default,
  light theme is palette swap rather than full DayNight resource set (night-only
  drawables/styles absent). Accent choice is broader than reference (which has no
  accent key in XML) — an MDAuto extra, keep.

## 3. Settings keys — all 151 (main file) + 28 satellite rows

Method: parsed `res/xml/preferences.xml` directly. 151 rows = 47 checkbox, 34 list,
19 plain preference (action/navigation), 43 nested `PreferenceScreen`, 7 edit-text
(incl. custom summary/encrypted variants), 1 custom pro-card. “Default” is the XML
`android:defaultValue` only; `—` means the default lives in code and is **not
derivable from res** (not guessed). `@bool/root_enabled` defaults are a shared bool
resource whose value was not treated as a user-facing default. Category = parent
screen path. Gap column: implemented = equivalent user-facing setting/effect exists
in MDAuto (own key/surface); partial = capability exists but hardcoded, in a different
surface, or incomplete; missing = no equivalent (incl. deliberately excluded
ads/analytics/store/Wear). Category counts: Trigger options 51, Top level / general 39, Action options 20, Email 12, Appearance / UI style 7, HTTP server 4, Editor 4, Wear OS 4, Privacy / analytics 2, Help cards 2, Notifications 2, Constraint options 2, Template store 1, Quick tiles 1.
**Gap totals (151): implemented 29, partial 89, missing 33.**
Note the symmetry trap: MDAuto also has 151 registry keys, but they are a *different*
151 (appearance 14, macro list 16, editor 14,
dashboard 12, engine 16, notifications 12,
backup 12, widgets/tiles 14, scenes 12,
terminal 10, privacy 10, advanced 9) — count parity
must not be read as key parity. The reference's trigger/action polling-rate keys are
the largest partial block: MDAuto engine intervals are mostly hardcoded or per-macro,
not global user settings.

### 3.1 The 151 keys

| # | Key | Category (parent screen) | Type | Default in XML | Effect (pattern, own words) | MDAuto gap |
|---|---|---|---|---|---|---|
| 1 | `preferences:pro_device_card` | Top level / general (`(top)`) | ProDeviceCardPreference | `— (none in XML; code/default elsewhere)` | Pro device card | missing |
| 2 | `preferences:ignore_battery_optimisations` | Top level / general (`(top)`) | Preference | `— (none in XML; code/default elsewhere)` | Ignore battery optimisations | implemented |
| 3 | `preferences:keep_accessibility_running` | Top level / general (`(top)`) | Preference | `— (none in XML; code/default elsewhere)` | Keep accessibility running | partial |
| 4 | `preference:http_server` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Http server | partial |
| 5 | `preferences:http_server_port` | HTTP server (`preference:http_server`) | EditTextPreference | `8080` | Http server port | partial |
| 6 | `preferences:http_server_request_response_timeout` | HTTP server (`preference:http_server`) | EditTextPreference | `10` | Http server request response timeout | partial |
| 7 | `preferences:http_server_swp` | HTTP server (`preference:http_server`) | CheckBoxPreference | `@bool/root_enabled` | Http server swp | partial |
| 8 | `preferences:http_server_allow_access_to_logs` | HTTP server (`preference:http_server`) | CheckBoxPreference | `@bool/root_enabled` | Http server allow access to logs | partial |
| 9 | `preferences:dark_mode` | Top level / general (`(top)`) | ListPreference | `-1` | Dark mode | implemented |
| 10 | `preferences:amoled_dark` | Top level / general (`(top)`) | CheckBoxPreference | `false` | Amoled dark | missing |
| 11 | `preferences:screen_ui_style` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen ui style | implemented |
| 12 | `preferences:home_screen_tile_style` | Appearance / UI style (`preferences:screen_ui_style`) | ListPreference | `BOLD` | Home screen tile style | missing |
| 13 | `preferences:macro_list_style` | Appearance / UI style (`preferences:screen_ui_style`) | ListPreference | `tonal` | Macro list style | missing |
| 14 | `preferences:macro_list_category_style` | Appearance / UI style (`preferences:screen_ui_style`) | ListPreference | `standard` | Macro list category style | missing |
| 15 | `preferences:switch_style` | Appearance / UI style (`preferences:screen_ui_style`) | ListPreference | `modern` | Switch style | missing |
| 16 | `preferences:edit_macro_style` | Appearance / UI style (`preferences:screen_ui_style`) | ListPreference | `tonal` | Edit macro style | missing |
| 17 | `preferences:action_block_list_style` | Appearance / UI style (`preferences:screen_ui_style`) | ListPreference | `bold` | Action block list style | missing |
| 18 | `preferences:geofence_map_dark_mode` | Appearance / UI style (`preferences:screen_ui_style`) | ListPreference | `-1` | Geofence map dark mode | missing |
| 19 | `preferences:magic_text_default_brackets` | Top level / general (`(top)`) | ListPreference | `0` | Magic text default brackets | partial |
| 20 | `preferences:enable_fingerprint_gestures` | Top level / general (`(top)`) | CheckBoxPreference | `false` | Enable fingerprint gestures | missing |
| 21 | `preferences:edit_macro_screen` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Edit macro screen | implemented |
| 22 | `preferences:long_press_configure` | Editor (`preferences:edit_macro_screen`) | CheckBoxPreference | `@bool/root_enabled` | Long press configure | partial |
| 23 | `preferences:new_macro_add_empty_trigger` | Editor (`preferences:edit_macro_screen`) | CheckBoxPreference | `false` | New macro add empty trigger | partial |
| 24 | `preferences:new_macro_add_empty_action` | Editor (`preferences:edit_macro_screen`) | CheckBoxPreference | `false` | New macro add empty action | partial |
| 25 | `preferences:edit_macro_show_ask_ai_bar` | Editor (`preferences:edit_macro_screen`) | CheckBoxPreference | `true` | Edit macro show ask ai bar | missing |
| 26 | `preferences:show_root` | Top level / general (`(top)`) | CheckBoxPreference | `@bool/root_enabled` | Show root | partial |
| 27 | `preferences:enable_experimental_features` | Top level / general (`(top)`) | CheckBoxPreference | `false` | Enable experimental features | missing |
| 28 | `preferences:show_what_new_popup` | Top level / general (`(top)`) | CheckBoxPreference | `true` | Show what new popup | missing |
| 29 | `preferences:hide_from_recents` | Top level / general (`(top)`) | CheckBoxPreference | `false` | Hide from recents | missing |
| 30 | `preferences:hide_ai_features` | Top level / general (`(top)`) | CheckBoxPreference | `false` | Hide ai features | missing |
| 31 | `preference:analytics_options` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Analytics options | missing |
| 32 | `preferences:disable_crash_logging` | Privacy / analytics (`preference:analytics_options`) | CheckBoxPreference | `false` | Disable crash logging | missing |
| 33 | `preferences:disable_analytics` | Privacy / analytics (`preference:analytics_options`) | CheckBoxPreference | `false` | Disable analytics | missing |
| 34 | `preference:help_cards_screen` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Help cards screen | missing |
| 35 | `preferences:restore_all_help_info_cards` | Help cards (`preference:help_cards_screen`) | Preference | `— (none in XML; code/default elsewhere)` | Restore all help info cards | missing |
| 36 | `preferences:hide_all_help_info_cards` | Help cards (`preference:help_cards_screen`) | Preference | `— (none in XML; code/default elsewhere)` | Hide all help info cards | missing |
| 37 | `preferences:edit_categories` | Top level / general (`(top)`) | Preference | `— (none in XML; code/default elsewhere)` | Edit categories | implemented |
| 38 | `preferences:edit_custom_modes` | Top level / general (`(top)`) | Preference | `— (none in XML; code/default elsewhere)` | Edit custom modes | missing |
| 39 | `preferences:spoken_langugage` | Top level / general (`(top)`) | ListPreference | `— (none in XML; code/default elsewhere)` | Spoken langugage | implemented |
| 40 | `preferences:spoke_language_output_channel` | Top level / general (`(top)`) | ListPreference | `5` | Spoke language output channel | implemented |
| 41 | `preferences:play_sound_output_channel` | Top level / general (`(top)`) | ListPreference | `5` | Play sound output channel | implemented |
| 42 | `preferences:facebook` | Top level / general (`(top)`) | Preference | `— (none in XML; code/default elsewhere)` | Facebook | missing |
| 43 | `preference:notification_options_screen` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Notification options screen | implemented |
| 44 | `preferences:show_location_services_warning` | Notifications (`preference:notification_options_screen`) | CheckBoxPreference | `true` | Show location services warning | partial |
| 45 | `preferences:notification_channels` | Notifications (`preference:notification_options_screen`) | Preference | `— (none in XML; code/default elsewhere)` | Notification channels | implemented |
| 46 | `preference:trigger_options_screen` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Trigger options screen | implemented |
| 47 | `preferences:screen_calendar_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen calendar trigger | partial |
| 48 | `preferences:calendar_trigger_update_rate` | Trigger options (`preference:trigger_options_screen > preferences:screen_calendar_trigger`) | ListPreference | `5` | Calendar trigger update rate | partial |
| 49 | `preferences:screen_activity_recognition_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen activity recognition trigger | partial |
| 50 | `preferences:activity_recognition_update_rate` | Trigger options (`preference:trigger_options_screen > preferences:screen_activity_recognition_trigger`) | ListPreference | `120` | Activity recognition update rate | partial |
| 51 | `preferences:read_screen_contents_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Read screen contents trigger | partial |
| 52 | `preferences:read_screen_contents_update_rate` | Trigger options (`preference:trigger_options_screen > preferences:read_screen_contents_trigger`) | ListPreference | `2` | Read screen contents update rate | partial |
| 53 | `preferences:dont_read_screen_contents_if_macrodroid_in_foreground` | Trigger options (`preference:trigger_options_screen > preferences:read_screen_contents_trigger`) | CheckBoxPreference | `false` | Dont read screen contents if macrodroid in foreground | partial |
| 54 | `preferences:read_screenshot_contents_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Read screenshot contents trigger | partial |
| 55 | `preferences:read_screenshot_contents_update_rate` | Trigger options (`preference:trigger_options_screen > preferences:read_screenshot_contents_trigger`) | ListPreference | `2` | Read screenshot contents update rate | partial |
| 56 | `preferences:dont_read_screenshot_contents_if_macrodroid_in_foreground` | Trigger options (`preference:trigger_options_screen > preferences:read_screenshot_contents_trigger`) | CheckBoxPreference | `false` | Dont read screenshot contents if macrodroid in foreground | partial |
| 57 | `preferences:sms_received_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Sms received trigger | partial |
| 58 | `preferences:use_inbox_incoming_sms` | Trigger options (`preference:trigger_options_screen > preferences:sms_received_trigger`) | CheckBoxPreference | `false` | Use inbox incoming sms | partial |
| 59 | `preferences:screen_widget_button` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen widget button | partial |
| 60 | `preferences:widget_button_vibrate_on_press` | Trigger options (`preference:trigger_options_screen > preferences:screen_widget_button`) | CheckBoxPreference | `false` | Widget button vibrate on press | partial |
| 61 | `preferences:screen_wifi_ssid_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen wifi ssid trigger | partial |
| 62 | `preferences:wifi_background_scan_rate` | Trigger options (`preference:trigger_options_screen > preferences:screen_wifi_ssid_trigger`) | ListPreference | `2` | Wifi background scan rate | partial |
| 63 | `preferences:screen_data_used_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen data used trigger | partial |
| 64 | `preferences:data_used_poll_minutes` | Trigger options (`preference:trigger_options_screen > preferences:screen_data_used_trigger`) | ListPreference | `15` | Data used poll minutes | partial |
| 65 | `preferences:data_used_use_alarm` | Trigger options (`preference:trigger_options_screen > preferences:screen_data_used_trigger`) | CheckBoxPreference | `true` | Data used use alarm | partial |
| 66 | `preferences:screen_cell_tower_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen cell tower trigger | partial |
| 67 | `preferences:cell_tower_update_rate` | Trigger options (`preference:trigger_options_screen > preferences:screen_cell_tower_trigger`) | ListPreference | `5` | Cell tower update rate | partial |
| 68 | `preferences:cell_tower_use_alarm` | Trigger options (`preference:trigger_options_screen > preferences:screen_cell_tower_trigger`) | CheckBoxPreference | `false` | Cell tower use alarm | partial |
| 69 | `preferences:screen_location_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen location trigger | partial |
| 70 | `preferences:location_update_rate_seconds` | Trigger options (`preference:trigger_options_screen > preferences:screen_location_trigger`) | ListPreference | `600` | Location update rate seconds | partial |
| 71 | `preferences:screen_power_button_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen power button trigger | partial |
| 72 | `preferences:power_button_toggle_timeout` | Trigger options (`preference:trigger_options_screen > preferences:screen_power_button_trigger`) | EditTextPreference | `3500` | Power button toggle timeout | partial |
| 73 | `preferences:screen_volume_button_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen volume button trigger | partial |
| 74 | `preferences:alternative_configuration` | Trigger options (`preference:trigger_options_screen > preferences:screen_volume_button_trigger`) | CheckBoxPreference | `false` | Alternative configuration | partial |
| 75 | `preferences:screen_shake_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen shake trigger | partial |
| 76 | `preferences:shake_screen_off` | Trigger options (`preference:trigger_options_screen > preferences:screen_shake_trigger`) | CheckBoxPreference | `false` | Shake screen off | partial |
| 77 | `preferences:shake_vibrate` | Trigger options (`preference:trigger_options_screen > preferences:screen_shake_trigger`) | CheckBoxPreference | `true` | Shake vibrate | partial |
| 78 | `preferences:shake_sensitivity` | Trigger options (`preference:trigger_options_screen > preferences:screen_shake_trigger`) | ListPreference | `3` | Shake sensitivity | partial |
| 79 | `preferences:shake_detect_frequency` | Trigger options (`preference:trigger_options_screen > preferences:screen_shake_trigger`) | ListPreference | `Normal` | Shake detect frequency | partial |
| 80 | `preferences:screen_flip_device_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen flip device trigger | partial |
| 81 | `preferences:flip_device_screen_off` | Trigger options (`preference:trigger_options_screen > preferences:screen_flip_device_trigger`) | CheckBoxPreference | `false` | Flip device screen off | partial |
| 82 | `preferences:flip_device_screen_vibrate` | Trigger options (`preference:trigger_options_screen > preferences:screen_flip_device_trigger`) | CheckBoxPreference | `true` | Flip device screen vibrate | partial |
| 83 | `preferences:screen_proximity_sensor_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen proximity sensor trigger | partial |
| 84 | `preferences:proximity_sensor_screen_off` | Trigger options (`preference:trigger_options_screen > preferences:screen_proximity_sensor_trigger`) | CheckBoxPreference | `false` | Proximity sensor screen off | partial |
| 85 | `preferences:screen_weather_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen weather trigger | partial |
| 86 | `preferences:weather_location_mode` | Trigger options (`preference:trigger_options_screen > preferences:screen_weather_trigger`) | ListPreference | `— (none in XML; code/default elsewhere)` | Weather location mode | partial |
| 87 | `preferences:weather_location` | Trigger options (`preference:trigger_options_screen > preferences:screen_weather_trigger`) | Preference | `false` | Weather location | partial |
| 88 | `preferences:weather_update_rate` | Trigger options (`preference:trigger_options_screen > preferences:screen_weather_trigger`) | ListPreference | `30` | Weather update rate | partial |
| 89 | `preferences:screen_sunset_sunrise_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen sunset sunrise trigger | partial |
| 90 | `preferences:sunrise_sunset_location_mode` | Trigger options (`preference:trigger_options_screen > preferences:screen_sunset_sunrise_trigger`) | ListPreference | `— (none in XML; code/default elsewhere)` | Sunrise sunset location mode | partial |
| 91 | `preferences:sunrise_sunset_location` | Trigger options (`preference:trigger_options_screen > preferences:screen_sunset_sunrise_trigger`) | Preference | `false` | Sunrise sunset location | partial |
| 92 | `preferences:app_launched_screen` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | App launched screen | partial |
| 93 | `preferences:api_22_app_launched_trigger` | Trigger options (`preference:trigger_options_screen > preferences:app_launched_screen`) | CheckBoxPreference | `false` | Api 22 app launched trigger | partial |
| 94 | `preferences:light_sensor_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Light sensor trigger | partial |
| 95 | `preferences:light_sensor_bg_update_rate` | Trigger options (`preference:trigger_options_screen > preferences:light_sensor_trigger`) | ListPreference | `0` | Light sensor bg update rate | partial |
| 96 | `preferences:media_button_v2_trigger` | Trigger options (`preference:trigger_options_screen`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Media button v2 trigger | partial |
| 97 | `preferences:media_button_pass_through_unhandled` | Trigger options (`preference:trigger_options_screen > preferences:media_button_v2_trigger`) | CheckBoxPreference | `true` | Media button pass through unhandled | partial |
| 98 | `preferences:screen_action_options` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen action options | implemented |
| 99 | `preferences:picture_quality_screen` | Action options (`preferences:screen_action_options`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Picture quality screen | partial |
| 100 | `preferences:rear_camera_resolution` | Action options (`preferences:screen_action_options > preferences:picture_quality_screen`) | ListPreference | `— (none in XML; code/default elsewhere)` | Rear camera resolution | partial |
| 101 | `preferences:front_camera_resolution` | Action options (`preferences:screen_action_options > preferences:picture_quality_screen`) | ListPreference | `— (none in XML; code/default elsewhere)` | Front camera resolution | partial |
| 102 | `preferences:screen_share_last_photo_action` | Action options (`preferences:screen_action_options`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen share last photo action | partial |
| 103 | `preferences:upload_photo_retry_period` | Action options (`preferences:screen_action_options > preferences:screen_share_last_photo_action`) | ListPreference | `5` | Upload photo retry period | partial |
| 104 | `preferences:upload_photo_notify_success` | Action options (`preferences:screen_action_options > preferences:screen_share_last_photo_action`) | CheckBoxPreference | `true` | Upload photo notify success | partial |
| 105 | `preferences:upload_photo_notify_failure` | Action options (`preferences:screen_action_options > preferences:screen_share_last_photo_action`) | CheckBoxPreference | `true` | Upload photo notify failure | partial |
| 106 | `preferences:screen_share_location_action` | Action options (`preferences:screen_action_options`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen share location action | partial |
| 107 | `preferences:share_location_retry_period` | Action options (`preferences:screen_action_options > preferences:screen_share_location_action`) | ListPreference | `5` | Share location retry period | partial |
| 108 | `preferences:share_location_notify_success` | Action options (`preferences:screen_action_options > preferences:screen_share_location_action`) | CheckBoxPreference | `true` | Share location notify success | partial |
| 109 | `preferences:share_location_notify_failure` | Action options (`preferences:screen_action_options > preferences:screen_share_location_action`) | CheckBoxPreference | `true` | Share location notify failure | partial |
| 110 | `preferences:screen_record_microphone_action` | Action options (`preferences:screen_action_options`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen record microphone action | partial |
| 111 | `preferences:hidden_microphone_recording` | Action options (`preferences:screen_action_options > preferences:screen_record_microphone_action`) | CheckBoxPreference | `false` | Hidden microphone recording | partial |
| 112 | `preferences:screen_udp_command_action` | Action options (`preferences:screen_action_options`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen udp command action | partial |
| 113 | `preferences:notify_when_failure_udp` | Action options (`preferences:screen_action_options > preferences:screen_udp_command_action`) | CheckBoxPreference | `true` | Notify when failure udp | partial |
| 114 | `preferences:screen_speak_text_action` | Action options (`preferences:screen_action_options`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen speak text action | partial |
| 115 | `preferences:texttospeech_engine` | Action options (`preferences:screen_action_options > preferences:screen_speak_text_action`) | ListPreference | `— (none in XML; code/default elsewhere)` | Texttospeech engine | partial |
| 116 | `preferences:screen_notification_action` | Action options (`preferences:screen_action_options`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen notification action | partial |
| 117 | `preferences:notification_action_prevent_android_16_grouping` | Action options (`preferences:screen_action_options > preferences:screen_notification_action`) | CheckBoxPreference | `— (none in XML; code/default elsewhere)` | Notification action prevent android 16 grouping | partial |
| 118 | `preferences:notification_action_conversation_style` | Action options (`preferences:screen_action_options > preferences:screen_notification_action`) | CheckBoxPreference | `— (none in XML; code/default elsewhere)` | Notification action conversation style | partial |
| 119 | `preferences:screen_constraint_options` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen constraint options | implemented |
| 120 | `preferences:screen_constraint_facing` | Constraint options (`preferences:screen_constraint_options`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen constraint facing | partial |
| 121 | `device_facing_constraint_screen_off` | Constraint options (`preferences:screen_constraint_options > preferences:screen_constraint_facing`) | CheckBoxPreference | `false` | Device facing constraint screen off | partial |
| 122 | `preferences:screen_email_settings` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen email settings | implemented |
| 123 | `preferences:screen_gmail_settings` | Email (`preferences:screen_email_settings`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen gmail settings | partial |
| 124 | `preferences:gmail_account` | Email (`preferences:screen_email_settings > preferences:screen_gmail_settings`) | Preference | `— (none in XML; code/default elsewhere)` | Gmail account | missing |
| 125 | `preferences:screen_smtp_settings` | Email (`preferences:screen_email_settings`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen smtp settings | implemented |
| 126 | `preferences:smtp_server_address` | Email (`preferences:screen_email_settings > preferences:screen_smtp_settings`) | EditTextSummaryPreference | `— (none in XML; code/default elsewhere)` | Smtp server address | implemented |
| 127 | `preferences:smtp_server_port` | Email (`preferences:screen_email_settings > preferences:screen_smtp_settings`) | EditTextSummaryPreference | `— (none in XML; code/default elsewhere)` | Smtp server port | implemented |
| 128 | `preferences:smtp_use_authentication` | Email (`preferences:screen_email_settings > preferences:screen_smtp_settings`) | CheckBoxPreference | `true` | Smtp use authentication | implemented |
| 129 | `preferences:smtp_username` | Email (`preferences:screen_email_settings > preferences:screen_smtp_settings`) | EditTextSummaryPreference | `— (none in XML; code/default elsewhere)` | Smtp username | implemented |
| 130 | `preferences:smtp_password` | Email (`preferences:screen_email_settings > preferences:screen_smtp_settings`) | EditTextPreference | `— (none in XML; code/default elsewhere)` | Smtp password | implemented |
| 131 | `preferences:start_tls_enabled` | Email (`preferences:screen_email_settings > preferences:screen_smtp_settings`) | CheckBoxPreference | `false` | Start tls enabled | implemented |
| 132 | `preferences:send_email_notify_success` | Email (`preferences:screen_email_settings > preferences:screen_smtp_settings`) | CheckBoxPreference | `true` | Send email notify success | partial |
| 133 | `preferences:send_email_notify_failure` | Email (`preferences:screen_email_settings > preferences:screen_smtp_settings`) | CheckBoxPreference | `true` | Send email notify failure | partial |
| 134 | `preferences:imap_pop3_servers` | Email (`preferences:screen_email_settings`) | Preference | `— (none in XML; code/default elsewhere)` | Imap pop3 servers | partial |
| 135 | `preferences:screen_template_store` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen template store | missing |
| 136 | `auto_translate_templates` | Template store (`preferences:screen_template_store`) | CheckBoxPreference | `true` | Auto translate templates | missing |
| 137 | `preferences:screen_quick_tiles` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen quick tiles | implemented |
| 138 | `preferences:show_enable_disable_quick_tile` | Quick tiles (`preferences:screen_quick_tiles`) | CheckBoxPreference | `true` | Show enable disable quick tile | implemented |
| 139 | `preferences:system_log_length` | Top level / general (`(top)`) | ListPreference | `20000` | System log length | implemented |
| 140 | `preferences:user_log_length` | Top level / general (`(top)`) | ListPreference | `20000` | User log length | implemented |
| 141 | `preferences:password_protect` | Top level / general (`(top)`) | Preference | `— (none in XML; code/default elsewhere)` | Password protect | implemented |
| 142 | `preferences:remove_helper_file` | Top level / general (`(top)`) | Preference | `— (none in XML; code/default elsewhere)` | Remove helper file | missing |
| 143 | `preferences:pebble_install_watchapp` | Top level / general (`(top)`) | Preference | `— (none in XML; code/default elsewhere)` | Pebble install watchapp | missing |
| 144 | `preferences:screen_wear_os` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen wear os | missing |
| 145 | `preferences:wear_categories` | Wear OS (`preferences:screen_wear_os`) | Preference | `— (none in XML; code/default elsewhere)` | Wear categories | missing |
| 146 | `preferences:wear_share_variables` | Wear OS (`preferences:screen_wear_os`) | CheckBoxPreference | `true` | Wear share variables | missing |
| 147 | `preferences:wear_variables` | Wear OS (`preferences:screen_wear_os`) | Preference | `— (none in XML; code/default elsewhere)` | Wear variables | missing |
| 148 | `preferences:wear_share_watch_data` | Wear OS (`preferences:screen_wear_os`) | CheckBoxPreference | `false` | Wear share watch data | missing |
| 149 | `preferences:set_langauge_33` | Top level / general (`(top)`) | Preference | `— (none in XML; code/default elsewhere)` | Set langauge 33 | implemented |
| 150 | `preferences:force_language` | Top level / general (`(top)`) | ListPreference | `— (none in XML; code/default elsewhere)` | Force language | implemented |
| 151 | `preferences:export_preferences` | Top level / general (`(top)`) | Preference | `— (none in XML; code/default elsewhere)` | Export preferences | implemented |

### 3.2 Reading the defaults
- Polling/update defaults are the most informative pattern: calendar 5 min, activity
  recognition 120 s, screen/screenshot content 2 s, Wi-Fi scan 2, data-used 15 min
  (+alarm on), cell tower 5, location 600 s, weather 30, light-sensor background 0
  (off pattern), power-button window 3500 ms, shake sensitivity 3 / rate Normal,
  log caps 20000/20000, HTTP port 8080 / timeout 10 s, upload/share retry 5.
  MDAuto should expose the subset that affects battery (location, weather, calendar,
  cell, Wi-Fi, screen-content, data-used) as global settings with these *pattern*
  defaults re-derived from its own engine costs — not copied values blindly.
- Boolean defaults skew “notify/vibrate on, screen-off work off”: a conservative
  battery/privacy posture worth mirroring in MDAuto defaults.
- Several list defaults are opaque codes (`-1`, `0`, `5`, `2`, `3`) whose entry
  arrays live in `values/arrays.xml`; meaning (e.g. audio stream 5 = notification
  stream pattern) is derivable only with the array + code, so this audit does not
  assert labels for them.

### 3.3 Satellite files (28 rows; gap totals: implemented 2, partial 5, missing 21)

Gmail (7) duplicates 3 main-file keys (screen/account/notify-success/notify-failure
overlap) and adds use-password, encrypted password, retry period. Notification-bar
(9) and overlay-drawer (12) are wholly additional surfaces. The overlay-drawer block
is a complete missing feature in MDAuto (edge-swipe macro drawer with swipe area,
direction toggles, auto-close+timeout, lock-screen, text size, background/header
colors) — distinct from the in-app navigation drawer, which MDAuto has.

| # | Key | Category (parent screen) | Type | Default in XML | Effect (pattern, own words) | MDAuto gap |
|---|---|---|---|---|---|---|
| 152 | `preferences:screen_gmail_settings` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen gmail settings | partial |
| 153 | `preferences:gmail_account` | Email (`preferences:screen_gmail_settings`) | Preference | `— (none in XML; code/default elsewhere)` | Gmail account | missing |
| 154 | `preferences:email_use_password` | Email (`preferences:screen_gmail_settings`) | CheckBoxPreference | `false` | Email use password | missing |
| 155 | `preferences:email_password` | Email (`preferences:screen_gmail_settings`) | EncryptedEditTextPreference | `— (none in XML; code/default elsewhere)` | Email password | missing |
| 156 | `preferences:send_email_retry_period` | Email (`preferences:screen_gmail_settings`) | ListPreference | `5` | Send email retry period | partial |
| 157 | `preferences:send_email_notify_success` | Email (`preferences:screen_gmail_settings`) | CheckBoxPreference | `true` | Send email notify success | partial |
| 158 | `preferences:send_email_notify_failure` | Email (`preferences:screen_gmail_settings`) | CheckBoxPreference | `true` | Send email notify failure | partial |
| 159 | `preferences:screen_notification_bar` | Top level / general (`(top)`) | PreferenceScreen | `— (none in XML; code/default elsewhere)` | Screen notification bar | partial |
| 160 | `preferences:notification_icon` | Notification bar (`preferences:screen_notification_bar`) | Preference | `— (none in XML; code/default elsewhere)` | Notification icon | implemented |
| 161 | `preferences:show_notification_current_mode` | Notification bar (`preferences:screen_notification_bar`) | CheckBoxPreference | `false` | Show notification current mode | missing |
| 162 | `preferences:notification_priority` | Notification bar (`preferences:screen_notification_bar`) | ListPreference | `2` | Notification priority | implemented |
| 163 | `preferences:notification_list_macros` | Notification bar (`preferences:screen_notification_bar`) | CheckBoxPreference | `false` | Notification list macros | missing |
| 164 | `preferences:notification_hide_on_lock_screen` | Notification bar (`preferences:screen_notification_bar`) | CheckBoxPreference | `false` | Notification hide on lock screen | missing |
| 165 | `preferences:configure_notification_button_bar` | Notification bar (`preferences:screen_notification_bar`) | Preference | `true` | Configure notification button bar | missing |
| 166 | `preferences:force_hide_icon` | Notification bar (`preferences:screen_notification_bar`) | CheckBoxPreference | `false` | Force hide icon | missing |
| 167 | `preference:oreo_hide_info` | Notification bar (`preferences:screen_notification_bar`) | Preference | `— (none in XML; code/default elsewhere)` | Oreo hide info | missing |
| 168 | `preferences:drawer_info_card` | Overlay drawer (`(top)`) | InfoCardPreference | `— (none in XML; code/default elsewhere)` | Drawer info card | missing |
| 169 | `preferences:draw_enabled` | Overlay drawer (`(top)`) | CheckBoxPreference | `false` | Draw enabled | missing |
| 170 | `preferences:drawer_swipe_area` | Overlay drawer (`(top)`) | Preference | `— (none in XML; code/default elsewhere)` | Drawer swipe area | missing |
| 171 | `preferences:swipe_horizontally_to_open` | Overlay drawer (`(top)`) | CheckBoxPreference | `true` | Swipe horizontally to open | missing |
| 172 | `preferences:swipe_up_to_open` | Overlay drawer (`(top)`) | CheckBoxPreference | `false` | Swipe up to open | missing |
| 173 | `preferences:swipe_down_to_open` | Overlay drawer (`(top)`) | CheckBoxPreference | `false` | Swipe down to open | missing |
| 174 | `preferences:drawer_auto_close` | Overlay drawer (`(top)`) | CheckBoxPreference | `false` | Drawer auto close | missing |
| 175 | `preferences:drawer_auto_close_timeout` | Overlay drawer (`(top)`) | EditTextPreference | `5` | Drawer auto close timeout | missing |
| 176 | `preferences:drawer_show_on_lock_screen` | Overlay drawer (`(top)`) | CheckBoxPreference | `true` | Drawer show on lock screen | missing |
| 177 | `preferences:drawer_text_size` | Overlay drawer (`(top)`) | ListPreference | `14` | Drawer text size | missing |
| 178 | `preferences:drawer_background_color` | Overlay drawer (`(top)`) | Preference | `— (none in XML; code/default elsewhere)` | Drawer background color | missing |
| 179 | `preferences:drawer_header_color` | Overlay drawer (`(top)`) | Preference | `— (none in XML; code/default elsewhere)` | Drawer header color | missing |

## 4. Widgets / tiles / shortcuts

- **Reference widgets:** 6 classic providers (custom, green, blue, red, yellow, bar)
  + Glance custom widget in 25 fixed sizes (1×1–5×5) + generic custom info = 29
  provider-info XML; configure activity (widget picker), pinned-widget receiver,
  update period 0 (event-driven), resizable with min-resize bounds, preview images.
  Pattern: one highly customisable widget (macro/variable/text/image/layout items)
  offered at every grid size, plus simple colour/bar button widgets.
- **MDAuto widgets:** 9 resizable types (legacy macro, button, toggle, list, slider,
  progress, text, clock, image), configure activities, per-widget prefs cleaned on
  delete, refresh alarm + interval/text-size/background/label/tap prefs, 30-min
  update on v9 types. **Gap:** no free-form custom-widget builder (item layout,
  multiple macros/variables per widget, fonts/colors per item), no fixed-size
  variants (resizable is arguably better; launcher preview/target-cell parity should
  be checked per type), no pinned-widget flow parity, colour-button variants folded
  into button widget styling.
- **Tiles:** count parity 17=17. Reference: 1 automation on/off + 16 macro slots,
  long-press activity. MDAuto: 14 macro slots + automation + terminal + legacy,
  hub binding/label/state/add-to-panel (API 33+), long-press opens hub, confirm/
  toast/vibrate/label-prefix prefs. **Gap:** 2 fewer macro slots; tile icon choice
  per slot and subtitle/state text parity not verified.
- **Shortcuts:** 3 static both sides (reference: macro list/add macro/terminal —
  note terminal shortcut here is from the merged-tree edit, treat with caution;
  MDAuto: macros/terminal/dashboard) + MDAuto dynamic favourites/pinned per macro.
  Reference also declares Assistant capabilities (run-macro query patterns) and a
  share target in `shortcuts.xml`; MDAuto has share/process-text activities but no
  Assistant capability declaration. **Gap:** Assistant/AppFunctions surface missing.

## 5. Languages / locales / string counts

- **Reference:** 36 official locales (`locales_config.xml`, incl. en-US/en-GB and
  legacy `in`/`iw` codes alongside `id`/`he` folders), 166 `values*` dirs (locales +
  size/night/version/library variants — folder count overstates languages), base
  8,087 strings, major locales ~7,131–7,270 (≈88–90% coverage, remainder falls back
  to English), fa 7,132 with full RTL (`supportsRtl`, `values-ldrtl`), Wear keyword
  assets for 35 languages, in-app translations screen, force-language setting +
  per-app language (API 33) entry.
- **MDAuto:** 36 bundled locales, 38 `values*` dirs, **6,526 keys in every locale**
  (100% key coverage, dictionary-based for 34 locales, needs native review), fa/en
  deepest, RTL for fa/ar/ur/he, language picker + force-language equivalent,
  fallback-language pref. **Gaps:** (1) absolute key depth 6,526 vs 8,087 base —
  but bases aren't comparable (different feature text; MDAuto help/templates live in
  assets); the real gap is untranslated *surfaces*: v8/v9 screens use fa/en literals
  with English fallback for other locales, so effective coverage < key coverage.
  (2) No translations-contribution screen, no Wear keywords (no Wear), plurals/
  arrays depth not audited here (reference scan: 18 plurals + 111 arrays in base).
  (3) Locale list parity is exact in count; check `in` vs `id` and zh variants
  resolve identically on device.

## 6. Libraries identified (reference) vs MDAuto

Version derivability is poor by design of the decompile: R8 obfuscation (15,959 root
smali files), no Gradle metadata, most library classes renamed/inlined. Only
manifest meta-data gave a hard version (Pangle ads 8.4.0.5 — excluded anyway).
Everything else below is **family identified, version not derivable** from res/smali
inventory; MDAuto versions are exact from `libs/*.jar` filenames. Do not claim
“same version” parity for any reference library.

| Family (reference evidence) | Role pattern | MDAuto status |
|---|---|---|
| AndroidX Compose (837) + Material3, AppCompat (111), Navigation, Preference, DrawerLayout, Coordinator/CardView/ConstraintLayout, ViewPager2, SwipeRefresh, SlidingPane, Transition, Window, Browser/custom-tabs, WebKit, Emoji2, Credentials, AppSearch, JavaScriptEngine, Car/App (271), CameraX (153), Glance (45), DataStore, AppFunctions (51) | UI/platform layer | **Partial:** core/activity/fragment/recyclerview/lifecycle/room/work/savedstate/sqlite/startup/tracing/exif/annotation/collection/customview/vectordrawable/drawerlayout/emoji2/appcompat jars present (appcompat 1.6.1, core 1.12.0, fragment 1.6.2, recyclerview 1.3.2, lifecycle 2.6.2, room 2.6.1, work 2.9.0, activity 1.8.2) but UI is framework-view code; **missing** Compose/M3/Navigation/Preference/Glance/CameraX/Car/DataStore/AppFunctions as wired UI (deliberate: manual aapt2 pipeline, see V8/V9 notes) |
| AndroidX media3 (116), Palette, Biometric (+ skomlach biometric-compat 389) | media/image/auth | **Implemented:** media3 1.4.1 (8 modules), palette 1.0.0, biometric 1.1.0 |
| Glide (33 + webp module) / Picasso (78) / Fresco-imagepipeline / Landscapist pattern | image loading | **Implemented:** Glide 4.16.0 (+gif/disklru); Picasso/Fresco missing-duplicate |
| OkHttp3 (325) / Retrofit2 (2 visible) / Cronet-chromium (239) | network | **Implemented:** OkHttp 4.12.0 + Okio 3.6.0; Retrofit/Cronet missing-duplicate |
| Gson (219) / Jackson (3) / kotlinx-serialization (6) | JSON | **Implemented:** Gson 2.10.1; others missing-duplicate |
| Rhino Mozilla JS (402) + faendir wrapper / QuickJS native / Zipline pattern / BeanShell bsh (19) / EvalEx pattern | scripting | **Implemented:** Rhino 1.7.15; QuickJS/BeanShell missing (JS covered; Java-code action is own) |
| ZXing (291) / JourneyApps scanner (8) | barcode | **Implemented:** zxing-core 3.5.3 + own scan activity |
| JavaMail javax/sun mail (375) + maildroidx pattern | email | **Implemented:** android-mail+activation 1.6.7 |
| MPAndroidChart (mikephil) | charts | **Implemented:** 3.1.0 |
| jsoup (5 visible) | HTML | **Implemented:** 1.18.1 |
| osmdroid (16) | maps | **Implemented:** 6.1.18 |
| Markwon (27), Sora editor (rosemoe 63 + tm4e 25), HTextView (39), FlexibleAdapter (25), MaterialDialogs (afollestad), Cropper canhub (34), AppIntro pattern (agency), Lottie pattern | UI extras | **Missing/partial:** own dialogs/lists/crop/code-edit surfaces; no markdown renderer, syntax-highlight editor, or Lottie animation parity |
| libsu RootService (topjohnwu), Shizuku (moe/rikka), RootTools/Stericson, Splitties (6) | privileged | **Partial:** root/Shizuku shell actions own-implemented; no libsu/Shizuku API jars |
| AltBeacon (15), Locale/Tasker plugin host twofortyfouram (111), Pebble, Samsung/Huawei vendor, WireGuard pattern | integrations | **Missing:** beacon/plugin-host/Wear/vendor integrations (plugin host is the notable functional gap) |
| NanoHTTPD fi.iki.elonen (1), EventBus greenrobot (3), RxJava reactivex (5), Dagger (9), Guava google/common (1,952), Protobuf (462), Tink crypto (1,907), libphonenumber i18n (67), SnakeYAML (12), ThreeTen (4) + desugar j$ (159), commons-* apache (74), SLF4J (1) | plumbing | **Partial/missing-duplicate:** own HTTP server, framework SQLite, BC crypto 1.78.1, Guava 32.1.2-android actually present in MDAuto libs, commons-net/text/lang3/collections/logging present; DI/Rx/EventBus/Protobuf/Tink absent by design |
| OpenCV (14 + native), TensorFlow Lite (2), ML Kit (592) + translate native 16 MB, local LLM/LiteRT, AICore | ML/vision | **Missing/deliberate:** Tesseract data (eng+fas) + ZXing cover OCR/barcode; no on-device ML/LLM/translation models (size/proprietary) |
| Firebase (1,506) + Firestore (341) + Play services gms (bulk of com/google 29,089), Billing (91), licensing/piracy-checker (71) | Google/proprietary | **Missing-deliberate:** no Firebase/Play/billing/licence checks |
| Ads/analytics: Bytedance/Pangle 8.4.0.5 (3,990), InMobi (1,783), AppMetrica (2,283), Yandex, Facebook ads, TikTok, OMID, monetization, CrashGuard native | ads/telemetry | **Missing-deliberate:** none; own crash reporter instead |
| Kotlin stdlib/coroutines (22+11 visible, mostly obfuscated) | language runtime | **Implemented:** kotlin-stdlib 1.8.21, coroutines 1.7.3 |
| MDAuto-only additions (no reference family) | — | PDFBox-Android 2.0.27.0, JSch 0.2.21, Commons Net 3.11.1, Paho MQTT 1.2.5, OpenCSV 5.9, usb-serial 3.7.3, Bouncy Castle 1.78.1 — keep, they power real actions |

**Library gap count (families above, 18 rows): implemented 7, partial 5,
missing-duplicate/deliberate 4, missing-functional 2** (UI-extras row:
markdown/syntax-editor/Lottie; integrations row: plugin host/beacon/Wear).
Native: reference ships 22 arm64 `.so` (ads/ML/image/QuickJS/datastore/graphics);
MDAuto ships only Termux — every native-backed reference feature needs a Java/own
equivalent or an explicit exclusion, which is the current posture.

## 7. Gap summary vs current MDAuto (counts)

| Surface | Implemented | Partial | Missing | Notes |
|---|---:|---:|---:|---|
| Main settings keys (151) | 29 | 89 | 33 | §3.1 per-key |
| Satellite settings rows (28) | 2 | 5 | 21 | overlay drawer = largest block |
| Drawer entries (33 ref items) | ~17 equivalent | ~6 elsewhere/different surface | ~10 | store/AI/forum/videos/upgrade/Wear-adjacent |
| Bottom tabs / dashboard / editor sections | 3/3 patterns | dashboard edit-grid, editor drag/pinning | — | arrangement parity |
| Widgets | 9 types | custom-builder, pinned flow | fixed-size variants (by design) | §4 |
| Tiles | 17/17 count | icon/subtitle parity | 2 macro slots | §4 |
| Shortcuts | 3 static + dynamic/pinned | share target | Assistant capabilities | §4 |
| Fonts | 5 families + picker + user font | per-item font choice | display-font library breadth | §2 |
| Themes/colors | light/dark/system + 8 accents | light completeness | AMOLED, 6 surface styles, dynamic color, map dark | §2 |
| Languages | 36 locales, 6,526 keys each | fa/en-literal screens, native review | translations screen, Wear keywords | §5 |
| Library families (18 rows) | 7 | 5 | 6 (4 deliberate/duplicate) | §6 |

## 8. Top gaps for v11 (priority order)

1. **Global trigger/action option settings** — the partial block in §3.1: expose
   battery-relevant poll rates/toggles (location, weather, calendar, cell, Wi-Fi,
   screen/screenshot content, data-used, shake/flip/proximity screen-off, media-button
   passthrough, camera resolution, upload/share retry+notify, TTS engine) as real
   global settings wired into MonitorService, with own defaults. This is the single
   largest settings-parity win and directly affects battery behaviour.
2. **Overlay edge drawer** (12 satellite keys): swipe-area macro drawer with
   direction/auto-close/lock-screen/text-size/colors — a whole missing surface,
   distinct from the nav drawer. Needs overlay + accessibility/gesture design and
   careful battery/accidental-open handling.
3. **Per-surface UI styles + AMOLED + dynamic color**: 6 style lists + AMOLED +
   map-dark in reference; MDAuto has theme+accent only. Implement as palette/style
   variants in code (tile/list/category/switch/editor/block-list density & tonality),
   true-black palette, optional wallpaper dynamic accent.
4. **Free-form scenes + custom widget builder**: reference scene/widget systems are
   item-layout builders; MDAuto scenes are single-card and widgets are fixed types.
   Shared item model (button/text/image/variable/slider, position/size/font/color)
   would close both.
5. **Notification-bar options** (9 satellite keys): persistent notification icon,
   priority, mode display, macro list, lock-screen hide, button-bar configuration —
   partially covered by notification prefs; button bar is missing.
6. **Localisation depth of v8/v9/v10 screens**: move fa/en literals to string
   resources so 36-locale key parity becomes real coverage; native review for
   fa-adjacent locales first (ar/ur), then tr/ru/de/es/fr/zh.
7. **Font library breadth**: add OFL display/serif/condensed/handwriting families
   with Arabic-script coverage where possible + per-scene/widget/floating-text font
   choice; do not chase 201 files.
8. **Plugin host + Assistant/AppFunctions**: Locale/Tasker-style plugin host and
   Assistant run-macro capability are functional integration gaps; Wear OS, template
   store account/comments, AI builder, remote-control UI, modes manager, cell-tower/
   geofence/stopwatch managers are missing surfaces to schedule explicitly or
   declare out of scope.
9. **Editor/dashboard polish parity**: drag-reorder everywhere, picker favourites
   pinning, dashboard edit-mode tile arrangement, per-item full-screen code/HTTP
   editors with syntax highlighting (Sora-pattern, own implementation).
10. **Deliberately not gaps** (keep excluded, document in release notes): ads,
    analytics/crash telemetry, Firebase/Play services, billing/licence checks,
    ML Kit/local-LLM models, vendor SDKs, upgrade/store commercial surfaces,
    help-card restore/hide (help center instead), what's-new popup (changelog
    instead), experimental-features flag (ship or don't), hide-AI-features (no AI
    surface to hide).

## 9. Evidence & reproducibility

- Preference tables: direct XML parse of the 4 `res/xml/preference*.xml` files
  (row counts 151/7/9/12; types/defaults/parents as printed).
- Navigation/drawer/shortcuts/locales: `res/navigation/mobile_navigation.xml`,
  `res/menu/drawer_view.xml` (33 items), `res/xml/shortcuts.xml`,
  `res/xml/locales_config.xml` (36 locales) read directly.
- Component/layout/drawable/style/color/string counts: filesystem + XML counts over
  both trees as tabled in §0; MDAuto drawer/tab structure verified in
  `MainActivity.java` (`buildBottomTabs`, `refreshDrawer` = 29 rows), theme/accent in
  `SettingsExtras.java`, registry in `V9Screens.PREFS_TABLE` (151 rows re-counted).
- Libraries: smali top/second-level package census (70,405 files) + manifest
  meta-data; MDAuto jars from `libs/` filenames (93 jars). Versions for
  reference libraries are stated only where meta-data proved them (Pangle 8.4.0.5);
  all other reference versions are **not derivable** and were not guessed.
- Not verified: on-device behaviour of either app, entry-array labels for coded
  list defaults, code-only defaults (`—` rows), tile icon/subtitle parity, picker
  favourites pinning. These need device/array+code passes before v11 implementation.
