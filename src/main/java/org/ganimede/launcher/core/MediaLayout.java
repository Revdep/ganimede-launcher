package org.ganimede.launcher.core;

import java.util.List;

/** The approved music player's geometry (dp), shared by Home and Customize. */
public final class MediaLayout {
    public static final int ROW = 56, ICON = 48, PITCH = 60;
    /**
     * Issue 252, the compact player at its start size (design/genera-lettore-compatto.py): the ring round the cover, the
     * cover, the gap from the ring to the keys, a key's target.
     */
    private static final float RING = 60, COVER = 52, GAP = 12, KEY = 48;
    /** The least ring on a narrow Home (the user, 9/12): under a room of 24 + 4 × 48 dp the keys give way instead. */
    private static final float RING_MIN = 24;
    private static final int KEYS = 4;
    /** 252 D16, the player's look on the Agenda's and the badge's controls: Settings, Home and Backup share these names. */
    public static final String BACKGROUND_KEY = "media_bg", ALPHA_KEY = "media_alpha", TEXT_KEY = "media_text", OUTLINE_KEY = "media_outline";
    /** See-through as before (D16a); the outline's first tile, «None» (D16d). */
    public static final int DEFAULT_ALPHA = 0, NO_OUTLINE = 0;

    /** D16c: the colour chosen for the title, the author and the glyphs; Automatic, the Agenda's ({@link EventList#textColor}). */
    public static int textColor(int chosen, int alpha, int homeText, int backgroundText) {
        return FolderLook.automatic(chosen) ? EventList.textColor(alpha, homeText, backgroundText) : chosen;
    }

    public static Geometry at(int size) {
        return new Geometry(scale(size));
    }

    private static float scale(int size) {
        Bricks.Spec s = Bricks.find("media");
        return Bricks.clampSize(s, size) / (float) s.sdef();
    }

    /**
     * Issue 252, the compact player at a size in the room the alphabet leaves ({@code room} dp; ≤ 0: not measured, as the
     * size draws it). Larger than the room: when the mock's group fits, all of it shrinks in proportion to fill it (point 11);
     * else (a narrow Home, point 10) the gap gives way first, then the ring down to 24 dp (the user, 9/12), then the keys;
     * there the title and the glyphs keep the size's scale, no larger than the mock's (D10).
     */
    public static Group group(int size, int room) {
        float k = scale(size);
        Group natural = new Group(k, GAP * k, Math.max(KEY, KEY * k), k);
        if (room <= 0 || natural.width() <= room) return natural;
        if (room >= RING + GAP + KEYS * KEY) {
            float f = room / (RING + GAP + KEYS * KEY);
            return new Group(f, GAP * f, KEY * f, f);
        }
        float kn = Math.min(k, 1), rest = room - RING * kn - KEYS * KEY;
        if (rest >= 0) return new Group(kn, rest, KEY, kn);
        float ring = Math.max(RING_MIN, room - KEYS * KEY);
        return new Group(ring / RING, 0, (room - ring) / KEYS, kn);
    }

    /**
     * The group: the ring's square at {@code scale}, then from {@code gap} dp after it the keys, each {@code key} dp; the
     * title, the author and the glyphs at {@code text}.
     */
    public record Group(float scale, float gap, float key, float text) {
        public float ring() { return RING * scale; }
        public float cover() { return COVER * scale; }
        /** The four keys' width even when the ±10 s keys are hidden (point 8: the group keeps its width). */
        public float width() { return ring() + gap + KEYS * key; }
        /** The title's {@code line} (dp, measured from its font by the shell: D4) over the keys. */
        public float height(float line) { return line + key; }
        public float keyStart(int i) { return ring() + gap + i * key; }

        /** The same group is the same ring, gap and keys: its text follows the size, not the room, so it is not compared (D5). */
        @Override public boolean equals(Object o) {
            return o instanceof Group g && g.scale == scale && g.gap == gap && g.key == key;
        }

        @Override public int hashCode() { return java.util.Objects.hash(scale, gap, key); }
    }

    /** Point 6: ⏮ ↺ ↻ ⏭, Glyph's names; the ±10 s keys only while the app has a way to jump (issues 234, 239). */
    public static List<String> keys(boolean seek) {
        return seek ? List.of("previous", "seekBack", "seekForward", "next") : List.of("previous", "next");
    }

    /**
     * Point 11 and D5, where the size's + stops (issue 234's limit): the first size whose group is the next one's, none:
     * the largest; never under the start size (the user, 9/12: the text still grows up to it on a narrow Home, D10).
     */
    public static int maxSize(int room) {
        Bricks.Spec s = Bricks.find("media");
        for (int size = s.smin(); size < s.smax(); size += s.sstep())
            if (group(size, room).equals(group(size + s.sstep(), room))) return Math.max(size, s.sdef());
        return s.smax();
    }

    /** A ±10 s key's arrow on Glyph's 24-unit grid: Canvas.drawArc's circle, start and sweep (degrees), and its head (wing, tip, wing). */
    public record Arrow(float cx, float cy, float r, float start, float sweep, float[] head) {}

    /** Point 7, from the mock: ↺ open at the top left, its head at the top pointing left; ↻ its mirror. */
    public static Arrow seekArrow(boolean forward) {
        return forward ? new Arrow(12, 13, 8, 270, -270, new float[]{9.2f, 2.4f, 12, 5, 9.2f, 7.6f})
                : new Arrow(12, 13, 8, 270, 270, new float[]{14.8f, 2.4f, 12, 5, 14.8f, 7.6f});
    }

    public record Geometry(float scale) {
        public float scaled(float dp) { return dp * scale; }
        public int row() { return Bricks.target(Math.round(scaled(ROW))); }
        public int iconTarget() { return Bricks.target(Math.round(scaled(ICON))); }
        public Music music(float available, int count) {
            float pitch = Math.max(Bricks.TARGET, Math.min(scaled(PITCH), available / Math.max(1, count)));
            return new Music(pitch, Math.min(scaled(ICON), pitch * ICON / PITCH));
        }
        /** D6: at the 48 dp minimum the apps are wider than the piece: the row scrolls sideways, no app is lost. */
        public boolean musicScrolls(float available, int count) {
            return music(available, count).pitch() * count > available + .01f;
        }
        public int margin() { return Bricks.TEXT_PAD; }
    }

    public record Music(float pitch, float icon) {
        public float target() { return Math.max(Bricks.TARGET, icon); }
    }

    public static float progress(long position, long duration) {
        return duration <= 0 ? 0 : Math.max(0, Math.min(1, (float) ((double) position / duration)));
    }

    private MediaLayout() {}
}
