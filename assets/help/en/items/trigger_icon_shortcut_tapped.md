# App-icon long-press shortcut

- Type: Trigger (`icon_shortcut_tapped`)
- Category: system
- Parameter: Optional: shortcut id contains (run, terminal)
- Second parameter: Not used

## What it does

As a trigger, App-icon long-press shortcut watches for this system state event and runs the macro actions in order as soon as it occurs. Parameter: Optional: shortcut id contains (run, terminal). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger App-icon long-press shortcut, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure App-icon long-press shortcut: first field is Optional: shortcut id contains (run, terminal). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger App-icon long-press shortcut, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If App-icon long-press shortcut never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: shortcut id contains (run, terminal)) really matches the event. The run log shows each firing and each skipped constraint.
