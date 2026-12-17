# Drawer opened/closed

- Type: Trigger (`drawer_changed`)
- Category: screen-ui
- Parameter: opened, closed, or empty
- Second parameter: Not used

## What it does

Drawer opened/closed starts a macro when this screen and UI automation event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: opened, closed, or empty. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Drawer opened/closed, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Drawer opened/closed: first field is opened, closed, or empty. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Drawer opened/closed, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Drawer opened/closed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (opened, closed, or empty) really matches the event. The run log shows each firing and each skipped constraint.
