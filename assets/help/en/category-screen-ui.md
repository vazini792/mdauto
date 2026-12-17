# Screen and UI

MDAuto category guide: 9 triggers, 34 actions, 4 constraints. Parameters follow the editor hints; {variables} work in text parameters.

## Triggers

- **Screen content appears** (`screen_content`) — Trigger — the macro runs as soon as this event occurs: Screen content appears. Configure it with: Text contains (needs MDAuto watcher or main accessibility).
- **UI element clicked** (`ui_clicked`) — Trigger — the macro runs as soon as this event occurs: UI element clicked. Configure it with: Optional: text or package contains (needs MDAuto watcher accessibility).
- **Keyboard opened/closed** (`keyboard_changed`) — Use this trigger when you want the macro to react to: Keyboard opened/closed. Parameter: opened, closed, or empty (needs MDAuto watcher accessibility).
- **Swipe from screen edge** (`swipe_gesture`) — Trigger — the macro runs as soon as this event occurs: Swipe from screen edge. Configure it with: Edge: left, right, top, bottom (needs overlay permission).
- **Drawer opened/closed** (`drawer_changed`) — Use this trigger when you want the macro to react to: Drawer opened/closed. Parameter: opened, closed, or empty.
- **Scene button tapped** (`scene_event`) — Starts the macro when this happens: Scene button tapped. Setup: Optional: button label contains.
- **Screenshot content appears** (`screenshot_content`) — Starts the macro when this happens: Screenshot content appears. Setup: Text contains, optional |intervalSec|cooldownSec (min 15s; needs watcher accessibility + tesseract in terminal; prefix re: for regex).
- **Floating text tapped** (`floating_text_clicked`) — Starts the macro when this happens: Floating text tapped. Setup: Optional: floating text contains (needs overlay permission).
- **Floating text shown/hidden** (`floating_text_shown_hidden`) — Starts the macro when this happens: Floating text shown/hidden. Setup: shown, hidden, or empty for either.

## Actions

- **Take screenshot** (`screenshot`) — Runs this step in order: Take screenshot. Setup: No parameter needed.
- **Click UI element** (`ui_click`) — Action — when the macro reaches this step it does: Click UI element. Configure it with: Visible text, or id:view_id (needs Accessibility).
- **Set UI text field** (`ui_set_text`) — Runs this step in order: Set UI text field. Setup: Field text or id:view_id; empty = focused field. Second field: Text to set.
- **Paste into UI field** (`ui_paste`) — Runs this step in order: Paste into UI field. Setup: Text to paste; empty = paste clipboard.
- **Global action (back/home/...)** (`global_action`) — Add this action to make the macro do: Global action (back/home/...). Parameter: back, home, recents, notifications, quicksettings, split.
- **Scene dialog (text + buttons)** (`scene_dialog`) — Runs this step in order: Scene dialog (text + buttons). Setup: Text to show (title|text also works). Second field: Buttons|variable, e.g. Yes,No,Maybe|choice (default OK,Cancel|scene_result).
- **Floating button on/off** (`floating_button`) — Action — when the macro reaches this step it does: Floating button on/off. Configure it with: on, off, or toggle. Second field: Optional: macro name/id the button runs.
- **Key event** (`key_event`) — Action — when the macro reaches this step it does: Key event. Configure it with: Key name (back, home, recents, notifications, quicksettings, volume_up, enter...) or numeric key code.
- **Read screen** (`read_screen`) — Action — when the macro reaches this step it does: Read screen. Configure it with: Variable for screen text (default screen_text; needs Accessibility).
- **Check text screen** (`check_text_screen`) — Add this action to make the macro do: Check text screen. Parameter: Text to find on screen (needs Accessibility). Second field: Variable for true/false (default text_on_screen).
- **Notification clear** (`notification_clear`) — Add this action to make the macro do: Notification clear. Parameter: Optional: package or text contains; comma-separated packages (needs Notification access).
- **Notification dismiss** (`notification_dismiss`) — Action — when the macro reaches this step it does: Notification dismiss. Configure it with: Optional: package or text contains (needs Notification access).
- **Get notifications** (`get_notifications`) — Add this action to make the macro do: Get notifications. Parameter: Variable for notifications (default notifications; needs Notification access). Second field: Optional: comma-separated packages to include.
- **Biometric auth** (`biometric_auth`) — Add this action to make the macro do: Biometric auth. Parameter: Variable for authenticated/cancelled (default auth_result).
- **Click notification** (`notification_click`) — Action — when the macro reaches this step it does: Click notification. Configure it with: Optional: package or text contains. Second field: Optional: action button text or number (0 = notification).
- **Force screen rotation** (`force_rotation`) — Add this action to make the macro do: Force screen rotation. Parameter: portrait, landscape, reverse_portrait, reverse_landscape, auto (needs overlay).
- **Immersive fullscreen** (`immersive_mode`) — Add this action to make the macro do: Immersive fullscreen. Parameter: Seconds to stay fullscreen, e.g. 30 (tap exits).
- **Press Back/Home/Recents** (`press_system_button`) — Action — when the macro reaches this step it does: Press Back/Home/Recents. Configure it with: back, home, recents, notifications, quicksettings, split (needs Accessibility).
- **Capture next tap coordinates** (`capture_next_tap`) — Add this action to make the macro do: Capture next tap coordinates. Parameter: Variable for x,y (default tap_xy; needs overlay). Second field: Optional: timeout seconds.
- **Block touches** (`block_touches`) — Action — when the macro reaches this step it does: Block touches. Configure it with: on or off (auto-off after timeout for safety; needs overlay). Second field: Optional: seconds before auto-off (default 30, max 300).
- **Screenshot + OCR** (`screenshot_ocr`) — Add this action to make the macro do: Screenshot + OCR. Parameter: Variable for text (default ocr_text; needs watcher accessibility + tesseract).
- **Replace selected text** (`replace_selected_text`) — Add this action to make the macro do: Replace selected text. Parameter: Replacement text (needs MDAuto watcher accessibility).
- **Animation overlay** (`animation_overlay`) — Action — when the macro reaches this step it does: Animation overlay. Configure it with: Text to animate (needs overlay permission). Second field: Optional: seconds|style (bounce, fade, pulse).
- **App drawer overlay** (`app_drawer_overlay`) — Runs this step in order: App drawer overlay. Setup: Optional: filter text contains (needs overlay permission).
- **Show/hide macro drawer** (`drawer_show`) — Action — when the macro reaches this step it does: Show/hide macro drawer. Configure it with: on, off, or toggle (needs overlay permission). Second field: Optional: category filter.
- **Show/hide scene overlay** (`scene_show`) — Add this action to make the macro do: Show/hide scene overlay. Parameter: Title|text|button1,button2 or off (needs overlay permission). Second field: Optional: variable for tapped button.
- **Edge light overlay** (`edge_light`) — Action — when the macro reaches this step it does: Edge light overlay. Configure it with: Seconds, e.g. 5; or off (needs overlay permission). Second field: Optional: colour #RRGGBB.
- **Camera circle overlay** (`camera_circle`) — Runs this step in order: Camera circle overlay. Setup: Seconds, e.g. 5; or off (needs overlay permission). Second field: Optional: colour #RRGGBB.
- **Gesture swipe/tap (accessibility)** (`gesture_swipe`) — Action — when the macro reaches this step it does: Gesture swipe/tap (accessibility). Configure it with: x1,y1,x2,y2 or tap:x,y (pixels or %; needs watcher accessibility). Second field: Optional: duration ms.
- **Scroll UI element** (`ui_scroll`) — Runs this step in order: Scroll UI element. Setup: forward, backward, up, down, left, right (needs watcher accessibility).
- **Check image on screen** (`check_image_screen`) — Action — when the macro reaches this step it does: Check image on screen. Configure it with: Template image path (relative = Download/MDAuto; needs watcher accessibility). Second field: Optional: thresholdPercent|variable (default 85|image_on_screen).
- **Check pixel colour** (`check_pixel_color`) — Action — when the macro reaches this step it does: Check pixel colour. Configure it with: x,y in pixels or percent, e.g. 50%,50% (needs watcher accessibility). Second field: Optional: #RRGGBB|tolerance|variable (default tolerance 24, var pixel_match; {pixel_color} set).
- **Check text in screenshot** (`check_text_screenshot`) — Action — when the macro reaches this step it does: Check text in screenshot. Configure it with: Text contains, or re:regex (needs watcher accessibility + tesseract). Second field: Optional: variable for true/false (default text_in_screenshot).
- **Clear dialogs/overlays** (`clear_dialog`) — Add this action to make the macro do: Clear dialogs/overlays. Parameter: Optional: dialog, scene, drawer, floating, or empty for all.

## Constraints

- **Keyboard showing** (`keyboard_showing`) — Constraint — blocks the macro unless this holds: Keyboard showing. Configure it with: Optional: off (needs MDAuto watcher accessibility).
- **Overlay showing** (`overlay_showing`) — The macro runs only if this is true at trigger time: Overlay showing. Setup: drawer, scene, edge_light, camera_circle, floating, animation, block_touches; optional |off.
- **Floating text showing** (`floating_text_showing`) — The macro runs only if this is true at trigger time: Floating text showing. Setup: Optional: off.
- **Floating button showing** (`floating_button_showing`) — Add this constraint to allow the macro only when: Floating button showing. Parameter: Optional: off.

<!-- v8 item pages -->
## Item help pages

- [Screen content appears](items/trigger_screen_content.md) (`trigger_screen_content`)
- [UI element clicked](items/trigger_ui_clicked.md) (`trigger_ui_clicked`)
- [Keyboard opened/closed](items/trigger_keyboard_changed.md) (`trigger_keyboard_changed`)
- [Swipe from screen edge](items/trigger_swipe_gesture.md) (`trigger_swipe_gesture`)
- [Drawer opened/closed](items/trigger_drawer_changed.md) (`trigger_drawer_changed`)
- [Scene button tapped](items/trigger_scene_event.md) (`trigger_scene_event`)
- [Screenshot content appears](items/trigger_screenshot_content.md) (`trigger_screenshot_content`)
- [Floating text tapped](items/trigger_floating_text_clicked.md) (`trigger_floating_text_clicked`)
- [Floating text shown/hidden](items/trigger_floating_text_shown_hidden.md) (`trigger_floating_text_shown_hidden`)
- [Take screenshot](items/action_screenshot.md) (`action_screenshot`)
- [Click UI element](items/action_ui_click.md) (`action_ui_click`)
- [Set UI text field](items/action_ui_set_text.md) (`action_ui_set_text`)
- [Paste into UI field](items/action_ui_paste.md) (`action_ui_paste`)
- [Global action (back/home/...)](items/action_global_action.md) (`action_global_action`)
- [Scene dialog (text + buttons)](items/action_scene_dialog.md) (`action_scene_dialog`)
- [Floating button on/off](items/action_floating_button.md) (`action_floating_button`)
- [Key event](items/action_key_event.md) (`action_key_event`)
- [Read screen](items/action_read_screen.md) (`action_read_screen`)
- [Check text screen](items/action_check_text_screen.md) (`action_check_text_screen`)
- [Notification clear](items/action_notification_clear.md) (`action_notification_clear`)
- [Notification dismiss](items/action_notification_dismiss.md) (`action_notification_dismiss`)
- [Get notifications](items/action_get_notifications.md) (`action_get_notifications`)
- [Biometric auth](items/action_biometric_auth.md) (`action_biometric_auth`)
- [Click notification](items/action_notification_click.md) (`action_notification_click`)
- [Force screen rotation](items/action_force_rotation.md) (`action_force_rotation`)
- [Immersive fullscreen](items/action_immersive_mode.md) (`action_immersive_mode`)
- [Press Back/Home/Recents](items/action_press_system_button.md) (`action_press_system_button`)
- [Capture next tap coordinates](items/action_capture_next_tap.md) (`action_capture_next_tap`)
- [Block touches](items/action_block_touches.md) (`action_block_touches`)
- [Screenshot + OCR](items/action_screenshot_ocr.md) (`action_screenshot_ocr`)
- [Replace selected text](items/action_replace_selected_text.md) (`action_replace_selected_text`)
- [Animation overlay](items/action_animation_overlay.md) (`action_animation_overlay`)
- [App drawer overlay](items/action_app_drawer_overlay.md) (`action_app_drawer_overlay`)
- [Show/hide macro drawer](items/action_drawer_show.md) (`action_drawer_show`)
- [Show/hide scene overlay](items/action_scene_show.md) (`action_scene_show`)
- [Edge light overlay](items/action_edge_light.md) (`action_edge_light`)
- [Camera circle overlay](items/action_camera_circle.md) (`action_camera_circle`)
- [Gesture swipe/tap (accessibility)](items/action_gesture_swipe.md) (`action_gesture_swipe`)
- [Scroll UI element](items/action_ui_scroll.md) (`action_ui_scroll`)
- [Check image on screen](items/action_check_image_screen.md) (`action_check_image_screen`)
- [Check pixel colour](items/action_check_pixel_color.md) (`action_check_pixel_color`)
- [Check text in screenshot](items/action_check_text_screenshot.md) (`action_check_text_screenshot`)
- [Clear dialogs/overlays](items/action_clear_dialog.md) (`action_clear_dialog`)
- [Keyboard showing](items/constraint_keyboard_showing.md) (`constraint_keyboard_showing`)
- [Overlay showing](items/constraint_overlay_showing.md) (`constraint_overlay_showing`)
- [Floating text showing](items/constraint_floating_text_showing.md) (`constraint_floating_text_showing`)
- [Floating button showing](items/constraint_floating_button_showing.md) (`constraint_floating_button_showing`)
