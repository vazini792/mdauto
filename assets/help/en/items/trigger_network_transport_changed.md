# Network transport changed

- Type: Trigger (`network_transport_changed`)
- Category: connectivity
- Parameter: Optional: wifi, cellular, ethernet, vpn, none
- Second parameter: Not used

## What it does

Network transport changed starts a macro when this connectivity event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: wifi, cellular, ethernet, vpn, none. Permissions: Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why. Example macro: trigger Network transport changed, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Network transport changed: first field is Optional: wifi, cellular, ethernet, vpn, none. The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why.

## Example

Example macro: trigger Network transport changed, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Network transport changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: wifi, cellular, ethernet, vpn, none) really matches the event. The run log shows each firing and each skipped constraint.
