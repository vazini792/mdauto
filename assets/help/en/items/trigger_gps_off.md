# GPS/location off

- Type: Trigger (`gps_off`)
- Category: location-calendar
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

GPS/location off is the starting point for location and calendar automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: No parameter needed. Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger GPS/location off with no parameter, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure GPS/location off: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger GPS/location off with no parameter, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If GPS/location off never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (No parameter needed) really matches the event. The run log shows each firing and each skipped constraint.
