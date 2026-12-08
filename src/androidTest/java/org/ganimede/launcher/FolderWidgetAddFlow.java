package org.ganimede.launcher;

import static org.ganimede.launcher.FolderWidgetKit.APPS;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Issue 237, "Add widget" under the rule of the room (Specifica 5): a folder with less than 48 dp free does not open the
 * widget list; a widget taller than the room is refused at the tap on its row, before any id is taken (no orphan id, no
 * pending widget). The toast is not read (rule 23): FolderLookTest decides "full".
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class FolderWidgetAddFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final FolderWidgetKit kit = new FolderWidgetKit(ganimede);

    @After public void close() {
        kit.close();
    }

    @Test
    public void aFullFolderDoesNotOpenTheWidgetList() throws Exception {
        assertTrue("fixture saved", ganimede.seed().putString("fav", "f:wid")
                .putString("folder:wid", FolderWidgetKit.folder("Piena", kit.launchable(), List.of(), FolderWidgetKit.ALL_ROWS)).commit());
        kit.launchHome();
        FolderWidgetKit.roomOfXRows("wid"); // precondition: its apps alone fill the X rows, no room for any widget

        FolderWidgetKit.openFolderMenu("wid");
        View sheet = WidgetPanelKit.captureInDialog(R.id.menu_sheet);
        WidgetPanelKit.tapInSheet(R.id.menu_add_widget);
        ViewConditionIdlingResource.await("the folder's menu closed", sheet, v -> !v.isAttachedToWindow());
        FolderWidgetKit.awaitWidgetPicker(); // a list that was going to open has been posted by now
        View homeWindow = WidgetPanelKit.homeActivity().getWindow().getDecorView();
        WidgetPanelKit.awaitOrFail("the widget list did not open over the full folder's Home", homeWindow, View::hasWindowFocus,
                v -> "a window over the Home holds the focus (the widget list)");
        assertEquals("nothing was added", List.of(), kit.savedWidgets("wid"));
    }

    /**
     * ConWidget with "Rows" at its last step holds its two apps and the user's Stopwatch widget, made tall enough to leave
     * between 48 dp and a Stopwatch's natural height free (X rows' room read from a reference folder whose apps alone pass
     * them); "Add widget" opens the list, and a second Stopwatch tapped there does not fit.
     */
    @Test
    public void aWidgetTallerThanTheRoomIsRefusedAndLeavesNoId() throws Exception {
        int widget = kit.saveTheUsersFolder();
        assertTrue(ganimede.prefs().edit().putString("fav", "f:wid\nf:ref")
                .putString("folder:wid", FolderWidgetKit.folder("ConWidget", APPS, List.of(String.valueOf(widget)), FolderWidgetKit.ALL_ROWS))
                .putString("folder:ref", FolderWidgetKit.folder("Riferimento", kit.launchable(), List.of(), FolderWidgetKit.ALL_ROWS))
                .commit());
        kit.launchHome();
        int room = FolderWidgetKit.roomOfXRows("ref");
        View popup = FolderWidgetKit.openFolder("wid");
        int rows = FolderWidgetKit.appRowsPx(popup), natural = kit.heightDp(popup, widget);
        FolderWidgetKit.closeFolder(popup);
        assertTrue("fixture: a Stopwatch's natural height (" + natural + " dp) leaves a gap above 48 dp", natural - 48 >= 8);
        int free = (48 + natural) / 2, height = (int) ((room - rows) / kit.density()) - free;
        assertTrue("fixture: the user's widget made " + height + " dp tall", height >= natural);
        List<String> stored = List.of(widget + ":" + height);
        assertTrue(ganimede.prefs().edit().putString("folder:wid", FolderWidgetKit.folder("ConWidget", APPS, stored, FolderWidgetKit.ALL_ROWS)).commit());
        kit.launchHome();

        Set<Integer> bound = new HashSet<>(kit.bound());
        FolderWidgetKit.openFolderMenu("wid");
        WidgetPanelKit.tapInSheet(R.id.menu_add_widget);
        View list = WidgetPanelKit.captureInDialog(R.id.widget_picker_list);
        WidgetPanelKit.pickerRow(WidgetPanelKit.provider(WidgetPanelKit.stopwatchProvider()))
                .perform(androidx.test.espresso.action.ViewActions.click());
        ViewConditionIdlingResource.await("the widget list closed", list, v -> !v.isAttachedToWindow());
        WidgetPanelKit.awaitHomeFocus();

        assertEquals("the taller widget did not go in", stored, kit.savedWidgets("wid"));
        assertEquals("no widget id was taken for it", bound, new HashSet<>(kit.bound()));
        assertFalse("no widget is left pending", ganimede.prefs().contains("pending_widget"));
    }
}
