package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

/**
 * Issue 200, Specifica 2, 5, 6: a blur percentage becomes the radius given to Window.setBackgroundBlurRadius, linear with
 * 100 % = 150 px (the cap the AOSP "Window blurs" guide advises); which percentage applies in which state; Android 12
 * (API 31) or later only. Expected radii by hand: percent x 150 / 100, times the pop-up's progress.
 */
public class BlurTest {
    private static final int ANDROID_12 = 31, ANDROID_11 = 30;

    public static void testPercentToRadius() {
        eq(0, Blur.px(0), "0 % is no blur");
        eq(30, Blur.px(20), "20 % is a fifth of 150 px");
        eq(75, Blur.px(50), "50 %, the default strength, is half of 150 px");
        eq(150, Blur.px(100), "100 % is the 150 px cap");
        eq(150, Blur.px(250), "a value over 100 % counts as 100 %: never past the 150 px cap");
        eq(0, Blur.px(-10), "a negative value counts as 0 %");
        int last = 0;
        for (int percent = 0; percent <= 100; percent++) {
            int r = Blur.px(percent);
            yes(r >= last && r <= 150, percent + " % gives " + r + " px: never less than the step before, never past 150 px");
            last = r;
        }
    }

    public static void testRadiusPerState() {
        eq(30, Blur.home(ANDROID_12, 20), "Home: the wallpaper blur, blur_home 20 % = 30 px");
        eq(0, Blur.home(ANDROID_12, 0), "Home with blur_home 0 %: no blur");
        eq(90, Blur.list(ANDROID_12, 20, true, 60), "app list with blur_on: the strength, blur 60 % = 90 px, not the wallpaper's");
        eq(30, Blur.list(ANDROID_12, 20, false, 60), "app list with blur_on off: the Home's blur_home 20 % = 30 px stays");
        eq(0, Blur.popup(ANDROID_12, false, 60, 1f), "an open pop-up with blur_on off: no blur of its own");
        eq(0, Blur.home(ANDROID_11, 100), "Android 11: the Home is never blurred (no setBackgroundBlurRadius below API 31)");
        eq(0, Blur.list(ANDROID_11, 100, true, 100), "Android 11: the app list is never blurred");
        eq(0, Blur.popup(ANDROID_11, true, 100, 1f), "Android 11: a pop-up is never blurred");
    }

    public static void testPopupRadiusFollowsProgress() {
        eq(0, Blur.popup(ANDROID_12, true, 100, 0f), "blur 100 %, pop-up folded (p = 0): 0 px, like the veil");
        eq(75, Blur.popup(ANDROID_12, true, 100, 0.5f), "blur 100 %, halfway (p = 0.5): half the 150 px cap");
        eq(150, Blur.popup(ANDROID_12, true, 100, 1f), "blur 100 %, open (p = 1): the 150 px cap");
        eq(30, Blur.popup(ANDROID_12, true, 40, 0.5f), "blur 40 % (60 px) halfway: 30 px");
        eq(150, Blur.popup(ANDROID_12, true, 100, 1.2f), "an animation past its end never blurs past the full radius");
        eq(0, Blur.popup(ANDROID_12, true, 100, -0.1f), "an animation before its start never gives a negative radius");
        int last = 0;
        for (int i = 0; i <= 10; i++) {
            int r = Blur.popup(ANDROID_12, true, 100, i / 10f);
            yes(r >= last, "opening never lowers the radius: p = " + i / 10f + " gives " + r + " px after " + last);
            last = r;
        }
    }
}
