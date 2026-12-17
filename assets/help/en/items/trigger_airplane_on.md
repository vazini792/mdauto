# Airplane mode on

- Type: Trigger (`airplane_on`)
- Category: connectivity
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Airplane mode on is the starting point for connectivity automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: No parameter needed. Permissions: Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why. Example macro: trigger Airplane mode on with no parameter, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Airplane mode on: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why.

## Example

Example macro: trigger Airplane mode on with no parameter, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Airplane mode on never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (No parameter needed) really matches the event. The run log shows each firing and each skipped constraint.
