# Capture next tap coordinates

- Type: Action (`capture_next_tap`)
- Category: screen-ui
- Parameter: Variable for x,y (default tap_xy; needs overlay)
- Second parameter: Optional: timeout seconds

## What it does

Add Capture next tap coordinates to a macro when you want this screen and UI automation step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Variable for x,y (default tap_xy; needs overlay). Second parameter: Optional: timeout seconds. Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then Capture next tap coordinates, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Capture next tap coordinates: first field is Variable for x,y (default tap_xy; needs overlay). Second field is Optional: timeout seconds. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then Capture next tap coordinates, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Capture next tap coordinates after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Capture next tap coordinates fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Variable for x,y (default tap_xy; needs overlay).
