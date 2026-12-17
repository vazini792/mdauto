# Immersive fullscreen

- Type: Action (`immersive_mode`)
- Category: screen-ui
- Parameter: Seconds to stay fullscreen, e.g. 30 (tap exits)
- Second parameter: Not used

## What it does

Add Immersive fullscreen to a macro when you want this screen and UI automation step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Seconds to stay fullscreen, e.g. 30 (tap exits). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Immersive fullscreen with parameter 30 (tap exits, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Immersive fullscreen: first field is Seconds to stay fullscreen, e.g. 30 (tap exits). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Immersive fullscreen with parameter 30 (tap exits, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Immersive fullscreen after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Immersive fullscreen fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Seconds to stay fullscreen, e.g. 30 (tap exits).
