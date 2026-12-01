package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/** Natural widget dimensions and proportional fitting, before Android receives the size options. */
public class WidgetSizeTest {
    public static void testApi31TargetCellsChooseTheNaturalSizeWhenTheProviderDeclaresThem() {
        eq(new WidgetSize(200, 300), WidgetSize.natural(80, 60, 2, 3, 400, 10, 10, 0, 400),
                "two by three target cells on a four-column 400 px portrait");
    }

    public static void testMissingTargetCellsFallsBackToTheProviderMinimum() {
        eq(new WidgetSize(140, 90), WidgetSize.natural(120, 80, 0, 0, 400, 20, 10, 0, 400),
                "the provider minimum plus the host padding");
    }

    public static void testMaximumResizeWidthLimitsATargetCellSize() {
        eq(new WidgetSize(260, 130), WidgetSize.natural(200, 100, 4, 2, 400, 20, 10, 240, 500),
                "240 px provider maximum plus 20 px host padding");
    }

    public static void testFittingPreservesTheNaturalRatio() {
        eq(new WidgetSize(180, 90), new WidgetSize(400, 200).fit(180, 500), "width-limited two-to-one widget");
        eq(new WidgetSize(120, 60), new WidgetSize(400, 200).fit(500, 60), "height-limited two-to-one widget");
    }

    public static void testProviderDpExcludesHostPaddingExactlyOnce() {
        WidgetSize host = WidgetSize.natural(240, 120, 0, 0, 1080, 30, 18, 0, 1080);
        eq(120, Math.round((host.width() - 30) / 2f), "provider width in dp");
        eq(60, Math.round((host.height() - 18) / 2f), "provider height in dp");
    }
}
