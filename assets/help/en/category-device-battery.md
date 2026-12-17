# Device and battery

MDAuto category guide: 33 triggers, 1 actions, 3 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Triggers

- **Battery below %** (`battery_low`) — Use this trigger when you want the macro to react to: Battery below %. Parameter: Percent, e.g. 20.
- **Battery above %** (`battery_high`) — Use this trigger when you want the macro to react to: Battery above %. Parameter: Percent, e.g. 20.
- **Charger connected** (`charger_on`) — Trigger — the macro runs as soon as this event occurs: Charger connected. Configure it with: No parameter needed.
- **Charger disconnected** (`charger_off`) — Use this trigger when you want the macro to react to: Charger disconnected. Parameter: No parameter needed.
- **Screen on** (`screen_on`) — Use this trigger when you want the macro to react to: Screen on. Parameter: No parameter needed.
- **Screen off** (`screen_off`) — Starts the macro when this happens: Screen off. Setup: No parameter needed.
- **Battery temp above** (`battery_temp_above`) — Use this trigger when you want the macro to react to: Battery temp above. Parameter: Degrees Celsius, e.g. 40.
- **Battery temp below** (`battery_temp_below`) — Use this trigger when you want the macro to react to: Battery temp below. Parameter: Degrees Celsius, e.g. 10.
- **Battery saver on** (`battery_saver_on`) — Starts the macro when this happens: Battery saver on. Setup: No parameter needed.
- **Battery saver off** (`battery_saver_off`) — Trigger — the macro runs as soon as this event occurs: Battery saver off. Configure it with: No parameter needed.
- **Device unlocked** (`device_unlocked`) — Starts the macro when this happens: Device unlocked. Setup: No parameter needed.
- **USB connected** (`usb_connected`) — Trigger — the macro runs as soon as this event occurs: USB connected. Configure it with: No parameter needed.
- **USB disconnected** (`usb_disconnected`) — Starts the macro when this happens: USB disconnected. Setup: No parameter needed.
- **Dark theme on** (`dark_theme_on`) — Trigger — the macro runs as soon as this event occurs: Dark theme on. Configure it with: No parameter needed.
- **Dark theme off** (`dark_theme_off`) — Use this trigger when you want the macro to react to: Dark theme off. Parameter: No parameter needed.
- **Auto rotate on** (`auto_rotate_on`) — Trigger — the macro runs as soon as this event occurs: Auto rotate on. Configure it with: No parameter needed.
- **Auto rotate off** (`auto_rotate_off`) — Use this trigger when you want the macro to react to: Auto rotate off. Parameter: No parameter needed.
- **Ringer silent** (`ringer_silent`) — Use this trigger when you want the macro to react to: Ringer silent. Parameter: No parameter needed.
- **Ringer vibrate** (`ringer_vibrate`) — Starts the macro when this happens: Ringer vibrate. Setup: No parameter needed.
- **Ringer normal** (`ringer_normal`) — Use this trigger when you want the macro to react to: Ringer normal. Parameter: No parameter needed.
- **Dock connected** (`dock_connected`) — Trigger — the macro runs as soon as this event occurs: Dock connected. Configure it with: Optional: desk, car, or any.
- **Dock disconnected** (`dock_disconnected`) — Starts the macro when this happens: Dock disconnected. Setup: No parameter needed.
- **Torch on** (`torch_on`) — Use this trigger when you want the macro to react to: Torch on. Parameter: No parameter needed.
- **Torch off** (`torch_off`) — Starts the macro when this happens: Torch off. Setup: No parameter needed.
- **Ringer not silent** (`ringer_not_silent`) — Use this trigger when you want the macro to react to: Ringer not silent. Parameter: No parameter needed.
- **Battery temperature changed** (`battery_temp_changed`) — Use this trigger when you want the macro to react to: Battery temperature changed. Parameter: Optional: variable for temperature.
- **Failed unlock attempt** (`failed_unlock`) — Trigger — the macro runs as soon as this event occurs: Failed unlock attempt. Configure it with: Optional: minimum consecutive failures (needs device-admin watcher).
- **Camera in use changed** (`camera_in_use_changed`) — Trigger — the macro runs as soon as this event occurs: Camera in use changed. Configure it with: on = in use, off = free, empty = either.
- **Microphone in use changed** (`mic_in_use_changed`) — Starts the macro when this happens: Microphone in use changed. Setup: on = recording, off = free, empty = either.
- **Volume button pressed** (`volume_button_pressed`) — Starts the macro when this happens: Volume button pressed. Setup: up, down, or empty (needs MDAuto watcher accessibility).
- **Volume button long-press** (`volume_long_press`) — Trigger — the macro runs as soon as this event occurs: Volume button long-press. Configure it with: up, down, or empty (needs MDAuto watcher accessibility).
- **Screensaver started/stopped** (`daydream_changed`) — Trigger — the macro runs as soon as this event occurs: Screensaver started/stopped. Configure it with: started, stopped, or empty (MDAuto screensaver).
- **Priority / DND mode changed** (`priority_mode_changed`) — Starts the macro when this happens: Priority / DND mode changed. Setup: on, off, priority, silence, alarms, or empty for any change.

## Actions

- **Auto rotate** (`auto_rotate`) — Runs this step in order: Auto rotate. Setup: on, off, or toggle (needs Modify system settings).

## Constraints

- **Camera in use** (`camera_in_use`) — Add this constraint to allow the macro only when: Camera in use. Parameter: Optional: off to require camera free.
- **Microphone in use** (`mic_in_use`) — Constraint — blocks the macro unless this holds: Microphone in use. Configure it with: Optional: off to require microphone free.
- **Ambient display on** (`ambient_display_on`) — The macro runs only if this is true at trigger time: Ambient display on. Setup: Optional: off.

<!-- v8 item pages -->
## Item help pages

- [Battery below %](items/trigger_battery_low.md) (`trigger_battery_low`)
- [Battery above %](items/trigger_battery_high.md) (`trigger_battery_high`)
- [Charger connected](items/trigger_charger_on.md) (`trigger_charger_on`)
- [Charger disconnected](items/trigger_charger_off.md) (`trigger_charger_off`)
- [Screen on](items/trigger_screen_on.md) (`trigger_screen_on`)
- [Screen off](items/trigger_screen_off.md) (`trigger_screen_off`)
- [Battery temp above](items/trigger_battery_temp_above.md) (`trigger_battery_temp_above`)
- [Battery temp below](items/trigger_battery_temp_below.md) (`trigger_battery_temp_below`)
- [Battery saver on](items/trigger_battery_saver_on.md) (`trigger_battery_saver_on`)
- [Battery saver off](items/trigger_battery_saver_off.md) (`trigger_battery_saver_off`)
- [Device unlocked](items/trigger_device_unlocked.md) (`trigger_device_unlocked`)
- [USB connected](items/trigger_usb_connected.md) (`trigger_usb_connected`)
- [USB disconnected](items/trigger_usb_disconnected.md) (`trigger_usb_disconnected`)
- [Dark theme on](items/trigger_dark_theme_on.md) (`trigger_dark_theme_on`)
- [Dark theme off](items/trigger_dark_theme_off.md) (`trigger_dark_theme_off`)
- [Auto rotate on](items/trigger_auto_rotate_on.md) (`trigger_auto_rotate_on`)
- [Auto rotate off](items/trigger_auto_rotate_off.md) (`trigger_auto_rotate_off`)
- [Ringer silent](items/trigger_ringer_silent.md) (`trigger_ringer_silent`)
- [Ringer vibrate](items/trigger_ringer_vibrate.md) (`trigger_ringer_vibrate`)
- [Ringer normal](items/trigger_ringer_normal.md) (`trigger_ringer_normal`)
- [Dock connected](items/trigger_dock_connected.md) (`trigger_dock_connected`)
- [Dock disconnected](items/trigger_dock_disconnected.md) (`trigger_dock_disconnected`)
- [Torch on](items/trigger_torch_on.md) (`trigger_torch_on`)
- [Torch off](items/trigger_torch_off.md) (`trigger_torch_off`)
- [Ringer not silent](items/trigger_ringer_not_silent.md) (`trigger_ringer_not_silent`)
- [Battery temperature changed](items/trigger_battery_temp_changed.md) (`trigger_battery_temp_changed`)
- [Failed unlock attempt](items/trigger_failed_unlock.md) (`trigger_failed_unlock`)
- [Camera in use changed](items/trigger_camera_in_use_changed.md) (`trigger_camera_in_use_changed`)
- [Microphone in use changed](items/trigger_mic_in_use_changed.md) (`trigger_mic_in_use_changed`)
- [Volume button pressed](items/trigger_volume_button_pressed.md) (`trigger_volume_button_pressed`)
- [Volume button long-press](items/trigger_volume_long_press.md) (`trigger_volume_long_press`)
- [Screensaver started/stopped](items/trigger_daydream_changed.md) (`trigger_daydream_changed`)
- [Priority / DND mode changed](items/trigger_priority_mode_changed.md) (`trigger_priority_mode_changed`)
- [Auto rotate](items/action_auto_rotate.md) (`action_auto_rotate`)
- [Camera in use](items/constraint_camera_in_use.md) (`constraint_camera_in_use`)
- [Microphone in use](items/constraint_mic_in_use.md) (`constraint_mic_in_use`)
- [Ambient display on](items/constraint_ambient_display_on.md) (`constraint_ambient_display_on`)
