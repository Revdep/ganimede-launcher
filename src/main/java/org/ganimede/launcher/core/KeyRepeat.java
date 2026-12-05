package org.ganimede.launcher.core;

/** The pace of a held − / + (issue 201): Android's key repeat, then faster once held for a second. */
public final class KeyRepeat {
    /** Held this long (ms), the repeats come every FAST ms. */
    static final long FAST_AFTER = 1000, FAST = 25;

    /**
     * When, in ms after the finger went down, the {@code n}-th repeated step falls (n from 1): the first at {@code timeout}
     * (ViewConfiguration.getKeyRepeatTimeout()), then one every {@code delay} (getKeyRepeatDelay()) until FAST_AFTER, then
     * one every FAST.
     */
    public static long at(int n, int timeout, int delay) {
        long t = timeout;
        for (int i = 1; i < n; i++) t += t >= FAST_AFTER ? FAST : delay;
        return t;
    }

    private KeyRepeat() {}
}
