# Lock screen

- Type: Action (`lock_screen`)
- Category: device-settings
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Lock screen is an action step in device settings: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: No parameter needed. Permissions: Locking needs device-admin (only the lock policy) or the accessibility lock action. Example macro: trigger Time of day at 08:00, then Lock screen with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Lock screen: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Locking needs device-admin (only the lock policy) or the accessibility lock action.

## Example

Example macro: trigger Time of day at 08:00, then Lock screen with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Lock screen after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Lock screen fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: No parameter needed.
