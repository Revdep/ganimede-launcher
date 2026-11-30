package org.ganimede.launcher;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Issue 099: settings the removed Classic home left behind start the List home, without a crash, and are dropped. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class LegacyModeFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void savedClassicModeStartsTheListHomeAndIsDropped() throws Exception {
        ganimede.seed().putString("mode", "classic").putString("grid", "{\"0\":\"a/b\"}").putString("dock", "a/b").putString("blocks", "[]")
                .putInt("grid_cols", 5).putBoolean("drawer", true).putInt("classic_pad_l", 8).commit();
        ganimede.launchHome();
        Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
        // the alphabet is a List-home part: the Classic home hid it
        assertTrue("the List home is not shown (no alphabet)", Windows.onMain(() -> {
            View w = Windows.activityWindow();
            return w != null && !Windows.all(w, v -> "Alfabeto: tocca e scorri per saltare alle app".contentEquals(String.valueOf(v.getContentDescription()))
                    && Windows.visibleToUser(v)).isEmpty();
        }));
        for (String k : new String[]{"mode", "grid", "dock", "blocks", "grid_cols", "drawer", "classic_pad_l"})
            assertFalse(k + " was kept", ganimede.prefs().contains(k));
    }
}
