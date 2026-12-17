# NFC tag scanned

- Type: Trigger (`nfc_tag`)
- Category: location-calendar
- Parameter: Optional: tag id or text contains
- Second parameter: Not used

## What it does

NFC tag scanned is the starting point for location and calendar automation: when the event matches, the macro runs; when it does not, nothing happens. Parameter: Optional: tag id or text contains. Permissions: Needs NFC switched on; the tag must be held close to the phone NFC area. Example macro: trigger NFC tag scanned, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure NFC tag scanned: first field is Optional: tag id or text contains. The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## Permissions

Needs NFC switched on; the tag must be held close to the phone NFC area.

## Example

Example macro: trigger NFC tag scanned, then add a Notification with {location}. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. Leaving it empty means the default, or all cases, as the hint says.

## If it does not work

If NFC tag scanned never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Optional: tag id or text contains) really matches the event. The run log shows each firing and each skipped constraint.
