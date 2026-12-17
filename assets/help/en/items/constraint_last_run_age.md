# Last macro run age

- Type: Constraint (`last_run_age`)
- Category: macro-control
- Parameter: macro name|op|minutes, e.g. My macro|>|60
- Second parameter: Not used

## What it does

Use the Last macro run age constraint to narrow a macro down: the trigger may fire often, but the actions run only while this macro control condition holds. Parameter: macro name|op|minutes, e.g. My macro|>|60. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Last macro run age with parameter My macro|>|60, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Last macro run age: first field is macro name|op|minutes, e.g. My macro|>|60. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Last macro run age with parameter My macro|>|60, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If the macro seems to do nothing, Last macro run age may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (macro name|op|minutes, e.g. My macro|>|60).
