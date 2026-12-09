package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onIdle;

import android.media.session.MediaSession;

import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;

/**
 * A playing music session for the flows (issue 168): the fixture app's Media receiver publishes it, Ganimede's notification
 * listener lets the home see it. Close stops both. The session's text is the fixture's own, invented.
 */
final class MediaKit implements AutoCloseable {
    /**
     * The player's keys in their approved order (issue 252 point 6: ⏮ ↺ ↻ ⏭; play and pause are the cover's, media_artwork),
     * when each 10 s key has a way (ACTION_REWIND / ACTION_FAST_FORWARD or ACTION_SEEK_TO, issue 239).
     */
    static final int[] CONTROLS = {R.id.media_previous, R.id.media_seek_back, R.id.media_seek_forward, R.id.media_next};
    static final String[] CONTROL_NAMES = {"previous", "−10 s", "+10 s", "next"};

    MediaKit() { this(null); }

    MediaKit(String title) {
        Notifications.listenerOn();
        Shell.run("am broadcast -n " + Notifications.FIXTURE + "/.Media"
                + (title == null ? "" : " --es title " + title)); // the shell command is split on spaces, with no quoting: no space in a title
    }

    /** The home's media row drawn: shown, with its height, and no layout pass pending. */
    static void awaitHomeRow(android.view.View row) {
        ViewConditionIdlingResource.await("the home's media row is drawn", row,
                v -> v.getVisibility() == android.view.View.VISIBLE && v.findViewById(R.id.media_artwork) != null && v.getHeight() > 0 && !v.getRootView().isLayoutRequested());
    }

    /** The same in the Settings preview. */
    static void awaitPreviewRow(android.view.View row) {
        ViewConditionIdlingResource.await("the preview's media row is drawn", row,
                v -> v.isShown() && v.findViewById(R.id.media_artwork) != null && v.getHeight() > 0 && !v.getRootView().isLayoutRequested());
    }

    /**
     * Issue 252, the player's group in the MagnetFrame it is placed in (the Home's area, also inside the preview, whose scale
     * is applied above the frame), read from the views' layout in px (rule 23): the room from the frame's edge on the ring's
     * side to the ring (media_artwork, the play/pause target), the room from the last key (⏭, media_next) to the other edge,
     * the group's width from the ring to the ⏭, and the frame's width. Issue 255: nothing inside the player is mirrored,
     * so the ring is on the left and the ⏭ on the right for either hand and either direction.
     */
    record Group(float toRing, float toLastKey, int width, int frame, float dp) {
        /** The frame's width in dp as MagnetFrame counts its area. */
        int areaDp() { return (int) (frame / dp); }

        @Override public String toString() {
            return "edge → ring " + toRing + " px, ⏭ → edge " + toLastKey + " px, group " + width + " px, frame " + frame + " px at " + dp;
        }
    }

    /** The group of the row {@code rowId} (the Home's or the preview's), read on the main thread once Espresso is idle. */
    static Group group(int rowId) {
        Group[] g = new Group[1];
        androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(rowId)).check((v, missing) -> {
            if (missing != null) throw missing;
            g[0] = group(v);
        });
        return g[0];
    }

    private static Group group(android.view.View row) {
        android.view.View frame = (android.view.View) PlaceholderKit.box(row).getParent();
        android.view.View ring = row.findViewById(R.id.media_artwork), next = row.findViewById(R.id.media_next);
        int w = frame.getWidth(), ringLeft = left(ring, frame), nextLeft = left(next, frame);
        return new Group(ringLeft, w - nextLeft - next.getWidth(), nextLeft + next.getWidth() - ringLeft, w,
                row.getResources().getDisplayMetrics().density);
    }

    /** px from the frame's left edge to the view's, by their layout. */
    static int left(android.view.View v, android.view.View frame) {
        int x = 0;
        for (android.view.View at = v; at != frame; at = (android.view.View) at.getParent()) x += at.getLeft();
        return x;
    }

    /** px from the frame's top edge to the view's, by their layout. */
    static int top(android.view.View v, android.view.View frame) {
        int y = 0;
        for (android.view.View at = v; at != frame; at = (android.view.View) at.getParent()) y += at.getTop();
        return y;
    }

    /**
     * Issue 255: nothing inside the row is mirrored, for either hand and either direction. From the left: the cover
     * (media_artwork, play and pause), then {@code keys} (ids of {@link #CONTROLS}, in that order), each touching the one
     * before it; the title (media_title) starts above the first key.
     */
    static void assertLeftToRight(android.view.View row, int... keys) {
        float dp = row.getResources().getDisplayMetrics().density;
        android.view.View ring = row.findViewById(R.id.media_artwork);
        int at = left(ring, row) + ring.getWidth();
        String before = "the cover";
        for (int i = 0; i < keys.length; i++) {
            android.view.View k = row.findViewById(keys[i]);
            String name = name(keys[i]);
            org.junit.Assert.assertTrue(name + " is shown", k != null && k.isShown());
            if (i == 0) org.junit.Assert.assertTrue(name + " right of the cover: at " + left(k, row) + " px, the cover ends at " + at, left(k, row) >= at);
            else org.junit.Assert.assertEquals(name + " right after " + before + ", touching it (px from the row's left)", at, left(k, row));
            at = left(k, row) + k.getWidth();
            before = name;
        }
        android.view.View title = row.findViewById(R.id.media_title);
        org.junit.Assert.assertEquals("the title starts above " + name(keys[0]) + " (px from the row's left)",
                left(row.findViewById(keys[0]), row), left(title, row), dp);
    }

    private static String name(int key) {
        for (int i = 0; i < CONTROLS.length; i++) if (CONTROLS[i] == key) return CONTROL_NAMES[i];
        return "key " + key;
    }

    @Override public void close() {
        Notifications.listenerOff();
        Shell.run("am force-stop " + Notifications.FIXTURE);
    }

    /**
     * Idle once a session of the test process hears a command from the Home (onSeekTo, onRewind, onFastForward, onPlay,
     * onPause): Espresso waits for the command to reach the app.
     */
    static final class Heard extends MediaSession.Callback implements IdlingResource {
        private volatile long position = -1;
        private volatile String command;
        private volatile ResourceCallback idle;

        @Override public void onSeekTo(long pos) {
            position = pos;
            heard("seekTo");
        }

        @Override public void onRewind() { heard("rewind"); }

        @Override public void onFastForward() { heard("fastForward"); }

        @Override public void onPlay() { heard("play"); }

        @Override public void onPause() { heard("pause"); }

        private void heard(String what) {
            command = what;
            if (idle != null) idle.onTransitionToIdle();
        }

        @Override public String getName() { return "the session heard the Home"; }

        @Override public boolean isIdleNow() { return command != null; }

        @Override public void registerIdleTransitionCallback(ResourceCallback callback) { idle = callback; }

        /** Registered only after the tap: before it, Espresso would wait for the command before tapping. */
        long await() {
            IdlingRegistry.getInstance().register(this);
            try {
                onIdle();
            } finally {
                IdlingRegistry.getInstance().unregister(this);
            }
            return position;
        }

        /** The command the app heard: "seekTo", "rewind", "fastForward", "play" or "pause". */
        String awaitCommand() {
            await();
            return command;
        }
    }
}
