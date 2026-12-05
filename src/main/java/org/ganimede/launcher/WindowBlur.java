package org.ganimede.launcher;

import android.os.Build;
import android.view.Window;

import java.util.Map;
import java.util.WeakHashMap;

/** The one caller of Window.setBackgroundBlurRadius (Android 12+), keeping what it set: Window has no getter of it. */
final class WindowBlur {
    private static final Map<Window, Integer> SET = new WeakHashMap<>();

    private WindowBlur() {}

    static void set(Window w, int px) {
        if (w == null || Build.VERSION.SDK_INT < 31) return; // no such method before Android 12
        w.setBackgroundBlurRadius(px);
        SET.put(w, px);
    }

    /** The radius last set on {@code w} (BlurSettingsFlow reads it). */
    static int radius(Window w) {
        return SET.getOrDefault(w, 0);
    }
}
