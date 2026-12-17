# Photo taken

- Type: Trigger (`photo_taken`)
- Category: location-calendar
- Parameter: No parameter needed
- Second parameter: Not used

## What it does

Photo taken starts a macro when this location and calendar event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: No parameter needed. Permissions: Needs camera permission; another app using the camera at the same moment will make it fail. Example macro: trigger Photo taken with no parameter, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Photo taken: first field is No parameter needed. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs camera permission; another app using the camera at the same moment will make it fail.

## Example

Example macro: trigger Photo taken with no parameter, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Photo taken never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (No parameter needed) really matches the event. The run log shows each firing and each skipped constraint.
