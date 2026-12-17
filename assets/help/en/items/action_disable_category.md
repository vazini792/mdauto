# Disable category

- Type: Action (`disable_category`)
- Category: macro-control
- Parameter: Category name (comma-separated for several)
- Second parameter: Not used

## What it does

Add Disable category to a macro when you want this macro control step done automatically; steps run strictly top to bottom, so its position matters. Parameter: Category name (comma-separated for several). Permissions: Needs Bluetooth permission; scanning for nearby devices also needs location on many Android versions. Example macro: trigger Time of day at 08:00, then Disable category, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Configuration

Configure Disable category: first field is Category name (comma-separated for several). The second field is not used for this item, so leave it empty. Separate several values with commas.

## Permissions

Needs Bluetooth permission; scanning for nearby devices also needs location on many Android versions.

## Example

Example macro: trigger Time of day at 08:00, then Disable category, then a Toast saying Done at {time}. Test-run it once and read the run log to confirm the step succeeded.

## Tip

Tip: because actions run in order, put Disable category after any step that prepares its input (for example setting a variable it uses) and before steps that depend on its result. Separate several values with commas.

## If it does not work

If Disable category fails, the run log records the reason (missing permission, bad parameter format, or the target app/device being unavailable) and the macro continues with the next step unless you stop it. Check the parameter format: Category name (comma-separated for several).
