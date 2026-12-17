# Failed unlock attempt

- Type: Trigger (`failed_unlock`)
- Category: device-battery
- Parameter: Optional: minimum consecutive failures (needs device-admin watcher)
- Second parameter: Not used

## What it does

As a trigger, Failed unlock attempt watches for this device and battery event and runs the macro actions in order as soon as it occurs. Parameter: Optional: minimum consecutive failures (needs device-admin watcher). Permissions: Locking needs device-admin (only the lock policy) or the accessibility lock action. Example macro: trigger Failed unlock attempt, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Failed unlock attempt: first field is Optional: minimum consecutive failures (needs device-admin watcher). The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Locking needs device-admin (only the lock policy) or the accessibility lock action.

## Example

Example macro: trigger Failed unlock attempt, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Failed unlock attempt never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: minimum consecutive failures (needs device-admin watcher)) really matches the event. The run log shows each firing and each skipped constraint.
