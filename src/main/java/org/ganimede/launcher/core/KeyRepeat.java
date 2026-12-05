package org.ganimede.launcher.core;

/** The pace of a held − / + (issue 201): Android's key repeat, then faster once held for a second and 0.6 s of slow steps. */
public final class KeyRepeat {
    /** Held FAST_AFTER ms, and SLOW_FOR ms past the first repeat, the repeats come every FAST ms. */
    static final long FAST_AFTER = 1000, SLOW_FOR = 600, FAST = 25;

    /**
     * When, in ms after the finger went down, the {@code n}-th repeated step falls (n from 1): the first at {@code timeout}
     * (ViewConfiguration.getKeyRepeatTimeout()), then one every {@code delay} (getKeyRepeatDelay()) until max(FAST_AFTER,
     * timeout + SLOW_FOR), so a long Accessibility "Touch & hold delay" still gets its slow steps, then one every FAST.
     */
    public static long at(int n, int timeout, int delay) {
        long t = timeout, fast = Math.max(FAST_AFTER, timeout + SLOW_FOR);
        for (int i = 1; i < n; i++) t += t >= fast ? FAST : delay;
        return t;
    }

    private KeyRepeat() {}
}
