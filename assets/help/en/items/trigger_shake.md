# Device shaken

- Type: Trigger (`shake`)
- Category: sensors
- Parameter: Optional: strength threshold, e.g. 18 (default)
- Second parameter: Not used

## What it does

Device shaken is the starting point for sensors automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: strength threshold, e.g. 18 (default). Permissions: Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed. Example macro: trigger Device shaken with parameter 18 (default, then add a short Vibrate so you feel it worked. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Device shaken: first field is Optional: strength threshold, e.g. 18 (default). The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Uses built-in sensors; no runtime permission on most phones, but results vary with how the phone is held or pocketed.

## Example

Example macro: trigger Device shaken with parameter 18 (default, then add a short Vibrate so you feel it worked. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Device shaken never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: strength threshold, e.g. 18 (default)) really matches the event. The run log shows each firing and each skipped constraint.
