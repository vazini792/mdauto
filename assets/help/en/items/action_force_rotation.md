# Force screen rotation

- Type: Action (`force_rotation`)
- Category: screen-ui
- Parameter: portrait, landscape, reverse_portrait, reverse_landscape, auto (needs overlay)
- Second parameter: Not used

## What it does

Force screen rotation is an action step in screen and UI automation: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: portrait, landscape, reverse_portrait, reverse_landscape, auto (needs overlay). Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Time of day at 08:00, then Force screen rotation, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Force screen rotation: first field is portrait, landscape, reverse_portrait, reverse_landscape, auto (needs overlay). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Time of day at 08:00, then Force screen rotation, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Force screen rotation after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Force screen rotation fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: portrait, landscape, reverse_portrait, reverse_landscape, auto (needs overlay).
