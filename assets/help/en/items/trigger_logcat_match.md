# Logcat line matches

- Type: Trigger (`logcat_match`)
- Category: system
- Parameter: Text/regex contains (full log needs READ_LOGS via ADB/Shizuku/root)
- Second parameter: Not used

## What it does

Logcat line matches starts a macro when this system state event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: Text/regex contains (full log needs READ_LOGS via ADB/Shizuku/root). Permissions: Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked. Example macro: trigger Logcat line matches with parameter Hello from MDAuto at {time}, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Logcat line matches: first field is Text/regex contains (full log needs READ_LOGS via ADB/Shizuku/root). The second field is not used for this item, so leave it empty. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. In regex mode, test the pattern against a sample text first. Variables and magic text such as {battery} and {time} are substituted when it runs.

## Permissions

Privileged: needs Shizuku, root or an ADB grant on most devices; without it MDAuto reports the failure in the run log instead of pretending it worked.

## Example

Example macro: trigger Logcat line matches with parameter Hello from MDAuto at {time}, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Matching is contains, not exact equality, so a shorter distinctive fragment is usually safer. In regex mode, test the pattern against a sample text first. Variables and magic text such as {battery} and {time} are substituted when it runs.

## If it does not work

If Logcat line matches never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (Text/regex contains (full log needs READ_LOGS via ADB/Shizuku/root)) really matches the event. The run log shows each firing and each skipped constraint.
