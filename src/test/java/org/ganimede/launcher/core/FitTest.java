package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/** Parts moved in Settings stay on the screen and off each other. */
public class FitTest {
    public static void testStack() {
        // Moved parts: kept 4 from the edges (0..100) and never on top of each other.
        int[] s = Fit.stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{0, -25}, 4, 96, -1);
        eq(new int[]{0, -10}, s, "stack"); // the lower part stops right under the upper one
        s = Fit.stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{-50, 80}, 4, 96, -1);
        eq(new int[]{-6, 36}, s, "stack"); // top edge and bottom edge
        s = Fit.stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{50, 0}, 4, 96, -1);
        eq(new int[]{46, 36}, s, "stack"); // pushing the upper part down stops at the screen's bottom with both on it
        s = Fit.stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{0, -15}, 4, 96, 1);
        eq(new int[]{-5, -15}, s, "stack"); // the moved lower part pushes the upper one up
        s = Fit.stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{0, -60}, 4, 96, 1);
        eq(new int[]{-6, -16}, s, "stack"); // ...until the upper one reaches the top edge
        s = Fit.stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{30, 0}, 4, 96, 0);
        eq(new int[]{30, 20}, s, "stack"); // the moved upper part pushes the lower one down
    }

    public static void testTheListStacksClockLineMediaEventsApps() {
        eq(java.util.List.of("list_clock_y", "list_line_y", "list_media_y", "list_event_y", "list_apps_y"), Fit.LIST_ORDER,
                "List mode stacks clock, line, media player, next events, apps: the order of parts that overlap when nothing is moved");
    }

    /** Issue 168 (a guard, green today): five blocks laid out one under the other with no move are left where they are. */
    public static void testMediaBlockDoesNotCoverTheEvents() {
        // clock 0-100, line 110-150, media 160-200, events 210-300, apps 310-900 in 0..1000
        eq(new int[]{0, 0, 0, 0, 0}, Fit.stack(new int[]{0, 110, 160, 210, 310}, new int[]{100, 150, 200, 300, 900},
                new int[]{0, 0, 0, 0, 0}, 0, 1000, -1), "no overlap and no move: nothing shifts, the media block is its own block");
    }

    public static void testMovingTheCalendarSectionPushesItsNeighboursAndNoneOverlap() {
        // four 20 high blocks at 10, 40, 70, 100 in 4..130; the third asked 35 dp up and pinned
        int[] s = Fit.stack(new int[]{10, 40, 70, 100}, new int[]{30, 60, 90, 120}, new int[]{0, 0, -35, 0}, 4, 130, 2);
        // it wants top 35: the two above go up to 15 and -5, the top limit (4) lifts all three, the one below stays
        eq(new int[]{-6, -16, -26, 0}, s, "the section ends at 44, the blocks above pile up from the top limit");
    }

    public static void testStackBoundaries() {
        int[] none = Fit.stack(new int[0], new int[0], new int[0], 4, 96, -1);
        eq(0, none.length, "no parts: nothing to shift");
        // Height 0: a part with no height still stays inside the limits.
        int[] s = Fit.stack(new int[]{50}, new int[]{50}, new int[]{-80}, 4, 96, -1);
        eq(-46, s[0], "a zero-height part stops at the top limit");
        s = Fit.stack(new int[]{50}, new int[]{50}, new int[]{80}, 4, 96, -1);
        eq(46, s[0], "a zero-height part stops at the bottom limit");
        // One block.
        s = Fit.stack(new int[]{10}, new int[]{30}, new int[]{-20}, 4, 96, 0);
        eq(-6, s[0], "one block pinned: stops at the top limit");
        s = Fit.stack(new int[]{10}, new int[]{30}, new int[]{100}, 4, 96, -1);
        eq(66, s[0], "one block: its bottom ends on the bottom limit");
        s = Fit.stack(new int[]{10}, new int[]{30}, new int[]{7}, 4, 96, -1);
        eq(7, s[0], "one block inside the limits: moved as asked");
        // Pinned exactly at the limit: it stays and does not push anyone.
        s = Fit.stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{-6, 0}, 4, 96, 0);
        eq(-6, s[0], "pinned part on the top limit stays there");
        eq(0, s[1], "its neighbour is not pushed");
        s = Fit.stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{0, 36}, 4, 96, 1);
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
        eq(new int[]{0, 8}, Fit.stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{0, 8}, 4, 96, 1), "the line down 8: the clock stays");
        eq(new int[]{-5, 0}, Fit.stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{-5, 0}, 4, 96, 0), "the clock up 5: the line stays");
        eq(new int[]{0, -8}, Fit.stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{0, -8}, 4, 96, 1), "the line up 8: the clock stays");
        eq(new int[]{8, 0}, Fit.stack(new int[]{10, 40}, new int[]{30, 60}, new int[]{8, 0}, 4, 96, 0), "the clock down 8: the line stays");
    }

    // Issue 169: stack(top, bottom, left, right, shift, lo, hi, pinned). A part only has to clear the parts above it
    // that it overlaps in x; two parts whose [left, right) do not intersect may share a height.

    public static void testSideBySidePartsDoNotPushEachOther() {
        // line 100-150 at x 10-100; events 160-260 at x 120-300 asked 60 up (to 100) and pinned
        eq(new int[]{0, -60}, Fit.stack(new int[]{100, 160}, new int[]{150, 260}, new int[]{10, 120}, new int[]{100, 300},
                new int[]{0, -60}, 0, 1000, 1), "the events rise to 100 beside the line, which stays");
    }

    public static void testOverlappingPartsStillStack() {
        // events now start at x 50: they overlap the line (10-100), so the old rule holds: the line is pushed up by 50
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
}
