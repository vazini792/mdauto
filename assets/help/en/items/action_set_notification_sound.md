# Set notification sound

- Type: Action (`set_notification_sound`)
- Category: display-sound
- Parameter: content URI, file path, sound name contains, or empty for default (needs Modify system settings)
- Second parameter: Not used

## What it does

Set notification sound does this display and sound job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: content URI, file path, sound name contains, or empty for default (needs Modify system settings). Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Time of day at 08:00, then Set notification sound with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set notification sound: first field is content URI, file path, sound name contains, or empty for default (needs Modify system settings). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. A relative path is resolved under Download/MDAuto.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Time of day at 08:00, then Set notification sound with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set notification sound after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. A relative path is resolved under Download/MDAuto.

## If it does not work

If Set notification sound fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: content URI, file path, sound name contains, or empty for default (needs Modify system settings).
