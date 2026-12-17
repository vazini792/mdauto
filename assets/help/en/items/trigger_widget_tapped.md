# Home-screen widget tapped

- Type: Trigger (`widget_tapped`)
- Category: system
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Home-screen widget tapped is the starting point for system state automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: No parameter needed. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Home-screen widget tapped with no parameter, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Home-screen widget tapped: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Home-screen widget tapped with no parameter, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Home-screen widget tapped never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (No parameter needed) really matches the event. The run log shows each firing and each skipped constraint.
