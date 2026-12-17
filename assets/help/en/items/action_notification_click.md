# Click notification

- Type: Action (`notification_click`)
- Category: screen-ui
- Parameter: Optional: package or text contains
- Second parameter: Optional: action button text or number (0 = notification)

## What it does

Add Click notification to a macro when you want this screen and UI automation step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Optional: package or text contains. Second parameter: Optional: action button text or number (0 = notification). Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 08:00, then Click notification, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Click notification: first field is Optional: package or text contains. Second field is Optional: action button text or number (0 = notification). Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then Click notification, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Click notification after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Click notification fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: package or text contains.
