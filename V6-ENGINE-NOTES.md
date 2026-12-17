# MDAuto v6 — Engine + importer batch notes

Scope done: remaining catalog rows + importer expansion. New file
`src/com/mdauto/V6.java` (2,247 lines, original code) + integration
edits in `Macro.java`, `Engine.java`, `MonitorService.java`,
`MainActivity.java` (fa labels/categories, shortcut/open-log hooks),
`V4.java` (floating-text hooks/accessors, stopwatch accessor),
`Extras.java` (webhook response wait, scene dismiss, overlay state),
`HelperActivities.java` (dialog dismiss), `V5.java` (persistent
notification icon, one line), `AndroidManifest.xml` (versionCode 6 /
6.0, icon aliases, v6 components, storage/media permissions),
6 new `res/drawable/ic_launcher_*.xml` icon variants,
`res/xml/shortcuts.xml`, `Importer.java`, `ImportMapping.java`,
`tools/test_import.py`. No `assets/`, `lib/`, `res/values*/`,
`build.sh`, or `FEATURES.md` touched.

Compile check (not a full build; parent builds the APK):
`aapt2 compile`+`link` of `res`+manifest into `/tmp` — clean.
`javac -source 8 -target 8` over Termux libs + all `src` + generated
`R.java` against android-35 `android.jar` — clean.
`python3 tools/test_import.py` — ALL TESTS PASSED.

## Catalog result

Implemented rows: **354 / 357** (349 v5 + 4 planned + 1 special).
Remaining: **3 infeasible rows** (document only, below).

- Planned done: wait-until condition/trigger (`wait_until`),
  app-icon + notification-icon change (`set_app_icon`,
  `set_notification_icon`; persistent-notification text already v5),
  terminal shared storage (`terminal_storage_setup` +
  `terminal_storage_changed` trigger + `shared_storage_ready`
  constraint), Wear OS companion (**bridge only**, see limits).
- Special done: screenshot-content trigger (`screenshot_content`,
  periodic accessibility screenshot + OCR with safeguards).
- Infeasible (unchanged, with reasons):
  - Power-button press/long-press: the power key is not delivered to
    apps; only screen on/off side-effects are observable
    (`screen_on`/`screen_off` triggers cover those).
  - Home-button long-press: reserved by the system; assistant-role
    apps get a different gesture (`assistant_activated` is the proxy).
  - Dial-code / secret-code interception: outgoing-call/secret-code
    interception was removed for normal apps; no public API remains.

## New ID counts

| Kind | v5 | new in v6 | total |
|---|---|---|---|
| Triggers | 146 | **12** | 158 |
| Actions | 192 | **30** | 222 |
| Constraints | 121 | **7** | 128 |

IDs live in `V6.TRIGGER_IDS / ACTION_IDS / CONSTRAINT_IDS`;
`Macro.TRIGGERS/ACTIONS/CONSTRAINTS` append them. English labels +
hints via `V6.label/hint/actionHints` (hooked in `Macro.*Label/*Hint`
before V5); Persian labels + picker categories via `V6.labelFa` /
`V6.category`, wired as fallbacks in `MainActivity` (categoryFor +
the three fa label switches). Category keys reuse existing `cat_*`
groups, so no new string resources were needed. Static-shortcut
labels reuse existing `@string/tab_macros` / `@string/quick_terminal`
(shortcut labels must be string references and `res/values*/` was
out of scope; parent may add dedicated strings).

## New triggers (12)

screenshot_content, day_trigger, timer_elapsed, stopwatch_elapsed,
file_opened, floating_text_clicked, floating_text_shown_hidden,
priority_mode_changed, shortcut_tapped, icon_shortcut_tapped,
terminal_storage_changed, wear_message_received.

Watchers are diff-managed in `V6.refresh(ctx)` (MonitorService
onCreate/onStartCommand) and `V6.poll(ctx)` (5 s poll): priority-mode
broadcast receiver, file-opened FileObservers, day/timer/stopwatch/
storage/screenshot checks, notification snapshots (30 s throttle).
Baselines are taken on refresh so enabling a macro does not fire it
for the state the device is already in (day trigger also has a
10-minute catch-up window unless `|catchup`).

Screenshot-content safeguards: minimum 15 s interval per macro
(default 30 s), screen must be on, watcher accessibility required,
unchanged screens skip OCR (32×32 hash), edge-triggered by default
(fires when text appears; `|repeat` re-fires after cooldown, default
300 s, min 30 s), one check at a time on a background thread, temp
PNG deleted, `re:` regex prefix supported. Needs tesseract in the
terminal (`pkg install tesseract`), same as `screenshot_ocr`.

## New actions (30)

wait_until, set_app_icon, set_notification_icon,
terminal_storage_setup, wear_bridge_send, cancel_active_macro,
terminate_running, check_image_screen, check_pixel_color,
check_text_screenshot, clear_dialog, clear_log,
configure_widget_button, confirm_next, if_confirmed,
else_if_confirmed, export_macros, import_macros,
heads_up_notifications, http_response, ai_extended, json_output,
log_action, open_log, restore_notifications,
set_location_update_rate, set_notification_sound, share_location,
show_volume_popup, volume_increment.

Notes on the bigger ones:

- `wait_until`: condition form (`name|op|value` or
  `constraintId:param`, re-substituted each poll) or
  `trigger:<id>[:contains]` via an event bus fed by
  `Engine.fire/fireText`. Options `timeoutSec|pollMs|variable`
  (default 60|1000|wait_result, timeout capped 1 h, poll min 250 ms).
  Cancellation-aware; result in `{wait_result}` (+ `{wait_event}`).
- `set_app_icon`: activity-alias variants (default/bolt/dark/light/
  star/heart/terminal). Manifest restructured: `MainActivity` is no
  longer the launcher entry; `IconDefault` alias is. MainActivity
  stays enabled so explicit intents keep working. New alias is
  enabled before old ones are disabled. Launcher refresh may lag;
  existing home-screen shortcuts keep their old icon (and, on upgrade,
  a shortcut pinned to the old MainActivity launcher entry may need
  re-adding — worth a release note).
- `set_notification_icon`: default/bolt/bell/star/moon/sun/heart,
  read by `Engine.notify`, MonitorService foreground notification,
  and V5 persistent notification. Monitor icon applies on next
  monitor start.
- `terminal_storage_setup`: termux-setup-storage equivalent —
  `~/storage/{shared,downloads,dcim,pictures,music,movies,documents,
  mdauto}` symlinks into shared storage (never replaces a real
  file/folder), `request` opens a permission activity (legacy storage
  + READ_MEDIA_* on Android 13+), `all_files` opens all-files-access
  settings (Android 11+), `status`/`remove` (symlinks only).
  `MANAGE_EXTERNAL_STORAGE` + `READ_MEDIA_VIDEO/AUDIO` declared.
- `wear_bridge_send` / Wear: **no Play-services Wearable Data Layer
  is bundled** (needs the wearable support library + a watch
  companion app), so this is a documented intent/message bridge:
  out = broadcast `com.mdauto.WEAR_MESSAGE {path,data,text}` (+
  `WEAR_NOTIFY` compat, explicit package optional); in =
  `V6$WearReceiver` for `WEAR_MESSAGE/WEAR_EVENT/WEAR_DATA_CHANGED`
  → `wear_message_received` (+ `wear_event`), `WEAR_HEARTBEAT` →
  `wear_bridge_connected` freshness. Optional incoming-token check
  (`wear_bridge_send token:secret`). A companion speaking this
  protocol is still required; nothing pretends a watch app exists.
- `cancel_active_macro` / `terminate_running`: running-macro registry
  in `Engine.runMacroSync` (nested runs included); flag + thread
  interrupt; `execRange` stops between actions; `wait_until` polls
  the flag. Cancelling a macro that is not running is reported, and
  no stale flag is left to poison the next run. A long shell/HTTP
  action is not force-killed mid-call.
- `confirm_next` / `if_confirmed` / `else_if_confirmed`: Engine flow
  markers; else-if-confirmed only prompts if no earlier branch ran.
- `http_response`: pairs with webhook/HTTP-server macros —
  `Extras.WebhookServer` waits up to 30 s for the action to supply
  status + body (504 on timeout); macros without it keep the old
  immediate `{"ok":true}` reply.
- `ai_extended`: describe_image (vision chat), generate_image
  (images/generations, saves PNG to Download/MDAuto), transcribe
  (audio/transcriptions multipart), summarise_macros (chat over a
  macro inventory) — same user endpoint/model/key form as `ai_text`.
  This closes the v5 AI partials except that endpoint/model/key are
  still user-supplied.
- `restore_notifications`: 30 s-throttled snapshots of active
  notifications (needs Notification access); restore re-posts
  dismissed ones as MDAuto copies naming the original app (original
  actions/intents cannot be recreated).
- `heads_up_notifications`: on/off/toggle via high/default-importance
  channels for macro notifications.
- `check_image_screen`: template matching on an accessibility
  screenshot (downscaled, sampled, score in `{image_match_score}`).

## New constraints (7)

auto_sync_on, notification_volume, speakerphone_on,
shared_storage_ready, wear_bridge_connected, floating_text_showing,
floating_button_showing. (The last two make the floating-overlay
constraints exact instead of the v5 `overlay_showing` approximation;
the importer now maps FloatingText/FloatingButton constraints to
them.)

## Importer expansion: 402/451 → 447/451

| Kind | v5 mapped | v6 mapped | placeholders left |
|---|---|---|---|
| Triggers | 123/137 | **133/137** | 4 infeasible |
| Actions | 190/222 | **222/222** | 0 |
| Constraints | 89/92 | **92/92** | 0 |
| Total | 402/451 | **447/451** | 4 |

45 further types mapped, all with hand-tuned field mappers
(**445 hand-tuned** total; the two generic-only types remain
AppActivityLaunched and Location). Newly mapped: Day, FileOpened,
FloatingTextClicked/ShownHidden, MacroDroidIconLongPressShortcut,
PriorityMode, ScreenshotContent, Shortcut, Stopwatch, Timer
triggers; all 32 remaining actions (AiGenerateMedia,
CancelActiveMacro, CheckImageOnScreen, CheckPixelColor,
CheckTextInScreenshot, ClearDialog, ClearLog, ConfigureWidgetButton,
ConfirmNext, ElseIfConfirmedThen, ExportMacros,
HeadsUpNotifications, HttpServerResponse, IfConfirmedThen,
ImageDescription, ImportMacros, JsonOutput, Log, OpenMacroDroidLog,
RestoreNotifications, SetLocationUpdateRate, SetMacroDroidIcon,
SetNotificationBarIcon, SetNotificationSound, ShareLocation,
ShowVolumePopup, SummariseMacros, TerminateRunning,
TranscribeAudio, VolumeIncrementDecrement, WaitUntilTrigger,
WebHook2wayResponse); AutoSync, NotificationVolume, SpeakerPhone
constraints. FloatingText/FloatingButton constraints remapped to the
new exact constraints.

Remaining 4 placeholders are exactly the infeasible triggers:
DialNumber, HomeButtonLongPress, PowerButtonToggle,
PowerButtonLongPress (reasons above). They still import as inert
placeholders preserving the original JSON, and a macro whose only
trigger is one of them imports disabled with a manual trigger.

Field-mapping notes (losses noted in `result.details` where they
occur): wait-until reads a nested trigger list first, then a nested
constraint, then text fields; app/notification icon names map to the
nearest MDAuto variant (unknown → default, noted); AI media actions
import with placeholder endpoint/model and `{ai_api_key}` like
ai_text; volume direction / priority-mode / notification-volume
option codes are best-effort (noted where guessed); day trigger with
no readable day selection imports as daily (noted); timer arms on
enable/save (noted). `tools/test_import.py` updated: 447 mapped
(133/222/92), 445 hand-tuned, engine IDs 158/222/128, wrapper
placeholder example is now PowerButtonToggleTrigger, plus a v6
synthetic (screenshot trigger, wait-until, app icon, webhook
response, transcribe, auto-sync/notification-volume/speakerphone
constraints, dial-code placeholder).

## Permissions / access needed (new)

Manifest: `MANAGE_EXTERNAL_STORAGE` (user-granted in Settings, only
for full shared-storage access), `READ_MEDIA_VIDEO`,
`READ_MEDIA_AUDIO`. No other new permissions.

User-granted access, per feature:
- Watcher accessibility (existing v5 service): screenshot-content
  trigger, check image/pixel/text-in-screenshot.
- Terminal package: tesseract for screenshot OCR paths.
- Storage permission / all-files access: terminal shared storage
  read/write beyond MDAuto's own folders.
- Notification access (existing listener): notification snapshots
  for restore.
- Overlay (existing): floating-text triggers/constraints.
- Modify system settings (existing): notification sound.
- User AI endpoint/model/key: ai_extended modes.
- Companion app speaking the bridge protocol: Wear send/receive.

## Honest limits / partials

- Wear OS: intent/message bridge only; no Wearable Data Layer, no
  watch companion app. `wear_bridge_connected` is heartbeat-freshness
  or companion-package-installed, not a Data Layer node query.
- Screenshot-content: periodic screenshot+OCR is inherently
  approximate (OCR errors, secure windows uncapturable, Android 11+
  for accessibility screenshots) and costs battery; safeguards above
  bound it, but it is not a continuous screen reader.
- App-icon switch: launcher-dependent refresh; pinned shortcuts keep
  the old icon; upgrade may orphan a home-screen entry pinned to the
  pre-v6 MainActivity launcher component.
- Notification restore: MDAuto copies only; original click/action
  intents are gone once dismissed.
- Cancel/terminate: stops between actions and interrupts waits;
  in-flight shell/HTTP/dialog calls finish or time out on their own.
- File-opened: inotify OPEN/ACCESS on watchable paths only; other
  apps opening files in scoped-storage areas may not be observable.
- Day/timer triggers are poll-based (5 s) and need the monitor
  service running; timer arm persists across restarts, one-shot
  timers do not re-fire until disabled/re-enabled or duration edited.
- AI media modes depend entirely on the user's endpoint supporting
  vision/images/transcription models.
- Nothing here was tested on a physical device; compile + aapt link
  + importer simulation test only. Icon-alias switching, static
  shortcuts, storage permission flow, and screenshot OCR especially
  need on-device verification.

## Integration notes for parent

- FEATURES.md can move to v6: wait-until, app/notification icon,
  terminal shared storage, Wear companion (bridge partial),
  screenshot-content; catalog 354/357, importer 447/451, engine IDs
  158 triggers / 222 actions / 128 constraints.
- build.sh still emits `MDAuto-v5.apk` (not edited per instructions);
  rename to v6 when building. Manifest already versionCode 6 / 6.0.
- Settings tab may want shortcuts: storage setup, app-icon picker,
  notification-icon picker, heads-up toggle — all exist as actions
  but have no dedicated settings UI yet.
- Dedicated shortcut label strings (`res/values*/`) would replace the
  reused tab strings in `res/xml/shortcuts.xml`.
