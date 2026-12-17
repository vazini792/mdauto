# Data SMS received

- Type: Trigger (`data_sms_received`)
- Category: phone-messages
- Parameter: Port number, e.g. 8901 (sender/body become variables)
- Second parameter: Not used

## What it does

Data SMS received is the starting point for phone and messages automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Port number, e.g. 8901 (sender/body become variables). Permissions: Needs SMS permission; sending may cost money depending on your plan, so test with your own number first. Example macro: trigger Data SMS received with parameter 8901 (sender/body become variables, then add a Log action recording {date} {time} so you can check it later. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Data SMS received: first field is Port number, e.g. 8901 (sender/body become variables). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs SMS permission; sending may cost money depending on your plan, so test with your own number first.

## Example

Example macro: trigger Data SMS received with parameter 8901 (sender/body become variables, then add a Log action recording {date} {time} so you can check it later. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Data SMS received never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Port number, e.g. 8901 (sender/body become variables)) really matches the event. The run log shows each firing and each skipped constraint.
