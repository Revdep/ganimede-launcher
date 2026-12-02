package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.EventList;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 111, Customize: the calendar section is a part with its pill, moved by the arrows, sized and given a background
 * by the one shared slider, drawn in the preview with the home's own measures. Keys: event_offset, list_event_y,
 * event_size (the Spec), event_bg, event_alpha (the look).
 */
@RunWith(AndroidJUnit4.class)
public final class CalendarBrickFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings, home;
    private CalendarKit calendar;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (calendar != null) calendar.close();
    }

    private void customize() {
        ganimede.seed().putBoolean("event_preview", true).commit();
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
        onView(withId(R.id.settings_brick_event)).check(SettingsPress.checked(true));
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
        onView(withId(R.id.settings_brick_event)).check(SettingsPress.checked(true));
    }

    @Test public void emptyEventsAreAnOverlayOnlyWhileTheirPillIsSelected() {
        Notifications.listenerOff();
        ganimede.seed().putBoolean("event_preview", true).putInt("event_offset", 52)
                .putInt("list_event_y", -24).putInt("list_line_y", -80).commit();
        settings = SettingsPress.openCustomize();
        android.graphics.Rect[] before = PlaceholderKit.parts();
        PlaceholderKit.hidden(R.id.preview_event_mark);
        selectPill();
        View mark = PlaceholderKit.shown(R.id.preview_event_mark);
        android.graphics.Rect at = PreviewFrame.bounds(mark);
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        float dp = FavouriteBounds.density(mark) * PreviewFrame.miniatureScale(preview);
        float panelTop = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.settings_preview_favourite_rows)).top;
        assertEquals("natural insertion before the favourites' 12 dp margin, with the stored vertical offset",
                panelTop - 12 * dp - at.height() - 24 * dp, at.top, 2f);
        assertEquals("stored horizontal offset", PreviewFrame.frame(preview)[0] + 52 * dp, at.left, 1f);
        PlaceholderKit.hidden(R.id.preview_media_mark);
        PlaceholderKit.unchanged(before);
        PlaceholderKit.move(ganimede, R.id.preview_event_mark, "event_offset", "list_event_y");
        PlaceholderKit.unchanged(before);
        onView(withId(R.id.settings_brick_line)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_down));
        PlaceholderKit.hidden(R.id.preview_event_mark);
        PlaceholderKit.unchanged(before);
        selectPill();
        android.graphics.Rect restored = PreviewFrame.bounds(PlaceholderKit.shown(R.id.preview_event_mark));
        assertEquals("reselect keeps the saved x", 4 * dp, restored.left - at.left, 1f);
        assertEquals("reselect keeps the saved y", 4 * dp, restored.top - at.top, 1f);
    }

    @Test public void emptyEventMarkIsWhereTheHomeWillShowTheEvent() {
        ganimede.seed().putBoolean("event_preview", true).putBoolean("media_player", false).putInt("event_offset", 52)
                .putInt("list_event_y", -24).putInt("list_line_y", -80).putString("last_moved", "list_event_y").commit();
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
        assertEquals("event_offset moved +4 dp from its 40 dp start", 44, ganimede.prefs().getInt("event_offset", 40));
        int moved = screenLeft(preview) - before;
        assertTrue("fixture: the preview is scaled down", scale > 0 && scale < 1);
        assertEquals("4 dp scaled by " + scale + " (px)", step, moved, 1f);
        int top = screenTop(preview);
        onView(withId(R.id.settings_position_up)).perform(SettingsPress.tap());
        ViewConditionIdlingResource.await("the preview section moved up", preview, v -> screenTop(v) < top);
        assertEquals("up is 4 dp scaled (px)", step, top - screenTop(preview), 1f);
        assertEquals("list_event_y moved -4 dp", -4, ganimede.prefs().getInt("list_event_y", 0));
    }

    @Test public void fontUsesTheSharedSlider() {
        customize();
        selectPill();
        assertEquals("fixture: the font starts at the 15 sp of today", 15, ganimede.prefs().getInt("event_size", 15));
        onView(allOf(withId(R.id.settings_slider_more), isDescendantOfA(withId(R.id.settings_event_size)))).perform(scrollTo(), click());
        assertEquals("one tap on + is one sp", 16, ganimede.prefs().getInt("event_size", -1));
        // the row is the one slider: it holds the shared value view
        onView(allOf(withId(R.id.settings_slider_value), isDescendantOfA(withId(R.id.settings_event_size)))).perform(scrollTo())
                .check(matches(isDisplayed()));
    }

    @Test public void opacityUsesTheSharedSlider() {
        customize();
        selectPill();
        int before = ganimede.prefs().getInt(EventList.ALPHA_KEY, EventList.DEFAULT_ALPHA);
        onView(allOf(withId(R.id.settings_slider_more), isDescendantOfA(withId(R.id.settings_event_alpha)))).perform(scrollTo(), click());
        assertEquals("one tap on + is one percent more opacity", before + 1, ganimede.prefs().getInt(EventList.ALPHA_KEY, -1));
        onView(allOf(withId(R.id.settings_slider_value), isDescendantOfA(withId(R.id.settings_event_alpha)))).perform(scrollTo())
                .check(matches(isDisplayed()));
    }

    /** User decision: switching the section on without Calendar access asks for it at once, here as in the wizard. */
    @Test public void turningTheSwitchOnAsksForCalendarAccess() {
        assertTrue("fixture: clearPackageData left the Calendar permission off",
                InstrumentationRegistry.getInstrumentation().getTargetContext().checkSelfPermission(android.Manifest.permission.READ_CALENDAR)
                        != PackageManager.PERMISSION_GRANTED);
        customize();
        selectPill();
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

    /**
     * Review of 111 (platform P1): with the preview measuring the section as the home does, the home never writes the
     * position back. The section was asked 400 dp up (last moved): the preview stops it at the top and saves where;
     * the home, stacking the same blocks, keeps that value.
     */
    @Test public void homeKeepsThePlaceThePreviewSettled() {
        threeEvents();
        ganimede.seed().putBoolean("event_preview", true).putInt("list_event_y", -400).putString("last_moved", "list_event_y").commit();
        settings = SettingsPress.openCustomize();
        CalendarKit.awaitRead(WidgetPanelKit.capture(R.id.preview_event));
        int settled = ganimede.prefs().getInt("list_event_y", 0);
        assertTrue("fixture: the preview stopped the section at the top and saved it (" + settled + ")", settled > -400 && settled < 0);
        settings.close();
        settings = null;
        home = WidgetPanelKit.launchHome();
        CalendarKit.awaitRead(WidgetPanelKit.capture(R.id.home_event_list));
        assertEquals("the home leaves the offset the preview settled", settled, ganimede.prefs().getInt("list_event_y", 0));
    }

    private static int screenLeft(View v) { return WidgetPanelKit.bounds(v).left; }

    private static int screenTop(View v) { return WidgetPanelKit.bounds(v).top; }
}
