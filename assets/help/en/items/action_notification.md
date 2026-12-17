# Notification

- Type: Action (`notification`)
- Category: display-sound
- Parameter: Text. {var} {date} {time} {battery} work
- Second parameter: Not used

## What it does

Notification is an action step in display and sound: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Text. {var} {date} {time} {battery} work. Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 08:00, then Notification with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Notification: first field is Text. {var} {date} {time} {battery} work. The second field is not used for this item, so leave it empty. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then Notification with parameter Hello from MDAuto at {time}, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Notification after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Notification fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Text. {var} {date} {time} {battery} work.
