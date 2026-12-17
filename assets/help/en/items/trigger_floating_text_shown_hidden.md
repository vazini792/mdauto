# Floating text shown/hidden

- Type: Trigger (`floating_text_shown_hidden`)
- Category: screen-ui
- Parameter: shown, hidden, or empty for either
- Second parameter: Not used

## What it does

Floating text shown/hidden starts a macro when this screen and UI automation event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: shown, hidden, or empty for either. Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Floating text shown/hidden, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Floating text shown/hidden: first field is shown, hidden, or empty for either. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Floating text shown/hidden, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Floating text shown/hidden never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (shown, hidden, or empty for either) really matches the event. The run log shows each firing and each skipped constraint.
