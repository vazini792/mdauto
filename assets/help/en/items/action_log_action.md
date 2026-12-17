# Write to run log

- Type: Action (`log_action`)
- Category: macro-control
- Parameter: Log text ({var} works)
- Second parameter: Optional: level/tag prefix

## What it does

Write to run log is an action step in macro control: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Log text ({var} works). Second parameter: Optional: level/tag prefix. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Write to run log, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Write to run log: first field is Log text ({var} works). Second field is Optional: level/tag prefix. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Write to run log, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Write to run log after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Write to run log fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Log text ({var} works).
