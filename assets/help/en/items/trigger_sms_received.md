# SMS received

- Type: Trigger (`sms_received`)
- Category: phone-messages
- Parameter: Optional: sender|text-contains (either may be empty)
- Second parameter: Not used

## What it does

SMS received is the starting point for phone and messages automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: sender|text-contains (either may be empty). Permissions: Needs SMS permission; sending may cost money depending on your plan, so test with your own number first. Example macro: trigger SMS received, then add a Log action recording {date} {time} so you can check it later. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure SMS received: first field is Optional: sender|text-contains (either may be empty). The second field is not used for this item, so leave it empty. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs SMS permission; sending may cost money depending on your plan, so test with your own number first.

## Example

Example macro: trigger SMS received, then add a Log action recording {date} {time} so you can check it later. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Write the |-separated parts in exactly that order, with no spaces around the |. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If SMS received never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: sender|text-contains (either may be empty)) really matches the event. The run log shows each firing and each skipped constraint.
