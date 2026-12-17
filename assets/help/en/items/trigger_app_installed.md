# App installed

- Type: Trigger (`app_installed`)
- Category: apps-notifications
- Parameter: Optional: package name(s), comma-separated
- Second parameter: Not used

## What it does

App installed starts a macro when this apps and notifications event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: package name(s), comma-separated. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger App installed, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure App installed: first field is Optional: package name(s), comma-separated. The second field is not used for this item, so leave it empty. Separate several values with commas. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger App installed, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Separate several values with commas. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If App installed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: package name(s), comma-separated) really matches the event. The run log shows each firing and each skipped constraint.
