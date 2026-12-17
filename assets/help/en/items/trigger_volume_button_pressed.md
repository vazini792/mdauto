# Volume button pressed

- Type: Trigger (`volume_button_pressed`)
- Category: device-battery
- Parameter: up, down, or empty (needs MDAuto watcher accessibility)
- Second parameter: Not used

## What it does

Volume button pressed starts a macro when this device and battery event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: up, down, or empty (needs MDAuto watcher accessibility). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Volume button pressed, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Volume button pressed: first field is up, down, or empty (needs MDAuto watcher accessibility). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Volume button pressed, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Volume button pressed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (up, down, or empty (needs MDAuto watcher accessibility)) really matches the event. The run log shows each firing and each skipped constraint.
