# Text/file shared to MDAuto

- Type: Trigger (`share_received`)
- Category: apps-notifications
- Parameter: Optional: text contains ({shared_text} {shared_uri} set)
- Second parameter: Not used

## What it does

Text/file shared to MDAuto starts a macro when this apps and notifications event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: text contains ({shared_text} {shared_uri} set). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Text/file shared to MDAuto, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Text/file shared to MDAuto: first field is Optional: text contains ({shared_text} {shared_uri} set). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Variables and magic text such as {battery} and {time} are substituted when it runs. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Text/file shared to MDAuto, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Variables and magic text such as {battery} and {time} are substituted when it runs. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Text/file shared to MDAuto never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: text contains ({shared_text} {shared_uri} set)) really matches the event. The run log shows each firing and each skipped constraint.
