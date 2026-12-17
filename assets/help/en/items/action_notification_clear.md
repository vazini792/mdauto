# Notification clear

- Type: Action (`notification_clear`)
- Category: screen-ui
- Parameter: Optional: package or text contains; comma-separated packages (needs Notification access)
- Second parameter: Not used

## What it does

Add Notification clear to a macro when you want this screen and UI automation step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Optional: package or text contains; comma-separated packages (needs Notification access). Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 08:00, then Notification clear, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Notification clear: first field is Optional: package or text contains; comma-separated packages (needs Notification access). The second field is not used for this item, so leave it empty. Separate several values with commas. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then Notification clear, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Notification clear after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Separate several values with commas. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Notification clear fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: package or text contains; comma-separated packages (needs Notification access).
