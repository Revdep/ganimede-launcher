package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onIdle;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.GONE;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Application;
import android.animation.ValueAnimator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowInsets;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.lifecycle.Lifecycle;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleCallback;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitor;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import androidx.test.uiautomator.UiDevice;

import java.util.function.UnaryOperator;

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
    private ActivityScenario<Activity> settings;
    private View screen, pane;
    private TextView search;
    private boolean listening;
    private String animatorScale;
    private String accessibilityServices;

    @After public void cleanup() {
        wake(); // A failed assertion while asleep must not strand the following Orchestrator test.
        Shell.run("am force-stop com.android.settings");
        if (listening) {
            Notifications.fixture("--ei id 181 --ez cancel true");
            Shell.run("cmd notification disallow_listener " + Notifications.LISTENER);
        }
        if (home != null) home.close();
        if (settings != null) settings.close();
        widgets.close();
        if (animatorScale != null) restoreSetting("global", "animator_duration_scale", animatorScale);
        if (accessibilityServices != null) restoreSetting("secure", "enabled_accessibility_services", accessibilityServices);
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
        captureHome();
    }

    private void captureHome() {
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
            ViewConditionIdlingResource.await("search keyboard open and list laid out", pane,
                    v -> v.getRootWindowInsets().isVisible(WindowInsets.Type.ime())
                            && v.getWidth() > 0 && v.getHeight() > 0
                            && !v.isLayoutRequested() && !v.getRootView().isLayoutRequested());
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

    @Test public void screenOffThenRecreateDoesNotRestoreAppList() {
        recreateAfterScreenOff(false, false);
    }

    @Test public void screenOffThenRecreateDoesNotRestoreSearch() {
        recreateAfterScreenOff(true, false);
    }

    @Test public void screenOffThenRecreateDoesNotRestoreWidgetEditor() {
        recreateAfterScreenOff(false, true);
    }

    private void recreateAfterScreenOff(boolean typing, boolean panel) {
        int widget = panel ? widgets.bind(WidgetPanelKit.fixtureProvider("FixedWidget"), 1).get(0) : 0;
        start(panel ? widget + ":112" : "");
        View overlay = null;
        if (panel) {
            onView(withId(R.id.home_screen)).perform(WidgetPanelKit.accessibility(R.id.action_widgets));
            overlay = WidgetPanelKit.awaitPanel();
            onView(withId(R.id.widget_panel_widget)).perform(longClick());
            assertBounds(R.id.widget_panel_remove);
        } else openList(typing);
        try (SavedHome saved = new SavedHome(home)) {
            // Observe Android's real stop-time Bundle, saved before the screen-off reset.
            home.moveToState(Lifecycle.State.CREATED);
            sleepAndWake(overlay, () -> Shell.run("input keyevent KEYCODE_SLEEP"));
            saved.assertNoTransientState();
            home.recreate();
            home.moveToState(Lifecycle.State.RESUMED);
        }
        captureHome();
        onView(withId(R.id.widget_panel)).check(doesNotExist());
        assertCleanHome();
        // The restored search must also be in browsing mode, not merely an invisible empty field.
        openList(false);
        assertBounds(R.id.home_alphabet);
        onView(withId(R.id.app_search)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("no stale query in the reopened list", "", ((TextView) view).getText().toString());
        });
        if (panel) assertEquals("recreation preserves the widget", widget + ":112", ganimede.prefs().getString("stack", ""));
    }

    @Test public void configurationRecreationKeepsOpenSearch() {
        start("");
        openList(true);
        home.recreate();
        captureHome();
        assertBounds(R.id.app_list_screen);
        onView(withId(R.id.home_screen)).check(matches(withEffectiveVisibility(GONE)));
        onView(withId(R.id.app_search)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("configuration keeps the live query", "clock", ((TextView) view).getText().toString());
        });
        onView(withId(R.id.home_alphabet)).check(matches(withEffectiveVisibility(GONE)));
    }

    @Test public void configurationRecreationKeepsWidgetEditor() {
        int widget = widgets.bind(WidgetPanelKit.fixtureProvider("FixedWidget"), 1).get(0);
        start(widget + ":112");
        onView(withId(R.id.home_screen)).perform(WidgetPanelKit.accessibility(R.id.action_widgets));
        WidgetPanelKit.awaitPanel();
        onView(withId(R.id.widget_panel_widget)).perform(longClick());
        assertBounds(R.id.widget_panel_remove);
        home.recreate();
        WidgetPanelKit.awaitPanel();
        assertBounds(R.id.widget_panel_remove);
        assertBounds(R.id.widget_panel_widget);
        assertEquals("configuration preserves the widget", widget + ":112", ganimede.prefs().getString("stack", ""));
    }

    @Test public void screenOffLeavesSettingsSheetOpen() throws Exception {
        start("");
        WidgetPanelKit.openHomeMenu();
        onView(withId(R.id.menu_settings)).perform(click());
        onView(withId(R.id.settings_button)).perform(scrollTo(), click());
        ButtonEditorKit.more();
        onView(withId(R.id.settings_button_tap)).perform(scrollTo(), click());
        WidgetPanelKit.awaitSheet(R.id.menu_sheet);
        assertSheetBounds(R.id.menu_sheet);
        sleepAndWake(null, () -> Shell.run("input keyevent KEYCODE_SLEEP"));
        WidgetPanelKit.awaitSheet(R.id.menu_sheet); // still open, and its window has the focus back after the unlock
        assertSheetBounds(R.id.menu_sheet);
        onView(withId(R.id.settings_action_widgets)).perform(scrollTo(), click());
        ganimede.awaitPref("fab_tap", "widgets");
    }

    @Test public void screenOffClosesLockExplanation() throws Exception { explanation(false, false); }
    @Test public void homeClosesLockExplanation() throws Exception { explanation(true, false); }
    @Test public void screenOffClosesNotificationExplanation() throws Exception { explanation(false, true); }
    @Test public void homeClosesNotificationExplanation() throws Exception { explanation(true, true); }

    private void explanation(boolean homeKey, boolean notification) throws Exception {
        start("");
        if (notification) {
            Shell.run("cmd notification disallow_listener " + Notifications.LISTENER);
            onView(withId(R.id.folder_row)).perform(click());
            WidgetPanelKit.awaitSheet(R.id.folder_popup);
            onView(withId(R.id.folder_entry)).perform(longClick());
            WidgetPanelKit.awaitSheet(R.id.menu_sheet);
            onView(withId(R.id.menu_notification_summary)).perform(scrollTo(), click());
        } else {
            disableAccessibility();
            assertTrue(ganimede.prefs().edit().putBoolean("quick_lock", true).commit());
            onView(withId(R.id.home_screen)).perform(WidgetPanelKit.DOUBLE_TAP_EMPTY_HOME);
        }
        View explanation = WidgetPanelKit.capture(R.id.ask_message);
        assertBounds(R.id.ask_message);
        reset(homeKey, explanation);
        onView(withId(R.id.ask_message)).check(doesNotExist());
        assertCleanHome();
        if (notification) {
            assertFalse("dismiss restores the summary toggle", ganimede.prefs().getBoolean("summary", false));
            assertFalse("dismiss removes the unapproved app", ganimede.prefs().getStringSet("summary_apps", java.util.Set.of())
                    .contains("com.google.android.deskclock"));
        }
    }

    @Test public void screenOffDoesNotDismissSettingsExplanation() throws Exception {
        openSettingsExplanation();
        sleepAndWake(null, () -> Shell.run("input keyevent KEYCODE_SLEEP"));
        WidgetPanelKit.inFocusedDialog(R.id.ask_message); // a default root before the dialog has the focus back is the page below it
        assertBounds(R.id.ask_message);
        assertTrue("screen-off is not a refusal in Settings", ganimede.prefs().getBoolean("quick_lock", false));
        onView(withId(R.id.ask_negative)).perform(click());
        ganimede.awaitPref("quick_lock", false);
    }

    @Test public void configurationRecreationKeepsSettingsExplanation() throws Exception {
        openSettingsExplanation();
        settings.recreate();
        WidgetPanelKit.inFocusedDialog(R.id.ask_message); // the dialog shown again on the new page, once its window has the focus
        assertBounds(R.id.ask_message);
        assertTrue("configuration is not a refusal in Settings", ganimede.prefs().getBoolean("quick_lock", false));
        onView(withId(R.id.ask_negative)).perform(click());
        ganimede.awaitPref("quick_lock", false);
    }

    private void openSettingsExplanation() {
        start("");
        settings = ActivityScenario.launch(new Intent().setClassName(GanimedeRule.PKG, ganimede.settingsClass()));
        onView(withId(R.id.settings_gestures)).perform(scrollTo(), click());
        disableAccessibility();
        onView(SettingsPress.toggle("quick_lock")).perform(scrollTo(), click());
        assertBounds(R.id.ask_message);
    }

    private void disableAccessibility() {
        accessibilityServices = Shell.run("settings get secure enabled_accessibility_services").trim();
        Shell.run("settings delete secure enabled_accessibility_services");
    }

    @Test public void screenOffInBackgroundDoesNotSuppressNextEntrance() throws Exception {
        startWithAnimations();
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        Shell.run("am start -W -a android.settings.SETTINGS");
        assertTrue("system Settings in front", device.wait(d -> "com.android.settings".equals(d.getCurrentPackageName()), 10_000));
        awaitHomeStopped();
        sleepAndWake(null, () -> Shell.run("input keyevent KEYCODE_SLEEP"));
        assertTrue("unlock must keep the same app in front",
                device.wait(d -> "com.android.settings".equals(d.getCurrentPackageName()), 10_000));
        float[] entrance = entranceAtResume(device::pressBack);
        assertEquals("a background reset must not skip the next entrance", 0f, entrance[0], 0f);
        assertTrue("favourite starts below its resting bounds", entrance[1] > 0);
    }

    @Test public void screenOffOnHomeSkipsEntranceOnWake() throws Exception {
        startWithAnimations();
        float[] entrance = entranceAtResume(() -> sleepAndWake(null, () -> Shell.run("input keyevent KEYCODE_SLEEP")));
        assertEquals("unlock leaves the favourite fully visible", 1f, entrance[0], 0f);
        assertEquals("unlock keeps the favourite at rest", 0f, entrance[1], 0f);
        assertCleanHome();
    }

    private void startWithAnimations() {
        animatorScale = Shell.run("settings get global animator_duration_scale").trim();
        Shell.run("settings put global animator_duration_scale 3");
        start("");
        onView(withId(R.id.folder_row)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertTrue("this regression needs real entrance animations", ValueAnimator.areAnimatorsEnabled());
        });
        ViewConditionIdlingResource.await("initial entrance ended", WidgetPanelKit.capture(R.id.folder_row),
                v -> v.getAlpha() == 1 && v.getTranslationY() == 0);
    }

    /**
     * Settings in front stops the Home by itself, but not at once: wait for that stop, as an event, before the screen goes off.
     * moveToState(CREATED) would instead put ActivityScenario's EmptyActivity over Settings if the stop had not come yet.
     */
    private void awaitHomeStopped() {
        Activity[] owner = new Activity[1];
        home.onActivity(a -> owner[0] = a);
        ActivityLifecycleMonitor monitor = ActivityLifecycleMonitorRegistry.getInstance();
        IdlingResource.ResourceCallback[] waiting = new IdlingResource.ResourceCallback[1];
        IdlingResource stopped = new IdlingResource() {
            @Override public String getName() { return "Home stopped behind Settings"; }
            @Override public boolean isIdleNow() { return monitor.getLifecycleStageOf(owner[0]) == Stage.STOPPED; }
            @Override public void registerIdleTransitionCallback(ResourceCallback c) { waiting[0] = c; }
        };
        ActivityLifecycleCallback heard = (a, stage) -> {
            if (a == owner[0] && stage == Stage.STOPPED && waiting[0] != null) waiting[0].onTransitionToIdle();
        };
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> monitor.addLifecycleCallback(heard));
        IdlingRegistry.getInstance().register(stopped);
        try { onIdle(); } finally {
            IdlingRegistry.getInstance().unregister(stopped);
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> monitor.removeLifecycleCallback(heard));
        }
    }

    private float[] entranceAtResume(Runnable action) throws InterruptedException {
        float[] entrance = {Float.NaN, Float.NaN};
        ganimede.awaitResumed(GanimedeRule.PKG + ".MainActivity", action, a -> {
            View favourite = a.findViewById(R.id.folder_row);
            entrance[0] = favourite.getAlpha();
            entrance[1] = favourite.getTranslationY();
        });
        return entrance;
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
        assertBounds(id, view -> view);
    }

    /** A sheet longer than the screen scrolls inside its frame (Motion's Pull): the frame is what must sit in the window. */
    private static void assertSheetBounds(int id) {
        assertBounds(id, view -> {
            View frame = (View) view.getParent();
            assertTrue("the sheet scrolls inside its frame", frame instanceof ScrollView);
            return frame;
        });
    }

    private static void assertBounds(int id, UnaryOperator<View> shown) {
        onView(withId(id)).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            View frame = shown.apply(view);
            Rect bounds = WidgetPanelKit.bounds(frame), window = WidgetPanelKit.bounds(frame.getRootView());
            assertTrue("view has positive bounds inside its window: " + bounds, bounds.width() > 0 && bounds.height() > 0 && window.contains(bounds));
        });
    }

    /** ActivityScenario.recreate resumes first: inspect the real stopped snapshot as well, before it can be replaced. */
    private static final class SavedHome implements Application.ActivityLifecycleCallbacks, AutoCloseable {
        private Activity owner;
        private Bundle state;

        SavedHome(ActivityScenario<Activity> scenario) {
            scenario.onActivity(a -> {
                owner = a;
                a.registerActivityLifecycleCallbacks(this);
            });
        }

        void assertNoTransientState() {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                assertNotNull("Android saved the stopped Home", state);
                assertFalse("process recreation must not restore the list", state.getBoolean("list"));
                assertEquals("process recreation must not restore the query", "", state.getString("query", ""));
                assertFalse("process recreation must not restore search mode", state.getBoolean("searching"));
                assertFalse("process recreation must not restore the panel", state.containsKey("widget_panel_page"));
                Bundle window = state.getBundle("android:viewHierarchyState");
                assertNotNull("Android saved the window hierarchy", window);
                android.util.SparseArray<android.os.Parcelable> views = window.getSparseParcelableArray("android:views");
                assertNotNull("Android saved its views", views);
                assertTrue("automatic view saving must not retain the old search text", views.get(R.id.app_search) == null);
            });
        }

        @Override public void onActivitySaveInstanceState(Activity a, Bundle out) { state = out; }
        @Override public void onActivityCreated(Activity a, Bundle b) {}
        @Override public void onActivityStarted(Activity a) {}
        @Override public void onActivityResumed(Activity a) {}
        @Override public void onActivityPaused(Activity a) {}
        @Override public void onActivityStopped(Activity a) {}
        @Override public void onActivityDestroyed(Activity a) {}
        @Override public void close() {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> owner.unregisterActivityLifecycleCallbacks(this));
        }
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
