# UI element clicked

- Type: Trigger (`ui_clicked`)
- Category: screen-ui
- Parameter: Optional: text or package contains (needs MDAuto watcher accessibility)
- Second parameter: Not used

## What it does

UI element clicked is the starting point for screen and UI automation automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: text or package contains (needs MDAuto watcher accessibility). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger UI element clicked, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure UI element clicked: first field is Optional: text or package contains (needs MDAuto watcher accessibility). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger UI element clicked, then add a Toast confirming the step finished. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If UI element clicked never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: text or package contains (needs MDAuto watcher accessibility)) really matches the event. The run log shows each firing and each skipped constraint.
