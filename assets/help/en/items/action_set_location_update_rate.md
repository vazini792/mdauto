# Set location update rate

- Type: Action (`set_location_update_rate`)
- Category: location-calendar
- Parameter: Seconds between location updates, e.g. 30; optional |metres
- Second parameter: Not used

## What it does

Add Set location update rate to a macro when you want this location and calendar step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Seconds between location updates, e.g. 30; optional |metres. Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger Time of day at 08:00, then Set location update rate with parameter 30, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Set location update rate: first field is Seconds between location updates, e.g. 30; optional |metres. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger Time of day at 08:00, then Set location update rate with parameter 30, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Set location update rate after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Set location update rate fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Seconds between location updates, e.g. 30; optional |metres.
