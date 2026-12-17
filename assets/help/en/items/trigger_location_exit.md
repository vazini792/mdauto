# Leave location radius

- Type: Trigger (`location_exit`)
- Category: location-calendar
- Parameter: lat,lon,radiusMeters e.g. 35.6892,51.3890,200
- Second parameter: Not used

## What it does

Leave location radius starts a macro when this location and calendar event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: lat,lon,radiusMeters e.g. 35.6892,51.3890,200. Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger Leave location radius with parameter 35.6892,51.3890,200, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Leave location radius: first field is lat,lon,radiusMeters e.g. 35.6892,51.3890,200. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger Leave location radius with parameter 35.6892,51.3890,200, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Leave location radius never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (lat,lon,radiusMeters e.g. 35.6892,51.3890,200) really matches the event. The run log shows each firing and each skipped constraint.
