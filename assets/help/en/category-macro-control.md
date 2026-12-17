# Macro control

MDAuto category guide: 2 triggers, 18 actions, 7 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Triggers

- **Macro enabled/disabled** (`macro_enabled_changed`) — Trigger — the macro runs as soon as this event occurs: Macro enabled/disabled. Configure it with: Optional: macro name|enabled or name|disabled.
- **Mode entered/exited** (`mode_changed`) — Starts the macro when this happens: Mode entered/exited. Setup: Mode name, optional |entered or |exited.

## Actions

- **Wait (seconds)** (`wait`) — Add this action to make the macro do: Wait (seconds). Parameter: Seconds, e.g. 5 (decimals ok).
- **Repeat previous action** (`repeat_previous`) — Runs this step in order: Repeat previous action. Setup: Repeat the action above this one N more times (max 100).
- **Stop macro** (`stop_macro`) — Add this action to make the macro do: Stop macro. Parameter: No parameter needed.
- **Run another macro** (`run_macro`) — Runs this step in order: Run another macro. Setup: Macro name or id.
- **Enable macro** (`enable_macro`) — Action — when the macro reaches this step it does: Enable macro. Configure it with: Macro name or id.
- **Disable macro** (`disable_macro`) — Add this action to make the macro do: Disable macro. Parameter: Macro name or id.
- **Run action block** (`run_block`) — Add this action to make the macro do: Run action block. Parameter: Action block name or id. Second field: Optional inputs: a=1,b={x} and outputs after ';' e.g. a=1; out: result=answer.
- **Enable category** (`enable_category`) — Runs this step in order: Enable category. Setup: Category name (comma-separated for several).
- **Disable category** (`disable_category`) — Action — when the macro reaches this step it does: Disable category. Configure it with: Category name (comma-separated for several).
- **Enable trigger** (`enable_trigger`) — Add this action to make the macro do: Enable trigger. Parameter: Trigger id, or macro name:trigger id.
- **Disable trigger** (`disable_trigger`) — Runs this step in order: Disable trigger. Setup: Trigger id, or macro name:trigger id.
- **MDAuto app setting** (`app_setting`) — Runs this step in order: MDAuto app setting. Setup: automation=on/off, monitor=restart, open=settings/accessibility/notifications/usage/overlay/admin.
- **Set mode** (`set_mode`) — Add this action to make the macro do: Set mode. Parameter: Mode name|on, |off, or |toggle.
- **Cancel running macro** (`cancel_active_macro`) — Add this action to make the macro do: Cancel running macro. Parameter: Macro name/id; empty = this macro.
- **Terminate running macros** (`terminate_running`) — Runs this step in order: Terminate running macros. Setup: Macro name/id; empty = all other running macros.
- **Clear run log** (`clear_log`) — Runs this step in order: Clear run log. Setup: No parameter needed.
- **Write to run log** (`log_action`) — Add this action to make the macro do: Write to run log. Parameter: Log text ({var} works). Second field: Optional: level/tag prefix.
- **Open run log** (`open_log`) — Add this action to make the macro do: Open run log. Parameter: No parameter needed.

## Constraints

- **Last macro run age** (`last_run_age`) — Add this constraint to allow the macro only when: Last macro run age. Parameter: macro name|op|minutes, e.g. My macro|>|60.
- **Invoked by trigger** (`invocation_is`) — Add this constraint to allow the macro only when: Invoked by trigger. Parameter: Trigger id, manual, or comma-separated ids.
- **Mode active** (`mode_active`) — The macro runs only if this is true at trigger time: Mode active. Setup: Mode name; optional |off.
- **Automation enabled** (`automation_enabled`) — The macro runs only if this is true at trigger time: Automation enabled. Setup: Optional: off.
- **Trigger enabled** (`trigger_enabled`) — The macro runs only if this is true at trigger time: Trigger enabled. Setup: Trigger id or macro name:trigger id; optional |off.
- **Macro running** (`macro_running`) — Add this constraint to allow the macro only when: Macro running. Parameter: Macro name or id; optional |off.
- **Category enabled** (`category_enabled`) — Constraint — blocks the macro unless this holds: Category enabled. Configure it with: Category name; optional |off.

<!-- v8 item pages -->
## Item help pages

- [Macro enabled/disabled](items/trigger_macro_enabled_changed.md) (`trigger_macro_enabled_changed`)
- [Mode entered/exited](items/trigger_mode_changed.md) (`trigger_mode_changed`)
- [Wait (seconds)](items/action_wait.md) (`action_wait`)
- [Repeat previous action](items/action_repeat_previous.md) (`action_repeat_previous`)
- [Stop macro](items/action_stop_macro.md) (`action_stop_macro`)
- [Run another macro](items/action_run_macro.md) (`action_run_macro`)
- [Enable macro](items/action_enable_macro.md) (`action_enable_macro`)
- [Disable macro](items/action_disable_macro.md) (`action_disable_macro`)
- [Run action block](items/action_run_block.md) (`action_run_block`)
- [Enable category](items/action_enable_category.md) (`action_enable_category`)
- [Disable category](items/action_disable_category.md) (`action_disable_category`)
- [Enable trigger](items/action_enable_trigger.md) (`action_enable_trigger`)
- [Disable trigger](items/action_disable_trigger.md) (`action_disable_trigger`)
- [MDAuto app setting](items/action_app_setting.md) (`action_app_setting`)
- [Set mode](items/action_set_mode.md) (`action_set_mode`)
- [Cancel running macro](items/action_cancel_active_macro.md) (`action_cancel_active_macro`)
- [Terminate running macros](items/action_terminate_running.md) (`action_terminate_running`)
- [Clear run log](items/action_clear_log.md) (`action_clear_log`)
- [Write to run log](items/action_log_action.md) (`action_log_action`)
- [Open run log](items/action_open_log.md) (`action_open_log`)
- [Last macro run age](items/constraint_last_run_age.md) (`constraint_last_run_age`)
- [Invoked by trigger](items/constraint_invocation_is.md) (`constraint_invocation_is`)
- [Mode active](items/constraint_mode_active.md) (`constraint_mode_active`)
- [Automation enabled](items/constraint_automation_enabled.md) (`constraint_automation_enabled`)
- [Trigger enabled](items/constraint_trigger_enabled.md) (`constraint_trigger_enabled`)
- [Macro running](items/constraint_macro_running.md) (`constraint_macro_running`)
- [Category enabled](items/constraint_category_enabled.md) (`constraint_category_enabled`)
