package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

public class FolderLookTest {
    public static void testFolderValuesWinAndMissingValuesUseDefaults() {
        eq(new FolderLook(0xCC112233, 4, Colors.on(0xFF112233)), FolderLook.resolve(0xFF112233, null, 4, 0xFF445566, 80, 2, true),
                "folder colour and columns win while missing opacity uses its default");
        eq(new FolderLook(0x66445566, 2, Colors.on(0xFF445566)), FolderLook.resolve(null, 40, null, 0xFF445566, 80, 2, true),
                "folder opacity wins while missing colour and columns use their defaults");
    }

    public static void testUntouchedFolderUsesAmoledInADarkThemeWithDefaultOpacity() {
        eq(new FolderLook(0xF0000000, FolderLook.DEFAULT_COLUMNS, Colors.WHITE),
                FolderLook.resolve(null, null, null, FolderLook.DEFAULT_BACKGROUND, FolderLook.defaultAlpha(true),
                        FolderLook.DEFAULT_COLUMNS, true),
                "the default automatic background becomes AMOLED, keeping its default opacity");
    }

    public static void testUntouchedFolderUsesWhiteInALightThemeWithDefaultOpacity() {
        eq(new FolderLook(0xF5FFFFFF, FolderLook.DEFAULT_COLUMNS, Colors.INK),
                FolderLook.resolve(null, null, null, FolderLook.DEFAULT_BACKGROUND, FolderLook.defaultAlpha(false),
                        FolderLook.DEFAULT_COLUMNS, false),
                "the default automatic background becomes white, keeping its default opacity");
    }

    public static void testAutomaticAndLegacyOneResolveToAmoledInADarkTheme() {
        for (int automatic : new int[]{0, 1}) { // 1: the "follow system" value of issue 105, now Automatic
            eq(new FolderLook(0xFF000000, 1, Colors.WHITE), FolderLook.resolve(automatic, null, null, 0, 100, 1, true),
                    "both saved automatic values follow dark theme as AMOLED");
        }
    }

    public static void testAutomaticAndLegacyOneResolveToWhiteInALightTheme() {
        for (int automatic : new int[]{0, 1})
            eq(new FolderLook(0xFFFFFFFF, 1, Colors.INK), FolderLook.resolve(automatic, null, null, 0, 100, 1, false),
                    "both saved automatic values follow light theme as pure white");
    }

    public static void testStoredAutomaticValuesAreOneRule() {
        yes(FolderLook.automatic(0), "a stored 0 is Automatic");
        yes(FolderLook.automatic(1), "a stored 1 (the old follow-system value) is Automatic: the tile and the pop-up agree");
        yes(!FolderLook.automatic(0xFF112233), "an opaque colour is not Automatic");
        yes(!FolderLook.automatic(0x01112233), "a colour with any alpha is not Automatic");
    }

    public static void testOpacityIsAppliedToTheResolvedColour() {
        eq(new FolderLook(0x66123456, 2, Colors.on(0xAA123456)), FolderLook.resolve(null, 40, null, 0xAA123456, 80, 2, true),
                "40 percent replaces the colour's old alpha");
        eq(new FolderLook(0x00123456, 2, Colors.on(0xFF123456)), FolderLook.resolve(null, 0, null, 0xFF123456, 80, 2, true),
                "zero percent is transparent");
    }

    public static void testColumnsAreClampedFromOneToFive() {
        eq(1, FolderLook.resolve(null, null, 0, 0, 95, 3, true).columns(), "a folder cannot have fewer than one column");
        eq(5, FolderLook.resolve(null, null, 6, 0, 95, 3, true).columns(), "a folder cannot have more than five columns");
        eq(1, FolderLook.resolve(null, null, null, 0, 95, -2, true).columns(), "the default is clamped at the lower edge too");
        eq(5, FolderLook.resolve(null, null, null, 0, 95, 8, true).columns(), "the default is clamped at the upper edge too");
    }

    public static void testWhiteBackgroundGetsDarkText() {
        eq(Colors.INK, FolderLook.resolve(0xFFF0F0F0, null, null, 0, 100, 1, true).text(),
                "a light folder background gets dark text even when the home text is light");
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

    // fitIcon(icon, width, columns, padding, cellPadding): the icon, at most what a cell of the card leaves, all in px
    public static void testIconFitsTheCellOfACappedCard() {
        eq(44, FolderLook.fitIcon(44, 388, 5, 14, 2), "room enough: the chosen size");
        eq(50, FolderLook.fitIcon(80, 300, 5, 14, 2), "5 cells of (300 - 2 x 14) / 5 = 54, less 2 x 2: an 80 icon shrinks to 50");
        eq(0, FolderLook.fitIcon(44, 0, 3, 14, 2), "a card not laid out gives 0, never negative");
    }

    // issue 104 (a guard, green today: the rule that makes black work)
    public static void testBlackBackgroundGetsLightText() {
        eq(new FolderLook(0xFF000000, 1, Colors.WHITE), FolderLook.resolve(0xFF000000, null, null, 0, 100, 1, false),
                "a black folder background (luminance 0) gets light text at 100 percent");
    }

    // FolderControls prepends Automatic; palette supplies the explicit choices shared with folders.
    public static void testPaletteStartsWithWhiteAmoledAndDarkBlueThenKeepsTheThemeOrder() {
        int[] accents = {0xFF111111, 0xFF222222, 0xFF333333};
        eq(new int[]{0xFFFFFFFF, 0xFF000000, 0xFF201A33, 0xFF111111, 0xFF222222, 0xFF333333}, FolderLook.palette(accents),
                "after Automatic come Bianco, Nero AMOLED, Blu scuro, then the theme colours");
        eq(new int[]{0xFF111111, 0xFF222222, 0xFF333333}, accents, "the theme's array is not touched");
    }

    public static void testListedColoursStayExplicitInEitherThemeAndSavedColoursRemainValid() {
        int[] palette = FolderLook.palette(new int[]{0xFFB9A8F5});
        eq(4, palette.length, "white, AMOLED, dark blue and the theme accent");
        for (boolean dark : new boolean[]{false, true}) {
            for (int color : palette) {
                eq(new FolderLook(color, 1, Colors.on(color)),
                        FolderLook.resolve(color, 100, 1, 0, 100, 1, dark), "an explicit choice never follows Automatic");
                eq(0x80000000 | (color & 0xFFFFFF), FolderLook.resolve(color, 50, 1, 0, 100, 1, dark).color(),
                        "opacity replaces only alpha, retaining the chosen RGB");
            }
            for (int saved : new int[]{0xFF201A33, 0xFFFFF8F0, 0xFF121212, 0xFF000000, 0xFF8AB4F8})
                eq(saved, FolderLook.resolve(saved, 100, 1, 0, 100, 1, dark).color(), "existing explicit colours remain valid");
        }
    }

    // Issue 173 (user, 2026-12-02): every folder pop-up is 80 % of the screen wide, whatever it holds and however many
    // columns it has, and at most 50 % of the usable height tall; past that the apps scroll.
    public static void testPopupHeightIsCapped() {
        eq(1100, FolderLook.popupHeight(2000, 2200), "content 2000 in 2200 usable: 50 % = 1100");
        eq(500, FolderLook.popupHeight(500, 2200), "content under the cap: as tall as its content");
        eq(1100, FolderLook.popupHeight(1100, 2200), "content exactly at the cap");
        eq(0, FolderLook.popupHeight(0, 2200), "no content: no height");
        eq(0, FolderLook.popupHeight(2000, 0), "a window not laid out (usable 0) gives 0, never negative");
        eq(0, FolderLook.popupHeight(-5, 2200), "negative content gives 0");
        eq(501, FolderLook.popupHeight(2000, 1001), "50 % of 1001 = 500.5, rounded up");
    }

    // Issue 192: the pop-up sits 1/10 of the screen's height lower than centred, and never lower than 24 dp above the bar.
    // Screen 2400 px, usable 2200 px, margin 66 px (24 dp at 2.75): centred top = (2200 - card) / 2, room below = top - 66.
    public static void testPopupDropIsATenthOfTheScreen() {
        eq(240, FolderLook.popupDrop(2400, 2200, 500, 66), "card 500: centred 850-1350, 784 px of room: the whole tenth, 240");
        eq(240, FolderLook.popupDrop(2400, 2200, 1100, 66), "card 1100 (the 50 % cap): centred 550-1650, 484 px of room: 240");
        eq(240, FolderLook.popupDrop(2400, 2200, 0, 66), "no card yet: the tenth");
        eq(300, FolderLook.popupDrop(3000, 2200, 500, 66), "a taller screen, 3000 px: 300");
    }

    public static void testPopupDropStopsAtTheBottomMargin() {
        eq(84, FolderLook.popupDrop(2400, 2200, 1900, 66), "card 1900: centred top 150, room below 150 - 66 = 84, less than 240");
        eq(0, FolderLook.popupDrop(2400, 2200, 2068, 66), "card 2068: centred top 66, no room left");
        eq(0, FolderLook.popupDrop(2400, 2200, 2200, 66), "a card as tall as the window: already past the margin, never a negative drop");
    }

    public static void testPopupDropOfAScreenNotLaidOutIsZero() {
        eq(0, FolderLook.popupDrop(0, 2200, 500, 66), "screen 0");
        eq(0, FolderLook.popupDrop(2400, 0, 500, 66), "usable 0");
    }

    public static void testCardWidthIsEightyPercentOfTheScreenWhateverTheContent() {
        eq(864, FolderLook.cardWidth(1080), "80 % of 1080");
        eq(865, FolderLook.cardWidth(1081), "80 % of 1081 = 864.8, rounded");
        eq(0, FolderLook.cardWidth(0), "a screen not laid out gives 0");
    }
}
