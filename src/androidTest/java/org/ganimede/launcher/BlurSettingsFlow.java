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
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue 200, Specifica approvata 1-7: the blur controls of Customize with no part picked ("More for Whole screen"), and the
 * blur behind the Home's and Settings' windows, read from the window itself (the value set, never the pixels: the CI emulator
 * may not draw the blur): its attributes' FLAG_BLUR_BEHIND and getBlurBehindRadius(). Prefs: "blur_home" (%, default 0),
 * "blur_on" (default off), "blur" (%, default 50); 100 % is 150 px. Ids (res/values/ids.xml, on the real slider rows as
 * folder_alpha_control): blur_home_control, blur_control; the switch is SettingsKit.toggle's settings_toggle tagged "blur_on".
 * Motion's pop-ups blur through Window.setBackgroundBlurRadius, which has no public getter: their radius is Blur.popup's
 * (core BlurTest), checked on an emulator that draws blurs. Android 12 (API 31) only: below it the controls are absent
 * (Specifica 5). Specifica 9: while a finger holds a blur slider the sheet goes see-through and shows only that slider; the
 * veil and blur the sheet adds meanwhile are Blur.veil's (core BlurTest).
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

    /** The blur behind {@code w} as the window manager gets it: its radius while FLAG_BLUR_BEHIND is on, else none. */
    private static int behind(Window w) {
        WindowManager.LayoutParams lp = w.getAttributes();
        return (lp.flags & WindowManager.LayoutParams.FLAG_BLUR_BEHIND) != 0 ? lp.getBlurBehindRadius() : 0;
    }

    private static int radius(Window w) {
        int[] r = new int[1];
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> r[0] = behind(w));
        return r[0];
    }

    /** Waits, on the views' own layout and draw events, until the blur behind the window is {@code px}, then checks it. */
    private static void awaitRadius(String what, Window w, View any, int px) {
        ViewConditionIdlingResource.await(what + " (" + px + " px)", any, v -> behind(w) == px);
        assertEquals(what, px, radius(w));
    }

    /** Specifica 1, 2: the wallpaper's slider and the blur switch are in the sheet; the strength slider only with the switch on. */
    @Test public void theBlurControlsAreInTheWholeScreenSheet() {
        assumeTrue("the blur controls are offered from Android 12 (API 31)", Build.VERSION.SDK_INT >= 31);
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
        assumeTrue("the blur behind a window is Android 12's (API 31)", Build.VERSION.SDK_INT >= 31);
        ganimede.seed().putInt("blur_home", 100).commit();
        openScreenSheet();
        Window w = window(settings);
        View sheet = WidgetPanelKit.capture(R.id.menu_sheet);
        awaitRadius("blur_home 100 %: Settings' window shows the 150 px cap", w, sheet, 150);
        FolderLookFlow.step(R.id.blur_home_control, false, 1);
        int percent = ganimede.prefs().getInt("blur_home", 100);
        assertTrue("one step down saved a lower blur_home, got " + percent, percent < 100);
        awaitRadius("blur_home " + percent + " %: the radius follows the slider", w, sheet, percent * 150 / 100);
        assertTrue("the radius went down from 150 px", radius(w) < 150);
    }

    /** Specifica 2, 6: the Home has blur_home's radius; the app list, with blur_on, has blur's. */
    @Test public void theHomeHasTheWallpaperBlurAndTheListTheBlurStrength() {
        assumeTrue("the blur behind a window is Android 12's (API 31)", Build.VERSION.SDK_INT >= 31);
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
        assumeTrue("the blur behind a window is Android 12's (API 31)", Build.VERSION.SDK_INT >= 31);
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

    /** Specifica 9: while the finger holds "Blur the wallpaper" only that slider shows on the sheet; lifted, the sheet is back. */
    @Test public void holdingTheWallpaperSliderLeavesOnlyItOnTheSheet() {
        assumeTrue("the blur controls are offered from Android 12 (API 31)", Build.VERSION.SDK_INT >= 31);
        ganimede.seed().commit();
        openScreenSheet();
        holdThenLift(R.id.blur_home_control);
    }

    /** Specifica 9: while the finger holds "Blur strength" only that slider shows on the sheet; lifted, the sheet is back. */
    @Test public void holdingTheStrengthSliderLeavesOnlyItOnTheSheet() {
        assumeTrue("the blur controls are offered from Android 12 (API 31)", Build.VERSION.SDK_INT >= 31);
        ganimede.seed().putBoolean("blur_on", true).commit();
        openScreenSheet();
        holdThenLift(R.id.blur_control);
    }

    /**
     * Puts a finger on the bar of the slider row {@code row}, drags it sideways past the touch slop (a bar inside a scroll box
     * starts tracking only then) and keeps it down: the sheet's panel goes see-through and every other row, grip and title
     * included, stops showing, while the held row stays fully visible. Lifted: everything that showed before shows again and
     * the panel is drawn as before. One gesture in one action, so the finger is always lifted, even on a failure.
     */
    private static void holdThenLift(int row) {
        Matcher<View> bar = FolderLookFlow.control(row, R.id.settings_slider);
        onView(bar).perform(scrollTo());
        SettingsPress.awaitReady(bar);
        onView(bar).perform(new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "finger held on the blur slider, then lifted"; }
            @Override public void perform(UiController ui, View view) {
                View held = ancestor(view, row), box = ancestor(view, R.id.menu_sheet);
                List<View> others = new ArrayList<>(), before = new ArrayList<>();
                for (View at = held; at != box; at = (View) at.getParent()) {
                    ViewGroup parent = (ViewGroup) at.getParent();
                    for (int i = 0; i < parent.getChildCount(); i++) if (parent.getChildAt(i) != at) others.add(parent.getChildAt(i));
                }
                for (View v : others) if (shows(v, box)) before.add(v);
                assertTrue("before the press the sheet shows rows besides the slider", !before.isEmpty());
                assertTrue("before the press the sheet's panel is drawn", box.getBackground() != null && box.getBackground().getAlpha() > 0);
                int panel = box.getBackground().getAlpha();
                float[] from = GeneralLocation.CENTER.calculateCoordinates(view), to = from;
                MotionEvent down = MotionEvents.sendDown(ui, from, Press.FINGER.describePrecision()).down;
                try {
                    int slop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
                    for (int i = 1; i <= 4; i++) {
                        to = new float[]{from[0] + slop * i, from[1]};
                        assertTrue("Espresso injected MOVE", MotionEvents.sendMovement(ui, down, to));
                        ui.loopMainThreadUntilIdle();
                    }
                    ViewConditionIdlingResource.await(ui, "while the finger holds the blur slider only it shows: panel see-through, "
                            + others.size() + " other views of the sheet hidden, the slider row fully visible", box, b -> {
                        Drawable bg = b.getBackground();
                        if (bg != null && bg.getAlpha() != 0 || !held.isShown() || alpha(held, null) != 1f) return false;
                        for (View v : others) if (shows(v, b)) return false;
                        return true;
                    });
                } finally {
                    MotionEvents.sendUp(ui, down, to);
                    down.recycle();
                }
                ViewConditionIdlingResource.await(ui, "the finger lifted, the sheet is back: its panel drawn at alpha " + panel
                        + " and the " + before.size() + " views that showed before showing again", box, b -> {
                    if (b.getBackground() == null || b.getBackground().getAlpha() != panel || !held.isShown()) return false;
                    for (View v : before) if (!shows(v, b)) return false;
                    return true;
                });
            }
        });
    }

    /** The nearest ancestor of {@code v} (itself included) with {@code id}. */
    private static View ancestor(View v, int id) {
        View at = v;
        while (at.getId() != id) at = (View) at.getParent();
        return at;
    }

    /** {@code v}'s alpha as drawn: its own times its ancestors' up to {@code top} included (null: the whole window). */
    private static float alpha(View v, View top) {
        float a = 1f;
        for (View at = v; at != null; at = at == top || !(at.getParent() instanceof View p) ? null : p) a *= at.getAlpha();
        return a;
    }

    /** {@code v} is on screen: shown, and not faded to nothing by itself or an ancestor up to {@code top}. */
    private static boolean shows(View v, View top) {
        return v.isShown() && alpha(v, top) > 0f;
    }
}
