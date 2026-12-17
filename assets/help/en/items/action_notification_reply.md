# Reply to notification

- Type: Action (`notification_reply`)
- Category: apps-notifications
- Parameter: Package or text contains (needs Notification access)
- Second parameter: Reply text

## What it does

Reply to notification is an action step in apps and notifications: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Package or text contains (needs Notification access). Second parameter: Reply text. Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 08:00, then Reply to notification, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Reply to notification: first field is Package or text contains (needs Notification access). Second field is Reply text. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then Reply to notification, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Reply to notification after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If Reply to notification fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Package or text contains (needs Notification access).
