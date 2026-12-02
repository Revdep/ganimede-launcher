package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withTagValue;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewAssertion;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 168, Customize: the media player is a part with its pill (settings_brick_media), selected by a tap on its mark
 * (preview_media_mark), moved by the arrows (media_offset, list_media_y), sized by the shared slider (settings_media_size,
 * media_size); the switches of the player and of the music apps are on its page and not on Date and weather's.
 * R8 strips an id no view has: a NoSuchFieldError on one of the new ids is the red of a dev who has not assigned it yet.
 */
@RunWith(AndroidJUnit4.class)
public final class MediaBrickFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings, home;
    private MediaKit media;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (media != null) media.close();
    }

    private void openCustomize() {
        settings = ActivityScenario.launch(new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity"));
        onView(withId(R.id.settings_customize)).perform(scrollTo(), click());
    }

    private void selectPill() {
        onView(withId(R.id.settings_brick_media)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_down));
    }

    private static ViewAssertion picked() {
        return (view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the media pill is the picked one", view.createAccessibilityNodeInfo().isChecked());
        };
    }

    private static Matcher<View> toggle(String key) {
        return allOf(withId(R.id.settings_toggle), withTagValue(is((Object) key)));
    }

    @Test public void pillSelectsTheMediaPart() {
        ganimede.seed().commit();
        openCustomize();
        selectPill();
        onView(withId(R.id.settings_brick_media)).check(picked());
        onView(withId(R.id.settings_position_value)).check(matches(isDisplayed()));
    }

    /** With no playback the preview draws the dashed placeholder, and its mark takes the tap (the miniature is scaled, Espresso cannot click the row itself). */
    @Test public void tapOnThePreviewSelectsIt() {
        ganimede.seed().commit();
        openCustomize();
        onView(withId(R.id.preview_media_mark)).perform(click());
        onView(withId(R.id.settings_brick_media)).check(picked());
    }

    @Test public void arrowMovesTheMediaRowOnThePreviewAndOnTheHome() {
        media = new MediaKit();
        ganimede.seed().commit();
        home = WidgetPanelKit.launchHome();
        View row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        int homeBefore = WidgetPanelKit.bounds(row).top;
        float dp = FavouriteBounds.density(row);
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;

        openCustomize();
        selectPill();
        View preview = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(preview);
        int before = WidgetPanelKit.bounds(preview).top;
        float scale = 1;
        for (android.view.ViewParent p = preview.getParent(); p instanceof View parent; p = parent.getParent()) scale *= parent.getScaleX();
        assertTrue("fixture: the preview is scaled down", scale > 0 && scale < 1);
        onView(withId(R.id.settings_position_down)).perform(SettingsPress.tap());
        ViewConditionIdlingResource.await("the preview's media row moved down", preview, v -> WidgetPanelKit.bounds(v).top > before);
        assertEquals("list_media_y moved +4 dp", 4, ganimede.prefs().getInt("list_media_y", 0));
        assertEquals("4 dp scaled (px)", 4 * dp * scale, WidgetPanelKit.bounds(preview).top - before, 1f);
        settings.close();
        settings = null;

        home = WidgetPanelKit.launchHome();
        row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        assertEquals("the Home's media row is 4 dp lower (px)", 4 * dp, WidgetPanelKit.bounds(row).top - homeBefore, 1f);
    }

    @Test public void textSizeUsesTheSharedSlider() {
        ganimede.seed().commit();
        openCustomize();
        selectPill();
        onView(allOf(withId(R.id.settings_slider_more), isDescendantOfA(withId(R.id.settings_media_size)))).perform(scrollTo(), click());
        assertEquals("one tap on + is one sp from the 15 sp of today", 16, ganimede.prefs().getInt("media_size", -1));
        onView(allOf(withId(R.id.settings_slider_value), isDescendantOfA(withId(R.id.settings_media_size)))).perform(scrollTo())
                .check(matches(isDisplayed()));
    }

    /** The player's switch and the music apps' switch are on the media page, and Date and weather's page no longer repeats the player's. */
    @Test public void mediaPageHoldsTheSwitchesAndTheLinePageLosesThem() {
        ganimede.seed().commit();
        openCustomize();
        selectPill();
        onView(toggle("media_player")).check((v, missing) -> { if (missing != null) throw missing; });
        onView(toggle("music_on_headset")).check((v, missing) -> { if (missing != null) throw missing; });
        onView(withId(R.id.settings_brick_line)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_position_down));
        onView(toggle("media_player")).check(doesNotExist());
    }
}
