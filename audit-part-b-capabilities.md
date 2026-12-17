# MDAuto v11 — Audit Part B: Capabilities (MacroDroid deep study)

**Date:** 2026-12-14 · **Scope:** all reference actions/triggers/constraints, variables, magic text, action blocks, scenes, templates, macro data model/import; gap vs current MDAuto engine. Patterns and interoperability field names only — no copied code, strings, icons or layouts; descriptions below are our own category/runtime summaries, config fields are listed by name as an import-mapping inventory.

**Sources:** decompiled reference `~/workspace/macrodroid-termux-merge/decompiled/` (per-type YAML catalog under `assets/ai/`, full schema `assets/macrodroid-full-llm-schema.yaml`, manifest/res counts via SCAN-REPORT.md), `~/workspace/mdauto/SCAN-REPORT.md`, `FEATURES.md`, `IMPORT-NOTES.md`, `V5/V6-ENGINE-NOTES.md`, `V9-AUDIT-NOTES.md`, and current project `~/workspace/mdauto/src` + `res` + `assets/templates.json` (read 2026-12-14). No device testing in this audit; runtime claims are code/notes evidence, not on-phone verification.

## 0. Verified counts

| Area | Reference (verified) | Evidence | MDAuto current (verified in src) |
|---|---|---|---|
| Actions | **222** | 222 files in `assets/ai/actions/` | **246 IDs** = 126 base (`Macro.java`) + 66 V5 + 30 V6 + **24 V9 library actions** (PDF/SSH/FTP/MQTT-QoS/WebSocket/chart/CSV/XLSX/USB-serial/image/HTML/SMTP/biometric/stream/escape) — so the often-quoted '222 actions' is the v6 parity point; v9 deliberately exceeds it |
| Triggers | **137** | 137 files in `assets/ai/triggers/` | **158 IDs** = 86 base + 60 V5 + 12 V6 (split on/off variants inflate count vs reference single types) |
| Constraints | **92** | 92 files in `assets/ai/constraints/` | **128 IDs** = 78 base + 43 V5 + 7 V6 (negated/range variants as separate IDs) |
| Total catalog | **451** | 222+137+92; schema file has 470 entries incl. helper types (SCAN-REPORT §1) | 532 engine IDs total |
| Catalog rows (grouped) | 357 rows (108 trigger / 154 action / 67 constraint / 28 system) | FEATURES.md §5 | **354/357 implemented, 3 infeasible rows** (power-button, home long-press, dial-code) |
| Importer direct conversion | 451 types | ImportMapping.java constants | **447/451** (133/137 triggers, 222/222 actions, 92/92 constraints); 4 placeholders = DialNumber, HomeButtonLongPress, PowerButtonToggle, PowerButtonLongPress triggers; 445 hand-tuned mappers claimed in Importer.java header (2 generic-only: app-activity-launched, location) |
| Config depth | actions avg ~6.4 top-level params (max ~64, scene/notification/UI-interaction far more nested), triggers ~4.3, constraints ~3.0; 95/222 actions, 59/137 triggers, 14/92 constraints carry an access/behaviour note in YAML | counted from YAML `params:` blocks | **1 string per trigger/constraint, 2 strings per action** (`Macro.triggerParam`, `ActionItem.param/param2`, `Constraint.param`), sub-fields pipe/comma-joined; `ItemConfig.java` typed editor schema over those strings (508 help items in `assets/help/en/items/`) — breadth parity, depth compression (see §7) |
| Magic-text tokens | ~154 named tokens in schema reference (system + trigger-specific + loop/scene) | counted in schema comment block | **93 system tokens** in `Vars.MAGIC_TOKENS` + `{var}`/`{v=}`/`{lv=}`/path forms + trigger extras |
| Templates | template store (account/cloud, out of scope) + AI/template export wrapper | SCAN-REPORT §4/§8 | **254 own templates** in `assets/templates.json` (17 categories; Tools 38, Daily 24, Safety 22, Battery 20, Media 19, Network 17, Focus/Terminal 16…) |

**Status key for inventory tables:** `implemented` = mapped to a real MDAuto ID with engine handling (may still need user-granted special access named in Notes); `partial` = mapped but heuristic/proxy/endpoint-dependent/OEM-limited or config-depth truncated in a way that changes semantics (curated from FEATURES/V5/V6/V9 notes); `missing (infeasible)` = placeholder only, modern Android does not deliver it to normal apps. Privileged-but-real implementations (root/Shizuku/ADB-granted) count as implemented, with access noted.

## 1. Triggers (137)

### Apps & system state — 85 items (58 implemented / 26 partial / 1 missing)

Runtime pattern: usage-stats/accessibility/package broadcasts, sensor listeners, or internal engine events; foreground-app polling where no callback exists.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| AccessibilityServiceStateTrigger | `accessibility_state_changed` | implemented | option, idList, nameList |  |
| ActivityRecognitionTrigger | `activity_recognition_changed` | partial | m_selectedIndex, m_confidenceLevel, lessThan | Play services |
| AndroidAutoTrigger | `android_auto_changed` | partial | option |  |
| AndroidWearTrigger | `wear_event` | partial | m_resourceName, iconBgColor |  |
| AppActivityLaunchedTrigger | `app_launched` | partial | launched, activityNameToMatch, enableRegex, matchOption, ignoreCase |  |
| AppEnabledTrigger | `app_enabled_changed` | implemented | option, applicationOption, packageNameList, applicationNameList, customPackageName |  |
| ApplicationInstalledRemovedTrigger | `app_installed` | implemented | m_installed, m_applicationOption, m_packageNameList, m_applicationNameList |  |
| ApplicationLaunchedTrigger | `app_launched` | implemented | m_launched, m_packageName, m_applicationName, m_packageNameList, m_applicationNameList, customPackageName, usePackageNameOption, isAllApps, excludeMode |  |
| AssistantActivatedTrigger | `assistant_activated` | partial | option |  |
| AutoRotateChangeTrigger | `auto_rotate_on` | implemented | m_option |  |
| BootTrigger | `device_boot` | implemented | — (no params) |  |
| CalendarTrigger | `calendar_soon` | implemented | m_calendarId, m_calendarName, m_eventStart, m_titleText, m_detailText, m_availability, m_checkInAdvance, m_advanceTimeSeconds, m_negativeAdvanceCheck, m_ignoreAllDay, enableRegex, calendarAccount, simpleCalendarName, ignoreCase |  |
| CameraFlashlightTrigger | `torch_on` | implemented | option |  |
| CameraInUseTrigger | `camera_in_use_changed` | implemented | — (no params) |  |
| ClipboardChangeTrigger | `clipboard_changed` | partial | m_text, enableRegex, isConfigured, ignoreCase |  |
| CustomSceneTrigger | `scene_event` | implemented | identifier, isShown |  |
| DarkThemeTrigger | `dark_theme_on` | implemented | m_option |  |
| DockTrigger | `dock_connected` | implemented | m_dockType |  |
| DrawerOpenCloseTrigger | `drawer_changed` | implemented | option, drawerType, customDrawerId, customDrawerName |  |
| EmailReceivedTrigger | `email_received` | partial | emailSource, fromAddressPattern, subjectPattern, bodyPattern, enableRegex, ignoreCase, markAsRead, isConfigured, useAlarm, selectedServerId |  |
| EmptyTrigger | `manual` | implemented | — (no params) |  |
| FileChangedTrigger | `file_changed` | implemented | folderPath, fileFilter, watchForCreated, watchForDeleted, watchForModified, useStaticFolder, folderVariableName, folderDictionaryKeys |  |
| FileOpenedTrigger | `file_opened` | partial | fileTypes, filePatternToCheck, enableRegex, matchOption, ignoreCase, saveFileInfoToDict, fileInfoDictVarName, fileInfoDictKeys |  |
| FlipDeviceTrigger | `flip_face_up` | implemented | m_faceDown, m_anyStart, m_workWithScreenOff |  |
| FloatingButtonTrigger | `floating_button` | implemented | identifier, m_iconBgColor, m_imageResourceName, m_imagePackageName, m_imageResourceId, m_imageUri, m_alpha, m_size, m_padding, m_showOnLockScreen, m_transparentBackground, fixedLocation, forceLocation, usePercentForLocation, useScreenCoordinates, xLocation, yLocation, xVarName, yVarName, iconType, iconText, iconTextColor, iconTintEnabled, iconTintColor, vibrateOnClick, longPressEnabled, longPressVariableName, long… |  |
| FloatingTextClickedTrigger | `floating_text_clicked` | implemented | option, identifier |  |
| FloatingTextShownHiddenTrigger | `floating_text_shown_hidden` | implemented | option, identifier |  |
| FoldAngleTrigger | `fold_angle_changed` | implemented | — (no params) |  |
| GeofenceTrigger | `location_enter` | implemented | m_enterArea, m_triggerFromUnknown, m_geofenceId, m_geofenceUpdateRateMinutes, m_updateRateText | location permission |
| GoogleAssistantTrigger | `assistant_activated` | partial | — (no params) |  |
| HeadphonesTrigger | `headset_plugged` | implemented | m_headphonesConnected |  |
| HomeAssistantStateTrigger | `home_assistant_state_changed` | implemented | connectionId, connectionName, entityId, attribute, fromValue, toMode, toValue, ignoreUnavailable, saveVarName, dictionaryKeys |  |
| HomeButtonLongPressTrigger | `placeholder` | missing (infeasible) | — (no params) |  |
| IntentReceivedTrigger | `intent_received` | implemented | action, extraParams, extraValuePatterns, extraVariables, extraDictionaryKeys, enableRegex, saveExtrasToDict, extrasDictVarName, extrasDictKeys |  |
| KeyboardOpenCloseTrigger | `keyboard_changed` | partial | option |  |
| LightSensorTrigger | `light_above` | implemented | m_option, m_lightLevel, m_lightLevelFloat, variableName, varDictionaryKeys |  |
| LinkOpenedTrigger | `link_opened` | implemented | urlPatternToCheck, enableRegex, matchOption, ignoreCase, openInBrowser, excludeLinksOpenedByMacroDroid |  |
| LocationTrigger | `location_enter` | implemented | m_enterArea, m_geofenceId, m_newTriggerFromUnknown, m_latitude, m_longitude, m_radius |  |
| LogcatTrigger | `logcat_match` | partial | textToMatch, component, ignoreCase, enableRegex |  |
| MacroDroidEnabledTrigger | `automation_toggled` | implemented | — (no params) |  |
| MacroDroidIconLongPressShortcutTrigger | `icon_shortcut_tapped` | implemented | shortcutName, iconType, iconText, iconBgColor, fgColor, imageResourceId, imageResourceName, imagePackageName, imageUri |  |
| MacroDroidInitialisedTrigger | `app_initialized` | implemented | — (no params) |  |
| MacroEnabledTrigger | `macro_enabled_changed` | implemented | — (no params) |  |
| MacroErrorTrigger | `macro_error` | implemented | macroId, macroName |  |
| MacroFinishedTrigger | `macro_finished` | implemented | macroId, macroName |  |
| McpTrigger | `mcp_request` | partial | toolName, toolDescription, parameters, sendResponse, responseText | Play services |
| MediaButtonPressedTrigger | `media_button_pressed` | partial | m_optionIndex, m_option, m_cancelPress |  |
| MediaButtonV2Trigger | `media_button_pressed` | partial | — (no params) |  |
| MediaTrackChangedTrigger | `media_track_changed` | partial | — (no params) |  |
| ModeEnterExitTrigger | `mode_changed` | implemented | m_modeEntered, m_anyChange, m_mode, m_variableName, varDictionaryKeys |  |
| MusicPlayingTrigger | `music_playing_changed` | partial | option, allAudioStreams, selectedAppsOnly, packageNameList, applicationNameList, anyAppMediaSession |  |
| NotificationButtonTrigger | `notification_button_pressed` | partial | m_id, m_collapseNotification |  |
| NotificationTrigger | `notification_posted` | implemented | m_option, m_packageNameList, m_applicationNameList, m_excludeApps, m_excludes, titleContent, messageContent, m_textContent, m_exactMatch, separateTitleAndMessage, matchOptionTitle, matchOptionMessage, enableRegex, ignoreCase, m_ignoreOngoing, m_supressMultiples, m_soundOption |  |
| OrientationTrigger | `orientation_portrait` | implemented | option |  |
| PhotoTakenTrigger | `photo_taken` | implemented | — (no params) |  |
| PriorityModeTrigger | `priority_mode_changed` | implemented | option |  |
| ProcessTextTrigger | `process_text_received` | implemented | menuName, textToCheck, enableRegex, matchOption, ignoreCase, editableOnly |  |
| ProximityTrigger | `proximity_near` | implemented | m_near, m_selectedOption |  |
| QuickSettingsTileTrigger | `tile_tapped` | implemented | m_tileOption, m_toggleOption, quickTileLabel, quickTileSubtitle, quickTileImageName, quickTileIsToggle, quickTileIsCollapseOnPress |  |
| ScreenContentTrigger | `screen_content` | implemented | textToMatch, ignoreCase, enableRegex, isOffScreen, packageNameList, appNameList, excludeApps, matchOption, includeOverlays, limitToActivity, activityNameToMatch, activityEnableRegex, activityIgnoreCase, screenArea | accessibility |
| ScreenshotContentTrigger | `screenshot_content` | partial | textToMatch, ignoreCase, enableRegex, isOffScreen, packageNameList, appNameList, excludeApps, arrayVariableName, arrayDictionaryKeys, limitToActivity, activityNameToMatch, activityEnableRegex, activityIgnoreCase, screenArea |  |
| SensorTrigger | `sensor_threshold` | implemented | sensorType, sensorName, componentIndex, comparisonOption, triggerValue, triggerValueMax, updateMode, checkIntervalSeconds |  |
| ShakeDeviceTrigger | `shake` | implemented | — (no params) |  |
| ShareFileTrigger | `share_received` | implemented | filePatternToCheck, enableRegex, matchOption, ignoreCase, saveToNewLocation, useAllFilesAccess, safPathUri, safPathName, allFilesPath, newFilename, saveExtrasToDict, extrasDictVarName, extrasDictKeys, saveFileInfoToDict, fileInfoDictVarName, fileInfoDictKeys, saveFilesToArray, filesArrayVarName, filesArrayKeys | location permission |
| ShareTextTrigger | `share_received` | implemented | textToCheck, enableRegex, matchOption, ignoreCase, saveExtrasToDict, extrasDictVarName, extrasDictKeys |  |
| ShortcutTrigger | `shortcut_tapped` | implemented | — (no params) |  |
| SilentModeTrigger | `ringer_silent` | implemented | m_silentEnabled |  |
| SleepTrigger | `sleep_detected` | partial | option |  |
| SpotifyTrigger | `spotify_playback_changed` | partial | option |  |
| SwipeTrigger | `swipe_gesture` | implemented | — (no params) | overlay |
| SystemLogTrigger | `logcat_match` | partial | text, enableRegex, matchOption, ignoreCase |  |
| SystemSettingTrigger | `system_setting_changed` | implemented | systemEnabled, globalEnabled, secureEnabled, regexEnabled, settingPattern |  |
| ToastTrigger | `toast_shown` | implemented | textToMatch, ignoreCase, enableRegex, packageNameList, appNameList | accessibility |
| UIClickTrigger | `ui_clicked` | implemented | textToMatch, matchType, enableRegex, ignoreCase, packageNameList, appNameList, clickType, useContentDescriptionText | accessibility |
| UsbDeviceConnectionTrigger | `usb_connected` | implemented | option |  |
| VariableTrigger | `variable_changed` | implemented | m_variable, m_intValue, m_otherValueToCompare, m_intGreaterThan, m_intLessThan, m_intNotEqual, m_intCompareVariable, m_booleanValue, m_stringValue, m_stringEqual, m_anyValueChange, m_doubleValue, m_stringComparisonType, m_expression, enableRegex, checkCase, dictionaryType, dictionaryKeys, compareVarDictionaryKeys, anyDictionaryKeyChange |  |
| VolumeButtonTrigger | `volume_button_pressed` | implemented | m_monitorOption, m_dontChangeVolume |  |
| VolumeLongPressTrigger | `volume_long_press` | partial | option, isNew |  |
| WearOSComplicationClickTrigger | `wear_event` | partial | — (no params) | Wear companion |
| WearOsActivityTrigger | `wear_event` | partial | option, metric, threshold | Wear companion |
| WearOsFallDetectedTrigger | `wear_event` | partial | — (no params) | Wear companion |
| WearOsWatchStateTrigger | `wear_event` | partial | option, batteryLevel | Wear companion |
| WeatherTrigger | `weather_changed` | implemented | m_tempBelow, m_temperature, m_tempCelcius, m_windSpeedAbove, m_windSpeedValue, m_windSpeedValueMph, m_humidityAbove, m_humidityValue, m_weatherCondition | location permission |
| WidgetPressedTrigger | `widget_tapped` | implemented | m_widgetType, m_widgetLabel, m_imageId, m_imageResourceName, m_imagePackageName, m_imageUri, iconText, tintColor, iconTintEnabled |  |
| WorkProfileTrigger | `work_profile_changed` | implemented | — (no params) |  |

### Battery & power — 7 items (5 implemented / 0 partial / 2 missing)

Runtime pattern: battery/power broadcasts or PowerManager snapshot; threshold crossing with hysteresis/cooldown.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| BatteryLevelTrigger | `battery_low` | implemented | m_decreasesTo, m_batteryLevel, m_option, variableName, varDictionaryKeys |  |
| BatterySaverTrigger | `battery_saver_on` | implemented | m_option |  |
| BatteryTemperatureTrigger | `battery_temp_above` | implemented | option, temperature, decreasesTo, variableName, varDictionaryKeys |  |
| ExternalPowerTrigger | `charger_on` | implemented | m_powerConnected, m_hasSetNewPowerConnectedOptions, m_hasSetUSBOption |  |
| PowerButtonLongPressTrigger | `placeholder` | missing (infeasible) | — (no params) |  |
| PowerButtonToggleTrigger | `placeholder` | missing (infeasible) | m_numToggles |  |
| ScreenOnOffTrigger | `screen_on` | implemented | m_screenOn |  |

### Connectivity & network — 27 items (25 implemented / 2 partial / 0 missing)

Runtime pattern: connectivity/telephony callbacks or polling; state-change edge detection; some toggles privileged.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| AirplaneModeTrigger | `airplane_on` | implemented | m_airplaneModeEnabled |  |
| AutoSyncChangeTrigger | `auto_sync_changed` | implemented | m_option |  |
| BluetoothBeaconTrigger | `ble_beacon_seen` | implemented | option, selectedBeacons |  |
| BluetoothTrigger | `bluetooth_connected` | implemented | m_deviceName, m_deviceAddress, customDeviceName, m_deviceAlias, m_anyDevice |  |
| CellConnectionTypeChangeTrigger | `cell_type_changed` | implemented | minimumDurationSeconds, subscriptionId |  |
| CellTowerTrigger | `cell_tower_changed` | implemented | m_inRange, m_cellGroupName, m_cellIds, anyCellChange | location permission |
| DataOnOffTrigger | `data_on` | implemented | m_dataAvailable |  |
| DataSMSReceivedTrigger | `data_sms_received` | implemented | port, anyPort, numberOption, numberPattern, excludeNumber, numberRegex, contentOption, contentText, contentRegex, ignoreCase |  |
| DataUsedTrigger | `data_usage_threshold` | implemented | networkType, thresholdAmount, thresholdUnit, useVariableThreshold, thresholdVariableName, thresholdVariableDictionaryKeys, variableThresholdUnit, periodKind, rollingAmount, rollingUnitMinutes, calendarScope, billingDay, cooldownMinutes |  |
| GPSEnabledTrigger | `gps_on` | implemented | m_gpsModeEnabled |  |
| HotspotTrigger | `hotspot_changed` | partial | m_hotspotEnabled |  |
| HttpServerTrigger | `webhook` | implemented | identifier, ipAddressWhiteList, variableWhiteListEnabled, variableWhiteList, saveBodyVariableName, saveBodyDictionaryKeys, queryParamsDictionaryName, queryParamsDictionaryKeys, saveBodyToFile, saveBodyToFileDirectory, saveBodyToFileFilename, sendResponse, responseText, responseCode, headerParams |  |
| IpAddressChangeTrigger | `ip_address_changed` | implemented | — (no params) |  |
| MqttMessageTrigger | `mqtt_message` | implemented | connectionId, connectionName, topicFilter, matchType, matchValue, jsonPath, jsonComparison, ignoreCase, ignoreRetained, onlyWhenStartsMatching, saveVarName, dictionaryKeys |  |
| NFCStateTrigger | `nfc_on` | implemented | option |  |
| NFCTrigger | `nfc_tag` | implemented | m_tagName |  |
| NetworkRoamingChangedTrigger | `roaming_changed` | implemented | m_roamingEnabled |  |
| NetworkTransportChangeTrigger | `network_transport_changed` | implemented | — (no params) |  |
| ShizukuStoppedTrigger | `shizuku_changed` | implemented | — (no params) |  |
| SignalOnOffTrigger | `signal_changed` | implemented | m_signalOn, subscriptionId |  |
| SimChangeTrigger | `sim_changed` | implemented | option |  |
| USBTetheringTrigger | `usb_tethering_changed` | partial | option |  |
| VpnTrigger | `vpn_on` | implemented | option |  |
| WebHook2wayTrigger | `webhook` | implemented | identifier, ipAddressWhiteList, saveBodyVariableName, saveBodyDictionaryKeys, sendResponse, responseText, responseCode, headerParams |  |
| WebHookTrigger | `webhook` | implemented | identifier, ipAddressWhiteList, variableWhiteListEnabled, variableWhiteList, saveBodyVariableName, saveBodyDictionaryKeys, queryParamsDictionaryName, queryParamsDictionaryKeys |  |
| WiFiConnectionTrigger | `wifi_on` | implemented | m_SSID, m_SSIDList, customAddedSSIDs |  |
| WifiSSIDTrigger | `wifi_on` | implemented | m_SSID, m_InRange, m_SSIDList, wifiCellInfoList |  |

### Phone, SMS & contacts — 11 items (10 implemented / 0 partial / 1 missing)

Runtime pattern: telephony/SMS receivers + phone-state listener; SIM/subscription filtering; contact lookup for names.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| CallActiveTrigger | `call_active` | implemented | isExclude, m_groupIdList, m_groupNameList, m_phoneNumber, m_phoneNumberExclude, useRegex, subscriptionId |  |
| CallEndedTrigger | `call_ended` | implemented | isExclude, m_groupIdList, m_groupNameList, m_phoneNumber, m_phoneNumberExclude, useRegex, subscriptionId |  |
| CallMissedTrigger | `call_missed` | implemented | isExclude, m_groupIdList, m_groupNameList, m_phoneNumber, m_phoneNumberExclude, useRegex, subscriptionId |  |
| DeviceUnlockedTrigger | `device_unlocked` | implemented | — (no params) |  |
| DialNumberTrigger | `placeholder` | missing (infeasible) | m_numberToDial, m_makeCall |  |
| FailedLoginTrigger | `failed_unlock` | implemented | m_numFailures, m_timeIndex |  |
| IncomingCallTrigger | `call_incoming` | implemented | — (no params) |  |
| IncomingSMSTrigger | `sms_received` | implemented | isExcludeContact, m_groupIdList, m_groupNameList, m_smsNumber, m_smsNumberExclude, enableRegexPhoneNumber, m_smsContent, m_exactMatch, m_excludes, enableRegex, ignoreCase, subscriptionId |  |
| MicrophoneRecordingTrigger | `mic_in_use_changed` | implemented | — (no params) |  |
| OutgoingCallTrigger | `call_outgoing` | implemented | isExclude, m_groupIdList, m_groupNameList, m_phoneNumber, m_phoneNumberExclude, useRegex, subscriptionId |  |
| SMSSentTrigger | `sms_sent` | implemented | isExcludeContact, m_smsNumber, m_smsNumberExclude, enableRegexPhoneNumber, m_smsContent, m_exactMatch, m_excludes, useRegex, ignoreCase |  |

### Time & scheduling — 7 items (7 implemented / 0 partial / 0 missing)

Runtime pattern: alarm/poll scheduler; exact-alarm + doze handling; day/time filters evaluated at fire time.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| DayDreamTrigger | `daydream_changed` | implemented | m_dayDreamEnabled |  |
| DayTrigger | `day_trigger` | implemented | m_option, m_hour, m_minute, m_dayOfWeek, m_dayOfMonth, m_monthOfYear, m_useAlarm, m_useVariable, m_variableName, m_dictionaryKeys |  |
| RegularIntervalTrigger | `interval` | implemented | m_seconds, m_startHour, m_startMinute, m_ignoreReferenceStartTime, m_useAlarm, m_useIntervalVariable, m_useReferenceTimeVariable, m_intervalVariableName, m_referenceTimeVariableName, m_intervalVariableDictionaryKeys, m_referenceTimeVariableDictionaryKeys |  |
| StopwatchTrigger | `stopwatch_elapsed` | implemented | m_stopwatchName, m_seconds, m_variableName, dontUseAlarm, varDictionaryKeys |  |
| SunriseSunsetTrigger | `sunrise` | implemented | m_option, timeAdjustSeconds, useAlarm | location permission |
| SystemTimeTrigger | `time` | implemented | timestamp, useMilliseconds, varName, varDictionaryKeys, dontUseAlarm |  |
| TimerTrigger | `timer_elapsed` | implemented | m_hour, m_minute, m_second, m_daysOfWeek, m_useAlarm, m_useVariable, m_variableName, m_dictionaryKeys |  |

## 2. Actions (222)

### Apps & system state — 54 items (36 implemented / 18 partial / 0 missing)

Runtime pattern: usage-stats/accessibility/package broadcasts, sensor listeners, or internal engine events; foreground-app polling where no callback exists.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| AccessibilityServiceAction | `accessibility_service_toggle` | implemented | option, idList, nameList | root/Shizuku/ADB |
| AiGenerateMediaAction | `ai_extended` | partial | mediaType, providerIndex, model, prompt, attachments, aspectRatio, imageSize, imageFormat, voice, audioFormat, speechStyle, videoDuration, videoResolution, waitForCompletion, timeoutSeconds, apiKeys, serverUrls, outputType, outputFolderUri, outputFolderDisplayName, outputFileName, outputPath, outputVariableName, outputDictionaryKeys |  |
| AiLlmQueryAction | `ai_text` | partial | queryText, providerIndex, selectedModel, localModelId, localModelProcessor, maxOutputTokens, temperature, outputVariableName, outputDictionaryKeys, statsVariableName, statsDictionaryKeys, disableForegroundSwitch, apiKeys, serverUrls |  |
| AndroidShortcutsAction | `launch_shortcut` | implemented | — (no params) | accessibility |
| AndroidWearAction | `wear_send` | partial | m_packageToLaunch, m_applicationName, m_vibratePattern, m_brightness, m_notificationText, m_notificationSubject, m_imageResourceName, m_actionNames, m_actionIcons, m_actionMacroGuids, m_actionEnabledStates, m_wifiOption, m_speakText, m_soundOption, m_findWatchSeconds, m_autoBrightnessOption | Wear companion |
| CameraFlashLightAction | `flashlight` | implemented | m_state, m_launchForeground, brightnessPercent, variableName, varDictionaryKeys, supportsBrightness |  |
| CameraNotificationCircleAction | `camera_circle` | implemented | option, timeoutSeconds, colors, progressMode, progressVariableName, progressDictionaryKeys, horizontalPositionPercent, verticalPositionPercent, circleWidthDp, circleHeightDp, thicknessDp, featherEffect, alpha, showOutline, drawOverSystemApps |  |
| CarModeAction | `car_mode_set` | implemented | m_option |  |
| CloseApplicationAction | `force_stop_app` | implemented | m_packageToClose, m_applicationName, m_packageNameList, m_applicationNameList, option, killByPackageName | root/Shizuku/ADB |
| ConfigureAppNotificationsAction | `app_notification_settings` | implemented | m_appList | root/Shizuku/ADB |
| ControlMediaAction | `media_control` | implemented | m_option, optionInt, m_simulateMediaButton, m_sendMediaPlayerCommands, controlMediaSession, m_packageName, m_applicationName |  |
| DarkThemeAction | `dark_theme_set` | implemented | option | root/Shizuku/ADB |
| DisableAppAction | `disable_app` | partial | m_option, usePackageNameOption, m_packageNameList, m_applicationNameList, customPackageName | root/Shizuku/ADB |
| DisableCameraAction | `disable_camera` | implemented | option | device-admin |
| DisableCategoryAction | `disable_category` | implemented | m_category, m_enable, m_state, categoriesList |  |
| DisableMacroAction | `disable_macro` | implemented | m_state, m_enable, m_GUID, m_macroName, getByName, m_category, m_userPromptTitle, selectMultiple, macroGuids, macroNames |  |
| DisableMacroDroidAction | `app_setting` | implemented | state |  |
| DisableTriggerAction | `disable_trigger` | implemented | enableOption, triggerGuid, macroGuid, macroName, triggerName |  |
| EdgeLightingAction | `edge_light` | implemented | option, timeoutSeconds, timeoutText, borderWidthDps, color1, color2, colors, colorVariables, cornerRadius, featherEffect, alpha, drawOverSystemApps |  |
| ForceMacroRunAction | `run_macro` | implemented | m_macroName, m_GUID, m_ignoreConstraints, m_useOffStatus, m_category, m_userPromptTitle, m_waitToComplete, isCategoryLocked, getByName |  |
| GetInstalledAppsAction | `installed_apps` | implemented | dictionaryVarName, dictionaryKeys, includeNonLaunchable, userAppsOnly, outputFormat, extendedKeyByAppName, extendedDetail |  |
| GetLightLevelAction | `sensor_read` | implemented | variableName, varDictionaryKeys |  |
| ImageDescriptionAction | `ai_extended` | partial | variableName, isLocalVar, dictionaryKeys, fileDisplayName, dynamicPathUri, pathName, flashOption, useFrontCamera, disableForegroundSwitch |  |
| ImmersiveModeAction | `immersive_mode` | implemented | — (no params) |  |
| KillBackgroundAppAction | `kill_background` | implemented | m_packageNameList, m_applicationNameList, m_packageToClose, m_applicationName, killByPackageName | root/Shizuku/ADB |
| LaunchActivityAction | `open_app` | implemented | option, m_packageToLaunch, m_applicationName, m_activityToLaunch, m_activityName, launchByPackageName, m_startNew, m_excludeFromRecents, m_workProfile, m_userSerial |  |
| LaunchAppActivityAction | `open_activity` | implemented | packageToLaunch, applicationName, activityToLaunch, activityName, forceNew |  |
| LaunchShortcutAction | `launch_shortcut` | partial | m_name, m_appName, m_intentEncoded, m_serializedExtras |  |
| MacroDroidDrawerAction | `drawer_show` | implemented | drawerType, m_option, customDrawerId, customDrawerName, swipeAreaOption, swipeAreaColour, swipeAreaHeight, swipeAreaWidth, swipeAreaVisibleWidth, swipeAreaVerticalOffset, swipeAreaOpacity | overlay |
| MacroDroidNotificationTextAction | `persistent_notification` | implemented | title, body, showCustom |  |
| MacroDroidSettingAction | `app_setting` | implemented | m_option, m_booleanSecondayOption, m_audioStreamSecondaryOption, m_languageSecondaryOption, m_cellTowerUpdateRate, m_wifiScanRate, m_activityRecognitionUpdateRate, m_notificationPriorityOption, m_lightSensorBgOption, readScreenUpdateRate, readScreenshotUpdateRate, shakeSensitivity, accessibilityServicesToEnable, accessibilityServicesToDisable |  |
| McpResponseAction | `mcp_respond` | partial | text, isError |  |
| OpenMacroDroidLogAction | `open_log` | implemented | m_logType, userLogChannel |  |
| ProofreadingAction | `ai_text` | partial | sourceText, outputVariableName, dictionaryKeys, language, disableForegroundSwitch |  |
| RewriteTextAction | `ai_text` | partial | sourceText, outputVariableName, dictionaryKeys, language, disableForegroundSwitch |  |
| SamsungRoutinesAction | `samsung_routine` | partial | routineName, actionMode, endPreviousBeforeStart, routineUuid |  |
| SecureSettingsAction | `secure_setting_write` | implemented | m_intentEncoded, m_name, m_secondaryClassType |  |
| SensorReadAction | `sensor_read` | implemented | sensorType, sensorName, readingVariableName, readingDictionaryKeys, successVariableName, successDictionaryKeys |  |
| SetAutoRotateAction | `auto_rotate` | implemented | m_state |  |
| SetDigitalAssistantAction | `set_assistant` | implemented | assistantName |  |
| SetKeyboardAction | `set_keyboard` | implemented | — (no params) |  |
| SetMacroDroidIconAction | `set_app_icon` | implemented | m_imageResourceName, iconType, iconText, imagePackageName |  |
| SetModeAction | `set_mode` | implemented | m_mode, m_variableName, varDictionaryKeys, blockNextAction |  |
| SetPriorityMode | `dnd` | implemented | m_option |  |
| SilentModeVibrateOffAction | `silent_vibrate` | implemented | option, mechanism |  |
| SummariseMacrosAction | `ai_extended` | partial | variableName, isLocalVar, dictionaryKeys, selectedCategories, namePattern, nameMatchOption, nameEnableRegex, nameIgnoreCase, excludeTriggersActionsConstraints |  |
| SummariseTextAction | `ai_text` | partial | sourceText, outputVariableName, dictionaryKeys, inputType, language, disableForegroundSwitch |  |
| SystemSettingAction | `secure_setting_write` | implemented | tableOption, settingString, valueString, valueType, useHelper |  |
| TranscribeAudioAction | `ai_extended` | partial | folderUri, folderDisplayName, fileName, languageTag, variableName, dictionaryKeys, disableForegroundSwitch |  |
| TranslateTextAction | `ai_text` | partial | text, sourceLanguageCode, outputLanguageCode, variableName, dictionaryKeys |  |
| WearOsComplicationAction | `wear_send` | partial | textContent, titleText, minValue, maxValue, value, timerMode, timerTime, imageResourceId, imageResourceName, imagePackageName, imageUri, setIcon | Wear companion |
| WearOsDashboardAction | `wear_send` | partial | mode, dashboardIndex, title, text, secondaryText, showProgress, progressValue, progressMin, progressMax, buttonLabels, buttonMacroGuids, buttonMacroNames | Wear companion |
| WearOsNotificationAction | `wear_send` | partial | mode, notificationId, title, text, buttonLabels, buttonMacroGuids, buttonMacroNames, statusStyle, progressValue, progressMax, timerTime, tapMacroGuid, tapMacroName | Wear companion |
| WearOsPromptAction | `wear_send` | partial | question, promptType, options, minValue, maxValue, stepValue, initialValue, variableName, varDictionaryKeys, timeoutSeconds, defaultAnswer, waitForAnswer | Wear companion |

### Battery & power — 5 items (5 implemented / 0 partial / 0 missing)

Runtime pattern: battery/power broadcasts or PowerManager snapshot; threshold crossing with hysteresis/cooldown.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| BatterySaverAction | `battery_saver_set` | implemented | m_option | root/Shizuku/ADB |
| DimScreenAction | `dim_screen` | implemented | m_dimScreenOn, m_percent, m_variable, varDictionaryKeys, overlayStatusBar |  |
| KeepAwakeAction | `screen_wake` | implemented | m_enabled, m_screenOption, m_permanent, m_secondsToStayAwakeFor |  |
| RebootAction | `reboot_device` | implemented | m_reboot, m_softReebot, option | root/Shizuku/ADB |
| ScreenOnAction | `screen_wake` | implemented | m_screenOff, m_screenOffNoLock, m_screenOnAlternative, m_pieLockScreen |  |

### Connectivity & network — 22 items (17 implemented / 5 partial / 0 missing)

Runtime pattern: connectivity/telephony callbacks or polling; state-change edge detection; some toggles privileged.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| BluetoothTetheringAction | `set_bluetooth_tethering` | implemented | option |  |
| ClearAppDataAction | `clear_app_data_privileged` | partial | option, m_packageNameList, m_applicationNameList, clearByPackageName | root/Shizuku/ADB |
| ConnectivityCheckAction | `connectivity_check` | implemented | site, timeout, variable, varDictionaryKeys, blockActions |  |
| GetDataUsedAction | `data_used` | implemented | networkType, unit, periodKind, rollingAmount, rollingUnitMinutes, calendarScope, billingDay, variableName, varDictionaryKeys |  |
| HttpRequestAction | `http_request` | partial | — (no params) |  |
| HttpServerResponseAction | `http_response` | implemented | option, text, htmlText, responseCode, headerParams |  |
| MqttPublishAction | `mqtt_publish` | implemented | connectionId, connectionName, topic, payload, qos, retain |  |
| SendDataSMSAction | `send_data_sms` | implemented | number, port, payload, payloadEncoding, simId, waitMode, timeoutSeconds, resultVariableName, resultDictionaryKeys |  |
| SetAirplaneModeAction | `set_airplane_mode` | implemented | m_state, m_keepWifiOn, m_keepBluetoothOn, mechanismOption, configComplete | root/Shizuku/ADB |
| SetAutoSyncAction | `auto_sync` | implemented | m_state, m_selectAccounts |  |
| SetBluetoothAction | `bluetooth_toggle` | partial | m_deviceName, m_deviceAddress, m_deviceAlias, controlMechanism |  |
| SetDataAction | `set_mobile_data` | implemented | m_state, controlMechanism | root/Shizuku/ADB |
| SetGPSAction | `set_gps_mode` | implemented | m_state | root/Shizuku/ADB, location permission |
| SetHotspotAction | `set_hotspot` | partial | state, turnWifiOn, useLegacyMechanism, a16PlusMechanism |  |
| SetLocationModeAction | `set_gps_mode` | implemented | — (no params) |  |
| SetNFCAction | `set_nfc` | implemented | m_state | root/Shizuku/ADB |
| SetWifiAction | `wifi_toggle` | partial | m_state, m_networkId, m_SSID, controlMechanism |  |
| SyncAccountAction | `sync_now` | implemented | m_account, m_authorities, m_accountName |  |
| UDPCommandAction | `udp_send` | implemented | m_message, m_destination, m_port, m_portVariableName, varDictionaryKeys |  |
| USBTetheringAction | `set_usb_tethering` | implemented | m_option | root/Shizuku/ADB |
| WebHook2wayResponseAction | `http_response` | implemented | option, text, htmlText, responseCode, headerParams |  |
| WifiSSIDScanAction | `wifi_scan` | implemented | variableName, isLocalVar, dictionaryKeys, groupBy |  |

### Files, data & computation — 57 items (52 implemented / 5 partial / 0 missing)

Runtime pattern: pure computation or scoped-storage file IO; result written to variable/dictionary keys; magic-text expanded before use.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| ActionBlockAction | `run_block` | implemented | — (no params) |  |
| AddCalendarEntryAction | `calendar_add` | implemented | m_title, m_detail, m_calendarId, m_durationValue, m_fixedTime, m_relativeMinutes, m_relativeHours, m_relativeDays, m_relativeTimeVariableName, m_timeUnitForVariable, m_useVariableTimeInFuture, varDictionaryKeys, m_fixedMonths, m_fixedDays, m_fixedHour, m_fixedMinute, m_fixedHourText, m_fixedMinuteText, m_allDayEvent, m_availability, enableNotification, notificationMinutesBefore, m_useFixedDate, m_fixedDay, m_fixed… |  |
| ArrayManipulationAction | `var_op` | implemented | inputArrayVarName, inputArrayKeys, outputArrayVarName, outputArrayKeys, startIndex, endIndex, startIndexVarName, endIndexVarName, stringFilterText, stringFilterIgnoreCase, stringFilterRegex, numericalExpressionFilterText |  |
| BreakFromLoopAction | `break_loop` | implemented | — (no params) |  |
| CancelActiveMacroAction | `cancel_active_macro` | partial | m_GUID, m_macroName, getByName, excludeCurrentInstance |  |
| ClearDictionaryArrayEntryAction | `var_op` | implemented | variableName, dictionaryKeys, clearOption, isAllEntries |  |
| ClearLogAction | `clear_log` | implemented | m_userLog, userLogChannel, systemLogMode, systemLogMacroName |  |
| ClearVariablesAction | `clear_variables` | implemented | selectionMode, variableNames, pattern, useRegex, patternScope |  |
| ClipboardAction | `clipboard` | implemented | m_clipboardText |  |
| ContinueLoopAction | `continue_loop` | implemented | — (no params) |  |
| CreateChartAction | `create_chart` | implemented | variableName, dictionaryKeys, lineMode, chartTitle, xAxisLabel, yAxisLabel, backgroundColor, foregroundColor, linePointColor, useCustomBarColors, customBarColors, startYAxisAtZero, startXAxisAtZero, xAxisLabelRotation, useFixedYAxisRange, minYAxisValue, maxYAxisValue, blockNextActions |  |
| DeleteVariableAction | `delete_var` | implemented | selectionMode, variableName, varDictionaryKeys, selectedVariableNames, pattern, useRegex, patternScope |  |
| ElseAction | `else` | implemented | — (no params) |  |
| ElseIfConditionAction | `else` | implemented | m_constraintList, m_isOrCondition, dontLogIfConditionIsFalse |  |
| ElseIfConfirmedThenAction | `else_if_confirmed` | implemented | title, text, positiveText, negativeText, quitOnBackPressed, cancelAfterTimeout, timeoutSeconds, htmlFormat, useCustomColors, textColor, bgColor, textColorVariable, bgColorVariable, dialogWidthPercent, dialogWidthVariable, dialogPosition |  |
| EncryptDecryptTextAction | `encrypt_text` | implemented | option, sourceText, password, outputVariableName, dictionaryKeys, successVariableName, successDictionaryKeys |  |
| EndIfAction | `endif` | implemented | — (no params) |  |
| EndLoopAction | `end_loop` | implemented | — (no params) |  |
| ExportMacrosAction | `export_macros` | implemented | m_fileName, m_filePath, m_pathUri, m_displayPath, useAllFilesAccess, allFilesPath, encryptOutput, encryptionPassword, variableName, dictionaryKeys |  |
| FileOperationAllFilesAction | `file_copy` | implemented | option, filePattern, folderPattern, fileExtensions, singleFileMode, fromPath, toPath, conflictMode, conflictRenamePrefix, folderName, listFilesVariableName, listFilesDictionaryKeys, listFilesOutputType, listFilesArrayVariableName, listFilesArrayDictionaryKeys, listFilesSortBy, listFilesSortAscending, waitToComplete |  |
| ForceLocationUpdateAction | `force_location` | implemented | timeoutSeconds, blockNextAction, booleanVariableName, booleanVarDictionaryKeys, dictionaryVariableName, dictionaryVarDictionaryKeys |  |
| GenerateQRCodeAction | `qr_generate` | implemented | qrText, displayMode, fullScreenMode, themeMode, filename, pathUri, pathName |  |
| GetCalendarEventsAction | `get_calendar` | implemented | calendarId, calendarName, startOffsetValue, startOffsetUnit, durationValue, durationUnit, outputDictionaryVarName, outputDictionaryKeys |  |
| IfConditionAction | `if` | implemented | dontLogIfConditionIsFalse, childrenCollapsed |  |
| IfConfirmedThenAction | `if_confirmed` | implemented | title, text, positiveText, negativeText, quitOnBackPressed, cancelAfterTimeout, timeoutSeconds, childrenCollapsed, dontLogIfConditionIsFalse, htmlFormat, useCustomColors, textColor, bgColor, textColorVariable, bgColorVariable, dialogWidthPercent, dialogWidthVariable, dialogPosition |  |
| ImportMacrosAction | `import_macros` | implemented | fileName, pathUri, displayPath, filePath, useAllFilesAccess, allFilesPath, fileIsEncrypted, encryptionPassword |  |
| IterateDictionaryAction | `loop` | implemented | variableName, dictionaryKeys, isArray, varAsMagicText, childrenCollapsed |  |
| JavaAction | `java_code` | partial | scriptText, blockNextAction, responseVariableName, responseVarDictionaryKeys, consoleVariableName, consoleVarDictionaryKeys, runInBackgroundThread |  |
| JavaScriptAction | `javascript` | implemented | scriptText, stringVariableName, stringVarDictionaryKeys, consoleVariableName, consoleVarDictionaryKeys, javascriptEngine |  |
| JsonOutputAction | `json_output` | implemented | stringVarName, stringDictionaryKeys, dictionaryVarName, dictionaryKeys |  |
| JsonParseAction | `json_parse` | implemented | stringVarName, stringDictionaryKeys, dictionaryVarName, dictionaryKeys, parseColors | root/Shizuku/ADB |
| LogAction | `log_action` | implemented | m_logText, logChannel, logLevel, logMacro, stringVarName, stringDictionaryKeys |  |
| LoopAction | `loop` | implemented | m_fixedOptionCount, m_fixedOptionVariable, fixedOptionDictionaryKeys, timedDurationValue, timedTimeUnit, timedVariable, timedDictionaryKeys, dontLogIfConditionIsFalse, childrenCollapsed |  |
| PlaySoundAction | `play_sound` | implemented | m_filePath, isRingtone, m_fileUri, m_fileDisplayName, waitToFinish, specifyAudioStream, staticFilename, dynamicFilename, dynamicPathUri, dynamicPathName, useAllFilesAccess, allFilesPath, allFilesFilename |  |
| ReadFileAction | `file_read` | implemented | variableName, dictionaryKeys, staticFilepath, staticPathUri, filename, pathUri, pathName, staticFilename, useAllFilesAccess, allFilesAccessPath |  |
| ReadQRCodeAction | `read_qr` | partial | variableName, isLocalVar, dictionaryKeys, fileDisplayName, dynamicPathUri, pathName, useAllFilesAccess, allFilesAccessPath, flashOption |  |
| ReadSoundLevelAction | `sound_level` | implemented | audioSourceOption, captureLengthText, maxVariableName, maxDictionaryKeys, averageVariableName, averageDictionaryKeys, minVariableName, minDictionaryKeys |  |
| RecordVideoAction | `record_video` | implemented | option, duration, timeUnit, recordUntilStopped, selectedCamera, blockNextAction, m_path, pathUri, pathName, customFilename, rotationOverride, useAllFilesAccess, allFilesPath |  |
| SendEmailAction | `email` | implemented | m_fromEmailAddress, m_emailAddress, m_subject, m_body, m_attachmentPaths, m_attachLog, m_attachUserLog, sendOption, useHtml, blockNextAction, userLogChannelsList, variable, varDictionaryKeys, useHtmlForLogs |  |
| SetLocationUpdateRateAction | `set_location_update_rate` | implemented | m_updateRateSeconds |  |
| SetVariableAction | `set_var` | partial | m_name, m_type, m_booleanValue, m_intValue, m_stringValue, m_decimalValue, isLocalVar, isLocal, excludeFromLog, m_name, m_type, m_booleanValue, isLocalVar, m_newIntValue, m_newBooleanValue, m_newStringValue, m_intValueIncrement, m_intValueDecrement, m_booleanInvert, m_intRandom, m_intRandomMin, m_intRandomMax, m_userPrompt, m_intExpression, m_expression, m_newDoubleValue, m_doubleRandomMin, m_doubleRandomMax, m_us… |  |
| SetVibrateAction | `vibrate` | implemented | m_option |  |
| SetVolumeAction | `volume` | implemented | m_streamVolumeArray, m_volume, m_forceVibrateOff, m_variables, varDictionaryKeys, setInForeground | accessibility |
| ShellScriptAction | `shell` | implemented | m_script, m_variableToSaveResponse, m_variableToSaveErrorResponse, m_nonRoot, blockNextAction, timeoutSeconds, useHelper, varDictionaryKeys, varErrorDictionaryKeys, useShizuku | root/Shizuku/ADB |
| ShowVolumePopupAction | `show_volume_popup` | implemented | audioStream |  |
| SpeakTextAction | `tts` | implemented | m_textToSay, m_pitch, m_speed, m_queue, m_specifyAudioStream, m_audioStream, m_waitToFinish, m_readNumbersIndividually, m_skipEmojis, dontDuckOtherAudio, m_locale, m_voiceName |  |
| StopWatchAction | `stopwatch` | implemented | m_option, m_stopwatchName |  |
| TakePictureAction | `take_photo` | implemented | m_useFrontCamera, m_showIcon, m_flashOption, m_path, newPath, pathUri, pathName, applyAutoFocus, useAllFilesAccess, allFilesPath, customFilename |  |
| TerminateRunningAction | `terminate_running` | partial | — (no params) |  |
| TextManipulationAction | `regex_replace` | implemented | m_option, type, params, m_text, variableName, varDictionaryKeys |  |
| UpdateClipboardAction | `clipboard` | implemented | — (no params) |  |
| UploadPhotoAction | `upload_file` | implemented | m_option, m_email, emailSubject, emailBody, emailFrom, useSmtpEmail, useHtml |  |
| VibrateAction | `vibrate` | implemented | — (no params) |  |
| VoiceInputAction | `voice_input` | implemented | variableName, dictionaryKeys, language, backgroundMode, preferOffline, muteBeep, maxListenSeconds |  |
| VoiceSearchAction | `voice_search` | implemented | — (no params) |  |
| VolumeIncrementDecrementAction | `volume_increment` | implemented | m_volumeUp, showVolumePanel |  |
| WriteToFileAction | `file_write` | implemented | m_logText, m_filename, m_append, m_prepend, overwrite, m_path, m_pathUri, m_pathName, useAllFilesAccess, allFilesPath |  |

### Notifications, dialogs & overlay UI — 52 items (43 implemented / 9 partial / 0 missing)

Runtime pattern: notification-listener/accessibility/overlay window; user interaction returns result variable or fires follow-up macro/block.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| AmbientDisplayAction | `ambient_display_set` | implemented | m_option | root/Shizuku/ADB |
| AnimationOverlayAction | `animation_overlay` | implemented | — (no params) |  |
| BlockTouchesAction | `block_touches` | implemented | option, xPosition, yPosition, width, height, useAccessibilityService, showBlockedArea, bgColor, removeWhenMacroStops, autoRemoveSeconds |  |
| BubbleNotificationAction | `notification` | implemented | m_notificationText, m_notificationSubject, autoExpand, dimBackground, blockNextAction, m_backgroundColor, m_textColor, iconType, iconText, m_imageResourceName, m_imageResourceId, m_iconBgColor, disableHtml |  |
| CaptureNextClickXYAction | `capture_next_tap` | implemented | variableName, dictionaryKeys, passThroughClick |  |
| CheckImageOnScreenAction | `check_image_screen` | partial | — (no params) |  |
| CheckPixelColorAction | `check_pixel_color` | partial | xLocation, yLocation, xVarName, yVarName, dictionaryOutVarName, dictionaryOutVarKeys, usePercentForLocation, booleanResultVarName, booleanResultVarKeys |  |
| CheckTextInScreenshotAction | `check_text_screenshot` | partial | textToCheck, booleanVariableName, booleanDictionaryKeys, locationVariableName, locationDictionaryKeys, enableRegex, matchOption, ignoreCase, charsetOption, screenArea |  |
| CheckTextOnScreenAction | `check_text_screen` | implemented | textToCheck, booleanVariableName, booleanDictionaryKeys, viewIdStringVariableName, viewIdStringDictionaryKeys, locationVariableName, locationDictionaryKeys, enableRegex, matchOption, includeOverlays, ignoreCase, ignoreHiddenText, forceScreenRefresh, screenArea |  |
| ClearNotificationsAction | `notification_clear` | implemented | m_option, m_packageNameList, m_applicationNameList, m_matchOption, m_matchText, m_excludes, m_ageInSeconds, m_clearPersistent, enableRegex, ignoreCase, titleContent, messageContent, separateTitleAndMessage, matchOptionTitle, matchOptionMessage, clearAllMatchingId, matchById, notificationIdText |  |
| ConfigureWidgetButtonAction | `configure_widget_button` | implemented | m_triggerGUID, m_macroId, m_widgetLabel, m_imageResourceName, m_imagePackageName, m_imageUri, m_faded, m_iconText, tintColor, iconTintEnabled |  |
| CustomSceneAction | `scene_dialog` | partial | sharedSceneGuid, sharedSceneName, sceneVariableBindings |  |
| DisplayDensityAction | `display_density_set` | implemented | scalePercent, variable, varDictionaryKeys | root/Shizuku/ADB |
| ExpandCollapseStatusBarAction | `global_action` | implemented | m_option |  |
| FloatingButtonConfigureAction | `floating_button` | implemented | enableOption, triggerGuid, macroGuid, macroName, identifier, iconBgColor, alpha, size, transparentBackground, updateLocation, xLocation, yLocation, padding, imageResourceId, imageResourceName, imagePackageName, imageUri, usePercentForLocation, useScreenCoordinates, preventRemoveByDrag, xVarName, yVarName, iconType, iconText, iconTextColor, iconTintEnabled, iconTintColor, fixedLocation, isInitialised, drawOverSyste… |  |
| FloatingTextAction | `floating_text` | partial | — (no params) |  |
| FontScaleAction | `font_scale_set` | implemented | scalePercent, variable, varDictionaryKeys |  |
| ForceScreenRotationAction | `force_rotation` | implemented | — (no params) |  |
| GetNotificationsAction | `get_notifications` | implemented | outputVarName, outputDictionaryKeys, allApps, packageNameList, applicationNameList, excludeApps, includeOngoing, includeGroupSummaries, saveIcons, keyFormat |  |
| GetTextByViewIdAction | `read_screen` | implemented | viewId, stringVariableName, stringDictionaryKeys, booleanVariableName, booleanDictionaryKeys, locationVariableName, locationDictionaryKeys, enableRegex, includeOverlays, ignoreCase, forceScreenRefresh |  |
| GetUiLayoutAction | `read_screen` | implemented | variableName, isLocalVar, dictionaryKeys, includeOverlays, forceScreenRefresh | accessibility, root/Shizuku/ADB, overlay |
| HeadsUpNotificationsAction | `heads_up_notifications` | implemented | option |  |
| HideSceneAction | `scene_show` | implemented | sceneNameToMatch, enableRegex, matchOption, ignoreCase |  |
| InvertColoursAction | `invert_colors_set` | implemented | m_option |  |
| LaunchHomeScreenAction | `global_action` | implemented | useAccessibilityService |  |
| NotificationAction | `notification` | partial | — (no params) |  |
| NotificationInteractionAction | `notification_click` | implemented | actionsOption, actionText, packageName, applicationName, matchAppByText, appText, matchText, matchOption, enableRegex, ignoreCase, excludesApps, useNotificationTrigger, titleContent, messageContent, separateTitleAndMessage, matchOptionTitle, matchOptionMessage, matchById, notificationIdText |  |
| NotificationReplyAction | `notification_reply` | implemented | applicationName, packageName, replyText, useNotificationTrigger, matchOption, matchText, separateTitleAndMessage, matchOptionTitle, titleContent, matchOptionMessage, messageContent, enableRegex, ignoreCase |  |
| OCRAction | `ocr_image` | partial | variableName, isLocalVar, dictionaryKeys, charsetOption, fileDisplayName, dynamicPathUri, pathName, flashOption |  |
| OpenFileAction | `send_intent` | implemented | m_packageName, m_className, m_appName, m_fileUri, m_fileDisplayName, dynamicPathUri, pathName, useStaticFilename, useUri, localFileUri, useAllFilesAccess, allFilesAccessPath, mimeTypeOverride, useSystemDefaultApp |  |
| OpenLastPhotoAction | `open_last_photo` | implemented | packageName, appName |  |
| OpenWebPageAction | `open_url` | implemented | m_urlToOpen, m_httpGet, m_variableToSaveResponse, m_variableSuccessResponse, m_disableUrlEncode, blockNextAction, allowAnyCertificate, allowLinkOpenedTriggers |  |
| PressBackAction | `global_action` | implemented | — (no params) | accessibility, root/Shizuku/ADB |
| ReadScreenContentsAction | `read_screen` | implemented | variableName, isLocalVar, dictionaryKeys, includeOverlays, includeWithoutText, forceScreenRefresh, includeScreenLocation |  |
| ReadScreenshotContentsAction | `screenshot_ocr` | implemented | variableName, isLocalVar, dictionaryKeys, charsetOption, includeScreenLocation |  |
| RefreshWidgetAction | `widget_refresh` | implemented | definitionId, widgetName |  |
| ReplaceSelectedTextAction | `replace_selected_text` | implemented | text |  |
| RestoreNotificationsAction | `restore_notifications` | partial | m_option, m_packageNameList, m_applicationNameList, m_excludes |  |
| SendIntentAction | `send_intent` | implemented | m_action, m_packageName, m_className, m_data, m_mimeType, m_category, customCategoryValue, useCustomCategory, m_extra1Name, m_extra1Value, m_extra2Name, m_extra2Value, m_extra2Type, m_extra3Name, m_extra3Value, m_extra3Type, m_extra4Name, m_extra4Value, m_extra4Type, m_extra5Name, m_extra5Value, m_extra5Type, m_extra6Name, m_extra6Value, m_extra6Type, additionalExtras, m_flags |  |
| SetBrightnessAction | `brightness` | implemented | setAutoBrightness, autoBrightnessOn, setBrightnessValue, m_brightnessPercent, m_brightness, m_variable, varDictionaryKeys, m_forcePieMode, forceValueEnabled, forceValue, migrated |  |
| SetLanguageAction | `set_language` | implemented | m_locale |  |
| SetNotificationBarIconAction | `set_notification_icon` | implemented | buttonNumber, imageId, imageName, imagePackageName, imageUri, buttonId |  |
| SetNotificationSoundAction | `set_notification_sound` | implemented | m_ringtoneName, m_ringtoneUri |  |
| SetQuickSettingsStateAction | `tile_state` | implemented | m_tileOption, m_toggleOption, label, iconRes, iconResName, setToggleState, setLabel, setImage, setSubtitle, subtitle, imagePackageName, iconFromUrl, iconUrl |  |
| SetRingtoneAction | `set_ringtone` | implemented | m_ringtoneName, m_ringtoneUri |  |
| SetScreenTimeoutAction | `screen_timeout` | implemented | m_timeoutDelay, m_timeoutDelayString, m_customValueDelay, m_variableName, varDictionaryKeys, m_valueType, m_timeUnit |  |
| SetWallpaperAction | `set_wallpaper` | implemented | m_option, m_wallpaperUriString, m_imageName, fileDisplayName, useDynamicFileName, useUri, localFileUri, dynamicPathUri, optimiseImage, centerCrop, m_liveWallpaperPackage, m_liveWallpaperClassName, m_liveWallpaperName, pathName |  |
| ShareLocationAction | `share_location` | implemented | m_outputChannel, m_simId, m_smsNumber, m_email, m_calendarId, calendarName, m_variable, m_oldVariableFormat, emailSubject, emailBody, emailFrom, useSmtpEmail, dictionaryKeys |  |
| ShareTextAction | `share_text` | implemented | textToShare, m_packageName, m_className, m_appName |  |
| TakeScreenshotAction | `screenshot` | implemented | m_option, m_email, emailSubject, emailBody, emailFrom, useSmtpEmail, saveToJpeg, screenshotFormat, uiOption, useCustomSaveLocation, customAllFilesPath, useCustomFilename, customFilename | accessibility |
| ToastAction | `toast` | implemented | m_messageText, m_backgroundColor, m_imageResourceName, m_imagePackageName, m_imageUri, m_imageName, m_displayIcon, m_tintIcon, m_duration, m_position, m_horizontalPosition, m_textColor, useTextOnly, textAlignment, textAlignmentRelative, cancelPrevious, cancelPreviousThisMacroOnly, maintainSpaces, disableHtml |  |
| UIInteractionAction | `ui_click` | partial | — (no params) |  |

### Other / misc — 2 items (2 implemented / 0 partial / 0 missing)

Runtime pattern: engine/service dispatch; see config fields.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| ConfirmNextAction | `confirm_next` | implemented | m_title, m_message, positiveText, negativeText, cancelAfterTimeout, timeoutSeconds, htmlFormat, useCustomColors, textColor, bgColor, textColorVariable, bgColorVariable, dialogWidthPercent, dialogWidthVariable, dialogPosition |  |
| InputKeyEventAction | `key_event` | implemented | keyCode, keyPressOption, keyCodeVarName, keyCodeDictionaryKeys, modifierMask | accessibility |

### Phone, SMS & contacts — 25 items (24 implemented / 1 partial / 0 missing)

Runtime pattern: telephony/SMS receivers + phone-state listener; SIM/subscription filtering; contact lookup for names.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| AnswerCallAction | `answer_call` | implemented | — (no params) |  |
| AuthenticateUserAction | `biometric_auth` | implemented | title, subtitle, variableName, dictionaryKeys, preventPasswordPin |  |
| ClearCallLogAction | `clear_call_log` | implemented | m_specificContact, m_contact, m_nonContact, m_type, phoneNumber, usePhoneNumber, useRegex |  |
| ClearDialogAction | `clear_dialog` | implemented | — (no params) |  |
| ConfirmDialogAction | `dialog` | implemented | — (no params) |  |
| ContactViaAppAction | `contact_via_app` | implemented | mimeType, contact, appPackage, appName, id |  |
| ForwardSMSAction | `forward_sms` | implemented | m_contact, m_simId |  |
| GetContactsAction | `contacts_lookup` | implemented | dictionaryVarName, dictionaryKeys, makeVariableSecure |  |
| HomeAssistantCallAction | `home_assistant` | implemented | connectionId, connectionName, service, entityIds, data, saveVarName, dictionaryKeys |  |
| MakeCallAction | `make_call` | implemented | m_number, slotId |  |
| MessageDialogAction | `dialog` | implemented | m_notificationSubject, m_notificationText, blockNextAction, preventBackButtonClosing, maintainSpaces, disableLinkDetection, useCustomLinkColor, linkColor, disableHtml, m_backgroundColor, m_textColor, m_ringtoneIndex, m_ringtoneName, m_imageResourceName, m_imageResourceId, m_overwriteExisting, hasSetColors, dialogWidthPercent, dialogWidthVariable, dialogPosition |  |
| MuteMicrophoneAction | `mute_mic` | implemented | m_state |  |
| MutexAction | `mutex_lock` | implemented | mutexName, waitIfBusy, timeoutEnabled, timeoutSeconds, useVariableTimeout, timeoutVariableName, timeoutVariableDictionaryKeys, variableTimeoutUnit, stopOnTimeout, booleanVariableName, booleanVarDictionaryKeys, maxHoldSeconds, childrenCollapsed |  |
| MutexEndAction | `mutex_unlock` | implemented | — (no params) |  |
| OpenCallLogAction | `open_call_log` | implemented | — (no params) |  |
| OptionDialogAction | `dialog` | implemented | — (no params) |  |
| OverlayDialogAction | `scene_dialog` | implemented | m_notificationSubject, m_notificationText, m_backgroundColor, m_textColor, m_imageResourceName, m_imageResourceId, m_ringtoneIndex, m_ringtoneName, m_overwriteExisting, notificatonId, notificationActionButtons, yPosition, dimBackground, disableHtml, showAsOverlayOption, overlayOptionBooleanVariableName, overlayOptionBooleanDictionaryKeys, displayOverStatusBar, preventRemovalByBin |  |
| PinUnlockAction | `pin_unlock` | partial | pinNumber, swipeUpDelay, digitClickDelay | accessibility |
| RecordMicrophoneAction | `record_audio` | implemented | m_secondsToRecordFor, m_recordTimeString, useCustomTime, useVariableTime, variableTimeUnit, timeVariableName, blockNextAction, m_recordingFormat, m_path, customFilename, pathUri, pathName, audioBitRate, audioSamplingRate, useAllFilesAccess, allFilesPath |  |
| RejectCallAction | `reject_call` | implemented | — (no params) |  |
| SelectionDialogAction | `dialog` | implemented | message, textColor, bgColor, dictionaryVarName, dictionaryKeys, saveIndexVariable, saveValueVariable, saveKeyVariable, preventBackButtonClose, continueMacroOnBackPress, showDictionaryKeys, customEntries, defaultButtonIndex, defaultTimeOutSecs, hasDefault, defaultKey, defaultIndexVariable, dialogWidthPercent, dialogWidthVariable, dialogPosition, htmlFormat, textColorVariable, bgColorVariable |  |
| SendSMSAction | `send_sms` | implemented | m_messageContent, m_number, m_addToMessageLog, m_prePopulate, m_simId |  |
| SetKeyguardAction | `lock_screen` | implemented | m_keyguardOn |  |
| SpeakerPhoneAction | `speakerphone` | implemented | m_state |  |
| WhatsAppAction | `contact_via_app` | implemented | number, messageText, prepopulateOnly, exitAppAfter, isBusiness, sendButtonPressDelayMs |  |

### Time & scheduling — 5 items (5 implemented / 0 partial / 0 missing)

Runtime pattern: alarm/poll scheduler; exact-alarm + doze handling; day/time filters evaluated at fire time.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| DayDreamAction | `daydream_start` | implemented | — (no params) |  |
| PauseAction | `wait` | implemented | m_delayInSeconds, m_delayInMilliSeconds, m_useAlarm, m_variable, unitForVariables, varDictionaryKeys |  |
| SayTimeAction | `say_time` | implemented | m_12Hour |  |
| SetAlarmClockAction | `set_alarm` | implemented | m_option, m_hour, m_minute, m_label, m_oneOff, m_daysOfWeek, m_relative, m_delayInMinutes, m_delayInHours, m_variable, varDictionaryKeys, m_dayOption |  |
| WaitUntilTriggerAction | `wait_until` | implemented | triggersToWaitFor, timeoutSeconds, timeoutEnabled, continueOnTimeout, booleanVariableName, booleanVarDictionaryKeys, useVariableTimeout, variableTimeoutUnit, timeoutVariableName, timeoutVariableDictionaryKeys, useAlarm |  |

## 3. Constraints (92)

### Apps & system state — 31 items (28 implemented / 3 partial / 0 missing)

Runtime pattern: usage-stats/accessibility/package broadcasts, sensor listeners, or internal engine events; foreground-app polling where no callback exists.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| AccessibilityServiceStateConstraint | `accessibility_on` | implemented | option, idList, nameList |  |
| ActionBlockInvocationMethodConstraint | `invocation_is` | implemented | option, notInvokedBy |  |
| ActiveApplicationConstraint | `foreground_app` | implemented | m_active, m_foreground, m_packageName, m_applicationName, m_packageNameList, m_applicationNameList, usePackageNameOption, customPackageName, mechanismOption |  |
| AndroidAutoConstraint | `android_auto_connected` | partial | option |  |
| AppEnabledConstraint | `app_enabled` | implemented | packageName, appName, option |  |
| ApplicationInstalledConstraint | `app_installed` | implemented | packageName |  |
| AutoRotateConstraint | `auto_rotate` | implemented | m_enabled |  |
| CameraCircleShowingConstraint | `overlay_showing` | implemented | option |  |
| CameraInUseConstraint | `camera_in_use` | implemented | — (no params) |  |
| CategoryEnabledConstraint | `category_enabled` | implemented | option, categoryName |  |
| DarkThemeConstraint | `dark_theme` | implemented | option |  |
| DeviceOrientationConstraint | `device_orientation_is` | implemented | m_portrait |  |
| EdgeLightShowingConstraint | `overlay_showing` | implemented | option |  |
| FoldAngleConstraint | `fold_angle_is` | implemented | option |  |
| HomeAssistantStateConstraint | `home_assistant_state_is` | implemented | connectionId, connectionName, entityId, attribute, comparison, value |  |
| InvocationMethodConstraint | `invocation_is` | implemented | option, notInvokedBy |  |
| KeyboardShowingConstraint | `keyboard_showing` | partial | option |  |
| LauncherIsInForegroundConstraint | `launcher_foreground` | implemented | m_inForeground |  |
| LightLevelConstraint | `light_level` | implemented | m_option, m_lightLevel, m_lightLevelFloat, variableName, varDictionaryKeys |  |
| MacroDroidVariableConstraint | `var_compare` | implemented | m_booleanValue, m_intValue, m_intGreaterThan, m_intLessThan, m_intNotEqual, m_intCompareVariable, m_expression, m_doubleValue, m_stringValue, m_stringComparisonType, m_stringEqual, enableRegex, checkCase, dictionaryType |  |
| ModeConstraint | `mode_active` | implemented | m_mode, m_modeSelected, m_variableName |  |
| MusicActiveConstraint | `music_active` | implemented | m_musicActive, selectedAppsOnly, packageNameList, applicationNameList |  |
| PriorityModeConstraint | `dnd_on` | implemented | m_selectedIndex, m_inMode |  |
| ProximitySensorConstraint | `proximity_state` | implemented | m_near |  |
| SensorValueConstraint | `sensor_value` | implemented | sensorType, sensorName, componentIndex, comparisonOption, comparisonValue, comparisonValueMax |  |
| SystemSettingConstraint | `system_setting` | implemented | valueType, tableOption, settingString, valueString, regexEnabled |  |
| TorchConstraint | `torch_on` | implemented | option |  |
| TriggerEnabledConstraint | `trigger_enabled` | implemented | option, triggerGuid, macroGuid, macroName, triggerName |  |
| TriggerThatInvokedConstraint | `invocation_is` | implemented | m_siGuidThatInvoked, m_triggerName, m_not |  |
| WearOsWatchConstraint | `wear_connected` | partial | option, batteryLevel | Wear companion |
| WorkProfileConstraint | `work_profile_on` | implemented | m_enabled |  |

### Battery & power — 5 items (5 implemented / 0 partial / 0 missing)

Runtime pattern: battery/power broadcasts or PowerManager snapshot; threshold crossing with hysteresis/cooldown.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| BatteryLevelConstraint | `battery_gte` | implemented | m_greaterThan, m_equals, m_batteryLevel, variableName, varDictionaryKeys |  |
| BatterySaverStateConstraint | `battery_saver` | implemented | m_option |  |
| BatteryTemperatureConstraint | `battery_temp_gte` | implemented | greaterThan, equals, temperature, variableName, varDictionaryKeys |  |
| ExternalPowerConstraint | `charging` | implemented | m_externalPower, m_powerConnectedOptions |  |
| ScreenOnOffConstraint | `screen_on` | implemented | m_screenOn |  |

### Connectivity & network — 21 items (19 implemented / 2 partial / 0 missing)

Runtime pattern: connectivity/telephony callbacks or polling; state-change edge detection; some toggles privileged.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| AirplaneModeConstraint | `airplane_mode` | implemented | m_enabled |  |
| AutoSyncConstraint | `auto_sync_on` | implemented | m_enabled |  |
| BluetoothConstraint | `bt_connected` | implemented | m_deviceNameList, m_deviceAddressList, m_deviceAliasList, m_excludeDevices, customDeviceNames, m_deviceName, m_anyDevice, m_deviceAlias |  |
| CellTowerConstraint | `cell_tower_match` | implemented | m_inRange, m_cellGroupName, m_cellIds |  |
| DataOnOffConstraint | `mobile_data` | implemented | m_dataOn |  |
| DataUsedConstraint | `data_used_amount` | implemented | networkType, comparator, thresholdAmount, thresholdUnit, useVariableThreshold, thresholdVariableName, thresholdVariableDictionaryKeys, variableThresholdUnit, periodKind, rollingAmount, rollingUnitMinutes, calendarScope, billingDay |  |
| GPSEnabledConstraint | `gps_on` | implemented | m_enabled |  |
| IpAddressConstraint | `ip_match` | implemented | ipAddress, matches |  |
| IsAdbHackedConstraint | `adb_hacked` | implemented | isAdbHacked, adbOptionStates |  |
| IsRoamingConstraint | `roaming` | implemented | m_isRoaming |  |
| IsRootedConstraint | `is_rooted` | implemented | m_rooted |  |
| LocationModeConstraint | `system_setting` | implemented | m_options, hasNewConfig |  |
| MqttTopicValueConstraint | `mqtt_topic_value_is` | implemented | connectionId, connectionName, option, topic, matchType, matchValue, jsonPath, jsonComparison, ignoreCase |  |
| NFCStateConstraint | `nfc_on` | implemented | m_enabled |  |
| RoamingOnOffConstraint | `roaming_setting` | implemented | m_roamingOn |  |
| ShizukuStateConstraint | `shizuku_state` | implemented | option |  |
| SignalOnOffConstraint | `signal_level` | implemented | m_option, subscriptionId |  |
| USBTetheringConstraint | `usb_tethering_on` | partial | option |  |
| VpnConstraint | `vpn_active` | implemented | option |  |
| WifiConstraint | `wifi_connected` | implemented | m_SSID, m_SSIDList, customAddedSSIDs |  |
| WifiHotSpotConstraint | `hotspot_on` | partial | m_enabled, m_connectedCount, m_comparisonValue, m_checkConnections |  |

### Files, data & computation — 9 items (7 implemented / 2 partial / 0 missing)

Runtime pattern: pure computation or scoped-storage file IO; result written to variable/dictionary keys; magic-text expanded before use.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| CalendarConstraint | `calendar_busy` | implemented | m_entrySet, m_calendarId, m_calendarName, calendarAccount, m_titleText, m_detailText, m_availability, m_ignoreAllDay, enableRegex, ignoreCase, m_advanceTimeSeconds, m_checkInAdvance, m_negativeAdvanceCheck |  |
| ClipboardConstraint | `clipboard_match` | partial | text, enableRegex, ignoreCase |  |
| CompareValueConstraint | `var_compare` | implemented | type, value1, value2, enableRegex, ignoreCase |  |
| GeofenceConstraint | `geofence_state` | implemented | option, geofenceId, geofenceName, allowUnknown, updateRateText, updateRateMinutes |  |
| LogicConstraint | `logic` | implemented | m_option, m_childConstraints |  |
| SpeakingTextConstraint | `speaking` | partial | option |  |
| StopWatchConstraint | `stopwatch_state` | implemented | m_stopwatchName, m_timePeriodSeconds, m_greaterThan, m_variableName, varDictionaryKeys, allowRunning, allowPaused, allowStopped, checkValue |  |
| VolumeConstraint | `ringer_mode_is` | implemented | m_option |  |
| VolumeLevelConstraint | `volume_gte` | implemented | m_streamIndexArray, m_volume, m_comparison |  |

### Notifications, dialogs & overlay UI — 8 items (3 implemented / 5 partial / 0 missing)

Runtime pattern: notification-listener/accessibility/overlay window; user interaction returns result variable or fires follow-up macro/block.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| AmbientDisplayStateConstraint | `ambient_display_on` | partial | option, settingOption |  |
| BrightnessConstraint | `brightness_gte` | implemented | m_greaterThan, m_equals, m_isAutoBrightness, m_brightness, m_forcePieMode |  |
| CustomSceneConstraint | `overlay_showing` | partial | identifier, isShowing |  |
| DrawerStateConstraint | `overlay_showing` | partial | option, drawerType, customDrawerId, customDrawerName |  |
| FloatingButtonConstraint | `floating_button_showing` | partial | identifier, isShowing |  |
| FloatingTextConstraint | `floating_text_showing` | partial | identifier, isShowing |  |
| NotificationPresentConstraint | `notification_present` | implemented | m_option, m_textContent, m_packageNameList, m_applicationNameList, m_exactMatch, m_excludes, enableRegex, m_excludesApps, ignoreOngoing, ignoreCase, titleContent, messageContent, separateTitleAndMessage, matchOptionTitle, matchOptionMessage |  |
| NotificationVolumeConstraint | `notification_volume` | implemented | m_option |  |

### Other / misc — 6 items (6 implemented / 0 partial / 0 missing)

Runtime pattern: engine/service dispatch; see config fields.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| FaceUpDownConstraint | `device_orientation_is` | implemented | — (no params) |  |
| HeadphonesConnectionConstraint | `headphones_connected` | implemented | m_connected |  |
| MacroEnabledConstraint | `macro_enabled` | implemented | m_enabled, m_macroIds, m_macroNames, textToMatch |  |
| MacroRunningConstraint | `macro_running` | implemented | option, macroId, macroName, textToMatch |  |
| QuickTileStateConstraint | `tile_state_is` | implemented | tileOption, toggledState |  |
| UsbDeviceConnectedConstraint | `usb_device_connected` | implemented | option |  |

### Phone, SMS & contacts — 5 items (5 implemented / 0 partial / 0 missing)

Runtime pattern: telephony/SMS receivers + phone-state listener; SIM/subscription filtering; contact lookup for names.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| DeviceLockedConstraint | `device_locked` | implemented | m_locked |  |
| InCallConstraint | `in_call` | implemented | m_inCall |  |
| MicrophoneRecordingConstraint | `mic_in_use` | implemented | — (no params) |  |
| PhoneRingingConstraint | `in_call` | implemented | m_ringing |  |
| SpeakerPhoneConstraint | `speakerphone_on` | implemented | m_enabled |  |

### Time & scheduling — 7 items (7 implemented / 0 partial / 0 missing)

Runtime pattern: alarm/poll scheduler; exact-alarm + doze handling; day/time filters evaluated at fire time.

| Item | MDAuto ID | Status | Config fields (reference param names) | Access / runtime note |
|---|---|---|---|---|
| DayOfMonthConstraint | `day_of_month` | implemented | m_daysOfMonth |  |
| DayOfWeekConstraint | `day_of_week` | implemented | m_daysOfWeek |  |
| LastRunTimeConstraint | `last_run_age` | implemented | m_invoked, m_timePeriodSeconds, m_macroIds, m_macroNames, checkThisMacro, textToMatch, useVariableTimePeriod, timePeriodVariableName, timePeriodVariableDictionaryKeys |  |
| MonthOfYearConstraint | `month` | implemented | m_months |  |
| SunsetSunriseConstraint | `daytime` | implemented | option | location permission |
| TimeOfDayConstraint | `time_range` | implemented | m_startHour, m_startMinute, m_endHour, m_endMinute |  |
| TimeSinceBootConstraint | `time_since_boot_gte` | implemented | m_timePeriodSeconds, m_lessThan |  |

## 4. Variables and types

Reference pattern (schema `variable_types`): seven types — 0 Boolean, 1 Integer (long), 2 String, 3 Decimal (double), 4 Dictionary, 5 Array, 6 Color (ARGB int, hex/rgb()/rgba() input). A variable object carries name, type, the value field matching its type, local/global flag, optional secure flag; dictionary/array values are entry lists of `{key, typed value}` (string/integer/decimal/boolean/nested dictionary), arrays use numeric-string keys + an is-array flag. Locals are declared per macro; globals are shared and exported at wrapper top level; action-block variables add input/output support flags. Nested access everywhere uses a variable reference plus an ordered dictionary-key path (30 action types, 20+ trigger/constraint types expose `dictionaryKeys`/`varDictionaryKeys`-style fields — the single most common config pattern in the catalog).

MDAuto current (`Vars.java`, 968 lines): globals persisted as a flat name→string JSON map; dictionary = JSON-object string, array = JSON-array string, color = `#AARRGGBB`, boolean/integer/decimal detected by shape (`typeOf`), explicit `dict:`/`array:`/`color:` prefixes on set. Path syntax `user.name`, `items[2]`, `user.tags.length` works in names and magic text; set/remove by path; variable-change events fire the `variable_changed` trigger (root + changed-keys extras). **Gaps:** no true local-variable store (locals flattened to globals on import, renamed on conflict — collision and re-entrancy risk when the same macro/block runs concurrently); no secure-variable storage (imported as plain, noted); type is inferred from string shape, so a string that looks like JSON/number/boolean can be mis-typed, and integer-vs-decimal precision (long/double) is string-mediated; dictionary entry typing (typed nested values) collapses to JSON text. Depth fix for v11: typed variable objects with scope (local/global/block), secure flag backed by encrypted storage, and dictionary-key-path references as first-class config fields instead of path strings.

## 5. Magic text tokens

Reference pattern (schema magic-text reference, ~154 tokens): `{v=name}` global, `{lv=name}` local, `{v=dict}[key]` / `{v=arr}[0]` indexing; backslash escaping only activates for recognised tokens. System tokens cover time/date (incl. zero-padded and English day-name variants, epoch seconds/ms), next sunrise/sunset (time + timestamp, 0 if location unknown), device, battery (level/int/temp/power/voltage/current now+average/charging wattage/status/plug type/health/cycle count/charge-time-remaining), watch (battery/charging/on-wrist/steps/calories/distance/floors/activity/name), network (IP, SSID, Wi-Fi/cell signal, HTTP-server port), per-stream volumes, brightness/screen-timeout, last location, clipboard, foreground app name/package, macro meta (name, previous invoked macro, macro/enabled/block/global-variable counts). Trigger-specific tokens cover notification, SMS, data-SMS (text/hex/base64/number/name/port/size), call (number/name/SIM id+name), calendar, geofence, Bluetooth device name/alias, app, file, shared-file (first + all-files lists + count), opened-file, opened-link, webhook, floating-text id, macro-error, cell type/id new+previous, network transport new/previous/underlying, loop iterator/index/iteration, and scene repeating-container item/iter forms (incl. nested child paths, resolved without recursive parsing).

MDAuto current (`Vars.MAGIC_TOKENS`, 93 tokens): date/time (25), battery (7), device/app (10), network (9), location/sun (10), clipboard/random/uuid/color (7), macro/trigger context via extras (6: macro name/id, trigger type, loop index/count/item), system state (19). `{name}`, `{name.key}`, `{name[0]}`, `{v=name}`, `{lv=name}` all resolve; unknown `{names}` are left untouched (protects shell/JSON braces). **Gaps:** token-name parity — reference names like `{dayofmonth}`, `{am_pm}`, `{ssid}`, `{ip}`, `{fg_app_package}`, `{vol_music}`, `{next_sunrise_time}`, `{battery_current_now}`, `{watch_*}`, `{not_title}`, `{sms_message}`, `{call_number}`, `{webhook_query_params}`, `{iterator_value}`, `{scene_instance_id}` are not MDAuto token names, so imported macros using them render literally unless the importer rewrites them (IMPORT-NOTES: system tokens other than `{v=}`/`{lv=}` left as-is; dictionary indexing `{v=name[key]}` degrades). Trigger extras exist internally but under MDAuto names. v11 fix: alias table mapping every reference token name to MDAuto resolver/extras, populated trigger extras under both names, escaping parity, and scene/loop iterator tokens.

## 6. Action blocks, scenes, templates

**Action blocks — reference:** macro-like reusable units (`isActionBlock`, no triggers/constraints), local variables flagged input/output/working, invoked directly or from notification/dialog/floating-text/scene buttons via an action-block-data bundle (block id/name, input/output variable maps incl. dictionary-key maps, continue-without-waiting flag); exports bundle referenced blocks recursively in `exportedActionBlocks`, GUIDs remapped on import. **MDAuto:** `kind="block"` macros with comma-separated `blockInputs`/`blockOutputs`, `run_block` action, block library UI (v7), importer converts exported blocks to category `Action Blocks`. **Gaps:** inputs/outputs are name lists over flattened globals, not typed variable maps with dictionary-key targets; no continue-without-waiting/async semantics documented; invocation from notification/scene/floating buttons is via macro-running, not a uniform configured-action bundle; recursion/concurrency (mutex interaction) untested.

**Scenes — reference:** `CustomSceneAction` is by far the deepest config in the catalog (nested item tree: button/text/input/checkbox/switch/slider/spinner/list/image/icon/divider/progress/stopwatch/web-view/map/time/date pickers, vertical/horizontal/grid/table/tab layouts, repeating containers bound to dictionary/array variables with item/iter tokens, shared-scene GUID/name + variable bindings, display options incl. overlay instance-id for multiple independent copies `name:id`, live redraw when bound variables change, click handlers running macros/blocks/configured actions, close-on-press control); paired `HideSceneAction` (name/pattern/regex), `CustomSceneTrigger` (shown/dismissed, instance id token), `CustomSceneConstraint` (showing check). **MDAuto:** `scene_dialog`/`scene_show`/`hide_floating`-family actions + v9 scenes library/editor (single card: title/text/buttons, result variable, dim/width/position/style/auto-dismiss prefs, overlay preview, fires `scene_event`). **Gap (largest single-item depth gap):** no free-form multi-item layout builder, no input/slider/list/map/web-view items, no repeating containers, no live variable-bound redraw, no multi-instance overlay copies. Import of a reference scene degrades to text/buttons only.

**Templates — reference:** template store with account/subscriptions (commercial/cloud, intentionally out of scope) plus the export-wrapper format used for shared/AI-generated macros. **MDAuto:** 254 own templates (see §0), each a disabled-by-default macro copy with description/setup/needs/keywords (en/fa), placeholders to edit before enabling. **Gap:** no store/account/sync (deliberate), template macros inherit the same config-depth limits as the engine; no template versioning/update channel.

## 7. Macro data model and import

**Reference model (schema `json_structure`/`common_fields`):** macro = name, enabled, completed (required true), GUID, category, description, OR-constraints flag, exclude-log/logging-level, heading colour, favourite, localVariables, triggerList (≥1, OR logic; EmptyTrigger for manual-only), actionList (flat sequential; If/ElseIf/Else/EndIf and Loop/EndLoop/Break/Continue marker actions, action labels as goto targets, wait-until-trigger nesting trigger objects inside an action), constraintList (AND/OR), exportedActionBlocks. Every item = exact case-sensitive `m_classType`, `m_SIGUID`, own constraintList, OR flag, disabled flag, comment. Constraints attach at **three levels** (macro, trigger, action); conditional execution is If-action + constraints inside it; multi-trigger branching uses trigger-that-invoked constraint referencing trigger SIGUIDs. Export wrapper = `{macroExportVersion:1, macro, globalVariables, userIcons, aiFeedback}`; placeholder GUIDs remapped on import. Full-backup container structure is **not** in the decompile assets — extension/container/section keys/encryption unconfirmed without a real sample (SCAN-REPORT §8, still open).

**MDAuto model (`Macro.java`, 807 lines):** id (UUID), name, category string, **one** trigger + one triggerParam string, ordered actions (type/param/param2), macro-level constraints (type/param), enabled, kind macro/block, block inputs/outputs, lastRun/lastResult; JSON persistence with v1 migration. **Structural gaps vs reference:** single trigger per macro (extra OR triggers preserved as placeholder actions on import, not enforced); macro-level constraints only (per-trigger/per-action constraints preserved as placeholders, not enforced; macro OR becomes AND, stricter); no per-action disabled flag (disabled source actions become placeholders); no action labels/goto; no comments, description, heading colour, favourite, logging-level/exclude-log on the macro object (some exist as app prefs/UI state, not model fields); locals flattened (see §4).

**Importer (`Importer.java` 4,791 lines + generated `ImportMapping.java`):** sniffs single `.macro`, export wrapper, best-effort full backup (section-key candidates + one-level nesting scan), bare array, own format. 447/451 types map to real IDs, 445 hand-tuned field mappers, dynamic variant selection (on/off, click/paste/set-text, GET vs request, if/loop forms…), unsupported variants degrade to inert placeholders preserving original JSON with a report note instead of guessing; GUID remap with name fallback; variables converted across all 7 types incl. nested dictionaries/arrays/colour; conflict renaming never silently overwrites. **Import gaps:** zip containers not handled (JSON text only); full-backup shape unconfirmed (needs real sample — top open item); field names/enum codes beyond fixture-verified types are candidate lists/best-effort (MQTT/Home Assistant noted); magic-token rewriting incomplete (§5); scene/action-block/notification-button depth loss (§6); re-import appends duplicates (no dedupe/merge); IMPORT-NOTES.md itself is stale (ends at v5 402/451; code constants say v6 447/451).

## 8. Gap vs current MDAuto engine — counts

- **triggers: 105 implemented / 28 partial / 4 missing** of 137 reference types.
- **actions: 184 implemented / 38 partial / 0 missing** of 222 reference types.
- **constraints: 80 implemented / 12 partial / 0 missing** of 92 reference types.
- **Total: 369 implemented / 78 partial / 4 missing** of 451. Catalog-row view: 354/357 rows implemented, 3 infeasible rows. Importer view: 447/451 convert, 4 placeholders.

Note on counting: 'implemented' here means a real engine ID + handling exists; it does **not** mean config-depth parity. Because every MDAuto item stores 1–2 strings against reference configs averaging ~6.4 (actions) / ~4.3 (triggers) / ~3.0 (constraints) typed fields — with outliers like notification (~61 nested fields), floating text (~64), UI interaction (~60), set-variable (~52), animation overlay (~45), HTTP request (35), floating button trigger (32), variable trigger (20) — most implemented items are **breadth-complete, depth-compressed**: secondary options (timeouts, dictionary-key targets, regex/ignore-case/match-mode triples, exclude lists, per-item constraints, colours/icons, block-next-action, result-variable variants) are dropped, packed into pipe-joined strings, or approximated. That compression, not missing item types, is the main v11 work.

### Specific partial items needing depth (from inventory `partial` status)

- **triggers (28):** ActivityRecognitionTrigger, AndroidAutoTrigger, AndroidWearTrigger, AppActivityLaunchedTrigger, AssistantActivatedTrigger, ClipboardChangeTrigger, EmailReceivedTrigger, FileOpenedTrigger, GoogleAssistantTrigger, HotspotTrigger, KeyboardOpenCloseTrigger, LogcatTrigger, McpTrigger, MediaButtonPressedTrigger, MediaButtonV2Trigger, MediaTrackChangedTrigger, MusicPlayingTrigger, NotificationButtonTrigger, ScreenshotContentTrigger, SleepTrigger, SpotifyTrigger, SystemLogTrigger, USBTetheringTrigger, VolumeLongPressTrigger, WearOSComplicationClickTrigger, WearOsActivityTrigger, WearOsFallDetectedTrigger, WearOsWatchStateTrigger
- **actions (38):** AiGenerateMediaAction, AiLlmQueryAction, AndroidWearAction, CancelActiveMacroAction, CheckImageOnScreenAction, CheckPixelColorAction, CheckTextInScreenshotAction, ClearAppDataAction, CustomSceneAction, DisableAppAction, FloatingTextAction, HttpRequestAction, ImageDescriptionAction, JavaAction, LaunchShortcutAction, McpResponseAction, NotificationAction, OCRAction, PinUnlockAction, ProofreadingAction, ReadQRCodeAction, RestoreNotificationsAction, RewriteTextAction, SamsungRoutinesAction, SetBluetoothAction, SetHotspotAction, SetVariableAction, SetWifiAction, SummariseMacrosAction, SummariseTextAction, TerminateRunningAction, TranscribeAudioAction, TranslateTextAction, UIInteractionAction, WearOsComplicationAction, WearOsDashboardAction, WearOsNotificationAction, WearOsPromptAction
- **constraints (12):** AmbientDisplayStateConstraint, AndroidAutoConstraint, ClipboardConstraint, CustomSceneConstraint, DrawerStateConstraint, FloatingButtonConstraint, FloatingTextConstraint, KeyboardShowingConstraint, SpeakingTextConstraint, USBTetheringConstraint, WearOsWatchConstraint, WifiHotSpotConstraint

### Top gaps, prioritised for v11
1. **Data-model depth (blocks everything else):** multi-trigger macros (OR) + trigger-that-invoked branching; constraints at macro/trigger/action levels with AND/OR/NOT trees; per-action disabled/comment/label+goto; typed local/global/secure variables with dictionary-key references. Without this, import stays lossy no matter how many item types map.
2. **Config-schema depth:** replace 1–2 packed strings with typed per-item field objects (ItemConfig editor schema already describes fields — persist them), covering at minimum the deep items: CustomScene, Notification, FloatingText/Button, UIInteraction (gestures/pinch/rotate/multi-finger, coordinate + percent modes), SetVariable (prompt/expression/random/increment forms), HttpRequest (headers/query/body sources, auth, response code/headers/file outputs), dialogs (option/selection/overlay variants), SetVolume (8-stream arrays), SendIntent (typed extras), calendar/file/share triggers (save-to-dict/array outputs).
3. **Scenes:** multi-item layout builder with input/slider/list/image/web-view/map items, repeating containers + item/iter tokens, live variable-bound redraw, multi-instance overlays. Largest single-feature gap.
4. **Magic-text parity:** alias/resolve all ~154 reference token names + trigger extras under reference names + escaping; currently 93 own tokens and imported foreign tokens render literally.
5. **Heuristic/proxy triggers & constraints:** notification-button, email, activity/sleep, Android Auto, assistant, Wear (no Data Layer/companion), Spotify, logcat/system-log (READ_LOGS), hotspot/USB-tethering state, screenshot-content OCR, file-opened (scoped storage), media/volume buttons, keyboard, clipboard (background limits). Each needs either the real API/role/companion or an explicit 'proxy' label in UI so users are not misled.
6. **AI actions:** endpoint/model/key-dependent (user-supplied OpenAI-compatible); image/media/transcription modes depend on endpoint support; no bundled/local model parity, no summarise-macros equivalent depth. Key storage in macro params is plaintext — move to secure variable storage.
7. **Privileged toggles:** airplane/mobile-data/GPS/NFC/hotspot/tethering/disable-app/clear-data/force-stop/reboot/secure-settings/density/locale/assistant/keyboard silent switches work only via root/Shizuku/ADB grant; Wi-Fi/Bluetooth enable falls back to panels on modern Android. Needs a permissions-centre flow with exact grant guidance per item (partially present) and honest per-device capability detection.
8. **Import fidelity:** real full-backup sample to pin container/sections; zip input; dedupe/merge on re-import; golden-file tests per type from schema examples (currently fixture + synthetic + simulation test, Java not executed by the Python test); update stale IMPORT-NOTES.md (v5) to v6/v9 reality.
9. **Action-block semantics:** typed input/output maps with dictionary-key targets, async continue-without-waiting, uniform configured-action invocation from notification/scene/floating buttons, recursion/concurrency rules.
10. **Verification debt:** almost all v5–v9 capability claims are compile/simulation-verified, not device-tested (V5/V6 notes say so explicitly; v9/v9.1 startup crashes and v9.2 terminal crash were found on-device). A per-item on-device test matrix for the 451 types — especially watcher accessibility, device-admin, overlay, icon-alias, screenshot OCR, data-SMS, hotspot reflection — is required before claiming parity.

### What is genuinely at/above parity
Item-type breadth (447/451 importable, only 4 infeasible), engine ID count (532, incl. 24 v9 library actions with no reference counterpart: PDF/SSH/FTP/WebSocket/CSV/XLSX/USB-serial etc.), embedded terminal + Python/shell actions (reference has shell only via helpers), 254 own templates, 36 locales, typed config editor + 508 help items, encrypted backup, per-action error policy and execution log (v7). The v11 story is depth and model fidelity, not more item types.

