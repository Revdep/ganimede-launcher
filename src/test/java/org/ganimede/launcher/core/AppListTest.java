package org.ganimede.launcher.core;

import java.util.List;

import static org.ganimede.launcher.Expect.yes;

public class AppListTest {
    private static final String CAL = AppList.row("cal/Main", "Calendar", "/data/app/~~a/base.apk", "|pack|false");
    private static final String CLOCK = AppList.row("clock/Main", "Clock", "/data/app/~~b/base.apk", "|pack|false");

    public static void testAReadThatChangesNothingKeepsTheHome() {
        yes(AppList.same(List.of(CAL, CLOCK),
                List.of(AppList.row("cal/Main", "Calendar", "/data/app/~~a/base.apk", "|pack|false"), CLOCK)),
                "an event that changed nothing drawn: same list");
    }

    public static void testWhatTheHomeDrawsChangingRebuildsIt() {
        List<String> before = List.of(CAL, CLOCK);
        yes(!AppList.same(before, List.of(CAL)), "an app gone");
        yes(!AppList.same(before, List.of(CAL, CLOCK, AppList.row("new/Main", "New", "/x", ""))), "an app added");
        yes(!AppList.same(before, List.of(AppList.row("cal/Main", "Agenda", "/data/app/~~a/base.apk", "|pack|false"), CLOCK)), "renamed by its update");
        yes(!AppList.same(before, List.of(AppList.row("cal/Main", "Calendar", "/data/app/~~c/base.apk", "|pack|false"), CLOCK)), "updated: maybe a new icon");
        yes(!AppList.same(before, List.of(AppList.row("cal/Main", "Calendar", "/data/app/~~a/base.apk", "p:x|pack|false"), CLOCK)), "an icon picked");
        yes(!AppList.same(before, List.of(CLOCK, CAL)), "another order: rebuilt, never assumed equal");
    }

    public static void testTheFirstReadIsAlwaysNewEvenWhenEmpty() {
        yes(!AppList.same(null, List.of()), "nothing read yet vs. an empty read: loaded, so the home is drawn and \"apps loaded\" is logged");
        yes(AppList.same(List.of(), List.of()), "two empty reads: unchanged");
    }

    public static void testAPackReadAgainChangesTheStamp() {
        yes(!AppList.stamp("p|true", "pack.x", true, 0).equals(AppList.stamp("p|true", "pack.x", true, 1)),
                "an updated pack (same name, new revision) is not the stamp its icons were resolved for");
        yes(AppList.stamp("p|true", "pack.x", true, 1).equals(AppList.stamp("p|true", "pack.x", true, 1)), "nothing changed: same stamp");
    }

    public static void testFieldsDoNotRunIntoEachOther() {
        yes(!AppList.row("a", "bc", "", "").equals(AppList.row("a", "b", "c", "")), "a name's end is not read as the install");
    }

    // Issue 219: the load in two reads. The first reads only the favourites' and folders' apps and draws the column; the
    // second reads them all. API asked of the dev: AppList.sameFor(before, after, keys), the rows of those keys alike in
    // both reads (each side keeps only those keys, in its order): then the second read redraws only the list and the alphabet.
    private static final String FILES = AppList.row("files/Main", "Files", "/data/app/~~f/base.apk", "|pack|false");
    private static final String MAPS = AppList.row("maps/Main", "Maps", "/data/app/~~m/base.apk", "|pack|false");
    private static final List<String> FAVOURITES = List.of("cal/Main", "clock/Main");

    public static void testPhaseTwoUpdatesOnlyListAndAlphabet() {
        yes(AppList.sameFor(List.of(CAL, CLOCK), List.of(CAL, FILES, CLOCK, MAPS), FAVOURITES),
                "the second read brings the same favourite rows among all the other apps: the column is not redrawn");
        yes(AppList.sameFor(List.of(CAL, CLOCK), List.of(CAL, FILES, CLOCK, AppList.row("maps/Main", "Mappe", "/x", "")), FAVOURITES),
                "an app outside the favourites changed: only the list sees it, the column stays");
    }

    public static void testPhaseTwoRedrawsTheColumnWhenAFavouriteRowChanged() {
        List<String> first = List.of(CAL, CLOCK);
        yes(!AppList.sameFor(first, List.of(CAL, FILES, AppList.row("clock/Main", "Clock", "/data/app/~~c/base.apk", "|pack|false")), FAVOURITES),
                "a favourite updated between the two reads: the column is redrawn");
        yes(!AppList.sameFor(first, List.of(CAL, FILES, MAPS), FAVOURITES), "a favourite uninstalled between the two reads: it leaves the column");
        yes(!AppList.sameFor(List.of(CAL), List.of(CAL, CLOCK, FILES), FAVOURITES), "a favourite installed between the two reads: it joins the column");
        yes(!AppList.sameFor(null, List.of(CAL, CLOCK), FAVOURITES), "nothing drawn yet: the column is drawn");
    }

    /**
     * Lot-perf1, defect 6: the list kept for the process (Apps.all) holds labels in the language and icons at the density
     * it was read in. A Home recreated after a change of either (Settings, process alive) reads anew instead of drawing the
     * old labels and pictures until the process dies. loadKey is IconPacks.loadKey (pack, "Category icons"), locales
     * Configuration.getLocales().toLanguageTags(), density densityDpi.
     */
    public static void testTheProcessListIsReadAgainForAnotherLanguageOrDensity() {
        String it420 = AppList.listFor("|true", "it-IT", 420);
        yes(it420.equals(AppList.listFor("|true", "it-IT", 420)), "same pack, language and density: the kept list is drawn");
        yes(!it420.equals(AppList.listFor("|true", "en-US", 420)), "the language changed: labels read again");
        yes(!it420.equals(AppList.listFor("|true", "it-IT,en-US", 420)), "a second language added: read again (labels may fall back to it)");
        yes(!it420.equals(AppList.listFor("|true", "it-IT", 480)), "the display size changed: icons read at the new density");
        yes(!it420.equals(AppList.listFor("|false", "it-IT", 420)), "\"Category icons\" switched off: read again, as today");
        yes(!it420.equals(AppList.listFor("builtin:arcticons|true", "it-IT", 420)), "another icon pack: read again, as today");
    }

    /**
     * Lot-perf1, defect 6: the kept list's apps of a profile not open any more (the private space locked, the work profile
     * paused or removed) are not drawn by a recreated Home; the owner's apps (no "#serial" in the key) always are.
     * openSerials: UserManager serial numbers of the profiles open now.
     */
    public static void testAppsOfAProfileNoLongerOpenLeaveTheKeptList() {
        String clock = "com.android.deskclock/com.android.deskclock.DeskClock";
        java.util.Set<Long> workOpen = java.util.Set.of(10L);
        yes(AppList.inOpenProfile(clock, java.util.Set.of()), "the owner's app: always drawn");
        yes(AppList.inOpenProfile(clock + "#10", workOpen), "the work profile's copy while the work profile is on");
        yes(!AppList.inOpenProfile(clock + "#11", workOpen), "the private space's copy once the private space is locked");
        yes(!AppList.inOpenProfile(clock + "#10", java.util.Set.of()), "the work profile paused: its apps leave the Home");
        yes(!AppList.inOpenProfile(clock + "#1", workOpen), "serial 1 is not serial 10: whole numbers compared, not prefixes");
    }
}
