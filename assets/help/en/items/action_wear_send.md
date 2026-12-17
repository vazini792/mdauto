# Send to Wear OS watch

- Type: Action (`wear_send`)
- Category: connectivity
- Parameter: Text/message for companion watch app (intent)
- Second parameter: Not used

## What it does

Send to Wear OS watch is an action step in connectivity: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Text/message for companion watch app (intent). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Send to Wear OS watch with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Send to Wear OS watch: first field is Text/message for companion watch app (intent). The second field is not used for this item, so leave it empty. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Send to Wear OS watch with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Send to Wear OS watch after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Send to Wear OS watch fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Text/message for companion watch app (intent).
