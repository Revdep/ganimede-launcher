package org.ganimede.launcher.core;

/** What a finished swipe decides. Speeds in px/s, positive = down or right. */
public final class Gestures {
    /** The alphabet gesture's zone, from each physical edge, on both sides of the screen, always. */
    public static final int ALPHABET_ZONE_DP = 58;

    /** A bottom sheet pulled down by ty px closes past a quarter of its height or on a quick flick, if the finger lifted. */
    public static boolean sheetCloses(boolean lifted, float ty, float height, float vy, float flick) {
        return lifted && (ty > height / 4f || vy > flick);
    }

    /** A card dragged dx px sideways is thrown away past a third of its width. */
    public static boolean thrown(float dx, float width) {
        return Math.abs(dx) > width / 3f;
    }

    /** Whether one axis has moved past touch slop and farther than the other axis. */
    public static boolean startsDrag(float primary, float cross, float slop) {
        return Math.abs(primary) > slop && Math.abs(primary) > Math.abs(cross);
    }

    /**
     * A touch that began in the strip opposite the alphabet, now moved (dx, dy): 1 = clearly sideways, the row under it
     * keeps it; 2 = clearly vertical (the cross axis counts 1.5x), the alphabet takes it; 0 = not decided yet.
     */
    public static int edgeDrag(float dx, float dy, float slop) {
        return startsDrag(dx, dy, slop) ? 1 : startsDrag(dy, dx * 1.5f, slop) ? 2 : 0;
    }

    /**
     * After a long-press opened an icon's menu, the finger moved (dx, dy): from the slop on, in any direction, the menu
     * closes and the icon is picked up to be dragged; short of it, the press was held in place and the menu stays.
     */
    public static boolean pickedUp(float dx, float dy, float slop) {
        return Math.hypot(dx, dy) >= slop;
    }

    /**
     * The second touch of a double tap, (dx, dy) from where it went down: it counts once lifted, and only if it stayed
     * within the slop, so a tap and a quick swipe are no double tap (issue 182).
     */
    public static boolean doubleTapped(boolean lifted, float dx, float dy, float slop) {
        return lifted && Math.hypot(dx, dy) < slop;
    }

    /** The status bar panel a swipe down on Home pulls, with the StatusBarManager method that pulls it. */
    public enum Shade {
        NOTIFICATIONS("expandNotificationsPanel"), QUICK_SETTINGS("expandSettingsPanel");

        public final String panel;

        Shade(String panel) { this.panel = panel; }
    }

    /**
     * With the split shade option on, a swipe down begun in the right half (startX >= width / 2, physical, so the same in
     * RTL) pulls quick settings, as on OEM launchers with a split shade; otherwise notifications (issue 249).
     */
    public static Shade shadeTarget(float startX, float width, boolean option) {
        return option && startX >= width / 2f ? Shade.QUICK_SETTINGS : Shade.NOTIFICATIONS;
    }

    /** A tap answers at once unless a double or triple tap is set and fewer than three taps came. */
    public static boolean firesNow(int taps, boolean multi) {
        return !multi || taps >= 3;
    }

    /** Which tap action (0 single .. 2 triple) a run of taps means; more than three count as three. */
    public static int action(int taps) {
        return Math.min(3, taps) - 1;
    }

    /** Whether x is inside the same reach from either physical side of the screen. */
    public static boolean atEitherEdge(float x, float width, float reach) {
        return Math.min(x, width - x) <= reach;
    }

    /**
     * A left swipe on Home opens the widget panel: clearly horizontal (1.5x its vertical travel) and either 48 dp long
     * or 16 dp at 300 dp/s. Travel and speed in dp, negative = left; the app list and alphabet column keep their own,
     * and a touch already claimed by the Ganimede button or a row never opens it.
     */
    public static boolean opensWidgetPanel(float dxDp, float dyDp, float vxDpPerSecond, boolean listMode,
                                           boolean alphabetColumn, boolean claimed) {
        return dxDp < 0 && Math.abs(dxDp) > Math.abs(dyDp) * 1.5f && !listMode && !alphabetColumn && !claimed
                && (-dxDp >= 48 || (-dxDp >= 16 && -vxDpPerSecond >= 300));
    }

    /**
     * A touch that began on the Home player, now moved (dxDp, dyDp), turns its page with two or more pages (issue 240):
     * past the touch slop, clearly sideways (1.5x its vertical travel, as the widget panel), either way, outside the app
     * list, not begun in the alphabet column, not already claimed. The strip opposite the alphabet is no exception: its
     * sideways moves are the row's (edgeDrag 1, spec 17). Finger left = next page in every language (spec 16).
     */
    public static boolean dragsPlayer(float dxDp, float dyDp, float slopDp, int pages, boolean onPlayer, boolean listMode,
                                      boolean alphabetColumn, boolean claimed) {
        return pages >= 2 && onPlayer && !listMode && !alphabetColumn && !claimed && startsDrag(dxDp, dyDp * 1.5f, slopDp);
    }

    /** Whether x is in the zone opposite the alphabet. */
    public static boolean inOppositeEdgeGap(float x, float width, float density, boolean alphabetOnLeft) {
        float zone = ALPHABET_ZONE_DP * density;
        return alphabetOnLeft ? x >= width - zone : x <= zone;
    }

    private Gestures() {}
}
