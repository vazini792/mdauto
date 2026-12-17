# Light below lux

- Type: Trigger (`light_below`)
- Category: sensors
- Parameter: Lux, e.g. 100
- Second parameter: Not used

## What it does

Light below lux is the starting point for sensors automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Lux, e.g. 100. Permissions: Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed. Example macro: trigger Light below lux with parameter 100, then add a short Vibrate so you feel it worked. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Light below lux: first field is Lux, e.g. 100. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed.

## Example

Example macro: trigger Light below lux with parameter 100, then add a short Vibrate so you feel it worked. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Light below lux never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Lux, e.g. 100) really matches the event. The run log shows each firing and each skipped constraint.
