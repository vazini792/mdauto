# Sleep likely detected

- Type: Trigger (`sleep_detected`)
- Category: sensors
- Parameter: Minutes still with screen off, e.g. 60 (heuristic)
- Second parameter: Not used

## What it does

Sleep likely detected starts a macro when this sensors event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Minutes still with screen off, e.g. 60 (heuristic). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Sleep likely detected with parameter 60 (heuristic, then add a short Vibrate so you feel it worked. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Sleep likely detected: first field is Minutes still with screen off, e.g. 60 (heuristic). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Sleep likely detected with parameter 60 (heuristic, then add a short Vibrate so you feel it worked. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Sleep likely detected never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Minutes still with screen off, e.g. 60 (heuristic)) really matches the event. The run log shows each firing and each skipped constraint.
