# Shizuku state changed

- Type: Trigger (`shizuku_changed`)
- Category: system
- Parameter: running, stopped, or empty (best-effort detection)
- Second parameter: Not used

## What it does

Shizuku state changed starts a macro when this system state event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: running, stopped, or empty (best-effort detection). Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Shizuku state changed, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Shizuku state changed: first field is running, stopped, or empty (best-effort detection). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Shizuku state changed, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Shizuku state changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (running, stopped, or empty (best-effort detection)) really matches the event. The run log shows each firing and each skipped constraint.
