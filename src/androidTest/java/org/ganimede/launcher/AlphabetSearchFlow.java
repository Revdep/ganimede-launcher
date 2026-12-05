package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.pressBack;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasFocus;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Rect;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.ListView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** #164: swipe up is search; the full alphabet belongs to the List Home. CI runs on API 35. */
@RunWith(AndroidJUnit4.class)
public final class AlphabetSearchFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test public void openingSearchShowsNoAppList() {
        ganimede.seed().commit();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            onView(withId(R.id.home_screen)).perform(swipeUp());
            View search = WidgetPanelKit.capture(R.id.app_search);
            ViewConditionIdlingResource.await("search keyboard visible", search, view ->
                    view.getRootWindowInsets() != null
                            && view.getRootWindowInsets().isVisible(WindowInsets.Type.ime()));
            onView(withId(R.id.app_search)).check(matches(isDisplayed())).check(matches(hasFocus()))
                    .check((view, missing) -> assertEquals("new search query", "", ((EditText) view).getText().toString()));
            assertNoRows();
            onView(withId(R.id.home_alphabet)).check(matches(not(isDisplayed())));

            onView(withId(R.id.app_search)).perform(replaceText("a"), closeSoftKeyboard());
            onView(withId(R.id.app_list)).check(matches(isDisplayed())).check((view, missing) -> {
                if (missing != null) throw missing;
                assertTrue("typing must produce search results", ((ListView) view).getCount() > 0);
            });
        }
    }

    @Test public void alphabetHiddenWhileSearching() {
        for (boolean left : new boolean[]{false, true}) {
            ganimede.seed().putBoolean("left_handed", left).commit();
            try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
                onView(withId(R.id.home_alphabet)).check(matches(isDisplayed()));
                onView(withId(R.id.home_screen)).perform(swipeUp());
                onView(withId(R.id.app_search)).perform(replaceText("a"), closeSoftKeyboard());
                onView(withId(R.id.home_alphabet)).check(matches(not(isDisplayed())));
                onView(withId(R.id.app_search)).perform(replaceText("au"));
                onView(withId(R.id.home_alphabet)).check(matches(not(isDisplayed())));
            }
        }
    }

    @Test public void clearingQueryKeepsSearchEmptyAndClosingRestoresHomeAlphabet() {
        ganimede.seed().commit();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            onView(withId(R.id.home_screen)).perform(swipeUp());
            onView(withId(R.id.app_search)).perform(replaceText("a"), replaceText(""), closeSoftKeyboard());
            assertNoRows();
            onView(withId(R.id.home_alphabet)).check(matches(not(isDisplayed())));
            onView(withId(R.id.app_search)).perform(pressBack());
            onView(withId(R.id.home_favourites)).check(matches(isDisplayed()));
            onView(withId(R.id.home_alphabet)).check(matches(isDisplayed())).check(matches(isEnabled()));
        }
    }

    @Test public void dragOnAlphabetColumnDuringSearchScrollsNothing() {
        for (boolean left : new boolean[]{false, true}) {
            ganimede.seed().putBoolean("left_handed", left).commit();
            try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
                Rect[] column = new Rect[1];
                SettingsPress.awaitReady(withId(R.id.home_alphabet));
                onView(withId(R.id.home_alphabet)).check((view, missing) -> {
                    if (missing != null) throw missing;
                    column[0] = WidgetPanelKit.bounds(view);
                });
                onView(withId(R.id.home_screen)).perform(swipeUp());
                onView(withId(R.id.app_search)).perform(replaceText("a"), closeSoftKeyboard());
                SettingsPress.awaitReady(withId(R.id.app_list));
                int[] before = listPosition();
                // Start above the first letter: today's active ☆ closes search on ACTION_DOWN.
                onView(withId(R.id.app_list_screen)).perform(columnDrag(column[0], left));
                onView(withId(R.id.app_search)).check(matches(isDisplayed())).check((view, missing) -> {
                    if (missing != null) throw missing;
                    assertEquals("the alphabet must not change the query", "a", ((EditText) view).getText().toString());
                });
                int[] after = listPosition();
                assertEquals("first result after dragging the old column", before[0], after[0]);
                assertEquals("first result's top after dragging the old column", before[1], after[1]);
                onView(withId(R.id.home_alphabet)).check(matches(not(isDisplayed())));
            }
        }
    }

    @Test public void recreatedSearchKeepsAlphabetHidden() {
        ganimede.seed().commit();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            onView(withId(R.id.home_screen)).perform(swipeUp());
            onView(withId(R.id.app_search)).perform(replaceText("au"), closeSoftKeyboard());
            home.recreate();
            WidgetPanelKit.awaitHomeFocus();
            onView(withId(R.id.app_search)).check(matches(isDisplayed())).check((view, missing) -> {
                if (missing != null) throw missing;
                assertEquals("restored query", "au", ((EditText) view).getText().toString());
            });
            onView(withId(R.id.home_alphabet)).check(matches(not(isDisplayed())));
        }
    }

    /**
     * Issue 164 as it stands after 191: an empty search lists no app, no section letter and no heading; only folder rows may be
     * there (191), and the fixture has none. Read from the adapter's rows and the list's views.
     */
    private static void assertNoRows() {
        onView(withId(R.id.app_list)).check((view, missing) -> {
            if (missing != null) throw missing;
            ListView list = (ListView) view;
            for (int i = 0; i < list.getAdapter().getCount(); i++) {
                Object row = list.getAdapter().getItem(i);
                assertFalse("empty search must list no app: row " + i + " is " + row, row instanceof Apps.Item);
                assertFalse("empty search must list no section letter or heading: row " + i + " is " + row, row instanceof String);
            }
            assertTrue("empty search must show no section letter", WidgetPanelKit.descendantsWithId(list, R.id.section_letter).isEmpty());
        });
    }

    private static int[] listPosition() {
        int[] position = new int[2];
        onView(withId(R.id.app_list)).check((view, missing) -> {
            if (missing != null) throw missing;
            ListView list = (ListView) view;
            assertTrue("search must have laid-out results", list.getChildCount() > 0);
            position[0] = list.getFirstVisiblePosition();
            position[1] = list.getChildAt(0).getTop();
        });
        return position;
    }

    private static ViewAction columnDrag(Rect bounds, boolean left) {
        return new GeneralSwipeAction(Swipe.SLOW, view -> columnPoint(view, bounds, left, true),
                view -> columnPoint(view, bounds, left, false), Press.FINGER);
    }

    private static float[] columnPoint(View view, Rect bounds, boolean left, boolean start) {
        float dp = view.getResources().getDisplayMetrics().density;
        return new float[]{left ? bounds.left + 29 * dp : bounds.right - 29 * dp,
                start ? bounds.top + 16 * dp : bounds.bottom - 16 * dp};
    }
}
