# GPS/location off

- Type: Constraint (`gps_off`)
- Category: other
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

GPS/location off is a constraint in general automation: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: No parameter needed. Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger Time of day at 22:00, constraint GPS/location off with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure GPS/location off: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger Time of day at 22:00, constraint GPS/location off with no parameter, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Enter the value in exactly the format the hint shows.

## If it does not work

If the macro seems to do nothing, GPS/location off may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (No parameter needed).
