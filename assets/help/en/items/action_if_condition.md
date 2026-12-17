# If condition, else skip next

- Type: Action (`if_condition`)
- Category: variables-logic
- Parameter: name|op|value, op: == != contains > < >= <=
- Second parameter: If false, the next action is skipped

## What it does

If condition, else skip next does this variables and logic job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: name|op|value, op: == != contains > < >= <=. Second parameter: If false, the next action is skipped. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then If condition, else skip next, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure If condition, else skip next: first field is name|op|value, op: == != contains > < >= <=. Second field is If false, the next action is skipped. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then If condition, else skip next, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put If condition, else skip next after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If If condition, else skip next fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: name|op|value, op: == != contains > < >= <=.
