package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Issue 220: a package event reloads only that package in that profile; every other app keeps its Item (and its icon). */
public class PackageDiffTest {
    /** An app as Apps.Item holds it: package, profile (0 the owner, 10 the work profile), its own name, its install path. */
    record App(String pkg, int user, String label, String installed) {
        String key() { return pkg + "/" + pkg + ".Main" + (user == 0 ? "" : "#" + user); }
        String row() { return AppList.row(key(), label, installed, "stamp"); }
    }

    private static final App A = new App("com.a", 0, "Agenda", "/data/app/a-1"),
            B = new App("com.b", 0, "Banca", "/data/app/b-1"),
            B_WORK = new App("com.b", 10, "Banca", "/data/app/b-1"),
            C = new App("com.c", 0, "Calcolatrice", "/data/app/c-1");
    private static final List<App> ITEMS = List.of(A, B, B_WORK, C);
    private static final Predicate<App> OWNER_B = a -> a.pkg().equals("com.b") && a.user() == 0;

    private static List<String> rows(List<App> apps) {
        List<String> out = new ArrayList<>();
        for (App a : apps) out.add(a.row());
        return out;
    }

    private static void same(List<App> expected, List<App> actual, String what) {
        eq(expected.size(), actual.size(), what + ": as many apps");
        for (int i = 0; i < expected.size(); i++) yes(expected.get(i) == actual.get(i), what + ": the same Item at " + i + " (" + expected.get(i).key() + ")");
    }

    public static void testOnlyChangedPackageReplaced() {
        App updated = new App("com.b", 0, "Banca", "/data/app/b-2"); // an update: new install path, maybe a new icon
        List<App> out = PackageDiff.apply(ITEMS, List.of(updated), OWNER_B);
        same(List.of(A, updated, B_WORK, C), out, "com.b updated in the owner profile");
        yes(out.get(2) == B_WORK, "the work profile's com.b is another app: untouched");
    }

    public static void testAnUninstallRemovesOnlyThatProfilesApp() {
        same(List.of(A, B_WORK, C), PackageDiff.apply(ITEMS, List.of(), OWNER_B), "com.b uninstalled from the owner profile");
    }

    /**
     * Lot-perf1, defect 11 (rule 6): the list is in LauncherApps' order (profile by profile, as getActivityList gives it),
     * never sorted by name: the A-Z list and the letters sort themselves (Apps.visible, Search.order). A new app put "in
     * label order" in an unsorted list landed at a meaningless place; it goes at the end. Not weaker: the order the Home
     * shows is still checked where it is made (SearchTest), and every other app still keeps its Item and its place.
     */
    public static void testANewAppGoesAtTheEnd() {
        App diario = new App("com.d", 0, "Diario", "/data/app/d-1");
        same(List.of(A, B, B_WORK, C, diario),
                PackageDiff.apply(ITEMS, List.of(diario), a -> a.pkg().equals("com.d") && a.user() == 0), "installed: after the last app");
        App bussola = new App("com.z", 0, "bussola", "/data/app/z-1");
        same(List.of(A, B, B_WORK, C, bussola),
                PackageDiff.apply(ITEMS, List.of(bussola), a -> a.pkg().equals("com.z") && a.user() == 0),
                "installed with a name that sorts before Calcolatrice: still at the end, no name order assumed");
    }

    public static void testAnEventThatChangedNothingKeepsTheHome() {
        App again = new App("com.b", 0, "Banca", "/data/app/b-1"); // read again, nothing changed
        List<App> out = PackageDiff.apply(ITEMS, List.of(again), OWNER_B);
        yes(AppList.same(rows(ITEMS), rows(out)), "same rows in the same order: Apps.load's \"apps unchanged\" path, no refreshAll");
    }

    public static void testInputListIsNotChanged() {
        List<App> mine = new ArrayList<>(ITEMS);
        PackageDiff.apply(mine, List.of(), OWNER_B);
        same(ITEMS, mine, "the list the home draws now is left as it is until the new one replaces it");
    }
}
