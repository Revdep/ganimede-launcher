package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.action.ViewActions.swipeDown;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.RootMatchers.withDecorView;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.WidgetPanelKit.provider;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Process;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.hamcrest.Matcher;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/** F20: picking a real widget into a folder, then rebuilding the open pop-up after removing an app. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class BlocksAndWidgetsFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity",
            CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock",
            CONTACTS = "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";
    private static final List<String> APPS = List.of(CALENDAR, CLOCK, CONTACTS);

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void aFolderWithAWidgetOpensLosesAnAppAndOpensAgain() throws Exception {
        Notifications.noClock();
        Shell.run("appwidget grantbind --package " + GanimedeRule.PKG);
        assertTrue("folder fixture saved", ganimede.seed().putString("fav", "f:wid")
                .putString("folder:wid", new JSONObject().put("name", "ConWidget").put("where", "fav")
                        .put("apps", new JSONArray(APPS)).toString()).commit());

        try (ActivityScenario<Activity> home = WidgetPanelKit.launchHome()) {
            View homeView = WidgetPanelKit.capture(R.id.home_screen);
            // The folder's three miniature icons appear when the asynchronous app load rebuilds Home.
            ViewConditionIdlingResource.await("the folder's apps loaded", homeView, v -> {
                View row = v.findViewById(R.id.folder_row);
                return row != null && WidgetPanelKit.descendants(row, ImageView.class).size() == APPS.size();
            });
            onView(withId(R.id.folder_row)).perform(longClick());
            awaitMenu();
            onView(withId(R.id.menu_add_widget)).inRoot(dialogWith(R.id.menu_sheet)).perform(click());
            WidgetPanelKit.pickerRow(provider(WidgetPanelKit.stopwatchProvider())).perform(click());

            JSONArray savedWidgets = savedFolder().getJSONArray("widgets");
            assertEquals("one widget saved in the folder", 1, savedWidgets.length());
            int widgetId = Integer.parseInt(savedWidgets.getString(0));
            assertEquals("the folder's widget did not land in the panel", "", ganimede.prefs().getString("stack", ""));

            onView(withId(R.id.folder_row)).inRoot(withDecorView(is(homeView.getRootView()))).perform(click());
            View popup = WidgetPanelKit.captureInDialog(R.id.folder_popup);
            ViewConditionIdlingResource.await("folder opening", popup, v -> v.hasWindowFocus()
                    && v.isLaidOut() && v.getScaleX() == 1 && v.getScaleY() == 1 && v.getAlpha() == 1);
            View contacts = assertApps(APPS);
            assertWidget(widgetId);

            // The fixture's app order is Calendar, Clock, Contacts; selection uses the real entry's id and identity.
            onView(allOf(withId(R.id.folder_entry), is(contacts))).inRoot(dialogWith(R.id.folder_popup))
                    .perform(scrollTo(), longClick());
            awaitMenu();
            onView(withId(R.id.menu_remove_from_folder)).inRoot(dialogWith(R.id.menu_sheet)).perform(click());

            ViewConditionIdlingResource.await("the open folder rebuilt without Contacts", popup, v -> {
                View rebuilt = v.findViewById(R.id.folder_card);
                return v.hasWindowFocus() && rebuilt != null
                        && WidgetPanelKit.descendantsWithId(rebuilt, R.id.folder_entry).size() == 2;
            });
            assertApps(List.of(CALENDAR, CLOCK));
            assertEquals("removing Contacts keeps the saved widget", savedWidgets.toString(), savedFolder().getJSONArray("widgets").toString());
            assertWidget(widgetId);
            home.onActivity(activity -> assertTrue("the launcher remains alive", !activity.isFinishing() && !activity.isDestroyed()));
        }
    }

    private static Matcher<androidx.test.espresso.Root> dialogWith(int id) {
        return allOf(isDialog(), withDecorView(hasDescendant(withId(id))));
    }

    private static void awaitMenu() {
        View menu = WidgetPanelKit.captureInDialog(R.id.menu_sheet);
        View motion = (View) menu.getParent(); // Motion.sheet animates its ScrollView, which contains the menu.
        ViewConditionIdlingResource.await("folder menu opening", motion, v -> v.hasWindowFocus()
                && v.isLaidOut() && v.getScaleX() == 1 && v.getScaleY() == 1 && v.getTranslationY() == 0);
    }

    private JSONObject savedFolder() throws JSONException {
        return new JSONObject(ganimede.prefs().getString("folder:wid", "{}"));
    }

    /** Checks every saved app and every real entry; returns the last entry in the fixture's order. */
    private View assertApps(List<String> expected) throws JSONException {
        assertEquals("the folder keeps exactly the expected apps", new JSONArray(expected).toString(), savedFolder().getJSONArray("apps").toString());
        View[] last = new View[1];
        onView(withId(R.id.folder_card)).inRoot(dialogWith(R.id.folder_popup)).check((card, missing) -> {
            if (missing != null) throw missing;
            List<View> entries = WidgetPanelKit.descendantsWithId(card, R.id.folder_entry);
            assertEquals("all saved apps are in the open folder", expected.size(), entries.size());
            for (int i = 0; i < entries.size(); i++) {
                View entry = entries.get(i);
                assertTrue("an app entry is hidden", entry.isShown());
                assertTrue("an app entry has no bounds", entry.getWidth() > 0 && entry.getHeight() > 0);
                LauncherActivityInfo app = entry.getContext().getSystemService(LauncherApps.class).resolveActivity(
                        new Intent().setComponent(ComponentName.unflattenFromString(expected.get(i))), Process.myUserHandle());
                TextView label = entry.findViewById(R.id.entry_label);
                assertNotNull("the fixture app is installed", app);
                assertNotNull("the entry has its real label view", label);
                assertEquals("the entry shows the expected app", app.getLabel().toString(), label.getText().toString());
            }
            last[0] = entries.get(entries.size() - 1);
        });
        onView(allOf(withId(R.id.folder_entry), is(last[0]))).inRoot(dialogWith(R.id.folder_popup))
                .perform(scrollTo()).check(matches(isDisplayed()));
        return last[0];
    }

    /** Replaces the old pixel check with real provider content, visible bounds and the provider's size options. */
    private static void assertWidget(int widgetId) {
        View host = WidgetPanelKit.captureInDialog(R.id.folder_widget);
        ViewConditionIdlingResource.await("the Stopwatch's remote content laid out", host, BlocksAndWidgetsFlow::contentSized);
        // Issue 173: past 60 % of the height the list scrolls, and scrollTo() leaves a view 90 % shown as it is: the
        // widget, first in the list, is wholly shown with the list back at its top.
        View list = WidgetPanelKit.captureInDialog(R.id.folder_scroll);
        for (int i = 0; i < 10 && list.canScrollVertically(-1); i++)
            onView(withId(R.id.folder_scroll)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).perform(swipeDown());
        ViewConditionIdlingResource.await("the pop-up's list at its top", list, v -> !v.canScrollVertically(-1));
        onView(withId(R.id.folder_widget)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).check(matches(isDisplayed()));
        onView(withId(R.id.folder_widget)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).check((view, missing) -> {
            if (missing != null) throw missing;
            AppWidgetHostView widget = (AppWidgetHostView) view;
            assertEquals("the saved widget is displayed", widgetId, widget.getAppWidgetId());
            assertEquals("the selected provider is Stopwatch", WidgetPanelKit.stopwatchProvider().provider, widget.getAppWidgetInfo().provider);
            Rect visible = new Rect();
            assertTrue("the widget has no visible bounds", widget.getGlobalVisibleRect(visible));
            assertEquals("the widget is wholly visible in the pop-up", WidgetPanelKit.bounds(widget), visible);
            Bundle size = AppWidgetManager.getInstance(widget.getContext()).getAppWidgetOptions(widgetId);
            assertTrue("the provider was not told its width", size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) > 0);
            assertTrue("the provider was not told its height", size.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) > 0);
        });
    }

    private static boolean contentSized(View view) {
        if (!(view instanceof AppWidgetHostView widget) || widget.getChildCount() != 1 || widget.getWidth() <= 0 || widget.getHeight() <= 0) return false;
        View content = widget.getChildAt(0);
        // A provider layout, not AppWidgetHostView's loading/error TextView; it must not be flat in either dimension.
        return content instanceof ViewGroup group && group.getChildCount() > 0 && content.isShown()
                && content.getWidth() * 100 >= 30 * widget.getWidth()
                && content.getHeight() * 100 >= 30 * widget.getHeight();
    }
}
