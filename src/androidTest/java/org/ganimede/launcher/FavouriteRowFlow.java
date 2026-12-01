package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.Condition;
import androidx.test.uiautomator.UiDevice;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import org.hamcrest.Matcher;

import java.util.Arrays;
import java.util.function.Supplier;

/** Issue 101: favourite rows match the Settings preview and keep their 48 dp touch targets. */
@RunWith(AndroidJUnit4.class)
public final class FavouriteRowFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity",
            CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    private static final int TOLERANCE = 15;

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
            ViewConditionIdlingResource.await("two favourite rows laid out", favourites, FavouriteRowFlow::twoRowsAtRest);
            Rect[] rows = rows(favourites);
            float dp = density(favourites), x = rows[1].left + 12 * dp;
            onView(withId(R.id.home_screen)).perform(clickAt(x, (rows[0].bottom + rows[1].top) / 2f + 2));
            awaitOpened("the line between the rows, nearer the Clock one");
        }

        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            View favourites = WidgetPanelKit.capture(R.id.home_favourites);
            ViewConditionIdlingResource.await("two favourite rows laid out", favourites, FavouriteRowFlow::twoRowsAtRest);
            Rect[] rows = rows(favourites);
            float dp = density(favourites), x = rows[1].left + 12 * dp;
            onView(withId(R.id.home_screen)).perform(clickAt(x, (rows[1].top + rows[1].bottom) / 2f + 20 * dp));
            awaitOpened("20 dp under the centre of the Clock row");
        }
    }

    @Test
    public void spacingGrowsTheRowsWithNamesShown() {
        int[][] height = new int[2][2];
        float screenHeightDp = 0;
        for (int gap = 0; gap < 2; gap++) {
            ganimede.seed().putString("fav", CALENDAR + "\n" + CLOCK).putInt("icon_size", 20).putInt("fav_gap", 4 * gap)
                    .putBoolean("hide_labels", false).commit();
            int[] home = homeBounds();
            screenHeightDp = lastScreenHeightDp;
            int[] preview = previewBounds();
            height[gap] = new int[]{home[3] - home[1], preview[3] - preview[1]};
        }
        float want = 2 * 2 * 4 * 1000 / screenHeightDp;
        for (int where = 0; where < 2; where++)
            assertTrue((where == 0 ? "home" : "preview") + ": gap 0 -> 4 dp should add " + want
                            + " thousandths to the two rows, they went from " + height[0][where] + " to " + height[1][where],
                    height[1][where] - height[0][where] >= want - 1.5f);
    }

    private float lastScreenHeightDp;

    private int[] homeBounds() {
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            View favourites = WidgetPanelKit.capture(R.id.home_favourites);
            int[] result = settled(favourites, () -> readHomeBounds(favourites));
            lastScreenHeightDp = favourites.getRootView().getHeight() / density(favourites);
            return result;
        }
    }

    private static int[] previewBounds() {
        Intent intent = new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity");
        try (ActivityScenario<Activity> settings = ActivityScenario.launch(intent)) {
            View preview = WidgetPanelKit.capture(R.id.settings_preview);
            View mark = WidgetPanelKit.capture(R.id.settings_preview_favourites);
            View rows = WidgetPanelKit.capture(R.id.settings_preview_favourite_rows);
            return settled(preview, () -> readPreviewBounds(preview, mark, rows));
        }
    }

    private static ViewAction clickAt(float x, float y) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "tap the requested point inside the Home"; }
            @Override public void perform(UiController ui, View view) {
                float[] point = {x, y};
                MotionEvent down = MotionEvents.sendDown(ui, point, Press.FINGER.describePrecision()).down;
                assertTrue("Espresso injected the tap", MotionEvents.sendUp(ui, down, point));
                down.recycle();
            }
        };
    }

    private static void awaitOpened(String where) {
        Condition<UiDevice, Boolean> condition = device -> {
            String pkg = device.getCurrentPackageName();
            return pkg != null && pkg.contains("deskclock");
        };
        assertTrue("a tap on " + where + " did not open deskclock",
                UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).wait(condition, 15_000));
    }

    private static boolean twoRowsAtRest(View view) {
        if (!(view instanceof ViewGroup group) || group.getChildCount() != 2) return false;
        for (int i = 0; i < 2; i++) {
            View row = group.getChildAt(i);
            if (!row.isLaidOut() || row.getAlpha() != 1 || row.getTranslationX() != 0 || row.getTranslationY() != 0)
                return false;
        }
        return true;
    }

    private static Rect[] rows(View favourites) {
        ViewGroup group = (ViewGroup) favourites;
        return new Rect[]{bounds(group.getChildAt(0)), bounds(group.getChildAt(1))};
    }

    private static int[] settled(View anchor, Supplier<int[]> read) {
        int[][] previous = {null}, current = {null};
        ViewConditionIdlingResource.await("favourites laid out and settled", anchor, view -> {
            current[0] = read.get();
            if (current[0] == null) { previous[0] = null; return false; }
            boolean stable = Arrays.equals(previous[0], current[0]);
            previous[0] = current[0].clone();
            return stable;
        });
        return current[0];
    }

    private static int[] readHomeBounds(View favourites) {
        if (!(favourites instanceof ViewGroup group) || group.getChildCount() != 2) return null;
        Rect first = bounds(group.getChildAt(0)), last = bounds(group.getChildAt(1));
        Rect frame = bounds(favourites.getRootView());
        return thousandths(frame.left, frame.top, frame.width(), frame.height(), first.left, first.top, last.right, last.bottom);
    }

    private static int[] readPreviewBounds(View preview, View mark, View rows) {
        if (!(rows instanceof ViewGroup group) || group.getChildCount() != 2
                || !mark.isShown() || mark.getWidth() == 0 || mark.getHeight() == 0) return null;
        Rect box = bounds(preview), favs = bounds(mark);
        float dp = density(preview), top = box.top + 4 * dp, height = box.bottom - 8 * dp - top;
        float width = height * preview.getResources().getDisplayMetrics().widthPixels
                / preview.getResources().getDisplayMetrics().heightPixels;
        return thousandths((box.left + box.right - width) / 2, top, width, height,
                favs.left, favs.top, favs.right, favs.bottom);
    }

    private static Rect bounds(View view) {
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        return new Rect(at[0], at[1], at[0] + view.getWidth(), at[1] + view.getHeight());
    }

    private static float density(View view) {
        return view.getResources().getDisplayMetrics().density;
    }

    private static int[] thousandths(float frameLeft, float frameTop, float frameWidth, float frameHeight,
            float left, float top, float right, float bottom) {
        return new int[]{Math.round((left - frameLeft) * 1000 / frameWidth),
                Math.round((top - frameTop) * 1000 / frameHeight),
                Math.round((right - frameLeft) * 1000 / frameWidth),
                Math.round((bottom - frameTop) * 1000 / frameHeight)};
    }
}
