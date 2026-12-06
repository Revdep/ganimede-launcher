package org.ganimede.launcher.core;

/** The approved music player's geometry (dp), shared by Home and Customize. */
public final class MediaLayout {
    public static final int ROW = 56, ICON = 48, PITCH = 60;

    public static Geometry at(int size) {
        Bricks.Spec s = Bricks.find("media");
        return new Geometry(Bricks.clampSize(s, size) / (float) s.sdef());
    }

    public record Geometry(float scale) {
        public float scaled(float dp) { return dp * scale; }
        public int row() { return Bricks.target(Math.round(scaled(ROW))); }
        public int iconTarget() { return Bricks.target(Math.round(scaled(ICON))); }
        // Only the visible controls scale: spare touch padding must not squeeze the text out of the row.
        public int control(boolean play) { return Bricks.target((int) Math.ceil(scaled(play ? 36 : 24))); }
        public int margin() { return Bricks.TEXT_PAD; }
        public float artworkGap() { return scaled(16); }
        public int height(boolean musicApps) { return row() * (musicApps ? 2 : 1); }
        public float controlInset(boolean play) { return (control(play) - scaled(play ? 36 : 24)) / 2; }
    }

    /** Pixel positions of the two measured lines. */
    public static int[] textTops(int row, int title, int artist, int gap) {
        int top = Math.max(0, Math.round((row - title - artist - gap) / 2f));
        return new int[]{top, top + title + gap};
    }

    public static float progress(long position, long duration) {
        return duration <= 0 ? 0 : Math.max(0, Math.min(1, (float) ((double) position / duration)));
    }

    private MediaLayout() {}
}
