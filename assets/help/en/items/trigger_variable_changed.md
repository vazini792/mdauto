# Variable changed

- Type: Trigger (`variable_changed`)
- Category: manual-time
- Parameter: Optional: name, or name|op|value (op: == != contains > < >= <=)
- Second parameter: Not used

## What it does

Variable changed starts a macro when this time and manual starts event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: name, or name|op|value (op: == != contains > < >= <=). Permissions: Needs Bluetooth permission; scanning for nearby devices also needs location on many Android versions. Example macro: trigger Variable changed, then add a spoken greeting with Text to speech. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Variable changed: first field is Optional: name, or name|op|value (op: == != contains > < >= <=). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs Bluetooth permission; scanning for nearby devices also needs location on many Android versions.

## Example

Example macro: trigger Variable changed, then add a spoken greeting with Text to speech. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Variable changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: name, or name|op|value (op: == != contains > < >= <=)) really matches the event. The run log shows each firing and each skipped constraint.
