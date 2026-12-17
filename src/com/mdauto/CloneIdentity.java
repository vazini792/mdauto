package com.mdauto;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.ContentProvider;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.IntentSender;
import android.content.ServiceConnection;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ArchivedPackageInfo;
import android.content.pm.InstallSourceInfo;
import android.content.pm.ChangedPackages;
import android.content.pm.FeatureInfo;
import android.content.pm.InstrumentationInfo;
import android.content.pm.ModuleInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.PermissionGroupInfo;
import android.content.pm.PermissionInfo;
import android.content.pm.ProviderInfo;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.pm.SharedLibraryInfo;
import android.content.pm.Signature;
import android.content.pm.VersionedPackage;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.LocaleList;
import android.os.Parcel;
import android.os.Process;
import android.os.UserHandle;
import android.provider.Settings;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * MDAuto v29 clone identity layer (original MDAuto code).
 *
 * Written after a deep scan of the reference virtual-space design
 * (see V29-NOTES.md): the clone must observe its original package
 * name and package specifications unchanged, exactly as the
 * installed app does, instead of seeing the host (MDAuto) identity
 * through side channels. No code, native library, resources or
 * texts from the reference app are used; the mechanisms below are
 * the standard virtual-space patterns reimplemented from scratch:
 *
 * 1. ClonePackageManager: every PackageManager query the clone
 *    makes through its context is answered from the clone's own
 *    parsed package (original package name, version, signatures /
 *    signing certificates, components with original authorities
 *    and process names, original source/native-lib paths when the
 *    installed copy matches, isolated data dir, host uid). The
 *    host package is hidden from the clone.
 * 2. Framework binder proxies (IPackageManager / IActivityManager
 *    dynamic proxies installed in the slot process only): code
 *    that bypasses the clone context (base context, framework
 *    helpers) still gets clone specifications for the original
 *    package, clone provider resolution for the original
 *    authorities, and its own process presented under the original
 *    process name. Everything else delegates untouched.
 * 3. ActivityThread provider map: the clone's ContentProviders
 *    are registered under their ORIGINAL authorities in this
 *    process, so content://&lt;original authority&gt; queries from
 *    clone code reach the clone provider (with the original
 *    authority in the Uri), not the original app.
 * 4. LoadedApk / AppBindData / ContextImpl identity swap and
 *    ActivityThread.sCurrentProcessName: framework-created
 *    contexts in the slot process carry the clone package name,
 *    ApplicationInfo, data dir and process name presentation.
 * 5. Clone dex elements merged into the host class loader (after
 *    the host elements) so framework class loading in the slot
 *    process can resolve clone classes, while stub classes keep
 *    loading from the host dex.
 *
 * Honest limits: Process.myUid() itself still returns the
 * host uid (unchangeable without root) and, when the native
 * redirect is off, /proc/self/cmdline shows the slot process.
 * Presented ApplicationInfo.uid/flags/dataDir match the guest
 * installed record; the data
 * directory path is the isolated clone directory, notifications
 * and runtime-permission prompts are attributed by the system to
 * MDAuto, and Google Play services identity is MDAuto's.
 */
final class CloneIdentity {
    private CloneIdentity() {}

    static final String HOST_PKG = "com.mdauto";

    // ==================================================================
    // Hidden-API exemption + tolerant reflection helpers (v31)
    // ==================================================================

    private static boolean hiddenApisAllowed;

    /**
     * v31 root-cause fix, part 1: on the user's Android version the
     * v30 reflection into framework internals was blocked
     * (ActivityManager$1.get NoSuchMethod, ProviderKey constructor
     * failure, sCurrentProcessName swap failure), so the
     * IActivityManager proxy never installed. Ask the runtime for
     * a hidden-API exemption for this process (standard
     * virtual-space practice, own code), then use tolerant
     * reflection that walks superclasses and tries the known
     * field/constructor variants per Android version.
     */
    static synchronized void allowHiddenApis() {
        if (hiddenApisAllowed) return;
        hiddenApisAllowed = true;
        try {
            Class<?> vmRuntime = Class.forName(
                    "dalvik.system.VMRuntime");
            Method getRuntime = findMethodAny(vmRuntime,
                    "getRuntime");
            Object runtime = getRuntime.invoke(null);
            Method setExemptions = findMethodAny(vmRuntime,
                    "setHiddenApiExemptions", String[].class);
            setExemptions.invoke(runtime,
                    new Object[]{new String[]{"L"}});
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Hidden-API exemption requested for slot "
                            + "process");
        } catch (Throwable first) {
            // Double-reflection fallback: obtain the hidden
            // methods through Class.getDeclaredMethod itself,
            // which is not on the block list.
            try {
                Method getDeclared = Class.class.getDeclaredMethod(
                        "getDeclaredMethod", String.class,
                        Class[].class);
                Class<?> vmRuntime = Class.forName(
                        "dalvik.system.VMRuntime");
                Method getRuntime = (Method) getDeclared.invoke(
                        vmRuntime, "getRuntime", new Class[0]);
                getRuntime.setAccessible(true);
                Object runtime = getRuntime.invoke(null);
                Method setExemptions = (Method) getDeclared.invoke(
                        vmRuntime, "setHiddenApiExemptions",
                        new Class[]{String[].class});
                setExemptions.setAccessible(true);
                setExemptions.invoke(runtime,
                        new Object[]{new String[]{"L"}});
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Hidden-API exemption requested for slot "
                                + "process (fallback path)");
            } catch (Throwable second) {
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Hidden-API exemption unavailable, tolerant "
                                + "reflection still applies: "
                                + second);
            }
        }
    }

    /** Declared method lookup walking superclasses (the v30 bug:
     *  ActivityManager$1 does not declare get(); Singleton does). */
    static Method findMethodAny(Class<?> clazz, String name,
                                Class<?>... types) throws Exception {
        Class<?> c = clazz;
        while (c != null) {
            try {
                Method m = c.getDeclaredMethod(name, types);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException e) {
                c = c.getSuperclass();
            }
        }
        throw new NoSuchMethodException(
                clazz.getName() + "." + name);
    }

    /** Declared field lookup walking superclasses, first of the
     *  given candidate names that exists. */
    static Field findFieldAny(Class<?> clazz, String... names)
            throws Exception {
        for (String name : names) {
            Class<?> c = clazz;
            while (c != null) {
                try {
                    Field f = c.getDeclaredField(name);
                    f.setAccessible(true);
                    return f;
                } catch (NoSuchFieldException e) {
                    c = c.getSuperclass();
                }
            }
        }
        throw new NoSuchFieldException(clazz.getName() + "."
                + Arrays.toString(names));
    }

    /** Static field value from the first class/field variant that
     *  resolves; null when none does. */
    private static Object staticFieldVariant(String[] classNames,
                                             String[] fieldNames) {
        for (String className : classNames) {
            try {
                Class<?> clazz = Class.forName(className);
                Field f = findFieldAny(clazz, fieldNames);
                return f.get(null);
            } catch (Throwable ignored) {}
        }
        return null;
    }

    /** Construct an object trying every declared constructor,
     *  filling parameters by type from the supplied values. */
    private static Object constructByTypes(Class<?> clazz,
                                           Object... values) {
        for (Constructor<?> ctor
                : clazz.getDeclaredConstructors()) {
            Class<?>[] types = ctor.getParameterTypes();
            Object[] args = new Object[types.length];
            boolean ok = true;
            for (int i = 0; i < types.length && ok; i++) {
                ok = false;
                for (Object v : values) {
                    if (v == null) continue;
                    if (types[i].isInstance(v)
                            || (types[i] == int.class
                                    && v instanceof Integer)
                            || (types[i] == boolean.class
                                    && v instanceof Boolean)
                            || (types[i] == long.class
                                    && v instanceof Long)) {
                        args[i] = v;
                        ok = true;
                        break;
                    }
                }
                if (!ok && !types[i].isPrimitive()) {
                    args[i] = null;
                    ok = true;
                }
            }
            if (!ok) continue;
            try {
                ctor.setAccessible(true);
                return ctor.newInstance(args);
            } catch (Throwable ignored) {}
        }
        return null;
    }

    // ==================================================================
    // PackageInfo / component info construction from the clone package
    // ==================================================================

    static ApplicationInfo spoofedAi(VirtualClone.Engine e) {
        return e.spoofedApplicationInfo();
    }

    private static ActivityInfo cloneActivity(VirtualClone.Engine e,
                                              ActivityInfo src) {
        ActivityInfo copy = new ActivityInfo(src);
        copy.packageName = e.origPkg;
        if (copy.processName == null) copy.processName = e.origPkg;
        copy.applicationInfo = spoofedAi(e);
        Integer state = e.componentEnabled.get(src.name);
        if (state != null)
            copy.enabled = state
                    != PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    && state != PackageManager
                            .COMPONENT_ENABLED_STATE_DISABLED_USER;
        return copy;
    }

    private static ServiceInfo cloneService(VirtualClone.Engine e,
                                            ServiceInfo src) {
        ServiceInfo copy = new ServiceInfo(src);
        copy.packageName = e.origPkg;
        if (copy.processName == null) copy.processName = e.origPkg;
        copy.applicationInfo = spoofedAi(e);
        Integer state = e.componentEnabled.get(src.name);
        if (state != null)
            copy.enabled = state
                    != PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    && state != PackageManager
                            .COMPONENT_ENABLED_STATE_DISABLED_USER;
        return copy;
    }

    static ProviderInfo cloneProvider(VirtualClone.Engine e,
                                      ProviderInfo src) {
        ProviderInfo copy = new ProviderInfo(src);
        copy.packageName = e.origPkg;
        if (copy.processName == null) copy.processName = e.origPkg;
        copy.applicationInfo = spoofedAi(e);
        Integer state = e.componentEnabled.get(src.name);
        if (state != null)
            copy.enabled = state
                    != PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    && state != PackageManager
                            .COMPONENT_ENABLED_STATE_DISABLED_USER;
        return copy;
    }

    static ActivityInfo activityInfo(VirtualClone.Engine e,
                                     String className) {
        ActivityInfo src = e.activities.get(className);
        return src == null ? null : cloneActivity(e, src);
    }

    static ActivityInfo receiverInfo(VirtualClone.Engine e,
                                     String className) {
        ActivityInfo src = e.receivers.get(className);
        return src == null ? null : cloneActivity(e, src);
    }

    static ServiceInfo serviceInfo(VirtualClone.Engine e,
                                   String className) {
        ServiceInfo src = e.services.get(className);
        return src == null ? null : cloneService(e, src);
    }

    static ProviderInfo providerInfoByName(VirtualClone.Engine e,
                                           String className) {
        for (ProviderInfo p : e.providersByAuthority.values())
            if (p.name.equals(className)) return cloneProvider(e, p);
        return null;
    }

    static ProviderInfo providerInfoByAuthority(
            VirtualClone.Engine e, String authority) {
        ProviderInfo src = e.providersByAuthority.get(authority);
        return src == null ? null : cloneProvider(e, src);
    }

    static List<ProviderInfo> allProviders(VirtualClone.Engine e) {
        List<ProviderInfo> out = new ArrayList<ProviderInfo>();
        Set<String> done = new HashSet<String>();
        for (ProviderInfo p : e.providersByAuthority.values())
            if (done.add(p.name)) out.add(cloneProvider(e, p));
        return out;
    }

    /**
     * PackageInfo for the clone exactly as the installed app's
     * specifications: original package name, version, signatures
     * and signing certificates from the copied APK (byte-identical
     * to the installed base APK), original components/authorities/
     * process names, install/update times and installer of the
     * original, with only the isolated data dir and the real
     * process uid substituted. Array fields honour the requested
     * flags like the real PackageManager.
     */
    static PackageInfo buildPackageInfo(VirtualClone.Engine e,
                                        int flags) {
        PackageInfo src = e.packageInfo;
        PackageInfo pi = new PackageInfo();
        pi.packageName = e.origPkg;
        pi.versionCode = src.versionCode;
        pi.versionName = src.versionName;
        if (Build.VERSION.SDK_INT >= 28) {
            try { pi.setLongVersionCode(src.getLongVersionCode()); }
            catch (Throwable ignored) {}
        }
        pi.baseRevisionCode = src.baseRevisionCode;
        pi.splitNames = src.splitNames;
        pi.splitRevisionCodes = src.splitRevisionCodes;
        pi.sharedUserId = src.sharedUserId;
        pi.sharedUserLabel = src.sharedUserLabel;
        pi.installLocation = src.installLocation;
        pi.firstInstallTime = e.firstInstallTime;
        pi.lastUpdateTime = e.lastUpdateTime;
        pi.applicationInfo = spoofedAi(e);
        if (e.origInstalledInfo != null)
            pi.gids = e.origInstalledInfo.gids;
        if ((flags & PackageManager.GET_ACTIVITIES) != 0
                && src.activities != null) {
            pi.activities = new ActivityInfo[src.activities.length];
            for (int i = 0; i < src.activities.length; i++)
                pi.activities[i] = cloneActivity(e, src.activities[i]);
        }
        if ((flags & PackageManager.GET_SERVICES) != 0
                && src.services != null) {
            pi.services = new ServiceInfo[src.services.length];
            for (int i = 0; i < src.services.length; i++)
                pi.services[i] = cloneService(e, src.services[i]);
        }
        if ((flags & PackageManager.GET_PROVIDERS) != 0
                && src.providers != null) {
            pi.providers = new ProviderInfo[src.providers.length];
            for (int i = 0; i < src.providers.length; i++)
                pi.providers[i] = cloneProvider(e, src.providers[i]);
        }
        if ((flags & PackageManager.GET_RECEIVERS) != 0
                && src.receivers != null) {
            pi.receivers = new ActivityInfo[src.receivers.length];
            for (int i = 0; i < src.receivers.length; i++)
                pi.receivers[i] = cloneActivity(e, src.receivers[i]);
        }
        if ((flags & PackageManager.GET_PERMISSIONS) != 0) {
            pi.requestedPermissions = src.requestedPermissions;
            // v41: granted flags reflect the clone's effective
            // state (host grants + safe virtual answers - per-clone
            // denial), not the installed original's grants.
            if (src.requestedPermissions != null) {
                pi.requestedPermissionsFlags =
                        new int[src.requestedPermissions.length];
                for (int i = 0;
                        i < src.requestedPermissions.length; i++)
                    pi.requestedPermissionsFlags[i] =
                            ClonePerms.effectiveGranted(e.hostCtx,
                                    e.cloneId, e.origPkg,
                                    src.requestedPermissions[i])
                            ? PackageInfo
                                    .REQUESTED_PERMISSION_GRANTED
                            : 0;
            } else {
                pi.requestedPermissionsFlags =
                        src.requestedPermissionsFlags;
            }
            pi.permissions = src.permissions;
        }
        if ((flags & PackageManager.GET_CONFIGURATIONS) != 0) {
            pi.configPreferences = src.configPreferences;
            pi.reqFeatures = src.reqFeatures;
        }
        if ((flags & PackageManager.GET_SIGNATURES) != 0)
            pi.signatures = src.signatures != null ? src.signatures
                    : (e.origInstalledInfo == null ? null
                            : e.origInstalledInfo.signatures);
        if (Build.VERSION.SDK_INT >= 28
                && (flags & PackageManager
                        .GET_SIGNING_CERTIFICATES) != 0) {
            try {
                pi.signingInfo = src.signingInfo != null
                        ? src.signingInfo
                        : (e.origInstalledInfo == null ? null
                                : e.origInstalledInfo.signingInfo);
            } catch (Throwable ignored) {}
        }
        if ((flags & PackageManager.GET_INSTRUMENTATION) != 0)
            pi.instrumentation = src.instrumentation;
        return pi;
    }

    static String signatureDigest(VirtualClone.Engine e) {
        try {
            Signature[] sigs = e.packageInfo.signatures;
            if (sigs == null || sigs.length == 0) return "(none)";
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(sigs[0].toByteArray());
            StringBuilder sb = new StringBuilder();
            for (byte b : digest)
                sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Throwable error) {
            return "(unavailable: " + error + ")";
        }
    }

    // ==================================================================
    // ClonePackageManager (Java API layer)
    // ==================================================================

    static final class ClonePackageManager extends PackageManager {
        private final VirtualClone.Engine e;
        private final PackageManager real;

        ClonePackageManager(VirtualClone.Engine e,
                            PackageManager real) {
            this.e = e;
            this.real = real;
        }

        private boolean orig(String pkg) {
            return e.origPkg.equals(pkg);
        }
        private boolean host(String pkg) {
            return HOST_PKG.equals(pkg);
        }
        private NameNotFoundException notFound(String pkg) {
            return new NameNotFoundException(pkg);
        }

        /* Hidden/vendor abstract PackageManager methods absent
         * from the SDK stub this compiles against. On the
         * phone runtime (Android 16 / Samsung) these are
         * abstract on PackageManager; without an override
         * here, framework calls die with AbstractMethodError
         * inside the clone (Telegram Yes listener:
         * shouldShowRequestPermissionRationale; Toast:
         * isSpeg; Activity.requestPermissions:
         * getPermissionControllerPackageName). Defining them
         * here overrides the runtime abstract method.
         * Delegate reflectively to the real PackageManager;
         * grants live on the host, so the host answer is the
         * correct one for the clone. Guest identity is
         * unchanged. */
        private String hiddenPackageName(String method) {
            try {
                Object v = real.getClass().getMethod(method)
                        .invoke(real);
                return v instanceof String ? (String) v : null;
            } catch (Throwable t) {
                return null;
            }
        }
        public String getPermissionControllerPackageName() {
            return hiddenPackageName(
                    "getPermissionControllerPackageName");
        }
        public String getServicesSystemSharedLibraryPackageName() {
            return hiddenPackageName(
                    "getServicesSystemSharedLibraryPackageName");
        }
        public String getSharedSystemSharedLibraryPackageName() {
            return hiddenPackageName(
                    "getSharedSystemSharedLibraryPackageName");
        }
        public String getSdkSandboxPackageName() {
            return hiddenPackageName("getSdkSandboxPackageName");
        }
        public boolean isSpeg(int uid) {
            try {
                java.lang.reflect.Method m = real.getClass()
                        .getMethod("isSpeg", int.class);
                int realUid = uid == e.origUid
                        ? Process.myUid() : uid;
                Object v = m.invoke(real, realUid);
                return v instanceof Boolean && (Boolean) v;
            } catch (Throwable ignored) {
                return false;
            }
        }
        public boolean shouldShowRequestPermissionRationale(
                String permission) {
            try {
                Object r = real.getClass().getMethod(
                        "shouldShowRequestPermissionRationale",
                        String.class).invoke(real, permission);
                return r instanceof Boolean
                        && ((Boolean) r).booleanValue();
            } catch (Throwable t) {
                return false;
            }
        }

        @Override public PackageInfo getPackageInfo(String pkg,
                int flags) throws NameNotFoundException {
            if (orig(pkg)) return buildPackageInfo(e, flags);
            if (host(pkg)) throw notFound(pkg);
            return real.getPackageInfo(pkg, flags);
        }

        @Override public PackageInfo getPackageInfo(
                VersionedPackage versioned, int flags)
                throws NameNotFoundException {
            String pkg = versioned == null ? null
                    : versioned.getPackageName();
            if (orig(pkg)) return buildPackageInfo(e, flags);
            if (host(pkg)) throw notFound(pkg);
            return real.getPackageInfo(versioned, flags);
        }

        @Override public String[] currentToCanonicalPackageNames(
                String[] names) {
            return real.currentToCanonicalPackageNames(names);
        }
        @Override public String[] canonicalToCurrentPackageNames(
                String[] names) {
            return real.canonicalToCurrentPackageNames(names);
        }

        @Override public Intent getLaunchIntentForPackage(
                String pkg) {
            if (host(pkg)) return null;
            if (orig(pkg)) {
                Intent intent = new Intent(Intent.ACTION_MAIN);
                intent.addCategory(Intent.CATEGORY_LAUNCHER);
                if (e.launcherClass != null
                        && !e.launcherClass.isEmpty())
                    intent.setComponent(new ComponentName(e.origPkg,
                            e.launcherClass));
                else
                    intent.setPackage(e.origPkg);
                return intent;
            }
            return real.getLaunchIntentForPackage(pkg);
        }

        @Override public Intent getLeanbackLaunchIntentForPackage(
                String pkg) {
            if (host(pkg)) return null;
            if (orig(pkg)) return getLaunchIntentForPackage(pkg);
            return real.getLeanbackLaunchIntentForPackage(pkg);
        }

        @Override public int[] getPackageGids(String pkg)
                throws NameNotFoundException {
            return getPackageGids(pkg, 0);
        }
        @Override public int[] getPackageGids(String pkg, int flags)
                throws NameNotFoundException {
            if (orig(pkg)) {
                if (e.origInstalledInfo != null
                        && e.origInstalledInfo.gids != null)
                    return e.origInstalledInfo.gids;
                return real.getPackageGids(HOST_PKG, flags);
            }
            if (host(pkg)) throw notFound(pkg);
            return real.getPackageGids(pkg, flags);
        }

        @Override public int getPackageUid(String pkg, int flags)
                throws NameNotFoundException {
            if (orig(pkg)) return e.spoofedApplicationInfo().uid;
            if (host(pkg)) throw notFound(pkg);
            return real.getPackageUid(pkg, flags);
        }

        @Override public PermissionInfo getPermissionInfo(
                String name, int flags)
                throws NameNotFoundException {
            return real.getPermissionInfo(name, flags);
        }
        @Override public List<PermissionInfo>
                queryPermissionsByGroup(String group, int flags)
                throws NameNotFoundException {
            return real.queryPermissionsByGroup(group, flags);
        }
        @Override public PermissionGroupInfo getPermissionGroupInfo(
                String name, int flags)
                throws NameNotFoundException {
            return real.getPermissionGroupInfo(name, flags);
        }
        @Override public List<PermissionGroupInfo>
                getAllPermissionGroups(int flags) {
            return real.getAllPermissionGroups(flags);
        }

        @Override public ApplicationInfo getApplicationInfo(
                String pkg, int flags)
                throws NameNotFoundException {
            if (orig(pkg)) return spoofedAi(e);
            if (host(pkg)) throw notFound(pkg);
            return real.getApplicationInfo(pkg, flags);
        }

        @Override public int getTargetSdkVersion(String pkg)
                throws NameNotFoundException {
            if (orig(pkg))
                return e.packageInfo.applicationInfo
                        .targetSdkVersion;
            if (host(pkg)) throw notFound(pkg);
            return real.getTargetSdkVersion(pkg);
        }

        @Override public ActivityInfo getActivityInfo(
                ComponentName component, int flags)
                throws NameNotFoundException {
            if (orig(component.getPackageName())) {
                ActivityInfo info = activityInfo(e,
                        component.getClassName());
                if (info == null)
                    throw notFound(component.flattenToString());
                return info;
            }
            if (host(component.getPackageName()))
                throw notFound(component.flattenToString());
            return real.getActivityInfo(component, flags);
        }

        @Override public ActivityInfo getReceiverInfo(
                ComponentName component, int flags)
                throws NameNotFoundException {
            if (orig(component.getPackageName())) {
                ActivityInfo info = receiverInfo(e,
                        component.getClassName());
                if (info == null)
                    throw notFound(component.flattenToString());
                return info;
            }
            if (host(component.getPackageName()))
                throw notFound(component.flattenToString());
            return real.getReceiverInfo(component, flags);
        }

        @Override public ServiceInfo getServiceInfo(
                ComponentName component, int flags)
                throws NameNotFoundException {
            if (orig(component.getPackageName())) {
                ServiceInfo info = serviceInfo(e,
                        component.getClassName());
                if (info == null)
                    throw notFound(component.flattenToString());
                return info;
            }
            if (host(component.getPackageName()))
                throw notFound(component.flattenToString());
            return real.getServiceInfo(component, flags);
        }

        @Override public ProviderInfo getProviderInfo(
                ComponentName component, int flags)
                throws NameNotFoundException {
            if (orig(component.getPackageName())) {
                ProviderInfo info = providerInfoByName(e,
                        component.getClassName());
                if (info == null)
                    throw notFound(component.flattenToString());
                return info;
            }
            if (host(component.getPackageName()))
                throw notFound(component.flattenToString());
            try {
                return real.getProviderInfo(component, flags);
            } catch (NameNotFoundException missing) {
                // androidx.startup in the 2026-12-17 Telegraph
                // log queried its own InitializationProvider
                // under com.android.vending (the package its
                // context presented), which does not exist.
                // When the real lookup misses and the class is
                // one of this clone's declared providers, the
                // query is the clone asking about itself.
                ProviderInfo own = providerInfoByName(e,
                        component.getClassName());
                if (own != null) {
                    CloneLogs.logBound(CloneLogs.GENERAL,
                            "getProviderInfo fallback to clone "
                                    + "provider for "
                                    + component.flattenToString());
                    return own;
                }
                throw missing;
            }
        }

        @Override public ModuleInfo getModuleInfo(String name,
                int flags) throws NameNotFoundException {
            return real.getModuleInfo(name, flags);
        }

        @Override public List<PackageInfo> getInstalledPackages(
                int flags) {
            List<PackageInfo> out = new ArrayList<PackageInfo>();
            boolean seenOrig = false;
            for (PackageInfo pi : real.getInstalledPackages(flags)) {
                if (host(pi.packageName)) continue;
                if (orig(pi.packageName)) {
                    out.add(buildPackageInfo(e, flags));
                    seenOrig = true;
                } else out.add(pi);
            }
            if (!seenOrig) out.add(buildPackageInfo(e, flags));
            return out;
        }

        @Override public List<PackageInfo>
                getPackagesHoldingPermissions(String[] permissions,
                                              int flags) {
            List<PackageInfo> out = new ArrayList<PackageInfo>();
            for (PackageInfo pi : real
                    .getPackagesHoldingPermissions(permissions,
                            flags)) {
                if (host(pi.packageName)) continue;
                out.add(orig(pi.packageName)
                        ? buildPackageInfo(e, flags) : pi);
            }
            return out;
        }

        @Override public int checkPermission(String permission,
                                             String pkg) {
            // The clone runs with the host's grants; presented
            // under its original package name. v42 reference rule:
            // virtual granted for ACCOUNT_MANAGER, non-android
            // permissions, listed dangerous permissions the host
            // does not declare, HIDE_OVERLAY_WINDOWS held by the
            // host, GMS/system family; INTERACT_ACROSS_USERS
            // always denied; else the real host grant.
            if (orig(pkg)) {
                if (ClonePerms.isAlwaysDenied(permission))
                    return PackageManager.PERMISSION_DENIED;
                int result = real.checkPermission(permission,
                        HOST_PKG);
                if (result != PackageManager.PERMISSION_GRANTED
                        && ClonePerms.isVirtualGrant(e.hostCtx,
                                permission, e.origPkg))
                    return PackageManager.PERMISSION_GRANTED;
                return result;
            }
            return real.checkPermission(permission, pkg);
        }

        @Override public boolean isPermissionRevokedByPolicy(
                String permission, String pkg) {
            if (orig(pkg))
                return real.isPermissionRevokedByPolicy(permission,
                        HOST_PKG);
            return real.isPermissionRevokedByPolicy(permission, pkg);
        }

        @Override public boolean addPermission(
                PermissionInfo info) {
            return real.addPermission(info);
        }
        @Override public boolean addPermissionAsync(
                PermissionInfo info) {
            return real.addPermissionAsync(info);
        }
        @Override public void removePermission(String name) {
            real.removePermission(name);
        }

        @Override public int checkSignatures(String pkg1,
                                             String pkg2) {
            if (orig(pkg1) && orig(pkg2))
                return PackageManager.SIGNATURE_MATCH;
            if (host(pkg1) || host(pkg2))
                return PackageManager.SIGNATURE_UNKNOWN_PACKAGE;
            int result = real.checkSignatures(pkg1, pkg2);
            if (result != PackageManager
                            .SIGNATURE_UNKNOWN_PACKAGE
                    || (!orig(pkg1) && !orig(pkg2)))
                return result;
            // Original app no longer installed: compare the
            // clone's signatures (from its copied APK) directly.
            try {
                String other = orig(pkg1) ? pkg2 : pkg1;
                PackageInfo otherInfo = real.getPackageInfo(other,
                        PackageManager.GET_SIGNATURES);
                Set<String> mine = new HashSet<String>();
                if (e.packageInfo.signatures != null)
                    for (Signature s : e.packageInfo.signatures)
                        mine.add(s.toCharsString());
                if (otherInfo.signatures != null)
                    for (Signature s : otherInfo.signatures)
                        if (mine.contains(s.toCharsString()))
                            return PackageManager.SIGNATURE_MATCH;
                return PackageManager.SIGNATURE_NO_MATCH;
            } catch (Exception error) {
                return PackageManager.SIGNATURE_UNKNOWN_PACKAGE;
            }
        }

        @Override public int checkSignatures(int uid1, int uid2) {
            int mine = Process.myUid();
            int a = uid1 == mine && e.origUid > 0 ? e.origUid : uid1;
            int b = uid2 == mine && e.origUid > 0 ? e.origUid : uid2;
            if (uid1 == mine && uid2 == mine)
                return PackageManager.SIGNATURE_MATCH;
            return real.checkSignatures(a, b);
        }

        @Override public String[] getPackagesForUid(int uid) {
            if (uid == Process.myUid()
                    || (e.origUid > 0 && uid == e.origUid))
                return new String[]{e.origPkg};
            String[] pkgs = real.getPackagesForUid(uid);
            if (pkgs == null) return null;
            List<String> out = new ArrayList<String>();
            for (String pkg : pkgs)
                if (!host(pkg)) out.add(pkg);
            return out.toArray(new String[0]);
        }

        @Override public String getNameForUid(int uid) {
            if (uid == Process.myUid()
                    || (e.origUid > 0 && uid == e.origUid))
                return e.origPkg;
            String name = real.getNameForUid(uid);
            return host(name) ? e.origPkg : name;
        }

        @Override public List<ApplicationInfo>
                getInstalledApplications(int flags) {
            List<ApplicationInfo> out =
                    new ArrayList<ApplicationInfo>();
            boolean seenOrig = false;
            for (ApplicationInfo ai
                    : real.getInstalledApplications(flags)) {
                if (host(ai.packageName)) continue;
                if (orig(ai.packageName)) {
                    out.add(spoofedAi(e));
                    seenOrig = true;
                } else out.add(ai);
            }
            if (!seenOrig) out.add(spoofedAi(e));
            return out;
        }

        @Override public boolean isInstantApp() { return false; }
        @Override public boolean isInstantApp(String pkg) {
            if (orig(pkg) || host(pkg)) return false;
            return real.isInstantApp(pkg);
        }
        @Override public int getInstantAppCookieMaxBytes() {
            return real.getInstantAppCookieMaxBytes();
        }
        @Override public byte[] getInstantAppCookie() {
            return real.getInstantAppCookie();
        }
        @Override public void clearInstantAppCookie() {
            real.clearInstantAppCookie();
        }
        @Override public void updateInstantAppCookie(byte[] cookie) {
            real.updateInstantAppCookie(cookie);
        }

        @Override public String[] getSystemSharedLibraryNames() {
            return real.getSystemSharedLibraryNames();
        }
        @Override public List<SharedLibraryInfo> getSharedLibraries(
                int flags) {
            return real.getSharedLibraries(flags);
        }
        @Override public ChangedPackages getChangedPackages(
                int sequenceNumber) {
            return real.getChangedPackages(sequenceNumber);
        }
        @Override public FeatureInfo[] getSystemAvailableFeatures() {
            return real.getSystemAvailableFeatures();
        }
        @Override public boolean hasSystemFeature(String name) {
            return real.hasSystemFeature(name);
        }
        @Override public boolean hasSystemFeature(String name,
                                                  int version) {
            return real.hasSystemFeature(name, version);
        }

        private ResolveInfo rewriteActivity(ResolveInfo ri) {
            if (ri == null) return null;
            if (ri.activityInfo != null) {
                if (host(ri.activityInfo.packageName)) return null;
                if (orig(ri.activityInfo.packageName)) {
                    ActivityInfo info = activityInfo(e,
                            ri.activityInfo.name);
                    if (info == null)
                        info = receiverInfo(e, ri.activityInfo.name);
                    if (info != null) ri.activityInfo = info;
                    ri.resolvePackageName = e.origPkg;
                }
            }
            return ri;
        }
        private ResolveInfo rewriteService(ResolveInfo ri) {
            if (ri == null) return null;
            if (ri.serviceInfo != null) {
                if (host(ri.serviceInfo.packageName)) return null;
                if (orig(ri.serviceInfo.packageName)) {
                    ServiceInfo info = serviceInfo(e,
                            ri.serviceInfo.name);
                    if (info != null) ri.serviceInfo = info;
                    ri.resolvePackageName = e.origPkg;
                }
            }
            return ri;
        }
        private ResolveInfo rewriteProvider(ResolveInfo ri) {
            if (ri == null) return null;
            if (ri.providerInfo != null) {
                if (host(ri.providerInfo.packageName)) return null;
                if (orig(ri.providerInfo.packageName)) {
                    ProviderInfo info = providerInfoByName(e,
                            ri.providerInfo.name);
                    if (info != null) ri.providerInfo = info;
                    ri.resolvePackageName = e.origPkg;
                }
            }
            return ri;
        }
        private List<ResolveInfo> rewriteList(
                List<ResolveInfo> list, int kind) {
            List<ResolveInfo> out = new ArrayList<ResolveInfo>();
            if (list == null) return out;
            for (ResolveInfo ri : list) {
                ResolveInfo rewritten = kind == 0
                        ? rewriteActivity(ri)
                        : kind == 1 ? rewriteService(ri)
                                : rewriteProvider(ri);
                if (rewritten != null) out.add(rewritten);
            }
            return out;
        }

        @Override public ResolveInfo resolveActivity(Intent intent,
                                                     int flags) {
            ComponentName comp = intent == null ? null
                    : intent.getComponent();
            if (comp != null && orig(comp.getPackageName())) {
                ActivityInfo info = activityInfo(e,
                        comp.getClassName());
                if (info == null) return null;
                ResolveInfo ri = new ResolveInfo();
                ri.activityInfo = info;
                ri.resolvePackageName = e.origPkg;
                ri.isDefault = true;
                ri.match = IntentFilter.MATCH_CATEGORY_EMPTY;
                return ri;
            }
            if (comp != null && host(comp.getPackageName()))
                return null;
            return rewriteActivity(
                    real.resolveActivity(intent, flags));
        }

        @Override public List<ResolveInfo> queryIntentActivities(
                Intent intent, int flags) {
            return rewriteList(
                    real.queryIntentActivities(intent, flags), 0);
        }

        @Override public List<ResolveInfo>
                queryIntentActivityOptions(ComponentName caller,
                        Intent[] specifics, Intent intent,
                        int flags) {
            return rewriteList(real.queryIntentActivityOptions(
                    caller, specifics, intent, flags), 0);
        }

        @Override public List<ResolveInfo> queryBroadcastReceivers(
                Intent intent, int flags) {
            return rewriteList(
                    real.queryBroadcastReceivers(intent, flags), 0);
        }

        @Override public ResolveInfo resolveService(Intent intent,
                                                    int flags) {
            ComponentName comp = intent == null ? null
                    : intent.getComponent();
            if (comp != null && orig(comp.getPackageName())) {
                ServiceInfo info = serviceInfo(e,
                        comp.getClassName());
                if (info == null) return null;
                ResolveInfo ri = new ResolveInfo();
                ri.serviceInfo = info;
                ri.resolvePackageName = e.origPkg;
                ri.isDefault = true;
                ri.match = IntentFilter.MATCH_CATEGORY_EMPTY;
                return ri;
            }
            if (comp != null && host(comp.getPackageName()))
                return null;
            return rewriteService(
                    real.resolveService(intent, flags));
        }

        @Override public List<ResolveInfo> queryIntentServices(
                Intent intent, int flags) {
            return rewriteList(
                    real.queryIntentServices(intent, flags), 1);
        }

        @Override public List<ResolveInfo>
                queryIntentContentProviders(Intent intent,
                                            int flags) {
            return rewriteList(real.queryIntentContentProviders(
                    intent, flags), 2);
        }

        @Override public ProviderInfo resolveContentProvider(
                String authority, int flags) {
            ProviderInfo info = providerInfoByAuthority(e, authority);
            if (info != null) return info;
            // Stub authority presented back as the original.
            if (authority != null && authority.startsWith(
                    HOST_PKG + ".vstub")) {
                try {
                    String suffix = authority.substring(
                            (HOST_PKG + ".vstub").length());
                    int underscore = suffix.indexOf('_');
                    int index = Integer.parseInt(
                            suffix.substring(underscore + 1));
                    List<ProviderInfo> candidates =
                            e.providersForStub(index);
                    if (!candidates.isEmpty())
                        return cloneProvider(e, candidates.get(0));
                } catch (Exception ignored) {}
            }
            ProviderInfo realInfo =
                    real.resolveContentProvider(authority, flags);
            if (realInfo != null && host(realInfo.packageName))
                return null;
            if (realInfo != null && orig(realInfo.packageName))
                return cloneProvider(e, realInfo);
            return realInfo;
        }

        @Override public List<ProviderInfo> queryContentProviders(
                String processName, int uid, int flags) {
            if (uid == Process.myUid()
                    || (e.origUid > 0 && uid == e.origUid)
                    || e.origPkg.equals(processName)
                    || (processName != null && processName
                            .startsWith(e.origPkg + ":")))
                return allProviders(e);
            List<ProviderInfo> out = new ArrayList<ProviderInfo>();
            List<ProviderInfo> list =
                    real.queryContentProviders(processName, uid,
                            flags);
            if (list != null)
                for (ProviderInfo info : list) {
                    if (host(info.packageName)) continue;
                    out.add(orig(info.packageName)
                            ? cloneProvider(e, info) : info);
                }
            return out;
        }

        @Override public InstrumentationInfo getInstrumentationInfo(
                ComponentName component, int flags)
                throws NameNotFoundException {
            if (host(component.getPackageName()))
                throw notFound(component.flattenToString());
            return real.getInstrumentationInfo(component, flags);
        }

        @Override public List<InstrumentationInfo>
                queryInstrumentation(String targetPackage,
                                     int flags) {
            if (host(targetPackage))
                return new ArrayList<InstrumentationInfo>();
            return real.queryInstrumentation(targetPackage, flags);
        }

        private Drawable cloneDrawable(int resId) {
            if (resId == 0) return null;
            try {
                return e.resources.getDrawable(resId, null);
            } catch (Throwable error) {
                try { return e.resources.getDrawable(resId); }
                catch (Throwable ignored) { return null; }
            }
        }

        @Override public Drawable getDrawable(String pkg, int resId,
                                              ApplicationInfo ai) {
            if (orig(pkg)) {
                Drawable d = cloneDrawable(resId);
                if (d != null) return d;
            }
            return real.getDrawable(pkg, resId, ai);
        }

        private Drawable activityDrawable(ComponentName component,
                                          int kind)
                throws NameNotFoundException {
            ActivityInfo info = getActivityInfo(component, 0);
            int resId = kind == 0 ? info.getIconResource()
                    : kind == 1 ? info.getBannerResource()
                            : info.getLogoResource();
            Drawable d = cloneDrawable(resId);
            if (d == null && kind == 0)
                d = cloneDrawable(e.packageInfo.applicationInfo.icon);
            return d;
        }

        @Override public Drawable getActivityIcon(
                ComponentName component)
                throws NameNotFoundException {
            if (orig(component.getPackageName()))
                return activityDrawable(component, 0);
            if (host(component.getPackageName()))
                throw notFound(component.flattenToString());
            return real.getActivityIcon(component);
        }
        @Override public Drawable getActivityIcon(Intent intent)
                throws NameNotFoundException {
            ResolveInfo ri = resolveActivity(intent, 0);
            if (ri == null || ri.activityInfo == null)
                throw notFound(String.valueOf(intent));
            return getActivityIcon(new ComponentName(
                    ri.activityInfo.packageName, ri.activityInfo.name));
        }
        @Override public Drawable getActivityBanner(
                ComponentName component)
                throws NameNotFoundException {
            if (orig(component.getPackageName()))
                return activityDrawable(component, 1);
            if (host(component.getPackageName()))
                throw notFound(component.flattenToString());
            return real.getActivityBanner(component);
        }
        @Override public Drawable getActivityBanner(Intent intent)
                throws NameNotFoundException {
            ResolveInfo ri = resolveActivity(intent, 0);
            if (ri == null || ri.activityInfo == null)
                throw notFound(String.valueOf(intent));
            return getActivityBanner(new ComponentName(
                    ri.activityInfo.packageName, ri.activityInfo.name));
        }
        @Override public Drawable getDefaultActivityIcon() {
            return real.getDefaultActivityIcon();
        }

        @Override public Drawable getApplicationIcon(
                ApplicationInfo ai) {
            if (ai != null && orig(ai.packageName)) {
                Drawable d = cloneDrawable(ai.icon);
                if (d != null) return d;
                d = cloneDrawable(e.packageInfo.applicationInfo.icon);
                if (d != null) return d;
            }
            return real.getApplicationIcon(ai);
        }
        @Override public Drawable getApplicationIcon(String pkg)
                throws NameNotFoundException {
            if (orig(pkg)) return getApplicationIcon(spoofedAi(e));
            if (host(pkg)) throw notFound(pkg);
            return real.getApplicationIcon(pkg);
        }
        @Override public Drawable getApplicationBanner(
                ApplicationInfo ai) {
            if (ai != null && orig(ai.packageName)) {
                Drawable d = cloneDrawable(ai.banner);
                if (d != null) return d;
            }
            return real.getApplicationBanner(ai);
        }
        @Override public Drawable getApplicationBanner(String pkg)
                throws NameNotFoundException {
            if (orig(pkg))
                return getApplicationBanner(spoofedAi(e));
            if (host(pkg)) throw notFound(pkg);
            return real.getApplicationBanner(pkg);
        }
        @Override public Drawable getActivityLogo(
                ComponentName component)
                throws NameNotFoundException {
            if (orig(component.getPackageName()))
                return activityDrawable(component, 2);
            if (host(component.getPackageName()))
                throw notFound(component.flattenToString());
            return real.getActivityLogo(component);
        }
        @Override public Drawable getActivityLogo(Intent intent)
                throws NameNotFoundException {
            ResolveInfo ri = resolveActivity(intent, 0);
            if (ri == null || ri.activityInfo == null)
                throw notFound(String.valueOf(intent));
            return getActivityLogo(new ComponentName(
                    ri.activityInfo.packageName, ri.activityInfo.name));
        }
        @Override public Drawable getApplicationLogo(
                ApplicationInfo ai) {
            if (ai != null && orig(ai.packageName)) {
                Drawable d = cloneDrawable(ai.logo);
                if (d != null) return d;
            }
            return real.getApplicationLogo(ai);
        }
        @Override public Drawable getApplicationLogo(String pkg)
                throws NameNotFoundException {
            if (orig(pkg)) return getApplicationLogo(spoofedAi(e));
            if (host(pkg)) throw notFound(pkg);
            return real.getApplicationLogo(pkg);
        }

        @Override public Drawable getUserBadgedIcon(Drawable icon,
                                                    UserHandle user) {
            return real.getUserBadgedIcon(icon, user);
        }
        @Override public Drawable getUserBadgedDrawableForDensity(
                Drawable drawable, UserHandle user, Rect badgeLocation,
                int badgeDensity) {
            return real.getUserBadgedDrawableForDensity(drawable,
                    user, badgeLocation, badgeDensity);
        }
        @Override public CharSequence getUserBadgedLabel(
                CharSequence label, UserHandle user) {
            return real.getUserBadgedLabel(label, user);
        }

        @Override public CharSequence getText(String pkg, int resId,
                                              ApplicationInfo ai) {
            if (orig(pkg) && resId != 0) {
                try { return e.resources.getText(resId); }
                catch (Throwable ignored) {}
            }
            return real.getText(pkg, resId, ai);
        }

        @Override public XmlResourceParser getXml(String pkg,
                int resId, ApplicationInfo ai) {
            if (orig(pkg) && resId != 0) {
                try { return e.resources.getXml(resId); }
                catch (Throwable ignored) {}
            }
            return real.getXml(pkg, resId, ai);
        }

        @Override public CharSequence getApplicationLabel(
                ApplicationInfo ai) {
            if (ai != null && orig(ai.packageName)) {
                if (ai.nonLocalizedLabel != null)
                    return ai.nonLocalizedLabel;
                if (ai.labelRes != 0) {
                    try {
                        return e.resources.getText(ai.labelRes);
                    } catch (Throwable ignored) {}
                }
                return e.guestLabel;
            }
            return real.getApplicationLabel(ai);
        }

        @Override public Resources getResourcesForActivity(
                ComponentName component)
                throws NameNotFoundException {
            if (orig(component.getPackageName())) return e.resources;
            if (host(component.getPackageName()))
                throw notFound(component.flattenToString());
            return real.getResourcesForActivity(component);
        }
        @Override public Resources getResourcesForApplication(
                ApplicationInfo ai)
                throws NameNotFoundException {
            if (ai != null && orig(ai.packageName))
                return e.resources;
            if (ai != null && host(ai.packageName))
                throw notFound(ai.packageName);
            return real.getResourcesForApplication(ai);
        }
        @Override public Resources getResourcesForApplication(
                String pkg) throws NameNotFoundException {
            if (orig(pkg)) return e.resources;
            if (host(pkg)) throw notFound(pkg);
            return real.getResourcesForApplication(pkg);
        }

        @Override public PackageInfo getPackageArchiveInfo(
                String archiveFilePath, int flags) {
            PackageInfo pi = real.getPackageArchiveInfo(
                    archiveFilePath, flags);
            if (pi != null && orig(pi.packageName)) {
                PackageInfo clone = buildPackageInfo(e, flags);
                if (clone.applicationInfo != null
                        && archiveFilePath != null)
                    clone.applicationInfo.sourceDir = archiveFilePath;
                return clone;
            }
            return pi;
        }

        @Override public void verifyPendingInstall(int id,
                                                   int verificationCode) {
            real.verifyPendingInstall(id, verificationCode);
        }
        @Override public void extendVerificationTimeout(int id,
                int verificationCodeAtTimeout, long millisecondsToDelay) {
            real.extendVerificationTimeout(id,
                    verificationCodeAtTimeout, millisecondsToDelay);
        }
        @Override public void setInstallerPackageName(
                String targetPackage, String installerPackageName) {
            if (orig(targetPackage) || host(targetPackage)) return;
            real.setInstallerPackageName(targetPackage,
                    installerPackageName);
        }
        @Override public String getInstallerPackageName(String pkg) {
            if (orig(pkg)) {
                if (e.installerPackageName != null
                        && !e.installerPackageName.isEmpty())
                    return e.installerPackageName;
                return real.getInstallerPackageName(pkg);
            }
            if (host(pkg)) return null;
            return real.getInstallerPackageName(pkg);
        }

        @Override public void addPackageToPreferred(String pkg) {
            if (!orig(pkg) && !host(pkg))
                real.addPackageToPreferred(pkg);
        }
        @Override public void removePackageFromPreferred(String pkg) {
            if (!orig(pkg) && !host(pkg))
                real.removePackageFromPreferred(pkg);
        }
        @Override public List<PackageInfo> getPreferredPackages(
                int flags) {
            List<PackageInfo> out = new ArrayList<PackageInfo>();
            for (PackageInfo pi : real.getPreferredPackages(flags)) {
                if (host(pi.packageName)) continue;
                out.add(orig(pi.packageName)
                        ? buildPackageInfo(e, flags) : pi);
            }
            return out;
        }
        @Override public void addPreferredActivity(
                IntentFilter filter, int match,
                ComponentName[] set, ComponentName activity) {
            if (activity != null
                    && (orig(activity.getPackageName())
                            || host(activity.getPackageName())))
                return;
            real.addPreferredActivity(filter, match, set, activity);
        }
        @Override public void clearPackagePreferredActivities(
                String pkg) {
            if (!orig(pkg) && !host(pkg))
                real.clearPackagePreferredActivities(pkg);
        }
        @Override public int getPreferredActivities(
                List<IntentFilter> outFilters,
                List<ComponentName> outActivities, String pkg) {
            if (orig(pkg) || host(pkg)) return 0;
            return real.getPreferredActivities(outFilters,
                    outActivities, pkg);
        }

        @Override public void setComponentEnabledSetting(
                ComponentName component, int newState, int flags) {
            if (orig(component.getPackageName())) {
                e.componentEnabled.put(component.getClassName(),
                        newState);
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "setComponentEnabledSetting "
                                + component.flattenToShortString()
                                + " = " + newState
                                + " (virtual, original app untouched)");
                return;
            }
            if (host(component.getPackageName())) return;
            real.setComponentEnabledSetting(component, newState,
                    flags);
        }
        @Override public int getComponentEnabledSetting(
                ComponentName component) {
            if (orig(component.getPackageName())) {
                Integer state = e.componentEnabled.get(
                        component.getClassName());
                return state == null
                        ? PackageManager
                                .COMPONENT_ENABLED_STATE_DEFAULT
                        : state;
            }
            if (host(component.getPackageName()))
                return PackageManager
                        .COMPONENT_ENABLED_STATE_DISABLED;
            return real.getComponentEnabledSetting(component);
        }
        @Override public void setApplicationEnabledSetting(
                String pkg, int newState, int flags) {
            if (orig(pkg)) {
                e.applicationEnabledState = newState;
                return;
            }
            if (host(pkg)) return;
            real.setApplicationEnabledSetting(pkg, newState, flags);
        }
        @Override public int getApplicationEnabledSetting(
                String pkg) {
            if (orig(pkg)) return e.applicationEnabledState;
            if (host(pkg))
                return PackageManager
                        .COMPONENT_ENABLED_STATE_DISABLED;
            return real.getApplicationEnabledSetting(pkg);
        }
        @Override public boolean isSafeMode() {
            return real.isSafeMode();
        }
        @Override public void setApplicationCategoryHint(String pkg,
                                                         int category) {
            if (!orig(pkg) && !host(pkg))
                real.setApplicationCategoryHint(pkg, category);
        }
        @Override public PackageInstaller getPackageInstaller() {
            return real.getPackageInstaller();
        }
        @Override public boolean canRequestPackageInstalls() {
            return real.canRequestPackageInstalls();
        }

        // ==========================================================
        // v37 ROOT-CAUSE FIX (v36 on-device log): the clone reached
        // LaunchActivity resumed, then crashed on a Telegram
        // background thread with UnsupportedOperationException:
        // "getPackageInfo not implemented in subclass". The int-
        // flag overloads above were implemented, but the API 33+
        // flag-object overloads (PackageInfoFlags and friends)
        // were not, and the framework base class implements those
        // by throwing UnsupportedOperationException. Any modern
        // app calling getPackageInfo(pkg, PackageInfoFlags.of(...))
        // therefore crashed the clone. Below is the COMPLETE
        // remaining PackageManager surface (audited against the
        // API 35 android.jar: every abstract method was already
        // implemented above; every concrete method that can throw
        // "not implemented in subclass" is now overridden here),
        // so no PackageManager call from clone code can hit that
        // base-class throw again. Rules unchanged: the clone
        // package is answered from the virtual record with its
        // original identity/signature/components, the host
        // package stays hidden, everything else delegates to the
        // real PackageManager (with an int-flag fallback if the
        // real implementation ever lacks a flag-object overload).
        // ==========================================================

        private final Map<String, Set<String>> mimeGroups =
                new HashMap<String, Set<String>>();

        private static int intFlags(long value) {
            return (int) value;
        }

        // ---- API 33+ flag-object overloads ----

        @Override public PackageInfo getPackageInfo(String pkg,
                PackageManager.PackageInfoFlags flags)
                throws NameNotFoundException {
            long value = flags == null ? 0 : flags.getValue();
            if (orig(pkg)) return buildPackageInfo(e, intFlags(value));
            if (host(pkg)) throw notFound(pkg);
            try {
                return real.getPackageInfo(pkg, flags);
            } catch (UnsupportedOperationException unsupported) {
                return real.getPackageInfo(pkg, intFlags(value));
            }
        }

        @Override public PackageInfo getPackageInfo(
                VersionedPackage versioned,
                PackageManager.PackageInfoFlags flags)
                throws NameNotFoundException {
            String pkg = versioned == null ? null
                    : versioned.getPackageName();
            long value = flags == null ? 0 : flags.getValue();
            if (orig(pkg)) return buildPackageInfo(e, intFlags(value));
            if (host(pkg)) throw notFound(pkg);
            try {
                return real.getPackageInfo(versioned, flags);
            } catch (UnsupportedOperationException unsupported) {
                return real.getPackageInfo(versioned,
                        intFlags(value));
            }
        }

        @Override public int[] getPackageGids(String pkg,
                PackageManager.PackageInfoFlags flags)
                throws NameNotFoundException {
            long value = flags == null ? 0 : flags.getValue();
            if (orig(pkg) || host(pkg))
                return getPackageGids(pkg, intFlags(value));
            try {
                return real.getPackageGids(pkg, flags);
            } catch (UnsupportedOperationException unsupported) {
                return real.getPackageGids(pkg, intFlags(value));
            }
        }

        @Override public int getPackageUid(String pkg,
                PackageManager.PackageInfoFlags flags)
                throws NameNotFoundException {
            long value = flags == null ? 0 : flags.getValue();
            if (orig(pkg) || host(pkg))
                return getPackageUid(pkg, intFlags(value));
            try {
                return real.getPackageUid(pkg, flags);
            } catch (UnsupportedOperationException unsupported) {
                return real.getPackageUid(pkg, intFlags(value));
            }
        }

        @Override public ApplicationInfo getApplicationInfo(
                String pkg,
                PackageManager.ApplicationInfoFlags flags)
                throws NameNotFoundException {
            long value = flags == null ? 0 : flags.getValue();
            if (orig(pkg)) return spoofedAi(e);
            if (host(pkg)) throw notFound(pkg);
            try {
                return real.getApplicationInfo(pkg, flags);
            } catch (UnsupportedOperationException unsupported) {
                return real.getApplicationInfo(pkg, intFlags(value));
            }
        }

        @Override public ActivityInfo getActivityInfo(
                ComponentName component,
                PackageManager.ComponentInfoFlags flags)
                throws NameNotFoundException {
            long value = flags == null ? 0 : flags.getValue();
            if (component == null
                    || orig(component.getPackageName())
                    || host(component.getPackageName()))
                return getActivityInfo(component, intFlags(value));
            try {
                return real.getActivityInfo(component, flags);
            } catch (UnsupportedOperationException unsupported) {
                return real.getActivityInfo(component,
                        intFlags(value));
            }
        }

        @Override public ActivityInfo getReceiverInfo(
                ComponentName component,
                PackageManager.ComponentInfoFlags flags)
                throws NameNotFoundException {
            long value = flags == null ? 0 : flags.getValue();
            if (component == null
                    || orig(component.getPackageName())
                    || host(component.getPackageName()))
                return getReceiverInfo(component, intFlags(value));
            try {
                return real.getReceiverInfo(component, flags);
            } catch (UnsupportedOperationException unsupported) {
                return real.getReceiverInfo(component,
                        intFlags(value));
            }
        }

        @Override public ServiceInfo getServiceInfo(
                ComponentName component,
                PackageManager.ComponentInfoFlags flags)
                throws NameNotFoundException {
            long value = flags == null ? 0 : flags.getValue();
            if (component == null
                    || orig(component.getPackageName())
                    || host(component.getPackageName()))
                return getServiceInfo(component, intFlags(value));
            try {
                return real.getServiceInfo(component, flags);
            } catch (UnsupportedOperationException unsupported) {
                return real.getServiceInfo(component,
                        intFlags(value));
            }
        }

        @Override public ProviderInfo getProviderInfo(
                ComponentName component,
                PackageManager.ComponentInfoFlags flags)
                throws NameNotFoundException {
            long value = flags == null ? 0 : flags.getValue();
            if (component == null
                    || orig(component.getPackageName())
                    || host(component.getPackageName()))
                return getProviderInfo(component, intFlags(value));
            try {
                return real.getProviderInfo(component, flags);
            } catch (UnsupportedOperationException unsupported) {
                return real.getProviderInfo(component,
                        intFlags(value));
            }
        }

        @Override public List<PackageInfo> getInstalledPackages(
                PackageManager.PackageInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            List<PackageInfo> realList;
            try {
                realList = real.getInstalledPackages(flags);
            } catch (UnsupportedOperationException unsupported) {
                return getInstalledPackages(intFlags(value));
            }
            List<PackageInfo> out = new ArrayList<PackageInfo>();
            boolean seenOrig = false;
            if (realList != null)
                for (PackageInfo pi : realList) {
                    if (host(pi.packageName)) continue;
                    if (orig(pi.packageName)) {
                        out.add(buildPackageInfo(e,
                                intFlags(value)));
                        seenOrig = true;
                    } else out.add(pi);
                }
            if (!seenOrig)
                out.add(buildPackageInfo(e, intFlags(value)));
            return out;
        }

        @Override public List<PackageInfo>
                getPackagesHoldingPermissions(String[] permissions,
                        PackageManager.PackageInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            List<PackageInfo> realList;
            try {
                realList = real.getPackagesHoldingPermissions(
                        permissions, flags);
            } catch (UnsupportedOperationException unsupported) {
                return getPackagesHoldingPermissions(permissions,
                        intFlags(value));
            }
            List<PackageInfo> out = new ArrayList<PackageInfo>();
            if (realList != null)
                for (PackageInfo pi : realList) {
                    if (host(pi.packageName)) continue;
                    out.add(orig(pi.packageName)
                            ? buildPackageInfo(e, intFlags(value))
                            : pi);
                }
            return out;
        }

        @Override public List<ApplicationInfo>
                getInstalledApplications(
                        PackageManager.ApplicationInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            List<ApplicationInfo> realList;
            try {
                realList = real.getInstalledApplications(flags);
            } catch (UnsupportedOperationException unsupported) {
                return getInstalledApplications(intFlags(value));
            }
            List<ApplicationInfo> out =
                    new ArrayList<ApplicationInfo>();
            boolean seenOrig = false;
            if (realList != null)
                for (ApplicationInfo ai : realList) {
                    if (host(ai.packageName)) continue;
                    if (orig(ai.packageName)) {
                        out.add(spoofedAi(e));
                        seenOrig = true;
                    } else out.add(ai);
                }
            if (!seenOrig) out.add(spoofedAi(e));
            return out;
        }

        @Override public List<SharedLibraryInfo> getSharedLibraries(
                PackageManager.PackageInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            try {
                return real.getSharedLibraries(flags);
            } catch (UnsupportedOperationException unsupported) {
                return real.getSharedLibraries(intFlags(value));
            }
        }

        @Override public ResolveInfo resolveActivity(Intent intent,
                PackageManager.ResolveInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            ComponentName comp = intent == null ? null
                    : intent.getComponent();
            if (comp != null && (orig(comp.getPackageName())
                    || host(comp.getPackageName())))
                return resolveActivity(intent, intFlags(value));
            try {
                return rewriteActivity(
                        real.resolveActivity(intent, flags));
            } catch (UnsupportedOperationException unsupported) {
                return resolveActivity(intent, intFlags(value));
            }
        }

        @Override public List<ResolveInfo> queryIntentActivities(
                Intent intent,
                PackageManager.ResolveInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            try {
                return rewriteList(
                        real.queryIntentActivities(intent, flags), 0);
            } catch (UnsupportedOperationException unsupported) {
                return queryIntentActivities(intent,
                        intFlags(value));
            }
        }

        @Override public List<ResolveInfo>
                queryIntentActivityOptions(ComponentName caller,
                        List<Intent> specifics, Intent intent,
                        PackageManager.ResolveInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            try {
                return rewriteList(real.queryIntentActivityOptions(
                        caller, specifics, intent, flags), 0);
            } catch (UnsupportedOperationException unsupported) {
                Intent[] array = specifics == null ? null
                        : specifics.toArray(new Intent[0]);
                return queryIntentActivityOptions(caller, array,
                        intent, intFlags(value));
            }
        }

        @Override public List<ResolveInfo> queryBroadcastReceivers(
                Intent intent,
                PackageManager.ResolveInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            try {
                return rewriteList(
                        real.queryBroadcastReceivers(intent, flags),
                        0);
            } catch (UnsupportedOperationException unsupported) {
                return queryBroadcastReceivers(intent,
                        intFlags(value));
            }
        }

        @Override public ResolveInfo resolveService(Intent intent,
                PackageManager.ResolveInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            ComponentName comp = intent == null ? null
                    : intent.getComponent();
            if (comp != null && (orig(comp.getPackageName())
                    || host(comp.getPackageName())))
                return resolveService(intent, intFlags(value));
            try {
                return rewriteService(
                        real.resolveService(intent, flags));
            } catch (UnsupportedOperationException unsupported) {
                return resolveService(intent, intFlags(value));
            }
        }

        @Override public List<ResolveInfo> queryIntentServices(
                Intent intent,
                PackageManager.ResolveInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            try {
                return rewriteList(
                        real.queryIntentServices(intent, flags), 1);
            } catch (UnsupportedOperationException unsupported) {
                return queryIntentServices(intent, intFlags(value));
            }
        }

        @Override public List<ResolveInfo>
                queryIntentContentProviders(Intent intent,
                        PackageManager.ResolveInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            try {
                return rewriteList(
                        real.queryIntentContentProviders(intent,
                                flags), 2);
            } catch (UnsupportedOperationException unsupported) {
                return queryIntentContentProviders(intent,
                        intFlags(value));
            }
        }

        @Override public ProviderInfo resolveContentProvider(
                String authority,
                PackageManager.ComponentInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            if (providerInfoByAuthority(e, authority) != null)
                return resolveContentProvider(authority,
                        intFlags(value));
            try {
                ProviderInfo info = real.resolveContentProvider(
                        authority, flags);
                if (info != null && host(info.packageName))
                    return null;
                if (info != null && orig(info.packageName))
                    return cloneProvider(e, info);
                return info;
            } catch (UnsupportedOperationException unsupported) {
                return resolveContentProvider(authority,
                        intFlags(value));
            }
        }

        @Override public List<ProviderInfo> queryContentProviders(
                String processName, int uid,
                PackageManager.ComponentInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            if (uid == Process.myUid()
                    || (e.origUid > 0 && uid == e.origUid)
                    || e.origPkg.equals(processName)
                    || (processName != null && processName
                            .startsWith(e.origPkg + ":")))
                return allProviders(e);
            try {
                List<ProviderInfo> out =
                        new ArrayList<ProviderInfo>();
                List<ProviderInfo> list =
                        real.queryContentProviders(processName, uid,
                                flags);
                if (list != null)
                    for (ProviderInfo info : list) {
                        if (host(info.packageName)) continue;
                        out.add(orig(info.packageName)
                                ? cloneProvider(e, info) : info);
                    }
                return out;
            } catch (UnsupportedOperationException unsupported) {
                return queryContentProviders(processName, uid,
                        intFlags(value));
            }
        }

        @Override public PackageInfo getPackageArchiveInfo(
                String archiveFilePath,
                PackageManager.PackageInfoFlags flags) {
            long value = flags == null ? 0 : flags.getValue();
            PackageInfo pi;
            try {
                pi = real.getPackageArchiveInfo(archiveFilePath,
                        flags);
            } catch (UnsupportedOperationException unsupported) {
                return getPackageArchiveInfo(archiveFilePath,
                        intFlags(value));
            }
            if (pi != null && orig(pi.packageName)) {
                PackageInfo clone =
                        buildPackageInfo(e, intFlags(value));
                if (clone.applicationInfo != null
                        && archiveFilePath != null)
                    clone.applicationInfo.sourceDir = archiveFilePath;
                return clone;
            }
            if (pi != null && host(pi.packageName)) return null;
            return pi;
        }

        @Override public Resources getResourcesForApplication(
                ApplicationInfo ai, Configuration config)
                throws NameNotFoundException {
            if (ai != null && orig(ai.packageName))
                return e.resources;
            if (ai != null && host(ai.packageName))
                throw notFound(ai.packageName);
            try {
                return real.getResourcesForApplication(ai, config);
            } catch (UnsupportedOperationException unsupported) {
                return real.getResourcesForApplication(ai);
            }
        }

        // ---- Signing certificate checks ----

        private Signature[] cloneSignatures() {
            if (e.packageInfo != null
                    && e.packageInfo.signatures != null
                    && e.packageInfo.signatures.length > 0)
                return e.packageInfo.signatures;
            if (e.origInstalledInfo != null
                    && e.origInstalledInfo.signatures != null
                    && e.origInstalledInfo.signatures.length > 0)
                return e.origInstalledInfo.signatures;
            if (Build.VERSION.SDK_INT >= 28) {
                try {
                    if (e.packageInfo != null
                            && e.packageInfo.signingInfo != null)
                        return e.packageInfo.signingInfo
                                .getApkContentsSigners();
                    if (e.origInstalledInfo != null
                            && e.origInstalledInfo.signingInfo
                                    != null)
                        return e.origInstalledInfo.signingInfo
                                .getApkContentsSigners();
                } catch (Throwable ignored) {}
            }
            return null;
        }

        private static boolean signatureMatches(Signature[] sigs,
                byte[] certificate, int type) {
            if (sigs == null || certificate == null) return false;
            for (Signature sig : sigs) {
                if (sig == null) continue;
                try {
                    byte[] candidate;
                    if (type == CERT_INPUT_SHA256) {
                        MessageDigest md = MessageDigest
                                .getInstance("SHA-256");
                        candidate = md.digest(sig.toByteArray());
                    } else {
                        candidate = sig.toByteArray();
                    }
                    if (Arrays.equals(candidate, certificate))
                        return true;
                } catch (Throwable ignored) {}
            }
            return false;
        }

        @Override public boolean hasSigningCertificate(String pkg,
                byte[] certificate, int type) {
            if (orig(pkg))
                return signatureMatches(cloneSignatures(),
                        certificate, type);
            if (host(pkg)) return false;
            try {
                return real.hasSigningCertificate(pkg, certificate,
                        type);
            } catch (UnsupportedOperationException unsupported) {
                try {
                    PackageInfo info = real.getPackageInfo(pkg,
                            GET_SIGNATURES);
                    return signatureMatches(info.signatures,
                            certificate, type);
                } catch (Exception error) {
                    return false;
                }
            }
        }

        @Override public boolean hasSigningCertificate(int uid,
                byte[] certificate, int type) {
            if (uid == Process.myUid()
                    || (e.origUid > 0 && uid == e.origUid))
                return signatureMatches(cloneSignatures(),
                        certificate, type);
            try {
                return real.hasSigningCertificate(uid, certificate,
                        type);
            } catch (UnsupportedOperationException unsupported) {
                String[] pkgs = getPackagesForUid(uid);
                if (pkgs != null)
                    for (String pkg : pkgs)
                        if (hasSigningCertificate(pkg, certificate,
                                type))
                            return true;
                return false;
            }
        }

        // ---- Install source / suspended / stopped / archivable ----

        private InstallSourceInfo synthesizedInstallSource() {
            // Original app no longer installed: present the
            // recorded installer of the clone. InstallSourceInfo
            // has no public constructor, so build it reflectively
            // (widest constructor; String fields in declaration
            // order are initiating/originating/installing/
            // update-owner).
            try {
                Class<?> clazz = Class.forName(
                        "android.content.pm.InstallSourceInfo");
                Constructor<?> best = null;
                for (Constructor<?> ctor
                        : clazz.getDeclaredConstructors())
                    if (best == null
                            || ctor.getParameterTypes().length
                                    > best.getParameterTypes()
                                            .length)
                        best = ctor;
                if (best == null
                        || best.getParameterTypes().length < 2)
                    return null;
                String installer = e.installerPackageName;
                if (installer != null && installer.isEmpty())
                    installer = null;
                Object signingInfo = null;
                if (Build.VERSION.SDK_INT >= 28) {
                    try {
                        signingInfo = e.packageInfo == null ? null
                                : e.packageInfo.signingInfo;
                        if (signingInfo == null
                                && e.origInstalledInfo != null)
                            signingInfo = e.origInstalledInfo
                                    .signingInfo;
                    } catch (Throwable ignored) {}
                }
                Class<?>[] types = best.getParameterTypes();
                Object[] args = new Object[types.length];
                int stringIndex = 0;
                for (int i = 0; i < types.length; i++) {
                    if (types[i] == String.class) {
                        args[i] = stringIndex < 3 ? installer
                                : null;
                        stringIndex++;
                    } else if (types[i].isInstance(signingInfo)) {
                        args[i] = signingInfo;
                    } else if (types[i] == int.class) {
                        args[i] = Integer.valueOf(0);
                    } else if (types[i].isPrimitive()) {
                        args[i] = types[i] == boolean.class
                                ? Boolean.FALSE
                                : types[i] == long.class
                                        ? Long.valueOf(0)
                                        : Integer.valueOf(0);
                    } else {
                        args[i] = null;
                    }
                }
                best.setAccessible(true);
                return (InstallSourceInfo) best.newInstance(args);
            } catch (Throwable error) {
                return null;
            }
        }

        @Override public InstallSourceInfo getInstallSourceInfo(
                String pkg) throws NameNotFoundException {
            if (host(pkg)) throw notFound(pkg);
            try {
                // For the clone package this returns the original
                // app's install source, which is exactly the
                // identity the clone presents.
                return real.getInstallSourceInfo(pkg);
            } catch (NameNotFoundException notFound) {
                if (orig(pkg)) {
                    InstallSourceInfo info =
                            synthesizedInstallSource();
                    if (info != null) return info;
                }
                throw notFound;
            } catch (UnsupportedOperationException unsupported) {
                if (orig(pkg)) {
                    InstallSourceInfo info =
                            synthesizedInstallSource();
                    if (info != null) return info;
                }
                throw notFound(pkg);
            }
        }

        @Override public boolean isPackageSuspended(String pkg)
                throws NameNotFoundException {
            if (orig(pkg)) return false;
            if (host(pkg)) throw notFound(pkg);
            try {
                return real.isPackageSuspended(pkg);
            } catch (UnsupportedOperationException unsupported) {
                return false;
            }
        }

        @Override public boolean isPackageSuspended() {
            return false;
        }

        @Override public Bundle getSuspendedPackageAppExtras() {
            return null;
        }

        @Override public boolean isPackageStopped(String pkg)
                throws NameNotFoundException {
            if (orig(pkg)) return false;
            if (host(pkg)) throw notFound(pkg);
            try {
                return real.isPackageStopped(pkg);
            } catch (UnsupportedOperationException unsupported) {
                return false;
            }
        }

        @Override public boolean isAppArchivable(String pkg)
                throws NameNotFoundException {
            if (orig(pkg)) return false;
            if (host(pkg)) throw notFound(pkg);
            try {
                return real.isAppArchivable(pkg);
            } catch (UnsupportedOperationException unsupported) {
                return false;
            }
        }

        @Override public ArchivedPackageInfo getArchivedPackage(
                String pkg) {
            if (orig(pkg) || host(pkg)) return null;
            try {
                return real.getArchivedPackage(pkg);
            } catch (UnsupportedOperationException unsupported) {
                return null;
            }
        }

        @Override public void relinquishUpdateOwnership(
                String pkg) {
            if (orig(pkg) || host(pkg)) return;
            try {
                real.relinquishUpdateOwnership(pkg);
            } catch (UnsupportedOperationException unsupported) {
                // No-op: update ownership stays as it is.
            }
        }

        @Override public boolean isDeviceUpgrading() {
            try {
                return real.isDeviceUpgrading();
            } catch (UnsupportedOperationException unsupported) {
                return false;
            }
        }

        @Override public boolean
                getSyntheticAppDetailsActivityEnabled(String pkg) {
            if (orig(pkg) || host(pkg)) return false;
            try {
                return real
                        .getSyntheticAppDetailsActivityEnabled(pkg);
            } catch (UnsupportedOperationException unsupported) {
                return false;
            }
        }

        // ---- Launch intent sender ----

        @Override public IntentSender
                getLaunchIntentSenderForPackage(String pkg) {
            if (host(pkg)) return null;
            if (!orig(pkg)) {
                try {
                    return real.getLaunchIntentSenderForPackage(pkg);
                } catch (UnsupportedOperationException unsupported) {
                    // Fall through to the PendingIntent form.
                }
            }
            Intent intent = getLaunchIntentForPackage(pkg);
            if (intent == null) return null;
            PendingIntent pending = PendingIntent.getActivity(
                    e.hostCtx, e.slot, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | PendingIntent.FLAG_IMMUTABLE);
            return pending == null ? null
                    : pending.getIntentSender();
        }

        // ---- Permission groups / restricted permissions ----

        @Override public void getPlatformPermissionsForGroup(
                String permissionGroupName,
                java.util.concurrent.Executor executor,
                java.util.function.Consumer<List<String>> callback) {
            try {
                real.getPlatformPermissionsForGroup(
                        permissionGroupName, executor, callback);
            } catch (UnsupportedOperationException unsupported) {
                if (executor != null && callback != null)
                    executor.execute(new Runnable() {
                        @Override public void run() {
                            callback.accept(
                                    Collections.<String>emptyList());
                        }
                    });
            }
        }

        @Override public void getGroupOfPlatformPermission(
                String permissionName,
                java.util.concurrent.Executor executor,
                java.util.function.Consumer<String> callback) {
            try {
                real.getGroupOfPlatformPermission(permissionName,
                        executor, callback);
            } catch (UnsupportedOperationException unsupported) {
                if (executor != null && callback != null)
                    executor.execute(new Runnable() {
                        @Override public void run() {
                            callback.accept(null);
                        }
                    });
            }
        }

        @Override public Set<String>
                getWhitelistedRestrictedPermissions(String pkg,
                        int flags) {
            if (host(pkg)) return Collections.emptySet();
            try {
                Set<String> result = real
                        .getWhitelistedRestrictedPermissions(
                                orig(pkg) ? HOST_PKG : pkg, flags);
                return result == null
                        ? Collections.<String>emptySet() : result;
            } catch (UnsupportedOperationException unsupported) {
                return Collections.emptySet();
            }
        }

        @Override public boolean addWhitelistedRestrictedPermission(
                String pkg, String permission, int flags) {
            if (host(pkg)) return false;
            try {
                return real.addWhitelistedRestrictedPermission(
                        orig(pkg) ? HOST_PKG : pkg, permission,
                        flags);
            } catch (UnsupportedOperationException unsupported) {
                return false;
            }
        }

        @Override public boolean
                removeWhitelistedRestrictedPermission(String pkg,
                        String permission, int flags) {
            if (host(pkg)) return false;
            try {
                return real.removeWhitelistedRestrictedPermission(
                        orig(pkg) ? HOST_PKG : pkg, permission,
                        flags);
            } catch (UnsupportedOperationException unsupported) {
                return false;
            }
        }

        @Override public boolean setAutoRevokeWhitelisted(
                String pkg, boolean whitelisted) {
            if (host(pkg)) return false;
            try {
                return real.setAutoRevokeWhitelisted(
                        orig(pkg) ? HOST_PKG : pkg, whitelisted);
            } catch (UnsupportedOperationException unsupported) {
                return false;
            }
        }

        @Override public boolean isAutoRevokeWhitelisted(
                String pkg) {
            if (host(pkg)) return false;
            try {
                return real.isAutoRevokeWhitelisted(
                        orig(pkg) ? HOST_PKG : pkg);
            } catch (UnsupportedOperationException unsupported) {
                return false;
            }
        }

        @Override public boolean isAutoRevokeWhitelisted() {
            try {
                return real.isAutoRevokeWhitelisted();
            } catch (UnsupportedOperationException unsupported) {
                return isAutoRevokeWhitelisted(e.origPkg);
            }
        }

        @Override public CharSequence
                getBackgroundPermissionOptionLabel() {
            try {
                return real.getBackgroundPermissionOptionLabel();
            } catch (UnsupportedOperationException unsupported) {
                return null;
            }
        }

        // ---- Modules / component settings batch ----

        @Override public List<ModuleInfo> getInstalledModules(
                int flags) {
            try {
                List<ModuleInfo> result =
                        real.getInstalledModules(flags);
                return result == null
                        ? Collections.<ModuleInfo>emptyList()
                        : result;
            } catch (UnsupportedOperationException unsupported) {
                return Collections.emptyList();
            }
        }

        @Override public void setComponentEnabledSettings(
                List<PackageManager.ComponentEnabledSetting>
                        settings) {
            if (settings == null) return;
            for (PackageManager.ComponentEnabledSetting setting
                    : settings) {
                if (setting == null
                        || setting.getComponentName() == null)
                    continue;
                setComponentEnabledSetting(
                        setting.getComponentName(),
                        setting.getEnabledState(),
                        setting.getEnabledFlags());
            }
        }

        // ---- Checksums ----

        @Override public void requestChecksums(String pkg,
                boolean includeSplits, int required,
                List<Certificate> trustedCertificates,
                PackageManager.OnChecksumsReadyListener listener)
                throws CertificateEncodingException,
                        NameNotFoundException {
            if (host(pkg)) throw notFound(pkg);
            try {
                // For the clone package the original app's APK is
                // byte-identical to the clone's copy, so its
                // checksums are the clone's checksums.
                real.requestChecksums(pkg, includeSplits, required,
                        trustedCertificates, listener);
            } catch (NameNotFoundException notFound) {
                if (!orig(pkg)) throw notFound;
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "requestChecksums: original app not "
                                + "installed, reporting no "
                                + "checksums for clone");
                if (listener != null)
                    listener.onChecksumsReady(
                            Collections.<android.content.pm
                                    .ApkChecksum>emptyList());
            } catch (UnsupportedOperationException unsupported) {
                if (listener != null)
                    listener.onChecksumsReady(
                            Collections.<android.content.pm
                                    .ApkChecksum>emptyList());
            }
        }

        // ---- Default icon / mime groups (virtual, per clone) ----

        @Override public boolean isDefaultApplicationIcon(
                Drawable icon) {
            try {
                return real.isDefaultApplicationIcon(icon);
            } catch (UnsupportedOperationException unsupported) {
                return false;
            }
        }

        @Override public void setMimeGroup(String mimeGroup,
                Set<String> mimeTypes) {
            if (mimeGroup == null) return;
            mimeGroups.put(mimeGroup, mimeTypes == null
                    ? Collections.<String>emptySet()
                    : new HashSet<String>(mimeTypes));
        }

        @Override public Set<String> getMimeGroup(
                String mimeGroup) {
            Set<String> result = mimeGroup == null ? null
                    : mimeGroups.get(mimeGroup);
            return result == null
                    ? Collections.<String>emptySet()
                    : new HashSet<String>(result);
        }

        // ---- Manifest properties ----

        @Override public PackageManager.Property getProperty(
                String propertyName, String pkg)
                throws NameNotFoundException {
            if (host(pkg)) throw notFound(pkg);
            try {
                // Clone package: the original app's manifest
                // properties are the clone's properties.
                return real.getProperty(propertyName, pkg);
            } catch (UnsupportedOperationException unsupported) {
                throw notFound(pkg);
            }
        }

        @Override public PackageManager.Property getProperty(
                String propertyName, ComponentName component)
                throws NameNotFoundException {
            if (component != null
                    && host(component.getPackageName()))
                throw notFound(component.flattenToString());
            try {
                return real.getProperty(propertyName, component);
            } catch (UnsupportedOperationException unsupported) {
                throw notFound(component == null ? propertyName
                        : component.flattenToString());
            }
        }

        private List<PackageManager.Property> filterProperties(
                List<PackageManager.Property> list) {
            List<PackageManager.Property> out =
                    new ArrayList<PackageManager.Property>();
            if (list != null)
                for (PackageManager.Property property : list) {
                    if (property != null
                            && host(property.getPackageName()))
                        continue;
                    out.add(property);
                }
            return out;
        }

        @Override public List<PackageManager.Property>
                queryApplicationProperty(String propertyName) {
            try {
                return filterProperties(
                        real.queryApplicationProperty(propertyName));
            } catch (UnsupportedOperationException unsupported) {
                return Collections.emptyList();
            }
        }

        @Override public List<PackageManager.Property>
                queryActivityProperty(String propertyName) {
            try {
                return filterProperties(
                        real.queryActivityProperty(propertyName));
            } catch (UnsupportedOperationException unsupported) {
                return Collections.emptyList();
            }
        }

        @Override public List<PackageManager.Property>
                queryProviderProperty(String propertyName) {
            try {
                return filterProperties(
                        real.queryProviderProperty(propertyName));
            } catch (UnsupportedOperationException unsupported) {
                return Collections.emptyList();
            }
        }

        @Override public List<PackageManager.Property>
                queryReceiverProperty(String propertyName) {
            try {
                return filterProperties(
                        real.queryReceiverProperty(propertyName));
            } catch (UnsupportedOperationException unsupported) {
                return Collections.emptyList();
            }
        }

        @Override public List<PackageManager.Property>
                queryServiceProperty(String propertyName) {
            try {
                return filterProperties(
                        real.queryServiceProperty(propertyName));
            } catch (UnsupportedOperationException unsupported) {
                return Collections.emptyList();
            }
        }

        // ---- Package visibility ----

        @Override public boolean canPackageQuery(String sourcePkg,
                String targetPkg) throws NameNotFoundException {
            if (orig(sourcePkg)) return !host(targetPkg);
            if (host(sourcePkg)) throw notFound(sourcePkg);
            if (orig(targetPkg)) return true;
            if (host(targetPkg)) return false;
            try {
                return real.canPackageQuery(sourcePkg, targetPkg);
            } catch (UnsupportedOperationException unsupported) {
                return true;
            }
        }

        @Override public boolean[] canPackageQuery(
                String sourcePkg, String[] targetPkgs)
                throws NameNotFoundException {
            if (targetPkgs == null) return new boolean[0];
            if (!orig(sourcePkg) && !host(sourcePkg)) {
                boolean involvesCloneOrHost = false;
                for (String target : targetPkgs)
                    if (orig(target) || host(target))
                        involvesCloneOrHost = true;
                if (!involvesCloneOrHost) {
                    try {
                        return real.canPackageQuery(sourcePkg,
                                targetPkgs);
                    } catch (UnsupportedOperationException
                            unsupported) {
                        // Fall through to the per-package form.
                    }
                }
            }
            boolean[] out = new boolean[targetPkgs.length];
            for (int i = 0; i < targetPkgs.length; i++)
                out[i] = canPackageQuery(sourcePkg, targetPkgs[i]);
            return out;
        }

        // ---- Manifest parsing ----

        @Override public <T> T parseAndroidManifest(File apkFile,
                java.util.function.Function<XmlResourceParser, T>
                        parser) throws IOException {
            try {
                return real.parseAndroidManifest(apkFile, parser);
            } catch (UnsupportedOperationException unsupported) {
                throw new IOException(
                        "parseAndroidManifest unavailable: "
                                + unsupported.getMessage());
            }
        }
    }

    // ==================================================================
    // Framework identity swap (LoadedApk / bind data / contexts)
    // ==================================================================

    private static Object activityThread() throws Exception {
        Class<?> atClass = Class.forName("android.app.ActivityThread");
        Method current = atClass.getDeclaredMethod(
                "currentActivityThread");
        current.setAccessible(true);
        return current.invoke(null);
    }

    private static boolean trySet(Object target, String field,
                                  Object value, List<String> done) {
        try {
            VirtualClone.setField(target, target.getClass(), field,
                    value);
            done.add(field);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }


    /**
     * v35 ROOT-CAUSE FIX (v34 on-device log): v32/v33 cleared
     * ContextImpl.mAttributionSource to null assuming the
     * framework would lazily rebuild it from the host package
     * name. It does not. On this Android version
     * ContextImpl.getOpPackageName() is literally
     * "return mAttributionSource.getPackageName()" and
     * createPackageContextAsUser() calls
     * mAttributionSource.getAttributionTag() directly, so the
     * null field crashed every thread that touched the base
     * context: main (ActivityThread.installContentProviders ->
     * createPackageContextAsUser, getAttributionTag NPE),
     * GoogleApiHandler (acquireProvider -> getOpPackageName,
     * getPackageName NPE) and provider creation, in a loop
     * right after STAGE clone-loaded. The field must therefore
     * always hold a VALID, non-null AttributionSource. Ours
     * carries the host package + real uid (system-facing
     * attribution only, exactly like mBasePackageName /
     * mOpPackageName above); clone-facing identity - package,
     * version, authorities, original signing-certificate hash -
     * is presented by CloneContext / the clone PackageManager
     * and is completely unchanged.
     */
    private static Object buildHostAttributionSource(String tag) {
        try {
            Class<?> builderClass = Class.forName(
                    "android.content.AttributionSource$Builder");
            Object builder = constructByTypes(builderClass,
                    Integer.valueOf(Process.myUid()));
            if (builder == null) return null;
            findMethodAny(builderClass, "setPackageName",
                    String.class).invoke(builder, HOST_PKG);
            if (tag != null) {
                try {
                    findMethodAny(builderClass,
                            "setAttributionTag", String.class)
                            .invoke(builder, tag);
                } catch (Throwable ignored) {}
            }
            return findMethodAny(builderClass, "build")
                    .invoke(builder);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Ensure a framework base ContextImpl holds a valid non-null
     * AttributionSource with host attribution. An existing valid
     * host source is kept as-is (tag/next chain preserved); an
     * original-package source is rebuilt as host keeping its
     * tag; a null source (the v34 crash) is replaced with a
     * fresh host source. Verified by reading the field back and
     * calling getPackageName()/getAttributionTag() on it - the
     * exact two calls that NPE'd on-device.
     */
    private static void repairAttributionSource(Object base,
            List<String> done) {
        Object existing = null;
        boolean fieldReadable = false;
        try {
            existing = findFieldAny(base.getClass(),
                    "mAttributionSource").get(base);
            fieldReadable = true;
        } catch (Throwable ignored) {}
        if (!fieldReadable) return; // pre-Android-12: no field
        String existingPkg = null;
        String existingTag = null;
        if (existing != null) {
            try {
                Object v = findMethodAny(existing.getClass(),
                        "getPackageName").invoke(existing);
                existingPkg = v instanceof String
                        ? (String) v : null;
            } catch (Throwable ignored) {}
            try {
                Object v = findMethodAny(existing.getClass(),
                        "getAttributionTag").invoke(existing);
                existingTag = v instanceof String
                        ? (String) v : null;
            } catch (Throwable ignored) {}
        }
        if (existing != null && HOST_PKG.equals(existingPkg)) {
            done.add("mAttributionSource(valid-host,kept)");
            return;
        }
        Object rebuilt = buildHostAttributionSource(existingTag);
        if (rebuilt == null) {
            // Builder unavailable but a source exists: mutate its
            // package in place rather than ever leaving null.
            if (existing != null) {
                for (String field : new String[]{"mPackageName",
                        "packageName", "mOpPackageName"}) {
                    try {
                        findFieldAny(existing.getClass(), field)
                                .set(existing, HOST_PKG);
                        done.add("mAttributionSource(mutated-host)");
                        return;
                    } catch (Throwable ignored) {}
                }
            }
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "AttributionSource repair FAILED: existing="
                            + existing + " builder unavailable");
            return;
        }
        if (!trySet(base, "mAttributionSource", rebuilt, done)) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "AttributionSource repair FAILED: field "
                            + "not writable");
            return;
        }
        // Verify non-null + callable, the v34 crash calls.
        try {
            Object verify = findFieldAny(base.getClass(),
                    "mAttributionSource").get(base);
            Object pkg = findMethodAny(verify.getClass(),
                    "getPackageName").invoke(verify);
            Object tag = findMethodAny(verify.getClass(),
                    "getAttributionTag").invoke(verify);
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "AttributionSource repaired: "
                            + (existing == null ? "null"
                                    : String.valueOf(existingPkg))
                            + " -> " + pkg + " tag=" + tag
                            + " (non-null verified; clone "
                            + "package/hash/signature unchanged)");
            done.add("mAttributionSource(non-null-host-verified)");
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "AttributionSource verify failed: " + error);
        }
    }

    /**
     * Repoint the host LoadedApk in this slot process at the clone:
     * resources (v28), plus package name, ApplicationInfo, data dir
     * and native lib dir (v29), and register it under the original
     * package name in ActivityThread's package maps so framework
     * lookups by original package return the clone. The class
     * loader stays the host loader (stub classes must keep
     * loading); clone dex elements are merged into it separately.
     * Every field is best effort and logged.
     */
    static void swapLoadedApkIdentity(VirtualClone.Engine e) {
        List<String> done = new ArrayList<String>();
        try {
            Object thread = activityThread();
            Class<?> atClass = thread.getClass();
            Object loadedApk = null;
            Object bindData = null;
            try {
                bindData = VirtualClone.getField(thread, atClass,
                        "mBoundApplication");
                if (bindData != null)
                    loadedApk = VirtualClone.getField(bindData,
                            bindData.getClass(), "info");
            } catch (Throwable ignored) {}
            if (loadedApk == null) {
                try {
                    Map<?, ?> map = (Map<?, ?>) VirtualClone
                            .getField(thread, atClass, "mPackages");
                    Object ref = map == null ? null
                            : map.get(HOST_PKG);
                    if (ref instanceof WeakReference)
                        loadedApk = ((WeakReference<?>) ref).get();
                } catch (Throwable ignored) {}
            }
            if (loadedApk == null) {
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "LoadedApk identity swap skipped: host "
                                + "LoadedApk not found");
                return;
            }
            ApplicationInfo ai = spoofedAi(e);
            String[] splitDirs = e.apkPaths.size() > 1
                    ? e.apkPaths.subList(1, e.apkPaths.size())
                            .toArray(new String[0])
                    : null;
            trySet(loadedApk, "mResDir", e.apkPaths.get(0), done);
            trySet(loadedApk, "mSplitResDirs", splitDirs, done);
            trySet(loadedApk, "mOverlayDirs", null, done);
            trySet(loadedApk, "mResources", null, done);
            trySet(loadedApk, "mAssets", e.assets, done);
            trySet(loadedApk, "mPackageName", e.origPkg, done);
            trySet(loadedApk, "mClassLoader", e.classLoader,
                    done);
            // v33: mBasePackageName is the FRAMEWORK attribution
            // source: ContextImpl.createActivityContext copies it
            // into the activity base context, and PhoneWindow /
            // ContentResolver build the AttributionSource that
            // system providers validate against MDAuto's uid from
            // it during Activity.attach -- before fixup can
            // sanitize anything. It must therefore be the HOST
            // package (DO-pattern: the system only ever sees the
            // host identity). Clone-facing identity is unchanged:
            // mPackageName above, ApplicationInfo, CloneContext
            // getPackageName()/getOpPackageName(), the clone
            // PackageManager, original authorities, version and
            // original signing-certificate hash all still present
            // the original package exactly. v32 set this field to
            // the original package, so attach-time provider calls
            // still carried the original attribution.
            trySet(loadedApk, "mBasePackageName", HOST_PKG, done);
            trySet(loadedApk, "mOpPackageName", HOST_PKG, done);
            trySet(loadedApk, "mApplicationInfo", ai, done);
            trySet(loadedApk, "mDataDir", e.dir.getAbsolutePath(),
                    done);
            // v34: LoadedApk.mLibDir is the framework's
            // FUNCTIONAL native-lib dir (like mDataDir above),
            // so it points at the clone's extracted libs where
            // dlopen can actually load them. The presented
            // ApplicationInfo.nativeLibraryDir stays exactly
            // the original app's; identity is unchanged.
            String functionalLibDir = e.nativeAbi != null
                    && !e.nativeAbi.isEmpty()
                    ? new java.io.File(e.dir,
                            "lib/" + e.nativeAbi)
                            .getAbsolutePath()
                    : ai.nativeLibraryDir;
            trySet(loadedApk, "mLibDir", functionalLibDir, done);
            // Register under the original package name as well, so
            // ActivityThread.getPackageInfoNoCheck(orig) and
            // createPackageContext(orig) resolve to the clone.
            for (String mapField : new String[]{"mPackages",
                    "mResourcePackages"}) {
                try {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> map = (Map<String, Object>)
                            VirtualClone.getField(thread, atClass,
                                    mapField);
                    if (map != null) {
                        map.put(e.origPkg,
                                new WeakReference<Object>(loadedApk));
                        done.add(mapField + "[" + e.origPkg + "]");
                    }
                } catch (Throwable ignored) {}
            }
            if (bindData != null) {
                trySet(bindData, "appInfo", ai, done);
                trySet(bindData, "processName", e.origPkg, done);
            }
            // Existing host base contexts: package/op-package names.
            try {
                android.content.Context base = e.hostCtx;
                while (base instanceof android.content.ContextWrapper)
                    base = ((android.content.ContextWrapper) base)
                            .getBaseContext();
                if (base != null) {
                    // v31: the framework base ContextImpl keeps the
                    // HOST package in mBasePackageName /
                    // mOpPackageName. Activity.attach ->
                    // PhoneWindow.<init> queries the Settings
                    // provider through this context before any
                    // clone code runs, and the system server
                    // rejects a calling package that does not
                    // match the process uid (the v30 black-screen
                    // crash loop: "Given calling package
                    // org.telegram.messenger does not match
                    // caller's uid"). Clone-facing identity is
                    // unchanged: CloneContext overrides
                    // getPackageName()/getOpPackageName() with the
                    // original package, and the binder proxies
                    // rewrite any remaining original-package
                    // calling-package argument to the host package
                    // for system-server calls only.
                    trySet(base, "mBasePackageName", HOST_PKG, done);
                    trySet(base, "mOpPackageName", HOST_PKG, done);
                    // v35: NEVER null mAttributionSource (the
                    // v34 crash - framework does not rebuild
                    // it). Install a valid non-null host source.
                    repairAttributionSource(base, done);
                    trySet(base, "mPackageInfo", loadedApk, done);
                }
            } catch (Throwable ignored) {}
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "LoadedApk identity -> " + e.origPkg
                            + " (fields: " + done + ")");
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "LoadedApk identity swap failed (clone context "
                            + "identity still applies): " + error);
        }
    }

    /** After the clone Application exists, present it as the
     *  process application (ActivityThread.currentApplication()). */
    static void swapInitialApplication(VirtualClone.Engine e) {
        List<String> done = new ArrayList<String>();
        try {
            Object thread = activityThread();
            trySet(thread, "mInitialApplication", e.application,
                    done);
            try {
                Object bindData = VirtualClone.getField(thread,
                        thread.getClass(), "mBoundApplication");
                if (bindData != null) {
                    Object loadedApk = VirtualClone.getField(
                            bindData, bindData.getClass(), "info");
                    if (loadedApk != null)
                        trySet(loadedApk, "mApplication",
                                e.application, done);
                }
            } catch (Throwable ignored) {}
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Initial application -> "
                            + e.application.getClass().getName()
                            + " (fields: " + done + ")");
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Initial application swap failed: " + error);
        }
    }

    static android.app.Application currentInitialApplication() {
        try {
            Object thread = activityThread();
            Object app = VirtualClone.getField(thread,
                    thread.getClass(), "mInitialApplication");
            return app instanceof android.app.Application
                    ? (android.app.Application) app : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Undo swapInitialApplication after a failed guest load so
     *  framework callbacks in the slot process keep running on
     *  the host Application instead of a half-created guest. */
    static void restoreInitialApplication(VirtualClone.Engine e,
            android.app.Application hostApplication) {
        if (hostApplication == null) return;
        List<String> done = new ArrayList<String>();
        try {
            Object thread = activityThread();
            trySet(thread, "mInitialApplication",
                    hostApplication, done);
            try {
                Object bindData = VirtualClone.getField(thread,
                        thread.getClass(), "mBoundApplication");
                if (bindData != null) {
                    Object loadedApk = VirtualClone.getField(
                            bindData, bindData.getClass(), "info");
                    if (loadedApk != null)
                        trySet(loadedApk, "mApplication",
                                hostApplication, done);
                }
            } catch (Throwable ignored) {}
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Initial application restored to host after "
                            + "failed clone load (fields: " + done
                            + ")");
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Initial application restore failed: " + error);
        }
    }

    /** Application.getProcessName() presentation. The real slot
     *  process name is cached by VirtualClone before this runs;
     *  /proc/self/cmdline still shows the slot name (no native
     *  hook), which is documented as a limit. */
    static void swapProcessNamePresentation(VirtualClone.Engine e) {
        allowHiddenApis();
        // Field-name variants across Android versions; the real
        // slot process name was cached by VirtualClone before this
        // runs, so slot detection and crash handling keep working.
        String[] variants = {"sCurrentProcessName",
                "sProcessName", "currentProcessName"};
        java.util.List<String> done =
                new java.util.ArrayList<String>();
        java.util.List<String> failures =
                new java.util.ArrayList<String>();
        for (String className : new String[]{
                "android.app.ActivityThread",
                "android.app.Application"}) {
            for (String variant : variants) {
                try {
                    Class<?> clazz = Class.forName(className);
                    Field field = findFieldAny(clazz, variant);
                    field.set(null, e.origPkg);
                    done.add(className + "." + variant);
                } catch (Throwable error) {
                    failures.add(className + "." + variant
                            + "=" + error);
                }
            }
        }
        // Modern Android has no sCurrentProcessName field:
        // Application.getProcessName() resolves through
        // ActivityThread.currentProcessName(), which returns
        // mBoundApplication.processName. That field still held
        // the slot name (com.mdauto:pN) in the 2026-12-17 logs,
        // so every clone presented the host process name to
        // Java code. Present the guest main-process name there.
        String presented = e.origPkg;
        try {
            if (e.packageInfo != null
                    && e.packageInfo.applicationInfo != null
                    && e.packageInfo.applicationInfo.processName
                            != null
                    && !e.packageInfo.applicationInfo.processName
                            .isEmpty())
                presented = e.packageInfo.applicationInfo
                        .processName;
        } catch (Throwable ignored) {}
        try {
            Object thread = activityThread();
            Object bindData = VirtualClone.getField(thread,
                    thread.getClass(), "mBoundApplication");
            if (bindData != null) {
                trySet(bindData, "processName", presented, done);
                try {
                    Object appInfo = VirtualClone.getField(
                            bindData, bindData.getClass(),
                            "appInfo");
                    if (appInfo instanceof
                            android.content.pm.ApplicationInfo)
                        ((android.content.pm.ApplicationInfo)
                                appInfo).processName = presented;
                } catch (Throwable ignored) {}
            }
        } catch (Throwable error) {
            failures.add("mBoundApplication.processName="
                    + error);
        }
        String observed = null;
        try {
            observed = android.app.Application
                    .getProcessName();
        } catch (Throwable ignored) {}
        CloneLogs.logBound(CloneLogs.GENERAL, done.isEmpty()
                ? "Process name presentation swap failed: "
                        + failures
                : "Process name presentation -> " + presented
                        + " (fields " + done + ", observed="
                        + observed + ")");
    }

    // ==================================================================
    // Dex elements merge into the host class loader
    // ==================================================================

    /**
     * Append the clone's dex elements (and native library dirs) to
     * the host PathClassLoader's path list, after the host
     * elements. Framework class loading in the slot process (base
     * context class loader, LoadedApk) can then resolve clone
     * classes, while MDAuto stub classes keep resolving from the
     * host dex first and the clone's own DexClassLoader remains
     * the loader of record for clone code.
     */
    static void mergeDexElements(VirtualClone.Engine e) {
        // No dex merge any more (2026-12-17): sharing dex
        // Elements between host and guest loaders throws
        // InternalError, and parent-first delegation resolves
        // colliding guest classes to host copies. The guest
        // CloneClassLoader is child-first and is installed as
        // LoadedApk.mClassLoader in the identity swap, so
        // framework loading also defines guest classes once.
        CloneLogs.logBound(CloneLogs.GENERAL,
                "Guest class loader child-first, dex not merged"
                        + " into host");
        if (true) return;
        try {
            ClassLoader hostLoader = e.hostCtx.getClassLoader();
            if (hostLoader == null || hostLoader == e.classLoader)
                return;
            Object hostPathList = VirtualClone.getField(hostLoader,
                    hostLoader.getClass(), "pathList");
            Object clonePathList = VirtualClone.getField(
                    e.classLoader, e.classLoader.getClass(),
                    "pathList");
            int added = mergeArrayField(hostPathList, clonePathList,
                    "dexElements");
            int nativeAdded = mergeListField(hostPathList,
                    clonePathList, "nativeLibraryDirectories");
            // Single defining loader: the same dex Element in
            // two loaders makes ART throw InternalError
            // "Attempt to register dex file ... with multiple
            // class loaders" as soon as the second loader
            // defines a class from it (GMS dynamite thread in
            // the 2026-12-17 Telegraph log). After merging,
            // clear the guest loader's dex elements so every
            // guest class is defined once, by the merged host
            // loader, whichever loader is asked.
            // The guest loader's parent is the boot loader,
            // not the host loader, so clearing its dex
            // elements alone breaks every guest loadClass
            // (code 72 log: ClassNotFoundException for the
            // Application class). Reparent it to the merged
            // host loader first; only clear when that worked.
            boolean reparented = false;
            try {
                java.lang.reflect.Field parentField =
                        ClassLoader.class
                                .getDeclaredField("parent");
                parentField.setAccessible(true);
                parentField.set(e.classLoader, hostLoader);
                reparented = e.classLoader.getParent()
                        == hostLoader;
            } catch (Throwable ignored) {}
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Guest class loader reparented to host: "
                            + reparented);
            try {
                if (!reparented) throw new IllegalStateException(
                        "guest loader not reparented");
                Object cloneDex = VirtualClone.getField(
                        clonePathList,
                        clonePathList.getClass(),
                        "dexElements");
                if (cloneDex != null) {
                    Object empty = java.lang.reflect.Array
                            .newInstance(cloneDex.getClass()
                                    .getComponentType(), 0);
                    VirtualClone.setField(clonePathList,
                            clonePathList.getClass(),
                            "dexElements", empty);
                }
            } catch (Throwable ignored) {}
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Dex elements merged into host class loader: +"
                            + added + " dex, +" + nativeAdded
                            + " native dirs");
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Dex element merge failed (clone DexClassLoader "
                            + "still applies): " + error);
        }
    }

    private static int mergeArrayField(Object host, Object clone,
                                       String field) throws Exception {
        Object hostArray = VirtualClone.getField(host,
                host.getClass(), field);
        Object cloneArray = VirtualClone.getField(clone,
                clone.getClass(), field);
        if (hostArray == null || cloneArray == null) return 0;
        int hostLen = Array.getLength(hostArray);
        int cloneLen = Array.getLength(cloneArray);
        Object merged = Array.newInstance(
                hostArray.getClass().getComponentType(),
                hostLen + cloneLen);
        System.arraycopy(hostArray, 0, merged, 0, hostLen);
        System.arraycopy(cloneArray, 0, merged, hostLen, cloneLen);
        VirtualClone.setField(host, host.getClass(), field, merged);
        return cloneLen;
    }

    @SuppressWarnings("unchecked")
    private static int mergeListField(Object host, Object clone,
                                      String field) {
        try {
            List<Object> hostList = (List<Object>) VirtualClone
                    .getField(host, host.getClass(), field);
            List<Object> cloneList = (List<Object>) VirtualClone
                    .getField(clone, clone.getClass(), field);
            if (hostList == null || cloneList == null) return 0;
            int added = 0;
            for (Object item : cloneList)
                if (!hostList.contains(item)) {
                    hostList.add(item);
                    added++;
                }
            return added;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    // ==================================================================
    // ContentProvider map: original authorities -> clone providers
    // ==================================================================

    /**
     * Register each clone provider in ActivityThread's provider
     * map under its ORIGINAL authority, so any ContentResolver in
     * this process querying content://&lt;original authority&gt;
     * reaches the clone provider in-process (Uri authority
     * unchanged) instead of the original app. External processes
     * still resolve the authority to the original app; the stub
     * authorities remain the external entry point into the clone.
     */
    static void installProviderMap(VirtualClone.Engine e) {
        allowHiddenApis();
        int installed = 0;
        try {
            Object thread = activityThread();
            @SuppressWarnings("unchecked")
            Map<Object, Object> providerMap = (Map<Object, Object>)
                    findFieldAny(thread.getClass(), "mProviderMap",
                            "mProviderMapByAuthority")
                            .get(thread);
            if (providerMap == null) throw new Exception(
                    "provider map is null");
            Class<?> keyClass = Class.forName(
                    "android.app.ActivityThread$ProviderKey");
            Class<?> recordClass = Class.forName(
                    "android.app.ActivityThread$ProviderClientRecord");
            int userId = 0;
            try {
                Method myUserId = UserHandle.class
                        .getDeclaredMethod("myUserId");
                myUserId.setAccessible(true);
                userId = (Integer) myUserId.invoke(null);
            } catch (Throwable ignored) {}
            Set<String> done = new HashSet<String>();
            for (Map.Entry<String, ProviderInfo> entry
                    : e.providersByAuthority.entrySet()) {
                String authority = entry.getKey();
                ContentProvider provider = e.cloneProviders.get(
                        entry.getValue().name);
                if (provider == null || !done.add(authority))
                    continue;
                Object iProvider = null;
                try {
                    Method get = ContentProvider.class
                            .getDeclaredMethod("getIContentProvider");
                    get.setAccessible(true);
                    iProvider = get.invoke(provider);
                } catch (Throwable ignored) {}
                if (iProvider == null) continue;
                Object record = newProviderRecord(recordClass,
                        iProvider);
                if (record == null) continue;
                // ProviderKey constructor variants across Android
                // versions: (String, int) and shapes with extra
                // parameters are filled by type.
                Object key = constructByTypes(keyClass, authority,
                        Integer.valueOf(userId), Boolean.FALSE);
                if (key == null) continue;
                providerMap.put(key, record);
                // Also register by component name when the
                // framework keeps that map (newer Android).
                try {
                    @SuppressWarnings("unchecked")
                    Map<Object, Object> byName =
                            (Map<Object, Object>) findFieldAny(
                                    thread.getClass(),
                                    "mLocalProvidersByName")
                                    .get(thread);
                    if (byName != null)
                        byName.put(new ComponentName(e.origPkg,
                                entry.getValue().name), record);
                } catch (Throwable ignored) {}
                installed++;
            }
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Provider map: " + installed + " original "
                            + "authorit" + (installed == 1 ? "y" : "ies")
                            + " -> clone provider(s) in-process");
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Provider map install failed (stub authorities "
                            + "still apply): " + error);
        }
    }

    private static Object newProviderRecord(Class<?> recordClass,
                                            Object iProvider) {
        // ProviderClientRecord(IContentProvider,
        // ContentProviderHolder, boolean) across Android versions;
        // fill constructor parameters by type.
        return constructByTypes(recordClass, iProvider,
                Boolean.FALSE);
    }

    // ==================================================================
    // Framework binder proxies (IPackageManager / IActivityManager)
    // ==================================================================

    /** True when the caller is clone/library code rather than
     *  framework or MDAuto code. Used to hide the host package and
     *  present the clone uid only to the clone itself, while
     *  framework internals keep seeing real values they need. */
    private static boolean calledFromCloneCode() {
        for (StackTraceElement frame
                : Thread.currentThread().getStackTrace()) {
            String cls = frame.getClassName();
            if (cls.startsWith("java.") || cls.startsWith("android.")
                    || cls.startsWith("com.android.")
                    || cls.startsWith("com.mdauto.")
                    || cls.startsWith("dalvik.")
                    || cls.startsWith("sun.")
                    || cls.contains("$Proxy"))
                continue;
            return true;
        }
        return false;
    }

    private static Object delegate(Object original, Method method,
                                   Object[] args) throws Throwable {
        try {
            return method.invoke(original, args);
        } catch (InvocationTargetException error) {
            throw error.getCause();
        }
    }

    private static Object parceledList(List<?> list,
                                       Class<?> returnType) {
        if (returnType.isInstance(list)) return list;
        try {
            Constructor<?> ctor = returnType
                    .getDeclaredConstructor(List.class);
            ctor.setAccessible(true);
            return ctor.newInstance(list);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Object> unparceledList(Object result) {
        if (result instanceof List)
            return new ArrayList<Object>((List<Object>) result);
        if (result == null) return null;
        try {
            Method getList = result.getClass()
                    .getDeclaredMethod("getList");
            getList.setAccessible(true);
            Object list = getList.invoke(result);
            if (list instanceof List)
                return new ArrayList<Object>((List<Object>) list);
        } catch (Throwable ignored) {}
        return null;
    }

    static void installBinderProxies(VirtualClone.Engine e) {
        allowHiddenApis();
        installPackageManagerProxy(e);
        installActivityManagerProxy(e);
        installActivityTaskManagerProxy(e);
        installSystemServiceProxies(e);
    }

    // ==================================================================
    // v36: system-service binder proxies (notification channels etc.)
    //
    // v35 on-device crash: Telegram LaunchActivity resumed, then
    // ExceptionInInitializerError caused by SecurityException
    // "Pkg com.mdauto cannot read channels for
    // org.telegram.messenger" at INotificationManager
    // .getNotificationChannel (via NotificationManager and our
    // LoggingNotificationManager delegate). NotificationManager
    // passes the host op-package as caller but the clone's
    // original package as the channel owner, and the system
    // server validates the owner against the calling uid
    // (MDAuto's), so it rejects the read. The same package-vs-uid
    // validation exists in AppOps, AlarmManager, JobScheduler,
    // Clipboard, AccountManager, DevicePolicy, Power (wake
    // locks), Vibrator, Audio, Location, Wifi, Shortcut,
    // AppWidget, UsageStats, Window (LayoutParams.packageName)
    // and the other services in the table below.
    //
    // Fix: in the slot process only, wrap each system-service
    // binder interface in a dynamic proxy that rewrites package
    // arguments (String / String[] / List<String> / ComponentName
    // / AttributionSource, plus the package fields of
    // LayoutParams, JobInfo, ShortcutInfo, WorkSource and Intent
    // arguments) from the clone's original package to the host
    // package for the system call only, then delegates. The
    // clone-facing identity (package name, version, authorities,
    // original signing certificate/hash) is untouched; only what
    // the system server validates against MDAuto's uid carries
    // the host package, exactly like the v31/v32 AM/provider
    // rewrites. Channels/notifications/jobs/alarms therefore live
    // under MDAuto in the system, which is the truthful
    // attribution for a clone running in MDAuto's uid.
    //
    // Installation is three-pronged so no acquisition path misses
    // the proxy: (1) the ServiceManager cache entry is replaced
    // with an IBinder proxy whose queryLocalInterface returns our
    // service proxy, so every future Stub.asInterface() in this
    // process (manager constructors, framework internals) gets
    // it; (2) known static service fields in manager classes are
    // pointed at the proxy; (3) CloneContext.getSystemService
    // patches the service field of every manager instance it
    // hands to clone code (covers managers created before the
    // proxies were installed).
    // ==================================================================

    /** iface name -> installed proxy (slot process only). */
    private static final Map<String, Object> systemServiceProxies =
            Collections.synchronizedMap(new HashMap<String, Object>());
    private static final Set<String> loggedServiceRewrites =
            Collections.synchronizedSet(new HashSet<String>());

    /** service name, binder interface, manager holder classes
     *  whose static service fields should be repointed. */
    private static final String[][] SYSTEM_SERVICES = {
        {"notification", "android.app.INotificationManager",
            "android.app.NotificationManager"},
        {"appops", "com.android.internal.app.IAppOpsService",
            "android.app.AppOpsManager"},
        {"alarm", "android.app.IAlarmManager",
            "android.app.AlarmManager"},
        {"jobscheduler", "android.app.job.IJobScheduler",
            "android.app.job.JobSchedulerImpl,android.app.JobScheduler"},
        {"clipboard", "android.content.IClipboard",
            "android.content.ClipboardManager"},
        {"account", "android.accounts.IAccountManager",
            "android.accounts.AccountManager"},
        {"device_policy", "android.app.admin.IDevicePolicyManager",
            "android.app.admin.DevicePolicyManager"},
        {"power", "android.os.IPowerManager",
            "android.os.PowerManager"},
        {"vibrator",
            "android.os.IVibratorService|"
                    + "android.os.IVibratorManagerService",
            "android.os.VibratorManager,android.os.SystemVibrator"},
        {"vibrator_manager",
            "android.os.IVibratorManagerService",
            "android.os.VibratorManager"},
        {"locale", "android.app.ILocaleManager",
            "android.app.LocaleManager"},
        {"restrictions", "android.content.IRestrictionsManager",
            "android.content.RestrictionsManager"},
        {"user", "android.os.IUserManager",
            "android.os.UserManager"},
        {"launcherapps", "android.content.pm.ILauncherApps",
            "android.content.pm.LauncherApps"},
        {"crossprofile", "android.content.pm.ICrossProfileApps",
            "android.content.pm.CrossProfileApps"},
        {"backup", "android.app.backup.IBackupManager",
            "android.app.backup.BackupManager"},
        {"keyguard", "android.app.IKeyguardService",
            "android.app.KeyguardManager"},
        {"uimode", "android.app.IUiModeManager",
            "android.app.UiModeManager"},
        {"media_projection",
            "android.media.projection.IMediaProjectionManager",
            "android.media.projection.MediaProjectionManager"},
        {"wifip2p", "android.net.wifi.p2p.IWifiP2pManager",
            "android.net.wifi.p2p.WifiP2pManager"},
        {"window", "android.view.IWindowManager",
            "android.view.WindowManagerGlobal"},
        {"audio", "android.media.IAudioService",
            "android.media.AudioManager"},
        {"location", "android.location.ILocationManager",
            "android.location.LocationManager"},
        {"connectivity", "android.net.IConnectivityManager",
            "android.net.ConnectivityManager"},
        {"wifi", "android.net.wifi.IWifiManager",
            "android.net.wifi.WifiManager"},
        {"media_session", "android.media.session.ISessionManager",
            "android.media.session.MediaSessionManager"},
        {"input_method",
            "com.android.internal.view.IInputMethodManager",
            "android.view.inputmethod.InputMethodManager"},
        {"input", "android.hardware.input.IInputManager",
            "android.hardware.input.InputManager"},
        {"usagestats", "android.app.usage.IUsageStatsManager",
            "android.app.usage.UsageStatsManager"},
        {"shortcut", "android.content.pm.IShortcutService",
            "android.content.pm.ShortcutManager"},
        {"appwidget",
            "com.android.internal.appwidget.IAppWidgetService",
            "android.appwidget.AppWidgetManager"},
        {"content", "android.content.IContentService",
            "android.content.ContentResolver"},
        {"wallpaper", "android.app.IWallpaperManager",
            "android.app.WallpaperManager"},
        {"permissionmgr", "android.permission.IPermissionManager",
            "android.permission.PermissionManager"},
        {"role", "android.app.role.IRoleManager",
            "android.app.role.RoleManager"},
        {"search", "android.app.ISearchManager",
            "android.app.SearchManager"},
        {"print", "android.print.IPrintManager",
            "android.print.PrintManager"},
        {"telecom",
            "android.telecom.ITelecomService|"
                    + "com.android.internal.telecom.ITelecomService",
            "android.telecom.TelecomManager"},
        {"phone", "com.android.internal.telephony.ITelephony",
            "android.telephony.TelephonyManager"},
        {"bluetooth_manager", "android.bluetooth.IBluetoothManager",
            "android.bluetooth.BluetoothManager"},
        {"nfc", "android.nfc.INfcAdapter",
            "android.nfc.NfcManager,android.nfc.NfcAdapter"},
        {"media.camera", "android.hardware.ICameraService",
            "android.hardware.camera2.CameraManager"},
        {"usb", "android.hardware.usb.IUsbManager",
            "android.hardware.usb.UsbManager"},
        {"mount", "android.os.storage.IStorageManager",
            "android.os.storage.StorageManager"},
        {"biometric", "android.hardware.biometrics.IBiometricService",
            "android.hardware.biometrics.BiometricManager"},
        {"fingerprint",
            "android.hardware.fingerprint.IFingerprintService",
            "android.hardware.fingerprint.FingerprintManager"},
        {"sensor_privacy", "android.hardware.ISensorPrivacyManager",
            "android.hardware.SensorPrivacyManager"},
        {"accessibility",
            "android.view.accessibility.IAccessibilityManager",
            "android.view.accessibility.AccessibilityManager"},
        {"display", "android.hardware.display.IDisplayManager",
            "android.hardware.display.DisplayManagerGlobal"},
    };

    private static void installSystemServiceProxies(
            final VirtualClone.Engine e) {
        List<String> installed = new ArrayList<String>();
        List<String> skipped = new ArrayList<String>();
        for (String[] entry : SYSTEM_SERVICES) {
            try {
                if (installSystemServiceProxy(e, entry))
                    installed.add(entry[0]);
                else skipped.add(entry[0]);
            } catch (Throwable error) {
                skipped.add(entry[0] + "(" + error + ")");
            }
        }
        CloneLogs.logBound(CloneLogs.GENERAL,
                "System-service package-rewrite proxies installed: "
                        + installed + " (clone package "
                        + e.origPkg + " -> " + HOST_PKG
                        + " for system calls only; clone "
                        + "identity/hash/signature unchanged)");
        if (!skipped.isEmpty())
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "System-service proxies skipped (absent on "
                            + "this Android version): " + skipped);
        // Census of every binder service this Android build
        // publishes, so a missing boundary is visible in the
        // log instead of surfacing as a guest crash later.
        try {
            Class<?> serviceManager = Class.forName(
                    "android.os.ServiceManager");
            Object list = findMethodAny(serviceManager,
                    "listServices").invoke(null);
            if (list instanceof String[]) {
                Set<String> proxied = new HashSet<String>(
                        installed);
                List<String> unproxied =
                        new ArrayList<String>();
                for (String service : (String[]) list)
                    if (!proxied.contains(service))
                        unproxied.add(service);
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "System-service census: total="
                                + ((String[]) list).length
                                + " proxied=" + installed.size()
                                + " unproxied=" + unproxied.size()
                                + " " + unproxied);
            }
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "System-service census failed: " + error);
        }
    }

    private static boolean installSystemServiceProxy(
            final VirtualClone.Engine e, String[] entry)
            throws Exception {
        final String serviceName = entry[0];
        String resolvedIface = null;
        Class<?> resolvedClass = null;
        for (String candidate : entry[1].split("\\|")) {
            try {
                resolvedClass = Class.forName(candidate);
                resolvedIface = candidate;
                break;
            } catch (Throwable ignored) {}
        }
        if (resolvedClass == null)
            throw new ClassNotFoundException(entry[1]);
        final String ifaceName = resolvedIface;
        if (systemServiceProxies.containsKey(ifaceName)) return true;
        Class<?> iface = resolvedClass;
        Class<?> serviceManager = Class.forName(
                "android.os.ServiceManager");
        Object binder = findMethodAny(serviceManager, "getService",
                String.class).invoke(null, serviceName);
        if (binder == null) return false;
        Class<?> iBinder = Class.forName("android.os.IBinder");
        Class<?> stub = Class.forName(ifaceName + "$Stub");
        final Object original = findMethodAny(stub, "asInterface",
                iBinder).invoke(null, binder);
        if (original == null) return false;
        if (Proxy.isProxyClass(original.getClass())) return true;
        final Object proxy = Proxy.newProxyInstance(
                iface.getClassLoader(), new Class<?>[]{iface},
                new InvocationHandler() {
                    @Override public Object invoke(Object p,
                            Method method, Object[] args)
                            throws Throwable {
                        return onSystemServiceCall(e, serviceName,
                                ifaceName, original, method, args);
                    }
                });
        systemServiceProxies.put(ifaceName, proxy);
        // (1) ServiceManager cache: future asInterface() calls
        // (manager constructors, framework internals) must return
        // the proxy. queryLocalInterface hands it out directly.
        try {
            final Object realBinder = binder;
            Object binderProxy = Proxy.newProxyInstance(
                    iBinder.getClassLoader(),
                    new Class<?>[]{iBinder},
                    new InvocationHandler() {
                        @Override public Object invoke(Object p,
                                Method method, Object[] args)
                                throws Throwable {
                            if ("queryLocalInterface".equals(
                                    method.getName())
                                    && args != null
                                    && args.length == 1
                                    && ifaceName.equals(args[0]))
                                return proxy;
                            if ("getInterfaceDescriptor".equals(
                                    method.getName()))
                                return ifaceName;
                            return delegate(realBinder, method,
                                    args);
                        }
                    });
            Field cacheField = findFieldAny(serviceManager,
                    "sCache", "cache");
            Object cache = cacheField.get(null);
            if (cache instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<Object, Object> map = (Map<Object, Object>) cache;
                synchronized (map) {
                    map.put(serviceName, binderProxy);
                }
            }
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "ServiceManager cache replace for "
                            + serviceName + " failed (static/"
                            + "instance patching still applies): "
                            + error);
        }
        // (2) Static service fields in known manager holders.
        if (entry.length > 2 && entry[2] != null) {
            for (String holderName : entry[2].split(",")) {
                try {
                    Class<?> holder = Class.forName(holderName);
                    for (Field f : holder.getDeclaredFields()) {
                        if (Modifier.isStatic(f.getModifiers())
                                && ifaceName.equals(
                                        f.getType().getName())) {
                            f.setAccessible(true);
                            f.set(null, proxy);
                        }
                    }
                } catch (Throwable ignored) {}
            }
        }
        return true;
    }

    /**
     * (3) Patch a manager instance handed to clone code: any
     * field (instance or static) whose type is a proxied system
     * service interface is pointed at the proxy, recursing into
     * a delegate field (LoggingNotificationManager). Covers
     * managers the framework created before proxy installation.
     */
    static void patchManagerInstance(VirtualClone.Engine e,
            Object manager) {
        if (manager == null || systemServiceProxies.isEmpty())
            return;
        patchManagerInstance(manager,
                Collections.newSetFromMap(
                        new WeakHashMap<Object, Boolean>()), 0);
    }

    private static void patchManagerInstance(Object manager,
            Set<Object> seen, int depth) {
        if (manager == null || depth > 3 || !seen.add(manager))
            return;
        Class<?> c = manager.getClass();
        while (c != null && c != Object.class) {
            for (Field f : c.getDeclaredFields()) {
                try {
                    Object proxy = systemServiceProxies.get(
                            f.getType().getName());
                    if (proxy != null) {
                        f.setAccessible(true);
                        Object target = Modifier.isStatic(
                                f.getModifiers()) ? null : manager;
                        if (f.get(target) != proxy)
                            f.set(target, proxy);
                    } else if ("delegate".equals(f.getName())
                            && !f.getType().isPrimitive()) {
                        f.setAccessible(true);
                        patchManagerInstance(f.get(manager), seen,
                                depth + 1);
                    }
                } catch (Throwable ignored) {}
            }
            c = c.getSuperclass();
        }
    }

    /** One system-service call: rewrite clone package arguments
     *  to the host package, delegate, restore mutated objects. */
    private static Object onSystemServiceCall(
            VirtualClone.Engine e, String serviceName,
            String ifaceName, Object original, Method method,
            Object[] args) throws Throwable {
        String name = method.getName();
        if ("asBinder".equals(name)) {
            // Keep the real binder token; identity checks in the
            // framework compare against the system binder.
            return delegate(original, method, args);
        }
        // Per-clone virtual services: rewriting the package to
        // the host here would read/write MDAuto's own locales
        // and restrictions and share them across every clone.
        // The guest package with the host uid is rejected by
        // the system (the Temp Number locale crash and the
        // Grok restrictions crash), so these two services are
        // answered from clone-local state at the boundary.
        if ("locale".equals(serviceName)) {
            Object result = localeServiceCall(e, name, args);
            if (result != NO_FALLBACK) return result;
        }
        if ("restrictions".equals(serviceName)) {
            Object result = restrictionsServiceCall(name);
            if (result != NO_FALLBACK) return result;
        }
        // v42: IPermissionManager checkPermission /
        // checkUidPermission follow the reference virtual-grant
        // rule (argument order varies by Android version, so the
        // permission is the string containing ".permission.").
        if ("permissionmgr".equals(serviceName)
                && ("checkPermission".equals(name)
                        || "checkUidPermission".equals(name))
                && args != null) {
            String perm = null;
            boolean ours = "checkUidPermission".equals(name);
            for (Object arg : args) {
                if (arg instanceof String
                        && ((String) arg).contains(".permission."))
                    perm = (String) arg;
                if (e.origPkg.equals(arg) || HOST_PKG.equals(arg))
                    ours = true;
                if (arg instanceof Number
                        && ((Number) arg).intValue()
                                == Process.myUid())
                    ours = true;
            }
            if (ours && perm != null) {
                if (ClonePerms.isAlwaysDenied(perm)) return -1;
                if (ClonePerms.isVirtualGrant(e.hostCtx, perm,
                        e.origPkg))
                    return 0;
            }
        }
        // v39: virtual account/location models (result) and
        // alarm/job/PendingIntent virtualization (args). Both
        // fail open and are no-ops unless configured / clone-
        // targeted, so the proven path is unchanged.
        Object v39Result = CloneV39.serviceCallResult(e,
                serviceName, method, args);
        if (v39Result != CloneV39.NO_RESULT) return v39Result;
        Object[] v39Args = CloneV39.interceptServiceArgs(e,
                serviceName, method, args);
        if (v39Args != null) args = v39Args;
        List<Object[]> restorers = new ArrayList<Object[]>();
        Object[] rewritten = rewriteServiceArgs(e, args, restorers);
        if ((rewritten != args || !restorers.isEmpty())
                && loggedServiceRewrites.add(
                        serviceName + "." + name))
            CloneLogs.logBound(CloneLogs.GENERAL,
                    ifaceName + "." + name + ": package arg "
                            + e.origPkg + " -> " + HOST_PKG
                            + " (system call only, clone "
                            + "identity unchanged)");
        long verboseStart = CloneLogs.verboseOn()
                ? System.currentTimeMillis() : 0;
        try {
            Object result = delegate(original, method, rewritten);
            if (CloneLogs.verboseOn())
            CloneLogs.verbose("binder:" + serviceName,
                    ifaceName + "." + name, "out", serviceName,
                    CloneLogs.describeArgs(args),
                    CloneLogs.describe(result) + " durMs="
                            + (System.currentTimeMillis()
                                    - verboseStart));
            return result;
        } catch (SecurityException denied) {
            if (CloneLogs.verboseOn())
            CloneLogs.verbose("binder:" + serviceName,
                    ifaceName + "." + name, "out", serviceName,
                    CloneLogs.describeArgs(args),
                    "ERROR " + denied);
            // Narrow safety net for the exact v35 crash class: a
            // notification-channel read/create must never take
            // the clone down in a static initializer, even on an
            // OEM variant whose signature we did not rewrite.
            if ("notification".equals(serviceName)) {
                Object fallback = notificationFallback(e, name,
                        method, denied);
                if (fallback != NO_FALLBACK) return fallback;
            }
            throw denied;
        } finally {
            for (int i = restorers.size() - 1; i >= 0; i--) {
                Object[] r = restorers.get(i);
                try {
                    if (r[0] instanceof Field)
                        ((Field) r[0]).set(r[1], r[2]);
                } catch (Throwable ignored) {}
            }
        }
    }

    private static final Object NO_FALLBACK = new Object();

    private static Object notificationFallback(
            VirtualClone.Engine e, String name, Method method,
            SecurityException denied) {
        boolean read = name.startsWith("getNotificationChannel")
                || "getActiveNotifications".equals(name)
                || "areNotificationsEnabled".equals(name)
                || "areNotificationsEnabledForPackage".equals(name);
        boolean write = name.startsWith("createNotificationChannel")
                || name.startsWith("deleteNotificationChannel")
                || "setNotificationsEnabledForPackage".equals(name);
        if (!read && !write) return NO_FALLBACK;
        CloneLogs.logBound(CloneLogs.GENERAL,
                "INotificationManager." + name + " still denied "
                        + "after package rewrite (" + denied
                        + "); returning safe default so the "
                        + "clone keeps running");
        Class<?> rt = method.getReturnType();
        if (rt == void.class) return null;
        if (rt == boolean.class) return Boolean.TRUE;
        if (rt.isArray())
            return Array.newInstance(rt.getComponentType(), 0);
        if (List.class.isAssignableFrom(rt))
            return new ArrayList<Object>();
        Object parceled = parceledList(new ArrayList<Object>(), rt);
        return parceled != null ? parceled : null;
    }

    private static Object localeServiceCall(
            VirtualClone.Engine e, String name, Object[] args) {
        if ("getApplicationLocales".equals(name)) {
            String tags = readCloneText(e, "app_locales.txt");
            if (tags == null || tags.trim().isEmpty())
                return LocaleList.getEmptyLocaleList();
            return LocaleList.forLanguageTags(tags.trim());
        }
        if ("setApplicationLocales".equals(name)) {
            LocaleList locales = null;
            if (args != null)
                for (Object arg : args)
                    if (arg instanceof LocaleList)
                        locales = (LocaleList) arg;
            if (locales == null)
                locales = LocaleList.getEmptyLocaleList();
            writeCloneText(e, "app_locales.txt",
                    locales.toLanguageTags());
            try {
                Configuration config =
                        e.resources.getConfiguration();
                config.setLocales(locales);
                e.resources.updateConfiguration(config,
                        e.resources.getDisplayMetrics());
            } catch (Throwable ignored) {}
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "ILocaleManager.setApplicationLocales -> "
                            + "clone-local " + locales);
            return null;
        }
        return NO_FALLBACK;
    }

    private static Object restrictionsServiceCall(String name) {
        if ("getApplicationRestrictions".equals(name))
            return new Bundle();
        if ("hasRestrictionsProvider".equals(name)
                || "hasKeys".equals(name))
            return Boolean.FALSE;
        if ("requestPermission".equals(name)) return null;
        if ("getManifestRestrictions".equals(name))
            return new ArrayList<Object>();
        return NO_FALLBACK;
    }

    private static String readCloneText(VirtualClone.Engine e,
            String name) {
        FileInputStream in = null;
        try {
            File file = new File(e.dir, name);
            if (!file.isFile()) return null;
            in = new FileInputStream(file);
            byte[] buf = new byte[(int) Math.min(file.length(),
                    65536)];
            int read = in.read(buf);
            return read > 0 ? new String(buf, 0, read, "UTF-8")
                    : null;
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (in != null) try { in.close(); }
            catch (Throwable ignored) {}
        }
    }

    private static void writeCloneText(VirtualClone.Engine e,
            String name, String text) {
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(new File(e.dir, name),
                    false);
            out.write(text.getBytes("UTF-8"));
            out.getFD().sync();
        } catch (Throwable ignored) {
        } finally {
            if (out != null) try { out.close(); }
            catch (Throwable ignored) {}
        }
    }

    // ==================================================================
    // External binder boundary (GMS and other outside services)
    // ==================================================================

    private static final Set<String> loggedExternalBinders =
            Collections.synchronizedSet(new HashSet<String>());

    /**
     * A bind to an outside service hands the guest a raw IBinder
     * that none of the system-service proxies cover. GMS
     * Measurement then received the guest package as the calling
     * package with the host uid and rejected the pair with
     * "Unknown calling package name" (three separate guest apps
     * in the 2026-12-17 logs). Wrap GMS binds so the interface
     * the guest obtains translates package identity at the
     * boundary: guest -> host on the way out, host -> guest on
     * the way back. Inside the clone process nothing changes.
     */
    static ServiceConnection wrapExternalServiceConnection(
            final VirtualClone.Engine e, Intent intent,
            final ServiceConnection conn) {
        if (conn == null || intent == null) return conn;
        ComponentName comp = intent.getComponent();
        String targetPkg = comp != null ? comp.getPackageName()
                : intent.getPackage();
        String action = intent.getAction();
        boolean gms = "com.google.android.gms".equals(targetPkg)
                || (action != null && action.startsWith(
                        "com.google.android.gms"));
        if (!gms) return conn;
        CloneLogs.logBound(CloneLogs.LIFECYCLE,
                "External GMS bind wrapped at binder boundary: "
                        + VirtualClone.describeIntent(intent));
        return new ServiceConnection() {
            @Override public void onServiceConnected(
                    ComponentName name, IBinder service) {
                conn.onServiceConnected(name,
                        wrapExternalBinder(e, service));
            }
            @Override public void onServiceDisconnected(
                    ComponentName name) {
                conn.onServiceDisconnected(name);
            }
            @Override public void onBindingDied(
                    ComponentName name) {
                conn.onBindingDied(name);
            }
            @Override public void onNullBinding(
                    ComponentName name) {
                conn.onNullBinding(name);
            }
        };
    }

    private static IBinder wrapExternalBinder(
            final VirtualClone.Engine e, final IBinder real) {
        if (real == null) return null;
        final IBinder[] holder = new IBinder[1];
        IBinder proxy = (IBinder) Proxy.newProxyInstance(
                IBinder.class.getClassLoader(),
                new Class<?>[]{IBinder.class},
                new InvocationHandler() {
                    @Override public Object invoke(Object p,
                            Method method, Object[] args)
                            throws Throwable {
                        String name = method.getName();
                        if ("queryLocalInterface".equals(name)
                                && args != null
                                && args.length == 1
                                && args[0] instanceof String) {
                            Object iface = externalInterfaceProxy(
                                    e, real, (String) args[0],
                                    holder[0]);
                            if (iface != null) return iface;
                            // Return null so the caller's Stub
                            // builds its Proxy over this wrapped
                            // binder and every transact passes
                            // the parcel identity rewrite. Handing
                            // back a local interface object would
                            // bypass the boundary entirely.
                            return null;
                        }
                        if ("transact".equals(name)
                                && args != null
                                && args.length == 4
                                && args[1] instanceof Parcel) {
                            // The interface class may live in a
                            // dynamite module class loader we
                            // cannot load (GMS Measurement), so
                            // queryLocalInterface cannot hand out
                            // a Java proxy. Translate package
                            // identity in the marshalled Parcel
                            // itself: guest -> host outbound,
                            // host -> guest in the reply.
                            int code = ((Number) args[0])
                                    .intValue();
                            Parcel data = (Parcel) args[1];
                            Parcel reply = (Parcel) args[2];
                            int flags = ((Number) args[3])
                                    .intValue();
                            // Parcel.marshall() refuses parcels
                            // that contain Binder objects, which
                            // is exactly the GMS broker parcel
                            // (proven in the 2026-12-17 code 66
                            // log: identity-rewrite=failed
                            // "Tried to marshall a Parcel that
                            // contained Binder objects"). Rewrite
                            // the native parcel buffer in place
                            // instead, adjusting the binder
                            // object offsets for the length
                            // change; marshall is only a fallback
                            // when the native layout cannot be
                            // verified.
                            String[] outcome = new String[1];
                            boolean inPlace =
                                    rewriteParcelNative(data,
                                            e.origPkg, HOST_PKG,
                                            outcome);
                            Parcel rewritten = null;
                            if (!inPlace
                                    && outcome[0] != null
                                    && outcome[0].startsWith(
                                            "unavailable")) {
                                String[] fallback =
                                        new String[1];
                                rewritten = rewriteParcel(data,
                                        e.origPkg, HOST_PKG,
                                        fallback);
                                outcome[0] = outcome[0]
                                        + "/marshall:"
                                        + fallback[0];
                            }
                            logExternalTransact(real, code,
                                    outcome[0]);
                            try {
                                boolean ok = real.transact(code,
                                        rewritten != null
                                                ? rewritten : data,
                                        reply, flags);
                                if (reply != null) {
                                    String[] replyOutcome =
                                            new String[1];
                                    if (!rewriteParcelNative(
                                            reply, HOST_PKG,
                                            e.origPkg,
                                            replyOutcome))
                                        rewriteParcelInPlace(
                                                reply, HOST_PKG,
                                                e.origPkg);
                                }
                                return ok;
                            } finally {
                                if (rewritten != null)
                                    rewritten.recycle();
                            }
                        }
                        if ("equals".equals(name))
                            return p == (args == null ? null
                                    : args[0]);
                        if ("hashCode".equals(name))
                            return System.identityHashCode(p);
                        if ("toString".equals(name))
                            return "MDAutoExternalBinder(" + real
                                    + ")";
                        return delegate(real, method, args);
                    }
                });
        holder[0] = proxy;
        return proxy;
    }

    private static void logExternalTransact(IBinder real,
            int code, String outcome) {
        try {
            String descriptor;
            try {
                descriptor = real.getInterfaceDescriptor();
            } catch (Throwable error) {
                descriptor = "?";
            }
            String key = descriptor + "#" + code + ":"
                    + outcome;
            if (loggedExternalBinders.add(key))
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "External binder transact " + descriptor
                                + " code=" + code
                                + " identity-rewrite=" + outcome);
        } catch (Throwable ignored) {}
    }

    private static Parcel rewriteParcel(Parcel parcel, String from,
            String to, String[] outcome) {
        try {
            byte[] raw = parcel.marshall();
            byte[] rewritten = replaceParcelStrings(raw, from, to);
            if (rewritten == null) {
                if (outcome != null) outcome[0] = "no-match";
                return null;
            }
            Parcel out = Parcel.obtain();
            out.unmarshall(rewritten, 0, rewritten.length);
            out.setDataPosition(0);
            if (outcome != null) outcome[0] = "rewritten";
            return out;
        } catch (Throwable error) {
            // Marshalling a Parcel that carries binder objects
            // can fail; that must be visible in the log instead
            // of silently sending the guest package to GMS.
            if (outcome != null)
                outcome[0] = "failed:" + error;
            return null;
        }
    }


    // ---- native Parcel buffer rewrite (binder-safe) ----

    private static Object parcelUnsafe;
    private static Method unsafeGetLong;
    private static Method unsafePutLong;
    private static Method unsafeGetInt;
    private static Method unsafePutInt;
    private static Method unsafeGetByte;
    private static Method unsafePutByte;
    private static Method unsafeCopyMemory;
    private static Field parcelNativePtrField;
    private static boolean parcelUnsafeTried;

    private static synchronized boolean initParcelUnsafe() {
        if (parcelUnsafeTried) return parcelUnsafe != null;
        parcelUnsafeTried = true;
        try {
            Class<?> unsafeClass =
                    Class.forName("sun.misc.Unsafe");
            Field theUnsafe =
                    unsafeClass.getDeclaredField("theUnsafe");
            theUnsafe.setAccessible(true);
            parcelUnsafe = theUnsafe.get(null);
            unsafeGetLong = unsafeClass.getMethod("getLong",
                    long.class);
            unsafePutLong = unsafeClass.getMethod("putLong",
                    long.class, long.class);
            unsafeGetInt = unsafeClass.getMethod("getInt",
                    long.class);
            unsafePutInt = unsafeClass.getMethod("putInt",
                    long.class, int.class);
            unsafeGetByte = unsafeClass.getMethod("getByte",
                    long.class);
            unsafePutByte = unsafeClass.getMethod("putByte",
                    long.class, byte.class);
            unsafeCopyMemory = unsafeClass.getMethod(
                    "copyMemory", long.class, long.class,
                    long.class);
            parcelNativePtrField = Parcel.class
                    .getDeclaredField("mNativePtr");
            parcelNativePtrField.setAccessible(true);
            return parcelUnsafe != null;
        } catch (Throwable error) {
            parcelUnsafe = null;
            return false;
        }
    }

    private static long unsafeLong(long address)
            throws Exception {
        return ((Number) unsafeGetLong.invoke(parcelUnsafe,
                address)).longValue();
    }

    private static int unsafeInt(long address)
            throws Exception {
        return ((Number) unsafeGetInt.invoke(parcelUnsafe,
                address)).intValue();
    }

    private static byte unsafeByte(long address)
            throws Exception {
        return ((Number) unsafeGetByte.invoke(parcelUnsafe,
                address)).byteValue();
    }

    /**
     * Rewrite length-prefixed package strings inside the
     * native android::Parcel buffer, in place, so binder
     * objects in the parcel survive. Layout offsets are the
     * libbinder Parcel fields (mData, mDataSize,
     * mDataCapacity, mDataPos, mObjects, mObjectsSize) and are
     * verified against the Java Parcel state before any byte
     * is touched; on any mismatch nothing is modified.
     * Returns true when the parcel was handled here (rewritten
     * or verified no-match), false when unavailable.
     */
    private static boolean rewriteParcelNative(Parcel parcel,
            String from, String to, String[] outcome) {
        try {
            if (!initParcelUnsafe()) {
                outcome[0] = "unavailable:unsafe";
                return false;
            }
            long nativePtr = parcelNativePtrField
                    .getLong(parcel);
            if (nativePtr == 0) {
                outcome[0] = "unavailable:no-native-ptr";
                return false;
            }
            long data = unsafeLong(nativePtr + 8);
            long dataSize = unsafeLong(nativePtr + 16);
            long dataCapacity = unsafeLong(nativePtr + 24);
            long dataPos = unsafeLong(nativePtr + 32);
            long objects = unsafeLong(nativePtr + 40);
            long objectsSize = unsafeLong(nativePtr + 48);
            if (data == 0 || dataSize < 0
                    || dataSize != parcel.dataSize()
                    || dataPos != parcel.dataPosition()
                    || dataCapacity < dataSize
                    || dataCapacity > (64L << 20)
                    || objectsSize < 0 || objectsSize > 4096
                    || (objectsSize > 0 && objects == 0)) {
                outcome[0] = "unavailable:layout"
                        + " size=" + dataSize + "/"
                        + parcel.dataSize() + " pos=" + dataPos
                        + "/" + parcel.dataPosition()
                        + " cap=" + dataCapacity
                        + " objects=" + objectsSize;
                return false;
            }
            // Pre-scan: collect matches, verify capacity for
            // the total length change before mutating.
            java.util.List<int[]> matches =
                    new java.util.ArrayList<int[]>();
            long totalDelta = 0;
            for (long i = 0; i + 4 <= dataSize; i += 4) {
                int len16 = nativeString16Length(data, i,
                        dataSize, from);
                int len8 = len16 > 0 ? 0
                        : nativeString8Length(data, i,
                                dataSize, from);
                if (len16 > 0 || len8 > 0) {
                    int oldLen = len16 > 0 ? len16 : len8;
                    int newLen = len16 > 0
                            ? parcelString16Padded(to)
                            : parcelString8Padded(to);
                    matches.add(new int[]{(int) i, oldLen,
                            len16 > 0 ? 16 : 8});
                    totalDelta += newLen - oldLen;
                    i += oldLen - 4;
                }
            }
            if (matches.isEmpty()) {
                outcome[0] = "no-match";
                return true;
            }
            if (dataSize + totalDelta > dataCapacity) {
                outcome[0] = "unavailable:capacity size="
                        + dataSize + " delta=" + totalDelta
                        + " cap=" + dataCapacity;
                return false;
            }
            long shift = 0;
            for (int[] match : matches) {
                long at = match[0] + shift;
                int oldLen = match[1];
                boolean is16 = match[2] == 16;
                int newLen = is16
                        ? parcelString16Padded(to)
                        : parcelString8Padded(to);
                long delta = newLen - oldLen;
                if (delta != 0) {
                    long tailStart = data + at + oldLen;
                    long tailBytes =
                            dataSize - (at + oldLen);
                    if (tailBytes > 0)
                        unsafeCopyMemory.invoke(parcelUnsafe,
                                tailStart, tailStart + delta,
                                tailBytes);
                    for (long o = 0; o < objectsSize; o++) {
                        long offset = unsafeLong(
                                objects + o * 8);
                        if (offset > at)
                            unsafePutLong.invoke(parcelUnsafe,
                                    objects + o * 8,
                                    offset + delta);
                    }
                    if (dataPos > at) dataPos += delta;
                    dataSize += delta;
                    shift += delta;
                }
                writeNativeParcelString(data + at, to, is16);
            }
            unsafePutLong.invoke(parcelUnsafe,
                    nativePtr + 16, dataSize);
            unsafePutLong.invoke(parcelUnsafe,
                    nativePtr + 32, dataPos);
            outcome[0] = "rewritten-native x"
                    + matches.size();
            return true;
        } catch (Throwable error) {
            outcome[0] = "unavailable:error:" + error;
            return false;
        }
    }

    private static int parcelString16Padded(String value) {
        int total = 4 + value.length() * 2 + 2;
        return (total + 3) & ~3;
    }

    private static int parcelString8Padded(String value) {
        int total = 4 + value.length() + 1;
        return (total + 3) & ~3;
    }

    private static int nativeString16Length(long data,
            long offset, long dataSize, String value)
            throws Exception {
        if (offset + 4 > dataSize) return 0;
        if (unsafeInt(data + offset) != value.length())
            return 0;
        int padded = parcelString16Padded(value);
        if (offset + padded > dataSize) return 0;
        for (int c = 0; c < value.length(); c++) {
            long pos = data + offset + 4 + c * 2L;
            char ch = (char) ((unsafeByte(pos) & 0xff)
                    | ((unsafeByte(pos + 1) & 0xff) << 8));
            if (ch != value.charAt(c)) return 0;
        }
        long term = data + offset + 4
                + value.length() * 2L;
        if (unsafeByte(term) != 0
                || unsafeByte(term + 1) != 0) return 0;
        return padded;
    }

    private static int nativeString8Length(long data,
            long offset, long dataSize, String value)
            throws Exception {
        if (offset + 4 > dataSize) return 0;
        if (unsafeInt(data + offset) != value.length())
            return 0;
        int padded = parcelString8Padded(value);
        if (offset + padded > dataSize) return 0;
        for (int c = 0; c < value.length(); c++)
            if (unsafeByte(data + offset + 4 + c)
                    != (byte) value.charAt(c)) return 0;
        if (unsafeByte(data + offset + 4 + value.length())
                != 0) return 0;
        return padded;
    }

    private static void writeNativeParcelString(long at,
            String value, boolean is16) throws Exception {
        unsafePutInt.invoke(parcelUnsafe, at,
                value.length());
        if (is16) {
            for (int c = 0; c < value.length(); c++) {
                char ch = value.charAt(c);
                unsafePutByte.invoke(parcelUnsafe,
                        at + 4 + c * 2L, (byte) (ch & 0xff));
                unsafePutByte.invoke(parcelUnsafe,
                        at + 5 + c * 2L,
                        (byte) ((ch >> 8) & 0xff));
            }
            long term = at + 4 + value.length() * 2L;
            unsafePutByte.invoke(parcelUnsafe, term,
                    (byte) 0);
            unsafePutByte.invoke(parcelUnsafe, term + 1,
                    (byte) 0);
            int padded = parcelString16Padded(value);
            for (long i = term + 2; i < at + padded; i++)
                unsafePutByte.invoke(parcelUnsafe, i,
                        (byte) 0);
        } else {
            for (int c = 0; c < value.length(); c++)
                unsafePutByte.invoke(parcelUnsafe,
                        at + 4 + c,
                        (byte) value.charAt(c));
            long term = at + 4 + value.length();
            unsafePutByte.invoke(parcelUnsafe, term,
                    (byte) 0);
            int padded = parcelString8Padded(value);
            for (long i = term + 1; i < at + padded; i++)
                unsafePutByte.invoke(parcelUnsafe, i,
                        (byte) 0);
        }
    }

    private static void rewriteParcelInPlace(Parcel parcel,
            String from, String to) {
        try {
            int position = parcel.dataPosition();
            byte[] raw = parcel.marshall();
            byte[] rewritten = replaceParcelStrings(raw, from, to);
            if (rewritten == null) return;
            parcel.unmarshall(rewritten, 0, rewritten.length);
            parcel.setDataPosition(Math.min(position,
                    rewritten.length));
        } catch (Throwable ignored) {}
    }

    /**
     * Replace length-prefixed Parcel strings (String16 and
     * String8) equal to {@code from} with {@code to}, rebuilding
     * the byte stream with correct lengths and 4-byte padding.
     * Returns null when nothing matched.
     */
    private static byte[] replaceParcelStrings(byte[] raw,
            String from, String to) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(
                raw.length);
        boolean changed = false;
        int i = 0;
        while (i < raw.length) {
            int match16 = parcelString16Length(raw, i, from);
            int match8 = match16 > 0 ? 0
                    : parcelString8Length(raw, i, from);
            if (match16 > 0) {
                writeParcelString16(out, to);
                i += match16;
                changed = true;
            } else if (match8 > 0) {
                writeParcelString8(out, to);
                i += match8;
                changed = true;
            } else {
                int chunk = Math.min(4, raw.length - i);
                out.write(raw, i, chunk);
                i += chunk;
            }
        }
        return changed ? out.toByteArray() : null;
    }

    private static int readInt32Le(byte[] raw, int offset) {
        return (raw[offset] & 0xff)
                | ((raw[offset + 1] & 0xff) << 8)
                | ((raw[offset + 2] & 0xff) << 16)
                | ((raw[offset + 3] & 0xff) << 24);
    }

    private static int parcelString16Length(byte[] raw, int offset,
            String value) {
        if (offset + 4 > raw.length) return 0;
        if (readInt32Le(raw, offset) != value.length()) return 0;
        int charsStart = offset + 4;
        int charsBytes = value.length() * 2;
        int total = 4 + charsBytes + 2;
        int padded = (total + 3) & ~3;
        if (offset + padded > raw.length) return 0;
        for (int c = 0; c < value.length(); c++) {
            int pos = charsStart + c * 2;
            char ch = (char) ((raw[pos] & 0xff)
                    | ((raw[pos + 1] & 0xff) << 8));
            if (ch != value.charAt(c)) return 0;
        }
        int term = charsStart + charsBytes;
        if (raw[term] != 0 || raw[term + 1] != 0) return 0;
        return padded;
    }

    private static int parcelString8Length(byte[] raw, int offset,
            String value) {
        if (offset + 4 > raw.length) return 0;
        if (readInt32Le(raw, offset) != value.length()) return 0;
        int charsStart = offset + 4;
        int total = 4 + value.length() + 1;
        int padded = (total + 3) & ~3;
        if (offset + padded > raw.length) return 0;
        for (int c = 0; c < value.length(); c++)
            if (raw[charsStart + c] != (byte) value.charAt(c))
                return 0;
        if (raw[charsStart + value.length()] != 0) return 0;
        return padded;
    }

    private static void writeInt32Le(ByteArrayOutputStream out,
            int value) {
        out.write(value & 0xff);
        out.write((value >> 8) & 0xff);
        out.write((value >> 16) & 0xff);
        out.write((value >> 24) & 0xff);
    }

    private static void writeParcelString16(
            ByteArrayOutputStream out, String value) {
        int start = out.size();
        writeInt32Le(out, value.length());
        for (int c = 0; c < value.length(); c++) {
            char ch = value.charAt(c);
            out.write(ch & 0xff);
            out.write((ch >> 8) & 0xff);
        }
        out.write(0);
        out.write(0);
        while ((out.size() - start) % 4 != 0) out.write(0);
    }

    private static void writeParcelString8(
            ByteArrayOutputStream out, String value) {
        int start = out.size();
        writeInt32Le(out, value.length());
        for (int c = 0; c < value.length(); c++)
            out.write(value.charAt(c) & 0xff);
        out.write(0);
        while ((out.size() - start) % 4 != 0) out.write(0);
    }

    private static Object externalInterfaceProxy(
            final VirtualClone.Engine e, IBinder real,
            final String descriptor, final IBinder wrappedBinder) {
        try {
            Class<?> iface = null;
            try {
                iface = Class.forName(descriptor, false,
                        e.classLoader);
            } catch (Throwable ignored) {
                iface = Class.forName(descriptor);
            }
            if (!iface.isInterface()) return null;
            Class<?> stub = Class.forName(descriptor + "$Stub",
                    false, iface.getClassLoader());
            final Object original = findMethodAny(stub,
                    "asInterface", IBinder.class)
                    .invoke(null, real);
            if (original == null) return null;
            if (loggedExternalBinders.add(descriptor))
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "External binder interface wrapped: "
                                + descriptor
                                + " (package identity translated"
                                + " at the boundary only)");
            return Proxy.newProxyInstance(
                    iface.getClassLoader(),
                    new Class<?>[]{iface},
                    new InvocationHandler() {
                        @Override public Object invoke(Object p,
                                Method method, Object[] args)
                                throws Throwable {
                            if ("asBinder".equals(
                                    method.getName())
                                    && wrappedBinder != null)
                                return wrappedBinder;
                            Object[] rewritten =
                                    rewriteExternalArgs(e, args,
                                            true);
                            Object result = delegate(original,
                                    method, rewritten);
                            return rewriteExternalValue(e,
                                    result, false);
                        }
                    });
        } catch (Throwable error) {
            if (loggedExternalBinders.add(
                    descriptor + ":failed"))
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "External binder wrap failed for "
                                + descriptor + ": " + error);
            return null;
        }
    }

    private static Object[] rewriteExternalArgs(
            VirtualClone.Engine e, Object[] args,
            boolean outbound) {
        if (args == null) return args;
        Object[] copy = null;
        for (int i = 0; i < args.length; i++) {
            Object replaced = rewriteExternalValue(e, args[i],
                    outbound);
            if (replaced != args[i]) {
                if (copy == null) copy = args.clone();
                copy[i] = replaced;
            }
        }
        return copy != null ? copy : args;
    }

    private static Object rewriteExternalValue(
            VirtualClone.Engine e, Object value,
            boolean outbound) {
        if (value == null) return null;
        String from = outbound ? e.origPkg : HOST_PKG;
        String to = outbound ? HOST_PKG : e.origPkg;
        if (from.equals(value)) return to;
        if (value instanceof ComponentName) {
            ComponentName comp = (ComponentName) value;
            if (from.equals(comp.getPackageName()))
                return new ComponentName(to,
                        comp.getClassName());
            return value;
        }
        if (value instanceof Intent) {
            Intent intent = (Intent) value;
            ComponentName comp = intent.getComponent();
            boolean compMatch = comp != null
                    && from.equals(comp.getPackageName());
            boolean pkgMatch = from.equals(intent.getPackage());
            if (!compMatch && !pkgMatch) return value;
            Intent copy = new Intent(intent);
            if (compMatch)
                copy.setComponent(new ComponentName(to,
                        comp.getClassName()));
            if (pkgMatch) copy.setPackage(to);
            return copy;
        }
        if (value instanceof Bundle) {
            Bundle bundle = (Bundle) value;
            Bundle copy = null;
            for (String key : bundle.keySet()) {
                Object item;
                try { item = bundle.get(key); }
                catch (Throwable ignored) { continue; }
                Object replaced = rewriteExternalValue(e, item,
                        outbound);
                if (replaced != item) {
                    if (copy == null) copy = new Bundle(bundle);
                    putBundleValue(copy, key, replaced);
                }
            }
            return copy != null ? copy : value;
        }
        if (value instanceof String[]) {
            String[] arr = (String[]) value;
            String[] copy = null;
            for (int i = 0; i < arr.length; i++) {
                if (from.equals(arr[i])) {
                    if (copy == null) copy = arr.clone();
                    copy[i] = to;
                }
            }
            return copy != null ? copy : value;
        }
        if (value instanceof List) {
            List<?> list = (List<?>) value;
            List<Object> copy = null;
            for (int i = 0; i < list.size(); i++) {
                Object replaced = rewriteExternalValue(e,
                        list.get(i), outbound);
                if (replaced != list.get(i)) {
                    if (copy == null)
                        copy = new ArrayList<Object>(list);
                    copy.set(i, replaced);
                }
            }
            return copy != null ? copy : value;
        }
        if (value instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) value;
            Map<Object, Object> copy = null;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                Object replaced = rewriteExternalValue(e,
                        entry.getValue(), outbound);
                if (replaced != entry.getValue()) {
                    if (copy == null)
                        copy = new HashMap<Object, Object>();
                    copy.put(entry.getKey(), replaced);
                }
            }
            if (copy == null) return value;
            for (Map.Entry<?, ?> entry : map.entrySet())
                if (!copy.containsKey(entry.getKey()))
                    copy.put(entry.getKey(), entry.getValue());
            return copy;
        }
        return value;
    }

    private static void putBundleValue(Bundle bundle, String key,
            Object value) {
        if (value instanceof String)
            bundle.putString(key, (String) value);
        else if (value instanceof Bundle)
            bundle.putBundle(key, (Bundle) value);
        else if (value instanceof String[])
            bundle.putStringArray(key, (String[]) value);
        else if (value instanceof Intent)
            bundle.putParcelable(key, (Intent) value);
        else if (value instanceof ComponentName)
            bundle.putParcelable(key, (ComponentName) value);
    }

    /** Rewrite every clone-package argument to the host package.
     *  Returns the original array when nothing matched. */
    private static Object[] rewriteServiceArgs(
            VirtualClone.Engine e, Object[] args,
            List<Object[]> restorers) {
        if (args == null) return args;
        Object[] copy = null;
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            Object replaced = rewriteServiceArg(e, arg, restorers);
            if (replaced != arg) {
                if (copy == null) copy = args.clone();
                copy[i] = replaced;
            }
        }
        return copy != null ? copy : args;
    }

    private static Object rewriteServiceArg(VirtualClone.Engine e,
            Object arg, List<Object[]> restorers) {
        if (arg == null) return null;
        if (e.origPkg.equals(arg)) return HOST_PKG;
        if (arg instanceof ComponentName) {
            ComponentName comp = (ComponentName) arg;
            if (e.origPkg.equals(comp.getPackageName()))
                return new ComponentName(HOST_PKG,
                        comp.getClassName());
            return arg;
        }
        if (arg instanceof String[]) {
            String[] arr = (String[]) arg;
            String[] copy = null;
            for (int i = 0; i < arr.length; i++) {
                if (e.origPkg.equals(arr[i])) {
                    if (copy == null) copy = arr.clone();
                    copy[i] = HOST_PKG;
                }
            }
            return copy != null ? copy : arg;
        }
        if (arg instanceof List) {
            List<?> list = (List<?>) arg;
            List<Object> copy = null;
            for (int i = 0; i < list.size(); i++) {
                Object item = list.get(i);
                Object replaced = rewriteServiceArg(e, item,
                        restorers);
                if (replaced != item) {
                    if (copy == null)
                        copy = new ArrayList<Object>(list);
                    copy.set(i, replaced);
                }
            }
            return copy != null ? copy : arg;
        }
        String type = arg.getClass().getName();
        if ("android.content.AttributionSource".equals(type)) {
            Object rebuilt = rewriteAttributionSource(e, arg);
            return rebuilt != null ? rebuilt : arg;
        }
        if (arg instanceof Intent) {
            Intent intent = (Intent) arg;
            // Mutate + restore: the system parcels its own copy,
            // clone code keeps its original intent afterwards.
            if (e.origPkg.equals(intent.getPackage())) {
                try {
                    Field f = findFieldAny(Intent.class, "mPackage");
                    restorers.add(new Object[]{f, intent,
                            intent.getPackage()});
                } catch (Throwable ignored) {}
                intent.setPackage(HOST_PKG);
            }
            ComponentName comp = intent.getComponent();
            if (comp != null
                    && e.origPkg.equals(comp.getPackageName())) {
                try {
                    Field f = findFieldAny(Intent.class,
                            "mComponent");
                    restorers.add(new Object[]{f, intent, comp});
                } catch (Throwable ignored) {}
                intent.setComponent(new ComponentName(HOST_PKG,
                        comp.getClassName()));
            }
            return arg;
        }
        // Objects carrying a package field the system validates:
        // mutate for the call, restore afterwards so clone code
        // keeps seeing its original values.
        if ("android.view.WindowManager$LayoutParams".equals(type))
            mutateStringField(e, arg, restorers, "packageName");
        else if ("android.view.inputmethod.EditorInfo".equals(type))
            // EditorInfo.packageName is filled from
            // Context.getOpPackageName(), which CloneContext
            // presents as the clone's original package, while
            // the process uid is the host's.
            // InputMethodManagerService rejects the input
            // client outright when the package does not belong
            // to the calling uid ("Rejecting this client as it
            // reported an invalid package name"), so the IME
            // never binds and typed text never reaches the
            // clone's EditText. Rewrite to the host package
            // for the system call only, restore afterwards.
            mutateStringField(e, arg, restorers, "packageName");
        else if ("android.app.job.JobInfo".equals(type))
            mutateComponentField(e, arg, restorers,
                    "mService", "mJobService", "service");
        else if ("android.content.pm.ShortcutInfo".equals(type))
            mutateStringField(e, arg, restorers,
                    "mPackageName", "packageName");
        else if ("android.os.WorkSource".equals(type))
            mutateWorkSource(e, arg, restorers);
        return arg;
    }

    private static void mutateStringField(VirtualClone.Engine e,
            Object target, List<Object[]> restorers,
            String... fieldNames) {
        for (String fieldName : fieldNames) {
            try {
                Field f = findFieldAny(target.getClass(), fieldName);
                Object value = f.get(target);
                if (e.origPkg.equals(value)) {
                    restorers.add(new Object[]{f, target, value});
                    f.set(target, HOST_PKG);
                }
                return;
            } catch (Throwable ignored) {}
        }
    }

    private static void mutateComponentField(
            VirtualClone.Engine e, Object target,
            List<Object[]> restorers, String... fieldNames) {
        for (String fieldName : fieldNames) {
            try {
                Field f = findFieldAny(target.getClass(), fieldName);
                Object value = f.get(target);
                if (value instanceof ComponentName) {
                    ComponentName comp = (ComponentName) value;
                    if (e.origPkg.equals(comp.getPackageName())) {
                        restorers.add(
                                new Object[]{f, target, value});
                        f.set(target, new ComponentName(HOST_PKG,
                                comp.getClassName()));
                    }
                    return;
                }
            } catch (Throwable ignored) {}
        }
    }

    private static void mutateWorkSource(VirtualClone.Engine e,
            Object workSource, List<Object[]> restorers) {
        for (String fieldName : new String[]{"mNames", "names"}) {
            try {
                Field f = findFieldAny(workSource.getClass(),
                        fieldName);
                Object value = f.get(workSource);
                if (value instanceof List) {
                    @SuppressWarnings("unchecked")
                    List<Object> names = (List<Object>) value;
                    if (names.contains(e.origPkg)) {
                        restorers.add(new Object[]{f, workSource,
                                new ArrayList<Object>(names)});
                        for (int i = 0; i < names.size(); i++)
                            if (e.origPkg.equals(names.get(i)))
                                names.set(i, HOST_PKG);
                    }
                    return;
                }
            } catch (Throwable ignored) {}
        }
    }

    /**
     * v31 root-cause fix, part 2: system-server calls must carry
     * the HOST package as the calling package, because the system
     * server validates it against the process uid (MDAuto's).
     * Clone-facing identity stays the original package/hash/
     * signature everywhere the clone itself looks; only the
     * calling-package argument of framework binder calls
     * (getContentProvider, startActivity, startService,
     * bindService, registerReceiver, ...) is rewritten
     * original -> host before delegating. Methods where the
     * package argument is the TARGET (not the caller) are listed
     * separately and never silently redirected at the host.
     */
    private static final java.util.Set<String> TARGET_PKG_METHODS =
            new HashSet<String>(Arrays.asList(
                    "killBackgroundProcesses", "forceStopPackage",
                    "clearApplicationUserData", "getPackageSizeInfo",
                    "getPackageUid", "getPackageInfo",
                    "getApplicationInfo", "getActivityInfo",
                    "getServiceInfo", "getReceiverInfo",
                    "getProviderInfo", "resolveContentProvider",
                    "getInstallerPackageName", "isPackageAvailable",
                    "getNameForUid", "getPackagesForUid",
                    "setApplicationEnabledSetting",
                    "getApplicationEnabledSetting",
                    "setComponentEnabledSetting",
                    "getComponentEnabledSetting"));

    private static final java.util.Set<String> DESTRUCTIVE_TARGET_METHODS =
            new HashSet<String>(Arrays.asList(
                    "killBackgroundProcesses", "forceStopPackage",
                    "clearApplicationUserData"));

    /** Rewrite calling-package arguments original -> host. */
    private static Object[] rewriteCallingPackage(
            VirtualClone.Engine e, Method methodObj,
            Object[] args) {
        String method = methodObj.getName();
        if (args == null || TARGET_PKG_METHODS.contains(method))
            return args;
        Class<?>[] paramTypes = methodObj.getParameterTypes();
        Object[] copy = null;
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            if (arg == null && i < paramTypes.length
                    && "android.content.AttributionSource"
                            .equals(paramTypes[i].getName())) {
                Object host = buildHostAttributionSource(null);
                if (host != null) {
                    if (copy == null) copy = args.clone();
                    copy[i] = host;
                }
                continue;
            }
            if (e.origPkg.equals(arg)) {
                if (copy == null) copy = args.clone();
                copy[i] = HOST_PKG;
            } else if (arg != null && "android.content.AttributionSource"
                    .equals(arg.getClass().getName())) {
                Object rebuilt = rewriteAttributionSource(e, arg);
                if (rebuilt != null && rebuilt != arg) {
                    if (copy == null) copy = args.clone();
                    copy[i] = rebuilt;
                }
            }
        }
        return copy != null ? copy : args;
    }

    /** AttributionSource carrying the original package fails the
     *  same uid check; rebuild it with the host package, keeping
     *  uid, attribution tag and the chained next source (also
     *  rewritten). Clone-facing identity is untouched: this only
     *  changes the attribution presented to the system/external
     *  provider, which validates it against MDAuto's uid.
     *  v32: the v31 AM/ATM rewrite never saw the provider call
     *  itself - ContentResolver builds the AttributionSource from
     *  the activity base ContextImpl (package = original, from
     *  the swapped LoadedApk) and passes it straight to
     *  IContentProvider.call/query/... (ContentProviderProxy),
     *  so SettingsProvider saw calling package
     *  org.telegram.messenger with MDAuto's uid and threw
     *  "Package ... does not belong to <uid>" during
     *  Activity.attach -> PhoneWindow.<init>. */
    private static Object rewriteAttributionSource(
            VirtualClone.Engine e, Object source) {
        // v35: a null AttributionSource must never reach the
        // system/external provider (it dereferences it, the
        // v34 NPE); substitute a valid host source.
        if (source == null) return buildHostAttributionSource(null);
        try {
            Method getPackage = findMethodAny(source.getClass(),
                    "getPackageName");
            Object pkg = getPackage.invoke(source);
            Object next = null;
            try {
                next = findMethodAny(source.getClass(), "getNext")
                        .invoke(source);
            } catch (Throwable ignored) {}
            Object rewrittenNext = next == null ? null
                    : rewriteAttributionSource(e, next);
            if (!e.origPkg.equals(pkg)
                    && rewrittenNext == next)
                return source;
            int uid = Process.myUid();
            try {
                Method getUid = findMethodAny(source.getClass(),
                        "getUid");
                uid = ((Number) getUid.invoke(source)).intValue();
            } catch (Throwable ignored) {}
            String tag = null;
            try {
                Method getTag = findMethodAny(source.getClass(),
                        "getAttributionTag");
                Object t = getTag.invoke(source);
                tag = t instanceof String ? (String) t : null;
            } catch (Throwable ignored) {}
            try {
                Class<?> builderClass = Class.forName(
                        "android.content.AttributionSource$Builder");
                Object builder = constructByTypes(builderClass,
                        Integer.valueOf(uid));
                if (builder != null) {
                    findMethodAny(builderClass, "setPackageName",
                            String.class).invoke(builder,
                                    e.origPkg.equals(pkg)
                                            ? HOST_PKG
                                            : (String) pkg);
                    if (tag != null) {
                        try {
                            findMethodAny(builderClass,
                                    "setAttributionTag",
                                    String.class).invoke(builder,
                                            tag);
                        } catch (Throwable ignored) {}
                    }
                    if (rewrittenNext != null) {
                        try {
                            findMethodAny(builderClass, "setNext",
                                    Class.forName("android.content"
                                            + ".AttributionSource"))
                                    .invoke(builder, rewrittenNext);
                        } catch (Throwable ignored) {}
                    }
                    return findMethodAny(builderClass, "build")
                            .invoke(builder);
                }
            } catch (Throwable ignored) {}
            // Builder unavailable on this Android version: mutate
            // the package field in place (mPackageName and known
            // variants). The source object is per-call in the
            // ContentResolver path, so this does not change any
            // clone-visible identity record.
            if (e.origPkg.equals(pkg)) {
                for (String field : new String[]{"mPackageName",
                        "packageName", "mOpPackageName"}) {
                    try {
                        findFieldAny(source.getClass(), field)
                                .set(source, HOST_PKG);
                        return source;
                    } catch (Throwable ignored) {}
                }
            }
            return source;
        } catch (Throwable ignored) {
            return source;
        }
    }

    // ==================================================================
    // v32: IContentProvider attribution interception
    // ==================================================================

    /** Providers already wrapped by us (identity set). */
    private static final Set<Object> wrappedProviders =
            Collections.synchronizedSet(Collections.newSetFromMap(
                    new WeakHashMap<Object, Boolean>()));
    private static final Set<String> providerWrapLogged =
            Collections.synchronizedSet(new HashSet<String>());

    private static boolean isCloneOwnAuthority(
            VirtualClone.Engine e, String authority,
            String providerPackage) {
        if (authority != null
                && e.providersByAuthority.containsKey(authority))
            return true;
        // Clone's own provider (original package) and the MDAuto
        // stub providers that route into the clone stay
        // in-process with the original authority/attribution;
        // only system/external providers get host attribution.
        return e.origPkg.equals(providerPackage)
                || HOST_PKG.equals(providerPackage);
    }

    /**
     * Wrap an external IContentProvider (the binder proxy behind
     * ContentProviderProxy) so every call/query/insert/update/
     * delete/batch/openFile/... rewrites an AttributionSource (or
     * legacy calling-package String) carrying the original
     * package to the host package before delegating. The remote
     * provider (e.g. SettingsProvider) validates the attribution
     * package against the calling uid, which is MDAuto's; the
     * clone itself still sees its original package/hash/
     * signature everywhere.
     */
    static Object wrapExternalProvider(final VirtualClone.Engine e,
            final String authority, Object iProvider) {
        if (iProvider == null) return null;
        if (wrappedProviders.contains(iProvider)) return iProvider;
        try {
            Class<?> iface = Class.forName(
                    "android.content.IContentProvider");
            if (!iface.isInstance(iProvider)) return iProvider;
            final Object real = iProvider;
            Object proxy = Proxy.newProxyInstance(
                    iface.getClassLoader(),
                    new Class<?>[]{iface},
                    new InvocationHandler() {
                        @Override public Object invoke(Object p,
                                Method method, Object[] args)
                                throws Throwable {
                            String name = method.getName();
                            if ("hashCode".equals(name))
                                return System.identityHashCode(p);
                            if ("equals".equals(name))
                                return p == (args == null
                                        || args.length == 0
                                        ? null : args[0]);
                            if ("toString".equals(name))
                                return "MDAutoProviderProxy("
                                        + authority + ")->" + real;
                            Object[] rewritten =
                                    rewriteProviderArgs(e, authority,
                                            method, args);
                            try {
                                Object result = delegate(real,
                                        method, rewritten);
                                if (CloneLogs.verboseOn())
                                CloneLogs.verbose("provider",
                                        "IContentProvider." + name,
                                        "out", authority,
                                        CloneLogs.describeArgs(args),
                                        CloneLogs.describe(result));
                                return result;
                            } catch (Throwable error) {
                                if (CloneLogs.verboseOn())
                                CloneLogs.verbose("provider",
                                        "IContentProvider." + name,
                                        "out", authority,
                                        CloneLogs.describeArgs(args),
                                        "ERROR " + error);
                                throw error;
                            }
                        }
                    });
            wrappedProviders.add(proxy);
            if (providerWrapLogged.add("wrap:" + authority))
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "IContentProvider proxy installed for "
                                + "external authority " + authority
                                + " (attribution "
                                + e.origPkg + " -> " + HOST_PKG
                                + " for system/external provider "
                                + "calls only; clone identity "
                                + "unchanged)");
            return proxy;
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "IContentProvider proxy failed for "
                            + authority + ": " + error);
            return iProvider;
        }
    }

    private static Object[] rewriteProviderArgs(
            VirtualClone.Engine e, String authority,
            Method methodObj, Object[] args) {
        String method = methodObj.getName();
        if (args == null) return args;
        Class<?>[] paramTypes = methodObj.getParameterTypes();
        Object[] copy = null;
        for (int i = 0; i < args.length; i++) {
            Object arg = args[i];
            if (arg == null && i < paramTypes.length
                    && "android.content.AttributionSource"
                            .equals(paramTypes[i].getName())) {
                Object host = buildHostAttributionSource(null);
                if (host != null) {
                    if (copy == null) copy = args.clone();
                    copy[i] = host;
                    if (providerWrapLogged.add(
                            "attrnull:" + authority))
                        CloneLogs.logBound(CloneLogs.GENERAL,
                                "Provider null AttributionSource "
                                        + "replaced with valid host "
                                        + "source for " + authority
                                        + "." + method);
                }
                continue;
            }
            if (arg != null && "android.content.AttributionSource"
                    .equals(arg.getClass().getName())) {
                Object rebuilt = rewriteAttributionSource(e, arg);
                if (rebuilt != null && rebuilt != arg) {
                    if (copy == null) copy = args.clone();
                    copy[i] = rebuilt;
                    if (providerWrapLogged.add("attr:" + authority))
                        CloneLogs.logBound(CloneLogs.GENERAL,
                                "Provider attribution rewritten "
                                        + "for " + authority + "."
                                        + method + ": "
                                        + e.origPkg + " -> "
                                        + HOST_PKG);
                }
            } else if (i == 0 && e.origPkg.equals(arg)) {
                // Pre-Android-12 IContentProvider signatures take
                // the calling package as the first String.
                if (copy == null) copy = args.clone();
                copy[i] = HOST_PKG;
            }
        }
        return copy != null ? copy : args;
    }

    /** Wrap holder.provider of a getContentProvider result when
     *  it is a system/external provider. */
    private static Object wrapProviderHolder(
            VirtualClone.Engine e, Object holder) {
        if (holder == null) return holder;
        try {
            Object provider = null;
            String authority = null;
            String providerPackage = null;
            try {
                provider = findFieldAny(holder.getClass(),
                        "provider").get(holder);
            } catch (Throwable ignored) {}
            try {
                Object info = findFieldAny(holder.getClass(),
                        "info").get(holder);
                if (info instanceof ProviderInfo) {
                    ProviderInfo pi = (ProviderInfo) info;
                    providerPackage = pi.packageName;
                    if (pi.authority != null)
                        authority = pi.authority.split(";")[0]
                                .trim();
                }
            } catch (Throwable ignored) {}
            if (provider == null
                    || isCloneOwnAuthority(e, authority,
                            providerPackage))
                return holder;
            Object wrapped = wrapExternalProvider(e,
                    authority == null ? "?" : authority, provider);
            if (wrapped != provider)
                findFieldAny(holder.getClass(), "provider")
                        .set(holder, wrapped);
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Provider holder wrap failed: " + error);
        }
        return holder;
    }

    /**
     * Sweep ActivityThread's provider cache: providers acquired
     * before the binder proxies were installed (or by host code
     * in this slot process) are cached as ProviderClientRecords
     * and would bypass the getContentProvider wrap. Replace each
     * external record's provider (and its holder's) with the
     * attribution-rewriting proxy. Clone-own authorities and
     * MDAuto stub providers are left exactly as they are.
     */
    static void wrapCachedExternalProviders(
            VirtualClone.Engine e) {
        allowHiddenApis();
        int wrapped = 0;
        try {
            Object thread = activityThread();
            for (String mapField : new String[]{"mProviderMap",
                    "mProviderMapByAuthority",
                    "mLocalProvidersByName"}) {
                Map<?, ?> map = null;
                try {
                    map = (Map<?, ?>) findFieldAny(
                            thread.getClass(), mapField)
                            .get(thread);
                } catch (Throwable ignored) {}
                if (map == null) continue;
                // v33 root-cause fix: ActivityThread's provider
                // maps are android.util.ArrayMap, whose
                // EntrySet.toArray() throws
                // UnsupportedOperationException by design.
                // "new ArrayList<>(map.entrySet())" calls
                // toArray(), so the v32 sweep died on its first
                // map every time ("Provider cache sweep failed:
                // UnsupportedOperationException") and never
                // wrapped the cached Settings provider -- the
                // attach-time PhoneWindow query then still went
                // through the unwrapped cached provider. Copy
                // through the iterator instead, and isolate each
                // entry so one bad record cannot abort the sweep.
                List<Map.Entry<?, ?>> entries =
                        new ArrayList<Map.Entry<?, ?>>();
                try {
                    for (Map.Entry<?, ?> en : map.entrySet())
                        entries.add(en);
                } catch (Throwable iterError) {
                    CloneLogs.logBound(CloneLogs.GENERAL,
                            "Provider cache sweep: cannot iterate "
                                    + mapField + " (" + map.getClass()
                                            .getName() + "): "
                                    + iterError);
                    continue;
                }
                int mapWrapped = 0;
                for (Map.Entry<?, ?> entry : entries) {
                  try {
                    Object record = entry.getValue();
                    if (record == null) continue;
                    String authority = null;
                    String providerPackage = null;
                    Object holder = null;
                    try {
                        holder = findFieldAny(record.getClass(),
                                "mHolder", "holder").get(record);
                    } catch (Throwable ignored) {}
                    if (holder != null) {
                        try {
                            Object info = findFieldAny(
                                    holder.getClass(), "info")
                                    .get(holder);
                            if (info instanceof ProviderInfo) {
                                ProviderInfo pi =
                                        (ProviderInfo) info;
                                providerPackage = pi.packageName;
                                if (pi.authority != null)
                                    authority = pi.authority
                                            .split(";")[0].trim();
                            }
                        } catch (Throwable ignored) {}
                    }
                    if (authority == null
                            && entry.getKey() != null) {
                        // ProviderKey(authority, userId) or a
                        // ComponentName key.
                        Object key = entry.getKey();
                        if (key instanceof ComponentName) {
                            providerPackage = ((ComponentName) key)
                                    .getPackageName();
                        } else {
                            try {
                                Object a = findFieldAny(
                                        key.getClass(), "authority",
                                        "mAuthority").get(key);
                                if (a instanceof String)
                                    authority = (String) a;
                            } catch (Throwable ignored) {}
                        }
                    }
                    if (isCloneOwnAuthority(e, authority,
                            providerPackage))
                        continue;
                    Object provider = null;
                    Field providerField = null;
                    try {
                        providerField = findFieldAny(
                                record.getClass(), "mProvider",
                                "provider");
                        provider = providerField.get(record);
                    } catch (Throwable ignored) {}
                    if (provider == null && holder != null) {
                        try {
                            provider = findFieldAny(
                                    holder.getClass(), "provider")
                                    .get(holder);
                        } catch (Throwable ignored) {}
                    }
                    if (provider == null
                            || wrappedProviders.contains(provider))
                        continue;
                    Object proxy = wrapExternalProvider(e,
                            authority == null ? "?" : authority,
                            provider);
                    if (proxy == provider) continue;
                    boolean placed = false;
                    if (providerField != null) {
                        try {
                            providerField.set(record, proxy);
                            placed = true;
                        } catch (Throwable ignored) {}
                    }
                    if (holder != null) {
                        try {
                            findFieldAny(holder.getClass(),
                                    "provider").set(holder, proxy);
                            placed = true;
                        } catch (Throwable ignored) {}
                    }
                    if (placed) { wrapped++; mapWrapped++; }
                  } catch (Throwable entryError) {
                    CloneLogs.logBound(CloneLogs.GENERAL,
                            "Provider cache sweep: entry skipped in "
                                    + mapField + ": " + entryError);
                  }
                }
                CloneLogs.logBound(CloneLogs.GENERAL,
                        "Provider cache sweep " + mapField + ": "
                                + entries.size() + " cached, "
                                + mapWrapped + " newly wrapped");
            }
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Provider cache sweep: " + wrapped
                            + " cached external provider(s) "
                            + "wrapped with host attribution");
        } catch (Throwable error) {
            CloneLogs.logBoundSync(CloneLogs.GENERAL,
                    "Provider cache sweep failed: " + error + "\n"
                            + VirtualClone.stackTrace(error));
        }
    }

    /**
     * Pre-warm the Settings provider through the HOST context
     * before the identity swap: acquires (and, via the AM proxy,
     * wraps) the settings provider and fills the framework
     * Settings.NameValueCache, so the attach-time
     * PhoneWindow/Settings query is served from cache or through
     * the wrapped provider with host attribution instead of
     * crashing on the uid check.
     */
    static void prewarmSettingsProvider(VirtualClone.Engine e) {
        try {
            android.content.ContentResolver cr =
                    e.hostCtx.getContentResolver();
            String[] global = {"window_animation_scale",
                    "transition_animation_scale",
                    "animator_duration_scale",
                    "development_settings_enabled", "adb_enabled",
                    "stay_on_while_plugged_in",
                    "device_name", "wifi_on", "airplane_mode_on"};
            String[] secure = {"android_id",
                    "accessibility_enabled",
                    "enabled_accessibility_services",
                    "default_input_method",
                    "install_non_market_apps",
                    "location_mode", "screensaver_enabled"};
            String[] system = {"font_scale", "show_password",
                    "screen_brightness", "screen_off_timeout",
                    "accelerometer_rotation", "user_rotation",
                    "haptic_feedback_enabled",
                    "sound_effects_enabled", "time_12_24",
                    "date_format", "dim_screen"};
            int ok = 0;
            for (String k : global) {
                try {
                    Settings.Global.getString(cr, k);
                    ok++;
                } catch (Throwable ignored) {}
            }
            for (String k : secure) {
                try {
                    Settings.Secure.getString(cr, k);
                    ok++;
                } catch (Throwable ignored) {}
            }
            for (String k : system) {
                try {
                    Settings.System.getString(cr, k);
                    ok++;
                } catch (Throwable ignored) {}
            }
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Settings provider pre-warmed via host "
                            + "context (" + ok + " keys cached) "
                            + "before identity swap");
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Settings pre-warm failed (provider proxy "
                            + "still applies): " + error);
        }
    }

    /**
     * Point a framework base ContextImpl's attribution fields at
     * the host package. The clone-facing CloneContext still
     * returns the original package from getPackageName()/
     * getOpPackageName(); only the framework context that system
     * services validate against MDAuto's uid carries the host
     * attribution. mAttributionSource is repaired to a valid
     * non-null host source (v35; clearing it to null was the
     * v34 crash loop).
     */
    static void sanitizeBaseContextAttribution(
            VirtualClone.Engine e, Object base) {
        if (base == null) return;
        List<String> done = new ArrayList<String>();
        trySet(base, "mBasePackageName", HOST_PKG, done);
        trySet(base, "mOpPackageName", HOST_PKG, done);
        repairAttributionSource(base, done);
        if (!done.isEmpty())
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Base context attribution -> " + HOST_PKG
                            + " (fields: " + done + "; clone "
                            + "package/hash/signature unchanged)");
    }

    /**
     * Install a dynamic proxy into a framework Singleton holder,
     * trying the holder class/field variants of the known Android
     * versions. Returns true when the proxy is verifiably in
     * place (re-reading the singleton returns the proxy).
     */
    private static boolean installSingletonProxy(
            final VirtualClone.Engine e, String ifaceName,
            String[] holderClasses, String[] holderFields,
            final boolean activityManager) {
        try {
            Class<?> iface = Class.forName(ifaceName);
            Object singleton = staticFieldVariant(holderClasses,
                    holderFields);
            if (singleton == null) {
                CloneLogs.logBound(CloneLogs.GENERAL, ifaceName
                        + " singleton not found (tried "
                        + Arrays.toString(holderClasses) + " / "
                        + Arrays.toString(holderFields) + ")");
                return false;
            }
            // get() is declared on android.util.Singleton, not on
            // the anonymous subclass (ActivityManager$1) - walk
            // superclasses. This was the exact v30 failure.
            Object original = null;
            try {
                original = findMethodAny(singleton.getClass(), "get")
                        .invoke(singleton);
            } catch (Throwable ignored) {}
            if (original == null) {
                try {
                    original = findFieldAny(singleton.getClass(),
                            "mInstance", "instance")
                            .get(singleton);
                } catch (Throwable ignored) {}
            }
            if (original == null) {
                CloneLogs.logBound(CloneLogs.GENERAL, ifaceName
                        + " singleton returned null service");
                return false;
            }
            if (Proxy.isProxyClass(original.getClass())) return true;
            final Object real = original;
            Object proxy = Proxy.newProxyInstance(
                    iface.getClassLoader(), new Class<?>[]{iface},
                    new InvocationHandler() {
                        @Override public Object invoke(Object p,
                                Method method, Object[] args)
                                throws Throwable {
                            return activityManager
                                    ? onActivityManagerCall(e, real,
                                            method, args)
                                    : onActivityTaskManagerCall(e,
                                            real, method, args);
                        }
                    });
            Field instanceField = findFieldAny(singleton.getClass(),
                    "mInstance", "instance");
            instanceField.set(singleton, proxy);
            Object verify = null;
            try {
                verify = findMethodAny(singleton.getClass(), "get")
                        .invoke(singleton);
            } catch (Throwable ignored) {}
            boolean ok = verify == proxy;
            CloneLogs.logBound(CloneLogs.GENERAL, ifaceName
                    + " proxy " + (ok ? "installed and verified"
                            : "set but verification read back "
                                    + verify)
                    + " in slot process (holder "
                    + singleton.getClass().getName() + ")");
            return ok;
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL, ifaceName
                    + " proxy install failed: " + error);
            return false;
        }
    }

    private static void installPackageManagerProxy(
            final VirtualClone.Engine e) {
        try {
            Class<?> atClass = Class.forName(
                    "android.app.ActivityThread");
            Field field = findFieldAny(atClass, "sPackageManager");
            Object current = field.get(null);
            if (current == null) {
                // Force framework initialisation, then re-read.
                try {
                    findMethodAny(atClass, "getPackageManager")
                            .invoke(null);
                } catch (Throwable ignored) {}
                current = field.get(null);
            }
            final Object original = current;
            if (original == null
                    || Proxy.isProxyClass(original.getClass()))
                return;
            Class<?> iface = Class.forName(
                    "android.content.pm.IPackageManager");
            Object proxy = Proxy.newProxyInstance(
                    iface.getClassLoader(), new Class<?>[]{iface},
                    new InvocationHandler() {
                        @Override public Object invoke(Object p,
                                Method method, Object[] args)
                                throws Throwable {
                            return onPackageManagerCall(e, original,
                                    method, args);
                        }
                    });
            field.set(null, proxy);
            // Existing host PackageManager instance as well.
            try {
                PackageManager hostPm = e.hostCtx.getPackageManager();
                VirtualClone.setField(hostPm, hostPm.getClass(),
                        "mPM", proxy);
            } catch (Throwable ignored) {}
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "IPackageManager proxy installed in slot process");
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "IPackageManager proxy install failed (clone "
                            + "PackageManager still applies): "
                            + error);
        }
    }

    private static Object onPackageManagerCall(
            VirtualClone.Engine e, Object original, Method method,
            Object[] args) throws Throwable {
        String name = method.getName();
        try {
            if (args != null && args.length >= 1) {
                if ("getPackageInfo".equals(name)
                        && args[0] instanceof String) {
                    String pkg = (String) args[0];
                    int flags = args.length >= 2
                            && args[1] instanceof Number
                            ? ((Number) args[1]).intValue() : 0;
                    if (e.origPkg.equals(pkg))
                        return buildPackageInfo(e, flags);
                    if (HOST_PKG.equals(pkg)
                            && calledFromCloneCode())
                        return null;
                } else if ("getApplicationInfo".equals(name)
                        && args[0] instanceof String) {
                    String pkg = (String) args[0];
                    if (e.origPkg.equals(pkg)) return spoofedAi(e);
                    if (HOST_PKG.equals(pkg)
                            && calledFromCloneCode())
                        return null;
                } else if (("getActivityInfo".equals(name)
                        || "getServiceInfo".equals(name)
                        || "getReceiverInfo".equals(name)
                        || "getProviderInfo".equals(name))
                        && args[0] instanceof ComponentName) {
                    ComponentName comp = (ComponentName) args[0];
                    if (e.origPkg.equals(comp.getPackageName())) {
                        Object info = "getActivityInfo".equals(name)
                                ? activityInfo(e, comp.getClassName())
                                : "getServiceInfo".equals(name)
                                ? serviceInfo(e, comp.getClassName())
                                : "getReceiverInfo".equals(name)
                                ? receiverInfo(e, comp.getClassName())
                                : providerInfoByName(e,
                                        comp.getClassName());
                        if (info != null) return info;
                    }
                    if (HOST_PKG.equals(comp.getPackageName())
                            && calledFromCloneCode())
                        return null;
                } else if ("resolveContentProvider".equals(name)
                        && args[0] instanceof String) {
                    ProviderInfo info = providerInfoByAuthority(e,
                            (String) args[0]);
                    if (info != null) return info;
                } else if ("queryContentProviders".equals(name)) {
                    String process = args[0] instanceof String
                            ? (String) args[0] : null;
                    int uid = args.length >= 2
                            && args[1] instanceof Number
                            ? ((Number) args[1]).intValue() : -1;
                    if (uid == Process.myUid()
                            || e.origPkg.equals(process)) {
                        Object result = parceledList(
                                allProviders(e),
                                method.getReturnType());
                        if (result != null) return result;
                    }
                } else if ("checkPermission".equals(name)
                        && args.length >= 2
                        && e.origPkg.equals(args[1])) {
                    // v42 reference rule at the binder layer too,
                    // so framework-internal checks agree with
                    // Context/PM checks inside the clone.
                    String perm = args[0] instanceof String
                            ? (String) args[0] : null;
                    if (ClonePerms.isAlwaysDenied(perm)) return -1;
                    if (ClonePerms.isVirtualGrant(e.hostCtx, perm,
                            e.origPkg))
                        return 0;
                    Object[] copy = args.clone();
                    copy[1] = HOST_PKG;
                    return delegate(original, method, copy);
                } else if ("getPackageUid".equals(name)
                        && e.origPkg.equals(args[0])) {
                    return Process.myUid();
                } else if ("getNameForUid".equals(name)
                        && args[0] instanceof Number
                        && ((Number) args[0]).intValue()
                                == Process.myUid()
                        && calledFromCloneCode()) {
                    return e.origPkg;
                } else if ("getPackagesForUid".equals(name)
                        && args[0] instanceof Number
                        && ((Number) args[0]).intValue()
                                == Process.myUid()
                        && calledFromCloneCode()) {
                    return new String[]{e.origPkg};
                } else if ("getInstallerPackageName".equals(name)
                        && e.origPkg.equals(args[0])
                        && e.installerPackageName != null
                        && !e.installerPackageName.isEmpty()) {
                    return e.installerPackageName;
                } else if ("getInstalledPackages".equals(name)
                        || "getInstalledApplications".equals(name)) {
                    Object result = delegate(original, method, args);
                    List<Object> list = unparceledList(result);
                    if (list == null) return result;
                    int flags = args[0] instanceof Number
                            ? ((Number) args[0]).intValue() : 0;
                    boolean packages =
                            "getInstalledPackages".equals(name);
                    List<Object> out = new ArrayList<Object>();
                    boolean seenOrig = false;
                    for (Object item : list) {
                        String pkg = item instanceof PackageInfo
                                ? ((PackageInfo) item).packageName
                                : item instanceof ApplicationInfo
                                ? ((ApplicationInfo) item)
                                        .packageName : null;
                        if (HOST_PKG.equals(pkg)) continue;
                        if (e.origPkg.equals(pkg)) {
                            out.add(packages
                                    ? buildPackageInfo(e, flags)
                                    : spoofedAi(e));
                            seenOrig = true;
                        } else out.add(item);
                    }
                    if (!seenOrig)
                        out.add(packages
                                ? buildPackageInfo(e, flags)
                                : spoofedAi(e));
                    Object wrapped = parceledList(out,
                            method.getReturnType());
                    return wrapped != null ? wrapped : result;
                }
            }
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "IPackageManager proxy " + name
                            + " fell back to real service: " + error);
        }
        return delegate(original, method, args);
    }

    private static void installActivityManagerProxy(
            final VirtualClone.Engine e) {
        installSingletonProxy(e, "android.app.IActivityManager",
                new String[]{"android.app.ActivityManager",
                        "android.app.ActivityManagerNative"},
                new String[]{"IActivityManagerSingleton",
                        "sActivityManagerSingleton", "gDefault",
                        "sDefault"},
                true);
    }

    /** Activity starts moved to IActivityTaskManager on newer
     *  Android; its calling-package arguments need the same
     *  host-package rewrite. Absent on old versions: skipped. */
    private static void installActivityTaskManagerProxy(
            final VirtualClone.Engine e) {
        try {
            Class.forName("android.app.IActivityTaskManager");
        } catch (Throwable absent) {
            return;
        }
        installSingletonProxy(e,
                "android.app.IActivityTaskManager",
                new String[]{"android.app.ActivityTaskManager"},
                new String[]{"IActivityTaskManagerSingleton",
                        "sActivityTaskManagerSingleton"},
                false);
    }

    private static Object onActivityTaskManagerCall(
            VirtualClone.Engine e, Object original, Method method,
            Object[] args) throws Throwable {
        String name = method.getName();
        if (DESTRUCTIVE_TARGET_METHODS.contains(name)
                && args != null) {
            for (Object arg : args)
                if (e.origPkg.equals(arg)) return null;
        }
        return delegate(original, method,
                rewriteCallingPackage(e, method, args));
    }

    private static Object onActivityManagerCall(
            VirtualClone.Engine e, Object original, Method method,
            Object[] args) throws Throwable {
        String name = method.getName();
        // Clone's own provider authority: serve the clone
        // provider in-process even if the provider-map install
        // failed on this Android version, instead of resolving
        // to the original app (or crashing on the uid check).
        if (("getContentProvider".equals(name)
                || "getContentProviderExternal".equals(name))
                && args != null) {
            for (Object arg : args) {
                if (arg instanceof String
                        && e.providersByAuthority.containsKey(arg)) {
                    Object holder = cloneProviderHolder(e,
                            (String) arg);
                    if (holder != null) return holder;
                }
            }
        }
        // v42: IActivityManager checkPermission /
        // checkPermissionForDevice / checkPermissionWithToken
        // follow the reference virtual-grant rule; the real check
        // below runs against the host uid.
        if (("checkPermission".equals(name)
                || "checkPermissionForDevice".equals(name)
                || "checkPermissionWithToken".equals(name))
                && args != null && args.length >= 1
                && args[0] instanceof String) {
            String perm = (String) args[0];
            if (ClonePerms.isAlwaysDenied(perm)) return -1;
            if (ClonePerms.isVirtualGrant(e.hostCtx, perm,
                    e.origPkg))
                return 0;
        }
        // Destructive calls aimed at the original package from
        // inside the clone must not kill/stop/clear the original
        // app, and must not be redirected at MDAuto either.
        if (DESTRUCTIVE_TARGET_METHODS.contains(name)
                && args != null) {
            for (Object arg : args)
                if (e.origPkg.equals(arg)) {
                    CloneLogs.logBound(CloneLogs.GENERAL,
                            "IActivityManager " + name + "("
                                    + e.origPkg + ") from clone "
                                    + "ignored (would target the "
                                    + "original app)");
                    return null;
                }
        }
        // The v30 crash: getContentProvider(caller,
        // callingPackage=original, "settings", ...) reached the
        // system server, which rejected the calling package
        // against MDAuto's uid during Activity.attach ->
        // PhoneWindow.<init>. Rewrite the calling package to
        // the host package for system-server calls only; the
        // clone still sees its original package/hash/signature.
        Object result = delegate(original, method,
                rewriteCallingPackage(e, method, args));
        // v32: wrap the returned external provider so the
        // subsequent IContentProvider.call/query/... attribution
        // (built from the activity base context, original
        // package) is rewritten to the host package. This is
        // the exact ContentProviderProxy.call -> Settings
        // provider path that crashed Activity.attach in v31.
        if (("getContentProvider".equals(name)
                || "getContentProviderExternal".equals(name))
                && result != null)
            result = wrapProviderHolder(e, result);
        try {
            if ("getRunningAppProcesses".equals(name)
                    && result instanceof List) {
                @SuppressWarnings("unchecked")
                List<Object> list = (List<Object>) result;
                List<Object> out = new ArrayList<Object>();
                for (Object item : list) {
                    rewriteRunningProcess(e, item);
                    String process = stringField(item,
                            "processName");
                    if (process != null && (process.equals(HOST_PKG)
                            || process.startsWith(HOST_PKG + ":")))
                        continue;
                    out.add(item);
                }
                return out;
            }
            if ("getRunningServices".equals(name)
                    && result instanceof List) {
                @SuppressWarnings("unchecked")
                List<Object> list = (List<Object>) result;
                for (Object item : list) {
                    Integer pid = intField(item, "pid");
                    if (pid != null && pid == Process.myPid()) {
                        trySet(item, "process", e.origPkg,
                                new ArrayList<String>());
                        Object service = VirtualClone.getField(item,
                                item.getClass(), "service");
                        if (service instanceof ComponentName) {
                            ComponentName comp =
                                    (ComponentName) service;
                            if (HOST_PKG.equals(
                                    comp.getPackageName())) {
                                String target = runningCloneService(
                                        e, comp.getClassName());
                                trySet(item, "service",
                                        new ComponentName(e.origPkg,
                                                target != null ? target
                                                        : comp
                                                        .getClassName()),
                                        new ArrayList<String>());
                            }
                        }
                    }
                }
                return list;
            }
            if ("getMyMemoryState".equals(name) && args != null
                    && args.length >= 1 && args[0] != null) {
                rewriteRunningProcess(e, args[0], true);
                return result;
            }
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "IActivityManager proxy " + name
                            + " rewrite failed: " + error);
        }
        return result;
    }

    /** ContentProviderHolder for a clone provider under its
     *  original authority, built reflectively (hidden class). */
    private static Object cloneProviderHolder(
            VirtualClone.Engine e, String authority) {
        try {
            ProviderInfo info = e.providersByAuthority.get(authority);
            ContentProvider provider = info == null ? null
                    : e.cloneProviders.get(info.name);
            if (provider == null) return null;
            Object iProvider = findMethodAny(ContentProvider.class,
                    "getIContentProvider").invoke(provider);
            if (iProvider == null) return null;
            Class<?> holderClass = Class.forName(
                    "android.app.ContentProviderHolder");
            Object holder = constructByTypes(holderClass,
                    cloneProvider(e, info));
            if (holder == null) return null;
            try {
                findFieldAny(holderClass, "provider")
                        .set(holder, iProvider);
            } catch (Throwable ignored) {}
            try {
                findFieldAny(holderClass, "info")
                        .set(holder, cloneProvider(e, info));
            } catch (Throwable ignored) {}
            try {
                findFieldAny(holderClass, "noReleaseNeeded")
                        .set(holder, Boolean.TRUE);
            } catch (Throwable ignored) {}
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "getContentProvider(" + authority
                            + ") served by clone provider "
                            + "in-process");
            return holder;
        } catch (Throwable error) {
            CloneLogs.logBound(CloneLogs.GENERAL,
                    "Clone provider holder failed for " + authority
                            + ", delegating with host package: "
                            + error);
            return null;
        }
    }

    private static String runningCloneService(VirtualClone.Engine e,
                                              String stubClass) {
        // Stub class name ends with the stub index; map back to a
        // running clone service hosted by that stub, if any.
        try {
            int underscore = stubClass.lastIndexOf('_');
            int index = Integer.parseInt(
                    stubClass.substring(underscore + 1));
            synchronized (e.cloneServices) {
                for (String service : e.cloneServices.keySet())
                    if (e.serviceStubIndex(service) == index)
                        return service;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static void rewriteRunningProcess(VirtualClone.Engine e,
                                              Object item) {
        rewriteRunningProcess(e, item, false);
    }

    private static void rewriteRunningProcess(VirtualClone.Engine e,
                                              Object item,
                                              boolean force) {
        if (item == null) return;
        Integer pid = intField(item, "pid");
        if (!force && (pid == null || pid != Process.myPid()))
            return;
        List<String> done = new ArrayList<String>();
        trySet(item, "processName", e.origPkg, done);
        trySet(item, "pkgList", new String[]{e.origPkg}, done);
        trySet(item, "uid", Process.myUid(), done);
    }

    private static String stringField(Object target, String field) {
        try {
            Object value = VirtualClone.getField(target,
                    target.getClass(), field);
            return value instanceof String ? (String) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Integer intField(Object target, String field) {
        try {
            Object value = VirtualClone.getField(target,
                    target.getClass(), field);
            return value instanceof Number
                    ? ((Number) value).intValue() : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    // ==================================================================
    // Identity report for clone logs / retest
    // ==================================================================

    static String identityReport(VirtualClone.Engine e) {
        ApplicationInfo ai = spoofedAi(e);
        StringBuilder sb = new StringBuilder();
        sb.append("Clone identity (v32): package=").append(e.origPkg)
                .append("\n  version=").append(e.packageInfo.versionName)
                .append(" (").append(e.packageInfo.versionCode)
                .append(") targetSdk=").append(ai.targetSdkVersion)
                .append(" minSdk=").append(ai.minSdkVersion)
                .append("\n  processName=").append(ai.processName)
                .append(" uid=").append(ai.uid)
                .append(" (real process uid; original uid=")
                .append(e.origUid).append(")")
                .append("\n  sourceDir=").append(ai.sourceDir)
                .append("\n  publicSourceDir=")
                .append(ai.publicSourceDir)
                .append("\n  splitSourceDirs=")
                .append(Arrays.toString(ai.splitSourceDirs))
                .append("\n  nativeLibraryDir=")
                .append(ai.nativeLibraryDir)
                .append("\n  dataDir=").append(ai.dataDir)
                .append(" (presented exactly as the original app; "
                        + "physical files isolated under an opaque "
                        + "internal key)")
                .append("\n  className=").append(ai.className)
                .append(" theme=0x")
                .append(Integer.toHexString(ai.theme))
                .append(" icon=0x")
                .append(Integer.toHexString(ai.icon))
                .append("\n  signatures=")
                .append(e.packageInfo.signatures == null ? 0
                        : e.packageInfo.signatures.length)
                .append(" sha256=").append(signatureDigest(e))
                .append(" (original app signing certificate)")
                .append("\n  installer=")
                .append(e.installerPackageName)
                .append(" firstInstall=").append(e.firstInstallTime)
                .append(" lastUpdate=").append(e.lastUpdateTime)
                .append("\n  activities=").append(e.activities.size())
                .append(" services=").append(e.services.size())
                .append(" providers=")
                .append(e.providersByAuthority.size())
                .append(" authorities=")
                .append(e.providersByAuthority.keySet())
                .append(" receivers=").append(e.receivers.size());
        return sb.toString();
    }

    static boolean fileExists(String path) {
        return path != null && new File(path).exists();
    }
}
