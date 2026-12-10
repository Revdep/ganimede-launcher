package org.ganimede.launcher.core;

import java.util.List;

/**
 * The geometry and timing of a pop-up or sheet that grows out of what was touched and shrinks back onto it.
 * Progress p runs from 0 (folded onto its origin) to 1 (open). Lengths are pixels along one axis.
 */
public final class Morph {
    public static final long OPEN_MS = 250, CLOSE_MS = 200, SNAP_MS = 160;
    /** A sheet shrinking to a held slider, and back, with the veil under it. */
    public static final long FADE_MS = 150;
    /**
     * The Home coming back from Settings fades in as long as Android's crossfade under it (issue 256): Back runs
     * wallpaper_intra_close_enter, the Home key and gesture wallpaper_intra_open_enter, both 280 ms.
     */
    public static final long SETTINGS_RETURN_MS = 280;
    /** The latest the Home's content waits, invisible, for its window to be on screen (issue 256). */
    public static final long REVEAL_LATEST_MS = 500;
    /** Never a dot (it would be gone before it is seen), never so big that the growth goes unnoticed. */
    public static final float MIN_SCALE = 0.1f, MAX_SCALE = 0.85f;
    /** A bottom sheet rises this much narrower, leaning towards what opened it. */
    public static final float SHEET_SCALE = 0.92f;
    /** How dark the home goes under a pop-up, a sheet or an app opening from its icon, once it is all there. */
    private static final int DIM = 0x99;

    /**
     * A card growing out of an origin: a folder pop-up (a view, scaled about its pivot) and an app opening from its icon
     * (a surface, scaled from its corner and moved by x and y). Pivots are measured from the card's start.
     */
    public record Pop(float start, float pivotX, float pivotY) {
        /** A card at left,top of w x h growing out of an origin w x h centred on x,y. */
        public static Pop of(float originX, float originY, float originW, float originH, float left, float top, float w, float h) {
            float s = startScale(originW, originH, w, h);
            return new Pop(s, pivot(left, w, originX, s), pivot(top, h, originY, s));
        }

        public float scale(float p) {
            return Morph.scale(start, p);
        }

        public float alpha(float p) {
            return Morph.alpha(p);
        }

        /** How far a card scaled from its corner moves across to sit where one scaled about the pivot does. */
        public float x(float p) {
            return pivotX * (1 - scale(p));
        }

        /** The same, down. */
        public float y(float p) {
            return pivotY * (1 - scale(p));
        }
    }

    /** The scale a card starts from: about the size of its origin. */
    public static float startScale(float originW, float originH, float cardW, float cardH) {
        if (cardW <= 0 || cardH <= 0) return MAX_SCALE;
        return clamp(Math.max(originW / cardW, originH / cardH), MIN_SCALE, MAX_SCALE);
    }

    /**
     * The pivot, measured from the card's start, that leaves the card scaled by s centred on the origin's middle o:
     * the folded card sits on the origin and grows out of it.
     */
    public static float pivot(float cardStart, float cardSize, float o, float s) {
        return (o - s * (cardStart + cardSize / 2)) / (1 - s) - cardStart;
    }

    public static float scale(float from, float p) {
        return from + (1 - from) * p;
    }

    /** Fully there by 30% of the way: it shows as it grows, and fades only as a close lands on its origin. */
    public static float alpha(float p) {
        return clamp(p / 0.3f, 0, 1);
    }

    /** The home's dim, veil of the way there (0 to 1), as an alpha. */
    public static int dim(float veil) {
        return Math.round(DIM * veil);
    }

    /** The most an opening waits for its first frame to be delivered: about six frames at 60 Hz, should the callback be dropped. */
    public static final long DELIVERY_MS = 100;

    /**
     * The fixed delay before an opening (lot-perf2, defects 2 and 3): none where a frame-commit callback tells when its first
     * frame reached the screen (Android 10, API 29, or later, on a hardware-drawn window), else the 48 ms of before issue 221.
     */
    public static long startDelay(int sdk, boolean hardware) {
        return sdk >= 29 && hardware ? 0 : 48;
    }

    /**
     * Whether an opening waiting for its first frame starts now (issue 221): once that frame was delivered, folded on its origin,
     * or DELIVERY_MS after it was drawn, should the delivery never be told; never before.
     */
    public static boolean startsOn(boolean frameDelivered, long waitedMs) {
        return frameDelivered || waitedMs >= DELIVERY_MS;
    }

    /**
     * Which open pop-up hosts the dim of the i-th (screens: the screen of each, in the order they opened): the lowest one of the
     * same screen, so every dim sits under every card of that screen, as on the home's window before issue 221.
     */
    public static int veilHost(List<?> screens, int i) {
        return screens.indexOf(screens.get(i));
    }

    /** Whether closing the i-th open pop-up moves the dims of others out of its window: it then goes only once they are shown elsewhere. */
    public static boolean handsOff(List<?> screens, int i) {
        if (veilHost(screens, i) != i) return false;
        for (int j = 0; j < screens.size(); j++) if (j != i && veilHost(screens, j) == i) return true;
        return false;
    }

    /** Why the Home is showing again (issue 219). The app cannot tell Recents, a notification, a shortcut and the Home key apart: all come back alike. */
    public enum ReturnSource { HOME_IN_HOME, LIST_TO_HOME, COLD_START, APP_FROM_GANIMEDE, HOME_KEY_FROM_APP }

    /**
     * Whether the Home's content starts invisible as it shows (issue 256): only back from Ganimede's Settings, which close
     * see-through over the wallpaper while Android can show the Home's window whole under them before its crossfade, and
     * only with that crossfade to wait for (animations on). From any other app it is drawn whole at once, as before.
     */
    public static boolean homeStartsHidden(boolean settingsOnScreen, boolean animationsOn) {
        return settingsOnScreen && animationsOn;
    }

    /**
     * The source a new MainActivity starts with: a cold start only while the app list is not read (a new process); with it
     * ready the activity was only recreated (language, font or display size, "Don't keep activities") and the source is
     * told at onResume, as for any return (null).
     */
    public static ReturnSource atCreate(boolean appsReady) {
        return appsReady ? null : ReturnSource.COLD_START;
    }

    /**
     * Whether the favourites' rows rise into place: only on the Home itself. Back from any app they are already there, and at a
     * cold start Android's snapshot already shows them (issue 265): a rise would make them vanish and come back.
     */
    public static boolean rowsEnter(ReturnSource from) {
        return from == ReturnSource.HOME_IN_HOME || from == ReturnSource.LIST_TO_HOME;
    }

    /**
     * Whether a pop-up open when Home is pressed closes with its animation (issue 257). The Home's own: only on the Home itself;
     * left open behind an app they go at once, before the Home shows (Launcher3's closeOpenViews(isStarted())), as at screen-off
     * (null). Another screen's (Settings' sheets): animated, as that screen goes.
     */
    public static boolean popupsCloseAnimated(ReturnSource from, boolean ofTheHome) {
        return from == ReturnSource.HOME_IN_HOME || !ofTheHome;
    }

    /** The most a new process's first frame waits for the Home's reads (issue 265): Android's snapshot shows meanwhile, and takes no touch. */
    public static final long READ_HOLD_MS = 1000;

    /** Whether a new process's Home draws its first frame now: once its reads are in, or READ_HOLD_MS after it was made. */
    public static boolean firstFrame(boolean read, long heldMs) {
        return read || heldMs >= READ_HOLD_MS;
    }

    /** How long icon i waits to come in: one after the other, the later ones together. */
    public static long stagger(int i) {
        return Math.min(i, 10) * 18L;
    }

    /** How long the rest of a trip takes: a close that interrupts an opening goes back from where it is. */
    public static long ms(long full, float from, float to) {
        return Math.round(full * Math.min(1, Math.abs(to - from)));
    }

    /** How open a sheet still is when pulled down dy px of its height. */
    public static float pulled(float dy, float height) {
        return height <= 0 ? 0 : clamp(1 - dy / height, 0, 1);
    }

    /** How far below its place a sheet p of the way open sits: the inverse of pulled. */
    public static float drop(float p, float height) {
        return (1 - p) * height;
    }

    /** A point o seen from a card spanning start..start+size, kept on the card. */
    public static float inside(float o, float start, float size) {
        return clamp(o - start, 0, size);
    }

    /** A dialog card's width in a room roomPx wide: 24 dp clear of each side, at most 420 dp. */
    public static int dialogWidth(int roomPx, float density) {
        return Math.min(roomPx - Math.round(48 * density), Math.round(420 * density));
    }

    /** A point o on a screen was px long, at the same share of it once it is now px long (a rotation). */
    public static float resized(float o, float was, float now) {
        return was <= 0 ? o : o * now / was;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private Morph() {}
}
