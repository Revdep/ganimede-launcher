package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.UiPalette;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Issue 109: the hint under the Settings preview lies on the veil over the wallpaper: 4.5:1 on the worst wallpaper, by day and by night. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class SettingsVeilFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    private void hintReadsOnTheVeil(boolean night) {
        ganimede.night(night);
        try (ActivityScenario<Activity> s = ActivityScenario.launch(new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity"))) {
            onView(withId(R.id.settings_hint)).check((view, missing) -> {
                if (missing != null) throw missing;
                assertEquals("the theme asked for", night, view.getResources().getConfiguration().isNightModeActive());
                UiPalette palette = UiPalette.of(night);
                double contrast = Colors.contrast(Colors.over(((TextView) view).getCurrentTextColor(), palette.scrimWorst), palette.scrimWorst);
                assertTrue((night ? "night" : "day") + ": the hint reads " + contrast + ":1 on the worst veil", contrast >= 4.5);
            });
        }
    }

    @Test public void hintReadsOnTheWorstVeilByNight() { hintReadsOnTheVeil(true); }

    @Test public void hintReadsOnTheWorstVeilByDay() { hintReadsOnTheVeil(false); }
}
