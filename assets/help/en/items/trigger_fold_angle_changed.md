# Fold angle changed

- Type: Trigger (`fold_angle_changed`)
- Category: sensors
- Parameter: Optional: degrees threshold crossing, e.g. 90
- Second parameter: Not used

## What it does

As a trigger, Fold angle changed watches for this sensors event and runs the macro actions in order as soon as it occurs. Parameter: Optional: degrees threshold crossing, e.g. 90. Permissions: Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed. Example macro: trigger Fold angle changed with parameter 90, then add a short Vibrate so you feel it worked. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Fold angle changed: first field is Optional: degrees threshold crossing, e.g. 90. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed.

## Example

Example macro: trigger Fold angle changed with parameter 90, then add a short Vibrate so you feel it worked. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Fold angle changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: degrees threshold crossing, e.g. 90) really matches the event. The run log shows each firing and each skipped constraint.
