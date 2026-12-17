# App launched

- Type: Trigger (`app_launched`)
- Category: apps-notifications
- Parameter: Package name, e.g. com.whatsapp (needs Usage access)
- Second parameter: Not used

## What it does

As a trigger, App launched watches for this apps and notifications event and runs the macro actions in order as soon as it occurs. Parameter: Package name, e.g. com.whatsapp (needs Usage access). Permissions: Needs usage access to see which app is in front or how much data was used. Example macro: trigger App launched with parameter com.whatsapp (needs Usage access, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure App launched: first field is Package name, e.g. com.whatsapp (needs Usage access). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs usage access to see which app is in front or how much data was used.

## Example

Example macro: trigger App launched with parameter com.whatsapp (needs Usage access, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If App launched never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Package name, e.g. com.whatsapp (needs Usage access)) really matches the event. The run log shows each firing and each skipped constraint.
