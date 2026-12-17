package com.mdauto;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shared responsive-UI primitives (v13).
 *
 * Root cause fixed here: the platform Button style carries
 * minWidth=88dp / minHeight=48dp. Every helper that created a Button
 * without resetting those minimums made rows of 4-5 buttons need
 * 376-480dp inside cards that are only 256-347dp wide on phones, so
 * the last buttons (Delete/Remove) collapsed to invisibility.
 * All button helpers now delegate to {@link #fixButton(Button)} and
 * multi-button rows go through {@link ButtonBar}/{@link #actionRow},
 * which wrap into weighted rows of at most 3 buttons on phones
 * (<400dp) and 4 on wider screens, so every button stays visible
 * and tappable (>=48dp tall) at 320dp.
 *
 * v13.2 card/grid system: {@link #grid} lays cards out with an 8dp
 * gap on both axes, equal weighted column widths, equal row heights
 * and (for tile grids) a single leftover card spanning the full row
 * instead of leaving an empty half-row. Dashboard tiles previously
 * had 0dp vertical gaps (rows touched, rounded corners overlapped),
 * start-aligned content squeezed to one edge, and an odd last tile
 * at half width.
 */
public final class Ui {
    private Ui() {}

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static int screenWidthDp(Context c) {
        return Math.round(c.getResources().getDisplayMetrics().widthPixels
                / c.getResources().getDisplayMetrics().density);
    }

    public static int screenHeightDp(Context c) {
        return Math.round(c.getResources().getDisplayMetrics().heightPixels
                / c.getResources().getDisplayMetrics().density);
    }

    /** Reset platform minimums so a button can shrink to its label. */
    public static Button fixButton(Button b) {
        if (b == null) return null;
        Context c = b.getContext();
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(c, 48));
        b.setMinimumHeight(dp(c, 48));
        b.setAllCaps(false);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setIncludeFontPadding(false);
        if (b.getPaddingLeft() == 0 && b.getPaddingRight() == 0)
            b.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        return b;
    }

    /** Square 48x48dp touch target for glyph/icon buttons. */
    public static Button iconButton(Button b) {
        fixButton(b);
        b.setPadding(0, 0, 0, 0);
        b.setGravity(Gravity.CENTER);
        return b;
    }

    public static <T extends TextView> T ellipsize(T v, int lines) {
        if (v != null) {
            v.setMaxLines(Math.max(1, lines));
            v.setEllipsize(TextUtils.TruncateAt.END);
            if (lines == 1) v.setSingleLine(true);
        }
        return v;
    }

    /** Weighted (0dp + weight 1) ellipsized label for horizontal rows. */
    public static LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    /** Centre a label inside its card: full-width, centred text,
     *  font padding kept so tall Persian glyphs are not clipped. */
    public static <T extends TextView> T centered(T v) {
        if (v != null) {
            v.setGravity(Gravity.CENTER);
            v.setIncludeFontPadding(true);
            v.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return v;
    }

    /** Standard 8dp card gap used by every grid in the app. */
    public static final int CARD_GAP_DP = 8;

    /**
     * Card grid: equal weighted columns, 8dp gaps both axes, equal
     * height within a row, RTL-safe (marginEnd gaps, no edge inset
     * so grid edges align with full-width cards above/below).
     *
     * @param spanSingleLast tile grids: a lone card in the last row
     *        spans the full width (battery/settings tile). Icon and
     *        wallpaper grids pass false and get a spacer instead, so
     *        cell widths stay identical to full rows.
     */
    public static LinearLayout grid(Context c,
                                    List<? extends View> cells,
                                    int cols, boolean spanSingleLast) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        applyRtl(box);
        int columns = Math.max(1, cols);
        int gap = dp(c, CARD_GAP_DP);
        for (int i = 0; i < cells.size(); i += columns) {
            int end = Math.min(i + columns, cells.size());
            int inRow = end - i;
            boolean lastRow = end >= cells.size();
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            // Card cells are not baseline-aligned text; baseline
            // measurement/alignment only distorts cell heights.
            row.setBaselineAligned(false);
            applyRtl(row);
            if (spanSingleLast && inRow == 1 && columns > 1) {
                row.addView(cells.get(i), new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            } else {
                for (int j = i; j < end; j++) {
                    LinearLayout.LayoutParams lp =
                            new LinearLayout.LayoutParams(0,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    1f);
                    if (j - i < columns - 1) lp.setMarginEnd(gap);
                    row.addView(cells.get(j), lp);
                }
                // Spacer-complete partial row keeps cell widths
                // identical to full rows instead of stretching.
                // v27 root-cause fix: the spacer height MUST be
                // MATCH_PARENT like the cells. With a 1px spacer,
                // LinearLayout.measureHorizontal sees
                // allFillParent=false in a wrap-content (ScrollView:
                // UNSPECIFIED-height) row, replaces the row height
                // with alternativeMaxHeight -- which counts
                // MATCH_PARENT cells as 0 and only the 1px spacer --
                // and forceUniformHeight then remeasures every cell
                // at exactly 1px. A grid whose only row is partial
                // (e.g. 3 clones in 4 columns) rendered completely
                // invisible; full rows were unaffected.
                for (int j = inRow; j < columns; j++) {
                    LinearLayout.LayoutParams lp =
                            new LinearLayout.LayoutParams(0,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    1f);
                    if (j < columns - 1) lp.setMarginEnd(gap);
                    row.addView(new View(c), lp);
                }
            }
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (!lastRow) rowLp.bottomMargin = gap;
            box.addView(row, rowLp);
        }
        return box;
    }

    /** Buttons per wrapped row: 3 on phones, 4 at >=400dp. */
    public static int buttonsPerRow(Context c) {
        return screenWidthDp(c) < 400 ? 3 : 4;
    }

    /** Columns that fit at the given minimum cell width (dp),
     *  inside the standard 16dp content padding on each side.
     *  (Using the raw screen width made 360dp icon cells 59dp
     *  wide instead of the intended >=72dp.) */
    public static int columnsFor(Context c, int minCellDp) {
        int w = Math.max(0, screenWidthDp(c) - 32);
        int cols = Math.max(1, w / Math.max(1, minCellDp));
        return Math.min(cols, 8);
    }

    public static int columnsFor(Context c, int minCellDp,
                                 int minCols, int maxCols) {
        return Math.max(minCols,
                Math.min(maxCols, columnsFor(c, minCellDp)));
    }

    /** Dashboard columns: 2 on phones, 3-4 on >=600dp, honouring the
     *  user setting only while tiles stay >=120dp wide. */
    public static int dashboardColumns(Context c, int userCols) {
        int w = screenWidthDp(c);
        int byWidth = w < 600 ? 2 : (w < 840 ? 3 : 4);
        int maxFit = Math.max(2, w / 120);
        int cols = userCols > 0 ? Math.min(userCols, byWidth) : byWidth;
        return Math.max(2, Math.min(cols, maxFit));
    }

    /** Dialog/list body height: desired dp, capped at a fraction of
     *  the window height so small/landscape screens never overflow. */
    public static int cappedHeight(Context c, int desiredDp,
                                   float fraction) {
        int cap = Math.round(screenHeightDp(c) * fraction);
        return dp(c, Math.max(120, Math.min(desiredDp, cap)));
    }

    /** Scene/dialog width: 92% of screen, at most maxDp. */
    public static int cappedWidth(Context c, int maxDp) {
        int w = Math.round(screenWidthDp(c) * 0.92f);
        return dp(c, Math.min(maxDp, w));
    }

    public static boolean isRtl(Context c) {
        String lang = Locale.getDefault().getLanguage();
        try {
            lang = c.getResources().getConfiguration().locale.getLanguage();
        } catch (Exception ignored) {}
        return "fa".equals(lang) || "ar".equals(lang)
                || "ur".equals(lang) || "he".equals(lang)
                || "iw".equals(lang);
    }

    public static <T extends View> T applyRtl(T v) {
        if (v != null && isRtl(v.getContext()))
            v.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return v;
    }

    /** Wrapped, weighted button rows. Every button gets an equal
     *  share of its row (0dp + weight 1, 48dp tall, 3dp gaps), so
     *  Delete/Remove can never be squeezed out at 320dp. */
    public static LinearLayout actionRow(Context c, Button... buttons) {
        ButtonBar bar = new ButtonBar(c);
        for (Button b : buttons) if (b != null) bar.addView(b);
        return bar;
    }

    /**
     * Drop-in replacement for a horizontal LinearLayout that only
     * holds buttons: children are collected and re-laid-out into
     * wrapped weighted rows (see {@link #buttonsPerRow}). Non-button
     * children keep their place as full-width segments. Callers may
     * add buttons conditionally and in any order; each add rebuilds.
     */
    public static class ButtonBar extends LinearLayout {
        private final List<View> items = new ArrayList<>();
        private final int perRowOverride;

        public ButtonBar(Context c) { this(c, 0); }

        /** perRow > 0 forces that many buttons per wrapped row. */
        public ButtonBar(Context c, int perRow) {
            super(c);
            this.perRowOverride = perRow;
            setOrientation(VERTICAL);
            applyRtl(this);
        }

        @Override public void setOrientation(int orientation) {
            super.setOrientation(VERTICAL);
        }

        @Override public void addView(View child) {
            addView(child, -1, child.getLayoutParams());
        }

        @Override public void addView(View child, int index) {
            addView(child, index, child.getLayoutParams());
        }

        @Override public void addView(View child, int index,
                                      ViewGroup.LayoutParams params) {
            if (child == null) return;
            if (items.contains(child)) { rebuild(); return; }
            if (child.getParent() instanceof ViewGroup)
                ((ViewGroup) child.getParent()).removeView(child);
            if (index < 0 || index >= items.size()) items.add(child);
            else items.add(index, child);
            rebuild();
        }

        @Override public void removeAllViews() {
            detachItems();
            items.clear();
            super.removeAllViews();
        }

        @Override public void removeView(View view) {
            items.remove(view);
            if (view != null && view.getParent() instanceof ViewGroup)
                ((ViewGroup) view.getParent()).removeView(view);
            rebuild();
        }

        // Rows created by rebuild() own the items; removing the rows
        // alone leaves each item parented to its old row, so the next
        // rebuild crashes re-adding it. Detach every item first.
        private void detachItems() {
            for (View v : items)
                if (v.getParent() instanceof ViewGroup)
                    ((ViewGroup) v.getParent()).removeView(v);
        }

        private void rebuild() {
            detachItems();
            super.removeAllViews();
            Context c = getContext();
            int perRow = perRowOverride > 0 ? perRowOverride
                    : buttonsPerRow(c);
            List<View> group = new ArrayList<>();
            for (View v : items) {
                if (v instanceof Button
                        || (v instanceof TextView && v.isClickable())) {
                    group.add(v);
                } else {
                    flush(group, perRow);
                    group = new ArrayList<>();
                    ViewGroup.LayoutParams lp = v.getLayoutParams();
                    if (lp == null)
                        lp = new LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT);
                    super.addView(v, -1, lp);
                }
            }
            flush(group, perRow);
        }

        private void flush(List<View> group, int perRow) {
            Context c = getContext();
            for (int i = 0; i < group.size(); i += perRow) {
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(HORIZONTAL);
                applyRtl(row);
                int end = Math.min(i + perRow, group.size());
                // Positions in this row including spacers; 8dp gaps
                // between buttons, no edge inset (aligns with cards).
                int positions = group.size() > perRow ? perRow
                        : end - i;
                for (int j = i; j < end; j++) {
                    View b = group.get(j);
                    if (b instanceof Button) fixButton((Button) b);
                    LayoutParams lp = new LayoutParams(0, dp(c, 48), 1f);
                    lp.setMargins(0, dp(c, 4), 0, dp(c, 4));
                    if (j - i < positions - 1)
                        lp.setMarginEnd(dp(c, CARD_GAP_DP));
                    row.addView(b, lp);
                }
                // Spacer-complete short last row keeps button widths
                // identical to full rows instead of stretching.
                for (int j = end - i; j < perRow && group.size() > perRow; j++) {
                    LayoutParams lp = new LayoutParams(0, dp(c, 48), 1f);
                    lp.setMargins(0, dp(c, 4), 0, dp(c, 4));
                    if (j < positions - 1)
                        lp.setMarginEnd(dp(c, CARD_GAP_DP));
                    row.addView(new View(c), lp);
                }
                super.addView(row, -1, new LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        }
    }

    /**
     * Wrapping container for fixed-size cells (swatches, dots, icon
     * cells): children flow onto as many rows as the width needs.
     * Children keep their own layout params (fixed dp sizes).
     */
    public static class Flow extends LinearLayout {
        private final List<View> items = new ArrayList<>();
        private final int cellDp;

        public Flow(Context c, int cellDp) {
            super(c);
            this.cellDp = Math.max(1, cellDp);
            setOrientation(VERTICAL);
            applyRtl(this);
        }

        @Override public void setOrientation(int orientation) {
            super.setOrientation(VERTICAL);
        }

        @Override public void addView(View child) {
            addView(child, -1, child.getLayoutParams());
        }

        @Override public void addView(View child, int index) {
            addView(child, index, child.getLayoutParams());
        }

        @Override public void addView(View child, int index,
                                      ViewGroup.LayoutParams params) {
            if (child == null) return;
            if (items.contains(child)) { rebuild(); return; }
            if (child.getParent() instanceof ViewGroup)
                ((ViewGroup) child.getParent()).removeView(child);
            if (params != null) child.setLayoutParams(params);
            if (index < 0 || index >= items.size()) items.add(child);
            else items.add(index, child);
            rebuild();
        }

        @Override public void removeAllViews() {
            detachItems();
            items.clear();
            super.removeAllViews();
        }

        @Override public void removeView(View view) {
            items.remove(view);
            if (view != null && view.getParent() instanceof ViewGroup)
                ((ViewGroup) view.getParent()).removeView(view);
            rebuild();
        }

        private void detachItems() {
            for (View v : items)
                if (v.getParent() instanceof ViewGroup)
                    ((ViewGroup) v.getParent()).removeView(v);
        }

        private void rebuild() {
            detachItems();
            super.removeAllViews();
            Context c = getContext();
            int perRow = Math.max(1, columnsFor(c, cellDp));
            for (int i = 0; i < items.size(); i += perRow) {
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(HORIZONTAL);
                applyRtl(row);
                for (int j = i; j < Math.min(i + perRow, items.size()); j++) {
                    View v = items.get(j);
                    ViewGroup.LayoutParams lp = v.getLayoutParams();
                    if (lp == null)
                        lp = new LayoutParams(dp(c, cellDp),
                                ViewGroup.LayoutParams.WRAP_CONTENT);
                    row.addView(v, lp);
                }
                LayoutParams rowLp = new LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i + perRow < items.size())
                    rowLp.bottomMargin = dp(c, CARD_GAP_DP);
                super.addView(row, -1, rowLp);
            }
        }
    }
}
