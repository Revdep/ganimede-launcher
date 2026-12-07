package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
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
        MediaGeometryFlow.usersHome(ganimede, 12, 48).commit();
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
     * Spec 3: no way to jump (no ACTION_REWIND / ACTION_FAST_FORWARD nor ACTION_SEEK_TO), no seek keys, the title takes their
     * room; the app declaring ACTION_SEEK_TO later brings them back.
     */
    @Test public void sessionWithoutSeekTo() {
        ganimede.seed().commit();
        View row = homeWith(PLAY_PAUSE, 30_000, 100_000);
        onView(withId(R.id.media_seek_back)).check(hidden("−10 s with play/pause only (no rewind, fast forward nor seek)"));
        onView(withId(R.id.media_seek_forward)).check(hidden("+10 s with play/pause only (no rewind, fast forward nor seek)"));
        onView(withId(R.id.home_media_row)).check((r, missing) -> {
            if (missing != null) throw missing;
            View words = (View) r.findViewById(R.id.media_title).getParent(), previous = r.findViewById(R.id.media_previous);
            assertEquals("the title reaches previous", words.getRight(), previous.getLeft());
            assertEquals("previous touches play/pause", previous.getRight(), r.findViewById(R.id.media_play_pause).getLeft());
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
            View words = (View) r.findViewById(R.id.media_title).getParent();
            assertEquals("the title ends where previous begins", words.getRight(), r.findViewById(R.id.media_previous).getLeft());
            for (int i = 0; i + 1 < MediaKit.CONTROLS.length; i++)
                assertEquals(MediaKit.CONTROL_NAMES[i] + " touches " + MediaKit.CONTROL_NAMES[i + 1],
                        r.findViewById(MediaKit.CONTROLS[i]).getRight(), r.findViewById(MediaKit.CONTROLS[i + 1]).getLeft());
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
     * Point 5 of the review, spec 1 (RTL mirrors the row): from right to left previous, −10 s, play/pause, +10 s, next,
     * touching, the last on the piece's margin; −10 s stays on previous's side. RTL forced as BadgeClippingFlow does.
     */
    @Test public void rtlMirrorsTheFiveControls() {
        ganimede.seed().commit();
        View row = homeWith(SEEK, 30_000, 100_000);
        home.onActivity(a -> a.getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL));
        ViewConditionIdlingResource.await("the player laid out right to left", row,
                v -> v.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL && !v.getRootView().isLayoutRequested());
        onView(withId(R.id.home_media_row)).check((r, missing) -> {
            if (missing != null) throw missing;
            int margin = Math.round(4 * r.getResources().getDisplayMetrics().density);
            View[] controls = new View[MediaKit.CONTROLS.length];
            for (int i = 0; i < controls.length; i++) {
                controls[i] = r.findViewById(MediaKit.CONTROLS[i]);
                assertTrue(MediaKit.CONTROL_NAMES[i] + " is shown in RTL", controls[i] != null && controls[i].isShown());
            }
            for (int i = 0; i + 1 < controls.length; i++)
                assertEquals("RTL: " + MediaKit.CONTROL_NAMES[i + 1] + " touches " + MediaKit.CONTROL_NAMES[i] + " on its left",
                        controls[i].getLeft(), controls[i + 1].getRight());
            assertEquals("RTL: next sits on the piece's left margin", margin, controls[controls.length - 1].getLeft());
            View artwork = r.findViewById(R.id.media_artwork), words = (View) r.findViewById(R.id.media_title).getParent();
            assertEquals("RTL: the artwork sits on the piece's right margin", r.getWidth() - margin, artwork.getRight());
            if (words.getWidth() > 0) assertEquals("RTL: the title ends where previous begins", controls[0].getRight(), words.getLeft());
        });
    }

    /**
     * Point 1 of the review, user's «Limita la dimensione»: on a 360 dp Home (a 294 dp piece) a player saved at 24 sp, say
     * from a wider phone's backup, draws at 18 sp, the largest whose artwork and five controls fit side by side.
     */
    @Test public void narrowHomeDrawsASavedLargerSizeAtItsMax() {
        narrowHome();
        ganimede.seed().putInt("media_size", 24).commit();
        homeWith(SEEK, 30_000, 100_000);
        assertDrawnAt18Sp();
    }

    /** The limit holds even when the session cannot seek (three controls). */
    @Test public void narrowHomeLimitHoldsWithoutSeek() {
        narrowHome();
        ganimede.seed().putInt("media_size", 24).commit();
        homeWith(PLAY_PAUSE, 30_000, 100_000);
        assertDrawnAt18Sp();
    }

    /** A 360 dp wide screen (Display size), as FolderCustomizeFaderFlow sets it. */
    private void narrowHome() {
        android.util.DisplayMetrics screen = InstrumentationRegistry.getInstrumentation().getTargetContext().getResources().getDisplayMetrics();
        ganimede.density(Math.round(Math.min(screen.widthPixels, screen.heightPixels) * 160f / 360));
    }

    private static void assertDrawnAt18Sp() {
        onView(withId(R.id.home_media_row)).check((r, missing) -> {
            if (missing != null) throw missing;
            float dp = r.getResources().getDisplayMetrics().density;
            assertEquals("fixture: the piece is 360 − 58 − 2 × 4 = 294 dp", 294 * dp, r.getWidth(), dp);
            View artwork = r.findViewById(R.id.media_artwork);
            assertEquals("the artwork is drawn at 18 sp: 48 × 18 / 15 = 57.6 dp", 57.6f * dp, artwork.getWidth(), 1);
            View previous = r.findViewById(R.id.media_previous);
            assertTrue("previous starts after the artwork: " + previous.getLeft() + " < " + artwork.getRight(),
                    previous.getLeft() >= artwork.getRight());
            assertEquals("next ends at the piece's margin", r.getWidth() - Math.round(4 * dp), r.findViewById(R.id.media_next).getRight());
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
