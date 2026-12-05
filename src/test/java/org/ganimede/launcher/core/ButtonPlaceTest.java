package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.HashMap;
import java.util.Map;

/** Issue 196. Expected shared API: ButtonPlace.nudge, anchor and reset; coordinates are Home dp, y is a fraction. */
public class ButtonPlaceTest {
    public static void testVerticalMovesAfterResetKeepTheHorizontalAnchor() {
        for (int size : new int[]{40, 60, 80}) for (int direction : new int[]{-1, 1}) {
            Map<String, Object> prefs = new HashMap<>(Map.of("fab_left", true, "fab_y", .2f));
            ButtonPlace.reset().forEach((key, value) -> prefs.remove(key));
            float[] before = ButtonPlace.anchor(prefs, 400, 800, size);
            prefs.putAll(ButtonPlace.nudge(prefs, 0, direction, 800, size));
            float[] after = ButtonPlace.anchor(prefs, 400, 800, size);
            close(before[0], after[0], "a vertical move after reset must keep x (size " + size + ")");
            close(before[1] + direction * 4, after[1], "only y moves four dp");
            prefs.putAll(ButtonPlace.nudge(prefs, 0, -direction, 800, size));
            float[] back = ButtonPlace.anchor(prefs, 400, 800, size);
            close(before[0], back[0], "opposite vertical moves keep x");
            close(before[1], back[1], "opposite vertical moves return to the original y");
        }
    }

    public static void test00TheUsersConfigurationWithoutPersonalData() {
        // SEED194, verbatim; the private image is replaced with the existing colour icon.
        Map<String, Object> prefs = new HashMap<>(Map.of(
                "icon_size", 32, "fav_gap", 0, "hide_labels", true, "font", "sans-serif-condensed",
                "clock_style", "dayofweek", "alpha_size", 12, "event_preview", true,
                "show_weather", true, "media_player", true, "list_clock_size", 160));
        prefs.putAll(Map.of("clock_offset", 200, "list_clock_y", -40, "line_offset", 240,
                "list_line_y", -300, "last_moved", "list_line_y", "home_bottom", 64,
                "line_positions_migrated", true, "fab", true, "fab_left", false, "fab_y", .9f));
        prefs.putAll(Map.of("fab_tap", "popup", "fab_icon", "colour"));
        eq(60, ButtonSize.read(prefs), "the user's existing button starts at 60 dp");
        // A 400 x 800 dp room: right = 400 - 60 - 16 = 324; y = .9 * (800 - 60) = 666.
        float[] at = ButtonPlace.anchor(prefs, 400, 800, 60);
        close(324, at[0], "user's right edge");
        close(666, at[1], "user's vertical position");
        Map<String, Object> moved = ButtonPlace.nudge(prefs, 0, -1, 800, 60);
        // One up: (666 - 4) / 740 = 662/740, keeping the right-hand anchor.
        close(662f / 740, (Float) moved.get("fab_y"), "first arrow on the user's actual configuration");
        eq(false, moved.get("fab_left"), "up preserves the side");
        eq(.9f, prefs.get("fab_y"), "the pure rule does not mutate the input");
        yes(!moved.containsKey("fab_icon") && !moved.containsKey("clock_offset"), "a patch contains only button position keys");
    }

    public static void testArrowsMoveFourDpAndStopAtTheEdges() {
        Map<String, Object> p = Map.of("fab_left", false, "fab_y", .5f);
        // Free height = 800 - 60 = 740; half = 370; up/down = 366/740 and 374/740.
        close(366f / 740, y(ButtonPlace.nudge(p, 0, -1, 800, 60)), "up is four dp");
        close(374f / 740, y(ButtonPlace.nudge(p, 0, 1, 800, 60)), "down is four dp");
        close(0, y(ButtonPlace.nudge(Map.of("fab_y", 0f), 0, -1, 800, 60)), "top stays at zero");
        close(1, y(ButtonPlace.nudge(Map.of("fab_y", 1f), 0, 1, 800, 60)), "bottom stays at one");
        // Only 1.48 dp from either end: a 4 dp move reaches, never crosses, that end.
        close(0, y(ButtonPlace.nudge(Map.of("fab_y", .002f), 0, -1, 800, 60)), "up clamps a partial step");
        close(1, y(ButtonPlace.nudge(Map.of("fab_y", .998f), 0, 1, 800, 60)), "down clamps a partial step");
        for (int direction : new int[]{-1, 1}) {
            Map<String, Object> side = ButtonPlace.nudge(p, direction, 0, 800, 60);
            eq(direction < 0, side.get("fab_left"), "horizontal arrows snap directly to the requested edge");
            eq(.5f, side.get("fab_y"), "horizontal arrows preserve height exactly");
        }
        // A larger button leaves 720 dp: the step remains 4 dp, not four pixels or four percent.
        close(356f / 720, y(ButtonPlace.nudge(p, 0, -1, 800, 80)), "size-aware vertical step");
        yes(Float.isFinite(y(ButtonPlace.nudge(p, 0, -1, 60, 60))), "no division by zero when no free height remains");
    }

    public static void testHomeAndPreviewUseTheSameAnchorRule() {
        Map<String, Object> p = Map.of("fab_left", false, "fab_y", .5f);
        // Home 400 x 800, preview's virtual room 400 x 600; same 16 dp edge, half of each free height.
        float[] home = ButtonPlace.anchor(p, 400, 800, 60), preview = ButtonPlace.anchor(p, 400, 600, 60);
        close(324, home[0], "Home right = 400 - 60 - 16");
        close(324, preview[0], "preview uses the same edge");
        close(370, home[1], "Home y = (800 - 60)/2");
        close(270, preview[1], "preview y = (600 - 60)/2");
        close(16, ButtonPlace.anchor(Map.of("fab_left", true, "fab_y", 1f), 400, 800, 60)[0], "left edge");
        close(740, ButtonPlace.anchor(Map.of("fab_y", 1f), 400, 800, 60)[1], "bottom clamp");
    }

    /** Was FabFlow's drag to the left edge (rule 27): the drop saves fab_left and the button lands 16 dp from the left. */
    public static void testADropAtTheLeftEdgeSavesFabLeftAndAnchorsSixteenDpFromIt() {
        // Room 400 x 800, button 60: centre 0 + 30 < 200 is the left half; y 370 of a free 740 is .5.
        Map<String, Object> dropped = ButtonPlace.drop(0, 370, 400, 800, 60);
        eq(true, dropped.get("fab_left"), "a drop at the left edge saves fab_left = true");
        close(.5f, (Float) dropped.get("fab_y"), "the drop keeps its height as a fraction of the free height");
        float[] at = ButtonPlace.anchor(dropped, 400, 800, 60);
        close(16, at[0], "after the drop the button sits 16 dp from the left edge");
        close(370, at[1], "after the drop the button keeps its height");
    }

    public static void testResetRemovesOnlyPositionAndReturnsToTheFirstBottomRight() {
        Map<String, Object> p = new HashMap<>(Map.of("fab_left", true, "fab_y", .2f, "fab_size", 76,
                "fab_icon", "colour", "fab_tap", "popup"));
        Map<String, Object> reset = ButtonPlace.reset();
        eq(java.util.Set.of("fab_left", "fab_y"), reset.keySet(), "reset changes only position");
        eq(null, reset.get("fab_left"), "remove the side key");
        eq(null, reset.get("fab_y"), "remove the fraction key");
        reset.forEach((key, value) -> { if (value == null) p.remove(key); else p.put(key, value); });
        // First placement has the existing 28 dp right and 36 dp bottom margins: 400-76-28=296, 800-76-36=688.
        float[] at = ButtonPlace.anchor(p, 400, 800, 76);
        close(296, at[0], "initial bottom right x after reset");
        close(688, at[1], "initial bottom right y after reset");
        eq(76, p.get("fab_size"), "position reset preserves size");
        eq("colour", p.get("fab_icon"), "position reset preserves icon");
        eq("popup", p.get("fab_tap"), "position reset preserves gestures");
        // First upward move after reset: (800 - 60 - 36 - 4)/740 = 700/740.
        close(700f / 740, y(ButtonPlace.nudge(Map.of(), 0, -1, 800, 60)), "up after reset starts at the drawn default");
    }

    private static float y(Map<String, Object> patch) { return (Float) patch.get("fab_y"); }
    private static void close(float want, float got, String what) {
        yes(Math.abs(want - got) < .00001f, what + ": expected " + want + ", got " + got);
    }
}
