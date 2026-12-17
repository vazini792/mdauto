# Wear OS message received

- Type: Trigger (`wear_message_received`)
- Category: connectivity
- Parameter: Optional: path|data-contains (companion bridge intent)
- Second parameter: Not used

## What it does

Wear OS message received is the starting point for connectivity automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: path|data-contains (companion bridge intent). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Wear OS message received with parameter notes.txt, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Wear OS message received: first field is Optional: path|data-contains (companion bridge intent). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says. A relative path is resolved under Download/MDAuto.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Wear OS message received with parameter notes.txt, then add a Toast showing the new connection state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says. A relative path is resolved under Download/MDAuto.

## If it does not work

If Wear OS message received never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: path|data-contains (companion bridge intent)) really matches the event. The run log shows each firing and each skipped constraint.
