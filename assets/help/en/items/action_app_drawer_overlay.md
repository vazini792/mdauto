# App drawer overlay

- Type: Action (`app_drawer_overlay`)
- Category: screen-ui
- Parameter: Optional: filter text contains (needs overlay permission)
- Second parameter: Not used

## What it does

Add App drawer overlay to a macro when you want this screen and UI automation step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Optional: filter text contains (needs overlay permission). Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Time of day at 08:00, then App drawer overlay, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure App drawer overlay: first field is Optional: filter text contains (needs overlay permission). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Time of day at 08:00, then App drawer overlay, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put App drawer overlay after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If App drawer overlay fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: filter text contains (needs overlay permission).
