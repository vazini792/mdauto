# Data usage threshold

- Type: Trigger (`data_usage_threshold`)
- Category: connectivity
- Parameter: MB today, e.g. 500 (needs Usage access; fires once per day)
- Second parameter: Not used

## What it does

Data usage threshold starts a macro when this connectivity event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: MB today, e.g. 500 (needs Usage access; fires once per day). Permissions: Needs usage access to see which app is in front or how much data was used. Example macro: trigger Data usage threshold with parameter 500 (needs Usage access, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Data usage threshold: first field is MB today, e.g. 500 (needs Usage access; fires once per day). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs usage access to see which app is in front or how much data was used.

## Example

Example macro: trigger Data usage threshold with parameter 500 (needs Usage access, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Data usage threshold never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (MB today, e.g. 500 (needs Usage access; fires once per day)) really matches the event. The run log shows each firing and each skipped constraint.
