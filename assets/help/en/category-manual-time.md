# Manual and time

MDAuto category guide: 11 triggers, 0 actions, 1 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Triggers

- **Manual (run button)** (`manual`) — Use this trigger when you want the macro to react to: Manual (run button). Parameter: No parameter needed.
- **Time of day** (`time`) — Use this trigger when you want the macro to react to: Time of day. Parameter: Time HH:MM, e.g. 08:30.
- **Every N minutes** (`interval`) — Use this trigger when you want the macro to react to: Every N minutes. Parameter: Minutes between runs, e.g. 15 (30s / 2h also work).
- **Sunrise** (`sunrise`) — Starts the macro when this happens: Sunrise. Setup: Optional: lat,lon[,offsetMinutes] - empty uses last known location; a single number is offset minutes.
- **Sunset** (`sunset`) — Use this trigger when you want the macro to react to: Sunset. Parameter: Optional: lat,lon[,offsetMinutes] - empty uses last known location; a single number is offset minutes.
- **Variable changed** (`variable_changed`) — Starts the macro when this happens: Variable changed. Setup: Optional: name, or name|op|value (op: == != contains > < >= <=).
- **Macro finished** (`macro_finished`) — Starts the macro when this happens: Macro finished. Setup: Optional: macro name (empty = any other macro).
- **Macro error** (`macro_error`) — Starts the macro when this happens: Macro error. Setup: Optional: macro name (empty = any other macro).
- **Day / date reached** (`day_trigger`) — Use this trigger when you want the macro to react to: Day / date reached. Parameter: Days e.g. Mon,Tue or day-of-month 1,15 or daily; optional |HH:MM (default 00:00), optional |catchup.
- **Timer elapsed** (`timer_elapsed`) — Starts the macro when this happens: Timer elapsed. Setup: Duration e.g. 90, 90s, 5m, 1h; optional |repeat (armed when the macro is enabled/saved).
- **Stopwatch reaches time** (`stopwatch_elapsed`) — Starts the macro when this happens: Stopwatch reaches time. Setup: Seconds, e.g. 60 (uses the stopwatch action's stopwatch).

## Constraints

- **Stopwatch state** (`stopwatch_state`) — The macro runs only if this is true at trigger time: Stopwatch state. Setup: running, stopped, or >=seconds / <=seconds.

<!-- v8 item pages -->
## Item help pages

- [Manual (run button)](items/trigger_manual.md) (`trigger_manual`)
- [Time of day](items/trigger_time.md) (`trigger_time`)
- [Every N minutes](items/trigger_interval.md) (`trigger_interval`)
- [Sunrise](items/trigger_sunrise.md) (`trigger_sunrise`)
- [Sunset](items/trigger_sunset.md) (`trigger_sunset`)
- [Variable changed](items/trigger_variable_changed.md) (`trigger_variable_changed`)
- [Macro finished](items/trigger_macro_finished.md) (`trigger_macro_finished`)
- [Macro error](items/trigger_macro_error.md) (`trigger_macro_error`)
- [Day / date reached](items/trigger_day_trigger.md) (`trigger_day_trigger`)
- [Timer elapsed](items/trigger_timer_elapsed.md) (`trigger_timer_elapsed`)
- [Stopwatch reaches time](items/trigger_stopwatch_elapsed.md) (`trigger_stopwatch_elapsed`)
- [Stopwatch state](items/constraint_stopwatch_state.md) (`constraint_stopwatch_state`)
