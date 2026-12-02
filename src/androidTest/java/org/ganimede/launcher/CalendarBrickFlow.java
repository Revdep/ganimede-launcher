package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isSelected;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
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
 * Issue 111, Customize: the calendar section is a part with its pill, moved by the arrows, sized and given a background
 * by the one shared slider. Keys: event_offset, list_event_y, event_size (the Spec), event_bg, event_alpha (the look).
 */
@RunWith(AndroidJUnit4.class)
public final class CalendarBrickFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings;

    @After public void closeSettings() { if (settings != null) settings.close(); }

    private void customize() {
        ganimede.seed().putBoolean("event_preview", true).commit();
        settings = ActivityScenario.launch(new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity"));
        onView(withId(R.id.settings_customize)).perform(scrollTo(), click());
    }

    private void selectPill() {
        onView(withId(R.id.settings_brick_event)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_right));
    }

    @Test public void pillSelectsTheEventPart() {
        customize();
        selectPill();
        onView(withId(R.id.settings_brick_event)).check(matches(isSelected()));
        onView(withId(R.id.settings_position_value)).check(matches(isDisplayed()));
    }

    @Test public void tapOnThePreviewSelectsIt() {
        customize();
        onView(withId(R.id.preview_event)).perform(click());
        onView(withId(R.id.settings_brick_event)).check(matches(isSelected()));
    }

    @Test public void arrowMovesFourDp() {
        customize();
        selectPill();
        View preview = WidgetPanelKit.capture(R.id.preview_event);
        int before = screenLeft(preview);
        // the miniature is its stage scaled by the zoom: the on-screen step is 4 dp times the scales above the view
        float scale = scaleOnScreen(preview);
        float step = 4 * preview.getResources().getDisplayMetrics().density * scale;
        onView(withId(R.id.settings_position_right)).perform(SettingsPress.tap());
        ViewConditionIdlingResource.await("the preview section moved right", preview, v -> screenLeft(v) > before);
        assertEquals("event_offset moved +4 dp from its 40 dp start", 44, ganimede.prefs().getInt("event_offset", 40));
        int moved = screenLeft(preview) - before;
        assertTrue("fixture: the preview is scaled down", scale > 0 && scale < 1);
        assertEquals("4 dp scaled by " + scale + " (px)", step, moved, 1f);
        int top = screenTop(preview);
        onView(withId(R.id.settings_position_up)).perform(SettingsPress.tap());
        ViewConditionIdlingResource.await("the preview section moved up", preview, v -> screenTop(v) < top);
        assertEquals("up is 4 dp scaled (px)", step, top - screenTop(preview), 1f);
        assertEquals("list_event_y moved -4 dp", -4, ganimede.prefs().getInt("list_event_y", 0));
    }

    @Test public void fontAndAlphaUseTheSharedSlider() {
        customize();
        selectPill();
        int size = ganimede.prefs().getInt("event_size", 15);
        assertEquals("fixture: the font starts at the 15 sp of today", 15, size);
        onView(allOf(withId(R.id.settings_slider_more), isDescendantOfA(withId(R.id.settings_event_size)))).perform(scrollTo(), click());
        assertEquals("one tap on + is one sp", 16, ganimede.prefs().getInt("event_size", -1));
        onView(allOf(withId(R.id.settings_slider_more), isDescendantOfA(withId(R.id.settings_event_alpha)))).perform(scrollTo(), click());
        assertTrue("the opacity key is written by the same slider", ganimede.prefs().contains("event_alpha"));
        // both rows are the one slider: each holds its title and value views
        onView(allOf(withId(R.id.settings_slider_value), isDescendantOfA(withId(R.id.settings_event_size)))).check(matches(isDisplayed()));
        onView(allOf(withId(R.id.settings_slider_value), isDescendantOfA(withId(R.id.settings_event_alpha)))).check(matches(isDisplayed()));
    }

    private static int screenLeft(View v) {
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        return at[0];
    }

    private static int screenTop(View v) {
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        return at[1];
    }

    private static float scaleOnScreen(View v) {
        float s = 1;
        for (android.view.ViewParent p = v.getParent(); p instanceof View parent; p = parent.getParent()) s *= parent.getScaleX();
        return s;
    }
}
