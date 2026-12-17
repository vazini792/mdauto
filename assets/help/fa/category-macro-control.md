# کنترل ماکرو

راهنمای دسته MDAuto: 2 تریگر، 18 اکشن، 7 محدودیت. پارامترها طبق راهنمای ویرایشگرند و {متغیر} در پارامترهای متنی کار می‌کند.

## تریگرها

- **فعال/غیرفعال شدن ماکرو** (`macro_enabled_changed`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: فعال/غیرفعال شدن ماکرو. با این تنظیمش کنید: اختیاری: ماکرو نام|فعال یا نام|غیرفعال.
- **ورود/خروج از حالت** (`mode_changed`) — ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: ورود/خروج از حالت. تنظیم: حالت نام, اختیاری |واردشد یا |خارج‌شد.

## اکشن‌ها

- **صبر (ثانیه)** (`wait`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: صبر (ثانیه). پارامتر: ثانیه, مثلاً 5 (decimals ok).
- **تکرار قبلی اکشن** (`repeat_previous`) — این گام را به‌ترتیب اجرا می‌کند: تکرار قبلی اکشن. تنظیم: تکرار the اکشن بالای this one N more زمانها (max 100).
- **توقف ماکرو** (`stop_macro`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: توقف ماکرو. پارامتر: پارامتر لازم نیست.
- **اجرا another ماکرو** (`run_macro`) — این گام را به‌ترتیب اجرا می‌کند: اجرا another ماکرو. تنظیم: ماکرو نام یا id.
- **فعال‌کردن ماکرو** (`enable_macro`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: فعال‌کردن ماکرو. با این تنظیمش کنید: ماکرو نام یا id.
- **غیرفعال‌کردن ماکرو** (`disable_macro`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: غیرفعال‌کردن ماکرو. پارامتر: ماکرو نام یا id.
- **اجرا اکشن بلوک** (`run_block`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: اجرا اکشن بلوک. پارامتر: اکشن بلوک نام یا id. فیلد دوم: اختیاری ورودیها: a=1,b={x} و خروجیها after ';' مثلاً a=1; بیرون: نتیجه=پاسخ‌دادن.
- **فعال‌کردن دسته** (`enable_category`) — این گام را به‌ترتیب اجرا می‌کند: فعال‌کردن دسته. تنظیم: دسته نام (comma-separated برای several).
- **غیرفعال‌کردن دسته** (`disable_category`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: غیرفعال‌کردن دسته. با این تنظیمش کنید: دسته نام (comma-separated برای several).
- **فعال کردن تریگر** (`enable_trigger`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: فعال کردن تریگر. پارامتر: تریگر id, یا ماکرو نام:تریگر id.
- **غیرفعال کردن تریگر** (`disable_trigger`) — این گام را به‌ترتیب اجرا می‌کند: غیرفعال کردن تریگر. تنظیم: تریگر id, یا ماکرو نام:تریگر id.
- **تنظیم برنامه MDAuto** (`app_setting`) — این گام را به‌ترتیب اجرا می‌کند: تنظیم برنامه MDAuto. تنظیم: اتوماسیون=روشن/خاموش, monitor=restart, بازکردن=تنظیمات/دسترس‌پذیری/اعلان‌ها/مصرف/لایه/admin.
- **تنظیم حالت** (`set_mode`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: تنظیم حالت. پارامتر: حالت نام|روشن, |خاموش, یا |تغییر.
- **لغو ماکروی در حال اجرا** (`cancel_active_macro`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: لغو ماکروی در حال اجرا. پارامتر: ماکرو نام/id; خالی = this ماکرو.
- **پایان دادن به ماکروهای در حال اجرا** (`terminate_running`) — این گام را به‌ترتیب اجرا می‌کند: پایان دادن به ماکروهای در حال اجرا. تنظیم: ماکرو نام/id; خالی = همه other درحال‌اجرا ماکروها.
- **پاک کردن گزارش اجرا** (`clear_log`) — این گام را به‌ترتیب اجرا می‌کند: پاک کردن گزارش اجرا. تنظیم: پارامتر لازم نیست.
- **نوشتن در گزارش اجرا** (`log_action`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: نوشتن در گزارش اجرا. پارامتر: گزارش متن ({var} کارکردنها). فیلد دوم: اختیاری: سطح/برچسب prefix.
- **باز کردن گزارش اجرا** (`open_log`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: باز کردن گزارش اجرا. پارامتر: پارامتر لازم نیست.

## محدودیت‌ها

- **زمان آخرین اجرا** (`last_run_age`) — این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز باشد: زمان آخرین اجرا. پارامتر: ماکرو نام|op|دقیقه, مثلاً My ماکرو|>|60.
- **فراخوانی با تریگر** (`invocation_is`) — این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز باشد: فراخوانی با تریگر. پارامتر: تریگر id, دستی, یا comma-separated ids.
- **حالت فعال** (`mode_active`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: حالت فعال. تنظیم: حالت نام; اختیاری |خاموش.
- **اتوماسیون فعال** (`automation_enabled`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: اتوماسیون فعال. تنظیم: اختیاری: خاموش.
- **تریگر فعال** (`trigger_enabled`) — ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: تریگر فعال. تنظیم: تریگر id یا ماکرو نام:تریگر id; اختیاری |خاموش.
- **ماکرو در حال اجرا** (`macro_running`) — این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز باشد: ماکرو در حال اجرا. پارامتر: ماکرو نام یا id; اختیاری |خاموش.
- **دسته فعال** (`category_enabled`) — محدودیت — جلوی ماکرو را می‌گیرد مگر این برقرار باشد: دسته فعال. با این تنظیمش کنید: دسته نام; اختیاری |خاموش.

<!-- v8 item pages -->
## صفحه راهنمای موردها

- [فعال/غیرفعال شدن ماکرو](items/trigger_macro_enabled_changed.md) (`trigger_macro_enabled_changed`)
- [ورود/خروج از حالت](items/trigger_mode_changed.md) (`trigger_mode_changed`)
- [صبر (ثانیه)](items/action_wait.md) (`action_wait`)
- [تکرار قبلی اکشن](items/action_repeat_previous.md) (`action_repeat_previous`)
- [توقف ماکرو](items/action_stop_macro.md) (`action_stop_macro`)
- [اجرا another ماکرو](items/action_run_macro.md) (`action_run_macro`)
- [فعال‌کردن ماکرو](items/action_enable_macro.md) (`action_enable_macro`)
- [غیرفعال‌کردن ماکرو](items/action_disable_macro.md) (`action_disable_macro`)
- [اجرا اکشن بلوک](items/action_run_block.md) (`action_run_block`)
- [فعال‌کردن دسته](items/action_enable_category.md) (`action_enable_category`)
- [غیرفعال‌کردن دسته](items/action_disable_category.md) (`action_disable_category`)
- [فعال کردن تریگر](items/action_enable_trigger.md) (`action_enable_trigger`)
- [غیرفعال کردن تریگر](items/action_disable_trigger.md) (`action_disable_trigger`)
- [تنظیم برنامه MDAuto](items/action_app_setting.md) (`action_app_setting`)
- [تنظیم حالت](items/action_set_mode.md) (`action_set_mode`)
- [لغو ماکروی در حال اجرا](items/action_cancel_active_macro.md) (`action_cancel_active_macro`)
- [پایان دادن به ماکروهای در حال اجرا](items/action_terminate_running.md) (`action_terminate_running`)
- [پاک کردن گزارش اجرا](items/action_clear_log.md) (`action_clear_log`)
- [نوشتن در گزارش اجرا](items/action_log_action.md) (`action_log_action`)
- [باز کردن گزارش اجرا](items/action_open_log.md) (`action_open_log`)
- [زمان آخرین اجرا](items/constraint_last_run_age.md) (`constraint_last_run_age`)
- [فراخوانی با تریگر](items/constraint_invocation_is.md) (`constraint_invocation_is`)
- [حالت فعال](items/constraint_mode_active.md) (`constraint_mode_active`)
- [اتوماسیون فعال](items/constraint_automation_enabled.md) (`constraint_automation_enabled`)
- [تریگر فعال](items/constraint_trigger_enabled.md) (`constraint_trigger_enabled`)
- [ماکرو در حال اجرا](items/constraint_macro_running.md) (`constraint_macro_running`)
- [دسته فعال](items/constraint_category_enabled.md) (`constraint_category_enabled`)
