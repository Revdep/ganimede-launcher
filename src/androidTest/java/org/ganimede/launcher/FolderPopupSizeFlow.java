package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.NotificationKit.awaitSnapshot;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Rect;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.json.JSONArray;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue 173 (user decision of 2026-12-02): every folder pop-up has the same width, 80 % of the screen, whatever its names,
 * its notification bubble or its columns, and is at most 60 % of the usable height tall; past that only the apps scroll,
 * the title and "Modifica pop-up" stay put. Ids: folder_popup (the pop-up's root), folder_card (its background),
 * folder_scroll (new: the ScrollView holding the widgets and the apps, inside the card), folder_title, folder_edit, folder_entry.
 * R8 strips an id no view has: a NoSuchFieldError on folder_scroll is the red of a dev who has not assigned it yet.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class FolderPopupSizeFlow {
    private static final String CLOCK_APP = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home;

    @After public void close() {
        if (home != null) home.close();
        Notifications.noClock();
    }

    private static String list(List<String> apps) {
        String json = new JSONArray(apps).toString();
        return json.substring(1, json.length() - 1);
    }

    /** The first {@code n} launcher activities that are not the Clock app (it carries the notification of the tests). */
    private static List<String> others(int from, int n) {
        List<String> out = new ArrayList<>(FolderLookFlow.launcherApps(60));
        out.remove(CLOCK_APP);
        return out.subList(from, from + n);
    }

    private void launch() {
        home = WidgetPanelKit.launchHome();
        FolderLookFlow.awaitCatalogue(); // a tap during the rebuild that follows the load lands on a row being removed
    }

    private void open(int index) {
        WidgetPanelKit.awaitHomeFocus();
        onView(FolderLookFlow.at(R.id.folder_row, R.id.home_screen, index)).perform(click());
        View popup = WidgetPanelKit.capture(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder opened and laid out", popup,
                v -> v.hasWindowFocus() && v.getScaleX() == 1 && v.getScaleY() == 1 && FolderLookFlow.entriesLaidOut(v));
    }

    private void closePopup() {
        View popup = WidgetPanelKit.capture(R.id.folder_popup);
        pressBack();
        ViewConditionIdlingResource.await("folder closed", popup, v -> !v.isAttachedToWindow());
    }

    private static int popupWidth() { return WidgetPanelKit.capture(R.id.folder_popup).getWidth(); }

    private static void awaitNotice() {
        View popup = WidgetPanelKit.capture(R.id.folder_popup);
        ViewConditionIdlingResource.await("the notification bubble in the pop-up", popup,
                v -> v.findViewById(R.id.home_notice_row) != null && v.findViewById(R.id.home_notice_row).isShown()
                        && !v.getRootView().isLayoutRequested());
    }

    private void withTimer(View screen) {
        Notifications.noClock();
        Notifications.listenerOn();
        ViewConditionIdlingResource.await("notification listener binding", screen, v -> NotifService.connected);
        Notifications.timer();
        awaitSnapshot(screen, "the timer reached the app", all -> all.stream().anyMatch(n -> n.getPackageName().equals("com.google.android.deskclock")));
    }

    @Test public void sameWidthWithAndWithoutANotification() {
        List<String> quiet = others(0, 3), busy = new ArrayList<>(others(3, 2));
        busy.add(CLOCK_APP);
        ganimede.seed().putBoolean("notif_preview", true).putString("fav", "f:quiet\nf:busy")
                .putString("folder:quiet", FolderLookFlow.folder("Calma", list(quiet)))
                .putString("folder:busy", FolderLookFlow.folder("Piena", list(busy))).commit();
        launch();
        withTimer(WidgetPanelKit.capture(R.id.home_screen));
        open(0);
        int quietWidth = popupWidth();
        closePopup();
        open(1);
        awaitNotice();
        assertEquals("a folder with a notification bubble is as wide as one without (px)", quietWidth, popupWidth(), 1f);
    }

    @Test public void widthStaysWhenANotificationArrives() {
        List<String> apps = new ArrayList<>(others(0, 2));
        apps.add(CLOCK_APP);
        ganimede.seed().putBoolean("notif_preview", true).putString("fav", "f:one")
                .putString("folder:one", FolderLookFlow.folder("Una", list(apps))).commit();
        launch();
        open(0);
        int before = popupWidth();
        assertFalse("fixture: no bubble yet", WidgetPanelKit.capture(R.id.folder_popup).findViewById(R.id.home_notice_row) != null);
        withTimer(WidgetPanelKit.captureInDialog(R.id.folder_popup));
        awaitNotice();
        assertEquals("the pop-up did not widen for the bubble (px)", before, popupWidth(), 1f);
    }

    /** Reproduces release(root) winning the race with a scroll restoration posted during a rebuild. */
    @Test public void releasedPopupDoesNotCrashItsPendingScrollRestore() {
        List<String> apps = others(0, 3);
        ganimede.seed().putString("fav", "f:one")
                .putString("folder:one", FolderLookFlow.folder("Una", list(apps))).commit();
        launch();
        open(0);
        Activity[] owner = {null};
        home.onActivity(activity -> owner[0] = activity);
        onView(withId(R.id.folder_popup)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup))
                .perform(new androidx.test.espresso.ViewAction() {
                    @Override public org.hamcrest.Matcher<View> getConstraints() {
                        return androidx.test.espresso.matcher.ViewMatchers.isDisplayed();
                    }
                    @Override public String getDescription() { return "rebuild then release the popup before its posted scroll restore"; }
                    @Override public void perform(androidx.test.espresso.UiController ui, View view) {
                        View oldScroll = view.findViewById(R.id.folder_scroll);
                        ganimede.prefs().edit().putString("rn:" + apps.get(0), "Rinominata").commit();
                        // Same configuration path as a rotation: it calls reshowIfChanged synchronously.
                        owner[0].onConfigurationChanged(new android.content.res.Configuration(owner[0].getResources().getConfiguration()));
                        View scroll = view.findViewById(R.id.folder_scroll);
                        org.junit.Assert.assertNotSame("fixture: a real rebuild queued its scroll restore", oldScroll, scroll);
                        // Perform the real hierarchy teardown of release(root) before yielding to the posted callback.
                        ((android.view.ViewGroup) scroll).removeAllViews();
                        ((android.view.ViewGroup) view).removeAllViews();
                        boolean[] drained = {false};
                        view.post(() -> drained[0] = true);
                        ViewConditionIdlingResource.await(ui, "pending scroll restore drained", view, v -> drained[0]);
                        assertEquals("the released root stays empty", 0, ((android.view.ViewGroup) view).getChildCount());
                    }
                });
        closePopup();
    }

    /** Renamed apps (a very long name) must not widen the pop-up either: the names are cut. */
    @Test public void sameWidthWhateverTheNamesAre() {
        List<String> longOnes = others(3, 3);
        ganimede.seed().putString("fav", "f:short\nf:long")
                .putString("folder:short", FolderLookFlow.folder("Corta", list(others(0, 3))))
                .putString("folder:long", FolderLookFlow.folder("Lunga", list(longOnes)))
                .putString("rn:" + longOnes.get(0), "Un nome di applicazione davvero molto molto lungo, lungo, lungo e ancora più lungo").commit();
        launch();
        open(0);
        int shortWidth = popupWidth();
        closePopup();
        open(1);
        assertEquals("a long name does not widen the pop-up (px)", shortWidth, popupWidth(), 1f);
    }

    @Test public void tallFolderIsCappedAndScrolls() {
        List<String> apps = FolderLookFlow.launcherApps(40);
        assertTrue("enough installed activities for a tall folder", apps.size() >= 15);
        ganimede.seed().putString("fav", "f:big").putString("folder:big", FolderLookFlow.folder("Grande", list(apps.subList(0, 15)))).commit();
        launch();
        int[] bars = FolderLookFlow.bars();
        open(0);
        View popup = WidgetPanelKit.capture(R.id.folder_popup), scroll = WidgetPanelKit.capture(R.id.folder_scroll);
        View title = WidgetPanelKit.capture(R.id.folder_title), edit = WidgetPanelKit.capture(R.id.folder_edit);
        assertTrue("at most 60 % of the usable height: " + popup.getHeight(), popup.getHeight() <= Math.round(0.6f * (bars[1] - bars[0])) + 1);
        Rect box = WidgetPanelKit.bounds(popup);
        assertTrue("the title is whole inside the pop-up", box.contains(WidgetPanelKit.bounds(title)));
        assertTrue("“Modifica pop-up” is whole inside the pop-up", box.contains(WidgetPanelKit.bounds(edit)));
        Rect titleAt = WidgetPanelKit.bounds(title);
        List<View> entries = WidgetPanelKit.descendantsWithId(scroll, R.id.folder_entry);
        View last = entries.get(entries.size() - 1);
        assertTrue("fixture: the last app is below the visible part", WidgetPanelKit.bounds(last).bottom > WidgetPanelKit.bounds(scroll).bottom);
        for (int i = 0; i < 10 && scroll.canScrollVertically(1); i++) onView(withId(R.id.folder_scroll)).perform(swipeUp());
        ViewConditionIdlingResource.await("the list scrolled to its end", scroll, v -> !v.canScrollVertically(1));
        Rect view = WidgetPanelKit.bounds(scroll);
        assertTrue("the last app is whole inside the scrolled list", view.contains(WidgetPanelKit.bounds(last)));
        assertEquals("the title did not scroll away (px)", titleAt.top, WidgetPanelKit.bounds(title).top, 1f);
        assertTrue("“Modifica pop-up” is still reachable", WidgetPanelKit.bounds(popup).contains(WidgetPanelKit.bounds(edit)));
    }

    /** A guard: a short folder is as tall as its content, nothing to scroll. */
    @Test public void shortFolderIsAsTallAsItsContent() {
        ganimede.seed().putString("fav", "f:few").putString("folder:few", FolderLookFlow.folder("Pochi", list(others(0, 3)))).commit();
        launch();
        open(0);
        View scroll = WidgetPanelKit.capture(R.id.folder_scroll);
        assertEquals("the pop-up is as tall as its card (px)", WidgetPanelKit.capture(R.id.folder_card).getHeight(), WidgetPanelKit.capture(R.id.folder_popup).getHeight(), 1f);
        assertFalse("nothing to scroll", scroll.canScrollVertically(1) || scroll.canScrollVertically(-1));
    }
}
