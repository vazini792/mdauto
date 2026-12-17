package com.mdauto;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.HashMap;
import java.util.Map;

/** Notification listener for the "notification posted" trigger.
 *  User must grant Notification access in Settings. MDAuto's own
 *  notifications are ignored to prevent trigger loops.
 *  Original MDAuto code. */
public class MDAutoNotificationListener extends NotificationListenerService {
    private static volatile MDAutoNotificationListener instance;
    public static MDAutoNotificationListener get() { return instance; }
    @Override public void onListenerConnected() { instance = this; }
    @Override public void onListenerDisconnected() {
        if (instance == this) instance = null;
    }
    public String listActive() { return listActive(""); }

    /** Active notifications as {package,title,text,ongoing,id} rows. */
    public java.util.List<String[]> activeRows() {
        java.util.List<String[]> out = new java.util.ArrayList<>();
        try {
            for (StatusBarNotification sbn : getActiveNotifications()) {
                Notification n = sbn.getNotification();
                Bundle ex = n == null ? null : n.extras;
                out.add(new String[]{sbn.getPackageName(),
                        ex == null ? "" : str(ex.getCharSequence(
                                Notification.EXTRA_TITLE)),
                        ex == null ? "" : str(ex.getCharSequence(
                                Notification.EXTRA_TEXT)),
                        sbn.isOngoing() ? "1" : "0",
                        String.valueOf(sbn.getId())});
            }
        } catch (Exception ignored) {}
        return out;
    }
    public String listActive(String packages) {
        StringBuilder sb = new StringBuilder();
        try {
            for (StatusBarNotification sbn : getActiveNotifications()) {
                if (packages != null && !packages.trim().isEmpty()) {
                    boolean include = false;
                    for (String pkg : packages.split(","))
                        if (sbn.getPackageName().equalsIgnoreCase(pkg.trim()))
                            include = true;
                    if (!include) continue;
                }
                Notification n = sbn.getNotification();
                Bundle ex = n == null ? null : n.extras;
                String title = ex == null ? ""
                        : str(ex.getCharSequence(Notification.EXTRA_TITLE));
                String text = ex == null ? ""
                        : str(ex.getCharSequence(Notification.EXTRA_TEXT));
                if (sb.length() > 0) sb.append('\n');
                sb.append(sbn.getPackageName()).append('|')
                  .append(title).append('|').append(text);
            }
        } catch (Exception e) { return "error: " + e.getMessage(); }
        return sb.toString();
    }
    private boolean matches(StatusBarNotification sbn, String match) {
        if (match == null || match.trim().isEmpty()) return true;
        Notification n = sbn.getNotification();
        Bundle ex = n == null ? null : n.extras;
        String hay = (sbn.getPackageName() + " "
                + (ex == null ? "" : str(ex.getCharSequence(Notification.EXTRA_TITLE)))
                + " " + (ex == null ? "" : str(ex.getCharSequence(Notification.EXTRA_TEXT))))
                .toLowerCase(java.util.Locale.US);
        for (String part : match.split(",")) {
            String want = part.trim().toLowerCase(java.util.Locale.US);
            if (!want.isEmpty() && hay.contains(want)) return true;
        }
        return false;
    }
    public String dismissMatching(String match) {
        int n = 0;
        try {
            for (StatusBarNotification sbn : getActiveNotifications()) {
                if (matches(sbn, match)) {
                    cancelNotification(sbn.getKey()); n++;
                }
            }
        } catch (Exception e) { return "error: " + e.getMessage(); }
        return "Dismissed " + n + " notifications";
    }
    /** Click a matching notification, or one of its action buttons
     *  (button = action text, or number: 0 = notification, 1.. = actions). */
    public String clickMatching(String match, String button) {
        try {
            for (StatusBarNotification sbn : getActiveNotifications()) {
                if (!matches(sbn, match)) continue;
                Notification n = sbn.getNotification();
                if (n == null) continue;
                String b = button == null ? "" : button.trim();
                if (b.isEmpty() || b.equals("0")) {
                    if (n.contentIntent != null) {
                        n.contentIntent.send();
                        return "Notification clicked: " + sbn.getPackageName();
                    }
                    return "Notification has no click action";
                }
                Notification.Action[] actions = n.actions;
                if (actions == null || actions.length == 0)
                    return "Notification has no action buttons";
                try {
                    int idx = Integer.parseInt(b) - 1;
                    if (idx >= 0 && idx < actions.length
                            && actions[idx].actionIntent != null) {
                        actions[idx].actionIntent.send();
                        return "Notification action clicked: "
                                + actions[idx].title;
                    }
                } catch (NumberFormatException ignored) {}
                for (Notification.Action action : actions) {
                    if (action.title != null && action.actionIntent != null
                            && action.title.toString().toLowerCase(
                                    java.util.Locale.US)
                                    .contains(b.toLowerCase(java.util.Locale.US))) {
                        action.actionIntent.send();
                        return "Notification action clicked: " + action.title;
                    }
                }
                return "Notification action not found: " + b;
            }
        } catch (Exception e) { return "error: " + e.getMessage(); }
        return "No matching notification";
    }
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            if (sbn == null || getPackageName().equals(sbn.getPackageName())) return;
            // v24 app clone: muted clones have their notifications
            // dismissed here (needs notification access, already
            // granted for this listener to run at all).
            if (AppClone.shouldMuteCloneNotification(this,
                    sbn.getPackageName())) {
                cancelNotification(sbn.getKey());
                return;
            }
            Notification n = sbn.getNotification();
            Bundle ex = n == null ? null : n.extras;
            String title = ex == null ? "" : str(ex.getCharSequence(Notification.EXTRA_TITLE));
            String text = ex == null ? "" : str(ex.getCharSequence(Notification.EXTRA_TEXT));
            String big = ex == null ? "" : str(ex.getCharSequence(Notification.EXTRA_BIG_TEXT));
            if (!big.isEmpty()) text = big;
            Map<String, String> vars = new HashMap<>();
            vars.put("notification_package", sbn.getPackageName());
            vars.put("notification_title", title);
            vars.put("notification_text", text);
            vars.put("not_package", sbn.getPackageName());
            vars.put("not_title", title);
            vars.put("not_text", text);
            vars.put("not_id", String.valueOf(sbn.getId()));
            Vars.set(this, "notification_package", sbn.getPackageName());
            Vars.set(this, "notification_title", title);
            Vars.set(this, "notification_text", text);
            Engine.fireText(this, "notification_posted",
                    sbn.getPackageName() + "|" + title + " " + text, vars);
        } catch (Exception ignored) {}
    }

    private static String str(CharSequence cs) { return cs == null ? "" : cs.toString(); }
}
