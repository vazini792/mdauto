# Apps and notifications

MDAuto category guide: 15 triggers, 2 actions, 2 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Triggers

- **Notification posted** (`notification_posted`) — Starts the macro when this happens: Notification posted. Setup: Optional: package|text-contains.
- **App launched** (`app_launched`) — Trigger — the macro runs as soon as this event occurs: App launched. Configure it with: Package name, e.g. com.whatsapp (needs Usage access).
- **App installed** (`app_installed`) — Use this trigger when you want the macro to react to: App installed. Parameter: Optional: package name(s), comma-separated.
- **App removed** (`app_removed`) — Starts the macro when this happens: App removed. Setup: Optional: package name(s), comma-separated.
- **App updated** (`app_updated`) — Trigger — the macro runs as soon as this event occurs: App updated. Configure it with: Optional: package name(s), comma-separated.
- **Clipboard changed** (`clipboard_changed`) — Trigger — the macro runs as soon as this event occurs: Clipboard changed. Configure it with: Optional: text contains.
- **Notification removed** (`notification_removed`) — Starts the macro when this happens: Notification removed. Setup: Optional: package|text-contains (needs Notification access).
- **Notification button pressed** (`notification_button_pressed`) — Use this trigger when you want the macro to react to: Notification button pressed. Parameter: Optional: button text contains (needs MDAuto watcher accessibility).
- **Toast shown by another app** (`toast_shown`) — Starts the macro when this happens: Toast shown by another app. Setup: Optional: text contains (needs MDAuto watcher accessibility).
- **Specific activity launched** (`activity_launched`) — Use this trigger when you want the macro to react to: Specific activity launched. Parameter: Package or class name contains (needs MDAuto watcher accessibility).
- **App enabled/disabled** (`app_enabled_changed`) — Use this trigger when you want the macro to react to: App enabled/disabled. Parameter: Optional: package|enabled or package|disabled.
- **Text/file shared to MDAuto** (`share_received`) — Trigger — the macro runs as soon as this event occurs: Text/file shared to MDAuto. Configure it with: Optional: text contains ({shared_text} {shared_uri} set).
- **Link opened with MDAuto** (`link_opened`) — Use this trigger when you want the macro to react to: Link opened with MDAuto. Parameter: Optional: host/path contains (mdauto:// links).
- **Process-text menu used** (`process_text_received`) — Use this trigger when you want the macro to react to: Process-text menu used. Parameter: Optional: text contains ({process_text} set).
- **Email notification received** (`email_received`) — Use this trigger when you want the macro to react to: Email notification received. Parameter: Optional: sender/subject contains (via mail app notifications; needs Notification access).

## Actions

- **Reply to notification** (`notification_reply`) — Runs this step in order: Reply to notification. Setup: Package or text contains (needs Notification access). Second field: Reply text.
- **Restore dismissed notifications** (`restore_notifications`) — Action — when the macro reaches this step it does: Restore dismissed notifications. Configure it with: Optional: package or text contains (re-posts from MDAuto's snapshot; needs Notification access for snapshots).

## Constraints

- **Launcher in foreground** (`launcher_foreground`) — The macro runs only if this is true at trigger time: Launcher in foreground. Setup: No parameter needed (needs Usage access).
- **Notification present** (`notification_present`) — The macro runs only if this is true at trigger time: Notification present. Setup: Optional: package|text-contains (needs Notification access).

<!-- v8 item pages -->
## Item help pages

- [Notification posted](items/trigger_notification_posted.md) (`trigger_notification_posted`)
- [App launched](items/trigger_app_launched.md) (`trigger_app_launched`)
- [App installed](items/trigger_app_installed.md) (`trigger_app_installed`)
- [App removed](items/trigger_app_removed.md) (`trigger_app_removed`)
- [App updated](items/trigger_app_updated.md) (`trigger_app_updated`)
- [Clipboard changed](items/trigger_clipboard_changed.md) (`trigger_clipboard_changed`)
- [Notification removed](items/trigger_notification_removed.md) (`trigger_notification_removed`)
- [Notification button pressed](items/trigger_notification_button_pressed.md) (`trigger_notification_button_pressed`)
- [Toast shown by another app](items/trigger_toast_shown.md) (`trigger_toast_shown`)
- [Specific activity launched](items/trigger_activity_launched.md) (`trigger_activity_launched`)
- [App enabled/disabled](items/trigger_app_enabled_changed.md) (`trigger_app_enabled_changed`)
- [Text/file shared to MDAuto](items/trigger_share_received.md) (`trigger_share_received`)
- [Link opened with MDAuto](items/trigger_link_opened.md) (`trigger_link_opened`)
- [Process-text menu used](items/trigger_process_text_received.md) (`trigger_process_text_received`)
- [Email notification received](items/trigger_email_received.md) (`trigger_email_received`)
- [Reply to notification](items/action_notification_reply.md) (`action_notification_reply`)
- [Restore dismissed notifications](items/action_restore_notifications.md) (`action_restore_notifications`)
- [Launcher in foreground](items/constraint_launcher_foreground.md) (`constraint_launcher_foreground`)
- [Notification present](items/constraint_notification_present.md) (`constraint_notification_present`)
