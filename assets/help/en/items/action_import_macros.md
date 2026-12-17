# Import macros from file

- Type: Action (`import_macros`)
- Category: files-data
- Parameter: File path (relative = Download/MDAuto; MDAuto or foreign macro JSON)
- Second parameter: Optional: variable for import summary

## What it does

Import macros from file does this files and data job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: File path (relative = Download/MDAuto; MDAuto or foreign macro JSON). Second parameter: Optional: variable for import summary. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Time of day at 08:00, then Import macros from file with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Import macros from file: first field is File path (relative = Download/MDAuto; MDAuto or foreign macro JSON). Second field is Optional: variable for import summary. A relative path is resolved under Download/MDAuto.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Import macros from file with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Import macros from file after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. A relative path is resolved under Download/MDAuto.

## If it does not work

If Import macros from file fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: File path (relative = Download/MDAuto; MDAuto or foreign macro JSON).
