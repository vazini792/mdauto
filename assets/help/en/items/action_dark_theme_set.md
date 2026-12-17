# Set dark theme

- Type: Action (`dark_theme_set`)
- Category: device-settings
- Parameter: on, off, or auto (system-wide may need ADB/Shizuku/root)
- Second parameter: Not used

## What it does

Set dark theme is an action step in device settings: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: on, off, or auto (system-wide may need ADB/Shizuku/root). Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Time of day at 08:00, then Set dark theme with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set dark theme: first field is on, off, or auto (system-wide may need ADB/Shizuku/root). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Time of day at 08:00, then Set dark theme with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set dark theme after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Set dark theme fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on, off, or auto (system-wide may need ADB/Shizuku/root).
