# Kill background

- Type: Action (`kill_background`)
- Category: device-settings
- Parameter: Optional: package name; empty = all user apps
- Second parameter: Not used

## What it does

Add Kill background to a macro when you want this device settings step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Optional: package name; empty = all user apps. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Kill background, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Kill background: first field is Optional: package name; empty = all user apps. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Kill background, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Kill background after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Kill background fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Optional: package name; empty = all user apps.
