# Disable/enable camera (admin)

- Type: Action (`disable_camera`)
- Category: device-settings
- Parameter: on = disable camera, off = enable (needs device-admin watcher)
- Second parameter: Not used

## What it does

Add Disable/enable camera (admin) to a macro when you want this device settings step done automatically; steps run strictly top to bottom, so its position matters. Parameter: on = disable camera, off = enable (needs device-admin watcher). Permissions: Needs camera permission; another app using the camera at the same moment will make it fail. Example macro: trigger Time of day at 08:00, then Disable/enable camera (admin), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Disable/enable camera (admin): first field is on = disable camera, off = enable (needs device-admin watcher). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs camera permission; another app using the camera at the same moment will make it fail.

## Example

Example macro: trigger Time of day at 08:00, then Disable/enable camera (admin), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Disable/enable camera (admin) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Disable/enable camera (admin) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on = disable camera, off = enable (needs device-admin watcher).
