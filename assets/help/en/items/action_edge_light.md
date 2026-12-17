# Edge light overlay

- Type: Action (`edge_light`)
- Category: screen-ui
- Parameter: Seconds, e.g. 5; or off (needs overlay permission)
- Second parameter: Optional: colour #RRGGBB

## What it does

Edge light overlay is an action step in screen and UI automation: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Seconds, e.g. 5; or off (needs overlay permission). Second parameter: Optional: colour #RRGGBB. Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Time of day at 08:00, then Edge light overlay with parameter 5, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Edge light overlay: first field is Seconds, e.g. 5; or off (needs overlay permission). Second field is Optional: colour #RRGGBB. Enter the value in exactly the format the hint shows.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Time of day at 08:00, then Edge light overlay with parameter 5, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Edge light overlay after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Edge light overlay fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Seconds, e.g. 5; or off (needs overlay permission).
