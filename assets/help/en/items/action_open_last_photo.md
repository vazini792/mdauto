# Open last photo

- Type: Action (`open_last_photo`)
- Category: media
- Parameter: Optional: package name of viewer app
- Second parameter: Not used

## What it does

Open last photo does this media job as one step of a macro. Put conditions (If) or a Wait before it if it must only happen sometimes or later. Parameter: Optional: package name of viewer app. Permissions: Needs camera permission; another app using the camera at the same moment will make it fail. Example macro: trigger Time of day at 08:00, then Open last photo, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Open last photo: first field is Optional: package name of viewer app. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs camera permission; another app using the camera at the same moment will make it fail.

## Example

Example macro: trigger Time of day at 08:00, then Open last photo, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Open last photo after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Open last photo fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: package name of viewer app.
