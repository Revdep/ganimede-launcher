package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withTagValue;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.SeekBar;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewAssertion;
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

    /** Settings > Customize, with the caller's preferences already written. */
    static ActivityScenario<Activity> openCustomize() {
        ActivityScenario<Activity> settings = ActivityScenario.launch(
                new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity"));
        onView(withId(R.id.settings_customize))
                .perform(scrollTo(), click());
        return settings;
    }

    /** "More for <part>" opens the part's options in a sheet from the bottom: the controls found next are the sheet's. */
    static void openMore() {
        onView(withId(R.id.personalize_more)).perform(click());
        awaitReady(withId(R.id.menu_sheet));
    }

    /** Customize's tab {@code tab} picked (the strip scrolls sideways): the options button under the tabs is then its own. */
    static void pickTab(int tab) {
        onView(withId(tab)).perform(scrollTo(), click());
        awaitReady(withId(R.id.personalize_more));
    }

    /** Issue 238: the tab picked, then its options button: what opens next is that tab's (Cartelle's sheet, the Temi page). */
    static void openFromTab(int tab) {
        pickTab(tab);
        onView(withId(R.id.personalize_more)).perform(click());
    }

    /** Back closes that sheet; the page is ready again once its window has the focus back. */
    static void closeMore() {
        androidx.test.espresso.Espresso.pressBack();
        awaitReady(withId(R.id.personalize_more));
    }

    /** Customize's tabs show the picked one by their one state, selected (issue 194: a tab, not a checkable pill). */
    static ViewAssertion selected(boolean expected) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the tab's selected state", expected, view.isSelected());
        };
    }

    /** A part's place as the column shows it: x and y on two lines. */
    static String position(int x, int y) {
        return "x " + x + "\ny " + y;
    }

    /** The view {@code id} inside the settings row {@code parent} (a slider's bar, − or +). */
    static Matcher<View> control(int parent, int id) { return allOf(withId(id), isDescendantOfA(withId(parent))); }

    /** {@code count} taps on the − or + of the slider row {@code parent}, each saving exactly one step. */
    static void step(int parent, boolean more, int count) {
        for (int i = 0; i < count; i++) {
            Matcher<View> arrow = control(parent, more ? R.id.settings_slider_more : R.id.settings_slider_less);
            onView(arrow).perform(scrollTo());
            awaitReady(arrow);
            SeekBar slider = (SeekBar) WidgetPanelKit.capture(control(parent, R.id.settings_slider));
            int expected = Math.max(0, Math.min(slider.getMax(), slider.getProgress() + (more ? 1 : -1)));
            onView(arrow).perform(tap());
            int[] afterUp = new int[1];
            onView(control(parent, R.id.settings_slider)).check((view, missing) -> {
                if (missing != null) throw missing;
                assertSame("a slider step keeps the real control attached", slider, view);
                assertTrue(view.isAttachedToWindow());
                afterUp[0] = slider.getProgress();
            });
            ViewConditionIdlingResource.await("one slider tap saves exactly one step: expected=" + expected + ", after UP=" + afterUp[0], slider,
                    v -> slider.getProgress() == expected && !v.isLayoutRequested());
        }
    }

    static Matcher<View> toggle(String key) {
        return allOf(withId(R.id.settings_toggle), withTagValue(is((Object) key)));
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
