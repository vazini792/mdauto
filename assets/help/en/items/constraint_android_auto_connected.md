# Android Auto / car mode

- Type: Constraint (`android_auto_connected`)
- Category: connectivity
- Parameter: Optional: off
- Second parameter: Not used

## What it does

Android Auto / car mode guards a macro with a connectivity condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: Optional: off. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Android Auto / car mode, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Android Auto / car mode: first field is Optional: off. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Android Auto / car mode, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, Android Auto / car mode may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: off).
