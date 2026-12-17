# Enter location radius

- Type: Trigger (`location_enter`)
- Category: location-calendar
- Parameter: lat,lon,radiusMeters e.g. 35.6892,51.3890,200
- Second parameter: Not used

## What it does

Enter location radius is the starting point for location and calendar automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: lat,lon,radiusMeters e.g. 35.6892,51.3890,200. Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger Enter location radius with parameter 35.6892,51.3890,200, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Enter location radius: first field is lat,lon,radiusMeters e.g. 35.6892,51.3890,200. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger Enter location radius with parameter 35.6892,51.3890,200, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Enter location radius never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (lat,lon,radiusMeters e.g. 35.6892,51.3890,200) really matches the event. The run log shows each firing and each skipped constraint.
