# SMS sent

- Type: Trigger (`sms_sent`)
- Category: phone-messages
- Parameter: Optional: number or text contains (needs SMS read permission)
- Second parameter: Not used

## What it does

As a trigger, SMS sent watches for this phone and messages event and runs the macro actions in order as soon as it occurs. Parameter: Optional: number or text contains (needs SMS read permission). Permissions: Needs SMS permission; sending may cost money depending on your plan, so test with your own number first. Example macro: trigger SMS sent, then add a Log action recording {date} {time} so you can check it later. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure SMS sent: first field is Optional: number or text contains (needs SMS read permission). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs SMS permission; sending may cost money depending on your plan, so test with your own number first.

## Example

Example macro: trigger SMS sent, then add a Log action recording {date} {time} so you can check it later. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If SMS sent never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: number or text contains (needs SMS read permission)) really matches the event. The run log shows each firing and each skipped constraint.
