# Media track changed

- Type: Trigger (`media_track_changed`)
- Category: media
- Parameter: Optional: title/artist contains (needs Notification access)
- Second parameter: Not used

## What it does

Media track changed starts a macro when this media event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: title/artist contains (needs Notification access). Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Media track changed, then add a Toast naming what changed. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Media track changed: first field is Optional: title/artist contains (needs Notification access). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Media track changed, then add a Toast naming what changed. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Media track changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: title/artist contains (needs Notification access)) really matches the event. The run log shows each firing and each skipped constraint.
