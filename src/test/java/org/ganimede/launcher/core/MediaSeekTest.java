package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

import org.ganimede.launcher.core.MediaSeek.Jump;

/**
 * Issue 234: where the player's −10 s / +10 s keys send the track, from a PlaybackState read as plain numbers
 * (MediaSeek.position estimates where the track is now, MediaSeek.target adds or takes 10 s inside the track).
 * Issue 239: per key, the app's own rewind / fastForward when declared, else seekTo; the keys show only if both have a way.
 */
public class MediaSeekTest {
    /** PlaybackState.STATE_PAUSED and STATE_PLAYING. */
    private static final int PAUSED = 2, PLAYING = 3;
    /** PlaybackState.ACTION_STOP, ACTION_PAUSE, ACTION_PLAY, ACTION_REWIND, ACTION_FAST_FORWARD, ACTION_SEEK_TO, ACTION_PLAY_PAUSE. */
    private static final long STOP = 1, PAUSE = 2, PLAY = 4, REWIND = 8, FAST_FORWARD = 64, SEEK_TO = 256, PLAY_PAUSE = 512;
    /** PlaybackState.PLAYBACK_POSITION_UNKNOWN. */
    private static final long UNKNOWN = -1;
    private static final boolean BACK = false, FORWARD = true;

    public static void testPausedBackTenFromThirtySecondsLandsOnTwenty() {
        long now = MediaSeek.position(PAUSED, 30_000, 100_000, 100_000, 1f);
        eq(20_000L, MediaSeek.target(now, 100_000, BACK), "paused at 30 s, −10 s lands on 20 s");
    }

    public static void testPlayingEstimatesFromLastUpdate() {
        long now = MediaSeek.position(PLAYING, 30_000, 100_000, 102_000, 1f);
        eq(42_000L, MediaSeek.target(now, 0, FORWARD), "30 s reported 2 s ago while playing is 32 s now, +10 s lands on 42 s");
    }

    public static void testSpeedScalesElapsedTime() {
        long now = MediaSeek.position(PLAYING, 30_000, 100_000, 102_000, 1.5f);
        eq(23_000L, MediaSeek.target(now, 0, BACK), "2 s at 1.5x moved the track 3 s: 33 s now, −10 s lands on 23 s");
    }

    public static void testPausedIgnoresElapsedTime() {
        long now = MediaSeek.position(PAUSED, 30_000, 100_000, 160_000, 1f);
        eq(20_000L, MediaSeek.target(now, 0, BACK), "a paused track stays at 30 s a minute later: −10 s lands on 20 s, not 80 s");
    }

    /** MediaRow's ring today adds the elapsed time only when the state carries an update time. */
    public static void testPlayingWithoutUpdateTimeKeepsThePosition() {
        eq(30_000L, MediaSeek.position(PLAYING, 30_000, 0, 102_000, 1f), "no last update time: the reported position as it is");
    }

    public static void testBackNearStartStopsAtZero() {
        eq(0L, MediaSeek.target(4_000, 100_000, BACK), "4 s into the track, −10 s stops at the start");
    }

    public static void testForwardNearEndStopsAtDuration() {
        eq(35_000L, MediaSeek.target(30_000, 35_000, FORWARD), "5 s before the end, +10 s stops at the end");
    }

    public static void testUnknownDurationDoesNotClamp() {
        eq(40_000L, MediaSeek.target(30_000, 0, FORWARD), "no METADATA_KEY_DURATION (0): +10 s goes on, the app decides");
        eq(40_000L, MediaSeek.target(30_000, -1, FORWARD), "duration -1 is unknown too: +10 s goes on");
    }

    public static void testUnknownPositionGivesNoSeek() {
        eq(MediaSeek.NONE, MediaSeek.target(MediaSeek.position(PAUSED, UNKNOWN, 100_000, 102_000, 1f), 100_000, BACK),
                "paused at an unknown position: no seekTo");
        eq(MediaSeek.NONE, MediaSeek.target(MediaSeek.position(PLAYING, UNKNOWN, 100_000, 102_000, 1f), 100_000, FORWARD),
                "playing at an unknown position: no estimate and no seekTo");
    }

    /** Audiobookshelf's actions (issue 239): it jumps by its own setting on rewind / fast forward; its seekTo is in another scale. */
    private static final long ABS = PLAY_PAUSE | PLAY | PAUSE | FAST_FORWARD | REWIND | STOP;

    public static void testAudiobookshelfKeysUseItsRewindAndFastForward() {
        eq(Jump.APP, MediaSeek.jump(ABS, BACK), "Audiobookshelf declares ACTION_REWIND: −10 s calls rewind()");
        eq(Jump.APP, MediaSeek.jump(ABS, FORWARD), "Audiobookshelf declares ACTION_FAST_FORWARD: +10 s calls fastForward()");
        eq(true, MediaSeek.supported(ABS), "both keys have a command: the two keys show");
    }

    public static void testAppCommandsWinOverSeekTo() {
        eq(Jump.APP, MediaSeek.jump(ABS | SEEK_TO, BACK), "Audiobookshelf with seeking on: −10 s still calls rewind()");
        eq(Jump.APP, MediaSeek.jump(ABS | SEEK_TO, FORWARD), "Audiobookshelf with seeking on: +10 s still calls fastForward()");
    }

    public static void testSeekToOnlyKeepsOurTenSeconds() {
        eq(Jump.SEEK_TO, MediaSeek.jump(PLAY_PAUSE | SEEK_TO, BACK), "only ACTION_SEEK_TO (YouTube Music): −10 s is seekTo(position − 10 s)");
        eq(Jump.SEEK_TO, MediaSeek.jump(PLAY_PAUSE | SEEK_TO, FORWARD), "only ACTION_SEEK_TO: +10 s is seekTo(position + 10 s)");
        eq(true, MediaSeek.supported(PLAY_PAUSE | SEEK_TO), "only ACTION_SEEK_TO: the two keys show");
    }

    public static void testRewindAloneHidesBothKeys() {
        eq(Jump.APP, MediaSeek.jump(PLAY_PAUSE | REWIND, BACK), "ACTION_REWIND: −10 s would call rewind()");
        eq(Jump.NONE, MediaSeek.jump(PLAY_PAUSE | REWIND, FORWARD), "no ACTION_FAST_FORWARD nor ACTION_SEEK_TO: +10 s has no way");
        eq(false, MediaSeek.supported(PLAY_PAUSE | REWIND), "one key without a way: neither key shows, they come in pairs");
    }

    public static void testFastForwardAloneHidesBothKeys() {
        eq(Jump.NONE, MediaSeek.jump(PLAY_PAUSE | FAST_FORWARD, BACK), "no ACTION_REWIND nor ACTION_SEEK_TO: −10 s has no way");
        eq(false, MediaSeek.supported(PLAY_PAUSE | FAST_FORWARD), "fast forward alone: neither key shows");
    }

    public static void testRewindWithSeekToMixesPerKey() {
        eq(Jump.APP, MediaSeek.jump(REWIND | SEEK_TO, BACK), "ACTION_REWIND declared: −10 s calls rewind()");
        eq(Jump.SEEK_TO, MediaSeek.jump(REWIND | SEEK_TO, FORWARD), "no ACTION_FAST_FORWARD: +10 s falls back to seekTo");
        eq(true, MediaSeek.supported(REWIND | SEEK_TO), "each key has a way: the two keys show");
    }

    public static void testNoJumpActionsNoKeys() {
        eq(Jump.NONE, MediaSeek.jump(PLAY_PAUSE, BACK), "play/pause alone: −10 s has no way");
        eq(Jump.NONE, MediaSeek.jump(PLAY_PAUSE, FORWARD), "play/pause alone: +10 s has no way");
        eq(false, MediaSeek.supported(PLAY_PAUSE), "play/pause alone: no seek keys");
        eq(false, MediaSeek.supported(0), "no actions at all: no seek keys");
    }
}
