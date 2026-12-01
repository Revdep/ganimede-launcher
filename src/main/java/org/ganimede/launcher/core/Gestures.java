package org.ganimede.launcher.core;

/** What a finished swipe decides. Speeds in px/s, positive = down or right. */
public final class Gestures {
    /** The alphabet gesture's zone, from each physical edge, on both sides of the screen, always. */
    public static final int ALPHABET_ZONE_DP = 58;
    /** The letters move this far either way inside their zone (a 24 sp letter still fits its 58 dp, centre 9..49). */
    public static final int ALPHABET_OFFSET_MAX = 20;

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

    /** A tap answers at once unless a double or triple tap is set and fewer than three taps came. */
    public static boolean firesNow(int taps, boolean multi) {
        return !multi || taps >= 3;
    }

    /** Which tap action (0 single .. 2 triple) a run of taps means; more than three count as three. */
    public static int action(int taps) {
        return Math.min(3, taps) - 1;
    }

    /** Whether a button at x, w wide, rests nearer the left edge of a parent parentW wide. */
    public static boolean leftEdge(float x, float w, float parentW) {
        return x + w / 2f < parentW / 2f;
    }

    /** Whether x is inside the same reach from either physical side of the screen. */
    public static boolean atEitherEdge(float x, float width, float reach) {
        return Math.min(x, width - x) <= reach;
    }

    /**
     * A left swipe on Home opens the widget panel: clearly horizontal (1.5x its vertical travel) and either 48 dp long
     * or 16 dp at 300 dp/s. Travel and speed in dp, negative = left; the app list and alphabet column keep their own.
     */
    public static boolean opensWidgetPanel(float dxDp, float dyDp, float vxDpPerSecond, boolean listMode,
                                           boolean alphabetColumn) {
        return dxDp < 0 && Math.abs(dxDp) > Math.abs(dyDp) * 1.5f && !listMode && !alphabetColumn
                && (-dxDp >= 48 || (-dxDp >= 16 && -vxDpPerSecond >= 300));
    }

    /** Whether x is in the zone opposite the alphabet. */
    public static boolean inOppositeEdgeGap(float x, float width, float density, boolean alphabetOnLeft) {
        float zone = ALPHABET_ZONE_DP * density;
        return alphabetOnLeft ? x >= width - zone : x <= zone;
    }

    /** End padding that keeps apps before the alphabet's zone and its 14dp gap. */
    public static int alphabetEndPaddingDp() {
        return ALPHABET_ZONE_DP + 14;
    }

    /** Stored app offsets from older versions still begin outside the opposite-edge zone. */
    public static int effectiveAppsOffsetDp(int storedDp) {
        return Math.max(ALPHABET_ZONE_DP, storedDp);
    }

    /** The letters' offset as stored, held to what keeps them inside their zone (older versions allowed -20..40). */
    public static int alphabetOffsetDp(int storedDp) {
        return Math.max(-ALPHABET_OFFSET_MAX, Math.min(ALPHABET_OFFSET_MAX, storedDp));
    }

    private Gestures() {}
}
