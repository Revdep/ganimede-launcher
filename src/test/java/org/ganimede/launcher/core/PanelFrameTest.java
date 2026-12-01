package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/** The widget panel's frame from the design mock (design/genera-widget.py:47-48): 808 dp screen, panel at y=64, 690 high. */
public class PanelFrameTest {
    public static void testThePanelStartsAtLeast64DpFromTheTopOfTheScreen() {
        eq(64, PanelFrame.topDp(0), "no status bar");
        eq(64, PanelFrame.topDp(24), "a normal status bar is inside the 64 dp");
        eq(80, PanelFrame.topDp(80), "a tall cut-out status bar pushes the panel down");
    }

    public static void testThePanelEndsAtLeast54DpAboveTheBottomOfTheScreen() {
        eq(54, PanelFrame.bottomGapDp(0), "no navigation bar");
        eq(54, PanelFrame.bottomGapDp(24), "a gesture bar is inside the 54 dp");
        eq(60, PanelFrame.bottomGapDp(60), "a three-button bar taller than 54 dp keeps the panel above it");
    }

    public static void testThePanelIs690DpHighOnTheMocksScreen() {
        eq(690, PanelFrame.heightDp(808, 24, 24), "808 - 64 - 54, as in the mock");
        eq(522, PanelFrame.heightDp(640, 24, 24), "a shorter screen");
        eq(654, PanelFrame.heightDp(808, 100, 0), "a status bar of 100 dp: 808 - 100 - 54");
    }

    public static void testThePanelHeightNeverGoesNegative() {
        eq(0, PanelFrame.heightDp(100, 24, 24), "100 dp is less than the two margins");
        eq(0, PanelFrame.heightDp(0, 0, 0), "a window not laid out");
        eq(0, PanelFrame.heightDp(-5, 0, 0), "a negative size");
    }

    public static void testTheRoomForWidgetsIsThePanelMinusItsHeaderAndBar() {
        eq(554, PanelFrame.capacityDp(690, 72, 64), "690 - 72 - 64");
        eq(1, PanelFrame.capacityDp(100, 72, 64), "a page always holds at least 1 dp");
        eq(1, PanelFrame.capacityDp(0, 72, 64), "no panel height yet");
    }

    public static void testThePanelsLeftCornersAre28Dp() {
        eq(28, PanelFrame.CORNER_DP, "the mock's corner radius");
    }
}
