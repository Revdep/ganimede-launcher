package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;

import androidx.test.platform.app.InstrumentationRegistry;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Issue 196: SEED194 plus the user's button. Each test seeds its own clean process. The place stays the old fab_left / fab_y on
 * purpose: it is what the user's phone holds, drawn as it is seen today (issue 229, spec point 1). The icon is the user's own
 * image (issue 245, the user's answer of 9/12), here a test picture saved where the app keeps it: no personal data.
 */
final class ButtonEditorKit {
    static void seed(GanimedeRule app) {
        ownImage();
        app.seed().putInt("icon_size", 32).putInt("fav_gap", 0).putBoolean("hide_labels", true)
                .putString("font", "sans-serif-condensed").putString("clock_style", "dayofweek").putInt("alpha_size", 12)
                .putBoolean("event_preview", true).putBoolean("show_weather", true).putBoolean("media_player", true)
                .putInt("list_clock_size", 160).putInt("clock_offset", 200).putInt("list_clock_y", -40)
                .putInt("line_offset", 240).putInt("list_line_y", -300).putString("last_moved", "list_line_y")
                .putInt("home_bottom", 64).putBoolean("line_positions_migrated", true)
                .putBoolean("fab", true).putBoolean("fab_left", false).putFloat("fab_y", .9f)
                .putString("fab_tap", "popup").putString("fab_icon", "custom").commit();
    }

    /** A plain 192 px square, the size ButtonIcon.save keeps, in the app's private file (GanimedeRule deletes it after the test). */
    private static void ownImage() {
        File file = new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getFilesDir(), ButtonIcon.CUSTOM_FILE);
        Bitmap image = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
        image.eraseColor(0xFF18C89A);
        try (OutputStream out = new FileOutputStream(file)) {
            assertTrue("the test picture was not written", image.compress(Bitmap.CompressFormat.PNG, 100, out));
        } catch (IOException e) {
            throw new AssertionError("the test picture was not written", e);
        }
    }

    static void open(GanimedeRule app) throws InterruptedException {
        app.openSettings();
        onView(withId(R.id.settings_button)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_button_toggle));
    }

    /** Issue 248: the options button is pinned under the hint, in view without a scroll (scrollTo is for a ScrollView's rows). */
    static void more() {
        onView(withId(R.id.button_more)).perform(click());
        SettingsPress.awaitReady(withId(R.id.menu_sheet));
    }

    private ButtonEditorKit() {}
}
