# Show/hide macro drawer

- Type: Action (`drawer_show`)
- Category: screen-ui
- Parameter: on, off, or toggle (needs overlay permission)
- Second parameter: Optional: category filter

## What it does

Add Show/hide macro drawer to a macro when you want this screen and UI automation step done automatically; steps run strictly top to bottom, so its position matters. Parameter: on, off, or toggle (needs overlay permission). Second parameter: Optional: category filter. Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Time of day at 08:00, then Show/hide macro drawer with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Show/hide macro drawer: first field is on, off, or toggle (needs overlay permission). Second field is Optional: category filter. Enter the value in exactly the format the hint shows.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Time of day at 08:00, then Show/hide macro drawer with parameter on, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Show/hide macro drawer after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Show/hide macro drawer fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: on, off, or toggle (needs overlay permission).
