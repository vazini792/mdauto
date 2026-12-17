# Keyboard opened/closed

- Type: Trigger (`keyboard_changed`)
- Category: screen-ui
- Parameter: opened, closed, or empty (needs MDAuto watcher accessibility)
- Second parameter: Not used

## What it does

As a trigger, Keyboard opened/closed watches for this screen and UI automation event and runs the macro actions in order as soon as it occurs. Parameter: opened, closed, or empty (needs MDAuto watcher accessibility). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Keyboard opened/closed, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Keyboard opened/closed: first field is opened, closed, or empty (needs MDAuto watcher accessibility). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Keyboard opened/closed, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Keyboard opened/closed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (opened, closed, or empty (needs MDAuto watcher accessibility)) really matches the event. The run log shows each firing and each skipped constraint.
