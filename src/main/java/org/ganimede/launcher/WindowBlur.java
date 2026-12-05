package org.ganimede.launcher;

import android.os.Build;
import android.view.Window;
import android.view.WindowManager;

import java.util.Map;
import java.util.WeakHashMap;

/** The one place that blurs behind a window (Android 12+), keeping the radius it set: Window has no getter of it. */
final class WindowBlur {
    private static final Map<Window, Integer> SET = new WeakHashMap<>();

    private WindowBlur() {}

    /** Within the window's bounds, through its own background: a translucent window only (Motion's pop-ups). */
    static void background(Window w, int px) {
        if (w == null || Build.VERSION.SDK_INT < 31) return; // no such method before Android 12
        w.setBackgroundBlurRadius(px);
        SET.put(w, px);
    }

    /** The whole screen behind the window, by the window manager: an opaque-themed window too (Home, Settings). */
    static void behind(Window w, int px) {
        if (w == null || Build.VERSION.SDK_INT < 31) return;
        WindowManager.LayoutParams lp = w.getAttributes();
        int flags = px > 0 ? lp.flags | WindowManager.LayoutParams.FLAG_BLUR_BEHIND : lp.flags & ~WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
        if (flags != lp.flags || lp.getBlurBehindRadius() != px) { // each setAttributes is a relayout
            lp.flags = flags;
            lp.setBlurBehindRadius(px);
            w.setAttributes(lp);
        }
        SET.put(w, px);
    }

    /** The radius last set on {@code w} (BlurSettingsFlow reads it). */
    static int radius(Window w) {
        return SET.getOrDefault(w, 0);
    }
}
