# Weather is

- Type: Constraint (`weather_is`)
- Category: location-calendar
- Parameter: lat,lon|clear/cloudy/rain/snow/storm/fog (cached 15 min)
- Second parameter: Not used

## What it does

Weather is is a constraint in location and calendar: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: lat,lon|clear/cloudy/rain/snow/storm/fog (cached 15 min). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Weather is, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Weather is: first field is lat,lon|clear/cloudy/rain/snow/storm/fog (cached 15 min). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Weather is, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If the macro seems to do nothing, Weather is may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (lat,lon|clear/cloudy/rain/snow/storm/fog (cached 15 min)).
