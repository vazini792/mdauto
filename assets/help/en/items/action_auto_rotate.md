# Auto rotate

- Type: Action (`auto_rotate`)
- Category: device-battery
- Parameter: on, off, or toggle (needs Modify system settings)
- Second parameter: Not used

## What it does

Auto rotate is an action step in device and battery: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: on, off, or toggle (needs Modify system settings). Permissions: Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it. Example macro: trigger Time of day at 08:00, then Auto rotate with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Auto rotate: first field is on, off, or toggle (needs Modify system settings). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it.

## Example

Example macro: trigger Time of day at 08:00, then Auto rotate with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Auto rotate after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Auto rotate fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on, off, or toggle (needs Modify system settings).
