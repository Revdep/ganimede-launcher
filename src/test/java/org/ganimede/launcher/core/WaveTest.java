package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.near;
import static org.ganimede.launcher.Expect.yes;

/** The alphabet's wave under the finger. */
public class WaveTest {
    public static void testPullPeaksUnderTheFingerAndFadesAway() {
        eq(0f, Wave.pull(0, 10, 0, 0, 10, 100, 0), "no amplitude, no pull");
        float peak = Wave.pull(4, 10, 45, 0, 10, 100, 60), far = Wave.pull(0, 10, 45, 0, 10, 100, 60);
        near(60, peak, "peak under the finger");
        yes(far < peak && far > 0, "fades away");
    }

    // Phone-like px: density 3, scaled density 3, 16sp letters = 48px, 26 rows.
    public static void testLetterIndexClampsToTheColumn() {
        eq(0, Wave.index(40, 100, 50, 26), "above the column");
        eq(0, Wave.index(125, 100, 50, 26), "first row");
        eq(1, Wave.index(175, 100, 50, 26), "second row");
        eq(25, Wave.index(9999, 100, 50, 26), "below the column");
    }

    public static void testRowsShrinkWhenTheColumnIsShort() {
        near(48, Wave.textSize(26, 48, 2000, 3), "tall column keeps the size");
        near(42, Wave.textSize(26, 48, 1500, 3), "short column: 14/16 of it");
        near(57, Wave.step(48, 48), "row capped at 19/16 of the size");
        near(50.4f, Wave.step(42, 48), "otherwise 1.2 x the text");
    }

    public static void testColumnSitsLowButInsideItsMargins() {
        near(326, Wave.top(2000, 1482, 3), "low, but 64dp above the bottom");
        near(1230, Wave.top(2000, 100, 3), "short column sits at 64% of the height");
        near(144, Wave.top(2000, 1900, 3), "never above 48dp from the top");
    }

    public static void testAmplitudeGrowsWithProgressAndStopsAtTheCap() {
        near(242, Wave.amplitude(50, 1080, 1, 3, 3), "64dp + finger distance");
        near(336, Wave.amplitude(300, 1080, 1, 3, 3), "capped at the half width minus 68sp");
        near(121, Wave.amplitude(50, 1080, 0.5f, 3, 3), "grows with progress");
        near(0, Wave.amplitude(-300, 1080, 1, 3, 3), "never negative");
    }

    // The home alphabet and the Settings preview both ask this one function: 27 rows (the star and 26 letters).
    public static void testPreviewAndHomeShareAlphabetGeometry() {
        float[] g = Wave.geometry(27, 48, 2000, 3);
        near(48, g[0], "text size");
        near(57, g[1], "row step");
        // column 27 x 57 = 1539; 0.64 x 2000 - 1539 / 2 = 510.5; 2000 - 64 x 3 - 1539 = 269; max(144, min(510.5, 269)) = 269
        near(269, g[2], "top: 64dp above the bottom, not at 64% of the height");
        float[] short_ = Wave.geometry(27, 48, 1500, 3);
        near(42, short_[0], "a short column shrinks the text");
        near(50.4f, short_[1], "and its rows");
        float[] few = Wave.geometry(5, 48, 2000, 3);
        near(1280 - 5 * 57 / 2f, few[2], "few letters sit at 64% of the height");
    }

    /**
     * Issue 243 spec: after a letter is picked, the first app row of its group has its top at 20% of the display height.
     * listOffset(display height, top on screen of the list's content, i.e. the list's y plus its top padding) is the y for
     * ListView.setSelectionFromTop, which measures from that content top: 0.2 x height - top, never negative.
     */
    public static void testPickedGroupLandsAtOneFifthOfTheDisplay() {
        eq(180, Wave.listOffset(2400, 300), "list content at 300 px: 0.2 x 2400 - 300");
        eq(480, Wave.listOffset(2400, 0), "list content at the very top: 0.2 x 2400");
        eq(0, Wave.listOffset(2400, 480), "list content exactly at 20%: no offset");
        eq(0, Wave.listOffset(2400, 600), "list content below 20%: 0, never negative");
    }

    /**
     * Issue 243 spec (8 Dec evening, replaces "Colore opposto"): the picked letter is drawn 1.5 x the size the other
     * letters are drawn at (Wave.textSize, after any 14/16 shrink), in the accent. API asked of the dev:
     * Wave.pickedSize(text px) -> px. Phone-like px: scaled density 3; letter size setting 10..20 sp, 12 by default.
     */
    public static void testPickedLetterIsOneAndAHalfTimesTheOthers() {
        near(54, Wave.pickedSize(36), "default 12 sp letters (36 px): 1.5 x 36");
        near(63, Wave.pickedSize(42), "letters shrunk to 14/16 of 48 px (42 px): 1.5 x the shrunk size, not of the setting");
        near(90, Wave.pickedSize(60), "largest setting, 20 sp (60 px): 1.5 x 60");
        near(45, Wave.pickedSize(30), "smallest setting, 10 sp (30 px): 1.5 x 30");
    }
}
