package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issues 168 and 172: what Customize's preview draws is what the Home draws, same order, same places (as a fraction of
 * the screen's height), with the same settings. Ids: home_media_row (MediaRows.media), preview_media (the row in the
 * preview), settings_preview_button (the button in the preview), ganimede_button (the Home's).
 */
@RunWith(AndroidJUnit4.class)
public final class PreviewParityFlow {
    /** 1.5 % of the screen's height (the miniature rounds its dp). */
    private static final float TOLERANCE = 0.015f;

    /** The real rows' heights in dp: the media row is 6 + a 48 dp button + 6, the music row 4 + a 46 dp icon + 4. */
    private static final int MEDIA_ROW_DP = 60, MUSIC_ROW_DP = 54;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home, settings;
    private CalendarKit calendar;
    private MediaKit media;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (calendar != null) calendar.close();
        if (media != null) media.close();
    }

    /**
     * Three events and a playing session: on the Home the weather line, the media row, the events and the apps are
     * read top to bottom; the preview draws the same blocks at the same fractions of its own frame.
     */
    @Test public void mediaAndEventsInTheSameOrderAsHome() {
        CalendarKit.grantRead();
        calendar = new CalendarKit();
        calendar.events(3);
        media = new MediaKit();
        ganimede.seed().putBoolean("event_preview", true).commit();
        home = WidgetPanelKit.launchHome();
        View weather = WidgetPanelKit.capture(R.id.home_weather), row = WidgetPanelKit.capture(R.id.home_media_row);
        View events = WidgetPanelKit.capture(R.id.home_event_list), apps = WidgetPanelKit.capture(R.id.home_favourites_panel);
        CalendarKit.awaitRead(events);
        MediaKit.awaitHomeRow(row);
        float clockTop = PreviewFrame.onHome(WidgetPanelKit.capture(R.id.home_clock))[1];
        float w = PreviewFrame.onHome(weather)[1], m = PreviewFrame.onHome(row)[1], e = PreviewFrame.onHome(events)[1], a = PreviewFrame.onHome(apps)[1];
        assertTrue("the Home stacks weather, media, events, apps from the top: " + w + " " + m + " " + e + " " + a, w < m && m < e && e < a);
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;

        settings = SettingsPress.openCustomize();
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        View pm = WidgetPanelKit.capture(R.id.preview_media), pe = WidgetPanelKit.capture(R.id.preview_event);
        View pa = WidgetPanelKit.capture(R.id.settings_preview_favourite_rows);
        CalendarKit.awaitRead(pe);
        MediaKit.awaitPreviewRow(pm);
        float[] shown = {PreviewFrame.inPreview(preview, pm)[1], PreviewFrame.inPreview(preview, pe)[1], PreviewFrame.inPreview(preview, pa)[1]};
        assertTrue("the preview stacks media, events, apps in the Home's order", shown[0] < shown[1] && shown[1] < shown[2]);
        assertEquals("clock top, as a fraction of the screen", clockTop, PreviewFrame.inPreview(preview, WidgetPanelKit.capture(R.id.preview_clock_mark))[1], TOLERANCE);
        assertEquals("media row top, as a fraction of the screen", m, shown[0], TOLERANCE);
        assertEquals("events top, as a fraction of the screen", e, shown[1], TOLERANCE);
        assertEquals("apps top, as a fraction of the screen", a, shown[2], TOLERANCE);
    }

    /** Issue 168 D / 172: the button is drawn where the Home has it, from fab_left and fab_y. */
    @Test public void buttonWhereTheHomeHasIt() {
        ganimede.seed().putBoolean("fab", true).putBoolean("fab_left", true).putFloat("fab_y", 0.5f).commit();
        home = WidgetPanelKit.launchHome();
        View button = WidgetPanelKit.capture(R.id.ganimede_button);
        float edge = 16 * FavouriteBounds.density(button);
        ViewConditionIdlingResource.await("the home's button anchored on the left", button,
                v -> v.isShown() && Math.abs(v.getX() - edge) < 1 && !v.getRootView().isLayoutRequested());
        float[] onHome = PreviewFrame.onHome(button);
        assertTrue("fixture: the Home's button is in the left half", onHome[2] < 0.5f);
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;

        settings = SettingsPress.openCustomize();
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        View mine = WidgetPanelKit.capture(R.id.settings_preview_button);
        ViewConditionIdlingResource.await("the preview's button is drawn", mine, v -> v.isShown() && v.getWidth() > 0 && !v.getRootView().isLayoutRequested());
        float[] inPreview = PreviewFrame.inPreview(preview, mine);
        assertTrue("the preview's button is in the left half of the miniature: " + inPreview[2], inPreview[2] < 0.5f);
        assertEquals("the preview's button is halfway down", 0.5f, inPreview[3], 0.03f);
        assertEquals("same height as the Home's", onHome[3], inPreview[3], 0.03f);
        assertEquals("same side as the Home's", onHome[2], inPreview[2], 0.03f);
    }

    /**
     * Issue 168 (decision of 2026-12-02): the dashed placeholder of a media player that is on but plays nothing is always
     * drawn and takes the room of the real row (MEDIA_ROW_DP), between the clock and the events: no overlap,
     * and the parts around it sit that much further apart than on the Home, which has nothing there.
     */
    @Test public void noPlaybackPlaceholderTakesTheRoomOfTheRow() {
        View[] shown = placeholderParity(true, java.util.Set.of(), MEDIA_ROW_DP);
        View preview = shown[0], mark = shown[1], clock = shown[2], pe = shown[3];
        android.graphics.Rect m = PreviewFrame.bounds(mark);
        assertTrue("the placeholder is below the clock, not over it", m.top >= PreviewFrame.bounds(clock).bottom - 1);
        assertTrue("the placeholder is above the events, not over them", m.bottom <= PreviewFrame.bounds(pe).top + 1);
        float room = MEDIA_ROW_DP * FavouriteBounds.density(mark) * PreviewFrame.miniatureScale(preview);
        assertTrue("the placeholder is as tall as the media row: " + m.height() + " vs " + room, m.height() >= room - 2);
    }

    /** The same for the music apps' placeholder (apps chosen, no headphones): it takes the room of the music row. */
    @Test public void disconnectedMusicAppsPlaceholderTakesTheRoomOfTheRow() {
        placeholderParity(false, java.util.Set.of("com.google.android.deskclock/com.android.deskclock.DeskClock"), MUSIC_ROW_DP);
    }

    /**
     * No playback on the Home; in the preview a placeholder of {@code expectedDp} sits between the clock and the events, so
     * their distance is that much larger than the Home's (both measured in px of the preview's scale). Returns the preview,
     * the media mark, the clock and the events of the preview.
     */
    private View[] placeholderParity(boolean player, java.util.Set<String> musicApps, int expectedDp) {
        CalendarKit.grantRead();
        calendar = new CalendarKit();
        calendar.events(3);
        Notifications.listenerOff();
        ganimede.seed().putBoolean("media_player", player).putBoolean("music_on_headset", true)
                .putStringSet("music_apps", musicApps).putBoolean("event_preview", true).commit();
        home = WidgetPanelKit.launchHome();
        View events = WidgetPanelKit.capture(R.id.home_event_list);
        CalendarKit.awaitRead(events);
        onView(withId(R.id.home_media_row)).check((row, missing) -> {
            if (missing != null) throw missing;
            assertEquals("fixture: no playback", View.GONE, row.getVisibility());
        });
        float homeDistance = WidgetPanelKit.bounds(events).top - WidgetPanelKit.bounds(WidgetPanelKit.capture(R.id.home_clock)).top;
        float dp = FavouriteBounds.density(events);
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;
        settings = SettingsPress.openCustomize();
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        View pe = WidgetPanelKit.capture(R.id.preview_event), clock = WidgetPanelKit.capture(R.id.preview_clock_mark);
        View mark = WidgetPanelKit.capture(R.id.preview_media_mark);
        CalendarKit.awaitRead(pe);
        if (player) onView(withId(R.id.preview_media_mark)).check(androidx.test.espresso.assertion.ViewAssertions.matches(
                androidx.test.espresso.matcher.ViewMatchers.isDisplayed()));
        float scale = PreviewFrame.miniatureScale(preview);
        float previewDistance = PreviewFrame.bounds(pe).top - PreviewFrame.bounds(clock).top;
        assertEquals("events top minus clock top: the Home's plus the placeholder's room (px)",
                homeDistance * scale + expectedDp * dp * scale, previewDistance, 3 * dp * scale);
        return new View[]{preview, mark, clock, pe};
    }

    /**
     * Moved from e2e 22-preview-parity (its "favourites top/bottom" lines), as the decision of 2026-12-02 changed them: with
     * nothing playing and no event, the media and events placeholders above the favourites make their room in the preview
     * and the Home has none, so the favourites (a folder's row last) sit where the Home has them, that room lower.
     */
    @Test public void favouritesSitWhereTheHomeHasThemBelowThePlaceholders() {
        String calendar = "com.google.android.calendar/com.android.calendar.AllInOneActivity",
                clock = "com.google.android.deskclock/com.android.deskclock.DeskClock",
                contacts = "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";
        Notifications.listenerOff(); // no playback
        ganimede.seed().putString("fav", calendar + "\n" + clock + "\nf:alpha")
                .putString("folder:alpha", FolderLookFlow.folder("Folder Alpha", "\"" + contacts + "\""))
                .putBoolean("event_preview", true).putBoolean("media_player", true).commit(); // no Calendar access: no event
        home = WidgetPanelKit.launchHome();
        int[] onHome = FavouriteBounds.home(WidgetPanelKit.capture(R.id.home_favourites), 3);
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;

        settings = SettingsPress.openCustomize();
        View preview = WidgetPanelKit.capture(R.id.settings_preview), rows = WidgetPanelKit.capture(R.id.settings_preview_favourite_rows);
        int[] favourites = FavouriteBounds.preview(preview, WidgetPanelKit.capture(R.id.settings_preview_favourites), rows, 3);
        int[] media = FavouriteBounds.preview(preview, WidgetPanelKit.capture(R.id.preview_media_mark), rows, 3);
        int[] event = FavouriteBounds.preview(preview, WidgetPanelKit.capture(R.id.preview_event_mark), rows, 3);
        int room = media[3] - media[1] + event[3] - event[1];
        assertTrue("fixture: both placeholders are drawn (" + room + " thousandths)", media[3] > media[1] && event[3] > event[1]);
        String what = " in thousandths of the frame: Home " + onHome[1] + "/" + onHome[3] + ", preview " + favourites[1] + "/"
                + favourites[3] + ", placeholders' room " + room;
        assertEquals("favourites top" + what, onHome[1], favourites[1] - room, TOLERANCE * 1000);
        assertEquals("favourites bottom, the folder row there" + what, onHome[3], favourites[3] - room, TOLERANCE * 1000);
    }

    /** Issue 168: the events' bottom to the favourites panel's top is the same number of dp on the Home and in the preview. */
    @Test public void gapAboveTheFavouritesPanelMatchesHome() {
        float[] onHome = homeSpacingDp(), inPreview = previewSpacingDp();
        assertEquals("events bottom to panel top, dp (Home vs preview)", onHome[0], inPreview[0], 1f);
    }

    /** Issue 168: the panel's top to its first row is the same number of dp on the Home and in the preview. */
    @Test public void panelTopToFirstRowMatchesHome() {
        float[] onHome = homeSpacingDp(), inPreview = previewSpacingDp();
        assertEquals("panel top to first row, dp (Home vs preview)", onHome[1], inPreview[1], 1f);
    }

    /** {events bottom to panel top, panel top to first row}, in dp, on the Home. */
    private float[] homeSpacingDp() {
        CalendarKit.grantRead();
        calendar = new CalendarKit();
        calendar.events(3);
        ganimede.seed().putBoolean("event_preview", true).putBoolean("media_player", false).commit();
        home = WidgetPanelKit.launchHome();
        View events = WidgetPanelKit.capture(R.id.home_event_list), panel = WidgetPanelKit.capture(R.id.home_favourites_panel);
        CalendarKit.awaitRead(events);
        ViewConditionIdlingResource.await("the Home's panel laid out", panel,
                v -> ((android.view.ViewGroup) ((android.view.ViewGroup) v).getChildAt(0)).getChildCount() > 0
                        && ((android.view.ViewGroup) ((android.view.ViewGroup) v).getChildAt(0)).getChildAt(0).isLaidOut()
                        && !v.getRootView().isLayoutRequested());
        View firstRow = ((android.view.ViewGroup) ((android.view.ViewGroup) panel).getChildAt(0)).getChildAt(0);
        float dp = FavouriteBounds.density(panel);
        float[] spacing = {(WidgetPanelKit.bounds(panel).top - WidgetPanelKit.bounds(events).bottom) / dp,
                (WidgetPanelKit.bounds(firstRow).top - WidgetPanelKit.bounds(panel).top) / dp};
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;
        return spacing;
    }

    private float[] previewSpacingDp() {
        settings = SettingsPress.openCustomize();
        View events = WidgetPanelKit.capture(R.id.preview_event), panel = WidgetPanelKit.capture(R.id.settings_preview_favourite_rows);
        CalendarKit.awaitRead(events);
        ViewConditionIdlingResource.await("the preview's panel laid out", panel,
                v -> ((android.view.ViewGroup) v).getChildCount() > 0 && ((android.view.ViewGroup) v).getChildAt(0).isLaidOut()
                        && !v.getRootView().isLayoutRequested());
        View firstRow = ((android.view.ViewGroup) panel).getChildAt(0);
        float dp = FavouriteBounds.density(panel) * PreviewFrame.scaleOnScreen(panel);
        return new float[]{(PreviewFrame.bounds(panel).top - PreviewFrame.bounds(events).bottom) / dp,
                (PreviewFrame.bounds(firstRow).top - PreviewFrame.bounds(panel).top) / dp};
    }

    @Test public void dateAndWeatherLineUsesTheHomesBounds() {
        for (String style : new String[]{"dayofweek", "basic"}) for (boolean weather : new boolean[]{true, false}) {
            ganimede.seed().putString("clock_style", style).putBoolean("show_weather", weather)
                    .putBoolean(org.ganimede.launcher.core.Preferences.CLOCK_PLACED, true)
                    .putBoolean("media_player", false).putInt("line_size", 18).commit();
            home = WidgetPanelKit.launchHome();
            View line = (View) WidgetPanelKit.capture(R.id.home_weather).getParent();
            android.graphics.Rect actual = WidgetPanelKit.bounds(line);
            WidgetPanelKit.destroyForRelaunch(home);
            home = null;
            settings = SettingsPress.openCustomize();
            View previewLine = WidgetPanelKit.capture(R.id.preview_line);
            ViewConditionIdlingResource.await("preview line laid out, including an empty line", previewLine,
                    v -> v.isAttachedToWindow() && !v.getRootView().isLayoutRequested());
            assertEquals("same line width, " + style + ", weather=" + weather, actual.width(), previewLine.getWidth(), 1f);
            assertEquals("same line height, " + style + ", weather=" + weather, actual.height(), previewLine.getHeight(), 1f);
            WidgetPanelKit.destroyForRelaunch(settings);
            settings = null;
        }
    }

}
