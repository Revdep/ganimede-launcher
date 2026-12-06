package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.action.ViewActions.swipeDown;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Rect;
import android.view.TouchDelegate;
import android.view.View;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.FixMethodOrder;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/** Issue 196, approved spec 1-10. Orchestrator + GanimedeRule give each test clean data.
 * First reproduction: SEED194 + fab=true, right at .9, popup, colour (no private image).
 * All targets are real view ids; gestures are Espresso actions and waits use the existing event-driven IdlingResource.
 */
@RunWith(AndroidJUnit4.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public final class ButtonFaderLayoutFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private static final int[] KEYS = {R.id.magnet_size_plus, R.id.magnet_size_minus,
            R.id.settings_position_up, R.id.settings_position_down, R.id.settings_position_left,
            R.id.settings_position_right, R.id.settings_position_reset};

    @Test public void a00_theUsersButtonPageIsPreviewLeftControlsRight() throws Exception {
        open();
        View preview = WidgetPanelKit.capture(R.id.settings_preview), rail = WidgetPanelKit.capture(R.id.button_rail);
        float dp = density(preview);
        Rect p = WidgetPanelKit.bounds(preview), r = WidgetPanelKit.bounds(rail), window = WidgetPanelKit.bounds(preview.getRootView());
        assertTrue("preview starts within 16 dp of the left edge: " + p, p.left >= window.left && p.left - window.left <= 16 * dp + 1);
        assertEquals("preview width = min(268, window - 144) dp", Math.min(268 * dp, window.width() - 144 * dp), p.width(), dp);
        assertTrue("96 dp column lies to the right of the preview", r.left >= p.right - 1);
        assertEquals("column width", 96 * dp, r.width(), dp);
        assertEquals("preview and column share their top", p.top, r.top, 1);
        assertEquals("preview and column have the same height", p.height(), r.height(), 1);
        for (int id : KEYS) assertTrue("every control is inside the column", r.contains(WidgetPanelKit.bounds(WidgetPanelKit.capture(id))));
        onView(withId(R.id.settings_button_icons_1)).check(doesNotExist());
        onView(withId(R.id.settings_button_tap)).check(doesNotExist());
        onView(withId(R.id.settings_reset)).check(matches(not(isDisplayed())));
        TextView hint = (TextView) WidgetPanelKit.capture(R.id.button_hint);
        assertEquals("the page explains edge snapping", "Trascina il pulsante o usa le frecce: si aggancia al bordo sinistro o destro, come sulla Home.", hint.getText().toString());
        assertEquals("user's existing size", 60 * dp, button().getWidth(), 1);
        assertFalse("user's right edge", ganimede.prefs().getBoolean("fab_left", true));
        assertEquals(.9f, ganimede.prefs().getFloat("fab_y", -1), .00001f);
        assertEquals("popup", ganimede.prefs().getString("fab_tap", null));
        assertEquals("colour", ganimede.prefs().getString("fab_icon", null));
        assertAnchored(false);
        Rect outline = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.magnet_outline));
        Rect handle = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.magnet_handle));
        assertEquals("size dot at the selected button's top left", outline.left, handle.exactCenterX(), dp);
        assertEquals("size dot at the selected button's top left", outline.top, handle.exactCenterY(), dp);
    }

    @Test public void sizePlusMinusRepeatsAndMatchesHome() throws Exception {
        open();
        press(R.id.magnet_size_plus);
        assertEquals("60 + 4", 64, ganimede.prefs().getInt("fab_size", -1));
        assertEquals("preview draws 64 dp", 64 * density(button()), button().getWidth(), 1);
        press(R.id.magnet_size_minus);
        assertEquals("64 - 4", 60, ganimede.prefs().getInt("fab_size", -1));
        onView(withId(R.id.magnet_size_plus)).perform(SettingsPress.repeat());
        ready();
        int size = ganimede.prefs().getInt("fab_size", -1);
        assertTrue("holding + repeats four-dp steps, clamped to 80", size >= 68 && size <= 80 && (size - 60) % 4 == 0);
        assertEquals("preview uses the saved size", size * density(button()), button().getWidth(), 1);
        ganimede.pressHome();
        View home = WidgetPanelKit.capture(R.id.ganimede_button);
        ViewConditionIdlingResource.await("Home button size laid out", home, v -> v.isShown() && v.isLaidOut() && !v.getRootView().isLayoutRequested());
        assertEquals("Home uses the same saved dp size", size * density(home), home.getWidth(), 1);
        assertEquals("button remains round", home.getWidth(), home.getHeight());
    }

    // The pull arithmetic moved to ButtonGeometryTest; rendering the saved result still needs Android.
    @Test public void previewDrawsTheSizeSavedByAPull() throws Exception {
        ButtonEditorKit.seed(ganimede);
        ganimede.prefs().edit().putInt("fab_size", 76).commit();
        ButtonEditorKit.open(ganimede);
        ready();
        assertEquals("preview draws the saved result of a 16 dp upward pull", 76 * density(button()), button().getWidth(), 1);
    }

    @Test public void homeSmallButtonsKeepFortyEightDpTouchTargets() throws Exception {
        ButtonEditorKit.seed(ganimede);
        ganimede.prefs().edit().putInt("fab_size", 40).commit();
        ganimede.launchHome();
        for (int size : new int[]{40, 44, 60, 80}) {
            for (boolean left : new boolean[]{true, false}) {
                ganimede.prefs().edit().putInt("fab_size", size).putBoolean("fab_left", left).putFloat("fab_y", .5f).commit();
                View home = WidgetPanelKit.capture(R.id.ganimede_button);
                ViewConditionIdlingResource.await("Home button laid out after resizing/moving", home,
                        v -> v.isShown() && v.isLaidOut() && !v.getRootView().isLayoutRequested()
                                && Math.abs(v.getWidth() - size * density(v)) <= 1);
                onView(withId(R.id.ganimede_button)).check((view, missing) -> {
                    if (missing != null) throw missing;
                    float minimum = 48 * density(view);
                    if (view.getWidth() >= minimum - 1 && view.getHeight() >= minimum - 1) return;
                    Rect drawn = new Rect();
                    view.getHitRect(drawn);
                    View parent = (View) view.getParent();
                    TouchDelegate delegate = parent.getTouchDelegate();
                    assertTrue("a " + size + " dp Home button needs an extended touch target", delegate != null);
                    android.view.accessibility.AccessibilityNodeInfo.TouchDelegateInfo info = delegate.getTouchDelegateInfo();
                    boolean whole = false;
                    for (int i = 0; i < info.getRegionCount(); i++) {
                        Rect target = info.getRegionAt(i).getBounds();
                        whole |= target.contains(drawn) && target.width() >= minimum - 1 && target.height() >= minimum - 1
                                && new Rect(0, 0, parent.getWidth(), parent.getHeight()).contains(target);
                    }
                    assertTrue("the registered target contains the drawn button and at least 48 x 48 dp", whole);
                });
            }
        }
    }

    @Test public void sizeDotTargetStaysWholeAtThePreviewEdges() throws Exception {
        open();
        for (boolean left : new boolean[]{true, false}) for (float y : new float[]{0, 1}) {
            ganimede.prefs().edit().putBoolean("fab_left", left).putFloat("fab_y", y).commit();
            ready();
            View previewView = WidgetPanelKit.capture(R.id.settings_preview);
            onView(withId(R.id.magnet_handle)).check((view, missing) -> {
                if (missing != null) throw missing;
                Rect target = PreviewFrame.bounds(view), visible = new Rect();
                float[] frame = PreviewFrame.frame(previewView);
                Rect preview = new Rect(Math.round(frame[0]), Math.round(frame[1]),
                        Math.round(frame[0] + frame[2]), Math.round(frame[1] + frame[3]));
                assertTrue("the whole handle target stays in the phone preview: " + target + " in " + preview, preview.contains(target));
                assertEquals("handle width remains 48 screen dp", 48 * density(view), target.width(), 2);
                assertEquals("handle height remains 48 screen dp", 48 * density(view), target.height(), 2);
                assertTrue("handle has visible bounds", view.getGlobalVisibleRect(visible));
                assertTrue("ancestors do not clip the handle", visible.contains(target));
            });
        }
    }

    @Test public void arrowsMoveTheButtonAndRepeat() throws Exception {
        open();
        View before = button();
        float startY = before.getY(), dp = density(before);
        float free = ((View) before.getParent()).getHeight() - before.getHeight();
        // Measured free height: one up subtracts exactly 4 dp, then stores that top / free height.
        press(R.id.settings_position_up);
        assertEquals("up moves four Home dp in the preview's virtual room", startY - 4 * dp, button().getY(), 1);
        assertEquals("saved fraction follows the drawn top", (startY - 4 * dp) / free, ganimede.prefs().getFloat("fab_y", -1), .00001f);
        press(R.id.settings_position_down);
        assertEquals("down moves four dp", startY, button().getY(), 1);
        press(R.id.settings_position_left);
        assertTrue("left snaps to the left edge", ganimede.prefs().getBoolean("fab_left", false));
        assertEquals("left does not change y", startY, button().getY(), 1);
        assertAnchored(true);
        press(R.id.settings_position_right);
        assertAnchored(false);
        onView(withId(R.id.settings_position_up)).perform(SettingsPress.repeat());
        ready();
        assertTrue("holding up repeats more than one 4 dp move", button().getY() <= startY - 8 * dp + 1);
        float fraction = ganimede.prefs().getFloat("fab_y", -1);
        ganimede.pressHome();
        View home = WidgetPanelKit.capture(R.id.ganimede_button);
        ViewConditionIdlingResource.await("Home anchor laid out", home, v -> v.isShown() && v.isLaidOut() && !v.getRootView().isLayoutRequested());
        assertEquals("Home and preview apply the same saved fraction", fraction,
                home.getY() / (((View) home.getParent()).getHeight() - home.getHeight()), .00001f);
        assertEquals("Home uses the same right edge", ((View) home.getParent()).getWidth() - home.getWidth() - 16 * density(home), home.getX(), 1);
    }

    @Test public void restorePutsItBottomRight() throws Exception {
        open();
        press(R.id.settings_position_left);
        press(R.id.settings_position_up);
        press(R.id.settings_position_reset);
        assertFalse("reset removes the saved side", ganimede.prefs().contains("fab_left"));
        assertFalse("reset removes the saved fraction", ganimede.prefs().contains("fab_y"));
        View b = button(), room = (View) b.getParent();
        // Existing first placement: right margin 28 dp, bottom margin 36 dp.
        assertEquals("initial right margin", room.getWidth() - b.getWidth() - 28 * density(b), b.getX(), 1);
        assertEquals("initial bottom margin", room.getHeight() - b.getHeight() - 36 * density(b), b.getY(), 1);
        assertEquals("reset does not change the icon", "colour", ganimede.prefs().getString("fab_icon", null));
    }

    @Test public void moreSheetHasFourEqualTilesInOneRowAndFourGestures() throws Exception {
        open();
        ButtonEditorKit.more();
        assertEquals("sheet title uses the button's name", "Pulsante Ganimede", ((TextView) WidgetPanelKit.capture(R.id.menu_sheet_title)).getText().toString());
        onView(withId(R.id.settings_button_icon_title)).check(matches(isDisplayed()));
        View sheet = WidgetPanelKit.capture(R.id.menu_sheet);
        List<View> tiles = WidgetPanelKit.descendantsWithId(sheet, R.id.settings_tile);
        assertEquals("exactly the existing four icon choices", 4, tiles.size());
        String[] names = {"Predefinita", "Grigia", "Colori", "Immagine personale…"};
        Rect first = WidgetPanelKit.bounds(tiles.get(0)), sheetBounds = WidgetPanelKit.bounds(sheet);
        View row = WidgetPanelKit.capture(R.id.settings_button_icons_1);
        for (int i = 0; i < tiles.size(); i++) {
            View tile = WidgetPanelKit.capture(IconsCardFlow.tileAt(R.id.settings_button_icons_1, i));
            assertEquals("every icon belongs to the single real row", row, tile.getParent());
            onView(IconsCardFlow.tileAt(R.id.settings_button_icons_1, i)).check(matches(isDisplayed()));
            Rect b = WidgetPanelKit.bounds(tile);
            assertTrue("all four tiles fit without horizontal scrolling", b.left >= sheetBounds.left && b.right <= sheetBounds.right);
            assertEquals("all four tiles in one row", first.top, b.top, 1);
            assertEquals("all four tiles have equal width", first.width(), b.width(), 1);
            if (i > 0) assertTrue("tiles do not overlap", WidgetPanelKit.bounds(tiles.get(i - 1)).right <= b.left);
            assertEquals("existing accessible icon name", "Icona del pulsante: " + names[i], String.valueOf(tile.getContentDescription()));
            List<TextView> labels = WidgetPanelKit.descendants(tile, TextView.class);
            TextView label = labels.get(labels.size() - 1);
            assertEquals("labels are 12 sp", 12, label.getTextSize() / label.getResources().getDisplayMetrics().scaledDensity, .1f);
            assertTrue("full label retained", label.getText().toString().contains(names[i]));
            assertTrue("no clipped label", label.getLayout() != null && label.getLayout().getHeight() <= label.getHeight() - label.getCompoundPaddingTop() - label.getCompoundPaddingBottom());
            for (int line = 0; line < label.getLineCount(); line++) assertEquals("no truncated text", 0, label.getLayout().getEllipsisCount(line));
            if (i == 3) assertEquals("personal image label takes two lines", 2, label.getLineCount());
        }
        int previous = first.bottom;
        View tapRow = WidgetPanelKit.capture(R.id.settings_button_tap);
        assertTrue("popup summary keeps the button's name", WidgetPanelKit.descendants(tapRow, TextView.class).stream()
                .anyMatch(v -> v.getText().toString().equals("Apri il pop-up del pulsante")));
        for (TextView text : WidgetPanelKit.descendants(sheet, TextView.class))
            assertFalse("this page never calls the button a folder", text.getText().toString().toLowerCase(java.util.Locale.ROOT).contains("cartella"));
        for (int id : new int[]{R.id.settings_button_tap, R.id.settings_button_double, R.id.settings_button_triple, R.id.settings_button_long}) {
            Rect b = WidgetPanelKit.bounds(WidgetPanelKit.capture(id));
            assertTrue("gesture rows follow the icons and each other", b.top >= previous);
            previous = b.bottom;
        }
        for (int id : new int[]{R.id.settings_button_tap, R.id.settings_button_double, R.id.settings_button_triple, R.id.settings_button_long})
            onView(withId(id)).perform(scrollTo()).check(matches(isDisplayed()));
        // Existing gesture action chooser is still reachable inside More.
        onView(withId(R.id.settings_button_double)).perform(scrollTo(), click());
        WidgetPanelKit.tapInSheet(R.id.settings_action_popup);
        assertEquals("same gesture action as before", "popup", ganimede.prefs().getString("fab_double", null));
    }

    @Test public void sheetClosesWithBackSwipeAndOutsideTap() throws Exception {
        open();
        ButtonEditorKit.more();
        pressBack();
        SettingsPress.awaitReady(withId(R.id.button_more));
        onView(withId(R.id.menu_sheet)).check(doesNotExist());
        ButtonEditorKit.more();
        onView(withId(R.id.menu_sheet)).perform(swipeDown());
        SettingsPress.awaitReady(withId(R.id.button_more));
        onView(withId(R.id.menu_sheet)).check(doesNotExist());
        ButtonEditorKit.more();
        // The real backdrop, between the system bars and the panel, receives the tap.
        View sheet = WidgetPanelKit.capture(R.id.menu_sheet);
        onView(withId(R.id.menu_sheet_scrim)).perform(WidgetPanelKit.tapAboveSheet(sheet));
        SettingsPress.awaitReady(withId(R.id.button_more));
        onView(withId(R.id.menu_sheet)).check(doesNotExist());
    }

    @Test public void switchedOffTheColumnIsOffAndTheButtonHidden() throws Exception {
        open();
        Map<String, ?> before = new HashMap<>(ganimede.prefs().getAll());
        onView(withId(R.id.settings_button_toggle)).perform(scrollTo(), click());
        ready();
        assertFalse(ganimede.prefs().getBoolean("fab", true));
        onView(withId(R.id.settings_preview_button)).check(matches(not(isDisplayed())));
        onView(withId(R.id.magnet_handle)).check(matches(not(isDisplayed())));
        for (int id : KEYS) onView(withId(id)).check(matches(not(isEnabled())));
        assertEquals("switching off preserves the position", before.get("fab_y"), ganimede.prefs().getAll().get("fab_y"));
        assertEquals("switching off preserves the side", before.get("fab_left"), ganimede.prefs().getAll().get("fab_left"));
        assertEquals("no size when switched off", "–", ((TextView) WidgetPanelKit.capture(R.id.magnet_size_value)).getText().toString());
        assertTrue("position also shows an unavailable value", ((TextView) WidgetPanelKit.capture(R.id.settings_position_value)).getText().toString().contains("–"));
        onView(withId(R.id.settings_undo)).perform(click());
        ready();
        onView(withId(R.id.settings_preview_button)).check(matches(isDisplayed()));
        for (int id : KEYS) onView(withId(id)).check(matches(isEnabled()));
        assertEquals("Undo restores visibility and position", before.get("fab_y"), ganimede.prefs().getAll().get("fab_y"));
    }

    @Test public void undoTakesBackAMoveAndSize() throws Exception {
        open();
        press(R.id.settings_position_up);
        onView(withId(R.id.settings_undo)).check(matches(isDisplayed())).perform(click());
        ready();
        assertEquals("Undo restores the user's .9", .9f, ganimede.prefs().getFloat("fab_y", -1), .00001f);
        assertAnchored(false);
        press(R.id.magnet_size_plus);
        onView(withId(R.id.settings_undo)).perform(click());
        ready();
        assertFalse("Undo removes a newly introduced size key", ganimede.prefs().contains("fab_size"));
        assertEquals("and draws the original 60 dp", 60 * density(button()), button().getWidth(), 1);
    }

    /**
     * Issue 062 (user, 6/12): a pull of the size dot is saved once, when the finger lifts, and Undo takes it back in one
     * step. While the finger holds, the preview follows it from memory: the button is drawn bigger, nothing written yet.
     */
    @Test public void aPullOfTheSizeDotIsSavedOnceAtReleaseAndUndoneInOneStep() throws Exception {
        open();
        View button = button(), preview = WidgetPanelKit.capture(R.id.settings_preview);
        Rect handle = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.magnet_handle));
        float dp = density(preview) * PreviewFrame.miniatureScale(preview); // one dp of the Home on the preview's screen
        int wide = button.getWidth();
        AtomicInteger writes = ganimede.writesOf("fab_size");
        onView(withId(R.id.settings_preview)).perform(Hand.gesture("pull the size dot up by 16 dp, then lift", hand -> {
            hand.downAt(handle.exactCenterX(), handle.exactCenterY());
            hand.moveTo(handle.exactCenterX(), handle.exactCenterY() - 16 * dp, 600); // up: bigger, 60 → 76
            hand.await("the preview laid out under the held finger", preview, v -> !v.getRootView().isLayoutRequested());
            assertTrue("the preview does not follow the held finger: the button is still " + wide + " px wide", button.getWidth() > wide);
            assertEquals("fab_size written while the finger still holds the dot", 0, writes.get());
            hand.release();
        }));
        ready();
        assertEquals("one write of fab_size, at release", 1, writes.get());
        assertTrue("the pull made the button bigger than 60 dp: " + ganimede.prefs().getInt("fab_size", -1), ganimede.prefs().getInt("fab_size", -1) > 60);
        onView(withId(R.id.settings_undo)).check(matches(isDisplayed())).perform(click());
        ready();
        assertFalse("Undo takes the pull back to the 60 dp default", ganimede.prefs().contains("fab_size"));
        onView(withId(R.id.settings_undo)).check(matches(not(isDisplayed()))); // the pull was the only step
    }

    /**
     * Issue 062, defect 2 (user, 6/12: "Torna a prima"): a pull of the size dot the system interrupts (ACTION_CANCEL) saves
     * nothing, and the preview draws the button as before the pull.
     */
    @Test public void aCancelledPullOfTheSizeDotSavesNothing() throws Exception {
        open();
        View button = button(), preview = WidgetPanelKit.capture(R.id.settings_preview);
        Rect handle = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.magnet_handle));
        float dp = density(preview) * PreviewFrame.miniatureScale(preview);
        int wide = button.getWidth();
        AtomicInteger writes = ganimede.writesOf("fab_size");
        onView(withId(R.id.settings_preview)).perform(Hand.gesture("pull the size dot up by 16 dp, then cancel", hand -> {
            hand.downAt(handle.exactCenterX(), handle.exactCenterY());
            hand.moveTo(handle.exactCenterX(), handle.exactCenterY() - 16 * dp, 600);
            hand.await("the preview laid out under the held finger", preview, v -> !v.getRootView().isLayoutRequested());
            assertTrue("fixture: the held pull drew the button wider than " + wide + " px", button.getWidth() > wide);
            hand.cancel();
        }));
        ready();
        assertEquals("a cancelled pull writes fab_size no time", 0, writes.get());
        assertFalse("no size saved: the 60 dp default stays", ganimede.prefs().contains("fab_size"));
        assertEquals("the preview draws the button as before the pull", wide, button.getWidth());
    }

    @Test public void previewDragMovesOnlyTheButton() throws Exception {
        open();
        Map<String, ?> before = new HashMap<>(ganimede.prefs().getAll());
        float y = button().getY();
        Rect clock = PreviewFrame.bounds(WidgetPanelKit.capture(R.id.preview_clock_mark));
        onView(withId(R.id.preview_button_mark)).perform(swipeUp());
        ready();
        assertTrue("dragging up in the preview changes the button's height", button().getY() < y);
        assertAnchored(false);
        assertEquals("the clock keeps its bounds", clock, PreviewFrame.bounds(WidgetPanelKit.capture(R.id.preview_clock_mark)));
        for (String key : before.keySet()) if (!key.equals("fab_y") && !key.equals("fab_left"))
            assertEquals("dragging the button leaves the other pieces unchanged: " + key, before.get(key), ganimede.prefs().getAll().get(key));
    }

    private void open() throws Exception { ButtonEditorKit.seed(ganimede); ButtonEditorKit.open(ganimede); ready(); }
    private static View button() { return WidgetPanelKit.capture(R.id.settings_preview_button); }
    private static float density(View v) { return v.getResources().getDisplayMetrics().density; }
    private static void press(int id) { onView(withId(id)).perform(SettingsPress.tap()); ready(); }
    private static void ready() {
        View rail = WidgetPanelKit.capture(R.id.button_rail);
        ViewConditionIdlingResource.await("button editor layout finished", rail, v -> v.hasWindowFocus() && v.isShown() && v.isLaidOut() && !v.getRootView().isLayoutRequested());
    }
    private static void assertAnchored(boolean left) {
        View b = button(), room = (View) b.getParent();
        assertEquals("button snaps to a 16 dp side margin", left ? 16 * density(b) : room.getWidth() - b.getWidth() - 16 * density(b), b.getX(), 1);
    }
}
