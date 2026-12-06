package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/** How tall a favourite's row is on the home: the icon and its spacing, as in the Settings preview (issue 101). */
public class FavouriteRowTest {
    public static void testTheRowIsTheIconPlusItsSpacing() {
        eq(26, FavouriteRow.rowHeightDp(20, 0), "20 dp icon, no spacing: 4 dp badge room + 20 + 2 dp of the icon cell");
        eq(38, FavouriteRow.rowHeightDp(32, 0), "32 dp icon, no spacing: 4 + 32 + 2");
        eq(74, FavouriteRow.rowHeightDp(56, 8), "56 dp icon, 8 dp gap: 4 padding + 4 + 56 + 2 + 8");
    }

    public static void testASmallIconIsNotRaisedToTheTouchTarget() {
        eq(34, FavouriteRow.rowHeightDp(20, 6), "6 dp gap: 2 padding + 4 + 20 + 2 + 6: the 48 dp target is the hit area's, not the row's height");
    }

    public static void testSpacingIncludesTheFourDpOfBadgeRoom() {
        eq(0, FavouriteRow.topPaddingDp(0), "no extra padding without spacing");
        eq(0, FavouriteRow.topPaddingDp(4), "the icon box already holds 4 dp");
        eq(4, FavouriteRow.topPaddingDp(8), "only the rest of the spacing is added above");
    }
}
