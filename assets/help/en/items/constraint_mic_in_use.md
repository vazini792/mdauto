# Microphone in use

- Type: Constraint (`mic_in_use`)
- Category: device-battery
- Parameter: Optional: off to require microphone free
- Second parameter: Not used

## What it does

Use the Microphone in use constraint to narrow a macro down: the trigger may fire often, but the actions run only while this device and battery condition holds. Parameter: Optional: off to require microphone free. Permissions: Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes. Example macro: trigger Time of day at 22:00, constraint Microphone in use, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Microphone in use: first field is Optional: off to require microphone free. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes.

## Example

Example macro: trigger Time of day at 22:00, constraint Microphone in use, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If the macro seems to do nothing, Microphone in use may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (Optional: off to require microphone free).
