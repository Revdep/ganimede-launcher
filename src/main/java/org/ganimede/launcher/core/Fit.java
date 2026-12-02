package org.ganimede.launcher.core;

import java.util.List;
import java.util.Comparator;
import java.util.TreeSet;

/** Keeps the parts of the home moved in Settings on the screen and off each other. */
public final class Fit {
    /** The default List-mode layout, top to bottom; collision resolution uses the actual rectangles. */
    public static final List<String> LIST_ORDER = List.of("list_clock_y", "list_line_y", "list_media_y", "list_event_y", "list_apps_y");

    /**
     * Shifts in px that keep the rectangles inside [lo, hi] and off each other. The pinned part stays where requested;
     * an invaded part moves to the nearer feasible side, pushing a chain if needed. Array order only breaks ties.
     */
    public static int[] stack(int[] top, int[] bottom, int[] left, int[] right, int[] shift, int lo, int hi, int pinned) {
        int n = top.length;
        int[] t = new int[n], h = new int[n], out = new int[n];
        for (int i = 0; i < n; i++) {
            h[i] = bottom[i] - top[i];
            t[i] = Math.max(lo, Math.min(hi - h[i], top[i] + shift[i]));
        }
        boolean hasPin = pinned >= 0 && pinned < n;
        if (hasPin) {
            int[] fitted = settle(pinned, t, h, left, right, lo, hi, 0);
            if (fitted != null) t = fitted;
        }
        for (int i = 0; i < n; i++) {
            int[] fitted = settle(i, t, h, left, right, lo, hi, hasPin ? 1 << pinned : 0);
            if (fitted == null && (!hasPin || i != pinned)) {
                for (int to : places(i, t, h, left, right, lo, hi)) {
                    int[] attempt = t.clone();
                    attempt[i] = to;
                    fitted = settle(i, attempt, h, left, right, lo, hi, hasPin ? 1 << pinned : 0);
                    if (fitted != null) break;
                }
            }
            if (fitted != null) t = fitted;
        }
        // If a pin splits the available room into gaps too small for its neighbours, it must give way too.
        for (int i = 0; i < n; i++) {
            int[] fitted = settle(i, t, h, left, right, lo, hi, 0);
            if (fitted != null) t = fitted;
        }
        for (int i = 0; i < n; i++) out[i] = t[i] - top[i];
        return out;
    }

    /** Keep this part and its pushing ancestors fixed; try the other side if a chain hits an edge. */
    private static int[] settle(int i, int[] t, int[] h, int[] left, int[] right, int lo, int hi, int fixed) {
        for (int j = 0; j < t.length; j++) {
            if (i == j || h[i] == 0 || h[j] == 0 || left[i] >= right[j] || left[j] >= right[i]
                    || t[i] >= t[j] + h[j] || t[j] >= t[i] + h[i]) continue;
            if ((fixed & (1 << j)) != 0) return null;
            for (int to : places(j, t, h, left, right, lo, hi)) {
                int[] attempt = t.clone();
                attempt[j] = to;
                attempt = settle(j, attempt, h, left, right, lo, hi, fixed | (1 << i));
                if (attempt != null) {
                    attempt = settle(i, attempt, h, left, right, lo, hi, fixed);
                    if (attempt != null) return attempt;
                }
            }
            return null;
        }
        return t;
    }

    /** Every possible gap starts at an edge of the screen or another overlapping column. Nearest first. */
    private static TreeSet<Integer> places(int i, int[] t, int[] h, int[] left, int[] right, int lo, int hi) {
        int wanted = t[i];
        TreeSet<Integer> places = new TreeSet<>(Comparator.comparingInt((Integer to) -> Math.abs(to - wanted))
                .thenComparing(Comparator.reverseOrder()));
        places.add(lo);
        places.add(hi - h[i]);
        for (int k = 0; k < t.length; k++) if (k != i && left[i] < right[k] && left[k] < right[i]) {
            places.add(t[k] - h[i]);
            places.add(t[k] + h[k]);
        }
        places.removeIf(to -> to < lo || to + h[i] > hi);
        return places;
    }

    /** The offset (dp) to save back when a limit moved a part more than 1 dp from where it was asked; null when it stayed. */
    public static Integer saveBack(int fitPx, int wantPx, float density) {
        return Math.abs(fitPx - wantPx) > density ? Integer.valueOf(Math.round(fitPx / density)) : null;
    }

    /**
     * The settings preview's placeholder of an empty part takes {@code room} px from {@code at}, after the Home's fit: how
     * far each part moves down. The parts not wholly above it move together, by the room, or further if one of them
     * started above it, so none is covered; the others stay.
     */
    public static int[] makeRoom(int[] top, int[] bottom, int at, int room) {
        int push = room;
        for (int i = 0; i < top.length; i++) if (bottom[i] > at) push = Math.max(push, at + room - top[i]);
        int[] out = new int[top.length];
        for (int i = 0; i < top.length; i++) out[i] = bottom[i] > at ? push : 0;
        return out;
    }

    private Fit() {}
}
