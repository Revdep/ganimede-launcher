package org.ganimede.launcher;

import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Gestures;

/** Builds and owns the home screen's view tree and touch wiring. */
final class HomeScreen {
    final MainActivity activity;
    final SharedPreferences prefs;
    final Handler handler;
    final Ui ui;
    final Menus menus;
    final MediaRows media;
    final AppList list;
    final QuickButton fab;
    final DragDrop drag;
    final FrameLayout root;

    MagnetFrame home;
    LinearLayout favBox, mediaBox;
    ScrollView favScroll;
    ClockView clock;
    DateWeatherLine line;
    EventSection events;
    AlphabetView alpha;
    GestureDetector gestures;
    Outlook outlook;
    /** Quick Lock's double tap on the Home's empty space, fed in screen coordinates: one double tap may span two views. */
    private final GestureDetector emptyTaps;
    private final float[] down = new float[2];

    HomeScreen(MainActivity activity, SharedPreferences prefs, Handler handler, Ui ui,
               Menus menus, MediaRows media, AppList list,
               QuickButton fab, DragDrop drag, FrameLayout root) {
        this.activity = activity;
        this.prefs = prefs;
        this.handler = handler;
        this.ui = ui;
        this.menus = menus;
        this.media = media;
        this.list = list;
        this.fab = fab;
        this.drag = drag;
        this.root = root;
        emptyTaps = new GestureDetector(activity, new GestureDetector.SimpleOnGestureListener() {
            // down holds where this second touch went down (emptySpace), on screen as the events given here
            @Override public boolean onDoubleTapEvent(MotionEvent e) {
                if (Gestures.doubleTapped(e.getActionMasked() == MotionEvent.ACTION_UP, e.getX() - down[0], e.getY() - down[1], ui.slop())) activity.quickLock();
                return true;
            }
        });
    }

    View build() {
        root.setOnApplyWindowInsetsListener((v, ins) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets s = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                // The status bar's room stays free even while it's hidden: when it slides back in, nothing is under it.
                int top = Math.max(s.top, ins.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()).top);
                v.setPadding(s.left, top, s.right, s.bottom);
            } else {
                v.setPadding(ins.getSystemWindowInsetLeft(), ins.getSystemWindowInsetTop(),
                        ins.getSystemWindowInsetRight(), ins.getSystemWindowInsetBottom());
            }
            return ins;
        });

        // The Home area: each part on the box Customize gave it (issue 184).
        home = new MagnetFrame(activity, prefs);
        home.setId(R.id.home_screen);
        home.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        home.setContentDescription(ui.tr("Home screen"));
        home.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_all_apps, ui.tr("All apps")));
                if (Prefs.widgetPanelEnabled(prefs))
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_widgets, ui.tr("Widget")));
            }
            @Override public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action == R.id.action_all_apps) {
                    activity.showList(false);
                    return true;
                }
                if (action != R.id.action_widgets) return super.performAccessibilityAction(host, action, args);
                if (!Prefs.widgetPanelEnabled(prefs)) return false;
                activity.showWidgets();
                return true;
            }
        });
        emptySpace(home);

        clock = new ClockView(activity);
        clock.setId(R.id.home_clock);
        home.clock = clock;
        home.part("clock", clock);

        line = new DateWeatherLine(activity);
        line.weather.setId(R.id.home_weather);
        home.line = line;
        home.part("line", line);

        events = new EventSection(ui.a, R.id.home_event_list);
        home.events = events;
        home.part("event", events);

        mediaBox = new LinearLayout(activity); // the player and the music apps: one part
        mediaBox.setId(R.id.home_media);
        mediaBox.setOrientation(LinearLayout.VERTICAL);
        mediaBox.addView(media.player, new LinearLayout.LayoutParams(-1, -2));
        mediaBox.addView(MediaRows.scrolling(media.music), new LinearLayout.LayoutParams(-1, -2));
        home.part("media", mediaBox);
        outlook = new Outlook(ui, handler, events);
        clock.setClockTapListener(ui, outlook);
        line.date.setOnClickListener(v -> outlook.onDateTap());
        line.weather.setOnClickListener(v -> outlook.onWeatherTap());

        favBox = new LinearLayout(activity);
        favBox.setId(R.id.home_favourites);
        favBox.setOrientation(LinearLayout.VERTICAL);
        // The favourites panel keeps its chosen height whatever it holds; past that it scrolls.
        favScroll = new ScrollView(activity); // its box holds every row up to the share of the screen chosen; past that it scrolls
        favScroll.setId(R.id.home_favourites_panel);
        favScroll.setSaveEnabled(false); // an id would otherwise restore its scroll position into a rebuilt panel
        // The panel's empty part is the home too: the list fills the panel so a long-press there reaches it
        // (a scroll view itself never reports long-presses).
        favScroll.setFillViewport(true);
        emptySpace(favBox); // it keeps the touches on its empty part, so the double tap is watched there too (issue 182)
        favScroll.setVerticalScrollBarEnabled(false);
        favScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        favScroll.setFadingEdgeLength(ui.dp(24));
        favScroll.setVerticalFadingEdgeEnabled(true);
        favScroll.setClipChildren(false);
        int target = ui.dp(Bricks.TARGET); // rows can be shorter than the touch target
        favBox.setTouchDelegate(new RowTargets(favBox, target)); // below the last row, in the panel
        // Above the first; and the player's buttons, as tall as their glyphs (spec 184 point 14), around their row.
        home.setTouchDelegate(new RowTargets(favBox, target).and(media.media, home));
        favScroll.addView(favBox);
        home.part("apps", favScroll);
        home.button(fab.view); // in the parts' area, over them (issue 229)
        home.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> fab.target()); // the bars' room moved the area alone
        root.addView(home, new FrameLayout.LayoutParams(-1, -1));

        root.addView(list.pane, new FrameLayout.LayoutParams(-1, -1));

        alpha = new AlphabetView(activity);
        alpha.setId(R.id.home_alphabet);
        home.alpha = alpha;
        alpha.passTo = home;
        alpha.listener = activity::onLetter;
        alpha.onDoubleTap = activity::quickLock;
        root.addView(alpha, new FrameLayout.LayoutParams(-1, -1)); // full width: the wave can reach the screen centre
        FrameLayout.LayoutParams dbl = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        dbl.setMargins(ui.dp(16), ui.dp(8), ui.dp(16), 0);
        root.addView(drag.bar, dbl);

        gestures = new GestureDetector(activity, new GestureDetector.SimpleOnGestureListener() {
            boolean listAtTop; // on touch-down: a downward fling then closes the list instead of scrolling it

            @Override
            public boolean onDown(MotionEvent e) {
                listAtTop = !list.list.canScrollVertically(-1);
                return false;
            }

            @Override public boolean onScroll(MotionEvent a, MotionEvent e, float dx, float dy) {
                return dragPlayer(a, e) || openWidgets(a, e, 0);
            }

            /** With two or more apps, a sideways drag begun on the player turns its pages (issue 240), never the widget panel. */
            private boolean dragPlayer(MotionEvent a, MotionEvent e) {
                if (a == null) return false;
                float dp = activity.getResources().getDisplayMetrics().density, dx = e.getRawX() - a.getRawX();
                if (!media.dragging() && !Gestures.dragsPlayer(dx / dp, (e.getRawY() - a.getRawY()) / dp, ui.slop() / dp,
                        media.pages(), media.onPlayer(a.getRawX(), a.getRawY()), activity.listMode, alpha.inColumn(a.getRawX()),
                        ui.touchHasGesture)) return false;
                ui.touchHasGesture = true;
                media.drag(dx);
                return true;
            }

            private boolean openWidgets(MotionEvent a, MotionEvent e, float vx) {
                if (a == null) return false;
                float dp = activity.getResources().getDisplayMetrics().density;
                if (!Gestures.opensWidgetPanel((e.getRawX() - a.getRawX()) / dp,
                        (e.getRawY() - a.getRawY()) / dp, vx / dp, activity.listMode, alpha.inColumn(a.getRawX()),
                        ui.touchHasGesture)) return false;
                activity.showWidgets();
                ui.touchHasGesture = true;
                return true;
            }

            @Override
            public boolean onFling(MotionEvent a, MotionEvent e, float vx, float vy) {
                if (media.dragging()) { media.release(vx); return true; }
                if (a == null || ui.touchHasGesture) return false;
                if (openWidgets(a, e, vx)) return true;
                if (Math.abs(vy) < Math.abs(vx) * 1.5f) return false;
                if (activity.listMode) { // in the app list: a flick down anywhere (not on the letters) goes home
                    if (vy > 0 && listAtTop && !alpha.inColumn(a.getRawX())
                            && !(list.searching && activity.inOppositeAlphabetEdgeGap(a.getRawX()))) activity.showHome();
                    return false;
                }
                // A fling that scrolls the favourites is not a "swipe up for search / down for the shade".
                Rect r = new Rect();
                favScroll.getGlobalVisibleRect(r);
                if (r.contains((int) a.getRawX(), (int) a.getRawY()) && favScroll.canScrollVertically(vy > 0 ? -1 : 1)) return false;
                // The activity hands its window's touches here: X and width both in the edge-to-edge window, the whole screen.
                if (vy > 0) activity.expandShade(Gestures.shadeTarget(a.getX(),
                        activity.getWindow().getDecorView().getWidth(), prefs.getBoolean("swipe_quick_settings", false)));
                else if (prefs.getBoolean("swipe_search", true)) activity.showList(true);
                return true;
            }
        }) {
            @Override public boolean onTouchEvent(MotionEvent e) {
                boolean taken = super.onTouchEvent(e); // a flick settles the player in onFling
                int action = e.getActionMasked();
                if (!media.dragging() || action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL) return taken;
                media.release(0); // lifted slowly: the nearest page
                return true;
            }
        };
        return root;
    }

    /**
     * Makes {@code v} the Home's empty space: its long-press opens the Home's menu, a double tap is Quick Lock. It sees only the
     * touches no child took; one a row's widened target (its TouchDelegate) takes is that row's, never the Home's.
     */
    private void emptySpace(View v) {
        ui.onLongPress(v, x -> { menus.home(); return true; });
        float slop = ui.slop();
        //noinspection ClickableViewAccessibility: it watches double-taps and travel; the click and long-click still run
        v.setOnTouchListener((view, e) -> {
            if (view.getTouchDelegate() != null && view.getTouchDelegate().onTouchEvent(e)) return true; // as View.onTouchEvent
            MotionEvent onScreen = MotionEvent.obtain(e);
            onScreen.setLocation(e.getRawX(), e.getRawY());
            emptyTaps.onTouchEvent(onScreen);
            onScreen.recycle();
            // A finger that moves is a swipe, never a long-press: cancel the long-press as soon as it travels.
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { down[0] = e.getRawX(); down[1] = e.getRawY(); }
            else if (e.getActionMasked() == MotionEvent.ACTION_MOVE
                    && Math.hypot(e.getRawX() - down[0], e.getRawY() - down[1]) > slop) view.cancelLongPress();
            return false;
        });
    }
}
