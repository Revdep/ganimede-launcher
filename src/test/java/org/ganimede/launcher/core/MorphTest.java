package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.near;
import static org.ganimede.launcher.Expect.yes;

import java.util.List;

public class MorphTest {
    public static void testStartScaleFitsTheOrigin() {
        eq(0.25f, Morph.startScale(150, 150, 600, 900), "an icon a quarter of the card's width");
        eq(0.1f, Morph.startScale(0, 0, 600, 900), "a bare touch point: never a dot");
        eq(0.85f, Morph.startScale(600, 900, 600, 900), "as big as the card: it still grows a little");
        eq(0.85f, Morph.startScale(10, 10, 0, 0), "a card not laid out yet");
    }

    /** Issue 199: a folder card 864 x 480 px (80 % of a 1080 px screen) opened from a full-width row 1080 x 147 px. */
    public static void testAFullWidthRowBarelyFoldsTheCard() {
        eq(0.85f, Morph.startScale(1080, 147, 864, 480), "a row wider than the card: 1080/864 = 1.25, held at MAX_SCALE");
    }

    /** Issue 199: the same card opened from the folder's 32 dp icon (84 x 84 px at 2.625): it starts about the icon's size. */
    public static void testAFolderIconFoldsTheCardToAboutItsSize() {
        near(0.175f, Morph.startScale(84, 84, 864, 480), "the icon's height on the card's: 84/480 (its width gives 84/864, smaller)");
    }

    public static void testPivotCentresTheFoldedCardOnTheOrigin() {
        float start = 100, size = 600, s = 0.25f;
        for (float o : new float[]{50, 400, 1000}) {
            float pivot = start + Morph.pivot(start, size, o, s);
            float centre = pivot + s * (start + size / 2 - pivot); // where the card's middle lands, scaled by s
            near(o, centre, "folded card centred on " + o);
        }
        near(300, Morph.pivot(100, 600, 400, 0.25f), "an origin at the card's middle pivots at the middle");
    }

    public static void testScaleAndOpacityFollowProgress() {
        eq(0.25f, Morph.scale(0.25f, 0), "folded");
        eq(1f, Morph.scale(0.25f, 1), "open");
        near(0.625f, Morph.scale(0.25f, 0.5f), "halfway");
        eq(0f, Morph.alpha(0), "invisible when folded");
        near(0.5f, Morph.alpha(0.15f), "half there at 15% of the way");
        eq(1f, Morph.alpha(0.3f), "fully there from 30% on");
        eq(1f, Morph.alpha(1.3f), "never more than opaque");
    }

    public static void testAnInterruptedTripRunsBackFromWhereItIs() {
        eq(200L, Morph.ms(200, 1, 0), "a whole close");
        eq(60L, Morph.ms(200, 0.3f, 0), "closing an opening caught at 30%");
        eq(175L, Morph.ms(250, 0.3f, 1), "the rest of an opening");
        eq(0L, Morph.ms(250, 1, 1), "nothing left");
    }

    public static void testAPulledSheetFollowsTheFinger() {
        eq(1f, Morph.pulled(0, 800), "not pulled");
        eq(0.75f, Morph.pulled(200, 800), "a quarter down");
        eq(0f, Morph.pulled(900, 800), "past its height");
        eq(1f, Morph.pulled(-50, 800), "pushed up: stays put");
        for (float dy : new float[]{0, 120, 480, 800})
            near(dy, Morph.drop(Morph.pulled(dy, 800), 800), "sits exactly under the finger at " + dy);
    }

    public static void testASheetLeansTowardsWhatOpenedIt() {
        eq(200f, Morph.inside(260, 60, 1000), "an icon at 260 on a sheet from 60");
        eq(0f, Morph.inside(10, 60, 1000), "left of the sheet: its edge");
        eq(1000f, Morph.inside(2000, 60, 1000), "right of the sheet: its edge");
    }

    public static void testEveryProgressFunctionIsMonotonicAndClamped() {
        float scale = -1, alpha = -1, drop = 1e9f;
        for (int i = 0; i <= 20; i++) {
            float p = i / 20f;
            float sc = Morph.scale(0.25f, p), a = Morph.alpha(p), d = Morph.drop(p, 800);
            yes(sc >= scale, "scale never shrinks while opening, at " + p);
            yes(a >= alpha, "alpha never fades while opening, at " + p);
            yes(d <= drop, "a sheet never sinks while opening, at " + p);
            yes(sc >= 0.25f && sc <= 1 && a >= 0 && a <= 1 && d >= 0 && d <= 800, "inside its range at " + p);
            scale = sc; alpha = a; drop = d;
        }
        eq(0f, Morph.alpha(-0.5f), "alpha below 0 is invisible");
        eq(1f, Morph.alpha(5f), "alpha above 1 is opaque");
        eq(1f, Morph.pulled(-100, 800), "pulled up: fully open");
        eq(0f, Morph.pulled(5000, 800), "pulled far past the height: closed");
        float prev = 2;
        for (int dy = -100; dy <= 1000; dy += 50) {
            float v = Morph.pulled(dy, 800);
            yes(v <= prev && v >= 0 && v <= 1, "pulled only closes as the finger goes down, at " + dy);
            prev = v;
        }
    }

    public static void testStaggerGrowsThenStopsAtTenItems() {
        eq(0L, Morph.stagger(0), "the first icon starts at once");
        eq(18L, Morph.stagger(1), "then 18 ms apart");
        eq(180L, Morph.stagger(10), "the tenth is 180 ms in");
        eq(180L, Morph.stagger(40), "later icons do not wait longer");
    }
    /**
     * Issue 210: the folder card 864 x 480 px at 108,700 opened from its 84 px icon at 400,1500 (issue 199). Pop is the very
     * start and pivots Motion.measure and IconOpen worked out themselves before it.
     */
    public static void testPopIsTheGeometryMotionAndIconOpenComputed() {
        Morph.Pop pop = Morph.Pop.of(442, 1542, 84, 84, 108, 700, 864, 480);
        float s = Morph.startScale(84, 84, 864, 480);
        eq(s, pop.start(), "the start scale of the folder card");
        eq(Morph.pivot(108, 864, 442, s), pop.pivotX(), "its pivot across");
        eq(Morph.pivot(700, 480, 1542, s), pop.pivotY(), "its pivot down");
        for (int i = 0; i <= 10; i++) {
            float p = i / 10f, sp = Morph.scale(s, p);
            eq(sp, pop.scale(p), "the same scale at " + p);
            eq(Morph.alpha(p), pop.alpha(p), "the same opacity at " + p);
            eq(pop.pivotX() * (1 - sp), pop.x(p), "IconOpen's surface shift across at " + p);
            eq(pop.pivotY() * (1 - sp), pop.y(p), "IconOpen's surface shift down at " + p);
        }
    }

    /** Issue 210: a surface scaled from its corner and moved by x(p), y(p) lands where a view scaled about the pivot does. */
    public static void testASurfaceScaledFromItsCornerFoldsOntoTheOrigin() {
        Morph.Pop pop = Morph.Pop.of(442, 1542, 84, 84, 0, 0, 1080, 2400);
        for (int i = 0; i <= 10; i++) {
            float p = i / 10f, s = pop.scale(p);
            near(pop.pivotX(), pop.x(p) + s * pop.pivotX(), "the pivot stays put across at " + p);
            near(pop.pivotY(), pop.y(p) + s * pop.pivotY(), "the pivot stays put down at " + p);
        }
        float s = pop.start();
        near(442, pop.x(0) + s * 1080 / 2, "folded, the app's middle sits on the icon's across");
        near(1542, pop.y(0) + s * 2400 / 2, "folded, the app's middle sits on the icon's down");
        near(0, pop.x(1), "open, the app is in place across");
        near(0, pop.y(1), "open, the app is in place down");
    }

    /** Issue 210: one dim for every pop-up, sheet and app opening, 0x99 when it is all there. */
    public static void testTheDimFollowsItsVeil() {
        eq(0, Morph.dim(0), "none when folded");
        eq(0x99, Morph.dim(1), "0x99 when open");
        eq(77, Morph.dim(0.5f), "half way: 76.5 rounded");
    }

    /** Issue 108: a dialog card takes the room it is laid out in now, so a rotation gives it the width of one opened there. */
    public static void testADialogCardTakesTheRoomItIsLaidOutIn() {
        eq(954, Morph.dialogWidth(1080, 2.625f), "portrait 1080 px at 2.625: the room less 24 dp each side (63 px)");
        eq(1103, Morph.dialogWidth(2400, 2.625f), "landscape 2400 px: held at 420 dp");
        yes(Morph.dialogWidth(2400, 2.625f) != Morph.dialogWidth(1080, 2.625f), "the same card in a rotated room changes width");
    }

    /** Issue 108: an origin no view backs any more, kept at its share of the screen when the screen turns. */
    public static void testARememberedOriginFollowsTheScreenAcrossARotation() {
        near(1800, Morph.resized(810, 1080, 2400), "three quarters across a 1080 px portrait: three quarters of a 2400 px landscape");
        near(810, Morph.resized(1800, 2400, 1080), "and back");
        near(500, Morph.resized(500, 1080, 1080), "an unchanged screen keeps it");
        near(500, Morph.resized(500, 0, 2400), "a screen not measured yet keeps it");
    }

    /**
     * Issue 221, Atteso 3 and the user's answer of 2026-12-05: an opening starts on the first frame the new window really
     * delivered to the screen, not after a fixed 48 ms; duration, curve and path unchanged. Defects 2 and 3 of lot-perf2: only
     * where a frame-commit callback can tell (Android 10, API 29, or later, and a hardware-drawn window: the callback never
     * comes for a software-drawn one) the opening waits for that frame; elsewhere it keeps the 48 ms of before 221, so it never
     * shows already grown.
     */
    public static void testBelowAndroid10TheOpeningKeepsItsFixedDelay() {
        eq(48L, Morph.startDelay(28, true), "Android 9 (API 28): no frame-commit callback, the opening waits the 48 ms of before");
        eq(48L, Morph.startDelay(26, true), "Android 8 (API 26, the oldest supported): the 48 ms too");
        eq(0L, Morph.startDelay(29, true), "Android 10 (API 29), hardware-drawn: no fixed delay, it waits for the delivered frame");
        eq(0L, Morph.startDelay(35, true), "Android 15, hardware-drawn: no fixed delay, it waits for the delivered frame");
    }

    public static void testASoftwareDrawnWindowKeepsTheFixedDelay() {
        eq(48L, Morph.startDelay(29, false), "Android 10, window drawn in software: no frame-commit callback comes, the 48 ms");
        eq(48L, Morph.startDelay(35, false), "Android 15, window drawn in software: the 48 ms");
    }

    /**
     * Defect 3: the frame-commit callback can be dropped (a first drawing on a surface not valid yet): an opening waiting for it
     * starts anyway once 100 ms went by since its first frame was drawn (about six frames at 60 Hz), never left folded and
     * invisible. Defect 6: before either, it never starts.
     */
    public static void testAnOpeningWaitsForItsFrameOrTheLimit() {
        eq(false, Morph.startsOn(false, 0), "first frame drawn, not delivered yet: the opening does not start at once, folded on its origin");
        eq(false, Morph.startsOn(false, 16), "one frame later (16 ms), still not delivered: it keeps waiting");
        eq(false, Morph.startsOn(false, 99), "99 ms, still not delivered: it keeps waiting");
        eq(true, Morph.startsOn(false, 100), "100 ms and no frame delivered (the callback was dropped): it starts anyway");
        eq(true, Morph.startsOn(false, 500), "long past the limit, no frame delivered: it starts");
        eq(true, Morph.startsOn(true, 0), "the first frame delivered at once: the opening starts now, no fixed delay after it");
        eq(true, Morph.startsOn(true, 40), "the first frame delivered after 40 ms: the opening starts now");
    }

    /**
     * Defects 1 and 4: stacked pop-ups of one screen (a folder, then the menu of one of its apps) hang every dim in the window
     * of the lowest one, under every card, as on the home's window before 221; a pop-up of another screen (Settings) keeps its
     * own. screens: the screen of each open pop-up, in the order they opened; the answer is the index of the host.
     */
    public static void testStackedPopUpsHangTheirDimsInTheLowestOnesWindow() {
        eq(0, Morph.veilHost(List.of("home"), 0), "one pop-up: its dim in its own window");
        List<String> folderThenMenu = List.of("home", "home");
        eq(0, Morph.veilHost(folderThenMenu, 0), "folder then menu: the folder's dim in the folder's window");
        eq(0, Morph.veilHost(folderThenMenu, 1), "folder then menu: the menu's dim in the folder's window too, under the folder's card");
        eq(0, Morph.veilHost(List.of("home"), 0), "the folder closed: the menu, now alone, hangs its dim in its own window");
        List<String> three = List.of("home", "home", "home");
        eq(0, Morph.veilHost(three, 2), "three stacked: the top one's dim in the lowest one's window");
        List<String> settingsFirst = List.of("settings", "home", "home");
        eq(0, Morph.veilHost(settingsFirst, 0), "a Settings pop-up: its dim in its own window");
        eq(1, Morph.veilHost(settingsFirst, 1), "a Settings pop-up under: the Home's lowest pop-up hosts the Home's dims, not the Settings one");
        eq(1, Morph.veilHost(settingsFirst, 2), "the Home's second pop-up: in the Home's lowest pop-up's window");
        List<String> settingsBetween = List.of("home", "settings", "home");
        eq(0, Morph.veilHost(settingsBetween, 2), "a Settings pop-up opened between two of the Home: the Home's lowest still hosts");
        eq(1, Morph.veilHost(settingsBetween, 1), "the Settings pop-up between them: its own window");
    }

    /**
     * Defect 1: a pop-up whose window holds the dims of other open pop-ups (folder closing under the menu: Folders' dismiss, then
     * menu) hands them to the next window; its own window goes only once the receiving window delivered a frame with them,
     * else for a frame the dim is doubled or missing. A pop-up holding no other dim goes at once, as before.
     */
    public static void testClosingTheLowestPopUpHandsTheDimsOver() {
        eq(false, Morph.handsOff(List.of("home"), 0), "the only pop-up closes: no other dim in its window, it goes at once");
        List<String> folderThenMenu = List.of("home", "home");
        eq(true, Morph.handsOff(folderThenMenu, 0), "the folder closes under the menu: the menu's dim moves out of its window, it waits for the hand-over");
        eq(false, Morph.handsOff(folderThenMenu, 1), "the menu closes over the folder: its dim was in the folder's window, nothing moves");
        List<String> three = List.of("home", "home", "home");
        eq(false, Morph.handsOff(three, 1), "three stacked, the middle one closes: its dim was in the lowest window, nothing moves");
        eq(true, Morph.handsOff(three, 0), "three stacked, the lowest closes: the two other dims move, it waits");
        List<String> otherScreen = List.of("settings", "home");
        eq(false, Morph.handsOff(otherScreen, 0), "a Settings pop-up closes over a Home one: the Home's dim was never in its window");
        eq(false, Morph.handsOff(otherScreen, 1), "the Home's only pop-up closes beside a Settings one: no dim of its screen to hand over");
    }

    // Issue 219, spec 1 and 8. API asked of the dev: Morph.rowsEnter(Morph.ReturnSource), whether the favourites' rows rise
    // into place (Anim.enter with Morph.stagger, unchanged) as the Home shows.
    public static void testRowsStayStillOnReturnFromAnyApp() {
        eq(false, Morph.rowsEnter(Morph.ReturnSource.APP_FROM_GANIMEDE), "spec 1: back from an app opened from Ganimede, the rows are already in place");
        eq(false, Morph.rowsEnter(Morph.ReturnSource.HOME_KEY_FROM_APP),
                "spec 1: back from any other app (Recents, a notification, a shortcut, the Home key: the app sees them alike)");
    }

    /**
     * Lot-perf1, defect 12 (rule 6): only the sources the app can tell apart. Recents, a notification and a shortcut all
     * come back as an onResume without Launcher.launch: HOME_KEY_FROM_APP covers them, and no value stays that nothing produces.
     */
    public static void testOnlyTheReturnSourcesTheAppTellsApart() {
        eq(java.util.List.of("HOME_IN_HOME", "LIST_TO_HOME", "COLD_START", "APP_FROM_GANIMEDE", "HOME_KEY_FROM_APP"),
                java.util.Arrays.stream(Morph.ReturnSource.values()).map(Enum::name).toList(), "Morph.ReturnSource's values");
    }

    /**
     * Issue 219, spec 9: back on the Home from Ganimede's own screens (Settings, the widget picker, the PIN) the rows stay
     * still: MainActivity.onResume sees no Launcher.launch there, the same HOME_KEY_FROM_APP as back from an app.
     */
    public static void testRowsStayStillBackFromGanimedesOwnScreens() {
        eq(false, Morph.rowsEnter(Morph.ReturnSource.HOME_KEY_FROM_APP), "spec 9: back from Settings, the widget picker or the PIN");
    }

    /**
     * Lot-perf1, defect 4 (spec 1, 8 and 9): a new MainActivity is a cold start only while the app list is not read yet (a
     * new process). With the list ready the process lived on and the activity was only recreated (language, font or display
     * size changed in Settings, "Don't keep activities"): the source is told at onResume, as for any return (null).
     */
    public static void testColdStartOnlyWhenTheAppListIsNotReady() {
        eq(Morph.ReturnSource.COLD_START, Morph.atCreate(false), "a new process, nothing read: a cold start (its rows stay still, issue 265)");
        eq(null, Morph.atCreate(true), "recreated with the process's list ready: no rise, told at onResume (spec 1 and 9)");
    }

    /**
     * Lot-perf1 (rule 27, from LockResetFlow.screenOffInBackgroundDoesNotSuppressNextEntrance, spec 1): the screen going off
     * resets the Home with no source (MainActivity's screenOff receiver → resetHome(null)), behind an app or on the Home,
     * and that reset never rises the rows; it leaves nothing pending, so the return from the app after the wake is the
     * HOME_KEY_FROM_APP of testRowsStayStillOnReturnFromAnyApp: the rows stay still.
     */
    public static void testAScreenOffResetNeverRisesTheRows() {
        eq(false, Morph.rowsEnter(null), "the screen-off reset (no source): nothing moves, behind an app or on the Home");
    }

    public static void testRowsEnterOnlyWhenHomePressedInHome() {
        eq(true, Morph.rowsEnter(Morph.ReturnSource.HOME_IN_HOME), "spec 1: Home pressed while already on the Home, the rise stays");
        eq(true, Morph.rowsEnter(Morph.ReturnSource.LIST_TO_HOME), "spec 1: closing the A-Z list back to the Home, the rise stays");
    }

    /**
     * Issue 257 (API asked of the dev: Morph.popupsCloseAnimated(Morph.ReturnSource, boolean ofTheHome), Motion.dismissAll's
     * choice between Motion.dismiss and dismissNow for each open pop-up; here the Home's own). A pop-up left open behind an app (the agenda after a tap on an event, the widget panel, a
     * folder's widget) is a window of the Home: animated, it is still there when the Home comes back and Android's return shows
     * it for 4-7 frames. It closes at once unless the Home key is pressed on the Home itself, as Launcher3's
     * closeOpenViews(isStarted()).
     */
    public static void testPopupsLeftBehindAnAppCloseAtOnce() {
        eq(true, Morph.popupsCloseAnimated(Morph.ReturnSource.HOME_IN_HOME, true), "Home pressed on the Home: the open pop-ups close animated, as today");
        eq(false, Morph.popupsCloseAnimated(Morph.ReturnSource.HOME_KEY_FROM_APP, true), "back on the Home from an app: gone before the Home shows, no close animation");
        eq(false, Morph.popupsCloseAnimated(null, true), "the screen going off (no source): gone at once, as today");
    }

    /**
     * Issue 257, correction round (platform P2, reviewer MINOR): Home pressed while Ganimede's Settings are in front with a sheet
     * or pop-up open. That pop-up is Settings' own, not one of the Home's left behind an app: it closes with its animation as
     * before 257, while Settings go; at once it would vanish in one frame under the departing screen.
     */
    public static void testASettingsPopUpStillClosesAnimatedOnTheHomeKey() {
        eq(true, Morph.popupsCloseAnimated(Morph.ReturnSource.HOME_KEY_FROM_APP, false),
                "Home pressed over Settings with a sheet open: Settings' sheet closes animated, as before 257");
        eq(true, Morph.popupsCloseAnimated(Morph.ReturnSource.HOME_IN_HOME, false),
                "Home pressed on the Home with a Settings pop-up still open behind it: animated, as before 257");
    }

    /**
     * Issue 256, approved spec (revised 2026-12-10) 2-3. API asked of the dev: Morph.homeStartsHidden(settingsOnScreen,
     * animationsOn). Ganimede's Settings close in their own task, see-through over the wallpaper, and Android can show the Home's
     * window whole under them before its crossfade starts: back from them the Home's content starts invisible and fades in
     * with that crossfade. From any other app, or with the animations off (no crossfade to wait for), it is drawn whole at once.
     */
    public static void testTheHomeStartsHiddenOnlyBackFromSettingsWithAnimationsOn() {
        eq(true, Morph.homeStartsHidden(true, true), "back from Ganimede's Settings, animations on: the content starts invisible");
        eq(false, Morph.homeStartsHidden(false, true), "back from any other app: drawn whole from its first frame, as today (spec 3)");
        eq(false, Morph.homeStartsHidden(true, false), "back from Settings with the animations off: nothing to wait for, nothing hidden");
        eq(false, Morph.homeStartsHidden(false, false), "another app, animations off: as today");
    }

    /**
     * Issue 256, spec 2 and the dev's measures on API 36 (Log, variant C2): the content fades in as long as Android's crossfade
     * under it (wallpaper_intra_close_enter, 280 ms); waiting for its window to be on screen, it is never left hidden. Under load
     * Android showed the Home's window up to ~180 ms after its first frame and the on-screen signal came up to 63 ms after that:
     * the latest wait lets both pass, and still ends within half a second.
     */
    public static void testTheHomeFadesInWithAndroidsCrossfadeAndIsNeverLeftHidden() {
        eq(280L, Morph.SETTINGS_RETURN_MS, "the content's fade-in: as long as wallpaper_intra_close_enter (280 ms)");
        yes(Morph.REVEAL_LATEST_MS > 180 + 63, "the latest wait outlasts the window shown ~180 ms late plus the signal 63 ms after it");
        yes(Morph.REVEAL_LATEST_MS <= 500, "the content is never left hidden more than half a second");
    }

    /**
     * Issue 265, approved spec 1-3 (2026-12-10, reverses 219 spec 8): at a cold start Android shows the old Home's snapshot,
     * favourites included, and fades it into the new window; a rise starts the rows transparent (Anim.enter), so they would
     * vanish after the snapshot and come back. They stay still from the first frame; the rise is only for Home in Home.
     */
    public static void testRowsStayStillAtColdStart() {
        eq(false, Morph.rowsEnter(Morph.ReturnSource.COLD_START), "265 spec 1: a new process draws its rows in place from the first frame, no rise");
    }

    /**
     * Issue 265, correction round (both reviews: Morph.firstFrame had no test): a new process's Home holds its first frame
     * (Android's snapshot shows meanwhile) until its reads are in, and no longer than READ_HOLD_MS should they never come.
     */
    public static void testAColdStartHoldsItsFirstFrameUntilTheReadsOrTheCap() {
        eq(true, Morph.firstFrame(true, 0), "the reads in at once: the first frame is drawn now, nothing held");
        eq(false, Morph.firstFrame(false, 0), "nothing read yet: the first frame is held, the snapshot stays");
        eq(false, Morph.firstFrame(false, Morph.READ_HOLD_MS - 1), "reads still out 1 ms short of the cap: still held");
        eq(true, Morph.firstFrame(false, Morph.READ_HOLD_MS), "reads still out at the cap: drawn anyway, never held for good");
    }

    /** Issue 265: the snapshot shown while the first frame is held takes no touch, so the hold is at most the spec's second. */
    public static void testTheFirstFrameIsNeverHeldMoreThanASecond() {
        yes(Morph.READ_HOLD_MS > 0 && Morph.READ_HOLD_MS <= 1000,
                "the first frame waits for the reads (more than 0 ms) and never more than 1000 ms, got " + Morph.READ_HOLD_MS);
    }
}
