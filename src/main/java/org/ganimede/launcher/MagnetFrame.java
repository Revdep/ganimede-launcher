package org.ganimede.launcher;

import org.ganimede.launcher.core.Badge;
import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.FavouriteRow;
import org.ganimede.launcher.core.Favourites;
import org.ganimede.launcher.core.Magnets;
import org.ganimede.launcher.core.PlacementKey;
import org.ganimede.launcher.core.IconLook;
import org.ganimede.launcher.core.MediaLayout;
import org.ganimede.launcher.core.Wave;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Home area with its parts at absolute places (issue 184): each part is a fixed box (its largest footprint) at the
 * place saved by Customize, or at the start arrangement while none is saved. The Home and its preview are both one of
 * these, so they always agree. Boxes never touch (Magnets.settle); the content of a box fits itself inside it.
 */
final class MagnetFrame extends FrameLayout {
    /** Text widths from the prototype; the player uses the approved 336 dp mock, capped to the Home area. */
    static final int LINE_W = 110, LINE_SP = 16, EVENT_W = 189, EVENT_SP = 16, MEDIA_W = 336;
    /** The events reserve three full rows. */
    static final int EVENT_ROWS = 3;

    private final SharedPreferences p;
    private final float d;
    /** Each part's view, by its id in {@link Magnets#IDS}; the alphabet draws outside this frame (over the whole area). */
    final Map<String, View> parts = new LinkedHashMap<>();
    MediaRow media;
    View music;
    ClockView clock;
    DateWeatherLine line;
    EventSection events;
    AlphabetView alpha;
    /** The boxes of the last measure, in dp, and the area they were placed in. */
    List<Magnets.Box> boxes = List.of();
    Magnets.Area area = new Magnets.Area(0, 0);

    MagnetFrame(Context c, SharedPreferences p) {
        super(c);
        this.p = p;
        setClipChildren(false);
        d = getResources().getDisplayMetrics().density;
    }

    /** Adds a part's view at the top start corner; its box comes at the next measure. */
    void part(String id, View v) {
        if (id.equals("apps")) {
            // Media may overhang its box to share columns; the favourites still end at their viewport.
            FrameLayout viewport = new FrameLayout(getContext());
            viewport.addView(v, new LayoutParams(-1, -1));
            v = viewport;
        }
        parts.put(id, v);
        addView(v, new LayoutParams(0, 0, Gravity.TOP | Gravity.LEFT)); // left margins, mirrored by apply()
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w), height = MeasureSpec.getSize(h);
        if (width > 0 && height > 0) {
            Magnets.Area a = new Magnets.Area((int) (width / d), (int) (height / d));
            PlacementKey key = built < 0 ? null : PlacementKey.of(a, built, letters, lettersRead);
            if (key == null || !key.equals(placedFor)) { // a clock tick, a badge or the player row measure again: same places
                placedFor = key;
                place(a, width);
            }
        }
        super.onMeasure(w, h);
    }

    /** How many times the Home was built (refreshAll), and what the boxes were placed for; -1: the preview, which places at every measure. */
    private int built = -1;
    private PlacementKey placedFor;

    /** The Home was built again: its parts are placed again at the next measure. */
    void rebuilt() {
        built++;
    }

    /** The size a part has now, inside its limits. */
    int size(Bricks.Spec s) {
        return Bricks.clampSize(s, p.getInt(s.ksize(), s.sdef()));
    }

    /** Whether a part shows at all: a part switched off takes no room (spec 7). */
    boolean on(String id) {
        switch (id) {
            case "clock": return clock != null && !"none".equals(clock.style);
            case "line": return line != null && (line.date.getVisibility() == VISIBLE || line.weather.getVisibility() == VISIBLE);
            case "event": return p.getBoolean("event_preview", true);
            case "media": return p.getBoolean("media_player", true)
                    || p.getBoolean("music_on_headset", true);
            case "alpha": return alpha != null && p.getBoolean("alpha_home", true);
            default: return true;
        }
    }

    /** A part's box {w, h} in dp at a size, or null while it is off. */
    int[] foot(String id, int size) {
        if (!on(id)) return null;
        switch (id) {
            case "clock": return clock.box(size / 70f, Math.round((area.w() - 2 * Magnets.EDGE) * d));
            case "line": return new int[]{wide(LINE_W, LINE_SP, size), Bricks.textRowsDp(1, linePx(line.date.getTypeface(), size), d)};
            case "event": return new int[]{wide(EVENT_W, EVENT_SP, size), Bricks.textRowsDp(EVENT_ROWS, linePx(events.face, size), d)};
            case "media": {
                return new int[]{Math.min(MEDIA_W, area.w() - Magnets.BAND - 2 * Magnets.EDGE),
                        MediaLayout.height(p.getBoolean("music_on_headset", true))};
            }
            case "apps": return apps(size);
            default: {
                float sp = getResources().getDisplayMetrics().scaledDensity;
                int n = alpha.count();
                float step = Wave.geometry(n, size * sp, area.h() * d, d)[1];
                return new int[]{Magnets.BAND, (int) Math.ceil(step * n / d)};
            }
        }
    }

    /**
     * The favourites: a row for each one saved (read from the settings, so the box is known before the rows are built),
     * up to the share of the screen chosen; past that they scroll. As wide as the icons, or up to the alphabet with names.
     */
    private int[] apps(int icon) {
        int gap = p.getInt("fav_gap", 8), rows = 0;
        boolean names = !p.getBoolean("hide_labels", false);
        java.util.Set<String> hidden = p.getStringSet("hidden", java.util.Set.of());
        for (String f : p.getString("fav", "").split("\n")) if (!f.isEmpty() && !hidden.contains(f)) rows++;
        if (p.getBoolean("suggest", false)) rows += Favourites.MOST_SUGGESTED; // the faint suggestions under them
        // As the Home's row (Entries.view): its paddings around the taller of the icon's box and the name (a TextView keeps
        // its font padding), plus 1 dp for the pixels each row rounds to: the box never squeezes its last row.
        int content = icon + FavouriteRow.CELL_EXTRA_DP;
        if (names) content = Math.max(content, text(Typeface.DEFAULT_BOLD, 22 * p.getInt("label_scale", 100) / 100f, true));
        int row = Math.max(FavouriteRow.rowHeightDp(icon, gap), FavouriteRow.topPaddingDp(gap) + Badge.OVERHANG_DP + content + gap) + 1;
        int h = Math.max(rows, EMPTY_ROWS) * row; // with none, the hint that says how to fill the column
        return new int[]{appsWidth(icon, names), Math.max(Bricks.TARGET, Math.min(h, area.h() * p.getInt("list_apps_h", 58) / 100))};
    }

    /** The room the favourites keep while they hold none: the hint's lines. */
    private static final int EMPTY_ROWS = 3;

    private int appsWidth(int icon, boolean names) {
        return names ? area.w() - 2 * Magnets.BAND - Magnets.EDGE : icon + 2 + 2 * Badge.OVERHANG_DP; // the badge reaches past the icon
    }

    private static int wide(int w, int sp, int size) {
        return Math.round((float) w * size / sp);
    }

    /** dp of one line of text in this face at this size, without font padding. */
    private int text(Typeface face, float sp) {
        return text(face, sp, false);
    }

    /** The same; padded: with the font's own padding, as a TextView draws it by default. */
    private int text(Typeface face, float sp, boolean padded) {
        Paint.FontMetrics m = paint(face, sp).getFontMetrics();
        return (int) Math.ceil((padded ? m.bottom - m.top : m.descent - m.ascent) / d);
    }

    /** px of one line of text in this face at this size as a {@link Ui#fixedLine} lays it out: whole-pixel ascent to descent. */
    private int linePx(Typeface face, float sp) {
        Paint.FontMetricsInt m = paint(face, sp).getFontMetricsInt();
        return m.descent - m.ascent;
    }

    private Paint paint(Typeface face, float sp) {
        Paint paint = new Paint();
        paint.setTypeface(face);
        paint.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, sp, getResources().getDisplayMetrics()));
        return paint;
    }

    /**
     * The boxes from the settings. Once (a new install, an update, an old backup, in a portrait area, with the apps'
     * letters known) the start arrangement is saved, sizes included. After that a layout only draws: parts that touch, a
     * part switched on later or an area that changed (a rotation, the keyboard) are settled for the drawing, and the saved
     * places stay as the user left them; only Customize writes them (review 184 D2).
     */
    private void place(Magnets.Area a, int widthPx) {
        area = a;
        Bricks.Spec[] specs = Bricks.of();
        List<Magnets.Box> placed;
        if (!p.getBoolean(PLACED, false)) {
            Magnets.Start s = start(a, false);
            placed = s.boxes();
            if (Magnets.keepsStart(a, lettersRead || !on("alpha"))) {
                SharedPreferences.Editor save = p.edit().putBoolean(PLACED, true);
                for (int i = 0; i < specs.length; i++) save.putInt(specs[i].ksize(), s.sizes()[i]);
                for (Magnets.Box b : placed) save.putInt(Bricks.find(b.id()).kx(), b.x()).putInt(Bricks.find(b.id()).ky(), b.y());
                save.apply();
            }
        } else {
            List<Magnets.Box> kept = new ArrayList<>(), fresh = new ArrayList<>();
            Magnets.Start start = null;
            for (Bricks.Spec s : specs) {
                int[] f = foot(s.id(), size(s));
                if (f == null) continue;
                if (p.contains(s.kx()) && p.contains(s.ky())) { kept.add(new Magnets.Box(s.id(), p.getInt(s.kx(), 0), p.getInt(s.ky(), 0), f[0], f[1])); continue; }
                if (start == null) start = start(a, true);
                for (Magnets.Box b : start.boxes()) if (b.id().equals(s.id())) fresh.add(b.sized(f[0], f[1])); // a part switched on later: where it starts
            }
            kept.addAll(fresh);
            placed = Magnets.settle(Magnets.clip(kept, "apps", Bricks.TARGET, a), a);
        }
        boxes = placed;
        apply(widthPx);
    }

    /**
     * An editor for Customize's changes: while the start was never saved (Settings opened first in a landscape area),
     * the places drawn now are saved with it, so the change is not lost to a start arrangement later.
     */
    SharedPreferences.Editor keep() {
        SharedPreferences.Editor e = p.edit();
        if (p.getBoolean(PLACED, false)) return e;
        e.putBoolean(PLACED, true);
        for (Bricks.Spec s : Bricks.of()) e.putInt(s.ksize(), size(s));
        for (Magnets.Box b : boxes) e.putInt(Bricks.find(b.id()).kx(), b.x()).putInt(Bricks.find(b.id()).ky(), b.y());
        return e;
    }

    /** The music-apps switch changes this piece's height; persist the settled places so Home and Undo agree. */
    void keepMediaPlace() {
        if (area.w() == 0) return;
        List<Magnets.Box> before = new ArrayList<>(boxes);
        if (find("media") == null && on("media")) {
            Bricks.Spec s = Bricks.find("media");
            Magnets.Box at = Magnets.find(start(area, false).boxes(), "media").orElse(null);
            if (at != null) before.add(new Magnets.Box("media", p.getInt(s.kx(), at.x()), p.getInt(s.ky(), at.y()), at.w(), 0));
        }
        int height = on("media") ? MediaLayout.height(p.getBoolean("music_on_headset", true)) : 0;
        List<Magnets.Box> moved = Magnets.reflow(before, "media", height, area);
        SharedPreferences.Editor e = keep();
        for (Magnets.Box b : moved) e.putInt(Bricks.find(b.id()).kx(), b.x()).putInt(Bricks.find(b.id()).ky(), b.y());
        e.apply();
        boxes = moved;
    }

    /**
     * Once the clock's look changed (a style chosen, spec 187 points 1 and 7) and before this frame lays out again: the
     * clock keeps its saved place at the largest size, up to the one the user chose, 8 dp from every part drawn now; when
     * none is, it takes the chosen size and the next layout makes room (Magnets.settle). Saves the size and the chosen one.
     */
    void keepClockPlace() {
        Bricks.Spec s = Bricks.find("clock");
        if (!p.getBoolean(PLACED, false) || !p.contains(s.kx()) || !on("clock") || area.w() == 0) return;
        List<Magnets.Box> others = new ArrayList<>(boxes);
        others.removeIf(b -> b.id().equals("clock"));
        Magnets.Box at = new Magnets.Box("clock", p.getInt(s.kx(), 0), p.getInt(s.ky(), 0), 0, 0);
        Magnets.Restyled r = Magnets.restyle(others, at, size(s), p.getInt(Bricks.CLOCK_CHOSEN, 0), s.smin(), s.sstep(), v -> foot("clock", v), area);
        p.edit().putInt(s.ksize(), r.size()).putInt(Bricks.CLOCK_CHOSEN, r.chosen()).apply();
    }

    /** The start arrangement in this area, at the start sizes (Reset) or at today's (the first placing). */
    Magnets.Start start(Magnets.Area a, boolean startSizes) {
        Bricks.Spec[] specs = Bricks.of();
        int[] sizes = new int[specs.length], mins = new int[specs.length], steps = new int[specs.length];
        for (int i = 0; i < specs.length; i++) {
            sizes[i] = startSizes ? specs[i].sdef() : size(specs[i]);
            mins[i] = specs[i].smin();
            steps[i] = specs[i].sstep();
        }
        return Magnets.start(a, sizes, mins, steps, this::foot);
    }

    /** The alphabet's letters, and whether they are the apps' (read): before the apps are read it is the star alone. */
    private java.util.Collection<String> letters = List.of();
    private boolean lettersRead;

    /**
     * The alphabet's letters, {@code read} once the apps were: its box is as tall as its rows, so the frame places
     * its parts again, and the start is saved only with the rows known.
     */
    void letters(java.util.Collection<String> letters, boolean read) {
        alpha.setLetters(letters);
        this.letters = letters;
        lettersRead = read;
        requestLayout();
    }

    /** Set once the parts have places: until then (a new install, an update, an old backup) they take the start arrangement. */
    static final String PLACED = "m_placed";

    /**
     * Each view on its box, by its left margin: a start margin changed after the first layout would not be resolved again
     * (the favourites stayed at 0, CI 47182074052). x counts from the start edge, so left-hand use mirrors it. Sizes round
     * up: rows and badges laid out in whole pixels never lose one.
     */
    private void apply(int widthPx) {
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (Map.Entry<String, View> e : parts.entrySet()) {
            Magnets.Box b = find(e.getKey());
            LayoutParams lp = (LayoutParams) e.getValue().getLayoutParams();
            lp.width = b == null ? 0 : (int) Math.ceil(b.w() * d);
            lp.height = b == null ? 0 : (int) Math.ceil(b.h() * d);
            int x = b == null ? 0 : Math.round(b.x() * d);
            lp.leftMargin = rtl ? widthPx - x - lp.width : x;
            lp.topMargin = b == null ? 0 : Math.round(b.y() * d);
        }
        Magnets.Box player = find("media"), favourites = find("apps");
        if (media != null && player != null && favourites != null) {
            MediaLayout.Columns columns = MediaLayout.columns(player, favourites, IconLook.size(size(Bricks.find("apps"))));
            media.columns(Math.round(columns.icon() * d), Math.round(columns.label() * d));
            music.setPaddingRelative(Math.round(columns.icon() * d), music.getPaddingTop(), 0, music.getPaddingBottom());
        }
        if (alpha != null) {
            Magnets.Box b = find("alpha");
            float was = alpha.topPx;
            alpha.topPx = b == null ? Float.NaN : b.y() * d;
            if (Float.compare(was, alpha.topPx) != 0) alpha.invalidate();
        }
    }

    /** Whether a part that may lie on the alphabet (Magnets.solid) shows at this point of the screen. */
    boolean passes(float rawX, float rawY) {
        int[] at = new int[2];
        for (String id : new String[]{"clock", "line", "event"}) {
            View v = parts.get(id);
            if (v == null || v.getVisibility() != VISIBLE || v.getWidth() == 0) continue;
            v.getLocationOnScreen(at);
            if (rawX >= at[0] && rawX < at[0] + v.getWidth() && rawY >= at[1] && rawY < at[1] + v.getHeight()) return true;
        }
        return false;
    }

    Magnets.Box find(String id) {
        return Magnets.find(boxes, id).orElse(null);
    }
}
