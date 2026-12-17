# Floating button tapped

- Type: Trigger (`floating_button`)
- Category: system
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Floating button tapped starts a macro when this system state event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: No parameter needed. Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Floating button tapped with no parameter, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Floating button tapped: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Floating button tapped with no parameter, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Floating button tapped never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (No parameter needed) really matches the event. The run log shows each firing and each skipped constraint.
