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
        public Music music(float available, int count) {
            // shortcut: 7+ apps exceed a 336 dp piece minus its margins at 48 dp; add scrolling if that must fit.
            float pitch = Math.max(Bricks.TARGET, Math.min(scaled(PITCH), available / Math.max(1, count)));
            return new Music(pitch, Math.min(scaled(ICON), pitch * ICON / PITCH));
        }
        // Targets grow only with their glyph (never below 48 dp), so the packed controls leave the text its width.
        public int control(boolean play) { return Bricks.target((int) Math.ceil(scaled(play ? 36 : 24))); }
        public int margin() { return Bricks.TEXT_PAD; }
        public float artworkGap() { return scaled(16); }
        /** Remaining label width in pixels, rounded exactly as the row's fixed children. */
        public int textWidth(int width, float dp) {
            return Math.max(0, width - 2 * Math.round(margin() * dp) - Math.round(scaled(ICON) * dp)
                    - Math.round(artworkGap() * dp) - controlsFrom(0, dp));
        }
        public int controlStart(int width, float dp, int index) {
            return width - Math.round(margin() * dp) - controlsFrom(index, dp);
        }
        /** Pixel width of the controls from index (0 previous, 1 play, 2 next) to the end. */
        private int controlsFrom(int index, float dp) {
            int sum = 0;
            for (int i = index; i < 3; i++) sum += Math.round(control(i == 1) * dp);
            return sum;
        }
        public int height(boolean musicApps) { return row() * (musicApps ? 2 : 1); }
        public float controlInset(boolean play) { return (control(play) - scaled(play ? 36 : 24)) / 2; }
    }

    public record Music(float pitch, float icon) {
        public float target() { return Math.max(Bricks.TARGET, icon); }
    }

    public static boolean artistFits(int row, int title, int artist, int gap) {
        return title + artist + gap <= row;
    }

    /** Pixel positions of the two measured lines. */
    public static int[] textTops(int row, int title, int artist, int gap) {
        int block = artistFits(row, title, artist, gap) ? title + artist + gap : title;
        int top = Math.max(0, Math.round((row - block) / 2f));
        return new int[]{top, top + title + gap};
    }

    public static float progress(long position, long duration) {
        return duration <= 0 ? 0 : Math.max(0, Math.min(1, (float) ((double) position / duration)));
    }

    private MediaLayout() {}
}
