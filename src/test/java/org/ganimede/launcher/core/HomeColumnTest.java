package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/** The List column's paddings and start margins, one rule for the home and the Settings preview. */
public class HomeColumnTest {
    public static void testListColumnFromTheStoredOffsets() {
        // home_bottom, clock_offset, line_offset, apps_offset -> end padding, bottom, clock, line, apps start (dp)
        eq(new int[]{72, 64, 40, 40, 58}, HomeColumn.list(64, 40, 40, 40), "defaults: the apps column starts at the zone");
        eq(new int[]{72, 112, 8, 12, 58}, HomeColumn.list(112, 8, 12, 4), "apps clear of the 58 dp edge zone");
    }
}
