# Link opened with MDAuto

- Type: Trigger (`link_opened`)
- Category: apps-notifications
- Parameter: Optional: host/path contains (mdauto:// links)
- Second parameter: Not used

## What it does

Link opened with MDAuto starts a macro when this apps and notifications event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: host/path contains (mdauto:// links). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Link opened with MDAuto with parameter notes.txt, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Link opened with MDAuto: first field is Optional: host/path contains (mdauto:// links). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says. A relative path is resolved under Download/MDAuto.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Link opened with MDAuto with parameter notes.txt, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says. A relative path is resolved under Download/MDAuto.

## If it does not work

If Link opened with MDAuto never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: host/path contains (mdauto:// links)) really matches the event. The run log shows each firing and each skipped constraint.
