#!/usr/bin/env python3
"""MDAuto v7 materials generator (all original MDAuto material).

Generates, idempotently:
  * 132 vector icons      res/drawable/ic_v7_*.xml   (66 own geometric
                            glyphs x outline/filled styles)
  * 12 gradient wallpapers res/drawable/wp_v7_*.xml
  * 12 synthesised tones  res/raw/mdauto_v7_*.wav
  * +90 templates         assets/templates.json (existing 68 kept)
  * category + topic help assets/help/{en,fa}/*.md

Nothing is copied from any other app: glyphs are simple geometric
constructions written here, tones are synthesised from note tables,
templates/help are original MDAuto wording. Item ids in templates and
help are validated against the catalogues parsed by gen_strings_v7.

Usage: python3 tools/gen_materials_v7.py
"""
import hashlib, json, math, os, struct, sys, wave

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(ROOT, "tools"))
import gen_strings_v7 as gs  # noqa: E402

PALETTE = ["#2EC4B6", "#4EA8DE", "#7B6FD6", "#E76F9B",
           "#F4A261", "#A7C957", "#FFD166", "#FF7A72"]


# ---------------- vector icon primitives (24x24 viewport) ----------------
def _n(v):
    return ("%g" % v)


def circle(cx, cy, r):
    return ("M%s,%s a%s,%s 0 1,0 %s,0 a%s,%s 0 1,0 -%s,0"
            % (_n(cx - r), _n(cy), _n(r), _n(r), _n(2 * r),
               _n(r), _n(r), _n(2 * r)))


def rrect(x, y, w, h, r=2):
    return ("M%s,%s h%s a%s,%s 0 0,1 %s,%s v%s a%s,%s 0 0,1 -%s,%s "
            "h-%s a%s,%s 0 0,1 -%s,-%s v-%s a%s,%s 0 0,1 %s,-%s Z"
            % (_n(x + r), _n(y), _n(w - 2 * r), _n(r), _n(r), _n(r), _n(r),
               _n(h - 2 * r), _n(r), _n(r), _n(r), _n(r), _n(w - 2 * r),
               _n(r), _n(r), _n(r), _n(r), _n(h - 2 * r),
               _n(r), _n(r), _n(r), _n(r)))


def line(*pts):
    return "M" + " L".join("%s,%s" % (_n(x), _n(y)) for x, y in pts)


def poly(*pts):
    return line(*pts) + " Z"


def star(cx, cy, r_out, r_in, n=5):
    pts = []
    for i in range(2 * n):
        r = r_out if i % 2 == 0 else r_in
        a = -math.pi / 2 + i * math.pi / n
        pts.append((round(cx + r * math.cos(a), 2),
                    round(cy + r * math.sin(a), 2)))
    return poly(*pts)


def rays(cx, cy, r1, r2, n=8):
    out = []
    for i in range(n):
        a = i * 2 * math.pi / n
        out.append(line((round(cx + r1 * math.cos(a), 2),
                         round(cy + r1 * math.sin(a), 2)),
                        (round(cx + r2 * math.cos(a), 2),
                         round(cy + r2 * math.sin(a), 2))))
    return out


# 66 original glyphs: name -> list of pathData strings.
GLYPHS = [
    ("sun", [circle(12, 12, 4.5)] + rays(12, 12, 6.5, 9)),
    ("moon", ["M19,14.5 A8,8 0 1,1 9.5,5 A6.5,6.5 0 1,0 19,14.5 Z"]),
    ("cloud", ["M7,18 a4,4 0 0,1 0,-8 a5.5,5.5 0 0,1 10.6,1.6 A3.8,3.8 0 0,1 17,18 Z"]),
    ("rain", ["M7,13 a4,4 0 0,1 0,-8 a5.5,5.5 0 0,1 10.6,1.6 A3.8,3.8 0 0,1 17,13 Z",
              line((8, 16), (7, 20)), line((12, 16), (11, 20)),
              line((16, 16), (15, 20))]),
    ("snow", rays(12, 12, 0.1, 8, 6) + [circle(12, 12, 1.6)]),
    ("bolt", [poly((13, 3), (6, 13), (11, 13), (9.5, 21), (18, 10), (12.5, 10))]),
    ("heart", ["M12,20 C6,15.5 4,12.5 4,9.3 A4.3,4.3 0 0,1 12,6.6 "
               "A4.3,4.3 0 0,1 20,9.3 C20,12.5 18,15.5 12,20 Z"]),
    ("pulse", [line((3, 12), (8, 12), (10.5, 6), (13.5, 18), (15.5, 12), (21, 12))]),
    ("star", [star(12, 12, 8.5, 3.6)]),
    ("check", [line((4.5, 12.5), (9.5, 17.5), (19.5, 6.5))]),
    ("cross", [line((6, 6), (18, 18)), line((18, 6), (6, 18))]),
    ("plus", [line((12, 5), (12, 19)), line((5, 12), (19, 12))]),
    ("arrow_right", [line((4, 12), (19, 12)), line((13, 6), (19, 12), (13, 18))]),
    ("arrow_up", [line((12, 20), (12, 5)), line((6, 11), (12, 5), (18, 11))]),
    ("refresh", ["M19,12 a7,7 0 1,1 -2,-5", line((17.5, 3.5), (17.5, 8), (13, 8))]),
    ("home", [line((4, 11), (12, 4), (20, 11)), line((6.5, 9.5), (6.5, 20), (17.5, 20), (17.5, 9.5)),
              line((10, 20), (10, 14.5), (14, 14.5), (14, 20))]),
    ("briefcase", [rrect(4, 8, 16, 11, 2), line((9, 8), (9, 5.5), (15, 5.5), (15, 8)),
                   line((4, 13), (20, 13))]),
    ("calendar", [rrect(4.5, 5.5, 15, 15, 2), line((4.5, 10), (19.5, 10)),
                  line((8.5, 3.5), (8.5, 7.5)), line((15.5, 3.5), (15.5, 7.5)),
                  circle(12, 15, 1.4)]),
    ("clock", [circle(12, 12, 8.5), line((12, 12), (12, 7)), line((12, 12), (15.5, 14))]),
    ("alarm", [circle(12, 13, 7), line((12, 13), (12, 9)), line((12, 13), (15, 15)),
               line((5, 4), (3.5, 6.5)), line((19, 4), (20.5, 6.5))]),
    ("pin", ["M12,21 C12,21 5.5,15.5 5.5,10 a6.5,6.5 0 1,1 13,0 C18.5,15.5 12,21 12,21 Z",
             circle(12, 10, 2.4)]),
    ("compass", [circle(12, 12, 8.5), poly((15.5, 8.5), (13.5, 13.5), (8.5, 15.5), (10.5, 10.5))]),
    ("car", [line((5, 16), (6.5, 10), (17.5, 10), (19, 16)), rrect(4, 16, 16, 3.5, 1.5),
             circle(7.5, 19.5, 1.7), circle(16.5, 19.5, 1.7)]),
    ("plane", [poly((3, 12), (21, 4), (15, 20), (11.5, 14.5))]),
    ("bike", [circle(6.5, 16.5, 3.8), circle(17.5, 16.5, 3.8),
              line((6.5, 16.5), (10, 9), (15, 9), (17.5, 16.5), (11, 16.5), (10, 9))]),
    ("book", [line((6, 4), (18, 4), (18, 20), (6, 20), (6, 4)),
              line((6, 4), (6, 20)), line((9, 8), (15, 8)), line((9, 12), (15, 12))]),
    ("cup", [line((5, 8), (17, 8), (16, 19), (6, 19), (5, 8)),
             "M17,10 a3.5,3.5 0 1,1 0,7", line((8, 4.5), (8, 6)), line((12, 4.5), (12, 6))]),
    ("dumbbell", [line((3, 9), (3, 15)), line((6.5, 7), (6.5, 17)),
                  line((17.5, 7), (17.5, 17)), line((21, 9), (21, 15)),
                  line((6.5, 12), (17.5, 12))]),
    ("music", [circle(8, 18, 3), circle(18, 16, 3),
               line((11, 18), (11, 6), (21, 4), (21, 16))]),
    ("camera", [rrect(3.5, 8, 17, 11, 2), circle(12, 13.5, 3.6),
                line((8.5, 8), (10, 5.5), (14, 5.5), (15.5, 8))]),
    ("mic", [rrect(9.5, 3.5, 5, 11, 2.5), "M6,11 a6,6 0 0,0 12,0",
             line((12, 17), (12, 21)), line((8.5, 21), (15.5, 21))]),
    ("phone", ["M6,4 h4 l1.5,5 -2.5,2 a12,12 0 0,0 4,4 l2,-2.5 5,1.5 v4 "
               "a2,2 0 0,1 -2,2 A17,17 0 0,1 4,6 a2,2 0 0,1 2,-2 Z"]),
    ("chat", [rrect(4, 5, 16, 12, 3), line((9, 17), (9, 21), (14, 17)),
              circle(8.5, 11, 1.1), circle(12, 11, 1.1), circle(15.5, 11, 1.1)]),
    ("mail", [rrect(3.5, 6, 17, 12, 2), line((4, 7), (12, 13), (20, 7))]),
    ("wifi", ["M4,10 a12,12 0 0,1 16,0", "M7,13.5 a7.5,7.5 0 0,1 10,0",
              "M9.8,17 a3.4,3.4 0 0,1 4.4,0", circle(12, 19.8, 1.2)]),
    ("battery", [rrect(3, 8.5, 16, 7.5, 2), line((21.5, 11), (21.5, 14)),
                 rrect(5, 10.5, 8, 3.5, 1)]),
    ("thermometer", [rrect(10, 3.5, 4, 13, 2), circle(12, 18, 3.4),
                     line((12, 18), (12, 9))]),
    ("umbrella", ["M4,12 a8,8 0 0,1 16,0 Z", line((12, 12), (12, 19)),
                  "M12,19 a2.5,2.5 0 0,0 5,0", line((12, 4), (12, 2.5))]),
    ("tree", [poly((12, 3), (18, 12), (15, 12), (19, 17), (5, 17), (9, 12), (6, 12)),
              line((12, 17), (12, 21))]),
    ("mountain", [poly((3, 19), (9, 8), (13, 14), (16, 10), (21, 19)),
                  circle(18, 5.5, 1.8)]),
    ("wave", ["M3,9 q3,-3.5 6,0 t6,0 t6,0", "M3,14 q3,-3.5 6,0 t6,0 t6,0",
              "M3,19 q3,-3.5 6,0 t6,0 t6,0"]),
    ("leaf", ["M5,19 C5,10 11,4.5 20,4.5 C20,13.5 14,19 5,19 Z",
              line((5, 19), (16, 8))]),
    ("drop", ["M12,3.5 C12,3.5 6,11 6,15 a6,6 0 0,0 12,0 C18,11 12,3.5 12,3.5 Z"]),
    ("flame", ["M12,3 C14,7 18,9.5 18,14 a6,6 0 0,1 -12,0 C6,10 9,8 10,5.5 "
               "C11,7.5 12,8.5 12.8,9 C12.4,6.5 12,4.8 12,3 Z"]),
    ("shield", ["M12,3.5 L19,6 V12 C19,16.5 16,19.5 12,20.5 C8,19.5 5,16.5 5,12 V6 Z",
                line((9, 12), (11.2, 14.2), (15.5, 9.5))]),
    ("lock", [rrect(5.5, 10.5, 13, 9.5, 2), "M8.5,10.5 V8 a3.5,3.5 0 0,1 7,0 v2.5",
              circle(12, 15.2, 1.5)]),
    ("key", [circle(8, 15, 4.5), line((11.2, 11.8), (20, 3)),
             line((16.5, 6.5), (19, 9)), line((13.8, 9.2), (16, 11.5))]),
    ("bell", ["M6,16 V11 a6,6 0 0,1 12,0 v5", line((4, 16), (20, 16)),
              line((10, 19.5), (14, 19.5)), circle(12, 4.5, 1.2)]),
    ("gift", [rrect(4.5, 10, 15, 4, 1), line((6, 14), (6, 20), (18, 20), (18, 14)),
              line((12, 10), (12, 20)), circle(8.8, 7, 2.2), circle(15.2, 7, 2.2)]),
    ("tag", [poly((4, 4), (12, 4), (20, 12), (12, 20), (4, 12)), circle(8.5, 8.5, 1.6)]),
    ("cart", [line((3, 5), (5.5, 5), (8, 16), (19, 16), (21, 8), (6.5, 8)),
              circle(9, 20, 1.6), circle(17.5, 20, 1.6)]),
    ("wallet", [rrect(3.5, 6.5, 17, 12, 2.5), line((3.5, 10), (20.5, 10)),
                circle(16.5, 14.8, 1.3)]),
    ("ticket", [rrect(3.5, 7, 17, 10, 2), line((14.5, 7), (14.5, 17)),
                circle(9, 12, 1.4)]),
    ("gamepad", [rrect(3, 8.5, 18, 9, 4.5), line((8, 11), (8, 15)),
                 line((6, 13), (10, 13)), circle(15.5, 11.8, 1.1),
                 circle(18, 14.2, 1.1)]),
    ("robot", [rrect(5, 8, 14, 11, 2.5), line((12, 8), (12, 4.5)),
               circle(12, 3.8, 1.2), circle(9.2, 13, 1.3), circle(14.8, 13, 1.3),
               line((9, 16.8), (15, 16.8))]),
    ("rocket", ["M12,3 C15.5,6 16.5,10.5 15.5,15 L8.5,15 C7.5,10.5 8.5,6 12,3 Z",
                circle(12, 10, 2), line((8.5, 13), (5, 18), (8.8, 17)),
                line((15.5, 13), (19, 18), (15.2, 17)), line((10.5, 18.5), (12, 21), (13.5, 18.5))]),
    ("satellite", [rrect(9.5, 9.5, 5, 5, 1), poly((3, 6), (8, 4.5), (9.5, 9), (4.5, 10.5)),
                   poly((21, 18), (16, 19.5), (14.5, 15), (19.5, 13.5)),
                   "M8,16 a6,6 0 0,0 6,6", circle(6.5, 19.5, 1.3)]),
    ("paw", [circle(7, 9, 2), circle(12, 7, 2.1), circle(17, 9, 2),
            "M12,12.5 c3.6,0 6,2.6 6,5.2 c0,1.8 -1.5,2.8 -3.4,2.3 "
            "c-1.7,-0.4 -3.5,-0.4 -5.2,0 C7.5,20.5 6,19.5 6,17.7 "
            "C6,15.1 8.4,12.5 12,12.5 Z"]),
    ("flower", [circle(12, 12, 2.2)] + [circle(12 + 4.6 * math.cos(a),
                12 + 4.6 * math.sin(a), 2.9)
                for a in [i * math.pi / 3 for i in range(6)]]),
    ("fish", ["M3,12 C7,6.5 13,5 17.5,8 L21,5.5 V18.5 L17.5,16 "
              "C13,19 7,17.5 3,12 Z", circle(8, 11, 1.2)]),
    ("grad_cap", [poly((12, 6), (22, 10.5), (12, 15), (2, 10.5)),
                  "M6.5,12.8 V17 c0,1.8 11,1.8 11,0 v-4.2",
                  line((22, 10.5), (22, 16))]),
    ("wrench", ["M14.5,5 a4.5,4.5 0 0,0 -4.3,6 L4,17.2 a2,2 0 1,0 2.8,2.8 "
                "L13,13.8 a4.5,4.5 0 0,0 6,-4.3 L15.5,13 L13,10.5 Z"]),
    ("palette", [circle(12, 12, 8.5), circle(8.5, 9.5, 1.3),
                 circle(14.5, 8, 1.3), circle(16.5, 13, 1.3),
                 circle(9, 15.5, 1.3)]),
    ("globe", [circle(12, 12, 8.5), line((3.5, 12), (20.5, 12)),
               "M12,3.5 a13,8.5 0 0,1 0,17 a13,8.5 0 0,1 0,-17"]),
    ("bed", [line((3, 18), (3, 9)), line((3, 14), (21, 14), (21, 18)),
            line((3, 18), (21, 18)), circle(7, 11.5, 2),
            line((10.5, 12.5), (21, 12.5))]),
    ("apple", ["M12,8 C10,5.8 5.8,6.2 5,10 C4.2,14 7.5,20 10,20 "
               "C11,20 13,20 14,20 C16.5,20 19.8,14 19,10 "
               "C18.2,6.2 14,5.8 12,8 Z", line((12, 8), (13.5, 4.5)),
               "M13.5,5 C15.5,3.8 18,4 19,4.2 C18.6,6.2 16,7.4 13.8,6.8"]),
]


def icon_xml(paths, color, filled):
    parts = ['<?xml version="1.0" encoding="utf-8"?>',
             '<!-- MDAuto original geometric icon (own design, v7). -->',
             '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
             '    android:width="24dp" android:height="24dp"',
             '    android:viewportWidth="24" android:viewportHeight="24">']
    for d in paths:
        if filled:
            parts.append('    <path android:pathData="%s" '
                         'android:fillColor="%s" android:strokeColor="%s" '
                         'android:strokeWidth="1.4" android:strokeLineCap="round" '
                         'android:strokeLineJoin="round"/>' % (d, color, color))
        else:
            parts.append('    <path android:pathData="%s" '
                         'android:fillColor="#00000000" android:strokeColor="%s" '
                         'android:strokeWidth="1.8" android:strokeLineCap="round" '
                         'android:strokeLineJoin="round"/>' % (d, color))
    parts.append('</vector>')
    return "\n".join(parts) + "\n"


def gen_icons():
    out_dir = os.path.join(ROOT, "res/drawable")
    names, hashes = [], set()
    for i, (name, paths) in enumerate(GLYPHS):
        for suffix, filled in [("", False), ("_fill", True)]:
            color = PALETTE[(i + (3 if filled else 0)) % len(PALETTE)]
            xml = icon_xml(paths, color, filled)
            fname = "ic_v7_%s%s.xml" % (name, suffix)
            with open(os.path.join(out_dir, fname), "w", encoding="utf-8") as f:
                f.write(xml)
            names.append(fname[:-4])
            hashes.add(hashlib.sha256(xml.encode()).hexdigest())
    assert len(hashes) == len(names), "icon contents must all differ"
    return names


# ---------------- synthesised tones (res/raw) ----------------
# name -> (notes [(freq_hz, seconds)], harmonics [(mult, gain)], gap)
TONES = {
    "mdauto_v7_calm_chime": ([(659.3, .35), (523.3, .5)], [(1, 1), (2, .35), (3, .12)], .05),
    "mdauto_v7_deep_bell": ([(261.6, 1.4)], [(1, 1), (2.76, .5), (5.4, .2)], 0),
    "mdauto_v7_soft_alarm": ([(880, .25), (880, .25), (880, .4)], [(1, 1), (2, .25)], .18),
    "mdauto_v7_urgent_alarm": ([(1174.7, .16), (880, .16)] * 4, [(1, 1), (2, .4), (3, .15)], .04),
    "mdauto_v7_chirp": ([(1568, .09), (2093, .12)], [(1, 1), (2, .2)], .03),
    "mdauto_v7_droplet": ([(1046.5, .3)], [(1, 1), (2.4, .3)], 0),
    "mdauto_v7_fanfare": ([(523.3, .18), (659.3, .18), (784, .18), (1046.5, .55)],
                          [(1, 1), (2, .45), (3, .2)], .03),
    "mdauto_v7_error_buzz": ([(196, .35), (185, .45)], [(1, 1), (2, .6), (3, .35), (4, .2)], .05),
    "mdauto_v7_sunrise_melody": ([(392, .3), (523.3, .3), (659.3, .3), (784, .7)],
                                 [(1, 1), (2, .3)], .04),
    "mdauto_v7_night_tone": ([(440, .5), (349.2, .8)], [(1, 1), (2, .22)], .08),
    "mdauto_v7_tick_double": ([(2093, .05), (2093, .05)], [(1, 1)], .09),
    "mdauto_v7_done_triad": ([(659.3, .16), (784, .16), (987.8, .45)],
                             [(1, 1), (2, .35)], .02),
}


def gen_sounds():
    out_dir = os.path.join(ROOT, "res/raw")
    rate = 22050
    total = 0
    for name, (notes, harmonics, gap) in TONES.items():
        frames = bytearray()
        for freq, dur in notes:
            n = int(rate * dur)
            for i in range(n):
                t = i / rate
                env = min(1.0, i / (rate * 0.012)) * math.exp(-2.2 * t / dur)
                # gentle pitch fall for the droplet tone
                f = freq * (1 - 0.35 * t / dur) if "droplet" in name else freq
                v = sum(g * math.sin(2 * math.pi * f * m * t)
                        for m, g in harmonics)
                v = max(-1.0, min(1.0, 0.62 * env * v))
                frames += struct.pack("<h", int(v * 32767))
            frames += b"\x00\x00" * int(rate * gap)
        path = os.path.join(out_dir, name + ".wav")
        with wave.open(path, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(rate)
            w.writeframes(bytes(frames))
        total += os.path.getsize(path)
    return len(TONES), total


# ---------------- gradient wallpapers (res/drawable) ----------------
WALLPAPERS = [  # name, start, centre, end, angle, accent
    ("dawn", "#1D3557", "#E76F9B", "#FFD166", 45, "#FFFFFF33"),
    ("dusk", "#2B2D5C", "#7B6FD6", "#F4A261", 60, "#FFFFFF2A"),
    ("ocean", "#073B4C", "#118AB2", "#2EC4B6", 90, "#FFFFFF30"),
    ("forest", "#132A13", "#31572C", "#A7C957", 45, "#FFFFFF26"),
    ("desert", "#7F4F24", "#DDA15E", "#FEFAE0", 30, "#7F4F2433"),
    ("violet", "#240046", "#5A189A", "#E76F9B", 75, "#FFFFFF2A"),
    ("teal_wave", "#0B3C49", "#2EC4B6", "#CAF0F8", 0, "#0B3C4933"),
    ("rose", "#590D22", "#C9184A", "#FFB3C6", 45, "#FFFFFF2E"),
    ("slate", "#212529", "#495057", "#ADB5BD", 90, "#FFFFFF24"),
    ("amber", "#582F0E", "#BC6C25", "#FFD166", 60, "#FFFFFF2A"),
    ("mint", "#1B4332", "#40916C", "#B7E4C7", 45, "#FFFFFF2E"),
    ("midnight", "#03071E", "#14213D", "#4EA8DE", 90, "#FFFFFF22"),
]


def gen_wallpapers():
    out_dir = os.path.join(ROOT, "res/drawable")
    names = []
    for name, start, centre, end, angle, accent in WALLPAPERS:
        xml = """<?xml version="1.0" encoding="utf-8"?>
<!-- MDAuto original gradient wallpaper (own design, v7). -->
<layer-list xmlns:android="http://schemas.android.com/apk/res/android">
    <item>
        <shape android:shape="rectangle">
            <gradient android:startColor="%s" android:centerColor="%s"
                android:endColor="%s" android:angle="%d" android:type="linear"/>
        </shape>
    </item>
    <item android:left="120dp" android:top="-80dp" android:right="-120dp" android:bottom="320dp">
        <shape android:shape="oval">
            <solid android:color="%s"/>
        </shape>
    </item>
    <item android:left="-100dp" android:top="360dp" android:right="180dp" android:bottom="-60dp">
        <shape android:shape="oval">
            <solid android:color="%s"/>
        </shape>
    </item>
</layer-list>
""" % (start, centre, end, angle, accent, accent)
        fname = "wp_v7_%s.xml" % name
        with open(os.path.join(out_dir, fname), "w", encoding="utf-8") as f:
            f.write(xml)
        names.append(fname[:-4])
    return names


# ---------------- templates (+90, originals) ----------------
NEW_TEMPLATES = []


def T(tid, name, cat, icon, desc, trigger, tparam, actions,
      needs=(), constraints=()):
    NEW_TEMPLATES.append(dict(
        id=tid, name=name, category=cat, icon=icon, description=desc,
        enabledByDefault=False, needs=list(needs),
        macro=dict(name=name, category=cat, trigger=trigger,
                   triggerParam=tparam, enabled=False, kind="macro",
                   actions=[dict(type=a[0], param=a[1],
                                 param2=a[2] if len(a) > 2 else "")
                            for a in actions],
                   constraints=[dict(type=c[0], param=c[1])
                                for c in constraints])))


# Daily / Focus
T("v7-water-reminder", "Water reminder", "Daily", "ic_v7_drop",
  "Every two hours in the daytime, a gentle nudge to drink water.",
  "interval", "120",
  [("notification", "Time for a glass of water"), ("vibrate", "120")],
  constraints=[("time_range", "08:00-21:00")])
T("v7-stand-up-break", "Stand-up break", "Daily", "ic_v7_clock",
  "Hourly reminder to stand and stretch during work hours.",
  "interval", "60",
  [("toast", "Stand up and stretch for a minute"), ("play_sound", "chime_soft")],
  constraints=[("day_of_week", "Mon,Tue,Wed,Thu,Fri"),
               ("time_range", "09:00-17:00")])
T("v7-sunrise-greeting", "Sunrise greeting", "Daily", "ic_v7_sun",
  "At sunrise, speaks the date and battery level.",
  "sunrise", "",
  [("tts", "Good morning. {day_name}, {date}. Battery {battery} percent.")],
  needs=["location (for accurate sun times)"])
T("v7-sunset-lights-down", "Sunset wind-down", "Daily", "ic_v7_moon",
  "At sunset, lowers brightness and switches to vibrate.",
  "sunset", "",
  [("brightness", "35"), ("ringer_mode", "vibrate"),
   ("toast", "Evening mode")],
  needs=["location (for accurate sun times)", "modify system settings"])
T("v7-weekday-alarm-note", "Weekday plan note", "Daily", "ic_v7_calendar",
  "Weekday mornings: posts today's date and a planning prompt.",
  "time", "07:30",
  [("notification", "{day_name} {date} - what are today's top three?")],
  constraints=[("day_of_week", "Mon,Tue,Wed,Thu,Fri")])
T("v7-weekend-slow-start", "Weekend slow start", "Daily", "ic_v7_cup",
  "Saturday and Sunday at 9:30, a calm chime and the weather-free plan.",
  "time", "09:30",
  [("play_sound", "mdauto_v7_sunrise_melody"),
   ("notification", "Slow start: {day_name}. Battery {battery}%.")],
  constraints=[("day_of_week", "Sat,Sun")])
T("v7-midnight-backup-note", "Midnight tidy note", "Daily", "ic_v7_moon_fill",
  "At 00:05 clears old notifications and logs the day rollover.",
  "time", "00:05",
  [("notification_clear", ""), ("log_action", "Day rollover {date}")],
  needs=["notification access"])
T("v7-lunch-break-dnd", "Lunch break quiet", "Focus", "ic_v7_cup_fill",
  "Weekdays at 12:30 turns on Do Not Disturb for lunch; pair with the "
  "afternoon template to turn it back off.",
  "time", "12:30", [("dnd", "on"), ("toast", "Lunch: quiet mode on")],
  needs=["dnd access"],
  constraints=[("day_of_week", "Mon,Tue,Wed,Thu,Fri")])
T("v7-afternoon-focus-off", "Afternoon focus off", "Focus", "ic_v7_check",
  "Weekdays at 13:30 turns Do Not Disturb back off after lunch.",
  "time", "13:30", [("dnd", "off"), ("toast", "Back to normal")],
  needs=["dnd access"],
  constraints=[("day_of_week", "Mon,Tue,Wed,Thu,Fri")])
T("v7-deep-work-50", "Deep work 50 minutes", "Focus", "ic_v7_bolt",
  "Manual: 50 quiet minutes, then a chime and a break prompt.",
  "manual", "",
  [("dnd", "on"), ("toast", "Deep work started"), ("wait", "3000"),
   ("dnd", "off"), ("play_sound", "mdauto_v7_done_triad"),
   ("notification", "Deep work done. Take a break.")],
  needs=["dnd access"])
T("v7-pomodoro-25", "Pomodoro 25", "Focus", "ic_v7_clock_fill",
  "Manual: one 25-minute focus block with a soft alarm at the end.",
  "manual", "",
  [("toast", "Pomodoro started"), ("wait", "1500"),
   ("play_sound", "mdauto_v7_soft_alarm"),
   ("notification", "25 minutes done. Rest 5.")])
T("v7-meeting-mode", "Meeting mode", "Focus", "ic_v7_briefcase",
  "When a calendar event starts soon: vibrate mode and a reminder.",
  "calendar_soon", "5",
  [("ringer_mode", "vibrate"), ("notification", "Meeting soon: quiet mode")],
  needs=["calendar permission"])
T("v7-reading-mode", "Reading mode", "Focus", "ic_v7_book",
  "Manual: comfortable brightness, long screen timeout, quiet ringer.",
  "manual", "",
  [("brightness", "55"), ("screen_timeout", "600"),
   ("ringer_mode", "vibrate"), ("toast", "Reading mode")],
  needs=["modify system settings"])
T("v7-study-flashcard-ping", "Study ping", "Study", "ic_v7_grad_cap",
  "Every 45 minutes in the evening, a prompt to review one topic.",
  "interval", "45",
  [("notification", "Review one topic for five minutes")],
  constraints=[("time_range", "17:00-22:00")])
T("v7-homework-start", "Homework start", "Study", "ic_v7_book_fill",
  "Weekdays at 16:00: focus prompt and Do Not Disturb.",
  "time", "16:00",
  [("dnd", "on"), ("tts", "Homework time. Start with the hardest task.")],
  needs=["dnd access"],
  constraints=[("day_of_week", "Mon,Tue,Wed,Thu,Fri")])
T("v7-language-word", "Word of the moment", "Study", "ic_v7_globe",
  "Manual: picks a random word from your list to practise. Edit the list.",
  "manual", "",
  [("random", "serendipity,harbour,lantern,meadow,quartz", "word"),
   ("dialog", "Today's word: {word}")])
T("v7-exam-countdown-note", "Exam countdown note", "Study", "ic_v7_alarm",
  "Daily 08:00 study plan note. Edit the text with your exam date.",
  "time", "08:00",
  [("notification", "Study plan: one past paper, then review mistakes.")])
# Battery / Safety
T("v7-battery-30-saver", "Battery 30 saver", "Battery", "ic_v7_battery",
  "Below 30%: dim screen, shorter timeout, warn once.",
  "battery_low", "30",
  [("brightness", "30"), ("screen_timeout", "60"),
   ("notification", "Battery {battery}% - saver settings on")],
  needs=["modify system settings"])
T("v7-battery-full-chime", "Fully charged chime", "Battery", "ic_v7_battery_fill",
  "Above 95% while charging: a soft chime so you can unplug.",
  "battery_high", "95",
  [("play_sound", "mdauto_v7_calm_chime"),
   ("notification", "Battery {battery}% - you can unplug")],
  constraints=[("charging", "")])
T("v7-charger-connected-log", "Charger log", "Battery", "ic_v7_bolt_fill",
  "Logs every charger connection with the battery level.",
  "charger_on", "",
  [("file_write", "append:charge-log.txt", "{datetime} plugged in at {battery}%\n")])
T("v7-hot-battery-warn", "Hot battery warning", "Battery", "ic_v7_thermometer",
  "If the battery gets hot, warns and dims the screen.",
  "battery_temp_above", "42",
  [("notification", "Battery is hot ({battery_temp} C). Let it cool."),
   ("brightness", "25")],
  needs=["modify system settings"])
T("v7-night-charge-quiet", "Night charge quiet", "Battery", "ic_v7_moon",
  "Charging at night: silent ringer and low brightness.",
  "charger_on", "",
  [("ringer_mode", "silent"), ("brightness", "15")],
  constraints=[("time_range", "23:00-06:00")],
  needs=["modify system settings"])
T("v7-battery-saver-note", "Battery saver note", "Battery", "ic_v7_leaf",
  "When battery saver turns on, posts what still works.",
  "battery_saver_on", "",
  [("notification", "Battery saver on. Macros keep running; background sync may pause.")])
T("v7-unplug-reminder", "Unplug reminder", "Battery", "ic_v7_check_fill",
  "When the charger is removed above 90%, confirms a full battery.",
  "charger_off", "",
  [("if_condition", "battery_gte:90"), ("toast", "Unplugged at {battery}%")])
T("v7-failed-unlock-alert", "Failed unlock alert", "Safety", "ic_v7_shield",
  "After repeated failed unlocks, takes a note and sounds an alarm tone.",
  "failed_unlock", "3",
  [("play_sound", "mdauto_v7_urgent_alarm"),
   ("file_write", "append:security-log.txt", "{datetime} failed unlock attempts\n")],
  needs=["device admin"])
T("v7-device-unlocked-greet", "Unlock greeting", "Safety", "ic_v7_lock",
  "On unlock in the morning, shows the time and battery once.",
  "device_unlocked", "",
  [("toast", "{time} - battery {battery}%")],
  constraints=[("time_range", "06:00-10:00")])
T("v7-panic-button", "Panic button", "Safety", "ic_v7_cross_fill",
  "Manual emergency button: loud tone, flashlight, and a shareable "
  "location note. Edit the message before use.",
  "manual", "",
  [("volume", "100"), ("play_sound", "mdauto_v7_urgent_alarm"),
   ("flashlight", "on"), ("share_location", "I need help. My location:")],
  needs=["location permission"])
T("v7-share-location-now", "Share my location", "Safety", "ic_v7_pin",
  "Manual: shares your current location through the share sheet.",
  "manual", "", [("share_location", "Here I am:")],
  needs=["location permission"])
T("v7-sos-sms-draft", "SOS message draft", "Safety", "ic_v7_chat",
  "Manual: prepares an SOS text with location for a number you edit in. "
  "Nothing sends until you replace the placeholder number.",
  "manual", "",
  [("force_location", "where"),
   ("send_sms", "EDIT-ME-NUMBER", "SOS - please call me. Location: {where}")],
  needs=["SMS permission", "location permission"])
T("v7-boot-ready", "Boot ready check", "Safety", "ic_v7_refresh",
  "After boot, confirms automation is alive and logs the time.",
  "device_boot", "",
  [("notification", "MDAuto is running after boot ({time})"),
   ("log_action", "Boot at {datetime}")])
# Network / Phone / Media
T("v7-home-wifi-arrive", "Home Wi-Fi arrival", "Network", "ic_v7_wifi",
  "When Wi-Fi connects, normal ringer and a welcome note. Add your SSID "
  "to the trigger parameter to limit it to home.",
  "wifi_on", "", [("ringer_mode", "normal"), ("toast", "Wi-Fi connected: {wifi_ssid}")])
T("v7-wifi-lost-note", "Wi-Fi lost note", "Network", "ic_v7_wifi_fill",
  "When Wi-Fi drops, logs the time so you can spot flaky coverage.",
  "wifi_off", "",
  [("file_write", "append:wifi-log.txt", "{datetime} Wi-Fi disconnected\n"),
   ("toast", "Wi-Fi disconnected")])
T("v7-vpn-on-note", "VPN on note", "Network", "ic_v7_shield_fill",
  "When a VPN connects, confirms it in a notification.",
  "vpn_on", "", [("notification", "VPN connected ({network_type})")])
T("v7-airplane-off-sync", "Airplane off sync", "Network", "ic_v7_plane",
  "When airplane mode turns off, syncs accounts and checks connectivity.",
  "airplane_off", "",
  [("sync_now", ""), ("connectivity_check", "", "net_state"),
   ("toast", "Back online: {net_state}")])
T("v7-data-usage-check", "Data usage check", "Network", "ic_v7_globe_fill",
  "Manual: reads recent data usage into a dialog.",
  "manual", "",
  [("data_used", "usage", "30|cellular|mb"),
   ("dialog", "Cellular data (30 days): {usage}")],
  needs=["usage access"])
T("v7-wifi-scan-list", "Wi-Fi scan list", "Network", "ic_v7_satellite",
  "Manual: scans nearby Wi-Fi networks and shows the list.",
  "manual", "",
  [("wifi_scan", "networks"), ("dialog", "Nearby networks:\n{networks}")],
  needs=["location permission"])
T("v7-connectivity-ping", "Connectivity ping", "Network", "ic_v7_pulse",
  "Manual: checks whether a site is reachable. Edit the host.",
  "manual", "",
  [("connectivity_check", "www.example.com", "ping_result"),
   ("toast", "Reachable: {ping_result}")])
T("v7-missed-call-callback", "Missed call callback note", "Phone", "ic_v7_phone",
  "On a missed call, posts a callback reminder.",
  "call_missed", "",
  [("notification", "Missed call - call back when free"),
   ("vibrate", "200")],
  needs=["phone permission"])
T("v7-call-ended-log", "Call ended log", "Phone", "ic_v7_phone_fill",
  "Logs when calls end, for a simple call diary.",
  "call_ended", "",
  [("file_write", "append:call-log.txt", "{datetime} call ended\n")],
  needs=["phone permission"])
T("v7-sms-keyword-alert", "SMS keyword alert", "Phone", "ic_v7_chat_fill",
  "When an SMS contains your keyword, sounds an alert. Edit the keyword.",
  "sms_received", "|urgent",
  [("play_sound", "mdauto_v7_chirp"),
   ("notification", "Urgent SMS received")],
  needs=["SMS permission"])
T("v7-sms-auto-reply-driving", "Driving auto-reply", "Phone", "ic_v7_car",
  "While enabled, replies to SMS senders that you are driving. "
  "Switch it on only for a drive, then off again.",
  "sms_received", "",
  [("send_sms", "{sms_sender}", "I am driving and will reply when I stop.")],
  needs=["SMS permission"])
T("v7-headphones-music", "Headphones music", "Media", "ic_v7_music",
  "Plugging in headphones starts playback at a safe volume.",
  "headset_plugged", "",
  [("volume", "45"), ("media_control", "play")])
T("v7-headphones-pause", "Headphones pause", "Media", "ic_v7_music_fill",
  "Unplugging headphones pauses playback and lowers volume.",
  "headset_unplugged", "",
  [("media_control", "pause"), ("volume", "25")])
T("v7-bluetooth-car-audio", "Car audio connect", "Media", "ic_v7_car_fill",
  "When a Bluetooth device connects, raises media volume. Add your car "
  "name to the trigger parameter.",
  "bluetooth_connected", "", [("volume", "70"), ("toast", "Bluetooth audio ready")])
T("v7-sleep-timer-music", "Sleep timer music", "Media", "ic_v7_moon",
  "Manual: plays for 30 minutes, then pauses and dims the screen.",
  "manual", "",
  [("media_control", "play"), ("wait", "1800"),
   ("media_control", "pause"), ("brightness", "15")],
  needs=["modify system settings"])
T("v7-photo-backup-note", "Photo taken note", "Media", "ic_v7_camera",
  "When a photo is taken, logs it so you remember to back up.",
  "photo_taken", "",
  [("file_write", "append:photo-log.txt", "{datetime} photo taken\n")])
T("v7-screenshot-share", "Screenshot helper", "Media", "ic_v7_camera_fill",
  "Manual: takes a screenshot after a short delay.",
  "manual", "", [("wait", "2"), ("screenshot", "")],
  needs=["accessibility"])
T("v7-voice-note-quick", "Quick voice note", "Media", "ic_v7_mic",
  "Manual: records ten seconds of audio.",
  "manual", "", [("record_audio", "10", "voice-note.m4a"),
                 ("toast", "Voice note saved")],
  needs=["microphone permission"])
T("v7-say-time-hourly", "Hourly time speaker", "Alerts", "ic_v7_bell",
  "Every hour in the daytime, speaks the time.",
  "interval", "60", [("say_time", "")],
  constraints=[("time_range", "08:00-20:00")])
T("v7-notification-digest", "Notification digest", "Alerts", "ic_v7_bell_fill",
  "Manual: collects current notifications into one dialog.",
  "manual", "",
  [("get_notifications", "digest"), ("dialog", "{digest}")],
  needs=["notification access"])
T("v7-important-app-alert", "Important app alert", "Alerts", "ic_v7_star",
  "When a chosen app posts a notification, chirps. Edit the package name.",
  "notification_posted", "com.example.app|",
  [("play_sound", "mdauto_v7_chirp"), ("vibrate", "150")],
  needs=["notification access"])
T("v7-shake-flashlight", "Shake flashlight", "Tools", "ic_v7_bolt",
  "Shake the phone to toggle the flashlight.",
  "shake", "", [("flashlight", "")])
T("v7-flip-silence", "Flip to silence", "Tools", "ic_v7_cross",
  "Flip the phone face down to silence the ringer.",
  "flip_face_down", "", [("ringer_mode", "silent"), ("vibrate", "100")])
T("v7-flip-restore", "Flip back restore", "Tools", "ic_v7_check",
  "Flip face up to restore the normal ringer.",
  "flip_face_up", "", [("ringer_mode", "normal")])
T("v7-clipboard-to-file", "Clipboard to file", "Tools", "ic_v7_tag",
  "Manual: appends the clipboard to a notes file with a timestamp.",
  "manual", "",
  [("file_write", "append:clips.txt", "{datetime} {clipboard}\n"),
   ("toast", "Clipboard saved")])
T("v7-qr-from-clipboard", "QR from clipboard", "Tools", "ic_v7_tag_fill",
  "Manual: makes a QR code from the clipboard text (needs Python qrcode).",
  "manual", "",
  [("qr_generate", "{clipboard}", "qr_path"),
   ("toast", "QR saved: {qr_path}")],
  needs=["terminal set up + Python qrcode"])
T("v7-dice-roll", "Dice roll", "Tools", "ic_v7_star_fill",
  "Manual: rolls a six-sided die.",
  "manual", "",
  [("random", "1-6", "die"), ("dialog", "You rolled {die}")])
T("v7-coin-flip", "Coin flip", "Tools", "ic_v7_star",
  "Manual: flips a coin.",
  "manual", "",
  [("random", "Heads,Tails", "coin"), ("dialog", "{coin}")])
T("v7-password-maker", "Password maker", "Tools", "ic_v7_key",
  "Manual: generates a random password in the terminal and copies it. "
  "Review it before use.",
  "manual", "",
  [("shell", "head -c 18 /dev/urandom | base64 | tr -d '\\n'", "pw"),
   ("clipboard", "{pw}"), ("toast", "Password copied to clipboard")],
  needs=["terminal set up"])
# Location / Terminal / Work / Travel / Home / Health / Car
T("v7-arrive-home", "Arrive home", "Location", "ic_v7_home",
  "Entering your home radius: normal ringer and Wi-Fi on. Edit the "
  "coordinates and radius first.",
  "location_enter", "35.6892,51.3890,200",
  [("wifi_toggle", "on"), ("ringer_mode", "normal"),
   ("notification", "Welcome home")],
  needs=["background location"])
T("v7-leave-home", "Leave home", "Location", "ic_v7_pin_fill",
  "Leaving your home radius: vibrate mode and a checklist note. Edit "
  "the coordinates first.",
  "location_exit", "35.6892,51.3890,200",
  [("ringer_mode", "vibrate"),
   ("notification", "Keys, wallet, phone?")],
  needs=["background location"])
T("v7-arrive-work", "Arrive at work", "Work", "ic_v7_briefcase_fill",
  "Entering the work radius: vibrate mode. Edit the coordinates first.",
  "location_enter", "35.7000,51.4000,250",
  [("ringer_mode", "vibrate"), ("toast", "At work: quiet mode")],
  needs=["background location"])
T("v7-leave-work", "Leave work", "Work", "ic_v7_arrow_right",
  "Leaving the work radius: normal ringer and a wrap-up note.",
  "location_exit", "35.7000,51.4000,250",
  [("ringer_mode", "normal"), ("notification", "Workday done")],
  needs=["background location"])
T("v7-workday-start", "Workday start", "Work", "ic_v7_briefcase",
  "Weekdays 08:55: opens your mail app placeholder and posts the plan. "
  "Edit the package name.",
  "time", "08:55",
  [("notification", "Workday start: check calendar and inbox"),
   ("open_app", "com.example.mail")],
  constraints=[("day_of_week", "Mon,Tue,Wed,Thu,Fri")])
T("v7-workday-end-log", "Workday end log", "Work", "ic_v7_check",
  "Weekdays 17:30: appends an end-of-day line to a work log.",
  "time", "17:30",
  [("file_write", "append:work-log.txt", "{date} done at {time}\n"),
   ("toast", "Work log updated")],
  constraints=[("day_of_week", "Mon,Tue,Wed,Thu,Fri")])
T("v7-terminal-disk-check", "Terminal disk check", "Terminal", "ic_v7_robot",
  "Manual: shows free space from the embedded terminal.",
  "manual", "",
  [("shell", "df -h . | tail -1", "disk"), ("dialog", "{disk}")],
  needs=["terminal set up"])
T("v7-terminal-python-hello", "Python hello", "Terminal", "ic_v7_robot_fill",
  "Manual: runs a tiny Python script and shows the output.",
  "manual", "",
  [("python", "import datetime; print('Hello from Python', datetime.date.today())", "out"),
   ("dialog", "{out}")],
  needs=["terminal set up + Python installed"])
T("v7-terminal-backup-notes", "Backup notes zip", "Terminal", "ic_v7_wallet",
  "Manual: zips the MDAuto download folder notes into a dated archive "
  "via the terminal. Edit paths if needed.",
  "manual", "",
  [("shell", "cd ~/storage/downloads/MDAuto 2>/dev/null || cd /sdcard/Download/MDAuto; zip -r notes-backup-$(date +%F).zip *.txt 2>/dev/null; echo done", "out"),
   ("toast", "Backup: {out}")],
  needs=["terminal set up"])
T("v7-terminal-weather-curl", "Weather via terminal", "Terminal", "ic_v7_cloud",
  "Manual: fetches a one-line weather summary with curl. Edit the city.",
  "manual", "",
  [("shell", "curl -s 'wttr.in/Tehran?format=3'", "wx"),
   ("notification", "{wx}")],
  needs=["terminal set up", "internet"])
T("v7-terminal-ping-router", "Ping router", "Terminal", "ic_v7_pulse_fill",
  "Manual: pings the router and shows the result. Edit the address.",
  "manual", "",
  [("shell", "ping -c 3 192.168.1.1 | tail -2", "ping_out"),
   ("dialog", "{ping_out}")],
  needs=["terminal set up"])
T("v7-flight-mode-trip", "Trip flight mode helper", "Travel", "ic_v7_plane_fill",
  "Manual before a flight: airplane mode on, brightness down, note saved.",
  "manual", "",
  [("set_airplane_mode", "on"), ("brightness", "30"),
   ("notification", "Flight mode on. Enjoy the trip!")],
  needs=["modify system settings"])
T("v7-landed-helper", "Landed helper", "Travel", "ic_v7_pin",
  "Manual after landing: airplane mode off, sync, time check.",
  "manual", "",
  [("set_airplane_mode", "off"), ("sync_now", ""),
   ("toast", "Welcome back. Local time {time}")],
  needs=["modify system settings"])
T("v7-travel-phrase", "Travel phrase speaker", "Travel", "ic_v7_globe",
  "Manual: speaks a helpful phrase. Edit the text and language.",
  "manual", "",
  [("tts", "Hello, thank you very much. Where is the station?")])
T("v7-hotel-wifi-note", "Hotel Wi-Fi note", "Travel", "ic_v7_wifi",
  "When Wi-Fi connects while travelling, logs the network name.",
  "wifi_on", "",
  [("file_write", "append:travel-log.txt", "{datetime} Wi-Fi {wifi_ssid}\n")])
T("v7-home-evening-scene", "Home evening scene", "Home", "ic_v7_home_fill",
  "Daily 19:00: warm brightness and normal ringer for the evening.",
  "time", "19:00",
  [("brightness", "60"), ("ringer_mode", "normal"),
   ("toast", "Evening at home")],
  needs=["modify system settings"])
T("v7-home-night-scene", "Home night scene", "Home", "ic_v7_bed",
  "Daily 23:00: dim, silent, Do Not Disturb for the night.",
  "time", "23:00",
  [("brightness", "12"), ("ringer_mode", "silent"), ("dnd", "on")],
  needs=["dnd access", "modify system settings"])
T("v7-home-morning-scene", "Home morning scene", "Home", "ic_v7_sun_fill",
  "Daily 07:00: brightness up, DND off, greeting.",
  "time", "07:00",
  [("dnd", "off"), ("brightness", "80"),
   ("tts", "Good morning. It is {day_name}.")],
  needs=["dnd access", "modify system settings"])
T("v7-door-nfc-note", "NFC door note", "Home", "ic_v7_key_fill",
  "Scanning an NFC tag logs the arrival and plays a chime.",
  "nfc_tag", "",
  [("play_sound", "mdauto_v7_droplet"),
   ("file_write", "append:door-log.txt", "{datetime} NFC tag scanned\n")],
  needs=["NFC"])
T("v7-medicine-reminder", "Medicine reminder", "Health", "ic_v7_plus",
  "Twice-daily style reminder at 09:00. Edit the time and text; add a "
  "second copy for another dose.",
  "time", "09:00",
  [("notification", "Medicine time"), ("play_sound", "mdauto_v7_calm_chime"),
   ("vibrate", "300")])
T("v7-walk-reminder", "Walk reminder", "Health", "ic_v7_heart",
  "Every three hours in the daytime, a short walk prompt.",
  "interval", "180",
  [("notification", "Time for a short walk")],
  constraints=[("time_range", "08:00-20:00")])
T("v7-eye-rest-2020", "Eye rest 20-20-20", "Health", "ic_v7_star",
  "Every 20 minutes at the screen: look far away for 20 seconds.",
  "interval", "20",
  [("toast", "Look at something far away for 20 seconds")],
  constraints=[("time_range", "09:00-21:00"), ("screen_on", "")])
T("v7-sleep-wind-down", "Sleep wind-down", "Health", "ic_v7_bed_fill",
  "Daily 22:15: dim screen, silent mode, and a breathing prompt.",
  "time", "22:15",
  [("brightness", "10"), ("ringer_mode", "silent"),
   ("notification", "Wind down: breathe slowly, screens away soon")],
  needs=["modify system settings"])
T("v7-car-connected", "Car connected", "Car", "ic_v7_car",
  "When the car Bluetooth connects: volume up and navigation note. Add "
  "your car name to the trigger parameter.",
  "bluetooth_connected", "",
  [("volume", "80"), ("toast", "Car connected. Drive safely")])
T("v7-car-parked-note", "Parked note", "Car", "ic_v7_pin",
  "Manual: saves where you parked (location into a note).",
  "manual", "",
  [("force_location", "parked"),
   ("file_write", "parked.txt", "{datetime} {parked}\n"),
   ("toast", "Parking spot saved")],
  needs=["location permission"])
T("v7-car-fuel-log", "Fuel log", "Car", "ic_v7_tag",
  "Manual: appends a fuel stop line; edit the text with litres/price.",
  "manual", "",
  [("file_write", "append:fuel-log.txt", "{date} fuel stop\n"),
   ("toast", "Fuel log updated")])
T("v7-usb-connected-note", "USB connected note", "Tools", "ic_v7_bolt",
  "When USB connects, shows battery and storage state.",
  "usb_connected", "",
  [("toast", "USB connected. Battery {battery}%, free {free_storage_mb} MB")])
T("v7-app-installed-note", "App installed note", "Alerts", "ic_v7_plus_fill",
  "When an app is installed, logs it for your records.",
  "app_installed", "",
  [("file_write", "append:app-log.txt", "{datetime} app installed\n")])
T("v7-dark-theme-evening", "Dark theme evening note", "Daily", "ic_v7_moon_fill",
  "When dark theme turns on, lowers brightness a little.",
  "dark_theme_on", "", [("brightness", "40")],
  needs=["modify system settings"])
T("v7-light-sensor-night", "Dark room dimmer", "Home", "ic_v7_drop_fill",
  "When ambient light falls very low, dims the screen.",
  "light_below", "5", [("brightness", "15")],
  needs=["modify system settings"])
T("v7-where-am-i", "Where am I", "Location", "ic_v7_compass",
  "Manual: shows your current coordinates and copies them.",
  "manual", "",
  [("force_location", "here"), ("clipboard", "{here}"),
   ("dialog", "You are at {here} (copied)")],
  needs=["location permission"])


def gen_templates(items):
    path = os.path.join(ROOT, "assets/templates.json")
    with open(path, encoding="utf-8") as f:
        data = json.load(f)
    valid = {k: set() for k in range(3)}
    for it in items:
        valid[it["kind"]].add(it["id"])
    drawables = {fn[:-4] for fn in os.listdir(os.path.join(ROOT, "res/drawable"))
                 if fn.endswith(".xml")}
    for t in NEW_TEMPLATES:
        m = t["macro"]
        assert m["trigger"] in valid[0], t["id"]
        assert t["icon"] in drawables, (t["id"], t["icon"])
        assert t["enabledByDefault"] is False and m["enabled"] is False
        for a in m["actions"]:
            assert a["type"] in valid[1], (t["id"], a["type"])
        for c in m["constraints"]:
            assert c["type"] in valid[2], (t["id"], c["type"])
    new_by_id = {t["id"]: t for t in NEW_TEMPLATES}
    assert len(new_by_id) == len(NEW_TEMPLATES)
    merged, seen = [], set()
    for t in data["templates"]:  # keep existing order; refresh ours in place
        merged.append(new_by_id.get(t["id"], t))
        seen.add(t["id"])
    for t in NEW_TEMPLATES:
        if t["id"] not in seen:
            merged.append(t)
    ids = [t["id"] for t in merged]
    assert len(ids) == len(set(ids)), "duplicate template id"
    data["templates"] = merged
    data["version"] = 2
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=1)
        f.write("\n")
    return len(merged), os.path.getsize(path)


# ---------------- help guides (assets/help/{en,fa}/) ----------------
TOPICS = [
    ("getting-started", "Getting started", "شروع کار",
     "A macro has four parts: a name, a **trigger** (when), **actions** "
     "(what, top to bottom) and optional **constraints** (only if).\n\n"
     "1. Start from a template or tap New macro.\n"
     "2. Pick a trigger and set its parameter.\n"
     "3. Add actions; use {variables} inside text parameters.\n"
     "4. Add constraints if the macro should only run sometimes.\n"
     "5. Save, test-run, then switch it on.\n\n"
     "Test runs ignore constraints on purpose, so you can check the "
     "actions safely. Templates are added switched off.",
     "ماکرو چهار بخش دارد: نام، **تریگر** (کی)، **اکشن‌ها** (چه، از بالا "
     "به پایین) و **محدودیت‌های** اختیاری (فقط اگر).\n\n"
     "۱. از یک قالب شروع کنید یا روی ماکروی جدید بزنید.\n"
     "۲. تریگر را انتخاب و پارامترش را تنظیم کنید.\n"
     "۳. اکشن‌ها را اضافه کنید؛ در پارامترهای متنی از {متغیر} استفاده کنید.\n"
     "۴. اگر ماکرو فقط گاهی باید اجرا شود محدودیت اضافه کنید.\n"
     "۵. ذخیره کنید، آزمایشی اجرا کنید و بعد روشنش کنید.\n\n"
     "اجرای آزمایشی عمداً محدودیت‌ها را نادیده می‌گیرد تا اکشن‌ها را امن "
     "بررسی کنید. قالب‌ها خاموش اضافه می‌شوند."),
    ("variables-and-magic-text", "Variables and magic text",
     "متغیرها و متن جادویی",
     "Write `{name}` in any parameter and MDAuto substitutes the current "
     "value when the action runs.\n\n"
     "- Your variables: created by Set variable / Math, edited in the "
     "Variables screen. Paths like `user.name` and `items[0]` work.\n"
     "- Built-in values: `{battery}`, `{date}`, `{time}`, `{wifi_ssid}`, "
     "`{clipboard}`, `{device_model}` and many more (see the magic-text "
     "strings / Variables help).\n"
     "- Trigger values: some triggers supply extras such as "
     "`{sms_sender}` and `{sms_body}`.\n"
     "- Comparisons use `name|op|value` with ==, !=, contains, >, <, "
     ">=, <=.",
     "در هر پارامتری `{name}` بنویسید و MDAuto هنگام اجرای اکشن مقدار "
     "فعلی را جایگزین می‌کند.\n\n"
     "- متغیرهای شما: با «تنظیم متغیر» و «ریاضی» ساخته و در صفحه متغیرها "
     "ویرایش می‌شوند. مسیرهایی مثل `user.name` و `items[0]` کار می‌کنند.\n"
     "- مقدارهای داخلی: `{battery}`، `{date}`، `{time}`، `{wifi_ssid}`، "
     "`{clipboard}`، `{device_model}` و خیلی‌های دیگر.\n"
     "- مقدارهای تریگر: بعضی تریگرها مقدار اضافه می‌دهند مثل "
     "`{sms_sender}` و `{sms_body}`.\n"
     "- مقایسه‌ها با قالب `name|op|value` و عملگرهای == و != و contains "
     "و > و < و >= و <= انجام می‌شوند."),
    ("templates", "Templates", "قالب‌ها",
     "The template library is a set of ready-made macros grouped by "
     "category (Daily, Battery, Network, Phone, Media, Focus, Location, "
     "Terminal, Tools, Safety, Alerts, Work, Travel, Home, Health, "
     "Study, Car).\n\n"
     "- Adding a template copies it switched off.\n"
     "- Entries list what they need (permissions or terminal setup).\n"
     "- Some contain placeholders: coordinates, a package name, a phone "
     "number or a keyword. Edit those before switching the macro on.\n"
     "- After adding, it is your macro: rename, re-categorise and edit "
     "freely.",
     "کتابخانه قالب‌ها مجموعه‌ای از ماکروهای آماده در دسته‌های مختلف است "
     "(روزانه، باتری، شبکه، تلفن، رسانه، تمرکز، مکان، ترمینال، ابزارها، "
     "ایمنی، هشدارها، کار، سفر، خانه، سلامت، مطالعه، خودرو).\n\n"
     "- افزودن قالب آن را خاموش کپی می‌کند.\n"
     "- هر قالب نیازهایش را می‌نویسد (مجوز یا راه‌اندازی ترمینال).\n"
     "- بعضی‌ها جای‌نگهدار دارند: مختصات، نام پکیج، شماره تلفن یا "
     "کلیدواژه. پیش از روشن کردن ویرایششان کنید.\n"
     "- بعد از افزودن، ماکروی شماست: نام و دسته و جزئیات را آزادانه "
     "تغییر دهید."),
    ("terminal-and-python", "Terminal and Python", "ترمینال و پایتون",
     "The Termux tab is a real Linux terminal inside MDAuto.\n\n"
     "- Shell and Python actions run commands and can save output into "
     "a variable.\n"
     "- Install packages in the terminal first (for example Python, or "
     "the qrcode package for the QR action).\n"
     "- Shared storage lets macros and the terminal exchange files in "
     "Download/MDAuto; relative file paths in actions point there.\n"
     "- Long commands: keep them short or run them in the terminal tab "
     "to see errors directly.",
     "زبانه ترمینال یک ترمینال واقعی لینوکس داخل MDAuto است.\n\n"
     "- اکشن‌های شل و پایتون فرمان اجرا می‌کنند و می‌توانند خروجی را در "
     "متغیر ذخیره کنند.\n"
     "- بسته‌ها را اول در ترمینال نصب کنید (مثلاً پایتون، یا بسته qrcode "
     "برای اکشن QR).\n"
     "- حافظه مشترک می‌گذارد ماکروها و ترمینال در Download/MDAuto فایل "
     "رد و بدل کنند؛ مسیرهای نسبی اکشن‌ها به آنجا اشاره می‌کنند.\n"
     "- فرمان‌های طولانی را کوتاه نگه دارید یا در زبانه ترمینال اجرا "
     "کنید تا خطاها را مستقیم ببینید."),
    ("permissions", "Permissions", "مجوزها",
     "Each permission unlocks a family of triggers or actions; grant "
     "only what your macros use.\n\n"
     "- Accessibility: UI clicks, screen reading, screenshots, lock.\n"
     "- Notification access: notification triggers and actions.\n"
     "- Usage access: app-launched and foreground-app checks.\n"
     "- Overlay: floating button/text and dimming.\n"
     "- Modify system settings: brightness, timeout, rotation.\n"
     "- DND access, device admin, exact alarms, battery-optimisation "
     "exemption: as labelled on the Permissions screen.\n\n"
     "If a macro does nothing, check the run log first: it names the "
     "constraint or permission that blocked it.",
     "هر مجوز خانواده‌ای از تریگرها یا اکشن‌ها را باز می‌کند؛ فقط آنچه "
     "ماکروهایتان لازم دارند بدهید.\n\n"
     "- دسترس‌پذیری: کلیک رابط کاربری، خواندن صفحه، اسکرین‌شات، قفل.\n"
     "- دسترسی اعلان: تریگرها و اکشن‌های اعلان.\n"
     "- دسترسی استفاده: تشخیص باز شدن برنامه و برنامه پیش‌زمینه.\n"
     "- لایه شناور: دکمه/متن شناور و کم‌نور کردن.\n"
     "- تغییر تنظیمات سیستم: روشنایی، مهلت صفحه، چرخش.\n"
     "- دسترسی مزاحم نشوید، مدیر دستگاه، هشدار دقیق و معافیت بهینه‌سازی "
     "باتری: همان‌طور که در صفحه مجوزها نوشته شده.\n\n"
     "اگر ماکرویی کاری نمی‌کند اول گزارش اجرا را ببینید: محدودیت یا "
     "مجوزی را که جلویش را گرفته نام می‌برد."),
    ("backup-and-import", "Backup and import", "پشتیبان و وارد کردن",
     "- Export saves macros, action blocks and variables to one file.\n"
     "- Import shows a conversion report: what converted directly, what "
     "was imported disabled with its original preserved.\n"
     "- Keep a dated backup before big edits; automatic backup can do "
     "this for you (Settings).\n"
     "- Restoring a backup replaces current macros, so export first if "
     "you are unsure.",
     "- صادر کردن ماکروها، بلوک‌های اکشن و متغیرها را در یک فایل ذخیره "
     "می‌کند.\n"
     "- وارد کردن گزارش تبدیل نشان می‌دهد: چه مستقیم تبدیل شد و چه "
     "غیرفعال با اصلش وارد شد.\n"
     "- پیش از ویرایش‌های بزرگ پشتیبان تاریخ‌دار نگه دارید؛ پشتیبان‌گیری "
     "خودکار در تنظیمات این کار را می‌کند.\n"
     "- بازیابی پشتیبان ماکروهای فعلی را جایگزین می‌کند، پس اگر مطمئن "
     "نیستید اول صادر کنید."),
    ("sounds-and-wallpapers", "Sounds and wallpapers", "صداها و والپیپرها",
     "MDAuto ships its own synthesised tones (chimes, bells, alarms, "
     "notification pops and melodies) and gradient wallpapers, so "
     "macros work without downloads.\n\n"
     "- Play sound accepts a bundled tone name, ringtone/notification/"
     "alarm, or an audio file path.\n"
     "- Set wallpaper accepts an image path or URL; the built-in "
     "wp_v7_* gradients are listed in Settings.\n"
     "- Change app/notification icon actions use MDAuto's own icon set.",
     "MDAuto آهنگ‌های ساخته‌شده خودش (زنگ، هشدار، صدای اعلان و ملودی) و "
     "والپیپرهای گرادیانی دارد تا ماکروها بدون دانلود کار کنند.\n\n"
     "- اکشن پخش صدا نام آهنگ داخلی، ringtone/notification/alarm یا مسیر "
     "فایل صوتی می‌گیرد.\n"
     "- اکشن تنظیم والپیپر مسیر تصویر یا نشانی می‌گیرد؛ گرادیان‌های "
     "داخلی wp_v7_* در تنظیمات فهرست شده‌اند.\n"
     "- اکشن‌های تغییر آیکون برنامه/اعلان از مجموعه آیکون خود MDAuto "
     "استفاده می‌کنند."),
    ("troubleshooting", "Troubleshooting", "رفع اشکال",
     "Macro did not run?\n\n"
     "1. Master automation switch on? Macro switched on?\n"
     "2. Run log: a skipped entry names the failing constraint.\n"
     "3. Battery optimisation can delay background triggers; exempt "
     "MDAuto if timing matters.\n"
     "4. Permission-gated items (accessibility, notification access, "
     "usage, overlay) need their access granted.\n"
     "5. Test-run the macro: if actions work manually, the trigger or "
     "a constraint is the issue; if not, read the action results.\n"
     "6. Placeholders from templates (coordinates, package names, "
     "numbers) must be edited before use.",
     "ماکرو اجرا نشد؟\n\n"
     "۱. کلید اصلی اتوماسیون روشن است؟ خود ماکرو روشن است؟\n"
     "۲. گزارش اجرا: ورودی ردشده محدودیت ناموفق را نام می‌برد.\n"
     "۳. بهینه‌سازی باتری می‌تواند تریگرهای پس‌زمینه را عقب بیندازد؛ اگر "
     "زمان‌بندی مهم است MDAuto را معاف کنید.\n"
     "۴. موارد نیازمند مجوز (دسترس‌پذیری، اعلان، استفاده، لایه) باید "
     "دسترسی‌شان داده شده باشد.\n"
     "۵. ماکرو را آزمایشی اجرا کنید: اگر اکشن‌ها دستی کار می‌کنند مشکل "
     "تریگر یا محدودیت است؛ وگرنه نتیجه اکشن‌ها را بخوانید.\n"
     "۶. جای‌نگهدارهای قالب‌ها (مختصات، نام پکیج، شماره) پیش از استفاده "
     "باید ویرایش شوند."),
]


def gen_help(items):
    en_strings = gs.existing_strings("values")
    fa_strings = gs.existing_strings("values-fa")
    cats = []
    for it in items:
        if it["cat"] not in cats:
            cats.append(it["cat"])
    written = []
    for lang in ("en", "fa"):
        out_dir = os.path.join(ROOT, "assets/help", lang)
        os.makedirs(out_dir, exist_ok=True)
        strings = en_strings if lang == "en" else fa_strings
        for cat in cats:
            title = strings.get("cat_" + cat,
                                "Other" if lang == "en" else "سایر")
            in_cat = [it for it in items if it["cat"] == cat]
            lines = ["# %s" % title, ""]
            if lang == "en":
                lines.append("MDAuto category guide: %d triggers, %d "
                             "actions, %d constraints. Parameters follow "
                             "the editor hints; {variables} work in text "
                             "parameters." % tuple(
                                 sum(1 for i in in_cat if i["kind"] == k)
                                 for k in range(3)))
            else:
                lines.append("راهنمای دسته MDAuto: %d تریگر، %d اکشن، %d "
                             "محدودیت. پارامترها طبق راهنمای ویرایشگرند و "
                             "{متغیر} در پارامترهای متنی کار می‌کند." % tuple(
                                 sum(1 for i in in_cat if i["kind"] == k)
                                 for k in range(3)))
            for kind in range(3):
                group = [it for it in in_cat if it["kind"] == kind]
                if not group:
                    continue
                head = (["Triggers", "Actions", "Constraints"] if lang == "en"
                        else ["تریگرها", "اکشن‌ها", "محدودیت‌ها"])[kind]
                lines += ["", "## %s" % head, ""]
                for it in group:
                    if lang == "en":
                        lines.append("- **%s** (`%s`) — %s" % (
                            it["en"], it["id"], gs.en_desc(it)))
                    else:
                        lines.append("- **%s** (`%s`) — %s" % (
                            gs.fa_name(it), it["id"], gs.fa_desc(it)))
            path = os.path.join(out_dir, "category-%s.md" % cat.replace("_", "-"))
            with open(path, "w", encoding="utf-8") as f:
                f.write("\n".join(lines) + "\n")
            written.append(path)
        for slug, title_en, title_fa, body_en, body_fa in TOPICS:
            title = title_en if lang == "en" else title_fa
            body = body_en if lang == "en" else body_fa
            path = os.path.join(out_dir, slug + ".md")
            with open(path, "w", encoding="utf-8") as f:
                f.write("# %s\n\n%s\n" % (title, body))
            written.append(path)
    # index
    lines = ["# MDAuto help index", "",
             "Category guides and topic guides in English (en/) and "
             "Persian (fa/). The original single-file guides en.md and "
             "fa.md remain alongside.", ""]
    for lang in ("en", "fa"):
        lines.append("## %s" % lang)
        for p in sorted(written):
            if os.sep + lang + os.sep in p:
                lines.append("- %s/%s" % (lang, os.path.basename(p)))
        lines.append("")
    index = os.path.join(ROOT, "assets/help/index.md")
    with open(index, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))
    written.append(index)
    return written


def main():
    items = gs.parse_items()
    icons = gen_icons()
    wallpapers = gen_wallpapers()
    n_sounds, sound_bytes = gen_sounds()
    n_templates, template_bytes = gen_templates(items)
    help_files = gen_help(items)
    drawable = os.listdir(os.path.join(ROOT, "res/drawable"))
    raw = os.listdir(os.path.join(ROOT, "res/raw"))
    print("icons: +%d ic_v7_* (drawable files total %d, ic_*.xml %d)"
          % (len(icons), len(drawable),
             sum(1 for f in drawable if f.startswith("ic_") and f.endswith(".xml"))))
    print("wallpapers: +%d wp_v7_*" % len(wallpapers))
    print("sounds: +%d mdauto_v7_* (%d bytes; res/raw total %d files)"
          % (n_sounds, sound_bytes, len(raw)))
    print("templates: %d total (%d bytes)" % (n_templates, template_bytes))
    print("help: %d files (%d bytes)" % (
        len(help_files), sum(os.path.getsize(p) for p in help_files)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
