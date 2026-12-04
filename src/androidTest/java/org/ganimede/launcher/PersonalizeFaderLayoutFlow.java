package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Rect;
import android.view.View;
import android.widget.SeekBar;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 194, the editor "Fader A" (preview on the left 268 dp wide, controls in a 96 dp column on the right), on the
 * Home of the issue's screenshot: the clock, the date and weather line, the apps column and the alphabet (the start
 * arrangement a fresh install gets). Ids: settings_preview (the preview), personalize_rail (the right column),
 * magnet_size_minus/plus/value, settings_position_* and settings_position_reset (the column's controls),
 * personalize_more and menu_sheet (the "More for the part" row and its bottom sheet), settings_undo (the top bar).
 */
@RunWith(AndroidJUnit4.class)
public final class PersonalizeFaderLayoutFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings;

    @After public void close() {
        if (settings != null) settings.close();
    }

    @Test public void previewLeftControlsRight() {
        open();
        View preview = WidgetPanelKit.capture(R.id.settings_preview), rail = WidgetPanelKit.capture(R.id.personalize_rail);
        float dp = preview.getResources().getDisplayMetrics().density;
        Rect p = WidgetPanelKit.bounds(preview), r = WidgetPanelKit.bounds(rail), window = WidgetPanelKit.bounds(preview.getRootView());
        assertTrue("the preview at the left edge, within 16 dp: " + p, p.left - window.left <= 16 * dp + 1);
        float want = Math.min(268, window.width() / dp - 144);
        assertEquals("the preview is min(268, window - 144) dp wide: " + p, want * dp, p.width(), dp);
        assertTrue("the controls column is to the right of the preview: " + r + " / " + p, r.left >= p.right - 1);
        assertEquals("and 96 dp wide: " + r, 96 * dp, r.width(), dp);
        assertEquals("no slider in the column: the size is the - / + and the dot on the part", 0, seekBars(rail));
    }

    @Test public void plusMinusRepeatsAndUndoes() {
        open();
        onView(withId(R.id.preview_clock_mark)).perform(SettingsPress.tap());
        SettingsPress.awaitReady(withId(R.id.magnet_size_minus));
        float dp = WidgetPanelKit.capture(R.id.magnet_size_plus).getResources().getDisplayMetrics().density;
        for (int id : new int[]{R.id.magnet_size_plus, R.id.magnet_size_minus}) {
            Rect b = WidgetPanelKit.bounds(WidgetPanelKit.capture(id));
            assertEquals("96 dp wide: " + b, 96 * dp, b.width(), dp);
            assertEquals("64 dp high: " + b, 64 * dp, b.height(), dp);
        }
        int start = ganimede.prefs().getInt("clock_dp", 0);
        onView(withId(R.id.magnet_size_minus)).perform(SettingsPress.tap());
        assertEquals("one tap on - is one step of 4", start - 4, ganimede.prefs().getInt("clock_dp", 0));
        onView(withId(R.id.settings_undo)).check(matches(isDisplayed())).perform(click());
        assertEquals("Undo puts the size back", start, ganimede.prefs().getInt("clock_dp", 0));
        onView(withId(R.id.magnet_size_minus)).perform(SettingsPress.repeat());
        assertTrue("holding - repeats: more than one step, " + start + " -> " + ganimede.prefs().getInt("clock_dp", 0),
                ganimede.prefs().getInt("clock_dp", 0) <= start - 8);
    }

    @Test public void crossFillsRailAndResets() {
        open();
        onView(withId(R.id.preview_clock_mark)).perform(SettingsPress.tap());
        SettingsPress.awaitReady(withId(R.id.settings_position_up));
        Rect rail = WidgetPanelKit.bounds(WidgetPanelKit.capture(R.id.personalize_rail));
        float dp = WidgetPanelKit.capture(R.id.personalize_rail).getResources().getDisplayMetrics().density;
        int bottom = 0;
        for (int id : new int[]{R.id.settings_position_left, R.id.settings_position_up, R.id.settings_position_down,
                R.id.settings_position_right, R.id.settings_position_reset}) {
            Rect b = WidgetPanelKit.bounds(WidgetPanelKit.capture(id));
            assertTrue("inside the right column " + rail + ": " + b, rail.contains(b));
            if (id != R.id.settings_position_reset) bottom = Math.max(bottom, b.bottom);
        }
        assertEquals("the cross reaches the bottom of the column", rail.bottom, bottom, 2 * dp);
        int y0 = ganimede.prefs().getInt("m_clock_y", -1);
        onView(withId(R.id.settings_position_up)).perform(SettingsPress.repeat());
        assertTrue("holding up moves more than 4 dp: " + y0 + " -> " + ganimede.prefs().getInt("m_clock_y", -1),
                ganimede.prefs().getInt("m_clock_y", -1) <= y0 - 8);
        onView(withId(R.id.settings_position_reset)).perform(SettingsPress.tap());
        assertEquals("Reset puts the part back where it started", y0, ganimede.prefs().getInt("m_clock_y", -1));
    }

    @Test public void moreSheetForApps() {
        open();
        onView(withId(R.id.settings_brick_apps)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.personalize_more));
        onView(withId(R.id.personalize_more)).perform(click());
        SettingsPress.awaitReady(withId(R.id.menu_sheet));
        View sheet = WidgetPanelKit.capture(R.id.menu_sheet);
        assertEquals("gap between apps, size of names, height of the column: three steppers",
                3, WidgetPanelKit.descendantsWithId(sheet, R.id.settings_slider_more).size());
        onView(SettingsPress.toggle("hide_labels")).check(matches(isDisplayed()));
    }

    private void open() {
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        View rows = WidgetPanelKit.capture(R.id.settings_preview_favourite_rows);
        ViewConditionIdlingResource.await("the preview laid out", rows, v -> v.isLaidOut() && !v.getRootView().isLayoutRequested());
    }

    private static int seekBars(View v) {
        if (v instanceof SeekBar) return 1;
        int n = 0;
        if (v instanceof android.view.ViewGroup g) for (int i = 0; i < g.getChildCount(); i++) n += seekBars(g.getChildAt(i));
        return n;
    }
}
