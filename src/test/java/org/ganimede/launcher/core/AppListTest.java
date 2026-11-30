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
}
