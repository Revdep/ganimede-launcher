package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.Until;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;

/**
 * A tap on the Home's clock opens the alarms of a Clock app that, like those of some phones, takes SHOW_ALARMS only from a
 * caller holding SET_ALARM (was the step "Il tocco sull'orologio apre le sveglie protette" of e2e/sections/19-clock-b.sh).
 * The fixture's Alarms activity is that app, Google Clock disabled so it is the only one. Each check, and its assertion:
 * <pre>
 * fixture sveglie installata                          tools/instrument.sh installs it; the last check finds its activity
 * Orologio Google disabilitato durante la prova       pm disable-user answers disabled-user
 * Ganimede ha il permesso SET_ALARM                   checkSelfPermission(SET_ALARM) granted
 * la schermata sveglie della fixture in primo piano   UI Automator sees the fixture in front; the top resumed activity is Alarms
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
public final class ClockAlarmsFlow {
    private static final String CLOCK_APP = "com.google.android.deskclock", ALARMS = Notifications.FIXTURE + "/.Alarms";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home;

    @After public void putBack() {
        if (home != null) home.close();
        Shell.run("pm enable --user 0 " + CLOCK_APP);
    }

    @Test
    public void aTapOnTheClockOpensTheProtectedAlarms() {
        assertEquals("Ganimede does not hold SET_ALARM", PackageManager.PERMISSION_GRANTED, InstrumentationRegistry.getInstrumentation()
                .getTargetContext().checkSelfPermission("com.android.alarm.permission.SET_ALARM"));
        String disabled = Shell.run("pm disable-user --user 0 " + CLOCK_APP);
        assertTrue("Google Clock not disabled: " + disabled, disabled.contains("disabled-user"));
        assertTrue(ganimede.seed().commit());
        home = WidgetPanelKit.launchHome();
        ViewConditionIdlingResource.await("the clock is laid out", WidgetPanelKit.capture(R.id.home_clock),
                v -> v.getVisibility() == View.VISIBLE && v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
        onView(withId(R.id.home_clock)).perform(click()); // its middle, as the shell step tapped: not the date
        assertTrue("the fixture's alarms screen is not in front", UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
                .wait(Until.hasObject(By.pkg(Notifications.FIXTURE)), 10_000));
        String top = Arrays.stream(Shell.run("dumpsys activity activities").split("\n"))
                .filter(line -> line.contains("topResumedActivity")).findFirst().orElse("");
        assertTrue("the fixture is in front, but not its Alarms: " + top.trim(), top.contains(ALARMS));
    }
}
