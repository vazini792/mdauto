# Gesture swipe/tap (accessibility)

- Type: Action (`gesture_swipe`)
- Category: screen-ui
- Parameter: x1,y1,x2,y2 or tap:x,y (pixels or %; needs watcher accessibility)
- Second parameter: Optional: duration ms

## What it does

Add Gesture swipe/tap (accessibility) to a macro when you want this screen and UI automation step done automatically; steps run strictly top to bottom, so its position matters. Parameter: x1,y1,x2,y2 or tap:x,y (pixels or %; needs watcher accessibility). Second parameter: Optional: duration ms. Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then Gesture swipe/tap (accessibility), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Gesture swipe/tap (accessibility): first field is x1,y1,x2,y2 or tap:x,y (pixels or %; needs watcher accessibility). Second field is Optional: duration ms. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then Gesture swipe/tap (accessibility), then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Gesture swipe/tap (accessibility) after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Gesture swipe/tap (accessibility) fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: x1,y1,x2,y2 or tap:x,y (pixels or %; needs watcher accessibility).
