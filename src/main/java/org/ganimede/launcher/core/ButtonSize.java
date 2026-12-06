package org.ganimede.launcher.core;

import java.util.Map;

/** The button's size in Home dp; older installs keep their existing 60 dp. */
public final class ButtonSize {
    public static final String KEY = "fab_size";
    public static final int MIN = 40, MAX = 80, DEFAULT = 60, STEP = 4;

    private ButtonSize() {}

    public static int read(Map<String, ?> prefs) {
        return of(prefs.get(KEY));
    }

    /** The size from the one stored value; a wrong type or none reads as the default. */
    public static int of(Object stored) {
        return clamp(stored instanceof Integer ? (Integer) stored : DEFAULT);
    }

    public static int step(int size, int direction) {
        return clamp(size + Integer.signum(direction) * STEP);
    }

    public static int pull(int size, float dyDp) {
        return clamp(size + Math.round(-dyDp / STEP) * STEP);
    }

    public static int clamp(int size) { return Math.max(MIN, Math.min(MAX, size)); }
}
