# Specific activity launched

- Type: Trigger (`activity_launched`)
- Category: apps-notifications
- Parameter: Package or class name contains (needs MDAuto watcher accessibility)
- Second parameter: Not used

## What it does

Specific activity launched is the starting point for apps and notifications automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Package or class name contains (needs MDAuto watcher accessibility). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Specific activity launched, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Specific activity launched: first field is Package or class name contains (needs MDAuto watcher accessibility). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Specific activity launched, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If Specific activity launched never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Package or class name contains (needs MDAuto watcher accessibility)) really matches the event. The run log shows each firing and each skipped constraint.
