# Connectivity

MDAuto category guide: 31 triggers, 4 actions, 12 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Triggers

- **Wi-Fi connected** (`wifi_on`) — Starts the macro when this happens: Wi-Fi connected. Setup: Optional: SSID contains.
- **Wi-Fi disconnected** (`wifi_off`) — Trigger — the macro runs as soon as this event occurs: Wi-Fi disconnected. Configure it with: No parameter needed.
- **Bluetooth device connected** (`bluetooth_connected`) — Use this trigger when you want the macro to react to: Bluetooth device connected. Parameter: Optional: device name contains.
- **Bluetooth device disconnected** (`bluetooth_disconnected`) — Trigger — the macro runs as soon as this event occurs: Bluetooth device disconnected. Configure it with: Optional: device name contains.
- **Airplane mode on** (`airplane_on`) — Use this trigger when you want the macro to react to: Airplane mode on. Parameter: No parameter needed.
- **Airplane mode off** (`airplane_off`) — Starts the macro when this happens: Airplane mode off. Setup: No parameter needed.
- **Webhook / HTTP request received** (`webhook`) — Trigger — the macro runs as soon as this event occurs: Webhook / HTTP request received. Configure it with: port|path|token, e.g. 8765|/hook|secret (token optional but recommended; fields become {webhook_name} variables).
- **NFC on** (`nfc_on`) — Starts the macro when this happens: NFC on. Setup: No parameter needed.
- **NFC off** (`nfc_off`) — Trigger — the macro runs as soon as this event occurs: NFC off. Configure it with: No parameter needed.
- **Mobile data on** (`mobile_data_on`) — Trigger — the macro runs as soon as this event occurs: Mobile data on. Configure it with: No parameter needed.
- **Mobile data off** (`mobile_data_off`) — Use this trigger when you want the macro to react to: Mobile data off. Parameter: No parameter needed.
- **VPN on** (`vpn_on`) — Use this trigger when you want the macro to react to: VPN on. Parameter: No parameter needed.
- **VPN off** (`vpn_off`) — Starts the macro when this happens: VPN off. Setup: No parameter needed.
- **Data connection on** (`data_on`) — Starts the macro when this happens: Data connection on. Setup: No parameter needed.
- **Data connection off** (`data_off`) — Trigger — the macro runs as soon as this event occurs: Data connection off. Configure it with: No parameter needed.
- **Bluetooth beacon seen** (`ble_beacon_seen`) — Trigger — the macro runs as soon as this event occurs: Bluetooth beacon seen. Configure it with: Device name, MAC, or service UUID contains (needs Bluetooth scan + location).
- **Mobile signal changed** (`signal_changed`) — Trigger — the macro runs as soon as this event occurs: Mobile signal changed. Configure it with: Optional: on, off, or minimum level 0-4.
- **Roaming changed** (`roaming_changed`) — Trigger — the macro runs as soon as this event occurs: Roaming changed. Configure it with: on, off, or empty for either.
- **Cell network type changed** (`cell_type_changed`) — Starts the macro when this happens: Cell network type changed. Setup: Optional: 2g, 3g, 4g, 5g, or empty for any change.
- **Cell tower changed** (`cell_tower_changed`) — Starts the macro when this happens: Cell tower changed. Setup: Optional: cell id contains (needs location permission).
- **Network transport changed** (`network_transport_changed`) — Use this trigger when you want the macro to react to: Network transport changed. Parameter: Optional: wifi, cellular, ethernet, vpn, none.
- **IP address changed** (`ip_address_changed`) — Starts the macro when this happens: IP address changed. Setup: No parameter needed.
- **Hotspot on/off** (`hotspot_changed`) — Trigger — the macro runs as soon as this event occurs: Hotspot on/off. Configure it with: on, off, or empty (state read may need Shizuku/root on some devices).
- **USB tethering on/off** (`usb_tethering_changed`) — Use this trigger when you want the macro to react to: USB tethering on/off. Parameter: on, off, or empty for either.
- **MQTT message received** (`mqtt_message`) — Starts the macro when this happens: MQTT message received. Setup: host:port|topic, optional |user|password ({mqtt_payload} set).
- **Home Assistant state changed** (`home_assistant_state_changed`) — Starts the macro when this happens: Home Assistant state changed. Setup: baseUrl|entity_id|token, optional |state.
- **Android Auto / car mode changed** (`android_auto_changed`) — Starts the macro when this happens: Android Auto / car mode changed. Setup: on, off, or empty for either.
- **Data usage threshold** (`data_usage_threshold`) — Starts the macro when this happens: Data usage threshold. Setup: MB today, e.g. 500 (needs Usage access; fires once per day).
- **MCP request received** (`mcp_request`) — Trigger — the macro runs as soon as this event occurs: MCP request received. Configure it with: Optional: port (default 8766); reply with mcp_respond action.
- **Wear OS event received** (`wear_event`) — Trigger — the macro runs as soon as this event occurs: Wear OS event received. Configure it with: Optional: event name contains (companion app intent).
- **Wear OS message received** (`wear_message_received`) — Use this trigger when you want the macro to react to: Wear OS message received. Parameter: Optional: path|data-contains (companion bridge intent).

## Actions

- **MCP response** (`mcp_respond`) — Add this action to make the macro do: MCP response. Parameter: Response text/JSON for the pending MCP request.
- **Send to Wear OS watch** (`wear_send`) — Action — when the macro reaches this step it does: Send to Wear OS watch. Configure it with: Text/message for companion watch app (intent).
- **Send Wear OS bridge message** (`wear_bridge_send`) — Runs this step in order: Send Wear OS bridge message. Setup: path|data, e.g. /mdauto/notify|Hello watch; or token:secret to set the incoming-token check. Second field: Optional: companion package (explicit broadcast).
- **HTTP server / webhook response** (`http_response`) — Runs this step in order: HTTP server / webhook response. Setup: Response text/JSON for the pending webhook/HTTP request. Second field: Optional: HTTP status code, e.g. 200.

## Constraints

- **Cell tower matches** (`cell_tower_match`) — The macro runs only if this is true at trigger time: Cell tower matches. Setup: Cell id contains (needs location permission).
- **Android Auto / car mode** (`android_auto_connected`) — Add this constraint to allow the macro only when: Android Auto / car mode. Parameter: Optional: off.
- **USB device connected** (`usb_device_connected`) — The macro runs only if this is true at trigger time: USB device connected. Setup: Optional: device name/vendor id contains.
- **USB tethering on** (`usb_tethering_on`) — Constraint — blocks the macro unless this holds: USB tethering on. Configure it with: Optional: off.
- **Hotspot on** (`hotspot_on`) — The macro runs only if this is true at trigger time: Hotspot on. Setup: Optional: off (state read may need privileged access).
- **Data used compares** (`data_used_amount`) — Constraint — blocks the macro unless this holds: Data used compares. Configure it with: days|op|MB, e.g. 1|>|500 (needs Usage access).
- **Home Assistant state is** (`home_assistant_state_is`) — Constraint — blocks the macro unless this holds: Home Assistant state is. Configure it with: baseUrl|entity_id|token|expectedState.
- **MQTT topic value is** (`mqtt_topic_value_is`) — The macro runs only if this is true at trigger time: MQTT topic value is. Setup: host:port|topic|expected, optional |user|password (retained message).
- **Wear OS watch connected** (`wear_connected`) — The macro runs only if this is true at trigger time: Wear OS watch connected. Setup: Optional: device name contains (Bluetooth heuristic).
- **Signal level compares** (`signal_level`) — The macro runs only if this is true at trigger time: Signal level compares. Setup: op|level0-4, e.g. >=|2.
- **Network transport is** (`network_transport_is`) — The macro runs only if this is true at trigger time: Network transport is. Setup: wifi, cellular, ethernet, vpn, none.
- **Wear bridge connected** (`wear_bridge_connected`) — Add this constraint to allow the macro only when: Wear bridge connected. Parameter: Optional: heartbeat freshness minutes (default 10), or companion package name.

<!-- v8 item pages -->
## Item help pages

- [Wi-Fi connected](items/trigger_wifi_on.md) (`trigger_wifi_on`)
- [Wi-Fi disconnected](items/trigger_wifi_off.md) (`trigger_wifi_off`)
- [Bluetooth device connected](items/trigger_bluetooth_connected.md) (`trigger_bluetooth_connected`)
- [Bluetooth device disconnected](items/trigger_bluetooth_disconnected.md) (`trigger_bluetooth_disconnected`)
- [Airplane mode on](items/trigger_airplane_on.md) (`trigger_airplane_on`)
- [Airplane mode off](items/trigger_airplane_off.md) (`trigger_airplane_off`)
- [Webhook / HTTP request received](items/trigger_webhook.md) (`trigger_webhook`)
- [NFC on](items/trigger_nfc_on.md) (`trigger_nfc_on`)
- [NFC off](items/trigger_nfc_off.md) (`trigger_nfc_off`)
- [Mobile data on](items/trigger_mobile_data_on.md) (`trigger_mobile_data_on`)
- [Mobile data off](items/trigger_mobile_data_off.md) (`trigger_mobile_data_off`)
- [VPN on](items/trigger_vpn_on.md) (`trigger_vpn_on`)
- [VPN off](items/trigger_vpn_off.md) (`trigger_vpn_off`)
- [Data connection on](items/trigger_data_on.md) (`trigger_data_on`)
- [Data connection off](items/trigger_data_off.md) (`trigger_data_off`)
- [Bluetooth beacon seen](items/trigger_ble_beacon_seen.md) (`trigger_ble_beacon_seen`)
- [Mobile signal changed](items/trigger_signal_changed.md) (`trigger_signal_changed`)
- [Roaming changed](items/trigger_roaming_changed.md) (`trigger_roaming_changed`)
- [Cell network type changed](items/trigger_cell_type_changed.md) (`trigger_cell_type_changed`)
- [Cell tower changed](items/trigger_cell_tower_changed.md) (`trigger_cell_tower_changed`)
- [Network transport changed](items/trigger_network_transport_changed.md) (`trigger_network_transport_changed`)
- [IP address changed](items/trigger_ip_address_changed.md) (`trigger_ip_address_changed`)
- [Hotspot on/off](items/trigger_hotspot_changed.md) (`trigger_hotspot_changed`)
- [USB tethering on/off](items/trigger_usb_tethering_changed.md) (`trigger_usb_tethering_changed`)
- [MQTT message received](items/trigger_mqtt_message.md) (`trigger_mqtt_message`)
- [Home Assistant state changed](items/trigger_home_assistant_state_changed.md) (`trigger_home_assistant_state_changed`)
- [Android Auto / car mode changed](items/trigger_android_auto_changed.md) (`trigger_android_auto_changed`)
- [Data usage threshold](items/trigger_data_usage_threshold.md) (`trigger_data_usage_threshold`)
- [MCP request received](items/trigger_mcp_request.md) (`trigger_mcp_request`)
- [Wear OS event received](items/trigger_wear_event.md) (`trigger_wear_event`)
- [Wear OS message received](items/trigger_wear_message_received.md) (`trigger_wear_message_received`)
- [MCP response](items/action_mcp_respond.md) (`action_mcp_respond`)
- [Send to Wear OS watch](items/action_wear_send.md) (`action_wear_send`)
- [Send Wear OS bridge message](items/action_wear_bridge_send.md) (`action_wear_bridge_send`)
- [HTTP server / webhook response](items/action_http_response.md) (`action_http_response`)
- [Cell tower matches](items/constraint_cell_tower_match.md) (`constraint_cell_tower_match`)
- [Android Auto / car mode](items/constraint_android_auto_connected.md) (`constraint_android_auto_connected`)
- [USB device connected](items/constraint_usb_device_connected.md) (`constraint_usb_device_connected`)
- [USB tethering on](items/constraint_usb_tethering_on.md) (`constraint_usb_tethering_on`)
- [Hotspot on](items/constraint_hotspot_on.md) (`constraint_hotspot_on`)
- [Data used compares](items/constraint_data_used_amount.md) (`constraint_data_used_amount`)
- [Home Assistant state is](items/constraint_home_assistant_state_is.md) (`constraint_home_assistant_state_is`)
- [MQTT topic value is](items/constraint_mqtt_topic_value_is.md) (`constraint_mqtt_topic_value_is`)
- [Wear OS watch connected](items/constraint_wear_connected.md) (`constraint_wear_connected`)
- [Signal level compares](items/constraint_signal_level.md) (`constraint_signal_level`)
- [Network transport is](items/constraint_network_transport_is.md) (`constraint_network_transport_is`)
- [Wear bridge connected](items/constraint_wear_bridge_connected.md) (`constraint_wear_bridge_connected`)
