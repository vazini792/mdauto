# USB tethering on/off

- Type: Trigger (`usb_tethering_changed`)
- Category: connectivity
- Parameter: on, off, or empty for either
- Second parameter: Not used

## What it does

USB tethering on/off is the starting point for connectivity automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: on, off, or empty for either. Permissions: Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why. Example macro: trigger USB tethering on/off with parameter on, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure USB tethering on/off: first field is on, off, or empty for either. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why.

## Example

Example macro: trigger USB tethering on/off with parameter on, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If USB tethering on/off never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (on, off, or empty for either) really matches the event. The run log shows each firing and each skipped constraint.
