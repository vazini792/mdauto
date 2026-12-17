# دستگاه و باتری

راهنمای دسته MDAuto: 33 تریگر، 1 اکشن، 3 محدودیت. پارامترها طبق راهنمای ویرایشگرند و {متغیر} در پارامترهای متنی کار می‌کند.

## تریگرها

- **باتری پایین %** (`battery_low`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: باتری پایین %. پارامتر: درصد, مثلاً 20.
- **باتری بالای %** (`battery_high`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: باتری بالای %. پارامتر: درصد, مثلاً 20.
- **شارژر متصل** (`charger_on`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: شارژر متصل. با این تنظیمش کنید: پارامتر لازم نیست.
- **شارژر قطع** (`charger_off`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: شارژر قطع. پارامتر: پارامتر لازم نیست.
- **صفحه روشن** (`screen_on`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: صفحه روشن. پارامتر: پارامتر لازم نیست.
- **صفحه خاموش** (`screen_off`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: صفحه خاموش. تنظیم: پارامتر لازم نیست.
- **باتری دما بالای** (`battery_temp_above`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: باتری دما بالای. پارامتر: درجه سلسیوس, مثلاً 40.
- **باتری دما پایین** (`battery_temp_below`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: باتری دما پایین. پارامتر: درجه سلسیوس, مثلاً 10.
- **ذخیره باتری روشن** (`battery_saver_on`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: ذخیره باتری روشن. تنظیم: پارامتر لازم نیست.
- **ذخیره باتری خاموش** (`battery_saver_off`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: ذخیره باتری خاموش. با این تنظیمش کنید: پارامتر لازم نیست.
- **دستگاه بازشد** (`device_unlocked`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: دستگاه بازشد. تنظیم: پارامتر لازم نیست.
- **USB متصل** (`usb_connected`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: USB متصل. با این تنظیمش کنید: پارامتر لازم نیست.
- **USB قطع** (`usb_disconnected`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: USB قطع. تنظیم: پارامتر لازم نیست.
- **تیره تم روشن** (`dark_theme_on`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: تیره تم روشن. با این تنظیمش کنید: پارامتر لازم نیست.
- **تیره تم خاموش** (`dark_theme_off`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: تیره تم خاموش. پارامتر: پارامتر لازم نیست.
- **خودکار چرخش روشن** (`auto_rotate_on`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: خودکار چرخش روشن. با این تنظیمش کنید: پارامتر لازم نیست.
- **خودکار چرخش خاموش** (`auto_rotate_off`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: خودکار چرخش خاموش. پارامتر: پارامتر لازم نیست.
- **زنگ بی‌صدا** (`ringer_silent`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: زنگ بی‌صدا. پارامتر: پارامتر لازم نیست.
- **زنگ لرزش** (`ringer_vibrate`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: زنگ لرزش. تنظیم: پارامتر لازم نیست.
- **زنگ عادی** (`ringer_normal`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: زنگ عادی. پارامتر: پارامتر لازم نیست.
- **داک متصل** (`dock_connected`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: داک متصل. با این تنظیمش کنید: اختیاری: desk, خودرو, یا هر.
- **داک قطع** (`dock_disconnected`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: داک قطع. تنظیم: پارامتر لازم نیست.
- **چراغ‌قوه روشن** (`torch_on`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: چراغ‌قوه روشن. پارامتر: پارامتر لازم نیست.
- **چراغ‌قوه خاموش** (`torch_off`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: چراغ‌قوه خاموش. تنظیم: پارامتر لازم نیست.
- **زنگ نه بی‌صدا** (`ringer_not_silent`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: زنگ نه بی‌صدا. پارامتر: پارامتر لازم نیست.
- **باتری دما تغییرکرد** (`battery_temp_changed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: باتری دما تغییرکرد. پارامتر: اختیاری: متغیر برای دما.
- **تلاش ناموفق باز کردن قفل** (`failed_unlock`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: تلاش ناموفق باز کردن قفل. با این تنظیمش کنید: اختیاری: minimum consecutive failures (نیاز به device-admin watcher).
- **تغییر استفاده از دوربین** (`camera_in_use_changed`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: تغییر استفاده از دوربین. با این تنظیمش کنید: روشن = در use, خاموش = آزاد, خالی = either.
- **تغییر استفاده از میکروفون** (`mic_in_use_changed`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: تغییر استفاده از میکروفون. تنظیم: روشن = ضبط, خاموش = آزاد, خالی = either.
- **فشردن دکمه صدا** (`volume_button_pressed`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: فشردن دکمه صدا. تنظیم: بالا, پایین, یا خالی (نیاز به MDAuto watcher دسترس‌پذیری).
- **فشردن طولانی دکمه صدا** (`volume_long_press`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: فشردن طولانی دکمه صدا. با این تنظیمش کنید: بالا, پایین, یا خالی (نیاز به MDAuto watcher دسترس‌پذیری).
- **شروع/پایان محافظ صفحه** (`daydream_changed`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: شروع/پایان محافظ صفحه. با این تنظیمش کنید: شروع‌شد, متوقف‌شد, یا خالی (MDAuto محافظ‌صفحه).
- **تغییر حالت اولویت/مزاحم نشوید** (`priority_mode_changed`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: تغییر حالت اولویت/مزاحم نشوید. تنظیم: روشن, خاموش, priority, silence, هشدارها, یا خالی برای هر تغییر.

## اکشن‌ها

- **خودکار چرخش** (`auto_rotate`) — این گام را به‌ترتیب اجرا می‌کند: خودکار چرخش. تنظیم: روشن, خاموش, یا تغییر (نیاز به Modify سیستم تنظیمات).

## محدودیت‌ها

- **دوربین در حال استفاده** (`camera_in_use`) — این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز باشد: دوربین در حال استفاده. پارامتر: اختیاری: خاموش به require دوربین آزاد.
- **میکروفون در حال استفاده** (`mic_in_use`) — محدودیت — جلوی ماکرو را می‌گیرد مگر این برقرار باشد: میکروفون در حال استفاده. با این تنظیمش کنید: اختیاری: خاموش به require میکروفن آزاد.
- **نمایش محیطی روشن** (`ambient_display_on`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: نمایش محیطی روشن. تنظیم: اختیاری: خاموش.

<!-- v8 item pages -->
## صفحه راهنمای موردها

- [باتری پایین %](items/trigger_battery_low.md) (`trigger_battery_low`)
- [باتری بالای %](items/trigger_battery_high.md) (`trigger_battery_high`)
- [شارژر متصل](items/trigger_charger_on.md) (`trigger_charger_on`)
- [شارژر قطع](items/trigger_charger_off.md) (`trigger_charger_off`)
- [صفحه روشن](items/trigger_screen_on.md) (`trigger_screen_on`)
- [صفحه خاموش](items/trigger_screen_off.md) (`trigger_screen_off`)
- [باتری دما بالای](items/trigger_battery_temp_above.md) (`trigger_battery_temp_above`)
- [باتری دما پایین](items/trigger_battery_temp_below.md) (`trigger_battery_temp_below`)
- [ذخیره باتری روشن](items/trigger_battery_saver_on.md) (`trigger_battery_saver_on`)
- [ذخیره باتری خاموش](items/trigger_battery_saver_off.md) (`trigger_battery_saver_off`)
- [دستگاه بازشد](items/trigger_device_unlocked.md) (`trigger_device_unlocked`)
- [USB متصل](items/trigger_usb_connected.md) (`trigger_usb_connected`)
- [USB قطع](items/trigger_usb_disconnected.md) (`trigger_usb_disconnected`)
- [تیره تم روشن](items/trigger_dark_theme_on.md) (`trigger_dark_theme_on`)
- [تیره تم خاموش](items/trigger_dark_theme_off.md) (`trigger_dark_theme_off`)
- [خودکار چرخش روشن](items/trigger_auto_rotate_on.md) (`trigger_auto_rotate_on`)
- [خودکار چرخش خاموش](items/trigger_auto_rotate_off.md) (`trigger_auto_rotate_off`)
- [زنگ بی‌صدا](items/trigger_ringer_silent.md) (`trigger_ringer_silent`)
- [زنگ لرزش](items/trigger_ringer_vibrate.md) (`trigger_ringer_vibrate`)
- [زنگ عادی](items/trigger_ringer_normal.md) (`trigger_ringer_normal`)
- [داک متصل](items/trigger_dock_connected.md) (`trigger_dock_connected`)
- [داک قطع](items/trigger_dock_disconnected.md) (`trigger_dock_disconnected`)
- [چراغ‌قوه روشن](items/trigger_torch_on.md) (`trigger_torch_on`)
- [چراغ‌قوه خاموش](items/trigger_torch_off.md) (`trigger_torch_off`)
- [زنگ نه بی‌صدا](items/trigger_ringer_not_silent.md) (`trigger_ringer_not_silent`)
- [باتری دما تغییرکرد](items/trigger_battery_temp_changed.md) (`trigger_battery_temp_changed`)
- [تلاش ناموفق باز کردن قفل](items/trigger_failed_unlock.md) (`trigger_failed_unlock`)
- [تغییر استفاده از دوربین](items/trigger_camera_in_use_changed.md) (`trigger_camera_in_use_changed`)
- [تغییر استفاده از میکروفون](items/trigger_mic_in_use_changed.md) (`trigger_mic_in_use_changed`)
- [فشردن دکمه صدا](items/trigger_volume_button_pressed.md) (`trigger_volume_button_pressed`)
- [فشردن طولانی دکمه صدا](items/trigger_volume_long_press.md) (`trigger_volume_long_press`)
- [شروع/پایان محافظ صفحه](items/trigger_daydream_changed.md) (`trigger_daydream_changed`)
- [تغییر حالت اولویت/مزاحم نشوید](items/trigger_priority_mode_changed.md) (`trigger_priority_mode_changed`)
- [خودکار چرخش](items/action_auto_rotate.md) (`action_auto_rotate`)
- [دوربین در حال استفاده](items/constraint_camera_in_use.md) (`constraint_camera_in_use`)
- [میکروفون در حال استفاده](items/constraint_mic_in_use.md) (`constraint_mic_in_use`)
- [نمایش محیطی روشن](items/constraint_ambient_display_on.md) (`constraint_ambient_display_on`)
