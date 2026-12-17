# Restore dismissed notifications

- Type: Action (`restore_notifications`)
- Category: apps-notifications
- Parameter: Optional: package or text contains (re-posts from MDAuto's snapshot; needs Notification access for snapshots)
- Second parameter: Not used

## What it does

Restore dismissed notifications does this apps and notifications job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Optional: package or text contains (re-posts from MDAuto's snapshot; needs Notification access for snapshots). Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 08:00, then Restore dismissed notifications, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Restore dismissed notifications: first field is Optional: package or text contains (re-posts from MDAuto's snapshot; needs Notification access for snapshots). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then Restore dismissed notifications, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Restore dismissed notifications after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Restore dismissed notifications fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: package or text contains (re-posts from MDAuto's snapshot; needs Notification access for snapshots).
