# Work profile on

- Type: Constraint (`work_profile_on`)
- Category: system
- Parameter: Optional: off
- Second parameter: Not used

## What it does

Work profile on guards a macro with a system state condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: Optional: off. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Time of day at 22:00, constraint Work profile on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Work profile on: first field is Optional: off. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Time of day at 22:00, constraint Work profile on, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, Work profile on may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: off).
