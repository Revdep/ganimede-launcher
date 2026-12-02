package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/** Parts moved in Settings stay on the screen and off each other. */
public class FitTest {
    public static void testStack() {
        // Moved parts: kept 4 from the edges (0..100) and never on top of each other.
        int[] s = stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{0, -25}, 4, 96, -1);
        eq(new int[]{0, -10}, s, "stack"); // the lower part stops right under the upper one
        s = stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{-50, 80}, 4, 96, -1);
        eq(new int[]{-6, 36}, s, "stack"); // top edge and bottom edge
        s = stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{50, 0}, 4, 96, -1);
        eq(new int[]{50, 0}, s, "a moved part may pass its former neighbour without overlap");
        s = stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{0, -15}, 4, 96, 1);
        eq(new int[]{-5, -15}, s, "stack"); // the moved lower part pushes the upper one up
        s = stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{0, -60}, 4, 96, 1);
        eq(new int[]{14, -36}, s, "the pinned part clamps at 4; its neighbour fits below it");
        s = stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{25, 0}, 4, 96, 0);
        eq(new int[]{25, 15}, s, "the invaded lower part moves to the nearer side"); // the moved upper part pushes the lower one down
    }

    /** Issue 168 (a guard, green today): five blocks laid out one under the other with no move are left where they are. */
    public static void testMediaBlockDoesNotCoverTheEvents() {
        // clock 0-100, line 110-150, media 160-200, events 210-300, apps 310-900 in 0..1000
        eq(new int[]{0, 0, 0, 0, 0}, stack(new int[]{0, 110, 160, 210, 310}, new int[]{100, 150, 200, 300, 900},
                new int[]{0, 0, 0, 0, 0}, 0, 1000, -1), "no overlap and no move: nothing shifts, the media block is its own block");
    }

    public static void testMovingTheCalendarSectionPushesItsNeighboursAndNoneOverlap() {
        // four 20 high blocks at 10, 40, 70, 100 in 4..130; the third asked 35 dp up and pinned
        int[] s = stack(new int[]{10, 40, 70, 100}, new int[]{30, 60, 90, 120}, new int[]{0, 0, -35, 0}, 4, 130, 2);
        // At 35..55 the events invade the line at 40..60: below (55) is nearer than above (15).
        eq(new int[]{0, 15, -35, 0}, s, "events stay at 35; only the invaded line moves, to 55");
    }

    public static void testStackBoundaries() {
        int[] none = stack(new int[0], new int[0], new int[0], 4, 96, -1);
        eq(0, none.length, "no parts: nothing to shift");
        // Height 0: a part with no height still stays inside the limits.
        int[] s = stack(new int[]{50}, new int[]{50}, new int[]{-80}, 4, 96, -1);
        eq(-46, s[0], "a zero-height part stops at the top limit");
        s = stack(new int[]{50}, new int[]{50}, new int[]{80}, 4, 96, -1);
        eq(46, s[0], "a zero-height part stops at the bottom limit");
        // One block.
        s = stack(new int[]{10}, new int[]{30}, new int[]{-20}, 4, 96, 0);
        eq(-6, s[0], "one block pinned: stops at the top limit");
        s = stack(new int[]{10}, new int[]{30}, new int[]{100}, 4, 96, -1);
        eq(66, s[0], "one block: its bottom ends on the bottom limit");
        s = stack(new int[]{10}, new int[]{30}, new int[]{7}, 4, 96, -1);
        eq(7, s[0], "one block inside the limits: moved as asked");
        // Pinned exactly at the limit: it stays and does not push anyone.
        s = stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{-6, 0}, 4, 96, 0);
        eq(-6, s[0], "pinned part on the top limit stays there");
        eq(0, s[1], "its neighbour is not pushed");
        s = stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{0, 36}, 4, 96, 1);
        eq(36, s[1], "pinned part on the bottom limit stays there");
        eq(0, s[0], "its neighbour is not pushed");
    }

    public static void testSaveBack() {
        eq(null, Fit.saveBack(100, 100, 3f), "no limit hit: nothing to save");
        eq(null, Fit.saveBack(103, 100, 3f), "off by exactly 1 dp: nothing to save");
        eq(null, Fit.saveBack(97, 100, 3f), "off by exactly 1 dp the other way: nothing to save");
        eq(Integer.valueOf(-2), Fit.saveBack(-6, 0, 3f), "limited by 2 dp: the real offset in dp");
        eq(Integer.valueOf(12), Fit.saveBack(36, 90, 3f), "limited far: the real offset in dp, rounded");
        eq(Integer.valueOf(1), Fit.saveBack(4, 12, 3f), "rounded to the nearest dp");
        eq(Integer.valueOf(-37), Fit.saveBack(-98, -105, 2.625f), "a physical top limit can stop between four-dp arrow steps");
        eq(Integer.valueOf(38), Fit.saveBack(100, 105, 2.625f), "a physical bottom limit is saved to the nearest real dp");
    }

    public static void testAPartMovedWithRoomToSpareLeavesTheOthersWhereTheyAre() {
        // clock 10..30, line 40..60 (10 apart): moving one of them by less than the gap moves only that one, whichever it is
        eq(new int[]{0, 8}, stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{0, 8}, 4, 96, 1), "the line down 8: the clock stays");
        eq(new int[]{-5, 0}, stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{-5, 0}, 4, 96, 0), "the clock up 5: the line stays");
        eq(new int[]{0, -8}, stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{0, -8}, 4, 96, 1), "the line up 8: the clock stays");
        eq(new int[]{8, 0}, stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{8, 0}, 4, 96, 0), "the clock down 8: the line stays");
    }

    // Parts whose [left, right) do not intersect may share a height.

    public static void testSideBySidePartsDoNotPushEachOther() {
        // line 100-150 at x 10-100; events 160-260 at x 120-300 asked 60 up (to 100) and pinned
        eq(new int[]{0, -60}, Fit.stack(new int[]{100, 160}, new int[]{150, 260}, new int[]{10, 120}, new int[]{100, 300},
                new int[]{0, -60}, 0, 1000, 1), "the events rise to 100 beside the line, which stays");
    }

    public static void testOverlappingPartsStillStack() {
        // Events at x50 overlap the line: moving it 50 up is nearer than moving it 100 down.
        eq(new int[]{-50, -60}, Fit.stack(new int[]{100, 160}, new int[]{150, 260}, new int[]{10, 50}, new int[]{100, 300},
                new int[]{0, -60}, 0, 1000, 1), "overlapping in x: the line makes room");
    }

    public static void testPartsThatOnlyTouchAtAnEdgeAreSideBySide() {
        eq(new int[]{0, -60}, Fit.stack(new int[]{100, 160}, new int[]{150, 260}, new int[]{10, 100}, new int[]{100, 300},
                new int[]{0, -60}, 0, 1000, 1), "right of the line == left of the events: not an overlap");
    }

    public static void testSideBySideWorksWhicheverPartIsOnTheLeft() {
        // mirrored: the events (x 10-90) are left of the line (x 100-300)
        eq(new int[]{0, -60}, Fit.stack(new int[]{100, 160}, new int[]{150, 260}, new int[]{100, 10}, new int[]{300, 90},
                new int[]{0, -60}, 0, 1000, 1), "the order of the columns does not matter");
    }

    public static void testAppsStayUnderBothSideBySideParts() {
        // line 100-150 (x 10-100), events 160-260 asked to 100-200 (x 120-300), apps 300-900 (x 10-300) asked to 50
        eq(new int[]{0, -60, -100}, Fit.stack(new int[]{100, 160, 300}, new int[]{150, 260, 900}, new int[]{10, 120, 10},
                new int[]{100, 300, 300}, new int[]{0, -60, -250}, 0, 1000, 1),
                "the apps stop at 200, the lower of the two bottoms, never under only one of them");
    }

    public static void testSideBySidePartsEachStayInsideTheLimits() {
        eq(new int[]{0, 740}, Fit.stack(new int[]{100, 160}, new int[]{150, 260}, new int[]{10, 120}, new int[]{100, 300},
                new int[]{0, 900}, 0, 1000, 1), "the events stop on the bottom limit (900 + 100); the line is not moved by it");
    }

    private static int[] stack(int[] top, int[] bottom, int[] shift, int lo, int hi, int pinned) {
        int[] left = new int[top.length], right = new int[top.length];
        java.util.Arrays.fill(right, 1);
        return Fit.stack(top, bottom, left, right, shift, lo, hi, pinned);
    }

    public static void testMediaMovedBelowEventsStaysThere() {
        eq(new int[]{120, 0}, stack(new int[]{100, 160}, new int[]{140, 200}, new int[]{120, 0}, 0, 400, 0),
                "media at 220..260 stays below events at 160..200; array order cannot pull it back");
    }

    public static void testInvadedPartChoosesAboveWhenThatIsNearer() {
        eq(new int[]{65, -5}, stack(new int[]{10, 60}, new int[]{30, 80}, new int[]{65, 0}, 0, 200, 0),
                "pinned at 75..95, invaded at 60..80 moves 5 up to 55, not 35 down to 95");
    }

    public static void testInvadedPartChoosesBelowWhenThatIsNearer() {
        eq(new int[]{45, 15}, stack(new int[]{10, 60}, new int[]{30, 80}, new int[]{45, 0}, 0, 200, 0),
                "pin 55..75; invaded 60..80 moves 15 below rather than 25 above");
    }

    public static void testInvadedPartUsesTheSideThatFitsWithoutMovingThePin() {
        eq(new int[]{25, -45}, stack(new int[]{10, 60}, new int[]{30, 80}, new int[]{0, -45}, 0, 200, 1),
                "pinned at 15..35, invaded at 10..30 goes below because above would pass the top limit");
    }

    public static void testSwapDoesNotDependOnArrayOrder() {
        eq(new int[]{-5, 65}, stack(new int[]{60, 10}, new int[]{80, 30}, new int[]{0, 65}, 0, 200, 1),
                "same geometry and nearest-above result with the input array reversed");
    }

    public static void testSwappingPushesAChainWithoutMovingThePin() {
        eq(new int[]{-5, -10, -55}, stack(new int[]{10, 35, 100}, new int[]{30, 55, 120}, new int[]{0, 0, -55}, 0, 200, 2),
                "pin 45..65 pushes 35..55 to25..45, then10..30 to5..25; pin stays");
    }

    public static void testMediaCanSitBesideEventsWithoutEitherMoving() {
        eq(new int[]{80, 0}, Fit.stack(new int[]{100, 180}, new int[]{140, 240}, new int[]{10, 150},
                new int[]{130, 300}, new int[]{80, 0}, 0, 400, 0), "wrapped media shares events' height in its own column");
    }

    public static void testInsertionUsesTheSameFitAsRealMediaWithMovedEvents() {
        int[][] spans = {{100, 120, 0, 100}, {130, 150, 0, 100}, null,
                {200, 300, 0, 100}, {310, 410, 0, 100}};
        int[] shift = {0, -100, -24, -60, 0};
        int[] media = {140, 200, 0, 100}; // 60 high: clock and line also rise 60 in the bottom-aligned column
        int[] real = stack(new int[]{40, 70, 140, 200, 310}, new int[]{60, 90, 200, 300, 410},
                shift, 0, 600, 3);
        eq(80, 140 + real[2], "moved events push the media to the nearer side above them");
        eq(80, Fit.insertionTop(spans, shift, 0, 600, 3, 2, 1000, media),
                "the mark uses the real fit, rather than natural top + offset (116)");
        eq(140 + stack(new int[]{40, 70, 140, 200, 310}, new int[]{60, 90, 200, 300, 410},
                        shift, 0, 600, 2)[2], Fit.insertionTop(spans, shift, 0, 600, 2, 2, 1000, media),
                "last moved media remains the pin even when absent from the real preview");
        eq(new int[][]{{100, 120, 0, 100}, {130, 150, 0, 100}, null,
                {200, 300, 0, 100}, {310, 410, 0, 100}}, spans, "prediction leaves all real spans unchanged");
        eq(new int[]{0, -100, -24, -60, 0}, shift, "prediction leaves requested offsets unchanged");
        eq(new int[]{140, 200, 0, 100}, media, "prediction leaves the virtual span unchanged");
    }

    public static void testEmptyMediaMusicAndEventsKeepTheirNaturalInsertionWhenThereIsRoom() {
        int[][] spans = {{100, 150, 0, 100}, {170, 190, 0, 100}, null, null, {400, 900, 0, 100}};
        for (int[] part : new int[][]{{2, 60}, {2, 54}, {2, 114}, {3, 48}}) {
            int[] shift = {0, -80, 0, 0, 0};
            shift[part[0]] = -24;
            eq(400 - part[1] - 24, Fit.insertionTop(spans, shift, 0, 1000, -1, part[0], 1000,
                    new int[]{400 - part[1], 400, 52, 200}), "one shared offset for the whole inserted block");
        }
    }

    public static void testInsertionShrinksFavouritesWhenTheColumnHasNoRoomAbove() {
        int[][] spans = {{0, 104, 40, 250}, {104, 184, 40, 250}, null,
                {184, 284, 40, 250}, {296, 896, 40, 250}};
        int[] shift = {0, -180, -24, -60, 0}; // same moved parts and pin as the failing media flow
        int[] real = Fit.stack(new int[]{0, 104, 184, 244, 356}, new int[]{104, 184, 244, 344, 896},
                new int[]{40, 40, 52, 40, 40}, new int[]{250, 250, 250, 250, 250}, shift, 4, 956, 2);
        eq(160, 184 + real[2], "real media: favourites shrink 60 and the nearer-side fit resolves collisions");
        eq(160, Fit.insertionTop(spans, shift, 4, 956, 2, 2, 0, new int[]{124, 184, 52, 250}),
                "predict the measured column, rather than natural insertion + offset (100)");
        // With 20 px of spare room only 40 px must come from the favourites.
        int[][] partial = {{20, 124, 40, 250}, {124, 204, 40, 250}, null,
                {204, 304, 40, 250}, {316, 916, 40, 250}};
        eq(160, Fit.insertionTop(partial, shift, 4, 976, 2, 2, 20, new int[]{144, 204, 52, 250}),
                "consume the spare room before shrinking favourites");
    }

    public static void testInsertionExtendsAnExistingMediaBlockByOnlyTheMissingRowHeight() {
        int[][] spans = {{100, 120, 0, 100}, null, {200, 254, 0, 100}, null, {266, 600, 0, 100}};
        int[] shift = {0, 0, -24, 0, 0};
        eq(116, Fit.insertionTop(spans, shift, 0, 700, 2, 2, 1000, new int[]{140, 254, 0, 100}),
                "adding media above real music lifts earlier blocks by 60, preserving the shared offset");
        spans[2] = new int[]{194, 254, 0, 100};
        eq(116, Fit.insertionTop(spans, shift, 0, 700, 2, 2, 1000, new int[]{140, 254, 0, 100}),
                "adding music below real media lifts earlier blocks by 54");
    }

    public static void testInsertionRespectsColumnsAndScreenLimits() {
        int[][] spans = {null, null, null, {200, 300, 120, 300}, null};
        eq(116, Fit.insertionTop(spans, new int[]{0, 0, -24, -60, 0}, 4, 600, 3, 2, 1000,
                new int[]{140, 200, 0, 100}), "beside moved events: no collision");
        eq(4, Fit.insertionTop(spans, new int[]{0, 0, -500, 0, 0}, 4, 600, 2, 2, 1000,
                new int[]{140, 200, 0, 100}), "the virtual row stops at the top limit");
        eq(540, Fit.insertionTop(spans, new int[]{0, 0, 500, 0, 0}, 4, 600, 2, 2, 1000,
                new int[]{140, 200, 0, 100}), "the virtual row stops at the bottom limit");
    }

}
