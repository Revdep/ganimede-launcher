package org.ganimede.launcher.core;

/** The approved music player's geometry (dp), shared by Home and Customize. */
public final class MediaLayout {
    public static final int ROW = 56, ICON = 48, PITCH = 60, LABEL = 72;

    public static int height(boolean musicApps) { return ROW * (musicApps ? 2 : 1); }

    public static float progress(long position, long duration) {
        return duration <= 0 ? 0 : Math.max(0, Math.min(1, (float) ((double) position / duration)));
    }

    private MediaLayout() {}
}
