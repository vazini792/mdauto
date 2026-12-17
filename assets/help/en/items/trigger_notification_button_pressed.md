# Notification button pressed

- Type: Trigger (`notification_button_pressed`)
- Category: apps-notifications
- Parameter: Optional: button text contains (needs MDAuto watcher accessibility)
- Second parameter: Not used

## What it does

Notification button pressed starts a macro when this apps and notifications event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: button text contains (needs MDAuto watcher accessibility). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Notification button pressed, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Notification button pressed: first field is Optional: button text contains (needs MDAuto watcher accessibility). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Notification button pressed, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Notification button pressed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: button text contains (needs MDAuto watcher accessibility)) really matches the event. The run log shows each firing and each skipped constraint.
