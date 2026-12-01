package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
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
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Set;

/** An app's menu and the hidden-apps round trip, addressed through the real views' ids. */
@RunWith(AndroidJUnit4.class)
public final class AppMenuFlow {
    private static final String SEED_FAV = "com.google.android.calendar/com.android.calendar.AllInOneActivity\n"
            + "com.google.android.deskclock/com.android.deskclock.DeskClock\n"
            + "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void drawerMenuAddsToFavourites() throws Exception {
        assertTrue(ganimede.seed().commit());
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            openSearch(false);
            onView(withId(R.id.settings_app_entry)).perform(longClick());
            View menu = awaitMenu();
            assertTextWithin(R.id.menu_favourite, "Aggiungi ai preferiti");
            onView(withId(R.id.menu_favourite)).perform(click());
            awaitMenuClosed(menu);
            ganimede.awaitPref("fav", "a favourite com.android.settings",
                    value -> value != null && value.toString().contains("com.android.settings"));
            searchStillOpen();
            closeSearch();
            onView(withId(R.id.settings_favourite_row)).check(matches(isDisplayed()));
            assertTextWithin(R.id.settings_favourite_row, "Settings");
        }
    }

    @Test
    public void hideLeavesTheListSearchFindsItUnderHidden() throws Exception {
        assertTrue(ganimede.seed().putString("fav", SEED_FAV + "\n" + settings()).commit());
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            openSearch(false);
            onView(withId(R.id.app_hidden_section)).check(doesNotExist());
            onView(withId(R.id.settings_app_entry)).perform(longClick());
            View menu = awaitMenu();
            assertTextWithin(R.id.menu_favourite, "Rimuovi dai preferiti");
            assertTextWithin(R.id.menu_hide, "Nascondi");
            onView(withId(R.id.menu_hide)).perform(click());
            awaitMenuClosed(menu);
            ganimede.awaitPref("hidden", "Settings hidden",
                    value -> value instanceof Set && ((Set<?>) value).contains(settings()));
            searchStillOpen();
            closeSearch();

            openSearch(true);
            onView(withId(R.id.settings_app_entry)).check(matches(isDisplayed()));
            closeSearch();
            home.recreate();
            WidgetPanelKit.awaitHomeFocus();
            openSearch(true);
            closeSearch();
            onView(withId(R.id.settings_favourite_row)).check(doesNotExist());
        }
    }

    @Test
    public void unhideFromSettings() throws Exception {
        assertTrue(ganimede.seed().putStringSet("hidden", Set.of(settings())).commit());
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            onView(withId(R.id.ganimede_button)).perform(longClick());
            View menu = awaitMenu();
            onView(withId(R.id.menu_settings)).perform(click());
            awaitMenuClosed(menu, false);

            onView(withId(R.id.settings_hidden_apps)).perform(scrollTo(), click());
            onView(withId(R.id.settings_hidden_app)).check(matches(isDisplayed()));
            assertTextWithin(R.id.settings_hidden_app, "Settings");
            assertTextWithin(R.id.settings_unhide, "Mostra di nuovo");
            onView(withId(R.id.settings_unhide)).perform(click());
            onView(withId(R.id.settings_unhide)).check(doesNotExist());
            ganimede.awaitPref("hidden", "no hidden apps",
                    value -> value instanceof Set && ((Set<?>) value).isEmpty());

            pressBack();
            onView(withId(R.id.settings_hidden_apps)).check(matches(isDisplayed()));
            pressBack();
            WidgetPanelKit.awaitHomeFocus();
            home.recreate();
            WidgetPanelKit.awaitHomeFocus();
            openSearch(false);
            onView(withId(R.id.app_hidden_section)).check(doesNotExist());
            onView(withId(R.id.settings_app_entry)).check(matches(isDisplayed()));
        }
    }

    private static void openSearch(boolean hidden) {
        View home = WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.home_screen)).perform(swipeUp());
        onView(withId(R.id.app_search)).perform(replaceText("sett"), closeSoftKeyboard());
        View search = WidgetPanelKit.capture(R.id.app_search);
        ViewConditionIdlingResource.await("Settings search result laid out", search, view -> {
            View result = view.getRootView().findViewById(R.id.settings_app_entry);
            View section = view.getRootView().findViewById(R.id.app_hidden_section);
            return view.isShown() && result != null && result.isShown()
                    && (!hidden || section != null && section.isShown());
        });
        onView(withId(R.id.app_search)).check(matches(isDisplayed()));
        onView(withId(R.id.settings_app_entry)).check(matches(isDisplayed()));
        if (hidden) onView(withId(R.id.app_hidden_section)).check(matches(isDisplayed()));
        assertTrue("search left Home", home.isAttachedToWindow());
    }

    private static void searchStillOpen() {
        View search = WidgetPanelKit.capture(R.id.app_search);
        ViewConditionIdlingResource.await("the search regained focus after the menu", search,
                view -> view.isShown() && view.hasWindowFocus() && "sett".contentEquals(((TextView) view).getText()));
        onView(withId(R.id.app_search)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the search is not visible", view.isShown());
            assertTrue("the search window did not regain focus", view.hasWindowFocus());
            assertEquals("sett", ((TextView) view).getText().toString());
        });
    }

    private static void closeSearch() {
        View search = WidgetPanelKit.capture(R.id.app_search);
        pressBack();
        ViewConditionIdlingResource.await("Back closed the search", search, view -> !view.isShown());
        onView(withId(R.id.app_search)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertFalse("Back left the search visible", view.isShown());
        });
        WidgetPanelKit.awaitHomeFocus();
    }

    private static View awaitMenu() {
        View menu = WidgetPanelKit.captureInDialog(R.id.menu_sheet);
        View frame = (View) menu.getParent();
        ViewConditionIdlingResource.await("app menu open", frame,
                view -> view.hasWindowFocus() && view.getScaleX() == 1 && view.getTranslationY() == 0);
        return menu;
    }

    private static void awaitMenuClosed(View menu) {
        awaitMenuClosed(menu, true);
    }

    private static void awaitMenuClosed(View menu, boolean homeFocus) {
        ViewConditionIdlingResource.await("app menu closed", menu, view -> !view.isAttachedToWindow());
        onView(withId(R.id.menu_sheet)).check(doesNotExist());
        if (homeFocus) WidgetPanelKit.awaitHomeFocus();
    }

    private static void assertTextWithin(int id, String expected) {
        onView(withId(id)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("“" + expected + "” missing from view " + id, containsText(view, expected));
        });
    }

    private static boolean containsText(View view, String expected) {
        if (view instanceof TextView && expected.contentEquals(((TextView) view).getText())) return true;
        if (view instanceof ViewGroup group)
            for (int i = 0; i < group.getChildCount(); i++)
                if (containsText(group.getChildAt(i), expected)) return true;
        return false;
    }

    /** Settings' key, as favourites and the hidden set store it: package/activity of its launcher entry. */
    private static String settings() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        for (ResolveInfo result : context.getPackageManager()
                .queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            if (result.activityInfo.packageName.equals("com.android.settings"))
                return result.activityInfo.packageName + "/" + result.activityInfo.name;
        throw new AssertionError("no launcher entry of com.android.settings");
    }
}
