package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.services.storage.TestStorage;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;

import java.io.OutputStream;

/** Real media, measured bounds and screenshots: Home and Customize share the favourites' columns. */
public final class MediaColumnsFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home, settings;
    private MediaSession session;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (session != null) session.release();
    }

    @Test public void artworkAndNamesFollowFavouritesOnHomeAndPreview() throws Exception {
        columns(8, 15, "columns");
    }

    @Test public void enlargedTextAndPieceRightOfFavouritesKeepTheirColumns() throws Exception {
        ganimede.density(300);
        columns(80, 24, "large-text");
    }

    private void columns(int x, int size, String evidence) throws Exception {
        android.content.SharedPreferences.Editor seed = ganimede.seed()
                .putBoolean("music_on_headset", false).putBoolean("event_preview", false)
                .putInt("media_size", size).putString("clock_style", "overlap");
        PlaceholderKit.place(seed, "clock", 16, 16);
        PlaceholderKit.place(seed, "line", 176, 16);
        PlaceholderKit.place(seed, "media", x, 380);
        PlaceholderKit.place(seed, "apps", 60, 500).commit();
        Notifications.listenerOn();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            session = new MediaSession(InstrumentationRegistry.getInstrumentation().getTargetContext(), "column-regression");
            Bitmap cover = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
            cover.eraseColor(0xff3d6c96);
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
        FavouriteBounds.home(WidgetPanelKit.capture(R.id.home_favourites), 3);
        onView(withId(R.id.home_favourites)).check((view, missing) -> {
            if (missing != null) throw missing;
            View first = ((ViewGroup) view).getChildAt(0);
            View icon = first.findViewById(R.id.entry_icon);
            TextView name = first.findViewById(R.id.entry_label);
            assertEquals("artwork shares the real favourites' icon column", WidgetPanelKit.bounds(icon).left,
                    WidgetPanelKit.bounds(player.findViewById(R.id.media_artwork)).left, 1);
            assertEquals("title shares the real favourites' name column", WidgetPanelKit.bounds(name).left + name.getPaddingStart(),
                    WidgetPanelKit.bounds(player.findViewById(R.id.media_title)).left, 1);
        });
        assertLines(R.id.home_media_row);
        float[] art = PreviewFrame.onHome(player.findViewById(R.id.media_artwork));
        float[] title = PreviewFrame.onHome(player.findViewById(R.id.media_title));
        screenshot(evidence + "-home.png");
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;
        settings = SettingsPress.openCustomize();
        View previewPlayer = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(previewPlayer);
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        assertEquals("preview's artwork has Home's column", art[0],
                PreviewFrame.inPreview(preview, previewPlayer.findViewById(R.id.media_artwork))[0], .005f);
        assertEquals("preview's title has Home's column", title[0],
                PreviewFrame.inPreview(preview, previewPlayer.findViewById(R.id.media_title))[0], .005f);
        assertLines(R.id.preview_media);
        screenshot(evidence + "-preview.png");
    }

    private static void assertLines(int rowId) {
        onView(withId(rowId)).check((row, missing) -> {
            if (missing != null) throw missing;
            Rect title = PreviewFrame.bounds(row.findViewById(R.id.media_title));
            Rect artist = PreviewFrame.bounds(row.findViewById(R.id.media_artist));
            assertTrue("measured title and artist never overlap", title.bottom <= artist.top);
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
