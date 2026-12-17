# File/folder changed

- Type: Trigger (`file_changed`)
- Category: system
- Parameter: Path (relative = Download/MDAuto), optional |create,modify,delete,move
- Second parameter: Not used

## What it does

As a trigger, File/folder changed watches for this system state event and runs the macro actions in order as soon as it occurs. Parameter: Path (relative = Download/MDAuto), optional |create,modify,delete,move. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger File/folder changed with parameter notes.txt, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure File/folder changed: first field is Path (relative = Download/MDAuto), optional |create,modify,delete,move. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. A relative path is resolved under Download/MDAuto.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger File/folder changed with parameter notes.txt, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |. A relative path is resolved under Download/MDAuto.

## If it does not work

If File/folder changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Path (relative = Download/MDAuto), optional |create,modify,delete,move) really matches the event. The run log shows each firing and each skipped constraint.
