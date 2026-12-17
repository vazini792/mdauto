# Clipboard changed

- Type: Trigger (`clipboard_changed`)
- Category: apps-notifications
- Parameter: Optional: text contains
- Second parameter: Not used

## What it does

As a trigger, Clipboard changed watches for this apps and notifications event and runs the macro actions in order as soon as it occurs. Parameter: Optional: text contains. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Clipboard changed, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Clipboard changed: first field is Optional: text contains. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Clipboard changed, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Clipboard changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: text contains) really matches the event. The run log shows each firing and each skipped constraint.
