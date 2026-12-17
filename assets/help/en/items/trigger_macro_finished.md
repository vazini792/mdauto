# Macro finished

- Type: Trigger (`macro_finished`)
- Category: manual-time
- Parameter: Optional: macro name (empty = any other macro)
- Second parameter: Not used

## What it does

As a trigger, Macro finished watches for this time and manual starts event and runs the macro actions in order as soon as it occurs. Parameter: Optional: macro name (empty = any other macro). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Macro finished, then add a spoken greeting with Text to speech. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Macro finished: first field is Optional: macro name (empty = any other macro). The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Macro finished, then add a spoken greeting with Text to speech. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Macro finished never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: macro name (empty = any other macro)) really matches the event. The run log shows each firing and each skipped constraint.
