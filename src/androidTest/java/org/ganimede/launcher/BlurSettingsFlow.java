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

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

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
 * (Specifica 5). Specifica 9, 10: while a finger holds a blur slider, on its bar or on its − or +, the sheet goes see-through
 * with a short fade and shows only that slider, on a rounded card in the sheet's colour; the other views are INVISIBLE, so
 * they take no touch. The veil and blur the sheet adds meanwhile, and their fade, are Blur.veil's (core BlurTest).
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
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> r[0] = behind(w));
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

    /** Specifica 9, 10: while the finger holds "Blur the wallpaper" only that slider shows on the sheet; lifted, the sheet is back. */
    @Test public void holdingTheWallpaperSliderLeavesOnlyItOnTheSheet() {
        assumeTrue("the blur controls are offered from Android 12 (API 31)", Build.VERSION.SDK_INT >= 31);
        ganimede.seed().commit();
        openScreenSheet();
        holdThenLift(R.id.blur_home_control, R.id.settings_slider, true);
    }

    /** Specifica 9, 10: while the finger holds "Blur strength" only that slider shows on the sheet; lifted, the sheet is back. */
    @Test public void holdingTheStrengthSliderLeavesOnlyItOnTheSheet() {
        assumeTrue("the blur controls are offered from Android 12 (API 31)", Build.VERSION.SDK_INT >= 31);
        ganimede.seed().putBoolean("blur_on", true).commit();
        openScreenSheet();
        holdThenLift(R.id.blur_control, R.id.settings_slider, true);
    }

    /** Specifica 10: holding − of "Blur the wallpaper" (it repeats) leaves only its row on the sheet, as dragging does. */
    @Test public void holdingTheWallpaperSlidersMinusLeavesOnlyItOnTheSheet() {
        assumeTrue("the blur controls are offered from Android 12 (API 31)", Build.VERSION.SDK_INT >= 31);
        ganimede.seed().putInt("blur_home", 50).commit();
        openScreenSheet();
        holdThenLift(R.id.blur_home_control, R.id.settings_slider_less, false);
    }

    /** Specifica 10: holding + of "Blur strength" (it repeats) leaves only its row on the sheet, as dragging does. */
    @Test public void holdingTheStrengthSlidersPlusLeavesOnlyItOnTheSheet() {
        assumeTrue("the blur controls are offered from Android 12 (API 31)", Build.VERSION.SDK_INT >= 31);
        ganimede.seed().putBoolean("blur_on", true).commit();
        openScreenSheet();
        holdThenLift(R.id.blur_control, R.id.settings_slider_more, false);
    }

    /**
     * Specifica 10: the sheet goes see-through and comes back with a short fade, not in one jump. With the animators running
     * (CI turns them off; this test turns them on and back), every frame the sheet draws while the slider is held and lifted
     * is recorded: its panel and its title pass through alphas between full and none on the way out and on the way back.
     * The fade's length (about 150 ms) is not checked: it is a time, seen on the emulator. The veil has no getter: its fade
     * is Blur.veil's hold (core BlurTest).
     */
    @Test public void theSheetFadesOutAndBackAroundTheHold() {
        assumeTrue("the blur controls are offered from Android 12 (API 31)", Build.VERSION.SDK_INT >= 31);
        ganimede.seed().commit();
        String scale = Shell.run("settings get global animator_duration_scale").trim();
        Shell.run("settings put global animator_duration_scale 1");
        try {
            openScreenSheet();
            View box = WidgetPanelKit.capture(R.id.menu_sheet), title = WidgetPanelKit.capture(R.id.menu_sheet_title);
            List<Float> panel = new ArrayList<>(), heading = new ArrayList<>();
            float[] full = new float[2];
            boolean[] animating = new boolean[1];
            ViewTreeObserver.OnPreDrawListener frame = () -> {
                panel.add(box.getBackground() == null ? 0f : box.getBackground().getAlpha() / full[0]);
                heading.add(title.isShown() ? alpha(title, box) / full[1] : 0f);
                return true;
            };
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                animating[0] = ValueAnimator.areAnimatorsEnabled();
                full[0] = box.getBackground().getAlpha();
                full[1] = alpha(title, box);
                box.getViewTreeObserver().addOnPreDrawListener(frame);
            });
            try {
                assertTrue("this check needs the animators running", animating[0]);
                holdThenLift(R.id.blur_home_control, R.id.settings_slider, true);
            } finally {
                InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> box.getViewTreeObserver().removeOnPreDrawListener(frame));
            }
            fades("the sheet's panel", panel);
            fades("the sheet's title", heading);
        } finally {
            Shell.run("null".equals(scale) ? "settings delete global animator_duration_scale"
                    : "settings put global animator_duration_scale " + scale);
        }
    }

    /** {@code frames} (1 full, 0 gone) reach 0 and come back, through at least one frame in between each way. */
    private static void fades(String what, List<Float> frames) {
        int first = frames.indexOf(0f), last = frames.lastIndexOf(0f);
        assertTrue(what + " goes see-through while held, frames " + frames, first >= 0);
        assertTrue(what + " fades out over frames, not in one jump: frames " + frames, between(frames.subList(0, first)));
        assertTrue(what + " fades back over frames, not in one jump: frames " + frames, between(frames.subList(last + 1, frames.size())));
    }

    private static boolean between(List<Float> frames) {
        for (float f : frames) if (f > 0f && f < 1f) return true;
        return false;
    }

    /**
     * Puts a finger on {@code control} of the slider row {@code row} and keeps it down: on the bar ({@code drag}) it moves
     * sideways past the touch slop (a bar inside a scroll box starts tracking only then); − and + are held still (they repeat).
     * Meanwhile the sheet's panel is see-through, the held row lies on a rounded card of its own in the panel's colour (title
     * and value stay readable), every other view of the sheet on the way up (rows, grip, title) is INVISIBLE, so it takes no
     * touch and keeps its place (a GONE one stays GONE), and the held row stays fully visible where it was. Lifted: the panel
     * is drawn as before, the row has its own background of before, every view has its visibility of before and what showed
     * shows again. One gesture in one action, so the finger is always lifted, even on a failure.
     */
    private static void holdThenLift(int row, int control, boolean drag) {
        Matcher<View> target = FolderLookFlow.control(row, control);
        onView(target).perform(scrollTo());
        SettingsPress.awaitReady(target);
        onView(target).perform(new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "finger held on a blur slider's control, then lifted"; }
            @Override public void perform(UiController ui, View view) {
                View held = ancestor(view, row), box = ancestor(view, R.id.menu_sheet);
                List<View> others = new ArrayList<>(), before = new ArrayList<>();
                for (View at = held; at != box; at = (View) at.getParent()) {
                    ViewGroup parent = (ViewGroup) at.getParent();
                    for (int i = 0; i < parent.getChildCount(); i++) if (parent.getChildAt(i) != at) others.add(parent.getChildAt(i));
                }
                int[] visibility = new int[others.size()];
                for (int i = 0; i < others.size(); i++) visibility[i] = others.get(i).getVisibility();
                for (View v : others) if (shows(v, box)) before.add(v);
                assertTrue("before the press the sheet shows rows besides the slider", !before.isEmpty());
                assertTrue("the sheet's panel is a drawn colour", box.getBackground() instanceof GradientDrawable && box.getBackground().getAlpha() > 0);
                GradientDrawable panel = (GradientDrawable) box.getBackground();
                int panelAlpha = panel.getAlpha(), panelColour = panel.getColor().getDefaultColor();
                Drawable rowBackground = held.getBackground();
                int[] place = new int[2];
                held.getLocationInWindow(place);
                float[] from = GeneralLocation.CENTER.calculateCoordinates(view), to = from;
                MotionEvent down = MotionEvents.sendDown(ui, from, Press.FINGER.describePrecision()).down;
                try {
                    if (drag) {
                        int slop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
                        for (int i = 1; i <= 4; i++) {
                            to = new float[]{from[0] + slop * i, from[1]};
                            assertTrue("Espresso injected MOVE", MotionEvents.sendMovement(ui, down, to));
                            ui.loopMainThreadUntilIdle();
                        }
                    }
                    ViewConditionIdlingResource.await(ui, "while the finger holds the blur slider only it shows: panel see-through, "
                            + "the slider row fully visible where it was on a rounded card in the panel's colour, "
                            + others.size() + " other views of the sheet INVISIBLE (a GONE one GONE)", box, b -> {
                        Drawable bg = b.getBackground();
                        if (bg != null && bg.getAlpha() != 0 || !held.isShown() || alpha(held, null) != 1f) return false;
                        if (!(held.getBackground() instanceof GradientDrawable card) || card.getAlpha() != 255
                                || card.getColor() == null || card.getColor().getDefaultColor() != panelColour
                                || card.getCornerRadius() <= 0 && card.getCornerRadii() == null) return false;
                        int[] now = new int[2];
                        held.getLocationInWindow(now);
                        if (now[0] != place[0] || now[1] != place[1]) return false;
                        for (int i = 0; i < others.size(); i++) {
                            int expected = visibility[i] == View.VISIBLE ? View.INVISIBLE : visibility[i];
                            if (others.get(i).getVisibility() != expected) return false;
                        }
                        return true;
                    });
                } finally {
                    MotionEvents.sendUp(ui, down, to);
                    down.recycle();
                }
                ViewConditionIdlingResource.await(ui, "the finger lifted, the sheet is back: its panel drawn at alpha " + panelAlpha
                        + ", the slider row on its background of before, the " + others.size() + " other views with their visibility"
                        + " of before and the " + before.size() + " that showed before showing again", box, b -> {
                    if (b.getBackground() != panel || panel.getAlpha() != panelAlpha || !held.isShown()) return false;
                    if (held.getBackground() != rowBackground) return false;
                    for (int i = 0; i < others.size(); i++) if (others.get(i).getVisibility() != visibility[i]) return false;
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
