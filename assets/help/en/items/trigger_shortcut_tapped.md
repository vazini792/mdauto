# Launcher shortcut tapped

- Type: Trigger (`shortcut_tapped`)
- Category: system
- Parameter: Optional: macro name or shortcut id contains
- Second parameter: Not used

## What it does

Launcher shortcut tapped starts a macro when this system state event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: macro name or shortcut id contains. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Launcher shortcut tapped, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Launcher shortcut tapped: first field is Optional: macro name or shortcut id contains. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Launcher shortcut tapped, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Launcher shortcut tapped never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: macro name or shortcut id contains) really matches the event. The run log shows each firing and each skipped constraint.
