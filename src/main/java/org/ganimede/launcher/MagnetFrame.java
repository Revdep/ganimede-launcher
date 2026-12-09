package org.ganimede.launcher;

import org.ganimede.launcher.core.Badge;
import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.ButtonPlace;
import org.ganimede.launcher.core.ButtonSize;
import org.ganimede.launcher.core.FavouriteRow;
import org.ganimede.launcher.core.Favourites;
import org.ganimede.launcher.core.Magnets;
import org.ganimede.launcher.core.PlacementKey;
import org.ganimede.launcher.core.MediaLayout;
import org.ganimede.launcher.core.Wave;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The Home area with its parts at absolute places (issue 184): each part is a fixed box (its largest footprint) at the
 * place saved by Customize, or at the start arrangement while none is saved. The Home and its preview are both one of
 * these, so they always agree. Boxes never touch (Magnets.settle); the content of a box fits itself inside it.
 */
final class MagnetFrame extends FrameLayout {
    /** Text widths from the prototype. */
    static final int LINE_W = 110, LINE_SP = 16, EVENT_W = 189, EVENT_SP = 16;
    /** The events reserve three full rows. */
    static final int EVENT_ROWS = 3;

    private final SharedPreferences p;
    private final float d;
    /** Each part's view, by its id in {@link Magnets#IDS}; the alphabet draws outside this frame (over the whole area). */
    final Map<String, View> parts = new LinkedHashMap<>();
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
        d = getResources().getDisplayMetrics().density;
    }

    /**
     * Adds a part's view at the top start corner; its box comes at the next measure. The player's view reaches
     * {@link Magnets#EDGE} dp past its box, padded back to it, so its ring's glow is drawn there (252 D12) while this frame
     * clips every part; the parts keep 8 dp apart and the frame's edge 4.
     */
    void part(String id, View v) {
        parts.put(id, v);
        if (id.equals("media")) {
            int glow = Math.round(Magnets.EDGE * d);
            v.setPadding(glow, glow, glow, glow);
            ((android.view.ViewGroup) v).setClipToPadding(false);
            ((android.view.ViewGroup) v).setClipChildren(false);
        }
        addView(v, new LayoutParams(0, 0, Gravity.TOP | Gravity.LEFT)); // left margins, mirrored by apply()
    }

    /** The Ganimede button (issue 229), placed after the parts and drawn over them; its box is null while it is off. */
    private View button;
    private Magnets.Box buttonBox;

    void button(View v) {
        button = v;
        addView(v, new LayoutParams(0, 0, Gravity.TOP | Gravity.LEFT));
    }

    Magnets.Box buttonBox() { return buttonBox; }

    /** What Customize may not overlap: the parts and the button, a wall. */
    List<Magnets.Box> walls() {
        if (buttonBox == null) return boxes;
        List<Magnets.Box> all = new ArrayList<>(boxes);
        all.add(buttonBox);
        return all;
    }

    /** The button's place or size changed (a drop, an arrow, a restore, Undo): placed again among the parts as they are. */
    void moveButton() {
        if (placeButton(getWidth(), getHeight())) requestLayout();
    }

    /** Among the parts already settled, so a part that grew on its own moves the button, never the reverse; whether it moved. */
    private boolean placeButton(int widthPx, int heightPx) {
        if (button == null || area.w() == 0) return false;
        buttonBox = p.getBoolean("fab", false) ? ButtonPlace.place(buttonPrefs(), boxes, area, window(heightPx)) : null;
        return put(button, buttonBox, widthPx);
    }

    /** The button's place settings alone (issue 222: no copy of every setting at each preview measure). */
    private Map<String, Object> buttonPrefs() {
        Map<String, Object> m = new HashMap<>();
        m.put(ButtonSize.KEY, QuickButton.sizeDp(p));
        if (p.contains(ButtonPlace.X)) m.put(ButtonPlace.X, p.getInt(ButtonPlace.X, 0));
        if (p.contains(ButtonPlace.Y)) m.put(ButtonPlace.Y, p.getInt(ButtonPlace.Y, 0));
        if (p.contains("fab_left")) m.put("fab_left", p.getBoolean("fab_left", false));
        if (p.contains("fab_y")) m.put("fab_y", p.getFloat("fab_y", 0));
        return m;
    }

    /**
     * Where this frame lies in its parent, the window (the Home's root, or the preview's stage, which stands for it): this
     * frame fills it but for the bars' room, its padding or this frame's margins.
     */
    private ButtonPlace.Window window(int heightPx) {
        View parent = (View) getParent();
        MarginLayoutParams lp = (MarginLayoutParams) getLayoutParams();
        int top = parent.getPaddingTop() + lp.topMargin, bottom = lp.bottomMargin + parent.getPaddingBottom();
        return new ButtonPlace.Window(Math.round(top / d), Math.round((top + heightPx + bottom) / d),
                getLayoutDirection() == LAYOUT_DIRECTION_RTL);
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w), height = MeasureSpec.getSize(h);
        if (width > 0 && height > 0) {
            Magnets.Area a = new Magnets.Area((int) (width / d), (int) (height / d), on("alpha"), getLayoutDirection() == LAYOUT_DIRECTION_RTL);
            PlacementKey key = built < 0 ? null : PlacementKey.of(a, built, letters, lettersRead);
            if (key == null || !key.equals(placedFor)) { // a clock tick, a badge or the player row measure again: same places
                placedFor = key;
                place(a, width, height);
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

    /** The size a part has now, inside its limits: a player above its {@link #maxSize} draws that one's group (252 D5). */
    int size(Bricks.Spec s) {
        return Bricks.clampSize(s, p.getInt(s.ksize(), s.sdef()));
    }

    /** Where the size's + stops here: the player's is {@link MediaLayout#maxSize} of its room (issues 234, 252). */
    int maxSize(Bricks.Spec s) {
        return s.id().equals("media") ? MediaLayout.maxSize(Magnets.mediaRoom(area)) : s.smax();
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
            case "media": { // the player, its title's line in the Home's face as the events' (D4), the music apps' row under it
                float line = linePx(events.face, 15 * MediaLayout.group(size, Magnets.mediaRoom(area)).text()) / d;
                return new int[]{Magnets.mediaWidth(area, size),
                        Magnets.mediaHeight(area, size, line) + (p.getBoolean("music_on_headset", true) ? MediaLayout.at(size).row() : 0)};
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
        Paint.FontMetrics m = paint(getResources(), face, sp).getFontMetrics();
        return (int) Math.ceil((padded ? m.bottom - m.top : m.descent - m.ascent) / d);
    }

    /** px of one line of text in this face at this size as a {@link Ui#fixedLine} lays it out: whole-pixel ascent to descent. */
    private int linePx(Typeface face, float sp) {
        return linePx(getResources(), face, sp);
    }

    /** The same for a view that draws such a line itself (the player's title: 252 D4). */
    static int linePx(android.content.res.Resources r, Typeface face, float sp) {
        Paint.FontMetricsInt m = paint(r, face, sp).getFontMetricsInt();
        return m.descent - m.ascent;
    }

    private static Paint paint(android.content.res.Resources r, Typeface face, float sp) {
        Paint paint = new Paint();
        paint.setTypeface(face);
        paint.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, sp, r.getDisplayMetrics()));
        return paint;
    }

    /**
     * The boxes from the settings. Once (a new install, an update, an old backup, in a portrait area, with the apps'
     * letters known) the start arrangement is saved, sizes included. After that a layout only draws: parts that touch, a
     * part switched on later or an area that changed (a rotation, the keyboard) are settled for the drawing, and the saved
     * places stay as the user left them; only Customize writes them (review 184 D2).
     */
    private void place(Magnets.Area a, int widthPx, int heightPx) {
        area = a;
        Bricks.Spec[] specs = Bricks.of();
        List<Magnets.Box> placed;
        if (!p.getBoolean(PLACED, false)) {
            Magnets.Start s = start(a, false);
            placed = s.boxes();
            if (Magnets.keepsStart(a, lettersRead || !on("alpha"), held())) {
                SharedPreferences.Editor save = p.edit().putBoolean(PLACED, true).putBoolean(MEDIA_CENTRED, true);
                for (int i = 0; i < specs.length; i++) save.putInt(specs[i].ksize(), s.sizes()[i]);
                for (Magnets.Box b : placed) save.putInt(Bricks.find(b.id()).kx(), b.x()).putInt(Bricks.find(b.id()).ky(), b.y());
                starting = true;
                try { save.apply(); } finally { starting = false; }
            }
        } else {
            centreMedia(a);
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
        placeButton(widthPx, heightPx);
    }

    /** Whether a finger holds a pulled size in Customize: the layout only draws (issue 062). */
    private boolean held() {
        return p instanceof HeldPrefs h && h.holds();
    }

    /**
     * Issue 250, once after the update, at a portrait layout (the Home's or the preview's: they read the same settings, so
     * they agree): a player at the old start or at the edge comes back centred; an x chosen by hand stays; the taller
     * player keeps its bottom (252 D3). Not an undo step.
     */
    private void centreMedia(Magnets.Area a) {
        if (p.getBoolean(MEDIA_CENTRED, false) || !Magnets.keepsStart(a, true, held())) return;
        SharedPreferences.Editor e = p.edit().putBoolean(MEDIA_CENTRED, true);
        String kx = MediaRow.SPEC.kx(), ky = MediaRow.SPEC.ky();
        int size = size(MediaRow.SPEC);
        int[] f = foot("media", size);
        if (p.contains(kx)) e.putInt(kx, Magnets.upgradeMediaX(p.getInt(kx, 0), a, size));
        if (p.contains(ky) && f != null)
            e.putInt(ky, Magnets.upgradeMediaY(p.getInt(ky, 0), size, p.getBoolean("music_on_headset", true), f[1]));
        starting = true;
        try { e.apply(); } finally { starting = false; }
    }

    /**
     * An editor for Customize's changes: while the start was never saved (Settings opened first in a landscape area),
     * the places drawn now are saved with it, so the change is not lost to a start arrangement later.
     */
    SharedPreferences.Editor keep() {
        SharedPreferences.Editor e = p.edit();
        if (p.getBoolean(PLACED, false)) return e;
        e.putBoolean(PLACED, true).putBoolean(MEDIA_CENTRED, true);
        for (Bricks.Spec s : Bricks.of()) e.putInt(s.ksize(), size(s));
        for (Magnets.Box b : boxes) e.putInt(Bricks.find(b.id()).kx(), b.x()).putInt(Bricks.find(b.id()).ky(), b.y());
        return e;
    }

    /** True while the start arrangement saved by a layout is applied: not the user's change, so not an undo step (issue 062). */
    boolean starting;

    /** Player size or music-apps switch: persist the settled places so Home and Undo agree. */
    void keepMediaPlace() {
        if (area.w() == 0) return;
        List<Magnets.Box> moved = mediaReflow(boxes);
        SharedPreferences.Editor e = keep();
        for (Magnets.Box b : moved) e.putInt(Bricks.find(b.id()).kx(), b.x()).putInt(Bricks.find(b.id()).ky(), b.y());
        e.apply();
        boxes = moved;
    }

    /** The boxes once the player takes its height in the settings now, from {@code boxes}: only the parts below it move. */
    List<Magnets.Box> mediaReflow(List<Magnets.Box> boxes) {
        List<Magnets.Box> before = new ArrayList<>(boxes);
        if (buttonBox != null) before.add(buttonBox); // the button, a wall: settled around, never moved
        if (Magnets.find(before, "media").isEmpty() && on("media")) {
            Bricks.Spec s = Bricks.find("media");
            Magnets.Box at = Magnets.find(start(area, false).boxes(), "media").orElse(null);
            if (at != null) before.add(new Magnets.Box("media", p.getInt(s.kx(), at.x()), p.getInt(s.ky(), at.y()), at.w(), 0));
        }
        int[] f = foot("media", size(MediaRow.SPEC));
        int height = f == null ? 0 : f[1];
        return Magnets.reflow(before, "media", height, area).stream()
                .filter(b -> !b.id().equals(Magnets.BUTTON)).collect(Collectors.toList()); // Stream.toList is API 34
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
    /** Set once the player's saved x is of the centred player (issue 250): the start saved since, or the update's one move done. */
    static final String MEDIA_CENTRED = "m_media_centred";

    /**
     * Each view on its box, by its left margin: a start margin changed after the first layout would not be resolved again
     * (the favourites stayed at 0, CI 47182074052). x counts from the start edge, so left-hand use mirrors it. Sizes round
     * up: rows and badges laid out in whole pixels never lose one.
     */
    private void apply(int widthPx) {
        for (Map.Entry<String, View> e : parts.entrySet()) put(e.getValue(), find(e.getKey()), widthPx);
        if (alpha != null) {
            Magnets.Box b = find("alpha");
            float was = alpha.topPx;
            alpha.topPx = b == null ? Float.NaN : b.y() * d;
            if (Float.compare(was, alpha.topPx) != 0) alpha.invalidate();
        }
    }

    /** A view on its box (none: 0 by 0); whether it changed. */
    private boolean put(View v, Magnets.Box b, int widthPx) {
        LayoutParams lp = (LayoutParams) v.getLayoutParams();
        Rect r = b == null ? new Rect() : px(b, widthPx);
        if (b != null && b.id().equals("media")) r.inset(-v.getPaddingLeft(), -v.getPaddingTop()); // its glow's room (part)
        if (lp.width == r.width() && lp.height == r.height() && lp.leftMargin == r.left && lp.topMargin == r.top) return false;
        lp.width = r.width();
        lp.height = r.height();
        lp.leftMargin = r.left;
        lp.topMargin = r.top;
        return true;
    }

    /** A box in px of this frame, {@code widthPx} wide: x counts from the start edge, so left-hand use mirrors it. */
    Rect px(Magnets.Box b, int widthPx) {
        int w = (int) Math.ceil(b.w() * d), h = (int) Math.ceil(b.h() * d), x = Math.round(b.x() * d), y = Math.round(b.y() * d);
        int left = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? widthPx - x - w : x;
        return new Rect(left, y, left + w, y + h);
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
