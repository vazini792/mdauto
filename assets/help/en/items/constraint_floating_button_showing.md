# Floating button showing

- Type: Constraint (`floating_button_showing`)
- Category: screen-ui
- Parameter: Optional: off
- Second parameter: Not used

## What it does

Floating button showing is a constraint in screen and UI automation: the macro only runs if this condition is true at the moment the trigger fires. Several constraints must all pass. Parameter: Optional: off. Permissions: Needs the draw-over-other-apps (overlay) permission. Example macro: trigger Time of day at 22:00, constraint Floating button showing, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Floating button showing: first field is Optional: off. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs the draw-over-other-apps (overlay) permission.

## Example

Example macro: trigger Time of day at 22:00, constraint Floating button showing, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, Floating button showing may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: off).
