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
    /** The player's controls in their approved order (issue 234, spec 1), when each 10 s key has a way (ACTION_REWIND / ACTION_FAST_FORWARD or ACTION_SEEK_TO, issue 239). */
    static final int[] CONTROLS = {R.id.media_previous, R.id.media_seek_back, R.id.media_play_pause, R.id.media_seek_forward, R.id.media_next};
    static final String[] CONTROL_NAMES = {"previous", "−10 s", "play/pause", "+10 s", "next"};

    MediaKit() { this(null); }

    MediaKit(String title) {
        Notifications.listenerOn();
        Shell.run("am broadcast -n " + Notifications.FIXTURE + "/.Media"
                + (title == null ? "" : " --es title " + title)); // the shell command is split on spaces, with no quoting: no space in a title
    }

    /** The home's media row drawn: shown, with its height, and no layout pass pending. */
    static void awaitHomeRow(android.view.View row) {
        ViewConditionIdlingResource.await("the home's media row is drawn", row,
                v -> v.getVisibility() == android.view.View.VISIBLE && v.findViewById(R.id.media_play_pause) != null && v.getHeight() > 0 && !v.getRootView().isLayoutRequested());
    }

    /** The same in the Settings preview. */
    static void awaitPreviewRow(android.view.View row) {
        ViewConditionIdlingResource.await("the preview's media row is drawn", row,
                v -> v.isShown() && v.findViewById(R.id.media_play_pause) != null && v.getHeight() > 0 && !v.getRootView().isLayoutRequested());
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
