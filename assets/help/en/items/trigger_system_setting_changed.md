# System setting changed

- Type: Trigger (`system_setting_changed`)
- Category: system
- Parameter: table:key e.g. system:screen_brightness, secure:..., global:...
- Second parameter: Not used

## What it does

System setting changed is the starting point for system state automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: table:key e.g. system:screen_brightness, secure:..., global:.... Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger System setting changed with parameter system:screen_brightness, secure:..., global:, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure System setting changed: first field is table:key e.g. system:screen_brightness, secure:..., global:.... The second field is not used for this item, so leave it empty. In regex mode, test the pattern against a sample text first.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger System setting changed with parameter system:screen_brightness, secure:..., global:, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. In regex mode, test the pattern against a sample text first.

## If it does not work

If System setting changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (table:key e.g. system:screen_brightness, secure:..., global:...) really matches the event. The run log shows each firing and each skipped constraint.
