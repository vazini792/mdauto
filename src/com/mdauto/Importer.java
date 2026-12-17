package com.mdauto;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Imports macros from a user's own exported macro / backup JSON
 * (single ".macro" file, export wrapper, or a best-effort full-backup
 * container) into MDAuto's own macro model. See IMPORT-NOTES.md.
 *
 * Clean-room interoperability: this only parses the user's own backup data
 * (item type names in {@code m_classType}, field names, variable values) and
 * converts it to MDAuto's original IDs/params. No third-party code, strings
 * or assets are copied.
 *
 * Conversion policy:
 *  - Types with a real MDAuto equivalent (see {@link ImportMapping}) are
 *    converted, hand-tuned for the common types ({@link #HAND_TUNED}) and
 *    via a generic known-field mapper for the rest.
 *  - Everything else becomes an inert {@code placeholder} action/constraint
 *    (param = original type, param2 = original JSON verbatim) so nothing is
 *    silently dropped and the original can be inspected / re-exported.
 *    The engine reports placeholders as "Unknown action" and skips unknown
 *    constraints, so they never run anything.
 *  - A macro whose trigger cannot be converted is imported disabled with a
 *    manual trigger, so it cannot fire unexpectedly.
 *  - Disabled source items import disabled (per-action flag since v11;
 *    per-trigger/per-constraint flags since v12), preserving
 *    "this must not run" semantics without losing the item.
 *  - v12 model depth: the full trigger list imports as an OR trigger
 *    group (reference semantics; AND groups are an MDAuto editor
 *    feature), constraints import at macro/trigger/action level with
 *    their OR flag, action labels (actionLabel) and goto actions map
 *    to the whole-macro label registry, and TriggerThatInvoked
 *    constraints map to invocation_is by trigger SIGUID.
 *  - Local variables stay per-macro locals (v12), with declared type
 *    and initial value; {lv=name} references stay local, {v=name}
 *    stays global. Dictionary/array indexing in magic text is kept.
 *
 * Original MDAuto code.
 */
public final class Importer {
    private Importer() {}

    /** Action type used for unconverted items. Not in Macro.ACTIONS. */
    public static final String PLACEHOLDER_TYPE = ImportMapping.PLACEHOLDER;

    /** Class types with hand-tuned field mappers below (445 types). */
    public static final String[] HAND_TUNED = {
            // triggers (30)
            "EmptyTrigger", "SystemTimeTrigger", "BatteryLevelTrigger",
            "ExternalPowerTrigger", "WiFiConnectionTrigger", "WifiSSIDTrigger",
            "ScreenOnOffTrigger", "IncomingSMSTrigger", "IncomingCallTrigger",
            "OutgoingCallTrigger", "CallEndedTrigger", "NotificationTrigger",
            "ApplicationLaunchedTrigger", "BluetoothTrigger", "HeadphonesTrigger",
            "ShakeDeviceTrigger", "LightSensorTrigger", "ProximityTrigger",
            "GeofenceTrigger", "CalendarTrigger", "NFCTrigger",
            "AirplaneModeTrigger", "BootTrigger", "RegularIntervalTrigger",
            "SunriseSunsetTrigger", "WebHookTrigger", "FileChangedTrigger",
            "WidgetPressedTrigger", "QuickSettingsTileTrigger",
            "FloatingButtonTrigger",
            // actions (59)
            "LaunchActivityAction", "LaunchAppActivityAction", "PauseAction",
            "UIInteractionAction", "ToastAction", "NotificationAction",
            "VibrateAction", "CameraFlashLightAction", "OpenWebPageAction",
            "HttpRequestAction", "ShellScriptAction", "SetVolumeAction",
            "SetBrightnessAction", "SetScreenTimeoutAction", "SetWifiAction",
            "SetBluetoothAction", "SetPriorityMode", "SendSMSAction",
            "MakeCallAction", "SendEmailAction", "SpeakTextAction",
            "ClipboardAction", "UpdateClipboardAction", "TakeScreenshotAction",
            "TakePictureAction", "RecordMicrophoneAction", "SetWallpaperAction",
            "AddCalendarEntryAction", "GetContactsAction", "WriteToFileAction",
            "ReadFileAction", "FileOperationAllFilesAction", "JsonParseAction",
            "TextManipulationAction", "SetVariableAction", "MessageDialogAction",
            "ConfirmDialogAction", "OptionDialogAction", "PlaySoundAction",
            "ControlMediaAction", "PressBackAction",
            "ExpandCollapseStatusBarAction", "ForceMacroRunAction",
            "ActionBlockAction", "DisableMacroAction", "IfConditionAction",
            "LaunchHomeScreenAction", "ElseAction", "ElseIfConditionAction",
            "EndIfAction", "LoopAction", "EndLoopAction",
            "BreakFromLoopAction", "ContinueLoopAction",
            "FloatingButtonConfigureAction", "CustomSceneAction",
            "ArrayManipulationAction", "ClearDictionaryArrayEntryAction",
            "IterateDictionaryAction",
            // constraints (8)
            "BatteryLevelConstraint", "WifiConstraint", "ScreenOnOffConstraint",
            "ExternalPowerConstraint", "TimeOfDayConstraint",
            "DayOfWeekConstraint", "MacroDroidVariableConstraint",
            "CompareValueConstraint",
            // v4 triggers/actions/constraints
            "BatteryTemperatureTrigger", "BatterySaverTrigger", "DeviceUnlockedTrigger", "ApplicationInstalledRemovedTrigger", "NFCStateTrigger", "GPSEnabledTrigger", "UsbDeviceConnectionTrigger", "DarkThemeTrigger", "AutoRotateChangeTrigger", "SilentModeTrigger", "DockTrigger", "DataOnOffTrigger", "VpnTrigger", "FlipDeviceTrigger", "OrientationTrigger", "SensorTrigger", "PhotoTakenTrigger", "CameraFlashlightTrigger", "VariableTrigger", "MacroFinishedTrigger", "MacroErrorTrigger", "IntentReceivedTrigger", "ClipboardChangeTrigger", "CallActiveTrigger", "CallMissedTrigger", "SayTimeAction", "VoiceInputAction", "ForwardSMSAction", "SpeakerPhoneAction", "MuteMicrophoneAction", "OpenCallLogAction", "ClearVariablesAction", "DeleteVariableAction", "DisableCategoryAction", "SetAutoRotateAction", "SetAutoSyncAction", "ScreenOnAction", "DimScreenAction", "InputKeyEventAction", "ReadScreenContentsAction", "CheckTextOnScreenAction", "ClearNotificationsAction", "NotificationInteractionAction", "GetNotificationsAction", "FloatingTextAction", "KillBackgroundAppAction", "ConfigureAppNotificationsAction", "GetInstalledAppsAction", "SendIntentAction", "ShareTextAction", "OpenLastPhotoAction", "AuthenticateUserAction", "SetAlarmClockAction", "StopWatchAction", "SyncAccountAction", "SetRingtoneAction", "SetQuickSettingsStateAction", "RefreshWidgetAction", "ConnectivityCheckAction", "WifiSSIDScanAction", "GetDataUsedAction", "SensorReadAction", "ReadSoundLevelAction", "ForceLocationUpdateAction", "EncryptDecryptTextAction", "JavaScriptAction", "UDPCommandAction", "MqttPublishAction", "HomeAssistantCallAction", "ContactViaAppAction", "RecordVideoAction", "GetCalendarEventsAction", "SilentModeVibrateOffAction", "GenerateQRCodeAction", "DeviceLockedConstraint", "BluetoothConstraint", "HeadphonesConnectionConstraint", "AirplaneModeConstraint", "DataOnOffConstraint", "IsRoamingConstraint", "VpnConstraint", "NFCStateConstraint", "GPSEnabledConstraint", "ApplicationInstalledConstraint", "AppEnabledConstraint", "InCallConstraint", "MusicActiveConstraint", "VolumeLevelConstraint", "BrightnessConstraint", "PriorityModeConstraint", "DarkThemeConstraint", "AutoRotateConstraint", "TorchConstraint", "BatteryTemperatureConstraint", "BatterySaverStateConstraint", "ActiveApplicationConstraint", "CalendarConstraint", "TimeSinceBootConstraint", "MacroEnabledConstraint", "SystemSettingConstraint", "AccessibilityServiceStateConstraint", "DayOfMonthConstraint", "MonthOfYearConstraint", "SunsetSunriseConstraint", "IpAddressConstraint", "RoamingOnOffConstraint", "VolumeConstraint",
            // v5 triggers/actions/constraints
            "AccessibilityServiceStateTrigger", "ActivityRecognitionTrigger", "AndroidAutoTrigger", "AndroidWearTrigger", "AppEnabledTrigger", "AssistantActivatedTrigger", "AutoSyncChangeTrigger", "BluetoothBeaconTrigger", "CameraInUseTrigger", "CellConnectionTypeChangeTrigger", "CellTowerTrigger", "CustomSceneTrigger", "DataSMSReceivedTrigger", "DataUsedTrigger", "DayDreamTrigger", "DrawerOpenCloseTrigger", "EmailReceivedTrigger", "FailedLoginTrigger", "FoldAngleTrigger", "GoogleAssistantTrigger", "HomeAssistantStateTrigger", "HotspotTrigger", "HttpServerTrigger", "IpAddressChangeTrigger", "KeyboardOpenCloseTrigger", "LinkOpenedTrigger", "LogcatTrigger", "MacroDroidEnabledTrigger", "MacroDroidInitialisedTrigger", "MacroEnabledTrigger", "McpTrigger", "MediaButtonPressedTrigger", "MediaButtonV2Trigger", "MediaTrackChangedTrigger", "MicrophoneRecordingTrigger", "ModeEnterExitTrigger", "MqttMessageTrigger", "MusicPlayingTrigger", "NetworkRoamingChangedTrigger", "NetworkTransportChangeTrigger", "NotificationButtonTrigger", "ProcessTextTrigger", "SMSSentTrigger", "ScreenContentTrigger", "ShareFileTrigger", "ShareTextTrigger", "ShizukuStoppedTrigger", "SignalOnOffTrigger", "SimChangeTrigger", "SleepTrigger", "SpotifyTrigger", "SwipeTrigger", "SystemLogTrigger", "SystemSettingTrigger", "ToastTrigger", "UIClickTrigger", "USBTetheringTrigger", "VolumeButtonTrigger", "VolumeLongPressTrigger", "WearOSComplicationClickTrigger", "WearOsActivityTrigger", "WearOsFallDetectedTrigger", "WearOsWatchStateTrigger", "WeatherTrigger", "WebHook2wayTrigger", "WorkProfileTrigger", "AccessibilityServiceAction", "AiLlmQueryAction", "AmbientDisplayAction", "AndroidShortcutsAction", "AndroidWearAction", "AnimationOverlayAction", "AnswerCallAction", "BatterySaverAction", "BlockTouchesAction", "BluetoothTetheringAction", "BubbleNotificationAction", "CameraNotificationCircleAction", "CaptureNextClickXYAction", "CarModeAction", "ClearAppDataAction", "ClearCallLogAction", "CloseApplicationAction", "CreateChartAction", "DarkThemeAction", "DayDreamAction", "DisableAppAction", "DisableCameraAction", "DisableMacroDroidAction", "DisableTriggerAction", "DisplayDensityAction", "EdgeLightingAction", "FontScaleAction", "ForceScreenRotationAction", "GetLightLevelAction", "GetTextByViewIdAction", "GetUiLayoutAction", "HideSceneAction", "ImmersiveModeAction", "InvertColoursAction", "JavaAction", "KeepAwakeAction", "LaunchShortcutAction", "MacroDroidDrawerAction", "MacroDroidNotificationTextAction", "MacroDroidSettingAction", "McpResponseAction", "MutexAction", "MutexEndAction", "NotificationReplyAction", "OCRAction", "OpenFileAction", "OverlayDialogAction", "PinUnlockAction", "ProofreadingAction", "ReadQRCodeAction", "ReadScreenshotContentsAction", "RebootAction", "RejectCallAction", "ReplaceSelectedTextAction", "RewriteTextAction", "SamsungRoutinesAction", "SecureSettingsAction", "SelectionDialogAction", "SendDataSMSAction", "SetAirplaneModeAction", "SetDataAction", "SetDigitalAssistantAction", "SetGPSAction", "SetHotspotAction", "SetKeyboardAction", "SetKeyguardAction", "SetLanguageAction", "SetLocationModeAction", "SetModeAction", "SetNFCAction", "SetVibrateAction", "SummariseTextAction", "SystemSettingAction", "TranslateTextAction", "USBTetheringAction", "UploadPhotoAction", "VoiceSearchAction", "WearOsComplicationAction", "WearOsDashboardAction", "WearOsNotificationAction", "WearOsPromptAction", "WhatsAppAction", "ActionBlockInvocationMethodConstraint", "AmbientDisplayStateConstraint", "AndroidAutoConstraint", "CameraCircleShowingConstraint", "CameraInUseConstraint", "CategoryEnabledConstraint", "CellTowerConstraint", "ClipboardConstraint", "CustomSceneConstraint", "DataUsedConstraint", "DeviceOrientationConstraint", "DrawerStateConstraint", "EdgeLightShowingConstraint", "FaceUpDownConstraint", "FloatingButtonConstraint", "FloatingTextConstraint", "FoldAngleConstraint", "GeofenceConstraint", "HomeAssistantStateConstraint", "InvocationMethodConstraint", "IsAdbHackedConstraint", "IsRootedConstraint", "KeyboardShowingConstraint", "LastRunTimeConstraint", "LauncherIsInForegroundConstraint", "LightLevelConstraint", "LocationModeConstraint", "LogicConstraint", "MacroRunningConstraint", "MicrophoneRecordingConstraint", "ModeConstraint", "MqttTopicValueConstraint", "NotificationPresentConstraint", "PhoneRingingConstraint", "ProximitySensorConstraint", "QuickTileStateConstraint", "SensorValueConstraint", "ShizukuStateConstraint", "SignalOnOffConstraint", "SpeakingTextConstraint", "StopWatchConstraint", "TriggerEnabledConstraint", "TriggerThatInvokedConstraint", "USBTetheringConstraint", "UsbDeviceConnectedConstraint", "WearOsWatchConstraint", "WifiHotSpotConstraint", "WorkProfileConstraint",
            // v6 triggers/actions/constraints (45)
            "DayTrigger", "FileOpenedTrigger", "FloatingTextClickedTrigger",
            "FloatingTextShownHiddenTrigger",
            "MacroDroidIconLongPressShortcutTrigger", "PriorityModeTrigger",
            "ScreenshotContentTrigger", "ShortcutTrigger", "StopwatchTrigger",
            "TimerTrigger", "AiGenerateMediaAction", "CancelActiveMacroAction",
            "CheckImageOnScreenAction", "CheckPixelColorAction",
            "CheckTextInScreenshotAction", "ClearDialogAction", "ClearLogAction",
            "ConfigureWidgetButtonAction", "ConfirmNextAction",
            "ElseIfConfirmedThenAction", "ExportMacrosAction",
            "HeadsUpNotificationsAction", "HttpServerResponseAction",
            "IfConfirmedThenAction", "ImageDescriptionAction",
            "ImportMacrosAction", "JsonOutputAction", "LogAction",
            "OpenMacroDroidLogAction", "RestoreNotificationsAction",
            "SetLocationUpdateRateAction", "SetMacroDroidIconAction",
            "SetNotificationBarIconAction", "SetNotificationSoundAction",
            "ShareLocationAction", "ShowVolumePopupAction",
            "SummariseMacrosAction", "TerminateRunningAction",
            "TranscribeAudioAction", "VolumeIncrementDecrementAction",
            "WaitUntilTriggerAction", "WebHook2wayResponseAction",
            "AutoSyncConstraint", "NotificationVolumeConstraint",
            "SpeakerPhoneConstraint"};

    /** Outcome of a parse/import, for a report UI. */
    public static final class ImportResult {
        /** "single", "wrapper", "backup", "array", "mdauto" or "unknown". */
        public String sourceKind = "unknown";
        public final List<Macro> macros = new ArrayList<>();
        /** Global variables to create/merge (locals stay in their macro, v12). */
        public final Map<String, String> variables = new LinkedHashMap<>();
        /** v11: variable names to store encrypted at rest. */
        public final java.util.Set<String> secureVariables = new java.util.HashSet<>();
        public final List<String> categories = new ArrayList<>();
        /** Human-readable notes: conversions needing attention, losses. */
        public final List<String> details = new ArrayList<>();
        /** Source macro GUID (as string) -> new MDAuto macro id. */
        public final Map<String, String> guidRemap = new LinkedHashMap<>();
        public int macrosImported = 0;
        public int triggersConverted = 0;
        public int actionsConverted = 0;
        public int constraintsConverted = 0;
        public int variablesImported = 0;
        /** Items imported as inert placeholders (unmapped/disabled/extra). */
        public int placeholders = 0;
        /** Items that could not be imported at all. */
        public int failed = 0;
        public String error = null;
        /** v13: scenes found by this parse (instance-scoped; was a
         *  static list shared across concurrent imports). */
        public final java.util.List<JSONObject> pendingScenes =
                new ArrayList<>();

        public int converted() {
            return triggersConverted + actionsConverted + constraintsConverted;
        }
        public boolean ok() { return error == null && macrosImported > 0; }
        public String summary() {
            StringBuilder sb = new StringBuilder();
            if (error != null) sb.append("Import failed: ").append(error).append('\n');
            sb.append("Source: ").append(sourceKind)
              .append(" | macros: ").append(macrosImported)
              .append(" | converted items: ").append(converted())
              .append(" (triggers ").append(triggersConverted)
              .append(", actions ").append(actionsConverted)
              .append(", constraints ").append(constraintsConverted).append(')')
              .append(" | placeholders: ").append(placeholders)
              .append(" | failed: ").append(failed)
              .append(" | variables: ").append(variablesImported)
              .append(" | direct type coverage: ")
              .append(ImportMapping.MAPPED).append("/")
              .append(ImportMapping.TOTAL)
              .append(" | categories: ").append(categories.size());
            return sb.toString();
        }
    }

    // ------------------------------------------------------------------ API

    /**
     * Parse only (dry run / report preview). Never touches storage.
     * Accepts: single macro object, export wrapper
     * {macroExportVersion, macro, globalVariables, userIcons, ...},
     * best-effort full backup (object with macros/categories/variables/...
     * sections, or a bare array), and MDAuto's own export format.
     */
    // v13: pending scenes live on ImportResult (instance scope).

    /** Hard input cap (chars); larger files are refused, not OOMed. */
    public static final int MAX_INPUT_CHARS = 32 * 1024 * 1024;
    public static final int MAX_DETAILS = 200;

    public static ImportResult parse(String json) {
        ImportResult r = new ImportResult();
        if (json == null || json.trim().isEmpty()) {
            r.error = "Empty input";
            r.failed = 1;
            return r;
        }
        if (json.length() > MAX_INPUT_CHARS) {
            r.error = "File too large (" + json.length()
                    + " chars; limit " + MAX_INPUT_CHARS + ")";
            r.failed = 1;
            return r;
        }
        String t = json.trim();
        // Tolerate a UTF-8 BOM from file exports.
        if (t.startsWith("\uFEFF")) t = t.substring(1).trim();
        // Sniff wrapped encodings: double-encoded JSON string, and
        // base64 zip (UEsDB...) / gzip (H4sI...) containers.
        String unwrapped = unwrapEncoded(t, r);
        if (unwrapped != null) t = unwrapped;
        try {
            Collector c = new Collector(r);
            if (t.startsWith("[")) {
                r.sourceKind = "array";
                JSONArray arr = new JSONArray(t);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) { r.failed++; r.details.add("Array item " + i + " is not an object, skipped"); }
                    else c.collectAny(o, false);
                }
            } else if (t.startsWith("{")) {
                JSONObject root = new JSONObject(t);
                c.collectRoot(root);
            } else {
                r.error = "Not JSON (expected an object or array)";
                r.failed = 1;
                return r;
            }
            c.finish();
        } catch (Exception e) {
            r.error = "Parse error: " + e.getMessage();
            r.failed++;
        }
        if (r.macrosImported == 0 && r.error == null) {
            r.error = "No macros found in this file";
        }
        if (r.details.size() > MAX_DETAILS) {
            int extra = r.details.size() - MAX_DETAILS;
            r.details.subList(MAX_DETAILS, r.details.size()).clear();
            r.details.add("... and " + extra
                    + " more detail line(s) omitted");
        }
        return r;
    }

    /** Decode double-encoded JSON / base64 zip / base64 gzip.
     *  Returns null when the input is plain JSON text. */
    private static String unwrapEncoded(String t, ImportResult r) {
        try {
            if (t.startsWith("\"")) {
                Object v = new org.json.JSONTokener(t).nextValue();
                if (v instanceof String) {
                    String inner = ((String) v).trim();
                    if (inner.startsWith("{") || inner.startsWith("[")) {
                        r.details.add("Double-encoded JSON unwrapped");
                        return inner;
                    }
                }
                return null;
            }
            String compact = t.replaceAll("\\s+", "");
            boolean zip = compact.startsWith("UEsDB");
            boolean gz = compact.startsWith("H4sI");
            if ((zip || gz) && compact.matches("[A-Za-z0-9+/=]+")) {
                byte[] bytes = android.util.Base64.decode(compact,
                        android.util.Base64.DEFAULT);
                String inner = extractContainerText(bytes, r);
                if (inner != null) {
                    r.details.add("Base64 " + (zip ? "zip" : "gzip")
                            + " container unwrapped");
                    return inner;
                }
            }
        } catch (Exception e) {
            r.details.add("Wrapped-encoding sniff failed: "
                    + e.getMessage());
        }
        return null;
    }

    /** Extract JSON text from zip/gzip bytes (first .json/.macro
     *  entry, else first entry), size-capped. Null if not a
     *  recognised container. */
    static String extractContainerText(byte[] bytes, ImportResult r) {
        if (bytes == null || bytes.length < 4) return null;
        try {
            if ((bytes[0] & 0xFF) == 0x1F && (bytes[1] & 0xFF) == 0x8B) {
                java.util.zip.GZIPInputStream gz =
                        new java.util.zip.GZIPInputStream(
                                new java.io.ByteArrayInputStream(bytes));
                return readCapped(gz);
            }
            if (bytes[0] == 'P' && bytes[1] == 'K') {
                java.util.zip.ZipInputStream zis =
                        new java.util.zip.ZipInputStream(
                                new java.io.ByteArrayInputStream(bytes));
                java.util.zip.ZipEntry entry;
                String fallback = null;
                int entries = 0;
                while ((entry = zis.getNextEntry()) != null
                        && entries++ < 64) {
                    if (entry.isDirectory()) continue;
                    String name = entry.getName().toLowerCase(
                            Locale.US);
                    String text = readCapped(zis);
                    if (name.endsWith(".json")
                            || name.endsWith(".macro")
                            || name.endsWith(".backup"))
                        return text;
                    if (fallback == null) fallback = text;
                }
                return fallback;
            }
        } catch (Exception e) {
            if (r != null) r.details.add("Container extract failed: "
                    + e.getMessage());
        }
        return null;
    }

    private static String readCapped(java.io.InputStream in)
            throws Exception {
        java.io.ByteArrayOutputStream out =
                new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > MAX_INPUT_CHARS)
                throw new Exception("container entry too large");
        }
        return new String(out.toByteArray(),
                java.nio.charset.StandardCharsets.UTF_8);
    }

    /** Parse raw file bytes: zip/gzip containers are sniffed by
     *  magic bytes, otherwise UTF-8 JSON text. */
    public static ImportResult parseBytes(byte[] bytes) {
        ImportResult probe = new ImportResult();
        String inner = extractContainerText(bytes, probe);
        if (inner != null) {
            ImportResult r = parse(inner);
            r.details.add(0, "Zip/gzip container unwrapped");
            return r;
        }
        return parse(bytes == null ? null : new String(bytes,
                java.nio.charset.StandardCharsets.UTF_8));
    }

    public static ImportResult importFromBytes(Context ctx,
            byte[] bytes) {
        ImportResult probe = new ImportResult();
        String inner = extractContainerText(bytes, probe);
        if (inner != null) return importFromJson(ctx, inner);
        return importFromJson(ctx, bytes == null ? null
                : new String(bytes,
                        java.nio.charset.StandardCharsets.UTF_8));
    }

    /**
     * Parse and save: macros appended via {@link Store} (fresh ids, existing
     * macros kept), variables merged via {@link Vars}. An imported variable
     * whose name already exists with a different value is renamed
     * (name_imported, ...) and references in the imported macros rewritten,
     * rather than silently overwriting the user's existing variable.
     * Call off the UI thread (file IO).
     */
    public static ImportResult importFromJson(Context ctx, String json) {
        ImportResult r = parse(json);
        if (r.macros.isEmpty()) return r;
        Context app = ctx.getApplicationContext();
        // Rename conflicting variables + rewrite {name} references.
        Map<String, String> existing = Vars.all(app);
        Map<String, String> renames = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : new ArrayList<>(r.variables.entrySet())) {
            String name = e.getKey();
            if (existing.containsKey(name) && !existing.get(name).equals(e.getValue())) {
                String fresh = name + "_imported";
                int n = 2;
                while (existing.containsKey(fresh) || r.variables.containsKey(fresh))
                    fresh = name + "_imported" + (n++);
                renames.put(name, fresh);
                if (r.secureVariables.remove(name)) r.secureVariables.add(fresh);
                r.variables.remove(name);
                r.variables.put(fresh, e.getValue());
                r.details.add("Variable '" + name + "' already existed with a "
                        + "different value; imported as '" + fresh + "'");
            }
        }
        if (!renames.isEmpty()) {
            for (Macro m : r.macros) {
                m.triggerParam = rewriteRefs(m.triggerParam, renames);
                for (Macro.TriggerItem t : m.triggers) {
                    t.param = rewriteRefs(t.param, renames);
                    for (Macro.Constraint con : t.constraints)
                        con.param = rewriteRefs(con.param, renames);
                }
                for (Macro.ActionItem a : m.actions) {
                    if (PLACEHOLDER_TYPE.equals(a.type)) continue; // keep original JSON verbatim
                    a.param = rewriteRefs(a.param, renames);
                    a.param2 = rewriteRefs(a.param2, renames);
                    for (Macro.Constraint con : a.constraints)
                        con.param = rewriteRefs(con.param, renames);
                }
                for (Macro.Constraint con : m.constraints)
                    con.param = rewriteRefs(con.param, renames);
                for (Macro.LocalVar lv : m.localVars)
                    lv.value = rewriteRefs(lv.value, renames);
                m.syncLegacy();
            }
        }
        for (Map.Entry<String, String> e : r.variables.entrySet()) {
            if (r.secureVariables.contains(e.getKey()))
                Vars.setSecure(app, e.getKey(), e.getValue());
            else
                Vars.set(app, e.getKey(), e.getValue());
        }
        List<Macro> all = Store.load(app);
        Set<String> ids = new HashSet<>();
        for (Macro m : all) ids.add(m.id);
        for (Macro m : r.macros) {
            if (ids.contains(m.id)) m.id = UUID.randomUUID().toString();
            ids.add(m.id);
            all.add(m);
        }
        Store.save(app, all);
        // v12: persist imported multi-item scenes into the scene store.
        for (JSONObject sceneJson : new ArrayList<>(r.pendingScenes)) {
            try {
                String saved = V12Scenes.importAndSave(app, sceneJson.toString());
                if (saved != null) r.details.add("Scene imported: " + saved);
            } catch (Throwable ignored) { }
        }
        r.pendingScenes.clear();
        return r;
    }

    private static String rewriteRefs(String text, Map<String, String> renames) {
        if (text == null || text.isEmpty()) return text == null ? "" : text;
        String out = text;
        for (Map.Entry<String, String> e : renames.entrySet()) {
            // Global references only; {lv=name} is a local and must
            // never be renamed by a global conflict.
            out = out.replace("{" + e.getKey() + "}", "{" + e.getValue() + "}");
            out = out.replace("{v=" + e.getKey() + "}",
                    "{v=" + e.getValue() + "}");
            out = out.replace("{v=" + e.getKey() + "[",
                    "{v=" + e.getValue() + "[");
            out = out.replace("{" + e.getKey() + "[",
                    "{" + e.getValue() + "[");
            out = out.replace("{" + e.getKey() + ".",
                    "{" + e.getValue() + ".");
        }
        return out;
    }

    // ------------------------------------------------------------ collector

    /** Two passes: collect macro objects + variables first (so GUID
     *  references between macros resolve), then convert. */
    private static final class Collector {
        final ImportResult r;
        final List<JSONObject> macroObjs = new ArrayList<>();
        final List<Boolean> actionBlockFlags = new ArrayList<>();
        final List<JSONObject> ownFormatObjs = new ArrayList<>();

        Collector(ImportResult r) { this.r = r; }


        /** v12: collect scene layouts from backup/wrapper sections. */
        void collectScenes(JSONObject root) {
            for (String key : new String[]{"scenes", "m_scenes",
                    "customScenes", "sceneList"}) {
                JSONArray arr = root.optJSONArray(key);
                if (arr == null) continue;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) r.pendingScenes.add(o);
                }
                if (arr.length() > 0)
                    r.details.add(arr.length()
                            + " scene layout(s) collected for the v12 scene store");
            }
        }

        void collectRoot(JSONObject root) {
            if (root.has("macroExportVersion") || root.has("macro")) {
                r.sourceKind = "wrapper";
                Object macro = root.opt("macro");
                if (macro instanceof JSONObject) collectAny((JSONObject) macro, false);
                else if (macro instanceof JSONArray) {
                    JSONArray arr = (JSONArray) macro;
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o != null) collectAny(o, false);
                    }
                }
                collectVariables(root.opt("globalVariables"), false, null, null);
                collectVariables(root.opt("variables"), false, null, null);
                collectCategories(root.opt("categories"));
                collectActionBlocks(root.optJSONArray("actionBlocks"));
                collectScenes(root);
                noteIgnored(root, "userIcons", "user icon(s) ignored (MDAuto has no custom macro icons)");
                noteIgnored(root, "aiFeedback", "aiFeedback section ignored");
                reportUnrecognized(root, new String[]{
                        "macroExportVersion", "macro", "globalVariables",
                        "variables", "categories", "actionBlocks",
                        "scenes", "m_scenes", "customScenes", "sceneList",
                        "userIcons", "aiFeedback"});
                return;
            }
            if (isMacroLike(root)) { r.sourceKind = "single"; collectAny(root, false); return; }
            if (isOwnFormat(root)) { r.sourceKind = "mdauto"; ownFormatObjs.add(root); return; }
            // Best-effort full backup: sections under several plausible keys.
            r.sourceKind = "backup";
            boolean found = false;
            for (String key : new String[]{"macros", "macroList", "m_macros",
                    "macroArray", "allMacros"}) {
                JSONArray arr = root.optJSONArray(key);
                if (arr != null) {
                    found = true;
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o != null) collectAny(o, false);
                        else { r.failed++; r.details.add(key + "[" + i + "] is not an object, skipped"); }
                    }
                }
                // Map-form: {guidOrName: macroObject, ...}
                JSONObject map = root.optJSONObject(key);
                if (map != null) {
                    Iterator<String> it = map.keys();
                    while (it.hasNext()) {
                        JSONObject o = map.optJSONObject(it.next());
                        if (o != null && (isMacroLike(o)
                                || isOwnFormat(o))) {
                            found = true;
                            collectAny(o, false);
                        }
                    }
                }
            }
            collectActionBlocks(root.optJSONArray("actionBlocks"));
            collectActionBlocks(root.optJSONArray("exportedActionBlocks"));
            collectVariables(root.opt("globalVariables"), false, null, null);
            collectVariables(root.opt("variables"), false, null, null);
            collectVariables(root.opt("m_globalVariables"), false, null, null);
            collectCategories(root.opt("categories"));
            collectCategories(root.opt("categoryList"));
            collectCategories(root.opt("m_categories"));
            collectScenes(root);
            noteIgnored(root, "userIcons", "user icon(s) ignored (MDAuto has no custom macro icons)");
            noteIgnored(root, "settings", "settings section ignored (not imported)");
            noteIgnored(root, "m_settings", "settings section ignored (not imported)");
            if (!found && macroObjs.isEmpty()) {
                // Last resort: depth-limited recursive container
                // search (nested wrappers/maps/arrays of macros).
                collectRecursive(root, 0,
                        java.util.Collections.newSetFromMap(
                                new java.util.IdentityHashMap<>()));
                if (!macroObjs.isEmpty())
                    r.details.add("Backup layout not recognised exactly; macros found by recursive container search");
            }
            reportUnrecognized(root, new String[]{"macros", "macroList",
                    "m_macros", "macroArray", "allMacros", "actionBlocks",
                    "exportedActionBlocks", "globalVariables", "variables",
                    "m_globalVariables", "categories", "categoryList",
                    "m_categories", "scenes", "m_scenes", "customScenes",
                    "sceneList", "userIcons", "settings", "m_settings",
                    "macroExportVersion", "macro", "aiFeedback"});
            if (macroObjs.isEmpty() && ownFormatObjs.isEmpty()) {
                List<String> keys = new ArrayList<>();
                Iterator<String> it = root.keys();
                while (it.hasNext()) keys.add(it.next());
                r.details.add("Unrecognised file layout; top-level keys: " + keys);
            }
        }

        /** Report every top-level section we did not consume, so a
         *  backup never silently loses a whole section. */
        void reportUnrecognized(JSONObject root, String[] known) {
            java.util.Set<String> knownSet =
                    new java.util.HashSet<>(java.util.Arrays.asList(known));
            Iterator<String> it = root.keys();
            while (it.hasNext()) {
                String key = it.next();
                if (!knownSet.contains(key))
                    noteIgnored(root, key, "section '" + key
                            + "' not recognised/imported");
            }
        }

        /** Depth-limited recursive search for macro-like objects,
         *  variables and scenes inside nested containers/maps. */
        void collectRecursive(Object node, int depth,
                java.util.Set<Object> seen) {
            if (node == null || depth > 4 || !seen.add(node)) return;
            if (node instanceof JSONObject) {
                JSONObject o = (JSONObject) node;
                if (depth > 0 && (isMacroLike(o) || isOwnFormat(o))) {
                    collectAny(o, false);
                    return;
                }
                Iterator<String> it = o.keys();
                while (it.hasNext()) {
                    String key = it.next();
                    Object v = o.opt(key);
                    String lk = key.toLowerCase(Locale.US);
                    if (lk.contains("variable"))
                        collectVariables(v, false, null, null);
                    else if (lk.contains("categor"))
                        collectCategories(v);
                    else if (lk.contains("scene")
                            && v instanceof JSONArray)
                        collectScenes(o);
                    else
                        collectRecursive(v, depth + 1, seen);
                }
            } else if (node instanceof JSONArray) {
                JSONArray arr = (JSONArray) node;
                for (int i = 0; i < arr.length(); i++)
                    collectRecursive(arr.opt(i), depth + 1, seen);
            }
        }

        void noteIgnored(JSONObject root, String key, String what) {
            Object v = root.opt(key);
            if (v == null || v == JSONObject.NULL) return;
            int n = v instanceof JSONArray ? ((JSONArray) v).length() : 1;
            if (n > 0) r.details.add(n + " " + what);
        }

        void collectAny(JSONObject o, boolean isActionBlock) {
            if (isOwnFormat(o) && !isMacroLike(o)) { ownFormatObjs.add(o); return; }
            macroObjs.add(o);
            actionBlockFlags.add(isActionBlock || o.optBoolean("isActionBlock", false));
            collectActionBlocks(o.optJSONArray("exportedActionBlocks"));
        }

        void collectActionBlocks(JSONArray arr) {
            if (arr == null) return;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) collectAny(o, true);
            }
        }

        void collectCategories(Object v) {
            if (v instanceof JSONArray) {
                JSONArray arr = (JSONArray) v;
                for (int i = 0; i < arr.length(); i++) {
                    Object item = arr.opt(i);
                    String name = null;
                    if (item instanceof String) name = (String) item;
                    else if (item instanceof JSONObject)
                        name = str((JSONObject) item, "m_name", "name", "category", "m_category");
                    addCategory(name);
                }
            } else if (v instanceof JSONObject) {
                Iterator<String> it = ((JSONObject) v).keys();
                while (it.hasNext()) addCategory(it.next());
            }
        }

        void addCategory(String name) {
            if (name == null || name.trim().isEmpty()) return;
            String n = name.trim();
            if (!r.categories.contains(n)) r.categories.add(n);
        }

        /** Variables: array of variable objects, or object map name->value/var.
         *  localRenames (per macro) records original -> final name. */
        void collectVariables(Object v, boolean local, String macroName,
                              Map<String, String> localRenames) {
            if (v == null || v == JSONObject.NULL) return;
            if (v instanceof JSONArray) {
                JSONArray arr = (JSONArray) v;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String name = str(o, "m_name", "name", "variableName", "m_variableName");
                    if (name == null || name.trim().isEmpty()) {
                        r.details.add("Variable without a name skipped");
                        continue;
                    }
                    addVariable(name.trim(), variableValue(o, r), local, macroName, localRenames);
                    if (o.optBoolean("m_isSecure", false) || o.optBoolean("isSecure", false)
                            || o.optBoolean("secure", false)) {
                        r.secureVariables.add(sanitizeVarName(name.trim()));
                        r.details.add("Variable '" + name.trim()
                                + "' was marked secure; stored encrypted at rest (v11)");
                    }
                }
            } else if (v instanceof JSONObject) {
                JSONObject o = (JSONObject) v;
                Iterator<String> it = o.keys();
                while (it.hasNext()) {
                    String name = it.next();
                    Object val = o.opt(name);
                    String value = val instanceof JSONObject
                            ? variableValue((JSONObject) val, r) : scalarString(val);
                    addVariable(name, value, local, macroName, localRenames);
                    if (val instanceof JSONObject) {
                        JSONObject vo = (JSONObject) val;
                        if (vo.optBoolean("m_isSecure", false)
                                || vo.optBoolean("isSecure", false)
                                || vo.optBoolean("secure", false)) {
                            r.secureVariables.add(
                                    sanitizeVarName(name.trim()));
                            r.details.add("Variable '" + name
                                    + "' was marked secure; stored "
                                    + "encrypted at rest (v11)");
                        }
                    }
                }
            }
        }

        void addVariable(String rawName, String value, boolean local, String macroName,
                         Map<String, String> localRenames) {
            String name = sanitizeVarName(rawName);
            if (!name.equals(rawName))
                r.details.add("Variable name '" + rawName + "' sanitised to '" + name + "'");
            String finalName = name;
            if (r.variables.containsKey(name) && !r.variables.get(name).equals(value)) {
                // Flattened local (or duplicate global) with a different value.
                String base = local && macroName != null
                        ? name + "_" + sanitizeVarName(macroName) : name + "_imported";
                finalName = base;
                int n = 2;
                while (r.variables.containsKey(finalName)
                        && !r.variables.get(finalName).equals(value))
                    finalName = base + (n++);
                r.details.add((local ? "Local variable '" : "Variable '") + rawName
                        + "' conflicts with an existing value; imported as '" + finalName + "'");
            }
            if (!r.variables.containsKey(finalName)) r.variablesImported++;
            r.variables.put(finalName, value == null ? "" : value);
            if (localRenames != null) localRenames.put(rawName, finalName);
        }

        void finish() {
            // Pass 1: assign new ids, build GUID remap (incl.
            // placeholder GUIDs and every alias key). A macro whose
            // GUID was already seen is a duplicate copy (e.g. found
            // by both section and recursive search): import once.
            List<String> newIds = new ArrayList<>();
            java.util.Set<Integer> duplicateIdx =
                    new java.util.HashSet<>();
            for (int i = 0; i < macroObjs.size(); i++) {
                JSONObject o = macroObjs.get(i);
                String id = UUID.randomUUID().toString();
                newIds.add(id);
                List<String> guids = guidsOf(o);
                boolean duplicate = false;
                for (String guid : guids)
                    if (r.guidRemap.containsKey(guid)) duplicate = true;
                if (duplicate) {
                    duplicateIdx.add(i);
                    r.details.add("Duplicate macro (GUID "
                            + (guids.isEmpty() ? "?" : guids.get(0))
                            + ") skipped; first copy kept");
                    continue;
                }
                for (String guid : guids) r.guidRemap.put(guid, id);
            }
            // Pass 2: convert.
            for (int i = 0; i < macroObjs.size(); i++) {
                if (duplicateIdx.contains(i)) continue;
                try {
                    Macro m = convertMacro(macroObjs.get(i), newIds.get(i),
                            actionBlockFlags.get(i), this);
                    r.macros.add(m);
                    r.macrosImported++;
                    addCategory(m.category);
                } catch (Exception e) {
                    r.failed++;
                    r.details.add("Macro " + (i + 1) + " failed to convert: " + e.getMessage());
                }
            }
            for (JSONObject o : ownFormatObjs) {
              try {
                Macro m = Macro.fromJson(o);
                m.id = UUID.randomUUID().toString();
                r.macros.add(m);
                r.macrosImported++;
                r.actionsConverted += m.actions.size();
                r.constraintsConverted += m.constraints.size();
                for (Macro.TriggerItem t : m.allTriggers()) {
                    if (!"manual".equals(t.type)) r.triggersConverted++;
                    r.constraintsConverted += t.constraints.size();
                }
                for (Macro.ActionItem a : m.actions)
                    r.constraintsConverted += a.constraints.size();
                addCategory(m.category);
              } catch (Exception e) {
                r.failed++;
                r.details.add("Own-format macro failed to convert: "
                        + e.getMessage());
              }
            }
            if (!ownFormatObjs.isEmpty() && "unknown".equals(r.sourceKind))
                r.sourceKind = "mdauto";
        }
    }

    private static boolean isMacroLike(JSONObject o) {
        return o.has("m_triggerList") || o.has("m_actionList")
                || (o.has("m_name") && (o.has("m_GUID") || o.has("m_category")));
    }

    private static boolean isOwnFormat(JSONObject o) {
        return o.has("trigger") && (o.has("actions") || o.has("action"))
                && !o.has("m_triggerList");
    }

    private static final String[] GUID_KEYS = {"m_GUID", "guid",
            "m_guid", "GUID", "m_id", "id", "macroId", "m_macroId",
            "uuid", "m_uuid", "m_SIGUID", "siguid", "SIGUID"};

    private static String guidOf(JSONObject o) {
        List<String> all = guidsOf(o);
        return all.isEmpty() ? null : all.get(0);
    }

    /** Every GUID alias present on the object, de-duplicated. */
    private static List<String> guidsOf(JSONObject o) {
        List<String> out = new ArrayList<>();
        for (String k : GUID_KEYS) {
            Object v = o.opt(k);
            String s = null;
            if (v instanceof Number && ((Number) v).longValue() != 0)
                s = String.valueOf(((Number) v).longValue());
            else if (v instanceof String
                    && !((String) v).trim().isEmpty())
                s = ((String) v).trim();
            if (s != null && !out.contains(s)) out.add(s);
        }
        return out;
    }

    // --------------------------------------------------------- macro convert

    /** Per-macro conversion context. */
    private static final class Ctx {
        final ImportResult r;
        final Collector collector;
        final String macroName;
        /** Original local name -> final local name (v12: locals stay local). */
        final Map<String, String> localRenames = new HashMap<>();
        /** Final declared local names of the macro being converted. */
        final Set<String> localNames = new HashSet<>();
        /** Source trigger SIGUID -> imported trigger item id. */
        final Map<String, String> triggerSiguids = new HashMap<>();
        final List<Macro.Constraint> extraConstraints = new ArrayList<>();
        Macro macro;
        boolean notedDictIndex = false;
        boolean notedUndeclaredLocal = false;
        Ctx(ImportResult r, Collector c, String macroName) {
            this.r = r; this.collector = c; this.macroName = macroName;
        }
        void detail(String s) { r.details.add("[" + macroName + "] " + s); }
        String magic(String text) { return translateMagic(text, this); }
    }

    private static Macro convertMacro(JSONObject o, String newId,
                                      boolean isActionBlock, Collector collector) {
        ImportResult r = collector.r;
        Macro m = new Macro();
        m.id = newId;
        m.name = strOr(o, "Imported macro", "m_name", "name");
        m.category = strOr(o, isActionBlock ? "Action Blocks" : "", "m_category", "category");
        if (isActionBlock && m.category.isEmpty()) m.category = "Action Blocks";
        m.enabled = o.optBoolean("m_enabled", o.optBoolean("enabled", true));
        m.actions.clear();
        Ctx ctx = new Ctx(r, collector, m.name);
        ctx.macro = m;

        String desc = str(o, "m_description", "description");
        if (desc != null && !desc.trim().isEmpty())
            ctx.detail("description not stored by MDAuto: " + truncate(desc.trim(), 120));
        if (isActionBlock)
            ctx.detail("action block imported as a manual macro in category '"
                    + m.category + "'; its local variables stay local (v12), "
                    + "input/output flags become the block interface");
        // v12: macro-level OR constraints are honoured, not flattened to AND.
        m.constraintsOr = o.optBoolean("m_isOrCondition", false);
        if (m.constraintsOr)
            ctx.detail("source used OR macro constraints; imported with OR logic (v12)");

        // Local variables first, so {lv=name} references resolve. v12:
        // they stay per-macro locals, no longer flattened to globals.
        collectLocalVariables(o.opt("localVariables"), m, ctx);
        collectLocalVariables(o.opt("m_localVariables"), m, ctx);

        // --- triggers: v12 keeps the whole list (OR group, reference
        // semantics). Disabled triggers import disabled; unconvertible
        // ones are preserved as placeholder actions.
        JSONArray triggers = firstArray(o, "m_triggerList", "triggerList", "triggers");
        boolean anyTrigger = false;
        m.triggers.clear();
        if (triggers != null) {
            for (int i = 0; i < triggers.length(); i++) {
                JSONObject t = triggers.optJSONObject(i);
                if (t == null) { r.failed++; ctx.detail("trigger " + (i + 1) + " is not an object"); continue; }
                anyTrigger = true;
                String type = t.optString("m_classType", "");
                boolean triggerDisabled = t.optBoolean("m_isDisabled", false);
                String[] converted = convertTrigger(t, ctx); // {id, param} or null
                if (converted != null) {
                    Macro.TriggerItem item = new Macro.TriggerItem(
                            converted[0], ctx.magic(converted[1]));
                    item.disabled = triggerDisabled;
                    String siguid = siguidOf(t);
                    if (siguid != null) {
                        item.id = siguid;
                        ctx.triggerSiguids.put(siguid, item.id);
                    }
                    item.constraints = convertNestedConstraints(t,
                            "trigger " + label(type), ctx);
                    item.constraintsOr = t.optBoolean("m_isOrCondition", false);
                    m.triggers.add(item);
                    r.triggersConverted++;
                    if (triggerDisabled)
                        ctx.detail("disabled trigger " + label(type)
                                + " imported disabled (v12 per-trigger flag)");
                } else {
                    m.actions.add(placeholder(type, t));
                    r.placeholders++;
                    ctx.detail("trigger " + label(type)
                            + " has no MDAuto equivalent; preserved as placeholder");
                }
            }
        }
        if (m.triggers.isEmpty()) {
            m.triggers.add(new Macro.TriggerItem("manual", ""));
            if (anyTrigger && !isActionBlock) {
                m.enabled = false;
                ctx.detail("no convertible trigger; imported disabled with a manual trigger");
            }
        } else {
            if (m.triggers.size() > 1)
                ctx.detail(m.triggers.size()
                        + " triggers imported as an OR trigger list (v12 multi-trigger)");
            boolean allDisabled = true;
            for (Macro.TriggerItem t : m.triggers)
                if (!t.disabled) allDisabled = false;
            if (allDisabled && anyTrigger)
                ctx.detail("all imported triggers are disabled; macro will not fire until one is enabled");
        }
        m.trigger = m.triggers.get(0).type;
        m.triggerParam = m.triggers.get(0).param;

        // --- actions, in order.
        JSONArray actions = firstArray(o, "m_actionList", "actionList", "actions");
        if (actions != null) {
            for (int i = 0; i < actions.length(); i++) {
                JSONObject a = actions.optJSONObject(i);
                if (a == null) { r.failed++; ctx.detail("action " + (i + 1) + " is not an object"); continue; }
                String type = a.optString("m_classType", "");
                boolean actionDisabled = a.optBoolean("m_isDisabled", false);
                if ("ElseIfConditionAction".equals(type)) {
                    List<Macro.Constraint> conds =
                            convertConditionConstraints(a, ctx);
                    if (conds != null) {
                        m.actions.add(item("else", "", ""));
                        Macro.ActionItem ifItem = item("if", "", "");
                        ifItem.constraints = conds;
                        ifItem.constraintsOr =
                                a.optBoolean("m_isOrCondition", false);
                        ifItem.disabled = actionDisabled;
                        m.actions.add(ifItem);
                        r.actionsConverted += 2;
                    } else {
                        Macro.ActionItem ph = placeholder(type, a);
                        ph.disabled = actionDisabled;
                        m.actions.add(ph);
                        r.placeholders++;
                        ctx.detail("else-if condition cannot be expressed as "
                                + "MDAuto constraints; preserved as placeholder");
                    }
                    continue;
                }
                Macro.ActionItem converted = convertAction(a, ctx);
                if (converted != null) {
                    converted.param = ctx.magic(converted.param);
                    converted.param2 = ctx.magic(converted.param2);
                    converted.disabled = actionDisabled;
                    String lbl = strOr(a, "", "actionLabel", "m_label", "label");
                    // A goto's actionLabel is its target, not its own
                    // label; a label action's name is its param.
                    if (lbl != null && !lbl.trim().isEmpty()
                            && !"label".equals(converted.type)
                            && !"goto".equals(converted.type))
                        converted.label = lbl.trim();
                    String comment = strOr(a, "", "m_comment", "comment");
                    if (comment != null && !comment.trim().isEmpty())
                        converted.comment = comment.trim();
                    attachActionConstraints(a, type, converted, ctx);
                    m.actions.add(converted);
                    r.actionsConverted++;
                    if (actionDisabled)
                        ctx.detail("disabled action " + label(type)
                                + " imported disabled (per-action flag)");
                } else {
                    Macro.ActionItem ph = placeholder(type, a);
                    ph.disabled = actionDisabled;
                    String lbl = strOr(a, "", "actionLabel", "m_label", "label");
                    if (lbl != null && !lbl.trim().isEmpty())
                        ph.label = lbl.trim();
                    m.actions.add(ph);
                    r.placeholders++;
                    ctx.detail("action " + label(type)
                            + " has no MDAuto equivalent (or unsupported variant); preserved as placeholder");
                }
            }
        }
        if (m.actions.isEmpty())
            ctx.detail("macro has no actions");
        // Label sanity: duplicates (first wins) and dangling gotos.
        for (Map.Entry<String, List<Integer>> e
                : V12Engine.duplicateLabels(m).entrySet())
            ctx.detail("label '" + e.getKey() + "' defined "
                    + e.getValue().size() + " times; goto uses the first");
        Map<String, Integer> labels = V12Engine.labelRegistry(m);
        for (Macro.ActionItem a : m.actions) {
            if ("goto".equals(a.type) && a.param != null
                    && !a.param.trim().isEmpty()
                    && !a.param.contains("{")
                    && !labels.containsKey(a.param.trim()))
                ctx.detail("goto label '" + a.param.trim()
                        + "' has no matching label in this macro");
        }

        // --- macro-level constraints (disabled ones import disabled).
        JSONArray constraints = firstArray(o, "m_constraintList", "constraintList", "constraints");
        if (constraints != null) {
            for (int i = 0; i < constraints.length(); i++) {
                JSONObject c = constraints.optJSONObject(i);
                if (c == null) { r.failed++; continue; }
                String type = c.optString("m_classType", "");
                Macro.Constraint converted = convertConstraint(c, ctx);
                if (converted != null) {
                    converted.param = ctx.magic(converted.param);
                    converted.disabled = c.optBoolean("m_isDisabled", false);
                    m.constraints.add(converted);
                    r.constraintsConverted++;
                } else {
                    Macro.Constraint ph = new Macro.Constraint(
                            PLACEHOLDER_TYPE, c.toString());
                    ph.disabled = c.optBoolean("m_isDisabled", false);
                    m.constraints.add(ph);
                    r.placeholders++;
                    ctx.detail("constraint " + label(type)
                            + " has no MDAuto equivalent; preserved as inert placeholder (not enforced)");
                }
            }
        }
        m.constraints.addAll(ctx.extraConstraints);
        m.syncLegacy();
        return m;
    }

    /** Source SIGUID of an item as a string, or null when absent/zero. */
    private static String siguidOf(JSONObject item) {
        Object v = item.opt("m_SIGUID");
        if (v instanceof Number && ((Number) v).longValue() != 0)
            return String.valueOf(((Number) v).longValue());
        if (v instanceof String && !((String) v).trim().isEmpty()
                && !"0".equals(((String) v).trim()))
            return ((String) v).trim();
        return null;
    }

    /**
     * Convert an item's nested m_constraintList (trigger/action level,
     * v12). Unconvertible constraints become inert placeholder
     * constraints in the list (engine ignores them) with a report note,
     * so the rest of the list still enforces.
     */
    private static List<Macro.Constraint> convertNestedConstraints(
            JSONObject item, String where, Ctx ctx) {
        List<Macro.Constraint> out = new ArrayList<>();
        JSONArray nested = item.optJSONArray("m_constraintList");
        if (nested == null) return out;
        for (int i = 0; i < nested.length(); i++) {
            JSONObject c = nested.optJSONObject(i);
            if (c == null) continue;
            String type = c.optString("m_classType", "");
            Macro.Constraint converted = convertConstraint(c, ctx);
            if (converted != null) {
                converted.param = ctx.magic(converted.param);
                converted.disabled = c.optBoolean("m_isDisabled", false);
                out.add(converted);
                ctx.r.constraintsConverted++;
            } else {
                Macro.Constraint ph = new Macro.Constraint(
                        PLACEHOLDER_TYPE, c.toString());
                ph.disabled = c.optBoolean("m_isDisabled", false);
                out.add(ph);
                ctx.r.placeholders++;
                ctx.detail(where + " constraint " + label(type)
                        + " has no MDAuto equivalent; preserved inert, "
                        + "other constraints on the item still enforce");
            }
        }
        return out;
    }

    /**
     * If/ElseIf condition constraints: null when there are none or any
     * cannot convert (the branch condition must not silently weaken).
     */
    private static List<Macro.Constraint> convertConditionConstraints(
            JSONObject item, Ctx ctx) {
        JSONArray nested = item.optJSONArray("m_constraintList");
        if (nested == null || nested.length() == 0) return null;
        for (int i = 0; i < nested.length(); i++) {
            JSONObject c = nested.optJSONObject(i);
            if (c == null || c.optBoolean("m_isDisabled", false)) continue;
            if (convertConstraint(c, ctx) == null) return null;
        }
        List<Macro.Constraint> out =
                convertNestedConstraints(item, "if condition", ctx);
        // Disabled condition constraints are kept disabled; an all-
        // disabled condition is not expressible as a branch condition.
        boolean anyEnabled = false;
        for (Macro.Constraint c : out) if (!c.disabled) anyEnabled = true;
        return anyEnabled ? out : null;
    }

    /** Attach action-level constraints, except where they have a
     *  dedicated meaning already handled elsewhere. */
    private static void attachActionConstraints(JSONObject a, String type,
            Macro.ActionItem converted, Ctx ctx) {
        if ("IfConditionAction".equals(type)
                || "ElseIfConditionAction".equals(type))
            return; // condition constraints, attached by the converter
        JSONArray nested = a.optJSONArray("m_constraintList");
        if (nested == null || nested.length() == 0) return;
        if ("WaitUntilTriggerAction".equals(type)) {
            ctx.detail("wait-until nested constraints not imported "
                    + "(they are its wait condition, not an action gate)");
            return;
        }
        if ("LoopAction".equals(type)
                && converted.param != null
                && converted.param.startsWith("while:"))
            return; // already the loop's while-condition
        converted.constraints = convertNestedConstraints(a,
                "action " + label(type), ctx);
        converted.constraintsOr = a.optBoolean("m_isOrCondition", false);
        if ("LoopAction".equals(type) && !converted.constraints.isEmpty())
            ctx.detail("loop constraints imported as a while-condition "
                    + "checked before each iteration");
    }

    /**
     * v12: declared local variables stay local to the macro. Names are
     * sanitised like globals; references are mapped through
     * ctx.localRenames. Input/output flags feed the action-block
     * interface. Secure locals have no encrypted local store yet and
     * are noted (value lives in the macro JSON).
     */
    private static void collectLocalVariables(Object v, Macro m, Ctx ctx) {
        if (v == null || v == JSONObject.NULL) return;
        if (v instanceof JSONArray) {
            JSONArray arr = (JSONArray) v;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String name = str(o, "m_name", "name", "variableName",
                        "m_variableName");
                if (name == null || name.trim().isEmpty()) {
                    ctx.r.details.add("Local variable without a name skipped");
                    continue;
                }
                addLocalVariable(name.trim(), localTypeName(o),
                        variableValue(o, ctx.r), o, m, ctx);
            }
        } else if (v instanceof JSONObject) {
            JSONObject o = (JSONObject) v;
            Iterator<String> it = o.keys();
            while (it.hasNext()) {
                String name = it.next();
                Object val = o.opt(name);
                if (val instanceof JSONObject) {
                    JSONObject vo = (JSONObject) val;
                    addLocalVariable(name, localTypeName(vo),
                            variableValue(vo, ctx.r), vo, m, ctx);
                } else {
                    addLocalVariable(name, "string", scalarString(val),
                            null, m, ctx);
                }
            }
        }
    }

    private static void addLocalVariable(String rawName, String type,
            String value, JSONObject source, Macro m, Ctx ctx) {
        String finalName = sanitizeVarName(rawName);
        if (!finalName.equals(rawName))
            ctx.detail("local variable name '" + rawName
                    + "' sanitised to '" + finalName + "'");
        if (m.localVar(finalName) != null) {
            String base = finalName;
            int n = 2;
            while (m.localVar(finalName) != null) finalName = base + (n++);
            ctx.detail("duplicate local variable '" + rawName
                    + "' imported as '" + finalName + "'");
        }
        Macro.LocalVar lv = new Macro.LocalVar(finalName, type,
                value == null ? "" : value);
        if (source != null) {
            lv.input = anyTrue(source, "isInput", "m_isInput", "input",
                    "isInputVariable", "m_isInputVariable", "supportInput",
                    "m_supportInput");
            lv.output = anyTrue(source, "isOutput", "m_isOutput", "output",
                    "isOutputVariable", "m_isOutputVariable",
                    "supportOutput", "m_supportOutput");
            if (source.optBoolean("m_isSecure", false)
                    || source.optBoolean("isSecure", false)
                    || source.optBoolean("secure", false))
                ctx.detail("local variable '" + rawName + "' was marked "
                        + "secure; MDAuto has no encrypted local store, "
                        + "its initial value is stored in the macro JSON");
        }
        m.localVars.add(lv);
        ctx.localNames.add(finalName);
        ctx.localRenames.put(rawName, finalName);
        if (lv.input) m.blockInputs = appendName(m.blockInputs, finalName);
        if (lv.output) m.blockOutputs = appendName(m.blockOutputs, finalName);
    }

    private static String appendName(String list, String name) {
        if (list == null || list.isEmpty()) return name;
        for (String s : list.split(","))
            if (s.trim().equals(name)) return list;
        return list + "," + name;
    }

    private static boolean anyTrue(JSONObject o, String... keys) {
        for (String k : keys) if (o.optBoolean(k, false)) return true;
        return false;
    }

    private static String localTypeName(JSONObject o) {
        Object typeRaw = firstPresent(o, "m_type", "type", "variableType",
                "m_variableType");
        if (typeRaw instanceof Number) {
            switch (((Number) typeRaw).intValue()) {
                case 0: return "boolean";
                case 1: return "integer";
                case 3: return "decimal";
                case 4: return "dictionary";
                case 5: return "array";
                case 6: return "color";
                default: return "string";
            }
        }
        if (typeRaw instanceof String) {
            String s = ((String) typeRaw).toLowerCase(Locale.US);
            if (s.contains("bool")) return "boolean";
            if (s.contains("int")) return "integer";
            if (s.contains("decimal") || s.contains("double")
                    || s.contains("float")) return "decimal";
            if (s.contains("dict")) return "dictionary";
            if (s.contains("array")) return "array";
            if (s.contains("color") || s.contains("colour")) return "color";
        }
        return "string";
    }

    private static Macro.ActionItem placeholder(String type, JSONObject original) {
        return new Macro.ActionItem(PLACEHOLDER_TYPE,
                type == null || type.isEmpty() ? "(unknown type)" : type,
                original.toString());
    }

    private static String label(String type) {
        return type == null || type.isEmpty() ? "(missing m_classType)" : type;
    }

    // ------------------------------------------------------- trigger convert

    /** Returns {mdautoTriggerId, param} or null for placeholder. */
    private static String[] convertTrigger(JSONObject t, Ctx ctx) {
        String type = t.optString("m_classType", "");
        ImportMapping.Entry e = ImportMapping.lookup(type);
        if (e == null || e.isPlaceholder() || !"trigger".equals(e.kind)) return null;
        switch (type) {
            case "EmptyTrigger": return pair("manual", "");
            case "BootTrigger": return pair("device_boot", "");
            case "SystemTimeTrigger": {
                String time = timeOfDay(t);
                if (time == null) return null;
                String days = daysOfWeek(t);
                if (days != null) {
                    ctx.extraConstraints.add(new Macro.Constraint("day_of_week", days));
                    ctx.r.constraintsConverted++;
                    ctx.detail("time trigger day filter converted to a day_of_week constraint");
                }
                return pair("time", time);
            }
            case "BatteryLevelTrigger": {
                String level = numStr(t, "m_batteryLevel", "batteryLevel", "m_level",
                        "level", "m_percentage", "percentage", "m_value", "value");
                if (level == null) return null;
                boolean above = direction(t, true, "above", "greater", "over", "high");
                return pair(above ? "battery_high" : "battery_low", level);
            }
            case "ExternalPowerTrigger":
                return pair(stateBool(t, true) ? "charger_on" : "charger_off", "");
            case "WiFiConnectionTrigger": case "WifiSSIDTrigger": {
                boolean connected = stateBool(t, true);
                String ssid = strOr(t, "", "m_ssid", "ssid", "m_wifiName", "wifiName",
                        "m_networkName", "networkName");
                return connected ? pair("wifi_on", ssid) : pair("wifi_off", "");
            }
            case "ScreenOnOffTrigger":
                return pair(stateBool(t, true) ? "screen_on" : "screen_off", "");
            case "IncomingSMSTrigger": {
                String from = strOr(t, "", "m_phoneNumber", "phoneNumber", "m_number",
                        "number", "m_sender", "sender", "m_contactName", "contactName");
                String contains = strOr(t, "", "m_messageText", "messageText",
                        "m_textContains", "textContains", "m_contains", "contains",
                        "m_message", "message");
                return pair("sms_received", from + "|" + contains);
            }
            case "IncomingCallTrigger":
                return pair("call_incoming", numberFilter(t));
            case "OutgoingCallTrigger":
                return pair("call_outgoing", numberFilter(t));
            case "CallEndedTrigger":
                return pair("call_ended", numberFilter(t));
            case "NotificationTrigger": {
                String pkg = strOr(t, "", "m_packageName", "packageName", "m_package",
                        "package", "m_appPackage", "appPackage");
                String contains = strOr(t, "", "m_textContains", "textContains",
                        "m_contains", "contains", "m_text", "text", "m_title", "title");
                return pair("notification_posted", pkg + "|" + contains);
            }
            case "ApplicationLaunchedTrigger": {
                String pkg = packageOf(t);
                return pkg == null ? null : pair("app_launched", pkg);
            }
            case "BluetoothTrigger": {
                boolean connected = stateBool(t, true);
                String device = strOr(t, "", "m_deviceName", "deviceName",
                        "m_bluetoothDeviceName", "m_name", "name");
                return pair(connected ? "bluetooth_connected" : "bluetooth_disconnected", device);
            }
            case "HeadphonesTrigger":
                return pair(stateBool(t, true) ? "headset_plugged" : "headset_unplugged", "");
            case "ShakeDeviceTrigger": {
                String s = numStr(t, "m_sensitivity", "sensitivity", "m_threshold",
                        "threshold", "m_strength", "strength");
                return pair("shake", s == null ? "" : s);
            }
            case "LightSensorTrigger": {
                String lux = numStr(t, "m_lightLevel", "lightLevel", "m_lux", "lux",
                        "m_level", "level", "m_value", "value");
                if (lux == null) return null;
                boolean above = direction(t, true, "above", "greater", "over", "bright");
                return pair(above ? "light_above" : "light_below", lux);
            }
            case "ProximityTrigger":
                return pair(stateBool(t, true) ? "proximity_near" : "proximity_far", "");
            case "GeofenceTrigger": {
                String lat = numStr(t, "m_latitude", "latitude", "lat");
                String lon = numStr(t, "m_longitude", "longitude", "lon", "lng");
                String radius = numStr(t, "m_radius", "radius", "m_radiusMeters");
                if (lat == null || lon == null) return null;
                boolean enter = direction(t, true, "enter", "inside", "arrive");
                return pair(enter ? "location_enter" : "location_exit",
                        lat + "," + lon + "," + (radius == null ? "200" : radius));
            }
            case "CalendarTrigger": {
                String mins = numStr(t, "m_minutesBefore", "minutesBefore",
                        "m_minutes", "minutes", "m_timeBefore", "timeBefore");
                String title = strOr(t, "", "m_titleContains", "titleContains",
                        "m_title", "title", "m_contains", "contains");
                return pair("calendar_soon", (mins == null ? "15" : mins) + "|" + title);
            }
            case "NFCTrigger":
                return pair("nfc_tag", strOr(t, "", "m_tagId", "tagId", "m_text",
                        "text", "m_contains", "contains"));
            case "AirplaneModeTrigger":
                return pair(stateBool(t, true) ? "airplane_on" : "airplane_off", "");
            case "RegularIntervalTrigger": {
                Double mins = num(t, "m_intervalMinutes", "intervalMinutes",
                        "m_minutes", "minutes", "m_interval", "interval");
                if (mins == null) {
                    Double secs = num(t, "m_intervalSeconds", "intervalSeconds",
                            "m_seconds", "seconds");
                    if (secs != null) mins = secs / 60.0;
                }
                if (mins == null) {
                    Double hours = num(t, "m_intervalHours", "intervalHours",
                            "m_hours", "hours");
                    if (hours != null) mins = hours * 60;
                }
                return mins == null ? null : pair("interval", trimNum(mins));
            }
            case "SunriseSunsetTrigger": {
                String mode = strOr(t, "", "m_mode", "mode", "m_type", "type",
                        "m_optionText", "optionText").toLowerCase(Locale.US);
                boolean sunset = mode.contains("sunset")
                        || t.optBoolean("m_sunset", false);
                String offset = numStr(t, "m_offsetMinutes", "offsetMinutes",
                        "m_offset", "offset", "m_minutesOffset");
                return pair(sunset ? "sunset" : "sunrise",
                        offset == null ? "" : offset);
            }
            case "WebHookTrigger": {
                String port = numStr(t, "m_port", "port");
                String path = str(t, "m_path", "path", "m_identifier", "identifier",
                        "m_webhookId", "webhookId", "m_name", "name");
                if (path != null && !path.startsWith("/")) path = "/" + path;
                String token = strOr(t, "", "m_token", "token", "m_secret", "secret");
                ctx.detail("webhook trigger imported as a local HTTP endpoint; "
                        + "the original cloud webhook URL will not work");
                return pair("webhook", (port == null ? "8765" : port) + "|"
                        + (path == null ? "/hook" : path) + "|" + token);
            }
            case "FileChangedTrigger": {
                String path = filePath(t);
                return path == null ? null : pair("file_changed", path);
            }
            case "WidgetPressedTrigger": return pair("widget_tapped", "");
            case "QuickSettingsTileTrigger": return pair("tile_tapped", "");
            case "FloatingButtonTrigger": return pair("floating_button", "");

            // ---- v4 triggers ----
            case "BatteryTemperatureTrigger": {
                Integer opt = optionInt(t, "option", "m_option");
                String var = strOr(t, "", "variableName", "m_variableName");
                if (opt != null && opt == 1)
                    return pair("battery_temp_changed", var);
                String temp = numStr(t, "temperature", "m_temperature",
                        "m_temp", "temp", "m_value", "value");
                if (temp == null) return null;
                boolean decreases = t.optBoolean("decreasesTo", false)
                        || direction(t, false, "below", "decreases", "less");
                return pair(decreases ? "battery_temp_below"
                        : "battery_temp_above", temp);
            }
            case "BatterySaverTrigger": {
                Integer opt = optionInt(t, "m_option", "option");
                return pair(opt != null && opt == 1
                        ? "battery_saver_off" : "battery_saver_on", "");
            }
            case "DeviceUnlockedTrigger":
                return pair("device_unlocked", "");
            case "ApplicationInstalledRemovedTrigger": {
                boolean updated = t.optBoolean("m_updated", false)
                        || t.optBoolean("updated", false);
                boolean installed = t.optBoolean("m_installed", true);
                String pkgs = joinList(stringList(t, "m_packageNameList",
                        "packageNameList", "m_packages"));
                return pair(updated ? "app_updated"
                        : installed ? "app_installed" : "app_removed", pkgs);
            }
            case "NFCStateTrigger": {
                Integer opt = optionInt(t, "option", "m_option");
                return pair(opt != null && opt == 1 ? "nfc_off" : "nfc_on", "");
            }
            case "GPSEnabledTrigger":
                return pair(t.optBoolean("m_gpsModeEnabled", true)
                        ? "gps_on" : "gps_off", "");
            case "UsbDeviceConnectionTrigger": {
                Integer opt = optionInt(t, "option", "m_option");
                return pair(opt != null && opt == 1
                        ? "usb_disconnected" : "usb_connected", "");
            }
            case "DarkThemeTrigger": {
                Integer opt = optionInt(t, "m_option", "option");
                return pair(opt != null && opt == 1
                        ? "dark_theme_off" : "dark_theme_on", "");
            }
            case "AutoRotateChangeTrigger": {
                Integer opt = optionInt(t, "m_option", "option");
                return pair(opt != null && opt == 1
                        ? "auto_rotate_off" : "auto_rotate_on", "");
            }
            case "SilentModeTrigger":
                return pair(t.optBoolean("m_silentEnabled", true)
                        ? "ringer_silent" : "ringer_not_silent", "");
            case "DockTrigger": {
                Integer dock = optionInt(t, "m_dockType", "dockType");
                if (dock != null && dock == 3)
                    return pair("dock_disconnected", "");
                return pair("dock_connected",
                        dock != null && dock == 1 ? "desk"
                        : dock != null && dock == 2 ? "car" : "any");
            }
            case "DataOnOffTrigger":
                return pair(t.optBoolean("m_dataAvailable", true)
                        ? "data_on" : "data_off", "");
            case "VpnTrigger": {
                Integer opt = optionInt(t, "option", "m_option");
                return pair(opt != null && opt == 1 ? "vpn_off" : "vpn_on", "");
            }
            case "FlipDeviceTrigger":
                return pair(t.optBoolean("m_faceDown", true)
                        ? "flip_face_down" : "flip_face_up", "");
            case "OrientationTrigger": {
                Integer opt = optionInt(t, "option", "m_option");
                return pair(opt != null && opt == 1
                        ? "orientation_landscape" : "orientation_portrait", "");
            }
            case "SensorTrigger": {
                String sensor = str(t, "sensorType", "m_sensorType",
                        "sensorName", "m_sensorName");
                String value = str(t, "triggerValue", "m_triggerValue",
                        "m_value", "value", "m_threshold", "threshold");
                if (sensor == null || value == null) return null;
                Integer cmp = optionInt(t, "comparisonOption",
                        "m_comparisonOption");
                String component = numStr(t, "componentIndex",
                        "m_componentIndex");
                String param;
                if (cmp != null && cmp == 2) {
                    String max = strOr(t, value, "triggerValueMax",
                            "m_triggerValueMax");
                    param = sensor + "|range|" + value + "|" + max;
                } else {
                    param = sensor + "|" + (cmp != null && cmp == 1
                            ? "below" : "above") + "|" + value;
                }
                if (component != null && !component.equals("0"))
                    param += "|" + component;
                return pair("sensor_threshold", param);
            }
            case "PhotoTakenTrigger":
                return pair("photo_taken", "");
            case "CameraFlashlightTrigger": {
                Integer opt = optionInt(t, "option", "m_option");
                return pair(opt != null && opt == 1 ? "torch_off" : "torch_on", "");
            }
            case "VariableTrigger": {
                String var = variableNameOf(t, ctx, "m_variable", "variable",
                        "m_variableName", "variableName", "m_name", "name");
                if (var == null) return null;
                if (t.optBoolean("m_anyValueChange", false)
                        || t.optBoolean("anyValueChange", false))
                    return pair("variable_changed", var);
                String value = str(t, "m_stringValue", "stringValue",
                        "m_intValue", "intValue", "m_doubleValue", "doubleValue",
                        "m_booleanValue", "booleanValue", "m_value", "value");
                if (value == null) return pair("variable_changed", var);
                String op = "==";
                if (t.optBoolean("m_intGreaterThan", false)) op = ">";
                else if (t.optBoolean("m_intLessThan", false)) op = "<";
                else if (t.optBoolean("m_intNotEqual", false)) op = "!=";
                else if (t.has("m_stringEqual")
                        && !t.optBoolean("m_stringEqual", true)) op = "!=";
                Integer strCmp = optionInt(t, "m_stringComparisonType",
                        "stringComparisonType");
                if (strCmp != null) {
                    if (strCmp == 1) op = "contains";
                    else if (strCmp == 2) op = "starts_with";
                    else if (strCmp == 3) op = "ends_with";
                    else if (strCmp == 4) op = "matches";
                }
                return pair("variable_changed", var + "|" + op + "|" + value);
            }
            case "MacroFinishedTrigger": case "MacroErrorTrigger": {
                String name = str(t, "macroName", "m_macroName", "m_name", "name");
                Double id = num(t, "macroId", "m_macroId", "m_macroGuid");
                if (id != null && id == -1) {
                    ctx.detail(type + " watched this macro itself; imported "
                            + "as any-macro to avoid an import loop - check it");
                    name = "";
                } else if (name == null && id != null && id > 0
                        && ctx.r.guidRemap.containsKey(
                                String.valueOf(id.longValue()))) {
                    name = ctx.r.guidRemap.get(String.valueOf(id.longValue()));
                }
                return pair("MacroFinishedTrigger".equals(type)
                        ? "macro_finished" : "macro_error",
                        name == null ? "" : name);
            }
            case "IntentReceivedTrigger": {
                String action = str(t, "action", "m_action", "m_intentAction",
                        "intentAction");
                if (action == null) return null;
                java.util.List<String> names = stringList(t, "extraParams",
                        "m_extraParams");
                java.util.List<String> patterns = stringList(t,
                        "extraValuePatterns", "m_extraValuePatterns");
                StringBuilder param = new StringBuilder(action);
                if (!names.isEmpty() && !patterns.isEmpty()) {
                    param.append('|');
                    for (int i = 0; i < Math.min(names.size(), patterns.size()); i++) {
                        if (i > 0) param.append(',');
                        param.append(names.get(i)).append('=')
                             .append(patterns.get(i));
                    }
                }
                return pair("intent_received", param.toString());
            }
            case "ClipboardChangeTrigger":
                return pair("clipboard_changed",
                        strOr(t, "", "m_text", "text", "m_contains", "contains"));
            case "CallActiveTrigger":
                return pair("call_active", numberFilter(t));
            case "CallMissedTrigger":
                return pair("call_missed", numberFilter(t));
            // ---- v5 triggers ----
            case "MacroDroidInitialisedTrigger":
                return pair("app_initialized", "");
            case "MacroDroidEnabledTrigger":
                return pair("automation_toggled", onOffWord(t, ""));
            case "MacroEnabledTrigger": {
                String name = strOr(t, "", "macroName", "m_macroName",
                        "m_name", "name");
                String state = onOffWord(t, "");
                String suffix = "on".equals(state) ? "|enabled"
                        : "off".equals(state) ? "|disabled" : "";
                return pair("macro_enabled_changed", name + suffix);
            }
            case "DataSMSReceivedTrigger": {
                String port = numStr(t, "m_port", "port", "m_dataPort");
                return pair("data_sms_received",
                        port == null ? "8901" : port);
            }
            case "SMSSentTrigger":
                return pair("sms_sent", strOr(t, "", "m_phoneNumber",
                        "phoneNumber", "m_number", "number", "m_textContains",
                        "textContains", "m_contains", "contains"));
            case "NotificationButtonTrigger":
                ctx.detail("notification button trigger is heuristic "
                        + "(watcher accessibility click on SystemUI)");
                return pair("notification_button_pressed", strOr(t, "",
                        "m_buttonText", "buttonText", "m_text", "text",
                        "m_contains", "contains"));
            case "ToastTrigger":
                return pair("toast_shown", strOr(t, "", "m_text", "text",
                        "m_contains", "contains", "m_packageName",
                        "packageName"));
            case "AppEnabledTrigger": {
                String pkg = packageOf(t);
                String state = onOffWord(t, "");
                String suffix = "on".equals(state) ? "|enabled"
                        : "off".equals(state) ? "|disabled" : "";
                return pair("app_enabled_changed",
                        (pkg == null ? "" : pkg) + suffix);
            }
            case "BluetoothBeaconTrigger":
                return pair("ble_beacon_seen", strOr(t, "", "m_deviceName",
                        "deviceName", "m_address", "address", "m_uuid",
                        "uuid", "m_name", "name"));
            case "FoldAngleTrigger": {
                String deg = numStr(t, "m_angle", "angle", "m_degrees",
                        "degrees", "m_threshold", "threshold", "m_value",
                        "value");
                return pair("fold_angle_changed", deg == null ? "" : deg);
            }
            case "SignalOnOffTrigger": {
                String state = onOffWord(t, "");
                return pair("signal_changed", state);
            }
            case "NetworkRoamingChangedTrigger":
                return pair("roaming_changed", onOffWord(t, ""));
            case "CellConnectionTypeChangeTrigger": {
                String cellType = strOr(t, "", "m_networkType", "networkType",
                        "m_connectionType", "connectionType", "m_type",
                        "type").toLowerCase(Locale.US);
                String gen = cellType.contains("5") || cellType.contains("nr")
                        ? "5g" : cellType.contains("4")
                        || cellType.contains("lte")
                        ? "4g" : cellType.contains("3") ? "3g"
                        : cellType.contains("2") ? "2g" : "";
                return pair("cell_type_changed", gen);
            }
            case "CellTowerTrigger":
                return pair("cell_tower_changed", strOr(t, "", "m_cellId",
                        "cellId", "m_towerId", "towerId", "m_id", "id"));
            case "NetworkTransportChangeTrigger": {
                String tr = strOr(t, "", "m_transport", "transport",
                        "m_networkType", "networkType", "m_type", "type")
                        .toLowerCase(Locale.US);
                String v = tr.contains("wifi") || tr.contains("wi-fi")
                        ? "wifi" : tr.contains("cell") || tr.contains("mobile")
                        ? "cellular" : tr.contains("ethernet") ? "ethernet"
                        : tr.contains("vpn") ? "vpn" : "";
                return pair("network_transport_changed", v);
            }
            case "IpAddressChangeTrigger":
                return pair("ip_address_changed", "");
            case "HotspotTrigger":
                return pair("hotspot_changed", onOffWord(t, ""));
            case "USBTetheringTrigger":
                return pair("usb_tethering_changed", onOffWord(t, ""));
            case "FailedLoginTrigger": {
                String n = numStr(t, "m_attempts", "attempts", "m_count",
                        "count", "m_failures", "failures");
                ctx.detail("failed unlock needs the MDAuto device-admin "
                        + "watcher enrolled");
                return pair("failed_unlock", n == null ? "" : n);
            }
            case "ScreenContentTrigger":
                return pair("screen_content", strOr(t, "", "m_text", "text",
                        "m_contains", "contains", "m_textContains",
                        "textContains"));
            case "UIClickTrigger":
                return pair("ui_clicked", strOr(t, "", "m_text", "text",
                        "m_packageName", "packageName", "m_contains",
                        "contains"));
            case "CameraInUseTrigger":
                return pair("camera_in_use_changed", onOffWord(t, ""));
            case "MicrophoneRecordingTrigger":
                return pair("mic_in_use_changed", onOffWord(t, ""));
            case "MusicPlayingTrigger": {
                String state = onOffWord(t, "");
                return pair("music_playing_changed",
                        "on".equals(state) ? "playing"
                        : "off".equals(state) ? "paused" : "");
            }
            case "MediaTrackChangedTrigger":
                return pair("media_track_changed", strOr(t, "", "m_title",
                        "title", "m_artist", "artist", "m_contains",
                        "contains"));
            case "MediaButtonPressedTrigger":
            case "MediaButtonV2Trigger": {
                String b = strOr(t, "", "m_button", "button", "m_action",
                        "action", "m_mode", "mode").toLowerCase(Locale.US);
                String v = b.contains("next") ? "next"
                        : b.contains("prev") ? "prev"
                        : b.contains("pause") ? "pause"
                        : b.contains("play") ? "play"
                        : b.contains("stop") ? "stop" : "";
                return pair("media_button_pressed", v);
            }
            case "VolumeButtonTrigger":
            case "VolumeLongPressTrigger": {
                String b = strOr(t, "", "m_direction", "direction",
                        "m_button", "button", "m_mode", "mode")
                        .toLowerCase(Locale.US);
                Integer opt = optionInt(t, "option", "m_option");
                String v = b.contains("down") || (opt != null && opt == 1)
                        ? "down" : b.contains("up") || opt != null ? "up" : "";
                return pair("VolumeLongPressTrigger".equals(type)
                        ? "volume_long_press" : "volume_button_pressed", v);
            }
            case "AssistantActivatedTrigger":
            case "GoogleAssistantTrigger":
                ctx.detail("assistant trigger only fires where MDAuto can "
                        + "be chosen as the assistant");
                return pair("assistant_activated", "");
            case "KeyboardOpenCloseTrigger": {
                String state = onOffWord(t, "");
                return pair("keyboard_changed",
                        "on".equals(state) ? "opened"
                        : "off".equals(state) ? "closed" : "");
            }
            case "SwipeTrigger": {
                String edge = strOr(t, "", "m_edge", "edge", "m_direction",
                        "direction", "m_side", "side")
                        .toLowerCase(Locale.US);
                String v = edge.contains("left") ? "left"
                        : edge.contains("right") ? "right"
                        : edge.contains("top") ? "top"
                        : edge.contains("bottom") ? "bottom" : "left";
                return pair("swipe_gesture", v);
            }
            case "DrawerOpenCloseTrigger": {
                String state = onOffWord(t, "");
                return pair("drawer_changed",
                        "on".equals(state) ? "opened"
                        : "off".equals(state) ? "closed" : "");
            }
            case "CustomSceneTrigger":
                return pair("scene_event", strOr(t, "", "m_button",
                        "button", "m_text", "text", "m_name", "name"));
            case "ShareTextTrigger":
            case "ShareFileTrigger":
                return pair("share_received", strOr(t, "", "m_contains",
                        "contains", "m_text", "text"));
            case "LinkOpenedTrigger":
                return pair("link_opened", strOr(t, "", "m_host", "host",
                        "m_url", "url", "m_contains", "contains"));
            case "ProcessTextTrigger":
                return pair("process_text_received", strOr(t, "",
                        "m_contains", "contains", "m_text", "text"));
            case "MqttMessageTrigger": {
                String host = strOr(t, "", "m_host", "host", "m_server",
                        "server", "m_broker", "broker", "m_url", "url");
                String port = numStr(t, "m_port", "port");
                String topic = strOr(t, "", "m_topic", "topic");
                if (host.isEmpty() || topic.isEmpty()) return null;
                if (!host.contains(":") && port != null)
                    host = host + ":" + port;
                String user = strOr(t, "", "m_username", "username",
                        "m_user", "user");
                String pass = strOr(t, "", "m_password", "password");
                return pair("mqtt_message", host + "|" + topic
                        + (user.isEmpty() ? "" : "|" + user + "|" + pass));
            }
            case "EmailReceivedTrigger":
                ctx.detail("email trigger uses mail-app notifications "
                        + "(needs Notification access), not a mailbox API");
                return pair("email_received", strOr(t, "", "m_sender",
                        "sender", "m_subject", "subject", "m_contains",
                        "contains"));
            case "HomeAssistantStateTrigger": {
                String base = strOr(t, "", "m_baseUrl", "baseUrl", "m_url",
                        "url", "m_server", "server");
                String entity = strOr(t, "", "m_entityId", "entityId",
                        "m_entity", "entity");
                String token = strOr(t, "", "m_token", "token",
                        "m_accessToken", "accessToken");
                String state = strOr(t, "", "m_state", "state", "m_toState",
                        "toState");
                if (base.isEmpty() || entity.isEmpty()) return null;
                return pair("home_assistant_state_changed",
                        base + "|" + entity + "|" + token
                        + (state.isEmpty() ? "" : "|" + state));
            }
            case "SpotifyTrigger": {
                String m = strOr(t, "", "m_mode", "mode", "m_event",
                        "event", "m_state", "state").toLowerCase(Locale.US);
                String v = m.contains("pause") ? "paused"
                        : m.contains("track") ? "track"
                        : m.contains("play") ? "playing" : "";
                return pair("spotify_playback_changed", v);
            }
            case "AndroidAutoTrigger":
                ctx.detail("Android Auto state is approximated by car mode");
                return pair("android_auto_changed", onOffWord(t, ""));
            case "AndroidWearTrigger":
            case "WearOsWatchStateTrigger":
            case "WearOsActivityTrigger":
            case "WearOsFallDetectedTrigger":
            case "WearOSComplicationClickTrigger":
                ctx.detail(type + " imported as a Wear intent-bridge event; "
                        + "needs a companion sender, no Wearable Data Layer");
                return pair("wear_event", strOr(t, type, "m_event", "event",
                        "m_name", "name"));
            case "ActivityRecognitionTrigger": {
                String a = strOr(t, "", "m_activity", "activity", "m_type",
                        "type", "m_mode", "mode").toLowerCase(Locale.US);
                String v = a.contains("walk") || a.contains("run")
                        ? "walking" : a.contains("driv") || a.contains("vehic")
                        ? "driving" : a.contains("still") ? "still" : "";
                ctx.detail("activity recognition is an accelerometer "
                        + "heuristic (no Play services)");
                return pair("activity_recognition_changed", v);
            }
            case "SleepTrigger": {
                String mins = numStr(t, "m_minutes", "minutes",
                        "m_durationMinutes", "durationMinutes", "m_duration",
                        "duration");
                ctx.detail("sleep detection is a still+screen-off heuristic");
                return pair("sleep_detected", mins == null ? "60" : mins);
            }
            case "WeatherTrigger": {
                String lat = numStr(t, "m_latitude", "latitude", "lat");
                String lon = numStr(t, "m_longitude", "longitude", "lon");
                String cond = strOr(t, "", "m_condition", "condition",
                        "m_weather", "weather", "m_state", "state")
                        .toLowerCase(Locale.US);
                String c = cond.contains("rain") ? "rain"
                        : cond.contains("snow") ? "snow"
                        : cond.contains("storm") || cond.contains("thunder")
                        ? "storm" : cond.contains("fog") ? "fog"
                        : cond.contains("cloud") ? "cloudy" : "clear";
                if (lat == null || lon == null) {
                    ctx.detail("weather trigger had no coordinates; "
                            + "edit lat,lon in the imported macro");
                    return pair("weather_changed", "0,0|" + c);
                }
                return pair("weather_changed", lat + "," + lon + "|" + c);
            }
            case "AutoSyncChangeTrigger":
                return pair("auto_sync_changed", onOffWord(t, ""));
            case "DayDreamTrigger": {
                String state = onOffWord(t, "");
                return pair("daydream_changed",
                        "on".equals(state) ? "started"
                        : "off".equals(state) ? "stopped" : "");
            }
            case "WorkProfileTrigger":
                return pair("work_profile_changed", onOffWord(t, ""));
            case "SystemSettingTrigger": {
                Integer table = optionInt(t, "tableOption", "m_tableOption");
                String tableName = table != null && table == 1 ? "secure"
                        : table != null && table == 2 ? "global" : "system";
                String key = str(t, "settingString", "m_settingString",
                        "m_setting", "setting", "m_key", "key", "m_name",
                        "name");
                if (key == null) return null;
                if (key.contains(":")) return pair("system_setting_changed", key);
                return pair("system_setting_changed", tableName + ":" + key);
            }
            case "LogcatTrigger":
            case "SystemLogTrigger":
                ctx.detail("full logcat needs READ_LOGS granted via "
                        + "ADB/Shizuku/root; otherwise only MDAuto's own lines");
                return pair("logcat_match", strOr(t, "", "m_text", "text",
                        "m_pattern", "pattern", "m_contains", "contains",
                        "m_regex", "regex"));
            case "ModeEnterExitTrigger": {
                String name = strOr(t, "", "m_modeName", "modeName",
                        "m_mode", "mode", "m_name", "name");
                String state = strOr(t, "", "m_state", "state")
                        .toLowerCase(Locale.US);
                String suffix = state.contains("exit") || state.contains("off")
                        ? "|exited" : state.contains("enter")
                        || state.contains("on") ? "|entered" : "";
                return pair("mode_changed", name + suffix);
            }
            case "DataUsedTrigger": {
                String mb = numStr(t, "m_dataMB", "dataMB", "m_mb", "mb",
                        "m_amount", "amount", "m_value", "value",
                        "m_threshold", "threshold");
                return pair("data_usage_threshold",
                        mb == null ? "500" : mb);
            }
            case "SimChangeTrigger": {
                String state = strOr(t, "", "m_state", "state")
                        .toLowerCase(Locale.US);
                return pair("sim_changed", state.contains("absent")
                        ? "absent" : state.contains("ready") ? "ready" : "");
            }
            case "AccessibilityServiceStateTrigger":
                return pair("accessibility_state_changed", strOr(t, "",
                        "m_service", "service", "m_packageName",
                        "packageName", "m_name", "name"));
            case "ShizukuStoppedTrigger":
                return pair("shizuku_changed", "stopped");
            case "McpTrigger": {
                String port = numStr(t, "m_port", "port");
                return pair("mcp_request", port == null ? "" : port);
            }
            case "HttpServerTrigger":
            case "WebHook2wayTrigger": {
                String port = numStr(t, "m_port", "port");
                String path = str(t, "m_path", "path", "m_identifier",
                        "identifier", "m_name", "name");
                if (path != null && !path.startsWith("/")) path = "/" + path;
                ctx.detail(type + " imported as MDAuto's local HTTP "
                        + "endpoint" + ("WebHook2wayTrigger".equals(type)
                        ? "; reply with the http_response action" : ""));
                return pair("webhook", (port == null ? "8765" : port) + "|"
                        + (path == null ? "/hook" : path) + "|"
                        + strOr(t, "", "m_token", "token"));
            }
            // ---- v6 triggers ----
            case "DayTrigger": {
                String days = daysOfWeek(t);
                String dom = null;
                java.util.List<String> domList = stringList(t,
                        "m_daysOfMonth", "daysOfMonth", "m_dayOfMonth",
                        "dayOfMonth");
                if (!domList.isEmpty()) dom = joinList(domList);
                if (dom == null) {
                    String boolDays = boolArrayList(t, "m_daysOfMonth",
                            "daysOfMonth", 1);
                    if (!boolDays.isEmpty()) dom = boolDays;
                }
                String time = timeOfDay(t);
                String spec = days != null ? days
                        : dom != null ? dom : "daily";
                if (days == null && dom == null)
                    ctx.detail("day trigger had no readable day selection; "
                            + "imported as daily - check it");
                return pair("day_trigger", spec
                        + (time == null ? "" : "|" + time));
            }
            case "FileOpenedTrigger": {
                String path = filePath(t);
                if (path == null) return null;
                ctx.detail("file-opened only fires for paths MDAuto can "
                        + "watch (own/accessible storage)");
                return pair("file_opened", path);
            }
            case "FloatingTextClickedTrigger":
                return pair("floating_text_clicked", strOr(t, "",
                        "m_text", "text", "m_floatingText", "floatingText"));
            case "FloatingTextShownHiddenTrigger": {
                String state = strOr(t, "", "m_state", "state")
                        .toLowerCase(Locale.US);
                String v = state.contains("hidden") || state.contains("hide")
                        ? "hidden" : state.contains("shown")
                        || state.contains("show") ? "shown"
                        : onOffWord(t, "").equals("on") ? "shown"
                        : onOffWord(t, "").equals("off") ? "hidden" : "";
                return pair("floating_text_shown_hidden", v);
            }
            case "MacroDroidIconLongPressShortcutTrigger":
                ctx.detail("icon long-press shortcut imported as MDAuto's "
                        + "static shortcut trigger (run/terminal)");
                return pair("icon_shortcut_tapped", strOr(t, "",
                        "m_shortcutId", "shortcutId", "m_name", "name"));
            case "PriorityModeTrigger": {
                String state = strOr(t, "", "m_state", "state", "m_mode",
                        "mode").toLowerCase(Locale.US);
                Integer idx = optionInt(t, "m_selectedIndex",
                        "selectedIndex", "m_option", "option");
                String v = state.contains("priority") ? "priority"
                        : state.contains("silence") ? "silence"
                        : state.contains("alarm") ? "alarms"
                        : idx != null && idx == 1 ? "priority"
                        : idx != null && idx == 2 ? "silence"
                        : idx != null && idx == 3 ? "alarms"
                        : onOffWord(t, "");
                return pair("priority_mode_changed", v);
            }
            case "ScreenshotContentTrigger": {
                String text = strOr(t, "", "m_text", "text",
                        "m_textContains", "textContains", "m_contains",
                        "contains", "m_pattern", "pattern");
                String interval = numStr(t, "m_intervalSeconds",
                        "intervalSeconds", "m_interval", "interval");
                ctx.detail("screenshot-content checks periodically via "
                        + "accessibility screenshot + OCR (needs watcher "
                        + "accessibility and tesseract in the terminal; "
                        + "minimum 15s interval)");
                return pair("screenshot_content", text
                        + (interval == null ? "" : "|" + interval));
            }
            case "ShortcutTrigger":
                return pair("shortcut_tapped", strOr(t, "",
                        "m_shortcutId", "shortcutId", "m_macroName",
                        "macroName", "m_name", "name"));
            case "StopwatchTrigger": {
                Double secs = num(t, "m_seconds", "seconds",
                        "m_durationSeconds", "durationSeconds");
                Double mins = num(t, "m_minutes", "minutes");
                double total = (secs == null ? 0 : secs)
                        + (mins == null ? 0 : mins * 60);
                return pair("stopwatch_elapsed",
                        total > 0 ? trimNum(total) : "60");
            }
            case "TimerTrigger": {
                Double secs = num(t, "m_seconds", "seconds",
                        "m_durationSeconds", "durationSeconds",
                        "m_duration", "duration");
                Double mins = num(t, "m_minutes", "minutes");
                Double hours = num(t, "m_hours", "hours");
                double total = (secs == null ? 0 : secs)
                        + (mins == null ? 0 : mins * 60)
                        + (hours == null ? 0 : hours * 3600);
                boolean repeat = t.optBoolean("m_repeat", false)
                        || t.optBoolean("repeat", false);
                ctx.detail("timer arms when the macro is enabled/saved "
                        + "and the monitor is running");
                return pair("timer_elapsed",
                        (total > 0 ? trimNum(total) : "60")
                        + (repeat ? "|repeat" : ""));
            }
            default: {
                // Mapped but not hand-tuned (AppActivityLaunched, Location).
                String[] g = genericParams(e.mdautoId, t);
                return pair(e.mdautoId, g[0]);
            }
        }
    }

    // -------------------------------------------------------- action convert

    /** Returns converted action or null for placeholder. */
    private static Macro.ActionItem convertAction(JSONObject a, Ctx ctx) {
        String type = a.optString("m_classType", "");
        // Label/goto flow actions (names vary by export version; the
        // reference schema documents actionLabel on any action plus a
        // goto action, and labels are unique within the action list).
        if (type.equals("LabelAction") || type.equals("ActionLabelAction")
                || type.equals("MacroLabelAction"))
            return item("label",
                    strOr(a, "", "actionLabel", "m_label", "label",
                            "m_name", "name"), "");
        if (type.equals("GotoAction") || type.equals("GoToAction")
                || type.equals("GotoLabelAction") || type.equals("GoToLabelAction"))
            return item("goto",
                    strOr(a, "", "actionLabel", "m_gotoLabel", "gotoLabel",
                            "m_label", "label", "m_name", "name"), "");
        ImportMapping.Entry e = ImportMapping.lookup(type);
        if (e == null || e.isPlaceholder() || !"action".equals(e.kind)) return null;
        switch (type) {
            case "LaunchActivityAction": case "LaunchAppActivityAction": {
                String pkg = str(a, "m_packageToLaunch", "packageToLaunch",
                        "m_packageName", "packageName", "m_package", "package");
                String cls = str(a, "m_activityClass", "activityClass",
                        "m_className", "className", "m_activityName", "activityName");
                if (pkg != null && cls != null && !cls.isEmpty())
                    return item("open_activity", pkg + "/" + cls, "");
                if (pkg != null) return item("open_app", pkg, "");
                String component = str(a, "m_component", "component");
                if (component != null && component.contains("/"))
                    return item("open_activity", component, "");
                return null;
            }
            case "PauseAction": {
                Double secs = num(a, "m_delayInSeconds", "delayInSeconds",
                        "m_seconds", "seconds", "m_delay", "delay");
                Double ms = num(a, "m_delayInMilliSeconds", "delayInMilliSeconds",
                        "m_milliseconds", "milliseconds");
                String varSecs = str(a, "m_delayVariable", "delayVariable");
                if (secs == null && ms == null)
                    return varSecs == null ? null : item("wait", "{" + varSecs + "}", "");
                double total = (secs == null ? 0 : secs) + (ms == null ? 0 : ms / 1000.0);
                return item("wait", trimNum(total), "");
            }
            case "UIInteractionAction": return convertUiInteraction(a, ctx);
            case "ToastAction":
                return item("toast", textOf(a), "");
            case "NotificationAction": {
                String title = str(a, "m_title", "title", "m_notificationTitle");
                String body = str(a, "m_text", "text", "m_message", "message",
                        "m_body", "body", "m_notificationText");
                String text = title != null && body != null && !title.equals(body)
                        ? title + ": " + body : (body != null ? body : strOr(a, "", "m_title", "title"));
                return item("notification", text, "");
            }
            case "VibrateAction": {
                String ms = numStr(a, "m_duration", "duration", "m_vibrateDuration",
                        "vibrateDuration", "m_milliseconds", "milliseconds",
                        "m_length", "length", "m_time", "time");
                return item("vibrate", ms == null ? "500" : ms, "");
            }
            case "CameraFlashLightAction": {
                Boolean on = onOff(a);
                return item("flashlight", on == null ? "" : (on ? "on" : "off"), "");
            }
            case "OpenWebPageAction": {
                String url = str(a, "m_url", "url", "m_webPage", "webPage",
                        "m_address", "address", "m_link", "link");
                if (url == null) url = textOf(a);
                if (!url.contains("://") && !url.startsWith("{")) url = "https://" + url;
                return item("open_url", url, "");
            }
            case "HttpRequestAction": return convertHttp(a, ctx);
            case "ShellScriptAction": {
                String script = str(a, "m_script", "script", "m_command", "command",
                        "m_shellScript", "shellScript", "m_code", "code");
                if (script == null) script = textOf(a);
                String outVar = str(a, "m_variableToSaveResponse",
                        "variableToSaveResponse");
                if (outVar == null) outVar = outputVar(a);
                else outVar = sanitizeVarName(outVar);
                boolean root = a.optBoolean("m_useRoot", false)
                        || a.optBoolean("useRoot", false)
                        || a.optBoolean("m_root", false)
                        || (a.has("m_nonRoot") && !a.optBoolean("m_nonRoot", true));
                if (a.optBoolean("useShizuku", false)
                        || a.optBoolean("m_useShizuku", false))
                    return item("shizuku_shell", script, outVar);
                if (root) return item("root_shell", script, outVar);
                return item("shell", script, outVar);
            }
            case "SetVolumeAction": {
                String pct = percent(a, "m_volume", "volume", "m_level", "level",
                        "m_percentage", "percentage", "m_value", "value");
                return pct == null ? null : item("volume", pct, "");
            }
            case "SetBrightnessAction": {
                String pct = percent(a, "m_brightness", "brightness", "m_level",
                        "level", "m_percentage", "percentage", "m_value", "value");
                return pct == null ? null : item("brightness", pct, "");
            }
            case "SetScreenTimeoutAction": {
                String secs = numStr(a, "m_timeoutSeconds", "timeoutSeconds",
                        "m_seconds", "seconds", "m_timeout", "timeout",
                        "m_screenTimeout", "screenTimeout");
                if (secs == null) {
                    Double ms = num(a, "m_timeoutMs", "timeoutMs", "m_milliseconds");
                    if (ms != null) secs = trimNum(ms / 1000.0);
                }
                return secs == null ? null : item("screen_timeout", secs, "");
            }
            case "SetWifiAction": {
                Boolean on = onOff(a);
                if (on == null) { ctx.detail("Wi-Fi toggle cannot be expressed; needs on/off"); return null; }
                return item("wifi_toggle", on ? "on" : "off", "");
            }
            case "SetBluetoothAction": {
                Boolean on = onOff(a);
                if (on == null) { ctx.detail("Bluetooth toggle cannot be expressed; needs on/off"); return null; }
                return item("bluetooth_toggle", on ? "on" : "off", "");
            }
            case "SetPriorityMode": {
                Boolean on = onOff(a);
                if (on == null) return null;
                return item("dnd", on ? "on" : "off", "");
            }
            case "SendSMSAction": {
                String number = str(a, "m_phoneNumber", "phoneNumber", "m_number",
                        "number", "m_recipient", "recipient", "m_to", "to");
                if (number == null) {
                    JSONArray nums = firstArray(a, "m_phoneNumbers", "phoneNumbers",
                            "m_numbers", "numbers", "m_recipients", "recipients");
                    if (nums != null && nums.length() > 0) {
                        number = scalarString(nums.opt(0));
                        if (nums.length() > 1)
                            ctx.detail("SMS had " + nums.length()
                                    + " recipients; only the first was imported");
                    }
                }
                String msg = strOr(a, "", "m_message", "message", "m_text", "text",
                        "m_smsText", "smsText", "m_body", "body");
                return number == null ? null : item("send_sms", number, msg);
            }
            case "MakeCallAction": {
                String number = str(a, "m_phoneNumber", "phoneNumber", "m_number",
                        "number", "m_recipient", "recipient");
                return number == null ? null : item("make_call", number, "");
            }
            case "SendEmailAction": {
                String to = strOr(a, "", "m_emailAddress", "emailAddress",
                        "m_recipient", "recipient", "m_to", "to", "m_address", "address");
                String subject = strOr(a, "", "m_subject", "subject");
                String body = strOr(a, "", "m_body", "body", "m_message", "message",
                        "m_text", "text");
                return item("email", to, subject + "|" + body);
            }
            case "SpeakTextAction":
                return item("tts", textOf(a), "");
            case "ClipboardAction": case "UpdateClipboardAction": {
                String mode = strOr(a, "", "m_mode", "mode", "m_action", "action",
                        "m_option", "option").toLowerCase(Locale.US);
                if (mode.contains("get") || mode.contains("read") || mode.contains("save"))
                    return item("clipboard_get", outputVar(a).isEmpty() ? "clipboard" : outputVar(a), "");
                return item("clipboard", textOf(a), "");
            }
            case "TakeScreenshotAction": return item("screenshot", "", "");
            case "TakePictureAction": return item("take_photo", "", "");
            case "RecordMicrophoneAction": {
                String secs = numStr(a, "m_durationSeconds", "durationSeconds",
                        "m_seconds", "seconds", "m_duration", "duration");
                String path = strOr(a, "", "m_filePath", "filePath", "m_path", "path",
                        "m_fileName", "fileName");
                return item("record_audio", secs == null ? "10" : secs, path);
            }
            case "SetWallpaperAction": {
                String path = str(a, "m_filePath", "filePath", "m_path", "path",
                        "m_imagePath", "imagePath", "m_url", "url", "m_image", "image");
                return path == null ? null : item("set_wallpaper", path, "");
            }
            case "AddCalendarEntryAction": {
                String title = strOr(a, "", "m_title", "title", "m_eventTitle",
                        "eventTitle", "m_name", "name");
                String when = calendarWhen(a);
                String dur = numStr(a, "m_durationMinutes", "durationMinutes",
                        "m_duration", "duration");
                return item("calendar_add", title,
                        (when == null ? "" : when) + "|" + (dur == null ? "60" : dur));
            }
            case "GetContactsAction": {
                String name = strOr(a, "", "m_contactName", "contactName",
                        "m_name", "name", "m_searchText", "searchText", "m_text", "text");
                String var = outputVar(a);
                return item("contacts_lookup", name, var.isEmpty() ? "contact_result" : var);
            }
            case "WriteToFileAction": {
                String path = filePath(a);
                String text = strOr(a, "", "m_text", "text", "m_content", "content",
                        "m_fileText", "fileText", "m_data", "data");
                boolean append = a.optBoolean("m_append", false)
                        || a.optBoolean("append", false)
                        || strOr(a, "", "m_mode", "mode").toLowerCase(Locale.US).contains("append");
                if (path == null) return null;
                return item("file_write", (append ? "append:" : "") + path, text);
            }
            case "ReadFileAction": {
                String path = filePath(a);
                if (path == null) return null;
                String var = outputVar(a);
                return item("file_read", path, var.isEmpty() ? "file_contents" : var);
            }
            case "FileOperationAllFilesAction": return convertFileOp(a, ctx);
            case "JsonParseAction": {
                String input = strOr(a, "", "m_jsonText", "jsonText", "m_text", "text",
                        "m_input", "input", "m_json", "json");
                String path = strOr(a, "", "m_path", "path", "m_jsonPath", "jsonPath",
                        "m_key", "key");
                String var = outputVar(a);
                return item("json_parse", input, path + "|" + (var.isEmpty() ? "json_result" : var));
            }
            case "TextManipulationAction": {
                String mode = strOr(a, "", "m_mode", "mode", "m_operation",
                        "operation", "m_action", "action", "m_type", "type")
                        .toLowerCase(Locale.US);
                if (!mode.contains("regex") && !mode.contains("replace")) {
                    ctx.detail("text manipulation mode '" + mode
                            + "' has no MDAuto equivalent (only regex replace)");
                    return null;
                }
                String input = strOr(a, "", "m_inputText", "inputText", "m_text",
                        "text", "m_input", "input");
                String pattern = strOr(a, "", "m_pattern", "pattern", "m_regex",
                        "regex", "m_searchText", "searchText", "m_find", "find");
                String replacement = strOr(a, "", "m_replacement", "replacement",
                        "m_replaceText", "replaceText", "m_replace", "replace");
                String var = outputVar(a);
                return item("regex_replace", input,
                        pattern + "\n" + replacement + (var.isEmpty() ? "" : "\n" + var));
            }
            case "SetVariableAction": {
                String name = str(a, "m_variableName", "variableName", "m_name",
                        "name", "m_variable", "variable");
                if (name == null) return null;
                String finalName = ctx.localRenames.containsKey(name)
                        ? ctx.localRenames.get(name) : sanitizeVarName(name);
                // v12: a local set-variable declares the local if the
                // macro did not declare it, so it stays out of globals.
                boolean isLocal = anyTrue(a, "isLocalVar", "isLocal",
                        "m_isLocalVar", "m_isLocal");
                if (isLocal && ctx.macro != null
                        && !ctx.localNames.contains(finalName)) {
                    ctx.macro.declareLocal(finalName, "string", "");
                    ctx.localNames.add(finalName);
                    ctx.localRenames.put(name, finalName);
                    ctx.detail("local variable '" + finalName
                            + "' auto-declared from a local set-variable action");
                }
                String expr = str(a, "m_expression", "expression", "m_mathExpression",
                        "mathExpression", "m_formula", "formula");
                if (expr != null && !expr.trim().isEmpty())
                    return item("math", expr, finalName);
                String value = str(a, "m_value", "value", "m_text", "text",
                        "m_stringValue", "stringValue", "m_newValue", "newValue");
                if (value == null)
                    value = numStr(a, "m_intValue", "intValue",
                            "m_decimalValue", "decimalValue",
                            "m_newIntValue", "m_newDoubleValue");
                if (value == null && (a.has("m_booleanValue")
                        || a.has("booleanValue") || a.has("m_newBooleanValue")))
                    value = String.valueOf(a.optBoolean("m_booleanValue",
                            a.optBoolean("booleanValue",
                                    a.optBoolean("m_newBooleanValue", false))));
                if (value == null) {
                    Object v = a.opt("m_variableValue");
                    if (v instanceof JSONObject)
                        value = variableValue((JSONObject) v, ctx.r);
                    else if (v != null && v != JSONObject.NULL) value = scalarString(v);
                }
                return item("set_var", finalName, value == null ? "" : value);
            }
            case "MessageDialogAction": case "ConfirmDialogAction":
            case "OptionDialogAction": {
                String msg = strOr(a, "", "m_message", "message", "m_text", "text",
                        "m_title", "title", "m_dialogText", "dialogText");
                String var = outputVar(a);
                if ("OptionDialogAction".equals(type))
                    ctx.detail("option dialog imported as OK/Cancel dialog; options are lost");
                return item("dialog", msg, var.isEmpty() ? "dialog_result" : var);
            }
            case "PlaySoundAction": {
                String sound = str(a, "m_sound", "sound", "m_filePath", "filePath",
                        "m_path", "path", "m_ringtone", "ringtone", "m_uri", "uri");
                return item("play_sound", sound == null ? "notification" : sound, "");
            }
            case "ControlMediaAction": {
                String mode = strOr(a, "", "m_action", "action", "m_mode", "mode",
                        "m_command", "command", "m_option", "option")
                        .toLowerCase(Locale.US);
                String cmd = null;
                if (mode.contains("pause")) cmd = "pause";
                else if (mode.contains("play")) cmd = "play";
                else if (mode.contains("next")) cmd = "next";
                else if (mode.contains("prev")) cmd = "prev";
                else if (mode.contains("stop")) cmd = "stop";
                else if (mode.contains("toggle")) cmd = "toggle";
                if (cmd == null) {
                    ctx.detail("media control mode '" + mode + "' not recognised");
                    return null;
                }
                return item("media_control", cmd, "");
            }
            case "PressBackAction": return item("global_action", "back", "");
            case "LaunchHomeScreenAction": return item("global_action", "home", "");
            case "ExpandCollapseStatusBarAction": {
                Integer opt = optionInt(a, "m_option", "option");
                String mode = strOr(a, "", "m_mode", "mode", "m_action", "action")
                        .toLowerCase(Locale.US);
                if ((opt != null && opt == 0) || mode.contains("expand"))
                    return item("expand_notifications", "", "");
                if ((opt != null && opt == 1) || mode.contains("collapse"))
                    return item("global_action", "notifications", "");
                return item("expand_notifications", "", "");
            }
            case "ForceMacroRunAction": {
                String target = macroRef(a, ctx);
                return target == null ? null : item("run_macro", target, "");
            }
            case "ActionBlockAction": {
                String target = macroRef(a, ctx);
                if (target == null) return null;
                // v12: inputVarsMap/outputVarsMap map onto run_block's
                // input/output spec; block locals stay local.
                StringBuilder spec = new StringBuilder();
                JSONObject inputs = a.optJSONObject("inputVarsMap");
                if (inputs != null) {
                    Iterator<String> it = inputs.keys();
                    while (it.hasNext()) {
                        String k = it.next();
                        String v = scalarString(inputs.opt(k));
                        if (v.contains(",") || v.contains(";"))
                            ctx.detail("action block input '" + k
                                    + "' contains a comma/semicolon, which "
                                    + "the run_block input format cannot "
                                    + "carry verbatim - check it");
                        if (spec.length() > 0) spec.append(',');
                        spec.append(sanitizeVarName(k)).append('=').append(v);
                    }
                }
                JSONObject outputs = a.optJSONObject("outputVarsMap");
                if (outputs != null && outputs.length() > 0) {
                    if (spec.length() > 0) spec.append(';');
                    spec.append("out:");
                    Iterator<String> it = outputs.keys();
                    boolean first = true;
                    while (it.hasNext()) {
                        String blockVar = it.next();
                        String callerVar = scalarString(outputs.opt(blockVar));
                        if (!first) spec.append(',');
                        first = false;
                        spec.append(sanitizeVarName(callerVar)).append('=')
                                .append(sanitizeVarName(blockVar));
                    }
                }
                if (a.optBoolean("continueActionsWithoutWaiting", false))
                    ctx.detail("action block call was asynchronous "
                            + "(continue without waiting); imported "
                            + "synchronous - following actions now wait");
                JSONObject inDict = a.optJSONObject("inputDictionaryMap");
                JSONObject outDict = a.optJSONObject("outputDictionaryMap");
                if ((inDict != null && inDict.length() > 0)
                        || (outDict != null && outDict.length() > 0))
                    ctx.detail("action block dictionary-key input/output "
                            + "mapping not imported; whole variables are "
                            + "passed instead");
                return item("run_block", target, spec.toString());
            }
            case "DisableMacroAction": {
                String target = macroRef(a, ctx);
                if (target == null) return null;
                Integer state = optionInt(a, "m_state", "state");
                if (state != null && state == 0)
                    return item("enable_macro", target, "");
                if (state != null && state == 2) {
                    ctx.detail("macro toggle imported as disable; "
                            + "check the intended state");
                    return item("disable_macro", target, "");
                }
                if ((state == null || state == -1)
                        && a.optBoolean("m_enable", false))
                    return item("enable_macro", target, "");
                return item("disable_macro", target, "");
            }
            case "IfConditionAction": {
                // v12: the nested constraint list (any count, AND/OR)
                // becomes the If marker's condition constraints.
                List<Macro.Constraint> conds =
                        convertConditionConstraints(a, ctx);
                if (conds == null) {
                    ctx.detail("if condition cannot be expressed as "
                            + "MDAuto constraints");
                    return null;
                }
                Macro.ActionItem ifItem = item("if", "", "");
                ifItem.constraints = conds;
                ifItem.constraintsOr = a.optBoolean("m_isOrCondition", false);
                return ifItem;
            }
            case "ElseAction": return item("else", "", "");
            case "EndIfAction": return item("endif", "", "");
            case "EndLoopAction": return item("end_loop", "", "");
            case "BreakFromLoopAction": return item("break_loop", "", "");
            case "ContinueLoopAction": return item("continue_loop", "", "");
            case "LoopAction": return convertLoop(a, ctx);
            case "IterateDictionaryAction": {
                String var = str(a, "m_variableName", "variableName", "m_name",
                        "name", "m_dictionaryVariable", "dictionaryVariable",
                        "m_arrayVariable", "arrayVariable");
                if (var == null) return null;
                String itemVar = strOr(a, "item", "m_itemVariable", "itemVariable",
                        "m_iteratorVariable", "iteratorVariable");
                return item("loop", "foreach:" + sanitizeVarName(itemVar) + "|"
                        + sanitizeVarName(var), "");
            }
            case "ArrayManipulationAction": case "ClearDictionaryArrayEntryAction":
                return convertVarOp(a, ctx);
            case "FloatingButtonConfigureAction": {
                Boolean on = onOff(a);
                String mode = on == null ? "toggle" : (on ? "on" : "off");
                String target = strOr(a, "", "m_macroName", "macroName",
                        "m_name", "name");
                return item("floating_button", mode, target);
            }
            case "CustomSceneAction": {
                // v12: a real multi-item layout goes to the scene store
                // and the action shows that saved scene.
                JSONObject sceneObj = null;
                for (String k : new String[]{"m_scene", "scene",
                        "m_customScene", "customScene", "m_layout",
                        "layout"}) {
                    sceneObj = a.optJSONObject(k);
                    if (sceneObj != null) break;
                }
                JSONArray layoutItems = firstArray(a, "m_items", "items",
                        "m_sceneItems", "sceneItems", "m_elements",
                        "elements", "m_views", "views");
                if (sceneObj != null || layoutItems != null) {
                    JSONObject sj = sceneObj != null
                            ? sceneObj : new JSONObject();
                    try {
                        if (layoutItems != null && !sj.has("items")
                                && !sj.has("m_items"))
                            sj.put("items", layoutItems);
                        String sname = strOr(a, "", "m_sceneName",
                                "sceneName", "m_name", "name", "m_title",
                                "title");
                        if (sname.isEmpty()) sname = ctx.macroName + " scene";
                        if (!sj.has("name") && !sj.has("m_name"))
                            sj.put("name", sname);
                    } catch (Exception ignored) { }
                    ctx.r.pendingScenes.add(sj);
                    ctx.detail("custom scene layout imported into the v12 "
                            + "multi-item scene store");
                    return item("scene_show",
                            "scene:" + strOr(sj, ctx.macroName + " scene",
                                    "name", "m_name"), "");
                }
                String text = str(a, "m_text", "text", "m_title", "title",
                        "m_sceneText", "sceneText", "m_message", "message");
                if (text == null) {
                    ctx.detail("custom scene layout cannot be imported; only a "
                            + "simple text/buttons scene dialog is supported");
                    return null;
                }
                String buttons = "";
                JSONArray arr = firstArray(a, "m_buttons", "buttons",
                        "m_buttonLabels", "buttonLabels");
                if (arr != null) {
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < arr.length(); i++) {
                        if (sb.length() > 0) sb.append(',');
                        Object b = arr.opt(i);
                        sb.append(b instanceof JSONObject
                                ? strOr((JSONObject) b, "OK", "text", "m_text",
                                        "label", "m_label", "name")
                                : scalarString(b));
                    }
                    buttons = sb.toString();
                }
                String var = outputVar(a);
                return item("scene_dialog", text,
                        buttons + "|" + (var.isEmpty() ? "scene_result" : var));
            }

            // ---- v4 actions ----
            case "SayTimeAction":
                return item("say_time",
                        a.optBoolean("m_12Hour", false) ? "12h" : "24h", "");
            case "VoiceInputAction": {
                String var = variableNameOf(a, ctx, "variableName",
                        "m_variableName", "m_variable", "variable");
                String lang = strOr(a, "", "language", "m_language");
                return item("voice_input",
                        var == null ? "voice_text" : var, lang);
            }
            case "ForwardSMSAction": {
                String number = contactNumber(a);
                return number == null ? null : item("forward_sms", number, "");
            }
            case "SpeakerPhoneAction": {
                Integer state = optionInt(a, "m_state", "state");
                return item("speakerphone",
                        state != null && state == 1 ? "off"
                        : state != null && state == 2 ? "" : "on", "");
            }
            case "MuteMicrophoneAction": {
                Integer state = optionInt(a, "m_state", "state");
                return item("mute_mic",
                        state != null && state == 1 ? "off"
                        : state != null && state == 2 ? "" : "on", "");
            }
            case "OpenCallLogAction":
                return item("open_call_log", "", "");
            case "ClearVariablesAction": {
                Integer mode = optionInt(a, "selectionMode", "m_selectionMode");
                if (mode != null && mode == 1) {
                    String pattern = strOr(a, "", "pattern", "m_pattern");
                    boolean regex = a.optBoolean("useRegex", false);
                    return item("clear_variables",
                            (regex ? "regex:" : "pattern:") + pattern, "");
                }
                java.util.List<String> names = stringList(a, "variableNames",
                        "m_variableNames", "selectedVariableNames");
                return item("clear_variables", joinList(names), "");
            }
            case "DeleteVariableAction": {
                Integer mode = optionInt(a, "selectionMode", "m_selectionMode");
                if (mode != null && mode == 2) {
                    String pattern = strOr(a, "", "pattern", "m_pattern");
                    boolean regex = a.optBoolean("useRegex", false);
                    return item("delete_var",
                            (regex ? "regex:" : "pattern:") + pattern, "");
                }
                if (mode != null && mode == 1) {
                    java.util.List<String> names = stringList(a,
                            "selectedVariableNames", "variableNames");
                    return names.isEmpty() ? null
                            : item("delete_var", joinList(names), "");
                }
                String var = variableNameOf(a, ctx, "variableName",
                        "m_variableName", "m_name", "name");
                return var == null ? null : item("delete_var", var, "");
            }
            case "DisableCategoryAction": {
                java.util.List<String> cats = stringList(a, "categoriesList",
                        "m_categoriesList");
                String cat = cats.isEmpty()
                        ? strOr(a, "", "m_category", "category") : joinList(cats);
                Integer state = optionInt(a, "m_state", "state");
                if (state != null && state == 0)
                    return item("enable_category", cat, "");
                if (state != null && state == 2)
                    return item("enable_category", "toggle:" + cat, "");
                if ((state == null) && a.optBoolean("m_enable", false))
                    return item("enable_category", cat, "");
                return item("disable_category", cat, "");
            }
            case "SetAutoRotateAction": {
                Integer state = optionInt(a, "m_state", "state");
                return item("auto_rotate",
                        state != null && state == 1 ? "off"
                        : state != null && state == 2 ? "toggle" : "on", "");
            }
            case "SetAutoSyncAction": {
                Integer state = optionInt(a, "m_state", "state");
                return item("auto_sync",
                        state != null && state == 1 ? "off"
                        : state != null && state == 2 ? "toggle" : "on", "");
            }
            case "ScreenOnAction":
                return a.optBoolean("m_screenOff", false)
                        ? item("lock_screen", "", "")
                        : item("screen_wake", "10", "");
            case "DimScreenAction": {
                boolean on = a.optBoolean("m_dimScreenOn", true);
                String pct = numStr(a, "m_percent", "percent", "m_percentage");
                return item("dim_screen", on ? (pct == null ? "50" : pct) : "off", "");
            }
            case "InputKeyEventAction": {
                String code = numStr(a, "keyCode", "m_keyCode", "m_key", "key");
                if (code == null) {
                    String var = str(a, "keyCodeVarName", "m_keyCodeVarName");
                    if (var != null) code = "{" + sanitizeVarName(var) + "}";
                }
                return code == null ? null : item("key_event", code, "");
            }
            case "ReadScreenContentsAction": {
                String var = variableNameOf(a, ctx, "variableName",
                        "m_variableName", "m_variable", "variable");
                return item("read_screen", var == null ? "screen_text" : var, "");
            }
            case "CheckTextOnScreenAction": {
                String text = strOr(a, "", "textToCheck", "m_textToCheck",
                        "m_text", "text");
                String var = variableNameOf(a, ctx, "booleanVariableName",
                        "m_booleanVariableName");
                return item("check_text_screen", text,
                        var == null ? "text_on_screen" : var);
            }
            case "ClearNotificationsAction": {
                java.util.List<String> pkgs = stringList(a,
                        "m_packageNameList", "packageNameList");
                String match = strOr(a, "", "m_matchText", "matchText",
                        "titleContent", "messageContent");
                String param = !pkgs.isEmpty() ? joinList(pkgs) : match;
                return item("notification_clear", param, "");
            }
            case "NotificationInteractionAction": {
                String pkg = strOr(a, "", "packageName", "m_packageName",
                        "appText", "m_appText");
                String match = strOr(a, "", "matchText", "m_matchText",
                        "titleContent", "messageContent");
                String param = !pkg.isEmpty() ? pkg : match;
                Integer opt = optionInt(a, "actionsOption", "m_actionsOption");
                String button = "";
                if (opt != null && opt >= 1 && opt <= 5) button = String.valueOf(opt);
                else if (opt != null && opt == 6)
                    button = strOr(a, "", "actionText", "m_actionText");
                return item("notification_click", param, button);
            }
            case "GetNotificationsAction": {
                String var = variableNameOf(a, ctx, "outputVarName",
                        "m_outputVarName", "variableName");
                java.util.List<String> pkgs = stringList(a, "packageNameList",
                        "m_packageNameList");
                return item("get_notifications",
                        var == null ? "notifications" : var, joinList(pkgs));
            }
            case "FloatingTextAction": {
                Integer opt = optionInt(a, "option", "m_option");
                if (opt != null && (opt == 1 || opt == 2))
                    return item("hide_floating", "", "");
                String text = strOr(a, "", "textToDisplay", "m_textToDisplay",
                        "m_text", "text");
                String macro = strOr(a, "", "macroNameToRun", "m_macroNameToRun");
                return item("floating_text", text, macro);
            }
            case "KillBackgroundAppAction": {
                java.util.List<String> pkgs = stringList(a,
                        "m_packageNameList", "packageNameList");
                String single = str(a, "killByPackageName", "m_packageToClose",
                        "packageName", "m_packageName");
                String param = !pkgs.isEmpty() ? joinList(pkgs)
                        : single == null ? "" : single;
                if (param.equals("all.applications")) param = "";
                return item("kill_background", param, "");
            }
            case "ConfigureAppNotificationsAction": {
                JSONArray list = firstArray(a, "m_appList", "appList");
                if (list != null && list.length() > 0) {
                    JSONObject first = list.optJSONObject(0);
                    if (first != null) {
                        String pkg = strOr(first, "", "m_packageName",
                                "packageName");
                        Integer state = optionInt(first, "m_stateChange",
                                "stateChange");
                        if (list.length() > 1)
                            ctx.detail("app notification action had "
                                    + list.length() + " apps; only the first "
                                    + "was imported");
                        return item("app_notification_settings",
                                pkg + (state == null ? ""
                                        : state == 1 ? "|on" : "|off"), "");
                    }
                }
                String pkg = packageOf(a);
                return item("app_notification_settings",
                        pkg == null ? "" : pkg, "");
            }
            case "GetInstalledAppsAction": {
                String var = variableNameOf(a, ctx, "dictionaryVarName",
                        "m_dictionaryVarName", "variableName");
                boolean userOnly = a.optBoolean("userAppsOnly", false);
                return item("installed_apps",
                        var == null ? "installed_apps" : var,
                        userOnly ? "" : "all");
            }
            case "SendIntentAction": {
                String action = strOr(a, "", "m_action", "action");
                String pkg = strOr(a, "", "m_packageName", "packageName");
                String cls = strOr(a, "", "m_className", "className");
                String component = !pkg.isEmpty() && !cls.isEmpty()
                        ? pkg + "/" + cls : pkg;
                StringBuilder extras = new StringBuilder();
                String data = str(a, "m_data", "data");
                String mime = str(a, "m_mimeType", "mimeType");
                String category = str(a, "m_category", "category",
                        "customCategoryValue");
                if (data != null) appendExtra(extras, "data", data);
                if (mime != null) appendExtra(extras, "type", mime);
                if (category != null) appendExtra(extras, "category", category);
                for (int i = 1; i <= 10; i++) {
                    String name = str(a, "m_extra" + i + "Name",
                            "extra" + i + "Name");
                    String value = str(a, "m_extra" + i + "Value",
                            "extra" + i + "Value");
                    if (name == null || value == null) continue;
                    Integer extraType = optionInt(a, "m_extra" + i + "Type",
                            "extra" + i + "Type");
                    String prefix = "";
                    if (extraType != null) {
                        if (extraType == 2) prefix = "bool:";
                        else if (extraType == 3) prefix = "int:";
                        else if (extraType == 4) prefix = "long:";
                        else if (extraType == 5) prefix = "float:";
                        else if (extraType == 6) prefix = "double:";
                        else if (extraType == 7) prefix = "array:";
                        else if (extraType == 8) prefix = "uri:";
                    }
                    appendExtra(extras, name, prefix + value);
                }
                String target = strOr(a, "Broadcast", "m_target", "target")
                        .toLowerCase(Locale.US);
                String mode = target.contains("activity") ? "activity"
                        : target.contains("service") ? "service" : "broadcast";
                return item("send_intent",
                        action + "|" + component + "|" + extras, mode);
            }
            case "ShareTextAction": {
                String text = strOr(a, "", "textToShare", "m_textToShare",
                        "m_text", "text");
                String pkg = strOr(a, "", "m_packageName", "packageName");
                return item("share_text", text,
                        pkg.isEmpty() ? "" : "|" + pkg);
            }
            case "OpenLastPhotoAction":
                return item("open_last_photo",
                        strOr(a, "", "packageName", "m_packageName"), "");
            case "AuthenticateUserAction": {
                String var = variableNameOf(a, ctx, "variableName",
                        "m_variableName");
                return item("biometric_auth",
                        var == null ? "auth_result" : var, "boolean");
            }
            case "SetAlarmClockAction": {
                Integer opt = optionInt(a, "m_option", "option");
                if (opt != null && opt == 2)
                    return item("set_alarm", "dismiss", "");
                if (opt != null && opt == 1) {
                    ctx.detail("clear/disable alarm imported as dismiss");
                    return item("set_alarm", "dismiss", "");
                }
                String time;
                if (a.optBoolean("m_relative", false)) {
                    Double mins = num(a, "m_delayInMinutes", "delayInMinutes");
                    Double hours = num(a, "m_delayInHours", "delayInHours");
                    long total = (mins == null ? 0 : mins.longValue())
                            + (hours == null ? 0 : hours.longValue() * 60);
                    java.util.Calendar cal = java.util.Calendar.getInstance();
                    cal.add(java.util.Calendar.MINUTE, (int) total);
                    time = String.format(Locale.US, "%02d:%02d",
                            cal.get(java.util.Calendar.HOUR_OF_DAY),
                            cal.get(java.util.Calendar.MINUTE));
                } else {
                    String hour = numStr(a, "m_hour", "hour");
                    String minute = numStr(a, "m_minute", "minute");
                    if (hour == null) return null;
                    time = String.format(Locale.US, "%02d:%02d",
                            Integer.parseInt(hour),
                            minute == null ? 0 : Integer.parseInt(minute));
                }
                String label = strOr(a, "", "m_label", "label");
                JSONArray days = a.optJSONArray("m_daysOfWeek");
                if (days != null && !a.optBoolean("m_oneOff", true)) {
                    String[] names = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < Math.min(7, days.length()); i++)
                        if (days.optBoolean(i, false)) {
                            if (sb.length() > 0) sb.append(',');
                            sb.append(names[i]);
                        }
                    if (sb.length() > 0) label += "|days=" + sb;
                }
                return item("set_alarm", time, label);
            }
            case "StopWatchAction": {
                Integer opt = optionInt(a, "m_option", "option");
                String cmd = opt != null && opt == 1 ? "pause"
                        : opt != null && opt == 2 ? "reset"
                        : opt != null && opt == 3 ? "reset_start" : "start";
                return item("stopwatch", cmd, "");
            }
            case "SyncAccountAction": {
                java.util.List<String> auths = stringList(a, "m_authorities",
                        "authorities");
                return item("sync_now", joinList(auths), "");
            }
            case "SetRingtoneAction": {
                String uri = str(a, "m_ringtoneUri", "ringtoneUri", "m_uri", "uri");
                String name = strOr(a, "", "m_ringtoneName", "ringtoneName");
                return item("set_ringtone", uri == null ? name : uri, "");
            }
            case "SetQuickSettingsStateAction": {
                Integer toggle = optionInt(a, "m_toggleOption", "toggleOption");
                String state = toggle != null && toggle == 0 ? "on"
                        : toggle != null && toggle == 1 ? "off" : "inactive";
                String label = strOr(a, "", "label", "m_label");
                return item("tile_state",
                        "|" + state + (label.isEmpty() ? "" : "|label=" + label), "");
            }
            case "RefreshWidgetAction":
                return item("widget_refresh",
                        strOr(a, "", "widgetName", "m_widgetName"), "");
            case "ConnectivityCheckAction": {
                String site = strOr(a, "", "site", "m_site", "m_url", "url");
                String var = variableNameOf(a, ctx, "variable", "m_variable",
                        "variableName", "m_variableName");
                return item("connectivity_check", site,
                        var == null ? "connectivity" : var);
            }
            case "WifiSSIDScanAction": {
                String var = variableNameOf(a, ctx, "variableName",
                        "m_variableName");
                return item("wifi_scan", var == null ? "wifi_networks" : var, "");
            }
            case "GetDataUsedAction": {
                String var = variableNameOf(a, ctx, "variableName",
                        "m_variableName");
                Integer network = optionInt(a, "networkType", "m_networkType");
                Integer unit = optionInt(a, "unit", "m_unit");
                Double amount = num(a, "rollingAmount", "m_rollingAmount");
                Double unitMins = num(a, "rollingUnitMinutes",
                        "m_rollingUnitMinutes");
                double days = 30;
                if (amount != null)
                    days = amount * (unitMins == null ? 1440 : unitMins) / 1440.0;
                String param2 = trimNum(Math.max(1, Math.round(days))) + "|"
                        + (network != null && network == 1 ? "wifi" : "cellular")
                        + "|" + (unit != null && unit == 0 ? "kb"
                                : unit != null && unit == 1 ? "mb"
                                : unit != null && unit == 2 ? "gb" : "bytes");
                return item("data_used",
                        var == null ? "data_used_bytes" : var, param2);
            }
            case "SensorReadAction": {
                String sensor = str(a, "sensorType", "m_sensorType",
                        "sensorName", "m_sensorName");
                if (sensor == null) return null;
                String var = variableNameOf(a, ctx, "readingVariableName",
                        "m_readingVariableName", "variableName");
                String success = variableNameOf(a, ctx, "successVariableName",
                        "m_successVariableName");
                return item("sensor_read",
                        sensor + "|" + (var == null ? "sensor_value" : var),
                        success == null ? "" : success);
            }
            case "ReadSoundLevelAction": {
                String var = variableNameOf(a, ctx, "maxVariableName",
                        "m_maxVariableName", "averageVariableName",
                        "m_averageVariableName", "minVariableName");
                String capture = strOr(a, "1000", "captureLengthText",
                        "m_captureLengthText", "captureLength");
                return item("sound_level",
                        var == null ? "sound_level_db" : var, capture);
            }
            case "ForceLocationUpdateAction": {
                String var = variableNameOf(a, ctx, "dictionaryVariableName",
                        "m_dictionaryVariableName", "variableName");
                String timeout = numStr(a, "timeoutSeconds", "m_timeoutSeconds");
                return item("force_location", var == null ? "location" : var,
                        timeout == null ? "15" : timeout);
            }
            case "EncryptDecryptTextAction": {
                Integer opt = optionInt(a, "option", "m_option");
                String text = strOr(a, "", "sourceText", "m_sourceText",
                        "m_text", "text");
                String pass = strOr(a, "", "password", "m_password",
                        "passphrase", "m_passphrase");
                String var = variableNameOf(a, ctx, "outputVariableName",
                        "m_outputVariableName", "variableName");
                boolean decrypt = opt != null && opt == 1;
                return item(decrypt ? "decrypt_text" : "encrypt_text",
                        pass + "|" + text,
                        var == null ? (decrypt ? "decrypted" : "encrypted") : var);
            }
            case "JavaScriptAction": {
                String script = strOr(a, "", "scriptText", "m_scriptText",
                        "m_script", "script", "m_code", "code");
                String var = variableNameOf(a, ctx, "stringVariableName",
                        "m_stringVariableName", "variableName");
                return item("javascript", script, var == null ? "" : var);
            }
            case "UDPCommandAction": {
                String host = strOr(a, "", "m_destination", "destination",
                        "m_host", "host");
                String port = numStr(a, "m_port", "port");
                String message = strOr(a, "", "m_message", "message",
                        "m_text", "text");
                if (host.isEmpty()) return null;
                return item("udp_send",
                        host + ":" + (port == null ? "0" : port), message);
            }
            case "MqttPublishAction": {
                String host = strOr(a, "", "m_host", "host", "m_broker",
                        "broker", "m_server", "server", "m_address", "address");
                String port = numStr(a, "m_port", "port");
                String topic = strOr(a, "", "m_topic", "topic");
                String payload = strOr(a, "", "m_payload", "payload",
                        "m_message", "message", "m_text", "text");
                if (host.isEmpty() || topic.isEmpty()) return null;
                return item("mqtt_publish",
                        host + ":" + (port == null ? "1883" : port) + "|" + topic,
                        payload);
            }
            case "HomeAssistantCallAction": {
                String base = strOr(a, "", "m_baseUrl", "baseUrl", "m_url",
                        "url", "m_server", "server");
                String service = strOr(a, "", "m_service", "service",
                        "domainService", "m_domainService");
                String domain = strOr(a, "", "m_domain", "domain");
                if (!domain.isEmpty() && !service.contains("."))
                    service = domain + "." + service;
                String token = strOr(a, "", "m_token", "token",
                        "accessToken", "m_accessToken");
                String data = strOr(a, "", "m_data", "data", "m_json", "json",
                        "entityId", "m_entityId");
                if (base.isEmpty() || service.isEmpty()) return null;
                if (!data.isEmpty() && !data.trim().startsWith("{"))
                    data = "{\"entity_id\":\"" + data + "\"}";
                return item("home_assistant",
                        base + "|" + service + "|" + token, data);
            }
            case "ContactViaAppAction": {
                String pkg = strOr(a, "", "appPackage", "m_appPackage",
                        "packageName", "m_packageName", "appName", "m_appName")
                        .toLowerCase(Locale.US);
                String app = pkg.contains("telegram") ? "telegram"
                        : pkg.contains("signal") ? "signal"
                        : pkg.contains("sms") || pkg.contains("messaging")
                        ? "sms" : "whatsapp";
                String number = contactNumber(a);
                return number == null ? null
                        : item("contact_via_app", app, number + "|");
            }
            case "RecordVideoAction": {
                Integer opt = optionInt(a, "option", "m_option");
                if (opt != null && opt == 1) {
                    ctx.detail("stop-recording variant has no MDAuto equivalent");
                    return null;
                }
                Double duration = num(a, "duration", "m_duration");
                Integer unit = optionInt(a, "timeUnit", "m_timeUnit");
                long secs = duration == null ? 30 : duration.longValue()
                        * (unit != null && unit == 1 ? 60 : 1);
                return item("record_video", String.valueOf(secs), "");
            }
            case "GetCalendarEventsAction": {
                Double duration = num(a, "durationValue", "m_durationValue");
                Integer unit = optionInt(a, "durationUnit", "m_durationUnit");
                double days = duration == null ? 7
                        : duration * (unit != null && unit == 0 ? 1.0 / 1440
                                : unit != null && unit == 1 ? 1.0 / 24 : 1);
                String var = variableNameOf(a, ctx, "outputDictionaryVarName",
                        "m_outputDictionaryVarName", "variableName");
                return item("get_calendar",
                        trimNum(Math.max(1, Math.round(days))),
                        var == null ? "calendar_events" : var);
            }
            case "SilentModeVibrateOffAction": {
                Integer opt = optionInt(a, "option", "m_option");
                return item("silent_vibrate",
                        opt != null && opt == 1 ? "off" : "on", "");
            }
            case "GenerateQRCodeAction": {
                String text = strOr(a, "", "qrText", "m_qrText", "m_text", "text");
                Integer mode = optionInt(a, "displayMode", "m_displayMode");
                String filename = strOr(a, "", "filename", "m_filename");
                String param2 = mode != null && mode == 0 ? "display"
                        : filename.isEmpty() ? "" : "|" + filename;
                return item("qr_generate", text, param2);
            }
            // ---- v5 actions ----
            case "VoiceSearchAction":
                return item("voice_search", strOr(a, "", "m_language",
                        "language", "m_locale", "locale"), "");
            case "SendDataSMSAction": {
                String number = contactNumber(a);
                String port = numStr(a, "m_port", "port", "m_dataPort");
                if (number == null) return null;
                return item("send_data_sms",
                        number + "|" + (port == null ? "8901" : port),
                        textOf(a));
            }
            case "AnswerCallAction":
                return item("answer_call", "", "");
            case "RejectCallAction":
                return item("reject_call", "", "");
            case "ClearCallLogAction":
                return item("clear_call_log", strOr(a, "", "m_number",
                        "number", "m_phoneNumber", "phoneNumber"), "");
            case "DisableTriggerAction": {
                String trig = strOr(a, "", "m_triggerName", "triggerName",
                        "m_trigger", "trigger", "m_name", "name",
                        "m_triggerId", "triggerId");
                String macro = strOr(a, "", "macroName", "m_macroName");
                String target = macro.isEmpty() ? trig : macro + ":" + trig;
                Boolean on = onOff(a);
                Integer opt = optionInt(a, "option", "m_option",
                        "m_state", "state");
                boolean enable = on != null ? on
                        : opt != null && opt == 0;
                // option lists usually list Enable first; explicit
                // boolean fields win via onOff() above.
                return item(enable ? "enable_trigger" : "disable_trigger",
                        target, "");
            }
            case "SetAirplaneModeAction":
                return item("set_airplane_mode", onOffWord(a, "on"), "");
            case "SetDataAction":
                return item("set_mobile_data", onOffWord(a, "on"), "");
            case "SetGPSAction":
            case "SetLocationModeAction": {
                String m = strOr(a, "", "m_mode", "mode", "m_locationMode",
                        "locationMode").toLowerCase(Locale.US);
                String v = m.contains("high") ? "high"
                        : m.contains("battery") || m.contains("saving")
                        ? "battery" : m.contains("device") ? "device"
                        : onOffWord(a, "on");
                return item("set_gps_mode", v, "");
            }
            case "SetNFCAction":
                return item("set_nfc", onOffWord(a, "on"), "");
            case "SetHotspotAction":
                return item("set_hotspot", onOffWord(a, "on"),
                        strOr(a, "", "m_ssid", "ssid"));
            case "BluetoothTetheringAction":
                return item("set_bluetooth_tethering",
                        onOffWord(a, "on"), "");
            case "USBTetheringAction":
                return item("set_usb_tethering", onOffWord(a, "on"), "");
            case "ForceScreenRotationAction": {
                String m = strOr(a, "", "m_orientation", "orientation",
                        "m_mode", "mode").toLowerCase(Locale.US);
                Integer opt = optionInt(a, "option", "m_option");
                String v = m.contains("reverse") && m.contains("land")
                        ? "reverse_landscape"
                        : m.contains("reverse") ? "reverse_portrait"
                        : m.contains("land") ? "landscape"
                        : m.contains("auto") ? "auto"
                        : opt != null && opt == 1 ? "landscape" : "portrait";
                return item("force_rotation", v, "");
            }
            case "AmbientDisplayAction":
                return item("ambient_display_set", onOffWord(a, "on"), "");
            case "DarkThemeAction": {
                String m = strOr(a, "", "m_mode", "mode")
                        .toLowerCase(Locale.US);
                return item("dark_theme_set",
                        m.contains("auto") ? "auto" : onOffWord(a, "on"), "");
            }
            case "ImmersiveModeAction": {
                String secs = numStr(a, "m_seconds", "seconds",
                        "m_duration", "duration");
                return item("immersive_mode", secs == null ? "30" : secs, "");
            }
            case "CaptureNextClickXYAction": {
                String var = variableNameOf(a, ctx, "m_variableName",
                        "variableName", "m_variable", "variable");
                String timeout = numStr(a, "m_timeout", "timeout",
                        "m_seconds", "seconds");
                return item("capture_next_tap",
                        var == null ? "tap_xy" : var,
                        timeout == null ? "" : timeout);
            }
            case "BlockTouchesAction": {
                String secs = numStr(a, "m_seconds", "seconds",
                        "m_duration", "duration", "m_timeout", "timeout");
                return item("block_touches", onOffWord(a, "on"),
                        secs == null ? "" : secs);
            }
            case "OCRAction": {
                String path = filePath(a);
                String var = variableNameOf(a, ctx, "m_variableName",
                        "variableName", "m_outputVariable", "outputVariable");
                if (path == null) {
                    ctx.detail("OCR action had no image path; imported as "
                            + "screenshot OCR (needs tesseract in terminal)");
                    return item("screenshot_ocr",
                            var == null ? "ocr_text" : var, "");
                }
                return item("ocr_image", path,
                        var == null ? "ocr_text" : var);
            }
            case "ReadScreenshotContentsAction": {
                String var = variableNameOf(a, ctx, "m_variableName",
                        "variableName", "m_outputVariable", "outputVariable");
                return item("screenshot_ocr",
                        var == null ? "ocr_text" : var, "");
            }
            case "ReplaceSelectedTextAction":
                return item("replace_selected_text", textOf(a), "");
            case "AnimationOverlayAction": {
                String secs = numStr(a, "m_seconds", "seconds",
                        "m_duration", "duration");
                String style = strOr(a, "", "m_style", "style",
                        "m_animation", "animation").toLowerCase(Locale.US);
                String st = style.contains("fade") ? "fade"
                        : style.contains("pulse") ? "pulse" : "bounce";
                return item("animation_overlay", textOf(a),
                        (secs == null ? "3" : secs) + "|" + st);
            }
            case "MacroDroidDrawerAction":
                return item("drawer_show", onOffWord(a, "toggle"),
                        strOr(a, "", "m_category", "category", "m_filter",
                                "filter"));
            case "DisableAppAction": {
                String pkg = packageOf(a);
                if (pkg == null) return null;
                return item("disable_app",
                        pkg + "|" + ("on".equals(onOffWord(a, "off"))
                                ? "enable" : "disable"), "");
            }
            case "LaunchShortcutAction":
            case "AndroidShortcutsAction": {
                String id = strOr(a, "", "m_shortcutId", "shortcutId",
                        "m_id", "id", "m_name", "name");
                String pkg = packageOf(a);
                ctx.detail("shortcut launch covers MDAuto's own shortcuts; "
                        + "other apps' shortcuts are restricted by Android");
                return item("launch_shortcut",
                        pkg == null || pkg.isEmpty() ? id : pkg + "|" + id,
                        "");
            }
            case "UploadPhotoAction": {
                String url = str(a, "m_url", "url", "m_uploadUrl",
                        "uploadUrl");
                String path = filePath(a);
                if (url == null) return null;
                return item("upload_file", url, path == null ? "" : path);
            }
            case "ReadQRCodeAction": {
                String var = variableNameOf(a, ctx, "m_variableName",
                        "variableName", "m_outputVariable", "outputVariable");
                String path = filePath(a);
                return item("read_qr", var == null ? "qr_text" : var,
                        path == null ? "" : path);
            }
            case "PinUnlockAction": {
                String pin = str(a, "m_pin", "pin", "m_code", "code",
                        "m_password", "password");
                if (pin == null) return null;
                ctx.detail("PIN unlock uses watcher accessibility on the "
                        + "lock screen; fragile across OEMs");
                return item("pin_unlock", pin, "");
            }
            case "RebootAction": {
                String m = strOr(a, "", "m_mode", "mode")
                        .toLowerCase(Locale.US);
                return item("reboot_device",
                        m.contains("recovery") ? "recovery"
                        : m.contains("bootloader") ? "bootloader" : "", "");
            }
            case "BatterySaverAction":
                return item("battery_saver_set", onOffWord(a, "on"), "");
            case "CarModeAction":
                return item("car_mode_set", onOffWord(a, "on"), "");
            case "DayDreamAction":
                return item("daydream_start", "", "");
            case "SetKeyboardAction":
                return item("set_keyboard", strOr(a, "picker", "m_imeId",
                        "imeId", "m_keyboard", "keyboard", "m_id", "id",
                        "m_name", "name"), "");
            case "SetLanguageAction":
                return item("set_language", strOr(a, "", "m_language",
                        "language", "m_locale", "locale", "m_languageTag",
                        "languageTag"), "");
            case "SetDigitalAssistantAction":
                return item("set_assistant", strOr(a, "request",
                        "m_packageName", "packageName", "m_component",
                        "component"), "");
            case "DisplayDensityAction": {
                String dpi = numStr(a, "m_density", "density", "m_dpi",
                        "dpi", "m_value", "value");
                return item("display_density_set",
                        dpi == null ? "reset" : dpi, "");
            }
            case "FontScaleAction": {
                String scale = numStr(a, "m_scale", "scale", "m_fontScale",
                        "fontScale", "m_value", "value");
                return item("font_scale_set",
                        scale == null ? "1.0" : scale, "");
            }
            case "InvertColoursAction":
                return item("invert_colors_set", onOffWord(a, "on"), "");
            case "SecureSettingsAction":
            case "SystemSettingAction":
                return settingWriteItem(a, ctx);
            case "AccessibilityServiceAction": {
                String comp = strOr(a, "", "m_component", "component",
                        "m_service", "service", "m_packageName",
                        "packageName", "m_name", "name");
                return item("accessibility_service_toggle",
                        comp + "|" + onOffWord(a, "on"), "");
            }
            case "MacroDroidSettingAction": {
                String setting = strOr(a, "", "m_setting", "setting",
                        "m_name", "name", "m_optionText", "optionText")
                        .toLowerCase(Locale.US);
                String param = setting.contains("monitor")
                        ? "monitor=restart"
                        : setting.contains("automation")
                        || setting.contains("enabled")
                        ? "automation=" + onOffWord(a, "on")
                        : "open=settings";
                if ("open=settings".equals(param))
                    ctx.detail("app setting '" + setting + "' has no exact "
                            + "MDAuto equivalent; imported as open=settings");
                return item("app_setting", param, "");
            }
            case "DisableMacroDroidAction":
                return item("app_setting", "automation=off", "");
            case "MacroDroidNotificationTextAction": {
                String title = strOr(a, "", "m_title", "title");
                String text = textOf(a);
                return item("persistent_notification",
                        title.isEmpty() ? text : title + "|" + text, "");
            }
            case "JavaAction": {
                String code = strOr(a, "", "m_code", "code", "m_script",
                        "script", "m_text", "text");
                String var = variableNameOf(a, ctx, "m_variableName",
                        "variableName", "m_outputVariable", "outputVariable");
                ctx.detail("Java action runs via a JDK in the terminal "
                        + "(pkg install openjdk)");
                return item("java_code", code, var == null ? "" : var);
            }
            case "McpResponseAction":
                return item("mcp_respond", textOf(a), "");
            case "AiLlmQueryAction":
                return aiTextItem(a, ctx, "query");
            case "RewriteTextAction":
                return aiTextItem(a, ctx, "rewrite");
            case "SummariseTextAction":
                return aiTextItem(a, ctx, "summarise");
            case "ProofreadingAction":
                return aiTextItem(a, ctx, "proofread");
            case "TranslateTextAction": {
                String lang = strOr(a, "", "m_targetLanguage",
                        "targetLanguage", "m_language", "language",
                        "m_locale", "locale");
                return aiTextItem(a, ctx,
                        "translate" + (lang.isEmpty() ? "" : ":" + lang));
            }
            case "CreateChartAction": {
                String chartType = strOr(a, "bar", "m_chartType",
                        "chartType", "m_type", "type")
                        .toLowerCase(Locale.US);
                String ct = chartType.contains("pie") ? "pie"
                        : chartType.contains("line") ? "line" : "bar";
                String title = strOr(a, "", "m_title", "title");
                String data = strOr(a, "", "m_data", "data", "m_values",
                        "values", "m_text", "text");
                return item("create_chart",
                        ct + "|" + title + "|" + data, "");
            }
            case "MutexAction": {
                String name = strOr(a, "default", "m_name", "name",
                        "m_mutexName", "mutexName", "m_lockName", "lockName");
                String timeout = numStr(a, "m_timeout", "timeout",
                        "m_timeoutSeconds", "timeoutSeconds");
                return item("mutex_lock",
                        name + (timeout == null ? "" : "|" + timeout), "");
            }
            case "MutexEndAction":
                return item("mutex_unlock", strOr(a, "default", "m_name",
                        "name", "m_mutexName", "mutexName", "m_lockName",
                        "lockName"), "");
            case "SamsungRoutinesAction":
                ctx.detail("Samsung Routines execution is OEM-controlled; "
                        + "best-effort intent only");
                return item("samsung_routine", strOr(a, "", "m_routineName",
                        "routineName", "m_name", "name", "m_id", "id"), "");
            case "AndroidWearAction":
            case "WearOsNotificationAction":
            case "WearOsPromptAction":
            case "WearOsDashboardAction":
            case "WearOsComplicationAction":
                ctx.detail(type + " imported as a Wear intent-bridge send; "
                        + "no Wearable Data Layer/companion app");
                return item("wear_send", textOf(a), "");
            case "DisableCameraAction":
                return item("disable_camera", onOffWord(a, "on"), "");
            case "HideSceneAction":
                return item("scene_show", "off", "");
            case "EdgeLightingAction": {
                String secs = numStr(a, "m_seconds", "seconds",
                        "m_duration", "duration");
                String color = strOr(a, "", "m_color", "color",
                        "m_colour", "colour");
                return item("edge_light",
                        "off".equals(onOffWord(a, "")) ? "off"
                        : secs == null ? "5" : secs, color);
            }
            case "CameraNotificationCircleAction": {
                String secs = numStr(a, "m_seconds", "seconds",
                        "m_duration", "duration");
                String color = strOr(a, "", "m_color", "color",
                        "m_colour", "colour");
                return item("camera_circle",
                        "off".equals(onOffWord(a, "")) ? "off"
                        : secs == null ? "5" : secs, color);
            }
            case "SetModeAction": {
                String name = strOr(a, "", "m_modeName", "modeName",
                        "m_mode", "mode", "m_name", "name");
                String state = strOr(a, "", "m_state", "state")
                        .toLowerCase(Locale.US);
                String v = state.contains("toggle") ? "toggle"
                        : state.contains("exit") || state.contains("off")
                        ? "off" : "on";
                return item("set_mode", name + "|" + v, "");
            }
            case "NotificationReplyAction": {
                String match = strOr(a, "", "m_packageName", "packageName",
                        "m_matchText", "matchText", "m_title", "title");
                return item("notification_reply", match, textOf(a));
            }
            case "ClearAppDataAction": {
                String pkg = packageOf(a);
                if (pkg == null) return null;
                ctx.detail("clearing another app's data needs "
                        + "Shizuku/root/device-owner");
                return item("clear_app_data_privileged", pkg, "");
            }
            case "CloseApplicationAction": {
                String pkg = packageOf(a);
                if (pkg == null) return null;
                ctx.detail("close app imported as privileged force-stop "
                        + "(needs Shizuku/root)");
                return item("force_stop_app", pkg, "");
            }
            case "BubbleNotificationAction":
                ctx.detail("bubble style is not reproduced; imported as a "
                        + "plain notification");
                return item("notification", textOf(a), "");
            case "GetLightLevelAction": {
                String var = variableNameOf(a, ctx, "m_variableName",
                        "variableName", "m_outputVariable", "outputVariable");
                return item("sensor_read",
                        "light|" + (var == null ? "light_level" : var), "");
            }
            case "GetTextByViewIdAction":
            case "GetUiLayoutAction": {
                String var = variableNameOf(a, ctx, "m_variableName",
                        "variableName", "m_outputVariable", "outputVariable");
                ctx.detail(type + " imported as read-screen; the specific "
                        + "view/layout selection is not preserved");
                return item("read_screen",
                        var == null ? "screen_text" : var, "");
            }
            case "KeepAwakeAction": {
                String secs = numStr(a, "m_seconds", "seconds",
                        "m_duration", "duration", "m_minutes", "minutes");
                return item("screen_wake",
                        "off".equals(onOffWord(a, ""))
                        ? "off" : secs == null ? "60" : secs, "");
            }
            case "OpenFileAction": {
                String path = filePath(a);
                if (path == null) return null;
                String uri = path.startsWith("content:")
                        || path.startsWith("file:") ? path
                        : "file://" + path;
                String mime = strOr(a, "", "m_mimeType", "mimeType");
                return item("send_intent",
                        "android.intent.action.VIEW||data=" + uri
                        + (mime.isEmpty() ? "" : ",type=" + mime),
                        "activity");
            }
            case "OverlayDialogAction": {
                String text = textOf(a);
                String title = strOr(a, "", "m_title", "title");
                ctx.detail("overlay dialog imported as a scene dialog "
                        + "(text/buttons only)");
                return item("scene_dialog",
                        title.isEmpty() ? text : title + ": " + text, "");
            }
            case "SelectionDialogAction":
                ctx.detail("selection dialog options are not preserved; "
                        + "imported as a plain dialog");
                return item("dialog", textOf(a), "");
            case "SetKeyguardAction": {
                if ("off".equals(onOffWord(a, ""))) {
                    ctx.detail("keyguard unlock has no MDAuto equivalent "
                            + "(lock only); preserved as placeholder");
                    return null;
                }
                return item("lock_screen", "", "");
            }
            case "SetVibrateAction": {
                String dur = numStr(a, "m_duration", "duration",
                        "m_milliseconds", "milliseconds", "m_value", "value");
                return item("vibrate", dur == null ? "300" : dur, "");
            }
            case "WhatsAppAction": {
                String number = contactNumber(a);
                if (number == null) return null;
                return item("contact_via_app", "whatsapp",
                        number + "|" + textOf(a));
            }
            // ---- v6 actions ----
            case "WaitUntilTriggerAction": {
                String timeout = numStr(a, "m_timeoutSeconds",
                        "timeoutSeconds", "m_timeout", "timeout");
                String spec = null;
                JSONArray nestedTriggers = firstArray(a, "m_triggerList",
                        "triggerList", "m_triggers", "triggers");
                if (nestedTriggers != null && nestedTriggers.length() > 0) {
                    JSONObject nt = nestedTriggers.optJSONObject(0);
                    String[] conv = nt == null ? null
                            : convertTrigger(nt, ctx);
                    if (conv != null) spec = "trigger:" + conv[0];
                }
                if (spec == null) {
                    String cond = conditionParam(a, ctx);
                    if (cond != null) spec = cond;
                }
                if (spec == null) {
                    String trig = str(a, "m_triggerName", "triggerName",
                            "m_trigger", "trigger");
                    String text = str(a, "m_condition", "condition",
                            "m_text", "text");
                    spec = trig != null ? "trigger:" + trig
                            : text != null ? text : "trigger:manual";
                    if (trig == null && text == null)
                        ctx.detail("wait-until had no readable trigger/"
                                + "condition; imported waiting for the "
                                + "manual trigger - edit it");
                }
                return item("wait_until", spec,
                        timeout == null ? "60" : timeout);
            }
            case "SetMacroDroidIconAction": {
                String icon = strOr(a, "", "m_iconName", "iconName",
                        "m_icon", "icon", "m_name", "name")
                        .toLowerCase(Locale.US);
                String v = icon.contains("bolt") || icon.contains("flash")
                        ? "bolt" : icon.contains("dark") || icon.contains("moon")
                        ? "dark" : icon.contains("light") || icon.contains("sun")
                        ? "light" : icon.contains("star") ? "star"
                        : icon.contains("heart") ? "heart"
                        : icon.contains("terminal") ? "terminal" : "default";
                if (!icon.isEmpty() && v.equals("default")
                        && !icon.contains("default"))
                    ctx.detail("app icon '" + icon + "' has no MDAuto "
                            + "variant; imported as default (bolt/dark/"
                            + "light/star/heart/terminal available)");
                return item("set_app_icon", v, "");
            }
            case "SetNotificationBarIconAction": {
                String icon = strOr(a, "", "m_iconName", "iconName",
                        "m_icon", "icon", "m_name", "name")
                        .toLowerCase(Locale.US);
                String v = icon.contains("bolt") || icon.contains("flash")
                        ? "bolt" : icon.contains("bell") ? "bell"
                        : icon.contains("star") ? "star"
                        : icon.contains("moon") || icon.contains("dark")
                        ? "moon" : icon.contains("sun")
                        || icon.contains("light") ? "sun"
                        : icon.contains("heart") ? "heart" : "default";
                if (!icon.isEmpty() && v.equals("default")
                        && !icon.contains("default"))
                    ctx.detail("notification icon '" + icon + "' has no "
                            + "MDAuto variant; imported as default");
                return item("set_notification_icon", v, "");
            }
            case "CancelActiveMacroAction": {
                String ref = macroRef(a, ctx);
                return item("cancel_active_macro", ref == null ? "" : ref, "");
            }
            case "TerminateRunningAction": {
                String ref = macroRef(a, ctx);
                return item("terminate_running", ref == null ? "" : ref, "");
            }
            case "CheckImageOnScreenAction": {
                String path = filePath(a);
                if (path == null) return null;
                String var = variableNameOf(a, ctx, "m_variableName",
                        "variableName", "m_outputVariable", "outputVariable");
                ctx.detail("image-on-screen uses template matching on an "
                        + "accessibility screenshot (needs watcher "
                        + "accessibility)");
                return item("check_image_screen", path,
                        "85|" + (var == null ? "image_on_screen" : var));
            }
            case "CheckPixelColorAction": {
                String x = numStr(a, "m_x", "x", "m_pixelX", "pixelX");
                String y = numStr(a, "m_y", "y", "m_pixelY", "pixelY");
                String color = strOr(a, "", "m_color", "color",
                        "m_colour", "colour", "m_pixelColor", "pixelColor");
                Object colorNum = firstPresent(a, "m_colorValue",
                        "colorValue", "m_colourValue", "colourValue");
                if (color.isEmpty() && colorNum instanceof Number)
                    color = String.format(Locale.US, "#%06X",
                            ((Number) colorNum).longValue() & 0xFFFFFF);
                String var = variableNameOf(a, ctx, "m_variableName",
                        "variableName", "m_outputVariable", "outputVariable");
                return item("check_pixel_color",
                        (x == null ? "50%" : x) + "," + (y == null ? "50%" : y),
                        color + "|24|" + (var == null ? "pixel_match" : var));
            }
            case "CheckTextInScreenshotAction": {
                String text = strOr(a, "", "m_text", "text",
                        "m_textContains", "textContains", "m_contains",
                        "contains");
                String var = variableNameOf(a, ctx, "m_variableName",
                        "variableName", "m_outputVariable", "outputVariable");
                ctx.detail("check-text-in-screenshot needs watcher "
                        + "accessibility + tesseract in the terminal");
                return item("check_text_screenshot", text,
                        var == null ? "text_in_screenshot" : var);
            }
            case "ClearDialogAction":
                return item("clear_dialog", "", "");
            case "ClearLogAction":
                return item("clear_log", "", "");
            case "ConfigureWidgetButtonAction": {
                String ref = macroRef(a, ctx);
                String widgetId = numStr(a, "m_widgetId", "widgetId",
                        "m_appWidgetId", "appWidgetId");
                if (ref == null) return null;
                return item("configure_widget_button", ref,
                        widgetId == null ? "" : widgetId);
            }
            case "ConfirmNextAction":
                return item("confirm_next", textOf(a), "");
            case "IfConfirmedThenAction":
                return item("if_confirmed", textOf(a), "");
            case "ElseIfConfirmedThenAction":
                return item("else_if_confirmed", textOf(a), "");
            case "ExportMacrosAction": {
                String path = filePath(a);
                return item("export_macros",
                        path == null ? "mdauto-export.json" : path, "");
            }
            case "ImportMacrosAction": {
                String path = filePath(a);
                if (path == null) return null;
                return item("import_macros", path, "");
            }
            case "HeadsUpNotificationsAction":
                return item("heads_up_notifications",
                        onOffWord(a, "on"), "");
            case "HttpServerResponseAction":
            case "WebHook2wayResponseAction": {
                String status = numStr(a, "m_statusCode", "statusCode",
                        "m_status", "status", "m_responseCode",
                        "responseCode");
                return item("http_response", textOf(a),
                        status == null ? "" : status);
            }
            case "AiGenerateMediaAction":
                return aiExtendedItem(a, ctx, "generate_image");
            case "ImageDescriptionAction":
                return aiExtendedItem(a, ctx, "describe_image");
            case "TranscribeAudioAction":
                return aiExtendedItem(a, ctx, "transcribe");
            case "SummariseMacrosAction":
                return aiExtendedItem(a, ctx, "summarise_macros");
            case "JsonOutputAction": {
                String json = strOr(a, "", "m_json", "json", "m_text",
                        "text", "m_output", "output", "m_value", "value");
                String var = variableNameOf(a, ctx, "m_variableName",
                        "variableName", "m_outputVariable", "outputVariable");
                String path = filePath(a);
                return item("json_output", json,
                        (var == null ? "json_output" : var)
                        + (path == null ? "" : "|" + path));
            }
            case "LogAction":
                return item("log_action", textOf(a), "");
            case "OpenMacroDroidLogAction":
                return item("open_log", "", "");
            case "RestoreNotificationsAction":
                ctx.detail("restore re-posts from MDAuto's notification "
                        + "snapshot as MDAuto copies (original actions "
                        + "cannot be recreated)");
                return item("restore_notifications", strOr(a, "",
                        "m_packageName", "packageName", "m_text", "text"), "");
            case "SetLocationUpdateRateAction": {
                Double secs = num(a, "m_seconds", "seconds",
                        "m_intervalSeconds", "intervalSeconds",
                        "m_updateRate", "updateRate", "m_rate", "rate");
                Double mins = num(a, "m_minutes", "minutes");
                double total = (secs == null ? 0 : secs)
                        + (mins == null ? 0 : mins * 60);
                String metres = numStr(a, "m_metres", "metres", "m_meters",
                        "meters", "m_distance", "distance");
                return item("set_location_update_rate",
                        (total > 0 ? trimNum(total) : "30")
                        + (metres == null ? "" : "|" + metres), "");
            }
            case "SetNotificationSoundAction": {
                String sound = strOr(a, "", "m_soundUri", "soundUri",
                        "m_uri", "uri", "m_soundName", "soundName",
                        "m_name", "name", "m_path", "path");
                return item("set_notification_sound", sound, "");
            }
            case "ShareLocationAction":
                return item("share_location", textOf(a),
                        strOr(a, "", "m_packageName", "packageName"));
            case "ShowVolumePopupAction": {
                String stream = strOr(a, "", "m_stream", "stream",
                        "m_volumeType", "volumeType")
                        .toLowerCase(Locale.US);
                String v = stream.contains("ring") ? "ring"
                        : stream.contains("alarm") ? "alarm"
                        : stream.contains("notif") ? "notification"
                        : stream.contains("call") ? "call"
                        : stream.contains("system") ? "system" : "media";
                return item("show_volume_popup", v, "");
            }
            case "VolumeIncrementDecrementAction": {
                String dir = strOr(a, "", "m_direction", "direction",
                        "m_mode", "mode", "m_action", "action")
                        .toLowerCase(Locale.US);
                Boolean up = null;
                if (dir.contains("down") || dir.contains("dec")
                        || dir.contains("lower")) up = Boolean.FALSE;
                else if (dir.contains("up") || dir.contains("inc")
                        || dir.contains("raise")) up = Boolean.TRUE;
                if (up == null) {
                    Integer opt = optionInt(a, "option", "m_option");
                    up = opt == null || opt != 1;
                    if (opt != null)
                        ctx.detail("volume direction was an option code; "
                                + "best-effort mapping used - please check");
                }
                String stream = strOr(a, "", "m_stream", "stream",
                        "m_volumeType", "volumeType")
                        .toLowerCase(Locale.US);
                String streamName = stream.contains("ring") ? "ring"
                        : stream.contains("alarm") ? "alarm"
                        : stream.contains("notif") ? "notification"
                        : stream.contains("call") ? "call"
                        : stream.contains("system") ? "system" : "media";
                String steps = numStr(a, "m_steps", "steps", "m_amount",
                        "amount", "m_increment", "increment");
                return item("volume_increment",
                        streamName + "|" + (up ? "up" : "down"),
                        steps == null ? "1" : steps);
            }
            default: {
                String[] g = genericParams(e.mdautoId, a);
                return item(e.mdautoId, g[0], g[1]);
            }
        }
    }

    /** MDAuto "if" condition param from an If/ElseIf item's single nested
     *  constraint: name|op|value, or a state condition like battery_gte:50.
     *  Null when not expressible. */
    private static String conditionParam(JSONObject a, Ctx ctx) {
        JSONArray conds = a.optJSONArray("m_constraintList");
        if (conds == null || conds.length() != 1) return null;
        JSONObject c = conds.optJSONObject(0);
        if (c == null || c.optBoolean("m_isDisabled", false)) return null;
        Macro.Constraint converted = convertConstraint(c, ctx);
        if (converted == null) return null;
        if ("var_compare".equals(converted.type)
                || "compare_value".equals(converted.type))
            return converted.param;
        return converted.type + (converted.param == null
                || converted.param.isEmpty() ? "" : ":" + converted.param);
    }

    private static Macro.ActionItem convertLoop(JSONObject a, Ctx ctx) {
        String var = str(a, "m_arrayVariable", "arrayVariable",
                "m_dictionaryVariable", "dictionaryVariable",
                "m_iterateVariable", "iterateVariable");
        String mode = strOr(a, "", "m_mode", "mode", "m_loopType", "loopType",
                "m_type", "type").toLowerCase(Locale.US);
        if (var != null && (mode.contains("foreach") || mode.contains("iterate")
                || mode.contains("dictionary") || mode.contains("array"))) {
            String itemVar = strOr(a, "item", "m_itemVariable", "itemVariable",
                    "m_iteratorVariable", "iteratorVariable");
            return item("loop", "foreach:" + sanitizeVarName(itemVar) + "|"
                    + sanitizeVarName(var), "");
        }
        JSONArray conds = a.optJSONArray("m_constraintList");
        if (conds != null && conds.length() == 1
                && (mode.contains("while") || mode.contains("condition"))) {
            String cond = conditionParam(a, ctx);
            if (cond != null && cond.contains("|"))
                return item("loop", "while:" + cond, "");
            ctx.detail("while-loop condition cannot be expressed; loop count used instead");
        }
        String count = numStr(a, "m_loopCount", "loopCount", "m_count", "count",
                "m_times", "times", "m_repeatCount", "repeatCount",
                "m_iterations", "iterations", "m_numberOfTimes");
        if (count == null) {
            String countVar = str(a, "m_countVariable", "countVariable",
                    "m_variableName", "variableName");
            if (countVar != null) count = "{" + sanitizeVarName(countVar) + "}";
        }
        return item("loop", count == null ? "1" : count, "");
    }

    private static Macro.ActionItem convertVarOp(JSONObject a, Ctx ctx) {
        String var = str(a, "m_variableName", "variableName", "m_name", "name",
                "m_arrayVariable", "arrayVariable", "m_dictionaryVariable",
                "dictionaryVariable", "m_variable", "variable");
        if (var == null) return null;
        String path = sanitizeVarName(var);
        String key = str(a, "m_key", "key", "m_index", "index", "m_entryKey",
                "entryKey");
        if ("ClearDictionaryArrayEntryAction".equals(a.optString("m_classType", "")))
            return item("var_op", path, "remove:" + (key == null ? "" : key));
        String mode = strOr(a, "", "m_mode", "mode", "m_operation", "operation",
                "m_action", "action", "m_manipulationType", "manipulationType")
                .toLowerCase(Locale.US);
        String value = strOr(a, "", "m_value", "value", "m_text", "text",
                "m_newValue", "newValue");
        String out = outputVar(a);
        String op;
        if (mode.contains("push") || mode.contains("append") || mode.contains("add"))
            op = "push:" + value;
        else if (mode.contains("pop")) op = "pop";
        else if (mode.contains("shift") && !mode.contains("unshift")) op = "shift";
        else if (mode.contains("unshift") || mode.contains("prepend"))
            op = "unshift:" + value;
        else if (mode.contains("remove") || mode.contains("delete"))
            op = "remove:" + (key == null ? value : key);
        else if (mode.contains("clear")) op = "clear";
        else if (mode.contains("sort")) op = "sort";
        else if (mode.contains("reverse")) op = "reverse";
        else if (mode.contains("join")) op = "join:" + (value.isEmpty() ? "," : value);
        else if (mode.contains("length") || mode.contains("size")
                || mode.contains("count")) op = "length";
        else if (mode.contains("keys")) op = "keys";
        else {
            ctx.detail("array/dictionary operation '" + mode + "' not recognised");
            return null;
        }
        if (!out.isEmpty() && (op.equals("pop") || op.equals("shift")
                || op.startsWith("join") || op.equals("length") || op.equals("keys")))
            op = op + "|" + out;
        return item("var_op", path, op);
    }

    private static Macro.ActionItem convertUiInteraction(JSONObject a, Ctx ctx) {
        JSONObject cfg = a.optJSONObject("uiInteractionConfiguration");
        if (cfg == null) cfg = a;
        String cfgType = cfg.optString("type", "");
        String lower = cfgType.toLowerCase(Locale.US);
        int actionEnum = a.optInt("action", -1);
        String viewId = cfg.optString("viewId", "");
        if (lower.contains("paste") || actionEnum == 4) {
            String text = strOr(cfg, "", "text", "m_text");
            // Empty text = paste clipboard, which MDAuto ui_paste also does.
            return item("ui_paste", text, "");
        }
        if (lower.contains("settext") || lower.contains("set_text")
                || lower.contains("inputtext") || lower.contains("entertext")) {
            String field = !viewId.isEmpty() ? "id:" + viewId
                    : strOr(cfg, "", "textContent", "m_textContent");
            return item("ui_set_text", field, strOr(cfg, "", "text", "m_text"));
        }
        if (lower.contains("back")) return item("global_action", "back", "");
        if (lower.contains("home")) return item("global_action", "home", "");
        if (lower.contains("recent")) return item("global_action", "recents", "");
        if (lower.contains("click") || actionEnum == 0 || cfgType.isEmpty()) {
            if (cfg.optBoolean("longClick", false))
                ctx.detail("long click imported as a normal click (MDAuto has no long click)");
            String text = strOr(cfg, "", "textContent", "m_textContent", "text", "m_text");
            if (!viewId.isEmpty()) return item("ui_click", "id:" + viewId, "");
            if (!text.isEmpty()) return item("ui_click", text, "");
            JSONObject xy = cfg.optJSONObject("xyPoint");
            if (xy != null && (xy.optDouble("x", 0) != 0 || xy.optDouble("y", 0) != 0)) {
                ctx.detail("coordinate click cannot be imported (MDAuto clicks by text/id)");
                return null;
            }
            return null;
        }
        ctx.detail("UI interaction variant '" + cfgType + "' has no MDAuto equivalent");
        return null;
    }

    private static Macro.ActionItem convertHttp(JSONObject a, Ctx ctx) {
        String url = str(a, "m_url", "url", "m_address", "address", "m_link", "link");
        if (url == null) return null;
        String method = str(a, "m_method", "method", "m_requestMethod", "requestMethod",
                "m_httpMethod", "httpMethod");
        String body = strOr(a, "", "m_body", "body", "m_postData", "postData",
                "m_data", "data", "m_requestBody", "requestBody");
        String var = outputVar(a);
        if (method == null) {
            Object raw = a.opt("m_method");
            if (raw == null) raw = a.opt("method");
            if (raw instanceof Number)
                ctx.detail("HTTP method was a numeric code; assumed "
                        + (body.isEmpty() ? "GET" : "POST") + " - please check");
            method = body.isEmpty() ? "GET" : "POST";
        }
        method = method.trim().toUpperCase(Locale.US);
        if ("GET".equals(method) && body.isEmpty())
            return item("http_get", url, var);
        StringBuilder p2 = new StringBuilder(method);
        if (!var.isEmpty()) p2.append("\nvar=").append(var);
        JSONObject headers = firstObject(a, "m_headers", "headers", "m_headerMap");
        if (headers != null) {
            Iterator<String> it = headers.keys();
            while (it.hasNext()) {
                String k = it.next();
                p2.append('\n').append(k).append(": ")
                  .append(scalarString(headers.opt(k)));
            }
        } else {
            JSONArray arr = firstArray(a, "m_headers", "headers", "m_headerList");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject h = arr.optJSONObject(i);
                    if (h == null) continue;
                    String k = str(h, "key", "name", "m_key", "m_name");
                    String v = str(h, "value", "m_value");
                    if (k != null) p2.append('\n').append(k).append(": ")
                            .append(v == null ? "" : v);
                }
            }
        }
        if (!body.isEmpty()) p2.append("\n\n").append(body);
        return item("http_request", url, p2.toString());
    }

    private static Macro.ActionItem convertFileOp(JSONObject a, Ctx ctx) {
        String mode = strOr(a, "", "m_operation", "operation", "m_mode", "mode",
                "m_action", "action", "m_fileOperation", "fileOperation")
                .toLowerCase(Locale.US);
        String src = str(a, "m_sourcePath", "sourcePath", "m_source", "source",
                "m_filePath", "filePath", "m_path", "path", "m_fromPath", "fromPath");
        String dst = str(a, "m_destinationPath", "destinationPath", "m_destination",
                "destination", "m_targetPath", "targetPath", "m_toPath", "toPath");
        if (src == null) return null;
        if (mode.contains("delete")) return item("file_delete", src, "");
        if (mode.contains("unzip") || mode.contains("extract"))
            return dst == null ? null : item("unzip", src + "|" + dst, "");
        if (mode.contains("zip") || mode.contains("compress"))
            return dst == null ? null : item("zip", src + "|" + dst, "");
        if (mode.contains("copy") || mode.contains("move") || mode.contains("rename")) {
            if (dst == null) return null;
            if (mode.contains("move") || mode.contains("rename"))
                ctx.detail("file move/rename imported as copy (source file is kept)");
            return item("file_copy", src + "|" + dst, "");
        }
        ctx.detail("file operation '" + mode + "' not recognised");
        return null;
    }

    // ---------------------------------------------------- constraint convert

    /** Returns converted constraint or null for placeholder. */
    private static Macro.Constraint convertConstraint(JSONObject c, Ctx ctx) {
        String type = c.optString("m_classType", "");
        ImportMapping.Entry e = ImportMapping.lookup(type);
        if (e == null || e.isPlaceholder() || !"constraint".equals(e.kind)) return null;
        switch (type) {
            case "BatteryLevelConstraint": {
                String level = numStr(c, "m_batteryLevel", "batteryLevel", "m_level",
                        "level", "m_percentage", "percentage", "m_value", "value");
                if (level == null) return null;
                boolean above = direction(c, true, "above", "greater", "over", "high", "atleast");
                return new Macro.Constraint(above ? "battery_gte" : "battery_lte", level);
            }
            case "WifiConstraint": {
                Integer state = optionInt(c, "m_wifiState", "wifiState");
                String ssid = str(c, "m_SSID", "ssid", "m_ssid");
                if (ssid == null) {
                    java.util.List<String> ssids = stringList(c,
                            "m_SSIDList", "ssidList", "customAddedSSIDs");
                    if (!ssids.isEmpty()) ssid = ssids.get(0);
                }
                if (state != null && state == 2 && ssid != null)
                    return new Macro.Constraint("ssid_match", ssid);
                if (state != null && state == 3) {
                    ctx.detail("not-connected-to-SSID constraint imported as "
                            + "Wi-Fi disconnected; check it");
                    return new Macro.Constraint("wifi_disconnected", "");
                }
                if (state != null && state == 0)
                    return new Macro.Constraint("wifi_connected", "");
                if (state != null && state == 1)
                    return new Macro.Constraint("wifi_disconnected", "");
                if (ssid != null && !ssid.isEmpty())
                    return new Macro.Constraint("ssid_match", ssid);
                return new Macro.Constraint(
                        stateBool(c, true) ? "wifi_connected" : "wifi_disconnected", "");
            }
            case "ScreenOnOffConstraint":
                return new Macro.Constraint(
                        stateBool(c, true) ? "screen_on" : "screen_off", "");
            case "ExternalPowerConstraint":
                return new Macro.Constraint(
                        stateBool(c, true) ? "charging" : "not_charging", "");
            case "TimeOfDayConstraint": {
                String from = timeField(c, "from", "start", "begin");
                String to = timeField(c, "to", "end", "until");
                if (from == null || to == null) return null;
                return new Macro.Constraint("time_range", from + "-" + to);
            }
            case "DayOfWeekConstraint": {
                String days = daysOfWeek(c);
                return days == null ? null : new Macro.Constraint("day_of_week", days);
            }
            case "CompareValueConstraint": {
                String left = str(c, "value1", "m_value1", "m_value", "value");
                String right = str(c, "value2", "m_value2", "m_compareValue",
                        "compareValue");
                if (left == null) return null;
                Integer cmp = optionInt(c, "comparisonType", "m_comparisonType");
                String op;
                if (cmp == null) op = operator(c, ctx);
                else switch (cmp) {
                    case 1: op = "!="; break;
                    case 2: op = "<"; break;
                    case 3: op = ">"; break;
                    case 4: op = "contains"; break;
                    case 5: op = "excludes"; break;
                    default: op = "==";
                }
                if (op.equals("excludes")) {
                    ctx.detail("excludes comparison imported as not-contains "
                            + "via compare_value; check it");
                    op = "!=";
                }
                return new Macro.Constraint("compare_value",
                        left + "|" + op + "|" + (right == null ? "" : right));
            }
            case "MacroDroidVariableConstraint": {
                String name = str(c, "m_variableName", "variableName", "m_name",
                        "name", "m_variable", "variable", "m_value1", "value1");
                String value = str(c, "m_value", "value", "m_compareValue",
                        "compareValue", "m_text", "text", "m_value2", "value2");
                if (name == null) return null;
                String finalName = ctx.localRenames.containsKey(name)
                        ? ctx.localRenames.get(name) : sanitizeVarName(name);
                String op = operator(c, ctx);
                return new Macro.Constraint("var_compare",
                        finalName + "|" + op + "|" + (value == null ? "" : value));
            }

            // ---- v4 constraints ----
            case "DeviceLockedConstraint":
                return new Macro.Constraint(
                        c.optBoolean("m_locked", true)
                                ? "device_locked" : "device_unlocked", "");
            case "BluetoothConstraint": {
                Integer state = optionInt(c, "m_btState", "btState");
                java.util.List<String> devices = stringList(c,
                        "m_deviceNameList", "deviceNameList", "customDeviceNames");
                String device = devices.isEmpty()
                        ? strOr(c, "", "m_deviceName", "deviceName")
                        : joinList(devices);
                if (state != null && (state == 1 || state == 3))
                    return new Macro.Constraint("bt_disconnected", device);
                return new Macro.Constraint("bt_connected", device);
            }
            case "HeadphonesConnectionConstraint":
                return new Macro.Constraint(
                        c.optBoolean("m_connected", true)
                                ? "headphones_connected"
                                : "headphones_disconnected", "");
            case "AirplaneModeConstraint":
                return new Macro.Constraint(
                        c.optBoolean("m_enabled", true)
                                ? "airplane_mode" : "airplane_off", "");
            case "DataOnOffConstraint":
                return new Macro.Constraint(
                        c.optBoolean("m_dataOn", true)
                                ? "mobile_data" : "mobile_data_off", "");
            case "IsRoamingConstraint":
                return new Macro.Constraint(
                        c.optBoolean("m_isRoaming", true)
                                ? "roaming" : "not_roaming", "");
            case "RoamingOnOffConstraint":
                return new Macro.Constraint(
                        c.optBoolean("m_roamingOn", true)
                                ? "roaming_setting" : "roaming_setting_off", "");
            case "VpnConstraint": {
                Integer opt = optionInt(c, "option", "m_option");
                return new Macro.Constraint(
                        opt != null && opt == 1 ? "vpn_inactive" : "vpn_active", "");
            }
            case "NFCStateConstraint":
                return new Macro.Constraint(
                        c.optBoolean("m_enabled", true) ? "nfc_on" : "nfc_off", "");
            case "GPSEnabledConstraint":
                return new Macro.Constraint(
                        c.optBoolean("m_enabled", true) ? "gps_on" : "gps_off", "");
            case "ApplicationInstalledConstraint": {
                String pkg = packageOf(c);
                return pkg == null ? null
                        : new Macro.Constraint("app_installed", pkg);
            }
            case "AppEnabledConstraint": {
                String pkg = packageOf(c);
                if (pkg == null) return null;
                Integer opt = optionInt(c, "option", "m_option");
                return new Macro.Constraint(
                        opt != null && opt == 1 ? "app_disabled" : "app_enabled",
                        pkg);
            }
            case "InCallConstraint":
                return new Macro.Constraint(
                        c.optBoolean("m_inCall", true) ? "in_call" : "not_in_call", "");
            case "MusicActiveConstraint":
                return new Macro.Constraint(
                        c.optBoolean("m_musicActive", true)
                                ? "music_active" : "music_inactive", "");
            case "VolumeLevelConstraint": {
                String volume = numStr(c, "m_volume", "volume", "m_level",
                        "level", "m_value", "value");
                if (volume == null) return null;
                Integer cmp = optionInt(c, "m_comparison", "comparison");
                String volumeType = cmp != null && cmp == 0 ? "volume_lte"
                        : cmp != null && cmp == 2 ? "volume_eq" : "volume_gte";
                return new Macro.Constraint(volumeType, volume);
            }
            case "VolumeConstraint": {
                Integer opt = optionInt(c, "m_option", "option");
                String mode = opt != null && opt == 1 ? "vibrate"
                        : opt != null && opt == 2 ? "silent"
                        : opt != null && opt == 3 ? "vibrate_or_silent"
                        : "normal";
                return new Macro.Constraint("ringer_mode_is", mode);
            }
            case "BrightnessConstraint": {
                if (c.optBoolean("m_isAutoBrightness", false))
                    return new Macro.Constraint("auto_brightness", "");
                String brightness = numStr(c, "m_brightness", "brightness",
                        "m_level", "level", "m_value", "value");
                if (brightness == null) return null;
                if (c.optBoolean("m_equals", false))
                    return new Macro.Constraint("brightness_eq", brightness);
                return new Macro.Constraint(
                        c.optBoolean("m_greaterThan", true)
                                ? "brightness_gte" : "brightness_lte", brightness);
            }
            case "PriorityModeConstraint": {
                Integer idx = optionInt(c, "m_selectedIndex", "selectedIndex",
                        "m_option", "option");
                boolean inMode = c.optBoolean("m_inMode", true);
                if (idx != null && idx == 0)
                    return new Macro.Constraint(inMode ? "dnd_off" : "dnd_on", "");
                String mode = idx != null && idx == 1 ? "priority"
                        : idx != null && idx == 2 ? "silence"
                        : idx != null && idx == 3 ? "alarms" : "";
                if (!inMode) {
                    ctx.detail("not-in-DND-mode constraint imported as DND off; "
                            + "check it");
                    return new Macro.Constraint("dnd_off", "");
                }
                return new Macro.Constraint("dnd_on", mode);
            }
            case "DarkThemeConstraint": {
                Integer opt = optionInt(c, "option", "m_option");
                return new Macro.Constraint(
                        opt != null && opt == 1 ? "light_theme" : "dark_theme", "");
            }
            case "AutoRotateConstraint":
                return new Macro.Constraint(
                        c.optBoolean("m_enabled", true)
                                ? "auto_rotate" : "auto_rotate_off", "");
            case "TorchConstraint": {
                Integer opt = optionInt(c, "option", "m_option");
                return new Macro.Constraint(
                        opt != null && opt == 1 ? "torch_off" : "torch_on", "");
            }
            case "BatteryTemperatureConstraint": {
                String temp = numStr(c, "temperature", "m_temperature",
                        "m_temp", "temp", "m_value", "value");
                if (temp == null) return null;
                if (c.optBoolean("equals", false))
                    return new Macro.Constraint("battery_temp_eq", temp);
                return new Macro.Constraint(
                        c.optBoolean("greaterThan", true)
                                ? "battery_temp_gte" : "battery_temp_lte", temp);
            }
            case "BatterySaverStateConstraint": {
                Integer opt = optionInt(c, "m_option", "option");
                return new Macro.Constraint(
                        opt != null && opt == 1
                                ? "battery_saver_off" : "battery_saver", "");
            }
            case "ActiveApplicationConstraint": {
                java.util.List<String> pkgs = stringList(c,
                        "m_packageNameList", "packageNameList");
                String pkg = pkgs.isEmpty()
                        ? str(c, "m_packageName", "packageName",
                                "customPackageName")
                        : joinList(pkgs);
                if (pkg == null) return null;
                if (!c.optBoolean("m_active", true))
                    ctx.detail("app-not-active constraint imported as "
                            + "foreground check; check it");
                return new Macro.Constraint("foreground_app", pkg);
            }
            case "CalendarConstraint": {
                String title = strOr(c, "", "m_titleText", "titleText",
                        "m_title", "title");
                return new Macro.Constraint(
                        c.optBoolean("m_entrySet", true)
                                ? "calendar_busy" : "calendar_free", title);
            }
            case "TimeSinceBootConstraint": {
                Double secs = num(c, "m_timePeriodSeconds",
                        "timePeriodSeconds", "m_seconds", "seconds");
                if (secs == null) return null;
                String mins = trimNum(Math.max(0, Math.round(secs / 60.0)));
                return new Macro.Constraint(
                        c.optBoolean("m_lessThan", false)
                                ? "time_since_boot_lte" : "time_since_boot_gte",
                        mins);
            }
            case "MacroEnabledConstraint": {
                java.util.List<String> names = stringList(c, "m_macroNames",
                        "macroNames");
                String name = names.isEmpty()
                        ? str(c, "textToMatch", "m_macroName", "macroName")
                        : joinList(names);
                if (name == null) {
                    java.util.List<String> ids = stringList(c, "m_macroIds",
                            "macroIds");
                    for (String id : ids)
                        if (ctx.r.guidRemap.containsKey(id)) {
                            name = ctx.r.guidRemap.get(id);
                            break;
                        }
                }
                if (name == null) return null;
                return new Macro.Constraint(
                        c.optBoolean("m_enabled", true)
                                ? "macro_enabled" : "macro_disabled", name);
            }
            case "SystemSettingConstraint": {
                Integer table = optionInt(c, "tableOption", "m_tableOption");
                String tableName = table != null && table == 1 ? "secure"
                        : table != null && table == 2 ? "global" : "system";
                String key = str(c, "settingString", "m_settingString",
                        "m_setting", "setting", "m_key", "key");
                String value = strOr(c, "", "valueString", "m_valueString",
                        "m_value", "value");
                if (key == null) return null;
                Integer equality = optionInt(c, "equalityCheckOption",
                        "m_equalityCheckOption");
                String op = equality != null && equality == 1 ? "!="
                        : equality != null && equality == 2 ? "<"
                        : equality != null && equality == 3 ? ">" : "==";
                return new Macro.Constraint("system_setting",
                        tableName + ":" + key + "|" + op + "|" + value);
            }
            case "AccessibilityServiceStateConstraint": {
                Integer opt = optionInt(c, "option", "m_option");
                java.util.List<String> ids = stringList(c, "idList", "m_idList");
                String service = ids.isEmpty() ? "" : ids.get(0);
                return new Macro.Constraint(
                        opt != null && opt == 1
                                ? "accessibility_off" : "accessibility_on",
                        service);
            }
            case "DayOfMonthConstraint": {
                String days = boolArrayList(c, "m_daysOfMonth", "daysOfMonth", 1);
                return days.isEmpty() ? null
                        : new Macro.Constraint("day_of_month", days);
            }
            case "MonthOfYearConstraint": {
                String months = boolArrayList(c, "m_months", "months", 1);
                return months.isEmpty() ? null
                        : new Macro.Constraint("month", months);
            }
            case "SunsetSunriseConstraint": {
                Integer opt = optionInt(c, "option", "m_option");
                String mode = opt != null && opt == 0 ? "before_sunrise"
                        : opt != null && opt == 1 ? "after_sunrise"
                        : opt != null && opt == 2 ? "before_sunset"
                        : opt != null && opt == 3 ? "after_sunset" : "day";
                return new Macro.Constraint("daytime", mode);
            }
            case "IpAddressConstraint": {
                String ip = str(c, "ipAddress", "m_ipAddress", "m_ip", "ip");
                if (ip == null) return null;
                if (!c.optBoolean("matches", true))
                    ctx.detail("IP-not-match constraint imported as IP match; "
                            + "check it");
                return new Macro.Constraint("ip_match", ip);
            }
            // ---- v5 constraints ----
            case "LogicConstraint": {
                String expr = logicExpression(c, ctx);
                if (expr == null || expr.isEmpty()) return null;
                return new Macro.Constraint("logic", expr);
            }
            case "CellTowerConstraint":
                return new Macro.Constraint("cell_tower_match",
                        strOr(c, "", "m_cellId", "cellId", "m_towerId",
                                "towerId", "m_id", "id"));
            case "GeofenceConstraint": {
                String lat = numStr(c, "m_latitude", "latitude", "lat");
                String lon = numStr(c, "m_longitude", "longitude", "lon");
                String radius = numStr(c, "m_radius", "radius");
                if (lat == null || lon == null) return null;
                boolean inside = direction(c, true, "inside", "enter");
                return new Macro.Constraint("geofence_state",
                        lat + "," + lon + ","
                        + (radius == null ? "200" : radius)
                        + "|" + (inside ? "inside" : "outside"));
            }
            case "LauncherIsInForegroundConstraint":
                return new Macro.Constraint("launcher_foreground", "");
            case "LightLevelConstraint": {
                String lux = numStr(c, "m_lightLevel", "lightLevel",
                        "m_lux", "lux", "m_level", "level", "m_value",
                        "value");
                if (lux == null) return null;
                boolean above = direction(c, true, "above", "greater",
                        "over", "bright");
                return new Macro.Constraint("light_level",
                        (above ? ">|" : "<|") + lux);
            }
            case "ProximitySensorConstraint":
                return new Macro.Constraint("proximity_state",
                        stateBool(c, true) ? "near" : "far");
            case "SensorValueConstraint": {
                String sensor = str(c, "sensorType", "m_sensorType",
                        "sensorName", "m_sensorName", "m_sensor", "sensor");
                String value = str(c, "m_value", "value", "triggerValue",
                        "m_triggerValue", "m_threshold", "threshold");
                if (sensor == null || value == null) return null;
                String op = operator(c, ctx);
                String comp = numStr(c, "componentIndex",
                        "m_componentIndex");
                return new Macro.Constraint("sensor_value",
                        sensor + "|" + op + "|" + value
                        + (comp == null || comp.equals("0")
                                ? "" : "|" + comp));
            }
            case "DeviceOrientationConstraint": {
                String m = strOr(c, "", "m_orientation", "orientation",
                        "m_mode", "mode").toLowerCase(Locale.US);
                Integer opt = optionInt(c, "option", "m_option");
                String v = m.contains("landscape") ? "landscape"
                        : m.contains("face") && m.contains("down")
                        ? "face_down" : m.contains("face") ? "face_up"
                        : opt != null && opt == 1 ? "landscape" : "portrait";
                return new Macro.Constraint("device_orientation_is", v);
            }
            case "FaceUpDownConstraint": {
                boolean faceDown = c.optBoolean("m_faceDown",
                        c.optBoolean("faceDown", false));
                String m = strOr(c, "", "m_mode", "mode")
                        .toLowerCase(Locale.US);
                return new Macro.Constraint("device_orientation_is",
                        faceDown || m.contains("down")
                                ? "face_down" : "face_up");
            }
            case "FoldAngleConstraint": {
                String deg = numStr(c, "m_angle", "angle", "m_degrees",
                        "degrees", "m_value", "value");
                if (deg == null) return null;
                return new Macro.Constraint("fold_angle_is",
                        operator(c, ctx) + "|" + deg);
            }
            case "CameraInUseConstraint":
                return new Macro.Constraint("camera_in_use",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "MicrophoneRecordingConstraint":
                return new Macro.Constraint("mic_in_use",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "ClipboardConstraint": {
                String text = strOr(c, "", "m_text", "text", "m_contains",
                        "contains", "m_value", "value");
                return new Macro.Constraint("clipboard_match", text);
            }
            case "NotificationPresentConstraint": {
                String pkg = strOr(c, "", "m_packageName", "packageName",
                        "m_package", "package");
                String contains = strOr(c, "", "m_textContains",
                        "textContains", "m_contains", "contains", "m_text",
                        "text");
                return new Macro.Constraint("notification_present",
                        pkg + "|" + contains);
            }
            case "AmbientDisplayStateConstraint":
                return new Macro.Constraint("ambient_display_on",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "KeyboardShowingConstraint":
                return new Macro.Constraint("keyboard_showing",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "AndroidAutoConstraint":
                return new Macro.Constraint("android_auto_connected",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "WorkProfileConstraint":
                return new Macro.Constraint("work_profile_on",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "UsbDeviceConnectedConstraint":
                return new Macro.Constraint("usb_device_connected",
                        strOr(c, "", "m_deviceName", "deviceName",
                                "m_name", "name", "m_vendorId", "vendorId"));
            case "USBTetheringConstraint":
                return new Macro.Constraint("usb_tethering_on",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "WifiHotSpotConstraint":
                return new Macro.Constraint("hotspot_on",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "DataUsedConstraint": {
                String days = numStr(c, "m_days", "days", "m_periodDays");
                String mb = numStr(c, "m_dataMB", "dataMB", "m_mb", "mb",
                        "m_amount", "amount", "m_value", "value");
                if (mb == null) return null;
                return new Macro.Constraint("data_used_amount",
                        (days == null ? "1" : days) + "|"
                        + operator(c, ctx) + "|" + mb);
            }
            case "StopWatchConstraint": {
                String secs = numStr(c, "m_seconds", "seconds",
                        "m_elapsedSeconds", "elapsedSeconds", "m_value",
                        "value");
                if (secs != null)
                    return new Macro.Constraint("stopwatch_state",
                            operator(c, ctx) + secs);
                return new Macro.Constraint("stopwatch_state",
                        "off".equals(onOffWord(c, ""))
                                ? "stopped" : "running");
            }
            case "LastRunTimeConstraint": {
                String name = strOr(c, "", "macroName", "m_macroName",
                        "m_name", "name");
                String mins = numStr(c, "m_minutes", "minutes", "m_value",
                        "value", "m_timeMinutes");
                if (mins == null) {
                    String hours = numStr(c, "m_hours", "hours");
                    if (hours != null)
                        mins = trimNum(Double.parseDouble(hours) * 60);
                }
                return new Macro.Constraint("last_run_age",
                        name + "|" + operator(c, ctx) + "|"
                        + (mins == null ? "60" : mins));
            }
            case "TriggerThatInvokedConstraint": {
                // v12: branch on which trigger fired, by SIGUID, so two
                // triggers of the same type stay distinguishable.
                Object sigRaw = firstPresent(c, "m_siGuidThatInvoked",
                        "siGuidThatInvoked", "m_triggerSIGUID",
                        "triggerSIGUID", "m_SIGUIDThatInvoked");
                String sig = sigRaw instanceof Number
                        ? String.valueOf(((Number) sigRaw).longValue())
                        : sigRaw == null ? null
                                : String.valueOf(sigRaw).trim();
                String target = sig == null ? null
                        : ctx.triggerSiguids.get(sig);
                if (target == null) {
                    String trigName = strOr(c, "", "m_triggerName",
                            "triggerName", "m_trigger", "trigger");
                    ctx.detail("trigger-that-invoked references trigger "
                            + (sig == null ? "(no SIGUID)" : sig)
                            + " which was not imported; imported matching "
                            + "by name/type text instead - check it");
                    target = trigName;
                }
                Macro.Constraint con =
                        new Macro.Constraint("invocation_is", target);
                con.negate = c.optBoolean("m_not", false)
                        || c.optBoolean("not", false);
                return con;
            }
            case "InvocationMethodConstraint":
            case "ActionBlockInvocationMethodConstraint": {
                String inv = strOr(c, "", "m_invocationMethod",
                        "invocationMethod", "m_method", "method",
                        "m_trigger", "trigger", "m_triggerName",
                        "triggerName", "m_name", "name")
                        .toLowerCase(Locale.US);
                String v = inv.contains("manual") ? "manual" : inv;
                if ("ActionBlockInvocationMethodConstraint".equals(type))
                    ctx.detail("action-block invocation imported as "
                            + "macro invocation constraint");
                return new Macro.Constraint("invocation_is", v);
            }
            case "ModeConstraint": {
                String name = strOr(c, "", "m_modeName", "modeName",
                        "m_mode", "mode", "m_name", "name");
                return new Macro.Constraint("mode_active",
                        name + ("off".equals(onOffWord(c, ""))
                                ? "|off" : ""));
            }
            case "FloatingButtonConstraint":
                return new Macro.Constraint("floating_button_showing",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "FloatingTextConstraint":
                return new Macro.Constraint("floating_text_showing",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "DrawerStateConstraint":
                return new Macro.Constraint("overlay_showing",
                        "drawer" + ("off".equals(onOffWord(c, ""))
                                ? "|off" : ""));
            case "CustomSceneConstraint":
                return new Macro.Constraint("overlay_showing",
                        "scene" + ("off".equals(onOffWord(c, ""))
                                ? "|off" : ""));
            case "EdgeLightShowingConstraint":
                return new Macro.Constraint("overlay_showing",
                        "edge_light" + ("off".equals(onOffWord(c, ""))
                                ? "|off" : ""));
            case "CameraCircleShowingConstraint":
                return new Macro.Constraint("overlay_showing",
                        "camera_circle" + ("off".equals(onOffWord(c, ""))
                                ? "|off" : ""));
            case "QuickTileStateConstraint": {
                String state = strOr(c, "", "m_state", "state", "m_label",
                        "label").toLowerCase(Locale.US);
                String v = state.contains("inactive") ? "inactive"
                        : state.contains("off") ? "off"
                        : state.contains("on") || state.isEmpty() ? "on"
                        : state;
                return new Macro.Constraint("tile_state_is", v);
            }
            case "SpeakingTextConstraint":
                return new Macro.Constraint("speaking",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "IsRootedConstraint":
                return new Macro.Constraint("is_rooted",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "IsAdbHackedConstraint":
                return new Macro.Constraint("adb_hacked",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "ShizukuStateConstraint": {
                String state = strOr(c, "", "m_state", "state")
                        .toLowerCase(Locale.US);
                String v = state.contains("stop") ? "stopped"
                        : state.contains("install") ? "installed"
                        : "running";
                return new Macro.Constraint("shizuku_state", v);
            }
            case "HomeAssistantStateConstraint": {
                String base = strOr(c, "", "m_baseUrl", "baseUrl", "m_url",
                        "url", "m_server", "server");
                String entity = strOr(c, "", "m_entityId", "entityId",
                        "m_entity", "entity");
                String token = strOr(c, "", "m_token", "token",
                        "m_accessToken", "accessToken");
                String state = strOr(c, "", "m_state", "state", "m_value",
                        "value");
                if (base.isEmpty() || entity.isEmpty()) return null;
                return new Macro.Constraint("home_assistant_state_is",
                        base + "|" + entity + "|" + token + "|" + state);
            }
            case "MqttTopicValueConstraint": {
                String host = strOr(c, "", "m_host", "host", "m_server",
                        "server", "m_broker", "broker");
                String port = numStr(c, "m_port", "port");
                String topic = strOr(c, "", "m_topic", "topic");
                String expected = strOr(c, "", "m_value", "value",
                        "m_expected", "expected", "m_payload", "payload");
                if (host.isEmpty() || topic.isEmpty()) return null;
                if (!host.contains(":") && port != null)
                    host = host + ":" + port;
                return new Macro.Constraint("mqtt_topic_value_is",
                        host + "|" + topic + "|" + expected);
            }
            case "WearOsWatchConstraint":
                ctx.detail("wear-connected is a Bluetooth-name heuristic");
                return new Macro.Constraint("wear_connected",
                        strOr(c, "", "m_deviceName", "deviceName", "m_name",
                                "name"));
            case "SignalOnOffConstraint":
                return new Macro.Constraint("signal_level",
                        "off".equals(onOffWord(c, "")) ? "==|0" : ">=|1");
            case "CategoryEnabledConstraint": {
                String name = strOr(c, "", "m_category", "category",
                        "m_name", "name");
                return new Macro.Constraint("category_enabled",
                        name + ("off".equals(onOffWord(c, ""))
                                ? "|off" : ""));
            }
            case "TriggerEnabledConstraint": {
                String trig = strOr(c, "", "m_triggerName", "triggerName",
                        "m_trigger", "trigger", "m_name", "name");
                return new Macro.Constraint("trigger_enabled",
                        trig + ("off".equals(onOffWord(c, ""))
                                ? "|off" : ""));
            }
            case "MacroRunningConstraint": {
                String name = strOr(c, "", "macroName", "m_macroName",
                        "m_name", "name");
                return new Macro.Constraint("macro_running",
                        name + ("off".equals(onOffWord(c, ""))
                                ? "|off" : ""));
            }
            case "PhoneRingingConstraint":
                ctx.detail("phone-ringing imported as in-call (any "
                        + "non-idle call state)");
                return new Macro.Constraint("in_call", "");
            case "LocationModeConstraint": {
                String m = strOr(c, "", "m_mode", "mode", "m_locationMode",
                        "locationMode").toLowerCase(Locale.US);
                Integer opt = optionInt(c, "option", "m_option",
                        "m_locationMode", "locationMode");
                // Settings.Secure location_mode: 0 off, 1 battery,
                // 2 device, 3 high accuracy.
                String v = m.contains("high") ? "3"
                        : m.contains("device") ? "2"
                        : m.contains("battery") ? "1"
                        : m.contains("off") ? "0"
                        : opt != null ? String.valueOf(opt) : "3";
                return new Macro.Constraint("system_setting",
                        "secure:location_mode|==|" + v);
            }
            // ---- v6 constraints ----
            case "AutoSyncConstraint":
                return new Macro.Constraint("auto_sync_on",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            case "NotificationVolumeConstraint": {
                String volume = percent(c, "m_volume", "volume", "m_level",
                        "level", "m_value", "value", "m_percentage",
                        "percentage");
                if (volume == null) return null;
                Integer cmp = optionInt(c, "m_comparison", "comparison");
                String op = cmp != null && cmp == 0 ? "<="
                        : cmp != null && cmp == 2 ? "==" : ">=";
                return new Macro.Constraint("notification_volume",
                        op + "|" + volume);
            }
            case "SpeakerPhoneConstraint":
                return new Macro.Constraint("speakerphone_on",
                        "off".equals(onOffWord(c, "")) ? "off" : "");
            default: {
                String[] g = genericParams(e.mdautoId, c);
                return new Macro.Constraint(e.mdautoId, g[0]);
            }
        }
    }

    // ------------------------------------------------------------- variables

    /**
     * Variable value -> MDAuto Vars representation (plain string).
     * Types: 0 Boolean, 1 Integer, 2 String, 3 Decimal, 4 Dictionary,
     * 5 Array, 6 Color. Dictionary/array become JSON text; color becomes
     * #AARRGGBB. Field names are sniffed best-effort (several spellings).
     */
    static String variableValue(JSONObject o, ImportResult r) {
        Object typeRaw = firstPresent(o, "m_type", "type", "variableType", "m_variableType");
        int type = -1;
        if (typeRaw instanceof Number) type = ((Number) typeRaw).intValue();
        else if (typeRaw instanceof String) {
            String s = ((String) typeRaw).toLowerCase(Locale.US);
            if (s.contains("bool")) type = 0;
            else if (s.contains("int")) type = 1;
            else if (s.contains("string") || s.contains("text")) type = 2;
            else if (s.contains("decimal") || s.contains("double") || s.contains("float")) type = 3;
            else if (s.contains("dict")) type = 4;
            else if (s.contains("array")) type = 5;
            else if (s.contains("color") || s.contains("colour")) type = 6;
        }
        boolean isArray = o.optBoolean("isArray", false) || o.optBoolean("m_isArray", false);
        JSONArray entries = firstArray(o, "entries", "m_entries", "dictionaryEntries",
                "m_dictionaryEntries", "values", "m_values", "items", "m_items");
        if (type == 4 || type == 5 || entries != null) {
            return dictionaryValue(entries, type == 5 || isArray, r);
        }
        switch (type) {
            case 0: {
                Object v = firstPresent(o, "m_booleanValue", "booleanValue", "m_value",
                        "value", "boolValue", "m_boolValue");
                if (v instanceof Boolean) return String.valueOf(v);
                if (v instanceof Number) return ((Number) v).intValue() != 0 ? "true" : "false";
                String s = scalarString(v).trim().toLowerCase(Locale.US);
                return (s.equals("true") || s.equals("1") || s.equals("yes")) ? "true" : "false";
            }
            case 1: {
                Object v = firstPresent(o, "m_intValue", "intValue", "m_integerValue",
                        "integerValue", "m_value", "value", "m_longValue", "longValue");
                Double d = toDouble(v);
                return d == null ? scalarString(v) : String.valueOf((long) Math.rint(d));
            }
            case 3: {
                Object v = firstPresent(o, "m_decimalValue", "decimalValue",
                        "m_doubleValue", "doubleValue", "m_floatValue", "floatValue",
                        "m_value", "value");
                Double d = toDouble(v);
                return d == null ? scalarString(v) : trimNum(d);
            }
            case 6: {
                Object v = firstPresent(o, "m_colorValue", "colorValue", "m_colourValue",
                        "colourValue", "m_color", "color", "m_value", "value");
                if (v instanceof Number) {
                    long argb = ((Number) v).longValue() & 0xFFFFFFFFL;
                    return String.format(Locale.US, "#%08X", argb);
                }
                String s = scalarString(v).trim();
                return s.startsWith("#") || s.isEmpty() ? s : "#" + s;
            }
            default: {
                Object v = firstPresent(o, "m_stringValue", "stringValue", "m_value",
                        "value", "m_text", "text");
                if (v instanceof JSONObject) return variableValue((JSONObject) v, r);
                if (v instanceof JSONArray) return v.toString();
                return scalarString(v);
            }
        }
    }

    private static String dictionaryValue(JSONArray entries, boolean asArray,
                                          ImportResult r) {
        if (entries == null) return asArray ? "[]" : "{}";
        try {
            if (asArray) {
                // Entries carry numeric keys; order by them when present.
                List<Object[]> pairs = new ArrayList<>();
                for (int i = 0; i < entries.length(); i++) {
                    Object item = entries.opt(i);
                    if (item instanceof JSONObject) {
                        JSONObject e = (JSONObject) item;
                        String key = str(e, "key", "m_key", "name", "m_name");
                        int idx = i;
                        if (key != null) {
                            try { idx = Integer.parseInt(key.trim()); }
                            catch (NumberFormatException ignored) {}
                        }
                        pairs.add(new Object[]{idx, entryValue(e, r)});
                    } else {
                        pairs.add(new Object[]{i, scalarString(item)});
                    }
                }
                pairs.sort((x, y) -> Integer.compare((Integer) x[0], (Integer) y[0]));
                JSONArray out = new JSONArray();
                for (Object[] p : pairs) out.put(p[1]);
                return out.toString();
            }
            JSONObject out = new JSONObject();
            for (int i = 0; i < entries.length(); i++) {
                JSONObject e = entries.optJSONObject(i);
                if (e == null) continue;
                String key = str(e, "key", "m_key", "name", "m_name");
                if (key == null) key = String.valueOf(i);
                out.put(key, entryValue(e, r));
            }
            return out.toString();
        } catch (Exception ex) {
            return entries.toString();
        }
    }

    /** Dictionary entry value: nested variable object, or scalar; nested
     *  dictionaries stay nested JSON (parsed back when possible). */
    private static Object entryValue(JSONObject entry, ImportResult r) {
        JSONObject nested = firstObject(entry, "variable", "m_variable", "value", "m_value");
        String s;
        if (nested != null) {
            s = variableValue(nested, r);
        } else {
            Object v = firstPresent(entry, "value", "m_value", "stringValue",
                    "m_stringValue", "intValue", "m_intValue", "decimalValue",
                    "m_decimalValue", "booleanValue", "m_booleanValue");
            s = v instanceof JSONObject ? variableValue((JSONObject) v, r) : scalarString(v);
        }
        // Re-nest JSON object/array strings so dict-of-dict stays structured.
        String t = s == null ? "" : s.trim();
        try {
            if (t.startsWith("{")) return new JSONObject(t);
            if (t.startsWith("[")) return new JSONArray(t);
        } catch (Exception ignored) {}
        return s == null ? "" : s;
    }

    // --------------------------------------------------------- magic text

    private static final Pattern MAGIC_VAR =
            Pattern.compile("\\{(v|lv)=([A-Za-z0-9_]+)(\\[[^}]*\\])?\\}");

    /**
     * Magic-text variable references (v12): {lv=name} stays local
     * (renamed to the final local name when sanitised), {v=name} stays
     * global, and dictionary/array indexing ({lv=name[key]},
     * {v=name[0]}) is preserved - Vars.substitute resolves both.
     * Plain {name} already resolves local-first at runtime. Other
     * system tokens are left as-is for the runtime alias table.
     */
    static String translateMagic(String text, Ctx ctx) {
        if (text == null || !text.contains("{")) return text == null ? "" : text;
        Matcher m = MAGIC_VAR.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String prefix = m.group(1);
            String name = m.group(2);
            String suffix = m.group(3) == null ? "" : m.group(3);
            String replacement;
            if ("lv".equals(prefix)) {
                String finalName = ctx != null
                        && ctx.localRenames.containsKey(name)
                        ? ctx.localRenames.get(name) : name;
                if (ctx != null && !ctx.localNames.contains(finalName)
                        && !ctx.notedUndeclaredLocal) {
                    ctx.notedUndeclaredLocal = true;
                    ctx.detail("magic text references undeclared local {lv="
                            + name + "}; it will resolve empty until the "
                            + "local is declared");
                }
                replacement = "{lv=" + finalName + suffix + "}";
            } else {
                replacement = "{v=" + name + suffix + "}";
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(sb);
        return sb.toString();
    }


    // ------------------------------------------------------ v4 field helpers

    private static Integer optionInt(JSONObject o, String... keys) {
        for (String k : keys) {
            Object v = o.opt(k);
            if (v instanceof Number) return ((Number) v).intValue();
            if (v instanceof String) {
                try { return Integer.parseInt(((String) v).trim()); }
                catch (Exception ignored) {}
            }
            if (v instanceof Boolean) return (Boolean) v ? 1 : 0;
        }
        return null;
    }

    private static java.util.List<String> stringList(JSONObject o,
                                                      String... keys) {
        java.util.List<String> out = new ArrayList<>();
        for (String k : keys) {
            JSONArray arr = o.optJSONArray(k);
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                Object v = arr.opt(i);
                if (v == null || v == JSONObject.NULL) continue;
                String text = v instanceof JSONObject
                        ? strOr((JSONObject) v, "", "m_name", "name",
                                "m_packageName", "packageName", "m_number",
                                "number")
                        : scalarString(v);
                if (!text.trim().isEmpty()) out.add(text.trim());
            }
            if (!out.isEmpty()) return out;
        }
        return out;
    }

    private static String joinList(java.util.List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (String item : list) {
            if (sb.length() > 0) sb.append(',');
            sb.append(item);
        }
        return sb.toString();
    }

    private static String variableNameOf(JSONObject o, Ctx ctx,
                                         String... keys) {
        for (String k : keys) {
            Object v = o.opt(k);
            String name = null;
            if (v instanceof String && !((String) v).trim().isEmpty())
                name = ((String) v).trim();
            else if (v instanceof JSONObject)
                name = str((JSONObject) v, "m_name", "name", "variableName",
                        "m_variableName");
            if (name != null && !name.isEmpty()) {
                return ctx != null && ctx.localRenames.containsKey(name)
                        ? ctx.localRenames.get(name) : sanitizeVarName(name);
            }
        }
        return null;
    }

    private static String contactNumber(JSONObject o) {
        String number = str(o, "m_phoneNumber", "phoneNumber", "m_number",
                "number", "m_recipient", "recipient");
        if (number != null) return number;
        for (String k : new String[]{"m_contact", "contact", "m_recipientContact"}) {
            JSONObject contact = o.optJSONObject(k);
            if (contact != null) {
                number = str(contact, "m_number", "number", "m_phoneNumber",
                        "phoneNumber", "m_phone", "phone");
                if (number != null) return number;
            }
        }
        JSONArray contacts = firstArray(o, "m_contactList", "contactList",
                "m_contacts", "contacts");
        if (contacts != null && contacts.length() > 0) {
            JSONObject contact = contacts.optJSONObject(0);
            if (contact != null)
                return str(contact, "m_number", "number", "m_phoneNumber",
                        "phoneNumber", "m_name", "name");
            return scalarString(contacts.opt(0));
        }
        return str(o, "m_contactName", "contactName", "m_name", "name");
    }

    private static void appendExtra(StringBuilder extras, String key,
                                    String value) {
        if (extras.length() > 0) extras.append(',');
        extras.append(key).append('=').append(value.replace(",", ";"));
    }

    private static String boolArrayList(JSONObject o, String key,
                                        String altKey, int firstValue) {
        JSONArray arr = o.optJSONArray(key);
        if (arr == null) arr = o.optJSONArray(altKey);
        if (arr == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length(); i++) {
            Object v = arr.opt(i);
            boolean on = v instanceof Boolean && (Boolean) v;
            if (on) {
                if (sb.length() > 0) sb.append(',');
                sb.append(firstValue + i);
            }
        }
        return sb.toString();
    }


    // ------------------------------------------------------ v5 mapper helpers

    /** "on"/"off" from explicit boolean/string fields, else fallback
     *  ("" means unknown/either). Option-list integers are only used when
     *  they are the sole signal and follow the common Enable-first /
     *  On-first ordering seen in v4 mappers (0 = on, 1 = off) - but only
     *  for actions where a concrete state is required (fallback non-empty
     *  and not "toggle"); triggers/constraints keep "" (either) instead
     *  of guessing. */
    private static String onOffWord(JSONObject o, String fallback) {
        Boolean on = onOff(o);
        if (on != null) return on ? "on" : "off";
        String mode = strOr(o, "", "m_mode", "mode", "m_state", "state",
                "m_optionText", "optionText", "m_action", "action")
                .toLowerCase(Locale.US);
        if (mode.contains("toggle")) return "toggle";
        if (mode.contains("disable") || mode.equals("off")
                || mode.contains("turn off") || mode.contains("closed")
                || mode.contains("stopped") || mode.contains("paused"))
            return "off";
        if (mode.contains("enable") || mode.equals("on")
                || mode.contains("turn on") || mode.contains("opened")
                || mode.contains("started") || mode.contains("playing"))
            return "on";
        for (String k : new String[]{"m_isEnabled", "isEnabled",
                "m_isOn", "isOn", "m_active", "active", "m_showing",
                "showing", "m_visible", "visible", "m_open", "open",
                "m_connected", "connected"}) {
            Object v = o.opt(k);
            if (v instanceof Boolean) return (Boolean) v ? "on" : "off";
        }
        if (!fallback.isEmpty() && !"toggle".equals(fallback)) {
            Integer opt = optionInt(o, "option", "m_option");
            if (opt != null) return opt == 1 ? "off" : "on";
        }
        return fallback;
    }

    /** AI text action: mode|endpoint|model|key + input text. Endpoint,
     *  model and key are not in the source item (they were app settings),
     *  so placeholders are left for the user to fill, noted in details. */
    private static Macro.ActionItem aiTextItem(JSONObject a, Ctx ctx,
                                               String mode) {
        String endpoint = strOr(a, "", "m_endpoint", "endpoint", "m_url",
                "url", "m_apiUrl", "apiUrl");
        String model = strOr(a, "", "m_model", "model");
        String key = strOr(a, "", "m_apiKey", "apiKey", "m_key", "key");
        String input = strOr(a, "", "m_inputText", "inputText", "m_prompt",
                "prompt", "m_text", "text", "m_input", "input");
        String var = variableNameOf(a, ctx, "m_variableName",
                "variableName", "m_outputVariable", "outputVariable");
        if (endpoint.isEmpty() || model.isEmpty() || key.isEmpty())
            ctx.detail("AI text action needs your own OpenAI-compatible "
                    + "endpoint/model/API key filled in (mode " + mode
                    + "); placeholders left in the imported macro");
        String param = mode + "|"
                + (endpoint.isEmpty()
                        ? "https://api.example.com/v1/chat/completions"
                        : endpoint)
                + "|" + (model.isEmpty() ? "model-name" : model)
                + "|" + (key.isEmpty() ? "{ai_api_key}" : key);
        String param2 = input + (var == null ? "" : "\nvar=" + var);
        return item("ai_text", param, param2);
    }

    /** Extended AI action (image/transcribe/summarise-macros): same
     *  mode|endpoint|model|key form as ai_text, input is a file path,
     *  prompt, or empty depending on mode. */
    private static Macro.ActionItem aiExtendedItem(JSONObject a, Ctx ctx,
                                                   String mode) {
        String endpoint = strOr(a, "", "m_endpoint", "endpoint", "m_url",
                "url", "m_apiUrl", "apiUrl");
        String model = strOr(a, "", "m_model", "model");
        String key = strOr(a, "", "m_apiKey", "apiKey", "m_key", "key");
        String input;
        if (mode.equals("describe_image") || mode.equals("transcribe")) {
            String path = filePath(a);
            input = path == null ? "" : path;
            if (mode.equals("describe_image")) {
                String prompt = strOr(a, "", "m_prompt", "prompt",
                        "m_text", "text");
                if (!prompt.isEmpty()) input = input + "|" + prompt;
            }
        } else if (mode.equals("generate_image")) {
            input = strOr(a, "", "m_prompt", "prompt", "m_text", "text",
                    "m_description", "description");
        } else {
            input = strOr(a, "", "m_prompt", "prompt", "m_text", "text");
        }
        String var = variableNameOf(a, ctx, "m_variableName",
                "variableName", "m_outputVariable", "outputVariable");
        if (endpoint.isEmpty() || model.isEmpty() || key.isEmpty())
            ctx.detail("AI " + mode + " action needs your own "
                    + "OpenAI-compatible endpoint/model/API key filled "
                    + "in; placeholders left in the imported macro");
        String param = mode + "|"
                + (endpoint.isEmpty()
                        ? "https://api.example.com/v1/chat/completions"
                        : endpoint)
                + "|" + (model.isEmpty() ? "model-name" : model)
                + "|" + (key.isEmpty() ? "{ai_api_key}" : key);
        String param2 = input + (var == null ? "" : "\nvar=" + var);
        return item("ai_extended", param, param2);
    }

    /** Secure/system setting write: table:key=value. */
    private static Macro.ActionItem settingWriteItem(JSONObject a, Ctx ctx) {
        Integer table = optionInt(a, "tableOption", "m_tableOption");
        String tableName = table != null && table == 1 ? "secure"
                : table != null && table == 2 ? "global" : "system";
        String key = str(a, "settingString", "m_settingString", "m_setting",
                "setting", "m_key", "key", "m_name", "name");
        if (key == null) return null;
        String value = strOr(a, "", "valueString", "m_valueString",
                "m_value", "value");
        String param = key.contains(":")
                ? key + "=" + value
                : tableName + ":" + key + "=" + value;
        return item("secure_setting_write", param, "");
    }

    /** Logic constraint: build an AND/OR/NOT expression over converted
     *  nested constraints (m_constraintList), honouring an explicit
     *  operator field when present (default AND, or OR when the source
     *  says so). Leaves are constraintId[:param]; unconvertible leaves
     *  make the whole logic constraint a placeholder (null). */
    private static String logicExpression(JSONObject c, Ctx ctx) {
        JSONArray nested = firstArray(c, "m_constraintList",
                "constraintList", "m_constraints", "constraints",
                "m_logicConstraints");
        String explicit = strOr(c, "", "m_expression", "expression",
                "m_logic", "logic");
        if ((nested == null || nested.length() == 0)
                && !explicit.isEmpty()) {
            ctx.detail("logic expression imported verbatim; check leaf "
                    + "constraint ids match MDAuto ids");
            return explicit;
        }
        if (nested == null || nested.length() == 0) return null;
        String joiner = " AND ";
        String opText = strOr(c, "", "m_operator", "operator", "m_logicType",
                "logicType", "m_mode", "mode").toLowerCase(Locale.US);
        Integer opt = optionInt(c, "option", "m_option", "m_logicOption");
        if (opText.contains("or") || (opt != null && opt == 1))
            joiner = " OR ";
        boolean negateAll = c.optBoolean("m_not", false)
                || c.optBoolean("not", false)
                || opText.contains("not");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < nested.length(); i++) {
            JSONObject child = nested.optJSONObject(i);
            if (child == null) return null;
            if (child.optBoolean("m_isDisabled", false)) continue;
            Macro.Constraint converted = convertConstraint(child, ctx);
            if (converted == null) return null;
            if (sb.length() > 0) sb.append(joiner);
            boolean negate = child.optBoolean("m_not", false)
                    || child.optBoolean("not", false)
                    || child.optBoolean("m_negated", false);
            if (negate) sb.append("NOT ");
            if ("logic".equals(converted.type)) {
                // Logic cannot nest as a leaf; inline the sub-expression.
                sb.append('(').append(converted.param).append(')');
            } else {
                sb.append(converted.type);
                if (converted.param != null && !converted.param.isEmpty()) {
                    String leafParam = converted.param.trim();
                    if (leafParam.contains(" ") || leafParam.contains("(")
                            || leafParam.contains(")"))
                        ctx.detail("logic leaf " + converted.type
                                + " param contained spaces/parentheses; "
                                + "check the imported logic expression");
                    sb.append(':').append(
                            leafParam.replace(' ', '_'));
                }
            }
        }
        if (sb.length() == 0) return null;
        return negateAll ? "NOT (" + sb + ")" : sb.toString();
    }

    // -------------------------------------------------------- generic mapper

    /** Known-field fallback for mapped types without a hand mapper. */
    private static String[] genericParams(String mdautoId, JSONObject o) {
        String param = str(o, "m_text", "text", "m_message", "message", "m_name",
                "name", "m_packageName", "packageName", "m_url", "url", "m_value",
                "value", "m_number", "number", "m_phoneNumber", "phoneNumber",
                "m_path", "path", "m_filePath", "filePath", "m_ssid", "ssid");
        if (param == null) param = anyStringField(o);
        String param2 = strOr(o, "", "m_text2", "text2", "m_message2", "m_value2",
                "value2", "m_body", "body");
        return new String[]{param == null ? "" : param, param2};
    }

    /** First plausible user-text string field, skipping metadata. */
    private static String anyStringField(JSONObject o) {
        Set<String> skip = new HashSet<>();
        skip.add("m_classType"); skip.add("m_SIGUID"); skip.add("m_GUID");
        String fallback = null;
        Iterator<String> it = o.keys();
        while (it.hasNext()) {
            String k = it.next();
            if (skip.contains(k)) continue;
            Object v = o.opt(k);
            if (v instanceof String && !((String) v).trim().isEmpty()) {
                String lk = k.toLowerCase(Locale.US);
                if (lk.contains("text") || lk.contains("message") || lk.contains("name")
                        || lk.contains("url") || lk.contains("package"))
                    return (String) v;
                if (fallback == null) fallback = (String) v;
            }
        }
        return fallback;
    }

    // -------------------------------------------------------------- helpers

    private static String[] pair(String id, String param) {
        return new String[]{id, param == null ? "" : param};
    }

    private static Macro.ActionItem item(String type, String param, String param2) {
        return new Macro.ActionItem(type, param, param2);
    }

    static String str(JSONObject o, String... keys) {
        for (String k : keys) {
            Object v = o.opt(k);
            if (v instanceof String && !((String) v).isEmpty()) return (String) v;
            if (v instanceof Number) return scalarString(v);
        }
        return null;
    }

    static String strOr(JSONObject o, String fallback, String... keys) {
        String s = str(o, keys);
        return s == null ? fallback : s;
    }

    private static Object firstPresent(JSONObject o, String... keys) {
        for (String k : keys) {
            Object v = o.opt(k);
            if (v != null && v != JSONObject.NULL) return v;
        }
        return null;
    }

    private static JSONArray firstArray(JSONObject o, String... keys) {
        for (String k : keys) {
            JSONArray arr = o.optJSONArray(k);
            if (arr != null) return arr;
        }
        return null;
    }

    private static JSONObject firstObject(JSONObject o, String... keys) {
        for (String k : keys) {
            JSONObject obj = o.optJSONObject(k);
            if (obj != null) return obj;
        }
        return null;
    }

    private static Double num(JSONObject o, String... keys) {
        for (String k : keys) {
            Double d = toDouble(o.opt(k));
            if (d != null) return d;
        }
        return null;
    }

    private static String numStr(JSONObject o, String... keys) {
        Double d = num(o, keys);
        return d == null ? null : trimNum(d);
    }

    private static Double toDouble(Object v) {
        if (v instanceof Number) return ((Number) v).doubleValue();
        if (v instanceof String) {
            try { return Double.parseDouble(((String) v).trim()); }
            catch (NumberFormatException ignored) { return null; }
        }
        return null;
    }

    static String scalarString(Object v) {
        if (v == null || v == JSONObject.NULL) return "";
        if (v instanceof Double || v instanceof Float)
            return trimNum(((Number) v).doubleValue());
        return String.valueOf(v);
    }

    static String trimNum(double d) {
        if (d == Math.rint(d) && Math.abs(d) < 1e15)
            return String.valueOf((long) d);
        String s = String.format(Locale.US, "%.4f", d);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    static String sanitizeVarName(String name) {
        String s = name == null ? "" : name.trim().replaceAll("[^A-Za-z0-9_]", "_");
        return s.isEmpty() ? "variable" : s;
    }

    private static String textOf(JSONObject o) {
        String s = str(o, "m_text", "text", "m_message", "message", "m_toastText",
                "toastText", "m_notificationText", "m_speechText", "speechText",
                "m_clipboardText", "clipboardText", "m_content", "content",
                "m_value", "value");
        if (s == null) s = anyStringField(o);
        return s == null ? "" : s;
    }

    private static String outputVar(JSONObject o) {
        String s = str(o, "m_outputVariable", "outputVariable", "m_variableName",
                "variableName", "m_saveToVariable", "saveToVariable",
                "m_resultVariable", "resultVariable", "m_variable", "variable",
                "m_storeInVariable", "storeInVariable");
        return s == null ? "" : sanitizeVarName(s);
    }

    private static String packageOf(JSONObject o) {
        String pkg = str(o, "m_packageName", "packageName", "m_package", "package",
                "m_appPackage", "appPackage", "m_applicationPackage");
        if (pkg != null) return pkg;
        JSONArray arr = firstArray(o, "m_packageNames", "packageNames", "m_packages",
                "packages", "m_applications", "applications");
        if (arr != null && arr.length() > 0) {
            Object first = arr.opt(0);
            if (first instanceof String) return (String) first;
            if (first instanceof JSONObject)
                return str((JSONObject) first, "m_packageName", "packageName",
                        "package", "m_package");
        }
        return null;
    }

    private static String numberFilter(JSONObject o) {
        return strOr(o, "", "m_phoneNumber", "phoneNumber", "m_number", "number",
                "m_contactName", "contactName", "m_caller", "caller");
    }

    private static String filePath(JSONObject o) {
        return str(o, "m_filePath", "filePath", "m_path", "path", "m_fileName",
                "fileName", "m_file", "file", "m_destinationPath", "destinationPath");
    }

    /** Resolve a macro/action-block reference by GUID remap, else by name. */
    private static String macroRef(JSONObject a, Ctx ctx) {
        for (String k : new String[]{"m_macroGuid", "macroGuid", "m_macroGUID",
                "m_GUID", "guid", "m_actionBlockGuid", "actionBlockGuid",
                "m_targetGuid", "targetGuid", "m_macroId", "macroId"}) {
            Object v = a.opt(k);
            String key = null;
            if (v instanceof Number && ((Number) v).longValue() != 0)
                key = String.valueOf(((Number) v).longValue());
            else if (v instanceof String && !((String) v).trim().isEmpty())
                key = ((String) v).trim();
            if (key != null && ctx.r.guidRemap.containsKey(key))
                return ctx.r.guidRemap.get(key);
        }
        String name = str(a, "m_macroName", "macroName", "m_name", "name",
                "m_actionBlockName", "actionBlockName", "m_targetMacro", "targetMacro");
        if (name != null) {
            ctx.detail("macro reference by name '" + name
                    + "' (GUID not in this file); it must exist in MDAuto");
            return name;
        }
        ctx.detail("macro reference could not be resolved (no GUID/name in file)");
        return null;
    }

    /** Boolean state field (connected/on/above...), defaulting as given. */
    private static boolean stateBool(JSONObject o, boolean fallback) {
        for (String k : new String[]{"m_connected", "connected", "m_isConnected",
                "m_on", "on", "m_isOn", "m_enabled", "enabled", "m_state", "state",
                "m_pluggedIn", "pluggedIn", "m_near", "near", "m_isNear",
                "m_charging", "charging", "m_screenOn", "screenOn"}) {
            Object v = o.opt(k);
            if (v instanceof Boolean) return (Boolean) v;
            if (v instanceof Number) return ((Number) v).intValue() != 0;
            if (v instanceof String) {
                String s = ((String) v).toLowerCase(Locale.US);
                if (s.contains("disconnect") || s.contains("off") || s.contains("far")
                        || s.contains("unplug") || s.equals("false") || s.equals("0"))
                    return false;
                if (s.contains("connect") || s.contains("on") || s.contains("near")
                        || s.contains("plug") || s.equals("true") || s.equals("1"))
                    return true;
            }
        }
        // Enum-ish option fields: 0 usually means the positive state in
        // single-choice lists, but that is a guess - only use explicit text.
        String opt = str(o, "m_optionText", "optionText", "m_mode", "mode");
        if (opt != null) {
            String s = opt.toLowerCase(Locale.US);
            if (s.contains("disconnect") || s.contains("off") || s.contains("far")
                    || s.contains("unplug") || s.contains("exit") || s.contains("below"))
                return false;
            if (s.contains("connect") || s.contains("on") || s.contains("near")
                    || s.contains("plug") || s.contains("enter") || s.contains("above"))
                return true;
        }
        return fallback;
    }

    /** Direction: true if fields say positiveWords, false if they say the
     *  opposite, else fallback. Checks boolean + string fields. */
    private static boolean direction(JSONObject o, boolean fallback,
                                     String... positiveWords) {
        for (String k : new String[]{"m_above", "above", "m_isAbove", "m_greaterThan",
                "greaterThan", "m_enter", "enter", "m_entering", "m_inside", "inside"}) {
            Object v = o.opt(k);
            if (v instanceof Boolean) return (Boolean) v;
        }
        String s = strOr(o, "", "m_mode", "mode", "m_direction", "direction",
                "m_optionText", "optionText", "m_comparison", "comparison",
                "m_triggerType", "triggerType").toLowerCase(Locale.US);
        if (!s.isEmpty()) {
            for (String w : positiveWords) if (s.contains(w)) return true;
            if (s.contains("below") || s.contains("less") || s.contains("under")
                    || s.contains("exit") || s.contains("leave") || s.contains("dark"))
                return false;
        }
        return fallback;
    }

    /** Explicit on/off, or null for toggle/unknown. */
    private static Boolean onOff(JSONObject o) {
        for (String k : new String[]{"m_enable", "enable", "m_enabled", "enabled",
                "m_on", "on", "m_turnOn", "turnOn", "m_state", "state",
                "m_isOn", "m_flashlightOn", "m_wifiOn", "m_bluetoothOn"}) {
            Object v = o.opt(k);
            if (v instanceof Boolean) return (Boolean) v;
            if (v instanceof String) {
                String s = ((String) v).toLowerCase(Locale.US);
                if (s.contains("toggle")) return null;
                if (s.equals("on") || s.contains("enable") || s.equals("true")) return Boolean.TRUE;
                if (s.equals("off") || s.contains("disable") || s.equals("false")) return Boolean.FALSE;
            }
        }
        String mode = strOr(o, "", "m_mode", "mode", "m_action", "action",
                "m_optionText", "optionText").toLowerCase(Locale.US);
        if (mode.contains("toggle")) return null;
        if (mode.contains("on") || mode.contains("enable")) return Boolean.TRUE;
        if (mode.contains("off") || mode.contains("disable")) return Boolean.FALSE;
        return null;
    }

    private static String percent(JSONObject o, String... keys) {
        Double d = num(o, keys);
        if (d == null) return null;
        double v = d;
        if (v > 0 && v <= 1) v = v * 100; // fraction form
        long pct = Math.round(Math.max(0, Math.min(100, v)));
        return String.valueOf(pct);
    }

    /** HH:MM from hour/minute fields or a time string. */
    private static String timeOfDay(JSONObject o) {
        Double h = num(o, "m_hour", "hour", "m_hourOfDay", "hourOfDay",
                "m_timeHour", "timeHour");
        Double min = num(o, "m_minute", "minute", "m_minutes", "minutes",
                "m_timeMinute", "timeMinute");
        if (h != null) return String.format(Locale.US, "%02d:%02d",
                (int) Math.rint(h) % 24, min == null ? 0 : (int) Math.rint(min) % 60);
        String s = str(o, "m_time", "time", "m_timeOfDay", "timeOfDay", "m_atTime");
        return normalizeTime(s);
    }

    private static String timeField(JSONObject o, String... prefixes) {
        for (String p : prefixes) {
            Double h = num(o, "m_" + p + "Hour", p + "Hour", "m_hour" + cap(p));
            Double min = num(o, "m_" + p + "Minute", p + "Minute", "m_minute" + cap(p));
            if (h != null) return String.format(Locale.US, "%02d:%02d",
                    (int) Math.rint(h) % 24, min == null ? 0 : (int) Math.rint(min) % 60);
            String s = str(o, "m_" + p + "Time", p + "Time", "m_time" + cap(p),
                    "m_" + p, p);
            String n = normalizeTime(s);
            if (n != null) return n;
        }
        return null;
    }

    private static String cap(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String normalizeTime(String s) {
        if (s == null) return null;
        Matcher m = Pattern.compile("(\\d{1,2})[:.](\\d{2})").matcher(s.trim());
        if (!m.find()) return null;
        int h = Integer.parseInt(m.group(1)) % 24;
        int min = Integer.parseInt(m.group(2)) % 60;
        return String.format(Locale.US, "%02d:%02d", h, min);
    }

    private static final String[] DAY_NAMES =
            {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};

    /** "Mon,Tue,..." from day arrays / boolean fields, or null. */
    private static String daysOfWeek(JSONObject o) {
        Set<String> days = new LinkedHashSet<>();
        JSONArray arr = firstArray(o, "m_days", "days", "m_daysOfWeek", "daysOfWeek",
                "m_selectedDays", "selectedDays");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                Object v = arr.opt(i);
                if (v instanceof Number) {
                    int d = ((Number) v).intValue();
                    // Assume Calendar convention 1=Sunday..7=Saturday;
                    // 0-6 is read as 0=Sunday..6=Saturday.
                    if (d >= 1 && d <= 7) days.add(DAY_NAMES[d - 1]);
                    else if (d == 0) days.add(DAY_NAMES[0]);
                } else if (v instanceof String) {
                    String d = dayName((String) v);
                    if (d != null) days.add(d);
                } else if (v instanceof JSONObject) {
                    JSONObject d = (JSONObject) v;
                    String name = str(d, "name", "m_name", "day", "m_day");
                    boolean sel = d.optBoolean("selected", d.optBoolean("m_selected", true));
                    String dn = name == null ? null : dayName(name);
                    if (dn != null && sel) days.add(dn);
                }
            }
        }
        String[] fields = {"sunday", "monday", "tuesday", "wednesday", "thursday",
                "friday", "saturday"};
        for (int i = 0; i < fields.length; i++) {
            if (o.optBoolean("m_" + fields[i], false) || o.optBoolean(fields[i], false))
                days.add(DAY_NAMES[i]);
        }
        if (days.isEmpty() || days.size() == 7) return null;
        StringBuilder sb = new StringBuilder();
        for (String d : days) {
            if (sb.length() > 0) sb.append(',');
            sb.append(d);
        }
        return sb.toString();
    }

    private static String dayName(String s) {
        String t = s.trim().toLowerCase(Locale.US);
        if (t.length() < 3) return null;
        String prefix = t.substring(0, 3);
        for (String d : DAY_NAMES)
            if (d.toLowerCase(Locale.US).equals(prefix)) return d;
        return null;
    }

    private static String calendarWhen(JSONObject o) {
        Double ts = num(o, "m_startTime", "startTime", "m_timestamp", "timestamp",
                "m_dateTime", "dateTime", "m_startTimestamp");
        if (ts != null && ts > 0) {
            long ms = ts < 1e12 ? (long) (ts * 1000) : (long) Math.rint(ts);
            return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(ms));
        }
        String date = str(o, "m_date", "date", "m_startDate", "startDate");
        String time = timeOfDay(o);
        if (date != null && date.matches("\\d{4}-\\d{2}-\\d{2}.*"))
            return date.substring(0, 10) + " " + (time == null ? "09:00" : time);
        Double y = num(o, "m_year", "year");
        Double mo = num(o, "m_month", "month");
        Double d = num(o, "m_day", "day", "m_dayOfMonth", "dayOfMonth");
        if (y != null && mo != null && d != null)
            return String.format(Locale.US, "%04d-%02d-%02d %s",
                    (int) Math.rint(y), (int) Math.rint(mo), (int) Math.rint(d),
                    time == null ? "09:00" : time);
        return null;
    }

    /** Comparison operator, normalised to MDAuto's set. Numeric codes are
     *  a best-effort guess (0 ==, 1 !=, 2 >, 3 <, 4 >=, 5 <=, 6 contains)
     *  and noted in the report. */
    private static String operator(JSONObject o, Ctx ctx) {
        String s = str(o, "m_operator", "operator", "m_comparison", "comparison",
                "m_condition", "condition", "m_compareType", "compareType");
        if (s != null) {
            String t = s.trim().toLowerCase(Locale.US);
            if (t.equals("==") || t.equals("=") || t.contains("equal")) return "==";
            if (t.equals("!=") || t.contains("not equal") || t.contains("notequal")) return "!=";
            if (t.equals(">=") || t.contains("greater or equal") || t.contains("at least")) return ">=";
            if (t.equals("<=") || t.contains("less or equal") || t.contains("at most")) return "<=";
            if (t.equals(">") || t.contains("greater")) return ">";
            if (t.equals("<") || t.contains("less")) return "<";
            if (t.contains("contain")) return "contains";
        }
        Object raw = firstPresent(o, "m_operator", "operator", "m_comparisonType",
                "comparisonType", "m_option", "option");
        if (raw instanceof Number) {
            ctx.detail("comparison operator was a numeric code; best-effort mapping used - please check");
            switch (((Number) raw).intValue()) {
                case 1: return "!=";
                case 2: return ">";
                case 3: return "<";
                case 4: return ">=";
                case 5: return "<=";
                case 6: return "contains";
                default: return "==";
            }
        }
        return "==";
    }
}
