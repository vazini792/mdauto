# Calendar event starting soon

- Type: Trigger (`calendar_soon`)
- Category: location-calendar
- Parameter: Minutes before|optional title-contains, e.g. 15
- Second parameter: Not used

## What it does

Calendar event starting soon is the starting point for location and calendar automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Minutes before|optional title-contains, e.g. 15. Permissions: Needs calendar permission to read or add events. Example macro: trigger Calendar event starting soon with parameter 15, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Calendar event starting soon: first field is Minutes before|optional title-contains, e.g. 15. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

Needs calendar permission to read or add events.

## Example

Example macro: trigger Calendar event starting soon with parameter 15, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If Calendar event starting soon never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Minutes before|optional title-contains, e.g. 15) really matches the event. The run log shows each firing and each skipped constraint.
