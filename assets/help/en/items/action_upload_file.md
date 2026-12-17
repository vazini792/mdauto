# Upload file (HTTP)

- Type: Action (`upload_file`)
- Category: apps-web
- Parameter: https://... upload URL
- Second parameter: File path; optional |fieldName|variable

## What it does

Upload file (HTTP) is an action step in apps and web: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: https://... upload URL. Second parameter: File path; optional |fieldName|variable. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Time of day at 08:00, then Upload file (HTTP) with parameter https://example.com, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Upload file (HTTP): first field is https://... upload URL. Second field is File path; optional |fieldName|variable. Enter the value in exactly the format the hint shows.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Upload file (HTTP) with parameter https://example.com, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Upload file (HTTP) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Upload file (HTTP) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: https://... upload URL.
