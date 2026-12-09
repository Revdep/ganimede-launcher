package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.near;
import static org.ganimede.launcher.Expect.yes;

import java.util.List;
import java.util.function.IntFunction;

/** Issue 184: the prototype's rules (design/anteprima-magneti.html), worked out by hand. */
public class MagnetsTest {
    private static final Magnets.Area PHONE = new Magnets.Area(412, 900);

    private static Magnets.Box box(String id, int x, int y, int w, int h) { return new Magnets.Box(id, x, y, w, h); }

    public static void testPartsTouchCloserThanFourDpAndTheAlphabetIsNeverSolid() {
        eq(0L, Magnets.contact(box("clock", 0, 0, 10, 10), box("line", 14, 0, 10, 10)), "4 dp apart: free");
        yes(Magnets.contact(box("clock", 0, 0, 10, 10), box("line", 13, 0, 10, 10)) > 0, "3 dp apart: touching");
        eq(0L, Magnets.contact(box("clock", 0, 0, 100, 100), box("alpha", 50, 50, 58, 100)), "the clock may lie on the alphabet");
    }

    public static void testAnEdgeWithinSixDpPullsTheDraggedPart() {
        List<Magnets.Box> parts = List.of(box("clock", 100, 100, 60, 20), box("line", 104, 300, 50, 20));
        Magnets.Drag d = Magnets.drag(parts, parts.get(0), 0, 0, PHONE);
        eq(104, d.at().x(), "start on the line's start, 4 dp away");
        eq(104, d.guideX(), "the guide on that edge");
        eq("line", d.to(), "named in the hint");
        eq(Magnets.NONE, d.guideY(), "nothing in reach up or down");
        Magnets.Drag far = Magnets.drag(List.of(parts.get(0), box("line", 300, 300, 50, 20)), parts.get(0), 0, 0, PHONE);
        eq(100, far.at().x(), "nothing within 6 dp: stays free");
        eq(Magnets.NONE, far.guideX(), "and no guide");
    }

    public static void testANeighbourAlongsideTakesThePartEightDpBeside() {
        List<Magnets.Box> parts = List.of(box("line", 100, 100, 100, 40), box("event", 212, 104, 60, 20));
        Magnets.Drag d = Magnets.drag(parts, parts.get(1), 0, 0, PHONE);
        eq(box("event", 208, 100, 60, 20), d.at(), "8 dp right of the line, top on its top");
        eq(204, d.guideX(), "the guide halfway in the gap");
        eq(List.of(), d.blockers(), "beside is not touching");
    }

    public static void testBothCentresOfTheScreenPull() {
        Magnets.Box b = box("clock", 150, 436, 100, 30);
        Magnets.Drag d = Magnets.drag(List.of(b), b, 0, 0, PHONE);
        eq(156, d.at().x(), "(412 - 100) / 2");
        eq(206, d.guideX(), "the vertical guide in the middle");
        eq(436, d.at().y(), "(900 - 30) / 2 = 435 on the grid");
        eq(450, d.guideY(), "the horizontal guide in the middle");
        eq(Magnets.CENTRE, d.to(), "said as the centre");
    }

    public static void testADropOnAPartLandsOnTheNearestFreePlace() {
        Magnets.Box other = box("line", 100, 100, 100, 100), me = box("clock", 300, 300, 40, 40);
        Magnets.Drag d = Magnets.drag(List.of(other, me), me, -180, -180, PHONE);
        eq(List.of(other), d.blockers(), "the line is hit");
        eq(box("clock", 52, 120, 40, 40), d.land(), "left of the line (68 dp, as near as above it but found first)");
    }

    public static void testNoFreePlaceLeavesThePartWhereItWas() {
        Magnets.Area tiny = new Magnets.Area(120, 120);
        Magnets.Box other = box("line", 4, 4, 112, 112), me = box("clock", 4, 4, 40, 40);
        eq(me, Magnets.drag(List.of(other), me, 0, 0, tiny).land(), "nowhere to go");
    }

    public static void testAChangeIsTakenUnlessItMakesAContactNewOrBigger() {
        Magnets.Box b = box("line", 100, 100, 100, 100);
        List<Magnets.Box> parts = List.of(b);
        Magnets.Box apart = box("clock", 4, 4, 40, 40), deep = box("clock", 80, 80, 40, 40), less = box("clock", 76, 76, 40, 40);
        eq(null, Magnets.refuses(parts, apart, apart.at(8, 4), PHONE), "free to free");
        eq("line", Magnets.refuses(parts, apart, deep, PHONE), "a new contact");
        eq(null, Magnets.refuses(parts, deep, less, PHONE), "out of an overlap: never locked");
        eq("line", Magnets.refuses(parts, less, deep, PHONE), "deeper into it");
        eq(Magnets.BORDER, Magnets.refuses(parts, apart, apart.at(0, 0), PHONE), "past the edge");
        eq(Magnets.BORDER, Magnets.refuses(List.of(), box("apps", 300, 100, 40, 40), box("apps", 320, 100, 40, 40), PHONE),
                "the favourites keep out of the alphabet's 58 dp");
        eq(Magnets.BORDER, Magnets.refuses(List.of(), box("apps", 60, 100, 40, 40), box("apps", 56, 100, 40, 40), PHONE),
                "and out of the opposite gesture zone, 58 dp from the start edge (issue 102)");
        eq(null, Magnets.refuses(List.of(), box("clock", 60, 100, 40, 40), box("clock", 8, 100, 40, 40), PHONE), "the clock may go there");
        eq(null, Magnets.refuses(List.of(), box("line", 300, 100, 40, 40), box("line", 340, 100, 40, 40), PHONE),
                "the line may go over the alphabet's band");
    }

    public static void testSizeGrowsStepByStepAndStopsBeforeANeighbour() {
        Magnets.Box me = box("clock", 100, 100, 40, 40), below = box("line", 100, 200, 100, 20);
        Magnets.Sized s = Magnets.size(List.of(below), me, 40, 120, 40, 160, 4, v -> new int[]{v, v}, PHONE);
        eq(96, s.size(), "96 ends 4 dp above the line, 100 would touch it");
        eq("line", s.stop(), "the blocker is named");
        Magnets.Sized edge = Magnets.size(List.of(), box("clock", 300, 100, 40, 40), 40, 160, 40, 160, 4, v -> new int[]{v, v}, PHONE);
        eq(108, edge.size(), "300 + 108 = 408, the end limit");
        eq(Magnets.BORDER, edge.stop(), "stopped by the edge");
        eq(null, Magnets.size(List.of(), me, 40, 20, 40, 160, 4, v -> new int[]{v, v}, PHONE).stop(), "the minimum is no blocker");
    }

    private static final int[] MINS = {40, 12, 12, 12, 20, 10}, STEPS = {4, 1, 1, 1, 4, 1};

    /** Spec 187 (in place of 184's point 10): the clock and the line side by side at the top, the events under them. */
    public static void testTheStartPutsClockAndLineSideBySideAtTheTopAndKeepsRoomUnderTheFavourites() {
        Magnets.Start s = Magnets.start(new Magnets.Area(411, 866), new int[]{72, 16, 16, 15, 44, 12}, MINS, STEPS,
                (id, size) -> switch (id) {
                    case "clock" -> new int[]{179, 72};
                    case "line" -> new int[]{110, 22};
                    case "event" -> new int[]{189, 67};
                    case "media" -> new int[]{264, 66}; // issue 252: the compact player at 15 sp
                    case "apps" -> new int[]{44, 324};
                    default -> new int[]{58, 330};
                });
        eq(List.of(box("apps", 60, 452, 44, 324), box("media", 74, 376, 264, 66), box("clock", 16, 16, 179, 72),
                box("line", 204, 16, 110, 22), box("event", 16, 96, 189, 67), box("alpha", 353, 388, 58, 330)), s.boxes(),
                "favourites end 90 dp above the bottom (779 on the grid), the player 8 dp above them, centred ((411 − 264 + 1) / 2 = 74,"
                        + " issue 252); the clock at 16, 16, the line 8 dp after it (195 + 8 on the grid), the events 8 dp under the clock;"
                        + " the letters at Wave's place, 0.64 of the height");
    }

    public static void testTheTallestPartButTheFavouritesShrinksUntilAllFit() {
        Magnets.Start s = Magnets.start(new Magnets.Area(411, 480), new int[]{160, 16, 16, 15, 44, 12}, MINS, STEPS,
                (id, size) -> switch (id) {
                    case "clock" -> new int[]{179, size};
                    case "line" -> new int[]{110, 22};
                    case "event" -> new int[]{189, 67};
                    case "media" -> new int[]{297, 48};
                    case "apps" -> new int[]{44, 100};
                    default -> null; // the alphabet is off
                });
        eq(136, s.sizes()[0], "the player is at 236 (favourites 292-392, 8 dp above them): the events under a clock of 140"
                + " start at 164 and end at 231, 5 dp above it; 136 leaves 8");
        eq(box("clock", 16, 16, 179, 136), s.boxes().get(2), "at the top, 16 dp in");
        eq(44, s.sizes()[4], "the favourites keep their size");
    }

    public static void testSettleMovesOnlyAPartThatTouchesOneBeforeIt() {
        List<Magnets.Box> out = Magnets.settle(List.of(box("clock", 24, 100, 200, 100), box("line", 24, 150, 110, 22),
                box("apps", 60, 400, 44, 100)), PHONE);
        eq(box("clock", 24, 100, 200, 100), out.get(0), "the first stays");
        eq(box("line", 24, 208, 110, 22), out.get(1), "the line goes 8 dp under the clock");
        eq(box("apps", 60, 400, 44, 100), out.get(2), "a part apart stays");
    }

    public static void testMoreFavouritesStopShortOfThePartUnderThemAndKeepTheirPlace() {
        List<Magnets.Box> out = Magnets.clip(List.of(box("apps", 24, 100, 44, 400), box("media", 24, 300, 297, 60)), "apps", 48, PHONE);
        eq(box("apps", 24, 100, 44, 196), out.get(0), "296 is 4 dp above the player");
        eq(box("apps", 24, 700, 44, 196), Magnets.clip(List.of(box("apps", 24, 700, 44, 300)), "apps", 48, PHONE).get(0),
                "the bottom limit: 900 - 4 - 700");
        eq(box("apps", 24, 100, 44, 100), Magnets.clip(List.of(box("apps", 24, 100, 44, 100), box("media", 24, 300, 297, 60)), "apps", 48, PHONE).get(0),
                "room enough: unchanged");
    }

    /** Review 184 D3: the alphabet lives in its band at the end edge; only its height moves. */
    public static void testTheAlphabetStaysInItsBand() {
        Magnets.Box alpha = box("alpha", 412 - 58, 300, 58, 300);
        Magnets.Drag d = Magnets.drag(List.of(alpha), alpha, -100, 40, PHONE);
        eq(354, d.at().x(), "dragged sideways it stays in the band");
        eq(340, d.at().y(), "up and down it follows");
        eq(Magnets.BORDER, Magnets.refuses(List.of(), alpha, alpha.at(350, 300), PHONE), "an arrow sideways is refused");
        eq(alpha, Magnets.settle(List.of(alpha), PHONE).get(0), "settled where it is");
    }

    /** Rule 27, CI 47225791910 (was SettingsArrowsFlow's held arrow): held down, the alphabet stops where one step more crosses the bottom limit. */
    public static void testTheAlphabetHeldDownStopsFourDpAboveTheBottom() {
        Magnets.Area a = new Magnets.Area(411, 846);
        Magnets.Box alpha = box("alpha", 353, 460, 58, 157); // 11 rows at 12 sp, at the start
        while (Magnets.refuses(List.of(), alpha, alpha.at(353, alpha.y() + 4), a) == null) alpha = alpha.at(353, alpha.y() + 4);
        eq(684, alpha.y(), "684 + 157 = 841 is inside 846 - 4; 688 + 157 is not");
        eq(Magnets.BORDER, Magnets.refuses(List.of(), alpha, alpha.at(353, 688), a), "one more step is refused by the edge");
    }

    /** Rule 27, CI 47225791910 (was CalendarHomeFlow's 20 sp row): a column that fits keeps the event size the user chose. */
    public static void testTheStartKeepsTheChosenEventSizeWhenTheColumnFits() {
        Magnets.Start s = Magnets.start(new Magnets.Area(411, 846), new int[]{72, 16, 20, 15, 44, 12}, MINS, STEPS,
                (id, size) -> switch (id) {
                    case "clock" -> new int[]{179, 108};
                    case "line" -> new int[]{110, 27};
                    case "event" -> new int[]{Math.round(189 * size / 16f), 3 * ((int) Math.ceil(size * 1.171875) + 8)};
                    case "media" -> new int[]{297, 60};
                    case "apps" -> new int[]{291, 189};
                    default -> null;
                });
        eq(20, s.sizes()[2], "the events keep 20 sp");
        eq(true, s.boxes().stream().allMatch(b -> b.y() >= Magnets.EDGE), "every part starts inside the top limit");
    }

    /**
     * Review 184 D5: on a 360 dp phone every part starts inside its limits, on the grid; issue 252: the player (236 dp there)
     * centred between the alphabet's bands, off the grid.
     */
    public static void testTheStartFitsANarrowPhone() {
        Magnets.Start s = Magnets.start(new Magnets.Area(360, 866), new int[]{72, 16, 16, 15, 44, 12}, MINS, STEPS, (id, size) -> switch (id) {
            case "clock" -> new int[]{179, 72};
            case "line" -> new int[]{110, 22};
            case "event" -> new int[]{189, 67};
            case "media" -> new int[]{236, 66};
            case "apps" -> new int[]{44, 324};
            default -> new int[]{58, 330};
        });
        for (Magnets.Box b : s.boxes()) {
            eq(0, Magnets.outside(b, new Magnets.Area(360, 866)), b.id() + " inside its limits");
            if (!b.id().equals("alpha") && !b.id().equals("media")) eq(0, b.x() % 4, b.id() + " on the grid");
        }
        eq(62, s.boxes().stream().filter(b -> b.id().equals("media")).findFirst().get().x(),
                "(360 − 236 + 1) / 2 = 62: the player centred, 62 dp from each edge");
    }

    /** Review 184 D8: when even the smallest sizes do not fit, the favourites' box takes the room left (its rows scroll). */
    public static void testAStartTooTallShortensTheFavouritesBox() {
        Magnets.Area low = new Magnets.Area(360, 400);
        Magnets.Start s = Magnets.start(low, new int[]{72, 16, 16, 15, 44, 12}, MINS, STEPS, (id, size) -> switch (id) {
            case "clock" -> new int[]{179, size};
            case "line" -> new int[]{110, 22};
            case "event" -> new int[]{160, 67};
            case "media" -> new int[]{297, 48};
            case "apps" -> new int[]{44, 300};
            default -> null;
        });
        for (Magnets.Box b : s.boxes()) eq(0, Magnets.outside(b, low), b.id() + " inside the area: " + s.boxes());
        Magnets.Box apps = s.boxes().get(0);
        eq(312, apps.bottom(), "the favourites still end 87 dp above the bottom (313 on the grid down)");
        eq(40, s.sizes()[0], "the clock went down to its least first");
        eq(true, apps.h() < 300 && apps.h() >= 48, "the favourites' box is shorter: " + apps);
    }

    /**
     * CI 47212109595, shell alphabet and MagnetPreviewFlow.reset: on the emulator (density 2.625, 852 dp of Home area, size 12
     * sp, 12 rows) the letters start where Wave puts them. By hand: text 12 x 2.625 = 31.5 px, row min(37.8, 31.5 x 19/16 =
     * 37.40625) = 37.40625 px = 14.25 dp, column 12 x 14.25 = 171 dp, top max(48, min(0.64 x 852 - 85.5 = 459.78, 852 - 64 -
     * 171 = 617)) = 459.78, on the 4 dp grid 460.
     */
    public static void testTheAlphabetStartsAtWavesOwnPlaceForTheRowsItHas() {
        float d = 2.625f;
        int rows = 12;
        Magnets.Start s = Magnets.start(new Magnets.Area(411, 852), new int[]{72, 16, 16, 15, 44, 12}, MINS, STEPS,
                (id, size) -> id.equals("alpha")
                        ? new int[]{Magnets.BAND, (int) Math.ceil(Wave.geometry(rows, size * d, 852 * d, d)[1] * rows / d)} : null);
        eq(box("alpha", 353, 460, 58, 171), s.boxes().get(0), "12 rows: the column Wave draws, 171 dp tall, from 460");
    }

    /** CI 47212109595, MediaBrickFlow: an arrow moves the whole box by 4 dp, its width stays, nothing else moves. */
    public static void testAnArrowMovesTheWholePlayerBoxByFourDpAndNothingElse() {
        Magnets.Box media = box("media", 24, 400, 297, 48), line = box("line", 24, 300, 110, 22);
        List<Magnets.Box> parts = List.of(line, media);
        Magnets.Box right = media.at(media.x() + Magnets.GRID, media.y()), down = media.at(media.x(), media.y() + Magnets.GRID);
        eq(null, Magnets.refuses(parts, media, right, PHONE), "4 dp right: free");
        eq(null, Magnets.refuses(parts, media, down, PHONE), "4 dp down: free");
        eq(box("media", 28, 400, 297, 48), right, "the x moved by 4 and the width is the same 297");
        eq(box("media", 24, 404, 297, 48), down, "the y moved by 4 and the height is the same");
        eq(box("line", 24, 300, 110, 22), parts.get(0), "the other part stays");
    }

    /**
     * CI 47212109595, CalendarBrickFlow: the events saved 400 dp above the area are drawn at the 4 dp edge, and drawing
     * that again (the Home after the preview) leaves them there.
     */
    public static void testAPartSavedAboveTheAreaIsDrawnAtTheEdgeAndStaysThere() {
        List<Magnets.Box> once = Magnets.settle(List.of(box("event", 24, -400, 189, 67)), PHONE);
        eq(List.of(box("event", 24, 4, 189, 67)), once, "top at the 4 dp edge, x kept");
        eq(once, Magnets.settle(once, PHONE), "settled once is settled: the Home draws what the preview drew");
    }

    /**
     * CI 47212109595, shell alphabet and MagnetPreviewFlow.reset: the Home saved m_alpha_y 532, Reset gives 460. The Home
     * area there is 843 to 846 dp and the apps make 11 rows; the start was saved at the first layout, before the apps were
     * read, when the alphabet is the star alone. 1 row: 0.64 x 846 - 15 / 2 = 533.94, 532 on the grid; 11 rows (157 dp):
     * 462.94, 460. So the start is saved only once the rows are known, and only in a portrait area.
     */
    public static void testTheStartIsSavedOnlyOnceTheAlphabetsRowsAreKnown() {
        float d = 2.625f;
        for (int[] rowsAndY : new int[][]{{1, 532}, {11, 460}}) {
            int rows = rowsAndY[0];
            Magnets.Start s = Magnets.start(new Magnets.Area(411, 846), new int[]{72, 16, 16, 15, 44, 12}, MINS, STEPS,
                    (id, size) -> id.equals("alpha")
                            ? new int[]{Magnets.BAND, (int) Math.ceil(Wave.geometry(rows, size * d, 846 * d, d)[1] * rows / d)} : null);
            eq(rowsAndY[1], s.boxes().get(0).y(), rows + " rows: the letters' top");
        }
        Magnets.Area portrait = new Magnets.Area(411, 846);
        eq(false, Magnets.keepsStart(portrait, false), "the apps not read yet: the star alone is not the alphabet");
        eq(true, Magnets.keepsStart(portrait, true), "the rows known: the start is saved");
        eq(false, Magnets.keepsStart(new Magnets.Area(846, 411), true), "a landscape area only draws it");
    }

    /**
     * Issue 062, defect 3: while a finger holds a pulled size in Customize (drawn, not saved), a layout that would save the
     * start arrangement (the start never saved yet) only draws: it would save the held size, a second write that a
     * cancelled pull could not take back. The lift saves it, with the places drawn (MagnetFrame.keep).
     */
    public static void testTheStartIsNotSavedWhileAFingerHoldsASize() {
        Magnets.Area portrait = new Magnets.Area(411, 846);
        eq(false, Magnets.keepsStart(portrait, true, true), "a size held under the finger, rows known, portrait: the layout only draws");
        eq(true, Magnets.keepsStart(portrait, true, false), "nothing held: the start is saved as before");
    }

    /**
     * Giro 3, defect 2: Date and weather at x 256 · y 16, 22 sp on 411 dp (the user's screenshot): 110 * 22 / 16 = 151 dp wide,
     * so its end is 407 = 411 - 4, flush to the end limit. The arrows down, left and up each take 4 dp and go no further
     * out of the limits (spec 5: the editor never locks), so none is refused; only right (a step further out) is.
     */
    public static void testTheLineAtTheTopEdgeAt22SpIsFreeToStepAwayFromTheEdge() {
        Magnets.Area area = new Magnets.Area(411, 860);
        Magnets.Box line = box("line", 256, 16, 151, 31);
        List<Magnets.Box> parts = List.of(line);
        eq(null, Magnets.refuses(parts, line, line.at(256, 20), area), "a step down");
        eq(null, Magnets.refuses(parts, line, line.at(252, 16), area), "a step left");
        eq(null, Magnets.refuses(parts, line, line.at(256, 12), area), "a step up");
        eq(Magnets.BORDER, Magnets.refuses(parts, line, line.at(260, 16), area), "right goes 4 dp past the end limit");
        Magnets.Box over = box("line", 256, 4, 155, 31); // 4 dp over the end limit and touching the top limit
        eq(null, Magnets.refuses(parts, over, over.at(256, 8), area), "touching the top and over the end: down is taken");
        eq(null, Magnets.refuses(parts, over, over.at(252, 4), area), "left is taken");
    }

    /**
     * Giro 3, defect 2 ("rimangono incollati"), the user's screenshot in Home dp: Date and weather at x 256 · y 16, 151 x 31,
     * in a preview shrunk to 0.39. The handle's 48 dp touch area is 61.5 dp of the Home each way from its centre, which
     * the top and end edges push in to (349.4, 61.5): it covered x 288-411 · y 0-123, four fifths of the line, so a drag
     * there pulled the size ("+" at the end limit: «Bloccato: bordo dello schermo.») and the part never moved. On a part
     * only the drawn dot (20 dp) takes the handle; off every part its whole touch area does.
     */
    public static void testOnAPartOnlyTheHandlesDotTakesTheFinger() {
        float cx = 349.4f, cy = 61.5f, half = 61.5f, dot = 20;
        eq(false, Magnets.grips(330 - cx, 31 - cy, half, dot, true), "on the line, inside the touch area: the line is dragged");
        eq(true, Magnets.grips(349 - cx, 45 - cy, half, dot, true), "on the line where the dot is drawn: the handle");
        eq(true, Magnets.grips(380 - cx, 100 - cy, half, dot, false), "under the line, on no part: the handle's 48 dp");
        eq(false, Magnets.grips(200 - cx, 31 - cy, half, dot, false), "outside the touch area: not the handle");
    }

    /**
     * Issue 187, rule 25: the user's Home (img/187-1.png, 187-2.png), in the wizard's Clock step. A 1080 x 2424 px phone at
     * 2.625: 411 dp wide, about 860 dp of Home area inside the bars. Default font, size 72: the Overlap clock is 104 x 72 / 70
     * = 107 dp tall and about 152 wide (01:38 draws 129 dp in 187-2, the widest minute of the week a little more); Day of
     * week is 140 x 72 / 70 = 144 tall and about 240 wide (FRI draws 199 dp in 187-1). The line at 16 sp is 110 x 28, the
     * events 189 x 82 (three rows), the player 264 x 66 (issue 252), five favourites with names 291 x 315 (rows of 63 dp).
     * Spec 187: the clock and the line side by side at the top, 16 dp from the edges, 8 dp apart; the events under the pair;
     * the player and the favourites as before, 87 dp free under them. Choosing Day of week, the clock keeps its place at the
     * largest size whose box touches nothing: its end must stay 8 dp short of the line at 176, so 240 x s / 72 <= 152, s =
     * 44 on the 4 dp steps (147 x 88). Nothing else moves; before, the clock stayed 72 and the parts it hit were pushed
     * away (the favourites ended above the clock).
     */
    public static void testTheUsersHomeKeepsItsPlacesWhenTheClockBecomesDayOfWeek() {
        Magnets.Area phone = new Magnets.Area(411, 860);
        java.util.function.IntFunction<int[]> overlap = s -> new int[]{Math.round(152 * s / 72f), (int) Math.ceil(104 * s / 70f)},
                dayOfWeek = s -> new int[]{Math.round(240 * s / 72f), (int) Math.ceil(140 * s / 70f)};
        Magnets.Start s = Magnets.start(phone, new int[]{72, 16, 16, 15, 44, 12}, MINS, STEPS, (id, size) -> switch (id) {
            case "clock" -> overlap.apply(size);
            case "line" -> new int[]{110, 28};
            case "event" -> new int[]{189, 82};
            case "media" -> new int[]{264, 66}; // issue 252: the compact player at 15 sp
            case "apps" -> new int[]{291, 315};
            default -> new int[]{58, 342};
        });
        List<Magnets.Box> start = s.boxes().stream().filter(b -> !b.id().equals("alpha")).toList();
        eq(List.of(box("apps", 60, 456, 291, 315), box("media", 74, 380, 264, 66), box("clock", 16, 16, 152, 107),
                box("line", 176, 16, 110, 28), box("event", 16, 132, 189, 82)), start,
                "the clock at 16, 16; the line 8 dp after it (168 + 8); the events 8 dp under the clock (123 + 8 on the grid); the player"
                        + " (centred, issue 252: 74) and the favourites at the bottom, 89 dp free");

        Magnets.Box clock = start.get(2);
        List<Magnets.Box> others = start.stream().filter(b -> !b.id().equals("clock")).toList();
        int size = Magnets.fit(others, clock, 72, 40, 4, dayOfWeek, phone);
        eq(44, size, "Day of week shrinks to 44: 147 wide ends at 163, 13 dp short of the line; 48 (160 wide) would touch it");
        int[] f = dayOfWeek.apply(size == -1 ? 72 : size);
        List<Magnets.Box> after = new java.util.ArrayList<>(others);
        after.add(0, clock.sized(f[0], f[1]));
        List<Magnets.Box> drawn = Magnets.settle(after, phone);
        eq(box("clock", 16, 16, 147, 88), drawn.get(0), "the clock keeps its place");
        eq(others, drawn.subList(1, drawn.size()), "and no other part moves");
    }

    /** Spec 218 on the user's 187 Home: the minutes' row must clear the events below the clock. */
    public static void testTheUsersHomeFitsBig3ByItsTwoLineBox() {
        Magnets.Area phone = new Magnets.Area(411, 860);
        Magnets.Box clock = box("clock", 16, 16, 152, 107);
        List<Magnets.Box> others = List.of(box("line", 176, 16, 110, 28), box("event", 16, 132, 189, 82),
                box("media", 16, 400, 297, 46), box("apps", 60, 456, 291, 315));
        // A 72 dp wide row: the measured footprint is narrow enough beside the line, but both rows count in its height.
        java.util.function.IntFunction<int[]> big3 = size -> new int[]{size, ClockText.timeRows("big3") * size};
        Magnets.Restyled fit = Magnets.restyle(others, clock, 72, 0, 40, 4, big3, phone);
        eq(new Magnets.Restyled(52, 72), fit, "52: bottom 120, gap 12; 56: bottom 128, only 4 from the events");
        int[] measured = big3.apply(fit.size());
        List<Magnets.Box> placed = new java.util.ArrayList<>();
        placed.add(clock.sized(measured[0], measured[1]));
        placed.addAll(others);
        List<Magnets.Box> settled = Magnets.settle(placed, phone);
        eq(box("clock", 16, 16, 52, 104), settled.get(0), "the complete two-line box stays at the user's position");
        eq(others, settled.subList(1, settled.size()), "the other parts keep their places");
        near(0.5f, ClockFit.scale(52, 52, measured[1], 52), "half-height room fits the entire two-line drawing");
    }

    /** Spec 187 point 1: when even the smallest size touches a part, the size stays and the others make room (settle). */
    public static void testAClockStyleThatFitsNowhereKeepsItsSizeAndTheOthersMakeRoom() {
        Magnets.Box clock = box("clock", 16, 16, 100, 100), line = box("line", 56, 16, 110, 28);
        eq(-1, Magnets.fit(List.of(line), clock, 72, 40, 4, s -> new int[]{s, s}, PHONE), "40 wide ends at 56: no gap to the line");
        List<Magnets.Box> drawn = Magnets.settle(List.of(box("clock", 16, 16, 72, 72), line), PHONE);
        eq(box("clock", 16, 16, 72, 72), drawn.get(0), "the clock stays");
        yes(Magnets.blockers(drawn, drawn.get(0)).isEmpty(), "the line made room: " + drawn);
        eq(72, Magnets.fit(List.of(box("line", 200, 16, 110, 28)), clock, 72, 40, 4, s -> new int[]{s, s}, PHONE),
                "a style that fits keeps its size: the clock only shrinks");
    }

    /** Spec 187 point 2: a clock too wide for the line beside it starts one step smaller at a time until the line fits. */
    public static void testTheStartShrinksAWideClockUntilTheLineFitsBesideIt() {
        Magnets.Start s = Magnets.start(new Magnets.Area(411, 866), new int[]{72, 16, 16, 15, 44, 12}, MINS, STEPS, (id, size) -> switch (id) {
            case "clock" -> new int[]{Math.round(380 * size / 72f), size};
            case "line" -> new int[]{110, 22};
            default -> null;
        });
        eq(48, s.sizes()[0], "52 is 274 wide: the line at 300 (298 on the grid) would end at 410, past 411 - 16 = 395");
        eq(List.of(box("clock", 16, 16, 253, 48), box("line", 280, 16, 110, 22)), s.boxes(), "48 is 253 wide: the line at 277 on the grid 280, side by side");
    }

    /** lot-1205c point 2, spec 187 point 7: Overlap 72, Day of week shrinks it to 44 to keep its place, back to Overlap it is 72 again. */
    public static void testTheClockTakesBackTheChosenSizeWhenTheStyleAllowsIt() {
        Magnets.Area phone = new Magnets.Area(411, 860);
        java.util.function.IntFunction<int[]> overlap = s -> new int[]{Math.round(152 * s / 72f), (int) Math.ceil(104 * s / 70f)},
                dayOfWeek = s -> new int[]{Math.round(240 * s / 72f), (int) Math.ceil(140 * s / 70f)};
        List<Magnets.Box> others = List.of(box("apps", 60, 456, 291, 315), box("media", 74, 380, 264, 66),
                box("line", 176, 16, 110, 28), box("event", 16, 132, 189, 82)); // the user's start (test above)
        Magnets.Box clock = box("clock", 16, 16, 0, 0);
        Magnets.Restyled day = Magnets.restyle(others, clock, 72, 0, 40, 4, dayOfWeek, phone);
        eq(new Magnets.Restyled(44, 72), day, "Day of week at 44 keeps the place; the 72 chosen is remembered");
        eq(new Magnets.Restyled(72, 72), Magnets.restyle(others, clock, day.size(), day.chosen(), 40, 4, overlap, phone),
                "back to Overlap: from the chosen 72, which fits again (152 wide ends at 168, 8 dp before the line)");
        eq(new Magnets.Restyled(72, 72), Magnets.restyle(List.of(box("line", 56, 16, 110, 28)), clock, 44, 72, 40, 4,
                s -> new int[]{s, s}, PHONE), "a style that fits nowhere takes the chosen size, and the others make room (settle)");
    }

    /** lot-1205c point 12, spec 187 point 4: the clock shrunk to keep its place stays 8 dp from its neighbours, not 4. */
    public static void testAClockThatKeepsItsPlaceStaysEightDpFromItsNeighbours() {
        eq(68, Magnets.fit(List.of(box("line", 92, 16, 110, 28)), box("clock", 16, 16, 0, 0), 72, 40, 4, s -> new int[]{s, s}, PHONE),
                "72 ends at 88, 4 dp before the line; 68 ends at 84, 8 dp before it");
    }

    /** lot-1205c point 11, spec 187 point 4: the line beside the clock ends 16 dp from the end edge, not 4. */
    public static void testTheLineBesideTheClockEndsSixteenDpFromTheEdge() {
        Magnets.Start s = Magnets.start(new Magnets.Area(411, 866), new int[]{72, 16, 16, 15, 44, 12}, MINS, STEPS, (id, size) -> switch (id) {
            case "clock" -> new int[]{Math.round(268 * size / 72f), size};
            case "line" -> new int[]{110, 22};
            default -> null;
        });
        eq(68, s.sizes()[0], "72 is 268 wide: the line at 292 would end at 402, past 411 - 16 = 395");
        eq(List.of(box("clock", 16, 16, 253, 68), box("line", 280, 16, 110, 22)), s.boxes(), "68 is 253 wide: the line at 277, 280 on the grid, ends at 390");
    }

    /** lot-1205c point 10: when the line fits beside not even the smallest clock, the clock keeps its start size and the line goes under it. */
    public static void testALineThatFitsBesideNoClockLeavesTheClockItsSize() {
        Magnets.Start s = Magnets.start(new Magnets.Area(411, 866), new int[]{72, 16, 16, 15, 44, 12}, MINS, STEPS, (id, size) -> switch (id) {
            case "clock" -> new int[]{Math.round(380 * size / 72f), size};
            case "line" -> new int[]{300, 22};
            default -> null;
        });
        eq(72, s.sizes()[0], "at 40 the clock is 211 wide: the line at 236 would end at 536; no size helps, so none is lost");
        eq(List.of(box("clock", 16, 16, 380, 72), box("line", 16, 96, 300, 22)), s.boxes(), "the line 8 dp under the clock (88 + 8)");
    }

    /**
     * CI 47546924467, SettingsArrowsFlow.clockArrowsClickRepeatAndDisplayTheMemoryValue (rule 27): from its start place 16
     * dp from the top (spec 187 point 4) the clock's up arrow takes three 4 dp steps, to the 4 dp edge, and no more (the
     * test held it for at least three more from 8); down it steps freely. Its sheet's value = memory stays UI in the
     * line's, the favourites' and the alphabet's tests.
     */
    public static void testTheClocksUpArrowStepsFourDpFromItsStartPlaceToTheEdge() {
        Magnets.Area a = new Magnets.Area(411, 866);
        Magnets.Box clock = box("clock", 16, 16, 179, 72);
        List<Magnets.Box> parts = List.of(clock, box("line", 204, 16, 110, 22), box("apps", 60, 452, 44, 324), box("alpha", 353, 388, 58, 330));
        Magnets.Box at = clock;
        for (int y : new int[]{12, 8, 4}) {
            Magnets.Box up = at.at(at.x(), at.y() - Magnets.GRID);
            eq(null, Magnets.refuses(parts, at, up, a), "up to y " + y);
            eq(y, up.y(), "one 4 dp step");
            at = up;
        }
        eq(Magnets.BORDER, Magnets.refuses(parts, at, at.at(at.x(), 0), a), "past the 4 dp edge: refused");
        eq(null, Magnets.refuses(parts, clock, clock.at(16, 20), a), "down from the start: free");
    }
    /**
     * Issue 223: the user's x4/y192 player resizes through both editor controls. 252 D2, the compact player's box on 411 dp:
     * at 12 sp the group 250 × 63 (14.4 + 48 = 62.4), at 24 sp the room's 287 × 72 (71.75); the music apps' row 48 at 12 sp
     * (44.8, never under 48) and 90 at 24 sp (89.6).
     */
    public static void testPlayerSizePushesAndPullsOnlyThePiecesBelow() {
        Bricks.Spec s = Bricks.find("media");
        Magnets.Area phone = new Magnets.Area(411, 1000);
        for (boolean music : new boolean[]{false, true}) {
            int minHeight = music ? 63 + 48 : 63, maxHeight = music ? 72 + 90 : 72;
            Magnets.Box player = box("media", 4, 192, 250, minHeight);
            List<Magnets.Box> before = List.of(box("clock", 16, 16, 152, 100), player,
                    box("apps", 60, player.bottom() + 8, 284, 256),
                    box("event", 16, 700, 189, 81), box("alpha", 353, 388, 58, 330));
            Magnets.Sized grown = Magnets.size(before, player, s.smin(), s.smax(), s.smin(), s.smax(), s.sstep(),
                    size -> playerFoot(phone, size, music), phone);
            eq(s.smax(), grown.size(), "both green handle and +/- can grow past favourites below");
            eq(null, grown.stop(), "lower pieces are moved rather than blocking player growth");
            eq(player.sized(287, maxHeight), grown.box(), "scaled measured height, x4 y192 stays anchored");
            List<Magnets.Box> after = Magnets.reflow(before, "media", grown.box().h(), phone);
            eq(before.get(0), after.get(0), "clock above stays fixed");
            eq(before.get(2).at(60, before.get(2).y() + maxHeight - minHeight), after.get(2), "favourites pushed by exact height delta");
            eq(before.get(3).at(16, 700 + maxHeight - minHeight), after.get(3), "all lower solid pieces move");
            eq(before.get(4), after.get(4), "alphabet stays independent");
            Magnets.Sized shrunk = Magnets.size(after, grown.box(), s.smax(), s.smin(), s.smin(), s.smax(), s.sstep(),
                    size -> playerFoot(phone, size, music), phone);
            eq(s.smin(), shrunk.size(), "shrinking reaches minimum");
            eq(before, Magnets.reflow(after, "media", shrunk.box().h(), phone), "shrinking pulls every lower piece back");
        }
    }

    public static void testPlayerResizesAtTheScreenBottomWithoutLosingItsAnchor() {
        Magnets.Area phone = new Magnets.Area(411, 860);
        Magnets.Box player = box("media", 4, 800, 250, 63); // 12 sp, no music apps' row
        List<Magnets.Box> before = List.of(box("clock", 16, 700, 152, 52), player);
        Magnets.Sized grown = Magnets.size(before, player, 12, 24, 12, 24, 1, size -> playerFoot(phone, size, false), phone);
        eq(24, grown.size(), "player may grow past the bottom, as when the music row is enabled");
        eq(player.sized(287, 72), grown.box(), "top and left stay anchored: the room's 287 × 72");
        List<Magnets.Box> after = Magnets.reflow(before, "media", grown.box().h(), phone);
        eq(before.get(0), after.get(0), "clock above never moves");
        eq(after, Magnets.settle(after, phone), "next layout preserves the anchor");
    }

    public static void testMusicSwitchPushesAndPullsOnlyThePartsBelow() {
        Magnets.Area phone = new Magnets.Area(411, 860);
        List<Magnets.Box> off = List.of(box("clock", 32, 180, 152, 107), box("line", 32, 312, 110, 28),
                box("media", 8, 352, 264, playerFoot(phone, 15, false)[1]), box("apps", 60, 430, 284, 256), box("alpha", 353, 388, 58, 330));
        List<Magnets.Box> on = Magnets.reflow(off, "media", playerFoot(phone, 15, true)[1], phone);
        eq(off.get(0), on.get(0), "clock above stays put");
        eq(off.get(1), on.get(1), "date/weather above stays put");
        eq(box("media", 8, 352, 264, 122), on.get(2), "player keeps its top: its group 66 and the music apps' row 56");
        eq(off.get(3).at(60, 486), on.get(3), "favourites pushed down by one row");
        eq(off.get(4), on.get(4), "alphabet is independent");
        eq(off, Magnets.reflow(on, "media", 66, phone), "off pulls the favourites back by exactly one row");
        eq(off, Magnets.reflow(off, "media", 66, phone), "an unchanged height does nothing");
    }

    public static void testMusicReflowSettlesTheShiftedPartsInsideTheScreen() {
        Magnets.Area phone = new Magnets.Area(411, 860);
        List<Magnets.Box> off = List.of(box("clock", 32, 180, 152, 107), box("media", 32, 352, 312, 56),
                box("apps", 60, 680, 284, 160));
        List<Magnets.Box> on = Magnets.reflow(off, "media", 112, phone);
        eq(off.get(0), on.get(0), "above is fixed even near the bottom edge");
        eq(352, on.get(1).y(), "player is anchored");
        eq(0, Magnets.outside(on.get(2), phone), "settle keeps favourites within the bottom edge");
        eq(List.of(), Magnets.blockers(on, on.get(2)), "settle leaves no collision");
    }

    public static void testMusicReflowAnchorsThePlayerEvenWhenStartListsFavouritesFirst() {
        Magnets.Area phone = new Magnets.Area(411, 620);
        List<Magnets.Box> off = List.of(box("apps", 60, 420, 284, 160), box("media", 32, 352, 312, 56),
                box("clock", 32, 180, 152, 107));
        List<Magnets.Box> on = Magnets.reflow(off, "media", 112, phone);
        eq(off.get(1).sized(312, 112), on.get(1), "the player is placed before the pushed favourites, regardless of list order");
        eq(off.get(2), on.get(2), "the clock above never moves");
        eq(List.of(), Magnets.blockers(on, on.get(0)), "at the bottom, favourites scroll in their shortened box");
    }

    public static void testMusicGrowthAtBottomNeverJumpsAboveTheEarlierClock() {
        Magnets.Area phone = new Magnets.Area(411, 860);
        List<Magnets.Box> off = List.of(box("clock", 32, 700, 152, 52), box("media", 8, 760, 336, 56));
        List<Magnets.Box> on = Magnets.reflow(off, "media", 112, phone);
        eq(off.get(0), on.get(0), "earlier clock stays at y700 h52");
        eq(off.get(1).sized(336, 112), on.get(1), "player stays at y760; excess is clipped at the screen edge");
        eq(on, Magnets.settle(on, phone), "Home's next layout must preserve the same anchor");
        eq(off, Magnets.reflow(on, "media", 56, phone), "shrinking restores one row at y760");
    }

    public static void testMusicGrowthConsumesOnlyTheGapBelowBeforeClippingFavourites() {
        Magnets.Area phone = new Magnets.Area(411, 860);
        List<Magnets.Box> off = List.of(box("apps", 60, 696, 284, 160), box("media", 8, 620, 336, 56),
                box("clock", 32, 560, 152, 52), box("alpha", 353, 388, 58, 330));
        List<Magnets.Box> on = Magnets.reflow(off, "media", 112, phone);
        eq(off.get(1).sized(336, 112), on.get(1), "player keeps its place");
        eq(box("apps", 60, 736, 284, 120), on.get(0), "reduce gap to 4 dp, then shorten the scroll viewport");
        eq(off.get(2), on.get(2), "clock unchanged");
        eq(off.get(3), on.get(3), "alphabet unchanged");
        eq(on, Magnets.settle(on, phone), "stable on the next measure");
    }

    public static void testMusicGrowthWithNoRoomBelowKeepsLowerPiecesBelow() {
        Magnets.Area phone = new Magnets.Area(411, 860);
        List<Magnets.Box> off = List.of(box("clock", 32, 700, 152, 52), box("media", 8, 760, 336, 56),
                box("apps", 60, 824, 284, 32));
        List<Magnets.Box> on = Magnets.reflow(off, "media", 112, phone);
        eq(off.get(0), on.get(0), "above is fixed");
        eq(off.get(1).sized(336, 112), on.get(1), "anchor is fixed");
        eq(box("apps", 60, 876, 284, 0), on.get(2), "no visible room: viewport zero, never above the player");
    }

    /** CI 47576681716: the events saved at 1000,1000 must still reach the alphabet's band after the player settles. */
    public static void testTheEventsBelowThePlayerAreClampedToBothHorizontalEdges() {
        Magnets.Area phone = new Magnets.Area(411, 852);
        for (int x : new int[]{-1000, 1000}) {
            List<Magnets.Box> saved = List.of(box("event", x, 1000, 189, 81),
                    box("clock", 16, 16, 179, 108), box("line", 204, 16, 110, 28),
                    box("media", 16, 476, 336, 112), box("apps", 60, 596, 291, 164));
            List<Magnets.Box> drawn = Magnets.settle(saved, phone);
            Magnets.Box event = drawn.get(0);
            eq(x < 0 ? 4 : 218, event.x(), "the saved x is clamped before checking neighbours below the player");
            eq(81, event.h(), "all event rows fit under the favourites without losing height");
            eq(0, Magnets.outside(event, phone), "the events are inside the Home");
            eq(List.of(), Magnets.blockers(drawn, event), "the events touch no solid part");
            eq(drawn, Magnets.settle(drawn, phone), "the next measure keeps the same visible box");
            if (x > 0) yes(event.right() - 16 >= phone.w() - Magnets.BAND, "a tap 16 dp from the event's end reaches the alphabet band");
        }
    }

    /**
     * Issue 229, spec point 3: the Ganimede button is a wall. A part sized or moved toward it stops against it (the hint
     * names it), one dropped on it lands on the nearest free place, and the button itself never moves; the alphabet too.
     */
    public static void testTheButtonIsAWall() {
        Magnets.Box button = box(Magnets.BUTTON, 300, 600, 60, 60);
        yes(Magnets.contact(button, box("alpha", 354, 560, 58, 157)) > 0, "the button and the letters may not overlap: 354..360 is shared");
        // The player at 520 grows 4 dp a step (12 sp: 48 dp); 297 wide, it reaches over the button's 300..360.
        Magnets.Box media = box("media", 16, 520, 297, 48);
        Magnets.Sized grown = Magnets.size(List.of(media, button), media, 12, 24, 12, 24, 1, v -> new int[]{297, 4 * v}, PHONE);
        eq(new Magnets.Sized(19, media.sized(297, 76), Magnets.BUTTON), grown,
                "19 sp ends at 596, 4 dp over the button; 20 would end on it: stopped and named, the button not pushed down");
        Magnets.Box alpha = box("alpha", 354, 300, 58, 157);
        Magnets.Drag d = Magnets.drag(List.of(alpha, button), alpha, 0, 260, PHONE);
        eq(List.of(button), d.blockers(), "the letters dropped at 560..717 lie on the button");
        eq(alpha.at(354, 668), d.land(), "they land 8 dp under it, 660 + 8 = 668 (108 dp); over it, 432, is 128 dp");
        eq(Magnets.BUTTON, Magnets.refuses(List.of(button), alpha.at(354, 664), alpha.at(354, 660), PHONE),
                "an arrow taking the letters from 4 dp under the button onto its margin is refused by the button");
    }

    /** Issue 229 round 2 (D5), the repro on 400 x 800: the favourites 12 dp over the button, the player above them. */
    private static final Magnets.Area HOME = new Magnets.Area(400, 800);
    private static final Magnets.Box PLAYER = box("media", 16, 300, 326, 100), FAVOURITES = box("apps", 60, 408, 282, 300),
            WALL = box(Magnets.BUTTON, 16, 720, 60, 60);

    /** Spec point 3: a growth made by hand stops against the button, also when it is the player's reflow that would reach it. */
    public static void testThePlayerGrowingByHandStopsWhenItsReflowWouldReachTheButton() {
        Magnets.Sized grown = Magnets.size(List.of(PLAYER, FAVOURITES, WALL), PLAYER, 100, 120, 48, 200, 4, v -> new int[]{326, v}, HOME);
        eq(new Magnets.Sized(108, PLAYER.sized(326, 108), Magnets.BUTTON), grown,
                "108 moves the favourites 8 dp, to end at 716, 4 dp over the button (720); 112 would end on its margin:"
                        + " stopped at 108 and the button named, not the favourites pushed under the button");
    }

    /** settle moves only a piece that touches: the button never counts as a piece above the ones under the player. */
    public static void testSettleLeavesAPieceThatTouchesNothingWhereItIs() {
        eq(List.of(PLAYER, FAVOURITES, WALL), Magnets.settle(List.of(PLAYER, FAVOURITES, WALL), HOME),
                "the favourites end at 708, 12 dp over the button at 720, and touch nothing: they stay at 408, 300 dp tall"
                        + " (not pushed under the button to 784, 12 dp tall)");
    }

    /**
     * Issue 229, CI 47669439510 (MediaBrickFlow.textSizeIsOnTheSheet, moved here by rule 27): the CI's 411 x 851 Home, the
     * player placed at 8, 40 (15 sp: two 56 dp rows), the favourites at their start, 87 dp free under them.
     */
    private static final Magnets.Area CI = new Magnets.Area(411, 851);
    private static final Magnets.Box CI_PLAYER = box("media", 8, 40, 264, 122), CI_FAVOURITES = box("apps", 60, 464, 282, 300);

    private static Magnets.Sized onePlus(List<Magnets.Box> parts) {
        Bricks.Spec s = Bricks.find("media");
        return Magnets.size(parts, CI_PLAYER, s.sdef(), s.sdef() + s.sstep(), s.smin(), s.smax(), s.sstep(),
                v -> playerFoot(CI, v, true), CI);
    }

    /** The sheet's + on the player: one sp from the 15 sp start, the favourites far under it moved along (8 dp). */
    public static void testOnePlusGrowsThePlayerOneSpFromItsStart() {
        Magnets.Sized grown = onePlus(List.of(CI_PLAYER, CI_FAVOURITES));
        eq(new Magnets.Sized(16, CI_PLAYER.sized(282, 131), null), grown,
                "16 sp: the group 282 × 71 (19.2 + 51.2 = 70.4) and the music apps' row 60, nothing in the way");
        eq("16 sp", grown.size() + Bricks.find("media").unit(), "what the sheet shows");
    }

    /**
     * The same + with the button on at its start, as GanimedeRule.seed() has it: the start (324, 756) lies on the favourites,
     * so the button goes 8 dp under them, and the 9 dp the favourites move would put them on its margin: spec point 3 (D5).
     */
    public static void testWithTheButtonAtItsStartOnePlusIsStoppedByTheButton() {
        Magnets.Box button = ButtonPlace.place(java.util.Map.of(), List.of(CI_PLAYER, CI_FAVOURITES), CI, new ButtonPlace.Window(0, 851, false));
        eq(box(Magnets.BUTTON, 324, 772, 60, 60), button, "8 dp under the favourites (764)");
        eq(new Magnets.Sized(15, CI_PLAYER, Magnets.BUTTON), onePlus(List.of(CI_PLAYER, CI_FAVOURITES, button)),
                "the favourites 8 dp down would end on the button's margin: 15 sp kept and the button named");
    }

    /*
     * Issues 250 and 252 (one lot): the player is the compact group (MediaLayout.group: 264 × 66 dp at 15 sp), always centred
     * in the room the alphabet leaves on both sides, the Home less 2 × (58 + 4) dp, whether the alphabet shows and for either
     * hand (252 points 8, 10, 11; in place of 250's "centred only with the alphabet off" and of its measure on the ⏭'s ink).
     * Centred: x = (area − width + 1) / 2, the odd dp to the start side. 250 stays for the arrows, the drag, Reset and the
     * update once of a saved x (the m_media_centred mark). Phones of 411 dp (the user's and the CI's Pixel 9) and 360 dp.
     */
    private static final Magnets.Area P411 = new Magnets.Area(411, 860), P411_OFF = new Magnets.Area(411, 860, false),
            P411_LEFT = new Magnets.Area(411, 860, false, true), P411_ON_LEFT = new Magnets.Area(411, 860, true, true),
            P360 = new Magnets.Area(360, 732), P360_OFF = new Magnets.Area(360, 732, false),
            P360_LEFT = new Magnets.Area(360, 732, false, true);

    /** The start's player alone at its start size (15 sp: Reset's too), as wide as {@code w}, the letters' column beside it while {@code letters}. */
    private static Magnets.Box startPlayer(Magnets.Area a, int w, boolean letters) {
        Magnets.Start s = Magnets.start(a, new int[]{72, 16, 16, 15, 44, 12}, MINS, STEPS, (id, size) -> switch (id) {
            case "media" -> new int[]{w, 66};
            case "alpha" -> letters ? new int[]{Magnets.BAND, 157} : null;
            default -> null;
        });
        return Magnets.find(s.boxes(), "media").orElseThrow();
    }

    /** 252 point 8: the player's box is the group, 264 dp at 15 sp, with the alphabet on or off and for either hand. */
    public static void testThePlayersBoxIsTheGroupWhateverTheLettersAndTheHand() {
        for (Magnets.Area a : new Magnets.Area[]{P411, P411_OFF, P411_LEFT, P411_ON_LEFT})
            eq(264, Magnets.mediaWidth(a, 15), "411 dp, letters " + (a.band() ? "on" : "off") + (a.mirrored() ? ", left hand" : "") + ": 264");
        for (Magnets.Area a : new Magnets.Area[]{P360, P360_OFF, P360_LEFT})
            eq(236, Magnets.mediaWidth(a, 15), "360 dp, letters " + (a.band() ? "on" : "off") + (a.mirrored() ? ", left hand" : "") + ": the room, 236");
    }

    /** 252 points 9-11: the box follows the size the group is drawn at, whole dp, never wider than the room. */
    public static void testThePlayersBoxFollowsItsSize() {
        eq(250, Magnets.mediaWidth(P411, 12), "411 dp at 12 sp: 249.6, up to the whole dp");
        eq(287, Magnets.mediaWidth(P411, 24), "411 dp at 24 sp: the room, 287");
        eq(236, Magnets.mediaWidth(P360, 12), "360 dp at 12 sp: the room, 236");
        eq(236, Magnets.mediaWidth(P360_OFF, 24), "360 dp at 24 sp: the room, 236");
    }

    /**
     * 250 point 4 and 252 point 8: the start and Reset put the player centred, the same x with the alphabet on or off and for
     * either hand, so switching them leaves a player at its start where it is.
     */
    public static void testThePlayerStartsAndResetsCentredWhateverTheLettersAndTheHand() {
        for (Magnets.Area a : new Magnets.Area[]{P411, P411_OFF, P411_LEFT, P411_ON_LEFT})
            eq(74, Magnets.mediaX(a, 15), "411 dp, letters " + (a.band() ? "on" : "off") + (a.mirrored() ? ", left hand" : "") + ": (411 − 264 + 1) / 2");
        for (Magnets.Area a : new Magnets.Area[]{P360, P360_OFF, P360_LEFT})
            eq(62, Magnets.mediaX(a, 15), "360 dp, letters " + (a.band() ? "on" : "off") + (a.mirrored() ? ", left hand" : "") + ": (360 − 236 + 1) / 2");
        eq(box("media", 74, 704, 264, 66), startPlayer(P411, 264, true), "411 dp: at 74, its top 8 dp above the 87 dp kept free (773 − 66 = 707, 704 on the grid)");
        eq(box("media", 74, 704, 264, 66), startPlayer(P411_OFF, 264, false), "411 dp, letters off: the same");
        eq(box("media", 62, 576, 236, 66), startPlayer(P360, 236, true), "360 dp: at 62 (645 − 66 = 579, 576 on the grid)");
    }

    /** 252 points 9-11: the centred x follows the size the player is drawn at. */
    public static void testTheStartCentresThePlayerAtItsSize() {
        eq(81, Magnets.mediaX(P411, 12), "411 dp at 12 sp: (411 − 250 + 1) / 2");
        eq(62, Magnets.mediaX(P411, 24), "411 dp at 24 sp: (411 − 287 + 1) / 2, the room's edge");
        eq(62, Magnets.mediaX(P360_LEFT, 12), "360 dp at 12 sp, left hand: (360 − 236 + 1) / 2");
    }

    /**
     * 250 point 4, the update once: a player saved by today's Ganimede at its start (16 dp in on 411, 8 on 360: 302 − 294)
     * comes back centred, the alphabet on or off, either hand.
     */
    public static void testAnUpdateCentresThePlayerAtTheOldStart() {
        eq(74, Magnets.upgradeMediaX(16, P411, 15), "411 dp, letters on: from 16 to 74");
        eq(74, Magnets.upgradeMediaX(16, P411_OFF, 15), "411 dp, letters off: from 16 to 74");
        eq(74, Magnets.upgradeMediaX(16, P411_LEFT, 15), "411 dp, left hand: from 16 to 74");
        eq(62, Magnets.upgradeMediaX(8, P360, 15), "360 dp: from 8 to 62");
        eq(62, Magnets.upgradeMediaX(8, P360_OFF, 12), "360 dp at 12 sp: from 8 to 62");
    }

    /** 250 point 4: a player at the 4 dp edge (the user's own of issue 223) comes back centred too. */
    public static void testAnUpdateCentresThePlayerAtTheEdge() {
        eq(74, Magnets.upgradeMediaX(Magnets.EDGE, P411, 15), "411 dp: from 4 to 74");
        eq(81, Magnets.upgradeMediaX(Magnets.EDGE, P411, 12), "411 dp at the user's 12 sp: from 4 to 81");
        eq(62, Magnets.upgradeMediaX(Magnets.EDGE, P360_OFF, 15), "360 dp, letters off: from 4 to 62");
        eq(74, Magnets.upgradeMediaX(Magnets.EDGE, P411_ON_LEFT, 15), "411 dp, left hand: from 4 to 74");
    }

    /** 250 point 4: an x chosen by hand stays; drawn inside the limits (settle), never over the letters' band. */
    public static void testAnUpdateLeavesAnXChosenByHand() {
        eq(40, Magnets.upgradeMediaX(40, P411, 15), "40 is no start: kept");
        eq(8, Magnets.upgradeMediaX(8, P411, 15), "8 is the old start on 360 dp only: on 411 it was chosen, kept");
        eq(12, Magnets.upgradeMediaX(12, P360, 15), "12 on 360 dp: chosen, kept");
        eq(100, Magnets.upgradeMediaX(100, P411_OFF, 15), "100: kept");
        eq(box("media", 89, 400, 264, 66), Magnets.settle(List.of(box("alpha", 353, 388, 58, 157), box("media", 100, 400, 264, 66)), P411).get(1),
                "100 + 264 passes the band at 353: drawn at 353 − 264 = 89");
        eq(box("media", 100, 400, 264, 66), Magnets.settle(List.of(box("media", 100, 400, 264, 66)), P411_OFF).get(0),
                "letters off: 100 + 264 = 364, inside 411 − 4: drawn where saved");
    }

    /** The centre a part is aligned to (the drag's centre guide, Allinea › Centro): for the player its centred x; for the others the middle on the grid. */
    public static void testTheCentreOfThePlayerIsItsCentredX() {
        eq(74, Magnets.centre(box("media", 4, 400, 264, 66), P411, 15), "411 dp, letters on: 74, not 72 on the grid");
        eq(74, Magnets.centre(box("media", 4, 400, 264, 66), P411_OFF, 15), "411 dp, letters off: 74");
        eq(74, Magnets.centre(box("media", 4, 400, 264, 66), P411_LEFT, 15), "411 dp, left hand: 74");
        eq(62, Magnets.centre(box("media", 4, 400, 236, 66), P360, 12), "360 dp at 12 sp: 62");
        eq(128, Magnets.centre(box("clock", 16, 16, 152, 107), P411, 15), "the clock: (411 − 152) / 2 = 129, 128 on the grid, as before");
    }

    /** Dragged near the middle, the player clings to its centred x, the guide at the screen's middle; the alphabet on, as on the user's phone. */
    public static void testTheCentreGuideTakesThePlayerToTheCentredX() {
        Magnets.Box player = box("media", 66, 100, 264, 66);
        Magnets.Drag d = Magnets.drag(List.of(player), player, 4, 0, P411, 15);
        eq(74, d.at().x(), "from 70 (72 on the grid), 2 dp from 74: pulled to it");
        eq(411 / 2, d.guideX(), "the centre guide drawn at the middle of the screen");
    }

    /** With the letters off, the arrows take the player up to the 4 dp edge. */
    public static void testWithTheLettersOffAnArrowTakesThePlayerUpToTheEdge() {
        Magnets.Box player = box("media", 139, 400, 264, 66);
        eq(null, Magnets.refuses(List.of(player), player, player.at(143, 400), P411_OFF), "143 + 264 = 407 = 411 − 4: taken");
        eq(Magnets.BORDER, Magnets.refuses(List.of(player), player.at(143, 400), player.at(147, 400), P411_OFF),
                "147 + 264 passes the edge: refused");
        eq(box("media", 143, 400, 264, 66), Magnets.settle(List.of(box("media", 200, 400, 264, 66)), P411_OFF).get(0),
                "a saved 200 is drawn at 411 − 4 − 264 = 143, the edge");
    }

    /** With the letters on, a drag or an arrow never takes the player over their band (252 point 8: never over the alphabet). */
    public static void testWithTheLettersOnThePlayerNeverGoesOverTheirBand() {
        Magnets.Box letters = box("alpha", 353, 388, 58, 157), player = box("media", 74, 400, 264, 66);
        Magnets.Drag d = Magnets.drag(List.of(letters, player), player, 200, 0, P411, 15);
        eq(88, d.at().x(), "dragged 200 dp right it stops at 88, the last 4 dp step whose end (352) is before the band at 353");
        yes(d.land().right() <= 411 - Magnets.BAND, "where it lands ends before the band: " + d.land());
        eq(Magnets.BORDER, Magnets.refuses(List.of(letters), player.at(88, 400), player.at(92, 400), P411),
                "one arrow to the right, 92 + 264 = 356, passes the band: refused by the edge");
    }

    /**
     * The player's box {w, h} at a size, as MagnetFrame.foot gives it (252 D2, D4): its group's width and height, the title's
     * line at 15 sp × the group's text scale in the default font (18 dp at 15 sp), and the music apps' row under it while on.
     */
    private static int[] playerFoot(Magnets.Area a, int size, boolean music) {
        float line = 18 * MediaLayout.group(size, Magnets.mediaRoom(a)).text();
        return new int[]{Magnets.mediaWidth(a, size), Magnets.mediaHeight(a, size, line) + (music ? MediaLayout.at(size).row() : 0)};
    }

    /**
     * 252 D2: the player's box at 15 sp on 411 dp is its group, an 18 dp title line over the 48 dp keys, 66 dp; 17 sp fills
     * the room, 19.57 + 52.18 = 71.75, 72 whole; 12 sp 14.4 + 48 = 62.4, 63 whole. The music apps' row adds 56, 63 and 48.
     */
    public static void testThePlayersBoxIsItsGroupAndTheMusicAppsRow() {
        eq(66, Magnets.mediaHeight(P411, 15, 18), "15 sp: 18 + 48");
        eq(72, Magnets.mediaHeight(P411, 17, 18 * 287 / 264f), "17 sp: the room's group, 71.75 up to the whole dp");
        eq(63, Magnets.mediaHeight(P411, 12, 14.4f), "12 sp: 62.4 up to the whole dp");
        eq(122, playerFoot(P411, 15, true)[1], "15 sp with the music apps' row: 66 + 56");
        eq(135, playerFoot(P411, 17, true)[1], "17 sp: 72 + 63");
        eq(111, playerFoot(P411, 12, true)[1], "12 sp: 63 + 48 (44.8, never under 48)");
    }

    /**
     * 252 D4: the title's line is the shell's measure of its font (as MagnetFrame.linePx), not a fixed 18 dp: at the largest
     * font, 200 %, a 15 sp title is a 36 dp line, and the box holds it whole over the 48 dp keys; the keys never shrink.
     */
    public static void testAtTheLargestFontTheBoxHoldsTheTitlesWholeLine() {
        eq(84, Magnets.mediaHeight(P411, 15, 36), "411 dp: 36 + 48");
        eq(84, Magnets.mediaHeight(P360, 15, 36), "360 dp: the ring gives way, the line and the 48 dp keys do not");
        eq(69, Magnets.mediaHeight(P411, 15, 20.7f), "115 %: 18 × 1.15 = 20.7, + 48 = 68.7, up to the whole dp");
    }

    /**
     * CI 48371486000, MagnetPreviewFlow.aPullOfThePlayersHandleBiggerPushesThePartBelowDownByAsMuch (moved here by rule 27, D2:
     * NoSuchMethodError on the old Geometry.height(boolean)). The CI's 411 dp Home, the player by hand at 8, 300 with the music
     * apps' row (122 dp at 15 sp), the favourites under it at 460. Pulled three sizes bigger it stops at 17 sp, the first that
     * fills the room (D5): 287 × 135 (72 + 63), 13 dp taller; the favourites go down by as much.
     */
    public static void testAPullOfThePlayersHandleBiggerPushesThePartBelowDownByAsMuch() {
        Magnets.Box player = box("media", 8, 300, 264, 122), favourites = box("apps", 60, 460, 291, 300);
        List<Magnets.Box> parts = List.of(player, favourites);
        Magnets.Sized grown = Magnets.size(parts, player, 15, 18, 12, MediaLayout.maxSize(Magnets.mediaRoom(CI)), 1, v -> playerFoot(CI, v, true), CI);
        eq(new Magnets.Sized(17, box("media", 8, 300, 287, 135), null), grown, "17 sp, its top start corner kept");
        eq(favourites.at(60, 473), Magnets.reflow(parts, "media", grown.box().h(), CI).get(1), "the favourites 13 dp lower: 460 + 135 − 122");
    }

    /** The same pulled three sizes smaller (MagnetPreviewFlow.aPullOfThePlayersHandleSmaller…, rule 27): 12 sp, 250 × 111 (63 + 48), 11 dp shorter. */
    public static void testAPullOfThePlayersHandleSmallerPullsThePartBelowUpByAsMuch() {
        Magnets.Box player = box("media", 8, 300, 264, 122), favourites = box("apps", 60, 460, 291, 300);
        List<Magnets.Box> parts = List.of(player, favourites);
        Magnets.Sized shrunk = Magnets.size(parts, player, 15, 12, 12, MediaLayout.maxSize(Magnets.mediaRoom(CI)), 1, v -> playerFoot(CI, v, true), CI);
        eq(new Magnets.Sized(12, box("media", 8, 300, 250, 111), null), shrunk, "12 sp, its top start corner kept");
        eq(favourites.at(60, 449), Magnets.reflow(parts, "media", shrunk.box().h(), CI).get(1), "the favourites 11 dp higher: 460 + 111 − 122");
    }

    /**
     * CI-like emulator run of the green (MediaGeometryFlow.sizeButtonsResizeTheViewsAndReflowFavourites, «expected:<9> but
     * was:<8>», its exact growth moved here by rule 27): the user's Home of issue 223 on the 411 dp Pixel 9 (2.625 px a dp),
     * the player by hand at 4, 192 with the music apps' row, the favourites under it at 400; one + from 15 sp. The title's
     * line is its font's (D4, MagnetFrame.linePx), not the mock's 18 dp × the scale: 49 px at 16 sp, 18.67 dp, over the
     * 51.2 dp keys: 69.87, 70 whole (the mock's 19.2 would give 71); at 15 sp any line from 45 to 47 px (17.1 to 17.9 dp)
     * gives 66, as the mock's 18. The music apps' row goes from 56 to 60: the box from 122 to 130, 8 dp, and the favourites
     * go down by as much.
     */
    public static void testOnePlusOnTheCisHomeGrowsTheBoxByTheTitlesFontLine() {
        float px = 2.625f, line15 = 46 / px, line16 = 49 / px;
        IntFunction<int[]> foot = v -> new int[]{Magnets.mediaWidth(CI, v),
                Magnets.mediaHeight(CI, v, v == 15 ? line15 : line16) + MediaLayout.at(v).row()};
        Magnets.Box player = box("media", 4, 192, 264, 122), favourites = box("apps", 60, 400, 291, 300);
        List<Magnets.Box> parts = List.of(player, favourites);
        Magnets.Sized one = Magnets.size(parts, player, 15, 16, 12, 17, 1, foot, CI);
        eq(new Magnets.Sized(16, box("media", 4, 192, 282, 130), null), one, "16 sp: 282 × (70 + 60), its top start corner kept");
        eq(favourites.at(60, 408), Magnets.reflow(parts, "media", one.box().h(), CI).get(1), "the favourites 8 dp lower: 400 + 130 − 122");
    }

    /**
     * 252 D1 (points 10-11): Personalizza's + and − keep a centred player centred, at the centred x of each width: on 411 dp
     * from 74 (264 dp) to 65 (282 at 16 sp) and 62 (287 at 17 sp, the room's); down to 81 (250 at 12 sp). Today the box keeps
     * its x: at 16 sp 74 + 282 = 356 passes the alphabet's band at 353 and the + stops at the edge.
     */
    public static void testThePlusAndTheMinusKeepACentredPlayerCentred() {
        Magnets.Box player = box("media", 74, 400, 264, 66);
        eq(new Magnets.Sized(16, box("media", 65, 400, 282, 71), null),
                Magnets.size(List.of(player), player, 15, 16, 12, 17, 1, v -> playerFoot(P411, v, false), P411), "one +: (411 − 282 + 1) / 2 = 65");
        eq(new Magnets.Sized(17, box("media", 62, 400, 287, 72), null),
                Magnets.size(List.of(player), player, 15, 17, 12, 17, 1, v -> playerFoot(P411, v, false), P411), "two +: the room, at 62");
        eq(new Magnets.Sized(12, box("media", 81, 400, 250, 63), null),
                Magnets.size(List.of(player), player, 15, 12, 12, 17, 1, v -> playerFoot(P411, v, false), P411), "three −: (411 − 250 + 1) / 2 = 81");
    }

    /**
     * The user, 9/12: the + always reaches the start size, 15 sp, so a − from the start can be undone. On a 360 dp Home with
     * the alphabet on every size draws the same group (236 dp, the ring 44) and the limit of D5 alone would be 12; from 14 sp
     * one + is 15: the box as wide, its title's line 18 dp instead of 16.8 (D10), 66 dp instead of 65, still centred at 62.
     */
    public static void testOnA360DpHomeThePlusReachesTheStartSize() {
        Magnets.Box player = box("media", 62, 400, 236, 65);
        eq(new Magnets.Sized(15, box("media", 62, 400, 236, 66), null),
                Magnets.size(List.of(player), player, 14, 15, 12, MediaLayout.maxSize(Magnets.mediaRoom(P360)), 1, v -> playerFoot(P360, v, false), P360),
                "14 → 15 sp");
    }

    /** D1's other side: a player placed by hand (x 40) keeps its top start corner through + and −, as every part. */
    public static void testThePlusKeepsAPlayerPlacedByHandWhereItIs() {
        Magnets.Box player = box("media", 40, 400, 264, 66);
        eq(new Magnets.Sized(16, box("media", 40, 400, 282, 71), null),
                Magnets.size(List.of(player), player, 15, 16, 12, 17, 1, v -> playerFoot(P411, v, false), P411), "x 40 kept");
    }

    /**
     * 252 D3: the update from main's places on the CI's 411 × 851 Home. Main's start put the player (336 wide, two 56 dp rows:
     * the player's and the music apps') at 16, 448, the favourites 8 dp under it at 568, the button 8 dp under them at 772.
     * The lot's player is 264 × 122 (66 + 56): centred at 74 and keeping its bottom, 560, its top goes 10 dp up, to 438;
     * nothing touches and nothing moves. Today its top stays at 448: its bottom, 570, reaches the favourites, which jump
     * to the nearest free place, above it.
     */
    public static void testAnUpdateKeepsThePlayersBottomOverTheFavouritesMainSaved() {
        int x = Magnets.upgradeMediaX(16, CI, 15), y = Magnets.upgradeMediaY(448, 15, true, 122);
        eq(74, x, "main's start, 16, to the centre");
        eq(438, y, "448 + 112 − 122: the player keeps its bottom at 560");
        eq(438, Magnets.upgradeMediaY(448, 15, false, 66), "without the music apps' row: 448 + 56 − 66, the same 10 dp");
        eq(433, Magnets.upgradeMediaY(448, 12, true, 111), "12 sp: main's two 48 dp rows (44.8, never under 48) against 63 + 48");
        Magnets.Box player = box("media", x, y, 264, 122), favourites = box("apps", 60, 568, 291, 196), button = box(Magnets.BUTTON, 324, 772, 60, 60);
        eq(List.of(player, favourites, button), Magnets.settle(List.of(player, favourites, button), CI),
                "the favourites 8 dp under the player's bottom as before, the button where it was");
    }

    /**
     * CI 48371486000, MagnetPreviewFlow.aDragMovesThePartOnTheGridAndNothingElse (moved here by rule 27, D13: «x on the 4 dp
     * grid: 74»): the CI's start, the player centred at 74, off the 4 dp grid by 250 point F, dragged 40 dp straight up. The
     * finger's x on the grid is 76, 2 dp from the centre guide: the player lands back on its centred x, its y on the grid.
     * The drag kept the grid; the UI test asked for the grid where spec F asks for the centre.
     */
    public static void testAPlayerDraggedStraightUpStaysOnItsCentredX() {
        Magnets.Box player = box("media", 74, 436, 264, 122), favourites = box("apps", 60, 568, 291, 196);
        Magnets.Drag d = Magnets.drag(List.of(player, favourites), player, 0, -40, CI, 15);
        eq(box("media", 74, 396, 264, 122), d.land(), "x 74, its centred x; y 436 − 40 = 396, on the grid");
        eq(411 / 2, d.guideX(), "the centre guide drawn at the middle of the screen");
    }
}
