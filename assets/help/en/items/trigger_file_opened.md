# File opened

- Type: Trigger (`file_opened`)
- Category: system
- Parameter: Path (relative = Download/MDAuto); only paths MDAuto can watch
- Second parameter: Not used

## What it does

File opened is the starting point for system state automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Path (relative = Download/MDAuto); only paths MDAuto can watch. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger File opened with parameter notes.txt, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure File opened: first field is Path (relative = Download/MDAuto); only paths MDAuto can watch. The second field is not used for this item, so leave it empty. A relative path is resolved under Download/MDAuto.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger File opened with parameter notes.txt, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. A relative path is resolved under Download/MDAuto.

## If it does not work

If File opened never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Path (relative = Download/MDAuto); only paths MDAuto can watch) really matches the event. The run log shows each firing and each skipped constraint.
