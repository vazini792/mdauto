# Intent received

- Type: Trigger (`intent_received`)
- Category: system
- Parameter: Broadcast action, e.g. com.example.MY_ACTION; optional |extra=value,extra2=value2 (extras become variables)
- Second parameter: Not used

## What it does

Intent received is the starting point for system state automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Broadcast action, e.g. com.example.MY_ACTION; optional |extra=value,extra2=value2 (extras become variables). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Intent received with parameter com.example.MY_ACTION, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Intent received: first field is Broadcast action, e.g. com.example.MY_ACTION; optional |extra=value,extra2=value2 (extras become variables). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Intent received with parameter com.example.MY_ACTION, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Intent received never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Broadcast action, e.g. com.example.MY_ACTION; optional |extra=value,extra2=value2 (extras become variables)) really matches the event. The run log shows each firing and each skipped constraint.
