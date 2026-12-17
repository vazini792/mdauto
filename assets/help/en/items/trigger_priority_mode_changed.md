# Priority / DND mode changed

- Type: Trigger (`priority_mode_changed`)
- Category: device-battery
- Parameter: on, off, priority, silence, alarms, or empty for any change
- Second parameter: Not used

## What it does

Priority / DND mode changed starts a macro when this device and battery event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: on, off, priority, silence, alarms, or empty for any change. Permissions: Exact alarms need the alarms-and-reminders permission on newer Android. Example macro: trigger Priority / DND mode changed with parameter on, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Priority / DND mode changed: first field is on, off, priority, silence, alarms, or empty for any change. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Exact alarms need the alarms-and-reminders permission on newer Android.

## Example

Example macro: trigger Priority / DND mode changed with parameter on, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Priority / DND mode changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (on, off, priority, silence, alarms, or empty for any change) really matches the event. The run log shows each firing and each skipped constraint.
