package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertFalse;

import android.app.Activity;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Issue 099: settings the removed Classic home left behind start the List home, without a crash, and are dropped. */
@RunWith(AndroidJUnit4.class)
public final class LegacyModeFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void savedClassicModeStartsTheListHomeAndIsDropped() {
        ganimede.seed().putString("mode", "classic").putString("grid", "{\"0\":\"a/b\"}").putString("dock", "a/b").putString("blocks", "[]")
                .putInt("grid_cols", 5).putBoolean("drawer", true).putInt("classic_pad_l", 8).commit();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            // The alphabet is a List-home part: the Classic home hid it.
            onView(withId(R.id.home_alphabet)).check(matches(isDisplayed()));
            for (String k : new String[]{"mode", "grid", "dock", "blocks", "grid_cols", "drawer", "classic_pad_l"})
                assertFalse(k + " was kept", ganimede.prefs().contains(k));
        }
    }
}
