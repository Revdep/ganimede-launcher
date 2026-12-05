package org.ganimede.launcher.core;

/** The approved music player's geometry (dp), shared by Home and Customize. */
public final class MediaLayout {
    public static final int ROW = 56, ICON = 48, PITCH = 60;

    public static int height(boolean musicApps) { return ROW * (musicApps ? 2 : 1); }

    public record Columns(int icon, int label) {}

    public static Columns columns(Magnets.Box piece, Magnets.Box favourites, int iconSize) {
        return new Columns(favourites.x() + FavouriteRow.iconStartDp() - piece.x(),
                favourites.x() + FavouriteRow.labelStartDp(iconSize) - piece.x());
    }

    /** Pixel positions of the two measured lines. */
    public static int[] textTops(int row, int title, int artist, int gap) {
        int top = Math.max(0, Math.round((row - title - artist - gap) / 2f));
        return new int[]{top, top + title + gap};
    }

    public static float progress(long position, long duration) {
        return duration <= 0 ? 0 : Math.max(0, Math.min(1, (float) ((double) position / duration)));
    }

    private MediaLayout() {}
}
