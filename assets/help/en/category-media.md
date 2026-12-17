# Media

MDAuto category guide: 4 triggers, 7 actions, 0 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Triggers

- **Music playing/paused** (`music_playing_changed`) — Starts the macro when this happens: Music playing/paused. Setup: playing, paused, or empty (media sessions need Notification access).
- **Media track changed** (`media_track_changed`) — Use this trigger when you want the macro to react to: Media track changed. Parameter: Optional: title/artist contains (needs Notification access).
- **Media button pressed** (`media_button_pressed`) — Trigger — the macro runs as soon as this event occurs: Media button pressed. Configure it with: Optional: play, pause, next, prev, stop (own media session; may take buttons from players).
- **Spotify playback changed** (`spotify_playback_changed`) — Use this trigger when you want the macro to react to: Spotify playback changed. Parameter: playing, paused, track, or empty (Spotify broadcasts).

## Actions

- **Record audio** (`record_audio`) — Action — when the macro reaches this step it does: Record audio. Configure it with: Seconds, e.g. 10. Second field: Optional: output file path.
- **Take photo (camera app)** (`take_photo`) — Add this action to make the macro do: Take photo (camera app). Parameter: No parameter; opens camera app to confirm.
- **Play sound** (`play_sound`) — Runs this step in order: Play sound. Setup: ringtone, notification, alarm, bundled tone (chime_soft, chime_bright, bell_gentle, alarm_rise, alarm_pulse, notify_pop, notify_two_tone, success, warning, morning, tick, done), or audio file path.
- **Media play/pause/next/prev** (`media_control`) — Add this action to make the macro do: Media play/pause/next/prev. Parameter: play, pause, toggle, next, prev, stop.
- **Open last photo** (`open_last_photo`) — Runs this step in order: Open last photo. Setup: Optional: package name of viewer app.
- **Record video** (`record_video`) — Runs this step in order: Record video. Setup: Optional: max seconds, e.g. 10. Second field: Optional: variable for result.
- **Read QR/barcode** (`read_qr`) — Add this action to make the macro do: Read QR/barcode. Parameter: Variable for result (default qr_text). Second field: Optional: image path to decode instead of scanning.

<!-- v8 item pages -->
## Item help pages

- [Music playing/paused](items/trigger_music_playing_changed.md) (`trigger_music_playing_changed`)
- [Media track changed](items/trigger_media_track_changed.md) (`trigger_media_track_changed`)
- [Media button pressed](items/trigger_media_button_pressed.md) (`trigger_media_button_pressed`)
- [Spotify playback changed](items/trigger_spotify_playback_changed.md) (`trigger_spotify_playback_changed`)
- [Record audio](items/action_record_audio.md) (`action_record_audio`)
- [Take photo (camera app)](items/action_take_photo.md) (`action_take_photo`)
- [Play sound](items/action_play_sound.md) (`action_play_sound`)
- [Media play/pause/next/prev](items/action_media_control.md) (`action_media_control`)
- [Open last photo](items/action_open_last_photo.md) (`action_open_last_photo`)
- [Record video](items/action_record_video.md) (`action_record_video`)
- [Read QR/barcode](items/action_read_qr.md) (`action_read_qr`)
