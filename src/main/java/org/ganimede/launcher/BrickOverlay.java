package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.ButtonPlace;
import org.ganimede.launcher.core.ButtonSize;
import org.ganimede.launcher.core.Magnets;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The editing layer over the preview's Home area: concept B "Magneti" (issue 184, design/anteprima-magneti.html). A tap
 * picks a part: a green outline and a small round handle at its bottom end. A drag moves it on the 4 dp grid with
 * {@link Magnets#drag}: green guides where it clings, the part in the way in red, a dashed box where it will land. The
 * handle sizes it until a neighbour or the edge stops it. Its marks are real views with ids, laid over the parts' boxes.
 */
final class BrickOverlay extends FrameLayout {
    /** OFF: plain miniature; PICK: tap a part; EDIT: move/size parts; BUTTON: edit only the button. */
    static final int OFF = 0, PICK = 1, EDIT = 2, BUTTON = 3;
    /** The prototype's colours: the selection and guides, and a part in the way. */
    private static final int GREEN = 0xFFA8DC76, RED = 0xFFFF6B6B;
    /** Units of size per dp the handle travels, the prototype's k (clock, line, events, player, favourites, alphabet). */
    private static final Map<String, Float> PULL = Map.of("clock", 1f, "line", .12f, "event", .12f, "media", .12f, "apps", .5f, "alpha", .1f);

    int mode = OFF;
    String selected = Brick.SCREEN;
    /** How much the preview is shrunk: the handle's touch area stays 48 dp on screen. */
    float scale = 1;
    /** A setting changed (redraw the preview); a gesture ended on this part (show its controls). */
    Runnable onChange;
    Consumer<String> onPicked;
    /** What the hint line under the preview says now. */
    Consumer<String> onHint;
    /** A drag or a pull of the handle ended: its changes are one undo step. */
    Runnable onEnd;

    /** The button is edited on its own page, using the same outline and size grip. */
    View button;
    private boolean buttonHeld;

    /** The settings the preview draws: a pulled size is held there while the finger is down, and saved at its lift. */
    private final HeldPrefs p;
    private final MagnetFrame home;
    private final float d;
    private final View outline, handle, land, guideX, guideY;
    private final List<View> red = new ArrayList<>();
    private Magnets.Box held, from;
    /** The boxes at the finger's down: the player's pull moves the parts below from there. */
    private List<Magnets.Box> down = List.of();
    private boolean sizing, moved;
    private float downX, downY;
    private int size0;
    /** The dragged view's translation before the drag: the alphabet's letters already sit on their box by it. */
    private float baseY;
    private Magnets.Drag drag;

    BrickOverlay(Context c, HeldPrefs p, MagnetFrame home) {
        super(c);
        this.p = p;
        this.home = home;
        d = getResources().getDisplayMetrics().density;
        outline = mark(R.id.magnet_outline, null);
        GradientDrawable o = new GradientDrawable();
        o.setStroke(px(2), GREEN);
        o.setCornerRadius(px(12));
        outline.setBackground(o);
        land = mark(R.id.magnet_land, null);
        GradientDrawable l = new GradientDrawable();
        l.setColor(0x33A8DC76);
        l.setStroke(px(3), GREEN, px(9), px(6));
        l.setCornerRadius(px(10));
        land.setBackground(l);
        guideX = mark(R.id.magnet_guide_x, null);
        guideY = mark(R.id.magnet_guide_y, null);
        guideX.setBackgroundColor(GREEN);
        guideY.setBackgroundColor(GREEN);
        handle = mark(R.id.magnet_handle, new Grip(c));
        setWillNotDraw(true);
    }

    private int px(float dp) { return Math.round(dp * d); }

    private View mark(int id, View v) {
        if (v == null) v = new View(getContext());
        v.setId(id);
        v.setVisibility(GONE);
        v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(v, new LayoutParams(0, 0, android.view.Gravity.TOP | android.view.Gravity.LEFT)); // placed by left margins, mirrored by rect()
        return v;
    }

    /** The prototype's handle: a green dot with a dark ring and a corner mark, 40 of the Home's 412 wide. */
    private final class Grip extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Grip(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas c) {
            float r = dot(), cx = getWidth() / 2f, cy = getHeight() / 2f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF1B1B1F);
            c.drawCircle(cx, cy, r, paint);
            paint.setColor(GREEN);
            c.drawCircle(cx, cy, r * 16 / 20, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(r * 3 / 20);
            paint.setColor(0xFF1B1B1F);
            float a = r * 11 / 20 - r / 2, mirror = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? -1 : 1;
            c.drawLine(cx + mirror * a, cy - r / 2 + a, cx + mirror * a, cy + a, paint);
            c.drawLine(cx - mirror * r / 2 + mirror * a, cy + a, cx + mirror * a, cy + a, paint);
        }
    }

    /** The handle's drawn dot's radius, px: 20 of the Home's 412 wide. */
    private float dot() { return home.getWidth() * 20f / 412; }

    /** Where a box is in this layer, in px: x counts from the start edge, so left-hand use mirrors it. */
    private RectF rect(Magnets.Box b) {
        float l = rtl() ? getWidth() - (b.x() + b.w()) * d : b.x() * d;
        float top = b.y() * d + areaTop();
        return new RectF(l, top, l + b.w() * d, top + b.h() * d);
    }

    /** px from this layer's top to the Home area's: on the button's page the layer covers the status bar too. */
    private float areaTop() { return home.getTop() - getTop(); }

    /** The button as drawn (it is a child of the Home area), in this layer. */
    private RectF buttonRect() {
        float l = home.getLeft() - getLeft() + button.getX(), t = areaTop() + button.getY();
        return new RectF(l, t, l + button.getWidth(), t + button.getHeight());
    }

    private boolean rtl() { return getLayoutDirection() == LAYOUT_DIRECTION_RTL; }

    private static void put(View v, RectF r) {
        LayoutParams lp = (LayoutParams) v.getLayoutParams();
        int l = Math.round(r.left), t = Math.round(r.top), w = Math.round(r.width()), h = Math.round(r.height());
        v.setVisibility(VISIBLE);
        if (lp.leftMargin == l && lp.topMargin == t && lp.width == w && lp.height == h) return;
        lp.leftMargin = l;
        lp.topMargin = t;
        lp.width = w;
        lp.height = h;
        v.setLayoutParams(lp);
    }

    private static RectF grown(RectF r, float by) {
        return new RectF(r.left - by, r.top - by, r.right + by, r.bottom + by);
    }

    /** The preview laid its parts out again: the outline and the handle follow the picked one. */
    void placed() {
        if (mode == BUTTON) {
            if (button.getVisibility() != VISIBLE) {
                outline.setVisibility(GONE);
                handle.setVisibility(GONE);
                return;
            }
            RectF r = grown(buttonRect(), px(6));
            put(outline, r);
            placeHandle(r.left, r.top);
            return;
        }
        Magnets.Box b = mode == EDIT ? home.find(selected) : null;
        if (b == null || held != null && moved && !sizing) {
            outline.setVisibility(GONE);
            handle.setVisibility(GONE);
            return;
        }
        RectF r = grown(rect(b), px(6));
        put(outline, r);
        // Its 48 dp touch area stays whole inside the Home area, even for a part at the edge (review 184 D13).
        placeHandle(rtl() ? r.left : r.right, r.bottom);
    }

    private void placeHandle(float cx, float cy) {
        float[] r = ButtonPlace.handle(cx / d, cy / d, getWidth() / d, getHeight() / d, scale);
        put(handle, new RectF(r[0] * d, r[1] * d, r[2] * d, r[3] * d));
        handle.invalidate();
    }

    /**
     * The part under a finger: the smallest box it is in, else the smallest within 10 dp on screen. The alphabet only
     * where no other part is: the clock, the line and the events lying on it take the touch (spec 9).
     */
    private Magnets.Box hit(float x, float y) {
        Magnets.Box best = smallest(x, y, 0);
        return best != null ? best : smallest(x, y, px(10) / scale);
    }

    private Magnets.Box smallest(float x, float y, float reach) {
        Magnets.Box best = null;
        for (Magnets.Box b : home.boxes) {
            if (!grown(rect(b), reach).contains(x, y)) continue;
            if (best != null && b.id().equals("alpha") != best.id().equals("alpha")) { if (best.id().equals("alpha")) best = b; continue; }
            if (best == null || (long) b.w() * b.h() < (long) best.w() * best.h()) best = b;
        }
        return best;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (mode == OFF) return false;
        if (mode == BUTTON && (buttonHeld || e.getActionMasked() == MotionEvent.ACTION_DOWN && (buttonGrip(e) ||
                buttonRect().contains(e.getX(), e.getY()))))
            return buttonTouch(e, buttonGrip(e));
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                // On a part only the dot takes the handle: its 48 dp area covered most of a small part (giro 3, defect 2).
                sizing = mode == EDIT && handle.getVisibility() == VISIBLE && Magnets.grips(x - (handle.getLeft() + handle.getRight()) / 2f,
                        y - (handle.getTop() + handle.getBottom()) / 2f, handle.getWidth() / 2f, dot(), smallest(x, y, 0) != null);
                held = sizing ? home.find(selected) : hit(x, y);
                from = held;
                down = home.boxes;
                if (held != null) size0 = home.size(Bricks.find(held.id()));
                moved = false;
                downX = x;
                downY = y;
                if (mode == EDIT) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (mode != EDIT || held == null) return true;
                if (!moved && Math.hypot(x - downX, y - downY) < px(6) / scale) return true; // the prototype's 6 dp, on screen
                if (!moved) {
                    moved = true;
                    selected = held.id();
                    View v = view(held.id());
                    baseY = v == null ? 0 : v.getTranslationY();
                    placed();
                }
                int dx = Math.round((rtl() ? downX - x : x - downX) / d), dy = Math.round((y - downY) / d);
                if (sizing) pull(dx, dy); else move(dx, dy);
                return true;
            }
            case MotionEvent.ACTION_UP: {
                boolean wasMoved = moved, wasSizing = sizing;
                Magnets.Box was = held;
                if (moved && !sizing && drag != null) drop();
                if (sizing) savePull();
                end();
                if (!wasMoved) performClick(); // a tap picks: announced like any click
                if (wasMoved && onEnd != null) onEnd.run();
                if (onPicked != null && (mode != BUTTON || was != null))
                    onPicked.accept(wasMoved || wasSizing ? selected : was == null ? Brick.SCREEN : was.id());
                if (!wasMoved && was == null && mode == EDIT && onHint != null) onHint.accept(null); // a tap on nothing: the idle hint
                return true;
            }
            case MotionEvent.ACTION_CANCEL: // as a drag cancelled is not dropped, a pull cancelled is not saved
                if (p.drop() && onChange != null) onChange.run();
                if (moved && onEnd != null) onEnd.run();
                end();
                return true;
        }
        return true;
    }

    /** The grip can overlap the button's 48 dp mark; both touch paths must recognise the same dot. */
    boolean buttonGrip(MotionEvent e) {
        if (handle.getVisibility() != VISIBLE) return false;
        int[] at = new int[2];
        handle.getLocationOnScreen(at);
        float x = e.getRawX() - at[0] - handle.getWidth() * scale / 2,
                y = e.getRawY() - at[1] - handle.getHeight() * scale / 2;
        button.getLocationOnScreen(at);
        boolean inside = e.getRawX() >= at[0] && e.getRawX() <= at[0] + button.getWidth() * scale &&
                e.getRawY() >= at[1] && e.getRawY() <= at[1] + button.getHeight() * scale;
        return Magnets.grips(x, y, handle.getWidth() * scale / 2, dot() * scale, inside);
    }

    /** Raw deltas work both on the miniature and on its unscaled, accessible button mark. */
    boolean buttonTouch(MotionEvent e, boolean grip) {
        if (button.getVisibility() != VISIBLE || home.buttonBox() == null) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                sizing = grip;
                buttonHeld = true;
                moved = false;
                downX = e.getRawX();
                downY = e.getRawY();
                from = home.buttonBox();
                size0 = from.w();
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!buttonHeld) return false;
                float dx = (e.getRawX() - downX) / scale, dy = (e.getRawY() - downY) / scale;
                if (!moved && Math.hypot(dx, dy) < px(6) / scale) return true;
                moved = true;
                if (sizing) {
                    int want = ButtonSize.pull(size0, dy / d);
                    if (want != QuickButton.sizeDp(p)) button(ButtonPlace.resize(home.buttonBox(), want, home.boxes, home.area));
                } else {
                    drag = QuickButton.drag(button, from, dx, dy);
                    marks(drag.at());
                    placed();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: { // as for the parts, a gesture cancelled saves nothing: the button goes back (user, 6/12)
                if (!buttonHeld) return false;
                boolean up = e.getActionMasked() == MotionEvent.ACTION_UP;
                if (up && moved && !sizing && drag != null) QuickButton.drop(button, p, drag);
                SharedPreferences.Editor kept = up && p.holds() ? p.into(p.edit()) : null;
                p.drop();
                if (kept != null) kept.apply(); // while still held: one undo step, at onEnd
                boolean changed = moved;
                buttonHeld = false;
                end(); // sizing off too: left on, Customize's − and + (resize) would only hold their size
                if (onChange != null) onChange.run();
                if (changed && onEnd != null) onEnd.run();
                if (!changed && up) performClick();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean performClick() { // lint: a view that handles touches says its click
        return super.performClick();
    }

    /** The view that draws a part: it follows the finger and dims while it is over another. */
    private View view(String id) {
        return id.equals("alpha") ? home.alpha : home.parts.get(id);
    }

    private void move(int dx, int dy) {
        drag = Magnets.drag(home.walls(), from, dx, dy, home.area, home.size(MediaRow.SPEC));
        Magnets.Box me = drag.at();
        View v = view(me.id());
        if (v != null) {
            v.setTranslationX((rtl() ? -1 : 1) * (me.x() - from.x()) * d);
            v.setTranslationY(baseY + (me.y() - from.y()) * d);
            v.setAlpha(drag.blockers().isEmpty() ? .8f : .45f);
        }
        marks(me);
    }

    /** What a drag shows (a part's or the button's): the guides, the parts in the way in red, the landing place and the hint. */
    private void marks(Magnets.Box me) {
        guides(me);
        for (View r : red) r.setVisibility(GONE);
        for (int i = 0; i < drag.blockers().size(); i++) put(redMark(i), grown(rect(drag.blockers().get(i)), px(3)));
        if (drag.blockers().isEmpty()) {
            land.setVisibility(GONE);
            String to = drag.to() == null ? "" : drag.to().equals(Magnets.CENTRE) ? " · " + tr("at the centre")
                    : " · " + tr("snapped to") + " «" + name(drag.to()) + "»";
            hint("x " + me.x() + " · y " + me.y() + " dp" + to);
        } else {
            put(land, grown(rect(drag.land()), px(4)));
            hint(String.format(tr("Taken by «%s»: release it and it goes to the nearest free spot."), name(drag.blockers().get(0).id())));
        }
    }

    private void guides(Magnets.Box me) {
        guideX.setVisibility(GONE);
        guideY.setVisibility(GONE);
        Magnets.Box o = drag.to() == null || drag.to().equals(Magnets.CENTRE) ? null : wall(drag.to());
        float w = px(2);
        if (drag.guideX() != Magnets.NONE) {
            float at = rtl() ? getWidth() - drag.guideX() * d : drag.guideX() * d;
            float top = o == null ? 0 : (Math.min(me.y(), o.y()) - 8) * d + areaTop(), bottom = o == null ? getHeight() : (Math.max(me.bottom(), o.bottom()) + 8) * d + areaTop();
            put(guideX, new RectF(at - w / 2, top, at + w / 2, bottom));
        }
        if (drag.guideY() != Magnets.NONE) {
            float at = drag.guideY() * d + areaTop();
            RectF a = rect(me), b = o == null ? new RectF(0, 0, getWidth(), 0) : rect(o);
            put(guideY, new RectF(Math.min(a.left, b.left) - px(8), at - w / 2, Math.max(a.right, b.right) + px(8), at + w / 2));
        }
    }

    private View redMark(int i) {
        while (red.size() <= i) {
            View v = mark(red.isEmpty() ? R.id.magnet_red : View.NO_ID, null);
            GradientDrawable g = new GradientDrawable();
            g.setColor(0x33FF6B6B);
            g.setStroke(px(3), RED);
            g.setCornerRadius(px(8));
            v.setBackground(g);
            red.add(v);
        }
        return red.get(i);
    }

    /** The drop: the part goes where the dashed box (or its own spot) is; the others never move. */
    private void drop() {
        Magnets.Box to = drag.land();
        Bricks.Spec s = Bricks.find(to.id());
        if (to.x() != from.x() || to.y() != from.y()) {
            home.keep().putInt(s.kx(), to.x()).putInt(s.ky(), to.y()).apply();
            hint(tr("Done"));
        }
        if (onChange != null) onChange.run();
    }

    /** The handle: the size follows the finger in the part's steps, as long as Magnets lets each step through. */
    private void pull(int dx, int dy) {
        Bricks.Spec s = Bricks.find(held.id());
        int want = size0 + Math.round((dx + dy) / 2f * PULL.get(s.id()) / s.sstep()) * s.sstep();
        resize(s, want);
    }

    /**
     * Sizes the picked part toward {@code want}, one step at a time; says how far it went or who stopped it. Under a finger
     * on the handle the size is only held (drawn), and saved once at the lift (savePull).
     */
    void resize(Bricks.Spec s, int want) {
        Magnets.Box b = home.find(s.id());
        if (b == null) return;
        // a player above the + limit (a backup from a wider phone) is not shrunk by a +
        int max = Math.max(home.maxSize(s), home.size(s));
        Magnets.Sized r = Magnets.size(home.walls(), b, home.size(s), want, s.smin(), max, s.sstep(), v -> home.foot(s.id(), v), home.area);
        if (r.size() != home.size(s)) {
            hold(s, r, sizing ? down : home.boxes);
            if (!sizing) save(s);
            if (onChange != null) onChange.run();
        }
        if (r.stop() != null) blocked(r.stop());
        else hint(tr(s.title()) + ": " + r.size() + s.unit());
    }

    /**
     * Holds a part's size; for the player also the places of the parts below it, moved by its change in height from where
     * they were in {@code was} (the boxes at the finger's down), as − and + move them (review 062, defect 4), and its own
     * x, which a centred player changes to stay centred (252 D1).
     */
    private void hold(Bricks.Spec s, Magnets.Sized r, List<Magnets.Box> was) {
        p.hold(s.ksize(), r.size());
        if (!s.id().equals("media")) return;
        for (Magnets.Box b : home.mediaReflow(was)) {
            Bricks.Spec o = Bricks.find(b.id());
            p.hold(o.kx(), b.x());
            p.hold(o.ky(), b.y());
        }
        p.hold(s.kx(), r.box().x());
    }

    /** The finger lifted off the handle: what is held is saved while the pull still counts as going on (one undo step, at onEnd). */
    private void savePull() {
        if (held != null) save(Bricks.find(held.id())); // nothing was pulled: resize holds only for a held part
    }

    /** Writes the size held, and the places it moved, in one edit. */
    private void save(Bricks.Spec s) {
        if (!p.holds()) return;
        SharedPreferences.Editor e = p.into(home.keep());
        if (s.id().equals("clock")) e.remove(Bricks.CLOCK_CHOSEN); // the size chosen is this one now
        p.drop();
        e.apply();
    }

    /** One arrow of the sheet: 4 dp, unless it makes a contact new or bigger. */
    void nudge(int dx, int dy) {
        Magnets.Box b = home.find(selected);
        if (b != null) moveTo(b, b.at(b.x() + dx * Magnets.GRID, b.y() + dy * Magnets.GRID));
    }

    /** The picked part back where the start arrangement puts it, its size kept; refused like any move that makes a contact new. */
    void restore() {
        Magnets.Box b = home.find(selected);
        if (b == null) return;
        for (Magnets.Box s : home.start(home.area, false).boxes()) if (s.id().equals(b.id())) moveTo(b, b.at(s.x(), s.y()));
    }

    /** "Align": the picked part to the start limit (0), the centre (1) or the end limit (2) of its row. */
    void align(int where) {
        Magnets.Box b = home.find(selected);
        if (b == null) return;
        if (rtl()) where = 2 - where; // Left and Right are the screen's: in left-hand use the start edge is the right one
        int end = Magnets.end(b.id(), home.area) - b.w();
        moveTo(b, b.at(where == 0 ? Magnets.begin(b.id(), home.area) : where == 2 ? Magnets.down(end) : Magnets.centre(b, home.area, home.size(MediaRow.SPEC)), b.y()));
    }

    /** Whether a drag or a pull is going on: its changes become one undo step when it ends. */
    boolean busy() { return (held != null || buttonHeld) && moved; }

    private void moveTo(Magnets.Box b, Magnets.Box to) {
        String stop = Magnets.refuses(home.walls(), b, to, home.area);
        if (stop != null) { blocked(stop); return; }
        Bricks.Spec s = Bricks.find(to.id());
        home.keep().putInt(s.kx(), to.x()).putInt(s.ky(), to.y()).apply();
        hint("x " + to.x() + " · y " + to.y() + " dp");
        if (onChange != null) onChange.run();
    }

    /** A step of the button (an arrow, + or −, the dot): saved and drawn, or refused and said as a part's. */
    void button(ButtonPlace.Change c) {
        if (c.stop() != null) blocked(c.stop());
        if (c.patch().isEmpty()) return;
        if (buttonHeld && sizing) c.patch().forEach((k, v) -> p.hold(k, (Integer) v)); // the dot pulled: drawn now, saved once at the lift
        else Prefs.apply(p, c.patch());
        if (onChange != null) onChange.run();
    }

    /** A change refused: the part that stopped it flashes red for 700 ms and the hint names it. */
    private void blocked(String by) {
        if (by.equals(Magnets.BORDER)) { hint(tr("Screen edge")); return; }
        hint(String.format(tr("Blocked: it would touch «%s». Nothing overlaps."), name(by)));
        Magnets.Box b = wall(by);
        if (b == null) return;
        View v = redMark(0);
        put(v, grown(rect(b), px(3)));
        removeCallbacks(clearRed);
        postDelayed(clearRed, 700);
    }

    private final Runnable clearRed = () -> { if (held == null) for (View r : red) r.setVisibility(GONE); };

    private void end() {
        if (held != null) {
            View v = view(held.id());
            if (v != null && moved && !sizing) { v.setAlpha(1); v.setTranslationX(0); v.setTranslationY(baseY); }
        }
        held = null;
        drag = null;
        sizing = moved = false;
        for (View v : new View[]{land, guideX, guideY}) v.setVisibility(GONE);
        for (View r : red) r.setVisibility(GONE);
        placed();
    }

    private void hint(String s) {
        if (onHint != null) onHint.accept(s);
    }

    private String tr(String s) {
        return T.t(getContext(), s);
    }

    private String name(String id) {
        return tr(id.equals(Magnets.BUTTON) ? "Ganimede button" : Bricks.find(id).title());
    }

    /** A part's box or the button's, null when there is none. */
    private Magnets.Box wall(String id) {
        return Magnets.find(home.walls(), id).orElse(null);
    }
}
