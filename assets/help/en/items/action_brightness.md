# Screen brightness %

- Type: Action (`brightness`)
- Category: device-settings
- Parameter: Percent 0-100
- Second parameter: Not used

## What it does

Screen brightness % is an action step in device settings: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Percent 0-100. Permissions: Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it. Example macro: trigger Time of day at 08:00, then Screen brightness % with parameter 50, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Screen brightness %: first field is Percent 0-100. The second field is not used for this item, so leave it empty. Percent values must stay between 0 and 100.

## Permissions

Changing system display/sound settings needs the modify-system-settings permission; some makers restrict parts of it.

## Example

Example macro: trigger Time of day at 08:00, then Screen brightness % with parameter 50, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Screen brightness % after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Percent values must stay between 0 and 100.

## If it does not work

If Screen brightness % fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Percent 0-100.
