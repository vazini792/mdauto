# Macro enabled/disabled

- Type: Trigger (`macro_enabled_changed`)
- Category: macro-control
- Parameter: Optional: macro name|enabled or name|disabled
- Second parameter: Not used

## What it does

Macro enabled/disabled is the starting point for macro control automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: macro name|enabled or name|disabled. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Macro enabled/disabled, then add a Log action so the chain is traceable. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Macro enabled/disabled: first field is Optional: macro name|enabled or name|disabled. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Macro enabled/disabled, then add a Log action so the chain is traceable. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Macro enabled/disabled never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: macro name|enabled or name|disabled) really matches the event. The run log shows each firing and each skipped constraint.
