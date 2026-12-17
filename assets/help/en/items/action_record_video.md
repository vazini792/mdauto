# Record video

- Type: Action (`record_video`)
- Category: media
- Parameter: Optional: max seconds, e.g. 10
- Second parameter: Optional: variable for result

## What it does

Record video is an action step in media: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Optional: max seconds, e.g. 10. Second parameter: Optional: variable for result. Permissions: Needs camera permission; another app using the camera at the same moment will make it fail. Example macro: trigger Time of day at 08:00, then Record video with parameter 10, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Record video: first field is Optional: max seconds, e.g. 10. Second field is Optional: variable for result. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs camera permission; another app using the camera at the same moment will make it fail.

## Example

Example macro: trigger Time of day at 08:00, then Record video with parameter 10, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Record video after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Record video fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: max seconds, e.g. 10.
