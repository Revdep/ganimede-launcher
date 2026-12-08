package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.near;
import static org.ganimede.launcher.Expect.roboto;
import static org.ganimede.launcher.Expect.yes;

import java.util.function.DoubleUnaryOperator;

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
        eq(1100, FolderLook.popupHeight(2000, 2200, false), "content 2000 in 2200 usable: 50 % = 1100");
        eq(500, FolderLook.popupHeight(500, 2200, false), "content under the cap: as tall as its content");
        eq(1100, FolderLook.popupHeight(1100, 2200, false), "content exactly at the cap");
        eq(0, FolderLook.popupHeight(0, 2200, false), "no content: no height");
        eq(0, FolderLook.popupHeight(2000, 0, false), "a window not laid out (usable 0) gives 0, never negative");
        eq(0, FolderLook.popupHeight(-5, 2200, false), "negative content gives 0");
        eq(501, FolderLook.popupHeight(2000, 1001, false), "50 % of 1001 = 500.5, rounded up");
    }

    // The Ganimede button's own pop-up is not a folder: it keeps 60 % and the centre. One function for the height.
    public static void testTheButtonPopupKeepsSixtyPercent() {
        eq(1320, FolderLook.popupHeight(2000, 2200, true), "the button's pop-up: 60 % of 2200 = 1320");
        eq(1100, FolderLook.popupHeight(2000, 2200, false), "a folder: 50 % of 2200 = 1100");
        eq(500, FolderLook.popupHeight(500, 2200, true), "under the cap: its content, for both");
        eq(0, FolderLook.popupHeight(2000, 0, true), "not laid out: 0");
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

    /**
     * Issue 192, the card's margins in the pop-up's window: {top, bottom} in px, the card with Gravity.TOP so that the shift is
     * the top margin alone. popupMargins(windowPx, usablePx, cardPx, marginPx, button): windowPx is the WINDOW's height
     * (the decor view's, as Widgets.java does), not the display metrics' heightPixels; usablePx is the room between the bars as
     * the pop-up's window has it (a keyboard shortens it); the margins sum to 2 * marginPx, so the room the card is measured in
     * (and the height cap) does not move.
     * Issue 197, Specifica 3: a folder's bottom edge stays where a full-height card (the 50 % cap) has it today, whatever the
     * card's height: the line L = t + cap, cap = round(usable / 2), t = (usable - cap) / 2 (integer) + min(round(window / 10),
     * max(0, (usable - cap) / 2 - margin)); the folder's top = max(min(margin, (usable - card) / 2), L - card). Margin 66
     * (24 dp at 2.75), window 2400, usable 2200: cap 1100, t = 550 + 240 = 790, L = 1890 (= 0.75 x 2200 + 0.1 x 2400).
     */
    public static void testPopupMarginsPutTheBottomEdgeOnTheLineWithMarginsThatKeepTheirSum() {
        eq(new int[]{1390, -1258}, FolderLook.popupMargins(2400, 2200, 500, 66, false), "card 500: L 1890 - 500 = 1390; 132 - 1390 = -1258");
        eq(new int[]{790, -658}, FolderLook.popupMargins(2400, 2200, 1100, 66, false), "card 1100 (the cap): where it is today, 790");
        eq(new int[]{1391, -1259}, FolderLook.popupMargins(2410, 2200, 500, 66, false), "an odd drop, 241: L 1891, top 1391, to the pixel");
        eq(new int[]{1390, -1258}, FolderLook.popupMargins(2399, 2200, 500, 66, false), "2399 / 10 = 239.9 rounds to 240: L 1890");
        eq(new int[]{1391, -1259}, FolderLook.popupMargins(2400, 2201, 500, 66, false),
                "usable 2201: cap round(1100.5) = 1101, t = 1100 / 2 + 240 = 790, L 1891, top 1391");
        eq(new int[]{1150, -1018}, FolderLook.popupMargins(0, 2200, 500, 66, false), "a window not laid out: no drop, L = 550 + 1100 = 1650");
    }

    public static void testPopupMarginsStopAtTheMarginBelowTheStatusBar() {
        eq(new int[]{66, 66}, FolderLook.popupMargins(2400, 2200, 1824, 66, false), "card 1824 = L - 66: its top reaches the 24 dp margin");
        eq(new int[]{66, 66}, FolderLook.popupMargins(2400, 2200, 2000, 66, false), "a card taller than L - 66 never goes above the margin");
        eq(new int[]{0, 132}, FolderLook.popupMargins(2400, 2200, 2200, 66, false), "a card as tall as the window: top 0, never negative");
    }

    public static void testPopupMarginsInLandscape() {
        eq(new int[]{350, -218}, FolderLook.popupMargins(1080, 970, 485, 66, false), "1080 window, 970 usable, card 485: c 242 + 108 = 350; bottom edge 835 <= 904");
    }

    public static void testPopupMarginsWithTheKeyboardUp() {
        eq(new int[]{565, -433}, FolderLook.popupMargins(2400, 1300, 650, 66, false), "usable 1300, card 650 (the cap): c 325 + 240 = 565; bottom edge 1215 <= 1234");
        eq(new int[]{415, -283}, FolderLook.popupMargins(2400, 1300, 800, 66, false), "card 800: cap 650, t 325 + 240 = 565, L 1215: top 1215 - 800 = 415");
    }

    public static void testTheButtonPopupStaysCentred() {
        eq(new int[]{440, -308}, FolderLook.popupMargins(2400, 2200, 1320, 66, true), "the button's pop-up, 60 % of 2200: c 440, no drop; sum 132");
        eq(new int[]{850, -718}, FolderLook.popupMargins(2400, 2200, 500, 66, true), "centred, whatever the screen's height");
    }

    public static void testPopupMarginsAlwaysSumToTwiceTheMargin() {
        for (int window : new int[]{0, 1080, 2399, 2400, 2410})
            for (int usable : new int[]{0, 970, 1300, 2200, 2201})
                for (int card : new int[]{0, 485, 650, 1100, 2000, 2200})
                    for (boolean button : new boolean[]{false, true}) {
                        int[] m = FolderLook.popupMargins(window, usable, card, 66, button);
                        eq(132, m[0] + m[1], "window " + window + " usable " + usable + " card " + card + " button " + button + ": the margins' sum");
                    }
    }

    // Issue 197, Specifica 3: the line every folder's bottom edge sits on, popupBottom(windowPx, usablePx, marginPx), px from the
    // top of the usable room: the bottom of a card at the 50 % cap placed as issue 192 places it (formula above testPopupMargins).
    public static void testBottomLineIsWhereAFullHeightCardEndsToday() {
        eq(1890, FolderLook.popupBottom(2400, 2200, 66), "portrait: 550 + 240 + 1100 = 1890, 0.75 x 2200 + 0.1 x 2400");
        eq(835, FolderLook.popupBottom(1080, 970, 66), "landscape: cap 485, 242 + 108 + 485 = 835");
        eq(1215, FolderLook.popupBottom(2400, 1300, 66), "keyboard up: cap 650, 325 + 240 + 650 = 1215");
        eq(534, FolderLook.popupBottom(2400, 600, 66), "little room: cap 300, drop only 150 - 66 = 84: 534 = 600 - 66");
        eq(1650, FolderLook.popupBottom(0, 2200, 66), "a window not laid out: no drop, 550 + 1100");
        eq(0, FolderLook.popupBottom(2400, 0, 66), "usable 0: 0");
    }

    // Specifica 3, the criterion's numbers: usable 2200, window 2400, margin 66; the bottom edge (top + card) stays on 1890.
    public static void testBottomEdgeIsFixed() {
        for (int card : new int[]{300, 600, 1100, 1500, 1824})
            eq(1890, FolderLook.popupMargins(2400, 2200, card, 66, false)[0] + card,
                    "card " + card + ": the bottom edge stays on the line of a full-height card, a short folder is not centred");
        eq(1590, FolderLook.popupMargins(2400, 2200, 300, 66, false)[0], "card 300: top 1890 - 300");
        eq(390, FolderLook.popupMargins(2400, 2200, 1500, 66, false)[0], "more rows: the card grows upward, top 1890 - 1500");
    }

    // Specifica 1 and 7: "Dimensione etichette" is a percent of today's name size, the slider of "App name size (%)"
    // (label_scale): 60-150 in steps of 5, base 100 = today's size, and before 60 the step "nessuno", 0 = no names.
    // labelScale(folder, folders): the folder's own, else the folders' default, else 100; null is "not set".
    public static void testLabelStepNoneHidesNames() {
        eq(0, FolderLook.labelScale(0, null), "the first step, 0, is nessuno: no name");
        eq(100, FolderLook.labelScale(null, null), "untouched: 100 %, today's size");
        eq(60, FolderLook.labelScale(60, null), "the smallest size after nessuno is 60 %, as App name size");
        eq(150, FolderLook.labelScale(150, null), "the biggest is 150 %, as App name size");
        eq(80, FolderLook.labelScale(80, null), "a step is kept");
    }

    public static void testLabelScaleOffTheStepsLandsOnTheNearest() {
        eq(150, FolderLook.labelScale(180, null), "above the scale: 150");
        eq(0, FolderLook.labelScale(-10, null), "below the scale: nessuno");
        eq(0, FolderLook.labelScale(20, null), "20 is nearer to nessuno (0) than to 60");
        eq(60, FolderLook.labelScale(45, null), "45 is nearer to 60 than to nessuno");
        eq(85, FolderLook.labelScale(84, null), "84 lands on the nearest 5 % step, 85");
        eq(110, FolderLook.labelScale(null, 111), "an inherited value lands on the steps too");
    }

    public static void testLabelScaleInheritsFolderThenFoldersDefault() {
        eq(90, FolderLook.labelScale(null, 90), "nothing set for the folder: the folders' default");
        eq(80, FolderLook.labelScale(80, 120), "a folder's own percent wins over the default");
        eq(0, FolderLook.labelScale(null, 0), "nessuno as the folders' default hides every folder's names");
        eq(0, FolderLook.labelScale(0, 120), "a folder's own nessuno wins over a default size");
        eq(100, FolderLook.labelScale(100, 0), "a folder's own size wins over a default nessuno");
    }

    // Specifica 2: "Righe", rows(folder, folders): the folder's own, else the folders' default, else 0 = today's 50 % cap.
    public static void testRowsInheritFolderThenFoldersDefault() {
        eq(0, FolderLook.rows(null, null), "untouched: 0, today's behaviour");
        eq(3, FolderLook.rows(null, 3), "the folders' default");
        eq(5, FolderLook.rows(5, 3), "a folder's own rows win");
        eq(0, FolderLook.rows(0, 3), "a folder's own 0 is today's behaviour for that folder");
        eq(0, FolderLook.rows(-2, null), "a negative value is today's behaviour");
    }

    /**
     * Issue 197 Specifica 1 and 2, from FolderLabelRowsFlow.controlsInSettingsAndPerFolder (rule 27): Settings puts every
     * folder at nessuno (0) and 2 rows; "Customise folder" on Due starts from those values and goes one step up, its own 60 %
     * and 3 rows; Nove, untouched, keeps the folders' values; "Use the defaults" takes Due's own values away (null again).
     */
    public static void testOneFoldersOwnValuesWinOverTheFoldersDefaultsUntilUseTheDefaults() {
        eq(0, FolderLook.labelScale(null, 0), "Customize folder on Due starts from the folders' nessuno");
        eq(2, FolderLook.rows(null, 2), "Customize folder on Due starts from the folders' 2 rows");
        eq(60, FolderLook.labelScale(60, 0), "Due's own 60 %, the step after nessuno, shows its names over the folders' nessuno");
        eq(3, FolderLook.rows(3, 2), "Due's own 3 rows, one more than the folders' 2");
        eq(0, FolderLook.labelScale(null, 0), "Nove, with no value of its own, keeps the folders' nessuno: no names");
        eq(2, FolderLook.rows(null, 2), "Nove, with no value of its own, keeps the folders' 2 rows");
        Integer label = null, rows = null; // Use the defaults removed Due's "label" and "rows"
        eq(0, FolderLook.labelScale(label, 0), "after Use the defaults Due is back at the folders' nessuno");
        eq(2, FolderLook.rows(rows, 2), "after Use the defaults Due is back at the folders' 2 rows");
    }

    /**
     * Specifica 2 and 3: folderHeight(fixedPx, rowPx, maxRows, windowPx, usablePx, marginPx). fixedPx is everything but the
     * apps' rows (title, widgets on top, "Edit pop-up", paddings), rowPx the height of each row of apps in order. With maxRows
     * > 0: fixed + the first maxRows rows, at most the line L less the 24 dp margin (the bottom never moves, the top stops at the
     * margin); maxRows 0: popupHeight of today. Window 2400, usable 2200, margin 66: L 1890, ceiling 1824.
     */
    public static void testRowsSetThePopupHeight() {
        int[] twenty = rows(20, 120);
        eq(560, FolderLook.folderHeight(200, twenty, 3, 2400, 2200, 66), "3 rows of 120 under 200 fixed: 560, the rest scrolls");
        eq(1640, FolderLook.folderHeight(200, twenty, 12, 2400, 2200, 66), "12 rows: 200 + 1440 = 1640 < 1824");
        eq(480, FolderLook.folderHeight(200, new int[]{120, 160, 120, 120}, 2, 2400, 2200, 66),
                "rows of different heights (a name on two lines): 200 + 120 + 160 = 480");
    }

    public static void testRowsBeyondTheAppsShowThemAll() {
        eq(800, FolderLook.folderHeight(200, rows(5, 120), 12, 2400, 2200, 66), "5 rows with 12 allowed: all of them, 800, no scroll");
        eq(300, FolderLook.folderHeight(300, new int[0], 2, 2400, 2200, 66), "no app (the empty message is in fixed): fixed alone");
    }

    public static void testRowsStopAtTheMarginBelowTheStatusBar() {
        eq(1824, FolderLook.folderHeight(200, rows(20, 120), 15, 2400, 2200, 66),
                "15 rows: 2000 > L 1890 - 66 = 1824: 1824, the top on the 24 dp margin");
        eq(1149, FolderLook.folderHeight(200, rows(20, 120), 15, 2400, 1300, 66), "keyboard up: L 1215 - 66 = 1149");
    }

    public static void testDefaultRowsKeepTodaysHalfHeight() {
        eq(1100, FolderLook.folderHeight(200, rows(20, 120), 0, 2400, 2200, 66), "rows 0: 50 % of 2200 = 1100, as today");
        eq(800, FolderLook.folderHeight(200, rows(5, 120), 0, 2400, 2200, 66), "rows 0, short folder: as tall as its content");
    }

    public static void testRowsOfAWindowNotLaidOut() {
        eq(0, FolderLook.folderHeight(200, rows(20, 120), 3, 2400, 0, 66), "usable 0: 0, never negative");
        eq(0, FolderLook.folderHeight(200, rows(20, 120), 0, 2400, 0, 66), "usable 0, default rows: 0");
    }

    private static int[] rows(int n, int px) {
        int[] out = new int[n];
        java.util.Arrays.fill(out, px);
        return out;
    }

    /**
     * Specifica 8: the "Righe" slider goes up to the rows that fit the screen, no fixed 10. maxRows(fixedPx, rowPx, windowPx,
     * usablePx, marginPx): the rows of rowPx that fit, under fixedPx (title, "Edit pop-up", paddings), between the bottom line
     * L (popupBottom) and the 24 dp margin under the status bar: (L - margin - fixed) / row, rounded down, at least 1 (the
     * slider's first row). Window 2400, usable 2200, margin 66: L 1890, room 1824.
     */
    public static void testRowsMaxIsWhatFitsTheScreen() {
        eq(13, FolderLook.maxRows(200, 120, 2400, 2200, 66), "1824 - 200 = 1624: 13 rows of 120 (1560), a 14th (1680) does not fit");
        eq(12, FolderLook.maxRows(200, 132, 2400, 2200, 66), "48 dp rows at 2.75 (132 px): 1624 / 132 = 12.3, 12; more than the old cap of 10");
        eq(15, FolderLook.maxRows(0, 120, 2400, 2200, 66), "nothing fixed: 1824 / 120 = 15.2, 15");
        eq(7, FolderLook.maxRows(200, 120, 2400, 1300, 66), "keyboard up: L 1215, 1149 - 200 = 949, 7 rows");
        eq(4, FolderLook.maxRows(200, 120, 1080, 970, 66), "landscape: L 835, 769 - 200 = 569, 4 rows");
    }

    public static void testRowsMaxShowsEveryRowItAllows() {
        eq(1760, FolderLook.folderHeight(200, rows(20, 120), 13, 2400, 2200, 66), "the last step, 13 rows: 200 + 1560, none cut");
        eq(1824, FolderLook.folderHeight(200, rows(20, 120), 14, 2400, 2200, 66), "one more (1880) would be cut at 1824");
    }

    public static void testRowsMaxKeepsOneStep() {
        eq(1, FolderLook.maxRows(200, 2000, 2400, 2200, 66), "a row taller than the room: still 1, the slider keeps a step");
        eq(1, FolderLook.maxRows(2000, 120, 2400, 2200, 66), "a fixed part taller than the room: 1");
        eq(1, FolderLook.maxRows(200, 0, 2400, 2200, 66), "rows not measured (0 px): 1, no division by zero");
        eq(1, FolderLook.maxRows(200, 120, 2400, 0, 66), "a window not laid out: 1");
    }

    // Issue 212, review items 1 and 2: a folder's sheet takes its Rows limit from its real card, measured as the Home measures
    // it: maxRows(fixedPx, rowPx[], windowPx, usablePx, marginPx), fixedPx all but the apps' rows (title, "Edit pop-up",
    // paddings AND the folder's widgets), rowPx each row of apps in order (names on two lines, a large font). The rows
    // folderHeight shows whole: the largest k, 1..rowPx.length, with fixed + the first k rows within L - margin; at least 1.
    // Window 2400, usable 2200, margin 66: L 1890, room 1824 (as testRowsMaxIsWhatFitsTheScreen).
    public static void testCardRowsMaxCountsRowsOfTheirRealHeight() {
        eq(6, FolderLook.maxRows(200, rows(12, 240), 2400, 2200, 66),
                "names on two lines at 200 % (240 px rows): 200 + 6 x 240 = 1640, a 7th (1880) is cut; a one-line 120 px sample said 13");
        eq(8, FolderLook.maxRows(200, new int[]{120, 240, 120, 240, 120, 240, 120, 240, 240}, 2400, 2200, 66),
                "rows of 120 and 240: 200 + 4 x 120 + 4 x 240 = 1640, the 9th (1880) is cut");
        eq(2, FolderLook.maxRows(200, new int[]{600, 600, 600, 120, 120}, 2400, 2200, 66),
                "the first rows count, in order: 200 + 600 + 600 = 1400, the third (2000) is cut though the last two are short");
    }

    public static void testCardRowsMaxLeavesRoomForTheWidgets() {
        eq(7, FolderLook.maxRows(900, rows(20, 120), 2400, 2200, 66),
                "a 700 px widget over 200 fixed: 900 + 7 x 120 = 1740, an 8th (1860) is cut; without it 13 rows");
        eq(13, FolderLook.maxRows(200, rows(20, 120), 2400, 2200, 66), "the same folder without the widget: 13, as maxRows of one 120 row");
    }

    public static void testCardRowsMaxIsAtMostTheRowsTheFolderHas() {
        eq(5, FolderLook.maxRows(200, rows(5, 120), 2400, 2200, 66), "5 rows, all within 1824 (800): 5, the card has no 6th");
        eq(1, FolderLook.maxRows(300, new int[0], 2400, 2200, 66), "no row of apps: 1, the + keeps a step");
    }

    public static void testCardRowsMaxKeepsOneStep() {
        eq(1, FolderLook.maxRows(200, new int[]{2000, 120}, 2400, 2200, 66), "a first row taller than the room: 1");
        eq(1, FolderLook.maxRows(2000, rows(5, 120), 2400, 2200, 66), "widgets taller than the room: 1");
        eq(1, FolderLook.maxRows(200, rows(5, 120), 2400, 0, 66), "a window not laid out: 1");
    }

    public static void testCardRowsMaxIsWhatFolderHeightShowsWhole() {
        int[][] cards = {rows(12, 240), {120, 240, 120, 240, 120, 240, 120, 240, 240}, {600, 600, 600, 120, 120}, rows(20, 120)};
        int[] fixed = {200, 200, 200, 900};
        for (int c = 0; c < cards.length; c++) {
            int max = FolderLook.maxRows(fixed[c], cards[c], 2400, 2200, 66), content = fixed[c];
            for (int k = 1; k <= max; k++) {
                content += cards[c][k - 1];
                eq(content, FolderLook.folderHeight(fixed[c], cards[c], k, 2400, 2200, 66), "card " + c + ", " + k + " rows of " + max + ": all shown, none cut");
            }
            yes(FolderLook.folderHeight(fixed[c], cards[c], max + 1, 2400, 2200, 66) < content + cards[c][max],
                    "card " + c + ": one row more than " + max + " is cut");
        }
    }

    // Issue 201, Specifica approvata 3, 4, 7, 11, 12: the "Personalizza cartella" sheet in the Fader style. Five tiles, in this
    // order, choose what the column's − / + edits: FolderLook.Knob {OPACITY, COLUMNS, ROWS, LABEL, ICON}, each with its English
    // short name (the screen translates it), the text its tile and the column show, and its step within today's ranges and
    // steps (opacity 0-100 by 1, columns 1-5 by 1, rows 0 = Automatico then 1 up to what fits the screen, labels 0 = nessuno
    // then 60-150 by 5, icons 20-80 by 4). Expected values by hand from the rule; rule 25's folder: opacity 79, 3 columns,
    // rows Automatico, labels 100, icons 44.
    public static void testFaderTilesInTheSpecsOrderWithTheirShortNames() {
        String[] titles = new String[FolderLook.Knob.values().length];
        for (int i = 0; i < titles.length; i++) titles[i] = FolderLook.Knob.values()[i].title;
        eq(new String[]{"Opacity", "Columns", "Rows", "Labels", "Icons"}, titles,
                "five tiles: Opacità, Colonne, Righe, Etichette, Icone, in this order");
    }

    public static void testFaderValueTilesShowTheirValues() {
        eq("79", FolderLook.Knob.OPACITY.shown(79), "opacity 79 shows 79");
        eq("0", FolderLook.Knob.OPACITY.shown(0), "opacity 0 is a number, not a named step");
        eq("3", FolderLook.Knob.COLUMNS.shown(3), "3 columns show 3");
        eq("Auto", FolderLook.Knob.ROWS.shown(0), "rows 0, Automatico, shows the short Auto");
        eq("2", FolderLook.Knob.ROWS.shown(2), "2 rows show 2");
        eq("None", FolderLook.Knob.LABEL.shown(0), "labels 0 keep the named step nessuno");
        eq("100", FolderLook.Knob.LABEL.shown(100), "labels at 100 % show 100");
        eq("44", FolderLook.Knob.ICON.shown(44), "icons 44 dp show 44");
    }

    public static void testResetIsOnlyForIconsOfTheirOwnSize() {
        yes(FolderLook.Knob.ICON.resettable(44), "Icone with the folder's own 44 dp: the reset key is on");
        yes(!FolderLook.Knob.ICON.resettable(null), "Icone inherited from the folders' size: the reset key is off");
        for (FolderLook.Knob k : new FolderLook.Knob[]{FolderLook.Knob.OPACITY, FolderLook.Knob.COLUMNS, FolderLook.Knob.ROWS, FolderLook.Knob.LABEL})
            yes(!k.resettable(44), k + " has no reset, even when the folder has its own icon size");
    }

    public static void testOpacityStepsByOneFromZeroToAHundred() {
        eq(80, FolderLook.Knob.OPACITY.step(79, 1, 6), "79 + 1 = 80");
        eq(78, FolderLook.Knob.OPACITY.step(79, -1, 6), "79 - 1 = 78");
        eq(100, FolderLook.Knob.OPACITY.step(100, 1, 6), "100 stays 100 on +");
        eq(0, FolderLook.Knob.OPACITY.step(0, -1, 6), "0 stays 0 on -");
    }

    public static void testColumnsStepByOneFromOneToFive() {
        eq(4, FolderLook.Knob.COLUMNS.step(3, 1, 6), "3 + 1 = 4");
        eq(5, FolderLook.Knob.COLUMNS.step(5, 1, 6), "5 is the last: a held + stops there");
        eq(1, FolderLook.Knob.COLUMNS.step(1, -1, 6), "1 is the first: a held - stops there");
    }

    public static void testRowsStepFromAutoUpToWhatFitsTheScreen() {
        eq(1, FolderLook.Knob.ROWS.step(0, 1, 6), "Automatico + 1 = 1 row");
        eq(0, FolderLook.Knob.ROWS.step(1, -1, 6), "1 row - 1 = Automatico");
        eq(0, FolderLook.Knob.ROWS.step(0, -1, 6), "Automatico stays on -");
        eq(6, FolderLook.Knob.ROWS.step(6, 1, 6), "6 rows fit this screen: + stays at 6");
        eq(1, FolderLook.Knob.ROWS.step(1, 1, 1), "a screen with room for 1 row: + stays at 1");
    }

    // Issue 212, Specifica approvata 1-8: the number on the Rows tile is what the pop-up draws. In a folder's sheet the rows
    // limit is rowsLimit(apps, columns, screenMax) = max(1, min(screenMax, ceil(apps / columns))), screenMax being maxRows for
    // the current icons, labels and columns; apps counted as appViews does. clampRows(own, limit), after a step of Columns,
    // Icons or Labels: a saved value over the limit comes down to it, 0 (Auto) stays 0, null (no rows of its own, it follows
    // the folders' default) stays null: nothing is saved on the folder. What the tile shows is clampRows(rows(folder, folders),
    // limit), the value Folders.value reads for the Home (review item 7: no second copy of it), 0 Auto. A step of Columns,
    // Icons or Labels lowers the rows (Knob.lowersRows), and so does ↻ "Default size", an Icons change (review item 4). The
    // settings sheet's limit is the screen only, and its sample folder has sampleApps(rows, columns, screenMax) =
    // max(7, min(rows, screenMax) x columns) empty apps (review item 6). Expected values by hand from these rules.
    public static void testRowsLimitIsTheRowsTheAppsFill() {
        eq(6, FolderLook.rowsLimit(12, 2, 8), "12 apps in 2 columns fill 6 rows, under the screen's 8");
        eq(3, FolderLook.rowsLimit(12, 4, 8), "12 apps in 4 columns fill 3 rows");
        eq(4, FolderLook.rowsLimit(7, 2, 8), "7 apps in 2 columns: 3 full rows and a 4th with one app, ceil(3.5) = 4");
        eq(5, FolderLook.rowsLimit(12, 2, 5), "6 rows of apps on a screen with room for 5: 5");
    }

    public static void testRowsLimitKeepsOneStep() {
        eq(1, FolderLook.rowsLimit(0, 3, 8), "a folder without apps: still 1, the + keeps a step");
        eq(1, FolderLook.rowsLimit(12, 2, 0), "a screen not laid out (max 0): 1");
        eq(8, FolderLook.rowsLimit(12, 0, 8), "columns 0 count as resolve's 1 column: 12 rows of apps, the screen's 8, no division by zero");
    }

    public static void testRowsPlusStopsAtTheAppsRows() {
        eq(6, FolderLook.Knob.ROWS.step(5, 1, FolderLook.rowsLimit(12, 2, 8)), "12 apps, 2 columns: 5 + 1 = 6");
        eq(6, FolderLook.Knob.ROWS.step(6, 1, FolderLook.rowsLimit(12, 2, 8)), "12 apps, 2 columns: + stays at 6, not the screen's 8");
        eq(4, FolderLook.Knob.ROWS.step(4, 1, FolderLook.rowsLimit(7, 2, 8)), "7 apps, 2 columns: + stays at 4");
    }

    public static void testColumnsChangeLowersRowsAndNeverRaisesThem() {
        Integer rows = FolderLook.clampRows(6, FolderLook.rowsLimit(12, 4, 8));
        eq(3, rows, "12 apps, Rows 6 at 2 columns, then 4 columns: 3 rows, saved lowered");
        eq(3, FolderLook.clampRows(rows, FolderLook.rowsLimit(12, 2, 8)), "back to 2 columns: still 3, not 6 again");
        eq(2, FolderLook.clampRows(2, 3), "2 rows under a limit of 3 stay 2");
        eq(3, FolderLook.clampRows(3, 3), "on the limit: unchanged");
    }

    public static void testIconsOrLabelsChangeLowersRowsToTheScreen() {
        eq(4, FolderLook.clampRows(6, 4), "bigger icons or labels leave room for 4 rows: a saved 6 becomes 4");
    }

    public static void testAutoRowsStayAuto() {
        eq(0, FolderLook.clampRows(0, 3), "Auto (0) is not a number of rows: it stays Auto");
        eq(0, FolderLook.clampRows(0, 1), "Auto stays Auto under the smallest limit too");
    }

    public static void testInheritedRowsAreNeverSavedOnTheFolder() {
        eq(null, FolderLook.clampRows(null, 3), "no rows of its own (it follows the folders' default): nothing to save, still null");
    }

    public static void testRowsTileShowsWhatThePopupDraws() {
        eq(4, FolderLook.clampRows(FolderLook.rows(null, 6), 4), "inherits the folders' 6 over a limit of 4: the tile shows 4");
        eq(4, FolderLook.clampRows(FolderLook.rows(6, 2), FolderLook.rowsLimit(7, 2, 8)),
                "own 6, apps removed down to 7 in 2 columns (4 rows): the tile shows 4");
        eq(2, FolderLook.clampRows(FolderLook.rows(2, 6), 4), "own 2 under the limit: 2");
        eq(0, FolderLook.clampRows(FolderLook.rows(null, null), 4), "untouched: Auto");
        eq(0, FolderLook.clampRows(FolderLook.rows(0, 6), 4), "own Auto over the folders' 6: Auto");
    }

    public static void testRowsMinusStartsFromWhatTheTileShows() {
        int shown = FolderLook.clampRows(FolderLook.rows(null, 6), 4);
        eq(3, FolderLook.Knob.ROWS.step(shown, -1, 4), "the tile shows 4 (folders' 6, limit 4): - gives 3, not 5");
    }

    public static void testSampleFolderFillsTheChosenRows() {
        eq(12, FolderLook.sampleApps(6, 2, 8), "2 columns x 6 rows (room for 8): 12 apps, the preview shows 6 rows");
        eq(30, FolderLook.sampleApps(6, 5, 8), "5 columns x 6 rows: 30 apps");
        eq(7, FolderLook.sampleApps(0, 4, 8), "Auto: today's 7 apps");
        eq(7, FolderLook.sampleApps(1, 3, 8), "1 row of 3: never fewer than today's 7");
    }

    public static void testSampleFolderStopsAtTheRowsTheScreenShows() {
        eq(40, FolderLook.sampleApps(100, 5, 8), "rows 100 restored from a backup, room for 8 rows of 5: 40 apps, not 500");
        eq(16, FolderLook.sampleApps(9, 2, 8), "9 rows saved, 8 fit: 8 x 2 = 16");
        eq(16, FolderLook.sampleApps(8, 2, 8), "on the screen's 8: 16");
    }

    public static void testColumnsIconsAndLabelsLowerTheRows() {
        yes(FolderLook.Knob.COLUMNS.lowersRows(), "more columns fill fewer rows: a Columns step lowers the saved rows");
        yes(FolderLook.Knob.ICON.lowersRows(), "bigger icons fit fewer rows: an Icons step, and ↻ Default size, lower them");
        yes(FolderLook.Knob.LABEL.lowersRows(), "bigger names fit fewer rows: a Labels step lowers them");
        yes(!FolderLook.Knob.OPACITY.lowersRows(), "opacity does not change a row's height: rows untouched");
        yes(!FolderLook.Knob.ROWS.lowersRows(), "a Rows step is the rows themselves, limited by its own step");
    }

    public static void testSettingsRowsAreLimitedByTheScreenOnly() {
        eq(7, FolderLook.Knob.ROWS.step(6, 1, 8), "settings sheet, 2 columns, 6 rows, room for 8: + goes to 7, the sample does not stop it");
        eq(7, FolderLook.rowsLimit(FolderLook.sampleApps(7, 2, 8), 2, 8), "and the sample then fills the 7 rows the tile says: 14 apps");
    }

    public static void testLabelsStepByFiveWithNessunoBeforeSixty() {
        eq(105, FolderLook.Knob.LABEL.step(100, 1, 6), "100 + 5 = 105");
        eq(95, FolderLook.Knob.LABEL.step(100, -1, 6), "100 - 5 = 95");
        eq(0, FolderLook.Knob.LABEL.step(60, -1, 6), "60 - 1 step is nessuno, 0");
        eq(60, FolderLook.Knob.LABEL.step(0, 1, 6), "nessuno + 1 step is 60, not 5");
        eq(0, FolderLook.Knob.LABEL.step(0, -1, 6), "nessuno stays on -");
        eq(150, FolderLook.Knob.LABEL.step(150, 1, 6), "150 stays on +");
    }

    public static void testIconsStepByFourDpFromTwentyToEighty() {
        eq(48, FolderLook.Knob.ICON.step(44, 1, 6), "44 + 4 = 48");
        eq(40, FolderLook.Knob.ICON.step(44, -1, 6), "44 - 4 = 40");
        eq(80, FolderLook.Knob.ICON.step(80, 1, 6), "80 stays on +");
        eq(20, FolderLook.Knob.ICON.step(20, -1, 6), "20 stays on -");
    }

    // Specifica 4 and 12: tileRows(tiles, widthPx, needPx, gapPx) splits equal tiles into rows: all in one row when each gets at
    // least needPx (its widest label) with gapPx between them, else as many per row as fit, the rows balanced, the longer
    // first (5 at the largest font: 3 + 2). A strip not laid out yet (width 0) keeps one row.
    public static void testFiveTilesStayInOneRowWhenTheyFit() {
        eq(new int[]{5}, FolderLook.tileRows(5, 384, 72, 6), "5 x 72 + 4 x 6 = 384: exactly fits, one row");
    }

    public static void testFiveTilesWrapThreeAndTwoWhenTheyDoNotFit() {
        eq(new int[]{3, 2}, FolderLook.tileRows(5, 383, 72, 6), "1 px short: 4 fit in a row, balanced 3 + 2, not 4 + 1");
        eq(new int[]{3, 2}, FolderLook.tileRows(5, 380, 118, 6), "200 % font: 3 x 118 + 2 x 6 = 366 fits, 4 (490) does not: 3 + 2");
    }

    public static void testNarrowerStripsKeepEveryTileWhole() {
        eq(new int[]{2, 2, 1}, FolderLook.tileRows(5, 250, 118, 6), "2 x 118 + 6 = 242 fits, 3 do not: 2 + 2 + 1");
        eq(new int[]{1, 1, 1, 1, 1}, FolderLook.tileRows(5, 100, 118, 6), "a tile wider than the strip: one per row, never none");
    }

    public static void testTileRowsEdges() {
        eq(new int[]{5}, FolderLook.tileRows(5, 0, 72, 6), "a strip not laid out yet (width 0): one row");
        eq(new int[0], FolderLook.tileRows(0, 384, 72, 6), "no tiles: no rows");
    }

    // Defect list items 3, 5, 8 and 20 (issue 201, Specifica 4 and 12): the tiles stay 64 dp, their texts on one line, whichever
    // is picked, and wrap 3 + 2 at the largest font. FolderLook.tileNeed(names, values, nameWidth, valueWidth, padPx) is the
    // needPx tileRows gets: the widest of every bare name (nameWidth: the 12 sp name) and of every value a tile can show
    // (valueWidth: at the smallest size the value may shrink to), rounded up, plus the tile's padding. The picked tile's "✓ "
    // is not counted: it shrinks that tile's name on its line (fitText) instead of widening every tile. Widths by hand: 10 px a
    // character for a name, 14 for a value.
    private static final java.util.function.ToDoubleFunction<String> NAME = t -> 10 * t.length(), VALUE = t -> 14 * t.length();

    public static void testATileHasRoomForItsBareNameNotTheTick() {
        eq(98, FolderLook.tileNeed(new String[]{"Righe", "Etichette"}, new String[]{"3"}, NAME, VALUE, 8),
                "\"Etichette\", 9 characters = 90 px, + 8 px of padding: \"✓ \" on the picked tile shrinks its name, it does not widen every tile");
    }

    public static void testATileHasRoomForItsWidestValue() {
        eq(106, FolderLook.tileNeed(new String[]{"Righe"}, new String[]{"Auto", "Nessuno"}, NAME, VALUE, 8),
                "\"Nessuno\" = 7 x 14 = 98 px is wider than \"✓ Righe\" = 70 px: 98 + 8");
    }

    public static void testTileNeedRoundsUpToAWholePixel() {
        eq(69, FolderLook.tileNeed(new String[]{"Icone"}, new String[]{"44"}, t -> 60.2, t -> 20, 8),
                "60.2 px of name is 61 whole pixels, + 8");
    }

    public static void testTileNeedOfNoTextsIsThePadding() {
        eq(8, FolderLook.tileNeed(new String[0], new String[0], NAME, VALUE, 8), "nothing to show: only the padding");
    }

    // Defect list item 20 (rule 27: was the rows check of FolderCustomizeFaderFlow.atTheLargestFontTheTilesWrapThreeAndTwo, CI
    // 47498302624: "Righe on the first row", tiles 2 + 2 + 1 in photo 201-font200). Specifica 12: at Android's 200 % font the
    // five tiles wrap 3 + 2 on the 412 dp reference sheet, whose content is 412 - 32 = 380 dp. Android's 200 % table is linear up
    // to 12 sp, so the names (12 sp) and the values at their smallest (12 sp) are 24 dp, measured with the carried Roboto. The
    // "✓" is drawn by a fallback font Roboto lacks, about 0.8 em on the emulator and different on other phones: charged a whole
    // em here, it must not change how many tiles a row holds.
    private static double at24(String text) {
        return text.startsWith("✓") ? 24 + roboto(text.substring(1), 24) : roboto(text, 24);
    }

    public static void testAtTheLargestFontTheFiveTilesWrapThreeAndTwo() {
        String[] names = {"Opacità", "Colonne", "Righe", "Etichette", "Icone"}, values = {"100", "Auto", "Nessuno"};
        int need = FolderLook.tileNeed(names, values, FolderLookTest::at24, FolderLookTest::at24, 8);
        eq(new int[]{3, 2}, FolderLook.tileRows(5, 380, need, 6),
                "at 200 % on a 412 dp phone the tiles go 3 + 2 (3 fit when a tile needs at most (380 - 2 x 6) / 3 = 122.7 dp; it needs " + need + " dp)");
    }

    // Defect list item 19 (rule 27: was a00_theUsersFolderOpensAsTheFaderSheet's "value at 17 sp", CI 47498302624: "expected 17.0
    // but was 17.142857"). Android's autosize rounds its sizes to whole pixels: 17 sp on a 2.625 px/dp phone is 44.625 px, drawn
    // at 45. FolderLook.fitText(sizePx, minPx, widthAt, roomPx) is the size at which a text, widthAt(size) px wide at size px,
    // fits roomPx: sizePx exactly while it fits (or the room is not laid out, 0), else smaller, never under minPx. In px, not in sp:
    // above 12 sp Android's large font scales are not linear (at 200 % 19 sp is 32 dp, not 38), so shrinking the sp would not
    // shrink the text in proportion. wide(w, at) is a text whose width is proportional to its size, w px at size at.
    private static DoubleUnaryOperator wide(double w, double at) { return s -> w * s / at; }

    public static void testATextThatFitsKeepsItsSizeExactly() {
        eq(44.625f, FolderLook.fitText(44.625f, 31.5f, wide(40, 44.625), 100), "17 sp at 2.625 px a dp is 44.625 px: a value 40 px wide in 100 px keeps it, not autosize's whole 45 px");
        eq(44.625f, FolderLook.fitText(44.625f, 31.5f, wide(100, 44.625), 100), "a text exactly as wide as its room fits");
    }

    public static void testATooWideTextShrinksInProportion() {
        near(15f, FolderLook.fitText(17, 12, wide(136, 17), 120), "136 px at 17 in 120 px: 17 x 120 / 136 = 15");
    }

    public static void testATextNeverShrinksUnderItsSmallestSize() {
        eq(12f, FolderLook.fitText(17, 12, wide(340, 17), 120), "17 x 120 / 340 = 6 is under 12: 12");
    }

    public static void testATextOfARoomNotLaidOutKeepsItsSize() {
        eq(17f, FolderLook.fitText(17, 12, wide(40, 17), 0), "room 0, not laid out yet: the designed size");
        eq(17f, FolderLook.fitText(17, 12, s -> 0, 120), "an empty text fits: the designed size");
    }

    // CI 47509103343 (rule 27: was FolderCustomizeFaderFlow.withEtichetteAtNessunoTheTilesStay64dpOnOneLineAndAPickMovesNone,
    // "Colonne picked, Etichette's value ("Nessuno") is on one line expected:<1> but was:<2>"). Shrunk in proportion, the text's
    // width was meant to be the room exactly, but on Android a text's width is not proportional to its size: each glyph's advance
    // is a whole px (hinting) and the line is rounded up to a whole px before it is put on one line (BoringLayout); a fraction over
    // the TextView's width and "Nessuno" breaks in two (maxLines 1 without an ellipsis only hides the second line). So fitText
    // measures the size it gives: widthAt(size) <= roomPx, the largest such size to within a glyph's rounding. By hand: a font
    // of 7 glyphs each 0.5625 em, each advance rounded to a whole px.
    private static final DoubleUnaryOperator HINTED = s -> 7 * Math.round(0.5625 * s);

    public static void testAShrunkTextIsNeverWiderThanItsRoomWhenItsWidthIsNotProportional() {
        float size = FolderLook.fitText(44.625f, 31.5f, HINTED, 164);
        yes(HINTED.applyAsDouble(size) <= 164, "at 44.625 px the text is 7 x 25 = 175 px; in proportion 44.625 x 164 / 175 = 41.82 px"
                + " measures 7 x 24 = 168 px, over the 164 px room: the size given must measure at most 164 px, got " + size + " px = "
                + HINTED.applyAsDouble(size) + " px");
        eq(161.0, HINTED.applyAsDouble(size), "and no smaller than it needs: 7 x 23 = 161 px is the widest under 164 (sizes 40 to 41.77 px), got " + size + " px");
    }

    // The room fitText gets is the px the layout gives a tile's text. FolderLook.tileRoom(rowPx, tiles, gapPx, padPx): LinearLayout
    // splits a row's width among equal weights in whole px, the first tiles rounded down (share = (int) (excess / weights left)),
    // so the narrowest tile is (rowPx - (tiles - 1) x gapPx) / tiles rounded down; less its sides padPx. On the 412 dp reference
    // phone (2.625 px a dp) the sheet is first drawn for the screen less 32 dp, 1080 - 84 = 996 px: 996 - 4 x 16 = 932 px make
    // tiles of 186, 186, 186, 187, 187; inside 2 x 11 px of sides the narrowest text has 164 px, not the average's 186.4 - 22 = 164.4.
    public static void testATilesTextRoomIsTheNarrowestWholePxShareLessItsSides() {
        eq(164, FolderLook.tileRoom(996, 5, 16, 22), "932 px / 5 tiles = 186.4: the first tiles get 186 px, 164 inside their sides");
        eq(164, FolderLook.tileRoom(994, 5, 16, 22), "laid out, 994 px: 930 / 5 = 186 px each, 164 inside");
    }

    // Rule 25's folder at the normal font on the 412 dp sheet: five tiles in one row, each (380 - 4 x 6) / 5 - 8 = 63.2 dp inside
    // its 4 dp sides; at scale 1 17 sp is 17 dp. Roboto measures the values.
    private static final float TILE_ROOM = (380 - 4 * 6) / 5f - 8;

    public static void testTheUsersTileValuesAreExactly17sp() {
        for (String v : new String[]{"79", "3", "Auto", "100", "44"})
            eq(17f, FolderLook.fitText(17, 12, s -> roboto(v, (float) s), TILE_ROOM),
                    "\"" + v + "\" (" + roboto(v, 17) + " dp at 17 sp) fits its " + TILE_ROOM + " dp tile: drawn at 17 sp exactly");
    }

    public static void testNessunoShrinksIntoItsTile() {
        float wide = roboto("Nessuno", 17), size = FolderLook.fitText(17, 12, s -> roboto("Nessuno", (float) s), TILE_ROOM);
        yes(size < 17 && size >= 12, "\"Nessuno\" is " + wide + " dp at 17 sp, wider than the " + TILE_ROOM + " dp tile: between 12 and 17 sp, got " + size);
        yes(roboto("Nessuno", size) <= TILE_ROOM, "and at " + size + " sp it fits the tile on one line: " + roboto("Nessuno", size) + " dp");
    }

    // Defect list item 21 (rule 27: was FolderCustomizeFaderFlow.turningTheHomeLaysTheOpenSheetOutForTheNewWidthOrClosesIt, CI
    // 47498302624: its landscape fixture failed). The Home turns with the sheet open: FolderLook.redraw(drawnPx, widthPx) says
    // whether the sheet is drawn again for its content's new width (tiles, preview and column were sized for drawnPx).
    public static void testTheSheetIsDrawnAgainWhenItsWidthChanges() {
        yes(FolderLook.redraw(883, 380), "drawn for 883 dp in landscape, now 380 dp in portrait: drawn again");
        yes(FolderLook.redraw(380, 883), "and turned back");
    }

    public static void testALayoutAtTheSameWidthDoesNotDrawAgain() {
        yes(!FolderLook.redraw(380, 380), "every draw lays the sheet out again at its width: drawing again then would never end");
    }

    public static void testAWidthNotLaidOutDoesNotDrawAgain() {
        yes(!FolderLook.redraw(380, 0), "width 0: the content is not laid out, or went with the closed sheet");
        yes(!FolderLook.redraw(380, -8), "under 0: a 0 wide content less its 8 dp of sides");
    }

    // Issue 205 (Specifica approvata 1-2): a folder cell's name never breaks inside a word. FolderLook.nameSize(names, widthAt,
    // sizePx, roomPx) is the one size, in px, of every name of a folder whose cells give a name roomPx: sizePx while each name's
    // widest word fits, else the size the hardest name needs for its widest word to fit (measured down, as fitText), never under
    // 60 % of sizePx. FolderLook.wordsFit(name, widthAt, sizePx, roomPx): whether the name's widest word fits at that size; when
    // it does not (below the floor) the name is one line ending in "…". widthAt(text, px) is the text's width in px.
    // The real numbers (issue 205, Pixel 9: 1080 px, 2.625 px a dp): the card is 80 % = 864 px, 14 dp = 37 px of sides each,
    // 790 px for the cells; LinearLayout's whole-px shares make the narrowest of 3 cells 263 px, of 5 cells 158 px, and inside
    // the cell's 2 dp = 5 px sides a name has 253 px (3 columns) or 148 px (5 columns). The name is 19 sp: 84 px at Android's
    // 200 % font (32 dp, the non-linear scale), 49.875 px at 100 %. Widths with the carried Roboto, at 84 px: "Camera" 292.73,
    // "Chrome" 295.52, "Settings" 306.71, "TMoble" 283.50, "Play" 158.85, "Store" 198.27, "Drive" 189.25, "Play Store" 377.96;
    // at 50.4 px (60 % of 84): "Camera" 175.60, "Chrome" 177.28, "Settings" 183.99, "TMoble" 170.07, "Store" 118.94, "Drive"
    // 113.53; at 49.875 px "Settings" is 182.11.
    private static final java.util.function.ToDoubleBiFunction<String, Double> ROBOTO = (t, s) -> roboto(t, s.floatValue());
    private static final String[] PHOTO205 = {"Camera", "Chrome", "Settings", "TMoble", "Play Store", "Drive"};

    public static void testAt200PercentAndThreeColumnsTheFolderShrinksToTheSizeSettingsNeeds() {
        float size = FolderLook.nameSize(PHOTO205, ROBOTO, 84, 253);
        yes(roboto("Settings", size) <= 253, "\"Settings\", 306.71 px at 84 px, must fit its 253 px cell as one word: got "
                + size + " px, where it is " + roboto("Settings", size) + " px");
        yes(size >= 0.99f * 84 * 253 / 306.71f, "and no smaller than it needs: 84 x 253 / 306.71 = 69.29 px, to within a 1 % step, got " + size);
    }

    public static void testEveryNameOfTheFolderSharesTheHardestNamesSize() {
        float folder = FolderLook.nameSize(PHOTO205, ROBOTO, 84, 253);
        yes(folder < 84, "\"Drive\" (189.25 px) fits at 84 px, but the folder's \"Settings\" does not: Drive is drawn at the folder's one size, got " + folder);
        eq(84f, FolderLook.nameSize(new String[]{"Play Store", "Drive"}, ROBOTO, 84, 253),
                "a folder of only \"Play Store\" and \"Drive\" keeps 84 px: \"Play Store\" is 377.96 px but wraps between its words, and its widest, \"Store\", is 198.27");
    }

    public static void testAt200PercentAndThreeColumnsNoNameEndsInAnEllipsis() {
        float size = FolderLook.nameSize(PHOTO205, ROBOTO, 84, 253);
        for (String n : PHOTO205)
            yes(FolderLook.wordsFit(n, ROBOTO, size, 253), "at the folder's " + size + " px every word of \"" + n + "\" fits 253 px: no \"…\"");
    }

    public static void testAt200PercentAndFiveColumnsTheFolderStopsAt60Percent() {
        near(50.4f, FolderLook.nameSize(PHOTO205, ROBOTO, 84, 148),
                "\"Settings\" needs 84 x 148 / 306.71 = 40.53 px in a 148 px cell, under 60 % of 84 = 50.4 px: the floor");
    }

    public static void testAtTheFloorAWordStillTooWideMakesItsNameOneLineWithAnEllipsis() {
        for (String n : new String[]{"Camera", "Chrome", "Settings", "TMoble"})
            yes(!FolderLook.wordsFit(n, ROBOTO, 50.4f, 148), "\"" + n + "\" is wider than 148 px even at 50.4 px (e.g. \"Settings\" 183.99): one line with \"…\"");
        yes(FolderLook.wordsFit("Play Store", ROBOTO, 50.4f, 148), "\"Store\" is 118.94 px at 50.4 px: \"Play Store\" keeps its two whole words");
        yes(FolderLook.wordsFit("Drive", ROBOTO, 50.4f, 148), "\"Drive\" is 113.53 px at 50.4 px: whole");
    }

    public static void testAtTheNormalFontTheNamesKeepTheirSizeExactly() {
        eq(49.875f, FolderLook.nameSize(PHOTO205, ROBOTO, 49.875f, 253),
                "at 100 % 19 sp is 49.875 px and \"Settings\" is 182.11 px, within 253 px: today's size exactly, every name as today");
    }

    public static void testANameSizeIsMeasuredNotOnlyProportional() {
        java.util.function.ToDoubleBiFunction<String, Double> hinted = (t, s) -> t.length() * Math.round(0.5625 * s);
        float size = FolderLook.nameSize(new String[]{"Nessuno"}, hinted, 44.625f, 164);
        eq(161.0, hinted.applyAsDouble("Nessuno", (double) size), "glyphs of whole px (as HINTED above): in proportion 41.82 px"
                + " measures 168 px, over 164; the size must measure the widest under the room, 7 x 23 = 161 px, got " + size + " px");
    }

    public static void testNameSizeEdges() {
        eq(84f, FolderLook.nameSize(PHOTO205, ROBOTO, 84, 0), "cells not laid out yet (room 0): the designed size");
        eq(84f, FolderLook.nameSize(new String[0], ROBOTO, 84, 253), "a folder without apps: the designed size");
        eq(84f, FolderLook.nameSize(new String[]{""}, ROBOTO, 84, 253), "an empty name fits");
        yes(FolderLook.wordsFit("Settings", ROBOTO, 84, 0), "room 0, not laid out: no \"…\" decided yet");
    }

    // Defect 1 (platform review): a word is what the line breaker will not split, not a run between ASCII spaces. Android
    // wraps a name at its line-break opportunities (UAX #14): between CJK ideographs, after a hyphen, at any Unicode space;
    // widestWord takes the widest of those segments, the spaces around it not counted. NAME is 10 px a character.
    public static void testACjkNameWithoutSpacesWrapsBetweenIdeographsAndKeepsTheFolderSize() {
        java.util.function.ToDoubleBiFunction<String, Double> half = (t, s) -> t.length() * s / 2; // a character is half the size wide
        eq(40f, FolderLook.nameSize(new String[]{"\u76f8\u673a\u8bbe\u7f6e\u5e94\u7528"}, half, 40, 100),
                "\"\u76f8\u673a\u8bbe\u7f6e\u5e94\u7528\" is 6 x 20 = 120 px at 40 px but wraps between its ideographs, the widest 20 px, within 100 px: the folder keeps 40 px");
    }

    public static void testAHyphenatedNameBreaksAfterItsHyphens() {
        eq(80.0, FolderLook.widestWord("Wi-Fi-Analyzer", NAME), "\"Wi-Fi-Analyzer\" breaks into \"Wi-\", \"Fi-\", \"Analyzer\": the widest, 8 x 10 px");
        eq(60.0, FolderLook.widestWord("T-Mobile", NAME), "\"T-Mobile\" breaks into \"T-\" and \"Mobile\": 6 x 10 px");
    }

    public static void testUnicodeSpacesSplitANameAndAreNotCounted() {
        eq(100.0, FolderLook.widestWord("Calendario\u3000Foto", NAME), "the ideographic space U+3000 splits: \"Calendario\", 10 x 10 px, without the space");
        eq(100.0, FolderLook.widestWord("Calendario\u2009Foto", NAME), "the thin space U+2009 splits: \"Calendario\", 10 x 10 px, without the space");
        eq(50.0, FolderLook.widestWord("Play Store", NAME), "an ASCII space still splits: \"Store\", 5 x 10 px");
    }

    // Defect 4 (review): one cell room for the icon (fitIcon) and the names (fitNames). FolderLook.cellRoom(widthPx, columns,
    // padPx, cellPadPx): the px inside a cell of a widthPx card in columns, the card's sides padPx each and the cell's cellPadPx
    // each: tileRoom(widthPx - 2 padPx, columns, 0, 2 cellPadPx). Pixel 9: 864 px card, 14 dp = 37 px, 2 dp = 5 px.
    public static void testCellRoomOnThePixel9() {
        eq(253, FolderLook.cellRoom(864, 3, 37, 5), "3 columns: (864 - 2 x 37) / 3 = 263 px a cell, less 2 x 5 = 253");
        eq(148, FolderLook.cellRoom(864, 5, 37, 5), "5 columns: (864 - 2 x 37) / 5 = 158 px a cell, less 2 x 5 = 148");
    }

    public static void testCellRoomOfACardNotLaidOutIsNoRoom() {
        yes(FolderLook.cellRoom(0, 3, 37, 5) <= 0, "a card 0 px wide gives no room, so nameSize decides nothing and fitIcon draws 0");
    }

    // ---- issue 237: one rule for the room in a folder with widgets. X rows of apps is "Rows"' last step; apps' rows and
    // widgets together never pass the height of X rows. FolderLook.freeRoom(windowPx, usablePx, margin, fixedPx, rowPx[],
    // widgetPx[]): popupBottom - margin - fixedPx (the card but its list: title, "Edit pop-up", paddings) - every row - every
    // widget, never negative. Window 2000, usable 1800, margin 48: cap 900, drop min(200, 450 - 48) = 200, popupBottom
    // 450 + 200 + 900 = 1550, tallest card 1502; fixed 200 leaves 1302 for X rows of apps.

    public static void testAppsAndWidgetsTogetherNeverPassTheTallestCard() {
        int[] five = {120, 120, 120, 120, 120};
        eq(302, FolderLook.freeRoom(2000, 1800, 48, 200, five, new int[]{300, 100}),
                "1302 - 5 rows of 120 (600) - widgets 300 and 100 (400): 302 px free, so the 100 px widget can reach 402");
        int[] eleven = {120, 120, 120, 120, 120, 120, 120, 120, 120, 120, 120};
        eq(0, FolderLook.freeRoom(2000, 1800, 48, 200, eleven, new int[0]),
                "11 rows of 120 (1320) already pass 1302: 0, never negative, full for any widget");
        eq(0, FolderLook.freeRoom(2000, 1800, 48, 200, new int[0], new int[]{1302}), "no apps, one widget of 1302: full");
        eq(1302, FolderLook.freeRoom(2000, 1800, 48, 200, new int[0], new int[0]), "an empty folder: the whole room of X rows");
    }

    public static void testTheRoomOfAWindowNotLaidOutIsNone() {
        eq(0, FolderLook.freeRoom(0, 0, 48, 200, new int[0], new int[0]), "usable 0 (not laid out): no room, nothing goes in");
    }

    public static void testAWidgetGoesInOnlyWhereItFitsWhole() {
        eq(false, FolderLook.fits(WidgetPages.HANDLE_MIN_DP, 40), "Add widget with 40 dp free, under the smallest widget (48): the list does not open");
        eq(false, FolderLook.fits(150, 100), "a 150 dp widget tapped in the list with 100 free: refused, never put in shorter");
        eq(true, FolderLook.fits(100, 100), "100 dp in 100 free: accepted");
        eq(false, FolderLook.fits(350, 302), "Move to... a folder with 302 free: a 350 widget stays where it was");
        eq(true, FolderLook.fits(302, 302), "a 302 widget goes");
        eq(false, FolderLook.fits(48, 0), "a folder whose apps fill its X rows (free 0) takes no widget at all");
    }

    public static void testTheFolderHandleStopsAtTheRoomAndSaysSo() {
        // limit: the widget's height plus the folder's free room (dp); full: the finger asked past it ("No more room here")
        eq(new FolderLook.Handle(402, true), FolderLook.handle(500, 402), "500 asked, 402 allowed: stops at 402 and says so");
        eq(new FolderLook.Handle(402, false), FolderLook.handle(402, 402), "exactly at the limit: no message");
        eq(new FolderLook.Handle(100, false), FolderLook.handle(101, 402), "inside the room: on the 4 dp step");
        eq(new FolderLook.Handle(48, false), FolderLook.handle(20, 402), "never under the handle's own 48 dp");
        eq(new FolderLook.Handle(120, true), FolderLook.handle(200, 120),
                "a folder already past X rows (free 0): its 120 dp widget can only get shorter");
    }

    public static void testANewRowOfAppsMustFitOnlyInAFolderWithAWidget() {
        // FolderLook.rowsFit(appsBefore, appsAfter, columns, rowPx, freePx, hasWidgets)
        eq(true, FolderLook.rowsFit(30, 31, 1, 120, 0, false), "a folder of apps only has no limit: it scrolls as today");
        eq(false, FolderLook.rowsFit(4, 5, 1, 120, 100, true), "with a widget, a new 120 px row in 100 free: refused");
        eq(true, FolderLook.rowsFit(4, 6, 1, 120, 240, true), "two new rows of 120 in 240 free: they fit");
        eq(true, FolderLook.rowsFit(4, 5, 3, 120, 0, true), "3 columns, 4 apps to 5: the second row was not full, the height stays");
        eq(false, FolderLook.rowsFit(6, 7, 3, 120, 100, true), "3 columns, 6 apps to 7: a third row, 120 in 100 free");
        eq(true, FolderLook.rowsFit(20, 18, 1, 120, 0, true), "Choose apps that only takes apps out: saved, even past X rows");
    }
}
