package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Issues 189/217: the real Customize switch changes the footprint and persists the Home's places. */
@RunWith(AndroidJUnit4.class)
public final class MediaRedesignFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings, home;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
    }

    @Test public void musicSwitchReservesOneRowAndPushesAndPullsFavourites() {
        Notifications.listenerOff();
        SharedPreferences.Editor seed = ganimede.seed().putString("clock_style", "overlap")
                .putBoolean("event_preview", false).putBoolean("alpha_home", false)
                .putBoolean("music_on_headset", false).putStringSet("music_apps", java.util.Set.of());
        PlaceholderKit.place(seed, "clock", 32, 180);
        PlaceholderKit.place(seed, "line", 32, 312);
        PlaceholderKit.place(seed, "media", 8, 352);
        PlaceholderKit.place(seed, "apps", 60, 420).commit();
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_media)).perform(scrollTo(), click());
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        View mark = PlaceholderKit.shown(R.id.preview_media_mark);
        Rect player = PreviewFrame.bounds(mark);
        Rect clock = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.preview_clock_mark));
        Rect apps = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.settings_preview_favourite_rows));
        float dp = FavouriteBounds.density(preview) * PreviewFrame.miniatureScale(preview);
        assertEquals("off: one row, no reserve", 56 * dp, player.height(), 2f);
        switchMusic();
        awaitHeight(mark, 112 * dp);
        Rect larger = PreviewFrame.bounds(mark);
        assertEquals("player keeps its top", player.top, larger.top);
        assertEquals("on: another 56 dp", 56 * dp, larger.height() - player.height(), 2f);
        assertEquals("clock above stays put", clock, PreviewFrame.bounds(WidgetPanelKit.capture(R.id.preview_clock_mark)));
        assertEquals("favourites pushed down", 56 * dp,
                PreviewFrame.bounds(WidgetPanelKit.capture(R.id.settings_preview_favourite_rows)).top - apps.top, 2f);
        assertEquals(476, ganimede.prefs().getInt("m_apps_y", -1));
        switchMusic();
        awaitHeight(mark, 56 * dp);
        assertEquals("off pulls the favourites back", apps,
                PreviewFrame.bounds(WidgetPanelKit.capture(R.id.settings_preview_favourite_rows)));
        assertEquals(420, ganimede.prefs().getInt("m_apps_y", -1));
        WidgetPanelKit.destroyForRelaunch(settings);
        settings = null;
        home = WidgetPanelKit.launchHome();
        onView(withId(R.id.home_media_row)).check((row, missing) -> {
            if (missing != null) throw missing;
            View piece = (View) row.getParent();
            assertEquals("Home also reserves one row", 56 * FavouriteBounds.density(piece), piece.getHeight(), 1f);
        });
    }

    private static void switchMusic() {
        SettingsPress.openMore();
        onView(withId(R.id.settings_music_apps_enabled)).perform(scrollTo(), click());
        SettingsPress.closeMore();
    }

    private static void awaitHeight(View mark, float height) {
        ViewConditionIdlingResource.await("music piece has its new height", mark,
                v -> Math.abs(PreviewFrame.bounds(v).height() - height) <= 2 && !v.getRootView().isLayoutRequested());
    }

    @Test public void weatherPillHasItsApprovedItalianName() {
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_line)).perform(scrollTo()).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("Meteo", ((TextView) view).getText().toString());
        });
    }

    @Test public void musicSwitchExistsOnlyInCustomize() {
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_media)).perform(scrollTo(), click());
        SettingsPress.openMore();
        onView(withId(R.id.settings_music_apps_enabled)).check((view, missing) -> { if (missing != null) throw missing; });
        SettingsPress.closeMore();
        pressBack();
        onView(withId(R.id.settings_calendar)).perform(scrollTo(), click());
        onView(withId(R.id.settings_music_apps_enabled)).check(doesNotExist());
    }
}
