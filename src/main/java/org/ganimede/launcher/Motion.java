package org.ganimede.launcher;

import org.ganimede.launcher.core.Blur;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.Morph;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.List;

/**
 * Every pop-up and sheet of the home screen: a full-screen see-through window holding one card that grows out
 * of what was touched and shrinks back onto it (Morph has the geometry), over a dim that fades with it. However it
 * closes (a row, Back, a tap beside it, a pull, a drag taking over) the close plays first; a close during the
 * opening turns back from where it is.
 */
final class Motion extends Dialog {
    /** Every pop-up and sheet on screen now, so Home can close them all (Launcher3's closeAllOpenViews). */
    private static final List<Motion> OPEN = new ArrayList<>();

    private final Ui ui;
    private final View card;
    private final boolean sheet, side;
    private View header;
    /** Its dim, in the window of this screen's lowest pop-up (hangVeils), under every card as it was on the home's window. */
    private final View dim;
    private final Rect origin = new Rect();
    /** The home's size when origin was last measured: a rotation since moves an origin no view backs. */
    private int screenW, screenH;
    private View from;
    /** Where the touch was when it opened: the origin when no view is there (or once it's gone). */
    private float pointX = -1, pointY = -1;
    private float p, start, drop;
    /** The blur's full radius, read when it shows and when a setting changes; the radius last given to the window (-1: none). */
    private int blurMax, blurPx = -1;
    private ValueAnimator run;
    /** delivered: its window handed its first frame to the screen, so an opening may start (Morph.startsOn). */
    private boolean delivered, closing, placed, pullingDown;
    /** When its first frame was drawn, and the fixed delay before its opening (Morph.startDelay). */
    private long drawnAt, wait;
    /** Drawn in the system theme it was made in, and not rebuilt for another: it closes when the theme changes. */
    private boolean themed;
    /** The key of the Settings slider a finger holds over this pop-up (null: none) and how far its fade went: Blur.veil's. */
    private String held;
    private float hold;
    private java.util.function.BooleanSupplier handled;

    /** A card that grows out of `from` (null: what was last touched), centred unless it brings its own layout. */
    static Motion pop(Ui ui, View card, View from) {
        Motion m = new Motion(ui, card, false, null);
        m.from = from;
        return m;
    }

    /** A full-width sheet at the bottom that rises leaning towards what was touched, and can be pulled down. */
    static Motion sheet(Ui ui, View content) {
        return new Motion(ui, content, true, null);
    }

    /** A full-height panel that enters from the right and can be pulled down only from its header. */
    static Motion side(Ui ui, View content, View header) {
        return new Motion(ui, content, false, header);
    }

    private Motion(Ui ui, View content, boolean sheet, View header) {
        super(ui.a, R.style.Popup);
        this.ui = ui;
        this.sheet = sheet;
        this.side = header != null;
        this.header = header;
        ViewGroup.LayoutParams contentParams = content.getLayoutParams();
        if (sheet || side) {
            Pull pull = new Pull();
            pull.setFillViewport(side);
            pull.addView(content);
            card = pull;
        } else {
            card = content;
            card.setClickable(true); // a tap on the card's own padding isn't a tap beside it
        }
        FrameLayout root = new FrameLayout(ui.a);
        if (sheet) root.setId(R.id.menu_sheet_scrim);
        root.setFitsSystemWindows(true);
        root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); // Back closes it for screen readers
        root.setOnClickListener(v -> cancel());
        int m = Math.round(24 * ui.a.getResources().getDisplayMetrics().density);
        FrameLayout.LayoutParams lp = sheet ? new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)
                : side ? new FrameLayout.LayoutParams(contentParams == null ? -1 : contentParams.width, -1, Gravity.RIGHT)
                : card.getLayoutParams() instanceof FrameLayout.LayoutParams ? (FrameLayout.LayoutParams) card.getLayoutParams()
                : new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
        if (!sheet && !side && card.getLayoutParams() == null) lp.setMargins(m, m, m, m);
        root.addView(card, lp);
        setContentView(root);
        dim = veil(ui.a);
        dim.setId(R.id.popup_dim);
        Window w = getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setFormat(PixelFormat.TRANSLUCENT);
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        w.setWindowAnimations(0); // the card moves, not the window
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 29) w.setNavigationBarContrastEnforced(false);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        // Its screen's bar icons (dark on Settings' day page): it holds the focus from before it shows to its close's end (issue 262)
        int lightBars = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | (ui.a.getWindow().getDecorView().getSystemUiVisibility() & lightBars));
    }

    @Override
    public void show() {
        View decor = ui.a.getWindow().getDecorView();
        // The keyboard of the screen under it (the search) goes first: left to the system's hide on this window's focus, the
        // IME's Back callback moves onto this window while it hides and swallows a Back that should close it
        ui.a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(decor.getWindowToken(), 0);
        super.show();
        OPEN.add(this);
        pointX = ui.touchX;
        pointY = ui.touchY;
        if (from == null && pointX >= 0) from = hit(decor, (int) pointX, (int) pointY);
        readBlur();
        hangVeils();
        // Folded onto its origin in the pre-draw of its first frame, once its size is known: nothing shows before. The opening
        // starts once that frame is handed to the screen (a new window shows a few frames after its first drawing), or after
        // 48 ms where nothing tells.
        card.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                ViewTreeObserver tree = card.getViewTreeObserver();
                tree.removeOnPreDrawListener(this);
                drawnAt = SystemClock.uptimeMillis();
                wait = Morph.startDelay(Build.VERSION.SDK_INT, card.isHardwareAccelerated());
                if (wait == 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { // startDelay is 0 only from Q; said here for lint
                    tree.registerFrameCommitCallback(Motion.this::delivered); // once this frame is handed to the screen
                    card.postDelayed(Motion.this::open, Morph.DELIVERY_MS); // a dropped callback never leaves it folded and invisible
                } else delivered = true;
                if (!closing) go(1, side ? Morph.SNAP_MS : Morph.OPEN_MS);
                return true;
            }
        });
        // Laid out again while showing (the keyboard it hid goes and its window grows): measured again to still fold onto its origin.
        card.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (placed && !closing && (l != ol || t != ot || r != or || b != ob)) measure();
        });
    }

    /** Its close animation has started: on its way out, though still showing until the animation ends. */
    boolean closing() {
        return closing;
    }

    @Override
    public void dismiss() {
        dismiss(false);
    }

    /** Releases the window immediately, without an animation or a separate keyboard-hide request. */
    void dismissNow() {
        closing = true;
        end();
    }

    private void dismiss(boolean pulled) {
        if (closing) return;
        if (side) pullingDown = pulled;
        closing = true;
        if (!isShowing() || !card.isAttachedToWindow() || ui.a.isFinishing()) { end(); return; }
        Window w = getWindow();
        if (w != null) { // touches reach the home at once, and so does a drag that just took over
            w.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
            ui.a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(card.getWindowToken(), 0);
        }
        go(0, Morph.CLOSE_MS);
    }

    /** Animates to open (1) or closed (0) from wherever it is now. */
    private void go(float to, long ms) {
        if (run != null) run.cancel();
        measure();
        run = Anim.run(p, to, Morph.ms(ms, p, to), Anim.EASE, this::at, () -> { // not on cancel: the next trip took over
            run = null;
            at(to);
            if (to == 1) pullingDown = false;
            card.setLayerType(View.LAYER_TYPE_NONE, null);
            if (to == 0) end();
        });
        card.setLayerType(View.LAYER_TYPE_HARDWARE, null); // drawn once, then only moved and faded
        at(p);
        if (to == 0 || side) run.start();
        else {
            run.setStartDelay(wait);
            wait = 0; // the first opening only: a sheet springing back after a pull starts at once
            open();
        }
    }

    /** Its window's first frame reached the screen: an opening waiting for it starts. */
    private void delivered() {
        delivered = true;
        open();
    }

    /** An opening waiting for its first frame starts once Morph.startsOn says so; closing: a close already runs, or the window is gone. */
    private void open() {
        if (!closing && run != null && !run.isStarted() && Morph.startsOn(delivered, SystemClock.uptimeMillis() - drawnAt)) run.start();
    }

    private void at(float progress) {
        p = progress;
        float s = Morph.scale(start, p);
        card.setScaleX(s);
        card.setScaleY(s);
        if (side) card.setTranslationX(pullingDown ? 0 : Morph.drop(p, drop));
        if (sheet || pullingDown) card.setTranslationY(Morph.drop(p, drop));
        else if (side) card.setTranslationY(0);
        else card.setAlpha(Morph.alpha(p));
        float veil = Blur.veil(held, p, hold);
        dim.setAlpha(Morph.dim(veil) / 255f); // a RenderNode property: no window draws its views again for it
        int px = Blur.popupAt(blurMax, veil);
        if (Blur.changed(blurPx, px)) WindowBlur.background(getWindow(), blurPx = px);
    }

    private void readBlur() {
        blurMax = Blur.popupMax(Build.VERSION.SDK_INT, ui.prefs.getBoolean("blur_on", false), ui.prefs.getInt("blur", 50));
    }

    /** A black veil whose alpha is the dim (Morph.dim / 255), cheap to fade: one colour, so no offscreen layer for its alpha. */
    static View veil(Context c) {
        View v = new View(c) {
            @Override
            public boolean hasOverlappingRendering() {
                return false;
            }
        };
        v.setBackgroundColor(Color.BLACK);
        v.setAlpha(0);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return v;
    }

    /**
     * Every open pop-up hangs its dim in the window of its screen's lowest one (Morph.veilHost), under that one's card: stacked,
     * each dim sits under every card, as each did on the home's window, and the home draws nothing while they fade. Returns the
     * content that took a dim out of another window, or null.
     */
    private static View hangVeils() {
        List<Activity> screens = screens();
        View moved = null;
        for (int i = 0; i < OPEN.size(); i++) {
            View dim = OPEN.get(i).dim;
            ViewGroup host = OPEN.get(Morph.veilHost(screens, i)).findViewById(android.R.id.content);
            if (dim.getParent() == host) continue;
            if (dim.getParent() != null) {
                ((ViewGroup) dim.getParent()).removeView(dim);
                moved = host;
            }
            host.addView(dim, 0, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        return moved;
    }

    /** The screen of each open pop-up, in the order they opened. */
    private static List<Activity> screens() {
        List<Activity> screens = new ArrayList<>();
        for (Motion m : OPEN) screens.add(m.ui.a);
        return screens;
    }

    /** Back first asks this: when it answers true it handled the Back and the pop-up stays. */
    Motion onBack(java.util.function.BooleanSupplier handled) {
        this.handled = handled;
        return this;
    }

    /** A side panel with its own frame includes the system-bar gaps in that frame. */
    Motion frame(FrameLayout.LayoutParams frame) {
        ((View) card.getParent()).setFitsSystemWindows(false);
        card.setLayoutParams(frame);
        return this;
    }

    void header(View header) {
        this.header = header;
    }

    @Override
    public void onBackPressed() {
        if (handled == null || !handled.getAsBoolean()) super.onBackPressed();
    }

    /** Marks this pop-up or sheet as one that closes when the system theme changes (dismissThemed). */
    Motion themed() {
        themed = true;
        return this;
    }

    /** The system theme changed: closes every pop-up and sheet drawn in the old one and not rebuilt. */
    static void dismissThemed() {
        for (Motion m : new ArrayList<>(OPEN)) if (m.themed) m.dismiss();
    }

    /** A setting changed: every pop-up on screen takes it where it stands (its blur, live under Customize's sheet). */
    static void refreshAll() {
        for (Motion m : OPEN) {
            m.readBlur();
            m.at(m.p);
        }
    }

    /**
     * A finger holds the Settings slider of {@code key} over the pop-ups on screen (null: lifted), {@code fade} of the way through
     * its fade (Blur.veil); a pop-up opened later holds none.
     */
    static void hold(String key, float fade) {
        for (Motion m : OPEN) {
            m.held = key;
            m.hold = fade;
        }
        refreshAll();
    }

    /** HOME closes every pop-up, screen-off only those of {@code only} (null: every screen's); each animated or at once (Morph.popupsCloseAnimated). */
    static void dismissAll(Morph.ReturnSource from, Activity only) {
        for (Motion m : new ArrayList<>(OPEN)) {
            if (only != null && m.ui.a != only) continue;
            if (Morph.popupsCloseAnimated(from, m.ui.a instanceof MainActivity)) m.dismiss();
            else m.dismissNow();
        }
    }

    private void end() {
        int i = OPEN.indexOf(this);
        boolean handsOff = i >= 0 && Morph.handsOff(screens(), i); // asked while still open: not at all once already ended
        OPEN.remove(this);
        if (run != null) run.cancel();
        if (dim.getParent() != null) ((ViewGroup) dim.getParent()).removeView(dim);
        View receiver = hangVeils(); // the lowest pop-up went: the others' dims move to the next one's window
        if (handsOff) goAfter(receiver);
        else gone();
    }

    /**
     * Its window handed the others' dims to {@code receiver}'s: it goes once that window delivered a frame with them (the next
     * frame where no frame-commit callback tells), or with that window, so for no frame the dim is doubled or missing.
     */
    private void goAfter(View receiver) {
        View.OnAttachStateChangeListener withIt = new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {}

            @Override
            public void onViewDetachedFromWindow(View v) {
                v.removeOnAttachStateChangeListener(this);
                gone();
            }
        };
        receiver.addOnAttachStateChangeListener(withIt);
        Runnable after = () -> {
            receiver.removeOnAttachStateChangeListener(withIt);
            gone();
        };
        // where a frame-commit callback tells (the openings' case without a fixed delay), else the next frame
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && Morph.startDelay(Build.VERSION.SDK_INT, receiver.isHardwareAccelerated()) == 0)
            receiver.getViewTreeObserver().registerFrameCommitCallback(after);
        else receiver.postOnAnimation(after);
    }

    private void gone() {
        if (!ui.a.isDestroyed()) super.dismiss(); // else its window went with the screen it belonged to; a second call does nothing
    }

    /** Where the card is, untouched by its own movement, and where its origin is now (or was, once it's gone). */
    private void measure() {
        View root = (View) card.getParent();
        int[] xy = new int[2];
        root.getLocationOnScreen(xy);
        float left = xy[0] + card.getLeft(), top = xy[1] + card.getTop(), w = card.getWidth(), h = card.getHeight();
        View decor = ui.a.getWindow().getDecorView();
        int sw = decor.getWidth(), sh = decor.getHeight();
        if (from != null && from.isAttachedToWindow() && from.isShown()) {
            from.getLocationOnScreen(xy);
            origin.set(xy[0], xy[1], xy[0] + from.getWidth(), xy[1] + from.getHeight());
        } else if (!placed) { // nothing to grow from: the touch point itself, or else the card's middle
            int x = pointX >= 0 ? (int) pointX : (int) (left + w / 2), y = pointY >= 0 ? (int) pointY : (int) (top + h / 2);
            origin.set(x, y, x, y);
        } else if (sw != screenW || sh != screenH) { // the screen turned: the origin keeps its share of it
            float x = origin.exactCenterX(), y = origin.exactCenterY();
            origin.offset(Math.round(Morph.resized(x, screenW, sw) - x), Math.round(Morph.resized(y, screenH, sh) - y));
        }
        screenW = sw;
        screenH = sh;
        placed = true;
        if (sheet || side) {
            start = Morph.SHEET_SCALE;
            if (side && !pullingDown) {
                card.setPivotX(w);
                card.setPivotY(Morph.inside(origin.exactCenterY(), top, h));
                drop = root.getWidth() - card.getLeft(); // all the way beyond the right edge
            } else {
                card.setPivotX(Morph.inside(origin.exactCenterX(), left, w));
                card.setPivotY(h);
                drop = root.getHeight() - card.getTop(); // all the way below the screen's edge
            }
        } else {
            Morph.Pop pop = Morph.Pop.of(origin.exactCenterX(), origin.exactCenterY(), origin.width(), origin.height(), left, top, w, h);
            start = pop.start();
            card.setPivotX(pop.pivotX());
            card.setPivotY(pop.pivotY());
        }
    }

    /** The innermost tappable view under a point of the screen, or null. */
    private static View hit(View v, int x, int y) {
        if (v.getVisibility() != View.VISIBLE || v.getAlpha() == 0) return null;
        int[] xy = new int[2];
        v.getLocationOnScreen(xy);
        if (x < xy[0] || y < xy[1] || x >= xy[0] + v.getWidth() || y >= xy[1] + v.getHeight()) return null;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View h = hit(g.getChildAt(i), x, y);
                if (h != null) return h;
            }
        }
        return v.isClickable() || v.isLongClickable() ? v : null;
    }

    /**
     * A sheet's scroll box: once scrolled to its top it can be pulled down. A side sheet accepts that pull only from
     * its header. It follows the finger and closes past a quarter of its height or on a quick flick.
     */
    private final class Pull extends ScrollView {
        final float slop = ViewConfiguration.get(ui.a).getScaledTouchSlop(), flick = 800 * ui.a.getResources().getDisplayMetrics().density;
        final Rect headerBounds = new Rect();
        float startX, startY;
        boolean pulling, fromHeader, directionChosen;
        VelocityTracker vt;

        Pull() {
            super(ui.a);
        }

        /** True once the finger has moved down past the touch slop with the content at its top. */
        boolean startsPull(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                startX = e.getRawX();
                startY = e.getRawY();
                pulling = false;
                directionChosen = false;
                if (header == null) fromHeader = true;
                else if (header.getGlobalVisibleRect(headerBounds))
                    fromHeader = headerBounds.contains((int) startX, (int) startY);
                else fromHeader = false;
            } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && fromHeader && !pulling && !closing && !canScrollVertically(-1)) {
                float dx = e.getRawX() - startX, dy = e.getRawY() - startY;
                if (side) {
                    if (directionChosen || Math.max(Math.abs(dx), Math.abs(dy)) <= slop) return false;
                    directionChosen = true;
                    if (dy <= 0 || !Gestures.startsDrag(dy, dx * 2, slop)) return false;
                } else if (dy <= 0 || !Gestures.startsDrag(dy, dx, slop)) return false;
                pulling = true;
                pullingDown = side;
                Motion.this.measure(); // side opens on X, but its pull uses the sheet's Y geometry
                startY = e.getRawY();
                setLayerType(View.LAYER_TYPE_HARDWARE, null);
            }
            return pulling;
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            return startsPull(e) || (!side && (header == null || fromHeader) && super.onInterceptTouchEvent(e));
        }

        //noinspection ClickableViewAccessibility: a pull to close (Back does the same); every other touch goes to super
        @Override
        public boolean onTouchEvent(MotionEvent e) {
            // Touches on plain text reach here directly, without passing onInterceptTouchEvent first.
            if (!pulling && !startsPull(e)) return side || super.onTouchEvent(e);
            if (vt == null) vt = VelocityTracker.obtain();
            MotionEvent onScreen = MotionEvent.obtain(e);
            onScreen.setLocation(e.getRawX(), e.getRawY()); // the sheet moves with the finger: measure on the screen
            vt.addMovement(onScreen);
            onScreen.recycle();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_MOVE:
                    if (run != null) run.cancel();
                    run = null;
                    at(Morph.pulled(e.getRawY() - startY, drop));
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    vt.computeCurrentVelocity(1000);
                    boolean away = Gestures.sheetCloses(e.getActionMasked() == MotionEvent.ACTION_UP,
                            Morph.drop(p, drop), getHeight(), vt.getYVelocity(), flick);
                    vt.recycle();
                    vt = null;
                    pulling = false;
                    if (away) dismiss(true);
                    else go(1, Morph.OPEN_MS);
                    break;
            }
            return true;
        }
    }
}
