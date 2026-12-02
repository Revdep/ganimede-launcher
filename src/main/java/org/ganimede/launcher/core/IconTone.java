package org.ganimede.launcher.core;

/** How the colours of an app's own icon, with no usable silhouette (issue 158), are carried to the theme: one pixel at a time. */
public final class IconTone {
    /**
     * The icon pixel {@code pixel} (ARGB) drawn for the theme glyph colour {@code tint} on a screen of {@code ground}
     * (opaque): its brightness picks a colour between the darker and the lighter of the two, so the tones keep their
     * order and, as the tint and the ground contrast, stay apart; its alpha stays.
     */
    public static int map(int pixel, int tint, int ground) {
        int light = (((pixel >> 16) & 0xFF) * 54 + ((pixel >> 8) & 0xFF) * 183 + (pixel & 0xFF) * 19) >> 8;
        boolean tintLighter = Colors.luminance(tint) > Colors.luminance(ground);
        int lo = tintLighter ? ground : tint, hi = tintLighter ? tint : ground, out = pixel & 0xFF000000;
        for (int s = 16; s >= 0; s -= 8) {
            int l = (lo >> s) & 0xFF, h = (hi >> s) & 0xFF;
            out |= (l + (h - l) * light / 255) << s;
        }
        return out;
    }

    private IconTone() {}
}
