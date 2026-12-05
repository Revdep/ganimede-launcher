package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/** Issue 189: the approved 411 dp Home, one row off and two rows on, even with no chosen apps. */
public class MediaLayoutTest {
    public static void testOneRowOffTwoRowsOn() {
        eq(56, MediaLayout.height(false), "off: just the player, no reserved space");
        eq(112, MediaLayout.height(true), "on: player and music apps, including when idle or empty");
        eq(48, MediaLayout.ICON, "cover and current-pack icons");
        eq(60, MediaLayout.PITCH, "music icons every 60 dp");
    }

    public static void testPlayerUsesTheFavouritesColumnsAtEveryPiecePositionAndWidth() {
        for (int x : new int[]{4, 8, 32, 80}) for (int width : new int[]{240, 312, 336})
            for (int icon : new int[]{32, 44, 56}) {
                MediaLayout.Columns c = MediaLayout.columns(new Magnets.Box("media", x, 352, width, 56),
                        new Magnets.Box("apps", 60, 420, 284, 256), icon);
                eq(62, x + c.icon(), "artwork and music icons start with favourites, piece " + x + "/" + width);
                eq(60 + icon + 20, x + c.label(), "names follow the favourites' icon cell and label padding");
            }
        eq(new MediaLayout.Columns(30, 92), MediaLayout.columns(new Magnets.Box("media", 8, 352, 336, 56),
                new Magnets.Box("apps", 36, 420, 284, 256), 44), "moving favourites also moves both shared columns");
    }

    public static void testMeasuredTitleAndArtistDoNotOverlapAtLargerMediaSizes() {
        eq(new int[]{10, 32}, MediaLayout.textTops(56, 20, 15, 2), "default measured lines centred together");
        eq(new int[]{0, 34}, MediaLayout.textTops(56, 32, 25, 2), "24 sp setting: artist follows title, even when taller than row");
        eq(new int[]{19, 63}, MediaLayout.textTops(112, 40, 30, 4), "pixel metrics include display density and font scale");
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
