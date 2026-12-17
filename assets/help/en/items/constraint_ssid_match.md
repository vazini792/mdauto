# Wi-Fi SSID matches

- Type: Constraint (`ssid_match`)
- Category: other
- Parameter: SSID contains (needs location permission)
- Second parameter: Not used

## What it does

Wi-Fi SSID matches guards a macro with a general automation condition. It is checked once, at trigger time; it does not wait for the condition to become true. Parameter: SSID contains (needs location permission). Permissions: Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability. Example macro: trigger Time of day at 22:00, constraint Wi-Fi SSID matches, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Configuration

Configure Wi-Fi SSID matches: first field is SSID contains (needs location permission). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## Permissions

Needs location permission (background location if the macro must work while MDAuto is closed); accuracy depends on GPS/Wi-Fi availability.

## Example

Example macro: trigger Time of day at 22:00, constraint Wi-Fi SSID matches, then a Notification. If the condition is false at 22:00 the macro is skipped and the log says which constraint blocked it.

## Tip

Tip: test constraints by temporarily removing them and using Test run (test runs ignore constraints), then add them back one at a time. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer.

## If it does not work

If the macro seems to do nothing, Wi-Fi SSID matches may be blocking it: open the run log, find the skipped entry, and compare the real device state with your parameter (SSID contains (needs location permission)).
