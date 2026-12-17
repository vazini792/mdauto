# Set media volume %

- Type: Action (`volume`)
- Category: display-sound
- Parameter: Percent 0-100
- Second parameter: Not used

## What it does

Set media volume % is an action step in display and sound: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Percent 0-100. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Set media volume % with parameter 50, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set media volume %: first field is Percent 0-100. The second field is not used for this item, so leave it empty. Percent values must stay between 0 and 100.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Set media volume % with parameter 50, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set media volume % after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Percent values must stay between 0 and 100.

## If it does not work

If Set media volume % fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Percent 0-100.
