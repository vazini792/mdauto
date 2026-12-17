# Terminal shared storage changed

- Type: Trigger (`terminal_storage_changed`)
- Category: terminal-code
- Parameter: ready, not_ready, or empty for either
- Second parameter: Not used

## What it does

Terminal shared storage changed starts a macro when this terminal and code event happens. Use it when the phone should react by itself instead of waiting for you to tap anything. Parameter: ready, not_ready, or empty for either. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Terminal shared storage changed, then add a Toast showing the first line of output. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Terminal shared storage changed: first field is ready, not_ready, or empty for either. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Terminal shared storage changed, then add a Toast showing the first line of output. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Terminal shared storage changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (ready, not_ready, or empty for either) really matches the event. The run log shows each firing and each skipped constraint.
