package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 174: Settings opened again from the launcher starts on its first page (the one with settings_customize), and Customize
 * on the "Tutto lo schermo" pill; recreating the same Settings (rotation, process) keeps where it was. The second entry is
 * what the Home does (Ui.settings): the intent alone, no CLEAR_TASK, delivered to the singleTask activity left in its task.
 */
@RunWith(AndroidJUnit4.class)
public final class SettingsReopenFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> scenario;

    @After public void close() { if (scenario != null) scenario.close(); }

    private static Intent settingsIntent() {
        return new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    /** Settings left with the Home key, then opened again the way the launcher opens it. */
    private void leaveAndReopen() throws InterruptedException {
        ganimede.pressHome();
        ganimede.startAndAwait(settingsIntent());
    }

    @Test public void reopenedSettingsStartOnTheFirstPage() throws Exception {
        ganimede.seed().commit();
        ganimede.openSettings();
        onView(withId(R.id.settings_customize)).perform(scrollTo(), click());
        onView(withId(R.id.settings_brick_screen)).check(matches(isDisplayed()));
        onView(withId(R.id.settings_customize)).check(doesNotExist());
        leaveAndReopen();
        onView(withId(R.id.settings_customize)).check(matches(isDisplayed()));
        onView(withId(R.id.settings_brick_screen)).check(doesNotExist());
    }

    @Test public void reopenedCustomizeStartsOnTheWholeScreenPill() throws Exception {
        ganimede.seed().commit();
        ganimede.openSettings();
        onView(withId(R.id.settings_customize)).perform(scrollTo(), click());
        onView(withId(R.id.settings_brick_clock)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_right));
        onView(withId(R.id.settings_brick_clock)).check(SettingsPress.selected(true));
        leaveAndReopen();
        onView(withId(R.id.settings_customize)).perform(scrollTo(), click());
        onView(withId(R.id.settings_brick_screen)).check(SettingsPress.selected(true));
        onView(withId(R.id.settings_brick_clock)).check(SettingsPress.selected(false));
        // the whole screen's button: its title and summary as TalkBack reads them (issue 238, spec 2)
        onView(withId(R.id.personalize_more)).check(matches(withContentDescription("Opzioni dello schermo. Mano · Barra di stato · Sfondo")));
        // no part picked: the sheet has no place to show and its arrows are off (issue 184)
        onView(withId(R.id.settings_position_value)).check(matches(withText("")));
        onView(withId(R.id.settings_position_right)).check(matches(not(isEnabled())));
    }

    /**
     * Issue 257, correction round (platform P2, reviewer MINOR): Home pressed while Settings are in front with a sheet open. The
     * sheet is Settings' own, not a pop-up of the Home left behind an app: it closes with its animation as before 257, still on
     * its way out when the Home resumes, never removed at once while Settings go.
     */
    @Test public void aSettingsSheetClosesAnimatedOnTheHomeKey() throws Exception {
        ganimede.seed().commit();
        ganimede.pressHome(); // the Home running: the Home key then reaches its onNewIntent, as on a phone
        scenario = SettingsPress.openCustomize();
        SettingsPress.awaitReady(withId(R.id.personalize_more));
        SettingsPress.openMore();
        View sheet = WidgetPanelKit.capture(withId(R.id.menu_sheet));
        boolean[] closing = new boolean[1];
        ganimede.pressHome(home -> closing[0] = sheet.isAttachedToWindow());
        assertTrue("Home pressed over Settings with a sheet open: the sheet was already gone when the Home resumed (removed at"
                + " once, not closing with its animation as before 257)", closing[0]);
    }

    /** A guard, green today: the same Settings built again (rotation, process death) keeps its page and its pill. */
    @Test public void recreatedSettingsKeepTheirPageAndPill() {
        ganimede.seed().commit();
        scenario = ActivityScenario.launch(settingsIntent().addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK));
        onView(withId(R.id.settings_customize)).perform(scrollTo(), click());
        onView(withId(R.id.settings_brick_clock)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_right));
        scenario.recreate();
        onView(withId(R.id.settings_brick_clock)).check(SettingsPress.selected(true));
        onView(withId(R.id.settings_position_value)).check(matches(allOf(isDisplayed(), withText(startsWith("x ")))));
        onView(withId(R.id.settings_position_right)).check(matches(isEnabled()));
    }
}
