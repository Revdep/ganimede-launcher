package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.actionWithAssertions;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.Region;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.view.InputDevice;
import android.view.View;
import android.view.ViewGroup;
import android.view.MotionEvent;
import android.widget.TextView;
import android.widget.ImageView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.action.CoordinatesProvider;
import androidx.test.espresso.action.GeneralClickAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Tap;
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

    /** The user's Home of issue 223: the player at the start column's margin at its size, the music apps below its two rows. */
    static android.content.SharedPreferences.Editor usersHome(GanimedeRule ganimede, int size, int rowHeight) {
        android.content.SharedPreferences.Editor seed = ganimede.seed()
                .putBoolean("music_on_headset", true).putBoolean("event_preview", false)
                .putInt("media_size", size).putString("clock_style", "overlap")
                .putString("icon_glyph", "original").putString("icon_container", "none");
        PlaceholderKit.place(seed, "clock", 16, 16);
        PlaceholderKit.place(seed, "line", 176, 16);
        PlaceholderKit.place(seed, "media", 4, 192);
        return PlaceholderKit.place(seed, "apps", 60, 192 + 2 * rowHeight + 8);
    }

    private void geometry(int size, int rowHeight, boolean art, String evidence) throws Exception {
        android.content.SharedPreferences.Editor seed = usersHome(ganimede, size, rowHeight);
        // An opaque square fallback makes removing the wrapper's clip observable, even on devices with round adaptive icons.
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
            // The session declares ACTION_SEEK_TO (issue 234): five controls in the approved order, packed at the end.
            View[] controls = new View[MediaKit.CONTROLS.length];
            for (int i = 0; i < controls.length; i++) {
                controls[i] = row.findViewById(MediaKit.CONTROLS[i]);
                assertTrue(MediaKit.CONTROL_NAMES[i] + " is shown in the row", controls[i] != null && controls[i].isShown());
            }
            for (int i = 0; i + 1 < controls.length; i++)
                assertEquals(MediaKit.CONTROL_NAMES[i] + " touches " + MediaKit.CONTROL_NAMES[i + 1],
                        controls[i].getRight(), controls[i + 1].getLeft());
            View previous = controls[0], next = controls[controls.length - 1];
            assertEquals("controls end at the piece's margin", row.getWidth() - Math.round(4 * dp), next.getRight());
            if (words.getWidth() > 0) assertEquals("text touches controls", words.getRight(), previous.getLeft());
            ImageView image = (ImageView) ((ViewGroup) artwork).getChildAt(0);
            assertTrue("artwork or fallback icon is present", image.getDrawable() != null);
            for (View control : controls) {
                boolean isPlay = control.getId() == R.id.media_play_pause;
                int glyph = (int) Math.ceil((isPlay ? 36 : 24) * factor); // «Bersagli stretti» (issue 234): glyph + 8 dp a side, at most max(48, glyph)
                assertEquals("target is min(max(48, glyph), glyph + 16) dp", Math.round(Math.min(Math.max(48, glyph), glyph + 16) * dp),
                        control.getWidth());
                assertEquals("square control target", control.getWidth(), control.getHeight());
                assertTrue("controls fit inside the piece", control.getLeft() >= 0 && control.getRight() <= row.getWidth());
                assertEquals("glyph and ring scale inside the target", (control.getId() == R.id.media_play_pause ? 36 : 24) * factor * dp,
                        control.getWidth() - control.getPaddingLeft() - control.getPaddingRight(), 2);
            }
        });
    }

    /**
     * The artwork wrapper clips its cover (or fallback icon) to a squircle: read from the clip it asks for while drawing
     * (a recording canvas), never from pixels. The squircle |u|^4 + |v|^4 = 1 leaves the corner out and holds the centre.
     */
    private static void assertArtworkClip() {
        onView(withId(R.id.media_artwork)).check((view, missing) -> {
            if (missing != null) throw missing;
            View cover = ((ViewGroup) view).getChildAt(0);
            assertEquals("the cover fills the wrapper's width", view.getWidth(), cover.getWidth());
            assertEquals("the cover fills the wrapper's height", view.getHeight(), cover.getHeight());
            assertTrue("artwork or fallback icon is present", ((ImageView) cover).getDrawable() != null);
            java.util.List<Path> clips = new java.util.ArrayList<>();
            Bitmap backing = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            try {
                view.draw(new Canvas(backing) {
                    @Override public boolean clipPath(Path path) {
                        clips.add(new Path(path));
                        return super.clipPath(path);
                    }
                });
            } finally { backing.recycle(); }
            assertEquals("the wrapper clips its cover to one shape while drawing", 1, clips.size());
            Region shape = new Region();
            shape.setPath(clips.get(0), new Region(0, 0, view.getWidth(), view.getHeight()));
            int w = view.getWidth(), h = view.getHeight(), corner = Math.round(w * .1f); // the squircle passes 8 % in from each corner
            assertTrue("the squircle leaves the top-left corner out", !shape.contains(corner / 2, corner / 2));
            assertTrue("the squircle leaves the bottom-right corner out", !shape.contains(w - 1 - corner / 2, h - 1 - corner / 2));
            assertTrue("the artwork centre stays inside the squircle", shape.contains(w / 2, h / 2));
            assertTrue("the squircle reaches the middle of the left side", shape.contains(1, h / 2));
        });
    }

    /**
     * At 12 sp the 38.4 dp artwork keeps a 48 dp target: a tap 4 dp outside its top-left corner reaches it through the
     * Home's touch delegate. Espresso's click action on the artwork itself, at a point read from its own bounds.
     */
    private static void assertArtworkTouchTarget() {
        boolean[] received = new boolean[2];
        View artwork = WidgetPanelKit.capture(R.id.media_artwork);
        onView(withId(R.id.media_artwork)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the 38.4 dp artwork wrapper can receive its extended touch target", view.isClickable());
            assertTrue("artwork announces the track", view.getContentDescription().length() > 0);
            view.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) received[0] = true;
                if (event.getActionMasked() == MotionEvent.ACTION_UP) received[1] = true;
                return false; // observe the real open listener, without consuming its tap
            });
        });
        CoordinatesProvider outside = view -> {
            int[] at = new int[2];
            view.getLocationOnScreen(at);
            float out = 4 * view.getResources().getDisplayMetrics().density;
            return new float[]{at[0] - out, at[1] - out};
        };
        try {
            onView(withId(R.id.media_artwork)).perform(actionWithAssertions(
                    new GeneralClickAction(Tap.SINGLE, outside, Press.FINGER, InputDevice.SOURCE_UNKNOWN, MotionEvent.BUTTON_PRIMARY)));
            assertTrue("Home's touch delegate routes DOWN and UP 4 dp outside the artwork", received[0] && received[1]);
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> artwork.setOnTouchListener(null));
        }
    }

    static void screenshot(String name) throws Exception {
        android.app.Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Bitmap screen = instrumentation.getUiAutomation().takeScreenshot();
        try (OutputStream out = new TestStorage(instrumentation.getTargetContext().getContentResolver()).openOutputFile(name)) {
            assertTrue("evidence saved", screen.compress(Bitmap.CompressFormat.PNG, 100, out));
        } finally { screen.recycle(); }
    }
}
