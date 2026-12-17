# ترمینال و کد

راهنمای دسته MDAuto: 1 تریگر، 8 اکشن، 1 محدودیت. پارامترها طبق راهنمای ویرایشگرند و {متغیر} در پارامترهای متنی کار می‌کند.

## تریگرها

- **تغییر حافظه مشترک ترمینال** (`terminal_storage_changed`) — تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: تغییر حافظه مشترک ترمینال. با این تنظیمش کنید: آماده, نه_آماده, یا خالی برای either.

## اکشن‌ها

- **شل فرمان** (`shell`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: شل فرمان. پارامتر: شل فرمان. فیلد دوم: اختیاری: متغیر برای خروجی.
- **پایتون script** (`python`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: پایتون script. پارامتر: پایتون کد. فیلد دوم: اختیاری: متغیر برای خروجی.
- **جاوااسکریپت** (`javascript`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: جاوااسکریپت. پارامتر: جاوااسکریپت کد; final عبارت/return مقدار است the نتیجه. setVariable(نام,مقدار) است در‌دسترس. فیلد دوم: اختیاری: متغیر برای نتیجه.
- **Termux فرمان** (`termux_command`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: Termux فرمان. با این تنظیمش کنید: فرمان برای embedded Termux bootstrap. فیلد دوم: اختیاری: external به ارسال به نصب‌شده Termux; یا نام متغیر برای خروجی.
- **روت شل** (`root_shell`) — این گام را به‌ترتیب اجرا می‌کند: روت شل. تنظیم: فرمان به اجرا ازطریق su (روت). فیلد دوم: اختیاری: متغیر برای خروجی.
- **Shizuku شل** (`shizuku_shell`) — این اکشن را اضافه کنید تا ماکرو این کار را بکند: Shizuku شل. پارامتر: فرمان به اجرا ازطریق Shizuku rish. فیلد دوم: اختیاری: متغیر برای خروجی.
- **اجرای کد جاوا** (`java_code`) — این گام را به‌ترتیب اجرا می‌کند: اجرای کد جاوا. تنظیم: Java منبع (class Main) یا single-file کد; نیاز به JDK در ترمینال (pkg install openjdk). فیلد دوم: اختیاری: متغیر برای خروجی.
- **راه‌اندازی حافظه مشترک ترمینال** (`terminal_storage_setup`) — اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: راه‌اندازی حافظه مشترک ترمینال. با این تنظیمش کنید: setup, درخواست (permission), همه_فایل‌ها (تنظیمات), status, یا remove (symlinks فقط). فیلد دوم: اختیاری: متغیر برای status.

## محدودیت‌ها

- **حافظه مشترک ترمینال آماده** (`shared_storage_ready`) — این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز باشد: حافظه مشترک ترمینال آماده. پارامتر: اختیاری: خاموش.

<!-- v8 item pages -->
## صفحه راهنمای موردها

- [تغییر حافظه مشترک ترمینال](items/trigger_terminal_storage_changed.md) (`trigger_terminal_storage_changed`)
- [شل فرمان](items/action_shell.md) (`action_shell`)
- [پایتون script](items/action_python.md) (`action_python`)
- [جاوااسکریپت](items/action_javascript.md) (`action_javascript`)
- [Termux فرمان](items/action_termux_command.md) (`action_termux_command`)
- [روت شل](items/action_root_shell.md) (`action_root_shell`)
- [Shizuku شل](items/action_shizuku_shell.md) (`action_shizuku_shell`)
- [اجرای کد جاوا](items/action_java_code.md) (`action_java_code`)
- [راه‌اندازی حافظه مشترک ترمینال](items/action_terminal_storage_setup.md) (`action_terminal_storage_setup`)
- [حافظه مشترک ترمینال آماده](items/constraint_shared_storage_ready.md) (`constraint_shared_storage_ready`)
