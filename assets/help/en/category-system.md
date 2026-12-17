# System

MDAuto category guide: 19 triggers, 2 actions, 6 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Triggers

- **Device booted** (`device_boot`) — Starts the macro when this happens: Device booted. Setup: No parameter needed.
- **File/folder changed** (`file_changed`) — Trigger — the macro runs as soon as this event occurs: File/folder changed. Configure it with: Path (relative = Download/MDAuto), optional |create,modify,delete,move.
- **Home-screen widget tapped** (`widget_tapped`) — Starts the macro when this happens: Home-screen widget tapped. Setup: No parameter needed.
- **Quick-settings tile tapped** (`tile_tapped`) — Use this trigger when you want the macro to react to: Quick-settings tile tapped. Parameter: No parameter needed.
- **Floating button tapped** (`floating_button`) — Trigger — the macro runs as soon as this event occurs: Floating button tapped. Configure it with: No parameter needed.
- **Intent received** (`intent_received`) — Use this trigger when you want the macro to react to: Intent received. Parameter: Broadcast action, e.g. com.example.MY_ACTION; optional |extra=value,extra2=value2 (extras become variables).
- **App initialised / updated** (`app_initialized`) — Starts the macro when this happens: App initialised / updated. Setup: No parameter needed (fires once per app version).
- **Automation turned on/off** (`automation_toggled`) — Starts the macro when this happens: Automation turned on/off. Setup: on, off, or empty for either.
- **Assistant activated** (`assistant_activated`) — Use this trigger when you want the macro to react to: Assistant activated. Parameter: No parameter needed (MDAuto must be chosen as assistant where offered).
- **Auto-sync on/off** (`auto_sync_changed`) — Use this trigger when you want the macro to react to: Auto-sync on/off. Parameter: on, off, or empty for either.
- **Work profile changed** (`work_profile_changed`) — Use this trigger when you want the macro to react to: Work profile changed. Parameter: on, off, or empty for either.
- **System setting changed** (`system_setting_changed`) — Trigger — the macro runs as soon as this event occurs: System setting changed. Configure it with: table:key e.g. system:screen_brightness, secure:..., global:.
- **Logcat line matches** (`logcat_match`) — Starts the macro when this happens: Logcat line matches. Setup: Text/regex contains (full log needs READ_LOGS via ADB/Shizuku/root).
- **Accessibility services changed** (`accessibility_state_changed`) — Trigger — the macro runs as soon as this event occurs: Accessibility services changed. Configure it with: Optional: service/package contains.
- **Shizuku state changed** (`shizuku_changed`) — Starts the macro when this happens: Shizuku state changed. Setup: running, stopped, or empty (best-effort detection).
- **Run-command intent received** (`run_command_received`) — Use this trigger when you want the macro to react to: Run-command intent received. Parameter: Optional: token (sender must include matching token extra).
- **File opened** (`file_opened`) — Starts the macro when this happens: File opened. Setup: Path (relative = Download/MDAuto); only paths MDAuto can watch.
- **Launcher shortcut tapped** (`shortcut_tapped`) — Use this trigger when you want the macro to react to: Launcher shortcut tapped. Parameter: Optional: macro name or shortcut id contains.
- **App-icon long-press shortcut** (`icon_shortcut_tapped`) — Starts the macro when this happens: App-icon long-press shortcut. Setup: Optional: shortcut id contains (run, terminal).

## Actions

- **Send intent** (`send_intent`) — Runs this step in order: Send intent. Setup: action|package-or-component|key=value,key2=value2; optional segments: data=URI, type=MIME, category=. Second field: broadcast (default), activity, or service.
- **Configure widget button** (`configure_widget_button`) — Action — when the macro reaches this step it does: Configure widget button. Configure it with: Macro name/id the widget button runs. Second field: Optional: widget id (empty = all widgets).

## Constraints

- **Work profile on** (`work_profile_on`) — Constraint — blocks the macro unless this holds: Work profile on. Configure it with: Optional: off.
- **Quick tile state is** (`tile_state_is`) — Add this constraint to allow the macro only when: Quick tile state is. Parameter: on, off, inactive, or label contains.
- **Device rooted** (`is_rooted`) — Add this constraint to allow the macro only when: Device rooted. Parameter: Optional: off (su binary/root shell detection).
- **ADB-granted secure settings** (`adb_hacked`) — Add this constraint to allow the macro only when: ADB-granted secure settings. Parameter: Optional: off (WRITE_SECURE_SETTINGS granted).
- **Shizuku state** (`shizuku_state`) — Add this constraint to allow the macro only when: Shizuku state. Parameter: running, installed, stopped.
- **Auto-sync on** (`auto_sync_on`) — Constraint — blocks the macro unless this holds: Auto-sync on. Configure it with: Optional: off.

<!-- v8 item pages -->
## Item help pages

- [Device booted](items/trigger_device_boot.md) (`trigger_device_boot`)
- [File/folder changed](items/trigger_file_changed.md) (`trigger_file_changed`)
- [Home-screen widget tapped](items/trigger_widget_tapped.md) (`trigger_widget_tapped`)
- [Quick-settings tile tapped](items/trigger_tile_tapped.md) (`trigger_tile_tapped`)
- [Floating button tapped](items/trigger_floating_button.md) (`trigger_floating_button`)
- [Intent received](items/trigger_intent_received.md) (`trigger_intent_received`)
- [App initialised / updated](items/trigger_app_initialized.md) (`trigger_app_initialized`)
- [Automation turned on/off](items/trigger_automation_toggled.md) (`trigger_automation_toggled`)
- [Assistant activated](items/trigger_assistant_activated.md) (`trigger_assistant_activated`)
- [Auto-sync on/off](items/trigger_auto_sync_changed.md) (`trigger_auto_sync_changed`)
- [Work profile changed](items/trigger_work_profile_changed.md) (`trigger_work_profile_changed`)
- [System setting changed](items/trigger_system_setting_changed.md) (`trigger_system_setting_changed`)
- [Logcat line matches](items/trigger_logcat_match.md) (`trigger_logcat_match`)
- [Accessibility services changed](items/trigger_accessibility_state_changed.md) (`trigger_accessibility_state_changed`)
- [Shizuku state changed](items/trigger_shizuku_changed.md) (`trigger_shizuku_changed`)
- [Run-command intent received](items/trigger_run_command_received.md) (`trigger_run_command_received`)
- [File opened](items/trigger_file_opened.md) (`trigger_file_opened`)
- [Launcher shortcut tapped](items/trigger_shortcut_tapped.md) (`trigger_shortcut_tapped`)
- [App-icon long-press shortcut](items/trigger_icon_shortcut_tapped.md) (`trigger_icon_shortcut_tapped`)
- [Send intent](items/action_send_intent.md) (`action_send_intent`)
- [Configure widget button](items/action_configure_widget_button.md) (`action_configure_widget_button`)
- [Work profile on](items/constraint_work_profile_on.md) (`constraint_work_profile_on`)
- [Quick tile state is](items/constraint_tile_state_is.md) (`constraint_tile_state_is`)
- [Device rooted](items/constraint_is_rooted.md) (`constraint_is_rooted`)
- [ADB-granted secure settings](items/constraint_adb_hacked.md) (`constraint_adb_hacked`)
- [Shizuku state](items/constraint_shizuku_state.md) (`constraint_shizuku_state`)
- [Auto-sync on](items/constraint_auto_sync_on.md) (`constraint_auto_sync_on`)
