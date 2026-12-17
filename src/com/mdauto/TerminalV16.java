package com.mdauto;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * MDAuto v16 on-device "text to command" conversion (own code).
 *
 * This is deliberately NOT a cloud AI service and makes no network
 * calls: it is a deterministic rule/template engine that understands
 * common Persian and English terminal requests and produces an
 * editable shell command for the local Termux-style session (or an
 * SSH session, where apt/systemctl variants are chosen when the
 * request mentions Ubuntu/Debian/systemd). The result is only ever
 * inserted into the terminal for review; it is never auto-run by
 * the converter itself.
 */
public final class TerminalV16 {
    private TerminalV16() {}

    private static boolean has(String s, String... needles) {
        for (String n : needles) if (s.contains(n)) return true;
        return false;
    }

    private static String faDigits(String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '۰' && c <= '۹') out.append((char) ('0' + c - '۰'));
            else if (c >= '٠' && c <= '٩') out.append((char) ('0' + c - '٠'));
            else out.append(c);
        }
        return out.toString();
    }

    /** Shell-quote a value when it contains anything unsafe. */
    static String q(String v) {
        if (v == null || v.isEmpty()) return "''";
        if (v.matches("[A-Za-z0-9_@%+=:,./~\\-]+")) return v;
        return "'" + v.replace("'", "'\\''") + "'";
    }

    private static String firstMatch(String s, String regex) {
        Matcher m = Pattern.compile(regex).matcher(s);
        return m.find() ? m.group(1) : null;
    }

    /** A name introduced by named/called/به نام/اسمش or in quotes. */
    private static String named(String raw, String s) {
        String quoted = firstMatch(raw, "[\"'«]([^\"'»]{1,80})[\"'»]");
        if (quoted != null && !quoted.trim().isEmpty())
            return quoted.trim();
        String n = firstMatch(s,
                "(?:named|called|name it|به نام|اسمش|نامش)\\s+([\\p{L}0-9_.-]+)");
        if (n != null) return n;
        return null;
    }

    /** First path-looking token (/..., ~/..., ./..., name.ext). */
    private static String path(String raw) {
        String p = firstMatch(raw, "(?<![\\w])(~?/[\\w./\\-~]+)");
        if (p != null) return p;
        p = firstMatch(raw, "(?<![\\w])(\\./[\\w./\\-]+)");
        if (p != null) return p;
        p = firstMatch(raw,
                "(?<![\\w])([\\w\\-]+\\.(?:txt|log|py|sh|json|zip|tar|gz|md|apk|jpg|png|pdf|csv|db|conf|cfg|xml|html))(?![\\w])");
        return p;
    }

    private static String number(String s) {
        return firstMatch(s, "(\\d+)");
    }

    private static String host(String raw, String s) {
        String ip = firstMatch(raw,
                "((?:\\d{1,3}\\.){3}\\d{1,3})");
        if (ip != null) return ip;
        String domain = firstMatch(s,
                "([a-z0-9\\-]+\\.(?:com|net|org|io|ir|dev|app|me|info|xyz|co))");
        return domain;
    }

    private static String after(String s, String... markers) {
        for (String marker : markers) {
            int i = s.indexOf(marker);
            if (i >= 0) {
                String rest = s.substring(i + marker.length()).trim();
                rest = rest.replaceAll("^(for|the|a|an|را|رو|به|از)\\s+", "");
                if (!rest.isEmpty()) return rest;
            }
        }
        return null;
    }

    private static String firstWord(String v) {
        if (v == null) return null;
        String[] parts = v.trim().split("\\s+");
        return parts.length == 0 ? null : parts[0]
                .replaceAll("[^\\p{L}0-9_@.\\-]", "");
    }

    private static boolean isKnownCommand(String s) {
        String first = firstWord(s);
        if (first == null) return false;
        String[] cmds = {"ls", "cd", "pwd", "cat", "grep", "find", "df",
                "du", "free", "top", "htop", "ps", "kill", "pkill", "ping",
                "curl", "wget", "ssh", "scp", "git", "python", "python3",
                "pip", "pkg", "apt", "apt-get", "mkdir", "touch", "rm",
                "cp", "mv", "nano", "vim", "vi", "tail", "head", "echo",
                "chmod", "chown", "tar", "zip", "unzip", "ss", "netstat",
                "ip", "ifconfig", "date", "uptime", "whoami", "hostname",
                "uname", "history", "clear", "exit", "watch", "systemctl",
                "docker", "nc", "nslookup", "dig", "env", "printenv",
                "wc", "sort", "awk", "sed", "xargs", "du", "mount",
                "termux-info", "proot-distro"};
        for (String c : cmds) if (c.equals(first)) return true;
        return false;
    }

    /**
     * Convert a Persian/English request into one editable shell
     * command. Never returns null; unknown requests fall back to a
     * manual-page keyword search over the meaningful words.
     */
    public static String convert(String input) {
        if (input == null) return "";
        String raw = faDigits(input).trim();
        if (raw.isEmpty()) return "";
        String s = raw.toLowerCase(Locale.US)
                .replace('ي', 'ی').replace('ك', 'ک')
                .replaceAll("[؟?!.،,؛;]+$", "").trim();
        boolean fa = raw.matches(".*[\\u0600-\\u06FF].*");
        boolean ubuntu = has(s, "ubuntu", "debian", "apt", "اوبونتو",
                "دبیان", "systemd", "systemctl");
        boolean monitor = has(s, "monitor", "watch", "live", "continuously",
                "every", "مانیتور", "زنده", "مداوم", "هر چند", "نظارت");
        String interval = null;
        Matcher every = Pattern.compile(
                "(?:every|هر)\\s*(\\d+)\\s*(?:seconds?|sec|ثانیه)?")
                .matcher(s);
        if (every.find()) interval = every.group(1);
        String watch = "watch -n " + (interval != null ? interval : "2")
                + " ";
        String p = path(raw);
        String name = named(raw, s);
        String target = p != null ? p : name;
        String num = number(s);

        // Already a command: hand it back untouched for editing.
        // Natural-language markers ("find file named x") are not.
        if (!fa && isKnownCommand(s) && !has(s, " named ", " file ",
                " folder ", " process ", "show ", "list ", "monitor ",
                "create ", "delete ", "search ", "please"))
            return raw;

        // ---- disk / storage ----
        if (has(s, "largest file", "biggest file", "بزرگترین فایل",
                "بزرگ‌ترین فایل", "حجیم ترین فایل", "حجیم‌ترین فایل"))
            return "du -ah " + q(p != null ? p : ".")
                    + " 2>/dev/null | sort -rh | head -n 20";
        if (has(s, "folder size", "directory size", "size of folder",
                "size of directory", "حجم پوشه", "اندازه پوشه",
                "حجم دایرکتوری", "حجم این پوشه"))
            return "du -sh " + q(p != null ? p : ".");
        if (has(s, "disk", "storage space", "free space", "دیسک",
                "فضای خالی", "فضای ذخیره", "حافظه داخلی", "فضا چقدر"))
            return monitor ? watch + "df -h" : "df -h";
        if (has(s, "mounted", "mount point", "mounts", "ماونت"))
            return "mount | column -t";

        // ---- memory / cpu / processes ----
        if (has(s, "memory", "ram", "حافظه رم", "رم چقدر", "مصرف رم",
                "حافظه چقدر"))
            return monitor ? watch + "free -h" : "free -h";
        if (has(s, "cpu", "processor", "پردازنده", "سی پی یو",
                "مصرف پردازنده"))
            return "top";
        if (has(s, "kill", "terminate process", "بکش", "متوقف کن پردازش",
                "پردازش را ببند", "پروسس را ببند")) {
            String proc = name != null ? name
                    : firstWord(after(s, "kill process ", "kill ",
                            "terminate process ", "terminate "));
            if (proc != null && proc.matches("\\d+"))
                return "kill " + proc;
            return "pkill -f " + q(proc != null ? proc : "process-name");
        }
        if (has(s, "process", "processes", "پردازش", "پروسس",
                "برنامه های در حال اجرا", "برنامه‌های در حال اجرا")) {
            String proc = name != null ? name
                    : firstWord(after(s, "process ", "پردازش "));
            if (proc != null && !has(proc, "list", "show", "ها", "را"))
                return "pgrep -af " + q(proc);
            return monitor ? watch + "ps aux --sort=-%mem | head -n 20"
                    : "ps aux";
        }
        if (has(s, "uptime", "how long", "چند وقته روشن", "زمان روشن بودن"))
            return "uptime";
        if (has(s, "battery", "باتری"))
            return "termux-battery-status 2>/dev/null || dumpsys battery";
        if (has(s, "temperature", "دما"))
            return "cat /sys/class/thermal/thermal_zone0/temp";

        // ---- files: list / navigate ----
        if (has(s, "current directory", "current folder", "where am i",
                "مسیر فعلی", "پوشه فعلی", "کجا هستم", "دایرکتوری فعلی"))
            return "pwd";
        if (has(s, "go home", "home directory", "برو خانه", "پوشه خانه",
                "برگرد خانه"))
            return "cd ~";
        if (has(s, "go up", "parent folder", "parent directory",
                "پوشه بالاتر", "یک پوشه بالا", "برگرد عقب"))
            return "cd ..";
        if (has(s, "go to", "change directory", "enter folder",
                "برو به پوشه", "وارد پوشه", "برو توی", "cd ")) {
            String dest = p != null ? p
                    : firstWord(after(s, "go to ", "برو به ", "وارد "));
            return "cd " + q(dest != null ? dest : "~");
        }
        if (has(s, "tree", "درختی", "ساختار پوشه"))
            return "find " + q(p != null ? p : ".")
                    + " -maxdepth 2 -print | sort";
        if (has(s, "hidden file", "فایل مخفی", "فایل‌های مخفی",
                "فایل های مخفی"))
            return "ls -la " + q(p != null ? p : ".");
        if (has(s, "sort by size", "sorted by size", "مرتب بر اساس حجم",
                "به ترتیب حجم"))
            return "ls -lahS " + q(p != null ? p : ".");
        if (has(s, "newest", "recent file", "sort by time",
                "جدیدترین فایل", "مرتب بر اساس زمان", "آخرین فایل"))
            return "ls -laht " + q(p != null ? p : ".")
                    + " | head -n 30";
        if (has(s, "list file", "show file", "files in", "list folder",
                "show folder", "فایل ها را نشان", "فایل‌ها را نشان",
                "لیست فایل", "محتوای پوشه", "فایل ها چیه", "فایل‌ها چیه",
                "نشان بده فایل", "نمایش فایل ها", "نمایش فایل‌ها"))
            return "ls -la " + q(p != null ? p : ".");
        if (has(s, "count file", "how many file", "تعداد فایل"))
            return "find " + q(p != null ? p : ".")
                    + " -maxdepth 1 -type f | wc -l";

        // ---- files: create / delete / copy / move / edit ----
        if (has(s, "create folder", "make folder", "new folder",
                "create directory", "make directory", "پوشه بساز",
                "پوشه جدید", "دایرکتوری بساز", "ساختن پوشه")) {
            String dir = target != null ? target
                    : firstWord(after(s, "folder ", "directory ",
                            "پوشه "));
            return "mkdir -p " + q(dir != null ? dir : "new-folder");
        }
        if (has(s, "create file", "new file", "make file", "فایل بساز",
                "فایل جدید", "ساختن فایل")) {
            String file = target != null ? target
                    : firstWord(after(s, "file ", "فایل "));
            return "touch " + q(file != null ? file : "new-file.txt");
        }
        if (has(s, "delete folder", "remove folder", "delete directory",
                "پوشه را حذف", "حذف پوشه", "پاک کردن پوشه"))
            return "rm -rf " + q(target != null ? target : "folder-name");
        if (has(s, "delete", "remove file", "حذف کن", "پاک کن",
                "حذف فایل", "پاک کردن فایل"))
            return "rm -i " + q(target != null ? target : "file-name");
        if (has(s, "copy", "کپی کن", "کپی بگیر")) {
            String dest = firstWord(after(s, " to ", " به "));
            return "cp -r " + q(target != null ? target : "source")
                    + " " + q(dest != null ? dest : "destination");
        }
        if (has(s, "rename", "move file", "move folder", "تغییر نام",
                "انتقال بده", "جابه جا", "جابجا")) {
            String dest = name != null ? name
                    : firstWord(after(s, " to ", " به "));
            return "mv -i " + q(p != null ? p : "source")
                    + " " + q(dest != null ? dest : "destination");
        }
        if (has(s, "follow log", "tail log", "watch log", "لاگ زنده",
                "دنبال کردن لاگ", "نمایش زنده لاگ"))
            return "tail -f " + q(target != null ? target : "app.log");
        if (has(s, "edit file", "open editor", "ویرایش فایل",
                "باز کن فایل را برای ویرایش"))
            return "nano " + q(target != null ? target : "file.txt");
        if (has(s, "last lines", "خط های آخر", "خط‌های آخر", "آخر فایل"))
            return "tail -n " + (num != null ? num : "50") + " "
                    + q(target != null ? target : "file.txt");
        if (has(s, "first lines", "خط های اول", "خط‌های اول",
                "اول فایل"))
            return "head -n " + (num != null ? num : "50") + " "
                    + q(target != null ? target : "file.txt");
        if (has(s, "show content", "read file", "cat file",
                "محتوای فایل", "خواندن فایل", "بخوان فایل"))
            return "cat " + q(target != null ? target : "file.txt");
        if (has(s, "count lines", "how many lines", "تعداد خط",
                "چند خط"))
            return "wc -l " + q(target != null ? target : "file.txt");
        if (has(s, "executable", "permission", "chmod", "اجرا شونده",
                "دسترسی اجرا", "مجوز اجرا"))
            return "chmod +x " + q(target != null ? target : "script.sh");

        // ---- search ----
        if (has(s, "search text", "find text", "grep", "search in file",
                "جستجوی متن", "متن را پیدا", "داخل فایل بگرد",
                "جستجو در فایل")) {
            String term = name != null ? name
                    : after(s, "search for ", "find text ", "جستجوی ",
                            "پیدا کن ");
            if (term != null) term = term.replaceAll("^متن\\s+", "")
                    .replaceAll("\\s+(را|در فایل.*)$", "");
            return "grep -rn " + q(term != null ? term.trim() : "text")
                    + " " + q(p != null ? p : ".");
        }
        if (has(s, "find file", "search file", "locate file",
                "فایل را پیدا", "پیدا کردن فایل", "جستجوی فایل",
                "دنبال فایل")) {
            String term = name != null ? name
                    : firstWord(after(s, "named ", "file ", "فایل "));
            return "find . -iname " + q("*" + (term != null ? term : "name")
                    + "*") + " 2>/dev/null";
        }
        if (has(s, "search", "جستجو", "بگرد", "پیدا کن")) {
            String term = name != null ? name
                    : after(s, "search for ", "search ", "جستجو کن ",
                            "جستجوی ", "پیدا کن ");
            if (term != null) term = term.replaceAll("\\s+را.*$", "").trim();
            return "grep -rn " + q(term != null && !term.isEmpty()
                    ? term : "text") + " .";
        }

        // ---- packages / python ----
        if (has(s, "update package", "upgrade package", "update system",
                "به روز رسانی", "به‌روزرسانی", "آپدیت کن", "اپدیت کن"))
            return ubuntu ? "sudo apt update && sudo apt upgrade -y"
                    : "pkg update && pkg upgrade -y";
        if (has(s, "install", "نصب کن", "نصبش کن", "نصب")) {
            String pkg = firstWord(after(s, "install ", "نصب کن ",
                    "نصب "));
            if (pkg != null) pkg = pkg.replaceAll("^(the|a|را|رو)$", "");
            if (pkg == null || pkg.isEmpty() || has(pkg, "کن", "را"))
                pkg = name;
            if (has(s, "python", "پایتون")) pkg = "python";
            if (has(s, "pip package", "pip install"))
                return "pip install " + q(pkg != null ? pkg : "package");
            return ubuntu ? "sudo apt update && sudo apt install -y "
                    + q(pkg != null ? pkg : "package-name")
                    : "pkg install -y "
                    + q(pkg != null ? pkg : "package-name");
        }
        if (has(s, "python version", "نسخه پایتون"))
            return "python --version";
        if (has(s, "run python", "execute python", "اجرای پایتون",
                "فایل پایتون را اجرا"))
            return "python " + q(p != null ? p : "script.py");
        if (has(s, "pip list", "لیست پکیج های پایتون",
                "لیست پکیج‌های پایتون"))
            return "pip list";

        // ---- network ----
        if (has(s, "public ip", "external ip", "آی پی عمومی",
                "ای پی عمومی", "ip عمومی"))
            return "curl -s https://ifconfig.me; echo";
        if (has(s, "ip address", "my ip", "show ip", "آی پی من",
                "ای پی من", "آدرس آی پی", "آدرس ip", "آی‌پی"))
            return "ip -brief address";
        if (has(s, "ping", "پینگ")) {
            String h = host(raw, s);
            return "ping -c 4 " + (h != null ? h : "8.8.8.8");
        }
        if (has(s, "dns", "nslookup", "دامنه را بررسی")) {
            String h = host(raw, s);
            return "nslookup " + (h != null ? h : "example.com");
        }
        if (has(s, "listening port", "open ports", "ports",
                "پورت های باز", "پورت‌های باز", "پورت ها", "پورت‌ها"))
            return "ss -tulpn 2>/dev/null || netstat -tulpn";
        if (has(s, "check port", "port open", "پورت باز است",
                "بررسی پورت")) {
            String h = host(raw, s);
            return "nc -vz " + (h != null ? h : "127.0.0.1") + " "
                    + (num != null ? num : "22");
        }
        if (has(s, "download", "دانلود کن", "دانلود")) {
            String url = firstMatch(raw, "(https?://\\S+)");
            return "curl -LO " + q(url != null ? url
                    : "https://example.com/file.zip");
        }
        if (has(s, "speed test", "internet speed", "سرعت اینترنت"))
            return "curl -o /dev/null -s -w 'download: %{speed_download} bytes/sec\\n' https://speed.cloudflare.com/__down?bytes=10000000";
        if (has(s, "wifi", "وای فای", "وای‌فای", "شبکه"))
            return "ip route; ip -brief address";
        if (has(s, "ssh", "اس اس اچ", "اتصال ssh")) {
            String userHost = firstMatch(s, "([a-z0-9._\\-]+@[a-z0-9.\\-]+)");
            String h = host(raw, s);
            return "ssh " + (userHost != null ? userHost
                    : "user@" + (h != null ? h : "host"));
        }

        // ---- archives ----
        if (has(s, "unzip", "extract zip", "از حالت فشرده",
                "استخراج کن", "آنزیپ"))
            return "unzip " + q(target != null ? target : "archive.zip");
        if (has(s, "extract tar", "untar", "استخراج تار"))
            return "tar -xvf " + q(target != null ? target : "archive.tar.gz");
        if (has(s, "compress", "zip folder", "zip file", "فشرده کن",
                "زیپ کن"))
            return "zip -r archive.zip "
                    + q(target != null ? target : ".");

        // ---- git / docker / services ----
        if (has(s, "git status", "وضعیت گیت")) return "git status";
        if (has(s, "git pull", "پول کن", "دریافت از گیت"))
            return "git pull";
        if (has(s, "git push", "پوش کن", "ارسال به گیت"))
            return "git push";
        if (has(s, "git log", "تاریخچه گیت", "لاگ گیت"))
            return "git log --oneline -n 20";
        if (has(s, "git clone", "کلون کن")) {
            String url = firstMatch(raw, "(https?://\\S+|git@\\S+)");
            return "git clone " + q(url != null ? url
                    : "https://github.com/user/repo.git");
        }
        if (has(s, "commit", "کامیت")) {
            String msg = name != null ? name : "update";
            return "git add -A && git commit -m " + q(msg);
        }
        if (has(s, "docker container", "docker ps", "کانتینر"))
            return "docker ps -a";
        if (has(s, "docker image", "ایمیج داکر")) return "docker images";
        if (has(s, "restart service", "ری استارت سرویس",
                "راه اندازی مجدد سرویس", "راه‌اندازی مجدد سرویس")) {
            String svc = firstWord(after(s, "service ", "سرویس "));
            return "sudo systemctl restart "
                    + q(svc != null ? svc : "service-name");
        }
        if (has(s, "service status", "وضعیت سرویس")) {
            String svc = firstWord(after(s, "service ", "سرویس "));
            return "systemctl status "
                    + q(svc != null ? svc : "service-name")
                    + " --no-pager";
        }

        // ---- system info / misc ----
        if (has(s, "date and time", "what time", "current time",
                "تاریخ و ساعت", "ساعت چنده", "ساعت چند", "تاریخ امروز"))
            return "date";
        if (has(s, "calendar", "تقویم")) return "cal";
        if (has(s, "who am i", "whoami", "من کی هستم", "نام کاربری"))
            return "whoami";
        if (has(s, "hostname", "نام دستگاه", "نام هاست"))
            return "hostname";
        if (has(s, "os version", "kernel", "system info",
                "نسخه سیستم", "اطلاعات سیستم", "کرنل"))
            return "uname -a";
        if (has(s, "environment", "env variable", "متغیر محیطی",
                "متغیرهای محیطی"))
            return "printenv | sort";
        if (has(s, "command history", "history", "تاریخچه دستور",
                "دستورهای قبلی"))
            return "history | tail -n 50";
        if (has(s, "clear screen", "clear terminal", "پاک کردن صفحه",
                "صفحه را پاک", "تمیز کن صفحه"))
            return "clear";
        if (has(s, "exit terminal", "close terminal", "بستن ترمینال",
                "خروج از ترمینال"))
            return "exit";
        if (has(s, "help", "راهنما", "کمک")) {
            String topic = firstWord(after(s, "help ", "راهنمای ",
                    "کمک "));
            return topic != null ? "man " + q(topic) : "help";
        }
        if (has(s, "echo", "print text", "چاپ کن", "بنویس متن")) {
            String text = name != null ? name
                    : after(s, "echo ", "print ", "چاپ کن ", "بنویس ");
            return "echo " + q(text != null ? text.trim() : "hello");
        }

        // Greetings (سلام / hello / ...): echo them back. v16 fed
        // these to apropos/man, which produced a broken-looking
        // command (and man is not even installed by default).
        if (has(s, "سلام", "درود", "صبح بخیر", "شب بخیر", "خداحافظ",
                "hello", "hi there", "hey", "good morning",
                "good night", "bye")
                && s.split("\\s+").length <= 4)
            return "echo " + q(raw);

        // Unknown request: a clear, editable shell comment instead
        // of a fabricated apropos/man command. Running it is
        // harmless; the user can rephrase, e.g. "monitor disk
        // usage" / "نمایش مصرف دیسک".
        return "# No command found for: " + raw.replace("\n", " ")
                + " — try describing it, e.g. 'monitor disk usage'";
    }
}
