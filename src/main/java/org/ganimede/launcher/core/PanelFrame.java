package org.ganimede.launcher.core;

/** The widget panel's frame from the design mock (808 dp screen, panel at y=64, 690 high), in dp. */
public final class PanelFrame {
    public static final int CORNER_DP = 28;
    private static final int TOP_DP = 64, BOTTOM_GAP_DP = 54;

    /** The panel starts at 64 dp, lower when a tall status bar needs more. */
    public static int topDp(int statusBarDp) {
        return Math.max(TOP_DP, statusBarDp);
    }

    /** The panel ends 54 dp above the screen bottom, higher when a tall navigation bar needs more. */
    public static int bottomGapDp(int navigationBarDp) {
        return Math.max(BOTTOM_GAP_DP, navigationBarDp);
    }

    public static int heightDp(int screenDp, int statusBarDp, int navigationBarDp) {
        return Math.max(0, screenDp - topDp(statusBarDp) - bottomGapDp(navigationBarDp));
    }

    /** The room for widgets: the panel minus its header and bar, never less than 1 dp. */
    public static int capacityDp(int panelDp, int headerDp, int barDp) {
        return Math.max(1, panelDp - headerDp - barDp);
    }

    private PanelFrame() {}
}
