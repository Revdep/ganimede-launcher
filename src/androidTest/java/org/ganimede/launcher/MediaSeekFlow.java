package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewAssertion;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 234: the player's −10 s / +10 s keys (media_seek_back, media_seek_forward) on a real MediaSession of this process,
 * which hears the command the Home sends: its own rewind / fastForward when it declares them, else seekTo (issue 239).
 * The track is invented ("Brano e2e"), paused, so its position does not move.
 */
@RunWith(AndroidJUnit4.class)
public final class MediaSeekFlow {
    private static final long PLAY_PAUSE = PlaybackState.ACTION_PLAY_PAUSE, SEEK = PLAY_PAUSE | PlaybackState.ACTION_SEEK_TO;
    /** Issue 239: Audiobookshelf's default, its own jumps and no ACTION_SEEK_TO. */
    private static final long APP_JUMPS = PLAY_PAUSE | PlaybackState.ACTION_REWIND | PlaybackState.ACTION_FAST_FORWARD;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final MediaKit.Heard heard = new MediaKit.Heard();
    private ActivityScenario<Activity> home, settings;
    private MediaSession session;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        if (session != null) InstrumentationRegistry.getInstrumentation().runOnMainSync(session::release);
        Notifications.listenerOff();
    }

    /** Rule 25: the user's Home of issue 223, the player at 12 sp, a session that can seek. */
    @Test public void userAt12SpShowsTenSecondKeys() throws Exception {
        MediaGeometryFlow.usersHome(ganimede, 12).commit();
        homeWith(SEEK, 30_000, 100_000);
        MediaGeometryFlow.screenshot("player-seek-12sp-home.png"); // before and after, for the user (rule 26)
        onView(withId(R.id.media_seek_back)).check(matches(isDisplayed()));
        onView(withId(R.id.media_seek_forward)).check(matches(isDisplayed()));
    }

    @Test public void backKeySeeksTenSecondsBack() {
        ganimede.seed().commit();
        homeWith(SEEK, 30_000, 100_000);
        onView(withId(R.id.media_seek_back)).perform(click());
        assertEquals("paused at 30 s, −10 s asks the app for 20 s", 20_000, heard.await());
    }

    @Test public void forwardKeyStopsAtDuration() {
        ganimede.seed().commit();
        homeWith(SEEK, 30_000, 35_000);
        onView(withId(R.id.media_seek_forward)).perform(click());
        assertEquals("5 s before the end, +10 s asks the app for the end", 35_000, heard.await());
    }

    /** Issue 239, spec 1: an app declaring ACTION_REWIND / ACTION_FAST_FORWARD gets the two keys; −10 s calls its rewind(). */
    @Test public void backKeyCallsTheAppsRewind() {
        ganimede.seed().commit();
        homeWith(APP_JUMPS, 30_000, 100_000);
        onView(withId(R.id.media_seek_back)).check(matches(isDisplayed()));
        onView(withId(R.id.media_seek_back)).perform(click());
        assertEquals("−10 s reaches the app as onRewind, not onSeekTo", "rewind", heard.awaitCommand());
    }

    /** The same for +10 s: the app's fastForward(). */
    @Test public void forwardKeyCallsTheAppsFastForward() {
        ganimede.seed().commit();
        homeWith(APP_JUMPS, 30_000, 100_000);
        onView(withId(R.id.media_seek_forward)).check(matches(isDisplayed()));
        onView(withId(R.id.media_seek_forward)).perform(click());
        assertEquals("+10 s reaches the app as onFastForward, not onSeekTo", "fastForward", heard.awaitCommand());
    }

    /**
     * Spec 3: no way to jump (no ACTION_REWIND / ACTION_FAST_FORWARD nor ACTION_SEEK_TO), no seek keys: ⏮ and ⏭ side by side
     * (issue 252 point 6); the app declaring ACTION_SEEK_TO later brings the two back between them.
     */
    @Test public void sessionWithoutSeekTo() {
        ganimede.seed().commit();
        View row = homeWith(PLAY_PAUSE, 30_000, 100_000);
        onView(withId(R.id.media_seek_back)).check(hidden("−10 s with play/pause only (no rewind, fast forward nor seek)"));
        onView(withId(R.id.media_seek_forward)).check(hidden("+10 s with play/pause only (no rewind, fast forward nor seek)"));
        onView(withId(R.id.home_media_row)).check((r, missing) -> {
            if (missing != null) throw missing;
            View previous = r.findViewById(R.id.media_previous), next = r.findViewById(R.id.media_next);
            assertEquals("previous touches next", MediaKit.left(previous, r) + previous.getWidth(), MediaKit.left(next, r));
        });
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> session.setPlaybackState(paused(SEEK, 30_000)));
        ViewConditionIdlingResource.await("the row rebuilt with the seek keys", row, v -> {
            View back = v.findViewById(R.id.media_seek_back);
            return back != null && back.isShown() && !v.getRootView().isLayoutRequested();
        });
        onView(withId(R.id.media_seek_back)).check(matches(isDisplayed()));
        onView(withId(R.id.media_seek_forward)).check(matches(isDisplayed()));
        onView(withId(R.id.home_media_row)).check((r, missing) -> {
            if (missing != null) throw missing;
            for (int i = 0; i + 1 < MediaKit.CONTROLS.length; i++) {
                View k = r.findViewById(MediaKit.CONTROLS[i]);
                assertEquals(MediaKit.CONTROL_NAMES[i] + " touches " + MediaKit.CONTROL_NAMES[i + 1],
                        MediaKit.left(k, r) + k.getWidth(), MediaKit.left(r.findViewById(MediaKit.CONTROLS[i + 1]), r));
            }
        });
    }

    /** Point 2 of the review: Customize's preview rebuilds its controls when a play/pause-only session starts declaring ACTION_SEEK_TO. */
    @Test public void previewAddsTheSeekKeysWhenTheSessionGainsSeekTo() {
        ganimede.seed().commit();
        View preview = previewWith(PLAY_PAUSE);
        onView(withId(R.id.media_seek_back)).check(hidden("fixture: −10 s in the preview with play/pause only"));
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> session.setPlaybackState(paused(SEEK, 30_000)));
        ViewConditionIdlingResource.await("the preview rebuilt with the seek keys", preview, v -> {
            View back = v.findViewById(R.id.media_seek_back);
            return back != null && back.isShown() && !v.getRootView().isLayoutRequested();
        });
        onView(withId(R.id.media_seek_back)).check(matches(isDisplayed()));
        onView(withId(R.id.media_seek_forward)).check(matches(isDisplayed()));
    }

    /** The same the other way: a session without rewind / fast forward stops declaring ACTION_SEEK_TO, the preview drops the two keys. */
    @Test public void previewDropsTheSeekKeysWhenTheSessionLosesSeekTo() {
        ganimede.seed().commit();
        View preview = previewWith(SEEK);
        onView(withId(R.id.media_seek_back)).check(matches(isDisplayed())); // fixture: the keys are there to begin with
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> session.setPlaybackState(paused(PLAY_PAUSE, 30_000)));
        ViewConditionIdlingResource.await("the preview rebuilt without the seek keys", preview, v -> {
            View back = v.findViewById(R.id.media_seek_back);
            return (back == null || !back.isShown()) && !v.getRootView().isLayoutRequested();
        });
        onView(withId(R.id.media_seek_back)).check(hidden("−10 s once the session drops its only way to jump, ACTION_SEEK_TO"));
        onView(withId(R.id.media_seek_forward)).check(hidden("+10 s once the session drops its only way to jump, ACTION_SEEK_TO"));
    }

    /**
     * Issue 255 (in place of 252 point 9's "RTL mirrored"): playback keys never mirror (Material, Bidirectionality). The Home
     * forced right to left as BadgeClippingFlow does, then a new track, so the row is built again in that direction: from the
     * left still the cover, ⏮ ↺ ↻ ⏭, touching, the title above ⏮.
     */
    @Test public void rtlKeepsTheKeysLeftToRight() {
        ganimede.seed().commit();
        View row = homeWith(SEEK, 30_000, 100_000);
        home.onActivity(a -> a.getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL));
        String next = "Brano e2e due";
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> session.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, next).putLong(MediaMetadata.METADATA_KEY_DURATION, 100_000).build()));
        ViewConditionIdlingResource.await("the player built again right to left", row, v -> {
            TextView title = v.findViewById(R.id.media_title);
            return v.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL && title != null && next.contentEquals(title.getText())
                    && !v.getRootView().isLayoutRequested();
        });
        onView(withId(R.id.home_media_row)).check((r, missing) -> {
            if (missing != null) throw missing;
            MediaKit.assertLeftToRight(r, MediaKit.CONTROLS);
        });
    }

    /** Issue 255 with the left hand (the Home laid out right to left) and no ±10 s keys: ⏮ still left of ⏭, touching, after the cover. */
    @Test public void withoutSeekTheLeftHandKeepsPreviousLeftOfNext() {
        ganimede.seed().putBoolean("left_handed", true).commit();
        homeWith(PLAY_PAUSE, 30_000, 100_000);
        onView(withId(R.id.home_media_row)).check((r, missing) -> {
            if (missing != null) throw missing;
            assertEquals("fixture: the left hand lays the Home out right to left", View.LAYOUT_DIRECTION_RTL, r.getLayoutDirection());
            MediaKit.assertLeftToRight(r, R.id.media_previous, R.id.media_next);
        });
    }

    /**
     * Issue 255 point 3: ↺ always points left and ↻ right, the right hand's drawing: with the left hand (right to left) the
     * keys' drawables are Glyphs that a change of direction never redraws (Drawable.onLayoutDirectionChanged: false).
     */
    @Test public void seekArrowsIgnoreTheDirection() {
        ganimede.seed().putBoolean("left_handed", true).commit();
        homeWith(SEEK, 30_000, 100_000);
        for (int id : new int[]{R.id.media_seek_back, R.id.media_seek_forward})
            onView(withId(id)).check((v, missing) -> {
                if (missing != null) throw missing;
                String key = id == R.id.media_seek_back ? "↺ −10 s" : "↻ +10 s";
                Drawable glyph = ((ImageView) v).getDrawable();
                assertTrue(key + ": a Glyph, " + glyph, glyph instanceof Glyph);
                assertEquals(key + ": fixture, drawn right to left", View.LAYOUT_DIRECTION_RTL, glyph.getLayoutDirection());
                for (int direction : new int[]{View.LAYOUT_DIRECTION_LTR, View.LAYOUT_DIRECTION_RTL})
                    assertFalse(key + ": the direction " + (direction == View.LAYOUT_DIRECTION_RTL ? "RTL" : "LTR") + " changes nothing in its drawing",
                            glyph.onLayoutDirectionChanged(direction));
            });
    }

    /**
     * Issue 252 point 10 on a 360 dp Home: the room between the alphabet's bands is 360 − 2 × 62 = 236 dp; a player saved at
     * 24 sp (say from a wider phone's backup) loses its gap, keeps its four 48 dp keys and its ring takes the rest, 44 dp.
     */
    @Test public void narrowHomeFitsTheGroupInItsRoom() {
        narrowHome();
        ganimede.seed().putInt("media_size", 24).commit();
        homeWith(SEEK, 30_000, 100_000);
        assertNarrowGroup(true);
    }

    /** The same group without the ±10 s keys: ⏮ and ⏭ right after the ring, the group as wide. */
    @Test public void narrowHomeFitsTheGroupWithoutSeek() {
        narrowHome();
        ganimede.seed().putInt("media_size", 24).commit();
        homeWith(PLAY_PAUSE, 30_000, 100_000);
        assertNarrowGroup(false);
    }

    /** A 360 dp wide screen (Display size), as FolderCustomizeFaderFlow sets it. */
    private void narrowHome() {
        android.util.DisplayMetrics screen = InstrumentationRegistry.getInstrumentation().getTargetContext().getResources().getDisplayMetrics();
        ganimede.density(Math.round(Math.min(screen.widthPixels, screen.heightPixels) * 160f / 360));
    }

    private static void assertNarrowGroup(boolean seek) {
        onView(withId(R.id.home_media_row)).check((r, missing) -> {
            if (missing != null) throw missing;
            float dp = r.getResources().getDisplayMetrics().density;
            assertEquals("the group fills the room, 236 dp (px)", 236 * dp, r.getWidth(), dp);
            View ring = r.findViewById(R.id.media_artwork), previous = r.findViewById(R.id.media_previous), next = r.findViewById(R.id.media_next);
            assertEquals("the ring takes 236 − 4 × 48 = 44 dp (px)", 44 * dp, ring.getWidth(), dp);
            assertEquals("previous right after the ring: no gap (px)", MediaKit.left(ring, r) + ring.getWidth(), MediaKit.left(previous, r), dp);
            assertEquals("previous 48 dp (px)", 48 * dp, previous.getWidth(), dp);
            assertEquals("next 48 dp (px)", 48 * dp, next.getWidth(), dp);
            assertEquals("next " + (seek ? "ends the group" : "right after previous") + " (px)",
                    seek ? 236 * dp : MediaKit.left(previous, r) + previous.getWidth(), seek ? MediaKit.left(next, r) + next.getWidth() : MediaKit.left(next, r), dp);
            // D10: only the ring and the cover give way; the text and the glyphs keep their size's, min(24 / 15, 1) of the mock
            TextView title = r.findViewById(R.id.media_title);
            assertEquals("the title at 15 sp, not shrunk with the ring to 15 × 44 / 60 (px)",
                    15 * r.getResources().getDisplayMetrics().scaledDensity, title.getTextSize(), .5f);
            assertEquals("⏮'s glyph at the mock's 22 dp, not shrunk with the ring (px)", 22 * dp,
                    previous.getWidth() - previous.getPaddingLeft() - previous.getPaddingRight(), dp);
        });
    }

    /** Customize's preview with a paused track of 100 s at 30 s declaring these actions; its player row once drawn. */
    private View previewWith(long actions) {
        session(actions, 30_000, 100_000);
        settings = SettingsPress.openCustomize();
        View preview = WidgetPanelKit.capture(R.id.preview_media);
        MediaKit.awaitPreviewRow(preview);
        return preview;
    }

    /** A paused track of {@code duration} ms at {@code position}, with these actions, heard by {@link #heard}. */
    private void session(long actions, long position, long duration) {
        Notifications.listenerOn();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            session = new MediaSession(InstrumentationRegistry.getInstrumentation().getTargetContext(), "seek-e2e");
            session.setCallback(heard); // on the main looper: onSeekTo arrives there
            session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, "Brano e2e")
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, duration).build());
            session.setPlaybackState(paused(actions, position));
            session.setActive(true);
        });
    }

    /** The same session; the Home's player row once drawn. */
    private View homeWith(long actions, long position, long duration) {
        session(actions, position, duration);
        home = WidgetPanelKit.launchHome();
        View row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        return row;
    }

    private static PlaybackState paused(long actions, long position) {
        return new PlaybackState.Builder().setActions(actions).setState(PlaybackState.STATE_PAUSED, position, 1f).build();
    }

    /** Not displayed, whether the row hides the key or leaves it out. */
    private static ViewAssertion hidden(String what) {
        return (view, missing) -> assertTrue(what + " is not displayed", view == null || !isDisplayed().matches(view));
    }
}
