package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Issue 229 (was 196's edge snap): the button is a box among the parts, in dp of the same Home area, on the 4 dp grid,
 * 4 dp from every edge, touching no part. Saved as m_fab_x / m_fab_y (ints, dp); fab_left / fab_y are the old places.
 * Every value by hand on a 400 x 800 dp area with a 60 dp button: x in [4, 400 - 4 - 60 = 336], y in [4, 800 - 4 - 60 = 736].
 * The old places were measured in the window (round 2, D1 and D3): {@link ButtonPlace.Window} says where the area lies in it.
 */
public class ButtonPlaceTest {
    private static final Magnets.Area A = new Magnets.Area(400, 800);
    /** A window that is the Home area itself: no bars, not mirrored. */
    private static final ButtonPlace.Window W = new ButtonPlace.Window(0, 800, false);
    private static final List<Magnets.Box> NONE = List.of();

    public static void test00TheUsersConfigurationWithoutPersonalData() {
        // SEED194, verbatim, with the user's button (right, .9, 60 dp); the private image is replaced with Predefinita.
        Map<String, Object> prefs = new HashMap<>(Map.of(
                "icon_size", 32, "fav_gap", 0, "hide_labels", true, "font", "sans-serif-condensed",
                "clock_style", "dayofweek", "alpha_size", 12, "event_preview", true,
                "show_weather", true, "media_player", true, "list_clock_size", 160));
        prefs.putAll(Map.of("clock_offset", 200, "list_clock_y", -40, "line_offset", 240,
                "list_line_y", -300, "last_moved", "list_line_y", "home_bottom", 64,
                "line_positions_migrated", true, "fab", true, "fab_left", false, "fab_y", .9f));
        prefs.putAll(Map.of("fab_tap", "popup", "fab_icon", "default"));
        // SEED194 has no m_ places, so its parts take the start (spec 187) on 400 x 800, by hand with MagnetsTest's
        // footprints: clock and line side by side at 16, events 8 dp under the clock, favourites ending 87 dp above the
        // bottom (713 - 324 = 389, 388 on the grid) at 60 (out of the 58 dp gesture zone), the player 8 dp above them,
        // 11 rows of letters at Wave's place (0.64 x 800 - 157 / 2 = 433.5, 434, 432 on the grid down).
        List<Magnets.Box> parts = List.of(box("apps", 60, 388, 44, 324), box("media", 16, 332, 297, 48),
                box("clock", 16, 16, 179, 72), box("line", 204, 16, 110, 22), box("event", 16, 96, 189, 67),
                box("alpha", 342, 432, 58, 157));
        eq(60, ButtonSize.read(prefs), "the user's existing button starts at 60 dp");
        // The 400 x 800 Home area under a 24 dp status bar, over a 48 dp navigation bar: the window is 872 dp tall. Before
        // 229 the button lay in the window, its top at .9 of the window's free height: .9 x (872 - 60) = 730.8 from the
        // window's top, so 730.8 - 24 = 706.8 in the area (not .9 x 740 = 666 of the area: 41 dp higher than it is seen).
        Magnets.Box seen = ButtonPlace.place(prefs, parts, A, new ButtonPlace.Window(24, 872, false));
        eq(fab(324, 708, 60), seen,
                "drawn where it is seen today, 400 - 60 - 16 = 324 and 706.8 on the grid 708; no part is there"
                        + " (the letters end at 589, the favourites' 60..104 is far left)");
        Map<String, Object> left = ButtonPlace.nudge(seen, -1, 0, parts, A).patch();
        eq(patch(320, 708), left, "one ← saves the place 4 dp left in dp and drops the old side and fraction");
        eq(fab(320, 708, 60), after(prefs, left, parts), "one ← moves 4 dp, not to the left edge; still on the grid");
        eq(.9f, prefs.get("fab_y"), "the pure rule does not mutate the input");
    }

    public static void testArrowsMoveFourDpOnBothAxes() {
        Map<String, Object> p = saved(200, 400);
        Magnets.Box at = fab(200, 400, 60);
        eq(fab(196, 400, 60), after(p, ButtonPlace.nudge(at, -1, 0, NONE, A).patch(), NONE), "← is 4 dp left, y kept");
        eq(fab(204, 400, 60), after(p, ButtonPlace.nudge(at, 1, 0, NONE, A).patch(), NONE), "→ is 4 dp right, y kept");
        eq(fab(200, 396, 60), after(p, ButtonPlace.nudge(at, 0, -1, NONE, A).patch(), NONE), "↑ is 4 dp up, x kept");
        eq(fab(200, 404, 60), after(p, ButtonPlace.nudge(at, 0, 1, NONE, A).patch(), NONE), "↓ is 4 dp down, x kept");
    }

    public static void testADropStaysWhereItWasLeftOnTheGrid() {
        Magnets.Box start = ButtonPlace.place(Map.of(), NONE, A, W);
        eq(fab(312, 704, 60), start, "the start: 28 dp from the right (400 - 60 - 28), 36 dp from the bottom (800 - 60 - 36)");
        Magnets.Drag d = Magnets.drag(NONE, start, 150 - 312, 370 - 704, A);
        eq(fab(152, 372, 60), d.land(), "released at 150, 370: on the grid 152, 372 (370 is also the centre, (800 - 60) / 2)");
        eq(fab(152, 372, 60), after(Map.of(), ButtonPlace.save(d.land()), NONE),
                "saved and drawn where it was left: no glide to 16 or 324");
    }

    public static void testTheButtonStopsFourDpFromEveryEdge() {
        Magnets.Box mid = fab(200, 400, 60);
        eq(fab(4, 4, 60), Magnets.drag(NONE, mid, -1000, -1000, A).land(), "dragged past the top left: 4 dp from both edges");
        eq(fab(336, 736, 60), Magnets.drag(NONE, mid, 1000, 1000, A).land(), "past the bottom right: 400 - 4 - 60, 800 - 4 - 60");
        eq(fab(4, 4, 60), ButtonPlace.place(saved(0, 0), NONE, A, W), "a saved 0, 0 (another phone's file) is drawn at 4, 4");
        eq(fab(336, 736, 60), ButtonPlace.place(saved(4000, 4000), NONE, A, W), "a saved 4000, 4000 is drawn at 336, 736");
        eq(Map.of(), ButtonPlace.nudge(fab(4, 4, 60), -1, 0, NONE, A).patch(), "← at 4 dp from the left is not taken");
        eq(Map.of(), ButtonPlace.nudge(fab(4, 4, 60), 0, -1, NONE, A).patch(), "↑ at 4 dp from the top is not taken");
        eq(Map.of(), ButtonPlace.nudge(fab(336, 736, 60), 1, 0, NONE, A).patch(), "→ at 4 dp from the right is not taken");
        eq(Map.of(), ButtonPlace.nudge(fab(336, 736, 60), 0, 1, NONE, A).patch(), "↓ at 4 dp from the bottom is not taken");
    }

    public static void testTheButtonNeverTouchesAPart() {
        Magnets.Box clock = box("clock", 16, 16, 200, 100), event = box("event", 16, 188, 189, 67);
        List<Magnets.Box> parts = List.of(clock, event);
        Magnets.Box from = ButtonPlace.place(saved(100, 120), parts, A, W);
        eq(fab(100, 120, 60), from, "4 dp under the clock (116) and 8 dp over the events (180 + 8): free, drawn there");
        // Released at 100, 50: on the grid 100, 52, pulled to 56 (its bottom on the clock's 116), deep in the clock.
        Magnets.Drag d = Magnets.drag(parts, from, 0, -70, A);
        eq(fab(100, 124, 60), d.land(), "lands 8 dp under the clock, 116 + 8 = 124 (68 dp away); 8 dp right of it, 224, is 124 dp");
        for (Magnets.Box o : parts) eq(0L, Magnets.contact(d.land(), o), "where it lands it touches no " + o.id());
        eq(fab(100, 124, 60), ButtonPlace.place(saved(100, 56), parts, A, W), "a saved place on the clock is drawn at the same free place");
        eq(Map.of(), ButtonPlace.nudge(fab(100, 120, 60), 0, -1, parts, A).patch(), "↑ from 4 dp under the clock would touch it: not taken");
        eq(patch(100, 124), ButtonPlace.nudge(fab(100, 120, 60), 0, 1, parts, A).patch(), "↓ toward the events, 4 dp still free: taken");
        eq(Map.of(), ButtonPlace.nudge(fab(100, 124, 60), 0, 1, parts, A).patch(), "one more ↓ would end at 188, on the events' top: not taken");
        eq(Map.of(ButtonSize.KEY, 64), ButtonPlace.resize(fab(100, 120, 60), 64, parts, A).patch(),
                "64 dp from its top left ends at 184, 4 dp over the events: taken");
        eq(Map.of(), ButtonPlace.resize(fab(100, 120, 64), 68, parts, A).patch(), "68 dp would end at 188, on the events: not taken");
        eq(Map.of(), ButtonPlace.resize(fab(336, 736, 60), 64, NONE, A).patch(), "64 dp at 336, 736 would pass the 4 dp edge: not taken");
    }

    public static void testOldPlacesKeepWhereTheButtonIsSeen() {
        eq(fab(16, 372, 60), ButtonPlace.place(Map.of("fab_left", true, "fab_y", .5f), NONE, A, W),
                "left at .5: x 16 is on the grid; y .5 x 740 = 370, on the grid 372");
        eq(fab(324, 736, 60), ButtonPlace.place(Map.of("fab_left", false, "fab_y", 1f), NONE, A, W),
                "right at 1: 400 - 60 - 16 = 324; 740 is past the 4 dp edge, so 736");
        eq(fab(312, 372, 60), ButtonPlace.place(Map.of("fab_y", .5f), NONE, A, W),
                "a fraction without a side (moved up after a reset) keeps the start's 28 dp: 312");
        eq(fab(324, 272, 60), ButtonPlace.place(Map.of("fab_left", false, "fab_y", .5f), NONE, new Magnets.Area(400, 600),
                        new ButtonPlace.Window(0, 600, false)),
                "the preview's 400 x 600 room takes the same rule: .5 x 540 = 270, 272");
        Map<String, Object> both = saved(200, 400);
        both.putAll(Map.of("fab_left", true, "fab_y", .5f));
        eq(fab(200, 400, 60), ButtonPlace.place(both, NONE, A, W), "a place in dp wins over an old side and fraction");
    }

    /**
     * CI 48371486000, PreviewParityFlow.buttonWhereTheHomeHasIt (moved here by rule 27, issue 252 D15: timed out waiting for
     * the Home's button 16 dp from the left). The CI's Pixel 9: a 411 × 851 dp Home under a 54 dp status bar (142 px at
     * 2.625) in a 923 dp window; the button from before 229 on the left, halfway: .5 × (923 − 60) = 431.5 → 432, − 54 = 378,
     * on the grid 380, so 380 to 440. Main's start put the player's piece (two 56 dp rows) at 448, clear of it; the lot's
     * piece is 66 + 56 = 122 dp, 8 dp over the favourites at 568, so at 436: the 4 dp margins touch and the button goes to
     * the nearest free place, 8 dp before the centred player (74 − 8 − 60 = 6, on the grid 4). The app is right (229: a
     * wall touches no part); the test's place was no longer free.
     */
    public static void testOnTheCisHomeTheTallerPlayerSendsTheOldLeftButtonBesideIt() {
        Magnets.Area ci = new Magnets.Area(411, 851);
        ButtonPlace.Window window = new ButtonPlace.Window(54, 923, false);
        Map<String, Object> old = Map.of("fab_left", true, "fab_y", .5f);
        Magnets.Box favourites = box("apps", 60, 568, 291, 196);
        eq(fab(16, 380, 60), ButtonPlace.place(old, List.of(box("media", 16, 448, 336, 112), favourites), ci, window),
                "main's player at 448: the old place is free, 16 dp from the left");
        eq(fab(4, 380, 60), ButtonPlace.place(old, List.of(box("media", 74, 436, 264, 122), favourites), ci, window),
                "the lot's player at 436 touches it: 8 dp before the player, 12 dp away (over it, 368, is as far: the first found stays)");
    }

    /**
     * Round 2 (D3): the old side was the screen's (the button was not mirrored); x now counts from the start edge, which in
     * left-hand use (and right-to-left languages) is the right one. A saved side stays the side it is seen on.
     */
    public static void testAnOldSideIsTheSideSeenOnTheScreen() {
        ButtonPlace.Window mirrored = new ButtonPlace.Window(0, 800, true);
        eq(fab(324, 372, 60), ButtonPlace.place(Map.of("fab_left", true, "fab_y", .5f), NONE, A, mirrored),
                "the old left, mirrored: 16 dp from the left of the screen is 400 - 60 - 16 = 324 from the right (the start)");
        eq(fab(16, 372, 60), ButtonPlace.place(Map.of("fab_left", false, "fab_y", .5f), NONE, A, mirrored),
                "the old right, mirrored: 16 dp from the right of the screen is 16 from the start");
        eq(fab(324, 372, 60), ButtonPlace.place(Map.of("fab_left", false, "fab_y", .5f), NONE, A, W),
                "not mirrored the start is the left: the old right stays 324");
    }

    public static void testTheButtonNeverLiesOnTheAlphabet() {
        Magnets.Box low = box("alpha", 342, 600, 58, 157), high = box("alpha", 342, 300, 58, 157);
        yes(Magnets.contact(fab(312, 704, 60), low) > 0, "fixture: the start, 312..372 x 704..764, is on the letters 342..400 x 600..757");
        eq(fab(272, 704, 60), ButtonPlace.place(Map.of(), List.of(low), A, W),
                "the start goes 8 dp before the letters, 342 - 8 - 60 = 274, 272 on the grid (40 dp); above them, 532, is 172 dp");
        eq(fab(272, 372, 60), ButtonPlace.place(Map.of("fab_left", false, "fab_y", .5f), List.of(high), A, W),
                "an old right place at the letters' height (324, 372) goes 8 dp before them, 272 (52 dp); under them, 468, is 96 dp");
        eq(0L, Magnets.contact(ButtonPlace.place(Map.of(), List.of(low), A, W), low), "and touches them no more");
    }

    public static void testAnAutomaticGrowthMovesTheButton() {
        Magnets.Box oneRow = box("alpha", 342, 500, 58, 15), elevenRows = box("alpha", 342, 500, 58, 157);
        Map<String, Object> p = saved(324, 560);
        eq(fab(324, 560, 60), ButtonPlace.place(p, List.of(oneRow), A, W), "one row of letters ends at 515: the button at 560 is free");
        eq(fab(272, 560, 60), ButtonPlace.place(p, List.of(elevenRows), A, W),
                "eleven rows end at 657, on the button: it goes 8 dp before the letters, 272 (52 dp); under them, 668, is 108 dp");
    }

    public static void testTheButtonSnapsLikeAPart() {
        Magnets.Box clock = box("clock", 16, 16, 200, 100), start = fab(312, 704, 60);
        Magnets.Drag beside = Magnets.drag(List.of(clock), start, 229 - 312, 30 - 704, A);
        eq(fab(224, 32, 60), beside.at(), "at 229, 5 dp from 216 + 8: on the grid 228, pulled to 224, 8 dp right of the clock");
        eq("clock", beside.to(), "the clock is named in the hint");
        eq(220, beside.guideX(), "the guide halfway in the 8 dp gap");
        eq(fab(224, 32, 60), after(Map.of(), ButtonPlace.save(beside.land()), List.of(clock)), "saved where it snapped");
        Magnets.Drag centre = Magnets.drag(NONE, start, 167 - 312, 400 - 704, A);
        eq(172, centre.at().x(), "at 167 (168 on the grid), 4 dp from the centre: (400 - 60) / 2 = 170, 172 on the 4 dp grid");
        eq(Magnets.CENTRE, centre.to(), "said as the centre");
    }

    public static void testResetGoesBackToTheStartAndKeepsTheRest() {
        Map<String, Object> reset = ButtonPlace.reset();
        Map<String, Object> none = new HashMap<>();
        for (String k : new String[]{"m_fab_x", "m_fab_y", "fab_left", "fab_y"}) none.put(k, null);
        eq(none, reset, "reset removes the place in dp and the old side and fraction, nothing else");
        Map<String, Object> p = new HashMap<>(Map.of("m_fab_x", 100, "m_fab_y", 100, "fab_left", true, "fab_y", .2f,
                ButtonSize.KEY, 76, "fab_icon", "default", "fab_tap", "popup"));
        eq(fab(296, 688, 76), after(p, reset, NONE), "the start for 76 dp: 400 - 76 - 28 = 296, 800 - 76 - 36 = 688");
    }

    public static void testVerticalMovesAfterResetKeepTheHorizontalPlace() {
        for (int size : new int[]{40, 60, 80}) for (int direction : new int[]{-1, 1}) {
            Map<String, Object> p = new HashMap<>(Map.of("fab_left", true, "fab_y", .2f, ButtonSize.KEY, size));
            ButtonPlace.reset().forEach((key, value) -> p.remove(key));
            Magnets.Box before = ButtonPlace.place(p, NONE, A, W);
            p.putAll(ButtonPlace.nudge(before, 0, direction, NONE, A).patch());
            Magnets.Box moved = ButtonPlace.place(p, NONE, A, W);
            eq(before.x(), moved.x(), "a vertical move after reset keeps x (size " + size + ")");
            eq(before.y() + direction * 4, moved.y(), "only y moves 4 dp (size " + size + ")");
            p.putAll(ButtonPlace.nudge(moved, 0, -direction, NONE, A).patch());
            eq(before, ButtonPlace.place(p, NONE, A, W), "the opposite move comes back (size " + size + ")");
        }
    }

    /** Round 2 (D7): a refused arrow or size step says who refused it, for the hint "Bloccato: toccherebbe «…»", as the parts'. */
    public static void testARefusedStepSaysWhoStoppedIt() {
        Magnets.Box clock = box("clock", 16, 16, 200, 100), event = box("event", 16, 188, 189, 67);
        List<Magnets.Box> parts = List.of(clock, event);
        eq(new ButtonPlace.Change(Map.of(), "clock"), ButtonPlace.nudge(fab(100, 120, 60), 0, -1, parts, A),
                "↑ from 4 dp under the clock: nothing saved, the clock named");
        eq(new ButtonPlace.Change(Map.of(), Magnets.BORDER), ButtonPlace.nudge(fab(4, 4, 60), -1, 0, NONE, A),
                "← at 4 dp from the left: nothing saved, the edge named");
        eq(new ButtonPlace.Change(Map.of(), "event"), ButtonPlace.resize(fab(100, 120, 64), 68, parts, A),
                "68 dp would end at 188, on the events: nothing saved, the events named");
        eq(new ButtonPlace.Change(Map.of(), Magnets.BORDER), ButtonPlace.resize(fab(336, 736, 60), 64, NONE, A),
                "64 dp at 336, 736 would pass the 4 dp edge: nothing saved, the edge named");
        eq(new ButtonPlace.Change(patch(100, 124), null), ButtonPlace.nudge(fab(100, 120, 60), 0, 1, parts, A),
                "a step taken saves its place and names nobody");
    }

    /**
     * Round 2 (C2, rule 27: was ButtonFaderLayoutFlow.homeSmallButtonsKeepFortyEightDpTouchTargets, red in CI 47663587703
     * because it read the Home area's own row targets instead of the window root's): the Home button's touch target is a
     * square of max(48, size) dp around its centre, kept inside the area, so it always contains the drawn button.
     */
    public static void testTheTouchTargetIsFortyEightDpAroundASmallButtonInsideTheArea() {
        eq(fab(0, 0, 48), ButtonPlace.target(fab(4, 4, 40), A),
                "40 dp 4 dp from the top left: 48 dp around its centre 24, 24 is 0..48, covering the button's 4..44");
        eq(fab(352, 752, 48), ButtonPlace.target(fab(356, 756, 40), A),
                "40 dp 4 dp from the bottom right (centre 376, 776): 352..400 x 752..800, kept inside the area, covering 356..396");
        eq(fab(198, 398, 48), ButtonPlace.target(fab(200, 400, 44), A), "44 dp: 2 dp more on every side, around 222, 422");
        eq(fab(200, 400, 60), ButtonPlace.target(fab(200, 400, 60), A), "60 dp is past 48: its own bounds");
    }

    private static Magnets.Box box(String id, int x, int y, int w, int h) { return new Magnets.Box(id, x, y, w, h); }
    private static Magnets.Box fab(int x, int y, int size) { return box(Magnets.BUTTON, x, y, size, size); }
    private static Map<String, Object> saved(int x, int y) { return new HashMap<>(Map.of("m_fab_x", x, "m_fab_y", y)); }

    /** What a move saves: the place in dp, the old side and fraction removed. */
    private static Map<String, Object> patch(int x, int y) {
        Map<String, Object> p = new HashMap<>(Map.of("m_fab_x", x, "m_fab_y", y));
        p.put("fab_left", null);
        p.put("fab_y", null);
        return p;
    }

    /** The button drawn once a patch is written as the preferences write it (null removes). */
    private static Magnets.Box after(Map<String, ?> prefs, Map<String, Object> patch, List<Magnets.Box> parts) {
        Map<String, Object> p = new HashMap<>(prefs);
        patch.forEach((k, v) -> { if (v == null) p.remove(k); else p.put(k, v); });
        return ButtonPlace.place(p, parts, A, W);
    }
}
