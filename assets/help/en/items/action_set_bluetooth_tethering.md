# Set Bluetooth tethering

- Type: Action (`set_bluetooth_tethering`)
- Category: device-settings
- Parameter: on or off (needs Shizuku/root)
- Second parameter: Not used

## What it does

Set Bluetooth tethering is an action step in device settings: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: on or off (needs Shizuku/root). Permissions: Needs Bluetooth permission; scanning for nearby devices also needs location on many Android versions. Example macro: trigger Time of day at 08:00, then Set Bluetooth tethering, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set Bluetooth tethering: first field is on or off (needs Shizuku/root). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs Bluetooth permission; scanning for nearby devices also needs location on many Android versions.

## Example

Example macro: trigger Time of day at 08:00, then Set Bluetooth tethering, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set Bluetooth tethering after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Set Bluetooth tethering fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on or off (needs Shizuku/root).
