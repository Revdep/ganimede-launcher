package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.Arrays;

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

    public static void testAppsAlwaysEndBeforeTheAlphabetTouchColumn() {
        eq(72, Gestures.alphabetEndPaddingDp(), "visible or hidden: reserve the 58 dp alphabet zone and 14 dp gap, whatever the offset");
        eq(-20, Gestures.alphabetOffsetDp(-20), "an old offset is held so the letters stay inside their zone");
        eq(20, Gestures.alphabetOffsetDp(40), "...on the inner side too");
        eq(12, Gestures.alphabetOffsetDp(12), "an offset inside the zone is kept");
    }

    public static void testAppBlockNeverEntersEitherZone() {
        eq(58, Gestures.effectiveAppsOffsetDp(4), "a legacy offset below the zone starts at its inner edge");
        eq(58, Gestures.effectiveAppsOffsetDp(32), "the old 32 dp strip is inside the 58 dp zone");
        eq(58, Gestures.effectiveAppsOffsetDp(57), "one dp short of the zone");
        eq(100, Gestures.effectiveAppsOffsetDp(100), "an offset already outside the zone stays unchanged");
        Bricks.Spec apps = Arrays.stream(Bricks.of()).filter(s -> s.id().equals("apps")).findFirst().get();
        eq(58, apps.xmin(), "the apps brick cannot be moved into the zone");
        eq(58, Bricks.clampX(apps, 0), "clamped out of the zone");
        eq(new int[]{72, 64, 40, 40, 58}, HomeColumn.list(64, 40, 40, 4), "home column: apps start at 58, end 14 dp before the letters' 58 dp column");
    }

    public static void testAfterALongPressMovingPastTheSlopPicksTheIconUpOtherwiseItsMenuStays() {
        yes(!Gestures.pickedUp(5, 6, 8), "held in place (7.8 px of 8): the menu stays");
        yes(Gestures.pickedUp(0, -8, 8), "8 px up, the slop itself: the menu closes, the drag starts");
        yes(Gestures.pickedUp(6, 6, 8), "8.5 px diagonally counts, any direction");
    }

    public static void testWidgetPanelOpensOnlyForAClearLeftFlingOnEmptyHomeSpace() {
        yes(Gestures.opensWidgetPanel(-1000, 600, false, false, false), "left and more than 1.5 times the vertical speed");
        yes(!Gestures.opensWidgetPanel(-900, 600, false, false, false), "exactly 1.5 times is not clear enough");
        yes(!Gestures.opensWidgetPanel(1000, 0, false, false, false), "a right fling closes the panel, it never opens it");
        yes(!Gestures.opensWidgetPanel(-1000, 0, true, false, false), "the app list keeps its own gestures");
        yes(!Gestures.opensWidgetPanel(-1000, 0, false, true, false), "the alphabet column keeps its own gesture");
        yes(!Gestures.opensWidgetPanel(-1000, 0, false, false, true), "a notification row keeps its mirrored swipe");
    }

    public static void testTheOppositeAlphabetEdgeGapStillOpensTheWidgetPanel() {
        yes(Gestures.inOppositeEdgeGap(20, SCREEN, DENSITY, false), "precondition: the touch starts in the opposite edge gap");
        yes(Gestures.opensWidgetPanel(-1000, 0, false, false, false),
                "the opposite edge gap is deliberately not an exclusion, including in left-handed layouts");
    }

    public static void testEdgeDragLetsTheRowKeepASidewaysSwipeAndTakesAVerticalOne() {
        eq(0, Gestures.edgeDrag(0, 10, 16), "within slop: undecided");
        eq(1, Gestures.edgeDrag(30, 5, 16), "clearly sideways: the row keeps it");
        eq(2, Gestures.edgeDrag(0, 30, 16), "vertical: the alphabet takes it");
        eq(2, Gestures.edgeDrag(20, 40, 16), "a bit slanted but vertical enough");
        eq(0, Gestures.edgeDrag(25, 30, 16), "a diagonal stays undecided (1.5x on the cross axis)");
    }
}
