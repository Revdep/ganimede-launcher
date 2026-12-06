package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.EventList;
import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 111, Customize, in the terms of issue 184 (Magneti): the calendar section is a part with its pill, moved by the
 * arrows, sized by the sheet's Size −/+, given a background by the shared slider, drawn in the preview with the home's own
 * measures. Keys: m_event_x, m_event_y, event_size (the Spec), event_bg, event_alpha (the look). The section is placed
 * at a known spot (m_placed, m_event_x/y), the other parts take their start places, far below.
 */
@RunWith(AndroidJUnit4.class)
public final class CalendarBrickFlow {
    /** Where the section is placed: near the top, with room on every side. */
    private static final int X = 52, Y = 40;
    /** A place clear of the start's top group, where the clock now starts 16 dp from the top (spec 187; CI 47546924467). */
    private static final int FREE_Y = 300;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings, home;
    private CalendarKit calendar;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (calendar != null) calendar.close();
    }

    private void customize() {
        PlaceholderKit.place(ganimede.seed().putBoolean("event_preview", true), "event", X, Y).commit();
        settings = SettingsPress.openCustomize();
    }

    private void selectPill() {
        onView(withId(R.id.settings_brick_event)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_right));
    }

    /** Three real events and the read permission, for the tests that compare the preview with the home. */
    private void threeEvents() {
        CalendarKit.grantRead();
        calendar = new CalendarKit();
        calendar.events(3);
    }

    @Test public void pillSelectsTheEventPart() {
        customize();
        selectPill();
        onView(withId(R.id.settings_brick_event)).check(SettingsPress.selected(true));
        onView(withId(R.id.settings_position_value)).check(matches(isDisplayed()));
    }

    /**
     * The miniature is scaled, so Espresso's click (90 % of the view's own area on screen) never fits its views: the tap
     * goes on the section's mark, the see-through view over the miniature that the other parts have too (SettingsPreview
     * marks), which lets the touch through to the editing layer.
     */
    @Test public void tapOnThePreviewSelectsIt() {
        threeEvents();
        customize();
        CalendarKit.awaitRead(WidgetPanelKit.capture(R.id.preview_event));
        onView(withId(R.id.preview_event_mark)).perform(click());
        onView(withId(R.id.settings_brick_event)).check(SettingsPress.selected(true));
    }

    /**
     * Spec 8: the section switched on with nothing to list is a faint box at its place in the preview, whatever pill is
     * picked; the arrows move it by four dp, on screen and in its saved place, and nothing else moves. The player is off:
     * a part switched off has no box at all (spec 7).
     */
    @Test public void emptyEventsAreAFaintBoxWhateverPillIsPicked() {
        Notifications.listenerOff();
        PlaceholderKit.place(ganimede.seed().putBoolean("event_preview", true).putBoolean("media_player", false).putBoolean("music_on_headset", false), "event", X, FREE_Y).commit();
        settings = SettingsPress.openCustomize();
        android.graphics.Rect[] before = PlaceholderKit.parts();
        View mark = PlaceholderKit.shown(R.id.preview_event_mark);
        android.graphics.Rect at = PreviewFrame.bounds(mark);
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        float dp = FavouriteBounds.density(mark) * PreviewFrame.miniatureScale(preview);
        assertEquals("at its saved x", PreviewFrame.frame(preview)[0] + X * dp, at.left, 1f);
        PlaceholderKit.hidden(R.id.preview_media_mark);
        selectPill();
        PlaceholderKit.unchanged(before);
        PlaceholderKit.move(ganimede, R.id.preview_event_mark, "event");
        PlaceholderKit.unchanged(before);
        onView(withId(R.id.settings_brick_line)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_down));
        PlaceholderKit.shown(R.id.preview_event_mark);
        PlaceholderKit.unchanged(before);
        selectPill();
        android.graphics.Rect restored = PreviewFrame.bounds(PlaceholderKit.shown(R.id.preview_event_mark));
        assertEquals("reselect keeps the saved x", 4 * dp, restored.left - at.left, 1f);
        assertEquals("reselect keeps the saved y", 4 * dp, restored.top - at.top, 1f);
    }

    @Test public void emptyEventMarkIsWhereTheHomeWillShowTheEvent() {
        PlaceholderKit.place(ganimede.seed().putBoolean("event_preview", true).putBoolean("media_player", false).putBoolean("music_on_headset", false), "event", X, Y).commit();
        settings = SettingsPress.openCustomize();
        selectPill();
        float[] placeholder = PreviewFrame.inPreview(WidgetPanelKit.capture(R.id.settings_preview),
                PlaceholderKit.shown(R.id.preview_event_mark));
        WidgetPanelKit.destroyForRelaunch(settings);
        settings = null;
        CalendarKit.grantRead();
        calendar = new CalendarKit();
        calendar.events(1);
        home = WidgetPanelKit.launchHome();
        View events = WidgetPanelKit.capture(R.id.home_event_list);
        CalendarKit.awaitRead(events);
        float[] actual = PreviewFrame.onHome(events);
        assertEquals("same left when the event appears", actual[0], placeholder[0], 0.015f);
        assertEquals("same top when the event appears", actual[1], placeholder[1], 0.015f);
    }

    @Test public void arrowMovesFourDp() {
        threeEvents();
        customize();
        selectPill();
        View preview = WidgetPanelKit.capture(R.id.preview_event);
        CalendarKit.awaitRead(preview);
        int before = screenLeft(preview);
        // the miniature is its stage scaled by the zoom: the on-screen step is 4 dp times the scales above the view
        float scale = PreviewFrame.scaleOnScreen(preview);
        float step = 4 * preview.getResources().getDisplayMetrics().density * scale;
        onView(withId(R.id.settings_position_right)).perform(SettingsPress.tap());
        ViewConditionIdlingResource.await("the preview section moved right", preview, v -> screenLeft(v) > before);
        assertEquals("m_event_x moved +4 dp", X + 4, ganimede.prefs().getInt("m_event_x", -1));
        int moved = screenLeft(preview) - before;
        assertTrue("fixture: the preview is scaled down", scale > 0 && scale < 1);
        assertEquals("4 dp scaled by " + scale + " (px)", step, moved, 1f);
        int top = screenTop(preview);
        onView(withId(R.id.settings_position_up)).perform(SettingsPress.tap());
        ViewConditionIdlingResource.await("the preview section moved up", preview, v -> screenTop(v) < top);
        assertEquals("up is 4 dp scaled (px)", step, top - screenTop(preview), 1f);
        assertEquals("m_event_y moved -4 dp", Y - 4, ganimede.prefs().getInt("m_event_y", -1));
    }

    @Test public void fontSizeIsOnTheSheet() {
        customize();
        selectPill();
        assertEquals("fixture: the font starts at the 16 sp of the start", 16, ganimede.prefs().getInt("event_size", 16));
        onView(withId(R.id.magnet_size_plus)).perform(SettingsPress.tap());
        assertEquals("one tap on + is one sp", 17, ganimede.prefs().getInt("event_size", -1));
        View value = WidgetPanelKit.capture(R.id.magnet_size_value);
        WidgetPanelKit.awaitOrFail("the sheet shows 17 sp", value, v -> "17 sp".contentEquals(((android.widget.TextView) v).getText()),
                v -> String.valueOf(((android.widget.TextView) v).getText()));
        onView(withId(R.id.magnet_size_value)).check(matches(isDisplayed()));
    }

    @Test public void opacityUsesTheSharedSlider() {
        customize();
        selectPill();
        int before = ganimede.prefs().getInt(EventList.ALPHA_KEY, EventList.DEFAULT_ALPHA);
        SettingsPress.openMore();
        onView(allOf(withId(R.id.settings_slider_more), isDescendantOfA(withId(R.id.settings_event_alpha)))).perform(scrollTo(), SettingsPress.tap()); // + repeats while held: one timed stream, not click()
        assertEquals("one tap on + is one percent more opacity", before + 1, ganimede.prefs().getInt(EventList.ALPHA_KEY, -1));
        onView(allOf(withId(R.id.settings_slider_value), isDescendantOfA(withId(R.id.settings_event_alpha)))).perform(scrollTo())
                .check(matches(isDisplayed()));
    }

    /**
     * Lot-perf4, defect 4 (issue 222): a slide on the opacity bar is one undo step, even with the finger resting on the bar
     * longer than the 700 ms that end a step between two changes.
     */
    @Test public void aSlowSlideIsOneUndoStep() {
        customize();
        selectPill();
        int before = ganimede.prefs().getInt(EventList.ALPHA_KEY, EventList.DEFAULT_ALPHA);
        SettingsPress.openMore();
        Matcher<View> bar = allOf(withId(R.id.settings_slider), isDescendantOfA(withId(R.id.settings_event_alpha)));
        onView(bar).perform(scrollTo());
        float[] quarter = new float[1];
        onView(bar).check((view, missing) -> {
            if (missing != null) throw missing;
            quarter[0] = view.getWidth() / 4f;
        });
        onView(bar).perform(Hand.gesture("a slide that rests on the bar for a second", hand -> {
            hand.press();
            float[] at = hand.at();
            hand.moveTo(at[0] + quarter[0], at[1], 0);
            hand.moveTo(at[0] + quarter[0], at[1], 1000); // still, past the 700 ms pause
            hand.moveTo(at[0] + 2 * quarter[0], at[1], 0);
            hand.release();
        }));
        assertNotEquals("the slide changed the opacity", before, ganimede.prefs().getInt(EventList.ALPHA_KEY, EventList.DEFAULT_ALPHA));
        SettingsPress.closeMore();
        onView(withId(R.id.settings_undo)).check(matches(isDisplayed())).perform(click());
        assertEquals("one Undo takes the whole slide back", before, ganimede.prefs().getInt(EventList.ALPHA_KEY, EventList.DEFAULT_ALPHA));
        onView(withId(R.id.settings_undo)).check(matches(not(isDisplayed())));
    }

    /** User decision: switching the section on without Calendar access asks for it at once, here as in the wizard. */
    @Test public void turningTheSwitchOnAsksForCalendarAccess() {
        assertTrue("fixture: clearPackageData left the Calendar permission off",
                InstrumentationRegistry.getInstrumentation().getTargetContext().checkSelfPermission(android.Manifest.permission.READ_CALENDAR)
                        != PackageManager.PERMISSION_GRANTED);
        customize();
        selectPill();
        SettingsPress.openMore();
        onView(withId(R.id.settings_event_enabled)).perform(scrollTo(), click());
        assertEquals("first tap: the section is off", false, ganimede.prefs().getAll().get("event_preview"));
        onView(withId(R.id.settings_event_enabled)).perform(scrollTo(), click());
        CalendarKit.awaitPermissionRequestAndRefuse();
    }

    /**
     * User decision: the preview draws the section with the home's measures (the same real rows, up to three), so both
     * stack the same. Raw px before the miniature's scale: same density, same sp, same rows.
     */
    @Test public void previewIsAsTallAsTheHome() {
        threeEvents();
        ganimede.seed().putBoolean("event_preview", true).commit();
        home = WidgetPanelKit.launchHome();
        View list = WidgetPanelKit.capture(R.id.home_event_list);
        CalendarKit.awaitRead(list);
        int onHome = list.getHeight();
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;
        settings = SettingsPress.openCustomize();
        View preview = WidgetPanelKit.capture(R.id.preview_event);
        CalendarKit.awaitRead(preview);
        assertEquals("the preview's section is as tall as the home's with the same three events (px)", onHome, preview.getHeight(), 1f);
    }

    private static int screenLeft(View v) { return WidgetPanelKit.bounds(v).left; }

    private static int screenTop(View v) { return WidgetPanelKit.bounds(v).top; }
}
