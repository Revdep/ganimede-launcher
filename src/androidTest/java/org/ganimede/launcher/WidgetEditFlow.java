package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Process;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.CoordinatesProvider;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.espresso.matcher.BoundedMatcher;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Step 4: long-press edit mode of the widget panel: remove with confirmation, height handle, edge drop, TalkBack. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class WidgetEditFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final List<Integer> allocated = new ArrayList<>();
    private AppWidgetHost widgetHost;
    private ActivityScenario<Activity> home;

    @After
    public void releaseWidgets() {
        if (home != null) home.close();
        if (widgetHost != null) for (int id : allocated) widgetHost.deleteAppWidgetId(id);
    }

    @Test
    public void longPressShowsTheRemoveButtonAndTheHandleOfThatWidgetOnly() {
        List<Integer> ids = open(2);
        onView(withId(R.id.widget_panel_remove)).check(doesNotExist());
        onView(widget(ids.get(0))).perform(longClick());
        onView(withId(R.id.widget_panel_remove)).check(matches(isDisplayed()));
        onView(withId(R.id.widget_panel_handle)).check(matches(isDisplayed()));
        onView(allOf(withId(R.id.widget_panel_remove), isInCell(ids.get(0)))).check(matches(isDisplayed()));
        onView(allOf(withId(R.id.widget_panel_handle), isInCell(ids.get(0)))).check(matches(isDisplayed()));
    }

    @Test
    public void removeAsksFirstCancelKeepsTheWidgetConfirmRemovesItAndFreesItsId() {
        List<Integer> ids = open(2);
        String stack = ganimede.prefs().getString("stack", null);
        onView(widget(ids.get(0))).perform(longClick());

        onView(withId(R.id.widget_panel_remove)).perform(click());
        onView(withId(R.id.ask_negative)).perform(click());
        assertEquals("Cancel removed something", stack, ganimede.prefs().getString("stack", null));
        onView(widget(ids.get(0))).check(matches(isDisplayed()));

        onView(withId(R.id.widget_panel_remove)).perform(click());
        onView(withId(R.id.ask_positive)).perform(click());
        assertEquals("Confirm did not take the widget off the stack", String.valueOf(ids.get(1)),
                ganimede.prefs().getString("stack", null));
        onView(widget(ids.get(0))).check(doesNotExist());
        assertNull("the removed widget's id was not freed",
                AppWidgetManager.getInstance(app).getAppWidgetInfo(ids.get(0)));
    }

    @Test
    public void handleChangesTheHeightInFourDpStepsAndReleaseSavesIt() {
        int id = open(1).get(0);
        int natural = heightDp(id);
        onView(widget(id)).perform(longClick());

        onView(withId(R.id.widget_panel_handle)).perform(drag(0, 41 * density()));
        int expected = step(natural + 41);
        assertEquals("the saved height", id + ":" + expected, ganimede.prefs().getString("stack", null));
        assertEquals("the height on screen", expected, heightDp(id));
    }

    @Test
    public void handleStopsAtTheBottomOfThePage() {
        int id = open(1).get(0);
        onView(widget(id)).perform(longClick());

        onView(withId(R.id.widget_panel_handle)).perform(new GeneralSwipeAction(Swipe.FAST,
                GeneralLocationOf.view(), GeneralLocationOf.screenBottom(), Press.FINGER));
        View hosted = capture(R.id.widget_panel_widget);
        onView(withId(R.id.widget_panel_content)).check((content, missing) -> {
            if (missing != null) throw missing;
            int bottom = (int) (content.getHeight() / density());
            assertEquals("the saved height stops at the page bottom", id + ":" + bottom,
                    ganimede.prefs().getString("stack", null));
            assertTrue("the widget is cut by its page", bounds(hosted).bottom <= bounds(content).bottom);
        });
    }

    @Test
    public void draggingTheWidgetToTheRightEdgeMakesANewPageForIt() {
        List<Integer> ids = open(2);
        onView(widget(ids.get(0))).perform(holdThenDragToRightEdge());
        // the system delivers the drop after the last injected touch: wait for the panel the drop rebuilds
        ViewConditionIdlingResource.await("the new page", capture(R.id.widget_panel_carousel),
                carousel -> carousel.isAttachedToWindow() && pagesIn(carousel) == 2);

        assertEquals("the dragged widget did not get its own page", ids.get(1) + "|" + ids.get(0),
                ganimede.prefs().getString("stack", null));
    }

    @Test
    public void talkBackActionsGrowShrinkAndMoveToTheNextPage() {
        List<Integer> ids = open(2);
        int natural = heightDp(ids.get(0));
        onView(cell(ids.get(0))).check((cell, missing) -> {
            if (missing != null) throw missing;
            List<Integer> actions = new ArrayList<>();
            for (AccessibilityNodeInfo.AccessibilityAction a : cell.createAccessibilityNodeInfo().getActionList())
                actions.add(a.getId());
            assertTrue("Grow", actions.contains(R.id.action_grow));
            assertTrue("Shrink", actions.contains(R.id.action_shrink));
            assertTrue("Move to the next page", actions.contains(R.id.action_move_later));
        });

        onView(cell(ids.get(0))).perform(accessibility(R.id.action_grow));
        int grown = step(natural + 4), shrunk = step(step(grown - 4) - 4);
        assertEquals("Grow", ids.get(0) + ":" + grown + "," + ids.get(1), ganimede.prefs().getString("stack", null));
        onView(cell(ids.get(0))).perform(accessibility(R.id.action_shrink), accessibility(R.id.action_shrink));
        assertEquals("Shrink", ids.get(0) + ":" + shrunk + "," + ids.get(1), ganimede.prefs().getString("stack", null));
        onView(cell(ids.get(0))).perform(accessibility(R.id.action_move_later));
        assertEquals("Move to the next page", ids.get(1) + "|" + ids.get(0) + ":" + shrunk,
                ganimede.prefs().getString("stack", null));
    }

    // ---- the panel with real Clock Stopwatch widgets

    private List<Integer> open(int count) {
        List<Integer> ids = realStopwatchWidgets(count);
        List<String> stored = new ArrayList<>();
        for (int id : ids) stored.add(String.valueOf(id));
        ganimede.seed().putString("fav", "").putString("stack", String.join(",", stored)).commit();
        home = ActivityScenario.launch(new Intent(Intent.ACTION_MAIN)
                .setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".MainActivity"));
        onView(withId(R.id.home_screen)).perform(new GeneralSwipeAction(Swipe.FAST,
                androidx.test.espresso.action.GeneralLocation.CENTER,
                androidx.test.espresso.action.GeneralLocation.CENTER_LEFT, Press.FINGER));
        View panel = capture(R.id.widget_panel);
        ViewConditionIdlingResource.await("widget panel opening", panel, v -> {
            Rect b = bounds(v);
            return v.isAttachedToWindow() && b.left < b.right && b.right == v.getRootView().getWidth();
        });
        return ids;
    }

    private List<Integer> realStopwatchWidgets(int count) {
        Shell.run("appwidget grantbind --package " + GanimedeRule.PKG);
        AppWidgetManager manager = AppWidgetManager.getInstance(app);
        AppWidgetProviderInfo stopwatch = null;
        for (AppWidgetProviderInfo info : manager.getInstalledProvidersForProfile(Process.myUserHandle())) {
            String label = String.valueOf(info.loadLabel(app.getPackageManager())).toLowerCase(Locale.ROOT);
            if (info.provider.getPackageName().equals("com.google.android.deskclock") && label.contains("stopwatch")) {
                stopwatch = info;
                break;
            }
        }
        assertTrue("the Pixel Clock Stopwatch widget fixture is not installed", stopwatch != null);
        widgetHost = new AppWidgetHost(app, 1024);
        for (int i = 0; i < count; i++) {
            int id = widgetHost.allocateAppWidgetId();
            assertTrue("the real Stopwatch widget could not be bound",
                    manager.bindAppWidgetIdIfAllowed(id, stopwatch.getProfile(), stopwatch.provider, null));
            allocated.add(id);
        }
        return List.copyOf(allocated);
    }

    // ---- views, gestures, actions

    private static Matcher<View> widget(int appWidgetId) {
        return allOf(withId(R.id.widget_panel_widget), new BoundedMatcher<View, AppWidgetHostView>(AppWidgetHostView.class) {
            @Override protected boolean matchesSafely(AppWidgetHostView view) { return view.getAppWidgetId() == appWidgetId; }
            @Override public void describeTo(Description d) { d.appendText("app widget " + appWidgetId); }
        });
    }

    private static Matcher<View> cell(int appWidgetId) {
        return allOf(withId(R.id.widget_panel_cell),
                androidx.test.espresso.matcher.ViewMatchers.hasDescendant(widget(appWidgetId)));
    }

    private static Matcher<View> isInCell(int appWidgetId) {
        return androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA(cell(appWidgetId));
    }

    private int heightDp(int appWidgetId) {
        int[] px = new int[1];
        onView(widget(appWidgetId)).check((view, missing) -> {
            if (missing != null) throw missing;
            px[0] = view.getHeight();
        });
        return Math.round(px[0] / density());
    }

    /** A height on the 4 dp grid. */
    private static int step(int dp) { return Math.round(dp / 4f) * 4; }

    private float density() { return app.getResources().getDisplayMetrics().density; }

    private static int pagesIn(View root) {
        if (root.getId() == R.id.widget_panel_page) return 1;
        int count = 0;
        if (root instanceof ViewGroup group)
            for (int i = 0; i < group.getChildCount(); i++) count += pagesIn(group.getChildAt(i));
        return count;
    }

    private static View capture(int id) {
        View[] result = new View[1];
        onView(withId(id)).check((view, missing) -> {
            if (missing != null) throw missing;
            result[0] = view;
        });
        return result[0];
    }

    /** Moves the finger from the view's centre by (dx, dy) pixels. */
    private static ViewAction drag(float dx, float dy) {
        CoordinatesProvider to = view -> {
            Rect b = bounds(view);
            return new float[]{b.centerX() + dx, b.centerY() + dy};
        };
        return new GeneralSwipeAction(Swipe.SLOW, GeneralLocationOf.view(), to, Press.FINGER);
    }

    /** Holds the finger on the widget until the long-press fires, then moves it to the right edge of the screen. */
    private static ViewAction holdThenDragToRightEdge() {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "long-press, then drag to the right edge"; }
            @Override public void perform(UiController ui, View view) {
                Rect b = bounds(view);
                float x = b.centerX(), y = b.centerY(), endX = view.getRootView().getWidth() - 2;
                long down = SystemClock.uptimeMillis();
                inject(ui, down, down, MotionEvent.ACTION_DOWN, x, y);
                ui.loopMainThreadForAtLeast(ViewConfiguration.getLongPressTimeout() + 400);
                int steps = 12;
                for (int i = 1; i <= steps; i++) {
                    inject(ui, down, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE, x + (endX - x) * i / steps, y);
                    ui.loopMainThreadForAtLeast(40);
                }
                inject(ui, down, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, endX, y);
            }
        };
    }

    private static void inject(UiController ui, long down, long time, int action, float x, float y) {
        MotionEvent e = MotionEvent.obtain(down, time, action, x, y, 0);
        try {
            assertTrue("the touch was not injected", ui.injectMotionEvent(e));
        } catch (androidx.test.espresso.InjectEventSecurityException ex) {
            throw new AssertionError(ex);
        } finally {
            e.recycle();
        }
    }

    private static ViewAction accessibility(int action) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "accessibility action " + action; }
            @Override public void perform(UiController ui, View view) {
                assertTrue("the view did not take the accessibility action", view.performAccessibilityAction(action, null));
            }
        };
    }

    private static Rect bounds(View view) {
        int[] xy = new int[2];
        view.getLocationOnScreen(xy);
        return new Rect(xy[0], xy[1], xy[0] + view.getWidth(), xy[1] + view.getHeight());
    }

    /** Swipe end points that depend on the view or the screen. */
    private static final class GeneralLocationOf {
        static CoordinatesProvider view() {
            return v -> {
                Rect b = bounds(v);
                return new float[]{b.centerX(), b.centerY()};
            };
        }

        static CoordinatesProvider screenBottom() {
            return v -> new float[]{bounds(v).centerX(), v.getRootView().getHeight() - 120}; // above the system gesture zone
        }
    }
}
