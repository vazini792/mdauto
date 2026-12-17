# Run-command intent received

- Type: Trigger (`run_command_received`)
- Category: system
- Parameter: Optional: token (sender must include matching token extra)
- Second parameter: Not used

## What it does

As a trigger, Run-command intent received watches for this system state event and runs the macro actions in order as soon as it occurs. Parameter: Optional: token (sender must include matching token extra). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Run-command intent received, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Run-command intent received: first field is Optional: token (sender must include matching token extra). The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Run-command intent received, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Run-command intent received never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: token (sender must include matching token extra)) really matches the event. The run log shows each firing and each skipped constraint.
