# MDAuto v35 notes

## v34 on-device crash (log pasted-text-2.txt, 2026-12-15 11:11)
Clone reached `STAGE [running] clone-loaded` (Application.onCreate done,
native libtmessages.49.so loaded, 6 providers created), then crash-looped
13 times with:
- `NullPointerException: AttributionSource.getAttributionTag() on null`
  at ContextImpl.createPackageContextAsUser <- ActivityThread.installProvider
  <- installContentProviders <- handleBindApplication (main thread)
- `NullPointerException: AttributionSource.getPackageName() on null`
  at ContextImpl.getOpPackageName <- ActivityThread.acquireProvider
  (GoogleApiHandler thread), also during FileProvider creation.

Root cause: v32/v33 set `ContextImpl.mAttributionSource = null` assuming the
framework lazily rebuilds it from the host package name. It does not;
getOpPackageName()/createPackageContextAsUser() dereference it directly.

## Fix (CloneIdentity.java, own code)
- `repairAttributionSource()`: never nulls the field. Keeps a valid host
  source, rebuilds an original-package source as host keeping its tag, and
  replaces null with a fresh valid AttributionSource(host package, real uid)
  via reflection Builder (API 31+; field absent pre-12). Verified by reading
  back and calling getPackageName()/getAttributionTag(); log line
  "AttributionSource repaired: ... (non-null verified ...)".
- Applied in swapLoadedApkIdentity (host base context) and
  sanitizeBaseContextAttribution (activity/framework base contexts).
- Provider/AM/ATM proxies: a null AttributionSource argument is replaced
  with a valid host source before delegating to system/external providers.
- Clone identity unchanged: package, version, authorities, original signing
  certificate hash presented exactly as the original app; only system-facing
  attribution is the host package (validated against MDAuto's uid).

## Build
versionCode 42, versionName 35.0, same package/signing as v34, installs over
v34 preserving clones/data/python/hosts/keys. Not device-tested.
