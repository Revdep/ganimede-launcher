package org.ganimede.launcher;

import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static org.junit.Assert.assertTrue;

import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.test.espresso.UiController;
import androidx.test.espresso.InjectEventSecurityException;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;

import org.hamcrest.Matcher;

import java.util.List;

/** A single timed stream: injection latency never leaves a repeat button down between Espresso operations. */
final class SettingsPress {
    /** A visible child can still move with its page's entrance animation or deferred scroll restoration. */
    static void awaitReady(Matcher<View> target) {
        View control = WidgetPanelKit.capture(target);
        ViewConditionIdlingResource.await("settings control laid out at its final position", control, view -> {
            if (!view.isAttachedToWindow() || !view.hasWindowFocus() || !isDisplayed().matches(view)) return false;
            for (View at = view; at != null; at = at.getParent() instanceof View parent ? parent : null)
                if (at.isLayoutRequested() || at.getAlpha() != 1 || at.getTranslationX() != 0 || at.getTranslationY() != 0)
                    return false;
            return true;
        });
    }

    static ViewAction tap() { return pressFor(20); }

    /** Several repeat ticks, ending before position fitting can turn this into a test of the screen limit. */
    static ViewAction repeat() { return pressFor(ViewConfiguration.getLongPressTimeout() + 300L); }

    private static ViewAction pressFor(long durationMs) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "press and release in one " + durationMs + " ms stream"; }
            @Override public void perform(UiController ui, View view) {
                float[] point = GeneralLocation.CENTER.calculateCoordinates(view);
                MotionEvent down = MotionEvents.obtainDownEvent(point, Press.FINGER.describePrecision());
                MotionEvent up = MotionEvents.obtainUpEvent(down, down.getDownTime() + durationMs, point);
                try {
                    assertTrue("Espresso injected the complete DOWN/UP stream", ui.injectMotionEventSequence(List.of(down, up)));
                } catch (InjectEventSecurityException denied) {
                    throw new AssertionError("Espresso could not inject the DOWN/UP stream", denied);
                } finally {
                    down.recycle();
                    up.recycle();
                }
            }
        };
    }

    private SettingsPress() {}
}
