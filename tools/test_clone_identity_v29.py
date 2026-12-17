#!/usr/bin/env python3
"""v29 clone identity-preservation regression test.

Models the identity answers the clone must observe (original package
name and specifications unchanged, host hidden) and checks the
static source/manifest facts of the implementation:

- ClonePackageManager answers getPackageInfo/getApplicationInfo for
  the original package from the clone package (signatures included)
  and hides the host package.
- Original provider authorities route to the clone provider
  (provider map), not the original app.
- LoadedApk/bind-data/process-name identity swap, binder proxies,
  dex merge are wired before Application creation.
- v28 resource fixup behaviour is retained.
"""
import pathlib, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
VC = (ROOT / "src/com/mdauto/VirtualClone.java").read_text()
CI = (ROOT / "src/com/mdauto/CloneIdentity.java").read_text()
MANIFEST = (ROOT / "AndroidManifest.xml").read_text()
BUILD = (ROOT / "build.sh").read_text()

ORIG = "org.telegram.messenger"
HOST = "com.mdauto"


class NameNotFound(Exception):
    pass


class ClonePM:
    """Reduced model of CloneIdentity.ClonePackageManager answers."""
    def __init__(self):
        self.clone_info = {
            "packageName": ORIG, "versionName": "11.0",
            "signatures": ["telegram-sig"], "dataDir": "/clone/data",
            "sourceDir": "/data/app/org.telegram.messenger/base.apk",
            "processName": ORIG, "uid": 10234,
        }
        self.installed = [HOST, ORIG, "com.example.other"]

    def get_package_info(self, pkg):
        if pkg == ORIG:
            return dict(self.clone_info)
        if pkg == HOST:
            raise NameNotFound(pkg)
        return {"packageName": pkg}

    def get_name_for_uid(self, uid):
        return ORIG if uid == self.clone_info["uid"] else "other"

    def get_installed_packages(self):
        out = []
        for pkg in self.installed:
            if pkg == HOST:
                continue
            out.append(self.get_package_info(pkg))
        return out

    def resolve_content_provider(self, authority):
        if authority == ORIG + ".provider":
            return {"packageName": ORIG, "authority": authority,
                    "routedTo": "clone-provider"}
        return {"packageName": "other", "authority": authority}


def main():
    pm = ClonePM()
    info = pm.get_package_info(ORIG)
    assert info["packageName"] == ORIG
    assert info["signatures"] == ["telegram-sig"]
    assert info["processName"] == ORIG
    assert info["sourceDir"].startswith("/data/app/" + ORIG)
    print("model: getPackageInfo(orig) presents original specs")
    try:
        pm.get_package_info(HOST)
        print("FAIL: host package visible to clone")
        return 1
    except NameNotFound:
        print("model: host package hidden from clone")
    assert pm.get_name_for_uid(10234) == ORIG
    pkgs = [p["packageName"] for p in pm.get_installed_packages()]
    assert HOST not in pkgs and ORIG in pkgs, pkgs
    print(f"model: installed list {pkgs} (host removed, orig kept)")
    prov = pm.resolve_content_provider(ORIG + ".provider")
    assert prov["routedTo"] == "clone-provider"
    print("model: original authority routes to clone provider")

    checks = {
        "ClonePackageManager present": "class ClonePackageManager"
            in CI and "extends PackageManager" in CI,
        "PM answers orig from clone package":
            "if (orig(pkg)) return buildPackageInfo(e, flags)" in CI,
        "PM hides host": "if (host(pkg)) throw notFound(pkg)" in CI,
        "signatures in PackageInfo":
            "GET_SIGNATURES" in CI and "pi.signatures" in CI
            and "GET_SIGNING_CERTIFICATES" in CI,
        "archive parse requests signatures":
            "GET_SIGNATURES" in VC and "parseArchive" in VC,
        "registry persists identity specs":
            'entry.put("origSourceDir"' in VC
            and 'entry.put("origUid"' in VC
            and 'entry.put("installerPackageName"' in VC,
        "spoofed ai original paths":
            "origInstalledAi.sourceDir" in VC
            and "ai.processName = origPkg" in VC
            and "deviceProtectedDataDir" in VC,
        "CloneContext PM override":
            "public PackageManager getPackageManager()" in VC,
        "op package is orig":
            "public String getOpPackageName()" in VC,
        "createPackageContext hides host":
            "HOST_PKG.equals(pkg)" in VC,
        "provider map original authorities":
            "installProviderMap" in CI and "mProviderMap" in CI
            and "getIContentProvider" in CI,
        "binder proxies": "installBinderProxies" in CI
            and "IPackageManager" in CI
            and "IActivityManager" in CI
            and "sPackageManager" in CI,
        "running process rewrite":
            "getRunningAppProcesses" in CI
            and '"processName", e.origPkg' in CI,
        "LoadedApk identity fields":
            '"mPackageName", e.origPkg' in CI
            and '"mApplicationInfo", ai' in CI
            and '"mDataDir"' in CI and '"mLibDir"' in CI,
        "package maps registered": '"mPackages"' in CI
            and '"mResourcePackages"' in CI,
        "initial application swap": "mInitialApplication" in CI,
        "process name presentation": "sCurrentProcessName" in CI
            and "realProcessNameCache" in VC,
        "dex merge": "mergeDexElements" in CI
            and '"dexElements"' in CI,
        "identity installed before Application":
            VC.index("installBinderProxies(e)")
            < VC.index("e.application.onCreate()"),
        "provider map before onCreate":
            VC.index("installProviderMap(e)")
            < VC.index("e.application.onCreate()"),
        "identity report logged": "identityReport(e)" in VC
            and "signatureDigest" in CI,
        "uri grants via stub authority": "grantableUri" in VC
            and "grantUriPermission" in VC,
        "v28 resources fixup retained":
            '"mResources", "mTheme"' in VC
            and "resourcesAreClone=" in VC
            and "swapHostLoadedApkResources" in VC,
        "clone features retained": "cloneProviderFor" in VC
            and "CloneLogs" in VC,
        "versionCode 36": 'android:versionCode="36"' in MANIFEST,
        "versionName 29.0": 'android:versionName="29.0"' in MANIFEST,
        "package unchanged": 'package="com.mdauto"' in MANIFEST,
        "build outputs v29": "MDAuto-v29.apk" in BUILD,
    }
    failed = [k for k, v in checks.items() if not v]
    for k, v in checks.items():
        print(("PASS " if v else "FAIL ") + k)
    if failed:
        print("FAILED:", failed)
        return 1
    print("ALL PASS")
    return 0


if __name__ == "__main__":
    sys.exit(main())
