# Sunrise

- Type: Trigger (`sunrise`)
- Category: manual-time
- Parameter: Optional: lat,lon[,offsetMinutes] - empty uses last known location; a single number is offset minutes
- Second parameter: Not used

## What it does

Sunrise starts a macro when this time and manual starts event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: lat,lon[,offsetMinutes] - empty uses last known location; a single number is offset minutes. Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger Sunrise with parameter 15, then add a spoken greeting with Text to speech. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Sunrise: first field is Optional: lat,lon[,offsetMinutes] - empty uses last known location; a single number is offset minutes. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger Sunrise with parameter 15, then add a spoken greeting with Text to speech. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Sunrise never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: lat,lon[,offsetMinutes] - empty uses last known location; a single number is offset minutes) really matches the event. The run log shows each firing and each skipped constraint.
