# Get notifications

- Type: Action (`get_notifications`)
- Category: screen-ui
- Parameter: Variable for notifications (default notifications; needs Notification access)
- Second parameter: Optional: comma-separated packages to include

## What it does

Get notifications is an action step in screen and UI automation: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Variable for notifications (default notifications; needs Notification access). Second parameter: Optional: comma-separated packages to include. Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 08:00, then Get notifications, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Get notifications: first field is Variable for notifications (default notifications; needs Notification access). Second field is Optional: comma-separated packages to include. Enter the value in exactly the format the hint shows.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then Get notifications, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Get notifications after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Get notifications fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable for notifications (default notifications; needs Notification access).
