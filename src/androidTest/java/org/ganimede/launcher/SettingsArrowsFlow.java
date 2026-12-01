package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Intent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.ganimede.launcher.core.Bricks;
import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** #114: replaces the whole Settings arrows shell step; every value comes from process memory. */
@RunWith(AndroidJUnit4.class)
public final class SettingsArrowsFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings;

    @After public void closeSettings() { if (settings != null) settings.close(); }

    @Test public void clockArrowsClickRepeatDisplayAndResetTheMemoryValue() { arrows(R.id.settings_brick_clock, "list_clock_y", -1); }
    @Test public void lineArrowsClickRepeatDisplayAndResetTheMemoryValue() { arrows(R.id.settings_brick_line, "list_line_y", 1); }
    @Test public void appsArrowsClickRepeatDisplayAndResetTheMemoryValue() { arrows(R.id.settings_brick_apps, "list_apps_y", 1); }
    @Test public void alphabetArrowsClickRepeatDisplayAndResetTheMemoryValue() { arrows(R.id.settings_brick_alpha, "alpha_y", 1); }

    private void open(int chip, String key) {
        ganimede.seed().putInt(key, 0).putInt("alpha_size", 12).commit();
        settings = ActivityScenario.launch(new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity"));
        onView(withId(R.id.settings_customize)).perform(scrollTo(), click());
        onView(withId(chip)).perform(scrollTo(), click());
        onView(withId(R.id.settings_position_down)).perform(scrollTo());
    }

    private void arrows(int chip, String key, int direction) {
        open(chip, key);
        int arrow = direction < 0 ? R.id.settings_position_up : R.id.settings_position_down;
        int start = ganimede.prefs().getInt(key, 0);
        onView(withId(arrow)).perform(click());
        awaitValue(key, value -> value == start + direction * Bricks.STEP);
        onView(withId(arrow)).perform(click());
        awaitValue(key, value -> value == start + direction * 2 * Bricks.STEP);
        int beforeHold = ganimede.prefs().getInt(key, 0);
        PressHold held = new PressHold();
        onView(withId(arrow)).perform(held.down());
        try {
            awaitValue(key, value -> direction * (value - beforeHold) >= 3 * Bricks.STEP);
        } finally {
            onView(withId(arrow)).perform(held.up());
        }
        int afterHold = ganimede.prefs().getInt(key, 0);
        assertTrue("hold repeats more than once", direction * (afterHold - beforeHold) > Bricks.STEP);
        assertEquals("whole four-dp steps", 0, (afterHold - start) % Bricks.STEP);
        assertDisplayedMatchesMemory(key);
        onView(withId(R.id.settings_position_reset)).perform(click());
        awaitValue(key, value -> value == 0);
    }

    @Test public void alphabetRepeatStopsAtItsMaximumAndTheDisplayedValueStillMatchesMemory() {
        open(R.id.settings_brick_alpha, "alpha_y");
        final int limit = 160; // the alphabet's contract, independent of how production computes its limit
        PressHold held = new PressHold();
        onView(withId(R.id.settings_position_down)).perform(held.down());
        try {
            awaitValue("alpha_y", value -> value == limit);
        } finally {
            onView(withId(R.id.settings_position_down)).perform(held.up());
        }
        assertEquals(limit, ganimede.prefs().getInt("alpha_y", -1));
        onView(withId(R.id.settings_position_down)).perform(click());
        assertEquals("another step never exceeds the limit", limit, ganimede.prefs().getInt("alpha_y", -1));
        assertDisplayedMatchesMemory("alpha_y");
    }

    private void awaitValue(String key, java.util.function.IntPredicate reached) {
        View value = WidgetPanelKit.capture(R.id.settings_position_value);
        WidgetPanelKit.awaitOrFail("position shown equals current memory value for " + key, value,
                v -> reached.test(ganimede.prefs().getInt(key, 0))
                        && shownY((TextView) v) == ganimede.prefs().getInt(key, 0),
                v -> ((TextView) v).getText() + "; memory=" + ganimede.prefs().getInt(key, 0));
    }

    private void assertDisplayedMatchesMemory(String key) {
        onView(withId(R.id.settings_position_value)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("position text uses the value in memory", ganimede.prefs().getInt(key, 0), shownY((TextView) view));
        });
    }

    private static int shownY(TextView value) {
        String text = value.getText().toString();
        return Integer.parseInt(text.substring(text.indexOf("y ") + 2, text.lastIndexOf(" dp")).trim());
    }

    /** Espresso owns the whole press stream; ViewConditionIdlingResource waits for its observable effect. */
    private static final class PressHold {
        private MotionEvent down;
        ViewAction down() { return action(false); }
        ViewAction up() { return action(true); }
        private ViewAction action(boolean release) {
            return new ViewAction() {
                @Override public Matcher<View> getConstraints() { return isDisplayed(); }
                @Override public String getDescription() { return release ? "release the held arrow" : "press and hold the arrow"; }
                @Override public void perform(UiController ui, View view) {
                    float[] point = GeneralLocation.CENTER.calculateCoordinates(view);
                    if (release) {
                        assertNotNull("there is a held DOWN", down);
                        assertTrue("Espresso injected UP", MotionEvents.sendUp(ui, down, point));
                        down.recycle();
                        down = null;
                    } else {
                        down = MotionEvents.sendDown(ui, point, Press.FINGER.describePrecision()).down;
                        assertNotNull("Espresso injected DOWN", down);
                    }
                }
            };
        }
    }
}
