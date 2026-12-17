# Unzip archive

- Type: Action (`unzip`)
- Category: files-data
- Parameter: zip path|destination folder
- Second parameter: Not used

## What it does

Unzip archive is an action step in files and data: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: zip path|destination folder. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Time of day at 08:00, then Unzip archive with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Unzip archive: first field is zip path|destination folder. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. A relative path is resolved under Download/MDAuto.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Unzip archive with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Unzip archive after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |. A relative path is resolved under Download/MDAuto.

## If it does not work

If Unzip archive fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: zip path|destination folder.
