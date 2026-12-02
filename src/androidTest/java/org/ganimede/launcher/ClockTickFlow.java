package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onIdle;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.view.View;
import android.view.ViewTreeObserver;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.IdlingPolicies;
import androidx.test.espresso.IdlingPolicy;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.hamcrest.Matcher;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Calendar;
import java.util.SimpleTimeZone;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

/** A real minute broadcast must remeasure a changed drawing, in both directions. No system time is changed. */
@RunWith(AndroidJUnit4.class)
public final class ClockTickFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test public void widerTimeRemeasuresTheClockOnTheMinuteTick() { tick(1, 0, 21, 48); }
    @Test public void narrowerTimeRemeasuresTheClockOnTheMinuteTick() { tick(21, 48, 1, 0); }

    private static void atTime(int hour, int minute) {
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        int offset = ((hour - utc.get(Calendar.HOUR_OF_DAY)) * 60 + minute - utc.get(Calendar.MINUTE)) * 60_000;
        TimeZone.setDefault(new SimpleTimeZone(offset, "TestClock"));
    }

    private void tick(int fromHour, int fromMinute, int toHour, int toMinute) {
        TimeZone original = TimeZone.getDefault();
        IdlingPolicy master = IdlingPolicies.getMasterIdlingPolicy(), resource = IdlingPolicies.getDynamicIdlingResourceErrorPolicy();
        ActivityScenario<Activity> home = null;
        try {
            atTime(fromHour, fromMinute);
            ganimede.seed().putString("clock_style", "words").putBoolean("clock24", true)
                    .putBoolean("show_date", false).putBoolean("show_weather", false).commit();
            home = WidgetPanelKit.launchHome();
            View clock = WidgetPanelKit.capture(R.id.home_clock);
            ViewConditionIdlingResource.await("clock initially laid out", clock,
                    v -> v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
            int before = clock.getWidth();
            // TIME_TICK is protected: wait for the real receiver instead of inventing a test-only clock entry point.
            IdlingPolicies.setMasterPolicyTimeout(80, TimeUnit.SECONDS);
            IdlingPolicies.setIdlingResourceTimeout(75, TimeUnit.SECONDS);
            awaitMinuteDraw(clock, () -> atTime(toHour, toMinute));
            int afterTick = clock.getWidth();
            onView(withId(R.id.home_clock)).perform(remeasure());
            int fresh = clock.getWidth();
            assertNotEquals("fixture: these times have different drawn widths", before, fresh);
            assertEquals("minute tick uses the drawing's natural width, without squeezing or keeping empty room", fresh, afterTick);
        } finally {
            if (home != null) home.close();
            TimeZone.setDefault(original);
            IdlingPolicies.setMasterPolicyTimeout(master.getIdleTimeout(), master.getIdleTimeoutUnit());
            IdlingPolicies.setIdlingResourceTimeout(resource.getIdleTimeout(), resource.getIdleTimeoutUnit());
        }
    }

    private static void awaitMinuteDraw(View clock, Runnable changeTime) {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        boolean[] tick = {false}, drawn = {false};
        try (ViewConditionIdlingResource idle = new ViewConditionIdlingResource("real minute tick drawn", clock,
                view -> tick[0] && drawn[0] && !view.getRootView().isLayoutRequested())) {
            BroadcastReceiver receiver = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) { tick[0] = true; }
            };
            ViewTreeObserver.OnDrawListener drawing = () -> {
                if (tick[0]) { drawn[0] = true; clock.post(idle::isIdleNow); }
            };
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                clock.getViewTreeObserver().addOnDrawListener(drawing);
                app.registerReceiver(receiver, new IntentFilter(Intent.ACTION_TIME_TICK));
                changeTime.run();
            });
            IdlingRegistry.getInstance().register(idle);
            try { onIdle(); }
            finally {
                IdlingRegistry.getInstance().unregister(idle);
                InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                    app.unregisterReceiver(receiver);
                    clock.getViewTreeObserver().removeOnDrawListener(drawing);
                });
            }
        }
    }

    /** Independent reference: the real view freshly measured with the same parent constraints. */
    private static ViewAction remeasure() {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "measure the real clock again after its minute draw"; }
            @Override public void perform(UiController ui, View view) {
                boolean[] laidOut = {false};
                ViewTreeObserver.OnGlobalLayoutListener layout = () -> laidOut[0] = true;
                view.getViewTreeObserver().addOnGlobalLayoutListener(layout);
                try {
                    view.requestLayout();
                    ViewConditionIdlingResource.await(ui, "fresh clock measurement", view,
                            v -> laidOut[0] && !v.getRootView().isLayoutRequested());
                } finally { view.getViewTreeObserver().removeOnGlobalLayoutListener(layout); }
            }
        };
    }
}
