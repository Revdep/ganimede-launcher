package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

/**
 * Issue 220: MagnetFrame places its parts again only when the area or the built screen changed, not at every measure (a
 * clock tick, a badge, the player row). "Built" counts refreshAll: it runs for a drawn setting, the dark mode, the 12/24-hour
 * format and a new app list (the alphabet's letters), all of which move the parts; prefChanges alone misses the last two.
 */
public class PlacementKeyTest {
    public static void testPlacementRecomputedOnlyOnAreaOrPrefs() {
        Magnets.Area portrait = new Magnets.Area(412, 915);
        eq(PlacementKey.of(portrait, 5), PlacementKey.of(new Magnets.Area(412, 915), 5), "same area, same build: the boxes are kept");
        yes(!PlacementKey.of(portrait, 5).equals(PlacementKey.of(new Magnets.Area(915, 412), 5)), "rotated: placed again");
        yes(!PlacementKey.of(portrait, 5).equals(PlacementKey.of(new Magnets.Area(412, 891), 5)), "the status bar shown: shorter area");
        yes(!PlacementKey.of(portrait, 5).equals(PlacementKey.of(portrait, 6)), "the screen built again: placed again");
    }
}
