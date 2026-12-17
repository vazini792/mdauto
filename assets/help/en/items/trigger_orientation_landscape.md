# Orientation landscape

- Type: Trigger (`orientation_landscape`)
- Category: sensors
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Orientation landscape starts a macro when this sensors event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: No parameter needed. Permissions: Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed. Example macro: trigger Orientation landscape with no parameter, then add a short Vibrate so you feel it worked. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Orientation landscape: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed.

## Example

Example macro: trigger Orientation landscape with no parameter, then add a short Vibrate so you feel it worked. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Orientation landscape never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (No parameter needed) really matches the event. The run log shows each firing and each skipped constraint.
