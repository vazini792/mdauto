# Set variable

- Type: Action (`set_var`)
- Category: variables-logic
- Parameter: Variable name or path: user.name, items[0] (dict:{...} array:[...] color:#RRGGBB for typed values)
- Second parameter: Value ({var} substitution works)

## What it does

Set variable is an action step in variables and logic: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Variable name or path: user.name, items[0] (dict:{...} array:[...] color:#RRGGBB for typed values). Second parameter: Value ({var} substitution works). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Set variable with parameter my_value, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set variable: first field is Variable name or path: user.name, items[0] (dict:{...} array:[...] color:#RRGGBB for typed values). Second field is Value ({var} substitution works). Variables and magic text such as {battery} and {time} are substituted when it runs. A relative path is resolved under Download/MDAuto.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Set variable with parameter my_value, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set variable after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs. A relative path is resolved under Download/MDAuto.

## If it does not work

If Set variable fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable name or path: user.name, items[0] (dict:{...} array:[...] color:#RRGGBB for typed values).
