package org.ganimede.launcher.core;

/** The parts of the home screen that Customize places and sizes (Magnets), and its pills. */
public final class Bricks {
    /** The pill (and selection) that stands for the whole screen rather than one brick. */
    public static final String SCREEN = "screen";
    /** dp per arrow press. */
    public static final int STEP = 4;
    /** The icon size slider, in dp, everywhere an icon size is chosen or restored; both are multiples of STEP. */
    public static final int ICON_MIN = 20, ICON_MAX = 80;
    /** {@code value} moved one {@code step} in {@code dir} (+1 or -1) to the next multiple of step, kept within [min, max]. */
    public static int step(int value, int dir, int step, int min, int max) {
        int next = dir > 0 ? (Math.floorDiv(value, step) + 1) * step : (Math.floorDiv(value + step - 1, step) - 1) * step;
        return Math.max(min, Math.min(max, next));
    }

    /** dp: the smallest touch target. */
    public static final int TARGET = 48;
    /** The height of a row or slot whose content is {@code dp} high: never under the smallest touch target. */
    public static int target(int dp) { return Math.max(TARGET, dp); }

    /** dp above and below a line of text in the events' rows and the date line's weather. */
    public static final int TEXT_PAD = 4;

    /**
     * The box (dp) of {@code rows} rows of text, each a line {@code linePx} high between its {@link #TEXT_PAD}s: summed in
     * pixels as the layout rounds them (each padding to whole pixels), then up to dp, so the box never comes out shorter.
     */
    public static int textRowsDp(int rows, int linePx, float density) {
        return (int) Math.ceil(rows * (linePx + 2 * Math.round(TEXT_PAD * density)) / density);
    }

    /**
     * Customize's preview height (px) now at {@code now}: its own {@code want}, less what the controls pinned under it
     * {@code lack} (spec 184: the sheet stays whole on a 360 dp phone at the largest font), back up to {@code want} with
     * the room the page leaves {@code free}.
     */
    public static int previewHeight(int want, int now, int free, int lack) {
        return Math.max(0, Math.min(want, now + free - lack));
    }

    /**
     * {@link #previewHeight}'s free (px): what the part that scrolls under the pinned controls {@code has} less what its
     * {@code rows} {@code needs} with its padding, negative when they lack room (issue 248: the button page's switch stays
     * whole without a scroll); all it has when it has no rows (Customize).
     */
    public static int scrollFree(int has, int needs, int rows) { return rows == 0 ? has : has - needs; }

    /**
     * Customize's preview height (px): a miniature in the {@code screenW} by {@code screenH} phone's shape, 268 dp wide, less
     * where the 96 dp column and the 16 dp margins (144 dp) need the {@code window}'s width (the screen's while it is 0).
     */
    public static int customizeHeight(int window, int screenW, int screenH, float density) {
        int wide = Math.min(Math.round(268 * density), (window > 0 ? window : screenW) - Math.round(144 * density));
        return Math.round((float) Math.max(0, wide) * screenH / screenW);
    }

    /** The width (px) of a miniature {@code height} px tall in the {@code screenW} by {@code screenH} phone's shape. */
    public static int previewWidth(int height, int screenW, int screenH) { return Math.round((float) height * screenW / screenH); }

    /** A preview mark follows its Home part after the miniature's scale; all four dimensions round to pixels. */
    public static int[] previewMark(float left, float top, float width, float height, float scale) {
        return new int[]{Math.round(left * scale), Math.round(top * scale), Math.round(width * scale), Math.round(height * scale)};
    }

    /** A preview tap opens the button settings only outside the wizard (step < 0), unless already on that page. */
    public static boolean openButtonFromPreview(int step, boolean buttonPage) { return !buttonPage && step < 0; }

    /**
     * The wizard's favourites step: the preview height (px) now at {@code now}, giving the list, which has {@code room}
     * px under it, what it lacks of 2/5 of the {@code screen} (issue 188, spec 1).
     */
    public static int favouritesPreview(int want, int now, int room, int screen) { return previewHeight(want, now, room, screen * 2 / 5); }

    /** dp around Customize's miniature, above and below: the preview is the miniature and this, nothing more (CI 47551479081, 47558782031). */
    public static final int PREVIEW_PAD_TOP = 4, PREVIEW_PAD_BOTTOM = 8;

    /**
     * Whether a mark's touch target (l, t, r, b px in the preview, w by h) pokes out of the preview: then the preview's
     * parent hands the touches there to the mark (a TouchDelegate), and the preview keeps its size.
     */
    public static boolean pokesOut(int l, int t, int r, int b, int w, int h) { return l < 0 || t < 0 || r > w || b > h; }

    /** px: the wizard's favourites list is never shorter than the page under its search bar, so the bar can always reach the top (issue 188, spec 2). */
    public static int listLeast(int page, int bar) { return page - bar; }

    /** px the search bar, at {@code barTop} in the page scrolled by {@code scrollY}, moves down to stay at the page's top (issue 188, spec 2). */
    public static int searchShift(int scrollY, int barTop) { return Math.max(0, scrollY - barTop); }

    /** ksize: the setting holding its size; the place is {@link #kx}/{@link #ky}, in dp from the Home area's top start corner. */
    public record Spec(String id, String title, String ksize, int smin, int smax, int sdef, int sstep, String unit) {
        public String kx() { return "m_" + id + "_x"; }
        public String ky() { return "m_" + id + "_y"; }
    }

    /** The clock size the user chose, kept while a style draws the clock smaller (spec 187 point 7, Magnets.restyle). */
    public static final String CLOCK_CHOSEN = "clock_dp_chosen";

    /** The parts, as Magnets.IDS, with the prototype's sizes (issue 184). */
    public static Spec[] of() {
        return new Spec[]{
                new Spec("clock", "Clock", "clock_dp", 40, 160, 72, 4, " dp"),
                new Spec("line", "Date and weather", "line_size", 12, 30, 16, 1, " sp"),
                new Spec("event", "Next events", "event_size", 12, 24, 16, 1, " sp"),
                new Spec("media", "Media player", "media_size", 12, 24, 15, 1, " sp"),
                new Spec("apps", "Apps", IconLook.SIZE_KEY, ICON_MIN, ICON_MAX, IconLook.DEFAULT_SIZE, STEP, " dp"),
                new Spec("alpha", "Alphabet", "alpha_size", 10, 20, 12, 1, " sp")};
    }

    /** The shared defaults and limits of a named part. */
    public static Spec find(String id) {
        for (Spec s : of()) if (s.id().equals(id)) return s;
        throw new IllegalArgumentException("Unknown brick: " + id);
    }

    /** Short tabs use their own labels; the options sheet keeps the full part title. */
    public static String tabTitle(String title) {
        return switch (title) {
            case "Whole screen" -> "Screen";
            case "Date and weather" -> "Weather";
            default -> title;
        };
    }

    /**
     * What Customize's tabs offer, as {id, title}: the screen first, then the bricks, the themes and the folders in the
     * alphabetical order of their names as shown (name maps a title to it) in the rules of the locale.
     */
    public static java.util.List<String[]> pills(java.util.function.Function<String, String> name, java.util.Locale locale) {
        java.util.List<String[]> pills = new java.util.ArrayList<>();
        for (Spec s : of()) pills.add(new String[]{s.id(), s.title()});
        pills.add(new String[]{"look", "Themes"});
        pills.add(new String[]{"folders", "Folders"});
        java.text.Collator collator = java.text.Collator.getInstance(locale);
        pills.sort((a, b) -> collator.compare(name.apply(a[1]), name.apply(b[1])));
        pills.add(0, new String[]{SCREEN, "Whole screen"});
        return pills;
    }

    public static int clampSize(Spec s, int v) { return Math.max(s.smin(), Math.min(s.smax(), v)); }

    private Bricks() {}
}
