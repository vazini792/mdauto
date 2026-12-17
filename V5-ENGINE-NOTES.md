# MDAuto v5 — Engine batch notes (subagent A)

Scope done: engine features only. New file `src/com/mdauto/V5.java`
(~4,700 lines, original code) + minimal hooks in `Macro.java`,
`Engine.java`, `MonitorService.java`, `AndroidManifest.xml`, plus two new
resource files `res/xml/accessibility_watcher_config.xml` and
`res/xml/device_admin_v5_policies.xml` (new files only; no `res/values*`,
templates, importer, or FEATURES.md touched).

Compile check (not a full build, coordinator builds the APK):
`javac -source 8 -target 8` over all `src`+`gen` against android-35
`android.jar` — clean. `aapt2 compile`+`link` of `res`+manifest into
`/tmp` — clean. `build.sh` was **not** run (it would overwrite
`build/`/deliverable while other agents work). Manifest version bumped
to versionCode 5 / versionName 5.0.

## New ID counts

| Kind | v4 | new in v5 | total |
|---|---|---|---|
| Triggers | 86 | **60** | 146 |
| Actions | 126 | **66** | 192 |
| Constraints | 78 | **43** | 121 |

IDs live in `V5.TRIGGER_IDS / ACTION_IDS / CONSTRAINT_IDS`;
`Macro.TRIGGERS/ACTIONS/CONSTRAINTS` append them via a `concat` helper.
English labels + param hints are served from `V5.label/hint/actionHints`
(hooked at the top of the `Macro.*Label/*Hint` functions). Persian labels
and picker categories for the UI layer: `V5.labelFa(kind, id)` and
`V5.category(kind, id)` (kind 0/1/2; category keys match the existing
`cat_*` picker groups: manual_time, device_battery, connectivity,
phone_messages, apps_notifications, sensors, location_calendar, system,
screen_ui, display_sound, apps_web, terminal_code, device_settings,
files_data, variables_logic, media, macro_control). MainActivity's fa
label switches and `categoryFor` were **not** edited (other agent owns
UI) — until wired, fa UI shows the English label and category "Other"
for v5 ids; wiring is a two-line fallback to `V5.labelFa/V5.category`.

## New triggers (60)

app_initialized, automation_toggled, macro_enabled_changed,
data_sms_received, sms_sent, notification_removed,
notification_button_pressed, toast_shown, activity_launched,
app_enabled_changed, ble_beacon_seen, fold_angle_changed,
signal_changed, roaming_changed, cell_type_changed, cell_tower_changed,
network_transport_changed, ip_address_changed, hotspot_changed,
usb_tethering_changed, failed_unlock, screen_content, ui_clicked,
camera_in_use_changed, mic_in_use_changed, music_playing_changed,
media_track_changed, media_button_pressed, volume_button_pressed,
volume_long_press, assistant_activated, keyboard_changed, swipe_gesture,
drawer_changed, scene_event, share_received, link_opened,
process_text_received, mqtt_message, email_received,
home_assistant_state_changed, spotify_playback_changed,
android_auto_changed, activity_recognition_changed, sleep_detected,
weather_changed, auto_sync_changed, daydream_changed,
work_profile_changed, system_setting_changed, logcat_match,
mode_changed, data_usage_threshold, sim_changed,
accessibility_state_changed, shizuku_changed, mcp_request, wear_event,
run_command_received, calendar_event_ended.

Watchers are diff-managed in `V5.refresh(ctx)` (called from
MonitorService onCreate/onStartCommand) and `V5.poll(ctx)` (5 s poll
loop): MQTT subscriptions, MCP HTTP server, logcat process, BLE scan,
own media session, swipe-edge overlays, Settings content observers,
data-SMS receivers, accel/hinge sensors only exist while an enabled
macro needs them. Custom param matching in `V5.triggerMatches`
(hooked into `Engine.textMatches`).

## New actions (66)

voice_search, send_data_sms, answer_call, reject_call, clear_call_log,
enable_trigger, disable_trigger, set_airplane_mode, set_mobile_data,
set_gps_mode, set_nfc, set_hotspot, set_bluetooth_tethering,
set_usb_tethering, force_rotation, ambient_display_set, dark_theme_set,
immersive_mode, press_system_button, capture_next_tap, block_touches,
ocr_image, screenshot_ocr, replace_selected_text, animation_overlay,
app_drawer_overlay, disable_app, launch_shortcut, upload_file, read_qr,
pin_unlock, reboot_device, battery_saver_set, car_mode_set,
daydream_start, set_keyboard, set_language, set_assistant,
display_density_set, font_scale_set, invert_colors_set,
secure_setting_write, accessibility_service_toggle, app_setting,
persistent_notification, java_code, mcp_respond, ai_text, create_chart,
mutex_lock, mutex_unlock, samsung_routine, wear_send, disable_camera,
drawer_show, scene_show, edge_light, camera_circle, set_mode,
speak_tracked, gesture_swipe, ui_scroll, notification_reply,
clear_app_data_privileged, force_stop_app, volume_stream.

Privileged ladder (`V5.privileged`): root `su` → Shizuku `rish` → plain
shell (works when WRITE_SECURE_SETTINGS was ADB-granted). Every
privileged action reports which path worked or exactly what access is
missing; nothing silently pretends.

## New constraints (43)

logic, cell_tower_match, geofence_state, launcher_foreground,
light_level, proximity_state, sensor_value, device_orientation_is,
fold_angle_is, camera_in_use, mic_in_use, clipboard_match,
notification_present, ambient_display_on, keyboard_showing,
android_auto_connected, work_profile_on, usb_device_connected,
usb_tethering_on, hotspot_on, data_used_amount, stopwatch_state,
last_run_age, invocation_is, mode_active, overlay_showing,
tile_state_is, speaking, is_rooted, adb_hacked, shizuku_state,
home_assistant_state_is, mqtt_topic_value_is, wear_connected,
signal_level, network_transport_is, sim_ready, activity_is, weather_is,
automation_enabled, trigger_enabled, macro_running, category_enabled.

`logic` is a real AND/OR/NOT tree with parentheses over
`constraintId[:param]` leaves (new `Engine.evalConstraint` hook; logic
cannot nest into itself). Engine hooks also: global automation on/off
gate in fire/fireText (manual run still works), per-trigger/per-macro
trigger disabling, running-macro tracking, last-invocation tracking.

## Catalog rows now implemented (FEATURES.md planned/special)

Triggers — all planned/special rows except screenshot-content trigger:
initialised/automation/macro-enabled, data SMS, SMS sent, notification
button (heuristic, below), toast, specific activity, app
enabled/disabled, BLE beacon, fold angle, signal/roaming/cell
type/cell tower, transport/IP change, hotspot, USB tethering, failed
unlock, screen content, UI clicked, camera/mic in use, music/track,
media button, volume press/long-press, assistant (partial), keyboard,
swipe, drawer, scene event, share text/file, link opened, process
text, MQTT message, email (heuristic), Home Assistant state, Spotify,
Android Auto (car-mode proxy), Wear (intent only), activity
recognition (heuristic), sleep (heuristic), weather (Open-Meteo, no
key), auto-sync, daydream, work profile, system setting changed,
logcat + system log (same mechanism), mode enter/exit, data usage
threshold, SIM changed, accessibility state, Shizuku stopped/state,
MCP request. Plus: notification removed, calendar event ended
(completes the v2 calendar row), run-command intent (system row).
Note: "outgoing call started" was already covered by existing
`call_outgoing`; no duplicate added.

Actions — voice search, data SMS, answer/reject call, clear call log,
disable/enable trigger, airplane/mobile-data/GPS/NFC/hotspot/BT+USB
tethering (privileged ladder; local-only hotspot is public API), force
rotation, ambient display, dark theme, immersive, press
back/home/recents, capture next tap, block touches (auto-off timeout),
OCR + screenshot OCR (needs tesseract in terminal), replace selected
text, animation overlay, app drawer overlay, disable app, launch
shortcut (own shortcuts), upload file/photo, read QR (scanner app or
pyzbar), PIN unlock (accessibility), reboot, battery saver, car mode,
daydream start, keyboard, language (per-app Android 13+; system
attempt privileged), assistant, display density, font scale, invert
colours, secure/system setting write, accessibility toggle, app
settings toggle + persistent notification text, Java code (terminal
JDK), MCP response, AI text (query/rewrite/summarise/proofread/
translate via user-supplied OpenAI-compatible endpoint+key), chart
(bar/line/pie PNG), mutex lock/unlock, Samsung Routines (best-effort
intent), Wear send (intent), disable camera (device admin), drawer/
scene/edge-light/camera-circle overlays, set mode, tracked TTS,
gesture swipe/tap, UI scroll, notification reply, clear app data +
force-stop (privileged), per-stream volume.

Constraints — every planned/special constraint row: hotspot, logic,
cell tower, geofence, launcher foreground, light, proximity, generic
sensor, orientation/face, fold angle, camera/mic in use, clipboard,
notification present, ambient display, keyboard showing, Android
Auto, work profile, USB device/tethering, data used, stopwatch,
last run time, invocation method, mode, floating/drawer/scene/
edge-light/camera-circle showing, quick tile state, speaking,
rooted/ADB-hacked/Shizuku, Home Assistant state, MQTT topic value,
Wear watch connected (Bluetooth heuristic).

System rows: run-command intent (token-gated, custom permission
`com.mdauto.permission.RUN_COMMAND`) done; ADB-granted helper partially
(secure_setting_write + adb_hacked constraint + clear error text; no
dedicated UI). Terminal shared-storage row not touched (not engine).

## Permissions / access needed (new)

Manifest: ANSWER_PHONE_CALLS, WRITE_CALL_LOG, READ_LOGS (protected,
ADB/Shizuku/root grant), WRITE_SECURE_SETTINGS (protected, ADB grant),
custom RUN_COMMAND permission. (BLUETOOTH_SCAN etc. already declared.)

User-granted access, per feature:
- **MDAuto watcher accessibility** (new second service,
  `V5$WatcherAccessibilityService`): toast, activity launched, UI
  clicked, notification button, screen content, keyboard, volume
  keys, gestures, scroll, replace selected text, PIN unlock,
  screenshot OCR. Enable via Settings > Accessibility. The existing
  main service is unchanged.
- **MDAuto device-admin watcher** (`V5$AdminReceiver`, watch-login +
  disable-camera + force-lock policies): failed unlock, disable
  camera. `app_setting open=admin` opens the enrolment screen.
- Notification access (existing listener): notification removed,
  email heuristic, music/track (media sessions), notification
  present/reply.
- Usage access: launcher foreground, data usage (trigger+constraint).
- Overlay: swipe edges, drawer/scene/app-drawer/animation/edge/
  circle/block-touches/capture-tap/force-rotation.
- Location: BLE scan, cell tower. Bluetooth scan/connect: beacon,
  wear-connected. Calendar: event ended. SMS read: sms_sent.
- Root / Shizuku (`rish` exported) / ADB grant: airplane, mobile
  data, GPS mode, NFC, tethering, hotspot (real), disable app, clear
  data, force-stop, reboot, density, secure settings, accessibility
  toggle, logcat (full), system locale/assistant/keyboard silent
  switches, ambient/dark/invert/battery-saver on locked-down OEMs.
- Terminal packages (user installs via pkg/pip): tesseract (OCR),
  openjdk (Java action), python+pyzbar+pillow (QR from image).

## Honest limits / partials

- notification_button_pressed: heuristic — accessibility click events
  from SystemUI with button text; not a true interception of other
  apps' notification actions.
- assistant_activated: ACTION_ASSIST activity only; no
  VoiceInteractionService/digital-assistant role implementation, so
  it only fires where the OEM offers MDAuto as assistant. set_assistant
  can request the role / write the secure setting privileged.
- email_received: mail-app notification heuristic (known mail
  packages), not a mailbox API.
- activity_recognition / sleep_detected: accelerometer-variance and
  still+screen-off heuristics; no Play-services Activity/Sleep APIs
  (no Play services dependency in the app).
- android_auto_*: car-mode (UiMode) proxy, not the Android Auto
  projection state.
- wear_*: intent bridge (`com.mdauto.WEAR_EVENT` in,
  `com.mdauto.WEAR_NOTIFY` out) + Bluetooth-name heuristic for
  wear_connected; no Wearable Data Layer / watch companion app.
- samsung_routine: opens Routines/Bixby with the name as an extra;
  routine execution is OEM-controlled.
- ai_text: text modes only (query/rewrite/summarise/proofread/
  translate). No image description, media generation, transcription,
  or summarise-macros. API key is stored in the macro param (plaintext
  in macros.json) — use `{var}` indirection to keep it in variables.
- launch_shortcut: own dynamic/manifest shortcuts only; other apps'
  shortcuts need launcher host permission.
- app icon change: not implemented (needs icon drawable variants in
  res, other agent's area); persistent_notification covers the
  notification-text part of that row.
- screenshot-content trigger: not implemented (would need continuous
  screenshot+OCR); screenshot_ocr action covers on-demand reading.
- data_sms_received: dynamically registered receiver with port
  authority; some OEMs only deliver data SMS to manifest receivers —
  untested on device.
- hotspot_on/hotspot_changed: reflection `isWifiApEnabled`, may be
  blocked on newer Android; falls back to local-only hotspot state.
- media_button_pressed: own active MediaSession can take media
  buttons away from players while such a macro is enabled.
- speaking constraint tracks only the speak_tracked action, not the
  older tts action (Engine's TTS is private).
- overlay_showing floating: drawer/scene state is exact; the Extras
  floating button's running flag is private, so `floating` reports
  drawer/scene visibility only.
- stopwatch_state: elapsed read via the v4 stopwatch action; running
  detection samples elapsed twice 250 ms apart.
- pin_unlock: clicks PIN-pad digits via accessibility; fragile across
  OEM lock screens, only while the PIN pad is reachable.
- logcat_match without READ_LOGS sees only MDAuto's own log lines.
- weather: Open-Meteo free endpoint, cached 15 min; condition buckets
  clear/cloudy/fog/rain/snow/storm.
- mcp_request: minimal JSON-RPC-over-HTTP endpoint (tools/call style
  bodies accepted; response is a text content result). LAN-exposed
  like the webhook server; no auth — treat port choice accordingly.
- Nothing here was tested on a physical device; compile + aapt link
  only. Watcher accessibility + admin enrolment flows especially need
  on-device verification.

## Integration notes for coordinator / other agents

- UI: wire fa labels/categories via `V5.labelFa(kind,id)` /
  `V5.category(kind,id)` fallbacks in MainActivity.
- Importer: new ids available as mapping targets (e.g. Toast →
  toast_shown, UIClick → ui_clicked, ScreenContent → screen_content,
  FailedLogin → failed_unlock, MqttMessage → mqtt_message, Logic →
  logic, Mutex → mutex_lock/unlock, SetAirplaneMode →
  set_airplane_mode, etc.). Importer files were not touched.
- FEATURES.md: rows above can move to v5 (partials as noted); not
  edited here per instructions.
- Settings tab may want shortcuts: watcher accessibility, device-admin
  watcher enrolment (`app_setting open=admin` already does this from a
  macro), ADB grant command text for WRITE_SECURE_SETTINGS/READ_LOGS.
