# Swipe from screen edge

- Type: Trigger (`swipe_gesture`)
- Category: screen-ui
- Parameter: Edge: left, right, top, bottom (needs overlay permission)
- Second parameter: Not used

## What it does

Swipe from screen edge starts a macro when this screen and UI automation event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Edge: left, right, top, bottom (needs overlay permission). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Swipe from screen edge, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Swipe from screen edge: first field is Edge: left, right, top, bottom (needs overlay permission). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Swipe from screen edge, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Swipe from screen edge never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Edge: left, right, top, bottom (needs overlay permission)) really matches the event. The run log shows each firing and each skipped constraint.
