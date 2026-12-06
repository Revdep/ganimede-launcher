package org.ganimede.launcher;

import java.util.Objects;

/** The one check the tests need: equal values, or a message saying what was expected. */
public final class Expect {
    public static void eq(Object expected, Object actual, String what) {
        if (!Objects.deepEquals(expected, actual))
            throw new AssertionError(what + ": expected " + show(expected) + ", got " + show(actual));
    }

    public static void yes(boolean condition, String what) {
        if (!condition) throw new AssertionError(what);
    }

    /** Equal within 0.01: float results of the morph maths are never exact. */
    public static void near(float expected, float actual, String what) {
        if (!(Math.abs(expected - actual) < 0.01f))
            throw new AssertionError(what + ": expected " + show(expected) + ", got " + show(actual));
    }

    /**
     * The complete text's width at {@code px}, measured with the Roboto the app carries, without Android or a system font
     * fallback (a glyph Roboto lacks, as "✓", is measured as its empty box). The tests run from the module's directory.
     */
    public static float roboto(String text, float px) {
        try {
            java.awt.Font font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, new java.io.File("src/main/assets/fonts/Roboto.ttf"));
            return (float) font.deriveFont(px).getStringBounds(text, new java.awt.font.FontRenderContext(null, true, true)).getWidth();
        } catch (java.awt.FontFormatException | java.io.IOException e) {
            throw new IllegalStateException("the carried Roboto cannot be read", e);
        }
    }

    /** Runs a body with the default time zone changed, and puts it back even when the body throws. */
    public static void inZone(String zone, Runnable body) {
        java.util.TimeZone was = java.util.TimeZone.getDefault();
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(zone));
            body.run();
        } finally {
            java.util.TimeZone.setDefault(was);
        }
    }

    /** A local time of 2026 in the default time zone (month as java.util.Calendar counts it, from 0). */
    public static long local(int month, int day, int hour, int minute) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.clear();
        c.set(2026, month, day, hour, minute, 0);
        return c.getTimeInMillis();
    }

    public interface Work { void run() throws Exception; }

    /** The bytes the current thread allocates while {@code w} runs (HotSpot's count): a test of a memory peak. */
    public static long allocated(Work w) throws Exception {
        com.sun.management.ThreadMXBean m = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        long before = m.getCurrentThreadAllocatedBytes();
        w.run();
        return m.getCurrentThreadAllocatedBytes() - before;
    }

    private static String show(Object o) {
        if (o instanceof int[]) return java.util.Arrays.toString((int[]) o);
        if (o instanceof float[]) return java.util.Arrays.toString((float[]) o);
        if (o instanceof Object[]) return java.util.Arrays.toString((Object[]) o);
        return String.valueOf(o);
    }

    private Expect() {}
}
