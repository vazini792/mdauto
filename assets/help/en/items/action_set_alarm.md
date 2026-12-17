# Set alarm

- Type: Action (`set_alarm`)
- Category: device-settings
- Parameter: HH:MM, e.g. 07:30; or dismiss
- Second parameter: Optional: label; add |days=Mon,Tue for repeating

## What it does

Set alarm does this device settings job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: HH:MM, e.g. 07:30; or dismiss. Second parameter: Optional: label; add |days=Mon,Tue for repeating. Permissions: Exact alarms need the alarms-and-reminders permission on newer Android. Example macro: trigger Time of day at 08:00, then Set alarm with parameter 07:30, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set alarm: first field is HH:MM, e.g. 07:30; or dismiss. Second field is Optional: label; add |days=Mon,Tue for repeating. Enter the value in exactly the format the hint shows.

## Permissions

Exact alarms need the alarms-and-reminders permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then Set alarm with parameter 07:30, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set alarm after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Set alarm fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: HH:MM, e.g. 07:30; or dismiss.
