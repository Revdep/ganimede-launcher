package org.ganimede.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 184, the first test (rule 25): the user's own configuration, as their backup has it, on a phone like theirs (the
 * CI's Pixel 9, 1080 px at 2.625 like the user's 1080x2400). Only the non-layout values come from the backup: icons 32,
 * no gap, names hidden, the condensed font, the Weekday clock, letters at 12; the favourites are the fixture's apps, no
 * personal data. Their old layout (a big clock moved right, the line pulled up, the bottom edge) is there too, and must be
 * dropped, not translated (spec 0). The parts start in the start arrangement (spec 187, in place of 184's point 10): the
 * clock and the date and weather line side by side at the top, 16 dp from the edges and 8 dp apart, the events under them,
 * the player, the favourites, about 87 dp free under them, nothing touching. The empty events and player show as faint boxes in the preview (spec 8).
 * Ids: preview_clock_mark, preview_line, preview_event_mark, preview_media_mark, settings_preview_favourites (the preview's
 * parts or their faint boxes); home_screen, home_favourites_panel (the Home).
 */
@RunWith(AndroidJUnit4.class)
public final class MagnetStartFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings;

    @After public void close() {
        if (settings != null) settings.close();
    }

    @Test public void theUsersHomeStartsInTheStartArrangement() throws Exception {
        ganimede.seed().putInt("icon_size", 32).putInt("fav_gap", 0).putBoolean("hide_labels", true)
                .putString("font", "sans-serif-condensed").putString("clock_style", "dayofweek").putInt("alpha_size", 12)
                .putBoolean("event_preview", true).putBoolean("show_weather", true).putBoolean("media_player", true)
                // the old layout, as an old version saved it: none of it may survive
                .putInt("list_clock_size", 160).putInt("clock_offset", 200).putInt("list_clock_y", -40).putInt("line_offset", 240)
                .putInt("list_line_y", -300).putString("last_moved", "list_line_y").putInt("home_bottom", 64)
                .putBoolean("line_positions_migrated", true).commit();
        ganimede.launchHome();
        View panel = WidgetPanelKit.capture(R.id.home_favourites_panel), screen = WidgetPanelKit.capture(R.id.home_screen);
        float dp = FavouriteBounds.density(panel);
        Rect favs = WidgetPanelKit.bounds(panel), area = WidgetPanelKit.bounds(screen);
        assertTrue("about 87 dp free under the favourites for the long-press: " + (area.bottom - favs.bottom) / dp + " dp",
                area.bottom - favs.bottom >= 87 * dp - 1);

        settings = SettingsPress.openCustomize();
        Rect clock = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.preview_clock_mark)),
                line = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.preview_line)),
                events = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.preview_event_mark)),
                player = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.preview_media_mark)),
                apps = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.settings_preview_favourites));
        String all = "clock " + clock + ", line " + line + ", events " + events + ", player " + player + ", favourites " + apps;
        float mini = dp * PreviewFrame.miniatureScale(WidgetPanelKit.capture(R.id.settings_preview));
        Rect home = PreviewFrame.bounds((View) WidgetPanelKit.capture(R.id.magnet_outline).getParent()); // the editing layer, over the Home area
        assertEquals("the clock 16 dp from the start edge: " + all + " in " + home, 16 * mini, clock.left - home.left, 2);
        assertEquals("and from the top: " + all + " in " + home, 16 * mini, clock.top - home.top, 2);
        assertEquals("the clock and the line side by side, tops level: " + all, clock.top, line.top, 1);
        assertTrue("the line after the clock: " + all, line.left >= clock.right);
        assertTrue("the events under both: " + all, events.top >= Math.max(clock.bottom, line.bottom));
        assertTrue("then the player: " + all, player.top >= events.bottom);
        assertTrue("then the favourites: " + all, apps.top >= player.bottom);
        Rect[] parts = {clock, line, events, player, apps};
        for (int i = 0; i < parts.length; i++)
            for (int j = i + 1; j < parts.length; j++)
                assertFalse("no two parts overlap: " + all, Rect.intersects(parts[i], parts[j]));

        SharedPreferences p = ganimede.prefs();
        for (String old : new String[]{"list_clock_size", "clock_offset", "list_clock_y", "line_offset", "list_line_y", "last_moved", "home_bottom", "line_positions_migrated"})
            assertFalse(old + " is dropped, not translated", p.contains(old));
        assertEquals("the clock starts at the prototype's 72 dp", 72, p.getInt("clock_dp", 0));
        assertEquals("the user's icons stay 32", 32, p.getInt("icon_size", 0));
        assertEquals("the user's letters stay 12", 12, p.getInt("alpha_size", 0));
    }
}
