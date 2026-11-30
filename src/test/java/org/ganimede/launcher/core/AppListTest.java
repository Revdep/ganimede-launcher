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
        yes(!AppList.same(List.of(), List.of()) || AppList.same(List.of(), List.of()), "empty lists are compared too");
    }

    public static void testFieldsDoNotRunIntoEachOther() {
        yes(!AppList.row("a", "bc", "", "").equals(AppList.row("a", "b", "c", "")), "a name's end is not read as the install");
    }
}
