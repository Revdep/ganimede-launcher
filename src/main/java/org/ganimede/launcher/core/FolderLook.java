package org.ganimede.launcher.core;

import java.text.BreakIterator;
import java.util.Locale;
import java.util.function.DoubleUnaryOperator;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToDoubleFunction;

/** The resolved background, layout and readable text colour of an open folder. */
public record FolderLook(int color, int columns, int text) {
    public static final String BACKGROUND_KEY = "folder_bg", ALPHA_KEY = "folder_alpha", COLUMNS_KEY = "folder_cols",
            ICON_KEY = "folder_icon", LABEL_KEY = "folder_label", ROWS_KEY = "folder_rows";
    /** A folder's own background in its JSON; every folder's is BACKGROUND_KEY, "folder_" + it, as for each Knob's key. */
    public static final String BG = "bg";
    public static final int DEFAULT_BACKGROUND = 0, DEFAULT_COLUMNS = 1;
    /** The names' size in % of LABEL_SP, as "App name size (%)"; 0 is none. */
    public static final int LABEL_MIN = 60, LABEL_MAX = 150, LABEL_STEP = 5, DEFAULT_LABEL = 100;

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

    /**
     * The "Rows" slider's last step: the rows of {@code rowPx} that fit under {@code fixedPx} between {@link #popupBottom} and
     * {@code margin} below the top, at least 1 (the slider's first row).
     */
    public static int maxRows(int fixedPx, int rowPx, int windowPx, int usablePx, int margin) {
        if (rowPx <= 0 || usablePx <= 0) return 1;
        return Math.max(1, (popupBottom(windowPx, usablePx, margin) - margin - fixedPx) / rowPx);
    }

    /**
     * A folder's "Rows" last step from its card as measured (issue 212): the first rows of {@code rowPx}, in order, that
     * folderHeight shows whole under {@code fixedPx} (all but the apps' rows, its widgets too), at least 1.
     */
    public static int maxRows(int fixedPx, int[] rowPx, int windowPx, int usablePx, int margin) {
        if (usablePx <= 0) return 1;
        int room = popupBottom(windowPx, usablePx, margin) - margin - fixedPx, k = 0;
        while (k < rowPx.length && (room -= rowPx[k]) >= 0) k++;
        return Math.max(1, k);
    }

    /**
     * The px a folder still has for widgets (issue 237): the room of X rows of apps, the tallest card ({@link #popupBottom}
     * less {@code margin}) under {@code fixedPx} (all but its list: title, "Edit pop-up", paddings), less every row of apps
     * and every widget; never negative.
     */
    public static int freeRoom(int windowPx, int usablePx, int margin, int fixedPx, int[] rowPx, int[] widgetPx) {
        long free = popupBottom(windowPx, usablePx, margin) - margin - fixedPx;
        for (int px : rowPx) free -= px;
        for (int px : widgetPx) free -= px;
        return (int) Math.max(0, free);
    }

    /** Whether something {@code height} tall goes, whole, into {@code free}. */
    public static boolean fits(int height, int free) {
        return height <= free;
    }

    /** A folder widget's handle: the height it takes, and whether the finger asked past the room ("No more room here"). */
    public record Handle(int height, boolean full) { }

    /** The handle at {@code requested} dp, on its 4 dp step and at least 48 dp, stopped at {@code limit}: its height plus the free room. */
    public static Handle handle(int requested, int limit) {
        return new Handle(Math.min(limit, Math.max(WidgetPages.HANDLE_MIN_DP, Snap.grid(requested, WidgetPages.HANDLE_STEP_DP))),
                requested > limit);
    }

    /**
     * Whether a folder's apps going from {@code before} to {@code after} still fit (issue 237): only in a folder with widgets,
     * the rows they add ({@code columns} to a row, {@code rowPx} each) must go into its free room; taking apps out always fits.
     */
    public static boolean rowsFit(int before, int after, int columns, int rowPx, int freePx, boolean hasWidgets) {
        int c = Math.max(1, columns), added = (after + c - 1) / c - (before + c - 1) / c;
        return !hasWidgets || added <= 0 || (long) added * rowPx <= freePx;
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
     * A folder's "Rows" last step (issue 212): the rows its {@code apps} fill in {@code columns}, at most the {@code screenMax}
     * that fit the screen (maxRows), at least 1.
     */
    public static int rowsLimit(int apps, int columns, int screenMax) {
        int cols = Math.max(1, columns);
        return Math.max(1, Math.min(screenMax, (apps + cols - 1) / cols));
    }

    /** Saved rows {@code own} after a step that moved {@code limit}: lowered to it, never raised; null (inherits) and 0 (Auto) stay. */
    public static Integer clampRows(Integer own, int limit) {
        if (own == null || own == 0) return own;
        return Math.min(own, limit);
    }

    /**
     * The blank apps of the folders' sheet sample: enough to fill {@code rows} x {@code columns}, no more rows than the
     * {@code screenMax} that fit the screen (maxRows), at least 7.
     */
    public static int sampleApps(int rows, int columns, int screenMax) { return Math.max(7, Math.min(rows, screenMax) * columns); }

    /**
     * Size in dp of the icons in a folder: its own ({@code folder}), else the folders' default ({@code folders}), else the
     * general icon size; null is "not set". A set value lands on the slider's steps; all stay in the slider's range.
     */
    public static int icon(Integer folder, Integer folders, int general) {
        Integer own = folder != null ? folder : folders;
        return IconLook.size(own != null ? own : general);
    }

    /**
     * What the "Customise folder" sheet's column edits (issue 201), in the order of its tiles: the English short name the
     * screen translates, the folder's JSON key (every folder's setting is "folder_" + key) and today's range and step.
     */
    public enum Knob {
        OPACITY("Opacity", "alpha"), COLUMNS("Columns", "cols"), ROWS("Rows", "rows"), LABEL("Labels", "label"), ICON("Icons", "icon");

        public final String title, key;

        Knob(String title, String key) {
            this.title = title;
            this.key = key;
        }

        /** The text of its tile and of the column, in English: rows 0 is Auto, labels 0 None. */
        public String shown(int v) {
            if (v == 0 && this == ROWS) return "Auto";
            if (v == 0 && this == LABEL) return "None";
            return String.valueOf(v);
        }

        /** The column's reset is on for the icons only, while they have a size of their own ({@code ownIcon} not null). */
        public boolean resettable(Integer ownIcon) { return this == ICON && ownIcon != null; }

        /** Whether a change of it moves the Rows' limit, so that saved rows over it come down (issue 212). */
        public boolean lowersRows() { return this == COLUMNS || this == ICON || this == LABEL; }

        /** {@code v} one step in {@code dir} (+1 or -1) within today's range; rows go up to {@code maxRows}, what fits the screen. */
        public int step(int v, int dir, int maxRows) {
            return switch (this) {
                case OPACITY -> Math.max(0, Math.min(100, v + dir));
                case COLUMNS -> Math.max(1, Math.min(5, v + dir));
                case ROWS -> dir > 0 ? Math.max(v, Math.min(maxRows, v + 1)) : Math.max(0, v - 1); // + never lowers rows past the screen's
                case LABEL -> v == 0 ? (dir > 0 ? LABEL_MIN : 0) : v == LABEL_MIN && dir < 0 ? 0
                        : Math.max(LABEL_MIN, Math.min(LABEL_MAX, v + dir * LABEL_STEP));
                case ICON -> Bricks.step(v, dir, Bricks.STEP, Bricks.ICON_MIN, Bricks.ICON_MAX);
            };
        }
    }

    /**
     * {@code tiles} equal tiles split into rows across {@code widthPx}: one row when each gets at least {@code needPx} with
     * {@code gapPx} between them, else as many per row as fit, the rows balanced and the longer first (5 at the largest font:
     * 3 + 2); a strip not laid out yet (width 0) keeps one row.
     */
    public static int[] tileRows(int tiles, int widthPx, int needPx, int gapPx) {
        if (tiles <= 0) return new int[0];
        int perRow = widthPx <= 0 ? tiles : Math.max(1, (widthPx + gapPx) / (needPx + gapPx));
        int[] out = new int[(tiles + perRow - 1) / perRow];
        for (int i = 0; i < out.length; i++) out[i] = tiles / out.length + (i < tiles % out.length ? 1 : 0);
        return out;
    }

    /**
     * The width in px each of the sheet's tiles needs ({@code needPx} of tileRows): the widest of every name ({@code nameWidth})
     * and of every value it may show ({@code valueWidth}, at the smallest size the value shrinks to), rounded up, plus the
     * tile's padding {@code padPx}: a value never wraps a tile's text. The picked tile's "✓ " shrinks its own name (fitText).
     */
    public static int tileNeed(String[] names, String[] values, ToDoubleFunction<String> nameWidth,
            ToDoubleFunction<String> valueWidth, int padPx) {
        double need = 0;
        for (String n : names) need = Math.max(need, nameWidth.applyAsDouble(n));
        for (String v : values) need = Math.max(need, valueWidth.applyAsDouble(v));
        return (int) Math.ceil(need) + padPx;
    }

    /**
     * The size of a one-line text, {@code widthAt(size)} px wide at {@code size} px, that fits {@code roomPx}: {@code sizePx}
     * exactly while it fits or the room is not laid out (0), else from the proportional size down in 1 % steps until it
     * measures within the room, never under {@code minPx}. Measured, not just proportional: Android's text width is not
     * proportional to its size (whole-px glyph advances, a line rounded up), and a fraction over the room wraps the text.
     * In px: above 12 sp Android's large font scales are not linear, so a size in sp would not shrink the text in proportion.
     */
    public static float fitText(float sizePx, float minPx, DoubleUnaryOperator widthAt, float roomPx) {
        double wide = widthAt.applyAsDouble(sizePx);
        if (roomPx <= 0 || wide <= roomPx) return sizePx;
        float size = Math.max(minPx, (float) (sizePx * roomPx / wide));
        while (size > minPx && widthAt.applyAsDouble(size) > roomPx) size = Math.max(minPx, size * .99f);
        return size;
    }

    /**
     * The one size in px of every name of a folder whose cells give a name {@code roomPx} (issue 205): {@code sizePx} while
     * each name's widest word fits, else the size the hardest one needs (fitText), never under 60 % of it; {@code
     * widthAt(text, px)} is the text's width in px. A name still too wide there is one line with an ellipsis (wordsFit).
     */
    public static float nameSize(String[] names, ToDoubleBiFunction<String, Double> widthAt, float sizePx, float roomPx) {
        float size = sizePx;
        for (String n : names)
            size = Math.min(size, fitText(sizePx, 0.6f * sizePx, s -> widestWord(n, w -> widthAt.applyAsDouble(w, s)), roomPx));
        return size;
    }

    /** Whether every word of {@code name} fits {@code roomPx} at {@code sizePx}; a room not laid out (0) decides nothing yet. */
    public static boolean wordsFit(String name, ToDoubleBiFunction<String, Double> widthAt, float sizePx, float roomPx) {
        return roomPx <= 0 || widestWord(name, w -> widthAt.applyAsDouble(w, (double) sizePx)) <= roomPx;
    }

    /**
     * The width of {@code text}'s widest word ({@code width} of a word): the narrowest it can be without breaking one. A word
     * is a segment between line-break opportunities (UAX #14: CJK ideographs, after hyphens, any space), its spaces stripped.
     */
    public static double widestWord(String text, ToDoubleFunction<String> width) {
        BreakIterator lines = BreakIterator.getLineInstance(Locale.ROOT);
        lines.setText(text);
        double widest = 0;
        for (int start = lines.first(), end = lines.next(); end != BreakIterator.DONE; start = end, end = lines.next()) {
            int from = start, to = end; // String.strip() by hand: it is API 33+, minSdk is 26
            while (from < to && Character.isWhitespace(text.charAt(from))) from++;
            while (to > from && Character.isWhitespace(text.charAt(to - 1))) to--;
            widest = Math.max(widest, width.applyAsDouble(text.substring(from, to)));
        }
        return widest;
    }

    /**
     * The px a tile's text gets in a {@code rowPx} row of {@code tiles} equal tiles {@code gapPx} apart, inside its sides
     * {@code padPx}: LinearLayout gives equal weights whole px, the first rounded down, so the narrowest tile's share.
     */
    public static int tileRoom(int rowPx, int tiles, int gapPx, int padPx) {
        return (rowPx - (tiles - 1) * gapPx) / tiles - padPx;
    }

    /** The px inside a cell of a {@code widthPx} card of {@code columns}, the card's sides {@code padPx} and the cell's {@code cellPadPx} each. */
    public static int cellRoom(int widthPx, int columns, int padPx, int cellPadPx) {
        return tileRoom(widthPx - 2 * padPx, columns, 0, 2 * cellPadPx);
    }

    /** Whether the sheet drawn for a {@code drawnPx} wide content is drawn again at {@code widthPx}: laid out (over 0) and changed. */
    public static boolean redraw(int drawnPx, int widthPx) {
        return widthPx > 0 && widthPx != drawnPx;
    }

    /** The icon, at most what a cell of a {@code width} card of {@code columns} leaves inside its paddings (all in px). */
    public static int fitIcon(int icon, int width, int columns, int padding, int cellPadding) {
        return Math.max(0, Math.min(icon, cellRoom(width, columns, padding, cellPadding)));
    }
}
