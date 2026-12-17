# Work profile changed

- Type: Trigger (`work_profile_changed`)
- Category: system
- Parameter: on, off, or empty for either
- Second parameter: Not used

## What it does

As a trigger, Work profile changed watches for this system state event and runs the macro actions in order as soon as it occurs. Parameter: on, off, or empty for either. Permissions: Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto. Example macro: trigger Work profile changed with parameter on, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Configuration

Configure Work profile changed: first field is on, off, or empty for either. The second field is not used for this item, so leave it empty. Enter the value in exactly the format the hint shows.

## Permissions

Needs storage access for the folders it touches; relative paths are kept under Download/MDAuto.

## Example

Example macro: trigger Work profile changed with parameter on, then add a Notification describing the new state. Add a constraint such as a time range if it should only fire at certain hours, then use Test run before relying on it.

## Tip

Tip: events that can repeat quickly (sensors, connectivity, screen state) may fire more than once; add a time-range or state constraint, or a Wait at the start, if duplicates would annoy you. Enter the value in exactly the format the hint shows.

## If it does not work

If Work profile changed never fires: check the macro is switched on, MDAuto is exempt from battery optimisation, and the parameter (on, off, or empty for either) really matches the event. The run log shows each firing and each skipped constraint.
