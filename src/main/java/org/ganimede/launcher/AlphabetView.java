package org.ganimede.launcher;

import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.Morph;
import org.ganimede.launcher.core.Wave;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.Collection;
import java.util.stream.Stream;

/**
 * The A–Z strip by the screen edge (right, or left in left-hand mode). Touch its letters to jump; a vertical drag from
 * the opposite edge is handed here by MainActivity after it clears touch slop, so rows underneath keep their actions.
 */
public class AlphabetView extends View {
    interface Listener {
        void onLetter(String letter);
    }

    static final String STAR = "☆";
    private String[] letters = {STAR};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d, sp;
    private float touchY = -1, lastY = -1, lastX = -1;
    private int picked = -1;
    Listener listener;
    Runnable onDoubleTap;
    int accent = Colors.ACCENT, color = 0xFFFFFFFF;
    boolean haptics = true, showLetters = true;
    /** Theme: letter size in sp (16 by default), distance of the column from the screen edge in dp. */
    float sizeSp = 12;
    private long lastTap;
    boolean oppositeEdgeDrag;
    private float progress; // 0..1, the wave grows in on touch and shrinks back on release
    private final android.animation.ValueAnimator grow = android.animation.ValueAnimator.ofFloat(0, 1);

    public AlphabetView(Context c) {
        super(c);
        d = getResources().getDisplayMetrics().density;
        sp = getResources().getDisplayMetrics().scaledDensity;
        paint.setTextAlign(Paint.Align.CENTER);
        setContentDescription(T.t(c, "Alphabet: touch and slide to jump to apps"));
        grow.setDuration(Morph.CLOSE_MS);
        grow.setInterpolator(Anim.EASE);
        grow.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
    }

    void setFace(Typeface face) { paint.setTypeface(face); }

    void setLetters(Collection<String> l) {
        letters = Stream.concat(Stream.of(STAR), l.stream()).toArray(String[]::new);
        requestLayout();
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        grow.cancel(); // a running wave would keep invalidating a view no longer on screen
        super.onDetachedFromWindow();
    }

    /** The parent's width, which this view always fills: its own is 0 until it was first shown. */
    private int width() {
        return ((View) getParent()).getWidth();
    }

    private boolean mirrored() {
        return getLayoutDirection() == LAYOUT_DIRECTION_RTL;
    }

    /** {text size, row step, column top}: the same numbers the Settings preview draws with. */
    /** px: where the letters start, from their part's box (issue 184); NaN: Wave's own place. The view itself never moves, so its touch column stays the whole height. */
    float topPx = Float.NaN;

    private float[] geometry() {
        float[] g = Wave.geometry(letters.length, sizeSp * sp, getHeight(), d);
        if (!Float.isNaN(topPx)) g[2] = topPx;
        return g;
    }

    private float textSize() { return geometry()[0]; }

    private float step() { return geometry()[1]; }

    /** Where the letters start and end (px in this view), for the Settings preview's brick. */
    float top() { return geometry()[2]; }

    float height() { return step() * letters.length; }

    /** The Home area whose clock, date and weather line and events may lie on the letters (issue 184, spec 9). */
    View passTo;
    /** The touch-down on such a part, while it is not yet a tap or a swipe. */
    private MotionEvent held;
    private boolean swiped;

    /** Gives a touch on a part over the letters to the part, in the Home area's coordinates. */
    private void pass(MotionEvent e) {
        int[] at = new int[2];
        passTo.getLocationOnScreen(at);
        MotionEvent copy = MotionEvent.obtain(e);
        copy.setLocation(e.getRawX() - at[0], e.getRawY() - at[1]);
        passTo.dispatchTouchEvent(copy);
        copy.recycle();
    }

    /** How many rows it has: the star and the letters. */
    int count() { return letters.length; }

    /** Distance of the letters' centre from the edge they sit on: half its zone plus the theme offset. */
    private float centre() {
        return Gestures.ALPHABET_ZONE_DP / 2f * d;
    }

    /** Horizontal distance of a point from the edge where the letters are drawn. */
    private float fromEdge(float x) {
        return mirrored() ? x : width() - x;
    }

    /** The 58dp touch column on the side where the letters are drawn. */
    boolean inColumn(float x) {
        return fromEdge(x) <= Gestures.ALPHABET_ZONE_DP * d;
    }

    private float amplitude() {
        return lastX < 0 ? 0 : Wave.amplitude(fromEdge(lastX), width(), progress, d, sp);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!showLetters && progress == 0) return;
        float step = step(), top = top(), amp = amplitude(), height = step * letters.length;
        float x0 = mirrored() ? centre() : width() - centre(), text = textSize();
        paint.setAlpha(255);
        // Shadow radius 4, dy 2 (integer/shadow_radius, integer/shadow_dy), under light letters only.
        paint.setShadowLayer(Colors.luminance(color) > 0.5f ? 4 * d : 0, 0, 2 * d, 0x66000000);
        for (int i = 0; i < letters.length; i++) {
            float y = top + step * (i + 0.5f);
            float pull = lastY < 0 ? 0 : Wave.pull(i, letters.length, lastY, top, step, height, amp);
            paint.setColor(i == picked ? accent : color);
            paint.setTextSize(i == picked ? Wave.pickedSize(text) : text); // before the baseline below: the big letter stays centred on its row
            if (!showLetters) paint.setAlpha((int) (255 * progress)); // hidden letters fade in while touched
            c.drawText(letters[i], mirrored() ? x0 + pull : x0 - pull, y + paint.getTextSize() / 3, paint);
        }
    }

    //noinspection ClickableViewAccessibility: a scrub that acts as the finger lands and moves; the list itself is the accessible path
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!isEnabled()) return false; // the Settings preview draws this view, it doesn't use it
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN && !swiped && inColumn(e.getX()) && passTo instanceof MagnetFrame f
                && f.passes(e.getRawX(), e.getRawY())) {
            held = MotionEvent.obtain(e); // a part lies on the letters: a tap is the part's, a swipe up or down the letters'
            getParent().requestDisallowInterceptTouchEvent(true);
            return true;
        }
        if (held != null) {
            int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
            float dx = e.getRawX() - held.getRawX(), dy = e.getRawY() - held.getRawY();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_MOVE:
                    if (Math.abs(dy) <= slop || Math.abs(dy) < Math.abs(dx)) return true;
                    held.recycle();
                    held = null;
                    MotionEvent down = MotionEvent.obtain(e);
                    down.setAction(MotionEvent.ACTION_DOWN);
                    swiped = true; // this down is the letters': it must not be held for the part again (review 184 D1)
                    boolean r = onTouchEvent(down); // from here the letters follow the finger
                    swiped = false;
                    down.recycle();
                    return r;
                case MotionEvent.ACTION_UP:
                    if (Math.hypot(dx, dy) <= slop) { pass(held); pass(e); }
                    // fall through
                default:
                    if (e.getActionMasked() != MotionEvent.ACTION_UP && e.getActionMasked() != MotionEvent.ACTION_CANCEL) return true;
                    held.recycle();
                    held = null;
                    return true;
            }
        }
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                boolean onLetters = inColumn(e.getX());
                if (!onLetters && !oppositeEdgeDrag) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                // Double-tap the alphabet: Quick Lock (the system double-tap window).
                if (onLetters && e.getEventTime() - lastTap < ViewConfiguration.getDoubleTapTimeout() && onDoubleTap != null) {
                    lastTap = 0;
                    onDoubleTap.run();
                    return true;
                }
                if (onLetters) lastTap = e.getEventTime();
                // fall through
            case MotionEvent.ACTION_MOVE:
                touchY = lastY = e.getY();
                lastX = e.getX();
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { grow.cancel(); grow.setFloatValues(progress, 1); grow.start(); }
                int i = Wave.index(touchY, top(), step(), letters.length);
                if (i != picked) {
                    picked = i;
                    if (haptics) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    if (listener != null) listener.onLetter(letters[i]);
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                touchY = -1;
                picked = -1;
                grow.cancel();
                grow.setFloatValues(progress, 0); // the letters glide back from where the finger left them
                grow.start();
                return true;
        }
        return false;
    }
}
