package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/** #154/#157: page-wide hosts, uncropped natural heights, and the provider's optional maximum width. */
public class WidgetSizeTest {
    public static void testTargetCellsKeepNaturalHeightWhileWidthFillsThePage() {
        eq(new WidgetSize(400, 300), WidgetSize.natural(80, 60, 2, 3, 400, 10, 10, 0, 400),
                "two target columns expand to the page while three rows keep their natural height");
    }

    public static void testMissingTargetCellsKeepsMinimumHeightWhileWidthFillsThePage() {
        eq(new WidgetSize(400, 90), WidgetSize.natural(120, 80, 0, 0, 400, 20, 10, 0, 400),
                "missing target cells affect only the natural height, not the available width");
    }

    public static void testMaximumResizeWidthLimitsATargetCellSize() {
        eq(new WidgetSize(260, 200), WidgetSize.natural(200, 100, 4, 2, 400, 20, 10, 240, 500),
                "the provider's maximum includes host padding once and never shrinks the natural height");
    }

    public static void testFitNarrowerThanTheProviderNeverScalesItsNaturalHeight() {
        eq(new WidgetSize(180, 200), new WidgetSize(400, 200).fit(180, 500),
                "RemoteViews choose a narrower layout; width does not scale or crop their height");
    }

    public static void testOnlyPageCapacityCapsHeightWithoutShrinkingTheUsefulWidth() {
        eq(new WidgetSize(400, 60), new WidgetSize(400, 200).fit(500, 60),
                "capacity is the sole height limit and does not scale width");
        eq(new WidgetSize(180, 60), new WidgetSize(400, 200).fit(180, 60),
                "both limits apply independently");
    }

    public static void testFourCellProviderOnANarrowerPageKeepsItsNaturalHeightAndPadding() {
        eq(new WidgetSize(320, 256), WidgetSize.natural(320, 240, 4, 2, 400, 16, 16, 0, 320),
                "four 100 px cells exceed the page; the 240 px provider height plus 16 px padding survives");
    }

    public static void testFourCellProviderKeepsTargetCellHeightWhenItExceedsMinimumHeight() {
        eq(new WidgetSize(320, 200), WidgetSize.natural(80, 60, 4, 2, 400, 0, 0, 0, 320),
                "the two target rows stay 200 px tall even though four target columns must narrow");
    }

    public static void testProviderDpExcludesHostPaddingExactlyOnce() {
        WidgetSize host = WidgetSize.natural(240, 120, 0, 0, 1080, 30, 18, 0, 1080);
        eq(525, Math.round((host.width() - 30) / 2f), "the page-wide host minus framework padding once, in dp");
        eq(60, Math.round((host.height() - 18) / 2f), "provider height in dp");
    }

    public static void testANarrowPageChangesWidthWithoutScalingNaturalHeight() {
        eq(new WidgetSize(180, 300), WidgetSize.natural(400, 300, 0, 0, 400, 0, 0, 0, 180),
                "even a page narrower than minWidth leaves the natural height intact");
    }

    public static void testAValidMaximumStillLetsASmallWidgetGrowToTheLimit() {
        eq(new WidgetSize(260, 90), WidgetSize.natural(120, 80, 0, 0, 400, 20, 10, 240, 400),
                "maxResizeWidth is a ceiling, not a reason to keep the provider's small natural width");
    }

    public static void testAMaximumBelowTheProviderMinimumIsIgnored() {
        eq(new WidgetSize(400, 90), WidgetSize.natural(120, 80, 0, 0, 400, 20, 10, 100, 400),
                "an invalid provider maximum does not stop the widget filling the page");
    }
}
