package org.ganimede.launcher;

import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.ButtonPlace;
import org.ganimede.launcher.core.ButtonSize;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.Magnets;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.TouchDelegate;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewOutlineProvider;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.List;

/**
 * The quick button in a bottom corner: tap, double tap, triple tap and long press each run the action chosen in
 * settings (Actions). It is a box among the Home's parts (MagnetFrame, issue 229): dragged, it clings like a part and
 * stays where it is released, on the nearest free place.
 */
final class QuickButton {
    private final Ui ui;
    final TextView view;
    private int taps;
    private boolean homeShown, covered;
    private final Runnable fire;

    QuickButton(Ui ui, Handler handler, Actions.Home home) {
        this.ui = ui;
        fire = () -> {
            int n = Gestures.action(taps);
            taps = 0;
            Actions.run(ui.a, home, ui.prefs.getString(Actions.GESTURES[n], Actions.DEFAULTS[n]));
        };
        view = new TextView(ui.a);
        view.setId(R.id.ganimede_button);
        view.setText("✳");
        view.setTypeface(ui.face);
        view.setTextSize(24);
        view.setGravity(Gravity.CENTER);
        view.setClipToOutline(true);
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline outline) { outline.setOval(0, 0, v.getWidth(), v.getHeight()); }
        });
        view.setOnClickListener(v -> {
            taps++;
            handler.removeCallbacks(fire);
            boolean multi = !"none".equals(ui.prefs.getString("fab_double", "none")) || !"none".equals(ui.prefs.getString("fab_triple", "none"));
            if (Gestures.firesNow(taps, multi)) fire.run(); // nothing waits for more taps: answer at once
            else handler.postDelayed(fire, ViewConfiguration.getDoubleTapTimeout());
        });
        view.setOnLongClickListener(v -> {
            Actions.run(ui.a, home, ui.prefs.getString("fab_long", Actions.DEFAULTS[3]));
            return true;
        });
        float slop = ui.slop();
        float[] down = new float[2];
        boolean[] dragging = new boolean[1];
        Magnets.Box[] from = new Magnets.Box[1];
        //noinspection ClickableViewAccessibility: only a drag is taken; taps and long-presses reach their listeners
        view.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    ui.touchHasGesture = true;
                    down[0] = e.getRawX(); down[1] = e.getRawY();
                    from[0] = ((MagnetFrame) v.getParent()).buttonBox();
                    dragging[0] = false;
                    return false;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - down[0], dy = e.getRawY() - down[1];
                    if (!dragging[0] && from[0] != null && Math.hypot(dx, dy) > slop * 2) {
                        dragging[0] = true;
                        v.cancelLongPress();
                        v.setPressed(false);
                    }
                    if (dragging[0]) drag(v, from[0], dx, dy);
                    return dragging[0];
                }
                case MotionEvent.ACTION_UP: // dropped where the finger lifts: the last move can be short of it (CI 47663587703)
                    if (!dragging[0]) return false;
                    dragging[0] = false;
                    drop(v, ui.prefs, drag(v, from[0], e.getRawX() - down[0], e.getRawY() - down[1]));
                    return true;
                case MotionEvent.ACTION_CANCEL: // the system took the gesture: not a release, nothing saved
                    if (!dragging[0]) return false;
                    dragging[0] = false;
                    v.setTranslationX(0);
                    v.setTranslationY(0);
                    return true;
            }
            return false;
        });
        view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            target();
            // a drag from 4 dp off a side edge is the button's, not the system Back gesture's
            if (Build.VERSION.SDK_INT >= 29) v.setSystemGestureExclusionRects(List.of(new Rect(0, 0, r - l, b - t)));
        });
    }

    /** Shown only when switched on in settings (and never over the app list). */
    void show(boolean homeShown) {
        this.homeShown = homeShown;
        view.setVisibility(ui.prefs.getBoolean("fab", false) && homeShown && !covered ? View.VISIBLE : View.GONE);
        target();
    }

    void covered(boolean covered) {
        this.covered = covered;
        show(homeShown);
    }

    /** The accent's colour, the saved size and place. */
    void style(boolean homeShown) {
        paint(view, ui.prefs, ui.accent);
        view.setElevation(ui.dp(6));
        show(homeShown);
        if (view.getParent() instanceof MagnetFrame home) home.moveButton(); // a setting written before the Home is built
    }

    /**
     * The same drag for the Home and its miniature: the button picked up at {@code from}, moved by dx, dy px of its area,
     * shown where {@link Magnets#drag} puts it among the parts (on the grid, clinging, inside the edges).
     */
    static Magnets.Drag drag(View view, Magnets.Box from, float dx, float dy) {
        MagnetFrame home = (MagnetFrame) view.getParent();
        float d = view.getResources().getDisplayMetrics().density;
        int mirror = home.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -1 : 1; // x counts from the start edge
        Magnets.Drag drag = Magnets.drag(home.boxes, from, Math.round(mirror * dx / d), Math.round(dy / d), home.area);
        view.setTranslationX(mirror * (drag.at().x() - from.x()) * d);
        view.setTranslationY((drag.at().y() - from.y()) * d);
        return drag;
    }

    /** The saved button size in dp, read alone (issue 222: getAll() copied every setting for it). */
    static int sizeDp(SharedPreferences prefs) {
        return ButtonSize.of(prefs.getInt(ButtonSize.KEY, ButtonSize.DEFAULT));
    }

    /** The release: saved where the drag lands, no glide, and drawn there at once. */
    static void drop(View view, SharedPreferences prefs, Magnets.Drag drag) {
        Prefs.apply(prefs, ButtonPlace.save(drag.land()));
        view.setTranslationX(0);
        view.setTranslationY(0);
        ((MagnetFrame) view.getParent()).moveButton();
    }

    /** The touch target in the window root's px, null while there is none. */
    private Rect target;

    /**
     * The drawn diameter can be smaller than the Home's touch target (ButtonPlace.target). It is the window root's: the
     * root hands it the touch first (MainActivity), before the alphabet's layer and the Home area's own row targets.
     * Again at every layout of the button or of its area (the bars' room changed, a rotation).
     */
    void target() {
        if (!(view.getParent() instanceof MagnetFrame area) || !(area.getParent() instanceof View root)) return;
        Magnets.Box b = area.buttonBox();
        target = view.getVisibility() != View.VISIBLE || b == null ? null : area.px(ButtonPlace.target(b, area.area), area.getWidth());
        if (target != null) target.offset(area.getLeft(), area.getTop());
        root.setTouchDelegate(target == null ? null : new TouchDelegate(target, view));
    }

    /** Whether a touch at this point of the screen falls in the button's target. */
    boolean takes(float rawX, float rawY) {
        if (target == null || !view.isShown()) return false;
        int[] at = new int[2];
        ((View) view.getParent().getParent()).getLocationOnScreen(at);
        return target.contains(Math.round(rawX) - at[0], Math.round(rawY) - at[1]);
    }

    /** The one rule for the button's icon (star, gray, colours or the custom image), shared by the home and the preview. */
    static void paint(TextView button, SharedPreferences prefs, int accent) {
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(accent);
        button.setBackground(dot);
        button.setText("✳");
        button.setTextColor(Colors.on(accent));
        button.setContentDescription(T.t(button.getContext(), "Ganimede button"));
        switch (prefs.getString("fab_icon", "default")) {
            case "gray" -> image(button, button.getContext().getDrawable(R.drawable.ganimede_gray));
            case "colour" -> image(button, button.getContext().getDrawable(R.drawable.ganimede_colour));
            case "custom" -> customImage(button, prefs);
        }
    }

    private static void image(TextView button, android.graphics.drawable.Drawable icon) {
        button.setText("");
        button.setBackground(icon);
    }

    /** The private image is decoded once off the main thread; until then (or if missing) the star stays visible. */
    private static void customImage(TextView button, SharedPreferences prefs) {
        if (ButtonIcon.loaded()) {
            useCustom(button, prefs, ButtonIcon.cached());
            return;
        }
        Context app = button.getContext().getApplicationContext();
        WeakReference<TextView> target = new WeakReference<>(button);
        new Thread(() -> {
            Bitmap bitmap = ButtonIcon.custom(app);
            TextView b = target.get();
            if (b == null) return;
            b.post(() -> {
                if (b.isAttachedToWindow() && "custom".equals(prefs.getString("fab_icon", "default"))) useCustom(b, prefs, bitmap);
            });
        }, "button-icon").start();
    }

    /** A missing or undecodable image (a restore onto another phone) falls back to the default, in the preference too. */
    private static void useCustom(TextView button, SharedPreferences prefs, Bitmap bitmap) {
        if (bitmap != null) image(button, new BitmapDrawable(button.getResources(), bitmap));
        else prefs.edit().putString("fab_icon", "default").apply(); // the pref listener restyles the button
    }
}
