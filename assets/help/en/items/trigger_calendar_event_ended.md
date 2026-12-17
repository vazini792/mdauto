# Calendar event ended

- Type: Trigger (`calendar_event_ended`)
- Category: location-calendar
- Parameter: Optional: title contains (needs Calendar permission)
- Second parameter: Not used

## What it does

Calendar event ended starts a macro when this location and calendar event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: title contains (needs Calendar permission). Permissions: Needs calendar permission to read or add events. Example macro: trigger Calendar event ended, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Calendar event ended: first field is Optional: title contains (needs Calendar permission). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs calendar permission to read or add events.

## Example

Example macro: trigger Calendar event ended, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Calendar event ended never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: title contains (needs Calendar permission)) really matches the event. The run log shows each firing and each skipped constraint.
