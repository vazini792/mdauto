# Camera circle overlay

- Type: Action (`camera_circle`)
- Category: screen-ui
- Parameter: Seconds, e.g. 5; or off (needs overlay permission)
- Second parameter: Optional: colour #RRGGBB

## What it does

Camera circle overlay does this screen and UI automation job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Seconds, e.g. 5; or off (needs overlay permission). Second parameter: Optional: colour #RRGGBB. Permissions: Needs camera permission; another app using the camera at the same moment will make it fail. Example macro: trigger Time of day at 08:00, then Camera circle overlay with parameter 5, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Camera circle overlay: first field is Seconds, e.g. 5; or off (needs overlay permission). Second field is Optional: colour #RRGGBB. Enter the value in exactly the format the hint shows.

## Permissions

Needs camera permission; another app using the camera at the same moment will make it fail.

## Example

Example macro: trigger Time of day at 08:00, then Camera circle overlay with parameter 5, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Camera circle overlay after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Camera circle overlay fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Seconds, e.g. 5; or off (needs overlay permission).
