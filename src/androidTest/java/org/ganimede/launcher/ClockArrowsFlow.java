package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.ganimede.launcher.core.Backup;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 170, in the terms of issue 184 (Magneti): the arrows move the clock, not one edge of its box; the box is fixed and
 * keeps its width; Size −/+ on the sheet sizes it (clock_dp, 4 dp steps); the date and weather line has its own size
 * (line_size). The clock is placed at a known spot (m_placed, m_clock_x/y) with room around it: the date and weather line
 * and the events, which start at the top beside and under the clock (spec 187), are off; the player and the favourites
 * take their start places, far below. Ids: home_clock (the Home's ClockView), preview_clock_mark (the mark over the preview's clock),
 * magnet_size_plus and magnet_size_value (the sheet), home_weather.
 */
@RunWith(AndroidJUnit4.class)
public final class ClockArrowsFlow {
    /** Where the clock is placed: the start column's edge, near the top, far from the parts that start under it. */
    private static final int X = 24, Y = 40;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings, home;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
    }

    private SharedPreferences.Editor seed(String style, int x) {
        return PlaceholderKit.place(ganimede.seed().putString("clock_style", style).putBoolean("event_preview", false)
                .putBoolean("show_date", false).putBoolean("show_weather", false), "clock", x, Y);
    }

    private View openClock() {
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_clock)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_right));
        View mark = WidgetPanelKit.capture(R.id.preview_clock_mark);
        ViewConditionIdlingResource.await("the clock's mark is laid out", mark, v -> v.isShown() && v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
        return mark;
    }

    /** Presses an arrow {@code times} and waits until the clock's saved x is {@code want} and the mark has settled. */
    private void press(int arrow, int times, int want, View mark, int leftBefore) throws InterruptedException {
        for (int i = 0; i < times; i++) onView(withId(arrow)).perform(SettingsPress.tap());
        ganimede.awaitPref("m_clock_x", want);
        ViewConditionIdlingResource.await("the mark followed the place", mark,
                v -> WidgetPanelKit.bounds(v).left != leftBefore && !v.getRootView().isLayoutRequested());
    }

    @Test public void rightArrowMovesTheClockNotItsEdge() throws Exception {
        seed("dayofweek", X).commit();
        View mark = openClock();
        int left = WidgetPanelKit.bounds(mark).left, width = mark.getWidth();
        float step = 20 * FavouriteBounds.density(mark) * PreviewFrame.miniatureScale(WidgetPanelKit.capture(R.id.settings_preview));
        press(R.id.settings_position_right, 5, X + 20, mark, left);
        assertEquals("the box moved 20 dp scaled (px)", step, WidgetPanelKit.bounds(mark).left - left, 1f);
        assertEquals("and kept its width (px)", width, mark.getWidth(), 1f);
    }

    @Test public void homeClockMovesByTheArrows() {
        seed("dayofweek", X).commit();
        home = WidgetPanelKit.launchHome();
        View clock = WidgetPanelKit.capture(R.id.home_clock);
        ViewConditionIdlingResource.await("the clock is laid out", clock, v -> v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
        int left = clock.getLeft(), width = clock.getWidth();
        float dp = FavouriteBounds.density(clock);
        seed("dayofweek", X + 20).commit();
        WidgetPanelKit.destroyForRelaunch(home);
        home = WidgetPanelKit.launchHome();
        clock = WidgetPanelKit.capture(R.id.home_clock);
        ViewConditionIdlingResource.await("the clock is laid out", clock, v -> v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
        assertEquals("the clock is 20 dp further (px)", 20 * dp, clock.getLeft() - left, 1f);
        assertEquals("and as wide as before (px)", width, clock.getWidth(), 1f);
    }

    /** clock_dp 80 then 112: the box, as tall as the style's drawing at that size, is 40 % taller (whole dp: a dp and a half). */
    @Test public void sizeGrowsTheDayOfWeekClock() {
        seed("dayofweek", X).putInt("clock_dp", 80).commit();
        home = WidgetPanelKit.launchHome();
        View clock = WidgetPanelKit.capture(R.id.home_clock);
        ViewConditionIdlingResource.await("the clock is laid out", clock, v -> v.getHeight() > 0 && !v.getRootView().isLayoutRequested());
        int at80 = clock.getHeight();
        float dp = FavouriteBounds.density(clock);
        ganimede.prefs().edit().putInt("clock_dp", 112).commit();
        WidgetPanelKit.destroyForRelaunch(home);
        home = WidgetPanelKit.launchHome();
        clock = WidgetPanelKit.capture(R.id.home_clock);
        ViewConditionIdlingResource.await("the clock is laid out", clock, v -> v.getHeight() > 0 && !v.getRootView().isLayoutRequested());
        assertEquals("112 dp is 40 % taller than 80 (px)", at80 * 1.4f, clock.getHeight(), 1.5f * dp);
    }

    @Test public void clockSizeIsOnTheClockSheet() {
        seed("dayofweek", X).commit();
        openClock();
        onView(withId(R.id.magnet_size_plus)).perform(SettingsPress.tap());
        assertEquals("one tap on + is one 4 dp step from the 72 dp start", 76, ganimede.prefs().getInt("clock_dp", -1));
        awaitText(R.id.magnet_size_value, "76 dp");
    }

    /** At the smallest clock (40 dp) every style's box leaves room on its row for a step right. */
    @Test public void everyStyleMovesTheSameWay() throws Exception {
        for (String style : ClockView.STYLES) {
            if (style.equals("none")) continue;
            if (settings != null) { settings.close(); settings = null; }
            seed(style, X).putInt("clock_dp", 40).commit();
            View mark = openClock();
            float step = 4 * FavouriteBounds.density(mark) * PreviewFrame.miniatureScale(WidgetPanelKit.capture(R.id.settings_preview));
            boolean sameMinute = false;
            for (int attempt = 0; attempt < 3 && !sameMinute; attempt++) {
                long minute = System.currentTimeMillis() / 60_000;
                press(R.id.settings_position_right, 1, X + 4, mark, WidgetPanelKit.bounds(mark).left);
                int movedLeft = WidgetPanelKit.bounds(mark).left, movedWidth = mark.getWidth();
                // Refresh the reference too: words can have changed since the preview first measured it.
                press(R.id.settings_position_left, 1, X, mark, movedLeft);
                sameMinute = minute == System.currentTimeMillis() / 60_000;
                if (!sameMinute) continue; // Only a minute change invalidates this pair of measurements.
                assertEquals(style + ": one arrow is 4 dp scaled (px)", step, movedLeft - WidgetPanelKit.bounds(mark).left, 1f);
                assertEquals(style + ": the width stays (px)", mark.getWidth(), movedWidth, 1f);
            }
            assertTrue(style + ": measured both positions within the same minute", sameMinute);
        }
    }

    /** The line placed with room to grow: one tap on + is one sp from the 16 sp start. */
    @Test public void lineSizeIsOnTheLineSheet() {
        PlaceholderKit.place(ganimede.seed(), "line", X, 200).commit();
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_line)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_right));
        onView(withId(R.id.magnet_size_plus)).perform(SettingsPress.tap());
        assertEquals("one tap on + is one sp from the 16 sp start", 17, ganimede.prefs().getInt("line_size", -1));
        awaitText(R.id.magnet_size_value, "17 sp");
    }

    /** The weather alone, short ("☁ 12°"), so the line's box holds it at 24 sp without shrinking it. */
    @Test public void lineSizeResizesTheHomeLine() throws Exception {
        String wx = new JSONObject().put("k", 3).put("t", 12).put("time", System.currentTimeMillis()).toString();
        ganimede.seed().putBoolean("show_date", false).putInt("line_size", 24).commit();
        ganimede.live().edit().putString(Backup.WEATHER, wx).commit(); // the weather is in the small file (issue 222)
        home = WidgetPanelKit.launchHome();
        View weather = WidgetPanelKit.capture(R.id.home_weather);
        float sp = weather.getResources().getDisplayMetrics().scaledDensity;
        ViewConditionIdlingResource.await("the line is drawn at 24 sp", weather, v -> Math.abs(((TextView) v).getTextSize() - 24 * sp) < 0.5f);
        assertEquals(24 * sp, ((TextView) weather).getTextSize(), 0.5f);
    }

    /** Migrated from settings-b: both actual Home bounds, not only the saved places. The clock and the line placed apart. */
    @Test public void clockAndLineMoveIndependentlyOnHome() {
        PlaceholderKit.place(PlaceholderKit.place(ganimede.seed().putBoolean("media_player", false)
                .putBoolean("event_preview", false), "clock", X, Y), "line", X, 200).commit();
        android.graphics.Rect[] before = homeClockAndLine();
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_line)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_down));
        onView(withId(R.id.settings_position_down)).perform(SettingsPress.tap(), SettingsPress.tap());
        assertEquals(208, ganimede.prefs().getInt("m_line_y", 0));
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
        assertEquals(Y - 8, ganimede.prefs().getInt("m_clock_y", 0));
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

    /** The sheet's text, once the preview has placed the parts again after the change. */
    private static void awaitText(int id, String want) {
        View value = WidgetPanelKit.capture(id);
        WidgetPanelKit.awaitOrFail("the sheet shows " + want, value, v -> want.contentEquals(((TextView) v).getText()),
                v -> String.valueOf(((TextView) v).getText()));
        onView(withId(id)).check(matches(allOf(isDisplayed(), withText(want))));
    }
}
