package org.ganimede.launcher.core;

/** Precision for a finger: values on a grid, and the page a carousel settles on. */
public final class Snap {
    /** v on the nearest multiple of step. */
    public static int grid(int v, int step) {
        return Math.round((float) v / step) * step;
    }

    /**
     * The page a carousel settles on after a release at scroll x: the one whose start is nearest, and when the speed
     * passes {@code minVelocity} one page further in its direction. Velocity is positive toward later pages, as
     * HorizontalScrollView.fling gives it; the page never leaves 0..last.
     */
    public static int page(int[] starts, int x, float velocity, float minVelocity) {
        int nearest = 0;
        for (int i = 1; i < starts.length; i++) if (Math.abs(starts[i] - x) < Math.abs(starts[nearest] - x)) nearest = i;
        if (velocity > minVelocity) nearest++;
        else if (velocity < -minVelocity) nearest--;
        return Math.max(0, Math.min(starts.length - 1, nearest));
    }

    private Snap() {}
}
