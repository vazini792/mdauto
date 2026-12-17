# Confirm, else skip next

- Type: Action (`confirm_next`)
- Category: variables-logic
- Parameter: Confirmation message
- Second parameter: Optional: variable for ok/cancel (default confirm_result)

## What it does

Confirm, else skip next is an action step in variables and logic: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Confirmation message. Second parameter: Optional: variable for ok/cancel (default confirm_result). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Confirm, else skip next, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Confirm, else skip next: first field is Confirmation message. Second field is Optional: variable for ok/cancel (default confirm_result). Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Confirm, else skip next, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Confirm, else skip next after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Confirm, else skip next fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Confirmation message.
