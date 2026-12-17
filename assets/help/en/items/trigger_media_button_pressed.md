# Media button pressed

- Type: Trigger (`media_button_pressed`)
- Category: media
- Parameter: Optional: play, pause, next, prev, stop (own media session; may take buttons from players)
- Second parameter: Not used

## What it does

Media button pressed starts a macro when this media event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Optional: play, pause, next, prev, stop (own media session; may take buttons from players). Permissions: No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing. Example macro: trigger Media button pressed, then add a Toast naming what changed. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Media button pressed: first field is Optional: play, pause, next, prev, stop (own media session; may take buttons from players). The second field is not used for this item, so leave it empty. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

No special Android permission beyond MDAuto being allowed to run in the background; keep it exempt from battery optimisation for reliable timing.

## Example

Example macro: trigger Media button pressed, then add a Toast naming what changed. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If Media button pressed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: play, pause, next, prev, stop (own media session; may take buttons from players)) really matches the event. The run log shows each firing and each skipped constraint.
