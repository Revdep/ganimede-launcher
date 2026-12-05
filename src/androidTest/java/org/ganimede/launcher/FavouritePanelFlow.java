package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Review of b15: the favourites panel keeps its chosen height and scrolls (HomeScreen: favScroll). Rows past it are not drawn
 * outside it, and a touch outside it opens nothing, even on a row scrolled half or almost entirely out of it. Each check, and
 * the assertion that replaced it:
 * <pre>
 * No favourite is drawn outside the panel                                    noFavouriteIsDrawnOutsideThePanel
 *   at the top, a row and a half down, at the end                            a clipping parent matches the viewport; every row's visible bounds equal its intersection with it
 * A tap just outside the panel opens nothing on a row half out of it        aTapJustOutsideThePanelOpensNothingOnARowHalfOutOfIt
 *   no app started                                                           the log's barrier read, no START in ActivityTaskManager before it
 *   the Home is still the app on screen, focused                             the current package is Ganimede's; the Home window has the focus
 * A row scrolled almost out has no touch target outside the panel           aRowScrolledAlmostOutHasNoTouchTargetOutsideThePanel
 *   the same two, 20 dp under the panel                                      as above
 * </pre>
 * The tap's effect has no state of its own to wait for: the barrier is a line the test logs after the tap; the log is in order,
 * so a START the tap caused is before it.
 */
@RunWith(AndroidJUnit4.class)
public final class FavouritePanelFlow {
    private static final String FAV = String.join("\n",
            "com.google.android.calendar/com.android.calendar.AllInOneActivity", "com.google.android.deskclock/com.android.deskclock.DeskClock",
            "com.google.android.contacts/com.android.contacts.activities.PeopleActivity", "com.android.camera2/com.android.camera.CameraLauncher",
            "com.android.chrome/com.google.android.apps.chrome.Main", "com.android.vending/.AssetBrowserActivity",
            "com.google.android.apps.docs/.app.NewMainProxyActivity", "com.google.android.apps.maps/com.google.android.maps.MapsActivity",
            "com.google.android.apps.messaging/.ui.ConversationListActivity", "com.google.android.apps.photos/.home.HomeActivity",
            "com.google.android.apps.youtube.music/.activities.MusicActivity", "com.google.android.dialer/.extensions.GoogleDialtactsActivity");

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> scenario;
    private View panel;

    @After public void closeHome() {
        if (scenario != null) scenario.close();
    }

    /** The favourites in a panel of {@code share}% of the screen, too small for them: it scrolls. */
    private void home(int icon, int share) {
        assertTrue(ganimede.seed().putString("fav", FAV).putInt("icon_size", icon).putInt("fav_gap", 0)
                .putBoolean("hide_labels", true).putInt("list_apps_h", share).commit());
        scenario = WidgetPanelKit.launchHome();
        panel = WidgetPanelKit.capture(R.id.home_favourites_panel);
        // the tests need the fourth row at most: a favourite of this list the device lacks is left out of the column
        ViewConditionIdlingResource.await("favourites panel laid out", panel, view -> {
            View favourites = view.findViewById(R.id.home_favourites);
            return view.hasWindowFocus() && view.isLaidOut() && view.getWidth() > 0 && view.getHeight() > 0
                    && favourites instanceof ViewGroup && ((ViewGroup) favourites).getChildCount() >= 4
                    && !view.getRootView().isLayoutRequested();
        });
    }

    @Test
    public void noFavouriteIsDrawnOutsideThePanel() {
        home(56, 20);
        for (int scroll : new int[]{0, 1, 2}) {
            onView(withId(R.id.home_favourites_panel)).perform(inspectOutside(scroll));
        }
    }

    @Test
    public void aTapJustOutsideThePanelOpensNothingOnARowHalfOutOfIt() {
        home(56, 20);
        float[] at = new float[2];
        onView(withId(R.id.home_favourites_panel)).perform(placeRowOutside(false, at));
        opensNothing(at, "6 dp above the panel, over a row half scrolled out of it");
    }

    @Test
    public void aRowScrolledAlmostOutHasNoTouchTargetOutsideThePanel() {
        home(20, 10);
        float[] at = new float[2];
        onView(withId(R.id.home_favourites_panel)).perform(placeRowOutside(true, at));
        opensNothing(at, "20 dp under the panel, next to a row with one pixel in it");
    }

    private void opensNothing(float[] at, String where) {
        Shell.run("logcat -c");
        onView(withId(R.id.home_screen)).perform(WidgetPanelKit.clickAt(at[0], at[1]));
        Shell.run("log -t TapBarrier done"); // the log is in arrival order: once this line is read, a START the tap caused is before it
        Notifications.awaitSystem(() -> "the log never showed the barrier",
                () -> Shell.run("logcat -d -s TapBarrier:I").contains("done"));
        String started = Shell.run("logcat -d -s ActivityTaskManager:I");
        assertTrue("a tap " + where + " started an app: " + started, !started.contains("START u0"));
        assertEquals("a tap " + where + " opened another app", GanimedeRule.PKG,
                UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).getCurrentPackageName());
        ViewConditionIdlingResource.await("Home stayed focused after a clipped-row tap", panel,
                view -> view.isAttachedToWindow() && view.hasWindowFocus());
        onView(withId(R.id.home_screen)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("a tap " + where + " left the Home", view.isShown() && view.hasWindowFocus());
        });
    }

    private static ViewAction inspectOutside(int scroll) {
        return action("inspect favourites clipping", (ui, view) -> {
            ViewGroup column = view.findViewById(R.id.home_favourites);
            int y = scroll == 0 ? 0 : scroll == 1
                    ? column.getChildAt(1).getTop() + column.getChildAt(1).getHeight() / 2
                    : column.getHeight() - view.getHeight();
            view.scrollTo(0, y);
            ui.loopMainThreadUntilIdle();
            assertEquals("the requested scroll position is reached", y, view.getScrollY());
            ViewGroup boundary = (ViewGroup) view.getParent();
            assertTrue("the panel's parent clips its drawing, including every descendant", boundary.getClipChildren());
            Rect viewport = WidgetPanelKit.bounds(view);
            assertEquals("the clipping boundary is exactly the panel", viewport, WidgetPanelKit.bounds(boundary));
            assertTrue("the fixture scrolls", column.getHeight() > view.getHeight());
            for (int i = 0; i < column.getChildCount(); i++) {
                View row = column.getChildAt(i);
                Rect expected = WidgetPanelKit.bounds(row), visible = new Rect();
                boolean intersects = expected.intersect(viewport);
                assertEquals("row " + i + " is visible only inside the panel at scroll " + y,
                        intersects, row.getGlobalVisibleRect(visible));
                if (intersects) assertEquals("the whole part of row " + i + " within the panel remains visible", expected, visible);
                assertDescendantsWithin(row, viewport);
            }
        });
    }

    private static ViewAction placeRowOutside(boolean last, float[] at) {
        return action("scroll a favourite row across the panel edge", (ui, view) -> {
            ViewGroup column = view.findViewById(R.id.home_favourites);
            View row = column.getChildAt(last ? column.getChildCount() - 1 : 3);
            view.scrollTo(0, last ? row.getTop() - view.getHeight() + 1 : row.getTop() + row.getHeight() / 2);
            ui.loopMainThreadUntilIdle();
            int[] pa = new int[2], ra = new int[2];
            view.getLocationOnScreen(pa);
            row.getLocationOnScreen(ra);
            float dp = view.getResources().getDisplayMetrics().density;
            at[0] = ra[0] + row.getWidth() / 2f;
            at[1] = last ? pa[1] + view.getHeight() + 20 * dp : pa[1] - 6 * dp;
        });
    }

    private interface Action { void perform(UiController ui, View view); }

    private static ViewAction action(String description, Action action) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return description; }
            @Override public void perform(UiController ui, View view) { action.perform(ui, view); }
        };
    }

    private static void assertDescendantsWithin(View view, Rect viewport) {
        Rect visible = new Rect();
        if (view.getGlobalVisibleRect(visible))
            assertTrue("a favourite's descendant is clipped to the panel: " + visible + " in " + viewport, viewport.contains(visible));
        if (view instanceof ViewGroup group)
            for (int i = 0; i < group.getChildCount(); i++) assertDescendantsWithin(group.getChildAt(i), viewport);
    }
}
