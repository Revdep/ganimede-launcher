package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.ImageView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.services.storage.TestStorage;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;

import java.io.OutputStream;

/** Issue 223: real session, scaled bounds and screenshot evidence on Home and Customize. */
public final class MediaGeometryFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home, settings;
    private MediaSession session;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (session != null) session.release();
    }

    @Test public void userAt12SpScalesTheWholeRowFromItsOwnLeftEdge() throws Exception {
        geometry(12, 48, true, "player-12sp");
    }

    @Test public void approvedDefaultKeeps56DpRowAnd48DpArtwork() throws Exception {
        geometry(15, 56, true, "player-default");
    }

    @Test public void userAt24SpScalesTheWholeRowFromItsOwnLeftEdge() throws Exception {
        geometry(24, 90, true, "player-24sp");
    }

    @Test public void fallbackAppIconAlsoUsesTheArtworkSlotWithoutAnIconPlate() throws Exception {
        geometry(15, 56, false, "player-fallback");
    }

    @Test public void sizeButtonsResizeTheViewsAndReflowFavourites() throws Exception {
        geometry(15, 56, true, "player-before-resize");
        onView(withId(R.id.settings_brick_media)).perform(scrollTo(), click());
        int before = ganimede.prefs().getInt("m_apps_y", -1);
        onView(withId(R.id.magnet_size_plus)).perform(click());
        View preview = WidgetPanelKit.capture(R.id.preview_media);
        ViewConditionIdlingResource.await("player resized to 16 sp", preview,
                v -> v.getHeight() == Math.round(60 * v.getResources().getDisplayMetrics().density)
                        && !v.getRootView().isLayoutRequested());
        assertGeometry(R.id.preview_media, 16, 60);
        assertEquals("the second reserved row scales too", before + 8, ganimede.prefs().getInt("m_apps_y", -1));
        assertEquals("player x stays anchored", 4, ganimede.prefs().getInt("m_media_x", -1));
        assertEquals("player y stays anchored", 192, ganimede.prefs().getInt("m_media_y", -1));
        onView(withId(R.id.magnet_size_minus)).perform(click());
        ViewConditionIdlingResource.await("player restored to 15 sp", preview,
                v -> v.getHeight() == Math.round(56 * v.getResources().getDisplayMetrics().density)
                        && !v.getRootView().isLayoutRequested());
        assertGeometry(R.id.preview_media, 15, 56);
        assertEquals("favourites pulled back", before, ganimede.prefs().getInt("m_apps_y", -1));
    }

    private void geometry(int size, int rowHeight, boolean art, String evidence) throws Exception {
        android.content.SharedPreferences.Editor seed = ganimede.seed()
                .putBoolean("music_on_headset", true).putBoolean("event_preview", false)
                .putInt("media_size", size).putString("clock_style", "overlap")
                .putString("icon_container", "none"); // even with unshaped app icons, the cover must be a squircle
        PlaceholderKit.place(seed, "clock", 16, 16);
        PlaceholderKit.place(seed, "line", 176, 16);
        PlaceholderKit.place(seed, "media", 4, 192);
        PlaceholderKit.place(seed, "apps", 60, 192 + 2 * rowHeight + 8).commit();
        Notifications.listenerOn();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            session = new MediaSession(InstrumentationRegistry.getInstrumentation().getTargetContext(), "player-size-regression");
            Bitmap cover = art ? Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888) : null;
            if (cover != null) cover.eraseColor(0xff3d6c96);
            session.setMetadata(new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, "Luce di sera")
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, "Orbite")
                    .putBitmap(MediaMetadata.METADATA_KEY_ART, cover)
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, 100000).build());
            session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY_PAUSE)
                    .setState(PlaybackState.STATE_PLAYING, 38000, 0).build());
            session.setActive(true);
        });
        home = WidgetPanelKit.launchHome();
        View player = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(player);
        assertGeometry(R.id.home_media_row, size, rowHeight);
        float[] artwork = PreviewFrame.onHome(player.findViewById(R.id.media_artwork));
        float[] title = PreviewFrame.onHome(player.findViewById(R.id.media_title));
        screenshot(evidence + "-home.png");
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;
        settings = SettingsPress.openCustomize();
        View previewPlayer = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(previewPlayer);
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        assertEquals("preview artwork matches Home", artwork[0],
                PreviewFrame.inPreview(preview, previewPlayer.findViewById(R.id.media_artwork))[0], .005f);
        assertEquals("preview title matches Home", title[0],
                PreviewFrame.inPreview(preview, previewPlayer.findViewById(R.id.media_title))[0], .005f);
        assertGeometry(R.id.preview_media, size, rowHeight);
        screenshot(evidence + "-preview.png");
    }

    private static void assertGeometry(int rowId, int size, int rowHeight) {
        onView(withId(rowId)).check((row, missing) -> {
            if (missing != null) throw missing;
            float dp = row.getResources().getDisplayMetrics().density, factor = size / 15f;
            View artwork = row.findViewById(R.id.media_artwork);
            TextView title = row.findViewById(R.id.media_title), artist = row.findViewById(R.id.media_artist);
            View words = (View) title.getParent();
            assertEquals("scaled row height", rowHeight * dp, row.getHeight(), 1);
            assertEquals("content x = piece x + standard margin", 4 * dp, artwork.getLeft(), 1);
            assertEquals("scaled artwork width", 48 * factor * dp, artwork.getWidth(), 1);
            assertEquals("square artwork", artwork.getWidth(), artwork.getHeight());
            assertEquals("natural artwork to text gap", 16 * factor * dp, words.getLeft() - artwork.getRight(), 1);
            assertEquals("scaled title", 16 * factor * row.getResources().getDisplayMetrics().scaledDensity, title.getTextSize(), .1f);
            assertEquals("scaled artist", 13 * factor * row.getResources().getDisplayMetrics().scaledDensity, artist.getTextSize(), .1f);
            assertTrue("measured title and artist never overlap", title.getBottom() <= artist.getTop());
            assertEquals("text block centred on artwork", artwork.getTop() + artwork.getHeight() / 2f,
                    words.getTop() + (title.getTop() + artist.getBottom()) / 2f, 1);
            int target = Math.round(Math.max(48, Math.round(48 * factor)) * dp);
            assertEquals("all remaining width belongs to title and artist",
                    Math.max(0, row.getWidth() - 2 * Math.round(4 * dp) - artwork.getWidth()
                            - Math.round(16 * factor * dp) - 3 * target), words.getWidth());
            View previous = row.findViewById(R.id.media_previous), play = row.findViewById(R.id.media_play_pause),
                    next = row.findViewById(R.id.media_next);
            assertEquals("previous touches play", previous.getRight(), play.getLeft());
            assertEquals("play touches next", play.getRight(), next.getLeft());
            assertEquals("controls end at the piece's margin", row.getWidth() - Math.round(4 * dp), next.getRight());
            if (words.getWidth() > 0) assertEquals("text touches controls", words.getRight(), previous.getLeft());
            ImageView image = (ImageView) ((ViewGroup) artwork).getChildAt(0);
            assertTrue("artwork or fallback icon is present", image.getDrawable() != null);
            for (int id : new int[]{R.id.media_previous, R.id.media_play_pause, R.id.media_next}) {
                View control = row.findViewById(id);
                assertEquals("scaled 48 dp control target", target, control.getWidth());
                assertTrue("touch targets remain at least 48 dp", control.getWidth() >= Math.round(48 * dp));
                assertEquals("square control target", control.getWidth(), control.getHeight());
                assertTrue("controls fit inside the piece", control.getRight() <= row.getWidth());
                assertEquals("glyph and ring scale inside the target", (id == R.id.media_play_pause ? 36 : 24) * factor * dp,
                        control.getWidth() - control.getPaddingLeft() - control.getPaddingRight(), 2);
            }
        });
    }

    private static void screenshot(String name) throws Exception {
        android.app.Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Bitmap screen = instrumentation.getUiAutomation().takeScreenshot();
        try (OutputStream out = new TestStorage(instrumentation.getTargetContext().getContentResolver()).openOutputFile(name)) {
            assertTrue("evidence saved", screen.compress(Bitmap.CompressFormat.PNG, 100, out));
        } finally { screen.recycle(); }
    }
}
