package android.app;

import android.content.ComponentName;
import android.net.Uri;
import android.os.Build;
import android.service.notification.StatusBarNotification;

import com.mdauto.CloneLogs;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * MDAuto v26: NotificationManager subclass that logs notifications
 * posted by a cloned app to that clone's notification log and
 * delegates everything to the real manager. It lives in the
 * android.app package only so it compiles against the
 * package-private NotificationManager constructor; instances are
 * allocated without a constructor by CloneLogs (which falls back
 * to the real manager if allocation is not possible), so the
 * constructor below never runs.
 */
public class LoggingNotificationManager extends NotificationManager {
    public NotificationManager delegate;
    public String cloneId;

    private void note(String message) {
        if (CloneLogs.isBound(cloneId))
            CloneLogs.logBound(CloneLogs.NOTIFICATION, message);
    }

    private String describe(Notification n) {
        if (n == null) return "(null)";
        StringBuilder sb = new StringBuilder();
        try {
            if (Build.VERSION.SDK_INT >= 26 && n.getChannelId() != null)
                sb.append("channel=").append(n.getChannelId()).append(' ');
        } catch (Throwable ignored) {}
        try {
            if (n.extras != null) {
                CharSequence title = n.extras.getCharSequence(
                        Notification.EXTRA_TITLE);
                CharSequence text = n.extras.getCharSequence(
                        Notification.EXTRA_TEXT);
                if (title != null)
                    sb.append("title=\"").append(title).append("\" ");
                if (text != null)
                    sb.append("text=\"").append(text).append("\" ");
            }
        } catch (Throwable ignored) {}
        return sb.toString().trim();
    }

    @Override public void notify(int id, Notification n) {
        note("notify id=" + id + " " + describe(n)); if (delegate != null) delegate.notify(id, n);
    }
    @Override public void notify(String tag, int id, Notification n) {
        note("notify tag=" + tag + " id=" + id + " " + describe(n)); if (delegate != null) delegate.notify(tag, id, n);
    }
    @Override public void notifyAsPackage(String pkg, String tag, int id, Notification n) {
        note("notifyAsPackage pkg=" + pkg + " tag=" + tag + " id=" + id + " " + describe(n)); if (delegate != null) delegate.notifyAsPackage(pkg, tag, id, n);
    }
    @Override public void cancel(int id) {
        note("cancel id=" + id); if (delegate != null) delegate.cancel(id);
    }
    @Override public void cancel(String tag, int id) {
        note("cancel tag=" + tag + " id=" + id); if (delegate != null) delegate.cancel(tag, id);
    }
    @Override public void cancelAsPackage(String pkg, String tag, int id) {
        note("cancelAsPackage pkg=" + pkg + " tag=" + tag + " id=" + id); if (delegate != null) delegate.cancelAsPackage(pkg, tag, id);
    }
    @Override public void cancelAll() {
        note("cancelAll"); if (delegate != null) delegate.cancelAll();
    }
    @Override public void setNotificationDelegate(String pkg) {
        if (delegate != null) delegate.setNotificationDelegate(pkg);
    }
    @Override public String getNotificationDelegate() {
        return delegate == null ? null : delegate.getNotificationDelegate();
    }
    @Override public boolean canNotifyAsPackage(String pkg) {
        return delegate != null && delegate.canNotifyAsPackage(pkg);
    }
    @Override public boolean canUseFullScreenIntent() {
        return delegate != null && delegate.canUseFullScreenIntent();
    }
    @Override public void createNotificationChannelGroup(NotificationChannelGroup group) {
        note("createNotificationChannelGroup " + (group == null ? null : group.getId())); if (delegate != null) delegate.createNotificationChannelGroup(group);
    }
    @Override public void createNotificationChannelGroups(List<NotificationChannelGroup> groups) {
        if (delegate != null) delegate.createNotificationChannelGroups(groups);
    }
    @Override public void createNotificationChannel(NotificationChannel channel) {
        note("createNotificationChannel " + (channel == null ? null : channel.getId())); if (delegate != null) delegate.createNotificationChannel(channel);
    }
    @Override public void createNotificationChannels(List<NotificationChannel> channels) {
        if (delegate != null) delegate.createNotificationChannels(channels);
    }
    @Override public NotificationChannel getNotificationChannel(String id) {
        return delegate == null ? null : delegate.getNotificationChannel(id);
    }
    @Override public NotificationChannel getNotificationChannel(String id, String conversationId) {
        return delegate == null ? null : delegate.getNotificationChannel(id, conversationId);
    }
    @Override public List<NotificationChannel> getNotificationChannels() {
        return delegate == null ? new ArrayList<NotificationChannel>() : delegate.getNotificationChannels();
    }
    @Override public void deleteNotificationChannel(String id) {
        note("deleteNotificationChannel " + id); if (delegate != null) delegate.deleteNotificationChannel(id);
    }
    @Override public NotificationChannelGroup getNotificationChannelGroup(String id) {
        return delegate == null ? null : delegate.getNotificationChannelGroup(id);
    }
    @Override public List<NotificationChannelGroup> getNotificationChannelGroups() {
        return delegate == null ? new ArrayList<NotificationChannelGroup>() : delegate.getNotificationChannelGroups();
    }
    @Override public void deleteNotificationChannelGroup(String id) {
        if (delegate != null) delegate.deleteNotificationChannelGroup(id);
    }
    @Override public NotificationManager.Policy getConsolidatedNotificationPolicy() {
        return delegate == null ? null : delegate.getConsolidatedNotificationPolicy();
    }
    @Override public boolean areAutomaticZenRulesUserManaged() {
        return delegate != null && delegate.areAutomaticZenRulesUserManaged();
    }
    @Override public Map<String, AutomaticZenRule> getAutomaticZenRules() {
        return delegate == null ? null : delegate.getAutomaticZenRules();
    }
    @Override public AutomaticZenRule getAutomaticZenRule(String id) {
        return delegate == null ? null : delegate.getAutomaticZenRule(id);
    }
    @Override public String addAutomaticZenRule(AutomaticZenRule rule) {
        return delegate == null ? null : delegate.addAutomaticZenRule(rule);
    }
    @Override public boolean updateAutomaticZenRule(String id, AutomaticZenRule rule) {
        return delegate != null && delegate.updateAutomaticZenRule(id, rule);
    }
    @Override public int getAutomaticZenRuleState(String id) {
        return delegate == null ? 0 : delegate.getAutomaticZenRuleState(id);
    }
    @Override public void setAutomaticZenRuleState(String id, android.service.notification.Condition condition) {
        if (delegate != null) delegate.setAutomaticZenRuleState(id, condition);
    }
    @Override public boolean removeAutomaticZenRule(String id) {
        return delegate != null && delegate.removeAutomaticZenRule(id);
    }
    @Override public int getImportance() {
        return delegate == null ? IMPORTANCE_UNSPECIFIED : delegate.getImportance();
    }
    @Override public boolean areNotificationsEnabled() {
        return delegate != null && delegate.areNotificationsEnabled();
    }
    @Override public boolean areBubblesAllowed() {
        return delegate != null && delegate.areBubblesAllowed();
    }
    @Override public boolean areBubblesEnabled() {
        return delegate != null && delegate.areBubblesEnabled();
    }
    @Override public int getBubblePreference() {
        return delegate == null ? BUBBLE_PREFERENCE_ALL : delegate.getBubblePreference();
    }
    @Override public boolean areNotificationsPaused() {
        return delegate != null && delegate.areNotificationsPaused();
    }
    @Override public boolean isNotificationPolicyAccessGranted() {
        return delegate != null && delegate.isNotificationPolicyAccessGranted();
    }
    @Override public boolean isNotificationListenerAccessGranted(ComponentName component) {
        return delegate != null && delegate.isNotificationListenerAccessGranted(component);
    }
    @Override public boolean shouldHideSilentStatusBarIcons() {
        return delegate != null && delegate.shouldHideSilentStatusBarIcons();
    }
    @Override public NotificationManager.Policy getNotificationPolicy() {
        return delegate == null ? null : delegate.getNotificationPolicy();
    }
    @Override public void setNotificationPolicy(NotificationManager.Policy policy) {
        if (delegate != null) delegate.setNotificationPolicy(policy);
    }
    @Override public StatusBarNotification[] getActiveNotifications() {
        return delegate == null ? new StatusBarNotification[0] : delegate.getActiveNotifications();
    }
    @Override public boolean matchesCallFilter(Uri uri) {
        return delegate != null && delegate.matchesCallFilter(uri);
    }
}
