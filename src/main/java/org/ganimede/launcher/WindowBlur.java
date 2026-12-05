package org.ganimede.launcher;

import org.ganimede.launcher.core.Blur;

import android.os.Build;
import android.view.Window;
import android.view.WindowManager;

/** The one place that blurs behind a window (Android 12+). */
final class WindowBlur {
    private WindowBlur() {}

    /** Within the window's bounds, through its own background: a translucent window only (Motion's pop-ups). */
    static void background(Window w, int px) {
        if (w == null || Build.VERSION.SDK_INT < Blur.API) return; // no such method before Android 12
        w.setBackgroundBlurRadius(px);
    }

    /** The whole screen behind the window, by the window manager: an opaque-themed window too (Home, Settings). */
    static void behind(Window w, int px) {
        if (w == null || Build.VERSION.SDK_INT < Blur.API) return;
        WindowManager.LayoutParams lp = w.getAttributes();
        int flags = px > 0 ? lp.flags | WindowManager.LayoutParams.FLAG_BLUR_BEHIND : lp.flags & ~WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
        if (flags != lp.flags || lp.getBlurBehindRadius() != px) { // each setAttributes is a relayout
            lp.flags = flags;
            lp.setBlurBehindRadius(px);
            w.setAttributes(lp);
        }
    }
}
