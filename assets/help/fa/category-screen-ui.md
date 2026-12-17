# صفحه و رابط کاربری

راهنمای دسته MDAuto: 9 تریگر، 34 اکشن، 4 محدودیت. پارامترها طبق راهنمای ویرایشگرند و {متغیر} در پارامترهای متنی کار می‌کند.

## تریگرها

- **ظهور متن روی صفحه** (`screen_content`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: ظهور متن روی صفحه. با این تنظیمش کنید: متن شامل (نیاز به MDAuto watcher یا main دسترس‌پذیری).
- **کلیک روی عنصر رابط کاربری** (`ui_clicked`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: کلیک روی عنصر رابط کاربری. با این تنظیمش کنید: اختیاری: متن یا package شامل (نیاز به MDAuto watcher دسترس‌پذیری).
- **باز/بسته شدن صفحه‌کلید** (`keyboard_changed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: باز/بسته شدن صفحه‌کلید. پارامتر: بازکردن, closed, یا خالی (نیاز به MDAuto watcher دسترس‌پذیری).
- **کشیدن از لبه صفحه** (`swipe_gesture`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: کشیدن از لبه صفحه. با این تنظیمش کنید: لبه: left, right, top, bottom (نیاز به لایه permission).
- **باز/بسته شدن کشو** (`drawer_changed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: باز/بسته شدن کشو. پارامتر: بازکردن, closed, یا خالی.
- **لمس دکمه صحنه** (`scene_event`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: لمس دکمه صحنه. تنظیم: اختیاری: دکمه برچسب شامل.
- **ظهور متن در اسکرین‌شات** (`screenshot_content`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: ظهور متن در اسکرین‌شات. تنظیم: متن شامل, اختیاری |intervalSec|cooldownSec (min 15s; نیاز به watcher دسترس‌پذیری + tesseract در ترمینال; prefix re: برای regex).
- **لمس متن شناور** (`floating_text_clicked`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: لمس متن شناور. تنظیم: اختیاری: floating متن شامل (نیاز به لایه permission).
- **نمایش/پنهان شدن متن شناور** (`floating_text_shown_hidden`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: نمایش/پنهان شدن متن شناور. تنظیم: نمایش‌داده‌شد, hidden, یا خالی برای either.

## اکشن‌ها

- **گرفتن اسکرین‌شات** (`screenshot`) — این گام را به‌ترتیب اجرا می‌کند: گرفتن اسکرین‌شات. تنظیم: پارامتر لازم نیست.
- **کلیک UI عنصر** (`ui_click`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: کلیک UI عنصر. با این تنظیمش کنید: Visible متن, یا id:view_id (نیاز به دسترس‌پذیری).
- **تنظیم UI متن فیلد** (`ui_set_text`) — این گام را به‌ترتیب اجرا می‌کند: تنظیم UI متن فیلد. تنظیم: فیلد متن یا id:view_id; خالی = focused فیلد. فیلد دوم: متن به تنظیم.
- **Paste به UI فیلد** (`ui_paste`) — این گام را به‌ترتیب اجرا می‌کند: Paste به UI فیلد. تنظیم: متن به paste; خالی = paste کلیپ‌بورد.
- **سراسری اکشن (بازگشت/خانه/...)** (`global_action`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: سراسری اکشن (بازگشت/خانه/...). پارامتر: بازگشت, خانه, recents, اعلان‌ها, quicksettings, split.
- **صحنه گفتگو (متن + دکمه‌ها)** (`scene_dialog`) — این گام را به‌ترتیب اجرا می‌کند: صحنه گفتگو (متن + دکمه‌ها). تنظیم: متن به نمایش (title|متن also کارکردنها). فیلد دوم: دکمه‌ها|متغیر, مثلاً Yes,No,Maybe|choice (پیش‌فرض OK,لغو|صحنه_نتیجه).
- **Floating دکمه روشن/خاموش** (`floating_button`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: Floating دکمه روشن/خاموش. با این تنظیمش کنید: روشن, خاموش, یا تغییر. فیلد دوم: اختیاری: ماکرو نام/id the دکمه اجراها.
- **کلید رویداد** (`key_event`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: کلید رویداد. با این تنظیمش کنید: کلید نام (بازگشت, خانه, recents, اعلان‌ها, quicksettings, صدا_بالا, ورود...) یا numeric کلید کد.
- **خواندن صفحه** (`read_screen`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: خواندن صفحه. با این تنظیمش کنید: متغیر برای صفحه متن (پیش‌فرض صفحه_متن; نیاز به دسترس‌پذیری).
- **بررسی متن صفحه** (`check_text_screen`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: بررسی متن صفحه. پارامتر: متن به find روشن صفحه (نیاز به دسترس‌پذیری). فیلد دوم: متغیر برای درست/نادرست (پیش‌فرض متن_روشن_صفحه).
- **اعلان پاک‌کردن** (`notification_clear`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: اعلان پاک‌کردن. پارامتر: اختیاری: package یا متن شامل; comma-separated packages (نیاز به اعلان access).
- **اعلان بستن** (`notification_dismiss`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: اعلان بستن. با این تنظیمش کنید: اختیاری: package یا متن شامل (نیاز به اعلان access).
- **گرفتن اعلان‌ها** (`get_notifications`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: گرفتن اعلان‌ها. پارامتر: متغیر برای اعلان‌ها (پیش‌فرض اعلان‌ها; نیاز به اعلان access). فیلد دوم: اختیاری: comma-separated packages به include.
- **بیومتریک احراز** (`biometric_auth`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: بیومتریک احراز. پارامتر: متغیر برای authenticated/cancelled (پیش‌فرض احراز_نتیجه).
- **کلیک اعلان** (`notification_click`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: کلیک اعلان. با این تنظیمش کنید: اختیاری: package یا متن شامل. فیلد دوم: اختیاری: اکشن دکمه متن یا شماره (0 = اعلان).
- **چرخش اجباری صفحه** (`force_rotation`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: چرخش اجباری صفحه. پارامتر: عمودی, افقی, reverse_عمودی, reverse_افقی, خودکار (نیاز به لایه).
- **تمام‌صفحه غوطه‌ور** (`immersive_mode`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: تمام‌صفحه غوطه‌ور. پارامتر: ثانیه به stay fullscreen, مثلاً 30 (لمس exits).
- **فشردن بازگشت/خانه/اخیر** (`press_system_button`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: فشردن بازگشت/خانه/اخیر. با این تنظیمش کنید: بازگشت, خانه, recents, اعلان‌ها, quicksettings, split (نیاز به دسترس‌پذیری).
- **ثبت مختصات لمس بعدی** (`capture_next_tap`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: ثبت مختصات لمس بعدی. پارامتر: متغیر برای x,y (پیش‌فرض لمس_xy; نیاز به لایه). فیلد دوم: اختیاری: مهلت ثانیه.
- **مسدود کردن لمس** (`block_touches`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: مسدود کردن لمس. با این تنظیمش کنید: روشن یا خاموش (auto-off after مهلت برای safety; نیاز به لایه). فیلد دوم: اختیاری: ثانیه before auto-off (پیش‌فرض 30, max 300).
- **اسکرین‌شات و تشخیص متن** (`screenshot_ocr`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: اسکرین‌شات و تشخیص متن. پارامتر: متغیر برای متن (پیش‌فرض ocr_متن; نیاز به watcher دسترس‌پذیری + tesseract).
- **جایگزینی متن انتخاب‌شده** (`replace_selected_text`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: جایگزینی متن انتخاب‌شده. پارامتر: Replacement متن (نیاز به MDAuto watcher دسترس‌پذیری).
- **پویانمایی روی صفحه** (`animation_overlay`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: پویانمایی روی صفحه. با این تنظیمش کنید: متن به animate (نیاز به لایه permission). فیلد دوم: اختیاری: ثانیه|style (bounce, fade, pulse).
- **کشوی برنامه‌ها روی صفحه** (`app_drawer_overlay`) — این گام را به‌ترتیب اجرا می‌کند: کشوی برنامه‌ها روی صفحه. تنظیم: اختیاری: filter متن شامل (نیاز به لایه permission).
- **نمایش/پنهان کشوی ماکرو** (`drawer_show`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: نمایش/پنهان کشوی ماکرو. با این تنظیمش کنید: روشن, خاموش, یا تغییر (نیاز به لایه permission). فیلد دوم: اختیاری: دسته filter.
- **نمایش/پنهان صحنه** (`scene_show`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: نمایش/پنهان صحنه. پارامتر: Title|متن|دکمه1,دکمه2 یا خاموش (نیاز به لایه permission). فیلد دوم: اختیاری: متغیر برای لمس‌شد دکمه.
- **نور لبه صفحه** (`edge_light`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: نور لبه صفحه. با این تنظیمش کنید: ثانیه, مثلاً 5; یا خاموش (نیاز به لایه permission). فیلد دوم: اختیاری: colour #RRGGBB.
- **دایره دوربین روی صفحه** (`camera_circle`) — این گام را به‌ترتیب اجرا می‌کند: دایره دوربین روی صفحه. تنظیم: ثانیه, مثلاً 5; یا خاموش (نیاز به لایه permission). فیلد دوم: اختیاری: colour #RRGGBB.
- **حرکت کشیدن/لمس** (`gesture_swipe`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: حرکت کشیدن/لمس. با این تنظیمش کنید: x1,y1,x2,y2 یا لمس:x,y (pixels یا %; نیاز به watcher دسترس‌پذیری). فیلد دوم: اختیاری: duration ms.
- **اسکرول عنصر رابط کاربری** (`ui_scroll`) — این گام را به‌ترتیب اجرا می‌کند: اسکرول عنصر رابط کاربری. تنظیم: بازارسال, backward, بالا, پایین, left, right (نیاز به watcher دسترس‌پذیری).
- **بررسی تصویر روی صفحه** (`check_image_screen`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: بررسی تصویر روی صفحه. با این تنظیمش کنید: Template تصویر مسیر (relative = Download/MDAuto; نیاز به watcher دسترس‌پذیری). فیلد دوم: اختیاری: thresholdPercent|متغیر (پیش‌فرض 85|تصویر_روشن_صفحه).
- **بررسی رنگ پیکسل** (`check_pixel_color`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: بررسی رنگ پیکسل. با این تنظیمش کنید: x,y در pixels یا درصد, مثلاً 50%,50% (نیاز به watcher دسترس‌پذیری). فیلد دوم: اختیاری: #RRGGBB|tolerance|متغیر (پیش‌فرض tolerance 24, var pixel_match; {pixel_color} تنظیم).
- **بررسی متن در اسکرین‌شات** (`check_text_screenshot`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: بررسی متن در اسکرین‌شات. با این تنظیمش کنید: متن شامل, یا re:regex (نیاز به watcher دسترس‌پذیری + tesseract). فیلد دوم: اختیاری: متغیر برای درست/نادرست (پیش‌فرض متن_در_اسکرین‌شات).
- **پاک کردن گفتگوها و لایه‌ها** (`clear_dialog`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: پاک کردن گفتگوها و لایه‌ها. پارامتر: اختیاری: گفتگو, صحنه, کشو, floating, یا خالی برای همه.

## محدودیت‌ها

- **صفحه‌کلید نمایش داده می‌شود** (`keyboard_showing`) — محدودیت — جلوی ماکرو را می‌گیرد مگر این برقرار باشد: صفحه‌کلید نمایش داده می‌شود. با این تنظیمش کنید: اختیاری: خاموش (نیاز به MDAuto watcher دسترس‌پذیری).
- **نمایش لایه روی صفحه** (`overlay_showing`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: نمایش لایه روی صفحه. تنظیم: کشو, صحنه, لبه_نور, دوربین_circle, floating, animation, بلوک_touches; اختیاری |خاموش.
- **متن شناور نمایش داده می‌شود** (`floating_text_showing`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: متن شناور نمایش داده می‌شود. تنظیم: اختیاری: خاموش.
- **دکمه شناور نمایش داده می‌شود** (`floating_button_showing`) — این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز باشد: دکمه شناور نمایش داده می‌شود. پارامتر: اختیاری: خاموش.

<!-- v8 item pages -->
## صفحه راهنمای موردها

- [ظهور متن روی صفحه](items/trigger_screen_content.md) (`trigger_screen_content`)
- [کلیک روی عنصر رابط کاربری](items/trigger_ui_clicked.md) (`trigger_ui_clicked`)
- [باز/بسته شدن صفحه‌کلید](items/trigger_keyboard_changed.md) (`trigger_keyboard_changed`)
- [کشیدن از لبه صفحه](items/trigger_swipe_gesture.md) (`trigger_swipe_gesture`)
- [باز/بسته شدن کشو](items/trigger_drawer_changed.md) (`trigger_drawer_changed`)
- [لمس دکمه صحنه](items/trigger_scene_event.md) (`trigger_scene_event`)
- [ظهور متن در اسکرین‌شات](items/trigger_screenshot_content.md) (`trigger_screenshot_content`)
- [لمس متن شناور](items/trigger_floating_text_clicked.md) (`trigger_floating_text_clicked`)
- [نمایش/پنهان شدن متن شناور](items/trigger_floating_text_shown_hidden.md) (`trigger_floating_text_shown_hidden`)
- [گرفتن اسکرین‌شات](items/action_screenshot.md) (`action_screenshot`)
- [کلیک UI عنصر](items/action_ui_click.md) (`action_ui_click`)
- [تنظیم UI متن فیلد](items/action_ui_set_text.md) (`action_ui_set_text`)
- [Paste به UI فیلد](items/action_ui_paste.md) (`action_ui_paste`)
- [سراسری اکشن (بازگشت/خانه/...)](items/action_global_action.md) (`action_global_action`)
- [صحنه گفتگو (متن + دکمه‌ها)](items/action_scene_dialog.md) (`action_scene_dialog`)
- [Floating دکمه روشن/خاموش](items/action_floating_button.md) (`action_floating_button`)
- [کلید رویداد](items/action_key_event.md) (`action_key_event`)
- [خواندن صفحه](items/action_read_screen.md) (`action_read_screen`)
- [بررسی متن صفحه](items/action_check_text_screen.md) (`action_check_text_screen`)
- [اعلان پاک‌کردن](items/action_notification_clear.md) (`action_notification_clear`)
- [اعلان بستن](items/action_notification_dismiss.md) (`action_notification_dismiss`)
- [گرفتن اعلان‌ها](items/action_get_notifications.md) (`action_get_notifications`)
- [بیومتریک احراز](items/action_biometric_auth.md) (`action_biometric_auth`)
- [کلیک اعلان](items/action_notification_click.md) (`action_notification_click`)
- [چرخش اجباری صفحه](items/action_force_rotation.md) (`action_force_rotation`)
- [تمام‌صفحه غوطه‌ور](items/action_immersive_mode.md) (`action_immersive_mode`)
- [فشردن بازگشت/خانه/اخیر](items/action_press_system_button.md) (`action_press_system_button`)
- [ثبت مختصات لمس بعدی](items/action_capture_next_tap.md) (`action_capture_next_tap`)
- [مسدود کردن لمس](items/action_block_touches.md) (`action_block_touches`)
- [اسکرین‌شات و تشخیص متن](items/action_screenshot_ocr.md) (`action_screenshot_ocr`)
- [جایگزینی متن انتخاب‌شده](items/action_replace_selected_text.md) (`action_replace_selected_text`)
- [پویانمایی روی صفحه](items/action_animation_overlay.md) (`action_animation_overlay`)
- [کشوی برنامه‌ها روی صفحه](items/action_app_drawer_overlay.md) (`action_app_drawer_overlay`)
- [نمایش/پنهان کشوی ماکرو](items/action_drawer_show.md) (`action_drawer_show`)
- [نمایش/پنهان صحنه](items/action_scene_show.md) (`action_scene_show`)
- [نور لبه صفحه](items/action_edge_light.md) (`action_edge_light`)
- [دایره دوربین روی صفحه](items/action_camera_circle.md) (`action_camera_circle`)
- [حرکت کشیدن/لمس](items/action_gesture_swipe.md) (`action_gesture_swipe`)
- [اسکرول عنصر رابط کاربری](items/action_ui_scroll.md) (`action_ui_scroll`)
- [بررسی تصویر روی صفحه](items/action_check_image_screen.md) (`action_check_image_screen`)
- [بررسی رنگ پیکسل](items/action_check_pixel_color.md) (`action_check_pixel_color`)
- [بررسی متن در اسکرین‌شات](items/action_check_text_screenshot.md) (`action_check_text_screenshot`)
- [پاک کردن گفتگوها و لایه‌ها](items/action_clear_dialog.md) (`action_clear_dialog`)
- [صفحه‌کلید نمایش داده می‌شود](items/constraint_keyboard_showing.md) (`constraint_keyboard_showing`)
- [نمایش لایه روی صفحه](items/constraint_overlay_showing.md) (`constraint_overlay_showing`)
- [متن شناور نمایش داده می‌شود](items/constraint_floating_text_showing.md) (`constraint_floating_text_showing`)
- [دکمه شناور نمایش داده می‌شود](items/constraint_floating_button_showing.md) (`constraint_floating_button_showing`)
