#!/usr/bin/env python3
"""v28 clone Resources.NotFoundException regression test.

Models the AOSP ContextThemeWrapper cache behaviour that caused the
Telegram clone crash (Resource ID #0x7f0801f4 in
LaunchActivity.onCreate -> getDrawable):

- Framework attaches the stub activity with the HOST base context and
  calls setTheme(stubTheme) before callActivityOnCreate.
  setTheme -> initializeTheme -> getResources() caches the HOST
  Resources in ContextThemeWrapper.mResources (+ mTheme/mThemeResource).
- v27 fixup replaced mBase with the clone context and cleared
  mTheme/mInflater but NOT mResources/mThemeResource, so
  activity.getResources() kept returning the host table and the
  clone's 0x7f........ drawable id was not found.
- v28 fixup clears mResources/mTheme/mThemeResource/mInflater,
  applies the clone theme, and verifies the activity resources are
  the clone's before onCreate.

Also checks numeric split ordering and static source/manifest facts.
"""
import pathlib, re, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = (ROOT / "src/com/mdauto/VirtualClone.java").read_text()
MANIFEST = (ROOT / "AndroidManifest.xml").read_text()

TELEGRAM_DRAWABLE = 0x7F0801F4
HOST_TABLE = {0x7F080001: "host/drawable/ic_launcher",
              0x7F0F0001: "host/style/AppTheme"}
CLONE_TABLE = {TELEGRAM_DRAWABLE: "org.telegram.messenger/drawable/x",
               0x7F0F0002: "org.telegram.messenger/style/AppTheme"}


class NotFound(Exception):
    pass


class Resources:
    def __init__(self, table, assets):
        self.table, self.assets = table, assets

    def get_drawable(self, res_id):
        if res_id not in self.table:
            raise NotFound(f"Resource ID #0x{res_id:08x}")
        return self.table[res_id]


class ContextThemeWrapper:
    """AOSP cache semantics, reduced to the fields that matter."""
    def __init__(self, base_resources):
        self.mBase_resources = base_resources
        self.mResources = None
        self.mTheme = None
        self.mThemeResource = 0
        self.mInflater = None

    def get_resources(self):
        if self.mResources is None:
            self.mResources = self.mBase_resources
        return self.mResources

    def set_theme(self, resid):
        if self.mThemeResource != resid:
            self.mThemeResource = resid
            if self.mTheme is None:
                self.mTheme = ("theme-from", self.get_resources())


def framework_attach(activity):
    # performLaunchActivity: attach(host) then setTheme(stub theme)
    activity.set_theme(0x01030224)  # framework DeviceDefault id
    assert activity.mResources is not None  # host resources cached


def fixup_v27(activity, clone_resources):
    activity.mBase_resources = clone_resources
    activity.mTheme = None
    activity.mInflater = None
    # mResources / mThemeResource NOT cleared (the bug)
    activity.set_theme(0x7F0F0002)


def fixup_v28(activity, clone_resources):
    activity.mBase_resources = clone_resources
    activity.mResources = None
    activity.mTheme = None
    activity.mThemeResource = 0
    activity.mInflater = None
    activity.set_theme(0x7F0F0002)
    assert activity.get_resources().assets == clone_resources.assets


def main():
    host = Resources(HOST_TABLE, assets="host-assets")
    clone = Resources(CLONE_TABLE, assets="clone-assets")

    a = ContextThemeWrapper(host)
    framework_attach(a)
    fixup_v27(a, clone)
    try:
        a.get_resources().get_drawable(TELEGRAM_DRAWABLE)
        print("FAIL: v27 model unexpectedly resolved clone drawable")
        return 1
    except NotFound as e:
        print(f"v27 model reproduces crash: {e}")

    a = ContextThemeWrapper(host)
    framework_attach(a)
    fixup_v28(a, clone)
    got = a.get_resources().get_drawable(TELEGRAM_DRAWABLE)
    print(f"v28 model resolves clone drawable: {got}")
    assert a.mTheme[1] is clone, "theme must be created from clone resources"

    # Numeric split ordering: split_2 before split_10.
    names = ["split_10.apk", "split_2.apk", "split_1.apk", "split_9.apk"]
    numeric = sorted(names, key=lambda n: int(re.search(r"split_(\d+)", n).group(1)))
    assert numeric == ["split_1.apk", "split_2.apk", "split_9.apk", "split_10.apk"], numeric
    assert sorted(names) != numeric  # plain string sort was wrong
    print(f"split order numeric: {numeric}")

    checks = {
        "clears mResources cache": '"mResources", "mTheme"' in SRC,
        "clears mThemeResource": '"mThemeResource", 0' in SRC,
        "verifies clone resources": "resourcesAreClone=" in SRC
            and "Clone resources were not attached" in SRC,
        "re-runs attachBaseContext override": "declaresAttachBaseContext" in SRC,
        "addAssetPath cookie checked": "cookie=" in SRC
            and "Cannot add clone APK to AssetManager" in SRC,
        "apkFiles persisted": 'entry.put("apkFiles", apkFiles)' in SRC,
        "registry order used": 'reg.optJSONArray("apkFiles")' in SRC,
        "numeric split sort": "splitIndex(a.getName())" in SRC,
        "LoadedApk resDir swap": "swapHostLoadedApkResources" in SRC
            and '"mResDir"' in SRC and '"mSplitResDirs"' in SRC,
        "config change sync": "callActivityOnConfigurationChanged" in SRC,
        "override-config resources": "resourcesOverride" in SRC,
        "versionCode 35": 'android:versionCode="35"' in MANIFEST,
        "versionName 28.0": 'android:versionName="28.0"' in MANIFEST,
        "package unchanged": 'package="com.mdauto"' in MANIFEST,
        "stub themes are framework styles":
            'android:name=".VirtualClone$StubA0"' in MANIFEST
            and "@android:style/Theme.DeviceDefault.NoActionBar" in MANIFEST,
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
