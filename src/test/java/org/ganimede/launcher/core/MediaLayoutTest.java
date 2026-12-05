package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/** Issue 189: the approved 411 dp Home, one row off and two rows on, even with no chosen apps. */
public class MediaLayoutTest {
    public static void testOneRowOffTwoRowsOn() {
        eq(56, MediaLayout.height(false), "off: just the player, no reserved space");
        eq(112, MediaLayout.height(true), "on: player and music apps, including when idle or empty");
        eq(48, MediaLayout.ICON, "cover and current-pack icons");
        eq(60, MediaLayout.PITCH, "music icons every 60 dp");
        eq(72, MediaLayout.LABEL, "names begin 72 dp after the icon column");
    }

    public static void testProgressFractionAndUnknownDuration() {
        eq(.38f, MediaLayout.progress(38000, 100000), "38 percent of the track");
        eq(.62f, MediaLayout.progress(62000, 100000), "paused ring stays at 62 percent");
        eq(0f, MediaLayout.progress(20, 0), "unknown duration");
        eq(0f, MediaLayout.progress(20, -1), "invalid duration");
        eq(0f, MediaLayout.progress(-10, 100), "invalid position");
        eq(1f, MediaLayout.progress(120, 100), "past the end");
        eq(.5f, MediaLayout.progress(Long.MAX_VALUE / 2, Long.MAX_VALUE), "long tracks do not overflow");
    }
}
