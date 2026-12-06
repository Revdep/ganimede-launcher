package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;

/**
 * Issue 196: SEED194 plus the user's button, without the private image. Each test seeds its own clean process. The place stays
 * the old fab_left / fab_y on purpose: it is what the user's phone holds, drawn as it is seen today (issue 229, spec point 1).
 */
final class ButtonEditorKit {
    static void seed(GanimedeRule app) {
        app.seed().putInt("icon_size", 32).putInt("fav_gap", 0).putBoolean("hide_labels", true)
                .putString("font", "sans-serif-condensed").putString("clock_style", "dayofweek").putInt("alpha_size", 12)
                .putBoolean("event_preview", true).putBoolean("show_weather", true).putBoolean("media_player", true)
                .putInt("list_clock_size", 160).putInt("clock_offset", 200).putInt("list_clock_y", -40)
                .putInt("line_offset", 240).putInt("list_line_y", -300).putString("last_moved", "list_line_y")
                .putInt("home_bottom", 64).putBoolean("line_positions_migrated", true)
                .putBoolean("fab", true).putBoolean("fab_left", false).putFloat("fab_y", .9f)
                .putString("fab_tap", "popup").putString("fab_icon", "colour").commit();
    }

    static void open(GanimedeRule app) throws InterruptedException {
        app.openSettings();
        onView(withId(R.id.settings_button)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.settings_button_toggle));
    }

    static void more() {
        onView(withId(R.id.button_more)).perform(scrollTo(), click());
        SettingsPress.awaitReady(withId(R.id.menu_sheet));
    }

    private ButtonEditorKit() {}
}
