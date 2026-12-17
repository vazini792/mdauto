# Take photo (camera app)

- Type: Action (`take_photo`)
- Category: media
- Parameter: No parameter; opens camera app to confirm
- Second parameter: Not used

## What it does

Add Take photo (camera app) to a macro when you want this media step done automatically; steps run strictly top to bottom, so its position matters. Parameter: No parameter; opens camera app to confirm. Permissions: Needs camera permission; another app using the camera at the same moment will make it fail. Example macro: trigger Time of day at 08:00, then Take photo (camera app) with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Take photo (camera app): first field is No parameter; opens camera app to confirm. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs camera permission; another app using the camera at the same moment will make it fail.

## Example

Example macro: trigger Time of day at 08:00, then Take photo (camera app) with no parameter, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Take photo (camera app) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Take photo (camera app) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: No parameter; opens camera app to confirm.
