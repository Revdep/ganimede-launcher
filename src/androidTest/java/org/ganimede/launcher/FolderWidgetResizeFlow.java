package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.FolderWidgetKit.APPS;
import static org.ganimede.launcher.FolderWidgetKit.step;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;

import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Issue 237, "Resize": a widget in a folder takes the panel's outline and bottom handle; the height changes in 4 dp steps,
 * at least 48 dp, is saved as "id:height" and kept after a restart; apps' rows and widgets together stop at the height of X
 * rows of apps. Back ends the editing. The "No more room here" toast is not read (rule 23): FolderLookTest decides it.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class FolderWidgetResizeFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final FolderWidgetKit kit = new FolderWidgetKit(ganimede);
    private int widget;
    /** In the two-widget folder (twoWidgetsLeaving): the second widget, its saved height (dp), the room of X rows and the apps' rows (px). */
    private int other, otherDp, room, rows;
    /** A finger held across two ViewActions (holdHandle, then moveHeldAndLift). */
    private MotionEvent held;
    private float[] heldAt;

    @After public void close() {
        kit.close();
    }

    @Test
    public void theHandleChangesTheHeightInFourDpStepsAndSavesIt() throws Exception {
        View popup = openTheUsersFolder();
        int natural = kit.heightDp(popup, widget);
        startResizing(popup);

        onView(withId(R.id.widget_panel_handle)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup))
                .perform(WidgetPanelKit.dragBy(0, 41 * kit.density()));
        int expected = step(natural + 41);
        kit.awaitWidgets("wid", List.of(widget + ":" + expected));
        assertEquals("the height on screen (dp)", expected, kit.heightDp(popup, widget));

        kit.launchHome();
        popup = FolderWidgetKit.openFolder("wid");
        assertEquals("the saved height after a restart", List.of(widget + ":" + expected), kit.savedWidgets("wid"));
        assertEquals("the height on screen after a restart (dp)", expected, kit.heightDp(popup, widget));
    }

    /**
     * ConWidget with "Rows" at its last step holds the user's widget, a second widget that leaves 60 dp of the X rows free,
     * and its two apps; the handle pulled far down stops where they fill the X rows. X rows' room is read from a reference
     * folder whose apps alone pass them (its list then scrolls at the tallest card).
     */
    @Test
    public void theHandleStopsWhenAppsAndWidgetsFillTheCard() throws Exception {
        View popup = twoWidgetsLeaving(60);
        startResizing(popup);
        pullTheHandleToTheBottom(popup);
        int saved = savedHeight();
        int limit = limitDp(popup);
        assertTrue("the handle stops where apps and widgets fill the X rows: about " + limit + " dp, saved " + saved,
                Math.abs(saved - limit) <= 1);
        assertEquals("the second widget keeps its height", other + ":" + otherDp, kit.savedWidgets("wid").get(1));
        assertEquals("the height on screen (dp)", saved, kit.heightDp(popup, widget));

        View card = popup.findViewById(R.id.folder_card), scroll = popup.findViewById(R.id.folder_scroll);
        assertFalse("everything fits: the list does not scroll down", scroll.canScrollVertically(1));
        assertFalse("nor up", scroll.canScrollVertically(-1));
        Rect inside = WidgetPanelKit.bounds(card);
        for (View v : WidgetPanelKit.descendantsWithId(card, R.id.folder_entry))
            assertTrue("an app's row is cut by the card: " + WidgetPanelKit.bounds(v) + " in " + inside, inside.contains(WidgetPanelKit.bounds(v)));
        for (int id : List.of(widget, other))
            assertTrue("widget " + id + " is cut by the card", inside.contains(WidgetPanelKit.bounds(FolderWidgetKit.shownWidget(popup, id))));
    }

    /**
     * Lot 237 defect 11: while the user's widget is being resized, TalkBack makes the other one taller; the handle then stops
     * at the room that is left, not at the one there was when "Resize" was chosen.
     */
    @Test
    public void theHandleStopsAtTheRoomLeftAfterTalkBackGrowsTheOtherWidget() throws Exception {
        View popup = twoWidgetsLeaving(60);
        startResizing(popup);
        onView(FolderWidgetKit.folderWidget(1)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).perform(
                WidgetPanelKit.accessibility(R.id.action_grow), WidgetPanelKit.accessibility(R.id.action_grow), WidgetPanelKit.accessibility(R.id.action_grow));
        int grown = step(step(step(otherDp + 4) + 4) + 4);
        kit.awaitWidgets("wid", List.of(String.valueOf(widget), other + ":" + grown));

        pullTheHandleToTheBottom(popup);
        int saved = savedHeight();
        int limit = limitDp(popup);
        assertTrue("the handle stops at the room left by the other widget's " + grown + " dp: about " + limit + " dp, saved " + saved,
                Math.abs(saved - limit) <= 1);
    }

    /**
     * Lot 237 defect 3: in a card at "Rows: Auto" whose list scrolls, the handle of the widget being resized is brought into
     * view when "Resize" is chosen, and stays in view after each height it saves (the list does not scroll under a held widget).
     */
    @Test
    public void theHandleStaysInViewInACardThatScrolls() throws Exception {
        widget = kit.saveTheUsersFolder(); // "Rows" not set: Auto, the card at most half the screen
        // half the screen less 40 dp: the card (Auto, at most half) still scrolls, and the 40 dp pull keeps room below the limit
        int tall = Math.round(android.content.res.Resources.getSystem().getDisplayMetrics().heightPixels / kit.density() / 2) - 40;
        assertTrue(ganimede.prefs().edit().putString("folder:wid",
                FolderWidgetKit.folder("ConWidget", APPS, List.of(widget + ":" + tall))).commit());
        kit.launchHome();
        View popup = FolderWidgetKit.openFolder("wid");
        assertTrue("fixture: the pop-up's list scrolls", popup.findViewById(R.id.folder_scroll).canScrollVertically(1));

        startResizing(popup);
        awaitHandleInView(popup, "the handle brought into view by Resize");
        onView(withId(R.id.widget_panel_handle)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup))
                .perform(WidgetPanelKit.dragBy(0, 40 * kit.density()));
        kit.awaitWidgets("wid", List.of(widget + ":" + step(tall + 40)));
        awaitHandleInView(popup, "the handle still in view after the taller height was saved");
        assertEquals("the height shown is the one saved", step(tall + 40), kit.heightDp(popup, widget));
    }

    /**
     * Lot 237 defect d: the system turns night while a finger holds the handle; the open pop-up, which a day/night change
     * draws again, waits for the finger to lift instead of being rebuilt under it.
     */
    @Test
    public void aRebuildWaitsForTheFingerOnTheHandle() throws Exception {
        ganimede.night(false);
        View popup = openTheUsersFolder();
        int natural = kit.heightDp(popup, widget);
        startResizing(popup);
        View handle = popup.findViewById(R.id.widget_panel_handle), card = popup.findViewById(R.id.folder_card);
        onView(withId(R.id.widget_panel_handle)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).perform(holdHandle(12 * kit.density()));
        ganimede.night(true);
        onView(withId(R.id.folder_popup)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).perform(moveHeldAndLift(12 * kit.density(), () ->
                assertTrue("the pop-up was rebuilt under the finger holding the handle", handle.isAttachedToWindow() && card.isAttachedToWindow())));
        ViewConditionIdlingResource.await("once the finger lifted, the pop-up drawn again for the night", popup,
                v -> v.hasWindowFocus() && v.findViewById(R.id.folder_card) != null && v.findViewById(R.id.folder_card) != card);
        assertEquals("the height pulled to is saved", List.of(widget + ":" + step(natural + 24)), kit.savedWidgets("wid"));
    }

    @Test
    public void talkBackMakesItTallerAndShorter() throws Exception {
        View popup = openTheUsersFolder();
        int natural = kit.heightDp(popup, widget);
        onView(FolderWidgetKit.folderWidget(0)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup))
                .perform(WidgetPanelKit.accessibility(R.id.action_grow));
        int grown = step(natural + 4), shrunk = step(step(grown - 4) - 4);
        kit.awaitWidgets("wid", List.of(widget + ":" + grown));
        onView(FolderWidgetKit.folderWidget(0)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup))
                .perform(WidgetPanelKit.accessibility(R.id.action_shrink), WidgetPanelKit.accessibility(R.id.action_shrink));
        kit.awaitWidgets("wid", List.of(widget + ":" + shrunk));
    }

    @Test
    public void backEndsTheResizeAndKeepsThePopUp() throws Exception {
        View popup = openTheUsersFolder();
        startResizing(popup);
        pressBack();
        ViewConditionIdlingResource.await("Back took the handle away, the pop-up still open", popup,
                v -> v.isAttachedToWindow() && v.hasWindowFocus() && v.findViewById(R.id.widget_panel_handle) == null);
        assertEquals("nothing pulled, nothing saved", List.of(String.valueOf(widget)), kit.savedWidgets("wid"));
    }

    // ---- issue 198's folder: Calendar, Clock and one real Stopwatch widget

    private View openTheUsersFolder() throws Exception {
        widget = kit.saveTheUsersFolder();
        kit.launchHome();
        return FolderWidgetKit.openFolder("wid");
    }

    /**
     * ConWidget with "Rows" at its last step: its two apps, the user's widget and a second one made to leave {@code freeDp} of
     * the X rows free; X rows' room is read from a reference folder whose apps alone pass them. Sets the fields; its pop-up.
     */
    private View twoWidgetsLeaving(int freeDp) throws Exception {
        Notifications.noClock();
        List<Integer> ids = kit.widgets.stopwatches(2);
        widget = ids.get(0);
        other = ids.get(1);
        assertTrue("fixture saved", ganimede.seed().putString("fav", "f:wid\nf:ref")
                .putString("folder:wid", FolderWidgetKit.folder("ConWidget", APPS, FolderWidgetKit.entries(ids), FolderWidgetKit.ALL_ROWS))
                .putString("folder:ref", FolderWidgetKit.folder("Riferimento", kit.launchable(), List.of(), FolderWidgetKit.ALL_ROWS))
                .commit());
        kit.launchHome();
        room = FolderWidgetKit.roomOfXRows("ref");
        View popup = FolderWidgetKit.openFolder("wid");
        rows = FolderWidgetKit.appRowsPx(popup);
        int natural = kit.heightDp(popup, widget);
        FolderWidgetKit.closeFolder(popup);
        otherDp = (int) ((room - rows) / kit.density()) - natural - freeDp;
        assertTrue("fixture: the second widget is at least 48 dp tall (" + otherDp + ")", otherDp >= 48);
        assertTrue(ganimede.prefs().edit().putString("folder:wid", FolderWidgetKit.folder("ConWidget", APPS,
                List.of(String.valueOf(widget), other + ":" + otherDp), FolderWidgetKit.ALL_ROWS)).commit());
        kit.launchHome();
        return FolderWidgetKit.openFolder("wid");
    }

    /** The handle pulled down to the bottom of the pop-up's window, and the user's widget saved with a height. */
    private void pullTheHandleToTheBottom(View popup) throws InterruptedException {
        onView(withId(R.id.widget_panel_handle)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup))
                .perform(new GeneralSwipeAction(Swipe.SLOW, GeneralLocation.CENTER,
                        v -> new float[]{WidgetPanelKit.bounds(v).centerX(), WidgetPanelKit.bounds(popup).bottom - 2 * kit.density()}, Press.FINGER));
        ganimede.awaitPref("folder:wid", "the user's widget saved with a height", v -> {
            try { return kit.savedWidgets("wid").get(0).startsWith(widget + ":"); } catch (Exception e) { return false; }
        });
    }

    /** The dp the user's widget can reach in the two-widget folder: X rows' room less the apps' rows and the other widget as drawn. */
    private int limitDp(View popup) {
        return Math.round((room - rows - FolderWidgetKit.shownWidget(popup, other).getHeight()) / kit.density());
    }

    /** The user's widget's saved height (dp). */
    private int savedHeight() throws Exception {
        return Integer.parseInt(kit.savedWidgets("wid").get(0).substring(String.valueOf(widget).length() + 1));
    }

    /** Waits until the handle lies whole inside the pop-up's list, as it shows on screen. */
    private static void awaitHandleInView(View popup, String what) {
        ViewConditionIdlingResource.await(what, popup, v -> {
            View handle = v.findViewById(R.id.widget_panel_handle), list = v.findViewById(R.id.folder_scroll);
            return v.hasWindowFocus() && handle != null && list != null && handle.isShown()
                    && WidgetPanelKit.bounds(list).contains(WidgetPanelKit.bounds(handle));
        });
    }

    /** Down on the handle's centre and {@code dy} px down, the finger kept on it (moveHeldAndLift ends it). */
    private ViewAction holdHandle(float dy) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return androidx.test.espresso.matcher.ViewMatchers.isDisplayed(); }
            @Override public String getDescription() { return "hold the handle and pull it " + dy + " px"; }
            @Override public void perform(UiController ui, View view) {
                heldAt = GeneralLocation.CENTER.calculateCoordinates(view);
                held = MotionEvents.sendDown(ui, heldAt, Press.FINGER.describePrecision()).down;
                heldAt = new float[]{heldAt[0], heldAt[1] + dy};
                assertTrue("Espresso injected MOVE", MotionEvents.sendMovement(ui, held, heldAt));
                ui.loopMainThreadUntilIdle();
            }
        };
    }

    /** With the held finger: {@code check}, then {@code dy} px further down, then up. */
    private ViewAction moveHeldAndLift(float dy, Runnable check) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return androidx.test.espresso.matcher.ViewMatchers.isDisplayed(); }
            @Override public String getDescription() { return "pull the held handle " + dy + " px further, then lift"; }
            @Override public void perform(UiController ui, View view) {
                check.run();
                heldAt = new float[]{heldAt[0], heldAt[1] + dy};
                assertTrue("Espresso injected MOVE", MotionEvents.sendMovement(ui, held, heldAt));
                assertTrue("Espresso injected UP", MotionEvents.sendUp(ui, held, heldAt));
                held.recycle();
                held = null;
                ui.loopMainThreadUntilIdle();
            }
        };
    }

    /** The first widget's menu, "Resize", and its handle shown. */
    private static void startResizing(View popup) {
        FolderWidgetKit.openWidgetMenu(0);
        WidgetPanelKit.tapInSheet(R.id.menu_resize_widget);
        FolderWidgetKit.awaitHandle(popup);
    }
}
