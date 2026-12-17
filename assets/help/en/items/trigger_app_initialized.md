# App initialised / updated

- Type: Trigger (`app_initialized`)
- Category: system
- Parameter: No parameter needed (fires once per app version)
- Second parameter: Not used

## What it does

App initialised / updated is the starting point for system state automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: No parameter needed (fires once per app version). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger App initialised / updated with no parameter, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure App initialised / updated: first field is No parameter needed (fires once per app version). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger App initialised / updated with no parameter, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If App initialised / updated never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (No parameter needed (fires once per app version)) really matches the event. The run log shows each firing and each skipped constraint.
