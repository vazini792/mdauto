# Microphone in use changed

- Type: Trigger (`mic_in_use_changed`)
- Category: device-battery
- Parameter: on = recording, off = free, empty = either
- Second parameter: Not used

## What it does

Microphone in use changed starts a macro when this device and battery event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: on = recording, off = free, empty = either. Permissions: Needs microphone permission; Android shows a privacy indicator while recording. Example macro: trigger Microphone in use changed, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Microphone in use changed: first field is on = recording, off = free, empty = either. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs microphone permission; Android shows a privacy indicator while recording.

## Example

Example macro: trigger Microphone in use changed, then add a Notification saying Battery is {battery} percent. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Microphone in use changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (on = recording, off = free, empty = either) really matches the event. The run log shows each firing and each skipped constraint.
