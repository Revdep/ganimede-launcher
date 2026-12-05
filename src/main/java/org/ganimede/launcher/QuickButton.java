package org.ganimede.launcher;

import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.ButtonPlace;
import org.ganimede.launcher.core.ButtonSize;
import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.Morph;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.TouchDelegate;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewOutlineProvider;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.Map;

/**
 * The quick button in a bottom corner: tap, double tap, triple tap and long press each run the action chosen in
 * settings (Actions). Drag it anywhere: on release it glides to the nearest side edge and stays anchored there.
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
        float[] down = new float[4];
        boolean[] dragging = new boolean[1];
        //noinspection ClickableViewAccessibility: only a drag is taken; taps and long-presses reach their listeners
        view.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    ui.touchHasGesture = true;
                    down[0] = e.getRawX(); down[1] = e.getRawY(); down[2] = v.getX(); down[3] = v.getY();
                    dragging[0] = false;
                    return false;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - down[0], dy = e.getRawY() - down[1];
                    if (!dragging[0] && Math.hypot(dx, dy) > slop * 2) {
                        dragging[0] = true;
                        v.cancelLongPress();
                        v.setPressed(false);
                    }
                    if (dragging[0]) {
                        drag(v, down[2] + dx, down[3] + dy);
                        return true;
                    }
                    return false;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (!dragging[0]) return false;
                    drop(v, ui.prefs, true);
                    dragging[0] = false;
                    return true;
            }
            return false;
        });
        view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (!dragging[0]) anchor(v, ui.prefs, (View) v.getParent(), false);
        });
    }

    /** Shown only when switched on in settings (and never over the app list). */
    void show(boolean homeShown) {
        this.homeShown = homeShown;
        view.setVisibility(ui.prefs.getBoolean("fab", false) && homeShown && !covered ? View.VISIBLE : View.GONE);
        target(view);
    }

    void covered(boolean covered) {
        this.covered = covered;
        show(homeShown);
    }

    /** The accent's colour, and where it was last anchored. */
    void style(boolean homeShown) {
        size(view, ui.prefs);
        paint(view, ui.prefs, ui.accent);
        view.setElevation(ui.dp(6));
        show(homeShown);
        view.post(() -> anchor(view, ui.prefs, (View) view.getParent(), false));
    }

    /** The same bounded drag and edge snap for the Home and its miniature. */
    static void drag(View view, float x, float y) {
        View parent = (View) view.getParent();
        view.setX(Math.max(0, Math.min(parent.getWidth() - view.getWidth(), x)));
        view.setY(Math.max(0, Math.min(parent.getHeight() - view.getHeight(), y)));
    }

    /** The saved button size in dp, read alone (issue 222: getAll() copied every setting for it). */
    static int sizeDp(SharedPreferences prefs) {
        return ButtonSize.of(prefs.getInt(ButtonSize.KEY, ButtonSize.DEFAULT));
    }

    static void drop(View view, SharedPreferences prefs, boolean glide) {
        View parent = (View) view.getParent();
        float d = view.getResources().getDisplayMetrics().density;
        int size = sizeDp(prefs);
        float[] room = room(view, parent, size);
        SharedPreferences.Editor saved = prefs.edit();
        ButtonPlace.drop(view.getX() / d, view.getY() / d, room[0], room[1], size)
                .forEach((key, value) -> Prefs.put(saved, key, value));
        saved.apply();
        anchor(view, prefs, parent, glide);
    }

    /** Preserve the measured free room: at densities such as 2.625, a 60 dp button rounds to 158 px. */
    static float[] room(View view, View parent, int sizeDp) {
        float d = view.getResources().getDisplayMetrics().density;
        return new float[]{(parent.getWidth() - view.getWidth()) / d + sizeDp,
                (parent.getHeight() - view.getHeight()) / d + sizeDp};
    }

    /** Applies the same saved dp size to the Home and its miniature. */
    static void size(View view, SharedPreferences prefs) {
        int px = Math.round(sizeDp(prefs) * view.getResources().getDisplayMetrics().density);
        android.view.ViewGroup.LayoutParams lp = view.getLayoutParams();
        if (lp.width == px && lp.height == px) return;
        lp.width = lp.height = px;
        view.setLayoutParams(lp);
    }

    /** The single placement point for the Home and preview, including the first bottom-right placement. */
    static void anchor(View view, SharedPreferences prefs, View parent, boolean glide) {
        if (parent == null || parent.getWidth() == 0) return;
        float d = view.getResources().getDisplayMetrics().density;
        Map<String, ?> all = prefs.getAll(); // once: the size and the place
        int size = ButtonSize.read(all);
        float[] room = room(view, parent, size);
        float[] at = ButtonPlace.anchor(all, room[0], room[1], size);
        if (glide) Anim.to(view, Morph.SNAP_MS).x(at[0] * d).y(at[1] * d).withEndAction(() -> target(view)).start();
        else { view.setX(at[0] * d); view.setY(at[1] * d); target(view); }
    }

    /** The drawn diameter can be smaller than the Home's touch target. */
    private static void target(View view) {
        if (view.getId() != R.id.ganimede_button || !(view.getParent() instanceof View parent)) return;
        if (view.getVisibility() != View.VISIBLE) { parent.setTouchDelegate(null); return; }
        float d = view.getResources().getDisplayMetrics().density;
        int side = Math.round(Bricks.target(Math.round(view.getWidth() / d)) * d);
        int x = Math.max(0, Math.min(parent.getWidth() - side, Math.round(view.getX() + (view.getWidth() - side) / 2f)));
        int y = Math.max(0, Math.min(parent.getHeight() - side, Math.round(view.getY() + (view.getHeight() - side) / 2f)));
        parent.setTouchDelegate(new TouchDelegate(new Rect(x, y, x + side, y + side), view));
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
