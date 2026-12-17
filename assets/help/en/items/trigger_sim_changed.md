# SIM state changed

- Type: Trigger (`sim_changed`)
- Category: phone-messages
- Parameter: Optional: ready, absent, or empty for any change
- Second parameter: Not used

## What it does

SIM state changed is the starting point for phone and messages automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: ready, absent, or empty for any change. Permissions: Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why. Example macro: trigger SIM state changed, then add a Log action recording {date} {time} so you can check it later. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure SIM state changed: first field is Optional: ready, absent, or empty for any change. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why.

## Example

Example macro: trigger SIM state changed, then add a Log action recording {date} {time} so you can check it later. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If SIM state changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: ready, absent, or empty for any change) really matches the event. The run log shows each firing and each skipped constraint.
