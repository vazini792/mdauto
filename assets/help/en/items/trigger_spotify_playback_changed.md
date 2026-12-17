# Spotify playback changed

- Type: Trigger (`spotify_playback_changed`)
- Category: media
- Parameter: playing, paused, track, or empty (Spotify broadcasts)
- Second parameter: Not used

## What it does

As a trigger, Spotify playback changed watches for this media event and runs the macro actions in order as soon as it occurs. Parameter: playing, paused, track, or empty (Spotify broadcasts). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Spotify playback changed, then add a Toast naming what changed. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Spotify playback changed: first field is playing, paused, track, or empty (Spotify broadcasts). The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Spotify playback changed, then add a Toast naming what changed. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Spotify playback changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (playing, paused, track, or empty (Spotify broadcasts)) really matches the event. The run log shows each firing and each skipped constraint.
