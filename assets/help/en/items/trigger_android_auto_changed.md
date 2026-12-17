# Android Auto / car mode changed

- Type: Trigger (`android_auto_changed`)
- Category: connectivity
- Parameter: on, off, or empty for either
- Second parameter: Not used

## What it does

As a trigger, Android Auto / car mode changed watches for this connectivity event and runs the macro actions in order as soon as it occurs. Parameter: on, off, or empty for either. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Android Auto / car mode changed with parameter on, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Android Auto / car mode changed: first field is on, off, or empty for either. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Android Auto / car mode changed with parameter on, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Android Auto / car mode changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (on, off, or empty for either) really matches the event. The run log shows each firing and each skipped constraint.
