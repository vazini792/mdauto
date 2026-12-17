# Volume button long-press

- Type: Trigger (`volume_long_press`)
- Category: device-battery
- Parameter: up, down, or empty (needs MDAuto watcher accessibility)
- Second parameter: Not used

## What it does

Volume button long-press is the starting point for device and battery automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: up, down, or empty (needs MDAuto watcher accessibility). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Volume button long-press, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Volume button long-press: first field is up, down, or empty (needs MDAuto watcher accessibility). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Volume button long-press, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Volume button long-press never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (up, down, or empty (needs MDAuto watcher accessibility)) really matches the event. The run log shows each firing and each skipped constraint.
