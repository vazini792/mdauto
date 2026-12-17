# MDAuto v13 — UI overlap fix + remaining gaps

Version 13.0 (versionCode 17), package `com.mdauto`, minSdk 24, targetSdk 28.
Installs over v12 preserving data (same signing certificate, verified by
digest comparison). **Not yet tested on a real device.**

Download (plain text):
https://pixeldrain.com/u/XGkRw1WC

APK: 177,297,799 bytes, SHA-256
`e993bfdad702c8a45eb2b79617dbc187b563dfb4ee8145a7f72559f3da7032ec`
(Pixeldrain returned identical size and hash.)

Size breakdown (compressed, by zip contents; no artificial size):
- Termux bootstraps (4 architectures): 113,765,818
- Resources (incl. resources.arsc 38,552,400): 41,086,413
- Dex (6 files): 13,557,487
- Assets other: 3,330,948; fonts 2,590,235; tessdata 2,295,955
- Native libs 33,324; META-INF 176,405; other 12,935

Verification: aapt2 badging (com.mdauto, 17/13.0, min 24, target 28);
apksigner verify OK (v2+v3), certificate digest identical to v12;
zipalign -c -p 4 OK; defined dex classes 23,497 (v12: 23,485, +12);
referenced AndroidX classes 6,192, missing 0.

## UI root causes and principled fix

1. Platform `Button` minimums (88×48dp) were never reset, so rows of
   4–5 buttons needed 376–480dp inside 256–347dp card interiors and the
   last buttons (Delete/Remove) collapsed invisible.
2. Fixed columns/sizes everywhere, no ellipsizing.
3. V12 scene canvas double-counted density (`scale()` already returns
   px-per-dp; three sites multiplied by density again) making scene
   items 2–3.5× too large.

New shared helper `Ui.java`:
- `fixButton`: minWidth/minimumWidth 0, minHeight 48dp, allCaps off,
  single-line + end ellipsize. Applied to **every** `new Button(...)`
  outside Ui.java (grep-verified; sole exception is the V12 scene-item
  button, which resets minimums manually to keep multiline scene text).
- `Ui.ButtonBar`: drop-in wrapping row — 3 buttons/row below 400dp
  screen width, 4/row at 400dp+, each 0dp+weight 1, 48dp tall, 3dp
  margins, spacer-completed last row. 32 rows converted directly plus
  `V8Screens.rowOf` (inherited by V9) and loop-built chip/choice rows.
- `Ui.Flow`: wrapping fixed-size cells (accent swatches, ANSI dots).
- `columnsFor(minCellDp)`, `dashboardColumns` (2 <600dp, 3 at
  600–839, 4 at 840+, user setting clamped to ≥~120dp tiles),
  `cappedHeight`/`cappedWidth` for dialogs, RTL direction for
  fa/ar/ur/he/iw, ellipsize helpers.

Per reported screen:
- Macro editor action card (Edit/↑/↓/Copy/Remove), macro list
  (Run/Edit/Copy/Delete), block editor (5), constraint rows (4),
  trigger rows: ButtonBar wrapping; Delete/Remove always visible.
- ConfigDialog: button bar wraps (Test/Change type/Cancel/OK); body
  height min(420dp, 55% window); RTL for all RTL locales; title/
  preview/slider labels ellipsized.
- Sounds: preview is a true 48×48 icon button, name ellipsized; main
  settings sound grid margins restored, weighted 48dp buttons.
- Dashboard: width-based columns, spacer-completed last row, tile
  labels max 2 lines ellipsized; home links 2×2 on phones.
- Scenes: density double-count fixed at all 3 sites; item text scaled
  by canvas scale clamped 0.8–1.3×; scene width ≤ min(92% screen,
  560dp), height ≤92% screen; editor canvas clamped; V9 overlay >3
  buttons vertical in a capped ScrollView; V9/V12 scene list/editor
  rows wrap.
- Settings/drawer/hub: accent swatches wrap (Flow); drawer width
  min(300dp, 85% screen), row labels weighted+ellipsized; TerminalHub
  below 600dp uses a 56dp icon rail (content ≥264dp even at 320dp;
  304dp at 360dp), full 168dp drawer kept ≥600dp; theme ANSI dots
  wrap; host texts ellipsized; icon grid min-cell 72dp (3–6 cols),
  wallpaper 110dp (2–4 cols); prefRow value ≤40% width ellipsized;
  choice rows weighted chips; fixed dialog heights capped by window
  fraction; raw px → dp (Extras, V5 drawer, V8Map, CrashApp, V4);
  bottom-tab labels single-line ellipsized; icon buttons 48dp;
  smallButton RTL margin bug fixed.

Width table (card interior ≈ screen − 64dp padding/margins):

| Screen | Interior | Buttons/row | Button width | Hub content | Dash cols |
|---|---|---|---|---|---|
| 320dp | 256dp | 3 | ≈79dp | 264dp (56 rail) | 2 |
| 360dp | 296dp | 3 | ≈93dp | 304dp | 2 |
| 411dp | 347dp | 4 | ≈81dp | 355dp | 2 |
| 600dp | 536dp | 4 | ≈128dp | 432dp (168 drawer) | 3 |

Swatches per row: 5/6/7/10; ANSI dots: 12/13/15/23 (wrap);
icon cols: 4/4/5/6; wallpaper cols: 2/2/3/4.

## Gaps implemented

- Toggle encoding: `tog()` now encodes off as `"off"` (was `""`), so
  default-on extras can be explicitly turned off.
- Importer defensive: zip/gzip magic sniffing, double-encoded JSON,
  Base64 zip/gzip, recursive container search (depth ≤4, cycle-safe),
  map-form macros/variables, GUID alias keys + duplicate-GUID dedupe,
  all unrecognized top-level sections reported, secure flag in
  map-form variables, details capped at 200, input capped, pending
  scenes instance-scoped, own-format per-macro try/catch, import runs
  off the UI thread, file import reads raw bytes (≤64MB).
- Wear hardening: socket timeouts (10s auth / 180s idle), 4096-char
  line cap, max 8 clients, EVENT rate limit (200ms min, 60/min),
  constant-time token compare, dead-writer pruning, clients closed on
  destroy, Bluetooth retry with backoff, token-rotate UI, watch
  battery event stored. Still phone-side only (see remainders).
- Trigger extras (generic, in Engine): x_match (contains/exact/
  regex), x_regex, x_ignore_case (incl. explicit off), x_exclude_apps,
  x_selected_apps, x_apps+x_exclude, x_cooldown, x_save_var.
- Constraint extras intercepts: clipboard_match, notification_present
  (title/message/match modes/exclude/ignore-ongoing), foreground_app
  (apps/by-package/exclude/accessibility mechanism), calendar_busy
  (calendar/detail/availability/ignore-all-day/look-ahead),
  hotspot_on (client-count estimate), speaking (engine/language),
  floating_text_showing / floating_button_showing / overlay_showing
  (identifier/drawer type), usb_tethering_on (interface),
  ambient_display_on (setting), keyboard_showing (app filter),
  android_auto_connected (mode), wear_connected (watch battery).
- Action extras intercepts: floating_text (size/colours/position/
  font/alpha/duration), scene_dialog (width/height %/dim/cancelable/
  background/font/timeout+var), wifi/bluetooth toggle (mechanism
  root/Shizuku/ADB/panel, wait-for-state), set_hotspot (wifi-first,
  mechanism, band), disable_app/clear_app_data_privileged (multi-app,
  label resolution, cache-first), restore_notifications (app filter,
  max age), cancel/terminate (wait, by-name, exclude-current),
  pin_unlock (wake-first, swipe delay; per-digit pacing still
  accessibility-side), mcp_respond (content type/error vars),
  samsung_routine (UUID/mode annotations; execution OEM-controlled),
  launch_shortcut (app/name/wait), wear_send (title/mode/vibrate/
  timeout/save-reply).
- Settings quick wins: flip screen-off+vibrate, proximity
  screen-off, weather manual location, sunrise/sunset manual
  location, screenshot poll rate honoured (min 2s guard), Wi-Fi scan
  polling at configured rate (publishes {wifi_networks}), cell/data
  alarm wake flags, dont-read-screen/screenshot while MDAuto
  foreground, widget vibrate, HTTP GET /logs gated by
  v12_http_allow_logs, location-off warning notification, editor
  long-press-to-configure, new-macro empty trigger/action, show_root
  picker filter, magic brackets []/[[]] forms, scene font setting.
- Deprecated keys hidden rather than faked: v12_email_use_password
  (Gmail password satellite), v12_hidden_mic_recording.

Counts (honest grep measurement): distinct `x_…` extra keys defined
150; referenced outside V12Config: 35 → **96**. (Audit baseline
"38/249 executed" counted per-item fields, a different denominator.)
V12 settings: 76 keys defined; literal references outside
V12Settings plus accessor consumption now cover the implemented list
above; audit baseline was ~40/75 dead — roughly 18 previously-dead
keys were wired this release, 2 hidden as deprecated. Capability
estimate moves from ~376/71/4 toward ~385 complete (extras plumbing),
not re-audited item-by-item.

## Honest remainders

- Real Wear OS Data Layer / watch APK / Play Services sync cannot
  live inside this phone APK; phone-side channel only.
- 4 capability types remain modern-Android-infeasible.
- Gmail password satellite and hidden microphone recording: not
  implemented; their settings are now hidden.
- Exact full-backup import still needs a real MacroDroid full-backup
  sample from the user to verify.
- PIN digit delay is not true per-digit pacing; Samsung routine
  execution is OEM-controlled; Wi-Fi SSID connect / Bluetooth device
  selection remain system-restricted; hotspot client count is an
  ARP-based estimate.

## Retest checklist (per screen)

1. Install over v12 — data, macros, terminal home preserved.
2. First launch, no crash.
3. Macro editor: Edit/↑/↓/Copy/Remove all visible/tappable (narrow
   width, large font scale, Persian RTL).
4. Macro list Run/Edit/Copy/Delete; block editor; constraint and
   trigger rows.
5. ConfigDialog Test/Change type/Cancel/OK on a small screen.
6. Sounds list preview buttons; settings sound grid.
7. Dashboard tiles + home links (2×2 on phone).
8. V9/V12 scenes: list rows, canvas item size/touch accuracy,
   overlay buttons.
9. Settings: accent swatches wrap, chips/choice rows even.
10. Drawer width and long labels.
11. TerminalHub icon rail on phone; terminal still opens and runs
    commands; themes ANSI dots wrap.
12. Import: backup zip/gzip/double-encoded JSON if available.
13. Wear channel connect + token rotation if used.
