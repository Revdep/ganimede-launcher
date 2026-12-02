package org.ganimede.launcher.core;

/** The resolved background, layout and readable text colour of an open folder. */
public record FolderLook(int color, int columns, int text) {
    public static final String BACKGROUND_KEY = "folder_bg", ALPHA_KEY = "folder_alpha", COLUMNS_KEY = "folder_cols",
            ICON_KEY = "folder_icon";
    public static final int DEFAULT_BACKGROUND = 0, DEFAULT_COLUMNS = 1;

    /** Room in dp around the icon in a grid cell: 72 dp for a 40 dp icon. */
    private static final int CELL_ROOM = 32;
    /** Size in sp of an app name in a one-column row: a folder's and a drawer's. */
    public static final int LABEL_SP = 19;

    /** Explicit backgrounds after Automatic: white, AMOLED, the former dark automatic, then the theme colours. */
    public static int[] palette(int[] accents) {
        int[] out = new int[accents.length + 3];
        out[0] = 0xFFFFFFFF;
        out[1] = 0xFF000000;
        out[2] = 0xFF201A33;
        System.arraycopy(accents, 0, out, 3, accents.length);
        return out;
    }

    public static int defaultAlpha(boolean lightText) { return lightText ? 94 : 96; }

    /** Automatic: no colour has alpha 0, and an old "follow system" value 1 reads the same. */
    public static boolean automatic(int background) { return (background >>> 24) == 0; }

    public static FolderLook resolve(Integer bg, Integer alpha, Integer cols,
            int defaultBg, int defaultAlpha, int defaultCols, boolean systemDark) {
        int background = bg == null ? defaultBg : bg;
        if (automatic(background)) background = systemDark ? 0xFF000000 : 0xFFFFFFFF;
        int opacity = Math.max(0, Math.min(100, alpha == null ? defaultAlpha : alpha));
        int columns = Math.max(1, Math.min(5, cols == null ? defaultCols : cols));
        return new FolderLook(Colors.alpha(background, Math.round(opacity * 2.55f)), columns, Colors.on(background));
    }

    /** Width in px of every pop-up: 80 % of the screen, whatever it holds. */
    public static int cardWidth(int screenPx) { return Math.round(0.8f * screenPx); }

    /** Height in px of a pop-up whose content is {@code content} px tall in {@code usable} px between the bars: at most 60 % of it. */
    public static int popupHeight(int content, int usable) { return Math.max(0, Math.min(content, Math.round(0.6f * usable))); }

    /**
     * Size in dp of the icons in a folder: its own ({@code folder}), else the folders' default ({@code folders}), else the
     * general icon size; null is "not set". A set value lands on the slider's steps; all stay in the slider's range.
     */
    public static int icon(Integer folder, Integer folders, int general) {
        Integer own = folder != null ? folder : folders;
        return IconLook.size(own != null ? own : general);
    }

    /** Width in dp of a grid cell for an {@code icon} dp icon. */
    public static int cell(int icon) { return icon + CELL_ROOM; }

    /** The icon, at most what a cell of a {@code width} card of {@code columns} leaves inside its paddings (all in px). */
    public static int fitIcon(int icon, int width, int columns, int padding, int cellPadding) {
        return Math.max(0, Math.min(icon, (width - 2 * padding) / columns - 2 * cellPadding));
    }
}
