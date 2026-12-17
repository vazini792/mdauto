#!/usr/bin/env python3
"""v35: mAttributionSource must never be null (v34 on-device NPE loop)."""
import os
ROOT = os.path.join(os.path.dirname(__file__), "..")
ci = open(os.path.join(ROOT, "src/com/mdauto/CloneIdentity.java")).read()
mf = open(os.path.join(ROOT, "AndroidManifest.xml")).read()
fails = []
def check(name, cond):
    print(("PASS " if cond else "FAIL ") + name)
    if not cond: fails.append(name)
check("never nulls mAttributionSource", '"mAttributionSource", null' not in ci)
check("repair helper present", "repairAttributionSource" in ci
      and "buildHostAttributionSource" in ci)
check("host pkg + real uid builder", "Process.myUid()" in ci
      and "setPackageName" in ci)
check("verified non-null log", "non-null verified" in ci)
check("both base-context sites repaired",
      ci.count("repairAttributionSource(base, done)") == 2)
check("null provider/AM attribution substituted",
      ci.count("buildHostAttributionSource(null)") >= 3)
check("version 42/35.0", 'versionCode="42"' in mf
      and 'versionName="35.0"' in mf)
print("ALL PASS" if not fails else f"{len(fails)} FAILURES")
raise SystemExit(1 if fails else 0)
