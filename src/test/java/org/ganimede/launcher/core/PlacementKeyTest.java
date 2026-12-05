package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.List;

/**
 * Issue 220: MagnetFrame places its parts again only when the area or the built screen changed, not at every measure (a
 * clock tick, a badge, the player row). "Built" counts refreshAll: it runs for a drawn setting, the dark mode, the 12/24-hour
 * format and a new app list, all of which move the parts; prefChanges alone misses the last two. The alphabet's letters
 * are in the key too (lot-perf1, defect 2): issue 219's second read hands them over through refreshList, without a
 * refreshAll, and the alphabet's box is as tall as its letters.
 */
public class PlacementKeyTest {
    /** The emulator's apps' sections (Calendario, Contatti, File, Fotocamera, Impostazioni, Messaggi, Orologio, Telefono). */
    private static final List<String> EMULATOR = List.of("C", "F", "I", "M", "O", "T");

    public static void testPlacementRecomputedOnlyOnAreaOrPrefs() {
        Magnets.Area portrait = new Magnets.Area(412, 915);
        eq(PlacementKey.of(portrait, 5, EMULATOR, true), PlacementKey.of(new Magnets.Area(412, 915), 5, List.of("C", "F", "I", "M", "O", "T"), true),
                "same area, same build, same letters: the boxes are kept");
        yes(!PlacementKey.of(portrait, 5, EMULATOR, true).equals(PlacementKey.of(new Magnets.Area(915, 412), 5, EMULATOR, true)), "rotated: placed again");
        yes(!PlacementKey.of(portrait, 5, EMULATOR, true).equals(PlacementKey.of(new Magnets.Area(412, 891), 5, EMULATOR, true)), "the status bar shown: shorter area");
        yes(!PlacementKey.of(portrait, 5, EMULATOR, true).equals(PlacementKey.of(portrait, 6, EMULATOR, true)), "the screen built again: placed again");
    }

    /**
     * Defect 2, a cold start on the emulator's Home: the column is built once (phase 1), the alphabet holding only its star
     * (no letters, not read); the second read brings the letters with refreshList, no refreshAll. The parts must be placed
     * again, or the alphabet's box stays one star tall and the start arrangement is never saved (m_placed).
     */
    public static void testTheAppsLettersPlaceThePartsAgain() {
        Magnets.Area portrait = new Magnets.Area(412, 915);
        PlacementKey phaseOne = PlacementKey.of(portrait, 0, List.of(), false);
        yes(!phaseOne.equals(PlacementKey.of(portrait, 0, EMULATOR, true)), "the whole list read, same area and build: placed again");
        yes(!PlacementKey.of(portrait, 0, EMULATOR, true).equals(PlacementKey.of(portrait, 0, List.of("C", "F", "I", "M", "O", "T", "Z"), true)),
                "an app installed under a new letter: the alphabet is a row taller");
        yes(!PlacementKey.of(portrait, 0, List.of(), false).equals(PlacementKey.of(portrait, 0, List.of(), true)),
                "every app hidden: no letters, but read now, so placed again and the start is saved with the rows known");
    }
}
