package org.ganimede.launcher.core;

/** How tall a favourite's row is: the home and the Settings preview both ask here, so they cannot differ. */
public final class FavouriteRow {
    /** dp the icon's cell has beyond the icon itself. */
    public static final int CELL_EXTRA_DP = 2, ICON_INSET_DP = 2, LABEL_GAP_DP = 14;

    /** Start offsets of the visible icon and name within a horizontal favourites row. */
    public static int iconStartDp() { return ICON_INSET_DP; }
    public static int labelStartDp(int iconDp) { return iconDp + ICON_INSET_DP + Badge.OVERHANG_DP + LABEL_GAP_DP; }

    /** The row's top padding in dp: the spacing, less the badge's room above the icon, which the icon box already holds. */
    public static int topPaddingDp(int gapDp) {
        return Math.max(0, gapDp - Badge.OVERHANG_DP);
    }

    /** The row's height in dp: the padding, and the icon's box (its cell and the badge's room above). The home sets it as the minimum, taller if its names are; the 48 dp touch target is not its height. */
    public static int rowHeightDp(int iconDp, int gapDp) {
        return topPaddingDp(gapDp) + Badge.OVERHANG_DP + iconDp + CELL_EXTRA_DP + gapDp;
    }

    private FavouriteRow() {}
}
