package org.ganimede.launcher;

import static org.junit.Assert.assertFalse;
import static org.junit.Assume.assumeTrue;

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
 * a size change. Id: home_clock (the Home's ClockView). "words" at the smallest size (40 dp), narrower than the screen, so
 * its drawing at most minutes is narrower than the week's widest (at 72 dp it fills the width: drawn and box were equal, CI 47299014472).
 */
@RunWith(AndroidJUnit4.class)
public final class ClockTickFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home;

    @After public void close() {
        if (home != null) home.close();
    }

    @Test public void tickInTheFixedBoxAsksForNoLayout() {
        PlaceholderKit.place(ganimede.seed().putString("clock_style", "words").putInt("clock_dp", 40), "clock", 24, 40).commit();
        home = WidgetPanelKit.launchHome();
        ClockView clock = (ClockView) WidgetPanelKit.capture(R.id.home_clock);
        ViewConditionIdlingResource.await("the clock is laid out", clock, v -> v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
        boolean[] asked = new boolean[3]; // clock, root, root was already dirty before the tick
        int[] narrower = new int[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            // A twin with the Home clock's look, measured in the same room: the drawing must be narrower than the box, or the
            // test would be green without the fix. Never measure the Home's own clock (it would reset fixedWidth).
            ClockView twin = new ClockView(clock.getContext());
            twin.look(clock.style, clock.h24, clock.color, clock.accent, clock.face);
            twin.locale = clock.locale;
            twin.scale = clock.scale;
            twin.measure(View.MeasureSpec.makeMeasureSpec(clock.getWidth(), View.MeasureSpec.AT_MOST),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            narrower[0] = twin.getMeasuredWidth();
            View root = clock.getRootView();
            asked[2] = root.isLayoutRequested(); // baseline in the same turn: a weather or media update may have dirtied it
            clock.tick(); // what MainActivity.updateClock does; checked in the same main-thread turn, before any frame lays out
            asked[0] = clock.isLayoutRequested();
            asked[1] = root.isLayoutRequested();
        });
        assumeTrue("this minute's drawing is the week's widest, the box proves nothing", narrower[0] < clock.getWidth());
        assertFalse("the clock asked for a layout on a tick", asked[0]);
        if (!asked[2]) assertFalse("the Home's root asked for a layout on a tick", asked[1]);
    }
}
