#!/usr/bin/env python3
"""MDAuto v7 strings generator (own app, own wording/translations).

Parses the item catalogues already in the Java sources (Macro.java base
ids/labels/hints, V5.java and V6.java META tables, MainActivity.java
picker categories, Vars.java magic tokens) and appends a generated block
of string resources to every res/values*/strings.xml:

  item_<kind>_<id>_name / _desc / _param / _param2   (508 items)
  magic_<token>_name / _desc                        (Vars tokens)
  settings/help/sound/wallpaper/weekday/month/...   (EXTRA table below)

English (res/values), Persian (res/values-fa) and the two English
variants get the full set. Every other locale gets item names and
descriptions (dictionary-based own translations: a core glossary plus a
localised sentence frame; technical terms such as Wi-Fi, SMS, NFC stay
as-is, as they do in most phone UIs).

The pre-existing 202 keys in each file are preserved byte-for-byte; the
generated block lives between START/END markers and is replaced on
re-runs, so the script is idempotent. Nothing here is copied from any
other app: labels/hints come from MDAuto's own sources and every
description/translation below was written for MDAuto.

Usage: python3 tools/gen_strings_v7.py [--check]
"""
import os, re, sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "src/com/mdauto")
START = "<!-- MDAuto v7 generated strings START (tools/gen_strings_v7.py) -->"
END = "<!-- MDAuto v7 generated strings END -->"
KINDS = ["trigger", "action", "constraint"]


def read(name):
    with open(os.path.join(SRC, name), encoding="utf-8") as f:
        return f.read()


def unjava(s):
    return (s.replace('\\"', '"').replace("\\n", "\n")
             .replace("\\t", "\t").replace("\\\\", "\\"))


JSTR = r'"((?:[^"\\]|\\.)*)"'


def parse_items():
    """Return list of dicts: kind,id,en,fa,cat,hint1,hint2 (fa may be None)."""
    macro = read("Macro.java")
    items = {}

    def add(kind, iid):
        return items.setdefault((kind, iid),
                                dict(kind=kind, id=iid, en=None, fa=None,
                                     cat="other", hint1="", hint2=""))

    # --- base id lists in Macro.java ---
    for kind, name in [(0, "TRIGGERS"), (1, "ACTIONS"), (2, "CONSTRAINTS")]:
        m = re.search(name + r" = concat\(concat\(new String\[\]\{(.*?)\}, V5",
                      macro, re.S)
        for iid in re.findall(r'"([a-z0-9_]+)"', m.group(1)):
            add(kind, iid)

    # --- base English labels (switches in Macro.java) ---
    for kind, fn in [(0, "triggerLabel"), (1, "actionLabel"),
                     (2, "constraintLabel")]:
        seg = macro[macro.index("String " + fn):]
        seg = seg[:seg.index("\n    public static", 10)]
        for iid, label in re.findall(
                r'case "([a-z0-9_]+)": return ' + JSTR + ";", seg):
            if (kind, iid) in items:
                items[(kind, iid)]["en"] = unjava(label)

    # --- base config hints (Macro.java) ---
    def hint_switch(fn, kind, two):
        seg = macro[macro.index(fn):]
        nxt = seg.find("\n    public static", 10)
        if nxt > 0:
            seg = seg[:nxt]
        if two:
            pat = (r'((?:case "[a-z0-9_]+":\s*)+)return new String\[\]\{'
                   + JSTR + r",\s*" + JSTR + r"\};")
            for cases, h1, h2 in re.findall(pat, seg):
                for iid in re.findall(r'case "([a-z0-9_]+)"', cases):
                    if (kind, iid) in items:
                        items[(kind, iid)]["hint1"] = unjava(h1)
                        items[(kind, iid)]["hint2"] = unjava(h2)
        else:
            pat = r'((?:case "[a-z0-9_]+":\s*)+)return ' + JSTR + ";"
            for cases, h1 in re.findall(pat, seg):
                for iid in re.findall(r'case "([a-z0-9_]+)"', cases):
                    if (kind, iid) in items:
                        items[(kind, iid)]["hint1"] = unjava(h1)

    hint_switch("triggerParamHint", 0, False)
    hint_switch("actionParamHints", 1, True)
    hint_switch("constraintParamHint", 2, False)
    for it in items.values():  # switch defaults in Macro.java
        if not it["hint1"]:
            it["hint1"] = "No parameter needed"

    # --- V5 / V6 META tables (en + fa labels, category, hints) ---
    meta_pat = re.compile(
        r'\b([TAC])\(' + JSTR + "," + JSTR + "," + JSTR + "," + JSTR +
        "," + JSTR + r'(?:,' + JSTR + r')?\)')
    for fn in ["V5.java", "V6.java"]:
        for m in meta_pat.finditer(read(fn)):
            kind = {"T": 0, "A": 1, "C": 2}[m.group(1)]
            it = add(kind, m.group(2))
            it["en"] = unjava(m.group(3))
            it["fa"] = unjava(m.group(4))
            it["cat"] = m.group(5)
            it["hint1"] = unjava(m.group(6)) or "No parameter needed"
            it["hint2"] = unjava(m.group(7) or "")

    # --- picker categories for base items (MainActivity.categoryFor) ---
    main = read("MainActivity.java")
    seg = main[main.index("private int categoryFor"):]
    seg = seg[:seg.index("private void editActionDialog")]
    i0 = seg.index("if (kind == 0)")
    i2 = seg.index("if (kind == 2)")
    ia = seg.index("switch (k) {", i2)
    for kind, part in [(0, seg[i0:i2]), (2, seg[i2:ia]), (1, seg[ia:])]:
        for cases, cat in re.findall(
                r'((?:case "[a-z0-9_]+":\s*)+)return R\.string\.cat_([a-z_]+);',
                part):
            for iid in re.findall(r'case "([a-z0-9_]+)"', cases):
                if (kind, iid) in items and items[(kind, iid)]["cat"] == "other":
                    items[(kind, iid)]["cat"] = cat

    out = [items[k] for k in sorted(items, key=lambda k: (k[0], k[1]))]
    # keep catalogue order instead: triggers, actions, constraints as listed
    order = {}
    for kind, name in [(0, "TRIGGERS"), (1, "ACTIONS"), (2, "CONSTRAINTS")]:
        m = re.search(name + r" = concat\(concat\(new String\[\]\{(.*?)\}, V5",
                      macro, re.S)
        for n, iid in enumerate(re.findall(r'"([a-z0-9_]+)"', m.group(1))):
            order[(kind, iid)] = n
    for fn, base in [("V5.java", 1000), ("V6.java", 2000)]:
        s = read(fn)
        for kind, name in [(0, "TRIGGER_IDS"), (1, "ACTION_IDS"),
                           (2, "CONSTRAINT_IDS")]:
            m = re.search(name + r" = \{(.*?)\};", s, re.S)
            for n, iid in enumerate(re.findall(r'"([a-z0-9_]+)"', m.group(1))):
                order[(kind, iid)] = base + n
    out.sort(key=lambda it: (it["kind"], order.get((it["kind"], it["id"]), 9999)))
    for it in out:
        assert it["en"], ("missing English label", it)
    return out


def parse_magic_tokens():
    vars_java = read("Vars.java")
    m = re.search(r"MAGIC_TOKENS = \{(.*?)\};", vars_java, re.S)
    body = re.sub(r"//[^\n]*", "", m.group(1))
    return re.findall(r'"([a-z0-9_]+)"', body)


def existing_strings(locale_dir):
    path = os.path.join(ROOT, "res", locale_dir, "strings.xml")
    root = ET.parse(path).getroot()
    return {s.get("name"): (s.text or "") for s in root
            if s.tag == "string"}

# ================= Persian (fa) own glossary =================
# Word-level dictionary used for base-item names, config hints and magic
# tokens that have no hand-written Persian label in V5/V6. Technical
# loanwords (Wi-Fi, NFC, GPS, USB, VPN, HTTP, QR, MQTT) stay as-is.
FA_PHRASES = [
    ("do not disturb", "مزاحم نشوید"), ("battery saver", "ذخیره باتری"),
    ("home screen", "صفحه اصلی"), ("quick settings", "تنظیمات سریع"),
    ("no parameter needed", "پارامتر لازم نیست"),
    ("no parameter", "بدون پارامتر"), ("package name", "نام پکیج"),
    ("phone number", "شماره تلفن"), ("variable for", "متغیر برای"),
    ("variable name", "نام متغیر"), ("text contains", "متن شامل"),
    ("name contains", "نام شامل"), ("e.g.", "مثلاً"),
    ("empty = ", "خالی = "), ("empty", "خالی"),
    ("optional:", "اختیاری:"), ("optional", "اختیاری"),
    ("needs", "نیاز به"), ("default", "پیش‌فرض"),
    ("wi-fi", "وای‌فای"), ("home-screen", "صفحه اصلی"),
    ("quick-settings", "تنظیمات سریع"), ("long-press", "فشار طولانی"),
    ("auto-rotate", "چرخش خودکار"), ("auto-brightness", "روشنایی خودکار"),
    ("auto-sync", "همگام‌سازی خودکار"), ("silent-mode", "حالت بی‌صدا"),
    ("process-text", "پردازش متن"), ("run-command", "اجرای فرمان"),
]
FA_WORDS = dict(p.split("=", 1) for p in """
on=روشن off=خاموش set=تنظیم changed=تغییرکرد app=برنامه apps=برنامه‌ها
data=داده text=متن battery=باتری screen=صفحه notification=اعلان
notifications=اعلان‌ها mode=حالت connected=متصل disconnected=قطع
not=نه macro=ماکرو macros=ماکروها call=تماس file=فایل files=فایل‌ها
device=دستگاه button=دکمه received=دریافت‌شد location=مکان
volume=صدا time=زمان bluetooth=بلوتوث auto=خودکار variable=متغیر
variables=متغیرها enabled=فعال disabled=غیرفعال sms=پیامک
calendar=تقویم event=رویداد events=رویدادها tapped=لمس‌شد usb=USB
ringer=زنگ mobile=موبایل open=بازکردن send=ارسال clear=پاک‌کردن
setting=تنظیم settings=تنظیمات accessibility=دسترس‌پذیری wear=ساعت
overlay=لایه light=نور airplane=هواپیما theme=تم active=فعال
show=نمایش camera=دوربین enable=فعال‌کردن disable=غیرفعال‌کردن
block=بلوک log=گزارش check=بررسی assistant=دستیار roaming=رومینگ
matches=مطابقت trigger=تریگر day=روز headphones=هدفون headset=هدفون
installed=نصب‌شده dark=تیره rotate=چرخش torch=چراغ‌قوه
flashlight=چراغ‌قوه clipboard=کلیپ‌بورد message=پیام messages=پیام‌ها
activity=اکتیویتی brightness=روشنایی screenshot=اسکرین‌شات read=خواندن
next=بعدی else=وگرنه start=شروع loop=حلقه shortcut=میانبر image=تصویر
showing=درحال‌نمایش below=کمتراز above=بیشتراز proximity=مجاورت
minutes=دقیقه minute=دقیقه request=درخواست widget=ویجت tile=کاشی
orientation=جهت sensor=حسگر photo=عکس intent=اینتنت get=گرفتن
shell=شل element=عنصر action=اکشن actions=اکشن‌ها write=نوشتن
sound=صدا condition=شرط end=پایان scene=صحنه category=دسته
hide=پنهان‌کردن stopwatch=کرنومتر used=استفاده‌شده level=سطح
music=موسیقی value=مقدار values=مقادیر system=سیستم equals=برابر
pressed=فشرده‌شد cell=سلولی network=شبکه hotspot=هات‌اسپات
unlock=بازکردن‌قفل unlocked=بازشد keyboard=صفحه‌کلید drawer=کشو
shared=مشترک car=خودرو display=نمایش running=درحال‌اجرا
terminal=ترمینال charger=شارژر charging=درحال‌شارژ incoming=ورودی
outgoing=خروجی ended=پایان‌یافت launched=بازشد near=نزدیک far=دور
removed=حذف‌شد updated=به‌روزشد silent=بی‌صدا vibrate=لرزش
vibration=لرزش normal=عادی portrait=عمودی landscape=افقی
finished=تمام‌شد error=خطا missed=ازدست‌رفته temperature=دما
temp=دما url=نشانی python=پایتون seconds=ثانیه second=ثانیه
timeout=مهلت global=سراسری wallpaper=والپیپر audio=صدا add=افزودن
delete=حذف zip=زیپ unzip=اززیپ‌خارج‌کردن archive=آرشیو parse=تجزیه
path=مسیر math=ریاضی expression=عبارت random=تصادفی dialog=گفتگو
cancel=لغو skip=ردکردن voice=صدا sync=همگام‌سازی share=اشتراک‌گذاری
last=آخرین now=اکنون create=ساختن code=کد foreground=پیش‌زمینه
boot=راه‌اندازی month=ماه address=نشانی playing=درحال‌پخش
service=سرویس automation=اتوماسیون shown=نمایش‌داده‌شد sleep=خواب
weather=هوا work=کار profile=پروفایل watch=ساعت launcher=لانچر
ready=آماده storage=حافظه change=تغییر icon=آیکون bridge=پل
confirmed=تأییدشد manual=دستی posted=ثبت‌شد plugged=وصل‌شد
unplugged=جداشد shaken=تکان‌خورد enter=ورود leave=خروج soon=به‌زودی
tag=برچسب scanned=اسکن‌شد every=هر sunrise=طلوع sunset=غروب
home=خانه quick=سریع taken=گرفته‌شد type=نوع failed=ناموفق
attempt=تلاش clicked=کلیک‌شد paused=مکث track=قطعه activated=فعال‌شد
link=پیوند menu=منو playback=پخش recognised=شناخته‌شد detected=تشخیص‌داده‌شد
started=شروع‌شد stopped=متوقف‌شد line=خط entered=واردشد exited=خارج‌شد
usage=مصرف services=سرویس‌ها search=جستجو answer=پاسخ‌دادن
reject=ردکردن wait=صبر copy=کپی speak=گفتن lock=قفل‌کردن locked=قفل
take=گرفتن click=کلیک field=فیلد back=بازگشت record=ضبط email=ایمیل
contact=مخاطب contacts=مخاطبین json=JSON replace=جایگزینی date=تاریخ
play=پخش pause=مکث prev=قبلی repeat=تکرار previous=قبلی stop=توقف
break=شکستن out=بیرون continue=ادامه array=آرایه dictionary=دیکشنری
operation=عملیات buttons=دکمه‌ها say=گفتن input=ورودی forward=بازارسال
mute=بی‌صداکردن mic=میکروفن microphone=میکروفن wake=بیدار dim=کم‌نور
expand=بازکردن key=کلید dismiss=بستن kill=بستن background=پس‌زمینه
biometric=بیومتریک auth=احراز alarm=هشدار ringtone=زنگ‌خور
refresh=تازه‌سازی connectivity=اتصال scan=اسکن encrypt=رمزگذاری
decrypt=رمزگشایی javascript=جاوااسکریپت publish=انتشار via=ازطریق
root=روت video=ویدیو generate=تولید between=بین week=هفته
compare=مقایسه compares=مقایسه busy=مشغول daytime=روز ssid=SSID
available=در‌دسترس initialised=راه‌اندازی‌شد turned=شد sent=ارسال‌شد
toast=پیام‌کوتاه specific=مشخص beacon=بیکن seen=دیده‌شد signal=سیگنال
tower=دکل transport=انتقال content=محتوا appears=ظاهرمی‌شود
swipe=کشیدن gesture=حرکت edge=لبه android=اندروید screensaver=محافظ‌صفحه
sim=سیم‌کارت ambient=محیطی tap=لمس secure=امن response=پاسخ
ai=هوش‌مصنوعی mutex=قفل‌متقابل privileged=ممتاز list=فهرست
name=نام names=نام‌ها number=شماره percent=درصد contains=شامل
or=یا and=و to=به in=در at=در of=از is=است for=برای with=با
by=توسط from=از into=به up=بالا down=پایین any=هر all=همه
only=فقط true=درست false=نادرست result=نتیجه output=خروجی
folder=پوشه destination=مقصد source=منبع pattern=الگو
command=فرمان host=میزبان topic=موضوع payload=داده label=برچسب
days=روزها hours=ساعت hour=ساعت radius=شعاع degrees=درجه
celsius=سلسیوس lux=لوکس strength=قدرت threshold=آستانه
known=شناخته‌شده current=فعلی free=آزاد total=کل put=گذاشتن
look=نگاه make=ساختن if=اگر do=انجام disturb=مزاحم saver=ذخیره
dock=داک flip=چرخاندن face=رو gte=حداقل lte=حداکثر most=بیشترین
least=کمترین least=کمترین fold=تاشو angle=زاویه keyboard=صفحه‌کلید
""".split())

FA_WORDS.update(dict(p.split("=", 1) for p in """
run=اجرا toggle=تغییر‌وضعیت milliseconds=میلی‌ثانیه heartbeat=ضربان
freshness=تازگی above=بالای below=پایین work=کارکردن toggle=تغییر
""".split()))

WORD_RE = re.compile(r"[A-Za-z][A-Za-z\-']*")


def fa_translate(text):
    if not text:
        return text
    out = text
    for en, fa in FA_PHRASES:
        out = re.sub(re.escape(en), fa, out, flags=re.I)

    def rep(m):
        w = m.group(0)
        lw = w.lower().strip("-'")
        if lw in FA_WORDS:
            return FA_WORDS[lw]
        if lw.endswith("s") and lw[:-1] in FA_WORDS:
            return FA_WORDS[lw[:-1]] + "ها"
        if lw.endswith("ing") and lw[:-3] in FA_WORDS:
            return FA_WORDS[lw[:-3]]
        if lw.endswith("ed") and lw[:-2] in FA_WORDS:
            return FA_WORDS[lw[:-2]]
        return w  # technical term kept as-is
    return WORD_RE.sub(rep, out)


def fa_name(item):
    return item["fa"] or fa_translate(item["en"])


def en_desc(item):
    name, h1, h2 = item["en"], item["hint1"], item["hint2"]
    setup = h1.rstrip(".")
    if item["kind"] == 0:
        frames = [
            "Starts the macro when this happens: %s. Setup: %s.",
            "Trigger — the macro runs as soon as this event occurs: %s. "
            "Configure it with: %s.",
            "Use this trigger when you want the macro to react to: %s. "
            "Parameter: %s.",
        ]
    elif item["kind"] == 1:
        frames = [
            "Runs this step in order: %s. Setup: %s.",
            "Action — when the macro reaches this step it does: %s. "
            "Configure it with: %s.",
            "Add this action to make the macro do: %s. Parameter: %s.",
        ]
    else:
        frames = [
            "The macro runs only if this is true at trigger time: %s. "
            "Setup: %s.",
            "Constraint — blocks the macro unless this holds: %s. "
            "Configure it with: %s.",
            "Add this constraint to allow the macro only when: %s. "
            "Parameter: %s.",
        ]
    text = frames[sum(item["id"].encode()) % 3] % (name, setup)
    if h2:
        text += " Second field: %s." % h2.rstrip(".")
    return text


def fa_desc(item):
    name = fa_name(item)
    setup = fa_translate(item["hint1"].rstrip("."))
    if item["kind"] == 0:
        frames = [
            "ماکرو را وقتی این اتفاق می‌افتد شروع می‌کند: %s. تنظیم: %s.",
            "تریگر — ماکرو به‌محض رخ دادن این رویداد اجرا می‌شود: %s. "
            "با این تنظیمش کنید: %s.",
            "وقتی می‌خواهید ماکرو به این واکنش نشان دهد از این تریگر "
            "استفاده کنید: %s. پارامتر: %s.",
        ]
    elif item["kind"] == 1:
        frames = [
            "این گام را به‌ترتیب اجرا می‌کند: %s. تنظیم: %s.",
            "اکشن — وقتی ماکرو به این گام می‌رسد این کار را می‌کند: %s. "
            "با این تنظیمش کنید: %s.",
            "این اکشن را اضافه کنید تا ماکرو این کار را بکند: %s. "
            "پارامتر: %s.",
        ]
    else:
        frames = [
            "ماکرو فقط وقتی اجرا می‌شود که این در زمان تریگر درست باشد: "
            "%s. تنظیم: %s.",
            "محدودیت — جلوی ماکرو را می‌گیرد مگر این برقرار باشد: %s. "
            "با این تنظیمش کنید: %s.",
            "این محدودیت را اضافه کنید تا ماکرو فقط در این حالت مجاز "
            "باشد: %s. پارامتر: %s.",
        ]
    text = frames[sum(item["id"].encode()) % 3] % (name, setup)
    if item["hint2"]:
        text += " فیلد دوم: %s." % fa_translate(item["hint2"].rstrip("."))
    return text

# ================= Extra settings / help strings (en + fa) =================
# (key, English, Persian) — all wording written for MDAuto.
EXTRA = [
    # settings: appearance
    ("settings_appearance", "Appearance", "ظاهر"),
    ("settings_theme", "Theme", "تم"),
    ("settings_theme_dark", "Dark", "تیره"),
    ("settings_theme_light", "Light", "روشن"),
    ("settings_theme_system", "Follow system", "پیروی از سیستم"),
    ("settings_accent", "Accent colour", "رنگ تأکیدی"),
    ("settings_accent_desc", "Colour used for buttons, switches and highlights.", "رنگی که برای دکمه‌ها، کلیدها و برجسته‌سازی‌ها استفاده می‌شود."),
    ("settings_app_icon", "App icon", "آیکون برنامه"),
    ("settings_app_icon_desc", "Pick the launcher icon MDAuto shows on your home screen.", "آیکونی را انتخاب کنید که MDAuto در صفحه اصلی نشان می‌دهد."),
    ("settings_notification_icon", "Notification icon", "آیکون اعلان"),
    ("settings_font_size", "Text size", "اندازه متن"),
    ("settings_density", "List density", "تراکم فهرست"),
    ("settings_density_compact", "Compact", "فشرده"),
    ("settings_density_comfortable", "Comfortable", "راحت"),
    ("settings_wallpaper", "Wallpapers", "والپیپرها"),
    ("settings_wallpaper_desc", "Built-in MDAuto wallpapers. A macro can also set one with the Set wallpaper action.", "والپیپرهای داخلی MDAuto. ماکرو هم می‌تواند با اکشن تنظیم والپیپر یکی را بگذارد."),
    ("settings_rtl_note", "Right-to-left layout follows the chosen language.", "چیدمان راست‌به‌چپ از زبان انتخاب‌شده پیروی می‌کند."),
    # settings: automation behaviour
    ("settings_automation", "Automation", "اتوماسیون"),
    ("settings_master_switch", "Automation master switch", "کلید اصلی اتوماسیون"),
    ("settings_master_switch_desc", "When off, no trigger runs any macro. Manual test runs still work.", "وقتی خاموش است هیچ تریگری ماکرویی را اجرا نمی‌کند. اجرای آزمایشی دستی هنوز کار می‌کند."),
    ("settings_priority_mode", "Priority mode", "حالت اولویت"),
    ("settings_priority_mode_desc", "Quietens MDAuto notifications while priority mode is on.", "وقتی حالت اولویت روشن است اعلان‌های MDAuto را آرام می‌کند."),
    ("settings_log_retention", "Keep run log for", "نگه داشتن گزارش اجرا برای"),
    ("settings_log_retention_desc", "Older log entries are removed automatically.", "ورودی‌های قدیمی‌تر گزارش خودکار حذف می‌شوند."),
    ("settings_confirm_dangerous", "Confirm risky actions", "تأیید اکشن‌های پرخطر"),
    ("settings_confirm_dangerous_desc", "Ask before actions such as reboot, factory-style resets or sending messages.", "پیش از اکشن‌هایی مثل راه‌اندازی مجدد یا ارسال پیام بپرس."),
    ("settings_backup_auto", "Automatic backup", "پشتیبان‌گیری خودکار"),
    ("settings_backup_auto_desc", "Save a dated copy of macros and variables in Download/MDAuto.", "یک کپی تاریخ‌دار از ماکروها و متغیرها در Download/MDAuto ذخیره کن."),
    ("settings_backup_now", "Back up now", "همین حالا پشتیبان بگیر"),
    ("settings_restore", "Restore backup", "بازیابی پشتیبان"),
    ("settings_restore_desc", "Restoring replaces current macros. Export first if unsure.", "بازیابی ماکروهای فعلی را جایگزین می‌کند. اگر مطمئن نیستید اول صادر کنید."),
    ("settings_sounds", "Built-in sounds", "صداهای داخلی"),
    ("settings_sounds_desc", "Original MDAuto tones for the Play sound action and notifications.", "آهنگ‌های اصلی MDAuto برای اکشن پخش صدا و اعلان‌ها."),
    ("settings_notification_sound", "Notification sound", "صدای اعلان"),
    ("settings_heads_up", "Heads-up notifications", "اعلان‌های شناور"),
    ("settings_heads_up_desc", "Let MDAuto notifications peek over other apps.", "بگذار اعلان‌های MDAuto روی برنامه‌های دیگر دیده شوند."),
    ("settings_location_rate", "Location update rate", "نرخ به‌روزرسانی مکان"),
    ("settings_location_rate_desc", "How often location triggers check your position. Slower saves battery.", "تریگرهای مکان هر چند وقت موقعیت شما را بررسی کنند. کندتر باتری را ذخیره می‌کند."),
    ("settings_terminal_storage", "Terminal shared storage", "حافظه مشترک ترمینال"),
    ("settings_terminal_storage_desc", "Lets the terminal and macros share files in Download/MDAuto.", "می‌گذارد ترمینال و ماکروها فایل‌ها را در Download/MDAuto به اشتراک بگذارند."),
    ("settings_wear_bridge", "Wear bridge", "پل ساعت"),
    ("settings_wear_bridge_desc", "Exchange simple messages with a companion watch app.", "پیام‌های ساده با برنامه همراه ساعت رد و بدل کن."),
    ("settings_mcp", "MCP / external control", "MCP / کنترل خارجی"),
    ("settings_mcp_desc", "Allow approved external tools to ask MDAuto to run macros.", "بگذار ابزارهای خارجی تأییدشده از MDAuto بخواهند ماکرو اجرا کند."),
    ("settings_shizuku", "Shizuku / root helpers", "کمک‌کننده‌های Shizuku / روت"),
    ("settings_shizuku_desc", "Optional privileged helpers. MDAuto works without them; a few actions need them.", "کمک‌کننده‌های ممتاز اختیاری. MDAuto بدون آن‌ها کار می‌کند؛ چند اکشن به آن‌ها نیاز دارند."),
    # editor / general UI extras
    ("editor_duplicate_action", "Duplicate action", "تکرار اکشن"),
    ("editor_duplicate_macro", "Duplicate macro", "تکرار ماکرو"),
    ("editor_move_to_category", "Move to category", "انتقال به دسته"),
    ("editor_search_items", "Search triggers, actions, constraints", "جستجوی تریگرها، اکشن‌ها، محدودیت‌ها"),
    ("editor_param_label", "Parameter", "پارامتر"),
    ("editor_param2_label", "Second parameter", "پارامتر دوم"),
    ("editor_no_param", "No parameter needed", "پارامتر لازم نیست"),
    ("editor_not_used", "Not used", "استفاده نمی‌شود"),
    ("editor_insert_variable", "Insert variable", "درج متغیر"),
    ("editor_insert_magic", "Insert magic text", "درج متن جادویی"),
    ("editor_test_trigger", "Test trigger", "آزمایش تریگر"),
    ("editor_run_from_here", "Run from here", "اجرا از اینجا"),
    ("editor_disable_action", "Disable this action", "غیرفعال کردن این اکشن"),
    ("editor_enable_action", "Enable this action", "فعال کردن این اکشن"),
    ("editor_action_disabled_note", "Disabled actions are skipped when the macro runs.", "اکشن‌های غیرفعال هنگام اجرای ماکرو رد می‌شوند."),
    ("macro_never_run", "Never run yet", "هنوز اجرا نشده"),
    ("macro_run_count", "Run %1$d times", "%1$d بار اجرا شده"),
    ("macro_last_error", "Last error: %1$s", "آخرین خطا: %1$s"),
    ("templates_count", "%1$d templates", "%1$d قالب"),
    ("templates_needs_title", "Needs", "نیازها"),
    ("templates_placeholders_note", "Some templates contain placeholders (a place, a package name, a number). Edit them before switching the macro on.", "بعضی قالب‌ها جای‌نگهدار دارند (یک مکان، نام پکیج، یک شماره). پیش از روشن کردن ماکرو آن‌ها را ویرایش کنید."),
    ("variables_magic_title", "Magic text values", "مقادیر متن جادویی"),
    ("variables_magic_desc", "Write {name} in any parameter and MDAuto replaces it with the current value when the action runs.", "در هر پارامتری {name} بنویسید و MDAuto هنگام اجرای اکشن آن را با مقدار فعلی جایگزین می‌کند."),
    ("log_filter_all", "All entries", "همه ورودی‌ها"),
    ("log_filter_errors", "Errors only", "فقط خطاها"),
    ("log_export", "Export log", "صادر کردن گزارش"),
    ("permissions_why_title", "Why MDAuto asks", "چرا MDAuto درخواست می‌کند"),
    ("permissions_why_body", "Each permission unlocks a family of triggers or actions. Grant only what your macros use; everything else keeps working.", "هر مجوز خانواده‌ای از تریگرها یا اکشن‌ها را باز می‌کند. فقط آنچه ماکروهایتان استفاده می‌کنند بدهید؛ بقیه همچنان کار می‌کند."),
    ("about_own_materials", "MDAuto uses its own code, wording, icons, sounds and templates.", "MDAuto از کد، متن، آیکون، صدا و قالب‌های خودش استفاده می‌کند."),
    ("common_yes", "Yes", "بله"),
    ("common_no", "No", "نه"),
    ("common_on", "On", "روشن"),
    ("common_off", "Off", "خاموش"),
    ("common_toggle", "Toggle", "تغییر وضعیت"),
    ("common_optional", "Optional", "اختیاری"),
    ("common_example", "Example", "مثال"),
    ("common_seconds", "seconds", "ثانیه"),
    ("common_minutes", "minutes", "دقیقه"),
    ("common_hours", "hours", "ساعت"),
    ("common_percent", "percent", "درصد"),
    ("common_none", "None", "هیچ‌کدام"),
    ("common_default", "Default", "پیش‌فرض"),
    ("common_search_no_results", "Nothing matches your search.", "چیزی با جستجوی شما مطابقت ندارد."),
    # comparison operators
    ("op_equals", "equals", "برابر است با"),
    ("op_not_equals", "does not equal", "برابر نیست با"),
    ("op_contains", "contains", "شامل است"),
    ("op_starts_with", "starts with", "شروع می‌شود با"),
    ("op_ends_with", "ends with", "تمام می‌شود با"),
    ("op_greater", "greater than", "بزرگ‌تر از"),
    ("op_less", "less than", "کوچک‌تر از"),
    ("op_greater_equal", "at least", "حداقل"),
    ("op_less_equal", "at most", "حداکثر"),
    ("op_matches_regex", "matches pattern", "با الگو مطابقت دارد"),
    # weekdays / months
    ("weekday_mon", "Monday", "دوشنبه"), ("weekday_tue", "Tuesday", "سه‌شنبه"),
    ("weekday_wed", "Wednesday", "چهارشنبه"), ("weekday_thu", "Thursday", "پنجشنبه"),
    ("weekday_fri", "Friday", "جمعه"), ("weekday_sat", "Saturday", "شنبه"),
    ("weekday_sun", "Sunday", "یکشنبه"),
    ("month_1", "January", "ژانویه"), ("month_2", "February", "فوریه"),
    ("month_3", "March", "مارس"), ("month_4", "April", "آوریل"),
    ("month_5", "May", "مه"), ("month_6", "June", "ژوئن"),
    ("month_7", "July", "ژوئیه"), ("month_8", "August", "اوت"),
    ("month_9", "September", "سپتامبر"), ("month_10", "October", "اکتبر"),
    ("month_11", "November", "نوامبر"), ("month_12", "December", "دسامبر"),
    # template categories
    ("tplcat_daily", "Daily", "روزانه"), ("tplcat_battery", "Battery", "باتری"),
    ("tplcat_network", "Network", "شبکه"), ("tplcat_phone", "Phone", "تلفن"),
    ("tplcat_media", "Media", "رسانه"), ("tplcat_focus", "Focus", "تمرکز"),
    ("tplcat_location", "Location", "مکان"), ("tplcat_terminal", "Terminal", "ترمینال"),
    ("tplcat_tools", "Tools", "ابزارها"), ("tplcat_safety", "Safety", "ایمنی"),
    ("tplcat_alerts", "Alerts", "هشدارها"), ("tplcat_work", "Work", "کار"),
    ("tplcat_travel", "Travel", "سفر"), ("tplcat_home", "Home", "خانه"),
    ("tplcat_health", "Health", "سلامت"), ("tplcat_study", "Study", "مطالعه"),
    ("tplcat_car", "Car", "خودرو"),
    # built-in v7 sounds
    ("sound_v7_calm_chime", "Calm chime", "زنگ آرام"),
    ("sound_v7_deep_bell", "Deep bell", "زنگ بم"),
    ("sound_v7_soft_alarm", "Soft alarm", "هشدار ملایم"),
    ("sound_v7_urgent_alarm", "Urgent alarm", "هشدار فوری"),
    ("sound_v7_chirp", "Chirp", "جیک‌جیک"),
    ("sound_v7_droplet", "Droplet", "قطره"),
    ("sound_v7_fanfare", "Fanfare", "شیپور پیروزی"),
    ("sound_v7_error_buzz", "Error buzz", "وزوز خطا"),
    ("sound_v7_sunrise_melody", "Sunrise melody", "ملودی طلوع"),
    ("sound_v7_night_tone", "Night tone", "آهنگ شب"),
    ("sound_v7_tick_double", "Double tick", "تیک دوتایی"),
    ("sound_v7_done_triad", "Done triad", "سه‌نت پایان"),
    # built-in v7 wallpapers
    ("wallpaper_v7_dawn", "Dawn gradient", "گرادیان سپیده‌دم"),
    ("wallpaper_v7_dusk", "Dusk gradient", "گرادیان غروب"),
    ("wallpaper_v7_ocean", "Ocean gradient", "گرادیان اقیانوس"),
    ("wallpaper_v7_forest", "Forest gradient", "گرادیان جنگل"),
    ("wallpaper_v7_desert", "Desert gradient", "گرادیان کویر"),
    ("wallpaper_v7_violet", "Violet gradient", "گرادیان بنفش"),
    ("wallpaper_v7_teal_wave", "Teal wave", "موج سبزآبی"),
    ("wallpaper_v7_rose", "Rose gradient", "گرادیان گل‌سرخ"),
    ("wallpaper_v7_slate", "Slate gradient", "گرادیان خاکستری"),
    ("wallpaper_v7_amber", "Amber gradient", "گرادیان کهربایی"),
    ("wallpaper_v7_mint", "Mint gradient", "گرادیان نعنایی"),
    ("wallpaper_v7_midnight", "Midnight gradient", "گرادیان نیمه‌شب"),
    # help topics
    ("help_getting_started_title", "Getting started", "شروع کار"),
    ("help_getting_started_body", "A macro is a trigger (when), actions (what) and optional constraints (only if). Start from a template, edit the details, test-run it, then switch it on.", "ماکرو یعنی یک تریگر (کی)، اکشن‌ها (چه) و محدودیت‌های اختیاری (فقط اگر). از یک قالب شروع کنید، جزئیات را ویرایش کنید، آزمایشی اجرا کنید و بعد روشنش کنید."),
    ("help_triggers_title", "Triggers", "تریگرها"),
    ("help_triggers_body", "Triggers watch for an event: a time, a battery level, a message, a shake and many more. Some take a parameter such as a percentage or a keyword.", "تریگرها منتظر یک رویداد می‌مانند: زمان، سطح باتری، پیام، تکان و خیلی چیزهای دیگر. بعضی پارامتر می‌گیرند مثل درصد یا کلیدواژه."),
    ("help_actions_title", "Actions", "اکشن‌ها"),
    ("help_actions_body", "Actions run strictly top to bottom. Use Wait, If and Loop actions to shape the flow, and variables to carry values between steps.", "اکشن‌ها دقیقاً از بالا به پایین اجرا می‌شوند. با اکشن‌های صبر، اگر و حلقه جریان را شکل دهید و با متغیرها مقدارها را بین گام‌ها جابه‌جا کنید."),
    ("help_constraints_title", "Constraints", "محدودیت‌ها"),
    ("help_constraints_body", "Constraints must all be true when the trigger fires, otherwise the macro is skipped. Test runs ignore constraints on purpose.", "همه محدودیت‌ها باید هنگام تریگر درست باشند وگرنه ماکرو رد می‌شود. اجرای آزمایشی عمداً محدودیت‌ها را نادیده می‌گیرد."),
    ("help_variables_title", "Variables and magic text", "متغیرها و متن جادویی"),
    ("help_variables_body", "Write {name} inside any parameter. Your own variables sit next to built-in values such as {battery}, {date} and {wifi_ssid}.", "در هر پارامتری {name} بنویسید. متغیرهای خودتان کنار مقدارهای داخلی مثل {battery} و {date} و {wifi_ssid} قرار می‌گیرند."),
    ("help_templates_title", "Templates", "قالب‌ها"),
    ("help_templates_body", "Templates are ready-made macros added switched off. Review placeholders, then enable the macro when it matches your phone and habits.", "قالب‌ها ماکروهای آماده‌ای هستند که خاموش اضافه می‌شوند. جای‌نگهدارها را بررسی کنید و وقتی با گوشی و عادت‌هایتان جور شد ماکرو را فعال کنید."),
    ("help_terminal_title", "Terminal and Python", "ترمینال و پایتون"),
    ("help_terminal_body", "The Termux tab is a real Linux terminal. Macros can run shell commands and Python, and read the output into a variable.", "زبانه ترمینال یک ترمینال واقعی لینوکس است. ماکروها می‌توانند فرمان شل و پایتون اجرا کنند و خروجی را در متغیر بخوانند."),
    ("help_permissions_title", "Permissions", "مجوزها"),
    ("help_permissions_body", "Grant only what your macros need. The Permissions screen explains each one and shows whether it is on.", "فقط آنچه ماکروهایتان لازم دارند بدهید. صفحه مجوزها هر کدام را توضیح می‌دهد و نشان می‌دهد روشن است یا نه."),
    ("help_backup_title", "Backup and import", "پشتیبان و وارد کردن"),
    ("help_backup_body", "Export saves macros, blocks and variables to a file you can keep or share. Import shows a conversion report before anything changes.", "صادر کردن ماکروها، بلوک‌ها و متغیرها را در فایلی ذخیره می‌کند که می‌توانید نگه دارید یا به اشتراک بگذارید. وارد کردن پیش از هر تغییری گزارش تبدیل نشان می‌دهد."),
    ("help_troubleshooting_title", "Troubleshooting", "رفع اشکال"),
    ("help_troubleshooting_body", "If a macro does not run: check the master switch, the macro switch, constraints in the log, and battery optimisation for MDAuto.", "اگر ماکرویی اجرا نمی‌شود: کلید اصلی، کلید خود ماکرو، محدودیت‌ها در گزارش و بهینه‌سازی باتری برای MDAuto را بررسی کنید."),
    ("help_categories_title", "Category guides", "راهنماهای دسته‌ها"),
    ("help_categories_body", "Every picker category has its own guide listing its triggers, actions and constraints with their parameters.", "هر دسته انتخاب‌گر راهنمای خودش را دارد که تریگرها، اکشن‌ها و محدودیت‌هایش را با پارامترها فهرست می‌کند."),
    ("help_sounds_wallpapers_title", "Sounds and wallpapers", "صداها و والپیپرها"),
    ("help_sounds_wallpapers_body", "MDAuto ships original tones and gradient wallpapers you can use from macros without downloading anything.", "MDAuto آهنگ‌ها و والپیپرهای گرادیانی اصلی خودش را دارد که بدون دانلود می‌توانید در ماکروها استفاده کنید."),
]

# ============ Other locales: core glossary + description frames ============
# Dictionary-based own translations. Untranslated technical words stay in
# English (Wi-Fi, SMS, NFC, GPS, USB, VPN, HTTP, QR, MQTT, names of
# packages/variables), matching common phone-UI practice.
def _g(s):
    return dict(p.split("=", 1) for p in s.split())

GLOSSARY = {
"ar": _g("on=تشغيل off=إيقاف set=تعيين changed=تغيّر app=تطبيق data=بيانات text=نص battery=بطارية screen=شاشة notification=إشعار mode=وضع connected=متصل disconnected=منقطع macro=ماكرو call=مكالمة file=ملف device=جهاز button=زر received=تم-الاستلام location=موقع volume=صوت time=وقت variable=متغير enabled=مفعّل disabled=معطّل calendar=تقويم event=حدث mobile=جوال open=فتح send=إرسال clear=مسح setting=إعداد settings=إعدادات light=ضوء theme=سمة active=نشط show=إظهار camera=كاميرا enable=تفعيل disable=تعطيل block=كتلة log=سجل check=فحص trigger=مشغّل day=يوم dark=داكن message=رسالة start=بدء below=أقل-من above=أكثر-من minutes=دقائق action=إجراء sound=صوت system=نظام network=شبكة terminal=طرفية silent=صامت vibrate=اهتزاز error=خطأ dialog=حوار cancel=إلغاء sync=مزامنة service=خدمة automation=أتمتة change=تغيير icon=أيقونة home=رئيسية"),
"bg": _g("on=вкл off=изкл set=задаване changed=променено app=приложение data=данни text=текст battery=батерия screen=екран notification=известие mode=режим connected=свързано disconnected=изключено macro=макрос call=обаждане file=файл device=устройство button=бутон received=получено location=местоположение volume=сила-на-звука time=време variable=променлива enabled=включено disabled=изключено calendar=календар event=събитие mobile=мобилни open=отваряне send=изпращане clear=изчистване setting=настройка settings=настройки light=светлина theme=тема active=активно show=показване camera=камера enable=включване disable=изключване block=блок log=дневник check=проверка trigger=тригер day=ден dark=тъмно message=съобщение start=старт below=под above=над minutes=минути action=действие sound=звук system=система network=мрежа terminal=терминал silent=безшумен vibrate=вибрация error=грешка dialog=диалог cancel=отказ sync=синхронизация service=услуга automation=автоматизация change=промяна icon=икона home=начало"),
"bn": _g("on=চালু off=বন্ধ set=সেট changed=বদলেছে app=অ্যাপ data=ডেটা text=টেক্সট battery=ব্যাটারি screen=স্ক্রিন notification=বিজ্ঞপ্তি mode=মোড connected=সংযুক্ত disconnected=বিচ্ছিন্ন macro=ম্যাক্রো call=কল file=ফাইল device=ডিভাইস button=বোতাম received=পাওয়া-গেছে location=অবস্থান volume=শব্দ time=সময় variable=ভেরিয়েবল enabled=সক্রিয় disabled=নিষ্ক্রিয় calendar=ক্যালেন্ডার event=ইভেন্ট mobile=মোবাইল open=খোলা send=পাঠানো clear=মুছে-ফেলা setting=সেটিং settings=সেটিংস light=আলো theme=থিম active=সক্রিয় show=দেখানো camera=ক্যামেরা enable=সক্রিয়-করা disable=নিষ্ক্রিয়-করা block=ব্লক log=লগ check=পরীক্ষা trigger=ট্রিগার day=দিন dark=গাঢ় message=বার্তা start=শুরু below=নিচে above=উপরে minutes=মিনিট action=অ্যাকশন sound=শব্দ system=সিস্টেম network=নেটওয়ার্ক terminal=টার্মিনাল silent=নীরব vibrate=কম্পন error=ত্রুটি dialog=ডায়ালগ cancel=বাতিল sync=সিঙ্ক service=সেবা automation=অটোমেশন change=বদল icon=আইকন home=হোম"),
"ca": _g("on=activat off=desactivat set=definir changed=canviat app=aplicació data=dades text=text battery=bateria screen=pantalla notification=notificació mode=mode connected=connectat disconnected=desconnectat macro=macro call=trucada file=fitxer device=dispositiu button=botó received=rebut location=ubicació volume=volum time=hora variable=variable enabled=activat disabled=desactivat calendar=calendari event=esdeveniment mobile=mòbil open=obrir send=enviar clear=esborrar setting=ajust settings=ajustos light=llum theme=tema active=actiu show=mostrar camera=càmera enable=activar disable=desactivar block=bloc log=registre check=comprovar trigger=activador day=dia dark=fosc message=missatge start=inici below=sota above=sobre minutes=minuts action=acció sound=so system=sistema network=xarxa terminal=terminal silent=silenciós vibrate=vibrar error=error dialog=diàleg cancel=cancel·lar sync=sincronitzar service=servei automation=automatització change=canvi icon=icona home=inici"),
"cs": _g("on=zapnuto off=vypnuto set=nastavit changed=změněno app=aplikace data=data text=text battery=baterie screen=obrazovka notification=oznámení mode=režim connected=připojeno disconnected=odpojeno macro=makro call=hovor file=soubor device=zařízení button=tlačítko received=přijato location=poloha volume=hlasitost time=čas variable=proměnná enabled=povoleno disabled=zakázáno calendar=kalendář event=událost mobile=mobilní open=otevřít send=odeslat clear=vymazat setting=nastavení settings=nastavení light=světlo theme=motiv active=aktivní show=zobrazit camera=fotoaparát enable=povolit disable=zakázat block=blok log=protokol check=zkontrolovat trigger=spouštěč day=den dark=tmavý message=zpráva start=start below=pod above=nad minutes=minut action=akce sound=zvuk system=systém network=síť terminal=terminál silent=tichý vibrate=vibrace error=chyba dialog=dialog cancel=zrušit sync=synchronizace service=služba automation=automatizace change=změna icon=ikona home=domů"),
"de": _g("on=ein off=aus set=setzen changed=geändert app=App data=Daten text=Text battery=Akku screen=Bildschirm notification=Benachrichtigung mode=Modus connected=verbunden disconnected=getrennt macro=Makro call=Anruf file=Datei device=Gerät button=Taste received=empfangen location=Standort volume=Lautstärke time=Zeit variable=Variable enabled=aktiviert disabled=deaktiviert calendar=Kalender event=Ereignis mobile=mobil open=öffnen send=senden clear=löschen setting=Einstellung settings=Einstellungen light=Licht theme=Design active=aktiv show=anzeigen camera=Kamera enable=aktivieren disable=deaktivieren block=Block log=Protokoll check=prüfen trigger=Auslöser day=Tag dark=dunkel message=Nachricht start=Start below=unter above=über minutes=Minuten action=Aktion sound=Ton system=System network=Netzwerk terminal=Terminal silent=stumm vibrate=Vibration error=Fehler dialog=Dialog cancel=abbrechen sync=synchronisieren service=Dienst automation=Automatisierung change=ändern icon=Symbol home=Start"),
"el": _g("on=ενεργό off=ανενεργό set=ορισμός changed=άλλαξε app=εφαρμογή data=δεδομένα text=κείμενο battery=μπαταρία screen=οθόνη notification=ειδοποίηση mode=λειτουργία connected=συνδεδεμένο disconnected=αποσυνδεδεμένο macro=μακροεντολή call=κλήση file=αρχείο device=συσκευή button=κουμπί received=λήφθηκε location=τοποθεσία volume=ένταση time=ώρα variable=μεταβλητή enabled=ενεργοποιημένο disabled=απενεργοποιημένο calendar=ημερολόγιο event=συμβάν mobile=κινητό open=άνοιγμα send=αποστολή clear=εκκαθάριση setting=ρύθμιση settings=ρυθμίσεις light=φως theme=θέμα active=ενεργό show=εμφάνιση camera=κάμερα enable=ενεργοποίηση disable=απενεργοποίηση block=μπλοκ log=καταγραφή check=έλεγχος trigger=έναυσμα day=ημέρα dark=σκοτεινό message=μήνυμα start=έναρξη below=κάτω-υπό above=πάνω-από minutes=λεπτά action=ενέργεια sound=ήχος system=σύστημα network=δίκτυο terminal=τερματικό silent=αθόρυβο vibrate=δόνηση error=σφάλμα dialog=διάλογος cancel=ακύρωση sync=συγχρονισμός service=υπηρεσία automation=αυτοματισμός change=αλλαγή icon=εικονίδιο home=αρχική"),
"es": _g("on=activado off=desactivado set=definir changed=cambiado app=aplicación data=datos text=texto battery=batería screen=pantalla notification=notificación mode=modo connected=conectado disconnected=desconectado macro=macro call=llamada file=archivo device=dispositivo button=botón received=recibido location=ubicación volume=volumen time=hora variable=variable enabled=activado disabled=desactivado calendar=calendario event=evento mobile=móvil open=abrir send=enviar clear=borrar setting=ajuste settings=ajustes light=luz theme=tema active=activo show=mostrar camera=cámara enable=activar disable=desactivar block=bloque log=registro check=comprobar trigger=activador day=día dark=oscuro message=mensaje start=inicio below=debajo above=encima minutes=minutos action=acción sound=sonido system=sistema network=red terminal=terminal silent=silencioso vibrate=vibrar error=error dialog=diálogo cancel=cancelar sync=sincronizar service=servicio automation=automatización change=cambio icon=icono home=inicio"),
"fr": _g("on=activé off=désactivé set=définir changed=modifié app=application data=données text=texte battery=batterie screen=écran notification=notification mode=mode connected=connecté disconnected=déconnecté macro=macro call=appel file=fichier device=appareil button=bouton received=reçu location=position volume=volume time=heure variable=variable enabled=activé disabled=désactivé calendar=calendrier event=événement mobile=mobile open=ouvrir send=envoyer clear=effacer setting=réglage settings=réglages light=lumière theme=thème active=actif show=afficher camera=caméra enable=activer disable=désactiver block=bloc log=journal check=vérifier trigger=déclencheur day=jour dark=sombre message=message start=début below=sous above=dessus minutes=minutes action=action sound=son system=système network=réseau terminal=terminal silent=silencieux vibrate=vibrer error=erreur dialog=dialogue cancel=annuler sync=synchroniser service=service automation=automatisation change=changer icon=icône home=accueil"),
"he": _g("on=מופעל off=כבוי set=הגדרה changed=השתנה app=יישום data=נתונים text=טקסט battery=סוללה screen=מסך notification=התראה mode=מצב connected=מחובר disconnected=מנותק macro=מאקרו call=שיחה file=קובץ device=מכשיר button=כפתור received=התקבל location=מיקום volume=עוצמה time=שעה variable=משתנה enabled=מופעל disabled=מושבת calendar=לוח-שנה event=אירוע mobile=נייד open=פתיחה send=שליחה clear=ניקוי setting=הגדרה settings=הגדרות light=אור theme=ערכת-נושא active=פעיל show=הצגה camera=מצלמה enable=הפעלה disable=השבתה block=בלוק log=יומן check=בדיקה trigger=טריגר day=יום dark=כהה message=הודעה start=התחלה below=מתחת above=מעל minutes=דקות action=פעולה sound=צליל system=מערכת network=רשת terminal=מסוף silent=שקט vibrate=רטט error=שגיאה dialog=דו-שיח cancel=ביטול sync=סנכרון service=שירות automation=אוטומציה change=שינוי icon=סמל home=בית"),
"hi": _g("on=चालू off=बंद set=सेट changed=बदला app=ऐप data=डेटा text=टेक्स्ट battery=बैटरी screen=स्क्रीन notification=सूचना mode=मोड connected=जुड़ा disconnected=कटा macro=मैक्रो call=कॉल file=फ़ाइल device=डिवाइस button=बटन received=मिला location=स्थान volume=आवाज़ time=समय variable=वेरिएबल enabled=सक्षम disabled=अक्षम calendar=कैलेंडर event=इवेंट mobile=मोबाइल open=खोलना send=भेजना clear=साफ़ setting=सेटिंग settings=सेटिंग्स light=रोशनी theme=थीम active=सक्रिय show=दिखाना camera=कैमरा enable=सक्षम-करना disable=अक्षम-करना block=ब्लॉक log=लॉग check=जाँच trigger=ट्रिगर day=दिन dark=गहरा message=संदेश start=शुरू below=नीचे above=ऊपर minutes=मिनट action=एक्शन sound=ध्वनि system=सिस्टम network=नेटवर्क terminal=टर्मिनल silent=मौन vibrate=कंपन error=त्रुटि dialog=डायलॉग cancel=रद्द sync=सिंक service=सेवा automation=ऑटोमेशन change=बदलाव icon=आइकन home=होम"),
"hu": _g("on=be off=ki set=beállítás changed=megváltozott app=alkalmazás data=adat text=szöveg battery=akkumulátor screen=képernyő notification=értesítés mode=mód connected=csatlakozva disconnected=leválasztva macro=makró call=hívás file=fájl device=eszköz button=gomb received=megérkezett location=hely volume=hangerő time=idő variable=változó enabled=engedélyezve disabled=letiltva calendar=naptár event=esemény mobile=mobil open=megnyitás send=küldés clear=törlés setting=beállítás settings=beállítások light=fény theme=téma active=aktív show=megjelenítés camera=kamera enable=engedélyezés disable=letiltás block=blokk log=napló check=ellenőrzés trigger=eseményindító day=nap dark=sötét message=üzenet start=indítás below=alatt above=fölött minutes=perc action=művelet sound=hang system=rendszer network=hálózat terminal=terminál silent=néma vibrate=rezgés error=hiba dialog=párbeszéd cancel=mégse sync=szinkronizálás service=szolgáltatás automation=automatizálás change=módosítás icon=ikon home=főoldal"),
"in": _g("on=nyala off=mati set=atur changed=berubah app=aplikasi data=data text=teks battery=baterai screen=layar notification=notifikasi mode=mode connected=terhubung disconnected=terputus macro=makro call=panggilan file=berkas device=perangkat button=tombol received=diterima location=lokasi volume=volume time=waktu variable=variabel enabled=aktif disabled=nonaktif calendar=kalender event=acara mobile=seluler open=buka send=kirim clear=hapus setting=pengaturan settings=pengaturan light=cahaya theme=tema active=aktif show=tampilkan camera=kamera enable=aktifkan disable=nonaktifkan block=blok log=log check=periksa trigger=pemicu day=hari dark=gelap message=pesan start=mulai below=di-bawah above=di-atas minutes=menit action=tindakan sound=suara system=sistem network=jaringan terminal=terminal silent=senyap vibrate=getar error=kesalahan dialog=dialog cancel=batal sync=sinkron service=layanan automation=otomatisasi change=ubah icon=ikon home=beranda"),
"it": _g("on=attivo off=disattivo set=imposta changed=cambiato app=app data=dati text=testo battery=batteria screen=schermo notification=notifica mode=modalità connected=connesso disconnected=disconnesso macro=macro call=chiamata file=file device=dispositivo button=pulsante received=ricevuto location=posizione volume=volume time=ora variable=variabile enabled=attivo disabled=disattivo calendar=calendario event=evento mobile=mobile open=apri send=invia clear=cancella setting=impostazione settings=impostazioni light=luce theme=tema active=attivo show=mostra camera=fotocamera enable=attiva disable=disattiva block=blocco log=registro check=controlla trigger=attivatore day=giorno dark=scuro message=messaggio start=inizio below=sotto above=sopra minutes=minuti action=azione sound=suono system=sistema network=rete terminal=terminale silent=silenzioso vibrate=vibrazione error=errore dialog=dialogo cancel=annulla sync=sincronizza service=servizio automation=automazione change=cambia icon=icona home=home"),
"ja": _g("on=オン off=オフ set=設定 changed=変更 app=アプリ data=データ text=テキスト battery=バッテリー screen=画面 notification=通知 mode=モード connected=接続済み disconnected=切断 macro=マクロ call=通話 file=ファイル device=デバイス button=ボタン received=受信 location=場所 volume=音量 time=時刻 variable=変数 enabled=有効 disabled=無効 calendar=カレンダー event=イベント mobile=モバイル open=開く send=送信 clear=消去 setting=設定 settings=設定 light=光 theme=テーマ active=有効 show=表示 camera=カメラ enable=有効化 disable=無効化 block=ブロック log=ログ check=確認 trigger=トリガー day=日 dark=ダーク message=メッセージ start=開始 below=未満 above=超過 minutes=分 action=アクション sound=音 system=システム network=ネットワーク terminal=ターミナル silent=サイレント vibrate=バイブレーション error=エラー dialog=ダイアログ cancel=キャンセル sync=同期 service=サービス automation=自動化 change=変更 icon=アイコン home=ホーム"),
"kk": _g("on=қосулы off=өшірулі set=орнату changed=өзгерді app=қолданба data=дерек text=мәтін battery=батарея screen=экран notification=хабарландыру mode=режим connected=қосылған disconnected=ажыратылған macro=макрос call=қоңырау file=файл device=құрылғы button=түйме received=алынды location=орналасу volume=дыбыс time=уақыт variable=айнымалы enabled=қосылған disabled=өшірілген calendar=күнтізбе event=оқиға mobile=мобильді open=ашу send=жіберу clear=тазалау setting=баптау settings=баптаулар light=жарық theme=тақырып active=белсенді show=көрсету camera=камера enable=қосу disable=өшіру block=блок log=журнал check=тексеру trigger=триггер day=күн dark=қараңғы message=хабар start=бастау below=төмен above=жоғары minutes=минут action=әрекет sound=дыбыс system=жүйе network=желі terminal=терминал silent=дыбыссыз vibrate=діріл error=қате dialog=диалог cancel=болдырмау sync=синхрондау service=қызмет automation=автоматтандыру change=өзгерту icon=белгіше home=басты"),
"ko": _g("on=켜짐 off=꺼짐 set=설정 changed=변경됨 app=앱 data=데이터 text=텍스트 battery=배터리 screen=화면 notification=알림 mode=모드 connected=연결됨 disconnected=연결-끊김 macro=매크로 call=통화 file=파일 device=기기 button=버튼 received=수신됨 location=위치 volume=볼륨 time=시간 variable=변수 enabled=사용 disabled=사용-안함 calendar=캘린더 event=이벤트 mobile=모바일 open=열기 send=보내기 clear=지우기 setting=설정 settings=설정 light=빛 theme=테마 active=활성 show=표시 camera=카메라 enable=사용 disable=사용-안함 block=블록 log=로그 check=확인 trigger=트리거 day=일 dark=다크 message=메시지 start=시작 below=미만 above=초과 minutes=분 action=액션 sound=소리 system=시스템 network=네트워크 terminal=터미널 silent=무음 vibrate=진동 error=오류 dialog=대화상자 cancel=취소 sync=동기화 service=서비스 automation=자동화 change=변경 icon=아이콘 home=홈"),
"lt": _g("on=įjungta off=išjungta set=nustatyti changed=pasikeitė app=programėlė data=duomenys text=tekstas battery=baterija screen=ekranas notification=pranešimas mode=režimas connected=prijungta disconnected=atjungta macro=makro call=skambutis file=failas device=įrenginys button=mygtukas received=gauta location=vieta volume=garsas time=laikas variable=kintamasis enabled=įjungta disabled=išjungta calendar=kalendorius event=įvykis mobile=mobilus open=atidaryti send=siųsti clear=išvalyti setting=nustatymas settings=nustatymai light=šviesa theme=tema active=aktyvu show=rodyti camera=kamera enable=įjungti disable=išjungti block=blokas log=žurnalas check=tikrinti trigger=aktyviklis day=diena dark=tamsus message=žinutė start=pradžia below=žemiau above=virš minutes=minutės action=veiksmas sound=garsas system=sistema network=tinklas terminal=terminalas silent=tylus vibrate=vibracija error=klaida dialog=dialogas cancel=atšaukti sync=sinchronizuoti service=paslauga automation=automatizavimas change=keisti icon=piktograma home=pradžia"),
"ms": _g("on=hidup off=mati set=tetapkan changed=berubah app=aplikasi data=data text=teks battery=bateri screen=skrin notification=pemberitahuan mode=mod connected=disambungkan disconnected=diputuskan macro=makro call=panggilan file=fail device=peranti button=butang received=diterima location=lokasi volume=kelantangan time=masa variable=pemboleh-ubah enabled=diaktifkan disabled=dinyahaktifkan calendar=kalendar event=acara mobile=mudah-alih open=buka send=hantar clear=kosongkan setting=tetapan settings=tetapan light=cahaya theme=tema active=aktif show=paparkan camera=kamera enable=aktifkan disable=nyahaktifkan block=blok log=log check=semak trigger=pencetus day=hari dark=gelap message=mesej start=mula below=di-bawah above=di-atas minutes=minit action=tindakan sound=bunyi system=sistem network=rangkaian terminal=terminal silent=senyap vibrate=getar error=ralat dialog=dialog cancel=batal sync=segerak service=perkhidmatan automation=automasi change=tukar icon=ikon home=utama"),
"nl": _g("on=aan off=uit set=instellen changed=gewijzigd app=app data=gegevens text=tekst battery=batterij screen=scherm notification=melding mode=modus connected=verbonden disconnected=verbroken macro=macro call=oproep file=bestand device=apparaat button=knop received=ontvangen location=locatie volume=volume time=tijd variable=variabele enabled=ingeschakeld disabled=uitgeschakeld calendar=agenda event=gebeurtenis mobile=mobiel open=openen send=verzenden clear=wissen setting=instelling settings=instellingen light=licht theme=thema active=actief show=tonen camera=camera enable=inschakelen disable=uitschakelen block=blok log=logboek check=controleren trigger=trigger day=dag dark=donker message=bericht start=start below=onder above=boven minutes=minuten action=actie sound=geluid system=systeem network=netwerk terminal=terminal silent=stil vibrate=trillen error=fout dialog=dialoog cancel=annuleren sync=synchroniseren service=service automation=automatisering change=wijzigen icon=pictogram home=start"),
"pl": _g("on=włączone off=wyłączone set=ustaw changed=zmieniono app=aplikacja data=dane text=tekst battery=bateria screen=ekran notification=powiadomienie mode=tryb connected=połączono disconnected=rozłączono macro=makro call=połączenie file=plik device=urządzenie button=przycisk received=odebrano location=lokalizacja volume=głośność time=czas variable=zmienna enabled=włączone disabled=wyłączone calendar=kalendarz event=wydarzenie mobile=komórkowe open=otwórz send=wyślij clear=wyczyść setting=ustawienie settings=ustawienia light=światło theme=motyw active=aktywne show=pokaż camera=aparat enable=włącz disable=wyłącz block=blok log=dziennik check=sprawdź trigger=wyzwalacz day=dzień dark=ciemny message=wiadomość start=start below=poniżej above=powyżej minutes=minut action=akcja sound=dźwięk system=system network=sieć terminal=terminal silent=cichy vibrate=wibracja error=błąd dialog=dialog cancel=anuluj sync=synchronizacja service=usługa automation=automatyzacja change=zmień icon=ikona home=główna"),
"pt": _g("on=ligado off=desligado set=definir changed=alterado app=aplicativo data=dados text=texto battery=bateria screen=tela notification=notificação mode=modo connected=conectado disconnected=desconectado macro=macro call=chamada file=arquivo device=dispositivo button=botão received=recebido location=localização volume=volume time=hora variable=variável enabled=ativado disabled=desativado calendar=calendário event=evento mobile=móvel open=abrir send=enviar clear=limpar setting=configuração settings=configurações light=luz theme=tema active=ativo show=mostrar camera=câmera enable=ativar disable=desativar block=bloco log=registro check=verificar trigger=gatilho day=dia dark=escuro message=mensagem start=início below=abaixo above=acima minutes=minutos action=ação sound=som system=sistema network=rede terminal=terminal silent=silencioso vibrate=vibrar error=erro dialog=diálogo cancel=cancelar sync=sincronizar service=serviço automation=automação change=alterar icon=ícone home=início"),
"ro": _g("on=pornit off=oprit set=setare changed=modificat app=aplicație data=date text=text battery=baterie screen=ecran notification=notificare mode=mod connected=conectat disconnected=deconectat macro=macro call=apel file=fișier device=dispozitiv button=buton received=primit location=locație volume=volum time=oră variable=variabilă enabled=activat disabled=dezactivat calendar=calendar event=eveniment mobile=mobil open=deschide send=trimite clear=șterge setting=setare settings=setări light=lumină theme=temă active=activ show=afișează camera=cameră enable=activează disable=dezactivează block=bloc log=jurnal check=verifică trigger=declanșator day=zi dark=întunecat message=mesaj start=pornire below=sub above=peste minutes=minute action=acțiune sound=sunet system=sistem network=rețea terminal=terminal silent=silențios vibrate=vibrație error=eroare dialog=dialog cancel=anulează sync=sincronizează service=serviciu automation=automatizare change=schimbă icon=pictogramă home=acasă"),
"ru": _g("on=вкл off=выкл set=задать changed=изменилось app=приложение data=данные text=текст battery=батарея screen=экран notification=уведомление mode=режим connected=подключено disconnected=отключено macro=макрос call=звонок file=файл device=устройство button=кнопка received=получено location=местоположение volume=громкость time=время variable=переменная enabled=включено disabled=отключено calendar=календарь event=событие mobile=мобильные open=открыть send=отправить clear=очистить setting=настройка settings=настройки light=свет theme=тема active=активно show=показать camera=камера enable=включить disable=отключить block=блок log=журнал check=проверить trigger=триггер day=день dark=тёмная message=сообщение start=старт below=ниже above=выше minutes=минут action=действие sound=звук system=система network=сеть terminal=терминал silent=беззвучный vibrate=вибрация error=ошибка dialog=диалог cancel=отмена sync=синхронизация service=служба automation=автоматизация change=изменить icon=значок home=главная"),
"sk": _g("on=zapnuté off=vypnuté set=nastaviť changed=zmenené app=aplikácia data=údaje text=text battery=batéria screen=obrazovka notification=oznámenie mode=režim connected=pripojené disconnected=odpojené macro=makro call=hovor file=súbor device=zariadenie button=tlačidlo received=prijaté location=poloha volume=hlasitosť time=čas variable=premenná enabled=povolené disabled=zakázané calendar=kalendár event=udalosť mobile=mobilné open=otvoriť send=odoslať clear=vymazať setting=nastavenie settings=nastavenia light=svetlo theme=motív active=aktívne show=zobraziť camera=fotoaparát enable=povoliť disable=zakázať block=blok log=protokol check=skontrolovať trigger=spúšťač day=deň dark=tmavý message=správa start=štart below=pod above=nad minutes=minút action=akcia sound=zvuk system=systém network=sieť terminal=terminál silent=tichý vibrate=vibrácia error=chyba dialog=dialóg cancel=zrušiť sync=synchronizácia service=služba automation=automatizácia change=zmeniť icon=ikona home=domov"),
"sv": _g("on=på off=av set=ställ-in changed=ändrad app=app data=data text=text battery=batteri screen=skärm notification=avisering mode=läge connected=ansluten disconnected=frånkopplad macro=makro call=samtal file=fil device=enhet button=knapp received=mottagen location=plats volume=volym time=tid variable=variabel enabled=aktiverad disabled=inaktiverad calendar=kalender event=händelse mobile=mobil open=öppna send=skicka clear=rensa setting=inställning settings=inställningar light=ljus theme=tema active=aktiv show=visa camera=kamera enable=aktivera disable=inaktivera block=block log=logg check=kontrollera trigger=utlösare day=dag dark=mörk message=meddelande start=start below=under above=över minutes=minuter action=åtgärd sound=ljud system=system network=nätverk terminal=terminal silent=tyst vibrate=vibrera error=fel dialog=dialog cancel=avbryt sync=synkronisera service=tjänst automation=automation change=ändra icon=ikon home=hem"),
"th": _g("on=เปิด off=ปิด set=ตั้งค่า changed=เปลี่ยน app=แอป data=ข้อมูล text=ข้อความ battery=แบตเตอรี่ screen=หน้าจอ notification=การแจ้งเตือน mode=โหมด connected=เชื่อมต่อ disconnected=ตัดการเชื่อมต่อ macro=มาโคร call=โทร file=ไฟล์ device=อุปกรณ์ button=ปุ่ม received=ได้รับ location=ตำแหน่ง volume=เสียง time=เวลา variable=ตัวแปร enabled=เปิดใช้ disabled=ปิดใช้ calendar=ปฏิทิน event=เหตุการณ์ mobile=มือถือ open=เปิด send=ส่ง clear=ล้าง setting=การตั้งค่า settings=การตั้งค่า light=แสง theme=ธีม active=ทำงาน show=แสดง camera=กล้อง enable=เปิดใช้ disable=ปิดใช้ block=บล็อก log=บันทึก check=ตรวจ trigger=ตัวกระตุ้น day=วัน dark=มืด message=ข้อความ start=เริ่ม below=ต่ำกว่า above=สูงกว่า minutes=นาที action=การกระทำ sound=เสียง system=ระบบ network=เครือข่าย terminal=เทอร์มินัล silent=เงียบ vibrate=สั่น error=ข้อผิดพลาด dialog=กล่องโต้ตอบ cancel=ยกเลิก sync=ซิงค์ service=บริการ automation=ระบบอัตโนมัติ change=เปลี่ยน icon=ไอคอน home=หน้าแรก"),
"tr": _g("on=açık off=kapalı set=ayarla changed=değişti app=uygulama data=veri text=metin battery=pil screen=ekran notification=bildirim mode=mod connected=bağlı disconnected=bağlantı-kesildi macro=makro call=arama file=dosya device=cihaz button=düğme received=alındı location=konum volume=ses time=zaman variable=değişken enabled=etkin disabled=devre-dışı calendar=takvim event=etkinlik mobile=mobil open=aç send=gönder clear=temizle setting=ayar settings=ayarlar light=ışık theme=tema active=aktif show=göster camera=kamera enable=etkinleştir disable=devre-dışı-bırak block=blok log=günlük check=denetle trigger=tetikleyici day=gün dark=koyu message=mesaj start=başlat below=altında above=üstünde minutes=dakika action=eylem sound=ses system=sistem network=ağ terminal=terminal silent=sessiz vibrate=titreşim error=hata dialog=iletişim cancel=iptal sync=eşitle service=hizmet automation=otomasyon change=değiştir icon=simge home=ana-sayfa"),
"uk": _g("on=увімк off=вимк set=задати changed=змінилося app=застосунок data=дані text=текст battery=батарея screen=екран notification=сповіщення mode=режим connected=підключено disconnected=відключено macro=макрос call=дзвінок file=файл device=пристрій button=кнопка received=отримано location=місце volume=гучність time=час variable=змінна enabled=увімкнено disabled=вимкнено calendar=календар event=подія mobile=мобільні open=відкрити send=надіслати clear=очистити setting=налаштування settings=налаштування light=світло theme=тема active=активно show=показати camera=камера enable=увімкнути disable=вимкнути block=блок log=журнал check=перевірити trigger=тригер day=день dark=темна message=повідомлення start=старт below=нижче above=вище minutes=хвилин action=дія sound=звук system=система network=мережа terminal=термінал silent=беззвучний vibrate=вібрація error=помилка dialog=діалог cancel=скасувати sync=синхронізація service=служба automation=автоматизація change=змінити icon=значок home=головна"),
"ur": _g("on=آن off=آف set=ترتیب changed=بدلا app=ایپ data=ڈیٹا text=متن battery=بیٹری screen=اسکرین notification=اطلاع mode=موڈ connected=منسلک disconnected=منقطع macro=میکرو call=کال file=فائل device=آلہ button=بٹن received=موصول location=مقام volume=آواز time=وقت variable=متغیر enabled=فعال disabled=غیرفعال calendar=کیلنڈر event=واقعہ mobile=موبائل open=کھولیں send=بھیجیں clear=صاف setting=ترتیب settings=ترتیبات light=روشنی theme=تھیم active=فعال show=دکھائیں camera=کیمرہ enable=فعال-کریں disable=غیرفعال-کریں block=بلاک log=لاگ check=جانچ trigger=ٹرگر day=دن dark=گہرا message=پیغام start=آغاز below=نیچے above=اوپر minutes=منٹ action=عمل sound=آواز system=نظام network=نیٹ‌ورک terminal=ٹرمینل silent=خاموش vibrate=ارتعاش error=غلطی dialog=مکالمہ cancel=منسوخ sync=ہم‌آہنگ service=خدمت automation=خودکاری change=تبدیل icon=آئیکن home=ہوم"),
"vi": _g("on=bật off=tắt set=đặt changed=đã-đổi app=ứng-dụng data=dữ-liệu text=văn-bản battery=pin screen=màn-hình notification=thông-báo mode=chế-độ connected=đã-kết-nối disconnected=đã-ngắt macro=macro call=cuộc-gọi file=tệp device=thiết-bị button=nút received=đã-nhận location=vị-trí volume=âm-lượng time=thời-gian variable=biến enabled=đã-bật disabled=đã-tắt calendar=lịch event=sự-kiện mobile=di-động open=mở send=gửi clear=xóa setting=cài-đặt settings=cài-đặt light=ánh-sáng theme=chủ-đề active=đang-hoạt-động show=hiển-thị camera=máy-ảnh enable=bật disable=tắt block=khối log=nhật-ký check=kiểm-tra trigger=yếu-tố-kích-hoạt day=ngày dark=tối message=tin-nhắn start=bắt-đầu below=dưới above=trên minutes=phút action=hành-động sound=âm-thanh system=hệ-thống network=mạng terminal=terminal silent=im-lặng vibrate=rung error=lỗi dialog=hộp-thoại cancel=hủy sync=đồng-bộ service=dịch-vụ automation=tự-động-hóa change=đổi icon=biểu-tượng home=trang-chủ"),
"zh": _g("on=开 off=关 set=设置 changed=已更改 app=应用 data=数据 text=文本 battery=电池 screen=屏幕 notification=通知 mode=模式 connected=已连接 disconnected=已断开 macro=宏 call=通话 file=文件 device=设备 button=按钮 received=已收到 location=位置 volume=音量 time=时间 variable=变量 enabled=已启用 disabled=已禁用 calendar=日历 event=事件 mobile=移动 open=打开 send=发送 clear=清除 setting=设置 settings=设置 light=光 theme=主题 active=活跃 show=显示 camera=相机 enable=启用 disable=禁用 block=块 log=日志 check=检查 trigger=触发器 day=天 dark=深色 message=消息 start=开始 below=低于 above=高于 minutes=分钟 action=动作 sound=声音 system=系统 network=网络 terminal=终端 silent=静音 vibrate=振动 error=错误 dialog=对话框 cancel=取消 sync=同步 service=服务 automation=自动化 change=更改 icon=图标 home=主页"),
}
# Traditional Chinese: reuse zh with a few traditional forms.
GLOSSARY["zh-rTW"] = dict(GLOSSARY["zh"], **_g(
    "changed=已變更 data=資料 text=文字 battery=電池 screen=螢幕 "
    "notification=通知 connected=已連接 disconnected=已中斷 call=通話 "
    "file=檔案 device=裝置 button=按鈕 received=已收到 location=位置 "
    "volume=音量 time=時間 variable=變數 enabled=已啟用 disabled=已停用 "
    "calendar=日曆 event=事件 mobile=行動 open=開啟 send=傳送 clear=清除 "
    "setting=設定 settings=設定 light=光 theme=主題 show=顯示 camera=相機 "
    "enable=啟用 disable=停用 block=區塊 log=記錄 check=檢查 trigger=觸發器 "
    "message=訊息 start=開始 minutes=分鐘 action=動作 sound=聲音 "
    "system=系統 network=網路 terminal=終端 silent=靜音 vibrate=震動 "
    "error=錯誤 dialog=對話框 cancel=取消 sync=同步 service=服務 "
    "automation=自動化 change=變更 icon=圖示 home=主頁"))
GLOSSARY["zh-rCN"] = GLOSSARY["zh"]

# Description frames per locale: (trigger, action, constraint), {n}=name.
FRAMES = {
"ar": ("يبدأ الماكرو عند حدوث: {n}.", "ينفّذ هذه الخطوة بالترتيب: {n}.", "لا يعمل الماكرو إلا إذا تحقق: {n}."),
"bg": ("Стартира макроса, когато се случи: {n}.", "Изпълнява тази стъпка по ред: {n}.", "Макросът се изпълнява само ако е вярно: {n}."),
"bn": ("এটি ঘটলে ম্যাক্রো শুরু হয়: {n}।", "ক্রম অনুযায়ী এই ধাপটি চালায়: {n}।", "শুধু এটি সত্য হলে ম্যাক্রো চলে: {n}।"),
"ca": ("Inicia la macro quan passa: {n}.", "Executa aquest pas en ordre: {n}.", "La macro només s'executa si és cert: {n}."),
"cs": ("Spustí makro, když nastane: {n}.", "Provede tento krok v pořadí: {n}.", "Makro běží jen tehdy, když platí: {n}."),
"de": ("Startet das Makro, wenn dies geschieht: {n}.", "Führt diesen Schritt in Reihenfolge aus: {n}.", "Das Makro läuft nur, wenn dies zutrifft: {n}."),
"el": ("Ξεκινά τη μακροεντολή όταν συμβεί: {n}.", "Εκτελεί αυτό το βήμα με τη σειρά: {n}.", "Η μακροεντολή τρέχει μόνο αν ισχύει: {n}."),
"es": ("Inicia la macro cuando ocurre: {n}.", "Ejecuta este paso en orden: {n}.", "La macro solo se ejecuta si es cierto: {n}."),
"fr": ("Démarre la macro quand ceci se produit : {n}.", "Exécute cette étape dans l'ordre : {n}.", "La macro ne s'exécute que si ceci est vrai : {n}."),
"he": ("מפעיל את המאקרו כשזה קורה: {n}.", "מבצע את השלב הזה לפי הסדר: {n}.", "המאקרו רץ רק אם זה נכון: {n}."),
"hi": ("यह होने पर मैक्रो शुरू होता है: {n}।", "इस चरण को क्रम से चलाता है: {n}।", "मैक्रो तभी चलता है जब यह सही हो: {n}।"),
"hu": ("Elindítja a makrót, amikor ez történik: {n}.", "Sorrendben végrehajtja ezt a lépést: {n}.", "A makró csak akkor fut, ha ez igaz: {n}."),
"in": ("Memulai makro saat ini terjadi: {n}.", "Menjalankan langkah ini secara berurutan: {n}.", "Makro hanya berjalan jika ini benar: {n}."),
"it": ("Avvia la macro quando accade: {n}.", "Esegue questo passaggio in ordine: {n}.", "La macro viene eseguita solo se è vero: {n}."),
"ja": ("これが起きたときにマクロを開始します: {n}。", "このステップを順番に実行します: {n}。", "これが真の場合のみマクロが実行されます: {n}。"),
"kk": ("Бұл болғанда макросты бастайды: {n}.", "Бұл қадамды ретімен орындайды: {n}.", "Макрос тек бұл дұрыс болса орындалады: {n}."),
"ko": ("이 일이 발생하면 매크로를 시작합니다: {n}.", "이 단계를 순서대로 실행합니다: {n}.", "이것이 참일 때만 매크로가 실행됩니다: {n}."),
"lt": ("Paleidžia makrokomandą, kai įvyksta: {n}.", "Atlieka šį veiksmą iš eilės: {n}.", "Makrokomanda veikia tik jei tiesa: {n}."),
"ms": ("Memulakan makro apabila ini berlaku: {n}.", "Menjalankan langkah ini mengikut urutan: {n}.", "Makro hanya berjalan jika ini benar: {n}."),
"nl": ("Start de macro wanneer dit gebeurt: {n}.", "Voert deze stap in volgorde uit: {n}.", "De macro draait alleen als dit waar is: {n}."),
"pl": ("Uruchamia makro, gdy wystąpi: {n}.", "Wykonuje ten krok w kolejności: {n}.", "Makro działa tylko, gdy prawdą jest: {n}."),
"pt": ("Inicia a macro quando isto acontece: {n}.", "Executa esta etapa em ordem: {n}.", "A macro só é executada se isto for verdade: {n}."),
"ro": ("Pornește macroul când se întâmplă: {n}.", "Execută acest pas în ordine: {n}.", "Macroul rulează doar dacă este adevărat: {n}."),
"ru": ("Запускает макрос, когда происходит: {n}.", "Выполняет этот шаг по порядку: {n}.", "Макрос выполняется, только если верно: {n}."),
"sk": ("Spustí makro, keď nastane: {n}.", "Vykoná tento krok v poradí: {n}.", "Makro beží len vtedy, keď platí: {n}."),
"sv": ("Startar makrot när detta händer: {n}.", "Utför detta steg i ordning: {n}.", "Makrot körs bara om detta är sant: {n}."),
"th": ("เริ่มมาโครเมื่อเกิดสิ่งนี้: {n}", "ทำขั้นตอนนี้ตามลำดับ: {n}", "มาโครทำงานเฉพาะเมื่อสิ่งนี้เป็นจริง: {n}"),
"tr": ("Bu olduğunda makroyu başlatır: {n}.", "Bu adımı sırayla çalıştırır: {n}.", "Makro yalnızca bu doğruysa çalışır: {n}."),
"uk": ("Запускає макрос, коли відбувається: {n}.", "Виконує цей крок по порядку: {n}.", "Макрос виконується, лише якщо вірно: {n}."),
"ur": ("جب یہ ہو تو میکرو شروع ہوتا ہے: {n}۔", "اس مرحلے کو ترتیب سے چلاتا ہے: {n}۔", "میکرو صرف تب چلتا ہے جب یہ درست ہو: {n}۔"),
"vi": ("Khởi động macro khi điều này xảy ra: {n}.", "Thực hiện bước này theo thứ tự: {n}.", "Macro chỉ chạy khi điều này đúng: {n}."),
"zh": ("当发生此事时启动宏：{n}。", "按顺序执行此步骤：{n}。", "仅当此条件为真时宏才运行：{n}。"),
"zh-rCN": ("当发生此事时启动宏：{n}。", "按顺序执行此步骤：{n}。", "仅当此条件为真时宏才运行：{n}。"),
"zh-rTW": ("當發生此事時啟動巨集：{n}。", "依序執行此步驟：{n}。", "僅當此條件為真時巨集才執行：{n}。"),
}
NO_SPACE_LOCALES = {"ja", "zh", "zh-rCN", "zh-rTW", "th"}


def locale_name(locale, item):
    glossary = GLOSSARY[locale]

    def rep(m):
        w = m.group(0)
        lw = w.lower().strip("-'")
        if lw in glossary:
            return glossary[lw]
        if lw.endswith("s") and lw[:-1] in glossary:
            return glossary[lw[:-1]]
        return w
    out = WORD_RE.sub(rep, item["en"])
    if locale in NO_SPACE_LOCALES:
        out = out.replace(" ", "")
    return out


def locale_desc(locale, item):
    return FRAMES[locale][item["kind"]].format(n=locale_name(locale, item))

# ================= Building the generated key sets =================
def humanize(token):
    return token.replace("_", " ").capitalize()


def full_strings(items, lang):
    """Complete generated set for en or fa: list of (key, value)."""
    out = []
    for it in items:
        base = "item_%s_%s" % (KINDS[it["kind"]], it["id"])
        if lang == "en":
            out.append((base + "_name", it["en"]))
            out.append((base + "_desc", en_desc(it)))
            out.append((base + "_param", it["hint1"]))
            out.append((base + "_param2", it["hint2"] or "Not used"))
        else:
            out.append((base + "_name", fa_name(it)))
            out.append((base + "_desc", fa_desc(it)))
            out.append((base + "_param", fa_translate(it["hint1"])))
            out.append((base + "_param2",
                        fa_translate(it["hint2"]) if it["hint2"]
                        else "استفاده نمی‌شود"))
    for token in parse_magic_tokens():
        name_en = humanize(token)
        if lang == "en":
            out.append(("magic_%s_name" % token, name_en))
            out.append(("magic_%s_desc" % token,
                        "Write {%s} in any parameter; MDAuto replaces it "
                        "with the current %s when the action runs."
                        % (token, name_en.lower())))
        else:
            name_fa = fa_translate(name_en)
            out.append(("magic_%s_name" % token, name_fa))
            out.append(("magic_%s_desc" % token,
                        "در هر پارامتری {%s} بنویسید؛ MDAuto هنگام اجرای "
                        "اکشن آن را با %s فعلی جایگزین می‌کند."
                        % (token, name_fa)))
    for key, en, fa in EXTRA:
        out.append((key, en if lang == "en" else fa))
    return out


def locale_strings(items, locale):
    """Item names + descriptions for the other locales."""
    out = []
    for it in items:
        base = "item_%s_%s" % (KINDS[it["kind"]], it["id"])
        out.append((base + "_name", locale_name(locale, it)))
        out.append((base + "_desc", locale_desc(locale, it)))
    return out


def esc(value):
    v = (value.replace("&", "&amp;").replace("<", "&lt;")
         .replace(">", "&gt;").replace("\n", "\\n")
         .replace("'", "\\'").replace('"', '\\"'))
    if v[:1] in ("@", "?"):
        v = "\\" + v
    if v != v.strip():
        v = '"' + v + '"'
    return v


def write_locale(locale_dir, pairs, check_only=False):
    path = os.path.join(ROOT, "res", locale_dir, "strings.xml")
    with open(path, encoding="utf-8") as f:
        text = f.read()
    # strip any previously generated block (idempotent re-runs)
    text = re.sub(r"[ \t]*" + re.escape(START) + r".*?" + re.escape(END) + r"\n?",
                  "", text, flags=re.S)
    existing = set(re.findall(r'<string name="([^"]+)"', text))
    keys = [k for k, _ in pairs]
    assert len(keys) == len(set(keys)), (locale_dir, "duplicate generated key")
    clash = existing & set(keys)
    assert not clash, (locale_dir, "clashes with existing keys", clash)
    lines = ["    " + START]
    for key, value in pairs:
        assert value and value.strip(), (locale_dir, key)
        lines.append('    <string name="%s" formatted="false">%s</string>'
                     % (key, esc(value)))
    lines.append("    " + END)
    block = "\n".join(lines) + "\n"
    assert "</resources>" in text, path
    new_text = text.replace("</resources>", block + "</resources>", 1)
    if not check_only:
        with open(path, "w", encoding="utf-8") as f:
            f.write(new_text)
    # verify: well-formed, existing keys intact and first, counts right
    root = ET.fromstring(new_text.encode("utf-8"))
    names = [s.get("name") for s in root if s.tag == "string"]
    assert names[:len(existing)] and set(names[:len(existing)]) == existing
    assert len(names) == len(existing) + len(pairs), (locale_dir, len(names))
    return len(existing), len(pairs), len(new_text.encode("utf-8"))


def main(argv):
    check_only = "--check" in argv
    items = parse_items()
    en = full_strings(items, "en")
    fa = full_strings(items, "fa")
    plan = [("values", en), ("values-fa", fa),
            ("values-en-rGB", en), ("values-en-rUS", en)]
    for locale in sorted(GLOSSARY):
        plan.append(("values-" + locale, locale_strings(items, locale)))
    # every res/values* dir must be covered exactly once
    dirs = sorted(d for d in os.listdir(os.path.join(ROOT, "res"))
                  if d.startswith("values") and
                  os.path.exists(os.path.join(ROOT, "res", d, "strings.xml")))
    assert sorted(d for d, _ in plan) == dirs, (plan, dirs)
    total = 0
    for locale_dir, pairs in plan:
        old, new, size = write_locale(locale_dir, pairs, check_only)
        total += size
        print("%-18s %4d existing + %4d generated = %4d keys  %7d bytes"
              % (locale_dir, old, new, old + new, size))
    print("items: %d triggers, %d actions, %d constraints; magic tokens: %d; "
          "extra strings: %d" % (
              sum(1 for i in items if i["kind"] == 0),
              sum(1 for i in items if i["kind"] == 1),
              sum(1 for i in items if i["kind"] == 2),
              len(parse_magic_tokens()), len(EXTRA)))
    print("total strings.xml bytes: %d%s" % (total, " (check only)" if check_only else ""))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
