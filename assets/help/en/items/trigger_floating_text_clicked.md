# Floating text tapped

- Type: Trigger (`floating_text_clicked`)
- Category: screen-ui
- Parameter: Optional: floating text contains (needs overlay permission)
- Second parameter: Not used

## What it does

As a trigger, Floating text tapped watches for this screen and UI automation event and runs the macro actions in order as soon as it occurs. Parameter: Optional: floating text contains (needs overlay permission). Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Floating text tapped, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Floating text tapped: first field is Optional: floating text contains (needs overlay permission). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Floating text tapped, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Floating text tapped never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: floating text contains (needs overlay permission)) really matches the event. The run log shows each firing and each skipped constraint.
