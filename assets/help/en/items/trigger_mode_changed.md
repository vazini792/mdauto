# Mode entered/exited

- Type: Trigger (`mode_changed`)
- Category: macro-control
- Parameter: Mode name, optional |entered or |exited
- Second parameter: Not used

## What it does

Mode entered/exited starts a macro when this macro control event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Mode name, optional |entered or |exited. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Mode entered/exited, then add a Log action so the chain is traceable. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Mode entered/exited: first field is Mode name, optional |entered or |exited. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Mode entered/exited, then add a Log action so the chain is traceable. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Mode entered/exited never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Mode name, optional |entered or |exited) really matches the event. The run log shows each firing and each skipped constraint.
