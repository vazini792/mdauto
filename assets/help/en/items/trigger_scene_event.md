# Scene button tapped

- Type: Trigger (`scene_event`)
- Category: screen-ui
- Parameter: Optional: button label contains
- Second parameter: Not used

## What it does

Scene button tapped starts a macro when this screen and UI automation event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: button label contains. Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Scene button tapped, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Scene button tapped: first field is Optional: button label contains. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Scene button tapped, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Scene button tapped never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: button label contains) really matches the event. The run log shows each firing and each skipped constraint.
