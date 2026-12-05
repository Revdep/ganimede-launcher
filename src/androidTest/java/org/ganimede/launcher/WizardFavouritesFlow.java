package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withParent;
import static androidx.test.espresso.matcher.ViewMatchers.withParentIndex;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.ScrollView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Locale;

/** Issue 188: the wizard's favourites step gives its list room and filters it from a search bar that stays above it. */
@RunWith(AndroidJUnit4.class)
public final class WizardFavouritesFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings;

    @After public void closeSettings() { if (settings != null) settings.close(); }

    /** The favourites step with no favourite yet, once its rows are read and the page has settled. */
    private ViewGroup favouritesStep() {
        ganimede.seed().putString("fav", "").putBoolean("onboarded", false).commit();
        settings = ActivityScenario.launch(new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity")
                .putExtra("wizard", true));
        for (int step = 0; step < 3; step++) onView(withId(R.id.wizard_next)).perform(click()); // W_LANG, W_HOME, W_CUSTOM
        ViewGroup list = (ViewGroup) WidgetPanelKit.capture(R.id.wizard_fav_list);
        ViewConditionIdlingResource.await("apps listed and laid out", list, v -> ((ViewGroup) v).getChildCount() >= 3 && !v.isLayoutRequested());
        return list;
    }

    private static ViewInteraction row(int i) { return onView(allOf(withParent(withId(R.id.wizard_fav_list)), withParentIndex(i))); }

    private static String label(View row) { return row.getContentDescription().toString().toLowerCase(Locale.ROOT); }

    private int favourites() {
        String fav = ganimede.prefs().getString("fav", "");
        return fav.isEmpty() ? 0 : fav.split("\n").length;
    }

    /** Spec 1: in view, the list has at least 2/5 of the screen. */
    @Test public void theListHasTwoFifthsOfTheScreen() {
        favouritesStep();
        onView(withId(R.id.wizard_fav_list)).check((v, missing) -> {
            if (missing != null) throw missing;
            Rect seen = new Rect();
            assertTrue("the list is on screen", v.getGlobalVisibleRect(seen));
            int screen = v.getResources().getDisplayMetrics().heightPixels;
            assertTrue("list in view " + seen.height() + " px, 2/5 of the screen " + screen * 2 / 5, seen.height() >= screen * 2 / 5);
        });
    }

    /** Spec 2: scrolled, the preview goes out of view, the search bar stays on top and the list fills the rest. */
    @Test public void scrolledTheListTakesTheScreenUnderTheSearch() {
        ViewGroup list = favouritesStep();
        View preview = WidgetPanelKit.capture(R.id.settings_preview), search = WidgetPanelKit.capture(R.id.wizard_fav_search);
        onView(withId(R.id.wizard_fav_list)).perform(swipeUp());
        ViewConditionIdlingResource.await("the preview scrolled away", preview, v -> !v.getGlobalVisibleRect(new Rect()));
        onView(withId(R.id.wizard_fav_list)).check((v, missing) -> {
            if (missing != null) throw missing;
            View scroll = (View) v.getParent().getParent();
            Rect window = WidgetPanelKit.bounds(scroll), bar = WidgetPanelKit.bounds((View) search.getParent()), seen = new Rect();
            assertEquals("the search bar stays at the top of the page", window.top, bar.top);
            assertTrue("the list is on screen", v.getGlobalVisibleRect(seen));
            // At the very end of the page the list ends above its own margin and the page's bottom padding.
            int end = ((ViewGroup.MarginLayoutParams) v.getLayoutParams()).bottomMargin + ((View) v.getParent()).getPaddingBottom();
            assertTrue("the list fills the page under the search bar: " + seen + " in " + window, seen.bottom >= window.bottom - end);
            assertTrue("its rows reach up to the search bar", seen.top <= bar.bottom);
        });
        assertTrue("fixture: the list has rows", list.getChildCount() > 0);
    }

    /** Spec 3: the search keeps the names holding the text, case aside, and the ticked apps; no tick is lost. */
    @Test public void theSearchFiltersByNameAndKeepsTicks() {
        ViewGroup list = favouritesStep();
        row(0).perform(click());
        assertEquals("the tick made a favourite", 1, favourites());
        String ticked = label(list.getChildAt(0));
        int other = 1;
        while (other < list.getChildCount() && ticked.contains(label(list.getChildAt(other)))) other++;
        assertTrue("fixture: an app whose name the ticked one does not hold", other < list.getChildCount());
        String query = label(list.getChildAt(other)).toUpperCase(Locale.ROOT);
        onView(withId(R.id.wizard_fav_search)).perform(replaceText(query));
        int[] hidden = {0};
        onView(withId(R.id.wizard_fav_list)).check((v, missing) -> {
            if (missing != null) throw missing;
            ViewGroup rows = (ViewGroup) v;
            for (int i = 0; i < rows.getChildCount(); i++) {
                boolean expected = i == 0 || label(rows.getChildAt(i)).contains(query.toLowerCase(Locale.ROOT));
                assertEquals("row " + i + " «" + label(rows.getChildAt(i)) + "» for «" + query + "»", expected,
                        rows.getChildAt(i).getVisibility() == View.VISIBLE);
                if (!expected) hidden[0]++;
            }
        });
        assertTrue("fixture: the search hides some app", hidden[0] > 0);
        int found = other;
        row(found).perform(click());
        assertEquals("a tick in the filtered list makes a favourite", 2, favourites());
        onView(withId(R.id.wizard_fav_search)).perform(replaceText(""));
        onView(withId(R.id.wizard_fav_list)).check((v, missing) -> {
            if (missing != null) throw missing;
            ViewGroup rows = (ViewGroup) v;
            for (int i = 0; i < rows.getChildCount(); i++)
                assertEquals("nothing typed: row " + i + " listed", View.VISIBLE, rows.getChildAt(i).getVisibility());
            assertTrue("the first tick is still shown", rows.getChildAt(0).createAccessibilityNodeInfo().isChecked());
            assertTrue("the tick in the filtered list is still shown", rows.getChildAt(found).createAccessibilityNodeInfo().isChecked());
        });
        assertEquals("both favourites kept", 2, favourites());
        assertFalse("fixture: two different apps", ticked.equals(label(list.getChildAt(found))));
    }

    /** lot-1205c point 3: once the step has settled, a frame asks for no layout (the list's least height is set only when it changes). */
    @Test public void aSettledStepLaysNothingOutAgainAtTheNextFrame() {
        favouritesStep();
        onView(withId(R.id.settings_preview)).check((v, missing) -> {
            if (missing != null) throw missing;
            View miniature = ((ViewGroup) v).getChildAt(0); // SettingsZoom, as PreviewFrame.frame reads it
            // CI 47551479081: the button's mark hung past a small miniature and, placed a layout late, kept the preview resizing
            assertEquals("the preview is as tall as its miniature and padding (px)", miniature.getHeight() + v.getPaddingTop() + v.getPaddingBottom(), v.getHeight());
            assertFalse("a frame of the settled step is drawn, not cancelled", v.getViewTreeObserver().dispatchOnPreDraw());
            assertFalse("and asks for no layout", v.getRootView().isLayoutRequested());
        });
    }

    /** lot-1205c point 5: the search bar follows the page in the scroll itself (a fling moves it in the same frame), not at the next pre-draw. */
    @Test public void theSearchBarFollowsTheScrollAtOnce() {
        favouritesStep();
        onView(withId(R.id.wizard_fav_search)).check((v, missing) -> {
            if (missing != null) throw missing;
            View bar = (View) v.getParent();
            ScrollView page = (ScrollView) bar.getParent().getParent();
            page.scrollTo(0, bar.getTop() + bar.getHeight() / 2);
            assertTrue("fixture: the page scrolled past the bar's place", page.getScrollY() > bar.getTop());
            assertEquals("the bar stays at the top of the page as it scrolls (px)", page.getScrollY() - bar.getTop(), bar.getTranslationY(), 0.5f);
        });
    }

    /** lot-1205c point 4: with the keyboard open (edge to edge, Android 11+), Next and the page end above it. */
    @Test public void theKeyboardLeavesNextAboveIt() {
        favouritesStep();
        onView(withId(R.id.wizard_fav_search)).perform(click());
        View next = WidgetPanelKit.capture(R.id.wizard_next);
        SearchDefectFlow.ime(next, true);
        ViewConditionIdlingResource.await("Next above the keyboard", next, v -> {
            WindowInsets in = v.getRootWindowInsets();
            return in != null && WidgetPanelKit.bounds(v).bottom <= v.getRootView().getHeight() - in.getInsets(WindowInsets.Type.ime()).bottom
                    && !v.getRootView().isLayoutRequested();
        });
    }
}
