# Persistent notification text

- Type: Action (`persistent_notification`)
- Category: display-sound
- Parameter: Title|text, or off
- Second parameter: Not used

## What it does

Persistent notification text is an action step in display and sound: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Title|text, or off. Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 08:00, then Persistent notification text, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Persistent notification text: first field is Title|text, or off. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then Persistent notification text, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Persistent notification text after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Persistent notification text fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Title|text, or off.
