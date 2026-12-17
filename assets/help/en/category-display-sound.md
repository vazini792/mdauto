# Display and sound

MDAuto category guide: 0 triggers, 26 actions, 2 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Actions

- **Show message** (`toast`) — Runs this step in order: Show message. Setup: Text. {var} {date} {time} {battery} work.
- **Vibrate** (`vibrate`) — Add this action to make the macro do: Vibrate. Parameter: Milliseconds, e.g. 500.
- **Flashlight on/off** (`flashlight`) — Runs this step in order: Flashlight on/off. Setup: on, off, or empty to toggle.
- **Set media volume %** (`volume`) — Action — when the macro reaches this step it does: Set media volume %. Configure it with: Percent 0-100.
- **Notification** (`notification`) — Runs this step in order: Notification. Setup: Text. {var} {date} {time} {battery} work.
- **Speak text** (`tts`) — Add this action to make the macro do: Speak text. Parameter: Text. {var} {date} {time} {battery} work.
- **Show dialog (OK/Cancel)** (`dialog`) — Runs this step in order: Show dialog (OK/Cancel). Setup: Message. Second field: Variable for ok/cancel (default dialog_result).
- **Say time** (`say_time`) — Action — when the macro reaches this step it does: Say time. Configure it with: Optional: 12h or 24h.
- **Voice input** (`voice_input`) — Action — when the macro reaches this step it does: Voice input. Configure it with: Variable for recognized text (default voice_text). Second field: Optional: language tag, e.g. fa-IR.
- **Speakerphone** (`speakerphone`) — Action — when the macro reaches this step it does: Speakerphone. Configure it with: on, off, or empty to toggle.
- **Mute mic** (`mute_mic`) — Add this action to make the macro do: Mute mic. Parameter: on = mute, off = unmute, empty = toggle.
- **Floating text** (`floating_text`) — Add this action to make the macro do: Floating text. Parameter: Text to show (needs overlay permission). Second field: Optional: macro name/id to run on tap.
- **Hide floating** (`hide_floating`) — Action — when the macro reaches this step it does: Hide floating. Configure it with: No parameter needed.
- **Set ringtone** (`set_ringtone`) — Action — when the macro reaches this step it does: Set ringtone. Configure it with: content URI, file path, ringtone name contains, or empty for default.
- **Ringer mode** (`ringer_mode`) — Add this action to make the macro do: Ringer mode. Parameter: normal, vibrate, or silent.
- **Silent-mode vibration** (`silent_vibrate`) — Add this action to make the macro do: Silent-mode vibration. Parameter: on = vibrate mode, off = silent mode.
- **Voice search** (`voice_search`) — Add this action to make the macro do: Voice search. Parameter: Optional: language tag, e.g. fa-IR.
- **Persistent notification text** (`persistent_notification`) — Runs this step in order: Persistent notification text. Setup: Title|text, or off.
- **Speak text (tracked)** (`speak_tracked`) — Add this action to make the macro do: Speak text (tracked). Parameter: Text to speak (speaking constraint tracks this action).
- **Set volume stream** (`volume_stream`) — Action — when the macro reaches this step it does: Set volume stream. Configure it with: stream|percent, stream: media, ring, alarm, notification, call, system; add |show.
- **Change app icon** (`set_app_icon`) — Add this action to make the macro do: Change app icon. Parameter: default, bolt, dark, light, star, heart, terminal, or list. Second field: Optional: variable for current/list result.
- **Change notification icon** (`set_notification_icon`) — Add this action to make the macro do: Change notification icon. Parameter: default, bolt, bell, star, moon, sun, heart, or list. Second field: Optional: variable for current/list result.
- **Heads-up notifications on/off** (`heads_up_notifications`) — Action — when the macro reaches this step it does: Heads-up notifications on/off. Configure it with: on, off, or toggle (applies to MDAuto macro notifications).
- **Set notification sound** (`set_notification_sound`) — Action — when the macro reaches this step it does: Set notification sound. Configure it with: content URI, file path, sound name contains, or empty for default (needs Modify system settings).
- **Show volume popup** (`show_volume_popup`) — Action — when the macro reaches this step it does: Show volume popup. Configure it with: Optional stream: media, ring, alarm, notification, call, system.
- **Volume up/down** (`volume_increment`) — Add this action to make the macro do: Volume up/down. Parameter: up or down; optional stream|up, e.g. notification|up. Second field: Optional: steps (default 1); add |show for popup.

## Constraints

- **TTS speaking** (`speaking`) — Constraint — blocks the macro unless this holds: TTS speaking. Configure it with: Optional: off (tracks speak_tracked action).
- **Notification volume compares** (`notification_volume`) — The macro runs only if this is true at trigger time: Notification volume compares. Setup: Percent 0-100 (at least), or op|percent e.g. >=|50.

<!-- v8 item pages -->
## Item help pages

- [Show message](items/action_toast.md) (`action_toast`)
- [Vibrate](items/action_vibrate.md) (`action_vibrate`)
- [Flashlight on/off](items/action_flashlight.md) (`action_flashlight`)
- [Set media volume %](items/action_volume.md) (`action_volume`)
- [Notification](items/action_notification.md) (`action_notification`)
- [Speak text](items/action_tts.md) (`action_tts`)
- [Show dialog (OK/Cancel)](items/action_dialog.md) (`action_dialog`)
- [Say time](items/action_say_time.md) (`action_say_time`)
- [Voice input](items/action_voice_input.md) (`action_voice_input`)
- [Speakerphone](items/action_speakerphone.md) (`action_speakerphone`)
- [Mute mic](items/action_mute_mic.md) (`action_mute_mic`)
- [Floating text](items/action_floating_text.md) (`action_floating_text`)
- [Hide floating](items/action_hide_floating.md) (`action_hide_floating`)
- [Set ringtone](items/action_set_ringtone.md) (`action_set_ringtone`)
- [Ringer mode](items/action_ringer_mode.md) (`action_ringer_mode`)
- [Silent-mode vibration](items/action_silent_vibrate.md) (`action_silent_vibrate`)
- [Voice search](items/action_voice_search.md) (`action_voice_search`)
- [Persistent notification text](items/action_persistent_notification.md) (`action_persistent_notification`)
- [Speak text (tracked)](items/action_speak_tracked.md) (`action_speak_tracked`)
- [Set volume stream](items/action_volume_stream.md) (`action_volume_stream`)
- [Change app icon](items/action_set_app_icon.md) (`action_set_app_icon`)
- [Change notification icon](items/action_set_notification_icon.md) (`action_set_notification_icon`)
- [Heads-up notifications on/off](items/action_heads_up_notifications.md) (`action_heads_up_notifications`)
- [Set notification sound](items/action_set_notification_sound.md) (`action_set_notification_sound`)
- [Show volume popup](items/action_show_volume_popup.md) (`action_show_volume_popup`)
- [Volume up/down](items/action_volume_increment.md) (`action_volume_increment`)
- [TTS speaking](items/constraint_speaking.md) (`constraint_speaking`)
- [Notification volume compares](items/constraint_notification_volume.md) (`constraint_notification_volume`)
