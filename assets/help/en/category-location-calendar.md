# Location and calendar

MDAuto category guide: 9 triggers, 2 actions, 2 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Triggers

- **Enter location radius** (`location_enter`) — Starts the macro when this happens: Enter location radius. Setup: lat,lon,radiusMeters e.g. 35.6892,51.3890,200.
- **Leave location radius** (`location_exit`) — Use this trigger when you want the macro to react to: Leave location radius. Parameter: lat,lon,radiusMeters e.g. 35.6892,51.3890,200.
- **Calendar event starting soon** (`calendar_soon`) — Starts the macro when this happens: Calendar event starting soon. Setup: Minutes before|optional title-contains, e.g. 15.
- **NFC tag scanned** (`nfc_tag`) — Use this trigger when you want the macro to react to: NFC tag scanned. Parameter: Optional: tag id or text contains.
- **GPS/location on** (`gps_on`) — Trigger — the macro runs as soon as this event occurs: GPS/location on. Configure it with: No parameter needed.
- **GPS/location off** (`gps_off`) — Use this trigger when you want the macro to react to: GPS/location off. Parameter: No parameter needed.
- **Photo taken** (`photo_taken`) — Trigger — the macro runs as soon as this event occurs: Photo taken. Configure it with: No parameter needed.
- **Weather condition** (`weather_changed`) — Trigger — the macro runs as soon as this event occurs: Weather condition. Configure it with: lat,lon|clear/cloudy/rain/snow/storm/fog (Open-Meteo, no key).
- **Calendar event ended** (`calendar_event_ended`) — Trigger — the macro runs as soon as this event occurs: Calendar event ended. Configure it with: Optional: title contains (needs Calendar permission).

## Actions

- **Set location update rate** (`set_location_update_rate`) — Action — when the macro reaches this step it does: Set location update rate. Configure it with: Seconds between location updates, e.g. 30; optional |metres.
- **Share location** (`share_location`) — Action — when the macro reaches this step it does: Share location. Configure it with: Optional: text before the maps link. Second field: Optional: app package to share with directly.

## Constraints

- **Inside/outside geofence** (`geofence_state`) — Constraint — blocks the macro unless this holds: Inside/outside geofence. Configure it with: lat,lon,radiusMeters|inside or |outside.
- **Weather is** (`weather_is`) — Add this constraint to allow the macro only when: Weather is. Parameter: lat,lon|clear/cloudy/rain/snow/storm/fog (cached 15 min).

<!-- v8 item pages -->
## Item help pages

- [Enter location radius](items/trigger_location_enter.md) (`trigger_location_enter`)
- [Leave location radius](items/trigger_location_exit.md) (`trigger_location_exit`)
- [Calendar event starting soon](items/trigger_calendar_soon.md) (`trigger_calendar_soon`)
- [NFC tag scanned](items/trigger_nfc_tag.md) (`trigger_nfc_tag`)
- [GPS/location on](items/trigger_gps_on.md) (`trigger_gps_on`)
- [GPS/location off](items/trigger_gps_off.md) (`trigger_gps_off`)
- [Photo taken](items/trigger_photo_taken.md) (`trigger_photo_taken`)
- [Weather condition](items/trigger_weather_changed.md) (`trigger_weather_changed`)
- [Calendar event ended](items/trigger_calendar_event_ended.md) (`trigger_calendar_event_ended`)
- [Set location update rate](items/action_set_location_update_rate.md) (`action_set_location_update_rate`)
- [Share location](items/action_share_location.md) (`action_share_location`)
- [Inside/outside geofence](items/constraint_geofence_state.md) (`constraint_geofence_state`)
- [Weather is](items/constraint_weather_is.md) (`constraint_weather_is`)
