package org.ganimede.launcher.core;

/** Bounds declared by an imported image before Android is allowed to decode it. */
public final class ImageLimits {
    private static final int MAX_SIDE = 16_384;
    private static final long MAX_PIXELS = 100_000_000L;

    public static boolean acceptable(int width, int height) {
        return width > 0 && height > 0 && width <= MAX_SIDE && height <= MAX_SIDE
                && (long) width * height <= MAX_PIXELS;
    }

    /** What to do to a decoded photo so it shows upright: rotate (degrees) first, then mirror. */
    public record Orientation(int rotate, boolean flipX, boolean flipY) {
        public boolean isIdentity() { return rotate == 0 && !flipX && !flipY; }
    }

    /** Maps an EXIF Orientation value (1-8); anything else is left as it is. */
    public static Orientation orientation(int exif) {
        return switch (exif) {
            case 2 -> new Orientation(0, true, false);
            case 3 -> new Orientation(180, false, false);
            case 4 -> new Orientation(0, false, true);
            case 5 -> new Orientation(90, true, false);
            case 6 -> new Orientation(90, false, false);
            case 7 -> new Orientation(-90, true, false);
            case 8 -> new Orientation(-90, false, false);
            default -> new Orientation(0, false, false);
        };
    }

    /** The button icon to show: a custom choice whose image is gone (restored backup) reads as the default. */
    public static String shownIcon(String chosen, boolean loaded, boolean hasImage) {
        return chosen.equals("custom") && loaded && !hasImage ? "default" : chosen;
    }

    private ImageLimits() {}
}
