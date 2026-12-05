package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

/**
 * Issue 200, Specifica 2, 5, 6: a blur percentage becomes a radius, linear with 100 % = 150 px (the cap the AOSP "Window
 * blurs" guide advises): the blur behind the Home's, app list's and Settings' windows (FLAG_BLUR_BEHIND with
 * setBlurBehindRadius), and the pop-ups' own background blur (Window.setBackgroundBlurRadius); which percentage applies in
 * which state; Android 12 (API 31) or later only. Expected radii by hand: percent x 150 / 100, times the pop-up's progress.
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
        eq(0, Blur.home(ANDROID_11, 100), "Android 11: the Home is never blurred (no blur behind below API 31)");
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

    // Specifica 9, 10: while the finger holds a blur slider of Customize's "More for Whole screen" sheet (a Motion pop-up at
    // progress p), the sheet scales its veil and blur by Blur.veil(held, p, hold). hold is how far the veil's fade under the
    // held sheet has gone (0: the sheet as a pop-up, 1: faded all the way; about 150 ms out on the press, back on the lift, the key
    // still held until the fade back ends): p x (1 - hold) for the wallpaper's slider, p for any other or none.

    public static void testHoldingTheWallpaperSliderTakesTheSheetsVeilAndBlurAway() {
        eq(0f, Blur.veil("blur_home", 1f, 1f), "holding blur_home, faded out: the open sheet adds no veil, the preview shows the Home's own");
        eq(0f, Blur.veil("blur_home", 0.5f, 1f), "holding blur_home halfway through the opening, faded out: still no veil");
        eq(0, Blur.popup(ANDROID_12, true, 100, Blur.veil("blur_home", 1f, 1f)),
                "holding blur_home with blur_on at 100 %, faded out: the sheet adds no blur, 0 px, not the 150 px of a pop-up");
    }

    public static void testHoldingTheStrengthSliderKeepsThePopupsVeilAndBlur() {
        eq(1f, Blur.veil("blur", 1f, 1f), "holding blur, faded out: the open sheet keeps a pop-up's full veil");
        eq(0.5f, Blur.veil("blur", 0.5f, 1f), "holding blur halfway through the opening: the veil follows the opening, half");
        eq(1f, Blur.veil("blur", 1f, 0.5f), "holding blur halfway through the fade: the veil does not fade, it stays full");
        eq(90, Blur.popup(ANDROID_12, true, 60, Blur.veil("blur", 1f, 1f)),
                "holding blur at 60 %: the preview is blurred as behind a pop-up, 60 % of 150 px = 90 px");
    }

    public static void testLiftingTheFingerBringsTheSheetBack() {
        eq(0f, Blur.veil(null, 0f, 0f), "no slider held, folded: no veil, as a pop-up");
        eq(0.5f, Blur.veil(null, 0.5f, 0f), "no slider held, halfway: half the veil, as a pop-up");
        eq(1f, Blur.veil(null, 1f, 0f), "finger lifted from blur_home and faded back, open: the sheet's full veil is back");
        eq(1f, Blur.veil("blur_home", 1f, 0f), "blur_home's fade back at its end (hold 0): the sheet's full veil, as before the press");
        eq(1f, Blur.veil(IconLook.SIZE_KEY, 1f, 1f), "holding a slider that is not a blur one (icon size): the sheet stays a pop-up");
        eq(75, Blur.popup(ANDROID_12, true, 50, Blur.veil(null, 1f, 0f)), "finger lifted, blur 50 %: the sheet's 75 px are back");
    }

    public static void testTheWallpaperSlidersVeilFadesWithTheHold() {
        eq(1f, Blur.veil("blur_home", 1f, 0f), "blur_home just pressed (hold 0): the fade starts from the sheet's full veil");
        eq(0.5f, Blur.veil("blur_home", 1f, 0.5f), "blur_home halfway through the fade out: half the veil");
        eq(0.75f, Blur.veil("blur_home", 1f, 0.25f), "a quarter of the fade back left (hold 0.25): three quarters of the veil");
        eq(0.25f, Blur.veil("blur_home", 0.5f, 0.5f), "sheet half open, halfway through the fade: half of half the veil");
        eq(0f, Blur.veil("blur_home", 1f, 1.3f), "a fade past its end never gives a negative veil");
        eq(1f, Blur.veil("blur_home", 1f, -0.2f), "a fade before its start never gives more than the sheet's veil");
        eq(75, Blur.popup(ANDROID_12, true, 100, Blur.veil("blur_home", 1f, 0.5f)),
                "blur 100 % halfway through blur_home's fade: the sheet's blur fades with its veil, half of 150 px");
        float last = 1f;
        for (int i = 0; i <= 10; i++) {
            float v = Blur.veil("blur_home", 1f, i / 10f);
            yes(v <= last, "fading out never brings the veil back: hold " + i / 10f + " gives " + v + " after " + last);
            last = v;
        }
    }

    // Issue 203, Specifica 1, 3: when the system draws no window blurs (WindowManager.isCrossWindowBlurEnabled() false), the
    // blur controls stay, greyed, over a line that says why: battery saver (PowerManager.isPowerSaveMode), blurs turned off in
    // Developer options (Settings.Global disable_window_blurs = 1), else a phone without blur. Battery saver is named first.
    public static void testTheLineSaysWhyTheSystemDrawsNoBlur() {
        eq("Blur turned off by the system: battery saver is on", Blur.reason(true, false),
                "battery saver on, blurs allowed in Developer options: the line names battery saver");
        eq("Blur turned off by the system: blurs are off in Developer options", Blur.reason(false, true),
                "battery saver off, disable_window_blurs = 1: the line names Developer options");
        eq("Blur turned off by the system: this phone does not support blur", Blur.reason(false, false),
                "neither battery saver nor Developer options: the phone itself draws no blur");
        eq("Blur turned off by the system: battery saver is on", Blur.reason(true, true),
                "battery saver on and blurs off in Developer options: battery saver, the one the person can undo from the quick settings");
    }

    // Issue 221, Specifica 1 and 2, Atteso 1: the pop-up's blur strength is read once (show(), and again on refreshAll() when a
    // setting changes), so a frame only multiplies that radius by the progress. Expected radii by hand: blur % x 150 / 100,
    // times the progress clamped to 0..1, rounded with Math.round. Test configuration of rule 25: "Sfocatura" on at 50.

    public static void testPopupRadiusFromTheStrengthReadOnce() {
        eq(75, Blur.popupMax(ANDROID_12, true, 50), "blur_on, blur 50 %, Android 12: the radius read once is 50 x 150 / 100 = 75 px");
        eq(0, Blur.popupAt(75, 0f), "75 px read once, pop-up folded (p = 0): no blur");
        eq(19, Blur.popupAt(75, 0.25f), "75 px read once, a quarter open: 18.75 px rounded to 19");
        eq(38, Blur.popupAt(75, 0.5f), "75 px read once, halfway: 37.5 px rounded up to 38, as Math.round");
        eq(75, Blur.popupAt(75, 1f), "75 px read once, open (p = 1): all 75 px");
        eq(75, Blur.popupAt(75, 1.2f), "an animation past its end never blurs past the radius read once");
        eq(0, Blur.popupAt(75, -1f), "an animation before its start never gives a negative radius");
        eq(0, Blur.popupMax(ANDROID_12, false, 50), "blur_on off: the radius read once is 0 px");
        for (int i = 0; i <= 10; i++)
            eq(0, Blur.popupAt(Blur.popupMax(ANDROID_12, false, 50), i / 10f), "blur_on off: no blur at p = " + i / 10f);
        eq(0, Blur.popupMax(ANDROID_11, true, 50), "Android 11 (before 12): a pop-up is never blurred, 0 px");
        eq(150, Blur.popupMax(ANDROID_12, true, 100), "blur 100 %: the 150 px cap");
        eq(75, Blur.popupAt(150, 0.5f), "150 px read once, halfway: 75 px");
    }

    public static void testSplitRadiusEqualsTodaysPerFrameRadius() {
        float[] progress = {0f, 0.1f, 0.25f, 0.5f, 0.75f, 1f};
        for (int sdk : new int[] {ANDROID_11, ANDROID_12, 35})
            for (boolean on : new boolean[] {false, true})
                for (int strength : new int[] {0, 1, 50, 99, 100})
                    for (float p : progress)
                        eq(Blur.popup(sdk, on, strength, p), Blur.popupAt(Blur.popupMax(sdk, on, strength), p),
                                "sdk " + sdk + ", blur_on " + on + ", blur " + strength + " %, p = " + p
                                        + ": the radius read once times the progress is the same radius as reading the strength every frame");
    }

    public static void testSameRadiusIsNotSetTwice() {
        eq(false, Blur.changed(75, 75), "75 px applied, the next frame gives 75 px again: no call to the system");
        eq(true, Blur.changed(74, 75), "74 px applied, the next frame gives 75 px: the window gets the new radius");
        eq(true, Blur.changed(-1, 0), "first frame (-1: no radius applied yet), 0 px: applied once");
        eq(false, Blur.changed(0, 0), "blur off, 0 px applied and 0 px again: no call to the system every frame");
    }
}
