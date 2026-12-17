# Cell tower matches

- Type: Constraint (`cell_tower_match`)
- Category: connectivity
- Parameter: Cell id contains (needs location permission)
- Second parameter: Not used

## What it does

Cell tower matches is a constraint in connectivity: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: Cell id contains (needs location permission). Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger Time of day at 22:00, constraint Cell tower matches, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Cell tower matches: first field is Cell id contains (needs location permission). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger Time of day at 22:00, constraint Cell tower matches, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If the macro seems to do nothing, Cell tower matches may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Cell id contains (needs location permission)).
