package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onIdle;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.GONE;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowInsets;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Issue 181: real screen-off (also while stopped), plus the same states through CATEGORY_HOME. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class LockResetFlow {
    private static final String CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final WidgetPanelKit widgets = new WidgetPanelKit();
    private ActivityScenario<Activity> home;
    private View screen, pane;
    private TextView search;
    private boolean listening;

    @After public void cleanup() {
        wake(); // A failed assertion while asleep must not strand the following Orchestrator test.
        Shell.run("am force-stop com.android.settings");
        if (listening) {
            Notifications.fixture("--ei id 181 --ez cancel true");
            Shell.run("cmd notification disallow_listener " + Notifications.LISTENER);
        }
        if (home != null) home.close();
        widgets.close();
    }

    @Test public void screenOffClosesFolder() throws Exception { folder(false); }
    @Test public void homeClosesFolder() throws Exception { folder(true); }
    @Test public void screenOffClosesAppList() throws Exception { list(false, false); }
    @Test public void homeClosesAppList() throws Exception { list(true, false); }
    @Test public void screenOffClearsSearchAndKeyboard() throws Exception { list(false, true); }
    @Test public void homeClearsSearchAndKeyboard() throws Exception { list(true, true); }
    @Test public void screenOffClosesNotifications() throws Exception { notifications(false); }
    @Test public void homeClosesNotifications() throws Exception { notifications(true); }
    @Test public void screenOffClosesMenu() throws Exception { menu(false); }
    @Test public void homeClosesMenu() throws Exception { menu(true); }
    @Test public void screenOffClosesWidgetPanel() throws Exception { panel(false, false); }
    @Test public void homeClosesWidgetPanel() throws Exception { panel(true, false); }
    @Test public void screenOffExitsWidgetEditMode() throws Exception { panel(false, true); }
    @Test public void homeExitsWidgetEditMode() throws Exception { panel(true, true); }

    private void start(String stack) {
        assertTrue(ganimede.seed().putString("fav", "f:lock")
                .putString("folder:lock", "{\"name\":\"Lock\",\"where\":\"fav\",\"apps\":[\"" + CLOCK + "\"]}")
                .putString("stack", stack).commit());
        home = WidgetPanelKit.launchHome();
        screen = WidgetPanelKit.capture(R.id.home_screen);
        pane = WidgetPanelKit.capture(R.id.app_list_screen);
        search = (TextView) WidgetPanelKit.capture(R.id.app_search);
    }

    private void folder(boolean homeKey) throws Exception {
        start("");
        onView(withId(R.id.folder_row)).perform(click());
        View popup = WidgetPanelKit.awaitSheet(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder open at rest", popup,
                v -> v.hasWindowFocus() && v.getScaleX() == 1 && v.getScaleY() == 1 && v.getWidth() > 0);
        assertBounds(R.id.folder_card);
        reset(homeKey, popup);
        onView(withId(R.id.folder_popup)).check(doesNotExist());
        assertCleanHome();
    }

    private void list(boolean homeKey, boolean typing) throws Exception {
        start("");
        openList(typing);
        reset(homeKey, null);
        assertCleanHome();
    }

    private void openList(boolean typing) {
        if (typing) {
            onView(withId(R.id.home_screen)).perform(swipeUp());
            onView(withId(R.id.app_search)).perform(replaceText("clock"));
            ViewConditionIdlingResource.await("search keyboard open", pane,
                    v -> v.getRootWindowInsets().isVisible(WindowInsets.Type.ime()));
            onView(withId(R.id.app_search)).check((view, missing) -> {
                if (missing != null) throw missing;
                assertEquals("typed query", "clock", ((TextView) view).getText().toString());
            });
        } else onView(withId(R.id.home_screen)).perform(WidgetPanelKit.accessibility(R.id.action_all_apps));
        assertBounds(R.id.app_list_screen);
        onView(withId(R.id.home_screen)).check(matches(withEffectiveVisibility(GONE)));
    }

    private void notifications(boolean homeKey) throws Exception {
        start("");
        listening = true;
        NotificationKit.listener(screen, true);
        Notifications.fixture("--ei id 181");
        NotificationKit.awaitSnapshot(screen, "notification reached Home", all -> all.stream()
                .anyMatch(note -> note.getPackageName().equals(Notifications.FIXTURE) && note.getId() == 181));
        View popup = NotificationKit.open();
        assertBounds(R.id.notification_panel);
        reset(homeKey, popup);
        onView(withId(R.id.notification_panel)).check(doesNotExist());
        assertCleanHome();
    }

    private void menu(boolean homeKey) throws Exception {
        start("");
        View menu = WidgetPanelKit.openHomeMenu();
        assertBounds(R.id.menu_sheet);
        reset(homeKey, menu);
        onView(withId(R.id.menu_sheet)).check(doesNotExist());
        assertCleanHome();
    }

    private void panel(boolean homeKey, boolean edit) throws Exception {
        int widget = edit ? widgets.bind(WidgetPanelKit.fixtureProvider("FixedWidget"), 1).get(0) : 0;
        start(edit ? widget + ":112" : "");
        onView(withId(R.id.home_screen)).perform(WidgetPanelKit.accessibility(R.id.action_widgets));
        View panel = WidgetPanelKit.awaitPanel();
        assertBounds(R.id.widget_panel);
        if (edit) {
            onView(withId(R.id.widget_panel_widget)).perform(longClick());
            ViewConditionIdlingResource.await("widget editor open", panel,
                    v -> v.findViewById(R.id.widget_panel_remove) != null);
            assertBounds(R.id.widget_panel_remove);
        }
        reset(homeKey, panel);
        onView(withId(R.id.widget_panel)).check(doesNotExist());
        assertCleanHome();
        if (edit) {
            onView(withId(R.id.home_screen)).perform(WidgetPanelKit.accessibility(R.id.action_widgets));
            WidgetPanelKit.awaitPanel();
            onView(withId(R.id.widget_panel_remove)).check(doesNotExist());
            assertBounds(R.id.widget_panel_widget);
            assertEquals("reset preserves the widget", widget + ":112", ganimede.prefs().getString("stack", ""));
        }
    }

    @Test public void otherAppStaysInFrontAndHomeIsAlreadyCleanBehindIt() {
        start("");
        openList(true);
        Shell.run("am start -W -a android.settings.SETTINGS");
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        assertTrue("system Settings in front", device.wait(d -> "com.android.settings".equals(d.getCurrentPackageName()), 10_000));
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            assertEquals("opening an app alone keeps the list", View.VISIBLE, pane.getVisibility());
            assertEquals("opening an app alone keeps the query", "clock", search.getText().toString());
        });
        sleepAndWake(null, () -> Shell.run("input keyevent KEYCODE_SLEEP"));
        assertTrue("unlock must keep the same app in front",
                device.wait(d -> "com.android.settings".equals(d.getCurrentPackageName()), 10_000));
        // Back to the existing task, without HOME: HOME itself would reset it and hide a missed broadcast.
        device.pressBack();
        WidgetPanelKit.awaitHomeFocus();
        assertCleanHome();
    }

    @Test public void inactivityTimeoutAlsoResetsHome() {
        start("");
        openList(false);
        String timeout = Shell.run("settings get system screen_off_timeout").trim();
        String plugged = Shell.run("settings get global stay_on_while_plugged_in").trim();
        try {
            sleepAndWake(null, () -> {
                Shell.run("settings put global stay_on_while_plugged_in 0");
                Shell.run("settings put system screen_off_timeout 1000");
            });
        } finally {
            restoreSetting("system", "screen_off_timeout", timeout);
            restoreSetting("global", "stay_on_while_plugged_in", plugged);
        }
        assertCleanHome();
    }

    private static void restoreSetting(String table, String key, String value) {
        Shell.run("settings " + ("null".equals(value) ? "delete " + table + " " + key
                : "put " + table + " " + key + " " + value));
    }

    private void reset(boolean homeKey, View overlay) throws Exception {
        if (homeKey) ganimede.pressHome();
        else sleepAndWake(overlay, () -> Shell.run("input keyevent KEYCODE_SLEEP"));
        if (overlay != null) ViewConditionIdlingResource.await("reset detached the pop-up", overlay, v -> !v.isAttachedToWindow());
        WidgetPanelKit.awaitHomeFocus();
    }

    private void sleepAndWake(View overlay, Runnable turnOff) {
        try (ScreenOffIdle off = new ScreenOffIdle()) {
            IdlingRegistry.getInstance().register(off);
            try { turnOff.run(); onIdle(); }
            finally { IdlingRegistry.getInstance().unregister(off); }
            // Assert before waking, while Home may be stopped: a resume-only fix cannot pass.
            ViewConditionIdlingResource.await("Home reset while the display is off", pane,
                    v -> v.getVisibility() == View.GONE && search.length() == 0
                            && screen.getVisibility() == View.VISIBLE && (overlay == null || !overlay.isAttachedToWindow()));
        } finally { wake(); }
    }

    private static void wake() {
        Shell.run("input keyevent KEYCODE_WAKEUP");
        Shell.run("wm dismiss-keyguard");
    }

    private void assertCleanHome() {
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.app_list_screen)).check(matches(withEffectiveVisibility(GONE)));
        onView(withId(R.id.app_search)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("query cleared", "", ((TextView) view).getText().toString());
        });
        assertBounds(R.id.home_screen);
        ViewConditionIdlingResource.await("keyboard hidden", screen,
                v -> !v.getRootWindowInsets().isVisible(WindowInsets.Type.ime()));
        onView(withId(R.id.home_screen)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertFalse("clean Home has no IME", view.getRootWindowInsets().isVisible(WindowInsets.Type.ime()));
        });
    }

    private static void assertBounds(int id) {
        onView(withId(id)).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            Rect bounds = WidgetPanelKit.bounds(view), window = WidgetPanelKit.bounds(view.getRootView());
            assertTrue("view has positive bounds inside its window: " + bounds, bounds.width() > 0 && bounds.height() > 0 && window.contains(bounds));
        });
    }

    /** A system broadcast wakes Espresso; no timing sleeps or in-app polling while the display is off. */
    private static final class ScreenOffIdle extends BroadcastReceiver implements IdlingResource, AutoCloseable {
        private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        private volatile boolean off;
        private ResourceCallback callback;

        ScreenOffIdle() {
            IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(this, filter, Context.RECEIVER_NOT_EXPORTED);
            else app.registerReceiver(this, filter);
        }
        @Override public void onReceive(Context context, Intent intent) {
            new Handler(Looper.getMainLooper()).post(() -> {
                off = true;
                if (callback != null) callback.onTransitionToIdle();
            });
        }
        @Override public String getName() { return "system SCREEN_OFF delivered"; }
        @Override public boolean isIdleNow() { return off; }
        @Override public void registerIdleTransitionCallback(ResourceCallback value) {
            callback = value;
            if (off) value.onTransitionToIdle();
        }
        @Override public void close() { app.unregisterReceiver(this); }
    }
}
