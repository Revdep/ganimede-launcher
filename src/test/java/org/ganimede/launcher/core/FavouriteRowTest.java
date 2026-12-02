package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/** How tall a favourite's row is on the home: the icon and its spacing, as in the Settings preview (issue 101). */
public class FavouriteRowTest {
    public static void testTheRowIsTheIconPlusItsSpacing() {
        eq(32, FavouriteRow.rowHeightDp(20, 0), "20 dp icon, no spacing: 10 dp badge room + 20 + 2 dp of the icon cell");
        eq(76, FavouriteRow.rowHeightDp(56, 8), "56 dp icon, 8 dp gap under the badge room: 0 padding + 10 + 56 + 2 + 8");
    }

    public static void testASmallIconIsNotRaisedToTheTouchTarget() {
        eq(38, FavouriteRow.rowHeightDp(20, 6), "6 dp gap under the badge room: 0 padding + 10 + 20 + 2 + 6: the 48 dp target is the hit area's, not the row's height");
    }
}
