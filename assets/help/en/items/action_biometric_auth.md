# Biometric auth

- Type: Action (`biometric_auth`)
- Category: screen-ui
- Parameter: Variable for authenticated/cancelled (default auth_result)
- Second parameter: Not used

## What it does

Biometric auth is an action step in screen and UI automation: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Variable for authenticated/cancelled (default auth_result). Permissions: Uses the system biometric prompt; nothing biometric is stored by MDAuto. Example macro: trigger Time of day at 08:00, then Biometric auth, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Biometric auth: first field is Variable for authenticated/cancelled (default auth_result). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Uses the system biometric prompt; nothing biometric is stored by MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Biometric auth, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Biometric auth after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Biometric auth fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable for authenticated/cancelled (default auth_result).
