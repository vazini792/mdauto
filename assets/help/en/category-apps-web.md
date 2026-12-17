# Apps and web

MDAuto category guide: 0 triggers, 16 actions, 0 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Actions

- **Open app** (`open_app`) — Action — when the macro reaches this step it does: Open app. Configure it with: Package name, e.g. com.termux.
- **Open app activity** (`open_activity`) — Add this action to make the macro do: Open app activity. Parameter: component package/class, e.g. com.android.settings/.Settings.
- **Open URL** (`open_url`) — Action — when the macro reaches this step it does: Open URL. Configure it with: https://.
- **HTTP GET** (`http_get`) — Add this action to make the macro do: HTTP GET. Parameter: https://. Second field: Optional: variable for response body.
- **HTTP request (POST/PUT/...)** (`http_request`) — Runs this step in order: HTTP request (POST/PUT/...). Setup: https://. Second field: Line1: METHOD  Line2: var=name (optional)  then Header: value lines, blank line, body.
- **Compose email** (`email`) — Action — when the macro reaches this step it does: Compose email. Configure it with: Recipient address. Second field: subject|body.
- **Share text** (`share_text`) — Add this action to make the macro do: Share text. Parameter: Text to share. Second field: Optional: subject.
- **Connectivity check** (`connectivity_check`) — Add this action to make the macro do: Connectivity check. Parameter: Optional: host/site to reach, e.g. www.google.com; empty checks network state. Second field: Variable for result (default connectivity).
- **UDP send** (`udp_send`) — Action — when the macro reaches this step it does: UDP send. Configure it with: host:port. Second field: Message to send.
- **MQTT publish** (`mqtt_publish`) — Runs this step in order: MQTT publish. Setup: host:port|topic. Second field: Payload; optional first line user=... pass=... then payload.
- **Home assistant** (`home_assistant`) — Runs this step in order: Home assistant. Setup: baseUrl|domain.service|token. Second field: Optional: JSON data.
- **Contact via app** (`contact_via_app`) — Action — when the macro reaches this step it does: Contact via app. Configure it with: whatsapp, telegram, signal, or sms. Second field: phone number|optional message.
- **Launch shortcut** (`launch_shortcut`) — Add this action to make the macro do: Launch shortcut. Parameter: Shortcut id of MDAuto, or package|shortcut id (other apps restricted).
- **Upload file (HTTP)** (`upload_file`) — Action — when the macro reaches this step it does: Upload file (HTTP). Configure it with: https://... upload URL. Second field: File path; optional |fieldName|variable.
- **AI text (query/rewrite/translate/...)** (`ai_text`) — Runs this step in order: AI text (query/rewrite/translate/...). Setup: mode|endpoint|model|apiKey-or-{var}  mode: query, rewrite, summarise, proofread, translate:fa. Second field: Input text; optional last line var=name.
- **AI media (image/transcribe/...)** (`ai_extended`) — Runs this step in order: AI media (image/transcribe/...). Setup: mode|endpoint|model|apiKey-or-{var}  mode: describe_image, generate_image, transcribe, summarise_macros. Second field: Input: image/audio path, prompt, or empty; optional |variable or last line var=name.

<!-- v8 item pages -->
## Item help pages

- [Open app](items/action_open_app.md) (`action_open_app`)
- [Open app activity](items/action_open_activity.md) (`action_open_activity`)
- [Open URL](items/action_open_url.md) (`action_open_url`)
- [HTTP GET](items/action_http_get.md) (`action_http_get`)
- [HTTP request (POST/PUT/...)](items/action_http_request.md) (`action_http_request`)
- [Compose email](items/action_email.md) (`action_email`)
- [Share text](items/action_share_text.md) (`action_share_text`)
- [Connectivity check](items/action_connectivity_check.md) (`action_connectivity_check`)
- [UDP send](items/action_udp_send.md) (`action_udp_send`)
- [MQTT publish](items/action_mqtt_publish.md) (`action_mqtt_publish`)
- [Home assistant](items/action_home_assistant.md) (`action_home_assistant`)
- [Contact via app](items/action_contact_via_app.md) (`action_contact_via_app`)
- [Launch shortcut](items/action_launch_shortcut.md) (`action_launch_shortcut`)
- [Upload file (HTTP)](items/action_upload_file.md) (`action_upload_file`)
- [AI text (query/rewrite/translate/...)](items/action_ai_text.md) (`action_ai_text`)
- [AI media (image/transcribe/...)](items/action_ai_extended.md) (`action_ai_extended`)
