package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * Issues 168 and 172: what Customize's preview draws is what the Home draws, same order, same places (as a fraction of
 * the screen's height), with the same settings. Ids: home_media_row (MediaRows.media), preview_media (the row in the
 * preview). The button's place from the old fab_left / fab_y is one rule for both (ButtonPlace.place): ButtonPlaceTest
 * (buttonWhereTheHomeHasIt moved there by rule 27, CI 48371486000).
 */
@RunWith(AndroidJUnit4.class)
public final class PreviewParityFlow {
    /** 1.5 % of the screen's height (the miniature rounds its dp). */
    private static final float TOLERANCE = 0.015f;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home, settings;
    private CalendarKit calendar;
    private MediaKit media;
    private MediaSession session;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (calendar != null) calendar.close();
        if (media != null) media.close();
        if (session != null) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(session::release);
            Notifications.listenerOff();
        }
    }

    /**
     * Three events and a playing session, in the start arrangement (issue 184, spec 10): on the Home the weather line and
     * the events side by side, then the media row, then the apps; the preview draws the same blocks at the same fractions
     * of its own frame.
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
        assertTrue("the Home has the clock, the weather line and the events side by side, the media, the apps from the top: "
                + clockTop + " " + w + " " + e + " " + m + " " + a, clockTop < w && clockTop < e && w < m && e < m && m < a);
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;

        settings = SettingsPress.openCustomize();
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        View pm = WidgetPanelKit.capture(R.id.preview_media), pe = WidgetPanelKit.capture(R.id.preview_event);
        View pa = WidgetPanelKit.capture(R.id.settings_preview_favourite_rows);
        CalendarKit.awaitRead(pe);
        MediaKit.awaitPreviewRow(pm);
        float[] shown = {PreviewFrame.inPreview(preview, pm)[1], PreviewFrame.inPreview(preview, pe)[1], PreviewFrame.inPreview(preview, pa)[1]};
        assertTrue("the preview has events, media, apps in the Home's order", shown[1] < shown[0] && shown[0] < shown[2]);
        assertEquals("clock top, as a fraction of the screen", clockTop, PreviewFrame.inPreview(preview, WidgetPanelKit.capture(R.id.preview_clock_mark))[1], TOLERANCE);
        assertEquals("media row top, as a fraction of the screen", m, shown[0], TOLERANCE);
        assertEquals("events top, as a fraction of the screen", e, shown[1], TOLERANCE);
        assertEquals("apps top, as a fraction of the screen", a, shown[2], TOLERANCE);
    }

    /**
     * Issue 258: with the Home already showing two events, Settings' preview draws them from its first frame: never the faint
     * "Next event" box first while its own calendar read runs (about 230 ms, seen at the opening of Settings).
     */
    @Test public void theEventsAreThereFromTheFirstFrame() throws Exception {
        CalendarKit.grantRead();
        calendar = new CalendarKit();
        calendar.events(2);
        ganimede.seed().putBoolean("event_preview", true).commit();
        home = WidgetPanelKit.launchHome();
        View events = WidgetPanelKit.capture(R.id.home_event_list);
        CalendarKit.awaitRead(events);
        int rows = WidgetPanelKit.descendantsWithId(events, R.id.home_event_row).size();
        assertEquals("fixture: the Home shows both events", 2, rows);

        List<Drawn<String>> opened = new ArrayList<>();
        ganimede.openSettings(a -> {
            View decor = a.getWindow().getDecorView();
            opened.add(new Drawn<>(decor, () -> eventsIn(decor)));
        });
        try (Drawn<String> drawn = opened.get(0)) {
            CalendarKit.awaitRead(WidgetPanelKit.capture(R.id.preview_event));
            assertEquals("Settings' first frame with the preview: its events part, as on the Home", "shown, " + rows + " rows",
                    drawn.first("the preview's events part", f -> !f.isEmpty()));
        }
    }

    /** What a window draws for the preview's events part: "shown, n rows" or "hidden" (the placeholder instead), "" with no preview. */
    private static String eventsIn(View window) {
        View part = window.findViewById(R.id.preview_event);
        if (part == null || !part.isAttachedToWindow()) return "";
        return part.getVisibility() == View.VISIBLE
                ? "shown, " + WidgetPanelKit.descendantsWithId(part, R.id.home_event_row).size() + " rows" : "hidden";
    }

    /**
     * Issue 234: with a session that can seek (a real MediaSession of this process, invented track), the preview draws the
     * four keys (issue 252) where the Home has them, as fractions of the player row; on the Home they take taps, in the preview
     * none has a click listener or is clickable. A real click() cannot reach them: the miniature is drawn scaled
     * (SettingsZoom), so Espresso sees under 90 % of each view on screen (CI 47726513306).
     */
    @Test public void seekKeysWhereTheHomeHasThemWithoutTaps() {
        ganimede.seed().commit();
        Notifications.listenerOn();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            session = new MediaSession(InstrumentationRegistry.getInstrumentation().getTargetContext(), "preview-taps-e2e");
            session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, "Brano e2e")
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, 100_000).build());
            session.setPlaybackState(new PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SEEK_TO)
                    .setState(PlaybackState.STATE_PAUSED, 30_000, 1f).build());
            session.setActive(true);
        });
        home = WidgetPanelKit.launchHome();
        View row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        onView(withId(R.id.media_seek_back)).check(matches(isDisplayed()));
        onView(withId(R.id.media_seek_forward)).check(matches(isDisplayed()));
        float[][] onHome = new float[MediaKit.CONTROLS.length][];
        for (int i = 0; i < onHome.length; i++) {
            View control = row.findViewById(MediaKit.CONTROLS[i]);
            assertTrue(MediaKit.CONTROL_NAMES[i] + " takes taps on the Home", control.hasOnClickListeners());
            onHome[i] = inRow(row, control);
        }
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;

        settings = SettingsPress.openCustomize();
        View preview = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(preview);
        for (int i = 0; i < onHome.length; i++) {
            View control = preview.findViewById(MediaKit.CONTROLS[i]);
            assertTrue(MediaKit.CONTROL_NAMES[i] + " is shown in the preview", control != null && control.isShown());
            assertTrue(MediaKit.CONTROL_NAMES[i] + " takes no taps in the preview", !control.hasOnClickListeners() && !control.isClickable());
            float[] shown = inRow(preview, control);
            String[] edge = {"left", "right", "top", "bottom"};
            for (int e = 0; e < edge.length; e++)
                assertEquals(MediaKit.CONTROL_NAMES[i] + " " + edge[e] + ", as a fraction of the row (Home vs preview)",
                        onHome[i][e], shown[e], 0.01f);
        }
    }

    /** {left, right, top, bottom} of a control as fractions of its row's width and height, scale of the miniature included. */
    private static float[] inRow(View row, View control) {
        android.graphics.Rect r = PreviewFrame.bounds(row), c = PreviewFrame.bounds(control);
        return new float[]{(c.left - r.left) / (float) r.width(), (c.right - r.left) / (float) r.width(),
                (c.top - r.top) / (float) r.height(), (c.bottom - r.top) / (float) r.height()};
    }

    /**
     * Issue 184, spec 7 and 8 (replacing the decision of 2026-12-02): empty parts keep their boxes on the Home and in the
     * preview alike, so the favourites (with a folder), the clock and the date sit at the same places in both; the preview
     * shows the empty events and player as faint boxes, with no separate box for the music apps.
     */
    @Test public void favouritesClockAndDateSitWhereTheHomeHasThem() {
        emptyHomeParity(true, java.util.Set.of());
    }

    /** Chosen music apps without headphones, the player off: the part keeps its box all the same. */
    @Test public void disconnectedMusicAppsDoNotChangeHomeParity() {
        emptyHomeParity(false, java.util.Set.of("com.google.android.deskclock/com.android.deskclock.DeskClock"));
    }

    private void emptyHomeParity(boolean player, java.util.Set<String> musicApps) {
        String calendar = "com.google.android.calendar/com.android.calendar.AllInOneActivity",
                clock = "com.google.android.deskclock/com.android.deskclock.DeskClock",
                contacts = "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";
        Notifications.listenerOff();
        ganimede.seed().putString("fav", calendar + "\n" + clock + "\nf:alpha")
                .putString("folder:alpha", FolderLookFlow.folder("Folder Alpha", "\"" + contacts + "\""))
                .putBoolean("event_preview", true).putBoolean("media_player", player)
                .putBoolean("music_on_headset", true).putStringSet("music_apps", musicApps).commit();
        home = WidgetPanelKit.launchHome();
        int[] onHome = FavouriteBounds.home(WidgetPanelKit.capture(R.id.home_favourites), 3);
        View homeClock = WidgetPanelKit.capture(R.id.home_clock);
        View homeLine = (View) WidgetPanelKit.capture(R.id.home_weather).getParent();
        float[] clockAt = PreviewFrame.onHome(homeClock), lineAt = PreviewFrame.onHome(homeLine);
        float lineBottom = lineAt[1] + WidgetPanelKit.bounds(homeLine).height() / (float) homeLine.getRootView().getHeight();
        onView(withId(R.id.home_media_row)).check((row, missing) -> {
            if (missing != null) throw missing;
            assertEquals("fixture: no playback, reserved player slot", View.INVISIBLE, row.getVisibility());
        });
        onView(withId(R.id.home_event_list)).check((events, missing) -> {
            if (missing != null) throw missing;
            assertEquals("fixture: no events", View.GONE, events.getVisibility());
        });
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;

        settings = SettingsPress.openCustomize();
        View preview = WidgetPanelKit.capture(R.id.settings_preview), rows = WidgetPanelKit.capture(R.id.settings_preview_favourite_rows);
        int[] favourites = FavouriteBounds.preview(preview, WidgetPanelKit.capture(R.id.settings_preview_favourites), rows, 3);
        assertEquals("favourites top in thousandths of the frame", onHome[1], favourites[1], TOLERANCE * 1000);
        assertEquals("favourites bottom, including the folder row", onHome[3], favourites[3], TOLERANCE * 1000);
        float[] clockShown = PreviewFrame.inPreview(preview, WidgetPanelKit.capture(R.id.preview_clock_mark));
        assertEquals("clock left", clockAt[0], clockShown[0], TOLERANCE);
        assertEquals("clock top", clockAt[1], clockShown[1], TOLERANCE);
        assertEquals("clock bottom", 2 * clockAt[3] - clockAt[1], 2 * clockShown[3] - clockShown[1], TOLERANCE);
        View line = WidgetPanelKit.capture(R.id.preview_line);
        float[] lineShown = PreviewFrame.inPreview(preview, line);
        assertEquals("date line left", lineAt[0], lineShown[0], TOLERANCE);
        assertEquals("date line top", lineAt[1], lineShown[1], TOLERANCE);
        assertEquals("date line bottom", lineBottom,
                lineShown[1] + PreviewFrame.bounds(line).height() / PreviewFrame.frame(preview)[3], TOLERANCE);
        PlaceholderKit.shown(R.id.preview_media_mark);
        PlaceholderKit.hidden(R.id.preview_music_mark);
        PlaceholderKit.shown(R.id.preview_event_mark);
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
