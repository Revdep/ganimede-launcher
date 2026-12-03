package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/** Values on the 4 dp grid, and the page a carousel settles on. */
public class SnapTest {
    public static void testGridRoundsToTheNearestStep() {
        eq(4, Snap.grid(5, 4), "just past a step");
        eq(8, Snap.grid(7, 4), "nearly the next step");
        eq(-8, Snap.grid(-7, 4), "negative offsets too");
        eq(0, Snap.grid(1, 4), "a tremble stays put");
    }

    /** Velocity is positive toward later pages, as HorizontalScrollView.fling gives it. */
    public static void testAFlingGoesOnePageInItsDirectionAndASlowReleaseRestsOnTheNearestPage() {
        int[] starts = {0, 300, 1000, 1700};
        eq(1, Snap.page(starts, 320, 50, 400), "a slow release rests on the nearest page");
        eq(0, Snap.page(starts, 100, -50, 400), "a slow release near the first start closes the panel");
        eq(2, Snap.page(starts, 320, 900, 400), "a fling toward later pages goes past the nearest one");
        eq(0, Snap.page(starts, 280, -900, 400), "a flick back on the first widget page closes the panel");
        eq(1, Snap.page(starts, 700, -900, 400), "a flick back goes one page before the nearest (1000)");
        eq(3, Snap.page(starts, 1690, 900, 400), "no page after the last");
        eq(0, Snap.page(starts, 10, -900, 400), "no page before the first");
        eq(1, Snap.page(starts, 320, 400, 400), "exactly the minimum speed is not a fling");
    }
}
