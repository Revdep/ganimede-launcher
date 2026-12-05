package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertNotEquals;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 207 on a normal install (the CI emulator holds no privileged permission): opening an app from its icon is as
 * today. A privileged key put in the options without the permission throws, launch() catches it with a toast and the app
 * never comes to the front, so awaitOpened fails on it.
 */
@RunWith(AndroidJUnit4.class)
public final class IconOpenFlow {
    private static final String CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @After public void noClock() {
        Notifications.noClock();
    }

    @Test
    public void aNormalInstallHoldsNeitherPrivilegedPermission() {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        for (String p : new String[]{"android.permission.START_TASKS_FROM_RECENTS", "android.permission.CONTROL_REMOTE_APP_TRANSITION_ANIMATIONS"})
            assertNotEquals(p + " granted: this is not the normal install these tests stand for",
                    PackageManager.PERMISSION_GRANTED, app.checkSelfPermission(p));
    }

    @Test
    public void tappingAnAppIconOpensTheApp() {
        ganimede.seed().putString("fav", CLOCK).commit();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            View favourites = WidgetPanelKit.capture(R.id.home_favourites);
            ViewConditionIdlingResource.await("the Clock favourite at rest", favourites, v -> FavouriteBounds.rowsAtRest(v, 1));
            onView(allOf(withId(R.id.entry_icon), isDescendantOfA(WidgetPanelKit.entry(View.NO_ID, CLOCK)))).perform(click());
            FavouriteRowFlow.awaitOpened("the Clock icon");
        }
    }
}
