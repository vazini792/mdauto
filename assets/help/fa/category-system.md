# سیستم

راهنمای دسته MDAuto: 19 تریگر، 2 اکشن، 6 محدودیت. پارامترها طبق راهنمای ویرایشگرند و {متغیر} در پارامترهای متنی کار می‌کند.

## تریگرها

- **دستگاه راه‌اندازی** (`device_boot`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: دستگاه راه‌اندازی. تنظیم: پارامتر لازم نیست.
- **فایل/پوشه تغییرکرد** (`file_changed`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: فایل/پوشه تغییرکرد. با این تنظیمش کنید: مسیر (relative = Download/MDAuto), اختیاری |ساختن,modify,حذف,move.
- **صفحه اصلی ویجت لمس‌شد** (`widget_tapped`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: صفحه اصلی ویجت لمس‌شد. تنظیم: پارامتر لازم نیست.
- **تنظیمات سریع کاشی لمس‌شد** (`tile_tapped`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: تنظیمات سریع کاشی لمس‌شد. پارامتر: پارامتر لازم نیست.
- **Floating دکمه لمس‌شد** (`floating_button`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: Floating دکمه لمس‌شد. با این تنظیمش کنید: پارامتر لازم نیست.
- **اینتنت دریافت‌شد** (`intent_received`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: اینتنت دریافت‌شد. پارامتر: Broadcast اکشن, مثلاً com.example.MY_اکشن; اختیاری |extra=مقدار,extra2=مقدار2 (extras become متغیرها).
- **راه‌اندازی یا به‌روزرسانی برنامه** (`app_initialized`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: راه‌اندازی یا به‌روزرسانی برنامه. تنظیم: پارامتر لازم نیست (fires once per برنامه version).
- **روشن/خاموش شدن اتوماسیون** (`automation_toggled`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: روشن/خاموش شدن اتوماسیون. تنظیم: روشن, خاموش, یا خالی برای either.
- **فعال شدن دستیار** (`assistant_activated`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: فعال شدن دستیار. پارامتر: پارامتر لازم نیست (MDAuto must be chosen as دستیار where offered).
- **روشن/خاموش شدن همگام‌سازی خودکار** (`auto_sync_changed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: روشن/خاموش شدن همگام‌سازی خودکار. پارامتر: روشن, خاموش, یا خالی برای either.
- **تغییر پروفایل کاری** (`work_profile_changed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: تغییر پروفایل کاری. پارامتر: روشن, خاموش, یا خالی برای either.
- **تغییر تنظیم سیستم** (`system_setting_changed`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: تغییر تنظیم سیستم. با این تنظیمش کنید: table:کلید مثلاً سیستم:صفحه_روشنایی, امن:..., سراسری:.
- **تطابق خط لاگ سیستم** (`logcat_match`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: تطابق خط لاگ سیستم. تنظیم: متن/regex شامل (full گزارش نیاز به خواندن_گزارشها ازطریق ADB/Shizuku/روت).
- **تغییر سرویس‌های دسترس‌پذیری** (`accessibility_state_changed`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: تغییر سرویس‌های دسترس‌پذیری. با این تنظیمش کنید: اختیاری: سرویس/package شامل.
- **تغییر وضعیت Shizuku** (`shizuku_changed`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: تغییر وضعیت Shizuku. تنظیم: درحال‌اجرا, متوقف‌شد, یا خالی (best-effort detection).
- **دریافت فرمان خارجی** (`run_command_received`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: دریافت فرمان خارجی. پارامتر: اختیاری: token (sender must include matching token extra).
- **باز شدن فایل** (`file_opened`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: باز شدن فایل. تنظیم: مسیر (relative = Download/MDAuto); فقط مسیرها MDAuto can ساعت.
- **لمس میانبر لانچر** (`shortcut_tapped`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: لمس میانبر لانچر. پارامتر: اختیاری: ماکرو نام یا میانبر id شامل.
- **میانبر فشار طولانی آیکون برنامه** (`icon_shortcut_tapped`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: میانبر فشار طولانی آیکون برنامه. تنظیم: اختیاری: میانبر id شامل (اجرا, ترمینال).

## اکشن‌ها

- **ارسال اینتنت** (`send_intent`) — این گام را به‌ترتیب اجرا می‌کند: ارسال اینتنت. تنظیم: اکشن|package-or-component|کلید=مقدار,کلید2=مقدار2; اختیاری segments: داده=URI, نوع=MIME, دسته=. فیلد دوم: broadcast (پیش‌فرض), اکتیویتی, یا سرویس.
- **پیکربندی دکمه ویجت** (`configure_widget_button`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: پیکربندی دکمه ویجت. با این تنظیمش کنید: ماکرو نام/id the ویجت دکمه اجراها. فیلد دوم: اختیاری: ویجت id (خالی = همه ویجتها).

## محدودیت‌ها

- **پروفایل کاری فعال** (`work_profile_on`) — محدودیت — جلوی ماکرو را می‌گیرد مگر این برقرار باشد: پروفایل کاری فعال. با این تنظیمش کنید: اختیاری: خاموش.
- **وضعیت کاشی سریع** (`tile_state_is`) — این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز باشد: وضعیت کاشی سریع. پارامتر: روشن, خاموش, inactive, یا برچسب شامل.
- **دستگاه روت شده** (`is_rooted`) — این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز باشد: دستگاه روت شده. پارامتر: اختیاری: خاموش (su binary/روت شل detection).
- **دسترسی امن ADB** (`adb_hacked`) — این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز باشد: دسترسی امن ADB. پارامتر: اختیاری: خاموش (نوشتن_امن_تنظیمات granted).
- **وضعیت Shizuku** (`shizuku_state`) — این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز باشد: وضعیت Shizuku. پارامتر: درحال‌اجرا, نصب‌شده, متوقف‌شد.
- **همگام‌سازی خودکار روشن** (`auto_sync_on`) — محدودیت — جلوی ماکرو را می‌گیرد مگر این برقرار باشد: همگام‌سازی خودکار روشن. با این تنظیمش کنید: اختیاری: خاموش.

<!-- v8 item pages -->
## صفحه راهنمای موردها

- [دستگاه راه‌اندازی](items/trigger_device_boot.md) (`trigger_device_boot`)
- [فایل/پوشه تغییرکرد](items/trigger_file_changed.md) (`trigger_file_changed`)
- [صفحه اصلی ویجت لمس‌شد](items/trigger_widget_tapped.md) (`trigger_widget_tapped`)
- [تنظیمات سریع کاشی لمس‌شد](items/trigger_tile_tapped.md) (`trigger_tile_tapped`)
- [Floating دکمه لمس‌شد](items/trigger_floating_button.md) (`trigger_floating_button`)
- [اینتنت دریافت‌شد](items/trigger_intent_received.md) (`trigger_intent_received`)
- [راه‌اندازی یا به‌روزرسانی برنامه](items/trigger_app_initialized.md) (`trigger_app_initialized`)
- [روشن/خاموش شدن اتوماسیون](items/trigger_automation_toggled.md) (`trigger_automation_toggled`)
- [فعال شدن دستیار](items/trigger_assistant_activated.md) (`trigger_assistant_activated`)
- [روشن/خاموش شدن همگام‌سازی خودکار](items/trigger_auto_sync_changed.md) (`trigger_auto_sync_changed`)
- [تغییر پروفایل کاری](items/trigger_work_profile_changed.md) (`trigger_work_profile_changed`)
- [تغییر تنظیم سیستم](items/trigger_system_setting_changed.md) (`trigger_system_setting_changed`)
- [تطابق خط لاگ سیستم](items/trigger_logcat_match.md) (`trigger_logcat_match`)
- [تغییر سرویس‌های دسترس‌پذیری](items/trigger_accessibility_state_changed.md) (`trigger_accessibility_state_changed`)
- [تغییر وضعیت Shizuku](items/trigger_shizuku_changed.md) (`trigger_shizuku_changed`)
- [دریافت فرمان خارجی](items/trigger_run_command_received.md) (`trigger_run_command_received`)
- [باز شدن فایل](items/trigger_file_opened.md) (`trigger_file_opened`)
- [لمس میانبر لانچر](items/trigger_shortcut_tapped.md) (`trigger_shortcut_tapped`)
- [میانبر فشار طولانی آیکون برنامه](items/trigger_icon_shortcut_tapped.md) (`trigger_icon_shortcut_tapped`)
- [ارسال اینتنت](items/action_send_intent.md) (`action_send_intent`)
- [پیکربندی دکمه ویجت](items/action_configure_widget_button.md) (`action_configure_widget_button`)
- [پروفایل کاری فعال](items/constraint_work_profile_on.md) (`constraint_work_profile_on`)
- [وضعیت کاشی سریع](items/constraint_tile_state_is.md) (`constraint_tile_state_is`)
- [دستگاه روت شده](items/constraint_is_rooted.md) (`constraint_is_rooted`)
- [دسترسی امن ADB](items/constraint_adb_hacked.md) (`constraint_adb_hacked`)
- [وضعیت Shizuku](items/constraint_shizuku_state.md) (`constraint_shizuku_state`)
- [همگام‌سازی خودکار روشن](items/constraint_auto_sync_on.md) (`constraint_auto_sync_on`)
