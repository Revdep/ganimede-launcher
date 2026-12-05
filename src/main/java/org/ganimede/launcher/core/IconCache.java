package org.ganimede.launcher.core;

/** How much memory the drawn-icon cache (Icons) may take. */
public final class IconCache {
    private static final int MB = 1024 * 1024;

    /** A quarter of the app's memory class (MB, ActivityManager.getMemoryClass), from 24 MB to 96 MB. */
    public static int bytes(int memoryClassMb) {
        return Math.max(24, Math.min(96, memoryClassMb / 4)) * MB;
    }

    /**
     * A drawn app icon's cache key, from what a reload of the app gives again (a new Drawable each time): the app's key
     * (with its profile), its install, what its icon was resolved for, then the look and the size it is drawn in.
     */
    public static String key(String appKey, String installed, String resolvedFor, String look, int px) {
        return appKey + '\0' + installed + '\0' + resolvedFor + '\0' + look + '\0' + px;
    }

    private IconCache() {}
}
