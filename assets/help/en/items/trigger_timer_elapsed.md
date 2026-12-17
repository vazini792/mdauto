# Timer elapsed

- Type: Trigger (`timer_elapsed`)
- Category: manual-time
- Parameter: Duration e.g. 90, 90s, 5m, 1h; optional |repeat (armed when the macro is enabled/saved)
- Second parameter: Not used

## What it does

Timer elapsed starts a macro when this time and manual starts event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Duration e.g. 90, 90s, 5m, 1h; optional |repeat (armed when the macro is enabled/saved). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Timer elapsed with parameter 90, 90s, 5m, 1h, then add a spoken greeting with Text to speech. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Timer elapsed: first field is Duration e.g. 90, 90s, 5m, 1h; optional |repeat (armed when the macro is enabled/saved). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Timer elapsed with parameter 90, 90s, 5m, 1h, then add a spoken greeting with Text to speech. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Timer elapsed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Duration e.g. 90, 90s, 5m, 1h; optional |repeat (armed when the macro is enabled/saved)) really matches the event. The run log shows each firing and each skipped constraint.
