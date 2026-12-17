# Data used compares

- Type: Constraint (`data_used_amount`)
- Category: connectivity
- Parameter: days|op|MB, e.g. 1|>|500 (needs Usage access)
- Second parameter: Not used

## What it does

Data used compares guards a macro with a connectivity condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: days|op|MB, e.g. 1|>|500 (needs Usage access). Permissions: Needs usage access to see which app is in front or how much data was used. Example macro: trigger Time of day at 22:00, constraint Data used compares with parameter 1|>|500 (needs Usage access, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Data used compares: first field is days|op|MB, e.g. 1|>|500 (needs Usage access). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

Needs usage access to see which app is in front or how much data was used.

## Example

Example macro: trigger Time of day at 22:00, constraint Data used compares with parameter 1|>|500 (needs Usage access, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If the macro seems to do nothing, Data used compares may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (days|op|MB, e.g. 1|>|500 (needs Usage access)).
