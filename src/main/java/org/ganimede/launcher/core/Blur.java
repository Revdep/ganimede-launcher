package org.ganimede.launcher.core;

/**
 * The blur radius (issue 200): behind the Home, app list and Settings windows (blur behind), through the pop-ups' own
 * background (background blur). A percentage, linear up to 150 px at 100 % (the cap the AOSP "Window blurs" guide
 * advises), and which percentage each state uses. Android 12 (API 31) or later only: 0 below.
 */
public final class Blur {
    public static final int API = 31, MAX_PX = 150;

    private Blur() {}

    public static int px(int percent) {
        return Math.max(0, Math.min(100, percent)) * MAX_PX / 100;
    }

    /** The Home: the wallpaper's blur ("blur_home"). */
    public static int home(int sdk, int wallpaper) {
        return sdk < API ? 0 : px(wallpaper);
    }

    /** The app list: the strength ("blur") when the blur is on, else the Home's. */
    public static int list(int sdk, int wallpaper, boolean on, int strength) {
        return home(sdk, on ? strength : wallpaper);
    }

    /** A pop-up at {@code progress} of its opening (0 folded, 1 open), as its veil: the strength when the blur is on, else none. */
    public static int popup(int sdk, boolean on, int strength, float progress) {
        return popupAt(popupMax(sdk, on, strength), progress);
    }

    /** A pop-up's full radius, read once when it opens and again when a setting changes (issue 221): the strength when the blur is on, else none. */
    public static int popupMax(int sdk, boolean on, int strength) {
        return on ? home(sdk, strength) : 0;
    }

    /** The radius of a pop-up whose full radius is {@code max} at {@code progress} of its veil: the only per-frame work. */
    public static int popupAt(int max, float progress) {
        return Math.round(max * Math.max(0f, Math.min(1f, progress)));
    }

    /** Whether a radius {@code px} differs from the one last applied ({@code last}, -1 when none yet): a window gets each radius once. */
    public static boolean changed(int last, int px) {
        return last != px;
    }

    /**
     * How much of its veil and blur a pop-up at {@code progress} adds while the finger holds the slider of {@code held}
     * (null: none), {@code hold} of the way through the hold's fade (0 none, 1 all; the key stays held
     * until the fade back ends): the wallpaper's blur fades the veil out, so the preview shows the Home's own; any other
     * keeps a pop-up's.
     */
    public static float veil(String held, float progress, float hold) {
        return "blur_home".equals(held) ? progress * (1 - Math.max(0f, Math.min(1f, hold))) : progress;
    }

    /**
     * Why the system draws no window blurs (issue 203, Specifica 3), the line over the greyed blur controls: battery saver
     * ({@code powerSave}), blurs turned off in Developer options ({@code blursOff}), else a phone without blur.
     */
    public static String reason(boolean powerSave, boolean blursOff) {
        return powerSave ? "Blur turned off by the system: battery saver is on"
                : blursOff ? "Blur turned off by the system: blurs are off in Developer options"
                : "Blur turned off by the system: this phone does not support blur";
    }
}
