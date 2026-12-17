# Show/hide scene overlay

- Type: Action (`scene_show`)
- Category: screen-ui
- Parameter: Title|text|button1,button2 or off (needs overlay permission)
- Second parameter: Optional: variable for tapped button

## What it does

Show/hide scene overlay is an action step in screen and UI automation: when the macro reaches it, MDAuto performs it and then moves to the next step below it. Parameter: Title|text|button1,button2 or off (needs overlay permission). Second parameter: Optional: variable for tapped button. Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Time of day at 08:00, then Show/hide scene overlay, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Show/hide scene overlay: first field is Title|text|button1,button2 or off (needs overlay permission). Second field is Optional: variable for tapped button. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Time of day at 08:00, then Show/hide scene overlay, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Show/hide scene overlay after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Show/hide scene overlay fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Title|text|button1,button2 or off (needs overlay permission).
