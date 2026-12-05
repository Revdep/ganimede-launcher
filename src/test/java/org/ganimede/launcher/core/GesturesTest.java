package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;


public class GesturesTest {
    private static final float SCREEN = 1080, DENSITY = 3;

    public static void testSheetClosesPastAQuarterOrOnAFlick() {
        yes(Gestures.sheetCloses(true, 101, 400, 0, 800), "pulled past a quarter");
        yes(!Gestures.sheetCloses(true, 100, 400, 0, 800), "a quarter exactly springs back");
        yes(Gestures.sheetCloses(true, 10, 400, 801, 800), "a quick flick down");
        yes(!Gestures.sheetCloses(false, 300, 400, 2000, 800), "a cancelled touch never closes it");
    }

    public static void testCardFliesOffPastAThird() {
        yes(Gestures.thrown(-101, 300), "a third to the left");
        yes(!Gestures.thrown(100, 300), "a third exactly springs back");
    }

    public static void testAParentOnlyTakesTheDominantDragPastSlop() {
        yes(Gestures.startsDrag(9, 3, 8), "horizontal card drag");
        yes(!Gestures.startsDrag(8, 0, 8), "touch slop is exclusive");
        yes(!Gestures.startsDrag(9, 10, 8), "the cross-axis drag wins");
    }

    public static void testASingleTapFiresAtOnceWhenNoMultiTapIsSet() {
        yes(Gestures.firesNow(1, false), "nothing waits for more taps");
        yes(!Gestures.firesNow(1, true), "a double tap is set: wait");
        yes(!Gestures.firesNow(2, true), "a triple tap is set: wait");
        yes(Gestures.firesNow(3, true), "the third tap never waits");
    }

    public static void testTapsCapAtThree() {
        eq(0, Gestures.action(1), "one tap");
        eq(2, Gestures.action(3), "three taps");
        eq(2, Gestures.action(7), "more taps are still the triple");
    }

    public static void testTheButtonSnapsToTheNearerEdge() {
        yes(Gestures.leftEdge(100, 50, 1000), "centre at 125: left half");
        yes(!Gestures.leftEdge(475, 50, 1000), "centre at 500 exactly: right");
        yes(!Gestures.leftEdge(900, 50, 1000), "right half");
    }

    public static void testADrawerDragMustBeClearlyVertical() {
        yes(Gestures.startsDrag(20, 15, 16), "twice as far as sideways");
        yes(!Gestures.startsDrag(20, 21, 16), "a diagonal is not a drawer drag");
        yes(!Gestures.startsDrag(30, 30, 16), "as far across as along is not enough");
    }

    public static void testAlphabetGesturesStartAtEitherPhysicalEdge() {
        yes(Gestures.atEitherEdge(29, 1080, 58), "left edge");
        yes(Gestures.atEitherEdge(1051, 1080, 58), "right edge");
        yes(!Gestures.atEitherEdge(540, 1080, 58), "middle of the screen");
    }

    // Opposite-edge arguments are x px, screen width px, density, then whether the alphabet is on the left. 58 dp = 174 px.
    public static void testBothAlphabetZonesAre58Dp() {
        yes(Gestures.inOppositeEdgeGap(60, SCREEN, DENSITY, false), "right-handed: x 20 dp is inside the left zone");
        yes(Gestures.inOppositeEdgeGap(174, SCREEN, DENSITY, false), "right-handed: the 58 dp boundary belongs to the zone");
        yes(!Gestures.inOppositeEdgeGap(175, SCREEN, DENSITY, false), "right-handed: past 58 dp leaves the left zone");
        yes(Gestures.inOppositeEdgeGap(1020, SCREEN, DENSITY, true), "left-handed: x 20 dp from the right is inside the zone");
        yes(Gestures.inOppositeEdgeGap(906, SCREEN, DENSITY, true), "left-handed: the 58 dp boundary belongs to the zone");
        yes(!Gestures.inOppositeEdgeGap(905, SCREEN, DENSITY, true), "left-handed: past 58 dp leaves the right zone");
    }

    public static void testAfterALongPressMovingPastTheSlopPicksTheIconUpOtherwiseItsMenuStays() {
        yes(!Gestures.pickedUp(5, 6, 8), "held in place (7.8 px of 8): the menu stays");
        yes(Gestures.pickedUp(0, -8, 8), "8 px up, the slop itself: the menu closes, the drag starts");
        yes(Gestures.pickedUp(6, 6, 8), "8.5 px diagonally counts, any direction");
    }

    // opensWidgetPanel(dxDp, dyDp, vxDpPerSecond, listMode, alphabetColumn, claimed): the swipe's travel and its speed in dp, so no density.

    public static void testAShortSlowLeftSwipeOpensTheWidgetPanel() {
        yes(Gestures.opensWidgetPanel(-48, 0, 0, false, false, false), "48 dp to the left opens it, however slowly");
        yes(!Gestures.opensWidgetPanel(-47.9f, 0, 0, false, false, false), "just short of 48 dp, and slow, it does not");
    }

    public static void testAQuickLeftFlickOpensTheWidgetPanelFrom16Dp() {
        yes(Gestures.opensWidgetPanel(-16, 0, -300, false, false, false), "16 dp at 300 dp/s is a flick");
        yes(!Gestures.opensWidgetPanel(-16, 0, -299, false, false, false), "299 dp/s is not quick enough for a short travel");
        yes(!Gestures.opensWidgetPanel(-15.9f, 0, -5000, false, false, false), "under 16 dp is a jittering finger, however fast");
    }

    public static void testTheWidgetPanelOnlyOpensOnALeftSwipeThatIsClearlyHorizontal() {
        yes(Gestures.opensWidgetPanel(-60, 39, -400, false, false, false), "60 dp left, 39 up or down: more than 1.5 times");
        yes(!Gestures.opensWidgetPanel(-60, 40, -400, false, false, false), "exactly 1.5 times is not clear enough");
        yes(!Gestures.opensWidgetPanel(100, 0, 400, false, false, false), "a right swipe closes the panel, it never opens it");
    }

    public static void testTheWidgetPanelOpensFromAnywhereOnTheHomeExceptTheListAndTheAlphabetColumn() {
        yes(!Gestures.opensWidgetPanel(-100, 0, -1000, true, false, false), "the app list keeps its own gestures");
        yes(!Gestures.opensWidgetPanel(-100, 0, -1000, false, true, false), "the alphabet column keeps its own gesture");
    }

    /** Was WidgetPanelFlow.draggingTheGanimedeButtonLeftMovesItAndDoesNotOpenThePanel (rule 27, run 47517576536). */
    public static void testDraggingTheGanimedeButtonLeftDoesNotOpenTheWidgetPanel() {
        // Room 400 dp, button 60 dp at its first place: x = 400 - 60 - 28 = 312, centre 342. The finger goes to 10 % of
        // the width, 40 dp: -302 dp, flat, in Espresso's fast 100 ms swipe, -3020 dp/s. Unclaimed, that opens the panel.
        yes(Gestures.opensWidgetPanel(-302, 0, -3020, false, false, false),
                "the same swipe on the bare Home still opens the panel");
        yes(!Gestures.opensWidgetPanel(-302, 0, -3020, false, false, true),
                "a swipe the Ganimede button already owns drags the button and never opens the panel");
    }

    public static void testEdgeDragLetsTheRowKeepASidewaysSwipeAndTakesAVerticalOne() {
        eq(0, Gestures.edgeDrag(0, 10, 16), "within slop: undecided");
        eq(1, Gestures.edgeDrag(30, 5, 16), "clearly sideways: the row keeps it");
        eq(2, Gestures.edgeDrag(0, 30, 16), "vertical: the alphabet takes it");
        eq(2, Gestures.edgeDrag(20, 40, 16), "a bit slanted but vertical enough");
        eq(0, Gestures.edgeDrag(25, 30, 16), "a diagonal stays undecided (1.5x on the cross axis)");
    }

    /** lot-1205c point 9, issue 182: the double tap locks as the second finger lifts, and only if it stayed a tap. */
    public static void testADoubleTapCountsWhenTheSecondTapLiftsInPlace() {
        eq(false, Gestures.doubleTapped(false, 0, 0, 16), "the second finger down is no double tap yet: a swipe may follow");
        eq(true, Gestures.doubleTapped(true, 3, 4, 16), "lifted 5 px from where it went down");
        eq(false, Gestures.doubleTapped(true, 0, 40, 16), "a tap then a quick swipe never locks");
    }
}
