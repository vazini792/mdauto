# Set location on/off/mode

- Type: Action (`set_gps_mode`)
- Category: device-settings
- Parameter: on, off, high, battery, device (needs ADB/Shizuku/root grant)
- Second parameter: Not used

## What it does

Set location on/off/mode is an action step in device settings: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: on, off, high, battery, device (needs ADB/Shizuku/root grant). Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger Time of day at 08:00, then Set location on/off/mode with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set location on/off/mode: first field is on, off, high, battery, device (needs ADB/Shizuku/root grant). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger Time of day at 08:00, then Set location on/off/mode with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set location on/off/mode after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Set location on/off/mode fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on, off, high, battery, device (needs ADB/Shizuku/root grant).
