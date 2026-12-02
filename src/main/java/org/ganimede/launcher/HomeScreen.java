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
import android.widget.TextView;

import org.ganimede.launcher.core.Badge;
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

    LinearLayout home, favBox;
    ScrollView favScroll;
    ClockView clock;
    TextView date, weather;
    EventSection events;
    AlphabetView alpha;
    GestureDetector gestures;
    Outlook outlook;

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

        // Home column, low on the screen so a thumb reaches everything.
        home = new LinearLayout(activity);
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
        home.setOrientation(LinearLayout.VERTICAL);
        home.setGravity(Gravity.BOTTOM);
        home.setPaddingRelative(ui.dp(40), 0, ui.dp(72), ui.dp(64)); // start 40dp, end 72dp, bottom 64dp
        ui.onLongPress(home, v -> { menus.home(); return true; });
        GestureDetector homeTaps = new GestureDetector(activity, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onDoubleTap(MotionEvent e) { activity.quickLock(); return true; }
        });
        // A finger that moves is a swipe, never a long-press: cancel the long-press as soon as it travels.
        float slop = ui.slop();
        float[] down = new float[2];
        //noinspection ClickableViewAccessibility: it watches double-taps and travel and consumes nothing; the long-click still runs
        home.setOnTouchListener((v, e) -> {
            homeTaps.onTouchEvent(e);
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { down[0] = e.getX(); down[1] = e.getY(); }
            else if (e.getActionMasked() == MotionEvent.ACTION_MOVE
                    && Math.hypot(e.getX() - down[0], e.getY() - down[1]) > slop) v.cancelLongPress();
            return false;
        });

        clock = new ClockView(activity);
        home.addView(clock, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout line = new LinearLayout(activity);
        line.setGravity(Gravity.CENTER_VERTICAL);
        date = ui.text(18, true);
        weather = ui.text(18, true);
        weather.setId(R.id.home_weather);
        weather.setPaddingRelative(ui.dp(14), ui.dp(4), ui.dp(8), ui.dp(4));
        line.addView(date);
        line.addView(weather);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(ui.dp(4), ui.dp(6), 0, ui.dp(6));
        home.addView(line, lp);

        events = new EventSection(ui.a, R.id.home_event_list);
        home.addView(events, new LinearLayout.LayoutParams(-2, -2));
        outlook = new Outlook(ui, handler, weather, events);
        clock.setClockTapListener(ui, outlook);
        date.setOnClickListener(v -> outlook.onDateTap());
        weather.setOnClickListener(v -> outlook.onWeatherTap());

        home.addView(media.media);
        home.addView(media.music);

        favBox = new LinearLayout(activity);
        favBox.setId(R.id.home_favourites);
        favBox.setOrientation(LinearLayout.VERTICAL);
        // The favourites panel keeps its chosen height whatever it holds; past that it scrolls.
        favScroll = new ScrollView(activity) {
            @Override
            protected void onMeasure(int w, int h) {
                int max = Layout.appsHeight(prefs, getResources().getDisplayMetrics().heightPixels); // chosen in Settings
                super.onMeasure(w, Positions.fixedHeightSpec(h, max));
            }
        };
        favScroll.setId(R.id.home_favourites_panel);
        favScroll.setSaveEnabled(false); // an id would otherwise restore its scroll position into a rebuilt panel
        // The panel's empty part is the home too: the list fills the panel so a long-press there reaches it
        // (a scroll view itself never reports long-presses).
        favScroll.setFillViewport(true);
        ui.onLongPress(favBox, v -> { menus.home(); return true; });
        favScroll.setVerticalScrollBarEnabled(false);
        favScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        favScroll.setFadingEdgeLength(ui.dp(24));
        favScroll.setVerticalFadingEdgeEnabled(true);
        favScroll.setClipChildren(false);
        favBox.setClipChildren(false); // a small icon's counter sticks out of its row
        int room = ui.dp(Badge.overhangDp(Bricks.ICON_MIN)); // the first row's counter sticks out above it: room inside the panel, not outside
        favScroll.setPadding(0, room, 0, 0);
        favScroll.setClipToPadding(false);
        RowTargets targets = new RowTargets(favBox, ui.dp(Bricks.TARGET)); // rows can be shorter than the touch target
        favBox.setTouchDelegate(targets); // below the last row, in the panel
        home.setTouchDelegate(targets); // above the first
        favScroll.addView(favBox);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, -2);
        flp.topMargin = ui.dp(12) - room; // the rows stay where they were
        home.addView(favScroll, flp);
        root.addView(home, new FrameLayout.LayoutParams(-1, -1));
        home.getViewTreeObserver().addOnGlobalLayoutListener(activity::fitMoves); // after every layout: keep parts in bounds

        root.addView(list.pane, new FrameLayout.LayoutParams(-1, -1));

        alpha = new AlphabetView(activity);
        alpha.setId(R.id.home_alphabet);
        alpha.listener = activity::onLetter;
        alpha.onDoubleTap = activity::quickLock;
        root.addView(alpha, new FrameLayout.LayoutParams(-1, -1)); // full width: the wave can reach the screen centre
        FrameLayout.LayoutParams dbl = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        dbl.setMargins(ui.dp(16), ui.dp(8), ui.dp(16), 0);
        root.addView(drag.bar, dbl);

        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(ui.dp(60), ui.dp(60), Gravity.BOTTOM | Gravity.END);
        fp.bottomMargin = ui.dp(36);
        fp.setMarginEnd(ui.dp(28));
        root.addView(fab.view, fp);

        gestures = new GestureDetector(activity, new GestureDetector.SimpleOnGestureListener() {
            boolean listAtTop; // on touch-down: a downward fling then closes the list instead of scrolling it

            @Override
            public boolean onDown(MotionEvent e) {
                listAtTop = !list.list.canScrollVertically(-1);
                return false;
            }

            @Override public boolean onScroll(MotionEvent a, MotionEvent e, float dx, float dy) {
                return openWidgets(a, e, 0);
            }

            private boolean openWidgets(MotionEvent a, MotionEvent e, float vx) {
                if (a == null || ui.touchHasGesture) return false;
                float dp = activity.getResources().getDisplayMetrics().density;
                if (!Gestures.opensWidgetPanel((e.getRawX() - a.getRawX()) / dp,
                        (e.getRawY() - a.getRawY()) / dp, vx / dp, activity.listMode, alpha.inColumn(a.getRawX()))) return false;
                activity.showWidgets();
                ui.touchHasGesture = true;
                return true;
            }

            @Override
            public boolean onFling(MotionEvent a, MotionEvent e, float vx, float vy) {
                if (a == null || ui.touchHasGesture) return false;
                if (openWidgets(a, e, vx)) return true;
                if (Math.abs(vy) < Math.abs(vx) * 1.5f) return false;
                if (activity.listMode) { // in the app list: a flick down anywhere (not on the letters) goes home
                    if (vy > 0 && listAtTop && !alpha.inColumn(a.getRawX())
                            && !(list.searching && activity.inOppositeAlphabetEdgeGap(a.getRawX()))) activity.showHome();
                    return false;
                }
                // A fling that scrolls the favourites is not a "swipe up for search / down for notifications".
                Rect r = new Rect();
                favScroll.getGlobalVisibleRect(r);
                if (r.contains((int) a.getRawX(), (int) a.getRawY()) && favScroll.canScrollVertically(vy > 0 ? -1 : 1)) return false;
                if (vy > 0) activity.expandNotifications();
                else if (prefs.getBoolean("swipe_search", true)) activity.showList(true);
                return true;
            }
        });
        return root;
    }
}
