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
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.ganimede.launcher.core.HomeColumn;
import org.ganimede.launcher.core.Preferences;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 170: the arrows move the clock, not one edge of its box; the box is the drawing and keeps its width; one slider
 * sizes it; the date and weather line has its own slider. Every seed here records clock_placed_migrated, or the one-off
 * migration of the Weekday clock would move the offset the test just wrote. Ids: home_clock (the Home's ClockView),
 * preview_clock_mark (the mark over the preview's clock), settings_clock_size and settings_line_size (the slider rows),
 * home_weather. R8 strips an id no view has: a NoSuchFieldError on a new id is the red of a dev who has not assigned it yet.
 */
@RunWith(AndroidJUnit4.class)
public final class ClockArrowsFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings, home;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
    }

    private void seed(String style, int offset) {
        ganimede.seed().putString("clock_style", style).putInt("clock_offset", offset).putBoolean(Preferences.CLOCK_PLACED, true).commit();
    }

    private View openClock() {
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_clock)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_right));
        View mark = WidgetPanelKit.capture(R.id.preview_clock_mark);
        ViewConditionIdlingResource.await("the clock's mark is laid out", mark, v -> v.isShown() && v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
        return mark;
    }

    /** Presses an arrow {@code times} and waits until the stored offset is {@code want} and the mark has settled. */
    private void press(int arrow, int times, int want, View mark, int leftBefore) throws InterruptedException {
        for (int i = 0; i < times; i++) onView(withId(arrow)).perform(SettingsPress.tap());
        ganimede.awaitPref("clock_offset", want);
        ViewConditionIdlingResource.await("the mark followed the offset", mark,
                v -> WidgetPanelKit.bounds(v).left != leftBefore && !v.getRootView().isLayoutRequested());
    }

    @Test public void rightArrowMovesTheClockNotItsEdge() throws Exception {
        seed("dayofweek", 40);
        View mark = openClock();
        int left = WidgetPanelKit.bounds(mark).left, width = mark.getWidth();
        float step = 20 * FavouriteBounds.density(mark) * PreviewFrame.miniatureScale(WidgetPanelKit.capture(R.id.settings_preview));
        press(R.id.settings_position_right, 5, 60, mark, left);
        assertEquals("the box moved 20 dp scaled (px)", step, WidgetPanelKit.bounds(mark).left - left, 1f);
        assertEquals("and kept its width (px)", width, mark.getWidth(), 1f);
    }

    @Test public void homeClockMovesByTheArrows() {
        seed("dayofweek", 40);
        home = WidgetPanelKit.launchHome();
        View clock = WidgetPanelKit.capture(R.id.home_clock);
        ViewConditionIdlingResource.await("the clock is laid out", clock, v -> v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
        int left = clock.getLeft(), width = clock.getWidth();
        float dp = FavouriteBounds.density(clock);
        seed("dayofweek", 60);
        WidgetPanelKit.destroyForRelaunch(home);
        home = WidgetPanelKit.launchHome();
        clock = WidgetPanelKit.capture(R.id.home_clock);
        ViewConditionIdlingResource.await("the clock is laid out", clock, v -> v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
        assertEquals("the clock is 20 dp further (px)", 20 * dp, clock.getLeft() - left, 1f);
        assertEquals("and as wide as before (px)", width, clock.getWidth(), 1f);
    }

    @Test public void sizeSliderGrowsTheDayOfWeekClock() {
        seed("dayofweek", 40);
        ganimede.prefs().edit().putInt("list_clock_size", 100).commit();
        home = WidgetPanelKit.launchHome();
        View clock = WidgetPanelKit.capture(R.id.home_clock);
        ViewConditionIdlingResource.await("the clock is laid out", clock, v -> v.getHeight() > 0 && !v.getRootView().isLayoutRequested());
        int at100 = clock.getHeight();
        ganimede.prefs().edit().putInt("list_clock_size", 140).commit();
        WidgetPanelKit.destroyForRelaunch(home);
        home = WidgetPanelKit.launchHome();
        clock = WidgetPanelKit.capture(R.id.home_clock);
        ViewConditionIdlingResource.await("the clock is laid out", clock, v -> v.getHeight() > 0 && !v.getRootView().isLayoutRequested());
        assertEquals("140 % is 40 % taller (px)", at100 * 1.4f, clock.getHeight(), 2f);
    }

    @Test public void clockSizeSliderIsOnTheClockPage() {
        seed("dayofweek", 40);
        openClock();
        onView(allOf(withId(R.id.settings_slider_more), isDescendantOfA(withId(R.id.settings_clock_size)))).perform(scrollTo(), click());
        assertEquals("one tap on + is one 5 % step", 105, ganimede.prefs().getInt("list_clock_size", -1));
    }

    @Test public void everyStyleMovesTheSameWay() throws Exception {
        for (String style : ClockView.STYLES) {
            if (style.equals("none")) continue;
            if (settings != null) { settings.close(); settings = null; }
            seed(style, 40);
            View mark = openClock();
            float step = 4 * FavouriteBounds.density(mark) * PreviewFrame.miniatureScale(WidgetPanelKit.capture(R.id.settings_preview));
            boolean sameMinute = false;
            for (int attempt = 0; attempt < 3 && !sameMinute; attempt++) {
                long minute = System.currentTimeMillis() / 60_000;
                press(R.id.settings_position_right, 1, 44, mark, WidgetPanelKit.bounds(mark).left);
                int movedLeft = WidgetPanelKit.bounds(mark).left, movedWidth = mark.getWidth();
                // Refresh the reference too: words can have changed since the preview first measured it.
                press(R.id.settings_position_left, 1, 40, mark, movedLeft);
                sameMinute = minute == System.currentTimeMillis() / 60_000;
                if (!sameMinute) continue; // Only a minute change invalidates this pair of measurements.
                assertEquals(style + ": one arrow is 4 dp scaled (px)", step, movedLeft - WidgetPanelKit.bounds(mark).left, 1f);
                assertEquals(style + ": the width stays (px)", mark.getWidth(), movedWidth, 1f);
            }
            assertTrue(style + ": measured both positions within the same minute", sameMinute);
        }
    }

    /** The Weekday clock was centred in its column: after the update it stays where it was drawn (one-off migration, centre within a step). */
    @Test public void weekdayClockKeepsItsPlaceAfterTheUpdate() {
        ganimede.seed().putString("clock_style", "dayofweek").putInt("clock_offset", 40).commit(); // no clock_placed_migrated
        home = WidgetPanelKit.launchHome();
        View clock = WidgetPanelKit.capture(R.id.home_clock);
        ViewConditionIdlingResource.await("the clock is laid out", clock, v -> v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
        float dp = FavouriteBounds.density(clock);
        float screen = WidgetPanelKit.bounds(clock.getRootView()).width();
        float oldCentre = 40 * dp + (screen - HomeColumn.list(64, 40, 40, 40)[0] * dp - 40 * dp) / 2;
        float centre = WidgetPanelKit.bounds(clock).exactCenterX();
        assertEquals("the drawing is where it was (px, within a step)", oldCentre, centre, 4 * dp);
        assertTrue("the migration is recorded", ganimede.prefs().getBoolean(Preferences.CLOCK_PLACED, false));
    }

    @Test public void lineSizeSliderIsOnTheLinePage() {
        ganimede.seed().putBoolean(Preferences.CLOCK_PLACED, true).commit();
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_line)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_right));
        onView(allOf(withId(R.id.settings_slider_more), isDescendantOfA(withId(R.id.settings_line_size)))).perform(scrollTo(), click());
        assertEquals("one tap on + is one sp from the 18 sp of today", 19, ganimede.prefs().getInt("line_size", -1));
        onView(allOf(withId(R.id.settings_slider_value), isDescendantOfA(withId(R.id.settings_line_size)))).perform(scrollTo())
                .check(matches(isDisplayed()));
    }

    @Test public void lineSizeResizesTheHomeLine() {
        ganimede.seed().putBoolean(Preferences.CLOCK_PLACED, true).putInt("line_size", 24).commit();
        home = WidgetPanelKit.launchHome();
        View weather = WidgetPanelKit.capture(R.id.home_weather);
        float sp = weather.getResources().getDisplayMetrics().scaledDensity;
        ViewConditionIdlingResource.await("the line is drawn at 24 sp", weather, v -> Math.abs(((TextView) v).getTextSize() - 24 * sp) < 0.5f);
        assertEquals(24 * sp, ((TextView) weather).getTextSize(), 0.5f);
    }
    /** Migrated from settings-b: both actual Home bounds, not only the stored arrow values. */
    @Test public void clockAndLineMoveIndependentlyOnHome() {
        ganimede.seed().putBoolean(Preferences.CLOCK_PLACED, true).putBoolean("media_player", false)
                .putBoolean("event_preview", false).commit();
        android.graphics.Rect[] before = homeClockAndLine();
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_line)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_down));
        onView(withId(R.id.settings_position_down)).perform(SettingsPress.tap(), SettingsPress.tap());
        assertEquals(8, ganimede.prefs().getInt("list_line_y", 0));
        WidgetPanelKit.destroyForRelaunch(settings);
        settings = null;
        android.graphics.Rect[] lineMoved = homeClockAndLine();
        float dp = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
                .getTargetContext().getResources().getDisplayMetrics().density;
        assertEquals("line moved down 8 dp on Home", 8 * dp, lineMoved[1].top - before[1].top, 1f);
        assertEquals("clock stayed while line moved", before[0].top, lineMoved[0].top);
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_clock)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_up));
        onView(withId(R.id.settings_position_up)).perform(SettingsPress.tap(), SettingsPress.tap());
        assertEquals(-8, ganimede.prefs().getInt("list_clock_y", 0));
        WidgetPanelKit.destroyForRelaunch(settings);
        settings = null;
        android.graphics.Rect[] clockMoved = homeClockAndLine();
        assertEquals("clock moved up 8 dp on Home", -8 * dp, clockMoved[0].top - lineMoved[0].top, 1f);
        assertEquals("line stayed while clock moved", lineMoved[1].top, clockMoved[1].top);
    }

    private android.graphics.Rect[] homeClockAndLine() {
        home = WidgetPanelKit.launchHome();
        View clock = WidgetPanelKit.capture(R.id.home_clock);
        ViewConditionIdlingResource.await("clock and line laid out", clock,
                v -> v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
        android.graphics.Rect[] bounds = {WidgetPanelKit.bounds(clock),
                WidgetPanelKit.bounds((View) WidgetPanelKit.capture(R.id.home_weather).getParent())};
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;
        return bounds;
    }

}
