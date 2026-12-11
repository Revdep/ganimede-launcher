package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.FolderReorderFlow.inPopup;
import static org.hamcrest.Matchers.anything;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Bitmap;
import android.os.Process;
import android.view.View;
import android.widget.Adapter;
import android.widget.AdapterView;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.platform.view.inspector.WindowInspectorCompat;
import androidx.test.runner.lifecycle.Stage;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * What changes an open folder pop-up, and what closes it (were steps of e2e/sections/12-folders-b.sh). Each check, and the
 * assertion that replaced it:
 * <pre>
 * Folders: an icon's menu in the pop-up takes it out with Rimuovi dalla cartella, an app or a pinned shortcut (082)
 *   the shortcut's menu has Rimuovi dalla cartella               removeFromFolderTakesOutAShortcutThenAnApp: the row tapped by id
 *   the shortcut is no longer stored                             until folder:sc lacks zz1
 *   the pop-up shows it gone, Clock still there                  until the open pop-up has no Zz Posta entry and has Clock's
 *   Clock's menu has Rimuovi dalla cartella                      the row tapped by id
 *   Clock is no longer stored                                    until folder:sc lacks deskclock (and the pop-up drops Clock)
 *   the icon picked from the in-folder menu is saved             anIconPickedFromTheEntryMenuIsDrawnByTheOpenPopUp: until icon:Calendar is stored
 *   the open pop-up draws the new icon                           the picker gone, the same pop-up's card built again, Calendar's icon drawn differently
 *   renamed from the in-folder menu: the open pop-up shows it    aRenameFromTheEntryMenuShowsInTheOpenPopUp: until rn:Calendar is
 *                                                                AgendaZz and the open pop-up's Calendar label says it
 * Folders: another app's update doesn't rebuild the open pop-up; one of its apps removed mid-drag waits for the finger (082)
 *   fixture app installed                                        tools/instrument.sh installs it; its APK path read with pm path
 *   (a ko) Ganimede never logged "apps loaded" after the update  anotherAppsUpdateLeavesTheOpenPopUpAlone: until the fixture's row on
 *                                                                the favourites is built again by the reload
 *   the reload logs its timings and indexes shortcuts after it   no view shows it: timeout 10 logcat -m 1 for "shortcuts indexed in"
 *   the pop-up is the same window after another app's update     the one folder_popup on screen is the one opened, its card the same
 *   the pop-up is still open                                     Contacts' entry displayed
 *   (a ko) the fixture app is still installed                    anAppRemovedMidDragWaitsForTheFinger: pm uninstall says Success
 *   (a ko) "apps loaded" after the uninstall                     until the Home's favourites (rebuilt by the reload) lose the fixture
 *   while the finger is down the pop-up is not rebuilt           its card the same, the fixture's entry still in it
 *   the drag held across the uninstall saved its order           until folder:ord is deskclock, contacts, calendar
 *   after the lift the pop-up is built again without the app     until the open pop-up has no fixture entry
 *   the pop-up is open                                           Contacts' entry displayed
 *   (a ko) the fixture app could not be reinstalled              pm install -r of the APK kept before says Success
 * Folders: New folder made from an open pop-up replaces it, never stacks over it (c3 P2-1)
 *   one pop-up card on screen after the new folder opened        aNewFolderFromAnOpenPopUpReplacesIt: Aggiungi a una cartella,
 *                                                                Nuova cartella, Crea, Più tardi by id; the old pop-up gone, one on screen
 *   Back closes the only pop-up, none is left under it           the new pop-up gone, none on screen
 * Folders: Home closes an open pop-up (c3 M1)
 *   Home closed the pop-up                                       homeClosesAnOpenPopUpAndAFoldersMenu: the HOME intent, the pop-up gone
 *   Home closed the folder's menu                                the folder row's menu (Rinomina shown) gone after the HOME intent
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
public final class FolderPopupFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity";
    private static final String CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    private static final String CONTACTS = "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";
    static final String FIXTURE_PKG = "org.ganimede.fixture", FIXTURE = FIXTURE_PKG + "/" + FIXTURE_PKG + ".Open";
    private static final String SHORTCUT = "s:org.ganimede.e2e|zz1|Zz Posta";
    /** Clock, a pinned shortcut and Calendar, the folder Scorciatoie on the favourites. */
    private static final String SC = "{\"name\":\"Scorciatoie\",\"where\":\"fav\",\"apps\":[\"" + CLOCK + "\",\"" + SHORTCUT
            + "\",\"" + CALENDAR + "\"]}";
    /** The folder Ordine: Calendar, Clock, Contacts, and the apps after them. */
    private static final String ORD = "{\"name\":\"Ordine\",\"where\":\"fav\",\"apps\":[\"" + CALENDAR + "\",\"" + CLOCK + "\",\"" + CONTACTS + "\"";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void removeFromFolderTakesOutAShortcutThenAnApp() throws Exception {
        View popup = start(SHORTCUT);

        inPopup(SHORTCUT).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_remove_from_folder);
        ganimede.awaitPref("folder:sc", "the shortcut no longer stored", v -> v != null && !v.toString().contains("zz1"));
        ViewConditionIdlingResource.await("the pop-up shows the shortcut gone, Clock still there", popup, p -> p.hasWindowFocus()
                && entry(p, SHORTCUT) == null && entry(p, CLOCK) != null);
        inPopup(CLOCK).check(matches(isDisplayed()));

        inPopup(CLOCK).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_remove_from_folder);
        ganimede.awaitPref("folder:sc", "Clock no longer stored", v -> v != null && !v.toString().contains("deskclock"));
        ViewConditionIdlingResource.await("the pop-up shows Clock gone, Calendar still there", popup, p -> p.hasWindowFocus()
                && entry(p, CLOCK) == null && entry(p, CALENDAR) != null);
        inPopup(CALENDAR).check(matches(isDisplayed()));
    }

    @Test
    public void anIconPickedFromTheEntryMenuIsDrawnByTheOpenPopUp() throws Exception {
        View popup = start(CALENDAR);
        View card = popup.findViewById(R.id.folder_card);
        Bitmap before = calendarIcon(popup);

        inPopup(CALENDAR).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_app_icon);
        WidgetPanelKit.tapInSheet(R.id.menu_icon_builtin);
        // the search starts with the app's name: its first result, whichever icon the built-in set ranks first
        View grid = WidgetPanelKit.captureInDialog(R.id.icon_picker_grid);
        ViewConditionIdlingResource.await("the picker shows results for Calendar", grid, g -> {
            Adapter items = ((AdapterView<?>) g).getAdapter();
            return g.hasWindowFocus() && items != null && items.getCount() > 0;
        });
        onData(anything()).inAdapterView(withId(R.id.icon_picker_grid)).atPosition(0).perform(click());

        ganimede.awaitPref("icon:" + CALENDAR, "an icon saved for Calendar", v -> v != null);
        ViewConditionIdlingResource.await("the picker closed", grid, g -> !g.isAttachedToWindow());
        ViewConditionIdlingResource.await("the open pop-up built again", popup, p -> p.hasWindowFocus() && !card.isAttachedToWindow());
        assertNotEquals("the open pop-up still draws Calendar's old icon", 0, Pictures.diff(before, calendarIcon(popup)));
    }

    @Test
    public void aRenameFromTheEntryMenuShowsInTheOpenPopUp() throws Exception {
        View popup = start(CALENDAR);

        inPopup(CALENDAR).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_rename);
        type("AgendaZz");
        WidgetPanelKit.tapInSheet(R.id.ask_positive);

        ganimede.awaitPref("rn:" + CALENDAR, "AgendaZz");
        ViewConditionIdlingResource.await("the open pop-up shows AgendaZz", popup, p -> {
            View calendar = entry(p, CALENDAR);
            TextView label = calendar == null ? null : calendar.findViewById(R.id.entry_label);
            return p.hasWindowFocus() && label != null && "AgendaZz".contentEquals(label.getText());
        });
    }

    @Test
    public void anotherAppsUpdateLeavesTheOpenPopUpAlone() throws Exception {
        String apk = keepFixtureApk();
        assertTrue(ganimede.seed().putString("folder:ord", ORD + "]}").putString("fav", "f:ord\n" + FIXTURE).commit());
        ganimede.launchHome();
        View favourites = WidgetPanelKit.capture(R.id.home_favourites); // the fixture there too: its row is built again when the reload lands
        View popup = FolderReorderFlow.open(CONTACTS);
        View card = popup.findViewById(R.id.folder_card);
        View row = WidgetPanelKit.entryIn(favourites, R.id.favourite_row, FIXTURE);
        assertNotNull("the fixture app is not on the favourites", row);
        try {
            Shell.run("logcat -c"); // what follows is the update's reload
            String update = Shell.run("pm install -r " + apk);
            assertTrue("the fixture app could not be updated: " + update, update.contains("Success"));
            ViewConditionIdlingResource.await("Ganimede never reloaded its apps after the update: the fixture's favourite row was not built again",
                    favourites, v -> !row.isAttachedToWindow() && WidgetPanelKit.entryIn(v, R.id.favourite_row, FIXTURE) != null);
            // no view shows the shortcut index: its log line, read with a timeout (issue 113, for the user to decide)
            assertTrue("no \"shortcuts indexed in\" line after the update", logged("shortcuts.indexed.in"));
        } finally {
            Shell.run("rm -f " + apk);
        }
        inPopup(CONTACTS).check(matches(isDisplayed()));
        assertEquals("the pop-up was rebuilt: the pop-ups on screen", List.of(popup), popups());
        assertTrue("the pop-up's card was built again", card.isAttachedToWindow());
    }

    /** An app IN the folder goes while a finger drags an icon: the pop-up waits for the finger (FolderDrag.busy), then is built again without it. */
    @Test
    public void anAppRemovedMidDragWaitsForTheFinger() throws Exception {
        assertTrue(ganimede.seed().putString("folder:ord", ORD + ",\"" + FIXTURE + "\"]}").putString("fav", "f:ord\n" + FIXTURE).commit());
        ganimede.launchHome();
        View favourites = WidgetPanelKit.capture(R.id.home_favourites); // the fixture there too: its row goes when the reload lands
        assertNotNull("the fixture app is not on the favourites", WidgetPanelKit.entryIn(favourites, R.id.favourite_row, FIXTURE));
        View popup = FolderReorderFlow.open(FIXTURE);
        View card = popup.findViewById(R.id.folder_card);
        int[] contacts = FolderReorderFlow.centre(CONTACTS);
        float dp = popup.getResources().getDisplayMetrics().density;
        String apk = keepFixtureApk(), back;
        String[] uninstall = new String[1];
        Thread gone = new Thread(() -> uninstall[0] = Shell.run("pm uninstall " + FIXTURE_PKG));
        try {
            inPopup(CALENDAR).perform(Hand.gesture("hold Calendar while the fixture app goes, then drop it on Contacts", hand -> {
                hand.press();
                hand.awaitMenu(popup, R.id.menu_remove_from_folder);
                float[] at = hand.at();
                hand.moveTo(at[0], at[1] + 16 * dp, 0); // past the touch slop: the menu closes, the drag starts
                hand.await("the menu closed for the drag", hand.menu(), v -> !v.isAttachedToWindow() && popup.hasWindowFocus());
                gone.start();
                hand.await("Ganimede reloaded its apps without the fixture", favourites,
                        v -> WidgetPanelKit.entryIn(v, R.id.favourite_row, FIXTURE) == null);
                assertTrue("the pop-up was rebuilt under the finger", card.isAttachedToWindow() && entry(popup, FIXTURE) != null);
                hand.moveTo(contacts[0], contacts[1], 0);
                hand.release();
            }));
            List<String> moved = List.of("deskclock", "contacts", "calendar");
            ganimede.awaitPref("folder:ord", "the drag held across the uninstall: " + moved, v -> ours().equals(moved));
            ViewConditionIdlingResource.await("after the lift the pop-up is built again without the removed app", popup,
                    p -> p.hasWindowFocus() && entry(p, FIXTURE) == null && entry(p, CONTACTS) != null);
            inPopup(CONTACTS).check(matches(isDisplayed()));
        } finally {
            gone.join(); // here, not in the gesture (main thread); and a gesture that failed leaves no uninstall racing the reinstall
            back = reinstall(apk); // other tests use it
            Shell.run("rm -f " + apk);
        }
        assertTrue("the fixture app is still installed: " + uninstall[0], uninstall[0].contains("Success"));
        assertTrue("the fixture app could not be reinstalled: " + back, back.contains("Success"));
    }

    @Test
    public void aNewFolderFromAnOpenPopUpReplacesIt() throws Exception {
        View popup = start("folder:ord", ORD + "]}", "f:ord", CLOCK);

        inPopup(CALENDAR).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_add_to_folder);
        WidgetPanelKit.tapInSheet(R.id.menu_new_folder);
        View name = WidgetPanelKit.captureInDialog(R.id.ask_input);
        type("Altra");
        WidgetPanelKit.tapInSheet(R.id.ask_positive); // Crea
        ViewConditionIdlingResource.await("the folder name's dialog closed", name, v -> !v.isAttachedToWindow());
        WidgetPanelKit.tapInSheet(R.id.ask_negative); // Più tardi: the new folder's pop-up opens

        ViewConditionIdlingResource.await("the old pop-up closed", popup, v -> !v.isAttachedToWindow());
        View fresh = WidgetPanelKit.captureInDialog(R.id.folder_popup);
        ViewConditionIdlingResource.await("the new folder's pop-up focused", fresh, View::hasWindowFocus);
        assertEquals("pop-ups on screen after the new folder opened", List.of(fresh), popups());

        pressBack();
        ViewConditionIdlingResource.await("Back closed the new pop-up", fresh, v -> !v.isAttachedToWindow());
        assertEquals("an older pop-up was left open under the new one", List.of(), popups());
    }

    @Test
    public void homeClosesAnOpenPopUpAndAFoldersMenu() throws Exception {
        View popup = start("folder:ord", ORD + "]}", "f:ord", CLOCK);
        ganimede.pressHome();
        ViewConditionIdlingResource.await("Home closed the pop-up", popup, v -> !v.isAttachedToWindow());

        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.folder_row)).perform(longClick());
        WidgetPanelKit.inFocusedDialog(R.id.menu_rename).check(matches(isDisplayed()));
        View menu = WidgetPanelKit.captureInDialog(R.id.menu_rename);
        ganimede.pressHome();
        ViewConditionIdlingResource.await("Home closed the folder's menu", menu, v -> !v.isAttachedToWindow());
    }

    /**
     * Issue 257: a pop-up left open behind an app (the agenda after a tap on an event, the widget panel, a folder's widget: here a
     * folder's pop-up, an app started over it) is gone when the Home comes back from that app, before the Home shows: closed
     * with its animation it was still on the Home's window and Android's return showed it for 4-7 frames.
     */
    @Test
    public void aPopUpLeftBehindAnAppIsGoneWhenTheHomeResumes() throws Exception {
        View popup = start("folder:ord", ORD + "]}", "f:ord", CLOCK);
        Intent clock = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(ComponentName.unflattenFromString(CLOCK)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ganimede.awaitStage(ganimede.mainClass(), Stage.STOPPED,
                () -> InstrumentationRegistry.getInstrumentation().getTargetContext().startActivity(clock), a -> {});
        assertTrue("fixture: the pop-up stays open behind the app", popup.isAttachedToWindow());

        boolean[] open = new boolean[1];
        ganimede.pressHome(home -> open[0] = popup.isAttachedToWindow());
        assertFalse("back on the Home from an app: the pop-up left open behind it was still on screen when the Home resumed"
                + " (closing with its animation, seen over the Home)", open[0]);
    }

    /**
     * Issue 264: an open pop-up scrolled down and built again (here the system's day/night switch repaints it, as an app
     * renamed or a new icon does) draws its first frame where it was, never the folder's start first: the scroll came back
     * with a post, after a frame of the new ScrollView at 0.
     */
    @Test
    public void aRebuiltPopUpKeepsItsScrollFromTheFirstFrame() throws Exception {
        List<String> apps = new ArrayList<>(); // every app of the device: more rows than the pop-up shows
        for (LauncherActivityInfo info : InstrumentationRegistry.getInstrumentation().getTargetContext().getSystemService(LauncherApps.class)
                .getActivityList(null, Process.myUserHandle()))
            if (!info.getComponentName().getPackageName().equals(GanimedeRule.PKG)) apps.add(info.getComponentName().flattenToString());
        String all = new JSONObject().put("name", "Tutte").put("where", "fav").put("apps", new JSONArray(apps)).toString();
        View popup = start("folder:all", all, "f:all", apps.get(0));
        ScrollView before = popup.findViewById(R.id.folder_scroll);
        assertTrue("fixture: the pop-up of " + apps.size() + " apps scrolls", before.canScrollVertically(1));
        inPopup(apps.get(apps.size() - 1)).perform(scrollTo());
        ViewConditionIdlingResource.await("the pop-up scrolled to its last app", before, v -> v.getScrollY() > 0 && !v.isLayoutRequested());
        int scrolled = before.getScrollY();

        boolean night = popup.getResources().getConfiguration().isNightModeActive();
        try (Drawn<Scroll> drawn = new Drawn<>(popup, () -> {
            View scroll = popup.findViewById(R.id.folder_scroll);
            return new Scroll(scroll != before, scroll == null ? -1 : scroll.getScrollY());
        })) {
            ganimede.night(!night);
            ViewConditionIdlingResource.await("the pop-up built again in the other theme", popup, p -> p.hasWindowFocus()
                    && p.findViewById(R.id.folder_scroll) != before && !p.isLayoutRequested());
            int first = drawn.first("the pop-up built again", Scroll::rebuilt).y();
            assertEquals("first frame of the pop-up built again: its scroll, expected where it was (" + scrolled
                    + " px), not the folder's start", scrolled, first);
        }
    }

    /** A frame of the pop-up: whether its ScrollView is a new one, and how far it is scrolled. */
    private record Scroll(boolean rebuilt, int y) {}

    /**
     * Types in the dialog's field as a person does, a tap first, then puts the keyboard away: shown by itself late, it moved
     * the dialog under the next tap (CI 47556008706, the tap on Crea fell beside it and closed the dialog).
     */
    private static void type(String text) {
        WidgetPanelKit.inFocusedDialog(R.id.ask_input).perform(click(), replaceText(text), closeSoftKeyboard());
    }

    /** The Home with folder Scorciatoie on the favourites, its pop-up open with {@code key} shown. */
    private View start(String key) throws InterruptedException {
        return start("folder:sc", SC, "f:sc", key);
    }

    /** The Home with {@code folder} stored as {@code name} and these favourites, the folder's pop-up open with {@code key} shown. */
    private View start(String name, String folder, String fav, String key) throws InterruptedException {
        assertTrue(ganimede.seed().putString(name, folder).putString("fav", fav).commit());
        ganimede.launchHome();
        return FolderReorderFlow.open(key);
    }

    /** folder:ord's order of Calendar, Clock and Contacts. */
    private List<String> ours() {
        List<String> out = new ArrayList<>(FolderReorderFlow.order(ganimede.prefs()));
        out.retainAll(List.of("calendar", "deskclock", "contacts"));
        return out;
    }

    /**
     * A copy of the fixture app's installed APK, to update or reinstall it from. A run that died between pm uninstall and its
     * finally left the app out and its copy behind: the app goes back in from that copy first.
     */
    static String keepFixtureApk() {
        String copy = "/data/local/tmp/ganimede-fixture.apk";
        if (!Shell.run("pm path " + FIXTURE_PKG).contains("package:")) reinstall(copy);
        String path = Shell.run("pm path " + FIXTURE_PKG).trim().replaceFirst("^package:", "");
        assertTrue("the fixture app is not installed (tools/instrument.sh installs it): " + path, path.endsWith(".apk"));
        Shell.run("cp " + path + " " + copy);
        return copy;
    }

    /** Installs the fixture app from {@code apk} with the permission it was given; returns what pm install said. */
    static String reinstall(String apk) {
        String out = Shell.run("pm install -r " + apk);
        Shell.run("pm grant " + FIXTURE_PKG + " android.permission.POST_NOTIFICATIONS");
        return out;
    }

    /** Ganimede logged a line matching {@code regex} since the log was cleared, or does within 10 s (logcat waits for it). */
    private static boolean logged(String regex) {
        return Shell.run("timeout 10 logcat -m 1 -e " + regex + " -s Ganimede:I").matches("(?s).*" + regex + ".*");
    }

    /** The folder pop-ups attached in every window of the app. */
    private static List<View> popups() {
        List<View> out = new ArrayList<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            try {
                for (View root : WindowInspectorCompat.getGlobalWindowViews()) {
                    View popup = root.findViewById(R.id.folder_popup);
                    if (popup != null && popup.isAttachedToWindow()) out.add(popup);
                }
            } catch (WindowInspectorCompat.ViewRetrievalException e) {
                throw new AssertionError("could not list the app's windows", e);
            }
        });
        return out;
    }

    private static View entry(View popup, String key) {
        return WidgetPanelKit.entryIn(popup, R.id.folder_entry, key);
    }

    /** Calendar's icon in the pop-up, drawn once it shows its final picture. */
    private static Bitmap calendarIcon(View popup) {
        ViewConditionIdlingResource.await("Calendar's icon in the pop-up is final", popup, p -> {
            View calendar = entry(p, CALENDAR);
            return calendar != null && Pictures.settled(calendar.findViewById(R.id.entry_icon), true);
        });
        Bitmap[] drawn = new Bitmap[1];
        inPopup(CALENDAR).check((calendar, missing) -> {
            if (missing != null) throw missing;
            drawn[0] = Pictures.draw(calendar.findViewById(R.id.entry_icon));
        });
        return drawn[0];
    }
}
