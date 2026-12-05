package org.ganimede.launcher.core;

/** A Settings slider's bar: positions 0..count, each {@code step} above {@code min}. */
public final class SliderSteps {
    private SliderSteps() {}

    /** The bar's last position: the whole steps from min to max. */
    public static int count(int min, int max, int step) { return (max - min) / step; }

    /** The value at position {@code i}. */
    public static int value(int min, int step, int i) { return min + i * step; }

    /** The position nearest {@code current} (half a step rounds up), kept within 0..count. */
    public static int index(int current, int min, int max, int step) {
        return Math.max(0, Math.min(count(min, max, step), Math.round((float) (current - min) / step)));
    }
}
