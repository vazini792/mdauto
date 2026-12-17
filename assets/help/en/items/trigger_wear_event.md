# Wear OS event received

- Type: Trigger (`wear_event`)
- Category: connectivity
- Parameter: Optional: event name contains (companion app intent)
- Second parameter: Not used

## What it does

Wear OS event received is the starting point for connectivity automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: event name contains (companion app intent). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Wear OS event received, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Wear OS event received: first field is Optional: event name contains (companion app intent). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Wear OS event received, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Wear OS event received never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: event name contains (companion app intent)) really matches the event. The run log shows each firing and each skipped constraint.
