package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBackUnconditionally;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertTrue;

import android.app.ActivityManager;
import android.content.Intent;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 237, Specifica 9: Settings opened on a page with one of its rows in view, that row flashing (three beats of the
 * accent, about 1.5 s; with the system's animations off it stays marked as long). The contract for the dev: the extras
 * "page" (a SettingsActivity.Page name, an unknown one is the first page) and "flash" (the row's view id); while it flashes
 * the row is {@link View#isActivated() activated}, and no longer once done. Back leaves Settings. The page chosen from the
 * extra, the flash's time and beats are SettingsOpenTest (rule 27: the check on a Settings opened anew sampled 1.5 s too late).
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class SettingsOpensOnARowFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void anOpenSettingsGoesToTheRowToo() throws Exception {
        assertTrue(ganimede.seed().commit());
        ganimede.openSettings();
        onView(withId(R.id.settings_widgets)).perform(scrollTo()).check(matches(isDisplayed()));
        ganimede.startAndAwait(onTheWidgetSwitch("WIDGETS")); // singleTask: onNewIntent
        assertFlashesInView();
    }

    /** Lot 237 minor a: with TalkBack on, its focus goes to the row that flashes, which a look alone cannot find. */
    @Test
    public void talkBackFocusGoesToTheFlashingRow() throws Exception {
        assertTrue(ganimede.seed().commit());
        ganimede.touchExploration(true);
        ganimede.startAndAwait(onTheWidgetSwitch("WIDGETS"));
        View row = WidgetPanelKit.capture(R.id.widget_panel_enabled);
        ViewConditionIdlingResource.await("TalkBack's focus on the Widget panel row", row, View::isAccessibilityFocused);
        ganimede.touchExploration(false);
    }

    /**
     * Lot 237 minor b: Settings opened on the switch, then left with Back, and opened again from Recents (the task relaunched
     * with the intent it was started with) is Settings as the launcher opens it: the first page, nothing flashing.
     */
    @Test
    public void reopenedFromRecentsItIsTheFirstPage() throws Exception {
        assertTrue(ganimede.seed().commit());
        View window = ganimede.startAndAwait(onTheWidgetSwitch("WIDGETS")).getWindow().getDecorView();
        onView(withId(R.id.widget_panel_enabled)).check(matches(isDisplayed()));
        pressBackUnconditionally();
        ViewConditionIdlingResource.await("Back left Settings", window, v -> !v.isAttachedToWindow());

        ActivityManager.AppTask recents = InstrumentationRegistry.getInstrumentation().getTargetContext()
                .getSystemService(ActivityManager.class).getAppTasks().stream()
                .filter(t -> t.getTaskInfo().baseIntent.getComponent() != null
                        && t.getTaskInfo().baseIntent.getComponent().getClassName().equals(ganimede.settingsClass()))
                .findFirst().orElseThrow(() -> new AssertionError("fixture: Settings' task is in Recents"));
        ganimede.awaitResumed(ganimede.settingsClass(), recents::moveToFront);
        onView(withId(R.id.settings_widgets)).perform(scrollTo()).check(matches(isDisplayed()));
        onView(withId(R.id.widget_panel_enabled)).check(doesNotExist());
    }

    private static Intent onTheWidgetSwitch(String page) {
        return new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity")
                .putExtra("page", page).putExtra("flash", R.id.widget_panel_enabled).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    /** The "Widget panel" switch on screen, marked while it flashes, then no longer. */
    private static void assertFlashesInView() {
        onView(withId(R.id.widget_panel_enabled)).check(matches(isDisplayed()));
        View row = WidgetPanelKit.capture(R.id.widget_panel_enabled);
        ViewConditionIdlingResource.await("the Widget panel row flashing", row, View::isActivated);
        ViewConditionIdlingResource.await("the flash over, the row as before", row, v -> !v.isActivated());
    }
}
