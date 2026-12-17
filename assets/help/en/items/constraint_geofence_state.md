# Inside/outside geofence

- Type: Constraint (`geofence_state`)
- Category: location-calendar
- Parameter: lat,lon,radiusMeters|inside or |outside
- Second parameter: Not used

## What it does

Inside/outside geofence guards a macro with a location and calendar condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: lat,lon,radiusMeters|inside or |outside. Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger Time of day at 22:00, constraint Inside/outside geofence, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Inside/outside geofence: first field is lat,lon,radiusMeters|inside or |outside. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger Time of day at 22:00, constraint Inside/outside geofence, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If the macro seems to do nothing, Inside/outside geofence may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (lat,lon,radiusMeters|inside or |outside).
