# Change notification icon

- Type: Action (`set_notification_icon`)
- Category: display-sound
- Parameter: default, bolt, bell, star, moon, sun, heart, or list
- Second parameter: Optional: variable for current/list result

## What it does

Change notification icon is an action step in display and sound: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: default, bolt, bell, star, moon, sun, heart, or list. Second parameter: Optional: variable for current/list result. Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 08:00, then Change notification icon, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Change notification icon: first field is default, bolt, bell, star, moon, sun, heart, or list. Second field is Optional: variable for current/list result. Enter the value in exactly the format the hint shows.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then Change notification icon, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Change notification icon after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Change notification icon fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: default, bolt, bell, star, moon, sun, heart, or list.
