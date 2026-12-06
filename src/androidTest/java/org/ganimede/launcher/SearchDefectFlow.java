package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.pressBack;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.content.pm.ResolveInfo;
import android.graphics.Rect;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ListView;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import static androidx.test.espresso.Espresso.onIdle;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/** i164 defect round; replaces changed drawer/list shell steps, preserving the launch/history and menu checks. */
@RunWith(AndroidJUnit4.class)
public final class SearchDefectFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity";
    private static final String CONTACTS = "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";
    private static final String CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test public void keyBackWithEmptyQueryHidesImeThenClosesSearch() { backTwice(false, false); }
    @Test public void keyBackWithResultsHidesImeThenClosesSearch() { backTwice(false, true); }
    @Test public void edgeBackWithEmptyQueryHidesImeThenClosesSearch() { backTwice(true, false); }
    @Test public void edgeBackWithResultsHidesImeThenClosesSearch() { backTwice(true, true); }

    private void backTwice(boolean edge, boolean typed) {
        assertTrue(ganimede.seed().commit());
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        int navigation = Settings.Secure.getInt(app.getContentResolver(), "navigation_mode", 2);
        if (edge) Shell.run("cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural");
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            onView(withId(R.id.home_screen)).perform(swipeUp());
            View pane = WidgetPanelKit.capture(R.id.app_list_screen);
            ime(pane, true);
            if (typed) {
                onView(withId(R.id.app_search)).perform(replaceText("cal"));
                awaitEntry(CALENDAR);
            }
            onView(withId(R.id.app_list_screen)).perform(edge ? edgeBack() : pressBack());
            ime(pane, false);
            onView(withId(R.id.app_search)).check(matches(isDisplayed()));
            if (typed) onView(WidgetPanelKit.entry(R.id.app_entry, CALENDAR)).check(matches(isDisplayed()));
            else assertEmptySearch();
            onView(withId(R.id.app_list_screen)).perform(edge ? edgeBack() : pressBack());
            ViewConditionIdlingResource.await("second Back closes search", pane, view -> !view.isShown());
            onView(withId(R.id.app_search)).check(matches(not(isDisplayed())));
            onView(withId(R.id.home_favourites)).check(matches(isDisplayed()));
        } finally {
            if (edge) Shell.run("cmd overlay enable-exclusive --category com.android.internal.systemui.navbar."
                    + (navigation == 0 ? "threebutton" : navigation == 1 ? "twobutton" : "gestural"));
        }
    }

    @Test public void appMenuDismissesImeAndKeepsTheTypedSearch() {
        assertTrue(ganimede.seed().commit());
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            onView(withId(R.id.home_screen)).perform(swipeUp());
            View pane = WidgetPanelKit.capture(R.id.app_list_screen);
            ime(pane, true);
            onView(withId(R.id.app_search)).perform(replaceText("Calendar"));
            awaitEntry(CALENDAR);
            onView(WidgetPanelKit.entry(R.id.app_entry, CALENDAR)).perform(longClick());
            View menu = WidgetPanelKit.awaitSheet(R.id.menu_sheet);
            ime(pane, false);
            onView(withId(R.id.menu_favourite)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet))
                    .check(matches(isDisplayed())).perform(click());
            ViewConditionIdlingResource.await("app menu closed", menu, view -> !view.isAttachedToWindow());
            awaitPref("fav", "Calendar removed, rather than added", value -> value != null && !value.toString().contains(CALENDAR));
            ViewConditionIdlingResource.await("search regained window focus", pane, View::hasWindowFocus);
            onView(withId(R.id.app_search)).check(matches(isDisplayed())).check((view, missing) -> {
                if (missing != null) throw missing;
                assertEquals("menu preserves query", "Calendar", ((TextView) view).getText().toString());
            });
            onView(WidgetPanelKit.entry(R.id.app_entry, CALENDAR)).check(matches(isDisplayed()));
        }
    }

    @Test public void moveRowsBelongOnlyToTheFavouritesMenu() {
        assertTrue(ganimede.seed().commit());
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            search("Calendar");
            onView(WidgetPanelKit.entry(R.id.app_entry, CALENDAR)).perform(longClick());
            View menu = WidgetPanelKit.awaitSheet(R.id.menu_sheet);
            onView(withId(R.id.menu_favourite)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).check(matches(isDisplayed()));
            onView(withId(R.id.action_move_up)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).check(doesNotExist());
            onView(withId(R.id.action_move_down)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).check(doesNotExist());
            onView(withId(R.id.menu_sheet)).perform(pressBack());
            ViewConditionIdlingResource.await("search menu closed", menu, view -> !view.isAttachedToWindow());
            onView(withId(R.id.app_search)).perform(pressBack());
            WidgetPanelKit.awaitHomeFocus();
            onView(WidgetPanelKit.entry(R.id.favourite_row, CALENDAR)).perform(longClick());
            menu = WidgetPanelKit.awaitSheet(R.id.menu_sheet);
            onView(withId(R.id.menu_favourite)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).check(matches(isDisplayed()));
            // Positive control: missing ids cannot make the two absence checks above pass vacuously.
            onView(withId(R.id.action_move_up)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).check(doesNotExist());
            onView(withId(R.id.action_move_down)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).perform(scrollTo(), click());
            ViewConditionIdlingResource.await("favourite menu closed", menu, view -> !view.isAttachedToWindow());
            awaitPref("fav", "Calendar moved below Clock", value -> value != null
                    && value.toString().indexOf(CLOCK) < value.toString().indexOf(CALENDAR));
            View favourites = WidgetPanelKit.capture(R.id.home_favourites);
            ViewConditionIdlingResource.await("favourites reordered and laid out", favourites, view -> {
                View clock = WidgetPanelKit.entryIn(view, R.id.favourite_row, CLOCK);
                View calendar = WidgetPanelKit.entryIn(view, R.id.favourite_row, CALENDAR);
                return clock != null && calendar != null && clock.getHeight() > 0 && clock.getBottom() <= calendar.getTop();
            });
            assertAbove(R.id.favourite_row, CLOCK, CALENDAR);
            onView(WidgetPanelKit.entry(R.id.favourite_row, CALENDAR)).perform(longClick());
            menu = WidgetPanelKit.awaitSheet(R.id.menu_sheet);
            onView(withId(R.id.action_move_up)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).perform(scrollTo(), click());
            ViewConditionIdlingResource.await("move-up menu closed", menu, view -> !view.isAttachedToWindow());
            awaitPref("fav", "Calendar moved back above Clock", value -> value != null
                    && value.toString().startsWith(CALENDAR + "\n" + CLOCK));
            ViewConditionIdlingResource.await("favourites restored and laid out", favourites, view -> {
                View clock = WidgetPanelKit.entryIn(view, R.id.favourite_row, CLOCK);
                View calendar = WidgetPanelKit.entryIn(view, R.id.favourite_row, CALENDAR);
                return clock != null && calendar != null && calendar.getHeight() > 0 && calendar.getBottom() <= clock.getTop();
            });
            assertAbove(R.id.favourite_row, CALENDAR, CLOCK);
        }
    }

    @Test public void aLaunchIsCountedAndContactsRisesAboveCalendarInSearchResults() throws Exception {
        assertTrue(ganimede.seed().putBoolean("smart_sort", true).commit());
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            assertEquals("Calendar initially unused", 0, ganimede.live().getInt("use:" + CALENDAR, 0));
            assertEquals("Contacts initially unused", 0, ganimede.live().getInt("use:" + CONTACTS, 0));
            search("c"); // Both apps have the same prefix score; history must break the tie.
            awaitEntry(CONTACTS);
            assertAbove(R.id.app_entry, CALENDAR, CONTACTS);
            onView(WidgetPanelKit.entry(R.id.app_entry, CONTACTS)).perform(click());
            awaitPref("use:" + CONTACTS, "exactly one Contacts launch counted", value -> Integer.valueOf(1).equals(value));
            assertFalse("the launch count is in the small file only (issue 222)", ganimede.prefs().contains("use:" + CONTACTS));
            // Home key only once Contacts is in front: sent earlier, Contacts comes up after it and keeps the window focus.
            UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
            assertTrue("Contacts never came over the home",
                    device.wait(d -> !GanimedeRule.PKG.equals(d.getCurrentPackageName()), 10_000));
            Shell.run("am force-stop " + CONTACTS.substring(0, CONTACTS.indexOf('/')));
            ganimede.pressHome();
            WidgetPanelKit.awaitHomeFocus();
            search("c");
            awaitEntry(CONTACTS);
            assertAbove(R.id.app_entry, CONTACTS, CALENDAR);
            assertEquals("Calendar not launched", 0, ganimede.live().getInt("use:" + CALENDAR, 0));
        }
    }

    @Test public void accessibleActionOpensFullListAndLaunchesANonFavourite() throws Exception {
        assertTrue(ganimede.seed().putString("fav", CLOCK).putStringSet("hidden", hiddenExcept(CALENDAR, CONTACTS)).commit());
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            int action = WidgetPanelKit.idNamed("action_all_apps");
            assertTrue("declare action_all_apps in main res/values/ids.xml", action != 0);
            onView(withId(R.id.home_screen)).check((view, missing) -> {
                if (missing != null) throw missing;
                assertTrue("the action host must be reachable to TalkBack", view.isImportantForAccessibility());
                AccessibilityNodeInfo node = view.createAccessibilityNodeInfo();
                try {
                    assertTrue("the action host must be visible to accessibility", node.isVisibleToUser());
                    assertTrue("TalkBack must be offered a labelled full-list action", node.getActionList().stream()
                            .anyMatch(item -> item.getId() == action && item.getLabel() != null && item.getLabel().length() > 0));
                } finally { node.recycle(); }
            }).perform(WidgetPanelKit.accessibility(action));
            onView(withId(R.id.home_alphabet)).check(matches(isDisplayed()));
            onView(withId(R.id.app_search)).check(matches(isDisplayed())).check((view, missing) -> {
                if (missing != null) throw missing;
                assertEquals("full list needs no typed query", 0, ((TextView) view).length());
            });
            View pane = WidgetPanelKit.capture(R.id.app_list_screen);
            ime(pane, false);
            awaitEntry(CONTACTS);
            onView(withId(R.id.app_list)).check((view, missing) -> {
                if (missing != null) throw missing;
                assertTrue("browse includes real apps", ((ListView) view).getCount() >= 2);
            });
            assertFalse("Contacts must not be pinned", ganimede.prefs().getString("fav", "").contains(CONTACTS));
            onView(WidgetPanelKit.entry(R.id.app_entry, CONTACTS))
                    .perform(WidgetPanelKit.accessibility(AccessibilityNodeInfo.ACTION_CLICK));
            awaitPref("use:" + CONTACTS, "accessible list launches Contacts", value -> Integer.valueOf(1).equals(value));
            ganimede.pressHome();
        }
    }

    @Test public void englishHomeHintSeparatesSearchFromFullList() { hint("en"); }
    @Test public void italianHomeHintSeparatesSearchFromFullList() { hint("it"); }

    private void hint(String language) {
        assertTrue(ganimede.seed().putString("fav", "").putString("lang", language).commit());
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            int hintId = WidgetPanelKit.idNamed("home_hint");
            assertTrue("declare home_hint in main res/values/ids.xml and set it on the existing hint", hintId != 0);
            View favourites = WidgetPanelKit.capture(R.id.home_favourites);
            ViewConditionIdlingResource.await("empty favourites hint laid out", favourites, view -> {
                View hint = view.findViewById(hintId);
                return hint != null && hint.isShown() && hint.getHeight() > 0;
            });
            // Assert copy on the id-selected view; text never locates a view.
            onView(withId(hintId)).check(matches(isDisplayed())).check((view, missing) -> {
                if (missing != null) throw missing;
                assertEquals("swipe up searches; letters browse", language.equals("it")
                        ? "Tieni premuta un'app nell'elenco per aggiungerla qui.\nScorri in su per cercare o tocca le lettere per vedere tutte le app."
                        : "Long-press any app in the list to add it here.\nSwipe up to search or touch the letters to see all apps.",
                        ((TextView) view).getText().toString());
            });
        }
    }

    private void awaitPref(String key, String why, Predicate<Object> ready) {
        SharedPreferences prefs = ganimede.fileOf(key);
        final class PreferenceIdle implements IdlingResource, SharedPreferences.OnSharedPreferenceChangeListener {
            private ResourceCallback callback;
            @Override public String getName() { return why; }
            @Override public boolean isIdleNow() { return ready.test(prefs.getAll().get(key)); }
            @Override public void registerIdleTransitionCallback(ResourceCallback value) {
                callback = value;
                if (isIdleNow()) value.onTransitionToIdle();
            }
            @Override public void onSharedPreferenceChanged(SharedPreferences changed, String name) {
                if (callback != null && isIdleNow()) callback.onTransitionToIdle();
            }
        }
        PreferenceIdle idle = new PreferenceIdle();
        prefs.registerOnSharedPreferenceChangeListener(idle);
        IdlingRegistry.getInstance().register(idle);
        try { onIdle(); } finally {
            IdlingRegistry.getInstance().unregister(idle);
            prefs.unregisterOnSharedPreferenceChangeListener(idle);
        }
    }

    private static Set<String> hiddenExcept(String... keys) {
        Set<String> keep = Set.of(keys), hidden = new HashSet<>();
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        for (ResolveInfo item : app.getPackageManager().queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            String key = item.activityInfo.packageName + "/" + item.activityInfo.name;
            if (!keep.contains(key)) hidden.add(key);
        }
        return hidden;
    }

    private static void search(String query) {
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.home_screen)).perform(swipeUp());
        onView(withId(R.id.app_search)).perform(replaceText(query), closeSoftKeyboard());
        awaitEntry(CALENDAR);
    }

    private static void awaitEntry(String key) {
        View list = WidgetPanelKit.capture(R.id.app_list);
        ViewConditionIdlingResource.await("result laid out: " + key, list, view -> {
            View row = WidgetPanelKit.entryIn(view, R.id.app_entry, key);
            return row != null && row.isShown() && row.getHeight() > 0;
        });
        onView(WidgetPanelKit.entry(R.id.app_entry, key)).check(matches(isDisplayed()));
    }

    private static void assertAbove(int id, String above, String below) {
        Rect[] bounds = new Rect[2];
        onView(WidgetPanelKit.entry(id, above)).check((view, missing) -> {
            if (missing != null) throw missing;
            bounds[0] = WidgetPanelKit.bounds(view);
        });
        onView(WidgetPanelKit.entry(id, below)).check((view, missing) -> {
            if (missing != null) throw missing;
            bounds[1] = WidgetPanelKit.bounds(view);
        });
        assertTrue("rows ordered by bounds: " + above + " above " + below, bounds[0].bottom <= bounds[1].top);
    }

    private static void assertEmptySearch() {
        onView(withId(R.id.app_list)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("empty query has no rows", 0, ((ListView) view).getCount());
        });
        onView(withId(R.id.home_alphabet)).check(matches(not(isDisplayed())));
    }

    static void ime(View view, boolean visible) {
        ViewConditionIdlingResource.await("IME visible=" + visible, view, v -> {
            WindowInsets insets = v.getRootWindowInsets();
            return insets != null && insets.isVisible(WindowInsets.Type.ime()) == visible;
        });
    }

    private static ViewAction edgeBack() {
        return new GeneralSwipeAction(Swipe.FAST, view -> edgePoint(view, false),
                view -> edgePoint(view, true), Press.FINGER);
    }

    private static float[] edgePoint(View view, boolean end) {
        Rect bounds = WidgetPanelKit.bounds(view.getRootView());
        return new float[]{bounds.left + bounds.width() * (end ? .30f : .002f), bounds.top + bounds.height() * .30f};
    }
}
