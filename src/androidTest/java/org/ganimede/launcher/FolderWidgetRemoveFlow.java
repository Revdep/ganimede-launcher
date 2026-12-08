package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue 198: a widget in a folder leaves it through a long press on the widget, "Remove widget" and the panel's kind of
 * confirmation (or TalkBack's "Remove widget"); the folder and its apps stay. The user's case: a folder with two apps
 * and one real Clock Stopwatch widget.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class FolderWidgetRemoveFlow {
    private static final List<String> APPS = FolderWidgetKit.APPS;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final FolderWidgetKit kit = new FolderWidgetKit(ganimede);
    private int widget;

    @After public void close() {
        kit.close();
    }

    @Test
    public void aWidgetCanBeRemovedFromAFolder() throws Exception {
        View popup = openFolderWithAWidget();
        onView(withId(R.id.folder_widget)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).perform(longClick());
        WidgetPanelKit.awaitSheet(R.id.menu_sheet);
        WidgetPanelKit.tapInSheet(R.id.menu_remove_widget);
        WidgetPanelKit.answerConfirmation(R.id.ask_positive, R.id.ask_positive, popup);

        assertRemoved(popup);
        kit.launchHome();
        assertRemoved(FolderWidgetKit.openFolder("wid"));
    }

    @Test
    public void removingAskedForConfirmation() throws Exception {
        View popup = openFolderWithAWidget();
        onView(withId(R.id.folder_widget)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).perform(longClick());
        WidgetPanelKit.awaitSheet(R.id.menu_sheet);
        WidgetPanelKit.tapInSheet(R.id.menu_remove_widget);
        WidgetPanelKit.answerConfirmation(R.id.ask_negative, R.id.ask_negative, popup);

        assertEquals("Cancel keeps the widget saved in the folder", List.of(String.valueOf(widget)), kit.savedWidgets("wid"));
        assertTrue("Cancel keeps the widget's id bound at the host", kit.bound().contains(widget));
        assertEquals("Cancel keeps the widget in the open pop-up", 1,
                WidgetPanelKit.descendantsWithId(popup, R.id.folder_widget).size());
    }

    @Test
    public void talkBackCanRemoveAWidgetFromAFolderWithTheSameConfirmation() throws Exception {
        View popup = openFolderWithAWidget();
        int remove = R.id.action_remove_widget;
        View host = WidgetPanelKit.captureInDialog(R.id.folder_widget);
        List<Integer> actions = new ArrayList<>();
        for (AccessibilityNodeInfo.AccessibilityAction a : host.createAccessibilityNodeInfo().getActionList()) actions.add(a.getId());
        assertTrue("the folder's widget offers TalkBack no 'Remove widget' action", actions.contains(remove));

        onView(withId(R.id.folder_widget)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup))
                .perform(WidgetPanelKit.accessibility(remove));
        WidgetPanelKit.answerConfirmation(R.id.ask_positive, R.id.ask_positive, popup);
        assertRemoved(popup);
    }

    // ---- the folder: Calendar, Clock and one real Stopwatch widget

    private View openFolderWithAWidget() throws Exception {
        widget = kit.saveTheUsersFolder();
        kit.launchHome();
        View popup = FolderWidgetKit.openFolder("wid");
        assertEquals("the widget is in the pop-up before the gesture", 1,
                WidgetPanelKit.descendantsWithId(popup, R.id.folder_widget).size());
        return popup;
    }

    /** The widget is gone from the pop-up, the folder and the host; the folder and its apps are as they were. */
    private void assertRemoved(View popup) throws JSONException {
        ViewConditionIdlingResource.await("the open pop-up rebuilt without the widget", popup, v -> {
            View card = v.findViewById(R.id.folder_card);
            return v.hasWindowFocus() && card != null && WidgetPanelKit.descendantsWithId(card, R.id.folder_widget).isEmpty();
        });
        assertEquals("the pop-up still shows both apps", APPS.size(),
                WidgetPanelKit.descendantsWithId(popup.findViewById(R.id.folder_card), R.id.folder_entry).size());
        JSONObject f = kit.saved("wid");
        assertEquals("the folder keeps its name", "ConWidget", f.getString("name"));
        assertEquals("the folder keeps its apps in order", APPS, kit.savedApps("wid"));
        assertEquals("no widget left saved in the folder", List.of(), kit.savedWidgets("wid"));
        assertTrue("the folder is still a favourite", ganimede.prefs().getString("fav", "").contains("f:wid"));
        assertTrue("the removed widget's id is still bound at the host", !kit.bound().contains(widget));
    }
}
