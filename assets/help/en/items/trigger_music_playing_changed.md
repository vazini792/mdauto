# Music playing/paused

- Type: Trigger (`music_playing_changed`)
- Category: media
- Parameter: playing, paused, or empty (media sessions need Notification access)
- Second parameter: Not used

## What it does

As a trigger, Music playing/paused watches for this media event and runs the macro actions in order as soon as it occurs. Parameter: playing, paused, or empty (media sessions need Notification access). Permissions: Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android. Example macro: trigger Music playing/paused, then add a Toast naming what changed. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Music playing/paused: first field is playing, paused, or empty (media sessions need Notification access). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs notification access for reading/clearing other apps notifications; posting MDAuto own notifications needs the notifications permission on newer Android.

## Example

Example macro: trigger Music playing/paused, then add a Toast naming what changed. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Music playing/paused never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (playing, paused, or empty (media sessions need Notification access)) really matches the event. The run log shows each firing and each skipped constraint.
