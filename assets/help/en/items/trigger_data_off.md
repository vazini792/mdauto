# Data connection off

- Type: Trigger (`data_off`)
- Category: connectivity
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Data connection off is the starting point for connectivity automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: No parameter needed. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Data connection off with no parameter, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Data connection off: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Data connection off with no parameter, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Data connection off never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (No parameter needed) really matches the event. The run log shows each firing and each skipped constraint.
