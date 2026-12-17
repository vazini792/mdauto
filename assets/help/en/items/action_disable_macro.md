# Disable macro

- Type: Action (`disable_macro`)
- Category: macro-control
- Parameter: Macro name or id
- Second parameter: Not used

## What it does

Add Disable macro to a macro when you want this macro control step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Macro name or id. Permissions: Needs Bluetooth permission; scanning for nearby devices also needs location on many Android versions. Example macro: trigger Time of day at 08:00, then Disable macro with parameter My macro, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Disable macro: first field is Macro name or id. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs Bluetooth permission; scanning for nearby devices also needs location on many Android versions.

## Example

Example macro: trigger Time of day at 08:00, then Disable macro with parameter My macro, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Disable macro after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Enter the value in exactly the format the hint shows.

## If it does not work

If Disable macro fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Macro name or id.
