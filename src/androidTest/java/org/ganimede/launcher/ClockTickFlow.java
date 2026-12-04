package org.ganimede.launcher;

import static org.junit.Assert.assertFalse;

import android.app.Activity;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 190: a tick (minute or battery, MainActivity.updateClock) redraws the clock in its fixed box without asking for a
 * layout. The box is the week's widest drawing (EXACTLY width), so the current time's narrower drawing must not count as
 * a size change. Id: home_clock (the Home's ClockView). "words" is the style whose drawing at this minute is narrower than
 * the week's widest.
 */
@RunWith(AndroidJUnit4.class)
public final class ClockTickFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home;

    @After public void close() {
        if (home != null) home.close();
    }

    @Test public void tickInTheFixedBoxAsksForNoLayout() {
        PlaceholderKit.place(ganimede.seed().putString("clock_style", "words"), "clock", 24, 40).commit();
        home = WidgetPanelKit.launchHome();
        ClockView clock = (ClockView) WidgetPanelKit.capture(R.id.home_clock);
        ViewConditionIdlingResource.await("the clock is laid out", clock, v -> v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
        boolean[] asked = new boolean[2];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            clock.tick(); // what MainActivity.updateClock does; checked in the same main-thread turn, before any frame lays out
            View root = clock.getRootView();
            asked[0] = clock.isLayoutRequested();
            asked[1] = root.isLayoutRequested();
        });
        assertFalse("the clock asked for a layout on a tick", asked[0]);
        assertFalse("the Home's root asked for a layout on a tick", asked[1]);
    }
}
