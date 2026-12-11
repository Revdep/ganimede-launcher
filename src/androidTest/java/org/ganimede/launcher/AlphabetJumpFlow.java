package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.util.DisplayMetrics;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ListAdapter;
import android.widget.ListView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.Wave;
import org.hamcrest.Matcher;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Issue 243 spec: a letter picked on the alphabet puts the first app row of its group at 20% of the display height; where
 * the list cannot scroll that far, it stops at its natural end.
 */
@RunWith(AndroidJUnit4.class)
public final class AlphabetJumpFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    /**
     * Rules 25-26: the user's own look (accent and alphabet letters both White 0xFFF0F0F0), the finger held on a letter in
     * the middle of the wave, saved as evidence while held; the picked letter's group sits at 20% under the held finger.
     */
    @Test
    public void heldLetterWithWhiteAccentOnWhiteLetters() throws Exception {
        ganimede.seed().putInt("accent", 0xFFF0F0F0).putInt("alpha_tint", 0xFFF0F0F0).commit();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            ListView list = openList();
            List<Integer> sections = sections(list);
            int k = middle(list, sections), header = sections.get(k);
            String letter = (String) list.getAdapter().getItem(header);
            float[] at = letterPoint((AlphabetView) WidgetPanelKit.capture(R.id.home_alphabet), k + 1);
            MotionEvent[] down = new MotionEvent[1];
            onView(withId(R.id.home_alphabet)).perform(finger("finger down and held on " + letter, ui -> {
                down[0] = MotionEvents.sendDown(ui, at, Press.FINGER.describePrecision()).down;
                assertNotNull("Espresso injected DOWN", down[0]);
            }));
            landed(list, header, letter);
            MediaGeometryFlow.screenshot("243-white-accent-held.png");
            assertAtOneFifth(list, header, letter);
            onView(withId(R.id.home_alphabet)).perform(finger("finger up from " + letter,
                    ui -> assertTrue("Espresso injected UP", MotionEvents.sendUp(ui, down[0], at))));
            down[0].recycle();
        }
    }

    @Test
    public void lastLetterLeavesTheListAtItsNaturalEnd() {
        ganimede.seed().commit();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            ListView list = openList();
            List<Integer> sections = sections(list);
            int k = sections.size() - 1, header = sections.get(k);
            String letter = scrubTo(list, k, header);

            onView(withId(R.id.app_list)).check((view, missing) -> {
                if (missing != null) throw missing;
                ListAdapter rows = list.getAdapter();
                assertEquals("fixture: the rows from " + letter + " down are shorter than the screen under 20%, so the list"
                        + " reaches its end", rows.getCount() - 1, list.getLastVisiblePosition());
                int bottom = list.getChildAt(list.getChildCount() - 1).getBottom(), end = list.getHeight() - list.getPaddingBottom();
                assertTrue("last row of the list: bottom " + bottom + " px, expected the list's end " + end + " (±1 px)",
                        Math.abs(bottom - end) <= 1);
                int top = screenTop(list, header + 1), display = displayHeight(view);
                assertTrue("first app row of " + letter + ": top on screen " + top + " px, at or below 0.2 x display height "
                        + display, top >= 0.2f * display - 1);
            });
        }
    }

    /**
     * Issue 259: a letter tapped on the Home's alphabet opens the list already at that letter: its first frame drawn shows the
     * rows it settles on, never the top of the list (the jump waited for a post, after a frame drawn at row 0).
     */
    @Test
    public void aLetterFromTheHomeDrawsTheListAtTheLetterFirst() {
        ganimede.seed().commit();
        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            WidgetPanelKit.awaitHomeFocus();
            AlphabetView alphabet = (AlphabetView) WidgetPanelKit.capture(R.id.home_alphabet);
            ViewConditionIdlingResource.await("the Home's alphabet shows its letters", alphabet, v -> v.isShown() && ((AlphabetView) v).count() > 2);
            ListView list = (ListView) WidgetPanelKit.capture(R.id.app_list);
            int k = middle(list, sections(list));
            float[] at = letterPoint(alphabet, k + 1);
            try (Drawn<Integer> drawn = new Drawn<>(list, () -> list.isShown() ? list.getFirstVisiblePosition() : -1)) {
                onView(withId(R.id.home_alphabet)).perform(WidgetPanelKit.clickAt(at[0], at[1]));
                int header = sections(list).get(k);
                String letter = (String) list.getAdapter().getItem(header);
                landed(list, header, letter);
                int[] settled = new int[1];
                onView(withId(R.id.app_list)).check((view, missing) -> {
                    if (missing != null) throw missing;
                    settled[0] = list.getFirstVisiblePosition();
                });
                assertTrue("fixture: the letter " + letter + " is far enough down to scroll the list", settled[0] > 0);
                assertEquals("first frame of the list after the tap on " + letter + " on the Home: its first row, expected the"
                        + " one it settles on at the letter, not the top of the list",
                        settled[0], (int) drawn.first("the A-Z list shown", p -> p >= 0));
            }
        }
    }

    /** The full A-Z list, opened as the existing flows do (the Home's accessibility action), laid out. */
    private static ListView openList() {
        FolderOutsideFavouritesFlow.openFullList();
        ViewConditionIdlingResource.await("the alphabet shows its letters over the list", WidgetPanelKit.capture(R.id.home_alphabet),
                v -> v.isShown() && ((AlphabetView) v).count() > 2);
        return (ListView) WidgetPanelKit.capture(R.id.app_list);
    }

    /** List positions of the section rows of the alphabet's letters: its rows after the star, the list's first section rows in order (Search.drawerRows). */
    private static List<Integer> sections(ListView list) {
        AlphabetView alphabet = (AlphabetView) WidgetPanelKit.capture(R.id.home_alphabet);
        List<Integer> sections = new ArrayList<>();
        onView(withId(R.id.app_list)).check((view, missing) -> {
            if (missing != null) throw missing;
            int letters = alphabet.count() - 1;
            ListAdapter rows = list.getAdapter();
            for (int p = 0; p < rows.getCount() && sections.size() < letters; p++)
                if (rows.getItem(p) instanceof String) sections.add(p);
            for (int p : sections)
                assertTrue("fixture: an app row follows the section of " + rows.getItem(p), rows.getItem(p + 1) instanceof Apps.Item);
        });
        return sections;
    }

    /** One scrub on the alphabet from its first letter toward letter k, then the list laid out. Espresso's swipe sends its last MOVE at 10/12 of the way (Swipe.interpolate), so it may stop a letter short: only the end-of-list case relies on it. */
    private static String scrubTo(ListView list, int k, int header) {
        AlphabetView alphabet = (AlphabetView) WidgetPanelKit.capture(R.id.home_alphabet);
        String letter = (String) list.getAdapter().getItem(header);
        onView(withId(R.id.home_alphabet)).perform(new GeneralSwipeAction(Swipe.SLOW,
                v -> letterPoint(alphabet, 1), v -> letterPoint(alphabet, k + 1), Press.FINGER));
        landed(list, header, letter);
        return letter;
    }

    /** The list laid out with the first app of the letter (section row header) on screen, an app row under the section. */
    private static void landed(ListView list, int header, String letter) {
        ViewConditionIdlingResource.await("the list laid out with the first app of " + letter, list, v ->
                !v.isLayoutRequested() && list.getFirstVisiblePosition() <= header + 1 && header + 1 <= list.getLastVisiblePosition());
        onView(withId(R.id.app_list)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the row under " + letter + " is an app row", R.id.app_entry,
                    list.getChildAt(header + 1 - list.getFirstVisiblePosition()).getId());
        });
    }

    /** The letter whose section row is nearest the middle of the list: rows to scroll on both sides. */
    private static int middle(ListView list, List<Integer> sections) {
        int k = 0, middle = list.getAdapter().getCount() / 2;
        for (int j = 1; j < sections.size(); j++)
            if (Math.abs(sections.get(j) - middle) < Math.abs(sections.get(k) - middle)) k = j;
        return k;
    }

    /** Spec: the first app row of the letter (section row header) has its top at 0.2 x display height (±1 px). */
    private static void assertAtOneFifth(ListView list, int header, String letter) {
        onView(withId(R.id.app_list)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("fixture: the list is not at its end, so it can place " + letter + " freely", !atEnd(list));
            int top = screenTop(list, header + 1), display = displayHeight(view);
            float want = 0.2f * display;
            assertTrue("first app row of " + letter + ": top on screen " + top + " px, expected 0.2 x display height "
                    + display + " = " + want + " (±1 px)", Math.abs(top - want) <= 1);
        });
    }

    /** One step of a touch, with Espresso's injection, as its own ViewAction: a finger held between two of them stays down. */
    private static ViewAction finger(String description, Consumer<UiController> step) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return description; }
            @Override public void perform(UiController ui, View view) { step.accept(ui); }
        };
    }

    /**
     * Screen point of the alphabet's row i (0 is the star): its centre, in the letters' column by the end edge. The row
     * step is Wave.geometry's for the view's rows, size and height, as AlphabetView maps a finger (Wave.index); top() is its own.
     */
    private static float[] letterPoint(AlphabetView alphabet, int i) {
        int[] at = new int[2];
        alphabet.getLocationOnScreen(at);
        DisplayMetrics m = alphabet.getResources().getDisplayMetrics();
        float step = Wave.geometry(alphabet.count(), alphabet.sizeSp * m.scaledDensity, alphabet.getHeight(), m.density)[1];
        int width = ((View) alphabet.getParent()).getWidth(); // the width AlphabetView measures its column from
        return new float[]{at[0] + width - Gestures.ALPHABET_ZONE_DP / 2f * m.density, at[1] + alphabet.top() + step * (i + 0.5f)};
    }

    private static boolean atEnd(ListView list) {
        return list.getLastVisiblePosition() == list.getAdapter().getCount() - 1
                && list.getChildAt(list.getChildCount() - 1).getBottom() <= list.getHeight() - list.getPaddingBottom();
    }

    private static int screenTop(ListView list, int position) {
        int[] at = new int[2];
        list.getChildAt(position - list.getFirstVisiblePosition()).getLocationOnScreen(at);
        return at[1];
    }

    private static int displayHeight(View view) {
        return view.getContext().getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds().height();
    }
}
