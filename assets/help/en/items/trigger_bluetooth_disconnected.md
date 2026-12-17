# Bluetooth device disconnected

- Type: Trigger (`bluetooth_disconnected`)
- Category: connectivity
- Parameter: Optional: device name contains
- Second parameter: Not used

## What it does

Bluetooth device disconnected is the starting point for connectivity automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: device name contains. Permissions: Needs Bluetooth permission; scanning for nearby devices also needs location on many Android versions. Example macro: trigger Bluetooth device disconnected, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Bluetooth device disconnected: first field is Optional: device name contains. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs Bluetooth permission; scanning for nearby devices also needs location on many Android versions.

## Example

Example macro: trigger Bluetooth device disconnected, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Bluetooth device disconnected never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: device name contains) really matches the event. The run log shows each firing and each skipped constraint.
