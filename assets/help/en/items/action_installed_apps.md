# Installed apps

- Type: Action (`installed_apps`)
- Category: files-data
- Parameter: Variable for app list (default installed_apps)
- Second parameter: Optional: all to include system apps

## What it does

Add Installed apps to a macro when you want this files and data step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Variable for app list (default installed_apps). Second parameter: Optional: all to include system apps. Permissions: Needs usage access to see which app is in front or how much data was used. Example macro: trigger Time of day at 08:00, then Installed apps, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Installed apps: first field is Variable for app list (default installed_apps). Second field is Optional: all to include system apps. Enter the value in exactly the format the hint shows.

## Permissions

Needs usage access to see which app is in front or how much data was used.

## Example

Example macro: trigger Time of day at 08:00, then Installed apps, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Installed apps after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Installed apps fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable for app list (default installed_apps).
