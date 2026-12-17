# Ambient display set

- Type: Action (`ambient_display_set`)
- Category: device-settings
- Parameter: on or off (secure setting; may need ADB/Shizuku/root)
- Second parameter: Not used

## What it does

Add Ambient display set to a macro when you want this device settings step done automatically; steps run strictly top to bottom, so its position matters. Parameter: on or off (secure setting; may need ADB/Shizuku/root). Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Time of day at 08:00, then Ambient display set, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Ambient display set: first field is on or off (secure setting; may need ADB/Shizuku/root). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Time of day at 08:00, then Ambient display set, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Ambient display set after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Ambient display set fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on or off (secure setting; may need ADB/Shizuku/root).
