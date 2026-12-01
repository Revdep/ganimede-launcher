package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.CoordinatesProvider;
import androidx.test.espresso.action.GeneralClickAction;
import androidx.test.espresso.action.Tap;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/** Step 4: long-press edit mode of the widget panel: remove with confirmation, height handle, edge drop, TalkBack. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class WidgetEditFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final WidgetPanelKit kit = new WidgetPanelKit();
    private ActivityScenario<Activity> home;
    /** The DOWN of a gesture left open between two actions: a long-press needs the finger down while the app reacts. */
    private MotionEvent finger;
    /** Set before open(): a panel colour opposite to the theme's. */
    private boolean oppositePanel;

    @After
    public void releaseWidgets() {
        if (home != null) home.close();
        kit.close();
    }

    @Test
    public void longPressShowsTheRemoveButtonAndTheHandleOfThatWidgetOnly() {
        List<Integer> ids = open(2);
        onView(withId(R.id.widget_panel_remove)).check(doesNotExist());
        onView(widget(ids.get(0))).perform(longClick());
        onView(withId(R.id.widget_panel_remove)).check(matches(isDisplayed()));
        onView(withId(R.id.widget_panel_handle)).check(matches(isDisplayed()));
        onView(allOf(withId(R.id.widget_panel_remove), isInCell(ids.get(0)))).check(matches(isDisplayed()));
        onView(allOf(withId(R.id.widget_panel_handle), isInCell(ids.get(0)))).check(matches(isDisplayed()));
    }

    @Test
    public void removeAsksFirstCancelKeepsTheWidgetConfirmRemovesItAndFreesItsId() {
        List<Integer> ids = open(2);
        String stack = ganimede.prefs().getString("stack", null);
        onView(widget(ids.get(0))).perform(longClick());

        onView(withId(R.id.widget_panel_remove)).perform(click());
        onView(withId(R.id.ask_negative)).perform(click());
        assertEquals("Cancel removed something", stack, ganimede.prefs().getString("stack", null));
        onView(widget(ids.get(0))).check(matches(isDisplayed()));

        onView(withId(R.id.widget_panel_remove)).perform(click());
        onView(withId(R.id.ask_positive)).perform(click());
        assertEquals("Confirm did not take the widget off the stack", String.valueOf(ids.get(1)),
                ganimede.prefs().getString("stack", null));
        onView(widget(ids.get(0))).check(doesNotExist());
        assertNull("the removed widget's id was not freed",
                AppWidgetManager.getInstance(app).getAppWidgetInfo(ids.get(0)));
    }

    @Test
    public void handleChangesTheHeightInFourDpStepsAndReleaseSavesIt() {
        int id = open(1).get(0);
        int natural = heightDp(id);
        onView(widget(id)).perform(longClick());

        onView(withId(R.id.widget_panel_handle)).perform(drag(0, 41 * density()));
        int expected = step(natural + 41);
        assertEquals("the saved height", id + ":" + expected, ganimede.prefs().getString("stack", null));
        assertEquals("the height on screen", expected, heightDp(id));
    }

    @Test
    public void handleStopsAtTheBottomOfThePage() {
        int id = open(1).get(0);
        onView(widget(id)).perform(longClick());

        onView(withId(R.id.widget_panel_handle)).perform(new GeneralSwipeAction(Swipe.FAST,
                GeneralLocationOf.view(), GeneralLocationOf.screenBottom(), Press.FINGER));
        View hosted = WidgetPanelKit.capture(R.id.widget_panel_widget);
        onView(withId(R.id.widget_panel_content)).check((content, missing) -> {
            if (missing != null) throw missing;
            int bottom = (int) (content.getHeight() / density());
            assertEquals("the saved height stops at the page bottom", id + ":" + bottom,
                    ganimede.prefs().getString("stack", null));
            assertTrue("the widget is cut by its page", bounds(hosted).bottom <= bounds(content).bottom);
        });
    }

    @Test
    public void draggingTheWidgetToTheRightEdgeMakesANewPageForIt() {
        List<Integer> ids = open(2);
        onView(widget(ids.get(0))).perform(pressAndHold());
        View first = WidgetPanelKit.capture(R.id.widget_panel_carousel);
        ViewConditionIdlingResource.await("the long-press edit mode", first, v -> v.findViewById(R.id.widget_panel_remove) != null);
        onView(widget(ids.get(0))).perform(dragHeldToTheRightEdge());
        WidgetPanelKit.awaitOrFail("the new page", WidgetPanelKit.capture(R.id.widget_panel_carousel),
                carousel -> carousel.isAttachedToWindow() && WidgetPanelKit.pages(carousel).size() == 2,
                carousel -> "stack " + ganimede.prefs().getString("stack", null));

        assertEquals("the dragged widget did not get its own page", ids.get(1) + "|" + ids.get(0),
                ganimede.prefs().getString("stack", null));
    }

    @Test
    public void aShortTouchInThePaddingBesideAWidgetDoesNotStartEditing() {
        open(1);
        onView(withId(R.id.widget_panel_content)).perform(new GeneralClickAction(Tap.SINGLE, besideTheFirstWidget(),
                Press.FINGER, InputDevice.SOURCE_UNKNOWN, MotionEvent.BUTTON_PRIMARY));
        WidgetPanelKit.awaitLongPressTimeout();
        onView(withId(R.id.widget_panel_remove)).check(doesNotExist());
    }

    @Test
    public void aPageSwipeStartedInThePaddingBesideAWidgetDoesNotStartEditing() {
        open(2);
        onView(withId(R.id.widget_panel_content)).perform(new GeneralSwipeAction(Swipe.FAST, besideTheFirstWidget(),
                view -> new float[]{3 * view.getResources().getDisplayMetrics().density, bounds(view).centerY()}, Press.FINGER));
        WidgetPanelKit.awaitLongPressTimeout();
        onView(withId(R.id.widget_panel_remove)).check(doesNotExist());
    }

    /** A point of the content's own padding level with the first widget: the touch lands on the content, not on the widget. */
    private static CoordinatesProvider besideTheFirstWidget() {
        return content -> {
            ViewGroup group = (ViewGroup) content;
            View first = group.getChildAt(0);
            Rect b = bounds(content);
            float edge = 10 * content.getResources().getDisplayMetrics().density;
            return new float[]{b.left + edge, b.top + first.getTop() + first.getHeight() / 2f};
        };
    }

    @Test
    public void aCancelledHandleDragRestoresTheHeightAndSavesNothing() {
        int id = open(1).get(0);
        int natural = heightDp(id);
        String stack = ganimede.prefs().getString("stack", null);
        onView(widget(id)).perform(longClick());

        onView(withId(R.id.widget_panel_handle)).perform(dragThenCancel(41 * density()));
        assertEquals("the height on screen after the cancel", natural, heightDp(id));
        assertEquals("the cancel saved a height", stack, ganimede.prefs().getString("stack", null));
    }

    @Test
    public void backLeavesEditingFirstAndTheSecondBackClosesThePanel() {
        int id = open(1).get(0);
        View panel = WidgetPanelKit.capture(R.id.widget_panel);
        onView(widget(id)).perform(longClick());

        pressBack();
        WidgetPanelKit.awaitOrFail("back in edit mode", panel,
                v -> !v.isAttachedToWindow() || v.findViewById(R.id.widget_panel_remove) == null,
                v -> "still editing");
        assertTrue("the first Back closed the panel instead of leaving the edit mode", panel.isAttachedToWindow());
        onView(withId(R.id.widget_panel_remove)).check(doesNotExist());

        pressBack();
        ViewConditionIdlingResource.await("the panel closing", panel, v -> !v.isAttachedToWindow());
    }

    @Test
    public void theRemoveButtonIsAtLeast48dpToPress() {
        int id = open(1).get(0);
        onView(widget(id)).perform(longClick());

        onView(withId(R.id.widget_panel_remove)).check((remove, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the remove button is smaller than 48 dp: " + remove.getWidth() / density() + " x " + remove.getHeight() / density(),
                    remove.getWidth() >= 48 * density() - 1 && remove.getHeight() >= 48 * density() - 1);
        });
    }

    @Test
    public void theRemoveButtonIsAGlyphInThePanelTextColour() {
        oppositePanel = true;
        int id = open(1).get(0);
        onView(widget(id)).perform(longClick());

        onView(withId(R.id.widget_panel_remove)).check((remove, missing) -> {
            if (missing != null) throw missing;
            Glyph glyph = WidgetPanelKit.glyphOf(remove);
            assertNotNull("the remove button draws a Glyph, not a text mark", glyph);
            assertFalse("the remove button also has text", remove instanceof TextView t && t.getText().length() > 0);
            int title = ((TextView) WidgetPanelKit.capture(R.id.widget_panel_title)).getCurrentTextColor() & 0xFFFFFF;
            assertEquals("the glyph is not in the panel's text colour", title, WidgetPanelKit.glyphColor(glyph));
        });
    }

    @Test
    public void theHeightHandleIsAtLeast48dpToGrab() {
        int id = open(1).get(0);
        onView(widget(id)).perform(longClick());

        onView(withId(R.id.widget_panel_handle)).check((handle, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the handle is shorter than 48 dp: " + handle.getHeight() / density(), handle.getHeight() >= 48 * density() - 1);
        });
    }

    @Test
    public void talkBackActionsGrowShrinkAndMoveToTheNextPage() {
        List<Integer> ids = open(2);
        int natural = heightDp(ids.get(0));
        onView(cell(ids.get(0))).check((cell, missing) -> {
            if (missing != null) throw missing;
            List<Integer> actions = new ArrayList<>();
            for (AccessibilityNodeInfo.AccessibilityAction a : cell.createAccessibilityNodeInfo().getActionList())
                actions.add(a.getId());
            assertTrue("Grow", actions.contains(R.id.action_grow));
            assertTrue("Shrink", actions.contains(R.id.action_shrink));
            assertTrue("Move to the next page", actions.contains(R.id.action_move_later));
        });

        onView(cell(ids.get(0))).perform(accessibility(R.id.action_grow));
        int grown = step(natural + 4), shrunk = step(step(grown - 4) - 4);
        assertEquals("Grow", ids.get(0) + ":" + grown + "," + ids.get(1), ganimede.prefs().getString("stack", null));
        onView(cell(ids.get(0))).perform(accessibility(R.id.action_shrink), accessibility(R.id.action_shrink));
        assertEquals("Shrink", ids.get(0) + ":" + shrunk + "," + ids.get(1), ganimede.prefs().getString("stack", null));
        onView(cell(ids.get(0))).perform(accessibility(R.id.action_move_later));
        assertEquals("Move to the next page", ids.get(1) + "|" + ids.get(0) + ":" + shrunk,
                ganimede.prefs().getString("stack", null));
    }

    @Test
    public void aWidgetCellIsOneTalkBackStopNamedAfterItsProvider() {
        int id = open(1).get(0);
        String label = String.valueOf(AppWidgetManager.getInstance(app).getAppWidgetInfo(id).loadLabel(app.getPackageManager()));

        onView(cell(id)).check((cell, missing) -> {
            if (missing != null) throw missing;
            assertTrue("TalkBack cannot land on the cell, so Taller, Shorter and Move are out of reach", cell.isScreenReaderFocusable());
            assertEquals("the cell is named after its provider", label, String.valueOf(cell.getContentDescription()));
        });
    }

    @Test
    public void aWidgetCellHasARemoveActionForTalkBackWithTheSameConfirmation() {
        int id = open(1).get(0);
        int remove = WidgetPanelKit.idNamed("action_remove_widget");
        assertTrue("the app has no 'remove widget' accessibility action id", remove != 0);

        onView(cell(id)).check((cell, missing) -> {
            if (missing != null) throw missing;
            List<Integer> actions = new ArrayList<>();
            for (AccessibilityNodeInfo.AccessibilityAction a : cell.createAccessibilityNodeInfo().getActionList()) actions.add(a.getId());
            assertTrue("no remove action", actions.contains(remove));
        });
        onView(cell(id)).perform(accessibility(remove));
        onView(withId(R.id.ask_positive)).perform(click()); // the same confirmation as the button
        assertEquals("the confirmed action did not take the widget off", "", ganimede.prefs().getString("stack", null));
    }

    // ---- the panel with real Clock Stopwatch widgets

    private List<Integer> open(int count) {
        List<Integer> ids = kit.stopwatches(count);
        List<String> stored = new ArrayList<>();
        for (int id : ids) stored.add(String.valueOf(id));
        ganimede.seed().putString("fav", "").putString("stack", String.join(",", stored)).putInt("panel_bg",
                oppositePanel ? WidgetPanelKit.panelColourOppositeToTheTheme() : 0).putInt("panel_alpha", 100).commit();
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();
        return ids;
    }

    // ---- views, gestures, actions

    private static Matcher<View> widget(int appWidgetId) { return WidgetPanelKit.widget(appWidgetId); }

    private static Matcher<View> cell(int appWidgetId) { return WidgetPanelKit.cell(appWidgetId); }

    private static Matcher<View> isInCell(int appWidgetId) {
        return androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA(cell(appWidgetId));
    }

    private int heightDp(int appWidgetId) {
        int[] px = new int[1];
        onView(widget(appWidgetId)).check((view, missing) -> {
            if (missing != null) throw missing;
            px[0] = view.getHeight();
        });
        return Math.round(px[0] / density());
    }

    /** A height on the 4 dp grid. */
    private static int step(int dp) { return Math.round(dp / 4f) * 4; }

    private float density() { return app.getResources().getDisplayMetrics().density; }

    /** Moves the finger from the view's centre by (dx, dy) pixels. */
    private static ViewAction drag(float dx, float dy) {
        CoordinatesProvider to = view -> {
            Rect b = bounds(view);
            return new float[]{b.centerX() + dx, b.centerY() + dy};
        };
        return new GeneralSwipeAction(Swipe.SLOW, GeneralLocationOf.view(), to, Press.FINGER);
    }

    /** Puts the finger down on the widget and leaves it there. */
    private ViewAction pressAndHold() {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "finger down and held"; }
            @Override public void perform(UiController ui, View view) {
                finger = MotionEvents.sendDown(ui, GeneralLocationOf.view().calculateCoordinates(view), Press.FINGER.describePrecision()).down;
            }
        };
    }

    /** Carries the held finger, in steps, to the right edge of the screen and lifts it there. */
    private ViewAction dragHeldToTheRightEdge() {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "drag the held finger to the right edge"; }
            @Override public void perform(UiController ui, View view) {
                float[] from = GeneralLocationOf.view().calculateCoordinates(view);
                float[] to = {view.getRootView().getWidth() - 2, from[1]};
                int steps = 12;
                for (int i = 1; i <= steps; i++) {
                    assertTrue("the move was not injected", MotionEvents.sendMovement(ui, finger,
                            new float[]{from[0] + (to[0] - from[0]) * i / steps, from[1]}));
                    ui.loopMainThreadUntilIdle();
                }
                assertTrue("the lift was not injected", MotionEvents.sendUp(ui, finger, to));
            }
        };
    }

    /** Down on the handle, moves it by dy pixels, then the system cancels the gesture (a swipe from the edge takes it). */
    private static ViewAction dragThenCancel(float dy) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "handle drag, then cancel"; }
            @Override public void perform(UiController ui, View view) {
                long t = SystemClock.uptimeMillis();
                for (int[] step : new int[][]{{MotionEvent.ACTION_DOWN, 0}, {MotionEvent.ACTION_MOVE, 1}, {MotionEvent.ACTION_CANCEL, 1}}) {
                    MotionEvent e = MotionEvent.obtain(t, t, step[0], 0, step[1] * dy, 0);
                    view.dispatchTouchEvent(e);
                    e.recycle();
                }
            }
        };
    }

    private static ViewAction accessibility(int action) { return WidgetPanelKit.accessibility(action); }

    private static Rect bounds(View view) { return WidgetPanelKit.bounds(view); }

    /** Swipe end points that depend on the view or the screen. */
    private static final class GeneralLocationOf {
        static CoordinatesProvider view() {
            return v -> {
                Rect b = bounds(v);
                return new float[]{b.centerX(), b.centerY()};
            };
        }

        static CoordinatesProvider screenBottom() {
            return v -> new float[]{bounds(v).centerX(), v.getRootView().getHeight() - 120}; // above the system gesture zone
        }
    }
}
