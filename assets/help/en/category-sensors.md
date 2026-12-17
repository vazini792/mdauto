# Sensors

MDAuto category guide: 15 triggers, 0 actions, 6 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Triggers

- **Headphones plugged in** (`headset_plugged`) — Trigger — the macro runs as soon as this event occurs: Headphones plugged in. Configure it with: No parameter needed.
- **Headphones unplugged** (`headset_unplugged`) — Starts the macro when this happens: Headphones unplugged. Setup: No parameter needed.
- **Device shaken** (`shake`) — Use this trigger when you want the macro to react to: Device shaken. Parameter: Optional: strength threshold, e.g. 18 (default).
- **Light above lux** (`light_above`) — Trigger — the macro runs as soon as this event occurs: Light above lux. Configure it with: Lux, e.g. 100.
- **Light below lux** (`light_below`) — Trigger — the macro runs as soon as this event occurs: Light below lux. Configure it with: Lux, e.g. 100.
- **Proximity near** (`proximity_near`) — Starts the macro when this happens: Proximity near. Setup: No parameter needed.
- **Proximity far** (`proximity_far`) — Use this trigger when you want the macro to react to: Proximity far. Parameter: No parameter needed.
- **Flip face up** (`flip_face_up`) — Starts the macro when this happens: Flip face up. Setup: No parameter needed.
- **Flip face down** (`flip_face_down`) — Trigger — the macro runs as soon as this event occurs: Flip face down. Configure it with: No parameter needed.
- **Orientation portrait** (`orientation_portrait`) — Trigger — the macro runs as soon as this event occurs: Orientation portrait. Configure it with: No parameter needed.
- **Orientation landscape** (`orientation_landscape`) — Trigger — the macro runs as soon as this event occurs: Orientation landscape. Configure it with: No parameter needed.
- **Sensor threshold** (`sensor_threshold`) — Starts the macro when this happens: Sensor threshold. Setup: sensor|above|value or sensor|below|value or sensor|range|min|max; optional |componentIndex (sensor: light, proximity, accelerometer, gyroscope, magnetic, pressure, humidity, temperature, step, gravity, rotation, or TYPE number).
- **Fold angle changed** (`fold_angle_changed`) — Use this trigger when you want the macro to react to: Fold angle changed. Parameter: Optional: degrees threshold crossing, e.g. 90.
- **Activity recognised** (`activity_recognition_changed`) — Use this trigger when you want the macro to react to: Activity recognised. Parameter: still, walking, driving, or empty (accelerometer heuristic, no Play services).
- **Sleep likely detected** (`sleep_detected`) — Use this trigger when you want the macro to react to: Sleep likely detected. Parameter: Minutes still with screen off, e.g. 60 (heuristic).

## Constraints

- **Light level compares** (`light_level`) — The macro runs only if this is true at trigger time: Light level compares. Setup: op|lux, e.g. >|100 (one-shot sensor read).
- **Proximity near/far** (`proximity_state`) — The macro runs only if this is true at trigger time: Proximity near/far. Setup: near or far (one-shot sensor read).
- **Sensor value compares** (`sensor_value`) — The macro runs only if this is true at trigger time: Sensor value compares. Setup: sensor|op|value, optional |componentIndex.
- **Device orientation is** (`device_orientation_is`) — Constraint — blocks the macro unless this holds: Device orientation is. Configure it with: face_up, face_down, portrait, landscape.
- **Fold angle compares** (`fold_angle_is`) — The macro runs only if this is true at trigger time: Fold angle compares. Setup: op|degrees, e.g. >|90 (hinge sensor where present).
- **Activity is** (`activity_is`) — Constraint — blocks the macro unless this holds: Activity is. Configure it with: still, walking, driving (accelerometer heuristic).

<!-- v8 item pages -->
## Item help pages

- [Headphones plugged in](items/trigger_headset_plugged.md) (`trigger_headset_plugged`)
- [Headphones unplugged](items/trigger_headset_unplugged.md) (`trigger_headset_unplugged`)
- [Device shaken](items/trigger_shake.md) (`trigger_shake`)
- [Light above lux](items/trigger_light_above.md) (`trigger_light_above`)
- [Light below lux](items/trigger_light_below.md) (`trigger_light_below`)
- [Proximity near](items/trigger_proximity_near.md) (`trigger_proximity_near`)
- [Proximity far](items/trigger_proximity_far.md) (`trigger_proximity_far`)
- [Flip face up](items/trigger_flip_face_up.md) (`trigger_flip_face_up`)
- [Flip face down](items/trigger_flip_face_down.md) (`trigger_flip_face_down`)
- [Orientation portrait](items/trigger_orientation_portrait.md) (`trigger_orientation_portrait`)
- [Orientation landscape](items/trigger_orientation_landscape.md) (`trigger_orientation_landscape`)
- [Sensor threshold](items/trigger_sensor_threshold.md) (`trigger_sensor_threshold`)
- [Fold angle changed](items/trigger_fold_angle_changed.md) (`trigger_fold_angle_changed`)
- [Activity recognised](items/trigger_activity_recognition_changed.md) (`trigger_activity_recognition_changed`)
- [Sleep likely detected](items/trigger_sleep_detected.md) (`trigger_sleep_detected`)
- [Light level compares](items/constraint_light_level.md) (`constraint_light_level`)
- [Proximity near/far](items/constraint_proximity_state.md) (`constraint_proximity_state`)
- [Sensor value compares](items/constraint_sensor_value.md) (`constraint_sensor_value`)
- [Device orientation is](items/constraint_device_orientation_is.md) (`constraint_device_orientation_is`)
- [Fold angle compares](items/constraint_fold_angle_is.md) (`constraint_fold_angle_is`)
- [Activity is](items/constraint_activity_is.md) (`constraint_activity_is`)
