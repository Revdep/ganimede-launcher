package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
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


/**
 * Issue 102, in the terms of issue 184 (Magneti): the alphabet's 58 dp edge zones (its own band and the opposite edge's)
 * answer a swipe; the favourites keep out of both zones wherever they are saved (Magnets.begin and end), and the preview
 * draws them where the Home does.
 */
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

    /** Saved at the start edge or far past the alphabet, the favourites stay out of both 58 dp zones, on either hand. */
    @Test
    public void appBlockOutsideBothZones() {
        for (boolean left : new boolean[]{false, true})
            for (int stored : new int[]{4, 1000}) {
                PlaceholderKit.place(ganimede.seed().putBoolean("left_handed", left).putString("fav", CALENDAR), "apps", stored, 400).commit();
                try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
                    View favourites = WidgetPanelKit.capture(R.id.home_favourites);
                    ViewConditionIdlingResource.await("favourite rows laid out", favourites, view -> FavouriteBounds.rowsAtRest(view, 1));
                    onView(withId(R.id.home_favourites)).check((panel, missing) -> {
                        if (missing != null) throw missing;
                        Rect row = WidgetPanelKit.bounds(((ViewGroup) panel).getChildAt(0));
                        View root = panel.getRootView();
                        float dp = panel.getResources().getDisplayMetrics().density;
                        String what = (left ? "left-handed" : "right-handed") + ", m_apps_x " + stored
                                + ": the favourites span " + row.left / dp + ".." + row.right / dp + " dp of "
                                + root.getWidth() / dp + ", the zones are 0..58 and " + (root.getWidth() / dp - 58) + "..";
                        assertTrue(what, row.left >= 58 * dp - 1 && row.right <= root.getWidth() - 58 * dp + 1);
                    });
                }
            }
    }

    /** The favourites saved 4 dp from the start edge: the Home and the preview both draw them at the zone's 58 dp. */
    @Test
    public void previewDrawsTheFavouritesWhereTheHomeDoes() {
        PlaceholderKit.place(ganimede.seed().putString("fav", CALENDAR), "apps", 4, 400).commit();
        int[] homeBounds;
        float want;
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            View favourites = WidgetPanelKit.capture(R.id.home_favourites);
            homeBounds = FavouriteBounds.home(favourites, 1);
            View root = favourites.getRootView();
            want = 58 * favourites.getResources().getDisplayMetrics().density * 1000 / root.getWidth();
        }

        Intent settingsIntent = new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity");
        int[] previewBounds;
        try (ActivityScenario<Activity> settings = ActivityScenario.launch(settingsIntent)) {
            View preview = WidgetPanelKit.capture(R.id.settings_preview);
            View mark = WidgetPanelKit.capture(R.id.settings_preview_favourites);
            View rows = WidgetPanelKit.capture(R.id.settings_preview_favourite_rows);
            previewBounds = FavouriteBounds.preview(preview, mark, rows, 1);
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
                View menu = WidgetPanelKit.openHomeMenu();
                onView(withId(R.id.menu_settings)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).check(matches(isDisplayed()));
                onView(withId(R.id.menu_sheet)).perform(systemBackSwipe(left));
                ViewConditionIdlingResource.await("edge Back closed the home menu", menu, v -> !v.isAttachedToWindow());
                onView(withId(R.id.menu_sheet)).check(doesNotExist());
            }
        }
    }

    /** Issue 184 spec 9: the events lying on the letters' 58 dp band at the end edge; a tap there is theirs (the agenda). */
    @Test
    public void aTapOnTheEventsOverTheLettersReachesTheEvents() {
        CalendarKit.grantRead();
        try (CalendarKit calendar = new CalendarKit()) {
            calendar.event("Test event 1", 60, 30);
            try (ActivityScenario<Activity> home = eventsOnTheBand()) {
                float[] p = onTheBand();
                onView(withId(R.id.home_screen)).perform(WidgetPanelKit.clickAt(p[0], p[1]));
                onView(withId(R.id.ask_positive)).inRoot(isDialog()).check(matches(isDisplayed()));
            }
        }
    }

    /** The same place: a swipe up or down there is the letters' (they jump through the apps), never a tap on the events. */
    @Test
    public void aSwipeOnTheEventsOverTheLettersScrollsTheLetters() {
        CalendarKit.grantRead();
        try (CalendarKit calendar = new CalendarKit()) {
            calendar.event("Test event 1", 60, 30);
            try (ActivityScenario<Activity> home = eventsOnTheBand()) {
                float[] p = onTheBand();
                float up = 0.3f * WidgetPanelKit.capture(R.id.home_screen).getRootView().getHeight();
                onView(withId(R.id.home_screen)).perform(new GeneralSwipeAction(Swipe.SLOW, v -> p,
                        v -> new float[]{p[0], p[1] - up}, Press.FINGER));
                // a letter picked: the app list, with its letters (the search, from a swipe up on the Home, hides them)
                onView(withId(R.id.app_list)).check(matches(isDisplayed()));
                onView(withId(R.id.home_alphabet)).check(matches(isDisplayed()));
                onView(withId(R.id.ask_positive)).check(doesNotExist());
            }
        }
    }

    /** The Home with the events saved past the end edge and the bottom: drawn at their limits, on the letters' band. */
    private ActivityScenario<Activity> eventsOnTheBand() {
        PlaceholderKit.place(ganimede.seed().putBoolean("event_preview", true).putBoolean("fab", false), "event", 1000, 1000).commit();
        ActivityScenario<Activity> home = WidgetPanelKit.launchHome();
        CalendarKit.awaitRead(WidgetPanelKit.capture(R.id.home_event_list));
        return home;
    }

    /** A point of the events 16 dp in from their end edge: inside the letters' 58 dp band. */
    private static float[] onTheBand() {
        View events = WidgetPanelKit.capture(R.id.home_event_list), letters = WidgetPanelKit.capture(R.id.home_alphabet);
        float dp = FavouriteBounds.density(events);
        Rect e = WidgetPanelKit.bounds(events), band = WidgetPanelKit.bounds(letters);
        float[] p = {e.right - 16 * dp, e.exactCenterY()};
        assertTrue("fixture: the events are shown", events.isShown());
        assertTrue("fixture: the point is on the band (58 dp from " + band.right + "): " + p[0], band.right - p[0] <= 58 * dp);
        return p;
    }

    private static ViewAction oppositeEdgeSwipe(boolean leftHanded) {
        return new GeneralSwipeAction(Swipe.SLOW, view -> point(view, leftHanded, 50 * FavouriteBounds.density(view), 0.5f),
                view -> point(view, leftHanded, 50 * FavouriteBounds.density(view), 0.8f), Press.FINGER);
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
}
