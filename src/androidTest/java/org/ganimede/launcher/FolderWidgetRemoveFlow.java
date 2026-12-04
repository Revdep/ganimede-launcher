package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.matcher.RootMatchers.withDecorView;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.content.Context;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ImageView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONArray;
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
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity",
            CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    private static final List<String> APPS = List.of(CALENDAR, CLOCK);

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final WidgetPanelKit kit = new WidgetPanelKit();
    private ActivityScenario<Activity> home;
    private int widget;

    @After public void close() {
        if (home != null) home.close();
        kit.close();
    }

    @Test
    public void aWidgetCanBeRemovedFromAFolder() throws Exception {
        View popup = openFolderWithAWidget();
        onView(withId(R.id.folder_widget)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).perform(longClick());
        WidgetPanelKit.awaitSheet(R.id.menu_sheet);
        WidgetPanelKit.tapInSheet(removeRow());
        WidgetPanelKit.answerConfirmation(R.id.ask_positive, R.id.ask_positive, popup);

        assertRemoved(popup);
        WidgetPanelKit.destroyForRelaunch(home);
        home = launchHome();
        assertRemoved(openFolder());
    }

    @Test
    public void removingAskedForConfirmation() throws Exception {
        View popup = openFolderWithAWidget();
        onView(withId(R.id.folder_widget)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).perform(longClick());
        WidgetPanelKit.awaitSheet(R.id.menu_sheet);
        WidgetPanelKit.tapInSheet(removeRow());
        WidgetPanelKit.answerConfirmation(R.id.ask_negative, R.id.ask_negative, popup);

        assertEquals("Cancel keeps the widget saved in the folder", new JSONArray(List.of(String.valueOf(widget))).toString(),
                folder().getJSONArray("widgets").toString());
        assertTrue("Cancel keeps the widget's id bound at the host", bound().contains(widget));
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
        Notifications.noClock();
        widget = kit.stopwatches(1).get(0);
        assertTrue("folder fixture saved", ganimede.seed().putString("fav", "f:wid")
                .putString("folder:wid", new JSONObject().put("name", "ConWidget").put("where", "fav")
                        .put("apps", new JSONArray(APPS)).put("widgets", new JSONArray(List.of(String.valueOf(widget)))).toString())
                .commit());
        home = launchHome();
        View popup = openFolder();
        assertEquals("the widget is in the pop-up before the gesture", 1,
                WidgetPanelKit.descendantsWithId(popup, R.id.folder_widget).size());
        return popup;
    }

    /** The Home once the folder's two miniature icons are drawn (they come with the asynchronous app load). */
    private static ActivityScenario<Activity> launchHome() {
        ActivityScenario<Activity> scenario = WidgetPanelKit.launchHome();
        ViewConditionIdlingResource.await("the folder's apps loaded", WidgetPanelKit.capture(R.id.home_screen), v -> {
            View row = v.findViewById(R.id.folder_row);
            return row != null && WidgetPanelKit.descendants(row, ImageView.class).size() == APPS.size();
        });
        return scenario;
    }

    private static View openFolder() {
        View homeView = WidgetPanelKit.capture(R.id.home_screen);
        onView(withId(R.id.folder_row)).inRoot(withDecorView(is(homeView.getRootView()))).perform(click());
        View popup = WidgetPanelKit.captureInDialog(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder opening", popup, v -> v.hasWindowFocus()
                && v.isLaidOut() && v.getScaleX() == 1 && v.getScaleY() == 1 && v.getAlpha() == 1);
        return popup;
    }

    /** The menu row "Remove widget"; its id is declared with the feature, so it is looked up by name. */
    private static int removeRow() {
        int id = WidgetPanelKit.idNamed("menu_remove_widget");
        assertTrue("a long press on a folder's widget offers no 'Remove widget' row (declare menu_remove_widget in res/values/ids.xml)", id != 0);
        return id;
    }

    /** The widget is gone from the pop-up, the folder and the host; the folder and its apps are as they were. */
    private void assertRemoved(View popup) throws JSONException {
        ViewConditionIdlingResource.await("the open pop-up rebuilt without the widget", popup, v -> {
            View card = v.findViewById(R.id.folder_card);
            return v.hasWindowFocus() && card != null && WidgetPanelKit.descendantsWithId(card, R.id.folder_widget).isEmpty();
        });
        assertEquals("the pop-up still shows both apps", APPS.size(),
                WidgetPanelKit.descendantsWithId(popup.findViewById(R.id.folder_card), R.id.folder_entry).size());
        JSONObject f = folder();
        assertEquals("the folder keeps its name", "ConWidget", f.getString("name"));
        assertEquals("the folder keeps its apps in order", new JSONArray(APPS).toString(), f.getJSONArray("apps").toString());
        JSONArray left = f.optJSONArray("widgets");
        assertEquals("no widget left saved in the folder", 0, left == null ? 0 : left.length());
        assertTrue("the folder is still a favourite", ganimede.prefs().getString("fav", "").contains("f:wid"));
        assertTrue("the removed widget's id is still bound at the host", !bound().contains(widget));
    }

    private JSONObject folder() throws JSONException {
        return new JSONObject(ganimede.prefs().getString("folder:wid", "{}"));
    }

    /** The ids the launcher's widget host (Widgets: host id 1024) still holds. */
    private List<Integer> bound() {
        List<Integer> out = new ArrayList<>();
        for (int id : new AppWidgetHost(app, 1024).getAppWidgetIds()) out.add(id);
        return out;
    }
}
