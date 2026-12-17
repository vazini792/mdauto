# Dock connected

- Type: Trigger (`dock_connected`)
- Category: device-battery
- Parameter: Optional: desk, car, or any
- Second parameter: Not used

## What it does

Dock connected is the starting point for device and battery automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: desk, car, or any. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Dock connected, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Dock connected: first field is Optional: desk, car, or any. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Dock connected, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Dock connected never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: desk, car, or any) really matches the event. The run log shows each firing and each skipped constraint.
