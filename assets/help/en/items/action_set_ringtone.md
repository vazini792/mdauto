# Set ringtone

- Type: Action (`set_ringtone`)
- Category: display-sound
- Parameter: content URI, file path, ringtone name contains, or empty for default
- Second parameter: Not used

## What it does

Add Set ringtone to a macro when you want this display and sound step done automatically; steps run strictly top to bottom, so its position matters. Parameter: content URI, file path, ringtone name contains, or empty for default. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Time of day at 08:00, then Set ringtone with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set ringtone: first field is content URI, file path, ringtone name contains, or empty for default. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. A relative path is resolved under Download/MDAuto.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Set ringtone with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set ringtone after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. A relative path is resolved under Download/MDAuto.

## If it does not work

If Set ringtone fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: content URI, file path, ringtone name contains, or empty for default.
