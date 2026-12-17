# Phone and messages

MDAuto category guide: 9 triggers, 8 actions, 2 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Triggers

- **SMS received** (`sms_received`) — Trigger — the macro runs as soon as this event occurs: SMS received. Configure it with: Optional: sender|text-contains (either may be empty).
- **Incoming call** (`call_incoming`) — Starts the macro when this happens: Incoming call. Setup: Optional: number contains.
- **Outgoing call** (`call_outgoing`) — Starts the macro when this happens: Outgoing call. Setup: Optional: number contains.
- **Call ended** (`call_ended`) — Use this trigger when you want the macro to react to: Call ended. Parameter: Optional: number contains.
- **Call active** (`call_active`) — Starts the macro when this happens: Call active. Setup: Optional: number contains.
- **Call missed** (`call_missed`) — Starts the macro when this happens: Call missed. Setup: Optional: number contains.
- **Data SMS received** (`data_sms_received`) — Use this trigger when you want the macro to react to: Data SMS received. Parameter: Port number, e.g. 8901 (sender/body become variables).
- **SMS sent** (`sms_sent`) — Starts the macro when this happens: SMS sent. Setup: Optional: number or text contains (needs SMS read permission).
- **SIM state changed** (`sim_changed`) — Trigger — the macro runs as soon as this event occurs: SIM state changed. Configure it with: Optional: ready, absent, or empty for any change.

## Actions

- **Send SMS** (`send_sms`) — Add this action to make the macro do: Send SMS. Parameter: Phone number. Second field: Message text.
- **Make call** (`make_call`) — Runs this step in order: Make call. Setup: Phone number.
- **Forward SMS** (`forward_sms`) — Runs this step in order: Forward SMS. Setup: Destination phone number. Second field: Optional: message (empty = last received SMS body).
- **Open call log** (`open_call_log`) — Add this action to make the macro do: Open call log. Parameter: No parameter needed.
- **Send data SMS** (`send_data_sms`) — Runs this step in order: Send data SMS. Setup: number|port, e.g. 09120000000|8901. Second field: Text payload.
- **Answer incoming call** (`answer_call`) — Add this action to make the macro do: Answer incoming call. Parameter: No parameter needed (needs Answer phone calls permission).
- **Reject / end call** (`reject_call`) — Action — when the macro reaches this step it does: Reject / end call. Configure it with: No parameter needed (may need privileged access on some devices).
- **Clear call log** (`clear_call_log`) — Runs this step in order: Clear call log. Setup: Optional: number contains; empty = all (needs call-log write access).

## Constraints

- **SIM ready** (`sim_ready`) — The macro runs only if this is true at trigger time: SIM ready. Setup: Optional: off.
- **Speakerphone on** (`speakerphone_on`) — Add this constraint to allow the macro only when: Speakerphone on. Parameter: Optional: off.

<!-- v8 item pages -->
## Item help pages

- [SMS received](items/trigger_sms_received.md) (`trigger_sms_received`)
- [Incoming call](items/trigger_call_incoming.md) (`trigger_call_incoming`)
- [Outgoing call](items/trigger_call_outgoing.md) (`trigger_call_outgoing`)
- [Call ended](items/trigger_call_ended.md) (`trigger_call_ended`)
- [Call active](items/trigger_call_active.md) (`trigger_call_active`)
- [Call missed](items/trigger_call_missed.md) (`trigger_call_missed`)
- [Data SMS received](items/trigger_data_sms_received.md) (`trigger_data_sms_received`)
- [SMS sent](items/trigger_sms_sent.md) (`trigger_sms_sent`)
- [SIM state changed](items/trigger_sim_changed.md) (`trigger_sim_changed`)
- [Send SMS](items/action_send_sms.md) (`action_send_sms`)
- [Make call](items/action_make_call.md) (`action_make_call`)
- [Forward SMS](items/action_forward_sms.md) (`action_forward_sms`)
- [Open call log](items/action_open_call_log.md) (`action_open_call_log`)
- [Send data SMS](items/action_send_data_sms.md) (`action_send_data_sms`)
- [Answer incoming call](items/action_answer_call.md) (`action_answer_call`)
- [Reject / end call](items/action_reject_call.md) (`action_reject_call`)
- [Clear call log](items/action_clear_call_log.md) (`action_clear_call_log`)
- [SIM ready](items/constraint_sim_ready.md) (`constraint_sim_ready`)
- [Speakerphone on](items/constraint_speakerphone_on.md) (`constraint_speakerphone_on`)
