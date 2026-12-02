package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isClickable;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.sameInstance;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ContentUris;
import android.content.Intent;
import android.graphics.Rect;
import android.provider.CalendarContract;
import android.util.TypedValue;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import androidx.lifecycle.Lifecycle;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.EventList;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Issue 111, Home: the calendar section shows the next three events at most, never scrolls, and a tap on it opens the agenda
 * pop-up, where each event opens on its own. The events are real ones in a local calendar of the device (CalendarKit),
 * with invented titles.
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

    /** The home with the section switched on, once the calendar read is applied and laid out. */
    private View open() {
        ganimede.seed().putBoolean("event_preview", true).commit();
        return launch();
    }

    /** The home with the prefs already written, once the calendar read is applied and laid out. */
    private View launch() {
        home = WidgetPanelKit.launchHome();
        View list = WidgetPanelKit.capture(R.id.home_event_list);
        CalendarKit.awaitRead(list);
        return list;
    }

    private static List<View> rows(View list) { return WidgetPanelKit.descendantsWithId(list, R.id.home_event_row); }

    private static boolean whole(View row, View list) {
        Rect r = WidgetPanelKit.bounds(row), l = WidgetPanelKit.bounds(list);
        return row.isShown() && r.top >= l.top && r.bottom <= l.bottom;
    }

    private static float dp(View v) { return v.getResources().getDisplayMetrics().density; }

    @Test public void showsAtMostThreeRows() {
        calendar.events(5);
        View list = open();
        onView(withId(R.id.home_event_list)).check(matches(isDisplayed()));
        List<View> rows = rows(list);
        assertEquals("five events, the next three on the home", 3, rows.size());
        for (View row : rows) assertTrue("each of the three rows shows whole inside the section", whole(row, list));
        onView(withId(R.id.ask_positive)).check(doesNotExist()); // the agenda opens on a tap only
    }

    /** User decision of 2026-12-02: no scrolling inside the section; what does not fit is in the agenda. */
    @Test public void theSectionDoesNotScroll() {
        calendar.events(5);
        View list = open();
        for (View v : WidgetPanelKit.descendants(list, View.class))
            assertFalse("nothing in the section scrolls (" + v.getClass().getSimpleName() + ")",
                    v.canScrollVertically(1) || v.canScrollVertically(-1));
    }

    /** With no scrolling the section is home like any other spot: a swipe up from it opens the search, not the agenda. */
    @Test public void swipeUpOnTheSectionIsTheHomeSwipe() {
        calendar.events(5);
        View list = open();
        float up = 300 * dp(list);
        onView(withId(R.id.home_event_list)).perform(new GeneralSwipeAction(Swipe.FAST, GeneralLocation.CENTER,
                v -> { Rect b = WidgetPanelKit.bounds(v); return new float[]{b.centerX(), Math.max(1, b.centerY() - up)}; }, Press.FINGER));
        onView(withId(R.id.app_search)).check(matches(isDisplayed()));
        onView(withId(R.id.ask_positive)).check(doesNotExist());
    }

    @Test public void tapOpensTheAgenda() {
        calendar.event("Test event 1", 60, 30);
        open();
        onView(withId(R.id.home_event_list)).perform(click());
        onView(withId(R.id.ask_positive)).inRoot(isDialog()).check(matches(isDisplayed()));
    }

    /** In the pop-up every event is its own row: a tap opens that event in the calendar app (ACTION_VIEW on its URI). */
    @Test public void aRowOfTheAgendaOpensThatEvent() {
        long[] ids = calendar.events(2);
        open();
        onView(withId(R.id.home_event_list)).perform(click());
        View dialog = WidgetPanelKit.captureInDialog(R.id.ask_positive).getRootView();
        List<View> agenda = WidgetPanelKit.descendantsWithId(dialog, R.id.agenda_event_row);
        assertEquals("the agenda lists both events, one row each", 2, agenda.size());
        Opened opened = new Opened();
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        instrumentation.addMonitor(opened);
        try {
            onView(sameInstance(agenda.get(0))).inRoot(isDialog()).perform(click());
        } finally {
            instrumentation.removeMonitor(opened);
        }
        assertNotNull("tapping the first row opened nothing", opened.intent);
        assertEquals("the row opens its event", Intent.ACTION_VIEW, opened.intent.getAction());
        assertEquals("the first row is the first event", ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, ids[0]),
                opened.intent.getData());
    }

    /** Catches the calendar app's ACTION_VIEW before it starts (the start is answered here), lets every other start through. */
    private static final class Opened extends Instrumentation.ActivityMonitor {
        volatile Intent intent;

        @Override public Instrumentation.ActivityResult onStartActivity(Intent started) {
            if (!Intent.ACTION_VIEW.equals(started.getAction())) return null;
            intent = started;
            return new Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null);
        }
    }

    @Test public void hiddenWithoutEvents() {
        View list = open();
        onView(withId(R.id.home_event_list)).check(matches(not(isDisplayed())));
        assertEquals("no row for no event", 0, rows(list).size());
    }

    @Test public void hiddenWhenTheSwitchIsOff() {
        calendar.events(5);
        ganimede.seed().putBoolean("event_preview", false).commit();
        launch();
        onView(withId(R.id.home_event_list)).check(matches(not(isDisplayed())));
    }

    /** The text size comes from the setting the preview reads: event_size 20 sp. */
    @Test public void homeTextSizeIsTheSettingsSize() {
        calendar.event("Test event 1", 60, 30);
        ganimede.seed().putBoolean("event_preview", true).putInt("event_size", 20).commit();
        View list = launch();
        float want = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 20, list.getResources().getDisplayMetrics());
        assertEquals("the row's text is 20 sp (px)", want, ((TextView) rows(list).get(0)).getTextSize(), 0.5f);
    }

    /**
     * The place comes from the settings the preview writes: list_event_y -8 dp, moved last (Settings writes last_moved with
     * every move, so Fit lets the section push its neighbours). The home stacks from the bottom: the bottom edge is the
     * one a move shifts, whatever the section's height.
     */
    @Test public void homeSectionMovesByTheSettingsOffset() {
        calendar.event("Test event 1", 60, 30);
        View list = open();
        int atRest = WidgetPanelKit.bounds(list).bottom;
        WidgetPanelKit.destroyForRelaunch(home);
        ganimede.seed().putBoolean("event_preview", true).putInt("list_event_y", -8).putString("last_moved", "list_event_y").commit();
        View moved = launch();
        assertEquals("the section's bottom sits 8 dp higher than at rest (px)", atRest - 8 * dp(moved),
                WidgetPanelKit.bounds(moved).bottom, 1f);
    }

    /** Review of 111: a read giving the same texts (every resume, every minute) keeps the rows it has. */
    @Test public void theSameEventsKeepTheirRows() {
        calendar.event("Test event 1", 60, 30);
        View list = open();
        View row = rows(list).get(0);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> list.setTag(null)); // set again by the next read applied
        home.moveToState(Lifecycle.State.STARTED);
        home.moveToState(Lifecycle.State.RESUMED); // onResume reads the calendar again
        CalendarKit.awaitRead(list);
        assertSame("the same event keeps its row: no rebuild when the texts are the same", row, rows(list).get(0));
    }

    /** Review of 111 (platform P0): one tap target for the whole section, at least Bricks.TARGET (48 dp) tall even with one row. */
    @Test public void theSectionIsOneTargetOfAtLeast48Dp() {
        calendar.event("Test event 1", 60, 30);
        View list = open();
        float target = Bricks.TARGET * dp(list);
        assertTrue("fixture: one row is shorter than the 48 dp target", rows(list).get(0).getHeight() < target);
        onView(withId(R.id.home_event_list)).check(matches(isClickable()));
        assertTrue("the section is at least 48 dp tall with one row (px " + list.getHeight() + ")", list.getHeight() >= target - 1);
    }

    /** Review of 111 (platform P1): rows as wide as the section, not as their text. */
    @Test public void rowsSpanTheSection() {
        calendar.event("Test event 1", 60, 30);
        calendar.event("Test event with a much longer invented title", 120, 30);
        View list = open();
        List<View> rows = rows(list);
        assertEquals("fixture: two rows", 2, rows.size());
        for (View row : rows) {
            View parent = (View) row.getParent();
            assertEquals("each row is as wide as the section's inside (MATCH_PARENT)",
                    parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight(), row.getWidth());
        }
    }

    /** Review of 111 (platform P1): TalkBack offers the section's tap by name, "La tua agenda" (the app is in Italian). */
    @Test public void theSectionOffersTheAgendaToTalkBack() {
        calendar.event("Test event 1", 60, 30);
        open();
        onView(withId(R.id.home_event_list)).check((view, missing) -> {
            if (missing != null) throw missing;
            boolean named = false;
            for (AccessibilityNodeInfo.AccessibilityAction a : view.createAccessibilityNodeInfo().getActionList())
                named |= a.getId() == AccessibilityNodeInfo.ACTION_CLICK && "La tua agenda".contentEquals(String.valueOf(a.getLabel()));
            assertTrue("the section's click action is labelled with the agenda", named);
        });
    }

    /**
     * Review of 111 (platform P1): the home's light text (text_color light, the seed's) on a white opaque background is
     * unreadable; the background decides the colour as FolderLook does, and the home's shadow goes.
     */
    @Test public void textIsReadableOnAnOpaqueBackground() {
        calendar.event("Test event 1", 60, 30);
        ganimede.seed().putBoolean("event_preview", true).putInt(EventList.BACKGROUND_KEY, Colors.WHITE).putInt(EventList.ALPHA_KEY, 100).commit();
        TextView row = (TextView) rows(launch()).get(0);
        assertEquals("dark text on the white section", Colors.INK, row.getCurrentTextColor());
        assertEquals("no wallpaper shadow on an opaque background", 0f, row.getShadowRadius(), 0f);
    }
}
