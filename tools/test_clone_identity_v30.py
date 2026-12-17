#!/usr/bin/env python3
"""v30 clone identity test.

1) Migration fixture: simulates a pre-v30 install (registry +
   records + clone/external/webview dirs keyed by the legacy
   suffixed name, Telegram clone with data/logs/internet/icon)
   and runs a faithful port of VirtualClone.migrateLegacyIdentity
   twice. Asserts: opaque key, data preserved byte-for-byte,
   idempotent, no legacy string left in registry/records/meta or
   dir names, legacy alias resolves by orig+number.
2) Static source checks: no identity generation with the legacy
   suffix, info dialog shows only original specs, presented
   dataDir, signature hash persisted, opaque key generator.
"""
import hashlib, json, os, re, shutil, sys, tempfile

ROOT = os.path.join(os.path.dirname(__file__), "..")
fails = []
def check(name, cond):
    print(("PASS " if cond else "FAIL ") + name)
    if not cond: fails.append(name)

# ---------- migration port (mirrors the Java algorithm) ----------
def legacy_number(id_, orig):
    p = orig + ".clone"
    if not id_.startswith(p): return -1
    try: return int(id_[len(p):])
    except ValueError: return -1

def migrated_key(legacy, seed):
    d = hashlib.sha256(f"{legacy}|{seed}".encode()).digest()
    return "slot_" + d[:8].hex()

def move_dir(frm, to):
    if not os.path.exists(frm) or frm == to: return
    if not os.path.exists(to):
        os.makedirs(os.path.dirname(to), exist_ok=True)
        os.rename(frm, to); return
    for k in os.listdir(frm):
        src, dst = os.path.join(frm, k), os.path.join(to, k)
        if os.path.isdir(src): move_dir(src, dst)
        elif not os.path.exists(dst): shutil.copyfile(src, dst); os.remove(src)
        else: os.remove(src)
    os.rmdir(frm)

def migrate(base):
    clones = os.path.join(base, "files/virtual/clones")
    reg_path = os.path.join(base, "files/virtual/registry.json")
    rec_path = os.path.join(base, "records.json")
    renamed = {}
    def rename_storage(frm, to):
        move_dir(os.path.join(clones, frm), os.path.join(clones, to))
        move_dir(os.path.join(base, "external/virtual", frm),
                 os.path.join(base, "external/virtual", to))
        move_dir(os.path.join(base, "data", "app_webview_vclone_" + frm),
                 os.path.join(base, "data", "app_webview_vclone_" + to))
    reg = json.load(open(reg_path)) if os.path.exists(reg_path) else []
    changed = False
    for r in reg:
        n = legacy_number(r["clone"], r["orig"])
        if n <= 0: continue
        key = migrated_key(r["clone"], r.get("installedAt", 0))
        rename_storage(r["clone"], key)
        renamed[r["clone"]] = key
        r["clone"], r["number"] = key, n
        meta = os.path.join(clones, key, "meta.json")
        if os.path.exists(os.path.join(clones, key)):
            json.dump(r, open(meta, "w"))
        changed = True
    if changed: json.dump(reg, open(reg_path, "w"))
    if os.path.isdir(clones):
        for d in os.listdir(clones):
            meta = os.path.join(clones, d, "meta.json")
            if not os.path.exists(meta): continue
            r = json.load(open(meta))
            n = legacy_number(r["clone"], r["orig"])
            if n <= 0: continue
            key = renamed.get(r["clone"],
                              migrated_key(r["clone"],
                                           r.get("installedAt", 0)))
            rename_storage(r["clone"], key)
            r["clone"], r["number"] = key, n
            json.dump(r, open(os.path.join(clones, key, "meta.json"), "w"))
            renamed[r["clone"]] = key
    records = json.load(open(rec_path)) if os.path.exists(rec_path) else []
    changed = False
    for r in records:
        n = legacy_number(r["clone"], r["orig"])
        if n <= 0: continue
        key = renamed.get(r["clone"],
                          migrated_key(r["clone"], r.get("created", 0)))
        if r["clone"] not in renamed:
            rename_storage(r["clone"], key); renamed[r["clone"]] = key
        r["clone"], r["number"] = key, n
        changed = True
    if changed: json.dump(records, open(rec_path, "w"))
    return renamed

# ---------- fixture: pre-v30 Telegram clone ----------
base = tempfile.mkdtemp(prefix="v30fixture-")
LEG = "org.telegram.messenger.clone1"
cdir = os.path.join(base, "files/virtual/clones", LEG)
for sub in ["apk", "files", "databases", "shared_prefs", "logs", "cache"]:
    os.makedirs(os.path.join(cdir, sub))
files = {
    "apk/base.apk": b"APKBYTES", "files/tdata.bin": b"SESSION-DATA",
    "databases/cache4.db": b"DB", "shared_prefs/main.xml": b"<map/>",
    "logs/general.log": b"log line\n", "internet.txt": b"off",
    "icon.png": b"PNG",
}
for rel, data in files.items():
    open(os.path.join(cdir, rel), "wb").write(data)
entry = {"clone": LEG, "orig": "org.telegram.messenger",
         "label": "Telegram+", "slot": 0, "installedAt": 12345,
         "versionName": "11.0", "versionCode": 1,
         "origDataDir": "/data/user/0/org.telegram.messenger"}
json.dump(entry, open(os.path.join(cdir, "meta.json"), "w"))
os.makedirs(os.path.join(base, "files/virtual"), exist_ok=True)
json.dump([entry], open(os.path.join(base,
          "files/virtual/registry.json"), "w"))
json.dump([{"orig": "org.telegram.messenger", "clone": LEG,
            "label": "Telegram+", "hue": 40, "created": 999}],
          open(os.path.join(base, "records.json"), "w"))
os.makedirs(os.path.join(base, "external/virtual", LEG, "files"))
open(os.path.join(base, "external/virtual", LEG, "files/doc.txt"),
     "w").write("doc")
os.makedirs(os.path.join(base, "data", "app_webview_vclone_" + LEG))
open(os.path.join(base, "data", "app_webview_vclone_" + LEG,
                  "Cookies"), "w").write("c")

renamed = migrate(base)
key = renamed[LEG]
check("opaque key shape", re.fullmatch(r"slot_[0-9a-f]{16}", key) is not None)
newdir = os.path.join(base, "files/virtual/clones", key)
check("clone dir renamed", os.path.isdir(newdir)
      and not os.path.exists(cdir))
for rel, data in files.items():
    p = os.path.join(newdir, rel)
    check("preserved " + rel,
          os.path.exists(p) and open(p, "rb").read() == data)
check("external preserved", open(os.path.join(
    base, "external/virtual", key, "files/doc.txt")).read() == "doc")
check("webview preserved", open(os.path.join(
    base, "data", "app_webview_vclone_" + key, "Cookies")).read() == "c")
reg = json.load(open(os.path.join(base, "files/virtual/registry.json")))
rec = json.load(open(os.path.join(base, "records.json")))
meta = json.load(open(os.path.join(newdir, "meta.json")))
check("registry key opaque + number",
      reg[0]["clone"] == key and reg[0]["number"] == 1)
check("records key opaque + customization kept",
      rec[0]["clone"] == key and rec[0]["number"] == 1
      and rec[0]["hue"] == 40 and rec[0]["label"] == "Telegram+")
check("meta key opaque", meta["clone"] == key)
blob = json.dumps(reg) + json.dumps(rec) + json.dumps(meta)
check("no legacy string stored", ".clone" not in blob)
check("no legacy dir names",
      all(".clone" not in d for d in
          os.listdir(os.path.join(base, "files/virtual/clones"))))
# alias resolution by orig + number (old shortcut)
n = legacy_number(LEG, "org.telegram.messenger")
hit = [r for r in reg if r["orig"] == "org.telegram.messenger"
       and r["number"] == n]
check("legacy alias resolves", len(hit) == 1 and hit[0]["clone"] == key)
# idempotent second run
renamed2 = migrate(base)
reg2 = json.load(open(os.path.join(base, "files/virtual/registry.json")))
check("idempotent", renamed2 == {} and reg2 == reg
      and open(os.path.join(newdir, "files/tdata.bin"), "rb").read()
      == b"SESSION-DATA")
shutil.rmtree(base)

# ---------- static source checks ----------
vc = open(os.path.join(ROOT, "src/com/mdauto/VirtualClone.java")).read()
ac = open(os.path.join(ROOT, "src/com/mdauto/AppClone.java")).read()
ci = open(os.path.join(ROOT, "src/com/mdauto/CloneIdentity.java")).read()
cl = open(os.path.join(ROOT, "src/com/mdauto/CloneLogs.java")).read()
check("no suffix generation in AppClone", '".clone"' not in ac)
check("suffix only in legacy recognition (VirtualClone)",
      vc.count('".clone"') == 1 and "isLegacyCloneId" in vc)
check("opaque key generator", "newCloneKey" in vc and '"slot_"' in vc)
check("migration present + idempotent flag",
      "migrateLegacyIdentity" in vc and "migrationDone" in vc)
check("presented dataDir = original",
      "ai.dataDir = presentedDataDir" in vc
      and '"/data/user/0/" + origPkg' in vc)
check("presented device dataDir",
      "ai.deviceProtectedDataDir = presentedDeviceDataDir" in vc)
check("code/resource path presented",
      vc.count("spoofedApplicationInfo().sourceDir") >= 2)
check("signature hash persisted at install",
      'entry.put("sigSha256", signatureSha256(origInfo))' in vc)
check("info dialog: no clone line / no physical path",
      '"Clone: "' not in ac.split("showDetails")[1].split("rebuild")[0]
      and "cloneDir(this, clonePkg)" not in
      ac.split("showDetails")[1].split("rebuild")[0])
check("info dialog: package+sig+dataDir original",
      'append(orig)' in ac and "sigSha256" in ac
      and '"/data/user/0/" + orig' in ac)
check("logs export header has no internal key",
      ".append(cloneId)" not in cl)
check("identity report v30 + original hash note",
      "Clone identity (v30)" in ci
      and "original app signing certificate" in ci)
check("cloneNumber from number field",
      'record.optInt("number", 1)' in ac)
mani = open(os.path.join(ROOT, "AndroidManifest.xml")).read()
check("version 37 / 30.0", 'versionCode="37"' in mani
      and 'versionName="30.0"' in mani)

print("\n%d failures" % len(fails))
sys.exit(1 if fails else 0)
