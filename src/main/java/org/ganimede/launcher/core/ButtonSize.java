package org.ganimede.launcher.core;

import java.util.Map;

/** The button's size in Home dp; older installs keep their existing 60 dp. */
public final class ButtonSize {
    public static final String KEY = "fab_size";
    public static final int MIN = 40, MAX = 80, DEFAULT = 60, STEP = 4;

    private ButtonSize() {}

    public static int read(Map<String, ?> prefs) {
        Object value = prefs.get(KEY);
        return clamp(value instanceof Integer ? (Integer) value : DEFAULT);
    }

    public static int step(int size, int direction) {
        return clamp(size + Integer.signum(direction) * STEP);
    }

    public static int pull(int size, float dyDp) {
        return clamp(size + Math.round(-dyDp / STEP) * STEP);
    }

    public static int clamp(int size) { return Math.max(MIN, Math.min(MAX, size)); }
}
