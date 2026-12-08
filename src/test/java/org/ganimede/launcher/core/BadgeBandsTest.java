package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.List;

import org.ganimede.launcher.core.BadgeBands.Band;

/** "Colore per numero di notifiche" (issue 161): the badge's colour bands, from 1 up with no maximum, edited without gaps or overlaps. */
public class BadgeBandsTest {
    /** The four default colours of the approved mock (design/ganimede-notifiche.figcraft). */
    private static final int GREEN = 0xFF8AD5A3, YELLOW = 0xFFF3D779, ORANGE = 0xFFF5AD70, RED = 0xFFF28F98;
    private static final int OPEN = BadgeBands.OPEN;

    /** Every number from 1 up falls in exactly one band: the first starts at 1, each "Da" is the "A" before + 1, none is empty, the last is open. */
    private static void noGaps(List<Band> bands, String what) {
        yes(!bands.isEmpty(), what + ": at least one band");
        eq(1, bands.get(0).from(), what + ": the first band starts at 1");
        for (int i = 0; i < bands.size(); i++) {
            Band b = bands.get(i);
            boolean last = i == bands.size() - 1;
            eq(last, b.to() == OPEN, what + ": only the last band is open (\"e oltre\"), band " + i);
            yes(b.to() >= b.from(), what + ": band " + i + " is not empty (" + b.from() + "-" + b.to() + ")");
            if (i > 0) eq(bands.get(i - 1).to() + 1, b.from(), what + ": band " + i + " starts right after the one before");
        }
    }

    public static void testTheDefaultsAreGreenYellowOrangeRed() {
        eq(List.of(new Band(1, 3, GREEN), new Band(4, 8, YELLOW), new Band(9, 12, ORANGE), new Band(13, OPEN, RED)),
                BadgeBands.defaults().list(), "default bands: 1-3 green, 4-8 yellow, 9-12 orange, 13+ red");
    }

    public static void testACountTakesTheColourOfItsBand() {
        BadgeBands d = BadgeBands.defaults();
        eq(GREEN, d.colorFor(1), "1 is green");
        eq(GREEN, d.colorFor(3), "3, the green band's last number");
        eq(YELLOW, d.colorFor(4), "4, the yellow band's first number");
        eq(YELLOW, d.colorFor(8), "8 is yellow");
        eq(ORANGE, d.colorFor(9), "9 is orange");
        eq(ORANGE, d.colorFor(12), "12 is orange");
        eq(RED, d.colorFor(13), "13 is red");
    }

    public static void testTheLastBandHasNoMaximum() {
        BadgeBands d = BadgeBands.defaults();
        eq(RED, d.colorFor(99), "99, the highest count shown as it is");
        eq(RED, d.colorFor(100), "100, shown as 99+");
        eq(RED, d.colorFor(100_000), "far above: still the last band");
    }

    public static void testANewBandIsBornAfterTheLastClosedFourNumbersLater() {
        eq(List.of(new Band(1, 3, GREEN), new Band(4, 8, YELLOW), new Band(9, 12, ORANGE), new Band(13, 16, RED), new Band(17, OPEN, RED)),
                BadgeBands.defaults().add().list(), "+ Aggiungi fascia: 13+ closes at 13-16, the new 17+ takes the last band's red");
    }

    public static void testABandAddedToASingleBandStartsAtFive() {
        BadgeBands one = BadgeBands.defaults().remove(3).remove(2).remove(1);
        eq(List.of(new Band(1, 4, GREEN), new Band(5, OPEN, GREEN)), one.add().list(), "1+ becomes 1-4, the new 5+ takes its green");
    }

    public static void testEveryAddKeepsTheBandsWithoutGaps() {
        BadgeBands b = BadgeBands.defaults();
        for (int i = 0; i < 4; i++) {
            b = b.add();
            noGaps(b.list(), "after " + (i + 1) + " additions");
        }
        eq(new Band(29, OPEN, RED), b.list().get(7), "four additions reach the 8 bands the user allows: 13-16, 17-20, 21-24, 25-28, then 29+");
    }

    public static void testRemovingABandLengthensTheOneBefore() {
        eq(List.of(new Band(1, 8, GREEN), new Band(9, 12, ORANGE), new Band(13, OPEN, RED)),
                BadgeBands.defaults().remove(1).list(), "removing 4-8: the band before reaches 8 (\"La fascia prima si allunga fino a 8\")");
    }

    public static void testRemovingTheLastBandOpensTheOneBefore() {
        eq(List.of(new Band(1, 3, GREEN), new Band(4, 8, YELLOW), new Band(9, OPEN, ORANGE)),
                BadgeBands.defaults().remove(3).list(), "removing 13+: 9-12 becomes 9 and above");
    }

    public static void testRemovingTheFirstBandMakesTheNextStartAtOne() {
        eq(List.of(new Band(1, 8, YELLOW), new Band(9, 12, ORANGE), new Band(13, OPEN, RED)),
                BadgeBands.defaults().remove(0).list(), "removing 1-3: no band before it, the next one covers from 1");
    }

    public static void testTheOnlyBandCannotBeRemoved() {
        BadgeBands one = BadgeBands.defaults().remove(3).remove(2).remove(1);
        eq(List.of(new Band(1, OPEN, GREEN)), one.list(), "three removals leave 1 and above, green");
        eq(List.of(new Band(1, OPEN, GREEN)), one.remove(0).list(), "with one band left the bin does nothing");
    }

    public static void testChangingABandsEndMovesTheNextStart() {
        eq(List.of(new Band(1, 3, GREEN), new Band(4, 10, YELLOW), new Band(11, 12, ORANGE), new Band(13, OPEN, RED)),
                BadgeBands.defaults().setTo(1, 10).list(), "4-8 to 4-10: the next band starts at 11");
        eq(List.of(new Band(1, 3, GREEN), new Band(4, 6, YELLOW), new Band(7, 12, ORANGE), new Band(13, OPEN, RED)),
                BadgeBands.defaults().setTo(1, 6).list(), "4-8 to 4-6: the next band starts at 7");
    }

    public static void testABandCannotEndBeforeItStarts() {
        eq(List.of(new Band(1, 3, GREEN), new Band(4, 4, YELLOW), new Band(5, 12, ORANGE), new Band(13, OPEN, RED)),
                BadgeBands.defaults().setTo(1, 3).list(), "4-8 lowered to 3 stops at 4-4: it would be empty");
    }

    public static void testABandCannotSwallowTheNextOne() {
        eq(List.of(new Band(1, 3, GREEN), new Band(4, 11, YELLOW), new Band(12, 12, ORANGE), new Band(13, OPEN, RED)),
                BadgeBands.defaults().setTo(1, 12).list(), "4-8 raised to 12 stops at 11: 9-12 keeps one number");
    }

    public static void testTheBandBeforeTheLastCanGrowWithoutLimit() {
        eq(List.of(new Band(1, 3, GREEN), new Band(4, 8, YELLOW), new Band(9, 50, ORANGE), new Band(51, OPEN, RED)),
                BadgeBands.defaults().setTo(2, 50).list(), "9-12 to 9-50: the open last band starts at 51");
    }

    public static void testTheLastBandStaysOpen() {
        eq(BadgeBands.defaults().list(), BadgeBands.defaults().setTo(3, 20).list(), "the last band has no \"A\": vale \"e oltre\"");
    }

    public static void testABandTakesTheChosenColour() {
        eq(List.of(new Band(1, 3, GREEN), new Band(4, 8, 0xFF7FB3FF), new Band(9, 12, ORANGE), new Band(13, OPEN, RED)),
                BadgeBands.defaults().setColor(1, 0xFF7FB3FF).list(), "4-8 turned blue, its range unchanged");
    }

    public static void testEditedBandsReadBackTheSame() {
        BadgeBands edited = BadgeBands.defaults().setTo(0, 2).remove(2).add().setColor(1, 0xFFB9A6F2);
        eq(edited.list(), BadgeBands.decode(edited.encode()).list(), "saved and read back: same bands, ranges and colours");
    }

    public static void testNothingSavedReadsAsTheDefaults() {
        eq(BadgeBands.defaults().list(), BadgeBands.decode(null).list(), "a fresh install: the default bands");
    }

    public static void testAGarbledValueReadsAsTheDefaults() {
        for (String bad : new String[]{"", "rosso", "3:zz", ";;;"})
            eq(BadgeBands.defaults().list(), BadgeBands.decode(bad).list(), "a broken saved value \"" + bad + "\": the default bands, no crash");
    }

    // A cap on the bands (issue 161, review of the lot): a hostile backup could hold thousands of bands, one row each in
    // Settings (an ANR). The user chose at most 8 bands (6/12); Add stops there so a saved value always reads back.

    /** n bands as saved: "1:…;2:…;…;+:…", the first n-1 one number wide, the last open. */
    private static String saved(int n) {
        StringBuilder s = new StringBuilder();
        for (int i = 1; i < n; i++) s.append(i).append(":ff8ad5a3;");
        return s.append("+:fff28f98").toString();
    }

    public static void testEightSavedBandsReadBack() {
        eq(8, BadgeBands.decode(saved(8)).list().size(), "8 saved bands, the most there may be: all read back");
        yes(Backup.fits(BadgeLook.BANDS_KEY, saved(8)), "a backup with 8 bands is restored");
    }

    public static void testMoreThanEightSavedBandsReadAsTheDefaults() {
        eq(BadgeBands.defaults().list(), BadgeBands.decode(saved(9)).list(), "9 saved bands: refused, the default bands");
        yes(!Backup.fits(BadgeLook.BANDS_KEY, saved(9)), "a backup with 9 bands is refused");
        yes(!Backup.fits(BadgeLook.BANDS_KEY, saved(9000)), "a hostile backup with 9000 bands is refused");
    }

    public static void testAddStopsAtEightBands() {
        BadgeBands full = BadgeBands.decode(saved(8));
        eq(full.list(), full.add().list(), "8 bands: Add changes nothing, so the bands still read back once saved");
        eq(8, BadgeBands.MAX, "the cap is 8 bands");
    }
}
