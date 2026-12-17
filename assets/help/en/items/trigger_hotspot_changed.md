# Hotspot on/off

- Type: Trigger (`hotspot_changed`)
- Category: connectivity
- Parameter: on, off, or empty (state read may need Shizuku/root on some devices)
- Second parameter: Not used

## What it does

Hotspot on/off starts a macro when this connectivity event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: on, off, or empty (state read may need Shizuku/root on some devices). Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Hotspot on/off with parameter on, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Hotspot on/off: first field is on, off, or empty (state read may need Shizuku/root on some devices). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Hotspot on/off with parameter on, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Hotspot on/off never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (on, off, or empty (state read may need Shizuku/root on some devices)) really matches the event. The run log shows each firing and each skipped constraint.
