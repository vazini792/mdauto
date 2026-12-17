#!/usr/bin/env python3
"""v27 clone-grid layout test with a sample registry of 3 clones.

Simulates the height logic of Android LinearLayout.measureHorizontal
for a wrap-content row inside a ScrollView (height mode UNSPECIFIED,
i.e. != EXACTLY), which is exactly the clone screen's chain:
ScrollView -> content -> gridBox -> Ui.grid box -> row -> cells.

AOSP rules modelled (measureHorizontal):
  - matchHeightLocally = heightMode != EXACTLY and lp.height == MATCH_PARENT
  - weighted children: weightedMaxHeight/alternativeMaxHeight count a
    MATCH_PARENT child as only its margins (0 here), others at full height
  - allFillParent = every child lp.height == MATCH_PARENT
  - if not allFillParent and heightMode != EXACTLY:
        maxHeight = alternativeMaxHeight
  - forceUniformHeight then remeasures MATCH_PARENT cells at exactly
    the row height.

v26 Ui.grid: cells MATCH_PARENT height, partial-row spacer height=1px.
v27 Ui.grid: spacer height=MATCH_PARENT.
"""
import pathlib, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
MATCH_PARENT = -1

# Sample registry: the user's situation, 3 registered clones.
SAMPLE_REGISTRY = [
    {"clone": "org.telegram.messenger.clone1",
     "orig": "org.telegram.messenger", "label": "Telegram"},
    {"clone": "com.whatsapp.clone1",
     "orig": "com.whatsapp", "label": "WhatsApp"},
    {"clone": "com.instagram.android.clone1",
     "orig": "com.instagram.android", "label": "Instagram"},
]

# Phone like the screenshot: 1080px wide, density 2.75 -> 392dp.
SCREEN_DP, DENSITY = 392, 2.75
COLS = max(1, (SCREEN_DP - 32) // 88)          # Ui.columnsFor(c, 88)
# Clone cell content: padding 10+10 + icon 56 + label ~18 + net ~16
# = 110dp, raised to the v27 minimum height of 112dp.
CELL_DP = max(112, 10 + 56 + 18 + 16)
CELL_PX = round(CELL_DP * DENSITY)


def row_height_px(n_cells, cols, spacer_height):
    """Measured height of one Ui.grid row (px), AOSP logic above."""
    children = [(MATCH_PARENT, CELL_PX)] * n_cells
    children += [(spacer_height, 1 if spacer_height != MATCH_PARENT
                  else CELL_PX)] * (cols - n_cells)
    alternative_max = 0
    max_height = 0
    all_fill_parent = True
    for lp_height, measured in children:
        match_locally = lp_height == MATCH_PARENT  # heightMode != EXACTLY
        max_height = max(max_height, measured)
        # all grid children are weighted (weight=1)
        alternative_max = max(alternative_max,
                              0 if match_locally else measured)
        all_fill_parent = all_fill_parent and lp_height == MATCH_PARENT
    if not all_fill_parent:  # heightMode != EXACTLY
        max_height = alternative_max
    return max_height  # MATCH_PARENT cells are forced to this height


def grid_height_px(n_clones, spacer_height):
    rows = [min(COLS, n_clones - i) for i in range(0, n_clones, COLS)]
    gap = round(8 * DENSITY)
    return sum(row_height_px(r, COLS, spacer_height) for r in rows) \
        + gap * max(0, len(rows) - 1)


def main():
    print(f"sample registry: {len(SAMPLE_REGISTRY)} clones, "
          f"screen {SCREEN_DP}dp -> {COLS} columns, "
          f"cell {CELL_DP}dp = {CELL_PX}px")
    failures = []
    for n in (1, 3, 4, 5, 8):
        before = grid_height_px(n, spacer_height=1)          # v26
        after = grid_height_px(n, spacer_height=MATCH_PARENT)  # v27
        print(f"  clones={n}: v26 grid height={before}px  "
              f"v27 grid height={after}px")
        # v26: every partial row collapses to 1px (full rows are
        # fine, which is why other grids looked OK); a grid made of
        # a single partial row (n=1,3 here) is fully invisible.
        if n % COLS != 0 and row_height_px(n % COLS, COLS, 1) != 1:
            failures.append(f"n={n}: v26 partial row should collapse")
        if after < CELL_PX:
            failures.append(f"n={n}: v27 grid too short: {after}px")
    # The reported case specifically: 3 clones, one partial row.
    assert grid_height_px(3, 1) == 1, "v26 repro: grid collapses to 1px"
    assert grid_height_px(3, MATCH_PARENT) == CELL_PX

    # Static source assertions for the shipped fix.
    ui = (ROOT / "src/com/mdauto/Ui.java").read_text()
    clone = (ROOT / "src/com/mdauto/AppClone.java").read_text()
    checks = {
        "Ui.grid spacer is MATCH_PARENT height":
            "ViewGroup.LayoutParams.MATCH_PARENT,\n                                    1f)" in ui
            or "MATCH_PARENT,\n                                    1f" in ui,
        "Ui.grid row baselineAligned off":
            "row.setBaselineAligned(false)" in ui,
        "grid added to content before description card":
            clone.index("content.addView(gridBox)")
            < clone.index("content.addView(info)"),
        "per-cell fallback present": "fallbackCloneCell(r)" in clone,
        "cell minimum height 112dp": "cell.setMinimumHeight(dp(112))" in clone,
        "icon decode fallback present": "iconSet" in clone,
        "menu button in cell": 'text("⋮"' in clone,
    }
    for name, ok in checks.items():
        print(f"  [{'OK' if ok else 'FAIL'}] {name}")
        if not ok:
            failures.append(name)
    if failures:
        print("FAILED:", failures)
        return 1
    print("PASS: 3-clone grid 1px (v26) -> "
          f"{CELL_PX}px (v27), all static checks OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
