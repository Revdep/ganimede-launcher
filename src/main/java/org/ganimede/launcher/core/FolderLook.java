package org.ganimede.launcher.core;

/** The resolved background, layout and readable text colour of an open folder. */
public record FolderLook(int color, int columns, int text) {
    public static final String BACKGROUND_KEY = "folder_bg", ALPHA_KEY = "folder_alpha", COLUMNS_KEY = "folder_cols",
            ICON_KEY = "folder_icon";
    public static final int DEFAULT_BACKGROUND = 0, DEFAULT_COLUMNS = 1;

    /** Room in dp around the icon in a grid cell: 72 dp for a 40 dp icon. */
    private static final int CELL_ROOM = 32;

    public static int defaultAlpha(boolean lightText) { return lightText ? 94 : 96; }

    public static FolderLook resolve(Integer bg, Integer alpha, Integer cols,
            int defaultBg, int defaultAlpha, int defaultCols, boolean lightText) {
        int background = bg == null ? defaultBg : bg;
        if (background == 0) background = lightText ? 0xFF201A33 : 0xFFFFF8F0;
        int opacity = Math.max(0, Math.min(100, alpha == null ? defaultAlpha : alpha));
        int columns = Math.max(1, Math.min(5, cols == null ? defaultCols : cols));
        return new FolderLook(Colors.alpha(background, Math.round(opacity * 2.55f)), columns, Colors.on(background));
    }

    /** Width in px of a pop-up of {@code columns} cells of {@code cell} px with {@code padding} px each side, at least {@code minWidth}, at most {@code screenMax}. */
    public static int popupWidth(int columns, int cell, int padding, int minWidth, int screenMax) {
        return Math.max(0, Math.min(Math.max(columns * cell + 2 * padding, minWidth), screenMax));
    }

    /**
     * Size in dp of the icons in a folder: its own ({@code folder}), else the folders' default ({@code folders}), else the
     * general icon size; null is "not set". A set value lands on the slider's steps; all stay in the slider's range.
     */
    public static int icon(Integer folder, Integer folders, int general) {
        Integer own = folder != null ? folder : folders;
        int size = own == null ? general : Snap.grid(own, Bricks.STEP);
        return Math.max(Bricks.ICON_MIN, Math.min(Bricks.ICON_MAX, size));
    }

    /** Width in dp of a grid cell for an {@code icon} dp icon. */
    public static int cell(int icon) { return icon + CELL_ROOM; }

    /** The icon, at most what a cell of a {@code width} card of {@code columns} leaves inside its paddings (all in px). */
    public static int fitIcon(int icon, int width, int columns, int padding, int cellPadding) {
        return Math.max(0, Math.min(icon, (width - 2 * padding) / columns - 2 * cellPadding));
    }
}
