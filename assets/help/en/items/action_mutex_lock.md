# Mutex lock

- Type: Action (`mutex_lock`)
- Category: variables-logic
- Parameter: Lock name; optional |timeoutSeconds
- Second parameter: Not used

## What it does

Mutex lock is an action step in variables and logic: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Lock name; optional |timeoutSeconds. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Mutex lock with parameter 5, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Mutex lock: first field is Lock name; optional |timeoutSeconds. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Mutex lock with parameter 5, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Mutex lock after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Mutex lock fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Lock name; optional |timeoutSeconds.
