package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.ganimede.launcher.core.Bricks;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * #114, in the terms of issue 184 (Magneti): the sheet's arrows click and repeat in 4 dp steps, and the sheet shows the
 * part's absolute place as it is in memory ("x N · y N"). Each part starts in the start arrangement, moved where it has
 * room: the clock up (the column ends far below the top), the line right (the events and the player off), the
 * favourites down (the band of about 87 dp kept free under them), the alphabet down (it starts in the middle of its band).
 * Reset is the top bar's, for every part at once: MagnetPreviewFlow.resetPutsBackTheStartAndUndoTakesItBack.
 */
@RunWith(AndroidJUnit4.class)
public final class SettingsArrowsFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings;

    @After public void closeSettings() { if (settings != null) settings.close(); }

    @Test public void clockArrowsClickRepeatAndDisplayTheMemoryValue() { arrows(R.id.settings_brick_clock, "clock", false, -1); }
    @Test public void lineArrowsClickRepeatAndDisplayTheMemoryValue() { arrows(R.id.settings_brick_line, "line", true, 1); }
    @Test public void appsArrowsClickRepeatAndDisplayTheMemoryValue() { arrows(R.id.settings_brick_apps, "apps", false, 1); }
    @Test public void alphabetArrowsClickRepeatAndDisplayTheMemoryValue() { arrows(R.id.settings_brick_alpha, "alpha", false, 1); }

    private void open(int chip) {
        ganimede.seed().putInt("alpha_size", 12).putBoolean("event_preview", false).putBoolean("media_player", false).commit();
        settings = ActivityScenario.launch(new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity"));
        onView(withId(R.id.settings_customize)).perform(scrollTo(), click());
        onView(withId(chip)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_down));
    }

    private void arrows(int chip, String part, boolean x, int direction) {
        open(chip);
        String key = x ? Bricks.find(part).kx() : Bricks.find(part).ky();
        assertTrue("the start arrangement saved the place", ganimede.prefs().contains(key));
        int arrow = x ? (direction < 0 ? R.id.settings_position_left : R.id.settings_position_right)
                : (direction < 0 ? R.id.settings_position_up : R.id.settings_position_down);
        int start = ganimede.prefs().getInt(key, 0);
        onView(withId(arrow)).perform(SettingsPress.tap());
        awaitValue(key, x, value -> value == start + direction * Bricks.STEP);
        onView(withId(arrow)).perform(SettingsPress.tap());
        awaitValue(key, x, value -> value == start + direction * 2 * Bricks.STEP);
        int beforeHold = ganimede.prefs().getInt(key, 0);
        onView(withId(arrow)).perform(SettingsPress.repeat());
        awaitValue(key, x, value -> direction * (value - beforeHold) >= 3 * Bricks.STEP);
        int afterHold = ganimede.prefs().getInt(key, 0);
        assertTrue("hold repeats more than once", direction * (afterHold - beforeHold) > Bricks.STEP);
        assertEquals("whole four-dp steps", 0, (afterHold - start) % Bricks.STEP);
        assertDisplayedMatchesMemory(key, x);
    }

    private void awaitValue(String key, boolean x, java.util.function.IntPredicate reached) {
        View value = WidgetPanelKit.capture(R.id.settings_position_value);
        WidgetPanelKit.awaitOrFail("position shown equals current memory value for " + key, value,
                v -> reached.test(ganimede.prefs().getInt(key, 0))
                        && shown((TextView) v, x) == ganimede.prefs().getInt(key, 0),
                v -> ((TextView) v).getText() + "; memory=" + ganimede.prefs().getInt(key, 0));
    }

    private void assertDisplayedMatchesMemory(String key, boolean x) {
        onView(withId(R.id.settings_position_value)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("position text uses the value in memory", ganimede.prefs().getInt(key, 0), shown((TextView) view, x));
        });
    }

    /** "x N · y N": the x or the y. */
    private static int shown(TextView value, boolean x) {
        String text = value.getText().toString();
        return Integer.parseInt(x ? text.substring(text.indexOf("x ") + 2, text.indexOf(" ·")).trim()
                : text.substring(text.indexOf("y ") + 2).trim());
    }
}
