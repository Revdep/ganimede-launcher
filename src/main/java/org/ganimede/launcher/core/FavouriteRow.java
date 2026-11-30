package org.ganimede.launcher.core;

/** How tall a favourite's row is: the home and the Settings preview both ask here, so they cannot differ. */
public final class FavouriteRow {
    /** dp the icon's cell has beyond the icon itself. */
    public static final int CELL_EXTRA_DP = 2;

    /** The row's height in dp: the icon's cell and the chosen spacing above and below. The row is at least this tall, taller if its names are; the 48 dp touch target is not its height. */
    public static int rowHeightDp(int iconDp, int gapDp) {
        return iconDp + CELL_EXTRA_DP + 2 * gapDp;
    }

    private FavouriteRow() {}
}
