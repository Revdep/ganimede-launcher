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
}
