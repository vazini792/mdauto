# Random to variable

- Type: Action (`random`)
- Category: variables-logic
- Parameter: min-max e.g. 1-100, or comma list a,b,c
- Second parameter: Variable (default random)

## What it does

Random to variable is an action step in variables and logic: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: min-max e.g. 1-100, or comma list a,b,c. Second parameter: Variable (default random). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Random to variable with parameter 1-100, or comma list a,b,c, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Random to variable: first field is min-max e.g. 1-100, or comma list a,b,c. Second field is Variable (default random). Separate several values with commas.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Random to variable with parameter 1-100, or comma list a,b,c, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Random to variable after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Separate several values with commas.

## If it does not work

If Random to variable fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: min-max e.g. 1-100, or comma list a,b,c.
