# MDAuto — Feature Catalog

**Date:** 2026-12-14 · **App:** MDAuto (`com.mdauto`), our own automation app with an embedded terminal.

**Purpose.** A complete inventory of automation capabilities worth having, used to plan MDAuto's roadmap (v1–v7 shipped 2026-12-14).

**Boundary note.** MDAuto is an original reimplementation. This catalog was compiled by using a decompiled reference app **only as a feature inventory** — i.e. reading the *names* of its trigger/action/constraint definition files (222 actions, 137 triggers, 92 constraints) and its manifest permission/component list to learn *what* features exist. No code, smali, assets, icons, text, or theme from that app is copied; every feature below is described in our own words and, where implemented, written from scratch against public Android APIs. The terminal component is based on the open-source Termux project (GPLv3; see `NOTICE`).

**How to read the tables.** Near-duplicate variants are grouped in one row, with the variant names listed so coverage can be audited against the raw counts (222 / 137 / 92). Generic feature names (e.g. "SMS received") are used; all notes are our own.

**Status values**

| Status | Meaning |
|---|---|
| `v1` | Implemented in MDAuto v1 |
| `v2` | Implemented in MDAuto v2 |
| `v3` | Implemented in MDAuto v3 |
| `v4` | Implemented in MDAuto v4 (some rows still need the special access named in Notes) |
| `v5` | Implemented in MDAuto v5 (access/partial limits named in Notes; see V5-ENGINE-NOTES.md) |
| `v6` | Implemented in MDAuto v6 (see V6-ENGINE-NOTES.md) |
| `planned` | Feasible later with normal permissions / public APIs |
| `special` | Needs root, accessibility service, device-admin, notification-listener, usage-access, overlay, Shizuku/ADB-granted, or another helper/privileged access (named in Notes) |
| `infeasible` | Not possible on modern Android without such access (reason in Notes) |

**v7 status (2026-12-14).** Automation-side depth: typed per-item
configuration dialogs for all 508 engine items (158 triggers /
222 actions / 128 constraints) with en/fa summary sentences and
test-run; UI strings expanded to 2,603 keys (en/fa) and 1,218 keys
in 34 further locales; 158 templates, 229 drawables, 24 sounds,
12 wallpapers, per-category help guides (fa/en); OkHttp+Gson HTTP/
JSON helper and ZXing scan activity wired in (ML Kit not feasible
in manual build, OCR via terminal); 8 per-macro QS tiles +
automation tile (11 total), button/toggle/list widgets, dynamic/
pinned shortcuts, share/process-text picker targets; per-action
error policy (retry/continue/stop), execution-log detail, variable
inspector, action-block library, AES-256-GCM encrypted backup.
Manifest: 76 uses-permission, 28 activities, 18 services,
13 receivers, 1 provider. APK 120,912,541 bytes (bootstrap
108.5 MiB, resources.arsc 3.37, dex 1.9, res 1.31). Not device-tested.

**v6 status (2026-12-14).** Implemented catalog rows: **354 / 357**
(v1 25, v2 65, v3 25, v4 102, v5 132, v6 5). Remaining: **3 infeasible**
(power-button, home-button long-press, dial-code). Engine IDs now total
158 triggers, 222 actions, 128 constraints. Importer coverage:
**447 / 451** raw reference item types convert directly
(133/137 triggers, 222/222 actions, 92/92 constraints); 4 import as
preserved placeholders (the infeasible triggers). Universal build: full
Termux bootstrap for all 4 ABIs (arm64-v8a, armeabi-v7a, x86_64, x86),
36 UI locales (202 keys each), 68-template catalog, 78 own vector icons,
12 bundled sounds, in-app help (en/fa). Wear = intent/message bridge
only (no bundled watch companion). Not device-tested.
---

## 1. Triggers

| Feature | Status | Notes / access needed |
|---|---|---|
| Manual run (tap in app) | v1 | Core engine entry point |
| Time of day / date (SystemTime, Day) | v1 | Exact-alarm permission for precise firing |
| Regular interval / timer / stopwatch elapsed (RegularInterval, Timer, Stopwatch) | v3 | Interval via foreground service or WorkManager; exact timers need exact-alarm permission |
| Sunrise / sunset (SunriseSunset) | v3 | Compute from location + date; needs location permission |
| Battery level crosses threshold (BatteryLevel) | v1 | Battery broadcast |
| Battery temperature (BatteryTemperature) | v4 | Same broadcast, temperature extra |
| Charger connected / disconnected (ExternalPower) | v1 | Power connected/disconnected broadcasts |
| Battery saver on/off (BatterySaver) | v4 | Power-save mode broadcast |
| Wi-Fi connected/disconnected, SSID match (WiFiConnection, WifiSSID) | v1 | SSID reading needs location permission on modern Android |
| Screen on / off (ScreenOnOff) | v1 | Screen broadcasts; needs running service |
| Device boot completed (Boot) | v1 | Boot receiver |
| App first initialised / automation toggled / macro enabled (MacroDroidInitialised, MacroDroidEnabled, MacroEnabled) | v5 | Internal engine events, trivial once engine exists |
| SMS received (IncomingSMS) | v2 | RECEIVE_SMS; default-SMS-app restrictions don't block receiving |
| Data SMS received (DataSMSReceived) | v5 | Port-addressed SMS receiver |
| SMS sent (SMSSent) | v5 | Only reliably observable for own sends / via content observer |
| Incoming call ringing (IncomingCall) | v2 | READ_PHONE_STATE |
| Outgoing call started (OutgoingCall) | v5 | already covered by the existing call_outgoing trigger; catalog corrected in v5 |
| Call active / call ended / missed call (CallActive, CallEnded, CallMissed) | v4 | Phone-state listener; missed call needs call-log permission |
| Notification posted, filtered by app/text (Notification) | v2 | Notification-listener access (user grants in Settings) |
| Notification button pressed (NotificationButton) | v5 | v5 heuristic: watcher-accessibility clicks from SystemUI, not true interception |
| Toast shown by another app (Toast) | v5 | Accessibility service reading toast events |
| App launched / brought to foreground (ApplicationLaunched) | v2 | Usage-stats access (PACKAGE_USAGE_STATS) polling |
| Specific activity launched (AppActivityLaunched) | v5 | Accessibility window events; activity names often hidden |
| App installed / removed / updated (ApplicationInstalledRemoved) | v4 | Package added/removed broadcasts |
| App enabled / disabled (AppEnabled) | v5 | Package changed broadcast |
| Bluetooth connected/disconnected, device match (Bluetooth) | v2 | BLUETOOTH_CONNECT |
| Bluetooth beacon seen (BluetoothBeacon) | v5 | BLE scan; location/nearby-devices permission |
| Headphones plugged/unplugged, wired or BT (Headphones) | v2 | Audio-device callback |
| Shake device (ShakeDevice) | v2 | Accelerometer |
| Light level crosses threshold (LightSensor) | v2 | Light sensor (not on all devices) |
| Proximity near/far (Proximity) | v2 | Proximity sensor |
| Generic sensor threshold (Sensor) | v4 | Any SensorManager sensor |
| Device flipped face up/down (FlipDevice) | v4 | Accelerometer/orientation |
| Orientation changed (Orientation) | v4 | Orientation sensor / display rotation |
| Fold angle (foldables) (FoldAngle) | v5 | Hinge-angle sensor where present |
| Location / geofence enter-exit (Location, Geofence) | v2 | Fine + background location; Play-services geofencing or own polling |
| Calendar event starts/ends (Calendar) | v2 | READ_CALENDAR + scheduling |
| NFC tag scanned (NFC) | v2 | NFC foreground dispatch / tag intent |
| NFC on/off (NFCState) | v4 | Adapter state broadcast |
| Airplane mode on/off (AirplaneMode) | v2 | Airplane-mode broadcast |
| Mobile data on/off (DataOnOff) | v4 | Connectivity callback; state may lag |
| Mobile signal on/off, roaming, cell type, cell tower (SignalOnOff, NetworkRoamingChanged, CellConnectionTypeChange, CellTower) | v5 | Telephony callbacks; tower ID needs location permission |
| Network transport changed, IP address changed (NetworkTransportChange, IpAddressChange) | v5 | ConnectivityManager callbacks |
| VPN connected/disconnected (Vpn) | v4 | Network capabilities check |
| Hotspot on/off (Hotspot) | v5 | No public API; reflection/Shizuku/root |
| USB tethering on/off (USBTethering) | v5 | No public API; privileged access |
| USB device connected/disconnected (UsbDeviceConnection) | v4 | USB attach/detach broadcasts |
| GPS/location services on/off (GPSEnabled) | v4 | Location mode broadcast |
| Device unlocked (DeviceUnlocked) | v4 | User-present broadcast |
| Failed unlock attempt (FailedLogin) | v5 | Device-admin receiver (password-failed callback) |
| Screen content appears (ScreenContent) | v5 | Accessibility service inspecting window text |
| Screenshot content match (ScreenshotContent) | v6 | periodic accessibility screenshot + tesseract OCR, hash-skip/cooldown safeguards; needs watcher accessibility + terminal tesseract |
| UI element clicked (UIClick) | v5 | Accessibility click events |
| Clipboard changed (ClipboardChange) | v3 | Clipboard listener; background reads restricted on Android 10+, foreground-service workaround is fragile |
| File changed / file opened (FileChanged, FileOpened) | v3 | FileObserver on own/accessible paths; other apps' files blocked by scoped storage |
| Photo taken (PhotoTaken) | v4 | MediaStore observer; needs media permission |
| Camera / microphone in use (CameraInUse, MicrophoneRecording) | v5 | Camera/mic availability callbacks (Android 12+ indicators help) |
| Flashlight on/off (CameraFlashlight) | v4 | Torch callback |
| Music playing / track changed (MusicPlaying, MediaTrackChanged) | v5 | Notification listener (media sessions) or audio-focus heuristics |
| Media button pressed (MediaButtonPressed, MediaButtonV2) | v5 | MediaSession; conflicts with active players |
| Volume button press / long-press (VolumeButton, VolumeLongPress) | v5 | Accessibility key filtering; long-press listener is privileged |
| Power button press / long-press (PowerButtonToggle, PowerButtonLongPress) | infeasible | Power key is not delivered to apps; only screen on/off side-effects are observable |
| Home button long-press (HomeButtonLongPress) | infeasible | Reserved by system; assistant-role apps get a different gesture |
| Assistant activated (AssistantActivated, GoogleAssistant) | v5 | v5 partial: ACTION_ASSIST only, no digital-assistant role service |
| Keyboard opened/closed (KeyboardOpenClose) | v5 | Accessibility / IME visibility heuristics |
| Quick Settings tile tapped (QuickSettingsTile) | v3 | Own TileService |
| Home-screen widget tapped (WidgetPressed) | v3 | Own app widget |
| Launcher shortcut / app-icon long-press shortcut (Shortcut, MacroDroidIconLongPressShortcut) | v3 | ShortcutManager dynamic/static shortcuts |
| Floating button tapped (FloatingButton) | v3 | Overlay permission (SYSTEM_ALERT_WINDOW) |
| Floating text tapped / shown-hidden (FloatingTextClicked, FloatingTextShownHidden) | v4 | Overlay permission |
| Swipe gesture on overlay edge (Swipe) | v5 | Overlay + touch interception; conflicts with system gestures |
| Drawer opened/closed (DrawerOpenClose) | v5 | Own overlay drawer UI |
| Custom scene event (CustomScene) | v5 | Own overlay "scene" UI events; depends on scene system (see Actions) |
| Share text/file received (ShareText, ShareFile) | v5 | SEND intent filters |
| Link opened (LinkOpened) | v5 | VIEW intent filter for chosen schemes/hosts |
| Process-text menu item (ProcessText) | v5 | PROCESS_TEXT intent filter |
| Intent received (IntentReceived) | v3 | Broadcast receiver for custom actions |
| Webhook received, one-way and two-way (WebHook, WebHook2way) | v3 | Needs a relay server or LAN HTTP server; two-way returns a response |
| Local HTTP server request (HttpServer) | v3 | Embedded server on LAN; battery/firewall caveats |
| MQTT message received (MqttMessage) | v5 | MQTT client + persistent connection |
| Email received (EmailReceived) | v5 | v5 heuristic: mail-app notifications via notification listener, not a mailbox API |
| Home Assistant state change (HomeAssistantState) | v5 | HA websocket/API with user token |
| Spotify playback event (Spotify) | v5 | Spotify app-remote / broadcast intents where available |
| Android Auto connected (AndroidAuto) | v5 | v5: car-mode (UiMode) proxy, not Android Auto projection state |
| Wear OS events: watch state, activity, fall, complication tap (AndroidWear, WearOsWatchState, WearOsActivity, WearOsFallDetected, WearOSComplicationClick) | v5 | v5 partial: intent bridge only, no Wearable Data Layer/companion app |
| Activity recognition: walking/driving/still (ActivityRecognition) | v5 | v5 heuristic: accelerometer variance, no Play-services Activity API |
| Sleep detected (Sleep) | v5 | v5 heuristic: still + screen-off, no Play-services Sleep API |
| Weather condition (Weather) | v5 | v5: Open-Meteo free endpoint, no API key, cached 15 min |
| Dark theme on/off (DarkTheme) | v4 | UiMode / configuration change |
| Auto-rotate on/off (AutoRotateChange) | v4 | Settings observer |
| Auto-sync on/off (AutoSyncChange) | v5 | Sync settings observer |
| Silent / priority (DND) mode change (SilentMode, PriorityMode) | v4 | Ringer-mode / interruption-filter broadcasts |
| Dock connected (Dock) | v4 | Dock event broadcast (rare hardware) |
| Daydream/screensaver start-stop (DayDream) | v5 | Dream service lifecycle |
| Work profile on/off (WorkProfile) | v5 | Managed-profile broadcasts |
| System setting changed (SystemSetting) | v5 | ContentObserver on Settings provider |
| Logcat line match (Logcat) | v5 | READ_LOGS is signature/privileged; ADB/Shizuku/root grant |
| System log event (SystemLog) | v5 | Same READ_LOGS limitation |
| Variable value changed (Variable) | v4 | Internal engine event |
| Macro finished / macro error (MacroFinished, MacroError) | v4 | Internal engine events |
| Mode entered/exited (ModeEnterExit) | v5 | Own "modes" concept on top of engine state |
| Data usage threshold (DataUsed) | v5 | NetworkStatsManager; usage-access |
| SIM changed (SimChange) | v5 | SIM state broadcast |
| Dialled number code (DialNumber) | infeasible | Secret-code / outgoing-call interception removed for normal apps |
| Accessibility service state (AccessibilityServiceState) | v5 | Query enabled accessibility services |
| Shizuku stopped (ShizukuStopped) | v5 | Only meaningful with Shizuku helper integration |
| MCP (Model Context Protocol) request (Mcp) | v5 | Local MCP server endpoint; niche |
| Empty / placeholder trigger (Empty) | v3 | Internal placeholder for macro templates |

---

## 2. Actions

| Feature | Status | Notes / access needed |
|---|---|---|
| Show toast message | v1 | Toast API; background toasts rate-limited on modern Android |
| Vibrate (pattern/duration) (Vibrate, SetVibrate) | v1 | VIBRATE |
| Flashlight on/off/toggle (CameraFlashLight) | v1 | Camera torch API |
| Open app (LaunchAppActivity, partly) | v1 | Package launch intent |
| Open URL in browser (OpenWebPage) | v1 | VIEW intent |
| HTTP request GET (HttpRequest) | v1 | INTERNET |
| HTTP request POST/PUT/DELETE, headers, body (HttpRequest) | v2 | INTERNET; response to variable |
| Shell command (ShellScript) | v1 | Runs in app sandbox / terminal prefix |
| Python script | v1 | Via embedded terminal Python |
| Shell/Python output captured to variable (ShellScript) | v2 | Capture stdout/stderr/exit code |
| Set volume per stream, volume up/down, show volume popup (SetVolume, VolumeIncrementDecrement, ShowVolumePopup) | v1 | AudioManager; DND policy access for some streams |
| Show notification (Notification) | v1 | POST_NOTIFICATIONS |
| Wait / pause (Pause) | v1 | Delay between actions |
| Wait until condition/trigger (WaitUntilTrigger) | v6 | wait_until action: condition polling or trigger-event waiting, timeout, result variables |
| Set clipboard text (Clipboard, UpdateClipboard) | v1 | ClipboardManager |
| Get clipboard text to variable | v2 | Background clipboard reads restricted; may need foreground/accessibility |
| Speak text (TTS) (SpeakText) | v1 | TextToSpeech engine |
| Speak current time (SayTime) | v4 | TTS + formatting |
| Voice input to variable (VoiceInput) | v4 | Speech recognizer intent/service |
| Voice search (VoiceSearch) | v5 | Assistant/search intent |
| Send SMS (SendSMS) | v2 | SEND_SMS; carrier charges may apply |
| Forward SMS (ForwardSMS) | v4 | Built on SMS trigger + send |
| Send data SMS (SendDataSMS) | v5 | Port-addressed SMS |
| Make phone call (MakeCall) | v2 | CALL_PHONE |
| Answer incoming call (AnswerCall) | v5 | ANSWER_PHONE_CALLS / telecom role; OEM variance |
| Reject / end call (RejectCall) | v5 | TelecomManager; privileged on some OEMs |
| Speakerphone toggle (SpeakerPhone) | v4 | AudioManager routing |
| Mute microphone (MuteMicrophone) | v4 | AudioManager mic mute (own capture reliably) |
| Open call log (OpenCallLog) | v4 | Dialer intent |
| Clear call log (ClearCallLog) | v5 | WRITE_CALL_LOG; default-dialer restrictions apply |
| Wi-Fi on/off (SetWifi) | v2 | Modern Android: apps can only suggest via panel unless privileged — panel/settings intent fallback |
| Bluetooth on/off (SetBluetooth) | v2 | BLUETOOTH_CONNECT; Android 13+ restricts silent enable |
| Brightness set (SetBrightness) | v2 | WRITE_SETTINGS |
| Screen timeout set (SetScreenTimeout) | v2 | WRITE_SETTINGS |
| Lock screen (SetKeyguard) | v2 | Device-admin or accessibility global action |
| Screenshot (TakeScreenshot) | v2 | Accessibility screenshot API or MediaProjection consent |
| UI interaction: click by text/id, paste, scroll (UIInteraction) | v2 | Accessibility service (user enables) |
| Open specific activity/component (LaunchActivity) | v2 | Explicit intent; exported components only |
| Set wallpaper (SetWallpaper) | v2 | SET_WALLPAPER |
| Record audio (RecordMicrophone) | v2 | RECORD_AUDIO + foreground service |
| Take photo (TakePicture) | v2 | CAMERA; background capture needs foreground service |
| Record video (RecordVideo) | v4 | CAMERA + RECORD_AUDIO |
| Send email (SendEmail) | v2 | Intent to mail app, or SMTP with user credentials |
| Add calendar event (AddCalendarEntry) | v2 | WRITE_CALENDAR |
| Get calendar events to variable (GetCalendarEvents) | v4 | READ_CALENDAR |
| Contacts lookup (GetContacts) | v2 | READ_CONTACTS |
| File operations: read/write/copy/move/delete (ReadFile, WriteToFile, FileOperationAllFiles, OpenFile) | v2 | Scoped storage; all-files access is special-access |
| Zip / unzip files | v2 | Archive streams in sandbox/accessible paths |
| JSON parse / build (JsonParse, JsonOutput) | v2 | Pure computation |
| Text manipulation: replace, regex, trim, case (TextManipulation) | v2 | Regex included |
| Math expression (SetVariable expression) | v2 | Expression evaluator |
| Date/time formatting & arithmetic | v2 | Pure computation |
| Random number/text | v2 | Pure computation |
| Set variable (SetVariable) | v2 | With `{var}` substitution everywhere |
| Clear/delete variables (ClearVariables, DeleteVariable) | v4 | Engine state |
| Array/dictionary manipulation (ArrayManipulation, ClearDictionaryArrayEntry, IterateDictionary) | v3 | Needs array variable type |
| If / else-if / else / end-if (IfCondition, ElseIfCondition, Else, EndIf) | v2 | Via constraints as conditions |
| Loop / break / continue / end-loop (Loop, BreakFromLoop, ContinueLoop, EndLoop) | v2 | Iteration cap to prevent runaway macros |
| Stop this macro / cancel running macro (CancelActiveMacro, TerminateRunning) | v2 | Engine control |
| Enable/disable/run another macro (DisableMacro, ForceMacroRun) | v2 | Engine control |
| Enable/disable category (DisableCategory) | v4 | Engine control |
| Enable/disable a trigger (DisableTrigger) | v5 | Engine control |
| Action block (reusable subroutine) (ActionBlock) | v3 | Parameterised macro fragment |
| Dialogs: message, confirm, option, selection, overlay (MessageDialog, ConfirmDialog, OptionDialog, SelectionDialog, OverlayDialog, ClearDialog, ConfirmNext, IfConfirmedThen, ElseIfConfirmedThen) | v2 | Activity/overlay; overlay needs SYSTEM_ALERT_WINDOW |
| Play sound file / ringtone (PlaySound) | v2 | MediaPlayer |
| Media control: play/pause/next/prev (ControlMedia) | v2 | MediaSession / audio dispatch key events |
| Do-not-disturb / priority mode set, set mode (SetPriorityMode, SetMode) | v2 | Notification-policy access |
| Silent/vibrate ringer mode (SilentModeVibrateOff) | v4 | AudioManager + DND access |
| Airplane mode set (SetAirplaneMode) | v5 | WRITE_SECURE_SETTINGS via ADB/Shizuku/root; normal apps blocked |
| Mobile data on/off (SetData) | v5 | Privileged telephony API; Shizuku/root |
| GPS/location on/off, location mode (SetGPS, SetLocationMode) | v5 | Secure-settings write; ADB/Shizuku/root |
| NFC on/off (SetNFC) | v5 | Privileged NFC API; Shizuku/root |
| Hotspot on/off (SetHotspot) | v5 | Local-only hotspot is public; real tethering hotspot is privileged |
| Bluetooth tethering (BluetoothTethering) | v5 | Privileged API |
| USB tethering (USBTethering) | v5 | Privileged API |
| Auto-rotate set (SetAutoRotate) | v4 | WRITE_SETTINGS |
| Auto-sync set (SetAutoSync) | v4 | WRITE_SYNC_SETTINGS |
| Force screen rotation (ForceScreenRotation) | v5 | Overlay/activity orientation control |
| Screen on / wake (ScreenOn, KeepAwake) | v4 | Wake lock; full-screen intent restrictions |
| Dim screen (DimScreen) | v4 | Overlay dimmer |
| Ambient display / always-on settings (AmbientDisplay) | v5 | Secure settings; OEM-specific |
| Dark theme set (DarkTheme) | v5 | Secure settings / UiMode; privileged for system-wide |
| Immersive mode (ImmersiveMode) | v5 | Own activity window flags only |
| Expand/collapse status bar (ExpandCollapseStatusBar) | v4 | Accessibility global action (notifications shade) |
| Press Back / Home / Recents (PressBack, LaunchHomeScreen) | v5 | Accessibility global actions; Home also via intent |
| Input key event (InputKeyEvent) | v4 | Accessibility dispatch or root/Shizuku input injection |
| Capture next tap coordinates (CaptureNextClickXY) | v5 | Overlay touch capture |
| Block touches (BlockTouches) | v5 | Full-screen overlay; accessibility/usability risk |
| Read screen contents to variable (ReadScreenContents, GetTextByViewId, GetUiLayout) | v4 | Accessibility node tree |
| Check text/image/pixel on screen (CheckTextOnScreen, CheckImageOnScreen, CheckPixelColor) | v4 | Accessibility screenshot + OCR/image match |
| Read screenshot contents / OCR (ReadScreenshotContents, CheckTextInScreenshot, OCR) | v5 | v5: OCR image + screenshot OCR via tesseract in terminal; check-text-in-screenshot variant not a direct equivalent |
| Replace selected text (ReplaceSelectedText) | v5 | Accessibility set-text on focused field |
| Notification interaction: dismiss, click, reply (NotificationInteraction, NotificationReply, ClearNotifications, RestoreNotifications, GetNotifications) | v4 | Notification-listener access |
| Bubble notification, heads-up control, edge lighting, camera circle (BubbleNotification, HeadsUpNotifications, EdgeLighting, CameraNotificationCircle) | v3 | Own notification styles / overlay effects |
| Floating text/button configure (FloatingText, FloatingButtonConfigure) | v4 | Overlay permission |
| Custom scene show/hide (CustomScene, HideScene) | v3 | Own overlay scene renderer |
| Animation overlay (AnimationOverlay) | v5 | Overlay permission |
| App drawer overlay (MacroDroidDrawer) | v5 | Overlay + QUERY_ALL_PACKAGES |
| Close/kill background app (CloseApplication, KillBackgroundApp) | v4 | KILL_BACKGROUND_PROCESSES only kills background; force-stop is privileged |
| Clear app data (ClearAppData) | v5 | v5 privileged only: Shizuku/root/device-owner; normal apps still cannot |
| Disable app (DisableApp) | v5 | Device-owner/root; normal apps cannot disable others |
| Configure other app's notifications (ConfigureAppNotifications) | v4 | Opens system settings page for the app |
| Get installed apps list (GetInstalledApps) | v4 | QUERY_ALL_PACKAGES (Play policy sensitive) |
| Launch shortcut (LaunchShortcut, AndroidShortcuts) | v5 | v5: own shortcuts; other apps' shortcuts restricted by Android |
| Send intent / broadcast (SendIntent) | v4 | Arbitrary intents; exported components only |
| Share text / share location (ShareText, ShareLocation) | v4 | SEND intent chooser |
| Open last photo (OpenLastPhoto) | v4 | MediaStore query + VIEW intent |
| Upload photo (UploadPhoto) | v5 | HTTP upload of media file |
| Generate QR code (GenerateQRCode) | v4 | v5: bundled ZXing core (no Python needed); Python qrcode fallback |
| Read QR/barcode (ReadQRCode) | v5 | v5: bundled ZXing core decodes image files; camera scan via scanner-app intent |
| Authenticate user (biometric/PIN) (AuthenticateUser) | v4 | BiometricPrompt |
| PIN unlock automation (PinUnlock) | v5 | Accessibility entering PIN on lock screen; fragile, security-sensitive |
| Reboot device (Reboot) | v5 | Root/device-owner only |
| Battery saver set (BatterySaver) | v5 | Secure settings; privileged |
| Car mode (CarMode) | v5 | UiModeManager car mode |
| Daydream start (DayDream) | v5 | Dream service / settings intent |
| Set alarm clock (SetAlarmClock) | v4 | AlarmClock intent to clock app |
| Stopwatch control (StopWatch) | v4 | Internal timer state |
| Sync account now (SyncAccount) | v4 | ContentResolver sync request |
| Set ringtone / notification sound (SetRingtone, SetNotificationSound) | v4 | WRITE_SETTINGS + media store |
| Set keyboard/IME (SetKeyboard) | v5 | Secure settings; privileged to switch silently |
| Set language/locale (SetLanguage) | v5 | Per-app locale is public; system locale is privileged |
| Set digital assistant app (SetDigitalAssistant) | v5 | Role manager / secure settings |
| Display density, font scale (DisplayDensity, FontScale) | v5 | Secure settings; ADB/Shizuku/root |
| Invert colours (InvertColours) | v5 | Secure accessibility settings |
| Secure/system setting write (SecureSettings, SystemSetting) | v5 | WRITE_SECURE_SETTINGS granted via ADB/Shizuku/root |
| Accessibility service toggle (AccessibilityService) | v5 | Secure settings write; privileged |
| Quick Settings tile state (SetQuickSettingsState) | v4 | Own TileService state |
| Widget refresh / configure widget button (RefreshWidget, ConfigureWidgetButton) | v4 | Own app widgets |
| App icon / notification icon change (SetMacroDroidIcon, SetNotificationBarIcon, MacroDroidNotificationText) | v6 | 7 launcher activity-alias icon variants + 7 notification icon variants, own drawables |
| App settings toggle (MacroDroidSetting, DisableMacroDroid) | v5 | v5: app_setting (automation on/off, monitor restart, open access screens) |
| Import/export macros (ImportMacros, ExportMacros) | v2 | JSON import/export |
| Log action / clear log / open log (Log, ClearLog, OpenMacroDroidLog) | v2 | Run log |
| Connectivity check (ConnectivityCheck) | v4 | Network capabilities / ping |
| Wi-Fi SSID scan list (WifiSSIDScan) | v4 | Scan throttling + location permission |
| Get data used (GetDataUsed) | v4 | NetworkStatsManager + usage access |
| Get light level / read sensor (GetLightLevel, SensorRead) | v4 | SensorManager one-shot reads |
| Read sound level (ReadSoundLevel) | v4 | RECORD_AUDIO amplitude sampling |
| Force location update / location update rate (ForceLocationUpdate, SetLocationUpdateRate) | v4 | Location permission; background limits |
| Encrypt/decrypt text (EncryptDecryptText) | v4 | Keystore-backed crypto |
| JavaScript execution (JavaScript) | v4 | Embedded JS engine (e.g. Rhino/QuickJS) or WebView |
| Java code execution (Java) | v5 | v5: via JDK in embedded terminal (pkg install openjdk) |
| UDP command send (UDPCommand) | v4 | Datagram socket |
| MQTT publish (MqttPublish) | v4 | MQTT client |
| Home Assistant service call (HomeAssistantCall) | v4 | HA REST API + token |
| Contact via app (WhatsApp etc.) (ContactViaApp, WhatsApp) | v4 | Deep-link intents; UI automation for full send |
| HTTP server response / webhook response (HttpServerResponse, WebHook2wayResponse) | v3 | Pairs with server/webhook triggers |
| MCP response (McpResponse) | v5 | Pairs with MCP trigger |
| AI text actions: LLM query, rewrite, summarise, proofread, translate, image description, generate media, transcribe (AiLlmQuery, RewriteText, SummariseText, SummariseMacros, Proofreading, TranslateText, ImageDescription, AiGenerateMedia, TranscribeAudio) | v5 | v5 partial: text modes only (query/rewrite/summarise/proofread/translate) via user-supplied OpenAI-compatible endpoint+key; image description, media generation, transcription and summarise-macros not implemented |
| Create chart (CreateChart) | v5 | Chart rendering to image/dialog |
| Mutex lock/unlock (Mutex, MutexEnd) | v5 | Engine concurrency control |
| Samsung Routines integration (SamsungRoutines) | v5 | v5 best-effort intent; routine execution is OEM-controlled |
| Wear OS: notification, prompt, dashboard, complication (AndroidWear, WearOsNotification, WearOsPrompt, WearOsDashboard, WearOsComplication) | v5 | v5 partial: intent bridge only, no Wearable Data Layer/companion app |
| Disable camera (DisableCamera) | v5 | Device-admin camera disable |

---

## 3. Constraints

Constraints gate whether a macro (or an if-branch) may run. Unless noted, these are state checks using the same permissions as the matching trigger.

| Feature | Status | Notes / access needed |
|---|---|---|
| Time of day range (TimeOfDay) | v2 | Clock check |
| Day of week / day of month / month (DayOfWeek, DayOfMonth, MonthOfYear) | v4 | Calendar check |
| Sunrise/sunset relative time (SunsetSunrise) | v4 | Location + solar calculation |
| Battery level range (BatteryLevel) | v2 | Battery broadcast snapshot |
| Charging / external power (ExternalPower) | v2 | Power state (v1 has the trigger) |
| Battery temperature (BatteryTemperature) | v4 | Battery extras |
| Battery saver on (BatterySaverState) | v4 | PowerManager |
| Wi-Fi connected / SSID match (Wifi) | v2 | SSID needs location permission |
| Hotspot on (WifiHotSpot) | v5 | No public state API; privileged |
| Screen on/off (ScreenOnOff) | v2 | PowerManager interactive state |
| Device locked (DeviceLocked) | v4 | KeyguardManager |
| Variable comparison (MacroDroidVariable) | v2 | Engine variables |
| Compare arbitrary values (CompareValue) | v4 | Expression comparison |
| Logic combination AND/OR/NOT (Logic) | v5 | Constraint tree evaluation |
| Bluetooth connected / device (Bluetooth) | v4 | BLUETOOTH_CONNECT |
| Headphones connected (HeadphonesConnection) | v4 | Audio device list |
| Airplane mode (AirplaneMode) | v4 | Settings global read |
| Mobile data on/off (DataOnOff) | v4 | Connectivity state |
| Roaming (IsRoaming, RoamingOnOff) | v4 | Telephony state |
| Cell tower match (CellTower) | v5 | Location permission |
| IP address match (IpAddress) | v4 | Network interfaces |
| VPN active (Vpn) | v4 | Network capabilities |
| NFC on (NFCState) | v4 | Adapter state |
| GPS/location on, location mode (GPSEnabled, LocationMode) | v4 | LocationManager |
| Geofence inside/outside (Geofence) | v5 | Location permission |
| Foreground app match (ActiveApplication) | v4 | Usage-stats access |
| Launcher in foreground (LauncherIsInForeground) | v5 | Usage-stats access |
| App installed (ApplicationInstalled) | v4 | PackageManager query |
| App enabled (AppEnabled) | v4 | PackageManager state |
| In call / phone ringing / speakerphone (InCall, PhoneRinging, SpeakerPhone) | v4 | Telephony/audio state |
| Music active (MusicActive) | v4 | AudioManager isMusicActive |
| Volume level / notification volume (Volume, VolumeLevel, NotificationVolume) | v4 | AudioManager stream levels |
| Brightness level (Brightness) | v4 | Settings system read |
| Light level (LightLevel) | v5 | Light sensor one-shot |
| Proximity near/far (ProximitySensor) | v5 | Proximity sensor |
| Generic sensor value (SensorValue) | v5 | Any sensor |
| Device orientation / face up-down (DeviceOrientation, FaceUpDown) | v5 | Accelerometer |
| Fold angle (FoldAngle) | v5 | Hinge sensor where present |
| Torch on (Torch) | v4 | Torch callback state |
| Camera / microphone in use (CameraInUse, MicrophoneRecording) | v5 | Availability callbacks |
| Clipboard content match (Clipboard) | v5 | Background clipboard restrictions apply |
| Notification present (NotificationPresent) | v5 | Notification-listener access |
| Priority/DND mode (PriorityMode) | v4 | Interruption filter |
| Dark theme (DarkTheme) | v4 | UiMode |
| Auto-rotate / auto-sync (AutoRotate, AutoSync) | v4 | Settings reads |
| Ambient display state (AmbientDisplayState) | v5 | Secure settings, OEM-specific |
| Keyboard showing (KeyboardShowing) | v5 | Accessibility/IME heuristics |
| Android Auto connected (AndroidAuto) | v5 | v5: car-mode (UiMode) proxy, not Android Auto projection state |
| Work profile on (WorkProfile) | v5 | Managed profile state |
| USB device connected / USB tethering (UsbDeviceConnected, USBTethering) | v5 | USB broadcasts; tethering state may need privileged API |
| Data used amount (DataUsed) | v5 | NetworkStats + usage access |
| Calendar busy/free (Calendar) | v4 | READ_CALENDAR |
| Stopwatch running/elapsed (StopWatch) | v5 | Internal timer |
| Time since boot (TimeSinceBoot) | v4 | Elapsed realtime |
| Last macro run time (LastRunTime) | v5 | Engine history |
| Macro enabled / macro running / category enabled / trigger enabled (MacroEnabled, MacroRunning, CategoryEnabled, TriggerEnabled) | v4 | Engine state |
| Invocation method / which trigger fired (InvocationMethod, TriggerThatInvoked, ActionBlockInvocationMethod) | v5 | Engine context |
| Mode active (Mode) | v5 | Own modes concept |
| Floating button/text, drawer, scene, edge-light, camera-circle showing (FloatingButton, FloatingText, DrawerState, CustomScene, EdgeLightShowing, CameraCircleShowing) | v5 | v5: drawer/scene/edge-light/camera-circle exact; floating reports drawer/scene visibility |
| Quick tile state (QuickTileState) | v5 | Own TileService |
| Speaking (TTS active) (SpeakingText) | v5 | v5: tracks the speak_tracked action only, not the older tts action |
| System setting value (SystemSetting) | v4 | Settings provider read |
| Accessibility service state (AccessibilityServiceState) | v4 | Enabled-services list |
| Rooted / ADB-hacked / Shizuku state (IsRooted, IsAdbHacked, ShizukuState) | v5 | Detection only; meaningful with root/Shizuku helper |
| Home Assistant state (HomeAssistantState) | v5 | HA API |
| MQTT topic value (MqttTopicValue) | v5 | Retained MQTT message |
| Wear OS watch connected/state (WearOsWatch) | v5 | v5: Bluetooth-name heuristic, no Wearable Data Layer |

---

## 4. System / Terminal

Engine, app-level, and embedded-terminal capabilities (from our own design plus the open-source Termux component; manifest-level access the reference app declares is reflected as access notes above).

| Feature | Status | Notes / access needed |
|---|---|---|
| Macro engine: trigger → actions, enable/disable per macro | v1 | Foreground service keeps engine alive |
| Multi-action macros (ordered action list) | v2 | v1 macros were effectively single-purpose |
| Variables + `{var}` substitution in text fields | v2 | String/number/boolean; arrays planned |
| Constraints on macros and if-branches | v2 | See §3 |
| Categories + search/filter macro list | v2 | Organisation |
| Import/export macros as JSON | v2 | Share/backup; versioned format |
| Run log (per-macro history, errors) | v2 | Debugging |
| Boot persistence (re-arm triggers after reboot) | v1 | Boot receiver + service restart |
| Battery-optimisation exemption prompt | v3 | REQUEST_IGNORE_BATTERY_OPTIMIZATIONS; needed for reliable triggers |
| Exact-alarm scheduling | v3 | SCHEDULE_EXACT_ALARM (user-granted on Android 14+) |
| Notification-listener helper service | v2 | For notification trigger; user grants access |
| Accessibility helper service | v2 | For UI click/paste, lock, screenshot; user enables |
| Device-admin helper | v3 | Lock screen, failed-login, camera disable |
| Usage-stats helper | v2 | App-launch trigger; user grants access |
| Overlay windows (floating button/text, scenes) | v3 | SYSTEM_ALERT_WINDOW |
| Quick Settings tile + home-screen widgets | v3 | Manual-run entry points |
| Launcher shortcuts | v3 | Run macro from icon long-press |
| Embedded terminal: bash shell | v1 | Termux-based prefix under app data |
| Package manager (`pkg` / apt) for CLI tools | v1 | Packages built for the terminal prefix |
| Python in terminal | v1 | Via pkg; also exposed as a macro action |
| Extra terminal sessions / tabs | v3 | Multiple shell sessions |
| Terminal access to shared storage | v6 | terminal_storage_setup: ~/storage symlinks, permission/all-files-access routes, change trigger + ready constraint |
| Run command from other apps (RUN_COMMAND-style intent) | v5 | Permission-gated external intent |
| Shizuku integration for privileged actions | v4 | User installs/runs Shizuku; unlocks secure-settings, force-stop, etc. |
| Root execution (`su`) for shell actions | v4 | Rooted device only |
| ADB-granted permission helper (WRITE_SECURE_SETTINGS etc.) | v5 | v5 partial: secure_setting_write + adb_hacked constraint + exact grant guidance in errors; no dedicated helper UI |
| Backup/restore all settings + macros | v3 | JSON export covers macros; full backup later |
| Wear OS companion | v6 | intent/message bridge (wear_bridge_send, wear_message_received); no bundled watch app, companion must speak bridge protocol |

---

## 5. Summary counts

Raw inventory size: **222 actions + 137 triggers + 92 constraints = 451** definition files, grouped into the catalog rows below (variants listed per row). System/Terminal rows are our own additions.

| Section | Rows |
|---|---|
| Triggers | 108 |
| Actions | 154 |
| Constraints | 67 |
| System / Terminal | 28 |
| **Total catalog rows** | **357** |

| Status | Rows |
|---|---|
| v1 (implemented) | 25 |
| v2 (implemented) | 65 |
| v3 (implemented) | 25 |
| v4 (implemented) | 102 |
| v5 (implemented) | 132 |
| v6 (implemented) | 5 |
| planned | 0 |
| special (root/accessibility/device-admin/helper/privileged) | 0 |
| infeasible (modern Android, no such access) | 3 |
| **Total** | **357** |

Notes:

- Implemented rows may still need user-granted special access at runtime (accessibility incl. the v5 watcher service, notification listener, usage access, overlay, device-admin, exact alarms, ADB-granted WRITE_SECURE_SETTINGS/READ_LOGS, Shizuku/root, terminal packages for OCR/Java) — stated per row and in V5-ENGINE-NOTES.md.
- Heuristic/proxy/partial v5 rows are named in their Notes; they are not claimed as exact equivalents.
- Only 3 rows are outright `infeasible` for a normal app: power-button press/long-press, home-button long-press, and dial-code interception. Clearing another app's data moved to v5 as a privileged-only action.
- Importer direct conversion is 447/451 raw types (see IMPORT-NOTES.md); the other 4 types (infeasible triggers) import as inert placeholders preserving the original JSON.

---

## 6. v9 detail parity (screens/components audit)

Fine-grained audit against SCAN-REPORT.md; full parity table in
V9-AUDIT-NOTES.md. Original MDAuto code/text/layout only.

| Feature | Status | Notes / access needed |
|---|---|---|
| All-settings screen: 151 functional preference keys, 12 sections, search | v9 | Every key has a real consumer (named per row); 16 pre-existing keys keep original storage |
| Customisable dashboard (stats/clock/battery/favourites/recent/categories/quick actions/shell runner) | v9 | Sections, columns, counts, greeting via dashboard prefs; favourite chips also on Home tab |
| Macro list swipe actions (configurable left/right + threshold) | v9 | Run/edit/duplicate/delete/toggle/favourite/share; multi-select, sort, grouping, paging |
| Categories manager (create/rename/colour/enable-all/disable-all/delete) | v9 | Rename propagates to macros; colours stored per category |
| Scenes library + editor + overlay preview | v9 | Buttons store label to variable + fire scene_event; dim/width/position/style/auto-dismiss prefs; overlay permission for overlay mode |
| Materials browser (icons/wallpapers/sounds/fonts/templates) | v9 | Generic prefix scans (ic_*/wp_*/res-raw/assets) — new materials appear without code changes |
| Quick-settings tiles 9–14 (17 total) | v9 | 14 macro slots + automation + terminal + legacy; bind/label/state/add-to-panel hub |
| Widgets: slider/progress/text/clock/image (9 types total) | v9 | Configure screen per widget; slider writes variable via step buttons; refresh alarm |
| App shortcuts: 3 static + dynamic favourites + pinned | v9 | Count/favourites-only prefs |
| Scheduled auto-backup + rotation | v9 | Interval/keep/Wi-Fi-only/exact-alarm prefs; encrypted export option (AES-GCM) |
| Grouped drawer (29 entries) | v9 | Main/Tools/Library groups over tabs + v8/v9 screens |

## v9 (2026-12-14)
- APK 174,343,756 bytes; bootstraps 108.5MiB, resources.arsc 36.38MiB (36 locales x 6,353 keys), dex 10.69MiB, fonts 2.47, res 2.30, OCR 2.19, PDFBox assets 1.54, help 1.05.
- 254 templates, 306 icons, 36 sounds, 24 wallpapers; 17 QS tiles, 9 widget types, 151 preference keys/12 sections, drawer 29 entries.
- 24 new library-backed actions (PDF/SSH/FTP/MQTT/WebSocket/chart/CSV/XLSX/USB-serial/image-filter/palette/HTML/SMTP/biometric/media-stream/text-escape). Coverage 354/357, importer 447/451 unchanged. Not device-tested.
