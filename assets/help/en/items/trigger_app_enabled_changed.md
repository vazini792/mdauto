# App enabled/disabled

- Type: Trigger (`app_enabled_changed`)
- Category: apps-notifications
- Parameter: Optional: package|enabled or package|disabled
- Second parameter: Not used

## What it does

App enabled/disabled is the starting point for apps and notifications automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: package|enabled or package|disabled. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger App enabled/disabled, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure App enabled/disabled: first field is Optional: package|enabled or package|disabled. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger App enabled/disabled, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If App enabled/disabled never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: package|enabled or package|disabled) really matches the event. The run log shows each firing and each skipped constraint.
