# Auto sync

- Type: Action (`auto_sync`)
- Category: device-settings
- Parameter: on, off, or toggle
- Second parameter: Not used

## What it does

Auto sync is an action step in device settings: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: on, off, or toggle. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Auto sync with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Auto sync: first field is on, off, or toggle. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Auto sync with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Auto sync after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Auto sync fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on, off, or toggle.
