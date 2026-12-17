# Terminal shared-storage setup

- Type: Action (`terminal_storage_setup`)
- Category: terminal-code
- Parameter: setup, request (permission), all_files (settings), status, or remove (symlinks only)
- Second parameter: Optional: variable for status

## What it does

Terminal shared-storage setup does this terminal and code job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: setup, request (permission), all_files (settings), status, or remove (symlinks only). Second parameter: Optional: variable for status. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Time of day at 08:00, then Terminal shared-storage setup, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Terminal shared-storage setup: first field is setup, request (permission), all_files (settings), status, or remove (symlinks only). Second field is Optional: variable for status. Enter the value in exactly the format the hint shows.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Terminal shared-storage setup, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Terminal shared-storage setup after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Terminal shared-storage setup fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: setup, request (permission), all_files (settings), status, or remove (symlinks only).
