package com.mdauto;

import android.accessibilityservice.AccessibilityService;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.List;

/** Accessibility service powering UI click / set-text / paste, screenshot
 *  (global action, API 28+), lock screen (API 28+) and back/home/recents.
 *  The user must enable "MDAuto" in Settings > Accessibility.
 *  Original MDAuto code. */
public class MDAutoAccessibilityService extends AccessibilityService {
    private static volatile MDAutoAccessibilityService instance;

    public static MDAutoAccessibilityService get() { return instance; }
    public static boolean isRunning() { return instance != null; }
    private static volatile String currentPackage = "";
    public String currentPackage() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null && root.getPackageName() != null)
                return root.getPackageName().toString();
        } catch (Exception ignored) {}
        return currentPackage;
    }

    @Override protected void onServiceConnected() { instance = this; }
    @Override public boolean onUnbind(android.content.Intent intent) {
        if (instance == this) instance = null;
        return super.onUnbind(intent);
    }
    @Override public void onDestroy() {
        if (instance == this) instance = null;
        super.onDestroy();
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event != null && event.getPackageName() != null)
            currentPackage = event.getPackageName().toString();
    }
    @Override public void onInterrupt() {}

    /** Find a node by visible text, or by view id when target starts "id:". */
    private AccessibilityNodeInfo find(String target) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || target == null) return null;
        String t = target.trim();
        if (t.startsWith("id:")) {
            String id = t.substring(3).trim();
            List<AccessibilityNodeInfo> byId = root.findAccessibilityNodeInfosByViewId(id);
            if (byId != null && !byId.isEmpty()) return byId.get(0);
            return findByIdSuffix(root, id);
        }
        List<AccessibilityNodeInfo> byText = root.findAccessibilityNodeInfosByText(t);
        if (byText != null && !byText.isEmpty()) return byText.get(0);
        return findByContentDesc(root, t);
    }

    private AccessibilityNodeInfo findByIdSuffix(AccessibilityNodeInfo node, String id) {
        if (node == null) return null;
        String rid = node.getViewIdResourceName();
        if (rid != null && (rid.equals(id) || rid.endsWith("/" + id) || rid.endsWith(":id/" + id)))
            return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo r = findByIdSuffix(node.getChild(i), id);
            if (r != null) return r;
        }
        return null;
    }

    private AccessibilityNodeInfo findByContentDesc(AccessibilityNodeInfo node, String t) {
        if (node == null) return null;
        CharSequence cd = node.getContentDescription();
        if (cd != null && cd.toString().equalsIgnoreCase(t)) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo r = findByContentDesc(node.getChild(i), t);
            if (r != null) return r;
        }
        return null;
    }

    private AccessibilityNodeInfo focusedEditable() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return null;
        AccessibilityNodeInfo f = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (f != null) return f;
        return findEditable(root);
    }

    private AccessibilityNodeInfo findEditable(AccessibilityNodeInfo node) {
        if (node == null) return null;
        if (node.isEditable()) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo r = findEditable(node.getChild(i));
            if (r != null) return r;
        }
        return null;
    }

    public String click(String target) {
        AccessibilityNodeInfo node = find(target);
        if (node == null) return "UI element not found: " + target;
        AccessibilityNodeInfo n = node;
        while (n != null && !n.isClickable()) n = n.getParent();
        if (n == null) n = node;
        boolean ok = n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        return ok ? "Clicked: " + target : "Click failed (not clickable): " + target;
    }

    /** v12 ui_click extras: match contains/exact/regex/id, case,
     *  which match (index), long press, scroll-first attempt. */
    public String clickEx(String target, String match, boolean ignoreCase,
                          int index, boolean longPress,
                          boolean scrollFirst) {
        if (scrollFirst) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null) scrollForward(root);
        }
        java.util.List<AccessibilityNodeInfo> hits =
                new java.util.ArrayList<>();
        collectMatches(getRootInActiveWindow(), target == null ? ""
                : target.trim(), match == null ? "" : match.trim(),
                ignoreCase, hits);
        if (hits.isEmpty()) return "UI element not found: " + target;
        int idx = Math.max(0, Math.min(index, hits.size() - 1));
        AccessibilityNodeInfo node = hits.get(idx);
        AccessibilityNodeInfo n = node;
        while (n != null && !(longPress ? n.isLongClickable()
                : n.isClickable())) n = n.getParent();
        if (n == null) n = node;
        boolean ok = n.performAction(longPress
                ? AccessibilityNodeInfo.ACTION_LONG_CLICK
                : AccessibilityNodeInfo.ACTION_CLICK);
        return ok ? (longPress ? "Long-pressed: " : "Clicked: ") + target
                : "Click failed (not clickable): " + target;
    }

    private boolean scrollForward(AccessibilityNodeInfo node) {
        if (node == null) return false;
        if (node.isScrollable() && node.performAction(
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) return true;
        for (int i = 0; i < node.getChildCount(); i++)
            if (scrollForward(node.getChild(i))) return true;
        return false;
    }

    private void collectMatches(AccessibilityNodeInfo node, String target,
            String match, boolean ignoreCase,
            java.util.List<AccessibilityNodeInfo> out) {
        if (node == null || out.size() > 200) return;
        String text = node.getText() == null ? ""
                : node.getText().toString();
        String desc = node.getContentDescription() == null ? ""
                : node.getContentDescription().toString();
        String rid = node.getViewIdResourceName() == null ? ""
                : node.getViewIdResourceName();
        boolean hit;
        if ("id".equals(match) || target.startsWith("id:")) {
            String want = target.startsWith("id:")
                    ? target.substring(3).trim() : target;
            hit = rid.equals(want) || rid.endsWith("/" + want)
                    || rid.endsWith(":id/" + want);
        } else if ("exact".equals(match)) {
            hit = ignoreCase ? (text.equalsIgnoreCase(target)
                    || desc.equalsIgnoreCase(target))
                    : (text.equals(target) || desc.equals(target));
        } else if ("regex".equals(match)) {
            try {
                java.util.regex.Pattern pat = java.util.regex.Pattern
                        .compile(target, ignoreCase
                                ? java.util.regex.Pattern.CASE_INSENSITIVE
                                : 0);
                hit = pat.matcher(text).find()
                        || pat.matcher(desc).find();
            } catch (Exception e) { hit = false; }
        } else { // contains (default)
            String t = ignoreCase ? target.toLowerCase() : target;
            hit = (ignoreCase ? text.toLowerCase() : text).contains(t)
                    || (ignoreCase ? desc.toLowerCase() : desc)
                            .contains(t);
        }
        if (hit && (!text.isEmpty() || !desc.isEmpty() || !rid.isEmpty()))
            out.add(node);
        for (int i = 0; i < node.getChildCount(); i++)
            collectMatches(node.getChild(i), target, match, ignoreCase, out);
    }

    public String setText(String target, String text) {
        AccessibilityNodeInfo node = (target == null || target.trim().isEmpty())
                ? focusedEditable() : find(target);
        if (node == null) return "Text field not found: " + target;
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
        Bundle args = new Bundle();
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        boolean ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
        if (!ok) { // fallback: clipboard + paste
            putClipboard(text);
            ok = node.performAction(AccessibilityNodeInfo.ACTION_PASTE);
        }
        return ok ? "Text set" : "Set text failed (field may not be editable)";
    }

    public String paste(String text) {
        AccessibilityNodeInfo node = focusedEditable();
        if (node == null) return "No editable field focused to paste into";
        if (text != null && !text.isEmpty()) putClipboard(text);
        boolean ok = node.performAction(AccessibilityNodeInfo.ACTION_PASTE);
        return ok ? "Pasted" : "Paste failed";
    }

    private void putClipboard(String text) {
        ClipboardManager cb = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cb != null) cb.setPrimaryClip(ClipData.newPlainText("MDAuto", text));
    }

    /** All visible text on the active window, one node per line. */
    public String readScreenText() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "";
        StringBuilder sb = new StringBuilder();
        collectText(root, sb);
        return sb.toString().trim();
    }
    private void collectText(AccessibilityNodeInfo node, StringBuilder sb) {
        if (node == null) return;
        CharSequence t = node.getText();
        if (t != null && t.length() > 0) sb.append(t).append('\n');
        CharSequence cd = node.getContentDescription();
        if (cd != null && cd.length() > 0
                && (t == null || !cd.toString().equals(t.toString())))
            sb.append(cd).append('\n');
        for (int i = 0; i < node.getChildCount(); i++)
            collectText(node.getChild(i), sb);
    }

    public String global(String name) {
        int action;
        switch (name == null ? "" : name.trim().toLowerCase()) {
            case "back": action = GLOBAL_ACTION_BACK; break;
            case "home": action = GLOBAL_ACTION_HOME; break;
            case "recents": action = GLOBAL_ACTION_RECENTS; break;
            case "notifications": action = GLOBAL_ACTION_NOTIFICATIONS; break;
            case "quicksettings": action = GLOBAL_ACTION_QUICK_SETTINGS; break;
            case "split": action = GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN; break;
            case "screenshot":
                if (Build.VERSION.SDK_INT < 28)
                    return "Screenshot global action needs Android 9+";
                action = GLOBAL_ACTION_TAKE_SCREENSHOT; break;
            case "lock":
                if (Build.VERSION.SDK_INT < 28)
                    return "Lock global action needs Android 9+";
                action = GLOBAL_ACTION_LOCK_SCREEN; break;
            default: return "Unknown global action: " + name;
        }
        boolean ok = performGlobalAction(action);
        return ok ? "Global action done: " + name
                  : "Global action failed: " + name;
    }
}
