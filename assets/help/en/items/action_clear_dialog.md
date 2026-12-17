# Clear dialogs/overlays

- Type: Action (`clear_dialog`)
- Category: screen-ui
- Parameter: Optional: dialog, scene, drawer, floating, or empty for all
- Second parameter: Not used

## What it does

Add Clear dialogs/overlays to a macro when you want this screen and UI automation step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Optional: dialog, scene, drawer, floating, or empty for all. Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Time of day at 08:00, then Clear dialogs/overlays, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Clear dialogs/overlays: first field is Optional: dialog, scene, drawer, floating, or empty for all. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Time of day at 08:00, then Clear dialogs/overlays, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Clear dialogs/overlays after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Clear dialogs/overlays fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: dialog, scene, drawer, floating, or empty for all.
