package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.services.storage.TestStorage;

import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.Magnets;
import org.ganimede.launcher.core.MediaLayout;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;

import java.io.OutputStream;

/**
 * Issue 223 in the terms of issue 252: the size scales the whole compact player (MediaLayout.group in the room the alphabet
 * leaves, the Home less 2 × (58 + 4) dp), on the Home and in Customize alike, a real session, screenshot evidence. The views
 * are checked against the group the core computes for the frame they are drawn in: ring (media_artwork), keys, title.
 */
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

    @Test public void userAt12SpScalesTheWholeGroup() throws Exception {
        geometry(12, true, "player-12sp");
    }

    @Test public void approvedDefaultIsTheMocksGroup() throws Exception {
        geometry(15, true, "player-default");
    }

    @Test public void userAt24SpFillsTheRoomAndNoMore() throws Exception {
        geometry(24, true, "player-24sp");
    }

    @Test public void fallbackAppIconAlsoTakesTheCoversPlace() throws Exception {
        geometry(15, false, "player-fallback");
    }

    @Test public void sizeButtonsResizeTheViewsAndReflowFavourites() throws Exception {
        geometry(15, true, "player-before-resize");
        onView(withId(R.id.settings_brick_media)).perform(scrollTo(), click());
        int before = ganimede.prefs().getInt("m_apps_y", -1);
        View preview = WidgetPanelKit.capture(R.id.preview_media);
        int rowBefore = preview.getHeight(), boxBefore = boxDp(preview);
        onView(withId(R.id.magnet_size_plus)).perform(click());
        ViewConditionIdlingResource.await("player resized to 16 sp", preview,
                v -> v.getHeight() > rowBefore && !v.getRootView().isLayoutRequested());
        assertGeometry(R.id.preview_media, 16);
        // The growth's exact dp on the title's real line (rule 27, from here): MagnetsTest.testOnePlusOnTheCisHomeGrowsTheBoxByTheTitlesFontLine
        assertEquals("the favourites moved by as much as the box grew", before + boxDp(preview) - boxBefore,
                ganimede.prefs().getInt("m_apps_y", -1));
        assertEquals("player x stays anchored", 4, ganimede.prefs().getInt("m_media_x", -1));
        assertEquals("player y stays anchored", 192, ganimede.prefs().getInt("m_media_y", -1));
        onView(withId(R.id.magnet_size_minus)).perform(click());
        ViewConditionIdlingResource.await("player restored to 15 sp", preview,
                v -> v.getHeight() == rowBefore && !v.getRootView().isLayoutRequested());
        assertGeometry(R.id.preview_media, 15);
        assertEquals("favourites pulled back", before, ganimede.prefs().getInt("m_apps_y", -1));
    }

    /**
     * The user's Home of issue 223: the player at the 4 dp edge at its size, the music apps' row under it, the favourites
     * further down (clear of the player at every size), the alphabet on.
     */
    static android.content.SharedPreferences.Editor usersHome(GanimedeRule ganimede, int size) {
        android.content.SharedPreferences.Editor seed = ganimede.seed()
                .putBoolean("music_on_headset", true).putBoolean("event_preview", false)
                .putInt("media_size", size).putString("clock_style", "overlap")
                .putString("icon_glyph", "original").putString("icon_container", "none");
        PlaceholderKit.place(seed, "clock", 16, 16);
        PlaceholderKit.place(seed, "line", 176, 16);
        PlaceholderKit.place(seed, "media", 4, 192);
        return PlaceholderKit.place(seed, "apps", 60, 400);
    }

    private void geometry(int size, boolean art, String evidence) throws Exception {
        android.content.SharedPreferences.Editor seed = usersHome(ganimede, size);
        if (!art) for (String activity : new String[]{"Open", "Mono", "TwoTone"})
            seed.putString("icon:" + Notifications.FIXTURE + "/" + Notifications.FIXTURE + "." + activity,
                    Notifications.FIXTURE + "|two_tone_icon");
        seed.commit();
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
            session.setPlaybackState(new PlaybackState.Builder()
                    .setActions(PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SEEK_TO).setState(PlaybackState.STATE_PLAYING, 38000, 0).build());
            session.setActive(true);
        });
        home = WidgetPanelKit.launchHome();
        View player = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(player);
        assertGeometry(R.id.home_media_row, size);
        // 252 D7, point 5: the title in bold, then «· author» fainter on the same line
        onView(withId(R.id.media_title)).check((v, missing) -> {
            if (missing != null) throw missing;
            CharSequence text = ((TextView) v).getText();
            String name = art ? "Luce di sera" : "Luce";
            assertEquals("the title, then «· author» on one line", name + " · Orbite", text.toString());
            assertTrue("the text keeps its spans: " + text.getClass(), text instanceof Spanned);
            ForegroundColorSpan[] by = ((Spanned) text).getSpans(name.length() + 3, text.length(), ForegroundColorSpan.class);
            assertTrue("«· Orbite» is fainter than the title: " + java.util.Arrays.toString(by),
                    by.length > 0 && Color.alpha(by[0].getForegroundColor()) < Color.alpha(((TextView) v).getCurrentTextColor()));
        });
        float[] artwork = PreviewFrame.onHome(player.findViewById(R.id.media_artwork));
        float[] title = PreviewFrame.onHome(player.findViewById(R.id.media_title));
        screenshot(evidence + "-home.png");
        WidgetPanelKit.destroyForRelaunch(home);
        home = null;
        settings = SettingsPress.openCustomize();
        View previewPlayer = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(previewPlayer);
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        assertEquals("preview ring matches Home", artwork[0],
                PreviewFrame.inPreview(preview, previewPlayer.findViewById(R.id.media_artwork))[0], .005f);
        assertEquals("preview title matches Home", title[0],
                PreviewFrame.inPreview(preview, previewPlayer.findViewById(R.id.media_title))[0], .005f);
        assertGeometry(R.id.preview_media, size);
        screenshot(evidence + "-preview.png");
    }

    /**
     * The row drawn as the core's group at {@code size} in its frame's room: its height; the ring at its start, square, as
     * wide as the group's ring (48 dp or more: the cover's touch target, issue 223 point 3); the keys (the session can seek:
     * four) square, touching, from the ring and its gap to the row's end; the title above ⏮ at the group's text size.
     */
    private static void assertGeometry(int rowId, int size) {
        onView(withId(rowId)).check((row, missing) -> {
            if (missing != null) throw missing;
            float dp = row.getResources().getDisplayMetrics().density;
            View frame = (View) PlaceholderKit.box(row).getParent();
            int room = (int) (frame.getWidth() / dp) - 2 * (Gestures.ALPHABET_ZONE_DP + Magnets.EDGE);
            MediaLayout.Group g = MediaLayout.group(size, room);
            String at = size + " sp in " + room + " dp: ";
            TextView title = row.findViewById(R.id.media_title);
            Paint.FontMetricsInt font = title.getPaint().getFontMetricsInt(); // 252 D4: the title's line from its font
            assertEquals(at + "the group's height: the title's line over the keys (px)", g.height((font.descent - font.ascent) / dp) * dp,
                    row.getHeight(), dp);
            assertEquals(at + "the group's width (px)", g.width() * dp, row.getWidth(), dp);
            View ring = row.findViewById(R.id.media_artwork);
            assertEquals(at + "the ring at the row's start (px)", 0, MediaKit.left(ring, row), dp);
            assertEquals(at + "the ring's width (px)", g.ring() * dp, ring.getWidth(), dp);
            assertEquals(at + "a round ring: square", ring.getWidth(), ring.getHeight());
            assertTrue(at + "the cover's target is 48 dp or more", ring.getWidth() >= 48 * dp - 1);
            assertTrue(at + "the cover or the app's icon is there", drawn(ring));
            ImageView cover = image(ring); // 252 D7, point 2: round, clipped to the oval of the Ganimede button
            assertTrue(at + "the cover clipped round: provider " + cover.getOutlineProvider() + ", clip " + cover.getClipToOutline(),
                    cover.getOutlineProvider() == Ui.OVAL && cover.getClipToOutline());
            View[] keys = new View[MediaKit.CONTROLS.length];
            for (int i = 0; i < keys.length; i++) {
                keys[i] = row.findViewById(MediaKit.CONTROLS[i]);
                assertTrue(at + MediaKit.CONTROL_NAMES[i] + " is shown in the row", keys[i] != null && keys[i].isShown());
                assertEquals(at + MediaKit.CONTROL_NAMES[i] + ": the group's key (px)", g.key() * dp, keys[i].getWidth(), dp);
                assertEquals(at + MediaKit.CONTROL_NAMES[i] + ": square", keys[i].getWidth(), keys[i].getHeight());
                assertEquals(at + MediaKit.CONTROL_NAMES[i] + " at the group's place for it (px)", g.keyStart(i) * dp, MediaKit.left(keys[i], row), dp);
            }
            for (int i = 0; i + 1 < keys.length; i++)
                assertEquals(at + MediaKit.CONTROL_NAMES[i] + " touches " + MediaKit.CONTROL_NAMES[i + 1],
                        MediaKit.left(keys[i], row) + keys[i].getWidth(), MediaKit.left(keys[i + 1], row));
            assertEquals(at + "⏭ ends the row", row.getWidth(), MediaKit.left(keys[keys.length - 1], row) + keys[keys.length - 1].getWidth(), dp);
            assertEquals(at + "the title starts above ⏮ (px)", MediaKit.left(keys[0], row), MediaKit.left(title, row), dp);
            assertEquals(at + "the title at the mock's 15 sp × the group's text scale (D10)", 15 * g.text() * row.getResources().getDisplayMetrics().scaledDensity,
                    title.getTextSize(), .5f);
        });
    }

    /** Whether an image (the cover or the app's icon) is drawn inside the ring. */
    private static boolean drawn(View v) {
        ImageView i = image(v);
        return i != null && i.getDrawable() != null;
    }

    /** The first image (the cover or the app's icon) inside the ring; null: none. */
    private static ImageView image(View v) {
        if (v instanceof ImageView i) return i;
        if (v instanceof ViewGroup group) for (int i = 0; i < group.getChildCount(); i++) {
            ImageView found = image(group.getChildAt(i));
            if (found != null) return found;
        }
        return null;
    }

    /** The player's box (its MagnetFrame child) in dp: the group and the music apps' row under it. */
    private static int boxDp(View row) {
        return Math.round(PlaceholderKit.box(row).getHeight() / row.getResources().getDisplayMetrics().density);
    }

    static void screenshot(String name) throws Exception {
        android.app.Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Bitmap screen = instrumentation.getUiAutomation().takeScreenshot();
        try (OutputStream out = new TestStorage(instrumentation.getTargetContext().getContentResolver()).openOutputFile(name)) {
            assertTrue("evidence saved", screen.compress(Bitmap.CompressFormat.PNG, 100, out));
        } finally { screen.recycle(); }
    }
}
