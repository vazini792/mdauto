# Create shortcut

- Type: Action (`create_shortcut`)
- Category: device-settings
- Parameter: Macro name or id
- Second parameter: Not used

## What it does

Add Create shortcut to a macro when you want this device settings step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Macro name or id. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 08:00, then Create shortcut with parameter My macro, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Create shortcut: first field is Macro name or id. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 08:00, then Create shortcut with parameter My macro, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Create shortcut after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Create shortcut fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Macro name or id.
