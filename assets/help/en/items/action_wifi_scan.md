# Wi-Fi scan

- Type: Action (`wifi_scan`)
- Category: files-data
- Parameter: Variable for networks (default wifi_networks; needs location permission)
- Second parameter: Not used

## What it does

Add Wi-Fi scan to a macro when you want this files and data step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Variable for networks (default wifi_networks; needs location permission). Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger Time of day at 08:00, then Wi-Fi scan, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Wi-Fi scan: first field is Variable for networks (default wifi_networks; needs location permission). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger Time of day at 08:00, then Wi-Fi scan, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Wi-Fi scan after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Wi-Fi scan fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable for networks (default wifi_networks; needs location permission).
