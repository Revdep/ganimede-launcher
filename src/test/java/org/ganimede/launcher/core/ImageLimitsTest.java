package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.yes;

public class ImageLimitsTest {
    public static void testDeclaredDimensionsHaveSideAndPixelCaps() {
        yes(ImageLimits.acceptable(16_384, 1) && !ImageLimits.acceptable(16_385, 1)
                && ImageLimits.acceptable(1, 16_384) && !ImageLimits.acceptable(1, 16_385),
                "16,384 pixels is the longest accepted side, wide or tall");
        yes(ImageLimits.acceptable(10_000, 10_000) && !ImageLimits.acceptable(10_001, 10_000),
                "100 million is the largest accepted pixel count");
        yes(!ImageLimits.acceptable(0, 1) && !ImageLimits.acceptable(1, 0) && !ImageLimits.acceptable(-1, 1),
                "dimensions must be positive");
        yes(!ImageLimits.acceptable(Integer.MAX_VALUE, Integer.MAX_VALUE),
                "the pixel-count check cannot overflow");
    }

    private static void orientation(int exif, int rotate, boolean flipX, boolean flipY) {
        ImageLimits.Orientation o = ImageLimits.orientation(exif);
        yes(o.rotate() == rotate && o.flipX() == flipX && o.flipY() == flipY, "EXIF " + exif + " gave " + o);
    }

    public static void testExifOrientationIsRotationThenFlips() {
        orientation(6, 90, false, false);  // RightTop: a portrait photo stored sideways
        orientation(8, -90, false, false);
        orientation(3, 180, false, false);
        orientation(2, 0, true, false);
        orientation(4, 0, false, true);
        orientation(5, 90, true, false);   // TRANSPOSE
        orientation(7, -90, true, false);  // TRANSVERSE
    }

    public static void testUnknownExifOrientationChangesNothing() {
        for (int exif : new int[] {0, 1, 9, -1, Integer.MAX_VALUE}) orientation(exif, 0, false, false);
    }

    public static void testCustomChoiceWithoutItsImageShowsDefault() {
        yes("default".equals(ImageLimits.shownIcon("custom", true, false)), "a loaded store with no image falls back");
        yes("custom".equals(ImageLimits.shownIcon("custom", true, true)), "an image keeps the choice");
        yes("custom".equals(ImageLimits.shownIcon("custom", false, false)), "an unloaded store says nothing yet");
        yes("gray".equals(ImageLimits.shownIcon("gray", true, false)), "other choices never change");
    }
}
