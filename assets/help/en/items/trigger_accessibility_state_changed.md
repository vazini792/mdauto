# Accessibility services changed

- Type: Trigger (`accessibility_state_changed`)
- Category: system
- Parameter: Optional: service/package contains
- Second parameter: Not used

## What it does

Accessibility services changed starts a macro when this system state event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: service/package contains. Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Accessibility services changed, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Accessibility services changed: first field is Optional: service/package contains. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Accessibility services changed, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Accessibility services changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: service/package contains) really matches the event. The run log shows each firing and each skipped constraint.
