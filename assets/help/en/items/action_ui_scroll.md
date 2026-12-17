# Scroll UI element

- Type: Action (`ui_scroll`)
- Category: screen-ui
- Parameter: forward, backward, up, down, left, right (needs watcher accessibility)
- Second parameter: Not used

## What it does

Add Scroll UI element to a macro when you want this screen and UI automation step done automatically; steps run strictly top to bottom, so its position matters. Parameter: forward, backward, up, down, left, right (needs watcher accessibility). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 08:00, then Scroll UI element, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Scroll UI element: first field is forward, backward, up, down, left, right (needs watcher accessibility). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 08:00, then Scroll UI element, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Scroll UI element after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Scroll UI element fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: forward, backward, up, down, left, right (needs watcher accessibility).
