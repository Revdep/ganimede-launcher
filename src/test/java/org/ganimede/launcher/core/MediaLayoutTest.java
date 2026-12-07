package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.near;

/** Issue 189: the approved 411 dp Home, one row off and two rows on, even with no chosen apps. */
public class MediaLayoutTest {
    /** The user's 12 and 24 sp screenshots, plus the approved default geometry. */
    public static void testWholeRowScalesAtMinimumDefaultAndMaximum() {
        geometry(12, 48, 38.4f, 45, 48, 48, 12.8f, 10.4f, 12.8f, 8.1f);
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
        eq(control, g.control(true), size + ": play target is its glyph plus 8 dp a side, at most max(48, glyph) (issue 234, «Bersagli stretti»)");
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

    /** Issue 234, user's «Bersagli stretti»: target = min(max(48, g), g + 16), g the glyph rounded up (24 dp × scale, play 36). */
    public static void testNarrowTargetsAt12Sp() {
        eq(36, MediaLayout.at(12).control(false), "12 sp: 19.2 dp glyph → 20 + 16 = 36 dp target");
        eq(45, MediaLayout.at(12).control(true), "12 sp: play's 28.8 dp glyph → 29 + 16 = 45 dp target");
    }

    public static void testNarrowTargetsAt15Sp() {
        eq(40, MediaLayout.at(15).control(false), "15 sp: 24 dp glyph → 24 + 16 = 40 dp target");
        eq(48, MediaLayout.at(15).control(true), "15 sp: play's 36 dp glyph → 52 capped at today's 48 dp");
    }

    public static void testTargetsAt24SpStayAsToday() {
        eq(48, MediaLayout.at(24).control(false), "24 sp: 38.4 dp glyph → 39 + 16 = 55 capped at today's 48 dp");
        eq(58, MediaLayout.at(24).control(true), "24 sp: play's 57.6 dp glyph → today's 58 dp (58 + 16 = 74 is more)");
    }

    public static void testUsers12SpControlsReserveOnlyThreeTouchingTargets() {
        packedControls(12, false);
    }

    public static void testControlsStayPackedAtEveryMediaSize() {
        for (int size = 13; size <= 24; size++) packedControls(size, false);
    }

    /** Issue 234, spec 4: a session declaring ACTION_SEEK_TO always gets five touching controls, at every size. */
    public static void testSeekControlsStayPackedAtEveryMediaSize() {
        for (int size = 12; size <= 24; size++) packedControls(size, true);
    }

    /** Issue 234: at 15 sp four 40 dp targets and play's 48 leave the title 336 − 8 − 48 − 16 − 208 = 56 dp. */
    public static void testFiveControlsLeaveTheTitle56DpAt15Sp() {
        eq(56, MediaLayout.at(15).textWidth(336, 1, true), "15 sp with the seek keys: title width in a 336 dp piece");
    }

    /** At 5 px per dp every child of the 12 sp row is a whole number of pixels, so 87.8 dp is exactly 439 px. */
    public static void testFiveControlsLeaveTheTitle87Point8DpAt12Sp() {
        eq(439, MediaLayout.at(12).textWidth(336 * 5, 5, true), "12 sp with the seek keys: 336 − 8 − 38.4 − 12.8 − (4 × 36 + 45) = 87.8 dp");
    }

    /** Spec 4: no minimum title; at 24 sp 336 − 8 − 76.8 − 25.6 − (4 × 48 + 58) is negative, the title is 0, never less. */
    public static void testFiveControlsHideTheTitleAt24Sp() {
        eq(0, MediaLayout.at(24).textWidth(336, 1, true), "24 sp with the seek keys: the title disappears");
    }

    public static void testWithoutSeekTheRowKeepsThreeControls() {
        eq(136, MediaLayout.at(15).textWidth(336, 1, false), "no ACTION_SEEK_TO: 336 − 8 − 48 − 16 − (40 + 48 + 40) = 136 dp");
    }

    /** Spec 1: previous, −10 s, play, +10 s, next; at 24 sp play is 58 dp and the others 48, ending at 336 − 4. */
    public static void testFiveControlsTouchInTheApprovedOrder() {
        MediaLayout.Geometry g = MediaLayout.at(24);
        int[] start = {82, 130, 178, 236, 284};
        String[] name = {"previous", "−10 s", "play", "+10 s", "next"};
        for (int i = 0; i < 5; i++) eq(start[i], g.controlStart(336, 1, i, true), "24 sp: " + name[i] + " starts at");
    }

    /** The title starts at 4 + 48 + 16 = 68 dp and is 56 dp wide: it ends at 124, where previous begins. */
    public static void testTitleEndsWherePreviousBeginsWithTheSeekKeys() {
        eq(124, MediaLayout.at(15).controlStart(336, 1, 0, true), "15 sp: previous starts where the title ends");
    }

    /**
     * Issue 234, user's «Limita la dimensione»: the largest size whose margins, artwork and five «Bersagli stretti» controls
     * fit the piece side by side (title at 0), with or without seek. Needed at 24 sp: 4 + 76.8 + 4 × 48 + 58 + 4 = 334.8 dp.
     */
    public static void testTheApproved336DpPieceKeeps24Sp() {
        eq(24, MediaLayout.maxSize(336), "336 dp: 24 sp needs 334.8 dp");
    }

    /** A 360 dp Home: MagnetFrame.foot gives the piece 360 − 58 − 2 × 4 = 294 dp. 18 sp: 4 + 57.6 + 4 × 45 + 48 + 4 = 293.6. */
    public static void testA294DpPieceStopsAt18Sp() {
        eq(18, MediaLayout.maxSize(294), "294 dp: 18 sp needs 293.6 dp, 19 sp needs 4 + 60.8 + 4 × 47 + 48 + 4 = 304.8");
    }

    public static void testOneDpUnderTheStepFallsToTheSizeBelow() {
        eq(17, MediaLayout.maxSize(293), "293 dp: 18 sp's 293.6 no longer fits, 17 sp needs 4 + 54.4 + 4 × 44 + 48 + 4 = 286.4");
    }

    public static void testNarrowerThanTheMinimumGivesTheMinimum() {
        eq(12, MediaLayout.maxSize(235), "235 dp: even 12 sp needs 4 + 38.4 + 4 × 36 + 45 + 4 = 235.4 dp; there is no smaller size");
    }

    public static void testAnUnmeasuredPieceSetsNoLimit() {
        eq(24, MediaLayout.maxSize(0), "0 dp (not laid out yet): no limit");
        eq(24, MediaLayout.maxSize(-66), "negative (an unmeasured Home minus the alphabet band): no limit");
    }

    public static void testTheLimitNeverShrinksAsThePieceWidens() {
        for (int w = 230; w < 420; w++)
            eq(true, MediaLayout.maxSize(w) <= MediaLayout.maxSize(w + 1), "a wider piece never lowers the limit: " + w);
    }

    private static void packedControls(int size, boolean seek) {
        MediaLayout.Geometry g = MediaLayout.at(size);
        int glyph = (int) Math.ceil(24 * size / 15f), ring = (int) Math.ceil(36 * size / 15f);
        int side = Math.min(Math.max(48, glyph), glyph + 16), play = Math.min(Math.max(48, ring), ring + 16);
        int[] target = seek ? new int[]{side, side, play, side, side} : new int[]{side, play, side};
        eq(side, g.control(false), size + ": previous, next and the seek keys: their 24 dp glyph plus 8 dp a side, at most max(48, glyph)");
        eq(play, g.control(true), size + ": play: its 36 dp glyph plus 8 dp a side, at most max(48, glyph)");
        int last = target.length - 1;
        for (int piece : new int[]{336, 312, 411}) for (float dp : new float[]{1, 2.625f, 3}) {
            int width = Math.round(piece * dp);
            int[] px = new int[target.length];
            int controls = 0;
            for (int i = 0; i < target.length; i++) controls += px[i] = Math.round(target[i] * dp);
            int text = Math.max(0, width - 2 * Math.round(4 * dp)
                    - Math.round(48 * size / 15f * dp) - Math.round(16 * size / 15f * dp) - controls);
            eq(text, g.textWidth(width, dp, seek), size + ": title and artist receive all remaining pixels, never fewer than 0");
            eq(width - Math.round(4 * dp), g.controlStart(width, dp, last, seek) + px[last], "next ends at the piece's margin");
            for (int i = 0; i < last; i++)
                eq(g.controlStart(width, dp, i, seek) + px[i], g.controlStart(width, dp, i + 1, seek), "control targets touch");
            if (!seek) eq(true, size < 24 || g.textWidth(width, dp, false) >= Math.round(60 * dp) || piece < 336,
                    size + ": the title keeps room at the largest size");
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
