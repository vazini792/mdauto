# گزارش اسکن کامل و عمیق Termius

> منبع: فایل ارسالی کاربر `Termius.apk.zip` (۵۸ مگابایت). نکتهٔ مهم: این فایل APK خام نیست؛ خروجی دیکامپایل jadx است (پوشه‌های `sources/` و `resources/`). پس شمارش DEX از برچسب مبدأ هر کلاس در خروجی jadx به دست آمده و اندازهٔ دقیق فایل‌های DEX قابل تعیین نیست. نسخهٔ برنامه از روی مانیفست خوانده شد. این نسخه «مادشده» است (نشانه‌های modder در فایل‌ها هست) و با نسخهٔ رسمی یکی نیست.

## خلاصهٔ فارسی

### شناسنامه
- نام پکیج: `com.server.auditor.ssh.client` — نسخه: **7.10.0** (versionCode 937)
- minSdk: **26** (اندروید ۸) — targetSdk و compileSdk: **36** (اندروید ۱۶)
- کلاس Application: `TermiusApplication` — تم شروع: SplashScreen — largeHeap فعال، allowBackup غیرفعال، requestLegacyExternalStorage فعال
- زبان برنامه: Kotlin 2.1.20 (Gradle 8.11.1، Java 17) + بخش بومی C/C++ برای SSH و ترمینال
- معماری UI دو لایه است: بخش قدیمی با Fragment + MVP (presenters/contracts/interactors) و بخش جدید با Jetpack Compose + ViewModel + Navigation Component (۲۲ گراف ناوبری).

### مهم‌ترین یافته‌ها برای بازسازی در MDAuto
1. **هستهٔ SSH/ترمینال کاملاً بومی و اختصاصی خودشان است** (libtermius + libssh2 + mosh)، نه کتابخانهٔ آمادهٔ جاوا. رندر ترمینال هم یک View سفارشی روی Canvas است (TerminalView با ۱۸۶۱ خط در خروجی دیکامپایل).
2. **ناوبری اصلی Drawer است، نه Bottom Navigation**: منوی کشویی با ۸ بخش (Hosts، Terminals/Connections، SFTP، Port Forwarding، Snippets، Keychain/Identities، Known Hosts، Themes) + پایین drawer: Settings و Support & feedback.
3. **۶۴ تم رنگی ترمینال** به صورت فایل JSON در assets هست؛ پالت کامل هر ۶۴ تم در پیوست آمده (۱۶ رنگ ANSI + پس‌زمینه/پیش‌زمینه/کرسر/انتخاب). تم پیش‌فرض تیره: پس‌زمینه `#141729`، متن و کرسر سبز `#21b568`.
4. **پنل کلید اضافه (Additional Keyboard)** سیستم پیچیده‌ای دارد: ۱۰ نوع کلید، گروه‌های آماده (Esc/Tab/Arrows/F1–F20/Ctrl-combo/نمادها)، کلیدهای سفارشی کاربر، تاگل‌های Ctrl/Alt/AC، تکرار با نگه‌داشتن؛ عرض هر کلید ۵۰dp و ارتفاع ۳۸dp، ارتفاع نوار تب‌ها ۵۰dp.
5. **تنظیمات**: یک صفحهٔ Preference با ۹ دسته و ۳۵ گزینه (جدول کامل با مقدار پیش‌فرض در پیوست) + زیرصفحه‌های Font & colours، Hotkeys، Customize keyboard، Bell، Shortcuts، Logs storage.
6. **فونت‌ها**: ۹ فونت مونو ترمینال در assets (Cascadia Code، JetBrains Mono Nerd، Fira Code Nerd، MesloLGS NF، DejaVu Sans Mono، Source Code Pro، Ubuntu Mono، PT Mono، Roboto Medium) + فونت رابط CircularXX (۴ وزن) و IBM Plex Mono و Source Code Pro (۵ وزن) در res/font. اندازهٔ فونت ترمینال با SeekBar از ۴ تا ۲۱.
7. **مدل داده**: Room (دیتابیس `termius_room_database.db`) با موجودیت‌های Host/Group/Identity/SshKey/Rule(PF)/Snippet/SnippetPackage/KnownHost/Tag/Proxy/MultiKey/Certificate و کانفیگ‌های SSH/Telnet/Local؛ ارث‌بری تنظیمات از گروه به هاست (credentialsMode/sharingMode) و Vault برای اشتراک تیمی.
8. **انواع اتصال**: SSH، Telnet، Local shell، Serial (USB)، Mosh؛ پراکسی HTTP/SOCKS/SOCKS4؛ زنجیرهٔ هاست (jump host)؛ Agent forwarding؛ کلیدهای RSA/Ed25519/ECDSA + کلید بیومتریک + WebAuthn/FIDO + YubiKey (NFC/USB) + SSH certificate.
9. **متن‌ها**: ۲۷۴۳ رشتهٔ انگلیسی؛ ترجمه‌های ۸۹ locale دیگر فقط رشته‌های کتابخانه‌ای‌اند (۲۹۹ رشته) — یعنی خود برنامه عملاً فقط انگلیسی است (فارسی هم فقط رشته‌های کتابخانه‌ای دارد).
10. **نشانه‌های ماد**: فایل‌های modder (پکیج `com.ela`/`elamods0`، کتابخانهٔ `libelamods.so` در هر دو ABI، فایل‌های credit در assets و resources) — این‌ها جزو Termius اصلی نیستند و نباید بازسازی شوند.

## جدول شمارش کلیدی

| مورد | تعداد |
|---|---|
| ورودی‌های zip | 21180 |
| حجم بازشده (بایت) | 286,823,772 |
| فایل Java دیکامپایل‌شده | 18126 |
| فایل‌های resources | 3054 |
| کلاس‌های پکیج اصلی برنامه | 2156 |
| کلاس‌های com.crystalnix (هستهٔ ترمینال/SSH) | 239 |
| Activity در مانیفست | 37 |
| Activity-alias | 1 |
| Service | 11 |
| BroadcastReceiver | 6 |
| ContentProvider | 8 |
| مجوز (permission) | 16 |
| uses-feature | 2 |
| گراف ناوبری | 22 |
| مقصد ناوبری (fragment در گراف‌ها) | 93 |
| Layout (نام یکتا) | 458 |
| فایل layout در همهٔ qualifierها | 505 |
| Menu | 19 |
| Drawable (همهٔ qualifierها) | 1381 |
| Anim + Animator | 69 + 52 |
| رنگ در colors.xml | 480 |
| Dimen | 1011 |
| Style | 1346 |
| رشتهٔ پیش‌فرض (انگلیسی) | 2743 |
| Locale دارای strings.xml | 90 |
| تم رنگی ترمینال (JSON) | 64 |
| فونت (ttf/otf) | 22 |
| کتابخانهٔ بومی (.so) | 27 |
| فایل assets | 91 |
| فایل نسخهٔ AndroidX/Kotlin (META-INF) | 124 |
| فایل properties کتابخانه‌های Google/Firebase | 30 |
| دستهٔ تنظیمات | 9 |
| گزینهٔ تنظیمات در صفحهٔ اصلی | 35 |
| پکیج سطح‌بالای کد | 930 |

---
# پیوست تفصیلی

## ۱) موجودی zip
- ۲۱٬۱۸۰ ورودی؛ حجم فشرده ۵۶٬۶۸۸٬۰۷۲ بایت؛ حجم بازشده ۲۸۶٬۸۲۳٬۷۷۲ بایت.
- `sources/`: ۱۸٬۱۲۶ فایل Java، ۲۲۹٬۸۴۲٬۵۰۰ بایت. `resources/`: ۳٬۰۵۴ فایل، ۵۶٬۹۸۱٬۲۷۲ بایت.
- پسوندها: java ‏۱۸٬۱۲۷، xml ‏۲٬۵۰۲، version ‏۱۲۴، png ‏۹۸، json ‏۷۴، webp ‏۷۲، properties ‏۴۳، proto ‏۲۷، so ‏۲۷، txt ‏۲۵، ttf ‏۱۸، kotlin_builtins ‏۸، mp4 ‏۴، m4a ‏۴، otf ‏۴.
- فایل‌های proto (۲۷) مربوط به همگام‌سازی/تیم/احراز هویت و Firebase است؛ یعنی پروتکل sync بر پایهٔ Protocol Buffers هم دارد.

## ۲) مانیفست
- پکیج `com.server.auditor.ssh.client`، versionName 7.10.0، versionCode 937، minSdk 26، targetSdk 36، compileSdk 36.
- Application: `com.server.auditor.ssh.client.app.TermiusApplication`، تم `@style/SplashScreen`، آیکون `@mipmap/ic_launcher`، allowBackup=false، largeHeap=true، extractNativeLibs=false، networkSecurityConfig=`@xml/network_security_config`، requestLegacyExternalStorage=true.
- uses-feature: `android.hardware.nfc` و `android.hardware.usb.host` (هر دو required=false).
- queries: مرورگر https، طرح `otpauth` (برای TOTP)، سرویس Billing.

### مجوزها (۱۶)
- `android.permission.INTERNET`
- `android.permission.ACCESS_NETWORK_STATE`
- `android.permission.FOREGROUND_SERVICE`
- `android.permission.FOREGROUND_SERVICE_SPECIAL_USE`
- `android.permission.POST_NOTIFICATIONS`
- `android.permission.WAKE_LOCK`
- `android.permission.VIBRATE`
- `com.android.vending.BILLING`
- `com.google.android.c2dm.permission.RECEIVE`
- `android.permission.CHANGE_WIFI_MULTICAST_STATE`
- `android.permission.USE_BIOMETRIC`
- `android.permission.USE_FINGERPRINT`
- `android.permission.NFC`
- `com.google.android.providers.gsf.permission.READ_GSERVICES`
- `android.permission.RECEIVE_BOOT_COMPLETED`
- `com.server.auditor.ssh.client.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`

### Activityها (۳۷) + alias
- `com.server.auditor.ssh.client.navigation.MainActivity`
- `com.server.auditor.ssh.client.navigation.UpdateInfoActivity`
- `com.server.auditor.ssh.client.navigation.RequireTwoFactorAuthActivity`
- `com.server.auditor.ssh.client.pincode.PinScreenActivity`
- `com.server.auditor.ssh.client.ssh.terminal.TerminalActivity`
- `com.server.auditor.ssh.client.ManageShortcutsActivity`
- `com.server.auditor.ssh.client.fragments.loginregistration.LoginActivity`
- `com.server.auditor.ssh.client.navigation.MasterPasswordNavActivity`
- `com.server.auditor.ssh.client.fragments.snippets.SnippetProcessingActivity`
- `com.crystalnix.termius.libtermius.wrappers.NewConnectionFlowActivity`
- `com.server.auditor.ssh.client.onboarding.OnboardingActivity`
- `com.server.auditor.ssh.client.ui.chooseplan.presentation.EndOfTrialActivity`
- `com.server.auditor.ssh.client.ui.base.presentation.PerformTeamPendingActionActivity`
- `com.server.auditor.ssh.client.ui.graceperiod.presentation.GracePeriodActivity`
- `com.server.auditor.ssh.client.navigation.NavigationPopUpWhenLargeActivity`
- `com.server.auditor.ssh.client.navigation.FreeTrialCongratulationAfterSignUpActivity`
- `com.server.auditor.ssh.client.navigation.FragmentNavigationContainerActivity`
- `com.server.auditor.ssh.client.navigation.NavigationRouterActivity`
- `com.server.auditor.ssh.client.navigation.NavigationRouterResizableActivity`
- `com.server.auditor.ssh.client.navigation.auth.EnterpriseSsoWebViewActivity`
- `com.server.auditor.ssh.client.navigation.auth.AppleSsoWebViewActivity`
- `com.server.auditor.ssh.client.fragments.LinkGitHubAccountActivity`
- `com.server.auditor.ssh.client.navigation.notifications.newcrypto.NewCryptoActivity`
- `com.server.auditor.ssh.client.ui.sshid.presentation.SshIdNavigationActivity`
- `com.server.auditor.ssh.client.navigation.SnippetPackagesActivity`
- `com.server.auditor.ssh.client.ui.enterprise.presentation.EnterpriseContinueOnDesktopScreen`
- `com.server.auditor.ssh.client.ui.sessionlogs.presentation.LogsStorageScreen`
- `com.server.auditor.ssh.client.ui.sentry.presentation.SentryDebuggerActivity`
- `com.server.auditor.ssh.client.ui.sessionlogs.presentation.DebugPromotionsActivity`
- `com.server.auditor.ssh.client.ui.sessionlogs.presentation.ViewLogsOnDesktopPromoScreen`
- `com.google.android.gms.auth.api.signin.internal.SignInHubActivity`
- `com.google.firebase.auth.internal.GenericIdpActivity`
- `com.google.firebase.auth.internal.RecaptchaActivity`
- `com.android.billingclient.api.ProxyBillingActivity`
- `com.android.billingclient.api.ProxyBillingActivityV2`
- `com.google.android.gms.common.api.GoogleApiActivity`
- `com.google.android.play.core.common.PlayCoreDialogWrapperActivity`
- alias: `...navigation.ShareToActiveTerminal` (اشتراک‌گذاری متن به ترمینال فعال)

### Serviceها (۱۱)
- `com.crystalnix.termius.libtermius.wrappers.SessionStorageService`
- `com.server.auditor.ssh.client.synchronization.SyncIntentService`
- `com.server.auditor.ssh.client.notifications.AwesomeSyncService`
- `com.google.android.gms.auth.api.signin.RevocationBoundService`
- `com.google.firebase.components.ComponentDiscoveryService`
- `com.google.firebase.messaging.FirebaseMessagingService`
- `androidx.work.impl.background.systemjob.SystemJobService`
- `androidx.work.impl.foreground.SystemForegroundService`
- `androidx.room.MultiInstanceInvalidationService`
- `com.google.android.datatransport.runtime.backends.TransportBackendDiscovery`
- `com.google.android.datatransport.runtime.scheduling.jobscheduling.JobInfoSchedulerService`

### Receiverها (۶)
- `com.google.firebase.iid.FirebaseInstanceIdReceiver`
- `androidx.work.impl.utils.ForceStopRunnable.BroadcastReceiver`
- `androidx.work.impl.background.systemalarm.RescheduleReceiver`
- `androidx.work.impl.diagnostics.DiagnosticsReceiver`
- `androidx.profileinstaller.ProfileInstallReceiver`
- `com.google.android.datatransport.runtime.scheduling.jobscheduling.AlarmManagerSchedulerBroadcastReceiver`

### Providerها (۸)
- `com.server.auditor.ssh.client.database.SAContentProvider`
- `com.server.auditor.ssh.client.searchview.SearchSuggestionProvider`
- `androidx.core.content.FileProvider`
- `com.server.auditor.ssh.client.providers.PrivateStorageDocumentsProvider`
- `io.sentry.android.core.SentryInitProvider`
- `io.sentry.android.core.SentryPerformanceProvider`
- `androidx.startup.InitializationProvider`
- `com.google.firebase.provider.FirebaseInitProvider`

### meta-data
- `asset_statements` = `@string/asset_statements`
- `io.sentry.auto-init` = `false`
- `com.google.android.play.billingclient.version` = `8.3.0`
- `com.google.android.gms.version` = `@integer/google_play_services_version`
- `com.facebook.soloader.enabled` = `false`
- `io.sentry.gradle-plugin-integrations` = `AppStartInstrumentation,ComposeInstrumentation,DatabaseInstrumentation,FileIOInstrumentation,LogcatInstrumentation,OkHttpInstrumentation`

## ۳) کد و معماری
### DEXها (از برچسب مبدأ کلاس‌ها در خروجی jadx)
| DEX | کلاس (فایل Java) |
|---|---|
| classes.dex | 4387 |
| classes2.dex | 6021 |
| classes3.dex | 2863 |
| classes4.dex | 1797 |
| classes5.dex | 3098 |
| classes6.dex | 7 |

جمع ۱۸٬۱۷۳ فایل برچسب‌دار (بقیه بدون برچسب/کلاس داخلی). اندازهٔ بایتی DEXها از این فایل قابل تعیین نیست.

### درخت پکیج‌ها
- ۹۳۰ پکیج سطح‌بالا؛ ۹۱۷ تای آن‌ها کوتاه/مبهم‌سازی‌شده (۱۶٬۳۷۱ فایل) — یعنی کتابخانه‌ها و بخش زیادی از کد با R8 مبهم شده‌اند.
- پکیج‌های خوانا: `androidx` ‏۱۴۸۸، `com.google` ‏۳۵۵۹ (Play Services/Firebase)، `com.server` ‏۲۱۵۶ (خود برنامه)، `io.sentry` ‏۶۲۱، `com.crystalnix` ‏۲۳۹ (هستهٔ اختصاصی)، `io.split` ‏۱۸۵ (Split.io فیچرفلگ)، `com.facebook` ‏۱۲۴ (Fresco/SoLoader)، `io.grpc` ‏۹۴، `retrofit2` ‏۷۰، `com.nulabinc` ‏۵۳، `moxy` ‏۴۶ (MVP)، `io.github` ‏۴۰، `coil` ‏۱۷، `kotlin/kotlinx` ‏۲۳ (بقیهٔ Kotlin مبهم شده).
- سطح مبهم‌سازی: نام کلاس‌های اصلی برنامه و هستهٔ crystalnix عمدتاً خوانا مانده، ولی متدها/فیلدهای داخلی و کلاس‌های کمکی (a/b/c…) مبهم‌اند؛ کتابخانه‌ها تقریباً کامل مبهم شده‌اند جز AndroidX/Google/Sentry.

### زیرپکیج‌های برنامه (۲۱۵۶ کلاس)
- `synchronization`: 500
- `navigation`: 305
- `ui`: 246
- `contracts`: 198
- `fragments`: 196
- `presenters`: 192
- `database`: 134
- `models`: 82
- `widget`: 58
- `interactors`: 56
- `ssh`: 36
- `app`: 30
- `help`: 16
- `adapters`: 15
- `repositories`: 13
- `room`: 13
- `debug`: 11
- `utils`: 9
- `billing`: 8
- `keymanager`: 6
- `vaults`: 6
- `sshid`: 4
- `pincode`: 4
- `viewmodels`: 3
- `hostinfo`: 3
- `session/encryption/yubikey/searchview/notifications/providers/receivers/onboarding/interfaces/sftp`: هرکدام ۱

لایه‌بندی: UI قدیمی = fragments + presenters + contracts (Moxy MVP)؛ UI جدید = `ui/<feature>/{data,domain,presentation}` (auth, chooseplan, sessionlogs, sshid, vaults, connections, bonjour, enterprise…) با Compose؛ داده = database (Room + patches مهاجرت) + repositories + synchronization (Retrofit + proto)؛ دامنه = interactors + models؛ ترمینال/SSH = `ssh/terminal` + `com.crystalnix.terminal` + `com.crystalnix.termius.libtermius`.
- پسوند کلاس‌ها در برنامه: ViewModel ‏۱۳۴، Provider ‏۱۰۳، Presenter ‏۹۹، Model ‏۸۰، Adapter ‏۵۱، Activity ‏۲۹.

### هستهٔ crystalnix (۲۳۹ کلاس)
- `terminal/view` ‏۴: `TerminalView` (۱۸۶۱ خط، رندر Canvas سفارشی، OnKeyListener، ژست و اسکرول)، `AbsTerminalView`، `TerminalPreviewView` (پیش‌نمایش تم)، `TerminalScrollerView`.
- `terminal/transport`: ssh ‏۲ + portforwarding ‏۱، mosh ‏۳، serial ‏۱، local/shell ‏۱، common/base ‏۲؛ `terminal/sessions/common/base` ‏۱؛ `terminal/utils` ‏۱.
- `termius/libtermius` ‏۴۱ کلاس سطح بالا (SshClient, TelnetClient, Keygen, PortForwarding, RemoteTerminal, PtyOptions, ProxyOptions, KnownhostsRequest, SshAgentStorage, SessionLogWriter/Decoder, Webauthn, Certificate, SRP) + crypto ‏۸ + sftp ‏۱۴ + srp ‏۴.
- `libtermius/wrappers` ‏۴۶ + arch ‏۷ + options ‏۱۴ + options/sshid ‏۹ + sftp ‏۲۲ + sftp/modern ‏۵۵ + callbacks ‏۳: لایهٔ اتصال JNI به کتابخانهٔ بومی، مدیریت سشن/تب (SessionManager, TerminalSessionHelper, SessionStorageService فورگراند)، صف اتصال‌ها، لاگ سشن.

## ۴) منابع (res)
- ۱۵۶ پوشهٔ res؛ بر اساس نوع: values ‏۳۲۳ فایل، layout ‏۵۰۵، drawable ‏۱۳۸۱، color ‏۲۶۴، anim ‏۶۹، animator ‏۵۲، raw ‏۲۲، interpolator ‏۱۸، menu ‏۱۹، navigation ‏۲۲، font ‏۱۱، xml ‏۸، mipmap ‏۱.
- qualifierهای layout: پایه ۴۵۷، sw600dp ‏۲۸، large ‏۱۰، land ‏۵، sw600dp-land ‏۳، watch ‏۲ — پشتیبانی تبلت/دوپنله و ساعت.
- drawable: پایه ۱۱۳۱، night ‏۱۳۹، anydpi ‏۳۴، xxhdpi ‏۵۳، xhdpi ‏۸، hdpi ‏۵، watch ‏۴، sw600dp ‏۳.
- values پیش‌فرض: strings ‏۲۷۴۳، styles ‏۱۳۴۶، attrs ‏۱۶۳۰، dimens ‏۱۰۱۱، colors ‏۴۸۰، integers ‏۹۰، drawables ‏۴۸، plurals ‏۳۱، arrays ‏۲۴، bools ‏۱۱، public ‏۱۱۹۱۲.
- raw (۲۲): انیمیشن‌های Lottie قوانین PF (local/remote/dynamic)، confetti/glitter، intro گوشی/تبلت، صداهای bell/خطا/موفقیت/اجرای اسنیپت (m4a)، ویدیوهای آموزش ژست (۴ mp4)، `terminfo.zip`، دیکشنری autocomplete پیش‌فرض و MikroTik (json).
- xml (۸): preferences، shortcuts (فقط Quick Connect)، network_security_config، provider_paths، image_share_filepaths، splits0، billing phenotype، Credit.txt (ماد).
- anim/animator: عمدتاً کتابخانه‌ای (abc/mtrl/m3/design) + چندتای اختصاصی: conflict_alpha، context_menu، bottom_sheet، slide_appears/disappears، termius_progress_trim interpolator.

### پالت رنگ رابط (palette_*)
- `palette_dark_grey_1`: `#141729`
- `palette_dark_grey_2`: `#1d2033`
- `palette_dark_grey_3`: `#282b3d`
- `palette_dark_grey_4`: `#32364a`
- `palette_dark_grey_5`: `#3e4257`
- `palette_dark_grey_6`: `#5a5e73`
- `palette_dark_grey_7`: `#8d91a5`
- `palette_light_grey_1`: `#798c94`
- `palette_light_grey_2`: `#8fa1a8`
- `palette_light_grey_3`: `#a4b3ba`
- `palette_light_grey_4`: `#d5dde0`
- `palette_light_grey_5`: `#e6ebed`
- `palette_light_grey_6`: `#edf1f2`
- `palette_light_grey_7`: `#f7f9fa`
- `palette_green`: `#21b568`
- `palette_green_dark`: `#198c51`
- `palette_green_light`: `#00cc74`
- `palette_blue`: `#2091f6`
- `palette_blue_dark`: `#186cb5`
- `palette_red`: `#f25e61`
- `palette_red_dark`: `#f24e50`
- `palette_yellow`: `#f2c94c`
- `palette_orange`: `#f2994a`
- `palette_purple_1`: `#9b51e0`
- `palette_blueberry`: `#6666d2`
- رنگ پنل کلید اضافه: پس‌زمینه `palette_light_grey_5` (#e6ebed)، متن کلید `#1d1e1e`، حالت فشرده `#d1d6d9`، تاگل فعال `#4db6ac`.

### ابعاد کلیدی (dimens)
- `additional_key_width`: 50dp
- `key_column_width`: 58dp
- `key_text_view_height`: 38dp
- `tabs_height`: 50dp
- `floating_toolbar_height`: 38dp
- `terminal_cli_horizontal_padding`: 8dp
- `recycler_terminal_padding_top`: 96dp
- `recycler_padding_bottom`: 100dp
- `common_tablet_maximum_width`: 405dp
- `max_width_view_tablet_land`: 480dp
- `max_width_tablet_land_alt`: 640dp
- `width_local_terminal_type_spinner`: 90dp

### فونت‌ها (۲۲)
- `assets/font.ttf` — 45,476 بایت
- `assets/fonts/CascadiaCodePL.ttf` — 2,486,268 بایت
- `assets/fonts/DejaVuSansMono.ttf` — 2,395,668 بایت
- `assets/fonts/Fira-Code-Regular-Nerd-Font-Complete-Mono.ttf` — 2,425,644 بایت
- `assets/fonts/JetBrains-Mono-Regular-Nerd-Font-Complete-Mono.ttf` — 2,238,256 بایت
- `assets/fonts/MesloLGS-NF-Regular.ttf` — 2,525,748 بایت
- `assets/fonts/PTM55FT.ttf` — 185,912 بایت
- `assets/fonts/Roboto-Medium.ttf` — 162,588 بایت
- `assets/fonts/SourceCodePro-Medium.ttf` — 2,158,276 بایت
- `assets/fonts/UbuntuMono-R.ttf` — 2,136,800 بایت
- `assets/google_sans.ttf` — 139,572 بایت
- `res/font/circularxx_black.otf` — 84,056 بایت
- `res/font/circularxx_bold.otf` — 85,248 بایت
- `res/font/circularxx_book.otf` — 79,464 بایت
- `res/font/circularxx_medium.otf` — 84,268 بایت
- `res/font/ibm_plex_mono_regular.ttf` — 113,376 بایت
- `res/font/roboto_medium_numbers.ttf` — 3,316 بایت
- `res/font/source_code_pro_black.ttf` — 132,952 بایت
- `res/font/source_code_pro_bold.ttf` — 133,464 بایت
- `res/font/source_code_pro_light.ttf` — 133,696 بایت
- `res/font/source_code_pro_medium.ttf` — 133,384 بایت
- `res/font/source_code_pro_regular.ttf` — 133,596 بایت

### رشته‌ها و زبان‌ها
- پیش‌فرض (انگلیسی): ۲۷۴۳ رشته + ۳۱ plurals. دسته‌های کلیدی بر اساس پیشوند: settings ‏۱۴۷، ssh ‏۱۳۵، sftp ‏۱۲۵، new ‏۹۰، welcome ‏۸۹، connection ‏۷۰، create ‏۴۶، multikey ‏۳۱، helpdesk ‏۲۹، team ‏۲۴، two(factor) ‏۲۴، snippet ‏۲۰، account ‏۱۹، port ‏۱۸، quick ‏۲۱، debug ‏۱۶، session ‏۱۶.
- ۸۹ locale دیگر هرکدام حدود ۲۹۹ رشته دارند که فقط ترجمه‌های کتابخانه‌ای (abc/mtrl) است؛ هیچ رشتهٔ اختصاصی برنامه (مثل settings_*) در آن‌ها نیست — برنامه عملاً تک‌زبانهٔ انگلیسی است.

## ۵) کتابخانهٔ بومی و assets
### .soها (۲۷ فایل، دو ABI: arm64-v8a و armeabi-v7a)
- `lib/arm64-v8a/El-a Mo-ds.so` — 85 بایت
- `lib/arm64-v8a/libandroidx.graphics.path.so` — 10,096 بایت
- `lib/arm64-v8a/libdatastore_shared_counter.so` — 7,784 بایت
- `lib/arm64-v8a/libelamods.so` — 1,616,776 بایت
- `lib/arm64-v8a/libimagepipeline.so` — 8,760 بایت
- `lib/arm64-v8a/liblocalshell.so` — 11,808 بایت
- `lib/arm64-v8a/libmosh.so` — 715,000 بایت
- `lib/arm64-v8a/libnative-filters.so` — 23,712 بایت
- `lib/arm64-v8a/libnative-imagetranscoder.so` — 585,376 بایت
- `lib/arm64-v8a/libnet.so` — 375,256 بایت
- `lib/arm64-v8a/libsentry-android.so` — 16,848 بایت
- `lib/arm64-v8a/libsentry.so` — 740,384 بایت
- `lib/arm64-v8a/libssh2.so` — 3,234,232 بایت
- `lib/arm64-v8a/libtermius.so` — 4,171,776 بایت
- `lib/armeabi-v7a/libandroidx.graphics.path.so` — 7,252 بایت
- `lib/armeabi-v7a/libdatastore_shared_counter.so` — 5,916 بایت
- `lib/armeabi-v7a/libelamods.so` — 940,280 بایت
- `lib/armeabi-v7a/libimagepipeline.so` — 5,876 بایت
- `lib/armeabi-v7a/liblocalshell.so` — 8,052 بایت
- `lib/armeabi-v7a/libmosh.so` — 464,636 بایت
- `lib/armeabi-v7a/libnative-filters.so` — 12,588 بایت
- `lib/armeabi-v7a/libnative-imagetranscoder.so` — 341,072 بایت
- `lib/armeabi-v7a/libnet.so` — 228,620 بایت
- `lib/armeabi-v7a/libsentry-android.so` — 12,080 بایت
- `lib/armeabi-v7a/libsentry.so` — 482,584 بایت
- `lib/armeabi-v7a/libssh2.so` — 2,489,920 بایت
- `lib/armeabi-v7a/libtermius.so` — 3,206,648 بایت

تفسیر: `libtermius.so` هستهٔ اختصاصی SSH/ترمینال، `libssh2.so` پیاده‌سازی SSH2، `libmosh.so` پروتکل Mosh، `liblocalshell.so` شل محلی، `libnet.so` شبکه، Sentry (کرش)، Fresco (imagepipeline/native-filters/native-imagetranscoder)، datastore و graphics.path از AndroidX. `libelamods.so` و `El-a Mo-ds.so` متعلق به ماددرند.

### assets (۹۱ فایل)
- ۶۴ فایل JSON تم ترمینال در `terminal_schemes/`، ۹ فونت ترمینال در `fonts/` + `font.ttf` و `google_sans.ttf`، baseline profile (dexopt)، splits.yaml، لوگو/آیکون شبکه‌های اجتماعی، فایل‌های ماددر (credit/تصویر/پیام).

## ۶) کتابخانه‌ها و نسخه‌ها
- Kotlin 2.1.20، Gradle 8.11.1، Java 17 (از kotlin-tooling-metadata).
- Billing ‏8.3.0 (از meta-data و properties).
- شناسایی‌شده از روی پکیج: Jetpack Compose + Material3، Navigation، Room، WorkManager، DataStore، Biometric، Lifecycle/ViewModel، Retrofit2 + OkHttp3، Coil، Fresco (com.facebook)، Sentry، Split.io، Mixpanel، Moxy (MVP)، gRPC، Lottie (از raw)، Firebase Auth/Messaging، Play Services Auth/FIDO/Location/SafetyNet/Integrity/Review، kotlinx.serialization + coroutines.
- SSH/ترمینال/کریپتو: کتابخانهٔ جاوای آماده نیست؛ هستهٔ بومی اختصاصی (libtermius/libssh2/mosh) + لایهٔ JNI خودشان؛ SRP برای احراز هویت حساب، PQC KEX (پساکوانتومی) به صورت گزینهٔ تنظیمات.
- DI: فریم‌ورک خوانایی (Hilt/Dagger) در پکیج‌های خوانا دیده نشد؛ احتمالاً DI دستی/مبهم‌شده — قطعی قابل تعیین نیست.

### نسخه‌های دقیق از META-INF/*.version (۱۲۴)
- `androidx.activity_activity`: 1.12.0
- `androidx.activity_activity-compose`: 1.12.0
- `androidx.activity_activity-ktx`: 1.12.0
- `androidx.annotation_annotation-experimental`: 1.5.1
- `androidx.appcompat_appcompat`: 1.7.0
- `androidx.appcompat_appcompat-resources`: 1.7.0
- `androidx.arch.core_core-runtime`: task ':arch:core:core-runtime:writeVersionFile' property 'version'
- `androidx.asynclayoutinflater_asynclayoutinflater`: 1.0.0
- `androidx.autofill_autofill`: 1.0.0
- `androidx.biometric_biometric`: 1.1.0
- `androidx.browser_browser`: 1.4.0
- `androidx.cardview_cardview`: 1.0.0
- `androidx.compose.animation_animation`: 1.11.4
- `androidx.compose.animation_animation-core`: 1.11.4
- `androidx.compose.foundation_foundation`: 1.11.4
- `androidx.compose.foundation_foundation-layout`: 1.11.4
- `androidx.compose.material3.adaptive_adaptive`: 1.2.0
- `androidx.compose.material3.adaptive_adaptive-layout`: 1.2.0
- `androidx.compose.material3.adaptive_adaptive-navigation`: 1.2.0
- `androidx.compose.material3_material3`: 1.4.0
- `androidx.compose.material3_material3-adaptive-navigation-suite`: 1.4.0
- `androidx.compose.material3_material3-window-size-class`: 1.4.0
- `androidx.compose.material_material-icons-core`: 1.7.8
- `androidx.compose.material_material-icons-extended`: 1.7.8
- `androidx.compose.material_material-ripple`: 1.11.4
- `androidx.compose.runtime_runtime`: 1.11.4
- `androidx.compose.runtime_runtime-annotation`: 1.11.4
- `androidx.compose.runtime_runtime-livedata`: 1.11.4
- `androidx.compose.runtime_runtime-retain`: 1.11.4
- `androidx.compose.runtime_runtime-saveable`: 1.11.4
- `androidx.compose.ui_ui`: 1.11.4
- `androidx.compose.ui_ui-geometry`: 1.11.4
- `androidx.compose.ui_ui-graphics`: 1.11.4
- `androidx.compose.ui_ui-text`: 1.11.4
- `androidx.compose.ui_ui-tooling-preview`: 1.11.4
- `androidx.compose.ui_ui-unit`: 1.11.4
- `androidx.compose.ui_ui-util`: 1.11.4
- `androidx.constraintlayout_constraintlayout`: 2.2.1
- `androidx.coordinatorlayout_coordinatorlayout`: 1.1.0
- `androidx.core_core`: 1.16.0
- `androidx.core_core-ktx`: 1.16.0
- `androidx.core_core-splashscreen`: 1.0.1
- `androidx.core_core-viewtree`: 1.0.0
- `androidx.cursoradapter_cursoradapter`: 1.0.0
- `androidx.customview_customview`: 1.1.0
- `androidx.customview_customview-poolingcontainer`: 1.0.0
- `androidx.databinding_viewbinding`: 8.10.0
- `androidx.datastore_datastore`: 1.2.1
- `androidx.datastore_datastore-core`: 1.2.1
- `androidx.datastore_datastore-preferences`: 1.2.1
- `androidx.datastore_datastore-preferences-core`: 1.2.1
- `androidx.documentfile_documentfile`: 1.0.0
- `androidx.drawerlayout_drawerlayout`: 1.1.1
- `androidx.dynamicanimation_dynamicanimation`: 1.0.0
- `androidx.emoji2_emoji2`: 1.4.0
- `androidx.emoji2_emoji2-views-helper`: 1.4.0
- `androidx.exifinterface_exifinterface`: 1.3.7
- `androidx.fragment_fragment`: 1.8.7
- `androidx.fragment_fragment-compose`: 1.8.7
- `androidx.fragment_fragment-ktx`: 1.8.7
- `androidx.graphics_graphics-path`: 1.0.1
- `androidx.interpolator_interpolator`: 1.0.0
- `androidx.legacy_legacy-support-core-ui`: 1.0.0
- `androidx.legacy_legacy-support-core-utils`: 1.0.0
- `androidx.legacy_legacy-support-v4`: 1.0.0
- `androidx.lifecycle_lifecycle-livedata`: 2.10.0
- `androidx.lifecycle_lifecycle-livedata-core`: 2.10.0
- `androidx.lifecycle_lifecycle-livedata-core-ktx`: 2.10.0
- `androidx.lifecycle_lifecycle-livedata-ktx`: 2.10.0
- `androidx.lifecycle_lifecycle-process`: 2.10.0
- `androidx.lifecycle_lifecycle-runtime`: 2.10.0
- `androidx.lifecycle_lifecycle-runtime-compose`: 2.10.0
- `androidx.lifecycle_lifecycle-runtime-ktx`: 2.10.0
- `androidx.lifecycle_lifecycle-service`: 2.10.0
- `androidx.lifecycle_lifecycle-viewmodel`: 2.10.0
- `androidx.lifecycle_lifecycle-viewmodel-compose`: 2.10.0
- `androidx.lifecycle_lifecycle-viewmodel-ktx`: 2.10.0
- `androidx.lifecycle_lifecycle-viewmodel-navigation3`: 2.10.0
- `androidx.lifecycle_lifecycle-viewmodel-savedstate`: 2.10.0
- `androidx.loader_loader`: 1.1.0
- `androidx.localbroadcastmanager_localbroadcastmanager`: 1.0.0
- `androidx.media_media`: 1.6.0
- `androidx.navigation3_navigation3-runtime`: 1.1.5
- `androidx.navigation3_navigation3-ui`: 1.1.5
- `androidx.navigation_navigation-common`: 2.9.0
- `androidx.navigation_navigation-compose`: 2.9.0
- `androidx.navigation_navigation-fragment`: 2.9.0
- `androidx.navigation_navigation-fragment-ktx`: 2.9.0
- `androidx.navigation_navigation-runtime`: 2.9.0
- `androidx.navigation_navigation-runtime-ktx`: 2.9.0
- `androidx.navigation_navigation-ui`: 2.9.0
- `androidx.navigation_navigation-ui-ktx`: 2.9.0
- `androidx.navigationevent_navigationevent`: 1.1.2
- `androidx.navigationevent_navigationevent-compose`: 1.1.2
- `androidx.preference_preference`: 1.2.0
- `androidx.print_print`: 1.0.0
- `androidx.profileinstaller_profileinstaller`: 1.4.0
- `androidx.recyclerview_recyclerview`: 1.3.1
- `androidx.room_room-ktx`: 2.7.1
- `androidx.room_room-runtime`: 2.7.1
- `androidx.savedstate_savedstate`: 1.4.0
- `androidx.savedstate_savedstate-compose`: 1.4.0
- `androidx.savedstate_savedstate-ktx`: 1.4.0
- `androidx.slidingpanelayout_slidingpanelayout`: 1.2.0
- `androidx.sqlite_sqlite`: 2.5.0
- `androidx.sqlite_sqlite-framework`: 2.5.0
- `androidx.startup_startup-runtime`: 1.1.1
- `androidx.swiperefreshlayout_swiperefreshlayout`: 1.1.0
- `androidx.tracing_tracing`: 1.2.0
- `androidx.tracing_tracing-ktx`: 1.2.0
- `androidx.transition_transition`: 1.6.0
- `androidx.vectordrawable_vectordrawable`: 1.1.0
- `androidx.vectordrawable_vectordrawable-animated`: 1.1.0
- `androidx.versionedparcelable_versionedparcelable`: 1.1.1
- `androidx.viewpager2_viewpager2`: 1.1.0
- `androidx.viewpager_viewpager`: 1.0.0
- `androidx.window_window`: 1.5.0
- `androidx.window_window-core`: 1.5.0
- `androidx.work_work-runtime`: 2.11.2
- `androidx.work_work-runtime-ktx`: 2.11.2
- `com.google.android.material_material`: 1.10.0
- `kotlinx_coroutines_android`: 1.9.0
- `kotlinx_coroutines_core`: 1.9.0
- `kotlinx_coroutines_play_services`: 1.9.0

### نسخه‌های Google/Firebase از properties (۳۰)
- `billing-ktx.properties`: version=8.3.0
- `billing.properties`: version=8.3.0
- `core-common.properties`: version=2.0.4
- `firebase-annotations.properties`: version=16.2.0
- `firebase-auth-interop.properties`: version=20.0.0
- `firebase-auth.properties`: version=22.3.1
- `firebase-datatransport.properties`: version=18.1.7
- `firebase-encoders-json.properties`: version=18.0.0
- `firebase-encoders-proto.properties`: version=16.0.0
- `firebase-encoders.properties`: version=17.0.0
- `firebase-iid-interop.properties`: version=17.1.0
- `firebase-measurement-connector.properties`: version=19.0.0
- `integrity.properties`: version=1.4.0
- `play-services-auth-api-phone.properties`: version=18.0.2
- `play-services-auth-base.properties`: version=18.0.10
- `play-services-auth.properties`: version=21.0.0
- `play-services-base.properties`: version=18.5.0
- `play-services-basement.properties`: version=18.9.0
- `play-services-cloud-messaging.properties`: version=17.1.0
- `play-services-fido.properties`: version=20.1.0
- `play-services-location.properties`: version=19.0.0
- `play-services-places-placereport.properties`: version=17.0.0
- `play-services-safetynet.properties`: version=18.0.1
- `play-services-stats.properties`: version=17.0.2
- `play-services-tasks.properties`: version=18.2.0
- `recaptcha.properties`: version=18.4.0
- `review-ktx.properties`: version=2.0.1
- `review.properties`: version=2.0.1
- `transport-backend-cct.properties`: version=3.1.8
- `transport-runtime.properties`: version=3.1.8

## ۷) ترمینال
- رندر: `TerminalView` سفارشی روی Canvas (نه WebView و نه کتابخانهٔ آماده)؛ `TerminalPreviewView` برای پیش‌نمایش تم؛ `TerminalScrollerView` برای اسکرول‌بک؛ بافر پیش‌فرض ۱۰۰۰ خط (قابل تنظیم).
- ژست‌ها: pinch-to-zoom (پیش‌فرض روشن) برای اندازهٔ فونت، کشیدن انگشت برای حرکت کرسر/کلیدهای جهت‌دار (Cursor speed پیش‌فرض ۱۲۵، ArrowGestureDirection/Level و ویدیوهای آموزشی ژست در raw)، long-press برای انتخاب متن.
- انتخاب متن: منوی شناور copy_paste_menu با ۴ گزینه: Copy / Paste / Select / Select all؛ رنگ انتخاب از تم (`selectionColor` با آلفا).
- تب/سشن: نوار تب ۵۰dp بالای ترمینال، چند سشن هم‌زمان (SSH/Telnet/Local/Serial/Mosh/SFTP/PF)، سرویس فورگراند SessionStorageService برای زنده نگه‌داشتن سشن‌ها، نوتیفیکیشن اتصال‌های فعال، هات‌کی‌های بستن/جابه‌جایی/کلون تب و Quick Connect.
- نوع ترمینال پیش‌فرض `xterm-256color` (قابل تغییر)، charset و color scheme و font size به ازای هر هاست/گروه قابل تنظیم (BaseConfig).

### پنل کلید اضافه (Additional Keyboard)
- ۱۰ نوع کلید: ControlKey، DifferentStateKey، TwoStateKey، TerminalInputKey، RelatedKeys، ArrowKeys، UsersCustomKeys، FnKeys، PopupKeys، DebugQAControlKeys.
- تاگل‌ها: Alt، Ctrl، AC (autocomplete).
- گروه‌های آماده: کنترل (Esc, Hide, Close, Tab, Enter, Back Space, Insert, Delete, Snippets, SFTP, Paste, Paste_password, AI, Shift+Tab)؛ جهت‌دار (Left/Right/Up/Down/Home/End/Pg Up/Pg Dn)؛ F1 تا F20؛ ۳۰ نماد؛ ۱۹ ترکیب Ctrl (مثل ^C ^Z ^D ^R ^L…)؛ ردیف پیش‌فرض ۶۴ کلیدی ترکیبی؛ ردیف اکشن (Hide, Close, Snippets, SFTP, QC, Alt, Ctrl, Arrows, Home, End, Fullscreen, AC, Paste_password, AI, Shift+Tab).
- کلیدهای سفارشی کاربر (UsersAdditionalKeyDBModel + صفحهٔ Customize keyboard)، تکرار خودکار با نگه‌داشتن (RepeatableOnKeyTouchListener)، عرض کلید ۵۰dp، ارتفاع ۳۸dp، ستون ۵۸dp.

## ۸) قابلیت‌ها و مدل داده
### هاست و گروه
- Host: عنوان، آدرس، گروه (تودرتو، parentGroup)، نوع (remote/local)، کانفیگ SSH/Telnet/Local جداگانه، آیکون سیستم‌عامل (تشخیص خودکار OS)، شمارندهٔ استفاده، تاریخ آخرین اتصال/تعامل، نوع Backspace، credentialsMode و sharingMode و Vault.
- SSH config: پورت، identity، charset، color scheme، font size، cursor blink، environment variables، agent forwarding، port forwarding، Mosh + دستور سرور Mosh، keep-alive، strict host key check، timeout، startup snippet، proxy.
- Telnet config و Local config (مسیر و argv شل محلی) و Serial (baudRate, dataBits, stopBits, parity, flowControl, USB device).
- گروه‌ها ارث‌بری تنظیمات دارند (کانفیگ گروه به هاست‌های داخلش می‌رسد)؛ تگ (Tag/TagHost)، زنجیرهٔ هاست (ChainHosts/jump)، Quick Connect با پیشنهاد، import سریع (QuickImport) و وارد کردن از ssh config.

### Keychain / Identity
- Identity: عنوان، نام کاربری، رمز، کلید SSH متصل، حالت SSH ID، multikey، کلید بیومتریک.
- SshKey: برچسب، نوع کلید، کلید خصوصی/عمومی، passphrase، certificate، biometric alias؛ تولید کلید در برنامه (Keygen بومی)، paste کلید خصوصی/سرتیفیکیت، export، کلید بیومتریک، WebAuthn/FIDO، YubiKey.
- منوهای contextual جدا برای passphrase/private/public با Reveal/Conceal/Replace/Copy/Delete.

### Port Forwarding
- سه نوع: Local، Remote، Dynamic (SOCKS)؛ ویزارد ۱۱ صفحه‌ای جدا برای هر نوع (انتخاب نوع، پورت/آدرس، هاست میانی، هاست مقصد، برچسب).
- Rule: برچسب، نوع، هاست، localPort، remotePort، boundAddress، autoForwarding (شروع خودکار).

### Snippets
- اسکریپت با متغیر (ساختار TEXT/VARIABLE و صفحهٔ تنظیم متغیر هنگام اجرا)، execute و closeAfterRun، بسته‌بندی اسنیپت (SnippetPackage)، اتصال اسنیپت به هاست، startup snippet، ساخت اسنیپت از تاریخچهٔ دستورها، فروشگاه/بسته‌های اسنیپت.

### SFTP و Known Hosts و لاگ
- SFTP داخلی (modern + legacy) با صف تسک، ویرایش فایل، private data محلی؛ Known Hosts: hostname، کلید عمومی، marker، comment + افزودن به هاست‌ها.
- لاگ سشن: نوشتن رمزنگاری‌شدهٔ لاگ هر سشن (SessionLogWriter/Decoder + کلید اختصاصی)، صفحهٔ Logs storage، مشاهده روی دسکتاپ.
- همگام‌سازی ابری رمزنگاری‌شده (Vault، master password، تعارض‌ها/conflicts flow)، تیم و اشتراک اعتبارنامه، 2FA/TOTP، ورود با Google/Apple/GitHub/Enterprise SSO، بیومتریک و PIN/Pattern lock، autocomplete دستورها با تاریخچهٔ شل و دیکشنری.

## ۹) ناوبری و فهرست صفحه‌ها
- Drawer اصلی (activity_main_drawer): Hosts، Terminals، SFTP، Port Forwarding، Snippets، Keychain (SSH Identities)، Known Hosts، Themes؛ پایین drawer: Settings، Support & feedback.
- Bottom app bar در لیست‌ها: Search + Sort (by name / by date)؛ منوهای contextual چندانتخابی برای hosts/identities/PF/snippets/known hosts (edit/delete/duplicate/move to vault/copy to vault/change group/connect/connect via SFTP…).
- ۲۲ گراف ناوبری با ۹۳ مقصد: authentication ‏۱۴، port_forwarding_wizard ‏۱۱، two_auth ‏۱۰، ssh_key ‏۸، setup_team_vault ‏۷، team_presence ‏۶، backup_and_sync ‏۶، master_password ‏۶، quick_import ‏۳، conflicts ‏۳، free_open_ai ‏۳، snippets ‏۳، account_logout ‏۲، business_vaults_promo ‏۲، change_email ‏۲، change_password ‏۲، و account/chain_hosts/multikey_promotion/snippet/update_the_app هرکدام ۱ (+ main_navigation_flow خالی/والد).
- Activityهای اصلی برنامه (۳۰ از ۳۷): MainActivity، TerminalActivity، PinScreenActivity، LoginActivity، OnboardingActivity، MasterPasswordNavActivity، SshIdNavigationActivity، NewConnectionFlowActivity، SnippetProcessingActivity، ManageShortcutsActivity، NavigationRouter(+Resizable)، FragmentNavigationContainer، NavigationPopUpWhenLarge (تبلت)، Enterprise/Apple SSO WebView، LinkGitHubAccount، NewCrypto، SnippetPackages، EndOfTrial، GracePeriod، LogsStorageScreen، ViewLogsOnDesktopPromo، DebugPromotions، SentryDebugger، UpdateInfo، RequireTwoFactorAuth، FreeTrialCongratulation، PerformTeamPendingAction، EnterpriseContinueOnDesktop.
- میان‌بر لانچر: فقط Quick Connect. ویجت/تایل QS در مانیفست دیده نشد.

## ۱۰) تنظیمات (صفحهٔ اصلی، کامل)
| دسته/گزینه | نوع | کلید | پیش‌فرض |
|---|---|---|---|
| **Account** | PreferenceCategory | `account_settings` | — |
| Sign in | AccountButtonPreference | `login_settings` | — |
| Team online | TeamOnlineWidgetPreference | `team_online_settings` | — |
| Notifications | RightChevronWithBadgePreference | `show_notifications_dialog` | — |
| Join our Discord | Preference | `join_termius_discord` | — |
| **Terminal** | PreferenceCategory | `terminal_settings` | — |
| Font & colours | Preference | `color_scheme_settings` | — |
| Terminal type | Preference | `emulationkey` | xterm-256color |
| Hotkeys settings | Preference | `hotkeys_settings` | use_ctrl |
| Customize keyboard | Preference | `Customize keyboard` | — |
| Terminal back buffer size | Preference | `sizeBackBuffer` | 1000 |
| Bell settings | Preference | `bell_settings` | — |
| Enable autocomplete | SwitchPreferenceCompat | `enable_ac_for_new_connection` | true |
| Pinch to zoom | SwitchPreferenceCompat | `is_pinch_to_zoon_enabled` | true |
| Cursor speed | Preference | `swipe_timer_serverauditor` | 125 |
| Prevent sleeping | SwitchPreferenceCompat | `preventSleeping` | — |
| Experimental Keyboard Support | SwitchPreferenceCompat | `use_normal_input_type_in_terminal` | — |
| **SFTP** | PreferenceCategory | `settings_key_category_sftp` | — |
| View private data | Preference | `settings_key_extract_private_sftp_data` | — |
| Clear private data | Preference | `settings_key_clear_private_sftp_data` | — |
| **Session** | PreferenceCategory | `session_settings` | — |
| Keep alive interval | Preference | `keep_alive_interval` | 60 |
| Keep alive max count | Preference | `keep_alive_max_count` | 1 |
| Post-Quantum Key Exchange | SwitchPreferenceCompat | `use_pqc_algorithms` | true |
| Detect OS | SwitchPreferenceCompat | `host_os_permission` | true |
| Import shell history | SwitchPreferenceCompat | `parse_history_permission` | true |
| **Notification** | PreferenceCategory | `notification_cateogry` | — |
| Change notification settings | Preference | `notification` | — |
| **Security & Privacy** | PreferenceCategory | `pin_category` | — |
| Biometric unlock | SwitchPreferenceCompat | `use_touch_id` | false |
| PIN code and Pattern lock | Preference | `lock_mechanism` | — |
| Logs storage | Preference | `settings_key_logs_storage_screen` | — |
| Send diagnostic data | SwitchPreferenceCompat | `enable_sending_ga` | true |
| Allow screenshots & screen recording for | Preference | `screen_shots_time` | 181 |
| **Volume keys** | PreferenceCategory | `volume_category` | — |
| Volume up | Preference | `volumeUp` | Disabled |
| Volume down | Preference | `volumeDown` | Disabled |
| **Shake** | PreferenceCategory | `shake_category` | — |
| Shake | Preference | `shake_action` | Disabled |
| **About** | PreferenceCategory | `about_category` | — |
| Rate Termius | Preference | `rate_it` | — |
| More about Termius | Preference | `visit_site` | — |
| Help & feedback | Preference | `help_and_feedback_key` | — |
| Debug panel | Preference | `debug_panel_key` | — |

زیرصفحه‌ها: Font & colours (انتخاب تم از ۶۴ تم + فونت + اندازه ۴ تا ۲۱)، Terminal type (emulation)، Hotkeys settings (پیش‌فرض use_ctrl)، Customize keyboard (کلیدهای سفارشی پنل)، Bell settings (Disabled/Sound/Vibration/Vibration and Sound)، Shortcuts، Logs storage، Notifications، PIN/Pattern، Debug panel، Help & feedback. گزینه‌های دیگر در کد/رشته‌ها: shake sensitivity، volume/shake bindingها، screenshot timer (پیش‌فرض ۱۸۱)، PQC KEX، detect OS، import shell history.

## ۱۱) تم‌های ترمینال (۶۴ تم، پالت کامل)
ترتیب ۱۶ رنگ: black, red, green, yellow, blue, magenta, cyan, white, brightBlack, brightRed, brightGreen, brightYellow, brightBlue, brightMagenta, brightCyan, brightWhite.

### 1984 Dark
- background `#0d1030`، foreground `#dedee1`، cursor `#dedee1`، selection `#dedee180`، terminalUI `#767698`
- palette: `#2a2a54` `#db229d` `#89b15c` `#ddca34` `#377fd2` `#c124db` `#4497a2` `#dedef4` `#363666` `#fd27b5` `#9ed262` `#f3e049` `#44a6e0` `#e42cf4` `#6bcdda` `#ececf9`
### 1984 Light
- background `#e4ecf4`، foreground `#353247`، cursor `#353247`، selection `#35324780`، terminalUI `#798DA1`
- palette: `#1f2022` `#f93bb8` `#2cb569` `#ea9033` `#0380d9` `#cf29ea` `#0698a4` `#dedef4` `#1f2022` `#ff89d6` `#59d08e` `#ffb76d` `#6dc2ff` `#e26eff` `#3bcfdb` `#fbfbfe`
### Atom One Dark
- background `#1e2127`، foreground `#abb2bf`، cursor `#5c6370`، selection `#abb2bf80`، terminalUI `#70798D`
- palette: `#000000` `#ca6169` `#82a568` `#bf8c5d` `#56a2e1` `#b76ccd` `#4e9aa3` `#c5cbd6` `#5c6370` `#e77c84` `#b4e294` `#e9b17b` `#7ec5ff` `#db8df2` `#64cfdd` `#ffffff`
### Atom One Light
- background `#f9f9f9`، foreground `#383a42`، cursor `#383a42`، selection `#383a4280`، terminalUI `#9395A3`
- palette: `#000000` `#e45649` `#4c9b4b` `#c99525` `#4078f2` `#a626a4` `#0184bc` `#b8b9bf` `#474747` `#ff7468` `#74ca72` `#dba633` `#6a99ff` `#c142bf` `#00b1fd` `#ffffff`
### Aubergine
- background `#2c001e`، foreground `#eeeeec`، cursor `#bbbbbb`، selection `#eeeeec80`، terminalUI `#B385A5`
- palette: `#47233b` `#ae3120` `#4e9a06` `#c4a000` `#3465a4` `#8f6696` `#5dbdac` `#cdc2b6` `#682e59` `#e95420` `#8ae234` `#fce94f` `#729fcf` `#b188ad` `#34e2e2` `#eeeeec`
### Aura
- background `#21202e`، foreground `#edecee`، cursor `#edecee`، selection `#edecee80`، terminalUI `#A6A2D7`
- palette: `#1c1b22` `#ff6767` `#4deeb8` `#f4be77` `#5b72ee` `#a277ff` `#51fafa` `#dddbfa` `#4d4d4d` `#ffa285` `#99ffdd` `#ffd49d` `#8296ff` `#b592ff` `#8cffff` `#ffffff`
### Ayu Dark
- background `#0f1419`، foreground `#e6e1cf`، cursor `#f29718`، selection `#e6e1cf80`، terminalUI `#716F67`
- palette: `#000000` `#ff3333` `#b8cc52` `#dbb012` `#36a3d9` `#df7a80` `#6ceedf` `#ababab` `#323232` `#ff8181` `#eafe84` `#ffe174` `#68d5ff` `#ffa3aa` `#94fff1` `#ffffff`
### Ayu Light
- background `#fafafa`، foreground `#5c6773`، cursor `#ff6a00`، selection `#5c677380`، terminalUI `#A1A1A1`
- palette: `#000000` `#ff3333` `#319900` `#f29718` `#41a6d9` `#e07ead` `#1dd1b0` `#dfdddd` `#323232` `#ff5959` `#b8e532` `#ffc94a` `#73d8ff` `#ffa3aa` `#7ff1cb` `#ffffff`
### Basic
- background `#ffffff`، foreground `#000000`، cursor `#7f7f7f`، selection `#00000080`، terminalUI `#808080`
- palette: `#2e2e2e` `#c61a1a` `#007900` `#999900` `#0f48cd` `#b200b2` `#3fc1dd` `#acacac` `#757575` `#ff3e3e` `#00b300` `#d4d400` `#316fff` `#ff60c9` `#6ce5ff` `#cac5c5`
### Catppuccin Latte
- background `#eff1f5`، foreground `#4c4f69`، cursor `#dc8a78`، selection `#dc8a7880`، terminalUI `#858A9C`
- palette: `#5c5f77` `#c41037` `#389524` `#d58515` `#3167d2` `#d26eb7` `#09908e` `#acb0be` `#7a7d92` `#e6224c` `#4cb435` `#eb9926` `#2f75ff` `#ff99e3` `#1eabb3` `#d3d7e3`
### Catppuccin Mocha
- background `#1e1e2e`، foreground `#cdd6f4`، cursor `#f5e0dc`، selection `#f5e0dc80`، terminalUI `#777790`
- palette: `#45475a` `#ad626b` `#95cb91` `#b09e76` `#4c82d9` `#bc81ae` `#71b2aa` `#5a5d74` `#64698a` `#fb99b4` `#aeeca9` `#ffe7b4` `#67bfff` `#ffccf1` `#a2f3e5` `#d7ddf3`
### Cobalt2
- background `#132738`، foreground `#ffffff`، cursor `#f0cc09`، selection `#ffffff80`، terminalUI `#8B9CAB`
- palette: `#000000` `#ff0000` `#38de21` `#ffe50a` `#1460d2` `#ff4387` `#00bbbb` `#cfcfcf` `#555555` `#ff757a` `#69fb79` `#fff285` `#77adff` `#ff92cc` `#6bffff` `#ffffff`
### Cyberpunk Scarlet
- background `#101116`، foreground `#ff0055`، cursor `#00ffc8`، selection `#ff005580`، terminalUI `#933F5B`
- palette: `#272831` `#c5123d` `#019540` `#ffed30` `#00b0ff` `#c77bff` `#4ae3c2` `#6e7281` `#3f4352` `#ff8aa4` `#44d884` `#fff7ac` `#c2ecff` `#e6aefe` `#7bffe2` `#ffffff`
### Cyberpunk
- background `#332a57`، foreground `#e5e5e5`، cursor `#21f6bc`، selection `#e5e5e580`، terminalUI `#8174B8`
- palette: `#100c1d` `#ff7092` `#01da7f` `#ddd84f` `#00a0d6` `#be4eee` `#28e3cc` `#eaeaea` `#221b3a` `#ff9999` `#00f890` `#fff787` `#28bfe9` `#e4a7ff` `#95fff2` `#ffffff`
### Dia de muertos
- background `#fffdf5`، foreground `#281f63`، cursor `#b33a00`، selection `#e6760180`، terminalUI `#8B8982`
- palette: `#020018` `#eb1670` `#23816c` `#fb6633` `#5c439e` `#9d2686` `#e29b00` `#d2cbb4` `#3f3b64` `#f63b7b` `#28aa8b` `#ffa85e` `#7a54df` `#ff81c7` `#ffbe30` `#f1ebd9`
### Diwali
- background `#311652`، foreground `#fdf6f6`، cursor `#ffa900`، selection `#ffa90080`، terminalUI `#856EA2`
- palette: `#1e0b34` `#ad0656` `#00b45d` `#f8d203` `#4548e1` `#e869ea` `#00d5dd` `#856da2` `#5a3f7e` `#f02889` `#35ef96` `#ffe769` `#7578ff` `#fc99ff` `#47eef4` `#f8efff`
### Dracula
- background `#282a36`، foreground `#f8f8f2`، cursor `#bbbbbb`، selection `#f8f8f280`، terminalUI `#7D8197`
- palette: `#000000` `#e04242` `#45e16c` `#e3ec7d` `#9b7dc6` `#e469b0` `#8be9fd` `#cac5c5` `#4a4a4a` `#ff5555` `#b5ffc8` `#fff9c8` `#c8a1ff` `#ff8cce` `#c8f5ff` `#ffffff`
### Everforest Dark
- background `#282e32`، foreground `#d3c6aa`، cursor `#d3c6aa`، selection `#d3c6aa80`، terminalUI `#88928A`
- palette: `#42494e` `#a1484a` `#778e54` `#ba9e68` `#388084` `#906378` `#6ca37a` `#c0dac6` `#575656` `#e67e80` `#a7c080` `#dbbc7f` `#7fbbb3` `#d699b6` `#83c092` `#e8f4eb`
### Everforest Light
- background `#fefbf1`، foreground `#5c6a72`، cursor `#5c6a72`، selection `#5c6a7280`، terminalUI `#959F92`
- palette: `#42494e` `#d2413e` `#919d45` `#d89902` `#2b7ba7` `#bc72a5` `#50b08c` `#c8d0c9` `#575656` `#e67e80` `#a7c080` `#dbbc7f` `#7fbbb3` `#d699b6` `#83c092` `#d7e2d8`
### Flexoki Dark
- background `#100f0f`، foreground `#cecdc3`، cursor `#cecdc3`، selection `#cecdc380`، terminalUI `#888781`
- palette: `#100f0f` `#af3029` `#66800b` `#ad8301` `#205ea6` `#a02f6f` `#24837b` `#878580` `#6f6e69` `#d14d41` `#879a39` `#d0a215` `#4385be` `#ce5d97` `#3aa99f` `#cecdc3`
### Flexoki Light
- background `#fffcf0`، foreground `#100f0f`، cursor `#100f0f`، selection `#100f0f80`، terminalUI `#878580`
- palette: `#100f0f` `#d14d41` `#879a39` `#d0a215` `#4385be` `#ce5d97` `#3aa99f` `#fffcf0` `#6f6e69` `#af3029` `#66800b` `#ad8301` `#205ea6` `#a02f6f` `#24837b` `#f2f0e5`
### Grass
- background `#13773d`، foreground `#fff0a5`، cursor `#8c2800`، selection `#fff0a580`، terminalUI `#8ED4AC`
- palette: `#000000` `#9a183c` `#6eb95e` `#ffa673` `#00378a` `#771361` `#3bcbea` `#939393` `#393939` `#e0692f` `#b2ffa2` `#ffc27b` `#2380c4` `#ec88c2` `#70e4ff` `#ffffff`
### Gruvbox Dark
- background `#282828`، foreground `#ebdbb2`، cursor `#ebdbb2`، selection `#ebdbb280`، terminalUI `#908477`
- palette: `#151515` `#cc241d` `#98971a` `#d79921` `#458588` `#b16286` `#689d6a` `#c3b198` `#695c50` `#fb4934` `#b8bb26` `#fabd2f` `#83a598` `#f59db5` `#8ec07c` `#ebdbb2`
### Gruvbox Light
- background `#fbf1c7`، foreground `#282828`، cursor `#282828`، selection `#28282880`، terminalUI `#857D5F`
- palette: `#dfd6b1` `#9d0006` `#79740e` `#b57614` `#076678` `#8f3f71` `#427b58` `#3c3836` `#9d8374` `#cc241d` `#98971a` `#d79921` `#458588` `#d180a5` `#689d69` `#7c6f64`
### Hacker Blue
- background `#010515`، foreground `#11b7ff`، cursor `#10b6ff`، selection `#c1e4ff80`، terminalUI `#2c71a4`
- palette: `#1e2644` `#0d7eaf` `#529cbd` `#00608a` `#034765` `#648593` `#7ad6ff` `#d1f1ff` `#2f385a` `#0fbdff` `#6fb7d3` `#43c3f4` `#5cc0e6` `#7ab2c7` `#4dceff` `#fefefe`
### Hacker Green
- background `#020f01`، foreground `#16b10e`، cursor `#15d00d`، selection `#d4ffc180`، terminalUI `#2ca43f`
- palette: `#243128` `#14af0d` `#86ce83` `#068a00` `#50be4b` `#4b7649` `#a8f0a4` `#d6fcd4` `#36463b` `#28f11d` `#90e08b` `#4cf443` `#63e65c` `#a8d9a5` `#59ea51` `#fefefe`
### Hacker Red
- background `#200000`، foreground `#b10e0e`، cursor `#b00d0d`، selection `#ebc1ff80`، terminalUI `#a42c2c`
- palette: `#381313` `#b00d0d` `#5d2020` `#890000` `#be4a4a` `#7a3b3b` `#ff7979` `#ffd2d2` `#993f3f` `#ff1111` `#d26d6d` `#f54242` `#e55b5b` `#c87b7b` `#ff4d4d` `#fefefe`
### Halloween
- background `#22012b`، foreground `#e5e5e5`، cursor `#ffa900`، selection `#ffa90080`، terminalUI `#9F84A7`
- palette: `#100015` `#a31736` `#887225` `#ff7600` `#5c50a6` `#6d008d` `#ae4fa4` `#c7c7c6` `#694a71` `#ff2e5d` `#c3a640` `#ffa85e` `#8e7cff` `#c500ff` `#f491ea` `#fafafa`
### Homebrew
- background `#000000`، foreground `#00ff00`، cursor `#23ff18`، selection `#00ff0080`، terminalUI `#9D9D9D`
- palette: `#2e2e2e` `#c93434` `#348e48` `#e09e00` `#0031e0` `#e235ff` `#3fc1dd` `#d0cfcf` `#5b5b5b` `#ff6767` `#31ff31` `#ffdca8` `#4465da` `#ff5fc8` `#8debff` `#e6e6e6`
### Kanagawa Dragon
- background `#181616`، foreground `#c5c9c5`، cursor `#c8c093`، selection `#c9c58080`، terminalUI `#88928a`
- palette: `#0d0c0c` `#c4746e` `#596f44` `#c4b28a` `#8ba4b0` `#9c5f9f` `#5a948f` `#e6e2c7` `#a6a69c` `#e88a83` `#9ccd9c` `#e6c384` `#7fb4ca` `#d7bdd9` `#77c7c0` `#fffad9`
### Kanagawa Lotus
- background `#f2ecbc`، foreground `#545464`، cursor `#43436c`، selection `#54648080`، terminalUI `#88928a`
- palette: `#1f1f28` `#c84053` `#6f894e` `#cbbc41` `#4871af` `#e56792` `#5fa99c` `#545464` `#555448` `#e65569` `#88a760` `#e5d978` `#6693bf` `#c299ff` `#7cc4b0` `#43436c`
### Kanagawa Wave
- background `#1f1f28`، foreground `#dcd7ba`، cursor `#c8c093`، selection `#d7ba8080`، terminalUI `#88928a`
- palette: `#16161d` `#c34043` `#5d864d` `#c0a36e` `#7e9cd8` `#6f549b` `#6a9589` `#c8c093` `#727169` `#e9585b` `#98bb6c` `#e6c384` `#7fb4ca` `#a18bc4` `#8bc5b9` `#dcd7ba`
### Light Owl
- background `#fbfbfb`، foreground `#403f53`، cursor `#90a7b2`، selection `#403f5380`، terminalUI `#8898A4`
- palette: `#403f53` `#de3d3b` `#08916a` `#e0af02` `#288ed7` `#d6438a` `#2aa298` `#e8e5e5` `#57566d` `#fa5d5b` `#1abf90` `#f4c315` `#3ca3ec` `#f559a4` `#39c6ba` `#f6f6f6`
### Man Page
- background `#fef49c`، foreground `#000000`، cursor `#7f7f7f`، selection `#00000080`، terminalUI `#848057`
- palette: `#383838` `#9a183c` `#009100` `#be6600` `#114695` `#b72fb9` `#3bcbea` `#959595` `#a7a7a7` `#e0692f` `#00b400` `#ffb571` `#3392d6` `#ec88c2` `#70e4ff` `#dadada`
### Manhattan
- background `#0a0a0a`، foreground `#b8b9b4`، cursor `#dfe0db`، selection `#b8b9b480`، terminalUI `#7B7B7B`
- palette: `#0a0a0a` `#840f02` `#5e5e5c` `#c3a421` `#727370` `#d1d1cb` `#4f4f4c` `#aaaba6` `#2e2e2c` `#d15510` `#636361` `#d8b741` `#777875` `#d6d6d0` `#696966` `#afb0ab`
### Material Dark
- background `#232322`، foreground `#e5e5e5`، cursor `#16afca`، selection `#e5e5e580`، terminalUI `#75756E`
- palette: `#040404` `#b7141f` `#457b24` `#f6981e` `#134eb2` `#560088` `#0e717c` `#efefef` `#424242` `#e83b3f` `#7aba3a` `#ffea2e` `#54a4f3` `#aa4dbc` `#26bbd1` `#d9d9d9`
### Material Light
- background `#eaeaea`، foreground `#2f2f2f`، cursor `#16afca`، selection `#23232280`، terminalUI `#747474`
- palette: `#000000` `#b7141f` `#457b24` `#f6981e` `#134eb2` `#560088` `#0e717c` `#f5f5f5` `#424242` `#e83b3f` `#7aba3a` `#ffea2e` `#54a4f3` `#aa4dbc` `#26bbd1` `#d9d9d9`
### Monokai
- background `#0c0c0c`، foreground `#d9d9d9`، cursor `#fc971f`، selection `#d9d9d980`، terminalUI `#86899A`
- palette: `#1a1a1a` `#dd0056` `#92d526` `#fd971f` `#874deb` `#ea095a` `#48bfd8` `#c4c5b5` `#625e4c` `#ff3382` `#a6f12f` `#e0d561` `#9d65ff` `#ff116d` `#58d1eb` `#f6f6ef`
### Movember
- background `#1f0900`، foreground `#ffe7c3`، cursor `#e6c03c`، selection `#3b262680`، terminalUI `#8C6D5E`
- palette: `#421400` `#a43219` `#4b6d21` `#caa630` `#1e4888` `#7c2f4a` `#357b6e` `#cdba9e` `#561900` `#d04325` `#749c43` `#fac04f` `#4080e0` `#b44c72` `#52bca8` `#fff1dd`
### Night Owl
- background `#011627`، foreground `#d6deeb`، cursor `#80a4c2`، selection `#d6deeb80`، terminalUI `#6D90AD`
- palette: `#072945` `#ef5350` `#22da6e` `#c5e478` `#82aaff` `#c792ea` `#21c7a8` `#e1f1ff` `#575656` `#ff7472` `#40fa8d` `#ffeb95` `#a0beff` `#daa4ff` `#7fdbca` `#ffffff`
### Nord Dark
- background `#2e3440`، foreground `#d8dee9`، cursor `#eceff4`، selection `#eceff480`، terminalUI `#808A9E`
- palette: `#3b4252` `#ae545d` `#8ca377` `#dabe84` `#718fae` `#95728e` `#78acbb` `#d8dee9` `#4c556a` `#d97982` `#a3be8b` `#eacb8a` `#a4c7e9` `#b48dac` `#8fbcbb` `#eceff4`
### Nord Light
- background `#e5e9f0`، foreground `#414858`، cursor `#88c0d0`، selection `#41485880`، terminalUI `#6F7683`
- palette: `#2c3344` `#ae545d` `#8ca377` `#dabe84` `#718fae` `#95728e` `#78acbb` `#d8dee9` `#4c556a` `#d97982` `#a3be8b` `#eacb8a` `#a4c7e9` `#b48dac` `#8fbcbb` `#eceff4`
### Novel
- background `#dfdbc3`، foreground `#3b2322`، cursor `#73635a`، selection `#3b232280`، terminalUI `#6F6C5A`
- palette: `#000000` `#d30f0f` `#00933b` `#d38b40` `#00528e` `#cc32cf` `#26c3e6` `#a6a6a6` `#5c5c5c` `#e0692f` `#00b400` `#fff284` `#3ba6f3` `#ec88c2` `#38daff` `#f2f2f2`
### Ocean
- background `#224fbc`، foreground `#ffffff`، cursor `#7f7f7f`، selection `#ffffff80`، terminalUI `#9BB4EE`
- palette: `#000000` `#881616` `#399518` `#dda114` `#00a3ff` `#a83aff` `#28ccd6` `#d3d3d3` `#d2d2d2` `#ff7658` `#00ff47` `#f5c147` `#79ceff` `#ea6fff` `#58f4ff` `#ffffff`
### Octocat Dark
- background `#101216`، foreground `#8b949e`، cursor `#c9d1d9`، selection `#8b949e80`، terminalUI `#626873`
- palette: `#000000` `#f78166` `#56d364` `#e3b341` `#6ca4f8` `#db61a2` `#2b7489` `#DADADA` `#4d4d4d` `#ffb5a5` `#69fb79` `#ffcf5f` `#b0d0ff` `#ff92cc` `#54d8ff` `#ffffff`
### Octocat Light
- background `#f4f4f4`، foreground `#3e3e3e`، cursor `#3f3f3f`، selection `#3e3e3e80`، terminalUI `#A1A1A1`
- palette: `#000000` `#970b16` `#07962a` `#f1d007` `#0053b9` `#e94691` `#89d1ec` `#dfdddd` `#666666` `#de0000` `#87d5a2` `#ffe689` `#2e6cba` `#ffa29f` `#1cfafe` `#ffffff`
### Peach Fresh
- background `#f5c19e`، foreground `#520701`، cursor `#b33a00`، selection `#e6760180`، terminalUI `#8A6851`
- palette: `#220200` `#cb4434` `#65a06a` `#e6a200` `#3c5672` `#7a1a48` `#517e9a` `#fddac3` `#61201b` `#db6355` `#7db882` `#ffcf5c` `#5f7c9d` `#d06397` `#82adc9` `#ffffff`
### Plastic World
- background `#ea56c1`، foreground `#ffe9da`، cursor `#bafc8b`، selection `#ffe9da80`، terminalUI `#FFD9F2`
- palette: `#581743` `#de0000` `#99d76d` `#f2d66f` `#eb8dd7` `#9b37ff` `#68b9dc` `#f6b8ec` `#86316b` `#ff7ba3` `#d3ffaf` `#ffe383` `#fe9be8` `#a65cf0` `#b0e6fe` `#ffe6f7`
### Pro
- background `#000000`، foreground `#f2f2f2`، cursor `#4d4d4d`، selection `#f2f2f280`، terminalUI `#9D9D9D`
- palette: `#2e2e2e` `#c93434` `#348e48` `#e09e00` `#002bc7` `#e235ff` `#3fc1dd` `#d0cfcf` `#5b5b5b` `#ff6767` `#31ff31` `#ffdca8` `#4465da` `#ff5fc8` `#8debff` `#e6e6e6`
### Red Sands
- background `#7a251e`، foreground `#d7c9a7`، cursor `#ffffff`، selection `#d7c9a780`، terminalUI `#CC8984`
- palette: `#000000` `#d30e0e` `#58aa47` `#ffa673` `#0072ff` `#ff57ee` `#3bcbea` `#e6e6e6` `#606060` `#e0692f` `#b2ffa2` `#ffc27b` `#0193fc` `#ffbce2` `#70e4ff` `#ffffff`
### Romania Day
- background `#f5e8e7`، foreground `#632228`، cursor `#d7b25e`، selection `#63222880`، terminalUI `#B29A98`
- palette: `#300f0d` `#b50011` `#1c817b` `#b4a667` `#798cb1` `#cf7751` `#fd7d89` `#bfb3a4` `#5b2c29` `#000000` `#5bc2b1` `#ffcd87` `#e69148` `#c2b1ad` `#ddb763` `#fffefd`
### Romania Night
- background `#0b141f`، foreground `#f5f5ea`، cursor `#f7d382`، selection `#f5f5ea80`، terminalUI `#8092A7`
- palette: `#0b141f` `#b50011` `#124150` `#8d562d` `#444f60` `#5b2928` `#80252d` `#917d7c` `#1d2d41` `#de1016` `#b16749` `#d74d29` `#e69148` `#c2b1ad` `#f7d382` `#f5f5ea`
### Rosé Pine Dawn
- background `#faf4ed`، foreground `#575279`، cursor `#575279`، selection `#57527980`، terminalUI `#7D776F`
- palette: `#c9c0b9` `#b4637a` `#56949f` `#ea9d34` `#286983` `#875fb5` `#c47874` `#3e3a5b` `#e5dcd3` `#e8829f` `#a0d5df` `#f6c177` `#46afd9` `#be96ec` `#dd8f8c` `#aaa2e2`
### Rosé Pine Moon
- background `#232136`، foreground `#e0def4`، cursor `#e0def4`، selection `#e0def480`، terminalUI `#858297`
- palette: `#393552` `#be5d78` `#78b1bb` `#e4ad5f` `#307997` `#9c7ac5` `#da8c8a` `#e0def4` `#6e6a86` `#eb6f92` `#9ccfd8` `#f6c177` `#3e8fb0` `#d5b2ff` `#ebbcba` `#f0eeff`
### Rosé Pine
- background `#191724`، foreground `#e0def4`، cursor `#e0def4`، selection `#e0def480`، terminalUI `#858297`
- palette: `#26233a` `#be5d78` `#78b1bb` `#e4ad5f` `#266782` `#9c7ac5` `#c28987` `#e0def4` `#6e6a86` `#eb6f92` `#9ccfd8` `#f6c177` `#4386a1` `#d5b2ff` `#ebbcba` `#f0eeff`
### Silver Aerogel
- background `#919191`، foreground `#000000`، cursor `#d9d9d9`، selection `#00000080`، terminalUI `#4D4D4D`
- palette: `#262424` `#ca3535` `#09672f` `#ffbe73` `#004582` `#cf41e6` `#45adce` `#eae9e9` `#b6b6b6` `#ff7658` `#57cc5c` `#fff06b` `#487bff` `#ff60c9` `#2cc6f7` `#ffffff`
### Solarized Dark
- background `#002b36`، foreground `#839496`، cursor `#657779`، selection `#65777980`، terminalUI `#5D838D`
- palette: `#11586a` `#dc322f` `#8ea20a` `#b58900` `#268bd2` `#c41f6f` `#2aa198` `#e7e0cc` `#003b4a` `#f15c59` `#677558` `#7e7a61` `#83a8ad` `#886cc4` `#72b6b6` `#fdf6e3`
### Solarized Light
- background `#fdf6e3`، foreground `#657b83`، cursor `#657b83`، selection `#657b8380`، terminalUI `#9C9686`
- palette: `#073642` `#dc322f` `#8fa30a` `#b58900` `#268bd2` `#c41f6f` `#2aa198` `#e6e0cb` `#00252f` `#e05319` `#667558` `#7e7960` `#83a8ad` `#886cc4` `#72b6b6` `#fff0c7`
### Termius Dark
- background `#141729`، foreground `#21b568`، cursor `#21b568`، selection `#21b56880`، terminalUI `#8D91A5`
- palette: `#343851` `#f24e50` `#008463` `#eca855` `#08639f` `#c13282` `#2091f6` `#e2e3e8` `#8d91a5` `#ff7375` `#3ed7be` `#fdc47d` `#6ba0c3` `#ff7dc5` `#44a7ff` `#ffffff`
### Termius Light
- background `#d5dde0`، foreground `#32364a`، cursor `#32364a`، selection `#32364a80`، terminalUI `#6C797E`
- palette: `#141729` `#f24e50` `#198c51` `#f8aa4b` `#004878` `#8f3c91` `#2091f6` `#eeeeee` `#3e4257` `#ff7375` `#21b568` `#fdc47d` `#1d6da2` `#ff7dc5` `#44a7ff` `#ffffff`
### Tokyo Day
- background `#e1e2e7`، foreground `#2f54a8`، cursor `#3760bf`، selection `#3760bf80`، terminalUI `#757885`
- palette: `#f4f4fb` `#f52a65` `#506d31` `#a07433` `#4782d4` `#9854f1` `#004b65` `#465484` `#bfc2d0` `#ff6692` `#819966` `#9f8662` `#5898f0` `#cba4ff` `#00a6de` `#b6c4f9`
### Tokyo Night
- background `#1a1b26`، foreground `#cdd6ff`، cursor `#c0caf5`، selection `#c0caf580`، terminalUI `#6E769A`
- palette: `#373947` `#f7768e` `#92ba68` `#e8be80` `#5d91ff` `#a079e5` `#7dcfff` `#6d759a` `#414868` `#ff8da2` `#b8e785` `#ffd292` `#739fff` `#b288ff` `#b1e2ff` `#dbe2ff`
### Winter Day
- background `#ece3d1`، foreground `#1a2720`، cursor `#5c6370`، selection `#abb2bf80`، terminalUI `#887F6A`
- palette: `#685b3f` `#9c3b12` `#5a9f79` `#dca067` `#546f88` `#5d4864` `#2e8e9a` `#d1c6af` `#857554` `#b26848` `#7cb596` `#ffc48d` `#6d8fb0` `#d3b3dd` `#56b6c2` `#fff7e4`
### Winter Night
- background `#00192c`، foreground `#e4d5cc`، cursor `#f8cfa6`، selection `#e4d5cc80`، terminalUI `#869CB2`
- palette: `#1e2c37` `#933911` `#51876b` `#cc9867` `#3e5f7e` `#82658a` `#7cb298` `#f9edcc` `#35424c` `#d85751` `#7b9a8a` `#e7cf91` `#6098aa` `#b690e6` `#94d2b5` `#fff9ea`

## ۱۲) Layoutها (۴۵۸ نام یکتا، گروه‌بندی‌شده)
- **mtrl** (32): mtrl_alert_dialog, mtrl_alert_dialog_actions, mtrl_alert_dialog_title, mtrl_alert_select_dialog_item, mtrl_alert_select_dialog_multichoice, mtrl_alert_select_dialog_singlechoice, mtrl_auto_complete_simple_item, mtrl_calendar_day, mtrl_calendar_day_of_week, mtrl_calendar_days_of_week, mtrl_calendar_horizontal, mtrl_calendar_month, mtrl_calendar_month_labeled, mtrl_calendar_month_navigation, mtrl_calendar_months, mtrl_calendar_vertical, mtrl_calendar_year, mtrl_layout_snackbar, mtrl_layout_snackbar_include, mtrl_navigation_rail_item, mtrl_picker_actions, mtrl_picker_dialog, mtrl_picker_fullscreen, mtrl_picker_header_dialog, mtrl_picker_header_fullscreen, mtrl_picker_header_selection_text, mtrl_picker_header_title_text, mtrl_picker_header_toggle, mtrl_picker_text_input_date, mtrl_picker_text_input_date_range, mtrl_search_bar, mtrl_search_view
- **abc** (29): abc_action_bar_title_item, abc_action_bar_up_container, abc_action_menu_item_layout, abc_action_menu_layout, abc_action_mode_bar, abc_action_mode_close_item_material, abc_activity_chooser_view, abc_activity_chooser_view_list_item, abc_alert_dialog_button_bar_material, abc_alert_dialog_material, abc_alert_dialog_title_material, abc_cascading_menu_item_layout, abc_dialog_title_material, abc_expanded_menu_layout, abc_list_menu_item_checkbox, abc_list_menu_item_icon, abc_list_menu_item_layout, abc_list_menu_item_radio, abc_popup_menu_header_item_layout, abc_popup_menu_item_layout, abc_screen_content_include, abc_screen_simple, abc_screen_simple_overlay_action_mode, abc_screen_toolbar, abc_search_dropdown_item_icons_2line, abc_search_view, abc_select_dialog_material, abc_tooltip, abc_tooltip0
- **new** (16): new_chaining_hosts_edit_fragment, new_chaining_hosts_list_item, new_connection_flow_activity_layout, new_connection_flow_dialog, new_crypto_activity_layout, new_crypto_already_migrated_layout, new_crypto_before_proceed_layout, new_crypto_checking_setup, new_crypto_device_item_layout, new_crypto_done_fragment_layout, new_crypto_enter_password_fragment_layout, new_crypto_forgot_password_fragment_layout, new_crypto_landing_fragment_layout, new_crypto_member_item_layout, new_crypto_migration_notification_layout, new_hosts_recycler_item
- **preference** (16): preference, preference_category, preference_category_material, preference_dialog_edittext, preference_dropdown, preference_dropdown_material, preference_information, preference_information_material, preference_list_fragment, preference_material, preference_recyclerview, preference_widget_checkbox, preference_widget_seekbar, preference_widget_seekbar_material, preference_widget_switch, preference_widget_switch_compat
- **design** (15): design_bottom_navigation_item, design_bottom_sheet_dialog, design_layout_snackbar, design_layout_snackbar_include, design_layout_tab_icon, design_layout_tab_text, design_menu_item_action_area, design_navigation_item, design_navigation_item_header, design_navigation_item_separator, design_navigation_item_subheader, design_navigation_menu, design_navigation_menu_item, design_text_input_end_icon, design_text_input_start_icon
- **notification** (15): notification_action, notification_action_tombstone, notification_media_action, notification_media_cancel_action, notification_template_big_media, notification_template_big_media_custom, notification_template_big_media_narrow, notification_template_big_media_narrow_custom, notification_template_custom_big, notification_template_icon_group, notification_template_lines_media, notification_template_media, notification_template_media_custom, notification_template_part_chronometer, notification_template_part_time
- **material** (14): material_chip_input_combo, material_clock_display, material_clock_display_divider, material_clock_period_toggle, material_clock_period_toggle_land, material_clockface_textview, material_clockface_view, material_radial_view_group, material_textinput_timepicker, material_time_chip, material_time_input, material_timepicker, material_timepicker_dialog, material_timepicker_textinput_display
- **port** (11): port_forwarding_create_rule, port_forwarding_data_local_rule, port_forwarding_data_remote_rule, port_forwarding_dynamic_intermediate_host, port_forwarding_label, port_forwarding_local_destination_host, port_forwarding_local_intermediate_host, port_forwarding_local_port_dynamic_rule, port_forwarding_remote_destination_host, port_forwarding_remote_host, port_forwarding_type_selector
- **exo** (10): exo_legacy_player_control_view, exo_list_divider, exo_player_control_ffwd_button, exo_player_control_rewind_button, exo_player_control_view, exo_player_view, exo_styled_settings_list, exo_styled_settings_list_item, exo_styled_sub_settings_list_item, exo_track_selection_dialog
- **back** (8): back_up_and_sync_desktop_promo_screen, back_up_and_sync_devices_screen, back_up_and_sync_progress_screen, back_up_and_sync_promo_screen, back_up_and_sync_secure_sync_item_holder, back_up_and_sync_secure_sync_setup_screen, back_up_and_sync_secure_sync_setup_sections, back_up_and_sync_secure_vault_screen
- **select** (8): select_dialog_item_material, select_dialog_multichoice_material, select_dialog_singlechoice_material, select_identity_for_connection_flow, select_one_time_code_connection_flow, select_ssh_id_hardware_key_for_connection_flow, select_ssh_id_key_for_connection_flow, select_ssh_key_for_connection_flow
- **setup** (8): setup_team_vault_credentials_mode_screen, setup_team_vault_entities_to_share_screen, setup_team_vault_internal_error_screen, setup_team_vault_invite_colleague_component, setup_team_vault_invite_colleagues_screen, setup_team_vault_network_error_screen, setup_team_vault_onboarding_screen, setup_team_vault_success_screen
- **snippet** (8): snippet_edit, snippet_editor_item_layout, snippet_holder_recycler_item, snippet_packages_editor_layout, snippet_packages_selector_layout, snippet_variable_error_connection_flow, snippet_variable_recycler_holder, snippet_variable_setup
- **team** (8): team_online_widget, team_presence_invite_colleagues_screen, team_presence_invite_team_member_view_holder, team_presence_invites_sent_screen, team_presence_screen, team_presence_setup_team_vault_promotion_screen, team_presence_team_member_view_holder, team_presence_team_owner_view_holder
- **public** (7): public_key_list_divider, public_key_list_footer, public_key_list_header, public_key_list_user_device, public_key_list_user_divider, public_key_list_user_footer, public_key_list_user_header
- **quick** (6): quick_import_container, quick_import_desktop_promo_screen, quick_import_instruction_holder, quick_import_main_screen, quick_import_option_container_holder, quick_import_option_screen
- **set** (6): set_params_for_mosh_connection_flow, set_passphrase_for_connection_flow, set_password_for_connection_flow, set_port_number_for_ssh, set_port_number_for_telnet, set_username_for_connection_flow
- **sign** (6): sign_in_chooser_screen, sign_in_enter_email_screen, sign_in_enter_password_screen, sign_up_chooser_screen, sign_up_enter_email_screen, sign_up_enter_password_screen
- **ssh** (6): ssh_id_hardware_key_connection_flow_recycler_item, ssh_id_key_connection_flow_recycler_item, ssh_id_retry_key_header_item, ssh_key_attached_host_item, ssh_private_key_paste_layout, ssh_terminal_main_content
- **action** (5): action_bar_for_account_screen, action_bar_with_about_vault_button, action_bar_with_back_button, action_bar_with_back_button_centered_when_large, action_bar_with_icon_and_back_button
- **create** (5): create_identity, create_new_vault_item, create_package_recycler_item, create_shortcuts_dialog_fullscreen, create_snippet_variable_bottom_container
- **floating** (5): floating_popup_close_overflow_button, floating_popup_container, floating_popup_menu_button, floating_popup_open_overflow_button, floating_popup_overflow_list_item
- **m3** (5): m3_alert_dialog, m3_alert_dialog_actions, m3_alert_dialog_title, m3_auto_complete_simple_item, m3_side_sheet_dialog
- **rate** (5): rate_us_ask_leave_review_bottom_sheet_dialog, rate_us_bottom_sheet_dialog, rate_us_feedback_bottom_sheet_dialog, rate_us_item, rate_us_thanks_for_feedback_bottom_sheet
- **fragment** (4): fragment_business_vaults_promo, fragment_business_vaults_request_info, fragment_licenses, fragment_multikey_promotion
- **generate** (4): generate_biometric_ssh_key, generate_ssh_key_item_layout, generate_ssh_key_layout, generate_web_authn_key_screen
- **master** (4): master_password_enter_email_screen, master_password_enter_password_screen, master_password_nav_activity, master_password_unlock_fragment_layout
- **reset** (4): reset_master_password_instructions_sent_screen, reset_master_password_screen, reset_password_instructions_sent_screen, reset_password_screen
- **tag** (4): tag_chip_item_layout, tag_list_item, tag_recycler_item, tag_token
- **active** (3): active_device_item_holder, active_devices_fetching_state_item_holder, active_devices_header_item_holder
- **activity** (3): activity_onboarding, activity_require_two_factor_auth, activity_update_info
- **add** (3): add_attached_host_item, add_ssh_certificate_actions_popup, add_ssh_key_actions_popup
- **charset** (3): charset_editor_item_layout, charset_list_item, charset_manager_screen_layout
- **color** (3): color_scheme_choose_dialog, color_scheme_dialog_item, color_scheme_editor_item_layout
- **connection** (3): connection_flow_select_connection_type, connection_logs_for_connection_flow, connection_progress_prototype_layout
- **edit** (3): edit_biometric_ssh_key, edit_proxy_screen, edit_ssh_key
- **free** (3): free_open_ai_promotion_screen, free_trial_congratulation_after_sign_up_activity, free_trial_congratulation_after_sign_up_screen
- **two** (3): two_factor_auth_enter_phone_number, two_factor_provider_recycler_holder, two_factor_verify_code_screen
- **vault** (3): vault_selector_bottom_sheet, vault_selector_item, vault_selector_view
- **about** (2): about_termius_encryption_item_holder, about_termius_encryption_screen
- **base** (2): base_fragment_with_bg, base_scroll_fragment_with_bg
- **browser** (2): browser_actions_context_menu_page, browser_actions_context_menu_row
- **change** (2): change_email, change_password
- **config** (2): config_editor_base_fragment, config_port_editor_layout
- **confirm** (2): confirm_access_pop_up, confirm_logout_screen
- **custom** (2): custom_dialog, custom_tooltip_popup_layout
- **enabled** (2): enabled_open_ai_and_got_trial_screen, enabled_open_ai_screen
- **enterprise** (2): enterprise_single_sign_on_enter_email_screen, enterprise_sso_web_view
- **export** (2): export_key_dialog, export_ssh_key_layout
- **ime** (2): ime_base_split_test_activity, ime_secondary_split_test_activity
- **key** (2): key_recycler_item, key_type_simple_list_item
- **keyboard** (2): keyboard_cover_grid, keyboard_interactive_request_for_connection_flow
- **multikey** (2): multikey_editor, multikey_recycler_item
- **navigation** (2): navigation_router_activity, navigation_snippet_packages_activity
- **parent** (2): parent_group_item_layout, parent_nav_header
- **password** (2): password_strength_section, password_strength_section_compact
- **pf** (2): pf_conflicts_screen, pf_rules_recycler_item
- **pin** (2): pin_code_fragment_layout, pin_screen_activity
- **right** (2): right_chevron_badge_settings_widget, right_chevron_settings_widget
- **settings** (2): settings_account_item, settings_team_online
- **shortcuts** (2): shortcuts_fragment, shortcuts_group
- **simple** (2): simple_connection_progress, simple_list_item
- **terminal** (2): terminal_fragment, terminal_key_group_layout
- **terminals** (2): terminals_recycler_item, terminals_recycler_layout
- **termius** (2): termius_is_under_attack_fragment_layout, termius_progress_dialog
- **totp** (2): totp_2fa_copy_code_layout, totp_2fa_enter_code_layout
- **unlock** (2): unlock_biometric_key_for_connection_flow, unlock_verification_by_email_screen
- **access** (1): access_confirmation_notification_layout
- **account** (1): account_context_popup_menu
- **activate** (1): activate_snippets_popup_layout
- **additional** (1): additional_key_group
- **agent** (1): agent_forwarding_editor_item_layout
- **ai** (1): ai_assistant_popup_layout
- **already** (1): already_have_an_account_screen
- **app** (1): app_toolbar
- **approve** (1): approve_host_fingerprint
- **auth** (1): auth_banner_for_connection_flow
- **backspace** (1): backspace_type_editor_item_layout
- **bell** (1): bell_settings_dialog
- **certificate** (1): certificate_paste_layout
- **chaining** (1): chaining_hosts_editor_item_layout
- **changelog** (1): changelog_notification_layout
- **choose** (1): choose_2fa_provider_layout
- **close** (1): close_snippet_run_dialog_layout
- **command** (1): command_history_item
- **completion** (1): completion_popup_layout
- **configure** (1): configure_two_factor_auth_layout
- **conflict** (1): conflict_info_item_view
- **copy** (1): copy_move_entity_conflict_view
- **credentials** (1): credentials_kind_bottom_sheet
- **cropped** (1): cropped_circle_gradient
- **debug** (1): debug_panel_fragment_layout
- **dialog** (1): dialog_edit_text_preference
- **discord** (1): discord_link_settings_widget
- **divider** (1): divider
- **dont** (1): dont_have_an_account_screen
- **drawer** (1): drawer_main
- **env** (1): env_variables_editor_layout
- **environment** (1): environment_variable_list_item
- **expand** (1): expand_button
- **external** (1): external_link_settings_widget
- **fingerprint** (1): fingerprint_dialog_layout
- **gesture** (1): gesture_player_layout
- **grid** (1): grid_view_layout
- **header** (1): header
- **headerspiner** (1): headerspiner
- **helpdesk** (1): helpdesk_fragment
- **host** (1): host_alias_editor_item_layout
- **hostname** (1): hostname_editor_item_layout
- **hosts** (1): hosts_actions_popup
- **identity** (1): identity_editor_item_layout
- **image** (1): image_frame
- **install** (1): install_authy_layout
- **keep** (1): keep_biometric_keys_after_logout
- **keychain** (1): keychain_actions_popup
- **keys** (1): keys_scroll_view
- **known** (1): known_host_info_fragment
- **layout** (1): layout_update_bottom_sheet
- **local** (1): local_config_editor_fragment
- **login** (1): login_activity_layout
- **logout** (1): logout_confirmation_screen
- **material3** (1): material3_switch_widget_preference
- **menu** (1): menu_counter
- **merge** (1): merge_swivel_check
- **more** (1): more_keyboard_textview
- **mosh** (1): mosh_editor_item_layout
- **narrow** (1): narrow_cropped_circle_gradient
- **no** (1): no_serial_cable_stub_layout
- **notifications** (1): notifications_fragment_layout
- **offline** (1): offline_error_fragment_layout
- **onboarding** (1): onboarding_dark_fragment_feature_item
- **oops** (1): oops_error_fragment_layout
- **ordinary** (1): ordinary_conflicts_screen
- **package** (1): package_recycler_item
- **path** (1): path_view
- **pattern** (1): pattern_lock_screen
- **popup** (1): popup_additional_grid_view
- **prepare** (1): prepare_public_key_export_dialog
- **price** (1): price_plan_fragment
- **processing** (1): processing_screen
- **product** (1): product_board_layout
- **proxy** (1): proxy_editor_item_layout
- **require** (1): require_two_factor_auth_password_layout
- **rooted** (1): rooted_notification_layout
- **saving** (1): saving_message_item
- **sentry** (1): sentry_dialog_user_feedback
- **serial** (1): serial_connect_parameters
- **sftp** (1): sftp_host_picker
- **share** (1): share_ssh_key_actions_popup
- **sharing** (1): sharing_mode_selector_view
- **snackbar** (1): snackbar_vault_success_move
- **snippets** (1): snippets_header
- **splash** (1): splash_screen_view
- **start** (1): start_account
- **support** (1): support_simple_spinner_dropdown_item
- **swipable** (1): swipable_recycler_fragment
- **tags** (1): tags_editor_item_layout
- **themes** (1): themes_title
- **timed** (1): timed_lock_fragment_layout
- **tip** (1): tip_package_creation_recycler_item
- **update** (1): update_info_fragment
- **vaults** (1): vaults_bottom_sheet_top_layout
- **view** (1): view_pager_indicator
- **web** (1): web_authn_key_for_connection_flow
- **yubikey** (1): yubikey_recyclerview_item

## ۱۳) موارد غیرقابل تعیین از این فایل
- اندازهٔ دقیق DEXها و APK اصلی (فایل، خروجی دیکامپایل است نه APK)؛ امضای برنامه و اینکه ماد دقیقاً چه چیزی را تغییر داده.
- منطق دقیق متدهای مبهم‌شده (نام متد/فیلد داخلی) و الگوریتم‌های داخل کتابخانهٔ بومی libtermius/libssh2 (فقط رابط JNI دیده می‌شود).
- نسخهٔ دقیق کتابخانه‌هایی که فایل version ندارند (Retrofit/OkHttp/Coil/Sentry/Split/Mixpanel/Moxy) و فریم‌ورک DI.
- رفتار زمان اجرا (انیمیشن دقیق، ترتیب فوکوس، لبه‌های ژست‌ها) بدون اجرای برنامه روی گوشی قابل تأیید نیست.
- متن کامل رشته‌ها در این گزارش نیامده (فقط دسته‌بندی و عنوان‌های کوتاه عملکردی)؛ برای بازسازی باید متن‌های MDAuto از نو نوشته شوند.
