# Day / date reached

- Type: Trigger (`day_trigger`)
- Category: manual-time
- Parameter: Days e.g. Mon,Tue or day-of-month 1,15 or daily; optional |HH:MM (default 00:00), optional |catchup
- Second parameter: Not used

## What it does

As a trigger, Day / date reached watches for this time and manual starts event and runs the macro actions in order as soon as it occurs. Parameter: Days e.g. Mon,Tue or day-of-month 1,15 or daily; optional |HH:MM (default 00:00), optional |catchup. Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Day / date reached with parameter Mon,Tue or day-of-month 1,15 or daily, then add a spoken greeting with Text to speech. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Day / date reached: first field is Days e.g. Mon,Tue or day-of-month 1,15 or daily; optional |HH:MM (default 00:00), optional |catchup. The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Day / date reached with parameter Mon,Tue or day-of-month 1,15 or daily, then add a spoken greeting with Text to speech. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |.

## If it does not work

If Day / date reached never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Days e.g. Mon,Tue or day-of-month 1,15 or daily; optional |HH:MM (default 00:00), optional |catchup) really matches the event. The run log shows each firing and each skipped constraint.
