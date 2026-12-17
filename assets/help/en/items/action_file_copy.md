# Copy file

- Type: Action (`file_copy`)
- Category: files-data
- Parameter: source|destination paths
- Second parameter: Not used

## What it does

Copy file does this files and data job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: source|destination paths. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Time of day at 08:00, then Copy file with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Copy file: first field is source|destination paths. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. A relative path is resolved under Download/MDAuto.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Copy file with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Copy file after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |. A relative path is resolved under Download/MDAuto.

## If it does not work

If Copy file fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: source|destination paths.
