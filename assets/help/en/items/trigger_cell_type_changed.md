# Cell network type changed

- Type: Trigger (`cell_type_changed`)
- Category: connectivity
- Parameter: Optional: 2g, 3g, 4g, 5g, or empty for any change
- Second parameter: Not used

## What it does

Cell network type changed is the starting point for connectivity automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: 2g, 3g, 4g, 5g, or empty for any change. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Cell network type changed, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Cell network type changed: first field is Optional: 2g, 3g, 4g, 5g, or empty for any change. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Cell network type changed, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Cell network type changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: 2g, 3g, 4g, 5g, or empty for any change) really matches the event. The run log shows each firing and each skipped constraint.
