package org.ganimede.launcher;

import org.ganimede.launcher.core.Badge;
import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.FavouriteRow;
import org.ganimede.launcher.core.Magnets;
import org.ganimede.launcher.core.Wave;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The Home area with its parts at absolute places (issue 184): each part is a fixed box (its largest footprint) at the
 * place saved by Customize, or at the start arrangement while none is saved. The Home and its preview are both one of
 * these, so they always agree. Boxes never touch (Magnets.settle); the content of a box fits itself inside it.
 */
final class MagnetFrame extends FrameLayout {
    /** dp per sp of the prototype's widths: the line, the events and the player (design/anteprima-magneti.html). */
    static final int LINE_W = 110, LINE_SP = 16, EVENT_W = 189, EVENT_SP = 16, MEDIA_W = 297, MEDIA_SP = 15;
    /** The events reserve three full rows. */
    static final int EVENT_ROWS = 3;

    private final SharedPreferences p;
    private final float d;
    /** Each part's view, by its id in {@link Magnets#IDS}; the alphabet draws outside this frame (over the whole area). */
    final Map<String, View> parts = new LinkedHashMap<>();
    ClockView clock;
    DateWeatherLine line;
    ViewGroup favourites;
    AlphabetView alpha;
    /** The boxes of the last measure, in dp, and the area they were placed in. */
    List<Magnets.Box> boxes = List.of();
    Magnets.Area area = new Magnets.Area(0, 0);
    /** Told after each measure: where the parts are now. */
    Consumer<List<Magnets.Box>> onPlaced;

    MagnetFrame(Context c, SharedPreferences p) {
        super(c);
        this.p = p;
        d = getResources().getDisplayMetrics().density;
    }

    /** Adds a part's view at the top start corner; its box comes at the next measure. */
    void part(String id, View v) {
        parts.put(id, v);
        addView(v, new LayoutParams(0, 0, Gravity.TOP | Gravity.START));
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w), height = MeasureSpec.getSize(h);
        if (width > 0 && height > 0) place(new Magnets.Area((int) (width / d), (int) (height / d)));
        super.onMeasure(w, h);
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
                    || p.getBoolean("music_on_headset", true) && !p.getStringSet("music_apps", java.util.Set.of()).isEmpty();
            case "alpha": return alpha != null && p.getBoolean("alpha_home", true);
            default: return true;
        }
    }

    /** A part's box {w, h} in dp at a size, or null while it is off. */
    int[] foot(String id, int size) {
        if (!on(id)) return null;
        switch (id) {
            case "clock": return clock.box(size / 70f, Math.round((area.w() - 2 * Magnets.EDGE) * d));
            case "line": return new int[]{wide(LINE_W, LINE_SP, size), text(line.date.getTypeface(), size) + 8};
            case "event": return new int[]{wide(EVENT_W, EVENT_SP, size), EVENT_ROWS * EventSection.rowDp(text(Typeface.DEFAULT, size))};
            case "media": {
                int h = MediaRow.heightDp(text(Typeface.DEFAULT_BOLD, size * 22f / Bricks.find("media").sdef()));
                if (p.getBoolean("music_on_headset", true) && !p.getStringSet("music_apps", java.util.Set.of()).isEmpty()) h += MediaRows.MUSIC_ROW_DP;
                return new int[]{wide(MEDIA_W, MEDIA_SP, size), h};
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

    /** The favourites: their rows (all of them, up to the share of the screen chosen), as wide as the icons or up to the alphabet with names. */
    private int[] apps(int icon) {
        int gap = p.getInt("fav_gap", 8), rows = 0;
        boolean names = !p.getBoolean("hide_labels", false);
        for (int i = 0; favourites != null && i < favourites.getChildCount(); i++) if (favourites.getChildAt(i).getVisibility() != GONE) rows++;
        int row = FavouriteRow.rowHeightDp(icon, gap);
        if (names) row = Math.max(row, text(Typeface.DEFAULT_BOLD, 22 * p.getInt("label_scale", 100) / 100f) + Badge.OVERHANG_DP + gap);
        int h = rows * row;
        if (rows == 0 && favourites != null && favourites.getChildCount() > 0) { // the hint that says how to fill the column
            View hint = favourites.getChildAt(0);
            hint.measure(MeasureSpec.makeMeasureSpec(Math.round(appsWidth(icon, names) * d), MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED);
            h = (int) Math.ceil(hint.getMeasuredHeight() / d);
        }
        return new int[]{appsWidth(icon, names), Math.max(Bricks.TARGET, Math.min(h, area.h() * p.getInt("list_apps_h", 58) / 100))};
    }

    private int appsWidth(int icon, boolean names) {
        return names ? area.w() - Magnets.BAND - Magnets.EDGE - Magnets.START_X : icon + 2 + Badge.OVERHANG_DP;
    }

    private static int wide(int w, int sp, int size) {
        return Math.round((float) w * size / sp);
    }

    /** dp of one line of text in this face at this size, without font padding. */
    private int text(Typeface face, float sp) {
        Paint paint = new Paint();
        paint.setTypeface(face);
        paint.setTextSize(sp * getResources().getDisplayMetrics().scaledDensity);
        Paint.FontMetrics m = paint.getFontMetrics();
        return (int) Math.ceil((m.descent - m.ascent) / d);
    }

    /** Every part's footprint at a size, for the Magnets rules. */
    Magnets.Foot feet() {
        return this::foot;
    }

    /** The boxes from the settings: the start arrangement once, then the saved places; parts that touch move to a free place. */
    private void place(Magnets.Area a) {
        area = a;
        Bricks.Spec[] specs = Bricks.of();
        SharedPreferences.Editor save = p.edit();
        boolean changed = false;
        List<Magnets.Box> placed;
        if (!p.getBoolean(PLACED, false)) {
            int[] sizes = new int[specs.length], mins = new int[specs.length], steps = new int[specs.length];
            for (int i = 0; i < specs.length; i++) { sizes[i] = size(specs[i]); mins[i] = specs[i].smin(); steps[i] = specs[i].sstep(); }
            Magnets.Start s = Magnets.start(a, sizes, mins, steps, feet());
            for (int i = 0; i < specs.length; i++) save.putInt(specs[i].ksize(), s.sizes()[i]);
            placed = s.boxes();
            save.putBoolean(PLACED, true);
            changed = true;
        } else {
            List<Magnets.Box> kept = new ArrayList<>(), fresh = new ArrayList<>();
            Magnets.Start start = null;
            for (Bricks.Spec s : specs) {
                int[] f = foot(s.id(), size(s));
                if (f == null) continue;
                if (p.contains(s.kx()) && p.contains(s.ky())) { kept.add(new Magnets.Box(s.id(), p.getInt(s.kx(), 0), p.getInt(s.ky(), 0), f[0], f[1])); continue; }
                if (start == null) start = startNow(a);
                for (Magnets.Box b : start.boxes()) if (b.id().equals(s.id())) fresh.add(b.sized(f[0], f[1])); // a part switched on later: where it starts
            }
            kept.addAll(fresh);
            placed = Magnets.settle(kept, a);
        }
        for (Magnets.Box b : placed) {
            Bricks.Spec s = Bricks.find(b.id());
            if (p.getInt(s.kx(), Integer.MIN_VALUE) != b.x() || p.getInt(s.ky(), Integer.MIN_VALUE) != b.y()) {
                save.putInt(s.kx(), b.x()).putInt(s.ky(), b.y());
                changed = true;
            }
        }
        if (changed) save.apply();
        boxes = placed;
        apply();
        if (onPlaced != null) onPlaced.accept(placed);
    }

    /** The start arrangement at today's sizes, without saving it. */
    Magnets.Start startNow(Magnets.Area a) {
        Bricks.Spec[] specs = Bricks.of();
        int[] sizes = new int[specs.length], mins = new int[specs.length], steps = new int[specs.length];
        for (int i = 0; i < specs.length; i++) { sizes[i] = specs[i].sdef(); mins[i] = specs[i].smin(); steps[i] = specs[i].sstep(); }
        return Magnets.start(a, sizes, mins, steps, feet());
    }

    /** Set once the parts have places: until then (a new install, an update, an old backup) they take the start arrangement. */
    static final String PLACED = "m_placed";

    /** Each view on its box; the alphabet's letters slide to its box's top. */
    private void apply() {
        for (Map.Entry<String, View> e : parts.entrySet()) {
            Magnets.Box b = find(e.getKey());
            LayoutParams lp = (LayoutParams) e.getValue().getLayoutParams();
            int w = b == null ? 0 : Math.round(b.w() * d), h = b == null ? 0 : Math.round(b.h() * d);
            int x = b == null ? 0 : Math.round(b.x() * d), y = b == null ? 0 : Math.round(b.y() * d);
            lp.width = w;
            lp.height = h;
            lp.setMarginStart(x);
            lp.topMargin = y;
        }
        if (alpha != null) {
            Magnets.Box b = find("alpha");
            float sp = getResources().getDisplayMetrics().scaledDensity;
            float top = Wave.geometry(alpha.count(), alpha.sizeSp * sp, area.h() * d, d)[2];
            alpha.setTranslationY(b == null ? 0 : b.y() * d - top);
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
        for (Magnets.Box b : boxes) if (b.id().equals(id)) return b;
        return null;
    }
}
