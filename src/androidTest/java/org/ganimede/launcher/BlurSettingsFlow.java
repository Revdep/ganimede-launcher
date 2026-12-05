package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.app.Activity;
import android.os.Build;
import android.view.View;
import android.view.Window;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.ganimede.launcher.core.Blur;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 200, Specifica approvata 1-7: the blur controls of Customize with no part picked ("More for Whole screen"), and the
 * radius the app gives Window.setBackgroundBlurRadius on Settings' and the Home's windows (the value set, never the pixels:
 * the CI emulator may not draw the blur). Window has no public getter of that radius, so the app's helper that sets it
 * answers what it last set on a window: WindowBlur.radius(Window), package-private. Prefs: "blur_home" (%, default 0),
 * "blur_on" (default off), "blur" (%, default 50). New ids for the dev (res/values/ids.xml, on the real slider rows as
 * folder_alpha_control): blur_home_control, blur_control; the switch is SettingsKit.toggle's settings_toggle tagged "blur_on".
 * Android 12 (API 31) only: below it the controls are absent (Specifica 5).
 */
@RunWith(AndroidJUnit4.class)
public final class BlurSettingsFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings, home;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
    }

    /** Customize, the Whole screen tab, and its "More" sheet, where the wallpaper's and the whole screen's options are. */
    private void openScreenSheet() {
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_screen)).perform(click());
        SettingsPress.openMore();
    }

    private static Window window(ActivityScenario<Activity> scenario) {
        Window[] w = new Window[1];
        scenario.onActivity(a -> w[0] = a.getWindow());
        return w[0];
    }

    private static int radius(Window w) {
        int[] r = new int[1];
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> r[0] = WindowBlur.radius(w));
        return r[0];
    }

    /** Waits, on the views' own layout and draw events, until the window's blur radius is {@code px}, then checks it. */
    private static void awaitRadius(String what, Window w, View any, int px) {
        ViewConditionIdlingResource.await(what + " (" + px + " px)", any, v -> WindowBlur.radius(w) == px);
        assertEquals(what, px, radius(w));
    }

    /** Specifica 1, 2: the wallpaper's slider and the blur switch are in the sheet; the strength slider only with the switch on. */
    @Test public void theBlurControlsAreInTheWholeScreenSheet() {
        assumeTrue("setBackgroundBlurRadius exists from Android 12 (API 31)", Build.VERSION.SDK_INT >= 31);
        ganimede.seed().commit();
        openScreenSheet();
        onView(allOf(withId(R.id.blur_home_control), isDescendantOfA(withId(R.id.menu_sheet)))).perform(scrollTo()).check(matches(isDisplayed()));
        onView(allOf(SettingsPress.toggle("blur_on"), isDescendantOfA(withId(R.id.menu_sheet)))).perform(scrollTo()).check(matches(isDisplayed()));
        onView(withId(R.id.blur_control)).check((view, missing) ->
                assertTrue("with blur_on off the strength slider is not there", missing != null || !view.isShown()));
        onView(SettingsPress.toggle("blur_on")).perform(scrollTo(), click());
        assertTrue("the switch turned blur_on on", ganimede.prefs().getBoolean("blur_on", false));
        onView(allOf(withId(R.id.blur_control), isDescendantOfA(withId(R.id.menu_sheet)))).perform(scrollTo());
        SettingsPress.awaitReady(withId(R.id.blur_control));
        onView(withId(R.id.blur_control)).check(matches(isDisplayed()));
    }

    /** Specifica 4, 6: the preview follows the wallpaper's slider: the radius on Settings' window moves with blur_home. */
    @Test public void theWallpaperSliderMovesTheSettingsWindowRadius() {
        assumeTrue("setBackgroundBlurRadius exists from Android 12 (API 31)", Build.VERSION.SDK_INT >= 31);
        ganimede.seed().putInt("blur_home", 100).commit();
        openScreenSheet();
        Window w = window(settings);
        View sheet = WidgetPanelKit.capture(R.id.menu_sheet);
        awaitRadius("blur_home 100 %: Settings' window shows the 150 px cap", w, sheet, 150);
        FolderLookFlow.step(R.id.blur_home_control, false, 1);
        int percent = ganimede.prefs().getInt("blur_home", 100);
        assertTrue("one step down saved a lower blur_home, got " + percent, percent < 100);
        awaitRadius("blur_home " + percent + " %: the radius follows the slider", w, sheet, Blur.px(percent));
        assertTrue("the radius went down from 150 px", radius(w) < 150);
    }

    /** Specifica 2, 6: the Home has blur_home's radius; the app list, with blur_on, has blur's. */
    @Test public void theHomeHasTheWallpaperBlurAndTheListTheBlurStrength() {
        assumeTrue("setBackgroundBlurRadius exists from Android 12 (API 31)", Build.VERSION.SDK_INT >= 31);
        ganimede.seed().putInt("blur_home", 20).putBoolean("blur_on", true).putInt("blur", 60).commit();
        home = WidgetPanelKit.launchHome();
        Window w = window(home);
        View screen = WidgetPanelKit.capture(R.id.home_screen), pane = WidgetPanelKit.capture(R.id.app_list_screen);
        awaitRadius("Home: blur_home 20 % of 150 px", w, screen, 30);
        onView(withId(R.id.home_screen)).perform(swipeUp());
        ViewConditionIdlingResource.await("app list open", pane, View::isShown);
        awaitRadius("app list with blur_on: blur 60 % of 150 px", w, pane, 90);
    }

    /** Specifica 6: with blur_on off the app list keeps the Home's blur_home radius, not blur's. */
    @Test public void withBlurOffTheListKeepsTheWallpaperBlur() {
        assumeTrue("setBackgroundBlurRadius exists from Android 12 (API 31)", Build.VERSION.SDK_INT >= 31);
        ganimede.seed().putInt("blur_home", 20).putBoolean("blur_on", false).putInt("blur", 60).commit();
        home = WidgetPanelKit.launchHome();
        Window w = window(home);
        View pane = WidgetPanelKit.capture(R.id.app_list_screen);
        onView(withId(R.id.home_screen)).perform(swipeUp());
        ViewConditionIdlingResource.await("app list open", pane, View::isShown);
        awaitRadius("app list with blur_on off: blur_home 20 % of 150 px", w, pane, 30);
    }

    /** Specifica 5: below Android 12 there is no blur to set, so neither control is offered. */
    @Test public void belowAndroid12TheBlurControlsAreAbsent() {
        assumeTrue("the controls are hidden below Android 12 (API 31)", Build.VERSION.SDK_INT < 31);
        ganimede.seed().commit();
        openScreenSheet();
        onView(withId(R.id.blur_home_control)).check(doesNotExist());
        onView(SettingsPress.toggle("blur_on")).check(doesNotExist());
        onView(withId(R.id.blur_control)).check(doesNotExist());
    }
}
