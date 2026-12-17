# Parse JSON path

- Type: Action (`json_parse`)
- Category: files-data
- Parameter: JSON text or {variable}
- Second parameter: path|variable, e.g. data.items.0.name|result

## What it does

Parse JSON path is an action step in files and data: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: JSON text or {variable}. Second parameter: path|variable, e.g. data.items.0.name|result. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Parse JSON path, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Parse JSON path: first field is JSON text or {variable}. Second field is path|variable, e.g. data.items.0.name|result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Parse JSON path, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Parse JSON path after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Parse JSON path fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: JSON text or {variable}.
