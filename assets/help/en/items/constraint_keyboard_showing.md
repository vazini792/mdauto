# Keyboard showing

- Type: Constraint (`keyboard_showing`)
- Category: screen-ui
- Parameter: Optional: off (needs MDAuto watcher accessibility)
- Second parameter: Not used

## What it does

Keyboard showing is a constraint in screen and UI automation: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: Optional: off (needs MDAuto watcher accessibility). Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 22:00, constraint Keyboard showing, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Keyboard showing: first field is Optional: off (needs MDAuto watcher accessibility). The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 22:00, constraint Keyboard showing, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, Keyboard showing may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: off (needs MDAuto watcher accessibility)).
