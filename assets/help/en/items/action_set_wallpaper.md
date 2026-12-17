# Set wallpaper

- Type: Action (`set_wallpaper`)
- Category: device-settings
- Parameter: Image file path (relative = Download/MDAuto) or https URL
- Second parameter: Not used

## What it does

Add Set wallpaper to a macro when you want this device settings step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Image file path (relative = Download/MDAuto) or https URL. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Time of day at 08:00, then Set wallpaper with parameter https://example.com, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set wallpaper: first field is Image file path (relative = Download/MDAuto) or https URL. The second field is not used for this item, so leave it empty. A relative path is resolved under Download/MDAuto.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Time of day at 08:00, then Set wallpaper with parameter https://example.com, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set wallpaper after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. A relative path is resolved under Download/MDAuto.

## If it does not work

If Set wallpaper fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Image file path (relative = Download/MDAuto) or https URL.
