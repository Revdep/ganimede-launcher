package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Issue 263: Settings › "Use Ganimede as default Home app" opens Android's role window (another app: UI Automator); once
 * Ganimede is chosen Android sends it HOME, and the Home only brings Settings back (return_to_settings). Settings stay in
 * front: the Home's content is never drawn in between (it showed whole for about 370 ms, then Settings came back).
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 29) // RoleManager's window; older phones open the system list
public final class HomeRoleFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @After public void giveHomeBack() throws Exception {
        PinShortcutFlow.role("add-role-holder android.app.role.HOME " + PinShortcutFlow.OTHER_HOME);
    }

    @Test
    public void choosingGanimedeAsHomeNeverDrawsTheHome() throws Exception {
        ganimede.seed().commit(); // set up, another launcher is HOME (tools/instrument.sh): Settings show "Finish setting up"
        ganimede.openSettings();
        List<Drawn<Boolean>> homes = Drawn.ofCreated(ganimede.mainClass(), home -> {
            View window = home.getWindow().getDecorView();
            return () -> shown(window.findViewById(R.id.home_screen));
        }, () -> {
            onView(withId(R.id.settings_permission_home)).perform(scrollTo(), click());
            UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
            UiObject2 choice = device.wait(Until.findObject(By.text("Ganimede")), 10_000);
            assertNotNull("Android's window to choose the Home app did not open, the screen was:\n" + Picker.screen(), choice);
            choice.click();
            UiObject2 confirm = device.wait(Until.findObject(By.text(Pattern.compile("(?i)set as default|imposta come predefinit.*"))), 10_000);
            assertNotNull("the role window has no confirmation, the screen was:\n" + Picker.screen(), confirm);
            ganimede.awaitResumed(ganimede.mainClass(), confirm::click); // Android sends the new HOME
            ganimede.awaitResumed(ganimede.settingsClass(), () -> {}); // the Home brings Settings back
        });
        List<Boolean> drawn = new ArrayList<>();
        for (Drawn<Boolean> home : homes) {
            drawn.addAll(home.frames());
            home.close();
        }
        assertEquals("frames the Home drew with its content showing between the choice and Settings' return (frames: " + drawn + ")",
                0, drawn.stream().filter(Boolean::booleanValue).count());
    }

    /** Whether the view is shown and not fully transparent, its parents' alpha included. */
    private static boolean shown(View view) {
        return view != null && view.isShown() && Drawn.alpha(view) > 0;
    }
}
