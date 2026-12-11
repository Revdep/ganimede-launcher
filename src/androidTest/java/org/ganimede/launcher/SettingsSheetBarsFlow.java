package org.ganimede.launcher;

import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;

import android.app.Activity;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 262: a sheet opened over Settings in the day theme keeps Settings' status-bar icons, dark on the light page. Its window
 * takes the focus as soon as it is added, before it shows, and keeps it to the end of its close: what it asks for is what the
 * status bar shows all that time, so light icons flashed white on the light page before and after it. Read from the window
 * manager, which decides the icons (the app's own WindowInsetsController.getSystemBarsAppearance() reported the sheet's
 * window as dark-icon too, while the window manager had it light): the appearance of the status bar's regions, never pixels.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // the appearance regions, Android 11+
public final class SettingsSheetBarsFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings;

    @After public void close() {
        if (settings != null) settings.close();
    }

    @Test
    public void aSheetKeepsTheSettingsStatusBarIcons() {
        ganimede.night(false);
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        SettingsPress.awaitReady(withId(R.id.personalize_more));
        assertEquals("fixture: Settings in the day theme, alone", "dark", statusBarIcons());
        SettingsPress.openMore(); // Customize's options for the part: a bottom sheet over Settings
        assertEquals("status-bar icons with a sheet open over the light Settings page (light: white on the light page)", "dark",
                statusBarIcons());
    }

    /** The icons the status bar draws now: dark where the window manager's regions ask for APPEARANCE_LIGHT_STATUS_BARS. */
    private static String statusBarIcons() {
        String policy = Shell.run("dumpsys window displays");
        int at = policy.indexOf("mLastStatusBarAppearanceRegions=");
        int end = policy.indexOf("mLastLetterboxDetails", at);
        String regions = at < 0 ? "" : policy.substring(at, end < 0 ? Math.min(policy.length(), at + 400) : end);
        if (!regions.contains("AppearanceRegion{")) throw new AssertionError("no status-bar appearance in dumpsys window displays: " + regions);
        return regions.contains("LIGHT_STATUS_BARS") ? "dark" : "light";
    }
}
