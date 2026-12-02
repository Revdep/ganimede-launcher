package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.util.TypedValue;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Issue 111, Home: the calendar section lists the next events, three rows high, scrolls, opens the agenda on a tap.
 * The events are real ones in a local calendar of the device (CalendarKit), with invented titles.
 */
@RunWith(AndroidJUnit4.class)
public final class CalendarHomeFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private CalendarKit calendar;
    private ActivityScenario<Activity> home;

    @Before public void permission() {
        CalendarKit.grantRead();
        calendar = new CalendarKit();
    }

    @After public void clean() {
        if (home != null) home.close();
        calendar.close();
    }

    private void fiveEvents() {
        for (int i = 1; i <= 5; i++) calendar.event("Test event " + i, 60L * i, 30);
    }

    private View open() {
        ganimede.seed().putBoolean("event_preview", true).commit();
        home = WidgetPanelKit.launchHome();
        return WidgetPanelKit.capture(R.id.home_event_list);
    }

    private static List<View> rows(View list) { return WidgetPanelKit.descendantsWithId(list, R.id.home_event_row); }

    private static boolean whole(View row, View list) {
        int[] r = new int[2], l = new int[2];
        row.getLocationOnScreen(r);
        list.getLocationOnScreen(l);
        return row.getVisibility() == View.VISIBLE && r[1] >= l[1] && r[1] + row.getHeight() <= l[1] + list.getHeight();
    }

    @Test public void showsThreeAndScrolls() {
        fiveEvents();
        View list = open();
        ViewConditionIdlingResource.await("five event rows built", list, v -> rows(v).size() == 5);
        onView(withId(R.id.home_event_list)).check(matches(isDisplayed()));
        long whole = rows(list).stream().filter(r -> whole(r, list)).count();
        assertEquals("three rows fit whole in the section", 3, whole);
        onView(withId(R.id.home_event_list)).perform(swipeUp());
        ViewConditionIdlingResource.await("the fifth row scrolled into view", list, v -> whole(rows(v).get(4), v));
        // no dialog opened: the home window is still the one Espresso reaches
        onView(withId(R.id.home_event_list)).check(matches(isDisplayed()));
    }

    @Test public void tapOpensTheAgenda() {
        calendar.event("Test event 1", 60, 30);
        View list = open();
        ViewConditionIdlingResource.await("the event row built", list, v -> rows(v).size() == 1);
        onView(withId(R.id.home_event_list)).perform(click());
        onView(withId(R.id.ask_positive)).inRoot(isDialog()).check(matches(isDisplayed()));
    }

    /**
     * Contract for the dev (no AndroidX in the app): once Outlook has applied a read of the CALENDAR thread to the list,
     * home_event_list's tag is the Integer number of events read (0 included) and the list is laid out again
     * (requestLayout), so the wait below wakes. Null until the first read ends.
     */
    private static void awaitRead(View list) {
        ViewConditionIdlingResource.await("the calendar read applied to the section", list, v -> v.getTag() instanceof Integer);
    }

    @Test public void hiddenWithoutEvents() {
        View list = open();
        awaitRead(list);
        onView(withId(R.id.home_event_list)).check(matches(not(isDisplayed())));
        assertEquals("no row for no event", 0, rows(list).size());
    }

    @Test public void hiddenWhenTheSwitchIsOff() {
        fiveEvents();
        ganimede.seed().putBoolean("event_preview", false).commit();
        home = WidgetPanelKit.launchHome();
        awaitRead(WidgetPanelKit.capture(R.id.home_event_list));
        onView(withId(R.id.home_event_list)).check(matches(not(isDisplayed())));
    }

    /** The sp and the place come from the settings the preview reads: event_size 20 sp, list_event_y -8 dp. */
    @Test public void homeReadsTheSameKeys() throws InterruptedException {
        calendar.event("Test event 1", 60, 30);
        ganimede.seed().putBoolean("event_preview", true).commit();
        home = WidgetPanelKit.launchHome();
        View list = WidgetPanelKit.capture(R.id.home_event_list);
        ViewConditionIdlingResource.await("the event row built", list, v -> rows(v).size() == 1);
        int topAtRest = onScreenTop(list);
        ganimede.seed().putBoolean("event_preview", true).putInt("event_size", 20).putInt("list_event_y", -8).commit();
        ganimede.launchHome();
        View moved = WidgetPanelKit.capture(R.id.home_event_list);
        ViewConditionIdlingResource.await("the event row built again", moved, v -> rows(v).size() == 1);
        float dp = moved.getResources().getDisplayMetrics().density;
        float want = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 20, moved.getResources().getDisplayMetrics());
        assertEquals("the row's text is 20 sp", want, ((android.widget.TextView) rows(moved).get(0)).getTextSize(), 0.5f);
        assertTrue("the section sits 8 dp higher than at rest (within 1 px)",
                Math.abs(topAtRest - onScreenTop(moved) - 8 * dp) <= 1);
    }

    private static int onScreenTop(View v) {
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        return at[1];
    }
}
