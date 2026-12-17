# Incoming call

- Type: Trigger (`call_incoming`)
- Category: phone-messages
- Parameter: Optional: number contains
- Second parameter: Not used

## What it does

Incoming call is the starting point for phone and messages automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: number contains. Permissions: Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes. Example macro: trigger Incoming call, then add a Log action recording {date} {time} so you can check it later. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Incoming call: first field is Optional: number contains. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs phone/call-log permission for the parts Android protects; without it MDAuto can only react to the limited state Android exposes.

## Example

Example macro: trigger Incoming call, then add a Log action recording {date} {time} so you can check it later. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Incoming call never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: number contains) really matches the event. The run log shows each firing and each skipped constraint.
