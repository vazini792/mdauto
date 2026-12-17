# Clipboard to variable

- Type: Action (`clipboard_get`)
- Category: variables-logic
- Parameter: Variable name
- Second parameter: Not used

## What it does

Clipboard to variable is an action step in variables and logic: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Variable name. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Clipboard to variable with parameter my_value, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Clipboard to variable: first field is Variable name. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Clipboard to variable with parameter my_value, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Clipboard to variable after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Clipboard to variable fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable name.
