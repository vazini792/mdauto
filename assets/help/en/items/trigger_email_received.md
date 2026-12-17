# Email notification received

- Type: Trigger (`email_received`)
- Category: apps-notifications
- Parameter: Optional: sender/subject contains (via mail app notifications; needs Notification access)
- Second parameter: Not used

## What it does

As a trigger, Email notification received watches for this apps and notifications event and runs the macro actions in order as soon as it occurs. Parameter: Optional: sender/subject contains (via mail app notifications; needs Notification access). Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Email notification received, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Email notification received: first field is Optional: sender/subject contains (via mail app notifications; needs Notification access). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Email notification received, then add a Log action with the app name. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Email notification received never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: sender/subject contains (via mail app notifications; needs Notification access)) really matches the event. The run log shows each firing and each skipped constraint.
