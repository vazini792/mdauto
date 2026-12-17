# Clear variables

- Type: Action (`clear_variables`)
- Category: variables-logic
- Parameter: Empty = all variables; or comma-separated names; or pattern:*_tmp / regex:...
- Second parameter: Not used

## What it does

Add Clear variables to a macro when you want this variables and logic step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Empty = all variables; or comma-separated names; or pattern:*_tmp / regex:.... Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Clear variables, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Clear variables: first field is Empty = all variables; or comma-separated names; or pattern:*_tmp / regex:.... The second field is not used for this item, so leave it empty. Separate several values with commas. In regex mode, test the pattern against a sample text first.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Clear variables, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Clear variables after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Separate several values with commas. In regex mode, test the pattern against a sample text first.

## If it does not work

If Clear variables fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Empty = all variables; or comma-separated names; or pattern:*_tmp / regex:....
