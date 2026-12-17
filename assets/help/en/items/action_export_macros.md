# Export macros to file

- Type: Action (`export_macros`)
- Category: files-data
- Parameter: File path (relative = Download/MDAuto)
- Second parameter: Optional: variable for result

## What it does

Add Export macros to file to a macro when you want this files and data step done automatically; steps run strictly top to bottom, so its position matters. Parameter: File path (relative = Download/MDAuto). Second parameter: Optional: variable for result. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Time of day at 08:00, then Export macros to file with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Export macros to file: first field is File path (relative = Download/MDAuto). Second field is Optional: variable for result. A relative path is resolved under Download/MDAuto.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Export macros to file with parameter notes.txt, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Export macros to file after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. A relative path is resolved under Download/MDAuto.

## If it does not work

If Export macros to file fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: File path (relative = Download/MDAuto).
