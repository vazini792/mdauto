package com.termux.view;

/**
 * Stub for terminal-view's generated R class.
 *
 * The host APK (MacroDroid renamed to com.termux) does not contain
 * terminal-view's resources (strings copy_text/paste_text/text_selection_more,
 * drawables text_select_handle_{left,right}_material), and their aapt-assigned
 * IDs in a rebuilt host cannot be known at dex-build time. So the fields are
 * aliased to equivalent android.R system resources, which exist in every APK:
 *   copy_text  -> android.R.string.copy   ("Copy")
 *   paste_text -> android.R.string.paste  ("Paste")
 *   text_selection_more -> android.R.string.ok (no public "More" string)
 * These are compile-time constants, so javac inlines them into
 * TextSelectionCursorController/TextSelectionHandleView; this R class itself
 * is excluded from the dex. If the coordinator later merges terminal-view
 * resources into the host and wants the real handles/labels, rebuild this
 * dex against the real generated R.
 */
public final class R {
    private R() {}
    public static final class string {
        public static final int copy_text = android.R.string.copy;
        public static final int paste_text = android.R.string.paste;
        // No public android.R.string for "More…"; ok ("OK") is a valid system
        // string id so Menu.add() will not throw NotFoundException. The
        // "More" item only opens the extended selection menu.
        public static final int text_selection_more = android.R.string.ok;
    }
    public static final class drawable {
        // System drawable that always resolves; replaces the blue teardrop
        // selection handles with a generic system icon.
        public static final int text_select_handle_left_material = android.R.drawable.ic_menu_more;
        public static final int text_select_handle_right_material = android.R.drawable.ic_menu_more;
    }
}
