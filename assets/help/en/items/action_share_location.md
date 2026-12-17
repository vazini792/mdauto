# Share location

- Type: Action (`share_location`)
- Category: location-calendar
- Parameter: Optional: text before the maps link
- Second parameter: Optional: app package to share with directly

## What it does

Share location is an action step in location and calendar: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Optional: text before the maps link. Second parameter: Optional: app package to share with directly. Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger Time of day at 08:00, then Share location, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Share location: first field is Optional: text before the maps link. Second field is Optional: app package to share with directly. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger Time of day at 08:00, then Share location, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Share location after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Share location fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: text before the maps link.
