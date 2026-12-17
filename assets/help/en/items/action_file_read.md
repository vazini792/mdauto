# Read file to variable

- Type: Action (`file_read`)
- Category: files-data
- Parameter: Path
- Second parameter: Variable for contents

## What it does

Read file to variable is an action step in files and data: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Path. Second parameter: Variable for contents. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Time of day at 08:00, then Read file to variable with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Read file to variable: first field is Path. Second field is Variable for contents. A relative path is resolved under Download/MDAuto.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Read file to variable with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Read file to variable after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. A relative path is resolved under Download/MDAuto.

## If it does not work

If Read file to variable fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Path.
