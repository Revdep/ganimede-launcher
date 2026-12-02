package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Issue 111: the calendar section on the wizard's final page, beside "Widget panel". */
@RunWith(AndroidJUnit4.class)
public final class WizardFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings;

    @After public void closeSettings() { if (settings != null) settings.close(); }

    private void finalPage() {
        ganimede.seed().putString("fav", "").putBoolean("onboarded", false).commit();
        settings = ActivityScenario.launch(new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity")
                .putExtra("wizard", true));
        // W_LANG, W_HOME, W_CUSTOM, W_FAVS, W_ICONS, W_FONT, W_CLOCK, W_BUTTON, then W_DONE (as WidgetPanel2Flow walks it)
        for (int step = 0; step < 8; step++) onView(withId(R.id.wizard_next)).perform(click());
    }

    @Test public void calendarIsInTheWizard() {
        CalendarKit.grantRead(); // allowed: turning the switch back on asks nothing, the page stays in front
        finalPage();
        onView(withId(R.id.wizard_event_enabled)).perform(scrollTo(), click());
        assertSwitchSaved(false);
        onView(withId(R.id.wizard_event_enabled)).perform(click());
        assertSwitchSaved(true);
    }

    private static void assertNoCalendarPermission() {
        assertTrue("fixture: clearPackageData left the Calendar permission off",
                InstrumentationRegistry.getInstrumentation().getTargetContext().checkSelfPermission(android.Manifest.permission.READ_CALENDAR)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED);
    }

    /** User decision of 2026-12-02: switching the section on without Calendar access opens the system request at once. */
    @Test public void turningTheSwitchOnAsksForCalendarAccess() {
        assertNoCalendarPermission();
        finalPage();
        onView(withId(R.id.wizard_event_enabled)).perform(scrollTo(), click());
        assertSwitchSaved(false);
        onView(withId(R.id.wizard_event_enabled)).perform(scrollTo(), click());
        CalendarKit.awaitPermissionRequestAndRefuse();
    }

    /** User decision of 2026-12-02: no "Allow" row to tap in the wizard; the switch itself asks. */
    @Test public void noAllowRowInTheWizard() {
        assertNoCalendarPermission();
        finalPage();
        onView(withId(R.id.wizard_calendar_permission)).check(doesNotExist());
    }

    private void assertSwitchSaved(boolean expected) {
        onView(withId(R.id.wizard_event_enabled)).check((view, missing) -> {
            if (missing != null) throw missing;
            AccessibilityNodeInfo node = view.createAccessibilityNodeInfo();
            assertTrue("the real switch row is checkable", node.isCheckable());
            assertEquals("switch state", expected, node.isChecked());
            assertEquals("the choice is stored as a boolean", expected, ganimede.prefs().getAll().get("event_preview"));
        });
    }
}
