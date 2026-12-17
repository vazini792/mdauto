# Variables and logic

MDAuto category guide: 0 triggers, 25 actions, 2 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Actions

- **Copy to clipboard** (`clipboard`) — Add this action to make the macro do: Copy to clipboard. Parameter: Text. {var} {date} {time} {battery} work.
- **Clipboard to variable** (`clipboard_get`) — Runs this step in order: Clipboard to variable. Setup: Variable name.
- **Add calendar event** (`calendar_add`) — Runs this step in order: Add calendar event. Setup: Event title. Second field: yyyy-MM-dd HH:mm|durationMinutes (direct insert if permission granted, else editor opens).
- **Look up contact** (`contacts_lookup`) — Action — when the macro reaches this step it does: Look up contact. Configure it with: Contact name contains. Second field: Variable for result (default contact_result).
- **Math expression** (`math`) — Runs this step in order: Math expression. Setup: Expression, e.g. ({count}+1)*2. Second field: Variable for result (default math_result).
- **Date/time to variable** (`datetime_format`) — Add this action to make the macro do: Date/time to variable. Parameter: Pattern, e.g. yyyy-MM-dd HH:mm. Second field: Variable (default datetime).
- **Random to variable** (`random`) — Add this action to make the macro do: Random to variable. Parameter: min-max e.g. 1-100, or comma list a,b,c. Second field: Variable (default random).
- **Set variable** (`set_var`) — Runs this step in order: Set variable. Setup: Variable name or path: user.name, items[0] (dict:{...} array:[...] color:#RRGGBB for typed values). Second field: Value ({var} substitution works).
- **If condition, else skip next** (`if_condition`) — Runs this step in order: If condition, else skip next. Setup: name|op|value, op: == != contains > < >= <=. Second field: If false, the next action is skipped.
- **If (start block)** (`if`) — Runs this step in order: If (start block). Setup: name|op|value (op: == != contains > < >= <=), or a condition like battery_gte:50, wifi_connected, screen_on. Second field: Actions until Else/End If run only when true.
- **Else** (`else`) — Add this action to make the macro do: Else. Parameter: No parameter needed.
- **End If** (`endif`) — Add this action to make the macro do: End If. Parameter: No parameter needed.
- **Loop (start block)** (`loop`) — Action — when the macro reaches this step it does: Loop (start block). Configure it with: Count e.g. 5, or while:name|op|value, or foreach:item|arrayVar (also foreach:item in arrayVar). Second field: {loop_index} {loop_count} {loop_item} are set inside.
- **End Loop** (`end_loop`) — Add this action to make the macro do: End Loop. Parameter: No parameter needed.
- **Break out of loop** (`break_loop`) — Action — when the macro reaches this step it does: Break out of loop. Configure it with: No parameter needed.
- **Continue loop** (`continue_loop`) — Add this action to make the macro do: Continue loop. Parameter: No parameter needed.
- **Array/dictionary operation** (`var_op`) — Add this action to make the macro do: Array/dictionary operation. Parameter: Variable or path, e.g. items or user.tags. Second field: push:value, pop, shift, unshift:value, remove:keyOrIndex, clear, sort, reverse, join:, , length, keys - add |variable to save pop/join/length result.
- **Clear variables** (`clear_variables`) — Action — when the macro reaches this step it does: Clear variables. Configure it with: Empty = all variables; or comma-separated names; or pattern:*_tmp / regex:.
- **Delete var** (`delete_var`) — Action — when the macro reaches this step it does: Delete var. Configure it with: Variable name/path, comma-separated names, or pattern:*_tmp / regex:.
- **Mutex lock** (`mutex_lock`) — Runs this step in order: Mutex lock. Setup: Lock name; optional |timeoutSeconds.
- **Mutex unlock** (`mutex_unlock`) — Add this action to make the macro do: Mutex unlock. Parameter: Lock name.
- **Wait until condition/trigger** (`wait_until`) — Add this action to make the macro do: Wait until condition/trigger. Parameter: Condition (name|op|value or constraintId:param) or trigger:triggerId[:contains]. Second field: Optional: timeoutSec|pollMs|variable (default 60|1000|wait_result; timeout 0 = wait for trigger only up to 1h).
- **Confirm, else skip next** (`confirm_next`) — Add this action to make the macro do: Confirm, else skip next. Parameter: Confirmation message. Second field: Optional: variable for ok/cancel (default confirm_result).
- **If confirmed (start block)** (`if_confirmed`) — Add this action to make the macro do: If confirmed (start block). Parameter: Confirmation message; actions until Else/End If run only when confirmed. Second field: Optional: variable for ok/cancel.
- **Else if confirmed** (`else_if_confirmed`) — Runs this step in order: Else if confirmed. Setup: Confirmation message (only asked if no earlier branch ran). Second field: Optional: variable for ok/cancel.

## Constraints

- **Logic AND/OR/NOT** (`logic`) — Constraint — blocks the macro unless this holds: Logic AND/OR/NOT. Configure it with: e.g. wifi_connected AND NOT screen_off; leaves: constraintId[:param], parentheses ok.
- **Clipboard matches** (`clipboard_match`) — Constraint — blocks the macro unless this holds: Clipboard matches. Configure it with: Text contains, or op|value (background reads restricted).

<!-- v8 item pages -->
## Item help pages

- [Copy to clipboard](items/action_clipboard.md) (`action_clipboard`)
- [Clipboard to variable](items/action_clipboard_get.md) (`action_clipboard_get`)
- [Add calendar event](items/action_calendar_add.md) (`action_calendar_add`)
- [Look up contact](items/action_contacts_lookup.md) (`action_contacts_lookup`)
- [Math expression](items/action_math.md) (`action_math`)
- [Date/time to variable](items/action_datetime_format.md) (`action_datetime_format`)
- [Random to variable](items/action_random.md) (`action_random`)
- [Set variable](items/action_set_var.md) (`action_set_var`)
- [If condition, else skip next](items/action_if_condition.md) (`action_if_condition`)
- [If (start block)](items/action_if.md) (`action_if`)
- [Else](items/action_else.md) (`action_else`)
- [End If](items/action_endif.md) (`action_endif`)
- [Loop (start block)](items/action_loop.md) (`action_loop`)
- [End Loop](items/action_end_loop.md) (`action_end_loop`)
- [Break out of loop](items/action_break_loop.md) (`action_break_loop`)
- [Continue loop](items/action_continue_loop.md) (`action_continue_loop`)
- [Array/dictionary operation](items/action_var_op.md) (`action_var_op`)
- [Clear variables](items/action_clear_variables.md) (`action_clear_variables`)
- [Delete var](items/action_delete_var.md) (`action_delete_var`)
- [Mutex lock](items/action_mutex_lock.md) (`action_mutex_lock`)
- [Mutex unlock](items/action_mutex_unlock.md) (`action_mutex_unlock`)
- [Wait until condition/trigger](items/action_wait_until.md) (`action_wait_until`)
- [Confirm, else skip next](items/action_confirm_next.md) (`action_confirm_next`)
- [If confirmed (start block)](items/action_if_confirmed.md) (`action_if_confirmed`)
- [Else if confirmed](items/action_else_if_confirmed.md) (`action_else_if_confirmed`)
- [Logic AND/OR/NOT](items/constraint_logic.md) (`constraint_logic`)
- [Clipboard matches](items/constraint_clipboard_match.md) (`constraint_clipboard_match`)
