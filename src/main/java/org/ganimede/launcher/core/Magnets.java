package org.ganimede.launcher.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntFunction;

/**
 * "Magneti" (issue 184): the parts of the Home as solid boxes at absolute places, all in dp from the top start corner of
 * the Home area. A dragged part clings to its neighbours' edges, sits 8 dp beside them or on a centre of the screen; one
 * dropped on another lands on the nearest free spot; nothing else ever moves. A change is taken when it makes no new
 * contact and no existing contact bigger, so the editor never locks (design/anteprima-magneti.html).
 */
public final class Magnets {
    public static final int GRID = 4, REACH = 6, BESIDE = 8, CONTACT = 4, NEAR = 24, EDGE = 4;
    /** The alphabet's column at the end edge: the favourites and the player keep out of it. */
    public static final int BAND = Gestures.ALPHABET_ZONE_DP;
    /** dp kept free under the favourites at the start, for the Home's long-press. */
    public static final int FREE_BELOW = 87;
    /** The start's distance from the start and top edges (spec 187 point 4). */
    public static final int START_X = 16;
    /** What a guide or a blocker is when it is not a part. */
    public static final String CENTRE = "centre", BORDER = "edge";
    /** The parts, top to bottom as they start. */
    public static final List<String> IDS = List.of("clock", "line", "event", "media", "apps", "alpha");
    /** The Ganimede button's box (issue 229): a wall, never moved by the parts; it keeps off the letters too. */
    public static final String BUTTON = "fab";

    /** One part's box. */
    public record Box(String id, int x, int y, int w, int h) {
        public int right() { return x + w; }
        public int bottom() { return y + h; }
        public Box at(int nx, int ny) { return new Box(id, nx, ny, w, h); }
        public Box sized(int nw, int nh) { return new Box(id, x, y, nw, nh); }
    }

    /** The Home area, w by h dp; band: the alphabet shows on it; mirrored: left-hand use, x counted from the right edge. */
    public record Area(int w, int h, boolean band, boolean mirrored) {
        public Area(int w, int h, boolean band) { this(w, h, band, false); }
        public Area(int w, int h) { this(w, h, true); }
    }

    /** The player's width before issue 252, where today's start put it: what the update finds saved. */
    private static final int OLD_MEDIA_W = 336;

    /** Issue 252 point 10: the room the alphabet leaves the player, its band and edge on both sides whether it shows or not. */
    public static int mediaRoom(Area a) {
        return a.w() - 2 * (BAND + EDGE);
    }

    /** The player's box: its group at {@code size} in its room ({@link MediaLayout#group}), up to the whole dp. */
    public static int mediaWidth(Area a, int size) {
        return whole(MediaLayout.group(size, mediaRoom(a)).width());
    }

    /** The same box's height, the music apps' row apart: the title's {@code line} (dp, from its font: D4) over the keys. */
    public static int mediaHeight(Area a, int size, float line) {
        return whole(MediaLayout.group(size, mediaRoom(a)).height(line));
    }

    private static int whole(float dp) {
        return (int) Math.ceil(dp - .01f); // 287 / 264 × 264 is 287.00002
    }

    /** Issue 252 point 8: the player's start, centred whatever the alphabet and the hand (the odd dp to the start side). */
    public static int mediaX(Area a, int size) {
        return centred(a, mediaWidth(a, size));
    }

    private static int centred(Area a, int w) {
        return clamp((a.w() - w + 1) / 2, begin("media", a), end("media", a) - w);
    }

    /** Issue 250, once after the update: a player left at the old start (its column's, the alphabet on) or at the edge comes back centred; an x chosen by hand stays. */
    public static int upgradeMediaX(int x, Area a, int size) {
        return x == EDGE || x == columnX("media", Math.min(OLD_MEDIA_W, a.w() - BAND - 2 * EDGE), new Area(a.w(), a.h())) ? mediaX(a, size) : x;
    }

    /**
     * 252 D3, in the same update: the player saved before 252 was one row (two with the music apps) of
     * {@link MediaLayout.Geometry#row}; now {@code height} dp, it keeps its bottom, so the parts saved under it stay clear.
     */
    public static int upgradeMediaY(int y, int size, boolean music, int height) {
        return y + (music ? 2 : 1) * MediaLayout.at(size).row() - height;
    }

    /** The x that centres a part (the drag's centre guide, Align › Centre): the player's centred start, else the middle on the grid. */
    public static int centre(Box b, Area a, int size) {
        return b.id().equals("media") ? mediaX(a, size) : round((a.w() - b.w()) / 2);
    }

    public static int up(int v) { return Math.floorDiv(v + GRID - 1, GRID) * GRID; }
    public static int down(int v) { return Math.floorDiv(v, GRID) * GRID; }
    public static int round(int v) { return Math.floorDiv(v + GRID / 2, GRID) * GRID; }

    /** The alphabet may lie under the clock, the date and weather line and the events (a tap goes to them, a swipe to it), never under the button. */
    public static boolean solid(String a, String b) {
        return !a.equals(b) && (!a.equals("alpha") && !b.equals("alpha") || a.equals(BUTTON) || b.equals(BUTTON));
    }

    /**
     * The nearest the start of this part may come: the favourites keep out of the opposite 58 dp gesture zone too
     * (issue 102), on the grid; the alphabet stays in its band at the end edge, so only its height moves.
     */
    public static int begin(String id, Area a) {
        return id.equals("alpha") ? a.w() - BAND : id.equals("apps") ? up(BAND) : EDGE;
    }

    /** The furthest the end of this part may reach. */
    public static int end(String id, Area a) {
        // the favourites keep out of the alphabet's band always, the player while the band shows
        return id.equals("alpha") ? a.w() : a.w() - (id.equals("apps") || id.equals("media") && a.band() ? BAND : EDGE);
    }

    /** Where a part starts in the start column: {@link #START_X} dp in, or less where it would pass its end limit, never before its start limit. */
    private static int columnX(String id, int w, Area a) {
        return Math.max(begin(id, a), Math.min(START_X, down(end(id, a) - w)));
    }

    /** How much two boxes touch: the area they share once each is grown by the contact margin; 0 when apart. */
    public static long contact(Box a, Box b) {
        return contact(a, b, CONTACT);
    }

    /** The same with each box grown by {@code margin}: 0 when they are at least that far apart. */
    private static long contact(Box a, Box b, int margin) {
        if (!solid(a.id(), b.id())) return 0;
        long ox = Math.min(a.right(), b.right()) - Math.max(a.x(), b.x()) + margin;
        long oy = Math.min(a.bottom(), b.bottom()) - Math.max(a.y(), b.y()) + margin;
        return ox > 0 && oy > 0 ? ox * oy : 0;
    }

    /** How far a box is outside its limits, added over the four sides; 0 inside. */
    public static int outside(Box b, Area a) {
        return Math.abs(Math.min(0, b.x() - begin(b.id(), a))) + Math.max(0, EDGE - b.y())
                + Math.max(0, b.right() - end(b.id(), a)) + Math.max(0, b.bottom() - (a.h() - EDGE));
    }

    /** The parts a box touches, nearest first in the order given. */
    public static List<Box> blockers(List<Box> parts, Box me) {
        List<Box> out = new ArrayList<>();
        for (Box o : parts) if (!o.id().equals(me.id()) && contact(me, o) > 0) out.add(o);
        return out;
    }

    /**
     * Whether a part may go from {@code was} to {@code now}: null when it may, else who stops it (a part's id, or
     * {@link #BORDER}). It may when it touches nothing new, no contact grows and it goes no further out of its limits.
     */
    public static String refuses(List<Box> parts, Box was, Box now, Area a) {
        for (Box o : parts) {
            if (o.id().equals(now.id())) continue;
            if (contact(now, o) > contact(was, o)) return o.id();
        }
        return outside(now, a) > outside(was, a) ? BORDER : null;
    }

    /** What a drag shows: where the part is, the guides (NONE when off) and who it clings to, who is in the way and where it lands. */
    public record Drag(Box at, int guideX, int guideY, String to, List<Box> blockers, Box land) {}

    public static final int NONE = Integer.MIN_VALUE;

    /** The part {@code from} (its box when the drag began) dragged by dx, dy among the others; a player at its start size. */
    public static Drag drag(List<Box> parts, Box from, int dx, int dy, Area a) {
        return drag(parts, from, dx, dy, a, Bricks.find("media").sdef());
    }

    /** The same, the player drawn at {@code size}: its centre guide is its centred x ({@link #centre}). */
    public static Drag drag(List<Box> parts, Box from, int dx, int dy, Area a, int size) {
        int hi = down(end(from.id(), a) - from.w()), lo = a.h() - EDGE - from.h();
        int x = clamp(round(from.x() + dx), begin(from.id(), a), hi), y = clamp(round(from.y() + dy), EDGE, down(lo));
        Pull px = new Pull(x), py = new Pull(y);
        px.offer(centre(from, a, size), a.w() / 2, CENTRE);
        py.offer(round((a.h() - from.h()) / 2), a.h() / 2, CENTRE);
        for (Box o : parts) {
            if (o.id().equals(from.id()) || !solid(o.id(), from.id())) continue;
            boolean nearY = y < o.bottom() + NEAR && o.y() < y + from.h() + NEAR;
            boolean nearX = x < o.right() + NEAR && o.x() < x + from.w() + NEAR;
            px.offer(o.x(), o.x(), o.id());
            px.offer(round(o.right() - from.w()), o.right(), o.id());
            py.offer(o.y(), o.y(), o.id());
            py.offer(round(o.bottom() - from.h()), o.bottom(), o.id());
            if (nearY) {
                px.offer(up(o.right() + BESIDE), o.right() + BESIDE / 2, o.id());
                px.offer(down(o.x() - BESIDE - from.w()), o.x() - BESIDE / 2, o.id());
            }
            if (nearX) {
                py.offer(up(o.bottom() + BESIDE), o.bottom() + BESIDE / 2, o.id());
                py.offer(down(o.y() - BESIDE - from.h()), o.y() - BESIDE / 2, o.id());
            }
        }
        Box me = from.at(clamp(px.v, begin(from.id(), a), hi), clamp(py.v, EDGE, down(lo)));
        String to = px.to != null && !px.to.equals(CENTRE) ? px.to : py.to != null && !py.to.equals(CENTRE) ? py.to
                : px.to != null ? px.to : py.to;
        List<Box> in = blockers(parts, me);
        Box land = in.isEmpty() ? me : free(parts, me, a);
        if (land == null) land = from;
        return new Drag(me, me.x() == px.v ? px.line : NONE, me.y() == py.v ? py.line : NONE, to, in, land);
    }

    /**
     * Whether a finger down at dx, dy from the picked part's handle takes the handle rather than what lies there: inside
     * its square touch area (half a side {@code half}), but on a part ({@code onPart}) only on the dot drawn there
     * (radius {@code dot}), so the 48 dp area never covers a small part's body. Any one unit.
     */
    public static boolean grips(float dx, float dy, float half, float dot, boolean onPart) {
        return Math.abs(dx) <= half && Math.abs(dy) <= half && (!onPart || Math.hypot(dx, dy) <= dot);
    }

    /** The nearest snap within reach on one axis. */
    private static final class Pull {
        final int start;
        int v, line = NONE, k = REACH + 1;
        String to;

        Pull(int start) { this.start = start; v = start; }

        void offer(int value, int at, String who) {
            int d = Math.abs(value - start);
            if (d < k) { k = d; v = value; line = at; to = who; }
        }
    }

    /**
     * The nearest place for {@code me} around the parts in its way (and around those that hold those places, a few
     * deep) that is inside its limits and touches nothing; null when there is none.
     */
    public static Box free(List<Box> parts, Box me, Area a) {
        Set<String> seen = new HashSet<>();
        ArrayDeque<Box> q = new ArrayDeque<>(blockers(parts, me));
        Box best = null;
        double bestD = Double.MAX_VALUE;
        for (int n = 0; !q.isEmpty() && n < 12; n++) {
            Box o = q.poll();
            if (!seen.add(o.id())) continue;
            for (Box r : new Box[]{me.at(up(o.right() + BESIDE), me.y()), me.at(down(o.x() - BESIDE - me.w()), me.y()),
                    me.at(me.x(), up(o.bottom() + BESIDE)), me.at(me.x(), down(o.y() - BESIDE - me.h()))}) {
                List<Box> b = blockers(parts, r);
                if (outside(r, a) == 0 && b.isEmpty()) {
                    double d = Math.hypot(r.x() - me.x(), r.y() - me.y());
                    if (d < bestD) { bestD = d; best = r; }
                } else q.addAll(b);
            }
        }
        return best;
    }

    /** A size change, one step at a time toward {@code want}: the size reached, and who stopped it (null when nothing did). */
    public record Sized(int size, Box box, String stop) {}

    /**
     * Sizes part {@code was} (now at {@code size}) toward {@code want} in {@code step}s inside [min, max]; foot gives the
     * box's {w, h} at a size. The box keeps its top start corner, a centred player its centre (252 D1). The player
     * reflows lower pieces; other parts must pass {@link #refuses} at each step.
     */
    public static Sized size(List<Box> parts, Box was, int size, int want, int min, int max, int step,
                             IntFunction<int[]> foot, Area a) {
        want = clamp(want, min, max);
        Box box = was;
        while (size != want) {
            int next = clamp(size + Integer.signum(want - size) * step, min, max);
            int[] f = foot.apply(next);
            boolean media = was.id().equals("media");
            Box b = box.sized(f[0], f[1]);
            if (media && box.x() == centred(a, box.w())) b = b.at(centred(a, f[0]), b.y());
            List<Box> neighbours = media ? reflow(parts, "media", b.h(), a) : parts;
            Area limits = media ? new Area(a.w(), Math.max(a.h(), b.bottom() + EDGE), a.band(), a.mirrored()) : a;
            String stop = refuses(neighbours, box, b, limits);
            if (stop == null && media && pushesOntoButton(parts, neighbours)) stop = BUTTON;
            if (stop != null) return new Sized(size, box, stop);
            size = next;
            box = b;
        }
        return new Sized(size, box, null);
    }

    /** Whether the player's reflow ({@code after}, from {@code before}) brings a piece closer onto the button, a wall (spec 229 point 3). */
    private static boolean pushesOntoButton(List<Box> before, List<Box> after) {
        Box wall = find(before, BUTTON).orElse(null);
        if (wall == null) return false;
        for (Box b : after)
            if (!b.id().equals("media") && contact(b, wall) > contact(find(before, b.id()).orElse(b), wall)) return true;
        return false;
    }

    /**
     * A part whose drawing changed (the clock in a new style, spec 187 point 1) keeps its top start corner {@code at} at
     * the largest size from {@code size} down to {@code min}, in {@code step}s, whose box is {@link #BESIDE} dp or more
     * from every part (spec 187 point 4) and inside its limits; -1 when none is. foot gives the box's {w, h} at a size.
     */
    public static int fit(List<Box> parts, Box at, int size, int min, int step, IntFunction<int[]> foot, Area a) {
        for (int s = size; s >= min; s -= step) {
            int[] f = foot.apply(s);
            Box b = at.sized(f[0], f[1]);
            if (outside(b, a) == 0 && parts.stream().noneMatch(o -> !o.id().equals(b.id()) && contact(b, o, BESIDE) > 0)) return s;
        }
        return -1;
    }

    /** The clock's size in a new style, and the size the user chose, to remember while a style keeps it smaller. */
    public record Restyled(int size, int chosen) {}

    /**
     * The clock drawn in a new style (spec 187 points 1 and 7): it {@link #fit}s from the size the user chose
     * ({@code chosen}, 0 when none is remembered: then the size it has), not from the one an earlier style shrank it to;
     * when no size fits, it takes the chosen one and {@link #settle} makes room.
     */
    public static Restyled restyle(List<Box> parts, Box at, int size, int chosen, int min, int step, IntFunction<int[]> foot, Area a) {
        int want = chosen > 0 ? chosen : size, s = fit(parts, at, want, min, step, foot, a);
        return new Restyled(s < 0 ? want : s, want);
    }

    /**
     * The start arrangement (spec 187, in place of 184's point 10): the clock and the date and weather line side by side
     * at the top, {@link #START_X} dp from the edges and {@link #BESIDE} apart, the events under them; the player and the
     * favourites from the start edge, 8 dp apart, ending {@link #FREE_BELOW} dp above the bottom; the alphabet in the
     * middle of its band. Absent parts take no room (null footprint). While the line does not fit beside the clock, the
     * clock goes one step smaller, back to its size with the line under it when not even the smallest leaves room; while
     * the top and the bottom meet, the tallest part but the favourites and the alphabet does. Returns the boxes and the sizes.
     * The player is centred instead (issue 252).
     *
     * @param sizes current size of each part of {@link #IDS} (same order); mins and steps its limits
     * @param foot  footprint {w, h} of a part at a size, or null when the part is off
     */
    public static Start start(Area a, int[] sizes, int[] mins, int[] steps, Foot foot) {
        int[] s = sizes.clone();
        int cut = 0;
        boolean beside = true; // the line may still come beside the clock
        while (true) {
            List<Box> boxes = column(a, s, foot, cut);
            Optional<Box> clock = find(boxes, "clock"), line = find(boxes, "line");
            if (beside && clock.isPresent() && line.isPresent() && line.get().y() != clock.get().y()) {
                if (s[0] - steps[0] >= mins[0]) s[0] -= steps[0];
                else { s[0] = sizes[0]; beside = false; }
                continue;
            }
            int over = over(boxes, a);
            if (over <= 0) return new Start(boxes, s);
            int tallest = -1, th = 0;
            for (Box b : boxes) {
                int i = IDS.indexOf(b.id());
                if (b.id().equals("apps") || b.id().equals("alpha") || s[i] - steps[i] < mins[i]) continue;
                if (b.h() > th) { th = b.h(); tallest = i; }
            }
            if (tallest >= 0) { s[tallest] -= steps[tallest]; continue; }
            // Nothing left to shrink: the favourites' box gives the room; its rows scroll (review 184 D8).
            int more = up(over);
            if (find(boxes, "apps").filter(apps -> apps.h() - more >= TARGET).isEmpty()) return new Start(boxes, s);
            cut += more;
        }
    }

    public record Start(List<Box> boxes, int[] sizes) {}

    /**
     * Whether the start arrangement is saved now: in a portrait area (a landscape one only draws it), and once the
     * alphabet's rows are known. Before the apps are read it is the star alone, 1 row, and its box would be saved
     * for good at the wrong height (CI 47212109595: y 532 for 1 row against 460 for 11).
     */
    public static boolean keepsStart(Area a, boolean rowsKnown) {
        return keepsStart(a, rowsKnown, false);
    }

    /** The same; {@code held}: a finger holds a pulled size in Customize, drawn and not saved, so the layout only draws (issue 062). */
    public static boolean keepsStart(Area a, boolean rowsKnown, boolean held) {
        return a.h() > a.w() && rowsKnown && !held;
    }

    /** A part's {w, h} at a size, null while it is off. */
    public interface Foot { int[] at(String id, int size); }

    /** dp: the least height of a box that is touched, the smallest touch target. */
    private static final int TARGET = 48;

    private static List<Box> column(Area a, int[] s, Foot foot, int cut) {
        int[][] f = new int[IDS.size()][];
        for (int i = 0; i < f.length; i++) f[i] = foot.at(IDS.get(i), s[i]);
        List<Box> out = new ArrayList<>();
        int bottom = a.h() - FREE_BELOW;
        int[] apps = f[4] == null ? null : new int[]{f[4][0], f[4][1] - cut}, media = f[3], line = f[1], event = f[2], clock = f[0];
        if (apps != null) { out.add(new Box("apps", columnX("apps", apps[0], a), down(bottom - apps[1]), apps[0], apps[1])); bottom = down(bottom - apps[1]) - BESIDE; }
        if (media != null) out.add(new Box("media", centred(a, media[0]), down(bottom - media[1]), media[0], media[1]));
        int under = START_X; // the top of the next row of the top group
        Box c = null;
        if (clock != null) { out.add(c = new Box("clock", columnX("clock", clock[0], a), START_X, clock[0], clock[1])); under = up(c.bottom() + BESIDE); }
        if (line != null) {
            Box l = new Box("line", columnX("line", line[0], a), under, line[0], line[1]); // under the clock where it does not fit beside
            if (c != null && up(c.right() + BESIDE) + line[0] <= a.w() - START_X) l = l.at(up(c.right() + BESIDE), START_X);
            out.add(l);
            under = Math.max(under, up(l.bottom() + BESIDE));
        }
        if (event != null) out.add(new Box("event", columnX("event", event[0], a), under, event[0], event[1]));
        if (f[5] != null) out.add(new Box("alpha", a.w() - BAND, down(Math.round(Wave.top(a.h(), f[5][1], 1))), f[5][0], f[5][1])); // the letters' own place
        return out;
    }

    /** dp the start's top group (clock, line, events) reaches into the bottom one, the 8 dp between them included, or past the area's limits; 0 or less when all fit. */
    private static int over(List<Box> boxes, Area a) {
        int topEnd = Integer.MIN_VALUE, bottomTop = a.h() - EDGE + BESIDE, highest = Integer.MAX_VALUE;
        for (Box b : boxes) {
            if (b.id().equals("alpha")) continue;
            highest = Math.min(highest, b.y());
            if (b.id().equals("media") || b.id().equals("apps")) bottomTop = Math.min(bottomTop, b.y());
            else topEnd = Math.max(topEnd, b.bottom());
        }
        return Math.max(topEnd == Integer.MIN_VALUE ? 0 : topEnd + BESIDE - bottomTop, highest == Integer.MAX_VALUE ? 0 : EDGE - highest);
    }

    /** The box of a part, empty when it has none. */
    public static Optional<Box> find(List<Box> boxes, String id) {
        return boxes.stream().filter(b -> b.id().equals(id)).findFirst();
    }

    /**
     * Boxes read from the settings may touch once their footprints changed outside the editor (a font, a style, more
     * favourites): each part, in order, that touches one already placed or is out of its limits goes to the nearest
     * free place. The rest stay; the button, a wall, never moves. Returns the boxes as they are to be drawn.
     */
    public static List<Box> settle(List<Box> boxes, Area a) {
        Box media = find(boxes, "media").orElse(null);
        List<Box> placed = new ArrayList<>(), below = new ArrayList<>();
        find(boxes, BUTTON).ifPresent(placed::add);
        for (Box b : boxes) {
            if (b.id().equals(BUTTON)) continue;
            if (media != null && !b.id().equals("media") && solid(b.id(), "media") && b.y() >= media.bottom()) {
                below.add(b);
                continue;
            }
            // A taller player keeps its saved top, even when its bottom extends beyond the visible area.
            int bottom = b.id().equals("media") ? Math.max(EDGE, b.y()) : Math.max(EDGE, a.h() - EDGE - b.h());
            Box in = b.at(clamp(b.x(), begin(b.id(), a), Math.max(begin(b.id(), a), end(b.id(), a) - b.w())), clamp(b.y(), EDGE, bottom));
            if (!blockers(placed, in).isEmpty()) {
                Box f = free(placed, in, a);
                if (f != null) in = f;
            }
            placed.add(in);
        }
        below.sort(java.util.Comparator.comparingInt(Box::y));
        for (Box b : below) {
            b = b.at(clamp(b.x(), begin(b.id(), a), Math.max(begin(b.id(), a), end(b.id(), a) - b.w())), b.y());
            int top = EDGE;
            for (Box o : placed) // the button is not above them: it is a wall anywhere, not a piece of the column
                if (!o.id().equals(BUTTON) && solid(o.id(), b.id()) && o.x() < b.right() + CONTACT && b.x() < o.right() + CONTACT)
                    top = Math.max(top, o.bottom() + CONTACT);
            int y = Math.max(top, Math.min(b.y(), a.h() - EDGE - b.h()));
            placed.add(b.at(b.x(), y).sized(b.w(), Math.min(b.h(), Math.max(0, a.h() - EDGE - y))));
        }
        return boxes.stream().map(b -> find(placed, b.id()).orElseThrow(IllegalStateException::new))
                .collect(java.util.stream.Collectors.toList());
    }

    /** A piece changes height: anchor it and shift only the solid pieces originally below it, never the button. */
    public static List<Box> reflow(List<Box> boxes, String id, int height, Area a) {
        Box was = find(boxes, id).orElse(null);
        if (was == null || was.h() == height) return boxes;
        List<Box> shifted = new ArrayList<>();
        for (Box b : boxes) {
            if (b.id().equals(id)) b = b.sized(b.w(), height);
            else if (!b.id().equals(BUTTON) && solid(b.id(), id) && b.y() >= was.bottom()) b = b.at(b.x(), b.y() + height - was.h());
            shifted.add(b);
        }
        return settle(shifted, a);
    }

    /**
     * A part that grew on its own (more favourites: one more row) stops short of the part under it, or of the bottom, and
     * keeps its place; its content scrolls. Never under {@code least} dp tall.
     */
    public static List<Box> clip(List<Box> boxes, String id, int least, Area a) {
        List<Box> out = new ArrayList<>(boxes);
        for (int i = 0; i < out.size(); i++) {
            Box b = out.get(i);
            if (!b.id().equals(id)) continue;
            int room = a.h() - EDGE - b.y();
            for (Box o : out)
                if (solid(o.id(), id) && o.y() >= b.y() + least && o.x() < b.right() + CONTACT && b.x() < o.right() + CONTACT)
                    room = Math.min(room, o.y() - CONTACT - b.y());
            if (b.h() > room) out.set(i, b.sized(b.w(), Math.max(least, room)));
        }
        return out;
    }

    static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    private Magnets() {}
}
