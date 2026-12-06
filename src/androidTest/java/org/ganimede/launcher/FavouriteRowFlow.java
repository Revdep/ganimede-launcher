package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.Condition;
import androidx.test.uiautomator.UiDevice;

import org.ganimede.launcher.core.FavouriteRow;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Issue 101: favourite rows match the Settings preview and keep their 48 dp touch targets. */
@RunWith(AndroidJUnit4.class)
public final class FavouriteRowFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity",
            CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    private static final int TOLERANCE = 15;
    private static final int[] GAPS_DP = {12, 16};

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @After public void noClock() {
        Notifications.noClock();
    }

    @Test
    public void homeRowsFollowTheIconLikeThePreview() {
        for (boolean hidden : new boolean[]{true, false})
            for (int size : hidden ? new int[]{20, 32, 56} : new int[]{20}) {
                ganimede.seed().putString("fav", CALENDAR + "\n" + CLOCK).putInt("icon_size", size).putInt("fav_gap", 0)
                        .putBoolean("hide_labels", hidden).commit();
                int[] home = homeBounds();
                int[] preview = previewBounds();
                String what = "icon " + size + " dp, names " + (hidden ? "hidden" : "shown")
                        + ": favourites top/bottom in thousandths of the frame, home " + home[1] + "/" + home[3]
                        + ", preview " + preview[1] + "/" + preview[3];
                assertTrue(what, Math.abs(home[3] - home[1] - (preview[3] - preview[1])) <= TOLERANCE);
            }
    }

    @Test
    public void aTapBetweenTwoSmallRowsOpensTheNearerOne() {
        ganimede.seed().putString("fav", CALENDAR + "\n" + CLOCK).putInt("icon_size", 20).putInt("fav_gap", 0)
                .putBoolean("hide_labels", true).commit();

        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            View favourites = WidgetPanelKit.capture(R.id.home_favourites);
            ViewConditionIdlingResource.await("two favourite rows laid out", favourites, view -> FavouriteBounds.rowsAtRest(view, 2));
            Rect[] rows = rows(favourites);
            float dp = FavouriteBounds.density(favourites), x = rows[1].left + 12 * dp;
            onView(withId(R.id.home_screen)).perform(WidgetPanelKit.clickAt(x, (rows[0].bottom + rows[1].top) / 2f + 2));
            awaitOpened("the line between the rows, nearer the Clock one");
        }

        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            View favourites = WidgetPanelKit.capture(R.id.home_favourites);
            ViewConditionIdlingResource.await("two favourite rows laid out", favourites, view -> FavouriteBounds.rowsAtRest(view, 2));
            Rect[] rows = rows(favourites);
            float dp = FavouriteBounds.density(favourites), x = rows[1].left + 12 * dp;
            onView(withId(R.id.home_screen)).perform(WidgetPanelKit.clickAt(x, (rows[1].top + rows[1].bottom) / 2f + 20 * dp));
            awaitOpened("20 dp under the centre of the Clock row");
        }
    }

    @Test
    public void spacingGrowsTheRowsWithNamesShown() {
        int[][] height = new int[2][2];
        float screenHeightDp = 0;
        for (int gap = 0; gap < 2; gap++) {
            ganimede.seed().putString("fav", CALENDAR + "\n" + CLOCK).putInt("icon_size", 20).putInt("fav_gap", GAPS_DP[gap])
                    .putBoolean("hide_labels", false).commit();
            int[] home = homeBounds();
            screenHeightDp = lastScreenHeightDp;
            int[] preview = previewBounds();
            height[gap] = new int[]{home[3] - home[1], preview[3] - preview[1]};
        }
        // from 4 dp up each row grows by twice the gap step (Badge.OVERHANG_DP is already in the box)
        float want = 2 * (FavouriteRow.rowHeightDp(20, GAPS_DP[1]) - FavouriteRow.rowHeightDp(20, GAPS_DP[0])) * 1000 / screenHeightDp;
        for (int where = 0; where < 2; where++)
            assertTrue((where == 0 ? "home" : "preview") + ": gap " + GAPS_DP[0] + " -> " + GAPS_DP[1] + " dp should add " + want
                            + " thousandths to the two rows, they went from " + height[0][where] + " to " + height[1][where],
                    height[1][where] - height[0][where] >= want - 1.5f);
    }

    private float lastScreenHeightDp;

    private int[] homeBounds() {
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            View favourites = WidgetPanelKit.capture(R.id.home_favourites);
            int[] result = FavouriteBounds.home(favourites, 2);
            lastScreenHeightDp = favourites.getRootView().getHeight() / FavouriteBounds.density(favourites);
            return result;
        }
    }

    private static int[] previewBounds() {
        Intent intent = new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity");
        try (ActivityScenario<Activity> settings = ActivityScenario.launch(intent)) {
            View preview = WidgetPanelKit.capture(R.id.settings_preview);
            View mark = WidgetPanelKit.capture(R.id.settings_preview_favourites);
            View rows = WidgetPanelKit.capture(R.id.settings_preview_favourite_rows);
            return FavouriteBounds.preview(preview, mark, rows, 2);
        }
    }

    /** Waits for deskclock in front: also IconOpenFlow (issue 207). */
    static void awaitOpened(String where) {
        Condition<UiDevice, Boolean> condition = device -> {
            String pkg = device.getCurrentPackageName();
            return pkg != null && pkg.contains("deskclock");
        };
        assertTrue("a tap on " + where + " did not open deskclock",
                UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).wait(condition, 15_000));
    }

    private static Rect[] rows(View favourites) {
        ViewGroup group = (ViewGroup) favourites;
        return new Rect[]{WidgetPanelKit.bounds(group.getChildAt(0)), WidgetPanelKit.bounds(group.getChildAt(1))};
    }
}
