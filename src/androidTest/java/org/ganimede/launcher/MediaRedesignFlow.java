package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;

import android.app.Activity;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Issues 189/217: the real Customize switch changes the footprint and persists the Home's places. */
@RunWith(AndroidJUnit4.class)
public final class MediaRedesignFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings;

    @After public void close() {
        if (settings != null) settings.close();
    }

    @Test public void weatherPillHasItsApprovedItalianName() {
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_line)).perform(scrollTo()).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("Meteo", ((TextView) view).getText().toString());
        });
    }

    @Test public void musicSwitchExistsOnlyInCustomize() {
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_media)).perform(scrollTo(), click());
        SettingsPress.openMore();
        onView(withId(R.id.settings_music_apps_enabled)).check((view, missing) -> { if (missing != null) throw missing; });
        SettingsPress.closeMore();
        pressBack();
        onView(withId(R.id.settings_calendar)).perform(scrollTo(), click());
        onView(withId(R.id.settings_music_apps_enabled)).check(doesNotExist());
    }
}
