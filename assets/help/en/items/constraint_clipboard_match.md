# Clipboard matches

- Type: Constraint (`clipboard_match`)
- Category: variables-logic
- Parameter: Text contains, or op|value (background reads restricted)
- Second parameter: Not used

## What it does

Clipboard matches guards a macro with a variables and logic condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: Text contains, or op|value (background reads restricted). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Time of day at 22:00, constraint Clipboard matches with parameter Hello from MDAuto at {time}, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Clipboard matches: first field is Text contains, or op|value (background reads restricted). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Time of day at 22:00, constraint Clipboard matches with parameter Hello from MDAuto at {time}, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If the macro seems to do nothing, Clipboard matches may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Text contains, or op|value (background reads restricted)).
