package org.ganimede.launcher;

import org.ganimede.launcher.core.Blur;

import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import java.util.function.Consumer;

/** The one place that blurs behind a window (Android 12+), and asks the system whether it draws window blurs now. */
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

    /** Whether the system draws window blurs now (issue 203): never before Android 12, nor under battery saver, nor where off or unsupported. */
    static boolean enabled(Window w) {
        return Build.VERSION.SDK_INT >= Blur.API && w.getWindowManager().isCrossWindowBlurEnabled();
    }

    /** Why it does not (Blur.reason), from what Android tells: battery saver, the Developer options' switch. */
    static String reason(Context c) {
        boolean blursOff;
        try { // "Allow window-level blurs" in Developer options; a system that hides the key counts as not off
            blursOff = Settings.Global.getInt(c.getContentResolver(), "disable_window_blurs", 0) == 1;
        } catch (SecurityException e) {
            blursOff = false;
        }
        return Blur.reason(c.getSystemService(PowerManager.class).isPowerSaveMode(), blursOff);
    }

    /**
     * The AOSP "Window blurs" way for {@link #behind}: while {@code w} is on screen, each time the system turns window blurs
     * off or on its attributes go to the window manager again, the saved radius with them (it stays set while blurs are off:
     * the system just draws none), and {@code changed}, if any, runs. The listener goes with the window. {@link #background}
     * needs none: the window's DecorView follows the system's switch by itself (its own cross-window blur listener).
     */
    static void follow(Window w, Runnable changed) {
        if (w == null || Build.VERSION.SDK_INT < Blur.API) return;
        WindowManager wm = w.getWindowManager();
        boolean[] was = new boolean[1];
        Consumer<Boolean> listener = on -> {
            if (on == was[0]) return; // the call that comes with adding the listener: nothing changed
            was[0] = on;
            w.setAttributes(w.getAttributes());
            if (changed != null) changed.run();
        };
        w.getDecorView().addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {
                was[0] = wm.isCrossWindowBlurEnabled();
                wm.addCrossWindowBlurEnabledListener(listener);
            }

            @Override public void onViewDetachedFromWindow(View v) {
                wm.removeCrossWindowBlurEnabledListener(listener);
            }
        });
    }
}
