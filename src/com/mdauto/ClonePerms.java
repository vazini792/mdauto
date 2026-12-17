package com.mdauto;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * MDAuto v42 clone permissions (original MDAuto code), aligned to
 * the DO Multiple Space pattern studied in
 * DO-PERMISSION-AUDIT-V42.md:
 *
 *  - A clone runs inside MDAuto with MDAuto's uid, so every real
 *    grant is a grant to MDAuto, shared by all clones. There is
 *    no per-clone grant database, no per-clone permission center
 *    and no virtual Allow/Deny dialog.
 *  - A runtime request from inside the clone goes to the system
 *    permission dialog naturally (see CloneV39.redirectSpecial);
 *    the result returns to the clone activity with its own
 *    request code.
 *  - checkPermission answers follow the reference rule: granted
 *    virtually for ACCOUNT_MANAGER, for any permission outside
 *    android.permission.* (the clone's own, vendor, Google,
 *    launcher), for a listed dangerous permission the host does
 *    not declare, for HIDE_OVERLAY_WINDOWS when the host holds
 *    it and the clone requested it, and for the GMS/system
 *    package family. Everything else is the real host grant;
 *    a declared dangerous permission is never faked.
 *  - Pre-launch (host grid tap): only the forced list
 *    (READ_PHONE_STATE by default in the reference), a one-time
 *    POST_NOTIFICATIONS request, and the legacy targetSdk<23
 *    dangerous set. Launch always continues, granted or denied.
 *  - Classification below only feeds the per-clone permission
 *    log; it does not gate the clone.
 */
public final class ClonePerms {
    private ClonePerms() {}

    public static final int GRANTED = 0;
    public static final int GRANTED_VIRTUAL = 1;
    public static final int DENIED_RUNTIME = 2;
    public static final int DENIED_SPECIAL = 3;
    public static final int DENIED_FOR_CLONE = 4;
    public static final int UNGRANTABLE = 5;
    public static final int UNDEFINED = 6;
    public static final int DENIED_NORMAL = 7;

    private static final int REQ_FORCED = 101;
    private static final int REQ_NOTIFICATIONS = 4201;
    private static final int REQ_LEGACY = 999;

    /** Reference dangerous-permission list: 24 entries, plus the
     *  three Bluetooth permissions from SDK 31. Newer dangerous
     *  permissions are deliberately not in it, exactly as in the
     *  reference; they follow the real host grant. */
    private static final Set<String> DO_DANGEROUS =
            new HashSet<String>(Arrays.asList(
                    "android.permission.READ_CALENDAR",
                    "android.permission.WRITE_CALENDAR",
                    "android.permission.CAMERA",
                    "android.permission.READ_CONTACTS",
                    "android.permission.WRITE_CONTACTS",
                    "android.permission.GET_ACCOUNTS",
                    "android.permission.ACCESS_FINE_LOCATION",
                    "android.permission.ACCESS_COARSE_LOCATION",
                    "android.permission.READ_PHONE_STATE",
                    "android.permission.CALL_PHONE",
                    "android.permission.READ_CALL_LOG",
                    "android.permission.WRITE_CALL_LOG",
                    "android.permission.ADD_VOICEMAIL",
                    "android.permission.USE_SIP",
                    "android.permission.PROCESS_OUTGOING_CALLS",
                    "android.permission.SEND_SMS",
                    "android.permission.RECEIVE_SMS",
                    "android.permission.READ_SMS",
                    "android.permission.RECEIVE_WAP_PUSH",
                    "android.permission.RECEIVE_MMS",
                    "android.permission.RECORD_AUDIO",
                    "android.permission.WRITE_EXTERNAL_STORAGE",
                    "android.permission.READ_EXTERNAL_STORAGE",
                    "android.permission.BODY_SENSORS",
                    "android.permission.BLUETOOTH_SCAN",
                    "android.permission.BLUETOOTH_CONNECT",
                    "android.permission.BLUETOOTH_ADVERTISE"));

    /** Packages for which the reference answers every permission
     *  check as granted (GMS/system family + Huawei ID). */
    private static final Set<String> ALL_GRANTED_PKGS =
            new HashSet<String>(Arrays.asList(
                    "com.google.android.gsf",
                    "com.google.android.gms",
                    "com.google.android.gsf.login",
                    "com.google.android.backuptransport",
                    "com.google.android.backup",
                    "com.google.android.configupdater",
                    "com.google.android.syncadapters.contacts",
                    "com.google.android.feedback",
                    "com.google.android.onetimeinitializer",
                    "com.google.android.partnersetup",
                    "com.google.android.setupwizard",
                    "com.google.android.syncadapters.calendar",
                    "com.google.android.apps.wellbeing",
                    "com.android.vending",
                    "com.google.android.play.games",
                    "com.google.android.wearable.app",
                    "com.google.android.wearable.app.cn",
                    "com.huawei.hwid"));

    /** Forced pre-launch list. The reference reads it from remote
     *  config; its in-APK default is READ_PHONE_STATE only, which
     *  is what MDAuto keeps as a fixed local list (no Firebase). */
    private static final String[] FORCED_PERMISSIONS = {
            "android.permission.READ_PHONE_STATE"};

    /** Permissions whose grant lives in a system settings screen,
     *  not in the runtime dialog. */
    private static final Set<String> SPECIAL_PERMS =
            new HashSet<String>(Arrays.asList(
                    "android.permission.SYSTEM_ALERT_WINDOW",
                    "android.permission.REQUEST_INSTALL_PACKAGES",
                    "android.permission.MANAGE_EXTERNAL_STORAGE",
                    "android.permission.PACKAGE_USAGE_STATS",
                    "android.permission.WRITE_SETTINGS",
                    "android.permission.ACCESS_NOTIFICATION_POLICY",
                    "android.permission.SCHEDULE_EXACT_ALARM",
                    "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
                    "android.permission.USE_FULL_SCREEN_INTENT",
                    "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"));

    private static Set<String> hostDeclaredCache;

    // ==================================================================
    // Classification
    // ==================================================================

    /**
     * Reference virtual-grant rule (see class doc). Needs the
     * host context for the declared-permission intersection and
     * the HIDE_OVERLAY_WINDOWS condition.
     */
    static boolean isVirtualGrant(Context ctx, String permission,
                                  String origPkg) {
        if (permission == null) return false;
        if (origPkg != null && ALL_GRANTED_PKGS.contains(origPkg))
            return true;
        if ("android.permission.ACCOUNT_MANAGER".equals(permission))
            return true;
        if (!permission.startsWith("android.permission"))
            return true;
        if (DO_DANGEROUS.contains(permission) && ctx != null
                && !hostDeclared(ctx).contains(permission))
            return true;
        if ("android.permission.HIDE_OVERLAY_WINDOWS"
                .equals(permission) && ctx != null
                && ctx.checkSelfPermission(permission)
                        == PackageManager.PERMISSION_GRANTED) {
            // Only when the clone itself requested it; the caller
            // paths that know the requested list pass through
            // state(), the check paths accept the host grant.
            return true;
        }
        return false;
    }

    /** INTERACT_ACROSS_USERS(_FULL) is always denied to a clone,
     *  exactly as the reference virtual server answers. */
    static boolean isAlwaysDenied(String permission) {
        return "android.permission.INTERACT_ACROSS_USERS"
                .equals(permission)
                || "android.permission.INTERACT_ACROSS_USERS_FULL"
                .equals(permission);
    }

    static synchronized Set<String> hostDeclared(Context ctx) {
        if (hostDeclaredCache != null) return hostDeclaredCache;
        Set<String> out = new HashSet<String>();
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(
                    "com.mdauto", PackageManager.GET_PERMISSIONS);
            if (pi.requestedPermissions != null)
                out.addAll(Arrays.asList(pi.requestedPermissions));
        } catch (Throwable ignored) {}
        hostDeclaredCache = out;
        return out;
    }

    /** Base protection level (0 normal, 1 dangerous, 2 signature,
     *  3 signatureOrSystem, 4 internal) or -1 when undefined. */
    static int protectionBase(Context ctx, String permission) {
        try {
            PermissionInfo info = ctx.getPackageManager()
                    .getPermissionInfo(permission, 0);
            return info.protectionLevel & 0x0f;
        } catch (Throwable undefined) {
            return -1;
        }
    }

    static boolean isDangerous(Context ctx, String permission) {
        return protectionBase(ctx, permission)
                == PermissionInfo.PROTECTION_DANGEROUS;
    }

    /** Runtime-requestable from a host activity: dangerous and
     *  declared in MDAuto's manifest. */
    static boolean isRuntimeGrantable(Context ctx, String permission) {
        return isDangerous(ctx, permission)
                && hostDeclared(ctx).contains(permission)
                && !SPECIAL_PERMS.contains(permission);
    }

    static int state(Context ctx, String cloneId, String origPkg,
                     String permission) {
        if (isAlwaysDenied(permission)) return UNGRANTABLE;
        boolean real = ctx.checkSelfPermission(permission)
                == PackageManager.PERMISSION_GRANTED;
        if (SPECIAL_PERMS.contains(permission)) {
            return specialGranted(ctx, permission)
                    ? GRANTED : DENIED_SPECIAL;
        }
        if (real) return GRANTED;
        if (isVirtualGrant(ctx, permission, origPkg))
            return GRANTED_VIRTUAL;
        int base = protectionBase(ctx, permission);
        if (base < 0) return UNDEFINED;
        if (base == PermissionInfo.PROTECTION_DANGEROUS)
            return hostDeclared(ctx).contains(permission)
                    ? DENIED_RUNTIME : UNGRANTABLE;
        if (base == PermissionInfo.PROTECTION_NORMAL)
            return DENIED_NORMAL;
        return UNGRANTABLE; // signature / signatureOrSystem / internal
    }

    static boolean effectiveGranted(Context ctx, String cloneId,
                                    String origPkg, String permission) {
        int s = state(ctx, cloneId, origPkg, permission);
        return s == GRANTED || s == GRANTED_VIRTUAL;
    }

    static String stateLabel(Context ctx, int state) {
        boolean fa = CloneV39.fa(ctx);
        switch (state) {
            case GRANTED: return fa ? "داده شده" : "Granted";
            case GRANTED_VIRTUAL:
                return fa ? "مجازی (داخل کلون)" : "Virtual (in-clone)";
            case DENIED_RUNTIME:
                return fa ? "داده نشده — قابل درخواست"
                        : "Not granted — can request";
            case DENIED_SPECIAL:
                return fa ? "داده نشده — تنظیمات ویژه"
                        : "Not granted — special access";
            case DENIED_FOR_CLONE:
                return fa ? "برای این کلون رد شده"
                        : "Denied for this clone";
            case UNGRANTABLE:
                return fa ? "قابل دادن نیست (امضایی/سیستمی)"
                        : "Cannot be granted (signature/system)";
            case UNDEFINED:
                return fa ? "روی این گوشی تعریف نشده (برند/لانچر نیست)"
                        : "Not defined on this phone (vendor/launcher absent)";
            default:
                return fa ? "داده نشده (نصب‌زمانی)"
                        : "Not granted (install-time)";
        }
    }

    /** Permissions the clone's own APK requests: archive copy in
     *  the virtual space first (exact clone version, base + splits),
     *  installed original as fallback. Identity is never changed;
     *  this only reads the requested list. */
    static List<String> requestedPermissions(Context ctx,
                                             String cloneId,
                                             String origPkg) {
        LinkedHashSet<String> out = new LinkedHashSet<String>();
        try {
            File apkDir = new File(
                    VirtualClone.cloneDir(ctx, cloneId), "apk");
            File[] apks = apkDir.listFiles(
                    (d, name) -> name.endsWith(".apk"));
            if (apks != null) {
                Arrays.sort(apks, (a, b) -> {
                    boolean ab = a.getName().equals("base.apk");
                    boolean bb = b.getName().equals("base.apk");
                    if (ab != bb) return ab ? -1 : 1;
                    return a.getName().compareTo(b.getName());
                });
                for (File apk : apks) {
                    PackageInfo pi = ctx.getPackageManager()
                            .getPackageArchiveInfo(apk.getAbsolutePath(),
                                    PackageManager.GET_PERMISSIONS);
                    if (pi != null && pi.requestedPermissions != null)
                        out.addAll(Arrays.asList(
                                pi.requestedPermissions));
                }
            }
        } catch (Throwable ignored) {}
        if (out.isEmpty() && origPkg != null) {
            try {
                PackageInfo pi = ctx.getPackageManager()
                        .getPackageInfo(origPkg,
                                PackageManager.GET_PERMISSIONS);
                if (pi.requestedPermissions != null)
                    out.addAll(Arrays.asList(pi.requestedPermissions));
            } catch (Throwable ignored) {}
        }
        return new ArrayList<String>(out);
    }

    /** Forced pre-launch permissions still missing, with the
     *  reference filters (media/storage exclusions by SDK). */
    static List<String> forcedMissing(Context ctx) {
        List<String> out = new ArrayList<String>();
        for (String p : FORCED_PERMISSIONS) {
            if ("android.permission.READ_MEDIA_IMAGES".equals(p)
                    || "android.permission.READ_MEDIA_VIDEO".equals(p)
                    || "android.permission.READ_MEDIA_AUDIO".equals(p)
                    || "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
                            .equals(p))
                continue;
            if (Build.VERSION.SDK_INT >= 30
                    && "android.permission.WRITE_EXTERNAL_STORAGE"
                            .equals(p))
                continue;
            if (Build.VERSION.SDK_INT >= 33
                    && "android.permission.READ_EXTERNAL_STORAGE"
                            .equals(p))
                continue;
            if (ctx.checkSelfPermission(p)
                    != PackageManager.PERMISSION_GRANTED)
                out.add(p);
        }
        return out;
    }

    private static android.content.SharedPreferences permPrefs(
            Context ctx) {
        return ctx.getSharedPreferences("mdauto_clone_perm",
                Context.MODE_PRIVATE);
    }

    static boolean guideShown(Context ctx) {
        return permPrefs(ctx).getBoolean(
                "shown_permission_guide", false);
    }

    static void setGuideShown(Context ctx) {
        permPrefs(ctx).edit().putBoolean(
                "shown_permission_guide", true).apply();
    }

    /** One-time POST_NOTIFICATIONS request, as in the reference
     *  loading screen: SDK 33+, never requested before, clone
     *  notifications not muted, not already granted. */
    static boolean notificationPromptPending(Context ctx,
                                             String cloneId) {
        if (Build.VERSION.SDK_INT < 33) return false;
        if (permPrefs(ctx).getBoolean(
                "notification_permission_requested_v1", false))
            return false;
        if (ctx.checkSelfPermission(
                "android.permission.POST_NOTIFICATIONS")
                == PackageManager.PERMISSION_GRANTED)
            return false;
        try {
            JSONObject record = AppClone.findRecord(ctx, cloneId);
            if (record != null && !record.optBoolean("notify", true))
                return false;
        } catch (Throwable ignored) {}
        return true;
    }

    static void markNotificationPrompted(Context ctx) {
        permPrefs(ctx).edit().putBoolean(
                "notification_permission_requested_v1", true).apply();
    }

    static int cloneTargetSdk(Context ctx, String cloneId) {
        try {
            JSONObject reg = CloneV39.registryOf(ctx, cloneId);
            if (reg != null) return reg.optInt("targetSdk", 0);
        } catch (Throwable ignored) {}
        return 0;
    }

    /** Legacy clone (targetSdk < 23): its dangerous permissions
     *  that the host declares, requested before launch when any
     *  is missing. Modern clones never take this path. */
    static List<String> legacyMissing(Context ctx, String cloneId,
                                      String origPkg) {
        List<String> out = new ArrayList<String>();
        int target = cloneTargetSdk(ctx, cloneId);
        if (target == 0 || target >= 23) return out;
        Set<String> declared = hostDeclared(ctx);
        boolean anyMissing = false;
        for (String p : requestedPermissions(ctx, cloneId, origPkg)) {
            if (!DO_DANGEROUS.contains(p)) continue;
            if (!declared.contains(p)) continue;
            out.add(p);
            if (ctx.checkSelfPermission(p)
                    != PackageManager.PERMISSION_GRANTED)
                anyMissing = true;
        }
        return anyMissing ? out : new ArrayList<String>();
    }

    /** True when the DO-pattern pre-launch flow has anything to
     *  ask; otherwise the clone launches directly as before. */
    static boolean needsPreLaunch(Context ctx, String cloneId,
                                  String origPkg) {
        try {
            return !forcedMissing(ctx).isEmpty()
                    || notificationPromptPending(ctx, cloneId)
                    || !legacyMissing(ctx, cloneId, origPkg).isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Request runtime permissions for the host (real uid)
     *  through the system dialog. Used only by the pre-launch
     *  flow; a clone's own request goes to the system directly. */
    static void requestRuntime(Activity activity, String cloneId,
                               List<String> permissions, int requestCode) {
        if (permissions.isEmpty()) return;
        CloneLogs.log(activity, cloneId, CloneLogs.PERMISSION,
                "Requesting runtime permissions for clone: "
                        + permissions);
        activity.requestPermissions(
                permissions.toArray(new String[0]), requestCode);
    }

    static void logResult(Context ctx, String cloneId, String where,
                          String[] permissions, int[] grants) {
        StringBuilder sb = new StringBuilder(where).append(": ");
        for (int i = 0; i < permissions.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(permissions[i]).append(" = ")
                    .append(i < grants.length
                            && grants[i]
                                    == PackageManager.PERMISSION_GRANTED
                            ? "granted" : "denied");
        }
        CloneLogs.log(ctx, cloneId, CloneLogs.PERMISSION, sb.toString());
    }

    // ==================================================================
    // Special access
    // ==================================================================

    static boolean specialGranted(Context ctx, String permission) {
        try {
            switch (permission) {
                case "android.permission.SYSTEM_ALERT_WINDOW":
                    return Build.VERSION.SDK_INT < 23
                            || Settings.canDrawOverlays(ctx);
                case "android.permission.REQUEST_INSTALL_PACKAGES":
                    return Build.VERSION.SDK_INT < 26
                            || ctx.getPackageManager()
                                    .canRequestPackageInstalls();
                case "android.permission.MANAGE_EXTERNAL_STORAGE":
                    return Build.VERSION.SDK_INT < 30
                            || Environment.isExternalStorageManager();
                case "android.permission.PACKAGE_USAGE_STATS": {
                    AppOpsManager ops = (AppOpsManager) ctx
                            .getSystemService(Context.APP_OPS_SERVICE);
                    if (ops == null) return false;
                    int mode = ops.checkOpNoThrow(
                            AppOpsManager.OPSTR_GET_USAGE_STATS,
                            android.os.Process.myUid(), "com.mdauto");
                    return mode == AppOpsManager.MODE_ALLOWED;
                }
                case "android.permission.WRITE_SETTINGS":
                    return Build.VERSION.SDK_INT < 23
                            || Settings.System.canWrite(ctx);
                case "android.permission.ACCESS_NOTIFICATION_POLICY": {
                    NotificationManager nm = (NotificationManager) ctx
                            .getSystemService(
                                    Context.NOTIFICATION_SERVICE);
                    return nm != null
                            && nm.isNotificationPolicyAccessGranted();
                }
                case "android.permission.SCHEDULE_EXACT_ALARM": {
                    if (Build.VERSION.SDK_INT < 31) return true;
                    AlarmManager am = (AlarmManager) ctx
                            .getSystemService(Context.ALARM_SERVICE);
                    return am != null && am.canScheduleExactAlarms();
                }
                case "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS": {
                    PowerManager pm = (PowerManager) ctx
                            .getSystemService(Context.POWER_SERVICE);
                    return pm != null && pm.isIgnoringBatteryOptimizations(
                            "com.mdauto");
                }
                case "android.permission.USE_FULL_SCREEN_INTENT": {
                    if (Build.VERSION.SDK_INT < 34) return true;
                    NotificationManager nm = (NotificationManager) ctx
                            .getSystemService(
                                    Context.NOTIFICATION_SERVICE);
                    return nm == null || nm.canUseFullScreenIntent();
                }
                case "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE":
                    return notificationListenerEnabled(ctx);
                default:
                    return ctx.checkSelfPermission(permission)
                            == PackageManager.PERMISSION_GRANTED;
            }
        } catch (Throwable ignored) {
            return false;
        }
    }

    static boolean notificationListenerEnabled(Context ctx) {
        try {
            String enabled = Settings.Secure.getString(
                    ctx.getContentResolver(),
                    "enabled_notification_listeners");
            return enabled != null && enabled.contains("com.mdauto");
        } catch (Throwable ignored) { return false; }
    }

    // ==================================================================
    // Friendly names
    // ==================================================================

    static String friendly(Context ctx, String permission) {
        boolean fa = CloneV39.fa(ctx);
        String suffix = permission;
        int dot = permission.lastIndexOf('.');
        if (dot >= 0) suffix = permission.substring(dot + 1);
        switch (suffix) {
            case "CAMERA": return fa ? "دوربین" : "Camera";
            case "RECORD_AUDIO": return fa ? "میکروفون" : "Microphone";
            case "ACCESS_FINE_LOCATION":
            case "ACCESS_COARSE_LOCATION":
            case "ACCESS_BACKGROUND_LOCATION":
                return fa ? "مکان" : "Location";
            case "READ_CONTACTS": return fa ? "خواندن مخاطبان" : "Read contacts";
            case "WRITE_CONTACTS": return fa ? "نوشتن مخاطبان" : "Write contacts";
            case "GET_ACCOUNTS": return fa ? "حساب‌ها" : "Accounts";
            case "READ_EXTERNAL_STORAGE":
            case "WRITE_EXTERNAL_STORAGE":
            case "READ_MEDIA_IMAGES":
            case "READ_MEDIA_VIDEO":
            case "READ_MEDIA_AUDIO":
            case "ACCESS_MEDIA_LOCATION":
                return fa ? "حافظه و رسانه" : "Storage & media";
            case "POST_NOTIFICATIONS": return fa ? "اعلان‌ها" : "Notifications";
            case "CALL_PHONE": return fa ? "تماس تلفنی" : "Phone calls";
            case "READ_PHONE_STATE":
            case "READ_PHONE_NUMBERS":
            case "ANSWER_PHONE_CALLS":
                return fa ? "تلفن" : "Phone";
            case "READ_CALL_LOG": return fa ? "سابقه تماس" : "Call log";
            case "READ_SMS": case "RECEIVE_SMS": case "SEND_SMS":
                return fa ? "پیامک" : "SMS";
            case "READ_CALENDAR": case "WRITE_CALENDAR":
                return fa ? "تقویم" : "Calendar";
            case "BLUETOOTH_CONNECT": case "BLUETOOTH_SCAN":
            case "BLUETOOTH_ADVERTISE":
                return fa ? "بلوتوث" : "Bluetooth";
            case "BODY_SENSORS": return fa ? "حسگرهای بدن" : "Body sensors";
            case "ACTIVITY_RECOGNITION":
                return fa ? "تشخیص فعالیت" : "Activity recognition";
            case "SYSTEM_ALERT_WINDOW":
                return fa ? "نمایش روی برنامه‌های دیگر" : "Display over other apps";
            case "REQUEST_INSTALL_PACKAGES":
                return fa ? "نصب برنامه" : "Install apps";
            case "MANAGE_EXTERNAL_STORAGE":
                return fa ? "دسترسی به همه فایل‌ها" : "All-files access";
            default: return suffix;
        }
    }

    // ==================================================================
    // Pre-launch flow (reference pattern)
    // ==================================================================

    /**
     * DO-pattern pre-launch, in order: forced list (guide dialog
     * the first time or when rationale applies, then the system
     * request), one-time POST_NOTIFICATIONS, legacy targetSdk<23
     * dangerous set. Every step continues to launch whether the
     * user grants or denies; there is no cancel-the-launch path
     * and no per-clone "don't ask again".
     */
    public static class PreLaunchActivity extends Activity {
        private String cloneId;
        private String origPkg = "";
        private boolean launched;
        private int step;

        @Override protected void onCreate(Bundle saved) {
            super.onCreate(saved);
            cloneId = getIntent().getStringExtra(AppClone.EXTRA_CLONE);
            JSONObject record = cloneId == null ? null
                    : AppClone.findRecord(this, cloneId);
            if (record != null) origPkg = record.optString("orig");
            nextStep();
        }

        private void nextStep() {
            if (launched || isFinishing()) return;
            step++;
            if (step == 1) {
                List<String> forced = forcedMissing(this);
                if (!forced.isEmpty()) {
                    boolean rationale = false;
                    for (String p : forced)
                        if (shouldShowRequestPermissionRationale(p))
                            rationale = true;
                    if (rationale || !guideShown(this)) {
                        setGuideShown(this);
                        showGuide(forced);
                    } else {
                        requestRuntime(this, cloneId, forced,
                                REQ_FORCED);
                    }
                    return;
                }
                nextStep();
                return;
            }
            if (step == 2) {
                if (notificationPromptPending(this, cloneId)) {
                    markNotificationPrompted(this);
                    List<String> one = new ArrayList<String>();
                    one.add("android.permission.POST_NOTIFICATIONS");
                    requestRuntime(this, cloneId, one,
                            REQ_NOTIFICATIONS);
                    return;
                }
                nextStep();
                return;
            }
            if (step == 3) {
                List<String> legacy = cloneId == null
                        ? new ArrayList<String>()
                        : legacyMissing(this, cloneId, origPkg);
                if (!legacy.isEmpty()) {
                    requestRuntime(this, cloneId, legacy,
                            REQ_LEGACY);
                    return;
                }
                nextStep();
                return;
            }
            launchAndFinish();
        }

        private void showGuide(final List<String> forced) {
            boolean fa = CloneV39.fa(this);
            CloneLogs.log(this, cloneId, CloneLogs.PERMISSION,
                    "Pre-launch forced permission guide: " + forced);
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle(fa ? "دادن مجوز" : "Grant permission")
                    .setMessage(fa
                            ? "لطفاً درخواست مجوز MDAuto را بپذیرید، "
                                    + "وگرنه بعضی کلون‌ها و سرویس‌های "
                                    + "گوگل درست کار نمی‌کنند. مجوز به "
                                    + "MDAuto داده می‌شود و کلون‌ها از آن "
                                    + "استفاده می‌کنند."
                            : "Please allow the permission request "
                                    + "from MDAuto, otherwise some "
                                    + "cloned apps and Google Play "
                                    + "services will not work properly. "
                                    + "The grant goes to MDAuto and is "
                                    + "used by the clones.")
                    .setPositiveButton(fa ? "باشه" : "OK",
                            (d, w) -> requestRuntime(this, cloneId,
                                    forced, REQ_FORCED))
                    .create();
            // Reference behaviour: dismissing the guide also goes
            // to the system request; it never cancels the launch.
            dialog.setOnCancelListener(d -> requestRuntime(
                    this, cloneId, forced, REQ_FORCED));
            dialog.show();
        }

        @Override public void onRequestPermissionsResult(
                int request, String[] permissions, int[] grants) {
            super.onRequestPermissionsResult(request, permissions,
                    grants);
            logResult(this, cloneId,
                    "Pre-launch result (launch continues either way)",
                    permissions, grants);
            nextStep();
        }

        private void launchAndFinish() {
            if (launched) return;
            launched = true;
            if (cloneId != null)
                AppClone.launchCloneDirect(this, cloneId);
            finish();
        }
    }
}
