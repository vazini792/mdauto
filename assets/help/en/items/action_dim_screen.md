# Dim screen

- Type: Action (`dim_screen`)
- Category: device-settings
- Parameter: Dim overlay percent 0-100, or off (needs overlay permission)
- Second parameter: Not used

## What it does

Add Dim screen to a macro when you want this device settings step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Dim overlay percent 0-100, or off (needs overlay permission). Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Time of day at 08:00, then Dim screen, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Dim screen: first field is Dim overlay percent 0-100, or off (needs overlay permission). The second field is not used for this item, so leave it empty. Percent values must stay between 0 and 100.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Time of day at 08:00, then Dim screen, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Dim screen after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Percent values must stay between 0 and 100.

## If it does not work

If Dim screen fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Dim overlay percent 0-100, or off (needs overlay permission).
