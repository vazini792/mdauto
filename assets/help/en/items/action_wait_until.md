# Wait until condition/trigger

- Type: Action (`wait_until`)
- Category: variables-logic
- Parameter: Condition (name|op|value or constraintId:param) or trigger:triggerId[:contains]
- Second parameter: Optional: timeoutSec|pollMs|variable (default 60|1000|wait_result; timeout 0 = wait for trigger only up to 1h)

## What it does

Wait until condition/trigger is an action step in variables and logic: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Condition (name|op|value or constraintId:param) or trigger:triggerId[:contains]. Second parameter: Optional: timeoutSec|pollMs|variable (default 60|1000|wait_result; timeout 0 = wait for trigger only up to 1h). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Wait until condition/trigger, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Wait until condition/trigger: first field is Condition (name|op|value or constraintId:param) or trigger:triggerId[:contains]. Second field is Optional: timeoutSec|pollMs|variable (default 60|1000|wait_result; timeout 0 = wait for trigger only up to 1h). Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Wait until condition/trigger, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Wait until condition/trigger after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If Wait until condition/trigger fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Condition (name|op|value or constraintId:param) or trigger:triggerId[:contains].
