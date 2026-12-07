package org.ganimede.launcher.core;

/** The player's −10 s / +10 s keys (issue 234), from a PlaybackState read as plain numbers. */
public final class MediaSeek {
    /** No destination: the position is unknown, so no seekTo. */
    public static final long NONE = -1;
    /** PlaybackState.ACTION_REWIND, ACTION_FAST_FORWARD, ACTION_SEEK_TO and STATE_PLAYING. */
    private static final long REWIND = 8, FAST_FORWARD = 64, SEEK_TO = 256;
    private static final int PLAYING = 3;
    private static final long STEP = 10_000;

    /** How one key jumps (issue 239): the app's own rewind / fastForward, our seekTo(position ± 10 s), or not at all. */
    public enum Jump { APP, SEEK_TO, NONE }

    /** The two keys come in pairs: they show only when each one has a way to jump. */
    public static boolean supported(long actions) {
        return jump(actions, false) != Jump.NONE && jump(actions, true) != Jump.NONE;
    }

    /** The key's own action (back ACTION_REWIND, forward ACTION_FAST_FORWARD) wins, else ACTION_SEEK_TO, else none. */
    public static Jump jump(long actions, boolean forward) {
        if ((actions & (forward ? FAST_FORWARD : REWIND)) != 0) return Jump.APP;
        return (actions & SEEK_TO) != 0 ? Jump.SEEK_TO : Jump.NONE;
    }

    /** Where the track is now: a playing track moved by the elapsed time at its speed since the last update. */
    public static long position(int state, long position, long lastUpdate, long now, float speed) {
        return state == PLAYING && position >= 0 && lastUpdate > 0 ? position + (long) ((now - lastUpdate) * speed) : position;
    }

    /** 10 s away inside the track; a duration of 0 or less is unknown, so forward is left to the app. */
    public static long target(long position, long duration, boolean forward) {
        if (position < 0) return NONE;
        long to = Math.max(0, position + (forward ? STEP : -STEP));
        return duration > 0 ? Math.min(duration, to) : to;
    }

    private MediaSeek() {}
}
