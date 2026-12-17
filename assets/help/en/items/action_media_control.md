# Media play/pause/next/prev

- Type: Action (`media_control`)
- Category: media
- Parameter: play, pause, toggle, next, prev, stop
- Second parameter: Not used

## What it does

Media play/pause/next/prev is an action step in media: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: play, pause, toggle, next, prev, stop. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Media play/pause/next/prev, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Media play/pause/next/prev: first field is play, pause, toggle, next, prev, stop. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Media play/pause/next/prev, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Media play/pause/next/prev after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Media play/pause/next/prev fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: play, pause, toggle, next, prev, stop.
