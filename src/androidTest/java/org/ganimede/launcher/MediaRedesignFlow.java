package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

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

    /** Rule 27: the former shell Music-card check follows the player to Customize's real More sheet. */
    @Test public void playerWithoutNotificationAccessShowsItsSwitchHintAndReachableExplanation() {
        Notifications.listenerOff();
        ganimede.seed().putBoolean("media_player", true).commit();
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_media)).perform(scrollTo(), click());
        SettingsPress.openMore();
        onView(SettingsPress.toggle("media_player")).perform(scrollTo()).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the player is still discoverable by its full name and permission hint",
                    "Lettore musicale nella schermata Home. Serve l'accesso alle notifiche", view.getContentDescription().toString());
            assertTrue("the player remains on without notification access", view.createAccessibilityNodeInfo().isChecked());
        });
        onView(allOf(withId(R.id.settings_summary), isDescendantOfA(SettingsPress.toggle("media_player"))))
                .check(matches(isDisplayed())).check((view, missing) -> {
                    if (missing != null) throw missing;
                    assertEquals("Serve l'accesso alle notifiche", ((TextView) view).getText().toString());
                });
        onView(withId(R.id.settings_permission_notifications)).perform(scrollTo()).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("Accesso alle notifiche. Serve per il lettore musicale", view.getContentDescription().toString());
        }).perform(click());
        WidgetPanelKit.inFocusedDialog(R.id.ask_message).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            String message = ((TextView) view).getText().toString();
            assertTrue("the reachable explanation names Ganimede", message.contains("Ganimede"));
            assertTrue("the reachable explanation includes the restricted-setting instructions",
                    message.contains("Consenti impostazioni con restrizioni") && message.contains("Info app"));
        });
        WidgetPanelKit.inFocusedDialog(R.id.ask_negative).perform(click());
        onView(withId(R.id.ask_message)).check(doesNotExist());
        assertTrue("dismissing the access-row explanation keeps the existing player setting", ganimede.prefs().getBoolean("media_player", false));
    }
}
