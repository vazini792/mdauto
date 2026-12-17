# Time of day

- Type: Trigger (`time`)
- Category: manual-time
- Parameter: Time HH:MM, e.g. 08:30
- Second parameter: Not used

## What it does

Time of day is the starting point for time and manual starts automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Time HH:MM, e.g. 08:30. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day with parameter 08:30, then add a spoken greeting with Text to speech. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Time of day: first field is Time HH:MM, e.g. 08:30. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day with parameter 08:30, then add a spoken greeting with Text to speech. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Time of day never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Time HH:MM, e.g. 08:30) really matches the event. The run log shows each firing and each skipped constraint.
