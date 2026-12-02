package org.ganimede.launcher.core;

import java.util.List;

/** Keeps the parts of the home moved in Settings on the screen and off each other. */
public final class Fit {
    /** The fixed List-mode order, top to bottom: the order of parts that overlap when nothing is moved. */
    public static final List<String> LIST_ORDER = List.of("list_clock_y", "list_line_y", "list_media_y", "list_event_y", "list_apps_y");

    /** Every part as wide as the others: all of them overlap in x, so each one stacks under the ones above it. */
    public static int[] stack(int[] top, int[] bottom, int[] shift, int lo, int hi, int pinned) {
        int[] left = new int[top.length], right = new int[top.length];
        java.util.Arrays.fill(right, 1);
        return stack(top, bottom, left, right, shift, lo, hi, pinned);
    }

    /**
     * Parts listed top to bottom (their laid-out top/bottom, left/right and the shift asked for): the shifts that keep
     * each one inside [lo, hi] and off the parts it overlaps in x, as close to what was asked as fits. Two parts whose
     * [left, right) do not intersect may share a height. Part `pinned` (the one just moved; -1 for none, then the top
     * wins) goes where it was asked and pushes the parts it overlaps until they reach an edge.
     */
    public static int[] stack(int[] top, int[] bottom, int[] left, int[] right, int[] shift, int lo, int hi, int pinned) {
        int n = top.length;
        int[] t = new int[n], h = new int[n], out = new int[n];
        for (int i = 0; i < n; i++) { t[i] = top[i] + shift[i]; h[i] = bottom[i] - top[i]; }
        if (pinned >= 0 && pinned < n) {
            for (int i = pinned - 1; i >= 0; i--)
                for (int j = i + 1; j <= pinned; j++) if (overlap(i, j, left, right)) t[i] = Math.min(t[i], t[j] - h[i]);
            for (int i = pinned + 1; i < n; i++)
                for (int j = 0; j < i; j++) if (overlap(i, j, left, right)) t[i] = Math.max(t[i], t[j] + h[j]);
        }
        for (int i = 0; i < n; i++) t[i] = under(i, t, h, left, right, lo);
        for (int i = n - 1; i >= 0; i--) {
            t[i] = Math.min(t[i], hi - h[i]);
            for (int j = i + 1; j < n; j++) if (overlap(i, j, left, right)) t[i] = Math.min(t[i], t[j] - h[i]);
        }
        for (int i = 0; i < n; i++) t[i] = under(i, t, h, left, right, lo);
        for (int i = 0; i < n; i++) out[i] = t[i] - top[i];
        return out;
    }

    private static boolean overlap(int i, int j, int[] left, int[] right) { return left[i] < right[j] && left[j] < right[i]; }

    /** Part i's top, no higher than `lo` nor than the bottom of a part above it that it overlaps. */
    private static int under(int i, int[] t, int[] h, int[] left, int[] right, int lo) {
        int low = Math.max(t[i], lo);
        for (int j = 0; j < i; j++) if (overlap(i, j, left, right)) low = Math.max(low, t[j] + h[j]);
        return low;
    }

    /** The offset (dp) to save back when a limit moved a part more than 1 dp from where it was asked; null when it stayed. */
    public static Integer saveBack(int fitPx, int wantPx, float density) {
        return Math.abs(fitPx - wantPx) > density ? Integer.valueOf(Math.round(fitPx / density)) : null;
    }

    private Fit() {}
}
