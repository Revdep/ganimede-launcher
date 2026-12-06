package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.pressKey;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withTagValue;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.sameInstance;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Instrumentation;
import android.view.KeyEvent;
import android.view.View;

import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.hamcrest.Matcher;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Issue 062: a value picked on a settings page is saved without building the page again (SettingsKit.put rebuilt it, and
 * TalkBack's and the keyboard's focus went with the old views). Picked from the keyboard, as a person without a touch screen
 * does: the row keeps the focus, the same row instance stays on the window and says it is the chosen one.
 */
@RunWith(AndroidJUnit4.class)
public final class SettingsKeepsPageFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    /** Cerca, "Motore di ricerca web": a radio row picked with Enter. */
    @Test
    public void aSearchEnginePickedKeepsItsRowAndTheFocus() throws Exception {
        assertTrue(ganimede.seed().commit());
        ganimede.openSettings();
        IconsCardFlow.tap(withId(R.id.settings_search));
        View before = WidgetPanelKit.capture(choice("DuckDuckGo")), picked = WidgetPanelKit.capture(choice("Brave Search"));
        keyboard(picked, () -> {
            focus(picked);
            ganimede.changes("engine", "Brave Search", () -> onView(sameInstance(picked)).perform(pressKey(KeyEvent.KEYCODE_ENTER)));
            onView(choice("Brave Search")).check((now, missing) -> {
                if (missing != null) throw missing;
                kept(picked, now);
            });
            assertFalse("DuckDuckGo still says it is chosen", checked(before));
        });
    }

    /** Benessere, "Ricordami di fare una pausa dopo": a tile of the strip picked with Enter. */
    @Test
    public void aBreakTimePickedKeepsItsTileAndTheFocus() throws Exception {
        assertTrue(ganimede.seed().commit());
        ganimede.openSettings();
        IconsCardFlow.tap(withId(R.id.settings_wellbeing));
        List<View> tiles = WidgetPanelKit.descendantsWithId((View) WidgetPanelKit.capture(R.id.settings_breaker_apps).getParent(), R.id.settings_tile);
        assertEquals("10, 15, 30, 45 min and 1 hour", 5, tiles.size());
        View before = tiles.get(1), picked = tiles.get(2); // 15 min, the default; 30 min
        assertTrue("15 min is the chosen tile at first", checked(before));
        keyboard(picked, () -> {
            focus(picked);
            ganimede.changes("breaker_min", 30, () -> onView(sameInstance(picked)).perform(pressKey(KeyEvent.KEYCODE_ENTER)));
            onView(withId(R.id.settings_breaker_apps)).check((row, missing) -> {
                if (missing != null) throw missing;
                List<View> now = WidgetPanelKit.descendantsWithId((View) row.getParent(), R.id.settings_tile);
                kept(picked, now.get(2));
            });
            assertFalse("15 min still says it is chosen", checked(before));
        });
    }

    /** The row picked is the one on the page now, still attached, focused and checked. */
    private static void kept(View picked, View now) {
        assertTrue("the page was built again: the view picked left the window", picked.isAttachedToWindow());
        assertSame("the page was built again: another view stands for the one picked", picked, now);
        assertTrue("the keyboard focus left the view picked", picked.isFocused());
        assertTrue("the view picked does not say it is chosen", picked.createAccessibilityNodeInfo().isChecked());
    }

    /** What TalkBack reads of a choice: checked or not (from the test's thread). */
    private static boolean checked(View choice) {
        boolean[] on = new boolean[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> on[0] = choice.createAccessibilityNodeInfo().isChecked());
        return on[0];
    }

    /** Out of touch mode, as with a keyboard or a D-pad, for {@code steps}; touch mode again after. */
    private static void keyboard(View page, ThrowingRunnable steps) throws Exception {
        Instrumentation in = InstrumentationRegistry.getInstrumentation();
        in.setInTouchMode(false);
        try {
            ViewConditionIdlingResource.await("the window never left touch mode", page, v -> !v.isInTouchMode());
            steps.run();
        } finally {
            in.setInTouchMode(true);
        }
    }

    /** The keyboard focus on that view, scrolled to as a focus move does. */
    private static void focus(View target) {
        onView(sameInstance(target)).perform(new ViewAction() {
            @Override public Matcher<View> getConstraints() { return is(target); }
            @Override public String getDescription() { return "give the keyboard focus"; }
            @Override public void perform(UiController ui, View view) {
                assertTrue("the view takes no keyboard focus", view.requestFocus());
                ui.loopMainThreadUntilIdle();
            }
        });
        onView(sameInstance(target)).check((v, missing) -> {
            if (missing != null) throw missing;
            assertTrue("focused before the key", v.isFocused() && isDisplayed().matches(v));
        });
    }

    private static Matcher<View> choice(String value) {
        return allOf(withId(R.id.settings_choice), withTagValue(is((Object) value)));
    }

    private interface ThrowingRunnable { void run() throws Exception; }
}
