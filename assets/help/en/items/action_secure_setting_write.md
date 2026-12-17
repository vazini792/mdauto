# Write secure/system setting

- Type: Action (`secure_setting_write`)
- Category: device-settings
- Parameter: table:key=value, e.g. global:zen_mode=1 (WRITE_SECURE_SETTINGS via ADB/Shizuku/root)
- Second parameter: Not used

## What it does

Write secure/system setting is an action step in device settings: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: table:key=value, e.g. global:zen_mode=1 (WRITE_SECURE_SETTINGS via ADB/Shizuku/root). Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Time of day at 08:00, then Write secure/system setting with parameter global:zen_mode=1 (WRITE_SECURE_SETTINGS via ADB/Shizuku/root, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Write secure/system setting: first field is table:key=value, e.g. global:zen_mode=1 (WRITE_SECURE_SETTINGS via ADB/Shizuku/root). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Time of day at 08:00, then Write secure/system setting with parameter global:zen_mode=1 (WRITE_SECURE_SETTINGS via ADB/Shizuku/root, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Write secure/system setting after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Write secure/system setting fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: table:key=value, e.g. global:zen_mode=1 (WRITE_SECURE_SETTINGS via ADB/Shizuku/root).
