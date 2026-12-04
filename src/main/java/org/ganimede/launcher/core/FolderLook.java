package org.ganimede.launcher.core;

/** The resolved background, layout and readable text colour of an open folder. */
public record FolderLook(int color, int columns, int text) {
    public static final String BACKGROUND_KEY = "folder_bg", ALPHA_KEY = "folder_alpha", COLUMNS_KEY = "folder_cols",
            ICON_KEY = "folder_icon", LABEL_KEY = "folder_label", ROWS_KEY = "folder_rows";
    public static final int DEFAULT_BACKGROUND = 0, DEFAULT_COLUMNS = 1;
    /** The names' size in % of LABEL_SP, as "App name size (%)"; 0 is none. Rows before the scroll; 0 is today's half height. */
    public static final int LABEL_MIN = 60, LABEL_MAX = 150, LABEL_STEP = 5, DEFAULT_LABEL = 100, ROWS_MAX = 10;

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

    /** Width in px of a pop-up at full width: 80 % of the screen (173). */
    public static int cardWidth(int screenPx) { return Math.round(0.8f * screenPx); }

    /** A folder's cells in a row: all its {@code apps} when they fit in one row of {@code columns}, else the columns. */
    public static int cellsPerRow(int columns, int apps) { return apps >= 1 && apps < columns ? apps : columns; }

    /** Width in px of a folder's pop-up: the 80 % card, narrowed to its cells (paddings kept) when all apps fit in one row. */
    public static int cardWidth(int screenPx, int columns, int apps, int paddingPx) {
        int wide = cardWidth(screenPx);
        if (wide == 0) return 0;
        return (wide - 2 * paddingPx) * cellsPerRow(columns, apps) / columns + 2 * paddingPx;
    }

    /**
     * Height in px of a pop-up whose content is {@code content} px tall in {@code usable} px between the bars: at most half of
     * it, 60 % for the Ganimede button's (not a folder for the user).
     */
    public static int popupHeight(int content, int usable, boolean button) {
        return Math.max(0, Math.min(content, Math.round((button ? 0.6f : 0.5f) * usable)));
    }

    /**
     * How far in px a pop-up sits below the centre of the usable height: a tenth of the screen, less if the card would then
     * come closer than {@code margin} to the bottom; 0 when the screen or the usable height is not laid out yet.
     */
    public static int popupDrop(int screenPx, int usablePx, int cardPx, int margin) {
        if (screenPx <= 0 || usablePx <= 0) return 0;
        return Math.min(Math.round(screenPx / 10f), Math.max(0, (usablePx - cardPx) / 2 - margin));
    }

    /**
     * The line in px below the top of the usable room where every folder's card ends: the bottom of a card at the 50 % cap,
     * centred then {@link #popupDrop} lower (issue 192).
     */
    public static int popupBottom(int windowPx, int usablePx, int margin) {
        int cap = popupHeight(usablePx, usablePx, false);
        return (usablePx - cap) / 2 + popupDrop(windowPx, usablePx, cap, margin) + cap;
    }

    /**
     * The card's {top, bottom} margins in its window, laid out with Gravity.TOP: a folder's ends on {@link #popupBottom}, a
     * taller one stopping at {@code margin} from the top; the button's pop-up is centred. They sum to 2 * margin, so the room
     * the card is measured in does not change.
     */
    public static int[] popupMargins(int windowPx, int usablePx, int cardPx, int margin, boolean button) {
        int centred = (usablePx - cardPx) / 2;
        int top = button ? centred : Math.max(Math.min(margin, centred), popupBottom(windowPx, usablePx, margin) - cardPx);
        return new int[]{top, 2 * margin - top};
    }

    /**
     * Height in px of a folder's card: {@code fixedPx} (all but the apps' rows) and its first {@code maxRows} rows of apps
     * ({@code rowPx}, in order), at most up to {@code margin} below the top over {@link #popupBottom}; maxRows 0 is
     * {@link #popupHeight}'s half of the usable room.
     */
    public static int folderHeight(int fixedPx, int[] rowPx, int maxRows, int windowPx, int usablePx, int margin) {
        int all = fixedPx, shown = fixedPx;
        for (int i = 0; i < rowPx.length; i++) {
            all += rowPx[i];
            if (i < maxRows) shown += rowPx[i];
        }
        if (maxRows <= 0) return popupHeight(all, usablePx, false);
        if (usablePx <= 0) return 0;
        return Math.max(0, Math.min(shown, popupBottom(windowPx, usablePx, margin) - margin));
    }

    /** A folder's names in % of LABEL_SP: its own, else the folders' default, else 100; on the slider's steps, 0 = none. */
    public static int labelScale(Integer folder, Integer folders) {
        Integer own = folder != null ? folder : folders;
        int percent = own != null ? own : DEFAULT_LABEL;
        if (2 * percent < LABEL_MIN) return 0; // nearer to none than to the smallest size
        return Math.max(LABEL_MIN, Math.min(LABEL_MAX, Snap.grid(percent, LABEL_STEP)));
    }

    /** A folder's rows of apps before the scroll: its own, else the folders' default; 0 (also for none) is the half height. */
    public static int rows(Integer folder, Integer folders) {
        Integer own = folder != null ? folder : folders;
        return own == null ? 0 : Math.max(0, own);
    }

    /**
     * Size in dp of the icons in a folder: its own ({@code folder}), else the folders' default ({@code folders}), else the
     * general icon size; null is "not set". A set value lands on the slider's steps; all stay in the slider's range.
     */
    public static int icon(Integer folder, Integer folders, int general) {
        Integer own = folder != null ? folder : folders;
        return IconLook.size(own != null ? own : general);
    }

    /** The icon, at most what a cell of a {@code width} card of {@code columns} leaves inside its paddings (all in px). */
    public static int fitIcon(int icon, int width, int columns, int padding, int cellPadding) {
        return Math.max(0, Math.min(icon, (width - 2 * padding) / columns - 2 * cellPadding));
    }
}
