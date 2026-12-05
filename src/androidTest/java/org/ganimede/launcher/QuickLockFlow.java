package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.doubleClick;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.action.GeneralClickAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Tap;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.ganimede.launcher.core.Bricks;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 182: a double tap on any empty space of the Home is Quick Lock, also on the empty part of the favourites panel;
 * a double tap on a favourite opens it and does not lock. Accessibility is off, so Quick Lock shows its explanation
 * instead of locking the device: the explanation is what the test sees.
 */
@RunWith(AndroidJUnit4.class)
public final class QuickLockFlow {
    private static final String CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home;
    private String accessibilityServices;

    @Before public void start() {
        accessibilityServices = Shell.run("settings get secure enabled_accessibility_services").trim();
        Shell.run("settings delete secure enabled_accessibility_services");
        // One favourite: the panel keeps room for three rows (MagnetFrame.EMPTY_ROWS), two of them empty.
        assertTrue(ganimede.seed().putString("fav", CLOCK).putBoolean("quick_lock", true).commit());
        home = WidgetPanelKit.launchHome();
    }

    @After public void cleanup() {
        if (home != null) home.close();
        Shell.run("am force-stop com.google.android.deskclock");
        if (accessibilityServices != null) Shell.restoreSetting("secure", "enabled_accessibility_services", accessibilityServices);
    }

    @Test public void aDoubleTapOnTheFavouritesPanelsEmptyPartLocks() {
        onView(withId(R.id.home_favourites_panel)).perform(new GeneralClickAction(Tap.DOUBLE, QuickLockFlow::underTheRows, Press.FINGER));
        WidgetPanelKit.inFocusedDialog(R.id.ask_message).check(matches(isDisplayed()));
    }

    @Test public void aDoubleTapOnAFavouriteOpensItAndDoesNotLock() {
        onView(WidgetPanelKit.entry(R.id.favourite_row, CLOCK)).perform(doubleClick());
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        assertTrue("the double tap opened the Clock", device.wait(d -> CLOCK.startsWith(d.getCurrentPackageName() + "/"), 10_000));
        device.pressBack(); // back to the Home's task, without HOME: HOME would close an explanation (issue 181)
        onView(withId(R.id.ask_message)).check(doesNotExist());
        WidgetPanelKit.awaitHomeFocus();
    }

    /** The middle of the panel's empty part: under the last row's touch target (RowTargets), above the panel's end. */
    private static float[] underTheRows(View panel) {
        ViewGroup rows = panel.findViewById(R.id.home_favourites);
        View last = rows.getChildAt(rows.getChildCount() - 1);
        Rect box = WidgetPanelKit.bounds(panel), row = WidgetPanelKit.bounds(last);
        float dp = panel.getResources().getDisplayMetrics().density;
        float top = Math.max(row.bottom, row.centerY() + Bricks.TARGET * dp / 2);
        assertTrue("no empty part in the favourites panel: the last row's target ends at " + top + ", the panel at " + box.bottom,
                box.bottom - top >= 24 * dp);
        return new float[]{box.centerX(), (top + box.bottom) / 2};
    }
}
