package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.view.View;
import android.view.ViewGroup;
import android.view.MotionEvent;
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
    private MediaKit fallback;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (session != null) session.release();
        if (fallback != null) fallback.close();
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
                .putString("icon_glyph", "original").putString("icon_container", "none");
        // An opaque square fallback makes removing the wrapper's clip observable, even on devices with round adaptive icons.
        if (!art) for (String activity : new String[]{"Open", "Mono", "TwoTone"})
            seed.putString("icon:" + Notifications.FIXTURE + "/" + Notifications.FIXTURE + "." + activity,
                    Notifications.FIXTURE + "|two_tone_icon");
        PlaceholderKit.place(seed, "clock", 16, 16);
        PlaceholderKit.place(seed, "line", 176, 16);
        PlaceholderKit.place(seed, "media", 4, 192);
        PlaceholderKit.place(seed, "apps", 60, 192 + 2 * rowHeight + 8).commit();
        Notifications.listenerOn();
        if (!art) {
            fallback = new MediaKit("Luce");
            Shell.run("am broadcast -n " + Notifications.FIXTURE + "/.Media --es title Luce --es artist Orbite");
        } else InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            session = new MediaSession(InstrumentationRegistry.getInstrumentation().getTargetContext(), "player-size-regression");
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
        assertGeometry(R.id.home_media_row, size, rowHeight);
        assertArtworkClip();
        if (size == 12) assertArtworkTouchTarget();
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
        assertArtworkClip();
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
                assertTrue("touch targets remain at least 48 dp", control.getWidth() >= Math.round(48 * dp));
                assertEquals("square control target", control.getWidth(), control.getHeight());
                assertTrue("controls fit inside the piece", control.getRight() <= row.getWidth());
                assertEquals("glyph and ring scale inside the target", (id == R.id.media_play_pause ? 36 : 24) * factor * dp,
                        control.getWidth() - control.getPaddingLeft() - control.getPaddingRight(), 2);
            }
        });
    }

    private static void assertArtworkClip() {
        onView(withId(R.id.media_artwork)).check((view, missing) -> {
            if (missing != null) throw missing;
            Bitmap rendered = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            try {
                ((ViewGroup) view).getChildAt(0).draw(new Canvas(rendered));
                assertEquals("the source is square and opaque before the wrapper clips it", 255, Color.alpha(rendered.getPixel(0, 0)));
                rendered.eraseColor(Color.TRANSPARENT);
                view.draw(new Canvas(rendered));
                assertEquals("cover and fallback keep a transparent squircle corner", 0, Color.alpha(rendered.getPixel(0, 0)));
                assertEquals("the artwork centre remains opaque", 255,
                        Color.alpha(rendered.getPixel(view.getWidth() / 2, view.getHeight() / 2)));
            } finally { rendered.recycle(); }
        });
    }

    private static void assertArtworkTouchTarget() {
        boolean[] received = new boolean[2];
        float[] point = new float[2];
        View artwork = WidgetPanelKit.capture(R.id.media_artwork);
        onView(withId(R.id.media_artwork)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the 38.4 dp artwork wrapper can receive its extended touch target", view.isClickable());
            assertTrue("artwork announces the track", view.getContentDescription().length() > 0);
            int[] at = new int[2];
            view.getLocationOnScreen(at);
            float outside = 4 * view.getResources().getDisplayMetrics().density;
            point[0] = at[0] - outside;
            point[1] = at[1] - outside;
            view.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) received[0] = true;
                if (event.getActionMasked() == MotionEvent.ACTION_UP) received[1] = true;
                return false; // observe the real open listener, without consuming its tap
            });
        });
        try {
            onView(withId(R.id.home_screen)).perform(WidgetPanelKit.clickAt(point[0], point[1]));
            assertTrue("Home's touch delegate routes DOWN and UP 4 dp outside the artwork", received[0] && received[1]);
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> artwork.setOnTouchListener(null));
        }
    }

    private static void screenshot(String name) throws Exception {
        android.app.Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Bitmap screen = instrumentation.getUiAutomation().takeScreenshot();
        try (OutputStream out = new TestStorage(instrumentation.getTargetContext().getContentResolver()).openOutputFile(name)) {
            assertTrue("evidence saved", screen.compress(Bitmap.CompressFormat.PNG, 100, out));
        } finally { screen.recycle(); }
    }
}
