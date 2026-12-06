package org.ganimede.launcher.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One placement rule for the Ganimede button on the Home and its preview (issue 229): a box among the parts, in dp of the
 * same Home area, on the 4 dp grid, 4 dp from every edge, touching no part. Saved as {@link #X} / {@link #Y}; the
 * pre-229 side ({@code fab_left}, 16 dp from it) and fraction of the free height ({@code fab_y}) are still read.
 */
public final class ButtonPlace {
    public static final String X = "m_fab_x", Y = "m_fab_y";
    /** dp: the old side margin, and the start's margins from the end and bottom edges. */
    private static final int SIDE = 16, START_END = 28, START_BOTTOM = 36;

    private ButtonPlace() {}

    /**
     * Where the Home area lies in the window, in dp: its top and the window's height, and whether x counts from the right
     * (left-hand use, right-to-left languages). Only the pre-229 place needs it: the button lay in the window, unmirrored.
     */
    public record Window(int top, int h, boolean mirrored) {}

    /**
     * The button's box among {@code parts} (settled first, without it: a part that grew on its own moves the button, never
     * the reverse): the saved place, else the old side and fraction where they are seen in the window, else the start; then
     * on the grid, inside the edges and on the nearest free place when it touches a part.
     */
    public static Magnets.Box place(Map<String, ?> prefs, List<Magnets.Box> parts, Magnets.Area a, Window w) {
        int size = ButtonSize.read(prefs);
        int x = prefs.get(X) instanceof Integer i ? i
                : prefs.get("fab_left") instanceof Boolean left ? (left != w.mirrored() ? SIDE : a.w() - size - SIDE)
                : a.w() - size - START_END;
        int y = prefs.get(Y) instanceof Integer i ? i
                : prefs.get("fab_y") instanceof Float f ? Math.round(f * (w.h() - size)) - w.top() : a.h() - size - START_BOTTOM;
        Magnets.Box b = new Magnets.Box(Magnets.BUTTON,
                Magnets.clamp(Magnets.round(x), Magnets.EDGE, Magnets.down(a.w() - Magnets.EDGE - size)),
                Magnets.clamp(Magnets.round(y), Magnets.EDGE, Magnets.down(a.h() - Magnets.EDGE - size)), size, size);
        Magnets.Box free = Magnets.blockers(parts, b).isEmpty() ? b : Magnets.free(parts, b, a);
        return free == null ? b : free;
    }

    /** A step of the button: the settings to write (null removes; empty when refused) and who refused it (a part, the edge). */
    public record Change(Map<String, Object> patch, String stop) {}

    /** One arrow from the drawn box: a 4 dp step, refused where it would touch a part or pass an edge. */
    public static Change nudge(Magnets.Box was, int dx, int dy, List<Magnets.Box> parts, Magnets.Area a) {
        Magnets.Box now = was.at(was.x() + Integer.signum(dx) * Magnets.GRID, was.y() + Integer.signum(dy) * Magnets.GRID);
        String stop = Magnets.refuses(parts, was, now, a);
        return new Change(stop == null ? save(now) : Map.of(), stop);
    }

    /** The settings for a place: in dp, the old side and fraction removed (null removes). */
    public static Map<String, Object> save(Magnets.Box b) {
        Map<String, Object> patch = reset();
        patch.put(X, b.x());
        patch.put(Y, b.y());
        return patch;
    }

    /** The drawn box sized toward {@code want} from its top start corner, as a part's (+, − and the dot). */
    public static Change resize(Magnets.Box was, int want, List<Magnets.Box> parts, Magnets.Area a) {
        Magnets.Sized s = Magnets.size(parts, was, was.w(), want, ButtonSize.MIN, ButtonSize.MAX, ButtonSize.STEP,
                v -> new int[]{v, v}, a);
        return new Change(s.size() == was.w() ? Map.of() : Map.of(ButtonSize.KEY, s.size()), s.stop());
    }

    /** The touch target: a square of at least 48 dp around the button's centre, kept inside the area. */
    public static Magnets.Box target(Magnets.Box b, Magnets.Area a) {
        int side = Bricks.target(b.w());
        return new Magnets.Box(b.id(), Magnets.clamp(b.x() + (b.w() - side) / 2, 0, a.w() - side),
                Magnets.clamp(b.y() + (b.h() - side) / 2, 0, a.h() - side), side, side);
    }

    /** A 48 screen-dp handle, kept whole inside the preview; coordinates are virtual Home dp. */
    public static float[] handle(float cx, float cy, float widthDp, float heightDp, float scale) {
        float side = Bricks.TARGET / scale, half = side / 2;
        float x = Math.max(0, Math.min(widthDp - side, cx - half));
        float y = Math.max(0, Math.min(heightDp - side, cy - half));
        return new float[]{x, y, x + side, y + side};
    }

    /** Back to the start: every place key removed. */
    public static Map<String, Object> reset() {
        Map<String, Object> patch = new HashMap<>();
        for (String k : new String[]{X, Y, "fab_left", "fab_y"}) patch.put(k, null);
        return patch;
    }
}
