package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static org.ganimede.launcher.FolderWidgetKit.APPS;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.appwidget.AppWidgetProviderInfo;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Issue 237, reorder (Specifica 2): held and moved, a folder's widget leaves its menu and is carried with the widget panel's
 * own drag; dropped, it takes its place among the folder's widgets, which stay above the apps, and the order is saved.
 * TalkBack: "Move up" and "Move down".
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class FolderWidgetReorderFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final FolderWidgetKit kit = new FolderWidgetKit(ganimede);
    private int first, second;

    @After public void close() {
        kit.close();
    }

    @Test
    public void aHeldWidgetIsDraggedAboveTheOther() throws Exception {
        dragTheSecondAboveTheFirst(openFolderWithTwoWidgets());
    }

    /**
     * Lot 237 defect 1: a widget that takes no touch of its own (the e2e fixture's, a plain text) is held and carried the
     * same way: the column, not the widget, has to keep the touch stream.
     */
    @Test
    public void aHeldWidgetThatTakesNoTouchIsDraggedAboveTheOther() throws Exception {
        dragTheSecondAboveTheFirst(openFolderWithTwoWidgets(WidgetPanelKit.fixtureProvider("FixedWidget")));
    }

    /** Lot 237 defect 1: a tap on such a widget is a tap, not the start of a long press that opens the menu half a second later. */
    @Test
    public void aTapOnAWidgetThatTakesNoTouchOpensNoMenu() throws Exception {
        openFolderWithTwoWidgets(WidgetPanelKit.fixtureProvider("FixedWidget"));
        onView(FolderWidgetKit.folderWidget(0)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup))
                .perform(Hand.gesture("tap the first widget", hand -> {
                    hand.tap();
                    assertFalse("a tap on the widget opened its menu once the long-press time had passed", hand.menuOpen());
                }));
        assertEquals("nothing moved", List.of(String.valueOf(first), String.valueOf(second)), kit.savedWidgets("wid"));
    }

    /** Lot 237 defect 4: "Move up" only below the first widget, "Move down" only above the last one. */
    @Test
    public void talkBackOffersNoMoveUpOnTheFirstNorMoveDownOnTheLast() throws Exception {
        openFolderWithTwoWidgets();
        List<Integer> top = WidgetPanelKit.actions(FolderWidgetKit.folderWidget(0)), bottom = WidgetPanelKit.actions(FolderWidgetKit.folderWidget(1));
        assertFalse("the first widget offers Move up", top.contains(R.id.action_move_up));
        assertTrue("the first widget lost Move down", top.contains(R.id.action_move_down));
        assertFalse("the last widget offers Move down", bottom.contains(R.id.action_move_down));
        assertTrue("the last widget lost Move up", bottom.contains(R.id.action_move_up));
    }

    private void dragTheSecondAboveTheFirst(View opened) throws Exception {
        float density = kit.density();
        float top = WidgetPanelKit.bounds(FolderWidgetKit.shownWidget(opened, first)).top;
        onView(FolderWidgetKit.folderWidget(1)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup))
                .perform(Hand.gesture("hold the second widget and carry it above the first", hand -> {
                    hand.press();
                    hand.awaitMenu(opened, R.id.menu_remove_widget);
                    float[] at = hand.at();
                    hand.moveTo(at[0], at[1] - 16 * density, 0);
                    hand.await("the widget's menu closed for the drag", hand.menu(), v -> !v.isAttachedToWindow());
                    hand.moveTo(at[0], top + 4 * density, 600);
                    hand.release();
                }));

        kit.awaitWidgets("wid", List.of(String.valueOf(second), String.valueOf(first)));
        ViewConditionIdlingResource.await("the pop-up shows the second widget above the first", opened, v ->
                v.hasWindowFocus() && FolderWidgetKit.shownWidgetIds(v).equals(List.of(second, first)));
        assertWidgetsAboveTheApps(opened);

        kit.launchHome();
        View popup = FolderWidgetKit.openFolder("wid");
        assertEquals("the order after a restart", List.of(String.valueOf(second), String.valueOf(first)), kit.savedWidgets("wid"));
        assertEquals("the pop-up shows that order after a restart", List.of(second, first), FolderWidgetKit.shownWidgetIds(popup));
        assertTrue("both widgets still bound", kit.bound().containsAll(List.of(first, second)));
    }

    @Test
    public void talkBackMovesItUpAndDown() throws Exception {
        openFolderWithTwoWidgets();
        onView(FolderWidgetKit.folderWidget(1)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup))
                .perform(WidgetPanelKit.accessibility(R.id.action_move_up));
        kit.awaitWidgets("wid", List.of(String.valueOf(second), String.valueOf(first)));
        onView(FolderWidgetKit.folderWidget(0)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup))
                .perform(WidgetPanelKit.accessibility(R.id.action_move_down));
        kit.awaitWidgets("wid", List.of(String.valueOf(first), String.valueOf(second)));
    }

    /** Issue 198's folder with a second real Stopwatch widget. */
    private View openFolderWithTwoWidgets() throws Exception {
        return openFolderWithTwoWidgets(WidgetPanelKit.stopwatchProvider());
    }

    /** Issue 198's folder with two real widgets of {@code provider} in place of its one. */
    private View openFolderWithTwoWidgets(AppWidgetProviderInfo provider) throws Exception {
        Notifications.noClock();
        List<Integer> ids = kit.widgets.bind(provider, 2);
        first = ids.get(0);
        second = ids.get(1);
        assertTrue("folder fixture saved", ganimede.seed().putString("fav", "f:wid")
                .putString("folder:wid", FolderWidgetKit.folder("ConWidget", APPS, FolderWidgetKit.entries(ids))).commit());
        kit.launchHome();
        View popup = FolderWidgetKit.openFolder("wid");
        assertEquals("fixture: both widgets shown in order", ids, FolderWidgetKit.shownWidgetIds(popup));
        return popup;
    }

    /** Specifica 2: the folder's widgets stay above its apps. */
    private static void assertWidgetsAboveTheApps(View popup) {
        int lowest = Integer.MIN_VALUE;
        for (int id : FolderWidgetKit.shownWidgetIds(popup))
            lowest = Math.max(lowest, WidgetPanelKit.bounds(FolderWidgetKit.shownWidget(popup, id)).bottom);
        for (View entry : WidgetPanelKit.descendantsWithId(popup.findViewById(R.id.folder_card), R.id.folder_entry))
            assertTrue("an app is above a widget", WidgetPanelKit.bounds(entry).top >= lowest);
    }
}
