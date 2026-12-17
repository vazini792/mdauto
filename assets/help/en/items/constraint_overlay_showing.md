# Overlay showing

- Type: Constraint (`overlay_showing`)
- Category: screen-ui
- Parameter: drawer, scene, edge_light, camera_circle, floating, animation, block_touches; optional |off
- Second parameter: Not used

## What it does

Use the Overlay showing constraint to narrow a macro down: the trigger may fire often, but the actions run only while this screen and UI automation condition holds. Parameter: drawer, scene, edge_light, camera_circle, floating, animation, block_touches; optional |off. Permissions: Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs. Example macro: trigger Time of day at 22:00, constraint Overlay showing, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Overlay showing: first field is drawer, scene, edge_light, camera_circle, floating, animation, block_touches; optional |off. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs the MDAuto accessibility service enabled in Android settings; it only acts when your macro runs.

## Example

Example macro: trigger Time of day at 22:00, constraint Overlay showing, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If the macro seems to do nothing, Overlay showing may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (drawer, scene, edge_light, camera_circle, floating, animation, block_touches; optional |off).
