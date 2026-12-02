package org.ganimede.launcher.core;

/** The parts of the home screen that Settings moves and sizes: their limits, and the arithmetic of the arrows. */
public final class Bricks {
    /** What x counts from: a distance from the screen's start or end edge (mirrored in left-hand use). */
    public static final int START = 1, END = 2;
    /** The pill (and selection) that stands for the whole screen rather than one brick. */
    public static final String SCREEN = "screen";
    /** dp per arrow press. */
    public static final int STEP = 4;
    /** The icon size slider, in dp, everywhere an icon size is chosen or restored; both are multiples of STEP. */
    public static final int ICON_MIN = 20, ICON_MAX = 80;
    /** dp: the smallest touch target. */
    public static final int TARGET = 48;
    /** The height of a row or slot whose content is {@code dp} high: never under the smallest touch target. */
    public static int target(int dp) { return Math.max(TARGET, dp); }
    /** dp: how near a guide line pulls a dragged brick. */
    public static final int REACH = 6;

    /** kx, ky, ksize: the settings holding its x, y and size. grow: which edge its size knob pulls (-1 top, 1 bottom, 0 none). */
    public record Spec(String id, String title, String kx, int edge, String ky, int ymax, String ksize,
                       int smin, int smax, int sdef, int sstep, String unit, int grow,
                       int xdef, int xmin, int xmax) {
        Spec(String id, String title, String kx, int edge, String ky, int ymax,
             String ksize, int smin, int smax, int sdef, int sstep, String unit, int grow) {
            this(id, title, kx, edge, ky, ymax, ksize, smin, smax, sdef, sstep, unit, grow,
                    id.equals("apps") ? Gestures.ALPHABET_ZONE_DP : edge == START ? 40 : 0,
                    id.equals("apps") ? Gestures.ALPHABET_ZONE_DP : edge == END ? -Gestures.ALPHABET_OFFSET_MAX : edge == START ? 4 : -400,
                    edge == END ? Gestures.ALPHABET_OFFSET_MAX : edge == START ? 240 : 400);
        }
    }

    /** The bricks, top to bottom. The home stacks from the bottom, so its bricks grow upward. */
    public static Spec[] of() {
        return new Spec[]{
                new Spec("clock", "Clock", "clock_offset", START, "list_clock_y", 600, "list_clock_size", 40, 160, 100, 5, "%", -1),
                new Spec("line", "Date and weather", "line_offset", START, "list_line_y", 600, "line_size", 12, 30, 18, 1, " sp", 0),
                new Spec("media", "Media player", "media_offset", START, "list_media_y", 600, "media_size", 12, 24, 15, 1, " sp", 0),
                new Spec("event", "Next events", "event_offset", START, "list_event_y", 600, "event_size", 12, 24, 15, 1, " sp", 0),
                new Spec("apps", "Apps", "apps_offset", START, "list_apps_y", 600, "icon_size", ICON_MIN, ICON_MAX, IconLook.DEFAULT_SIZE, STEP, " dp", -1),
                new Spec("alpha", "Alphabet", "alpha_offset", END, "alpha_y", 160, "alpha_size", 12, 24, 16, 1, " sp", 1)};
    }

    /** The shared defaults and limits of a named part. */
    public static Spec find(String id) {
        for (Spec s : of()) if (s.id().equals(id)) return s;
        throw new IllegalArgumentException("Unknown brick: " + id);
    }

    /**
     * What Customize's strip offers, as {id, title}: the screen first, then the bricks, the themes and the folders in the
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

    /** How far one unit of x moves the brick to the right on screen: 1 or -1. */
    public static int right(Spec s, boolean leftHanded) {
        int d = s.edge() == END ? -1 : 1;
        return leftHanded ? -d : d;
    }

    /** The x that counts: an old apps_offset inside the gesture strip is read as the strip's width. */
    public static int effective(Spec s, int stored) {
        return s.id().equals("apps") ? Gestures.effectiveAppsOffsetDp(stored) : s.id().equals("alpha") ? Gestures.alphabetOffsetDp(stored) : stored;
    }

    public static int clampX(Spec s, int v) { return Math.max(s.xmin(), Math.min(s.xmax(), v)); }
    public static int clampY(Spec s, int v) { return Math.max(-s.ymax(), Math.min(s.ymax(), v)); }
    public static int clampSize(Spec s, int v) { return Math.max(s.smin(), Math.min(s.smax(), v)); }

    /**
     * One arrow press from the effective x and y: dx, dy are the screen direction (-1, 0, 1); both 0 is the reset.
     * Returns {x, y}.
     */
    public static int[] arrow(Spec s, int x, int y, int dx, int dy, boolean leftHanded) {
        if (dx == 0 && dy == 0) return new int[]{s.xdef(), 0};
        return new int[]{dx == 0 ? x : clampX(s, x + dx * right(s, leftHanded) * STEP),
                dy == 0 ? y : clampY(s, y + dy * STEP)};
    }

    /**
     * The x that lines a brick up with the left limit of its column (where 0), the screen's centre (1) or the right
     * limit (2). left, width: where it sits now; lo, hi: the lowest and highest left it may take; centre: the screen's
     * middle. All in dp.
     */
    public static int align(Spec s, int left, int width, int lo, int hi, float centre, int where, int x, boolean leftHanded) {
        int to = where == 0 ? lo : where == 2 ? hi : Math.max(lo, Math.min(hi, Math.round(centre - width / 2f)));
        return clampX(s, x + right(s, leftHanded) * (to - left));
    }

    /** The app column fills its row up to the alphabet: moving it sideways moves one edge only. */
    public static boolean stretches(Spec s) { return s.id().equals("apps"); }

    /** The alphabet stays centred on the screen's height: a pull on its knob grows it both ways. */
    public static boolean centred(Spec s) { return s.id().equals("alpha"); }

    /**
     * A drag of the brick in the preview, all in dp. x0, y0: its settings when the drag began; right: {@link #right};
     * lead: the edge that moves (left, or right for a stretching brick in mirrored use), width its width, top and height
     * its place; dx, dy: how far the finger went; linesX, linesY: the guide lines in reach; whole, areaLeft, most: a
     * brick kept whole inside its column may not pass areaLeft or most (the highest left) or its text would wrap.
     * Returns {x, y, guideX, guideY}: a guide is only shown when the brick really sits on it.
     */
    public static int[] drag(Spec s, int x0, int y0, int right, int lead, int width, int top, int height, int dx, int dy,
                             int[] linesX, int[] linesY, boolean whole, int areaLeft, int most) {
        int[] mx = Snap.magnet(lead + Snap.grid(dx, STEP), stretches(s) ? 0 : width, linesX, REACH);
        if (!stretches(s) && whole) mx[0] = Math.max(areaLeft, Math.min(most, mx[0]));
        int[] my = Snap.magnet(top + Snap.grid(dy, STEP), height, linesY, REACH);
        int wantX = x0 + right * (mx[0] - lead), wantY = y0 + my[0] - top;
        int x = clampX(s, wantX), y = clampY(s, wantY);
        return new int[]{x, y, x == wantX ? mx[1] : Snap.NONE, y == wantY ? my[1] : Snap.NONE};
    }

    /** The size after the knob is pulled: h, pull (dp) are the brick's height and how far the knob went outward. */
    public static int size(Spec s, int size0, float h, float pull) {
        if (centred(s)) pull *= 2;
        h = Math.max(1, h);
        int v = Math.round(Math.max(1, size0) * (h + pull) / h);
        return clampSize(s, Snap.grid(v, s.sstep()));
    }

    private Bricks() {}
}
