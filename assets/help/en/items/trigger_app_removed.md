# App removed

- Type: Trigger (`app_removed`)
- Category: apps-notifications
- Parameter: Optional: package name(s), comma-separated
- Second parameter: Not used

## What it does

As a trigger, App removed watches for this apps and notifications event and runs the macro actions in order as soon as it occurs. Parameter: Optional: package name(s), comma-separated. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger App removed, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure App removed: first field is Optional: package name(s), comma-separated. The second field is not used for this item, so leave it empty. Separate several values with commas. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger App removed, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Separate several values with commas. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If App removed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: package name(s), comma-separated) really matches the event. The run log shows each firing and each skipped constraint.
