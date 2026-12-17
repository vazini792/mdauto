# برنامه‌ها و اعلان‌ها

راهنمای دسته MDAuto: 15 تریگر، 2 اکشن، 2 محدودیت. پارامترها طبق راهنمای ویرایشگرند و {متغیر} در پارامترهای متنی کار می‌کند.

## تریگرها

- **اعلان ثبت‌شد** (`notification_posted`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: اعلان ثبت‌شد. تنظیم: اختیاری: package|text-contains.
- **برنامه بازشد** (`app_launched`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: برنامه بازشد. با این تنظیمش کنید: نام پکیج, مثلاً com.whatsapp (نیاز به مصرف access).
- **برنامه نصب‌شده** (`app_installed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: برنامه نصب‌شده. پارامتر: اختیاری: نام پکیج(s), comma-separated.
- **برنامه حذف‌شد** (`app_removed`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: برنامه حذف‌شد. تنظیم: اختیاری: نام پکیج(s), comma-separated.
- **برنامه به‌روزشد** (`app_updated`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: برنامه به‌روزشد. با این تنظیمش کنید: اختیاری: نام پکیج(s), comma-separated.
- **کلیپ‌بورد تغییرکرد** (`clipboard_changed`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: کلیپ‌بورد تغییرکرد. با این تنظیمش کنید: اختیاری: متن شامل.
- **حذف اعلان** (`notification_removed`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: حذف اعلان. تنظیم: اختیاری: package|text-contains (نیاز به اعلان access).
- **فشردن دکمه اعلان** (`notification_button_pressed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: فشردن دکمه اعلان. پارامتر: اختیاری: دکمه متن شامل (نیاز به MDAuto watcher دسترس‌پذیری).
- **نمایش پیام کوتاه برنامه دیگر** (`toast_shown`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: نمایش پیام کوتاه برنامه دیگر. تنظیم: اختیاری: متن شامل (نیاز به MDAuto watcher دسترس‌پذیری).
- **باز شدن اکتیویتی مشخص** (`activity_launched`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: باز شدن اکتیویتی مشخص. پارامتر: Package یا class نام شامل (نیاز به MDAuto watcher دسترس‌پذیری).
- **فعال/غیرفعال شدن برنامه** (`app_enabled_changed`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: فعال/غیرفعال شدن برنامه. پارامتر: اختیاری: package|فعال یا package|غیرفعال.
- **اشتراک‌گذاری به MDAuto** (`share_received`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: اشتراک‌گذاری به MDAuto. با این تنظیمش کنید: اختیاری: متن شامل ({مشترک_متن} {مشترک_uri} تنظیم).
- **باز شدن پیوند با MDAuto** (`link_opened`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: باز شدن پیوند با MDAuto. پارامتر: اختیاری: میزبان/مسیر شامل (mdauto:// پیوندها).
- **استفاده از منوی پردازش متن** (`process_text_received`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: استفاده از منوی پردازش متن. پارامتر: اختیاری: متن شامل ({process_متن} تنظیم).
- **دریافت اعلان ایمیل** (`email_received`) — وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر استفاده کنید: دریافت اعلان ایمیل. پارامتر: اختیاری: sender/subject شامل (ازطریق mail برنامه اعلان‌ها; نیاز به اعلان access).

## اکشن‌ها

- **پاسخ به اعلان** (`notification_reply`) — این گام را به‌ترتیب اجرا می‌کند: پاسخ به اعلان. تنظیم: Package یا متن شامل (نیاز به اعلان access). فیلد دوم: Reply متن.
- **بازیابی اعلان‌های حذف‌شده** (`restore_notifications`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: بازیابی اعلان‌های حذف‌شده. با این تنظیمش کنید: اختیاری: package یا متن شامل (re-posts از MDAuto's snapshot; نیاز به اعلان access برای snapshots).

## محدودیت‌ها

- **لانچر در پیش‌زمینه** (`launcher_foreground`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: لانچر در پیش‌زمینه. تنظیم: پارامتر لازم نیست (نیاز به مصرف access).
- **وجود اعلان** (`notification_present`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: وجود اعلان. تنظیم: اختیاری: package|text-contains (نیاز به اعلان access).

<!-- v8 item pages -->
## صفحه راهنمای موردها

- [اعلان ثبت‌شد](items/trigger_notification_posted.md) (`trigger_notification_posted`)
- [برنامه بازشد](items/trigger_app_launched.md) (`trigger_app_launched`)
- [برنامه نصب‌شده](items/trigger_app_installed.md) (`trigger_app_installed`)
- [برنامه حذف‌شد](items/trigger_app_removed.md) (`trigger_app_removed`)
- [برنامه به‌روزشد](items/trigger_app_updated.md) (`trigger_app_updated`)
- [کلیپ‌بورد تغییرکرد](items/trigger_clipboard_changed.md) (`trigger_clipboard_changed`)
- [حذف اعلان](items/trigger_notification_removed.md) (`trigger_notification_removed`)
- [فشردن دکمه اعلان](items/trigger_notification_button_pressed.md) (`trigger_notification_button_pressed`)
- [نمایش پیام کوتاه برنامه دیگر](items/trigger_toast_shown.md) (`trigger_toast_shown`)
- [باز شدن اکتیویتی مشخص](items/trigger_activity_launched.md) (`trigger_activity_launched`)
- [فعال/غیرفعال شدن برنامه](items/trigger_app_enabled_changed.md) (`trigger_app_enabled_changed`)
- [اشتراک‌گذاری به MDAuto](items/trigger_share_received.md) (`trigger_share_received`)
- [باز شدن پیوند با MDAuto](items/trigger_link_opened.md) (`trigger_link_opened`)
- [استفاده از منوی پردازش متن](items/trigger_process_text_received.md) (`trigger_process_text_received`)
- [دریافت اعلان ایمیل](items/trigger_email_received.md) (`trigger_email_received`)
- [پاسخ به اعلان](items/action_notification_reply.md) (`action_notification_reply`)
- [بازیابی اعلان‌های حذف‌شده](items/action_restore_notifications.md) (`action_restore_notifications`)
- [لانچر در پیش‌زمینه](items/constraint_launcher_foreground.md) (`constraint_launcher_foreground`)
- [وجود اعلان](items/constraint_notification_present.md) (`constraint_notification_present`)
