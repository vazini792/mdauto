package com.mdauto;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Mapping from imported macro item types (the {@code m_classType} values found
 * in a user's own exported macro/backup JSON) to MDAuto's own item IDs
 * (see {@link Macro#TRIGGERS}, {@link Macro#ACTIONS}, {@link Macro#CONSTRAINTS}).
 *
 * GENERATED FILE - do not hand-edit the table. It was generated
 * programmatically from Appendix A of SCAN-REPORT.md (451 rows: 137 triggers,
 * 222 actions, 92 constraints) by a one-off generator script that:
 *   1. parsed every "| `ClassType` | `kind:proposed_id` |" row, and
 *   2. applied a curated override table mapping a class type to an existing
 *      MDAuto ID only where the semantics genuinely match an implemented
 *      engine feature (validated against the ID arrays in Macro.java).
 * Every other type maps to {@link #PLACEHOLDER} and is imported by
 * {@link Importer} as a disabled, inert placeholder preserving the original
 * JSON, so nothing is silently dropped. Re-run that generation (parse
 * Appendix A + apply overrides) rather than editing rows by hand;
 * tools/test_import.py verifies this table still matches Appendix A.
 *
 * v5: 196 further types mapped onto the v5 engine IDs (402/451 total:
 * 123 triggers, 190 actions, 89 constraints; 49 placeholders remain).
 * v6: 45 further types mapped onto the v6 engine IDs (447/451 total:
 * 133 triggers, 222 actions, 92 constraints). The only placeholders
 * left are the 4 infeasible triggers (DialNumber, HomeButtonLongPress,
 * PowerButtonToggle, PowerButtonLongPress) that modern Android does
 * not deliver to normal apps.
 *
 * v12 structural import (Importer, not this table): the full trigger
 * list, constraints at macro/trigger/action level with OR flags,
 * action labels/goto, trigger-that-invoked by SIGUID, and per-macro
 * local variables now import into the v12 model instead of becoming
 * placeholders/flattened globals. Type coverage is unchanged
 * (447/451); what changed is that multi-trigger and per-item
 * constraint structure survives import.
 *
 * Some mapped types are dynamic: the table holds the nominal MDAuto ID and
 * Importer's hand-tuned field mapper picks the concrete variant from the
 * item's fields (e.g. a screen on/off trigger becomes screen_on or
 * screen_off; a UI-interaction action becomes ui_click, ui_paste, ...).
 *
 * Clean-room note: this is a name-to-name interoperability table for parsing
 * the user's own backup files. No third-party code, strings or assets.
 * Original MDAuto code.
 */
public final class ImportMapping {
    private ImportMapping() {}

    /** Target ID used when MDAuto has no equivalent implemented feature. */
    public static final String PLACEHOLDER = "placeholder";

    public static final int TOTAL = 451;
    public static final int TOTAL_TRIGGERS = 137;
    public static final int TOTAL_ACTIONS = 222;
    public static final int TOTAL_CONSTRAINTS = 92;
    /** Types mapped to a real MDAuto ID (rest are placeholders). */
    public static final int MAPPED = 447;
    public static final int MAPPED_TRIGGERS = 133;
    public static final int MAPPED_ACTIONS = 222;
    public static final int MAPPED_CONSTRAINTS = 92;

    /** One mapping row. */
    public static final class Entry {
        /** "trigger", "action" or "constraint". */
        public final String kind;
        /** Proposed future MDAuto ID from the scan (without kind prefix). */
        public final String proposedId;
        /** Existing MDAuto ID, or {@link #PLACEHOLDER}. */
        public final String mdautoId;
        Entry(String kind, String proposedId, String mdautoId) {
            this.kind = kind; this.proposedId = proposedId; this.mdautoId = mdautoId;
        }
        public boolean isPlaceholder() { return PLACEHOLDER.equals(mdautoId); }
    }

    private static final Map<String, Entry> MAP = new LinkedHashMap<>();
    static {

        // ---- Triggers ----
        put("AccessibilityServiceStateTrigger", "trigger", "accessibility_service_state", "accessibility_state_changed");
        put("ActivityRecognitionTrigger", "trigger", "activity_recognition", "activity_recognition_changed");
        put("AirplaneModeTrigger", "trigger", "airplane_mode", "airplane_on");
        put("AndroidAutoTrigger", "trigger", "android_auto", "android_auto_changed");
        put("AndroidWearTrigger", "trigger", "android_wear", "wear_event");
        put("AppActivityLaunchedTrigger", "trigger", "app_activity_launched", "app_launched");
        put("AppEnabledTrigger", "trigger", "app_enabled", "app_enabled_changed");
        put("ApplicationInstalledRemovedTrigger", "trigger", "application_installed_removed", "app_installed");
        put("ApplicationLaunchedTrigger", "trigger", "application_launched", "app_launched");
        put("AssistantActivatedTrigger", "trigger", "assistant_activated", "assistant_activated");
        put("AutoRotateChangeTrigger", "trigger", "auto_rotate_change", "auto_rotate_on");
        put("AutoSyncChangeTrigger", "trigger", "auto_sync_change", "auto_sync_changed");
        put("BatteryLevelTrigger", "trigger", "battery_level", "battery_low");
        put("BatterySaverTrigger", "trigger", "battery_saver", "battery_saver_on");
        put("BatteryTemperatureTrigger", "trigger", "battery_temperature", "battery_temp_above");
        put("BluetoothBeaconTrigger", "trigger", "bluetooth_beacon", "ble_beacon_seen");
        put("BluetoothTrigger", "trigger", "bluetooth", "bluetooth_connected");
        put("BootTrigger", "trigger", "boot", "device_boot");
        put("CalendarTrigger", "trigger", "calendar", "calendar_soon");
        put("CallActiveTrigger", "trigger", "call_active", "call_active");
        put("CallEndedTrigger", "trigger", "call_ended", "call_ended");
        put("CallMissedTrigger", "trigger", "call_missed", "call_missed");
        put("CameraFlashlightTrigger", "trigger", "camera_flashlight", "torch_on");
        put("CameraInUseTrigger", "trigger", "camera_in_use", "camera_in_use_changed");
        put("CellConnectionTypeChangeTrigger", "trigger", "cell_connection_type_change", "cell_type_changed");
        put("CellTowerTrigger", "trigger", "cell_tower", "cell_tower_changed");
        put("ClipboardChangeTrigger", "trigger", "clipboard_change", "clipboard_changed");
        put("CustomSceneTrigger", "trigger", "custom_scene", "scene_event");
        put("DarkThemeTrigger", "trigger", "dark_theme", "dark_theme_on");
        put("DataOnOffTrigger", "trigger", "data_on_off", "data_on");
        put("DataSMSReceivedTrigger", "trigger", "data_s_m_s_received", "data_sms_received");
        put("DataUsedTrigger", "trigger", "data_used", "data_usage_threshold");
        put("DayDreamTrigger", "trigger", "day_dream", "daydream_changed");
        put("DayTrigger", "trigger", "day", "day_trigger");
        put("DeviceUnlockedTrigger", "trigger", "device_unlocked", "device_unlocked");
        put("DialNumberTrigger", "trigger", "dial_number", PLACEHOLDER);
        put("DockTrigger", "trigger", "dock", "dock_connected");
        put("DrawerOpenCloseTrigger", "trigger", "drawer_open_close", "drawer_changed");
        put("EmailReceivedTrigger", "trigger", "email_received", "email_received");
        put("EmptyTrigger", "trigger", "empty", "manual");
        put("ExternalPowerTrigger", "trigger", "external_power", "charger_on");
        put("FailedLoginTrigger", "trigger", "failed_login", "failed_unlock");
        put("FileChangedTrigger", "trigger", "file_changed", "file_changed");
        put("FileOpenedTrigger", "trigger", "file_opened", "file_opened");
        put("FlipDeviceTrigger", "trigger", "flip_device", "flip_face_up");
        put("FloatingButtonTrigger", "trigger", "floating_button", "floating_button");
        put("FloatingTextClickedTrigger", "trigger", "floating_text_clicked", "floating_text_clicked");
        put("FloatingTextShownHiddenTrigger", "trigger", "floating_text_shown_hidden", "floating_text_shown_hidden");
        put("FoldAngleTrigger", "trigger", "fold_angle", "fold_angle_changed");
        put("GPSEnabledTrigger", "trigger", "g_p_s_enabled", "gps_on");
        put("GeofenceTrigger", "trigger", "geofence", "location_enter");
        put("GoogleAssistantTrigger", "trigger", "google_assistant", "assistant_activated");
        put("HeadphonesTrigger", "trigger", "headphones", "headset_plugged");
        put("HomeAssistantStateTrigger", "trigger", "home_assistant_state", "home_assistant_state_changed");
        put("HomeButtonLongPressTrigger", "trigger", "home_button_long_press", PLACEHOLDER);
        put("HotspotTrigger", "trigger", "hotspot", "hotspot_changed");
        put("HttpServerTrigger", "trigger", "http_server", "webhook");
        put("IncomingCallTrigger", "trigger", "incoming_call", "call_incoming");
        put("IncomingSMSTrigger", "trigger", "incoming_s_m_s", "sms_received");
        put("IntentReceivedTrigger", "trigger", "intent_received", "intent_received");
        put("IpAddressChangeTrigger", "trigger", "ip_address_change", "ip_address_changed");
        put("KeyboardOpenCloseTrigger", "trigger", "keyboard_open_close", "keyboard_changed");
        put("LightSensorTrigger", "trigger", "light_sensor", "light_above");
        put("LinkOpenedTrigger", "trigger", "link_opened", "link_opened");
        put("LocationTrigger", "trigger", "location", "location_enter");
        put("LogcatTrigger", "trigger", "logcat", "logcat_match");
        put("MacroDroidEnabledTrigger", "trigger", "macro_droid_enabled", "automation_toggled");
        put("MacroDroidIconLongPressShortcutTrigger", "trigger", "macro_droid_icon_long_press_shortcut", "icon_shortcut_tapped");
        put("MacroDroidInitialisedTrigger", "trigger", "macro_droid_initialised", "app_initialized");
        put("MacroEnabledTrigger", "trigger", "macro_enabled", "macro_enabled_changed");
        put("MacroErrorTrigger", "trigger", "macro_error", "macro_error");
        put("MacroFinishedTrigger", "trigger", "macro_finished", "macro_finished");
        put("McpTrigger", "trigger", "mcp", "mcp_request");
        put("MediaButtonPressedTrigger", "trigger", "media_button_pressed", "media_button_pressed");
        put("MediaButtonV2Trigger", "trigger", "media_button_v2", "media_button_pressed");
        put("MediaTrackChangedTrigger", "trigger", "media_track_changed", "media_track_changed");
        put("MicrophoneRecordingTrigger", "trigger", "microphone_recording", "mic_in_use_changed");
        put("ModeEnterExitTrigger", "trigger", "mode_enter_exit", "mode_changed");
        put("MqttMessageTrigger", "trigger", "mqtt_message", "mqtt_message");
        put("MusicPlayingTrigger", "trigger", "music_playing", "music_playing_changed");
        put("NFCStateTrigger", "trigger", "n_f_c_state", "nfc_on");
        put("NFCTrigger", "trigger", "n_f_c", "nfc_tag");
        put("NetworkRoamingChangedTrigger", "trigger", "network_roaming_changed", "roaming_changed");
        put("NetworkTransportChangeTrigger", "trigger", "network_transport_change", "network_transport_changed");
        put("NotificationButtonTrigger", "trigger", "notification_button", "notification_button_pressed");
        put("NotificationTrigger", "trigger", "notification", "notification_posted");
        put("OrientationTrigger", "trigger", "orientation", "orientation_portrait");
        put("OutgoingCallTrigger", "trigger", "outgoing_call", "call_outgoing");
        put("PhotoTakenTrigger", "trigger", "photo_taken", "photo_taken");
        put("PowerButtonLongPressTrigger", "trigger", "power_button_long_press", PLACEHOLDER);
        put("PowerButtonToggleTrigger", "trigger", "power_button_toggle", PLACEHOLDER);
        put("PriorityModeTrigger", "trigger", "priority_mode", "priority_mode_changed");
        put("ProcessTextTrigger", "trigger", "process_text", "process_text_received");
        put("ProximityTrigger", "trigger", "proximity", "proximity_near");
        put("QuickSettingsTileTrigger", "trigger", "quick_settings_tile", "tile_tapped");
        put("RegularIntervalTrigger", "trigger", "regular_interval", "interval");
        put("SMSSentTrigger", "trigger", "s_m_s_sent", "sms_sent");
        put("ScreenContentTrigger", "trigger", "screen_content", "screen_content");
        put("ScreenOnOffTrigger", "trigger", "screen_on_off", "screen_on");
        put("ScreenshotContentTrigger", "trigger", "screenshot_content", "screenshot_content");
        put("SensorTrigger", "trigger", "sensor", "sensor_threshold");
        put("ShakeDeviceTrigger", "trigger", "shake_device", "shake");
        put("ShareFileTrigger", "trigger", "share_file", "share_received");
        put("ShareTextTrigger", "trigger", "share_text", "share_received");
        put("ShizukuStoppedTrigger", "trigger", "shizuku_stopped", "shizuku_changed");
        put("ShortcutTrigger", "trigger", "shortcut", "shortcut_tapped");
        put("SignalOnOffTrigger", "trigger", "signal_on_off", "signal_changed");
        put("SilentModeTrigger", "trigger", "silent_mode", "ringer_silent");
        put("SimChangeTrigger", "trigger", "sim_change", "sim_changed");
        put("SleepTrigger", "trigger", "sleep", "sleep_detected");
        put("SpotifyTrigger", "trigger", "spotify", "spotify_playback_changed");
        put("StopwatchTrigger", "trigger", "stopwatch", "stopwatch_elapsed");
        put("SunriseSunsetTrigger", "trigger", "sunrise_sunset", "sunrise");
        put("SwipeTrigger", "trigger", "swipe", "swipe_gesture");
        put("SystemLogTrigger", "trigger", "system_log", "logcat_match");
        put("SystemSettingTrigger", "trigger", "system_setting", "system_setting_changed");
        put("SystemTimeTrigger", "trigger", "system_time", "time");
        put("TimerTrigger", "trigger", "timer", "timer_elapsed");
        put("ToastTrigger", "trigger", "toast", "toast_shown");
        put("UIClickTrigger", "trigger", "u_i_click", "ui_clicked");
        put("USBTetheringTrigger", "trigger", "u_s_b_tethering", "usb_tethering_changed");
        put("UsbDeviceConnectionTrigger", "trigger", "usb_device_connection", "usb_connected");
        put("VariableTrigger", "trigger", "variable", "variable_changed");
        put("VolumeButtonTrigger", "trigger", "volume_button", "volume_button_pressed");
        put("VolumeLongPressTrigger", "trigger", "volume_long_press", "volume_long_press");
        put("VpnTrigger", "trigger", "vpn", "vpn_on");
        put("WearOSComplicationClickTrigger", "trigger", "wear_o_s_complication_click", "wear_event");
        put("WearOsActivityTrigger", "trigger", "wear_os_activity", "wear_event");
        put("WearOsFallDetectedTrigger", "trigger", "wear_os_fall_detected", "wear_event");
        put("WearOsWatchStateTrigger", "trigger", "wear_os_watch_state", "wear_event");
        put("WeatherTrigger", "trigger", "weather", "weather_changed");
        put("WebHook2wayTrigger", "trigger", "web_hook2way", "webhook");
        put("WebHookTrigger", "trigger", "web_hook", "webhook");
        put("WiFiConnectionTrigger", "trigger", "wi_fi_connection", "wifi_on");
        put("WidgetPressedTrigger", "trigger", "widget_pressed", "widget_tapped");
        put("WifiSSIDTrigger", "trigger", "wifi_s_s_i_d", "wifi_on");
        put("WorkProfileTrigger", "trigger", "work_profile", "work_profile_changed");
        // ---- Actions ----
        put("AccessibilityServiceAction", "action", "accessibility_service", "accessibility_service_toggle");
        put("ActionBlockAction", "action", "action_block", "run_block");
        put("AddCalendarEntryAction", "action", "add_calendar_entry", "calendar_add");
        put("AiGenerateMediaAction", "action", "ai_generate_media", "ai_extended");
        put("AiLlmQueryAction", "action", "ai_llm_query", "ai_text");
        put("AmbientDisplayAction", "action", "ambient_display", "ambient_display_set");
        put("AndroidShortcutsAction", "action", "android_shortcuts", "launch_shortcut");
        put("AndroidWearAction", "action", "android_wear", "wear_send");
        put("AnimationOverlayAction", "action", "animation_overlay", "animation_overlay");
        put("AnswerCallAction", "action", "answer_call", "answer_call");
        put("ArrayManipulationAction", "action", "array_manipulation", "var_op");
        put("AuthenticateUserAction", "action", "authenticate_user", "biometric_auth");
        put("BatterySaverAction", "action", "battery_saver", "battery_saver_set");
        put("BlockTouchesAction", "action", "block_touches", "block_touches");
        put("BluetoothTetheringAction", "action", "bluetooth_tethering", "set_bluetooth_tethering");
        put("BreakFromLoopAction", "action", "break_from_loop", "break_loop");
        put("BubbleNotificationAction", "action", "bubble_notification", "notification");
        put("CameraFlashLightAction", "action", "camera_flash_light", "flashlight");
        put("CameraNotificationCircleAction", "action", "camera_notification_circle", "camera_circle");
        put("CancelActiveMacroAction", "action", "cancel_active_macro", "cancel_active_macro");
        put("CaptureNextClickXYAction", "action", "capture_next_click_x_y", "capture_next_tap");
        put("CarModeAction", "action", "car_mode", "car_mode_set");
        put("CheckImageOnScreenAction", "action", "check_image_on_screen", "check_image_screen");
        put("CheckPixelColorAction", "action", "check_pixel_color", "check_pixel_color");
        put("CheckTextInScreenshotAction", "action", "check_text_in_screenshot", "check_text_screenshot");
        put("CheckTextOnScreenAction", "action", "check_text_on_screen", "check_text_screen");
        put("ClearAppDataAction", "action", "clear_app_data", "clear_app_data_privileged");
        put("ClearCallLogAction", "action", "clear_call_log", "clear_call_log");
        put("ClearDialogAction", "action", "clear_dialog", "clear_dialog");
        put("ClearDictionaryArrayEntryAction", "action", "clear_dictionary_array_entry", "var_op");
        put("ClearLogAction", "action", "clear_log", "clear_log");
        put("ClearNotificationsAction", "action", "clear_notifications", "notification_clear");
        put("ClearVariablesAction", "action", "clear_variables", "clear_variables");
        put("ClipboardAction", "action", "clipboard", "clipboard");
        put("CloseApplicationAction", "action", "close_application", "force_stop_app");
        put("ConfigureAppNotificationsAction", "action", "configure_app_notifications", "app_notification_settings");
        put("ConfigureWidgetButtonAction", "action", "configure_widget_button", "configure_widget_button");
        put("ConfirmDialogAction", "action", "confirm_dialog", "dialog");
        put("ConfirmNextAction", "action", "confirm_next", "confirm_next");
        put("ConnectivityCheckAction", "action", "connectivity_check", "connectivity_check");
        put("ContactViaAppAction", "action", "contact_via_app", "contact_via_app");
        put("ContinueLoopAction", "action", "continue_loop", "continue_loop");
        put("ControlMediaAction", "action", "control_media", "media_control");
        put("CreateChartAction", "action", "create_chart", "create_chart");
        put("CustomSceneAction", "action", "custom_scene", "scene_dialog");
        put("DarkThemeAction", "action", "dark_theme", "dark_theme_set");
        put("DayDreamAction", "action", "day_dream", "daydream_start");
        put("DeleteVariableAction", "action", "delete_variable", "delete_var");
        put("DimScreenAction", "action", "dim_screen", "dim_screen");
        put("DisableAppAction", "action", "disable_app", "disable_app");
        put("DisableCameraAction", "action", "disable_camera", "disable_camera");
        put("DisableCategoryAction", "action", "disable_category", "disable_category");
        put("DisableMacroAction", "action", "disable_macro", "disable_macro");
        put("DisableMacroDroidAction", "action", "disable_macro_droid", "app_setting");
        put("DisableTriggerAction", "action", "disable_trigger", "disable_trigger");
        put("DisplayDensityAction", "action", "display_density", "display_density_set");
        put("EdgeLightingAction", "action", "edge_lighting", "edge_light");
        put("ElseAction", "action", "else", "else");
        put("ElseIfConditionAction", "action", "else_if_condition", "else");
        put("ElseIfConfirmedThenAction", "action", "else_if_confirmed_then", "else_if_confirmed");
        put("EncryptDecryptTextAction", "action", "encrypt_decrypt_text", "encrypt_text");
        put("EndIfAction", "action", "end_if", "endif");
        put("EndLoopAction", "action", "end_loop", "end_loop");
        put("ExpandCollapseStatusBarAction", "action", "expand_collapse_status_bar", "global_action");
        put("ExportMacrosAction", "action", "export_macros", "export_macros");
        put("FileOperationAllFilesAction", "action", "file_operation_all_files", "file_copy");
        put("FloatingButtonConfigureAction", "action", "floating_button_configure", "floating_button");
        put("FloatingTextAction", "action", "floating_text", "floating_text");
        put("FontScaleAction", "action", "font_scale", "font_scale_set");
        put("ForceLocationUpdateAction", "action", "force_location_update", "force_location");
        put("ForceMacroRunAction", "action", "force_macro_run", "run_macro");
        put("ForceScreenRotationAction", "action", "force_screen_rotation", "force_rotation");
        put("ForwardSMSAction", "action", "forward_s_m_s", "forward_sms");
        put("GenerateQRCodeAction", "action", "generate_q_r_code", "qr_generate");
        put("GetCalendarEventsAction", "action", "get_calendar_events", "get_calendar");
        put("GetContactsAction", "action", "get_contacts", "contacts_lookup");
        put("GetDataUsedAction", "action", "get_data_used", "data_used");
        put("GetInstalledAppsAction", "action", "get_installed_apps", "installed_apps");
        put("GetLightLevelAction", "action", "get_light_level", "sensor_read");
        put("GetNotificationsAction", "action", "get_notifications", "get_notifications");
        put("GetTextByViewIdAction", "action", "get_text_by_view_id", "read_screen");
        put("GetUiLayoutAction", "action", "get_ui_layout", "read_screen");
        put("HeadsUpNotificationsAction", "action", "heads_up_notifications", "heads_up_notifications");
        put("HideSceneAction", "action", "hide_scene", "scene_show");
        put("HomeAssistantCallAction", "action", "home_assistant_call", "home_assistant");
        put("HttpRequestAction", "action", "http_request", "http_request");
        put("HttpServerResponseAction", "action", "http_server_response", "http_response");
        put("IfConditionAction", "action", "if_condition", "if");
        put("IfConfirmedThenAction", "action", "if_confirmed_then", "if_confirmed");
        put("ImageDescriptionAction", "action", "image_description", "ai_extended");
        put("ImmersiveModeAction", "action", "immersive_mode", "immersive_mode");
        put("ImportMacrosAction", "action", "import_macros", "import_macros");
        put("InputKeyEventAction", "action", "input_key_event", "key_event");
        put("InvertColoursAction", "action", "invert_colours", "invert_colors_set");
        put("IterateDictionaryAction", "action", "iterate_dictionary", "loop");
        put("JavaAction", "action", "java", "java_code");
        put("JavaScriptAction", "action", "java_script", "javascript");
        put("JsonOutputAction", "action", "json_output", "json_output");
        put("JsonParseAction", "action", "json_parse", "json_parse");
        put("KeepAwakeAction", "action", "keep_awake", "screen_wake");
        put("KillBackgroundAppAction", "action", "kill_background_app", "kill_background");
        put("LaunchActivityAction", "action", "launch_activity", "open_app");
        put("LaunchAppActivityAction", "action", "launch_app_activity", "open_activity");
        put("LaunchHomeScreenAction", "action", "launch_home_screen", "global_action");
        put("LaunchShortcutAction", "action", "launch_shortcut", "launch_shortcut");
        put("LogAction", "action", "log", "log_action");
        put("LoopAction", "action", "loop", "loop");
        put("MacroDroidDrawerAction", "action", "macro_droid_drawer", "drawer_show");
        put("MacroDroidNotificationTextAction", "action", "macro_droid_notification_text", "persistent_notification");
        put("MacroDroidSettingAction", "action", "macro_droid_setting", "app_setting");
        put("MakeCallAction", "action", "make_call", "make_call");
        put("McpResponseAction", "action", "mcp_response", "mcp_respond");
        put("MessageDialogAction", "action", "message_dialog", "dialog");
        put("MqttPublishAction", "action", "mqtt_publish", "mqtt_publish");
        put("MuteMicrophoneAction", "action", "mute_microphone", "mute_mic");
        put("MutexAction", "action", "mutex", "mutex_lock");
        put("MutexEndAction", "action", "mutex_end", "mutex_unlock");
        put("NotificationAction", "action", "notification", "notification");
        put("NotificationInteractionAction", "action", "notification_interaction", "notification_click");
        put("NotificationReplyAction", "action", "notification_reply", "notification_reply");
        put("OCRAction", "action", "o_c_r", "ocr_image");
        put("OpenCallLogAction", "action", "open_call_log", "open_call_log");
        put("OpenFileAction", "action", "open_file", "send_intent");
        put("OpenLastPhotoAction", "action", "open_last_photo", "open_last_photo");
        put("OpenMacroDroidLogAction", "action", "open_macro_droid_log", "open_log");
        put("OpenWebPageAction", "action", "open_web_page", "open_url");
        put("OptionDialogAction", "action", "option_dialog", "dialog");
        put("OverlayDialogAction", "action", "overlay_dialog", "scene_dialog");
        put("PauseAction", "action", "pause", "wait");
        put("PinUnlockAction", "action", "pin_unlock", "pin_unlock");
        put("PlaySoundAction", "action", "play_sound", "play_sound");
        put("PressBackAction", "action", "press_back", "global_action");
        put("ProofreadingAction", "action", "proofreading", "ai_text");
        put("ReadFileAction", "action", "read_file", "file_read");
        put("ReadQRCodeAction", "action", "read_q_r_code", "read_qr");
        put("ReadScreenContentsAction", "action", "read_screen_contents", "read_screen");
        put("ReadScreenshotContentsAction", "action", "read_screenshot_contents", "screenshot_ocr");
        put("ReadSoundLevelAction", "action", "read_sound_level", "sound_level");
        put("RebootAction", "action", "reboot", "reboot_device");
        put("RecordMicrophoneAction", "action", "record_microphone", "record_audio");
        put("RecordVideoAction", "action", "record_video", "record_video");
        put("RefreshWidgetAction", "action", "refresh_widget", "widget_refresh");
        put("RejectCallAction", "action", "reject_call", "reject_call");
        put("ReplaceSelectedTextAction", "action", "replace_selected_text", "replace_selected_text");
        put("RestoreNotificationsAction", "action", "restore_notifications", "restore_notifications");
        put("RewriteTextAction", "action", "rewrite_text", "ai_text");
        put("SamsungRoutinesAction", "action", "samsung_routines", "samsung_routine");
        put("SayTimeAction", "action", "say_time", "say_time");
        put("ScreenOnAction", "action", "screen_on", "screen_wake");
        put("SecureSettingsAction", "action", "secure_settings", "secure_setting_write");
        put("SelectionDialogAction", "action", "selection_dialog", "dialog");
        put("SendDataSMSAction", "action", "send_data_s_m_s", "send_data_sms");
        put("SendEmailAction", "action", "send_email", "email");
        put("SendIntentAction", "action", "send_intent", "send_intent");
        put("SendSMSAction", "action", "send_s_m_s", "send_sms");
        put("SensorReadAction", "action", "sensor_read", "sensor_read");
        put("SetAirplaneModeAction", "action", "set_airplane_mode", "set_airplane_mode");
        put("SetAlarmClockAction", "action", "set_alarm_clock", "set_alarm");
        put("SetAutoRotateAction", "action", "set_auto_rotate", "auto_rotate");
        put("SetAutoSyncAction", "action", "set_auto_sync", "auto_sync");
        put("SetBluetoothAction", "action", "set_bluetooth", "bluetooth_toggle");
        put("SetBrightnessAction", "action", "set_brightness", "brightness");
        put("SetDataAction", "action", "set_data", "set_mobile_data");
        put("SetDigitalAssistantAction", "action", "set_digital_assistant", "set_assistant");
        put("SetGPSAction", "action", "set_g_p_s", "set_gps_mode");
        put("SetHotspotAction", "action", "set_hotspot", "set_hotspot");
        put("SetKeyboardAction", "action", "set_keyboard", "set_keyboard");
        put("SetKeyguardAction", "action", "set_keyguard", "lock_screen");
        put("SetLanguageAction", "action", "set_language", "set_language");
        put("SetLocationModeAction", "action", "set_location_mode", "set_gps_mode");
        put("SetLocationUpdateRateAction", "action", "set_location_update_rate", "set_location_update_rate");
        put("SetMacroDroidIconAction", "action", "set_macro_droid_icon", "set_app_icon");
        put("SetModeAction", "action", "set_mode", "set_mode");
        put("SetNFCAction", "action", "set_n_f_c", "set_nfc");
        put("SetNotificationBarIconAction", "action", "set_notification_bar_icon", "set_notification_icon");
        put("SetNotificationSoundAction", "action", "set_notification_sound", "set_notification_sound");
        put("SetPriorityMode", "action", "set_priority_mode", "dnd");
        put("SetQuickSettingsStateAction", "action", "set_quick_settings_state", "tile_state");
        put("SetRingtoneAction", "action", "set_ringtone", "set_ringtone");
        put("SetScreenTimeoutAction", "action", "set_screen_timeout", "screen_timeout");
        put("SetVariableAction", "action", "set_variable", "set_var");
        put("SetVibrateAction", "action", "set_vibrate", "vibrate");
        put("SetVolumeAction", "action", "set_volume", "volume");
        put("SetWallpaperAction", "action", "set_wallpaper", "set_wallpaper");
        put("SetWifiAction", "action", "set_wifi", "wifi_toggle");
        put("ShareLocationAction", "action", "share_location", "share_location");
        put("ShareTextAction", "action", "share_text", "share_text");
        put("ShellScriptAction", "action", "shell_script", "shell");
        put("ShowVolumePopupAction", "action", "show_volume_popup", "show_volume_popup");
        put("SilentModeVibrateOffAction", "action", "silent_mode_vibrate_off", "silent_vibrate");
        put("SpeakTextAction", "action", "speak_text", "tts");
        put("SpeakerPhoneAction", "action", "speaker_phone", "speakerphone");
        put("StopWatchAction", "action", "stop_watch", "stopwatch");
        put("SummariseMacrosAction", "action", "summarise_macros", "ai_extended");
        put("SummariseTextAction", "action", "summarise_text", "ai_text");
        put("SyncAccountAction", "action", "sync_account", "sync_now");
        put("SystemSettingAction", "action", "system_setting", "secure_setting_write");
        put("TakePictureAction", "action", "take_picture", "take_photo");
        put("TakeScreenshotAction", "action", "take_screenshot", "screenshot");
        put("TerminateRunningAction", "action", "terminate_running", "terminate_running");
        put("TextManipulationAction", "action", "text_manipulation", "regex_replace");
        put("ToastAction", "action", "toast", "toast");
        put("TranscribeAudioAction", "action", "transcribe_audio", "ai_extended");
        put("TranslateTextAction", "action", "translate_text", "ai_text");
        put("UDPCommandAction", "action", "u_d_p_command", "udp_send");
        put("UIInteractionAction", "action", "u_i_interaction", "ui_click");
        put("USBTetheringAction", "action", "u_s_b_tethering", "set_usb_tethering");
        put("UpdateClipboardAction", "action", "update_clipboard", "clipboard");
        put("UploadPhotoAction", "action", "upload_photo", "upload_file");
        put("VibrateAction", "action", "vibrate", "vibrate");
        put("VoiceInputAction", "action", "voice_input", "voice_input");
        put("VoiceSearchAction", "action", "voice_search", "voice_search");
        put("VolumeIncrementDecrementAction", "action", "volume_increment_decrement", "volume_increment");
        put("WaitUntilTriggerAction", "action", "wait_until_trigger", "wait_until");
        put("WearOsComplicationAction", "action", "wear_os_complication", "wear_send");
        put("WearOsDashboardAction", "action", "wear_os_dashboard", "wear_send");
        put("WearOsNotificationAction", "action", "wear_os_notification", "wear_send");
        put("WearOsPromptAction", "action", "wear_os_prompt", "wear_send");
        put("WebHook2wayResponseAction", "action", "web_hook2way_response", "http_response");
        put("WhatsAppAction", "action", "whats_app", "contact_via_app");
        put("WifiSSIDScanAction", "action", "wifi_s_s_i_d_scan", "wifi_scan");
        put("WriteToFileAction", "action", "write_to_file", "file_write");
        // ---- Constraints ----
        put("AccessibilityServiceStateConstraint", "constraint", "accessibility_service_state", "accessibility_on");
        put("ActionBlockInvocationMethodConstraint", "constraint", "action_block_invocation_method", "invocation_is");
        put("ActiveApplicationConstraint", "constraint", "active_application", "foreground_app");
        put("AirplaneModeConstraint", "constraint", "airplane_mode", "airplane_mode");
        put("AmbientDisplayStateConstraint", "constraint", "ambient_display_state", "ambient_display_on");
        put("AndroidAutoConstraint", "constraint", "android_auto", "android_auto_connected");
        put("AppEnabledConstraint", "constraint", "app_enabled", "app_enabled");
        put("ApplicationInstalledConstraint", "constraint", "application_installed", "app_installed");
        put("AutoRotateConstraint", "constraint", "auto_rotate", "auto_rotate");
        put("AutoSyncConstraint", "constraint", "auto_sync", "auto_sync_on");
        put("BatteryLevelConstraint", "constraint", "battery_level", "battery_gte");
        put("BatterySaverStateConstraint", "constraint", "battery_saver_state", "battery_saver");
        put("BatteryTemperatureConstraint", "constraint", "battery_temperature", "battery_temp_gte");
        put("BluetoothConstraint", "constraint", "bluetooth", "bt_connected");
        put("BrightnessConstraint", "constraint", "brightness", "brightness_gte");
        put("CalendarConstraint", "constraint", "calendar", "calendar_busy");
        put("CameraCircleShowingConstraint", "constraint", "camera_circle_showing", "overlay_showing");
        put("CameraInUseConstraint", "constraint", "camera_in_use", "camera_in_use");
        put("CategoryEnabledConstraint", "constraint", "category_enabled", "category_enabled");
        put("CellTowerConstraint", "constraint", "cell_tower", "cell_tower_match");
        put("ClipboardConstraint", "constraint", "clipboard", "clipboard_match");
        put("CompareValueConstraint", "constraint", "compare_value", "var_compare");
        put("CustomSceneConstraint", "constraint", "custom_scene", "overlay_showing");
        put("DarkThemeConstraint", "constraint", "dark_theme", "dark_theme");
        put("DataOnOffConstraint", "constraint", "data_on_off", "mobile_data");
        put("DataUsedConstraint", "constraint", "data_used", "data_used_amount");
        put("DayOfMonthConstraint", "constraint", "day_of_month", "day_of_month");
        put("DayOfWeekConstraint", "constraint", "day_of_week", "day_of_week");
        put("DeviceLockedConstraint", "constraint", "device_locked", "device_locked");
        put("DeviceOrientationConstraint", "constraint", "device_orientation", "device_orientation_is");
        put("DrawerStateConstraint", "constraint", "drawer_state", "overlay_showing");
        put("EdgeLightShowingConstraint", "constraint", "edge_light_showing", "overlay_showing");
        put("ExternalPowerConstraint", "constraint", "external_power", "charging");
        put("FaceUpDownConstraint", "constraint", "face_up_down", "device_orientation_is");
        put("FloatingButtonConstraint", "constraint", "floating_button", "floating_button_showing");
        put("FloatingTextConstraint", "constraint", "floating_text", "floating_text_showing");
        put("FoldAngleConstraint", "constraint", "fold_angle", "fold_angle_is");
        put("GPSEnabledConstraint", "constraint", "g_p_s_enabled", "gps_on");
        put("GeofenceConstraint", "constraint", "geofence", "geofence_state");
        put("HeadphonesConnectionConstraint", "constraint", "headphones_connection", "headphones_connected");
        put("HomeAssistantStateConstraint", "constraint", "home_assistant_state", "home_assistant_state_is");
        put("InCallConstraint", "constraint", "in_call", "in_call");
        put("InvocationMethodConstraint", "constraint", "invocation_method", "invocation_is");
        put("IpAddressConstraint", "constraint", "ip_address", "ip_match");
        put("IsAdbHackedConstraint", "constraint", "is_adb_hacked", "adb_hacked");
        put("IsRoamingConstraint", "constraint", "is_roaming", "roaming");
        put("IsRootedConstraint", "constraint", "is_rooted", "is_rooted");
        put("KeyboardShowingConstraint", "constraint", "keyboard_showing", "keyboard_showing");
        put("LastRunTimeConstraint", "constraint", "last_run_time", "last_run_age");
        put("LauncherIsInForegroundConstraint", "constraint", "launcher_is_in_foreground", "launcher_foreground");
        put("LightLevelConstraint", "constraint", "light_level", "light_level");
        put("LocationModeConstraint", "constraint", "location_mode", "system_setting");
        put("LogicConstraint", "constraint", "logic", "logic");
        put("MacroDroidVariableConstraint", "constraint", "macro_droid_variable", "var_compare");
        put("MacroEnabledConstraint", "constraint", "macro_enabled", "macro_enabled");
        put("MacroRunningConstraint", "constraint", "macro_running", "macro_running");
        put("MicrophoneRecordingConstraint", "constraint", "microphone_recording", "mic_in_use");
        put("ModeConstraint", "constraint", "mode", "mode_active");
        put("MonthOfYearConstraint", "constraint", "month_of_year", "month");
        put("MqttTopicValueConstraint", "constraint", "mqtt_topic_value", "mqtt_topic_value_is");
        put("MusicActiveConstraint", "constraint", "music_active", "music_active");
        put("NFCStateConstraint", "constraint", "n_f_c_state", "nfc_on");
        put("NotificationPresentConstraint", "constraint", "notification_present", "notification_present");
        put("NotificationVolumeConstraint", "constraint", "notification_volume", "notification_volume");
        put("PhoneRingingConstraint", "constraint", "phone_ringing", "in_call");
        put("PriorityModeConstraint", "constraint", "priority_mode", "dnd_on");
        put("ProximitySensorConstraint", "constraint", "proximity_sensor", "proximity_state");
        put("QuickTileStateConstraint", "constraint", "quick_tile_state", "tile_state_is");
        put("RoamingOnOffConstraint", "constraint", "roaming_on_off", "roaming_setting");
        put("ScreenOnOffConstraint", "constraint", "screen_on_off", "screen_on");
        put("SensorValueConstraint", "constraint", "sensor_value", "sensor_value");
        put("ShizukuStateConstraint", "constraint", "shizuku_state", "shizuku_state");
        put("SignalOnOffConstraint", "constraint", "signal_on_off", "signal_level");
        put("SpeakerPhoneConstraint", "constraint", "speaker_phone", "speakerphone_on");
        put("SpeakingTextConstraint", "constraint", "speaking_text", "speaking");
        put("StopWatchConstraint", "constraint", "stop_watch", "stopwatch_state");
        put("SunsetSunriseConstraint", "constraint", "sunset_sunrise", "daytime");
        put("SystemSettingConstraint", "constraint", "system_setting", "system_setting");
        put("TimeOfDayConstraint", "constraint", "time_of_day", "time_range");
        put("TimeSinceBootConstraint", "constraint", "time_since_boot", "time_since_boot_gte");
        put("TorchConstraint", "constraint", "torch", "torch_on");
        put("TriggerEnabledConstraint", "constraint", "trigger_enabled", "trigger_enabled");
        put("TriggerThatInvokedConstraint", "constraint", "trigger_that_invoked", "invocation_is");
        put("USBTetheringConstraint", "constraint", "u_s_b_tethering", "usb_tethering_on");
        put("UsbDeviceConnectedConstraint", "constraint", "usb_device_connected", "usb_device_connected");
        put("VolumeConstraint", "constraint", "volume", "ringer_mode_is");
        put("VolumeLevelConstraint", "constraint", "volume_level", "volume_gte");
        put("VpnConstraint", "constraint", "vpn", "vpn_active");
        put("WearOsWatchConstraint", "constraint", "wear_os_watch", "wear_connected");
        put("WifiConstraint", "constraint", "wifi", "wifi_connected");
        put("WifiHotSpotConstraint", "constraint", "wifi_hot_spot", "hotspot_on");
        put("WorkProfileConstraint", "constraint", "work_profile", "work_profile_on");
    }

    private static void put(String classType, String kind, String proposedId, String mdautoId) {
        MAP.put(classType, new Entry(kind, proposedId, mdautoId));
    }

    /** All 451 entries, keyed by m_classType, in Appendix A order. */
    public static Map<String, Entry> all() { return Collections.unmodifiableMap(MAP); }

    /** Entry for a class type, or null if unknown (future/newer types). */
    public static Entry lookup(String classType) {
        return classType == null ? null : MAP.get(classType);
    }

    /** True if the type converts to a real MDAuto ID (not a placeholder). */
    public static boolean isMapped(String classType) {
        Entry e = lookup(classType);
        return e != null && !e.isPlaceholder();
    }
}
