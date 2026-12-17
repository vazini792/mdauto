# Bluetooth beacon seen

- Type: Trigger (`ble_beacon_seen`)
- Category: connectivity
- Parameter: Device name, MAC, or service UUID contains (needs Bluetooth scan + location)
- Second parameter: Not used

## What it does

Bluetooth beacon seen is the starting point for connectivity automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Device name, MAC, or service UUID contains (needs Bluetooth scan + location). Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger Bluetooth beacon seen, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Bluetooth beacon seen: first field is Device name, MAC, or service UUID contains (needs Bluetooth scan + location). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger Bluetooth beacon seen, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If Bluetooth beacon seen never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Device name, MAC, or service UUID contains (needs Bluetooth scan + location)) really matches the event. The run log shows each firing and each skipped constraint.
