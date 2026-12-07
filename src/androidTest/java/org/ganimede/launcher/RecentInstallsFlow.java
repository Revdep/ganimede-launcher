package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.pressBack;
import static androidx.test.espresso.action.ViewActions.pressImeActionButton;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.os.Process;
import android.widget.ListView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Issue 236: the empty search ends with the section "App installate di recente", the apps installed by the user in the last
 * 7 days, newest first, at most 5 rows. The first test (rule 25) is the user's Home of EmptySearchFoldersFlow.userHome. The
 * fixture app is uninstalled and installed again from a copy of its APK (FolderPopupFlow.keepFixtureApk), so its first install
 * is now and it heads the section. Rows are read from the list's adapter (EmptySearchFoldersFlow.rows), views by id (rule 23);
 * what is recent is read in the test from LauncherApps (getFirstInstallTime, FLAG_SYSTEM), not from the app's own Items.
 */
@RunWith(AndroidJUnit4.class)
public final class RecentInstallsFlow {
    private static final long WEEK = 7 * 86_400_000L;
    private static final int MAX = 5;
    /** The section's title as the Italian-seeded app writes it (spec 1). */
    static final String TITLE = "title:App installate di recente";
    private static final String PKG = FolderPopupFlow.FIXTURE_PKG;
    private static final String OPEN = "app:" + PKG + "/" + PKG + ".Open", TWO_TONE = "app:" + PKG + "/" + PKG + ".TwoTone",
            MONO = "app:" + PKG + "/" + PKG + ".Mono";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void theUsersEmptySearchShowsTheAppJustInstalled() {
        String apk = installedNow();
        try {
            EmptySearchFoldersFlow.userHome(ganimede);
            try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
                openEmptySearch();
                List<String> rows = EmptySearchFoldersFlow.rows();
                assertEquals("spec 8: the folder Alfa first; rows: " + rows, "folder:alfa", rows.get(0));
                assertTrue("spec 1, 8: then the section's title; rows: " + rows, rows.size() > 1 && rows.get(1).equals(TITLE));
                onView(withId(R.id.app_recent_section)).check(matches(isDisplayed()));
                assertEquals("spec 2, 5: the fixture just installed heads the section, its three rows by name; rows: " + rows,
                        List.of(OPEN, TWO_TONE, MONO), rows.subList(2, Math.min(5, rows.size())));
                assertEmptySearch(List.of("folder:alfa"));
            }
        } finally {
            Shell.run("rm -f " + apk);
        }
    }

    @Test
    public void anAppInstalledWhileTheSearchIsOpenShowsUp() {
        String apk = FolderPopupFlow.keepFixtureApk(), back = null;
        try {
            String gone = Shell.run("pm uninstall " + PKG);
            assertTrue("the fixture app could not be uninstalled: " + gone, gone.contains("Success"));
            EmptySearchFoldersFlow.userHome(ganimede);
            try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
                openEmptySearch();
                assertFalse("the fixture app is out before its install", EmptySearchFoldersFlow.rows().contains(OPEN));
                ListView list = (ListView) WidgetPanelKit.capture(R.id.app_list);
                back = FolderPopupFlow.reinstall(apk);
                assertTrue("the fixture app could not be installed: " + back, back.contains("Success"));
                ViewConditionIdlingResource.await("the open empty search lists the fixture just installed under the section's title", list, v -> {
                    List<String> rows = EmptySearchFoldersFlow.rows((ListView) v);
                    int title = rows.indexOf(TITLE);
                    return title >= 0 && rows.indexOf(OPEN) > title;
                });
                assertEmptySearch(List.of("folder:alfa"));

                String out = Shell.run("pm uninstall " + PKG);
                back = null;
                assertTrue("the fixture app could not be uninstalled: " + out, out.contains("Success"));
                ViewConditionIdlingResource.await("the open empty search drops the fixture uninstalled", list,
                        v -> !EmptySearchFoldersFlow.rows((ListView) v).contains(OPEN));
                assertEmptySearch(List.of("folder:alfa")); // spec 13: with no recent app left, no title either
            }
        } finally {
            if (back == null) back = FolderPopupFlow.reinstall(apk); // other tests use it
            Shell.run("rm -f " + apk);
        }
        assertTrue("the fixture app could not be reinstalled: " + back, back.contains("Success"));
    }

    @Test
    public void typingShowsTheRecentAppAsAnOrdinaryResult() {
        String apk = installedNow();
        try {
            EmptySearchFoldersFlow.userHome(ganimede);
            try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
                openEmptySearch();
                onView(withId(R.id.app_search)).perform(replaceText("Fixture"), closeSoftKeyboard());
                List<String> rows = EmptySearchFoldersFlow.rows();
                assertTrue("spec 7: the fixture is a result; rows: " + rows, rows.contains(OPEN));
                assertFalse("spec 7: no section while typing; rows: " + rows, rows.contains(TITLE));
                onView(withId(R.id.app_recent_section)).check(doesNotExist());
            }
        } finally {
            Shell.run("rm -f " + apk);
        }
    }

    @Test
    public void theAZListHasNoRecentSection() {
        String apk = installedNow();
        try {
            EmptySearchFoldersFlow.userHome(ganimede);
            try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
                openEmptySearch();
                onView(withId(R.id.app_search)).perform(closeSoftKeyboard(), pressBack());
                onView(withId(R.id.home_favourites)).check(matches(isDisplayed()));
                FolderOutsideFavouritesFlow.openFullList();
                List<String> rows = EmptySearchFoldersFlow.rows();
                for (String row : rows)
                    assertFalse("spec 12: the A-Z list has only section letters, no other heading: " + row,
                            row.startsWith("title:") && !row.matches("title:[A-Z#]"));
                assertEquals("spec 12: the fixture listed once, under its letter", 1, rows.stream().filter(OPEN::equals).count());
                onView(withId(R.id.app_recent_section)).check(doesNotExist());
            }
        } finally {
            Shell.run("rm -f " + apk);
        }
    }

    /** Spec 17: Go on the keyboard opens nothing while the field is empty, recent apps or not; with "Fixture" typed it opens Fixture. */
    @Test
    public void theGoKeyOpensNothingWhileTheFieldIsEmpty() {
        String apk = installedNow();
        try {
            EmptySearchFoldersFlow.userHome(ganimede);
            try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
                openEmptySearch();
                Map<String, Object> before = launchCounts();
                onView(withId(R.id.app_search)).perform(pressImeActionButton());
                assertEquals("spec 17: Go with the field empty launches no app (no launch count changes)", before, launchCounts());

                String uses = "use:" + OPEN.substring("app:".length());
                int opened = ganimede.live().getInt(uses, 0);
                onView(withId(R.id.app_search)).perform(replaceText("Fixture"), pressImeActionButton());
                assertEquals("spec 17: Go with \"Fixture\" typed opens Fixture", opened + 1, ganimede.live().getInt(uses, 0));
            }
        } finally {
            Shell.run("rm -f " + apk);
        }
    }

    /** The launch counts ("use:<key>", written as Launcher.launch starts an app), by key. */
    private Map<String, Object> launchCounts() {
        Map<String, Object> out = new TreeMap<>();
        for (Map.Entry<String, ?> e : ganimede.live().getAll().entrySet()) if (e.getKey().startsWith("use:")) out.put(e.getKey(), e.getValue());
        return out;
    }

    /** Swipe up on the Home: the search opens with the field empty and the keyboard up, as AlphabetSearchFlow does. */
    private static void openEmptySearch() {
        onView(withId(R.id.home_screen)).perform(swipeUp());
        SearchDefectFlow.ime(WidgetPanelKit.capture(R.id.app_search), true);
    }

    /** The fixture app uninstalled and installed again from a copy of its APK, so its first install is now; returns the copy to delete. */
    private static String installedNow() {
        String apk = FolderPopupFlow.keepFixtureApk();
        String gone = Shell.run("pm uninstall " + PKG);
        String back = FolderPopupFlow.reinstall(apk);
        assertTrue("the fixture app could not be uninstalled: " + gone, gone.contains("Success"));
        assertTrue("the fixture app could not be installed again: " + back, back.contains("Success"));
        return apk;
    }

    /**
     * The open empty search holds these folders, then, when an app is recent, the section's title and the recent apps: the user's
     * own (no FLAG_SYSTEM) launcher rows first installed in the last 7 days, newest first, ties by name ignoring case, at most 5
     * (spec 2, 4, 5, 8, 9, 13), read from LauncherApps. No section letter (164), the title with its own id (spec 15).
     */
    static void assertEmptySearch(List<String> folders) {
        List<String> recent = recentApps();
        List<String> want = new ArrayList<>(folders);
        if (!recent.isEmpty()) {
            want.add(TITLE);
            want.addAll(recent);
        }
        assertEquals("the empty search: the folders, then the apps installed in the last 7 days under their title", want, EmptySearchFoldersFlow.rows());
        onView(withId(R.id.app_list)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the empty search shows no section letter", WidgetPanelKit.descendantsWithId(view, R.id.section_letter).isEmpty());
            assertEquals("spec 13, 15: the section's title, with its own id, only with recent apps",
                    recent.isEmpty() ? 0 : 1, WidgetPanelKit.descendantsWithId(view, R.id.app_recent_section).size());
        });
    }

    /** "app:<key>" of this profile's recent apps as the spec has them, Ganimede itself out (it never lists itself). */
    private static List<String> recentApps() {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        long now = System.currentTimeMillis();
        List<LauncherActivityInfo> recent = new ArrayList<>();
        for (LauncherActivityInfo info : app.getSystemService(LauncherApps.class).getActivityList(null, Process.myUserHandle())) {
            long t = info.getFirstInstallTime();
            boolean system = (info.getApplicationInfo().flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (!system && t > 0 && t <= now && now - t < WEEK && !info.getComponentName().getPackageName().equals(app.getPackageName())) recent.add(info);
        }
        recent.sort((a, b) -> a.getFirstInstallTime() != b.getFirstInstallTime() ? Long.compare(b.getFirstInstallTime(), a.getFirstInstallTime())
                : a.getLabel().toString().compareToIgnoreCase(b.getLabel().toString()));
        List<String> out = new ArrayList<>();
        for (LauncherActivityInfo info : recent.subList(0, Math.min(MAX, recent.size()))) out.add("app:" + info.getComponentName().flattenToString());
        return out;
    }
}
