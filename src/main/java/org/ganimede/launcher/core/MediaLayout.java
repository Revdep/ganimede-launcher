package org.ganimede.launcher.core;

/** The approved music player's geometry (dp), shared by Home and Customize. */
public final class MediaLayout {
    public static final int ROW = 56, ICON = 48, PITCH = 60;

    public static Geometry at(int size) {
        Bricks.Spec s = Bricks.find("media");
        return new Geometry(Bricks.clampSize(s, size) / (float) s.sdef());
    }

    /** At a size, drawn no larger than a piece {@code width} dp wide allows (issue 234). */
    public static Geometry at(int size, int width) {
        return at(Math.min(size, maxSize(width)));
    }

    /**
     * Issue 234, «Limita la dimensione»: the largest size whose margins, artwork and five controls fit a piece {@code width}
     * dp wide side by side (title at 0), with or without seek; the smallest when none does; none measured yet (≤ 0): no limit.
     */
    public static int maxSize(int width) {
        Bricks.Spec s = Bricks.find("media");
        for (int size = s.smax(); ; size -= s.sstep()) {
            Geometry g = at(size);
            if (width <= 0 || size <= s.smin() || g.controlStart(width, 1, 0, true) >= g.margin() + g.scaled(ICON)) return size;
        }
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
        /** «Bersagli stretti» (issue 234): the glyph plus 8 dp a side, at most max(48, glyph), so the packed controls leave the text its width. */
        public int control(boolean play) {
            int glyph = (int) Math.ceil(scaled(play ? 36 : 24));
            return Math.min(Bricks.target(glyph), glyph + 16);
        }
        public int margin() { return Bricks.TEXT_PAD; }
        public float artworkGap() { return scaled(16); }
        /** Remaining label width in pixels, rounded exactly as the row's fixed children. */
        public int textWidth(int width, float dp, boolean seek) {
            return Math.max(0, width - 2 * Math.round(margin() * dp) - Math.round(scaled(ICON) * dp)
                    - Math.round(artworkGap() * dp) - controlsFrom(0, dp, seek));
        }
        public int controlStart(int width, float dp, int index, boolean seek) {
            return width - Math.round(margin() * dp) - controlsFrom(index, dp, seek);
        }
        /**
         * Pixel width of the controls from index to the end: previous, play, next; with seek (issue 234)
         * previous, −10 s, play, +10 s, next. Play is always the middle one.
         */
        private int controlsFrom(int index, float dp, boolean seek) {
            int count = seek ? 5 : 3, sum = 0;
            for (int i = index; i < count; i++) sum += Math.round(control(i == count / 2) * dp);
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
