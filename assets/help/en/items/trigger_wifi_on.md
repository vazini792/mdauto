# Wi-Fi connected

- Type: Trigger (`wifi_on`)
- Category: connectivity
- Parameter: Optional: SSID contains
- Second parameter: Not used

## What it does

Wi-Fi connected starts a macro when this connectivity event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: SSID contains. Permissions: Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why. Example macro: trigger Wi-Fi connected, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Wi-Fi connected: first field is Optional: SSID contains. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Radio state changes are restricted by Android version and maker; where a direct toggle is blocked, MDAuto opens the matching settings screen or logs why.

## Example

Example macro: trigger Wi-Fi connected, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Wi-Fi connected never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: SSID contains) really matches the event. The run log shows each firing and each skipped constraint.
