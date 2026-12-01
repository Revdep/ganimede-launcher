package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.ganimede.launcher.core.Colors;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 158: an opaque old-style icon with two tones (the fixture's "Fixture due toni") recoloured in the theme colour keeps its
 * drawing, in the light theme as in the dark one: the lightest and the darkest tone of the icon, as the folder draws it, keep 3:1.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class LightThemeIconFlow {
    private static final String TWO_TONE = "org.ganimede.fixture/org.ganimede.fixture.TwoTone";
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home;

    @After public void closeHome() {
        if (home != null) home.close();
    }

    private static ImageView icon(View entry) {
        if (entry instanceof ImageView i) return i;
        if (entry instanceof ViewGroup g)
            for (int i = 0; i < g.getChildCount(); i++) {
                ImageView found = icon(g.getChildAt(i));
                if (found != null) return found;
            }
        return null;
    }

    /** The bitmap the folder's icon shows: the contrast of its lightest and its darkest opaque pixel. */
    private double toneContrast(boolean night) {
        ganimede.night(night);
        assertTrue(ganimede.seed().putString("fav", "f:two").putString("text_color", night ? "light" : "dark")
                .putString("icon_glyph", "line").putString("icon_container", "none").putString("icon_color", "accent")
                .putBoolean("icon_category", false)
                .putString("folder:two", "{\"name\":\"Due\",\"where\":\"fav\",\"apps\":[\"" + TWO_TONE + "\"]}").commit());
        home = WidgetPanelKit.launchHome();
        onView(allOf(withId(R.id.folder_row), isDescendantOfA(withId(R.id.home_screen)))).perform(click());
        View popup = WidgetPanelKit.capture(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder open with its icon drawn", popup, v -> {
            ImageView i = icon(v.findViewById(R.id.folder_entry));
            return v.hasWindowFocus() && v.getScaleX() == 1 && i != null && i.getWidth() > 0 && i.getDrawable() instanceof BitmapDrawable;
        });
        double[] best = new double[1];
        onView(withId(R.id.folder_entry)).check((entry, missing) -> {
            if (missing != null) throw missing;
            ImageView i = icon(entry);
            Bitmap b = ((BitmapDrawable) i.getDrawable()).getBitmap();
            int lightest = 0, darkest = 0, opaque = 0;
            float high = -1, low = 2;
            for (int y = 0; y < b.getHeight(); y++)
                for (int x = 0; x < b.getWidth(); x++) {
                    int p = b.getPixel(x, y);
                    if ((p >>> 24) < 0xF0) continue;
                    opaque++;
                    float l = Colors.luminance(p);
                    if (l > high) { high = l; lightest = p; }
                    if (l < low) { low = l; darkest = p; }
                }
            assertTrue("the icon draws opaque pixels", opaque > 20);
            best[0] = Colors.contrast(lightest | 0xFF000000, darkest | 0xFF000000);
        });
        return best[0];
    }

    @Test public void twoTonesStayApartInTheLightTheme() {
        double c = toneContrast(false);
        assertTrue("light theme: the icon's two tones are " + c + ":1", c >= 3);
    }

    /** Green today: the case that works must not break. */
    @Test public void twoTonesStayApartInTheDarkTheme() {
        double c = toneContrast(true);
        assertTrue("dark theme: the icon's two tones are " + c + ":1", c >= 3);
    }
}
