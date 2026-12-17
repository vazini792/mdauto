# Cell tower changed

- Type: Trigger (`cell_tower_changed`)
- Category: connectivity
- Parameter: Optional: cell id contains (needs location permission)
- Second parameter: Not used

## What it does

Cell tower changed is the starting point for connectivity automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: cell id contains (needs location permission). Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger Cell tower changed, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Cell tower changed: first field is Optional: cell id contains (needs location permission). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger Cell tower changed, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Cell tower changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: cell id contains (needs location permission)) really matches the event. The run log shows each firing and each skipped constraint.
