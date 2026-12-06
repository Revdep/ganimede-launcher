package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.near;

/** Issue 189: the approved 411 dp Home, one row off and two rows on, even with no chosen apps. */
public class MediaLayoutTest {
    /** The user's 12 and 24 sp screenshots, plus the approved default geometry. */
    public static void testWholeRowScalesAtMinimumDefaultAndMaximum() {
        geometry(12, 48, 38.4f, 48, 48, 48, 12.8f, 10.4f, 12.8f, 9.6f);
        geometry(15, 56, 48, 48, 48, 60, 16, 13, 16, 6);
        geometry(24, 90, 76.8f, 58, 77, 96, 25.6f, 20.8f, 25.6f, 0.2f);
    }

    private static void geometry(int size, int row, float icon, int control, int music, int pitch,
                                 float title, float artist, float labelGap, float playInset) {
        MediaLayout.Geometry g = MediaLayout.at(size);
        eq(row, g.row(), size + ": measured row includes the minimum touch target");
        eq(row, g.height(false), size + ": only the player when music apps are off");
        eq(2 * row, g.height(true), size + ": second row reserved even when idle or empty");
        near(icon, g.scaled(MediaLayout.ICON), size + ": artwork and music apps");
        eq(control, g.control(true), size + ": play target grows with its glyph, never below 48 dp");
        eq(music, g.iconTarget(), size + ": music app targets contain the scaled artwork");
        near(pitch, g.scaled(MediaLayout.PITCH), size + ": music apps pitch");
        near(title, g.scaled(16), size + ": title");
        near(artist, g.scaled(13), size + ": artist");
        near(labelGap, g.artworkGap(), size + ": artwork to text gap");
        near(2 * size / 15f, g.scaled(2), size + ": measured lines gap");
        near(playInset, g.controlInset(true), size + ": circle and ring scale inside the touch target");
        near(24 * size / 15f, g.control(false) - 2 * g.controlInset(false), size + ": previous and next glyphs");
        near(36 * size / 15f, g.control(true) - 2 * g.controlInset(true), size + ": play glyph including its ring and stroke");
    }

    public static void testUsers12SpControlsReserveOnlyThreeTouchingTargets() {
        packedControls(12);
    }

    public static void testControlsStayPackedAtEveryMediaSize() {
        for (int size = 13; size <= 24; size++) packedControls(size);
    }

    private static void packedControls(int size) {
        MediaLayout.Geometry g = MediaLayout.at(size);
        int[] target = {Math.max(48, (int) Math.ceil(24 * size / 15f)), Math.max(48, (int) Math.ceil(36 * size / 15f)), 0};
        target[2] = target[0];
        for (int i = 0; i < 3; i++) eq(target[i], g.control(i == 1), size + ": control targets follow their glyph, never below 48 dp");
        for (int piece : new int[]{336, 312, 411}) for (float dp : new float[]{1, 2.625f, 3}) {
            int width = Math.round(piece * dp);
            int[] px = {Math.round(target[0] * dp), Math.round(target[1] * dp), Math.round(target[2] * dp)};
            int text = Math.max(0, width - 2 * Math.round(4 * dp)
                    - Math.round(48 * size / 15f * dp) - Math.round(16 * size / 15f * dp) - px[0] - px[1] - px[2]);
            eq(text, g.textWidth(width, dp), size + ": title and artist receive all remaining pixels");
            eq(width - Math.round(4 * dp), g.controlStart(width, dp, 2) + px[2], "next ends at the piece's margin");
            for (int i = 0; i < 2; i++)
                eq(g.controlStart(width, dp, i) + px[i], g.controlStart(width, dp, i + 1), "control targets touch");
            eq(true, size < 24 || g.textWidth(width, dp) >= Math.round(60 * dp) || piece < 336, size + ": the title keeps room at the largest size");
        }
    }

    public static void testSavedSizesAreClampedAndMusicTargetsNeverOverlap() {
        eq(MediaLayout.at(12), MediaLayout.at(0), "old or invalid small size clamps to minimum");
        eq(MediaLayout.at(24), MediaLayout.at(100), "old or invalid large size clamps to maximum");
        for (int size = 12; size <= 24; size++) {
            MediaLayout.Geometry g = MediaLayout.at(size);
            eq(true, g.row() >= g.control(true) && g.row() >= g.iconTarget(), "targets fit vertically");
            eq(true, g.scaled(MediaLayout.PITCH) >= g.iconTarget(), "adjacent music targets never overlap");
        }
    }

    public static void testContentStartsAtThePiecesOwnMargin() {
        for (int size : new int[]{12, 15, 24}) for (int x : new int[]{4, 8, 32, 80}) {
            MediaLayout.Geometry g = MediaLayout.at(size);
            eq(x + 4, x + g.margin(), "artwork and music apps start at the piece's own standard inner margin");
        }
    }

    public static void testMeasuredTextBlockIsCentredOnTheArtworkAtEverySize() {
        for (int[] metrics : new int[][]{{12, 16, 12, 2}, {15, 20, 15, 2}, {24, 32, 25, 3}}) {
            int row = MediaLayout.at(metrics[0]).row();
            int[] tops = MediaLayout.textTops(row, metrics[1], metrics[2], metrics[3]);
            eq(tops[0] + metrics[1] + metrics[3], tops[1], "artist follows the measured title");
            eq(true, Math.abs(row / 2f - (tops[0] + tops[1] + metrics[2]) / 2f) <= .5f, "text block shares the artwork centre");
        }
    }

    public static void testMeasuredTitleAndArtistDoNotOverlapAtLargerMediaSizes() {
        eq(new int[]{10, 32}, MediaLayout.textTops(56, 20, 15, 2), "default measured lines centred together");
        eq(new int[]{12, 46}, MediaLayout.textTops(56, 32, 25, 2), "large system font: title centred alone when artist cannot fit");
        eq(new int[]{19, 63}, MediaLayout.textTops(112, 40, 30, 4), "pixel metrics include display density and font scale");
    }

    public static void testMusicAppsPackIntoTheRealPieceAtEverySize() {
        for (int size : new int[]{12, 15, 24}) for (int count = 1; count <= 8; count++) {
            MediaLayout.Geometry g = MediaLayout.at(size);
            float available = 336 - 2 * g.margin();
            MediaLayout.Music apps = g.music(available, count);
            float pitch = Math.max(48, Math.min(60 * size / 15f, available / count));
            near(pitch, apps.pitch(), size + ": pitch uses the available width for " + count + " apps");
            near(Math.min(48 * size / 15f, pitch * .8f), apps.icon(), "icons shrink with the pitch");
            eq(true, apps.target() >= 48 && apps.target() <= apps.pitch(), "targets stay accessible and never overlap");
            eq(count <= 6, apps.pitch() * count <= available + .01f, "only the 48 dp minimum may overflow");
        }
        near(67.2f, MediaLayout.at(24).music(336, 5).pitch(), "five apps fit even at 24 sp");
        near(44.8f, MediaLayout.at(15).music(336, 6).icon(), "six default apps fit too");
        near(48, MediaLayout.at(24).music(336, 8).pitch(), "overflow never shrinks the 48 dp minimum");
    }

    public static void testArtistIsHiddenOnlyWhenBothMeasuredLinesDoNotFit() {
        for (int size : new int[]{12, 15, 24}) for (int density : new int[]{1, 3}) {
            int row = MediaLayout.at(size).row() * density, gap = 2 * density;
            eq(true, MediaLayout.artistFits(row, row / 2, row - row / 2 - gap, gap), "exact fit keeps the artist");
            eq(false, MediaLayout.artistFits(row, row / 2, row - row / 2 - gap + 1, gap), "one pixel too tall hides it");
            int title = row - gap;
            eq(gap / 2, MediaLayout.textTops(row, title, row, gap)[0], "title alone stays vertically centred");
        }
        eq(false, MediaLayout.artistFits(48, 60, 30, 2), "even an oversized title hides the artist");
        eq(0, MediaLayout.textTops(48, 60, 30, 2)[0], "oversized title starts inside the row");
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
