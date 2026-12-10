package org.ganimede.launcher;

import static org.junit.Assert.assertEquals;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.espresso.Espresso;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.Stage;
import androidx.test.uiautomator.UiDevice;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Issue 256, approved spec (revised 2026-12-10): Ganimede's Settings close in their own task, see-through over the wallpaper,
 * and Android can show the Home's window whole under them before its crossfade starts (a frame of the Home, then Settings
 * again). Back from them with the animations on, the Home's content (its window's content view, the veil included) is
 * invisible in the first frame the Home draws and always ends fully visible, also when the Home was made again while they
 * were open; back from another app it is whole from its first frame, as today; with the animations off nothing is hidden.
 * The tests that need the animations turn them on themselves (tools/instrument.sh runs with them off) and put them back.
 */
@RunWith(AndroidJUnit4.class)
public final class SettingsReturnFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private String[] scales;

    @After public void putBack() throws InterruptedException {
        if (scales != null) AnimatorKit.restore(scales);
        ListLaunchFlow.entries(false);
    }

    @Test
    public void backFromSettingsTheHomeShowsNothingOfItselfInItsFirstFrame() throws Exception {
        View content = homeWithAnimations();
        settingsOverTheHome();
        try (Drawn<Float> drawn = new Drawn<>(content, () -> Drawn.alpha(content))) {
            ganimede.awaitResumed(ganimede.mainClass(), Espresso::pressBackUnconditionally); // Back on Settings' first page
            awaitWhole(content);
            assertEquals("the first frame the Home draws back from Settings: its content's alpha (Android may show that frame"
                    + " whole under Settings before its crossfade)", 0f, drawn.first("the Home", f -> true), 0f);
        }
    }

    @Test
    public void aHomeMadeAgainWhileSettingsWereOpenStartsHiddenAndEndsWhole() throws Exception {
        homeWithAnimations();
        settingsOverTheHome();
        View[] content = new View[1];
        List<Drawn<Float>> made = Drawn.ofCreated(ganimede.mainClass(), home -> {
            View c = content(home);
            content[0] = c;
            return () -> Drawn.alpha(c);
        }, () -> {
            // a font size changed with Settings open: Android makes both again (the Home when it shows)
            ganimede.awaitResumed(ganimede.settingsClass(), () -> ganimede.fontScale(1.15f));
            ganimede.awaitResumed(ganimede.mainClass(), Espresso::pressBackUnconditionally);
        });
        assertEquals("fixture: the Home was made again for the new font size", 1, made.size());
        try (Drawn<Float> drawn = made.get(0)) {
            awaitWhole(content[0]);
            assertEquals("the first frame of the Home made again, back from Settings: its content's alpha", 0f,
                    drawn.first("the Home", f -> true), 0f);
        }
    }

    @Test
    public void backFromAnotherAppTheHomeIsWholeFromItsFirstFrame() throws Exception {
        View content = homeWithAnimations();
        ListLaunchFlow.entries(true); // the fixture's Slow: an opaque app of its own
        Intent app = new Intent().setClassName(ListLaunchFlow.FIXTURE, ListLaunchFlow.FIXTURE + ".Slow").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ganimede.awaitStage(ganimede.mainClass(), Stage.STOPPED,
                () -> InstrumentationRegistry.getInstrumentation().getTargetContext().startActivity(app), a -> {});
        try (Drawn<Float> drawn = new Drawn<>(content, () -> Drawn.alpha(content))) {
            ganimede.awaitResumed(ganimede.mainClass(), () -> UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack());
            awaitWhole(content);
            assertEquals("the first frame the Home draws back from another app: its content's alpha, whole as today", 1f,
                    drawn.first("the Home", f -> true), 0f);
        }
    }

    @Test
    public void withTheAnimationsOffNothingIsHidden() throws Exception {
        ganimede.seed().commit();
        ganimede.launchHome(); // tools/instrument.sh: the three animation scales at 0
        View content = content(WidgetPanelKit.homeActivity());
        settingsOverTheHome();
        try (Drawn<Float> drawn = new Drawn<>(content, () -> Drawn.alpha(content))) {
            ganimede.awaitResumed(ganimede.mainClass(), Espresso::pressBackUnconditionally);
            awaitWhole(content);
            assertEquals("the first frame the Home draws back from Settings with the animations off: its content's alpha", 1f,
                    drawn.first("the Home", f -> true), 0f);
        }
    }

    /** The Home open, then the animations on as a person has them (put back after the test); its content view. */
    private View homeWithAnimations() throws InterruptedException {
        ganimede.seed().commit();
        ganimede.launchHome();
        scales = AnimatorKit.on(); // after the Home: the process hears the new scale through a window of its own
        return content(WidgetPanelKit.homeActivity());
    }

    /** Settings opened over the Home, in their own task as from the Home's menu, once the Home behind them is stopped. */
    private void settingsOverTheHome() throws InterruptedException {
        ganimede.awaitStage(ganimede.mainClass(), Stage.STOPPED, () -> {
            try {
                ganimede.openSettings();
            } catch (InterruptedException e) {
                throw new AssertionError("interrupted while opening Settings", e);
            }
        }, a -> {});
    }

    /** What the Home draws: its window's content view (veil, list and button included). */
    private static View content(Activity home) {
        return ((ViewGroup) home.findViewById(android.R.id.content)).getChildAt(0);
    }

    /** Waits for the Home's content to be fully visible: never left hidden. */
    private static void awaitWhole(View content) {
        ViewConditionIdlingResource.await("the Home's content fully visible", content, v -> v.hasWindowFocus() && Drawn.alpha(v) == 1f);
    }
}
