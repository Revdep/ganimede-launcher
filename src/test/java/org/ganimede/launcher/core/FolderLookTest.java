package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

public class FolderLookTest {
    public static void testFolderValuesWinAndMissingValuesUseDefaults() {
        eq(new FolderLook(0xCC112233, 4, Colors.on(0xFF112233)), FolderLook.resolve(0xFF112233, null, 4, 0xFF445566, 80, 2, true, false),
                "folder colour and columns win while missing opacity uses its default");
        eq(new FolderLook(0x66445566, 2, Colors.on(0xFF445566)), FolderLook.resolve(null, 40, null, 0xFF445566, 80, 2, true, false),
                "folder opacity wins while missing colour and columns use their defaults");
    }

    public static void testZeroDefaultColourUsesTheAutomaticLightOrDarkCard() {
        eq(new FolderLook(0xFF201A33, 3, Colors.WHITE), FolderLook.resolve(null, null, null, 0, 100, 3, true, false),
                "light text gets today's dark automatic card");
        eq(new FolderLook(0xFFFFF8F0, 3, Colors.INK), FolderLook.resolve(null, null, null, 0, 100, 3, false, false),
                "dark text gets today's light automatic card");
    }

    public static void testUntouchedFolderKeepsLegacyDarkCardWithLightText() {
        eq(new FolderLook(0xF0201A33, FolderLook.DEFAULT_COLUMNS, Colors.WHITE),
                FolderLook.resolve(null, null, null, FolderLook.DEFAULT_BACKGROUND, FolderLook.defaultAlpha(true),
                        FolderLook.DEFAULT_COLUMNS, true, false),
                "an untouched folder with light text keeps its exact old background");
    }

    public static void testUntouchedFolderKeepsLegacyLightCardWithDarkText() {
        eq(new FolderLook(0xF5FFF8F0, FolderLook.DEFAULT_COLUMNS, Colors.INK),
                FolderLook.resolve(null, null, null, FolderLook.DEFAULT_BACKGROUND, FolderLook.defaultAlpha(false),
                        FolderLook.DEFAULT_COLUMNS, false, false),
                "an untouched folder with dark text keeps its exact old background");
    }

    public static void testOpacityIsAppliedToTheResolvedColour() {
        eq(new FolderLook(0x66123456, 2, Colors.on(0xAA123456)), FolderLook.resolve(null, 40, null, 0xAA123456, 80, 2, true, false),
                "40 percent replaces the colour's old alpha");
        eq(new FolderLook(0x00123456, 2, Colors.on(0xFF123456)), FolderLook.resolve(null, 0, null, 0xFF123456, 80, 2, true, false),
                "zero percent is transparent");
    }

    public static void testColumnsAreClampedFromOneToFive() {
        eq(1, FolderLook.resolve(null, null, 0, 0, 95, 3, true, false).columns(), "a folder cannot have fewer than one column");
        eq(5, FolderLook.resolve(null, null, 6, 0, 95, 3, true, false).columns(), "a folder cannot have more than five columns");
        eq(1, FolderLook.resolve(null, null, null, 0, 95, -2, true, false).columns(), "the default is clamped at the lower edge too");
        eq(5, FolderLook.resolve(null, null, null, 0, 95, 8, true, false).columns(), "the default is clamped at the upper edge too");
    }

    public static void testWhiteBackgroundGetsDarkText() {
        eq(Colors.INK, FolderLook.resolve(0xFFF0F0F0, null, null, 0, 100, 1, true, false).text(),
                "a light folder background gets dark text even when the home text is light");
    }

    public static void testDarkAutomaticCardGetsLightText() {
        eq(Colors.WHITE, FolderLook.resolve(null, null, null, 0, 100, 1, true, false).text(),
                "the dark automatic card (light home text) gets light text");
    }

    public static void testLightAutomaticCardGetsDarkText() {
        eq(Colors.INK, FolderLook.resolve(null, null, null, 0, 100, 1, false, false).text(),
                "the light automatic card (dark home text) gets dark text");
    }

    // popupWidth(columns, cell, padding, screenMax) = min(columns * cell + 2 * padding, screenMax), all in px
    public static void testWidthIsColumnsTimesCellPlusBothPaddings() {
        eq(104, FolderLook.popupWidth(1, 80, 12, 0, 1000), "1 column: 1 x 80 + 2 x 12");
        eq(184, FolderLook.popupWidth(2, 80, 12, 0, 1000), "2 columns: 2 x 80 + 2 x 12");
        eq(424, FolderLook.popupWidth(5, 80, 12, 0, 1000), "5 columns: 5 x 80 + 2 x 12");
    }

    public static void testWidthNeverExceedsTheScreenLimit() {
        eq(300, FolderLook.popupWidth(5, 80, 12, 0, 300), "5 columns would be 424, capped to the 300 the screen allows");
        eq(184, FolderLook.popupWidth(2, 80, 12, 0, 184), "exactly the limit stays as is");
    }

    public static void testWidgetMinimumWidensANarrowCardButNeverPastTheScreen() {
        eq(240, FolderLook.popupWidth(2, 80, 12, 240, 1000), "2 columns (184) with a widget: the 240 minimum wins");
        eq(200, FolderLook.popupWidth(2, 80, 12, 240, 200), "a screen below the minimum wins");
    }

    public static void testNoScreenWidthYieldsZero() {
        eq(0, FolderLook.popupWidth(2, 80, 12, 0, 0), "a screen not laid out (width 0) gives width 0, never negative");
    }

    // icon(folder, folders, general): the folder's own size, else the folders' default, else the general icon size
    public static void testIconSizeInheritsFolderThenFoldersDefaultThenGeneral() {
        eq(56, FolderLook.icon(null, null, 56), "nothing set for folders: the general icon size");
        eq(40, FolderLook.icon(null, 40, 54), "the folders' default wins over the general size");
        eq(64, FolderLook.icon(64, 40, 54), "a folder's own size wins over both");
        eq(64, FolderLook.icon(64, null, 54), "a folder's own size wins with no folders' default too");
    }

    public static void testIconSizeStaysOnTheSliderStepsAndRange() {
        eq(20, FolderLook.icon(null, null, 4), "below the range: the smallest icon size");
        eq(80, FolderLook.icon(120, null, 54), "above the range: the biggest icon size");
        eq(48, FolderLook.icon(46, null, 54), "between two steps: the nearest 4 dp step");
        eq(56, FolderLook.icon(null, null, 54), "an inherited general size lands on the steps too, as the favourites draw it (B3)");
        eq(44, FolderLook.icon(null, 45, 54), "a folders' default off the steps (an old backup) lands on one");
    }

    public static void testCellGrowsWithTheIconAndIsTodays72At40() {
        eq(72, FolderLook.cell(40), "a 40 dp icon keeps the 72 dp cell");
        eq(88, FolderLook.cell(56), "a 16 dp bigger icon makes a 16 dp wider cell");
    }

    // fitIcon(icon, width, columns, padding, cellPadding): the icon, at most what a cell of the card leaves, all in px
    public static void testIconFitsTheCellOfACappedCard() {
        eq(44, FolderLook.fitIcon(44, 388, 5, 14, 2), "room enough: the chosen size");
        eq(50, FolderLook.fitIcon(80, 300, 5, 14, 2), "5 cells of (300 - 2 x 14) / 5 = 54, less 2 x 2: an 80 icon shrinks to 50");
        eq(0, FolderLook.fitIcon(44, 0, 3, 14, 2), "a card not laid out gives 0, never negative");
    }

    // issue 104 (a guard, green today: the rule that makes black work)
    public static void testBlackBackgroundGetsLightText() {
        eq(new FolderLook(0xFF000000, 1, Colors.WHITE), FolderLook.resolve(0xFF000000, null, null, 0, 100, 1, false, false),
                "a black folder background (luminance 0) gets light text at 100 percent");
    }

    // issue 104 (red): the folders' palette is the theme's colours plus black, and is a copy
    public static void testPaletteAddsBlackOnly() {
        int[] accents = {0xFF111111, 0xFF222222, 0xFF333333};
        eq(4, FolderLook.palette(accents).length, "the palette has one more colour than the theme's");
        eq(0xFF000000, FolderLook.palette(accents)[3], "the extra colour is opaque black, last");
        eq(0xFF222222, FolderLook.palette(accents)[1], "the theme's colours keep their order");
        eq(3, accents.length, "the theme's own array is not touched");
    }

    // issue 105 (red; needs resolve(..., lightText, systemDark) and FolderLook.SYSTEM)
    public static void testSystemThemeFollowsSystemNotTextColour() {
        eq(new FolderLook(0xFF201A33, 1, Colors.WHITE), FolderLook.resolve(FolderLook.SYSTEM, null, null, 0, 100, 1, false, true),
                "system dark gives the dark card even with dark text chosen");
        eq(new FolderLook(0xFFFFF8F0, 1, Colors.INK), FolderLook.resolve(FolderLook.SYSTEM, null, null, 0, 100, 1, true, false),
                "system light gives the light card even with light text chosen");
    }

    public static void testAutomaticStillFollowsTextColour() {
        eq(new FolderLook(0xFF201A33, 1, Colors.WHITE), FolderLook.resolve(0, null, null, 0, 100, 1, true, false),
                "Automatic with light text is the dark card whatever the system theme");
        eq(new FolderLook(0xFFFFF8F0, 1, Colors.INK), FolderLook.resolve(0, null, null, 0, 100, 1, false, true),
                "Automatic with dark text is the light card whatever the system theme");
    }

    // issue 106 (red; needs FolderLook.labelSp)
    public static void testLabelSizeDoesNotDependOnColumns() {
        eq(19, FolderLook.labelSp(1), "one column keeps today's 19 sp");
        eq(19, FolderLook.labelSp(2), "two columns use the same size");
        eq(19, FolderLook.labelSp(5), "five columns use the same size");
    }

    // issue 106 (a guard, green today): the cell stays 72 dp at a 40 dp icon and fits the pop-up
    public static void testCellWidthFitsTheLabel() {
        eq(72, FolderLook.cell(40), "a 40 dp icon keeps the 72 dp cell");
        eq(360, FolderLook.popupWidth(5, 72, 0, 0, 360), "five 72 px cells (360) just fit a 360 px screen");
        eq(300, FolderLook.popupWidth(5, 72, 0, 0, 300), "never wider than the screen allows");
    }
}
