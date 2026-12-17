# Weather condition

- Type: Trigger (`weather_changed`)
- Category: location-calendar
- Parameter: lat,lon|clear/cloudy/rain/snow/storm/fog (Open-Meteo, no key)
- Second parameter: Not used

## What it does

Weather condition starts a macro when this location and calendar event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: lat,lon|clear/cloudy/rain/snow/storm/fog (Open-Meteo, no key). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Weather condition, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Weather condition: first field is lat,lon|clear/cloudy/rain/snow/storm/fog (Open-Meteo, no key). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Weather condition, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Weather condition never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (lat,lon|clear/cloudy/rain/snow/storm/fog (Open-Meteo, no key)) really matches the event. The run log shows each firing and each skipped constraint.
