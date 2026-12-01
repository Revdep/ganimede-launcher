package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.function.Supplier;

/** Issue 102: the alphabet's 58 dp edge zones and the favourites stay aligned on Home and preview. */
@RunWith(AndroidJUnit4.class)
public final class AlphabetZonesFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void oppositeEdgeScrollsFrom50Dp() {
        for (boolean left : new boolean[]{false, true}) {
            ganimede.seed().putBoolean("left_handed", left).commit();
            try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
                onView(withId(R.id.home_alphabet)).perform(oppositeEdgeSwipe(left));
                onView(withId(R.id.app_search)).check(matches(isDisplayed()));
            }
        }
    }

    @Test
    public void appBlockOutsideBothZones() {
        for (boolean left : new boolean[]{false, true})
            for (int stored : new int[]{4, 40}) {
                ganimede.seed().putBoolean("left_handed", left).putInt("apps_offset", stored).putString("fav", CALENDAR).commit();
                try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
                    View favourites = WidgetPanelKit.capture(R.id.home_favourites);
                    awaitRows(favourites, 1);
                    onView(withId(R.id.home_favourites)).check((panel, missing) -> {
                        if (missing != null) throw missing;
                        Rect row = bounds(((ViewGroup) panel).getChildAt(0));
                        View root = panel.getRootView();
                        float dp = panel.getResources().getDisplayMetrics().density;
                        String what = (left ? "left-handed" : "right-handed") + ", apps_offset " + stored
                                + ": the favourites span " + row.left / dp + ".." + row.right / dp + " dp of "
                                + root.getWidth() / dp + ", the zones are 0..58 and " + (root.getWidth() / dp - 58) + "..";
                        assertTrue(what, row.left >= 58 * dp - 1 && row.right <= root.getWidth() - 58 * dp + 1);
                    });
                }
            }
    }

    @Test
    public void previewDrawsTheFavouritesWhereTheHomeDoes() {
        ganimede.seed().putInt("apps_offset", 4).putString("fav", CALENDAR).commit();
        int[] homeBounds;
        float want;
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            View favourites = WidgetPanelKit.capture(R.id.home_favourites);
            homeBounds = settled(favourites, () -> homeBounds(favourites));
            View root = favourites.getRootView();
            want = 58 * favourites.getResources().getDisplayMetrics().density * 1000 / root.getWidth();
        }

        Intent settingsIntent = new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity");
        int[] previewBounds;
        try (ActivityScenario<Activity> settings = ActivityScenario.launch(settingsIntent)) {
            View preview = WidgetPanelKit.capture(R.id.settings_preview);
            View mark = WidgetPanelKit.capture(R.id.settings_preview_favourites);
            View rows = WidgetPanelKit.capture(R.id.settings_preview_favourite_rows);
            previewBounds = settled(preview, () -> previewBounds(preview, mark, rows));
        }
        assertTrue("favourites start in thousandths of their frame: home " + homeBounds[0] + ", preview "
                        + previewBounds[0] + ", expected 58 dp = " + want,
                Math.abs(homeBounds[0] - want) <= 8 && Math.abs(previewBounds[0] - want) <= 8);
    }

    @Test
    public void backFromTheExtremeOppositeEdgeClosesTheMenu() {
        for (boolean left : new boolean[]{false, true}) {
            ganimede.seed().putBoolean("left_handed", left).commit();
            try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
                onView(withId(R.id.home_screen)).perform(longClick());
                View menu = WidgetPanelKit.captureInDialog(R.id.menu_sheet);
                View frame = (View) menu.getParent();
                ViewConditionIdlingResource.await("home menu open", frame,
                        v -> v.hasWindowFocus() && v.getScaleX() == 1 && v.getTranslationY() == 0);
                onView(withId(R.id.menu_settings)).check(matches(isDisplayed()));
                onView(withId(R.id.menu_sheet)).perform(systemBackSwipe(left));
                ViewConditionIdlingResource.await("edge Back closed the home menu", menu, v -> !v.isAttachedToWindow());
                onView(withId(R.id.menu_sheet)).check(doesNotExist());
            }
        }
    }

    private static ViewAction oppositeEdgeSwipe(boolean leftHanded) {
        return new GeneralSwipeAction(Swipe.SLOW, view -> point(view, leftHanded, 50 * density(view), 0.5f),
                view -> point(view, leftHanded, 50 * density(view), 0.8f), Press.FINGER);
    }

    private static ViewAction systemBackSwipe(boolean leftHanded) {
        return new GeneralSwipeAction(Swipe.FAST, view -> point(view, leftHanded, 2, 0.5f),
                view -> point(view, leftHanded, 200, 0.5f), Press.FINGER);
    }

    private static float[] point(View view, boolean fromRight, float fromEdge, float heightFraction) {
        View root = view.getRootView();
        int[] at = new int[2];
        root.getLocationOnScreen(at);
        return new float[]{at[0] + (fromRight ? root.getWidth() - fromEdge : fromEdge),
                at[1] + root.getHeight() * heightFraction};
    }

    private static float density(View view) {
        return view.getResources().getDisplayMetrics().density;
    }

    private static void awaitRows(View favourites, int count) {
        ViewConditionIdlingResource.await("favourite rows laid out", favourites, view -> {
            if (!(view instanceof ViewGroup group) || group.getChildCount() != count) return false;
            for (int i = 0; i < count; i++) {
                View row = group.getChildAt(i);
                if (!row.isLaidOut() || row.getAlpha() != 1 || row.getTranslationX() != 0 || row.getTranslationY() != 0)
                    return false;
            }
            return true;
        });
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

    private static int[] homeBounds(View favourites) {
        if (!(favourites instanceof ViewGroup group) || group.getChildCount() == 0) return null;
        Rect first = bounds(group.getChildAt(0)), last = bounds(group.getChildAt(group.getChildCount() - 1));
        Rect frame = bounds(favourites.getRootView());
        return thousandths(frame.left, frame.top, frame.width(), frame.height(), first.left, first.top, last.right, last.bottom);
    }

    private static int[] previewBounds(View preview, View mark, View rows) {
        if (!(rows instanceof ViewGroup group) || group.getChildCount() == 0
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

    private static int[] thousandths(float frameLeft, float frameTop, float frameWidth, float frameHeight,
            float left, float top, float right, float bottom) {
        return new int[]{Math.round((left - frameLeft) * 1000 / frameWidth),
                Math.round((top - frameTop) * 1000 / frameHeight),
                Math.round((right - frameLeft) * 1000 / frameWidth),
                Math.round((bottom - frameTop) * 1000 / frameHeight)};
    }
}
