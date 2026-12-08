package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.matcher.RootMatchers.withDecorView;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.content.Context;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.os.Process;
import android.view.View;
import android.widget.ImageView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Tap;
import androidx.test.platform.app.InstrumentationRegistry;

import org.hamcrest.Matcher;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Folders holding real Clock Stopwatch widgets on the Home (issue 198's fixture, shared with issue 237): what is saved, the
 * Home, a folder's pop-up, its widgets' menu and the destination sheet of "Move to…". Folder widgets are stored as the panel's,
 * "id" or "id:height" (dp).
 */
final class FolderWidgetKit implements AutoCloseable {
    static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity",
            CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock",
            CONTACTS = "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";
    /** The user's folder of issue 198: Calendar and Clock, with one Stopwatch widget. */
    static final List<String> APPS = List.of(CALENDAR, CLOCK);
    /** A folder's own "Rows" past any screen: its card goes up to the tallest a folder's card can be (FolderLook.folderHeight). */
    static final int ALL_ROWS = 99;

    private final GanimedeRule ganimede;
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    final WidgetPanelKit widgets = new WidgetPanelKit();
    ActivityScenario<Activity> home;

    FolderWidgetKit(GanimedeRule ganimede) {
        this.ganimede = ganimede;
    }

    @Override public void close() {
        if (home != null) home.close();
        widgets.close();
    }

    /** The JSON of a folder: its name, apps and widget entries. */
    static String folder(String name, List<String> apps, List<String> widgetEntries) throws JSONException {
        return new JSONObject().put("name", name).put("where", "fav").put("apps", new JSONArray(apps))
                .put("widgets", new JSONArray(widgetEntries)).toString();
    }

    /** The same with its own "Rows". */
    static String folder(String name, List<String> apps, List<String> widgetEntries, int rows) throws JSONException {
        return new JSONObject(folder(name, apps, widgetEntries)).put("rows", rows).toString();
    }

    /** Issue 198's folder saved as the Home's only folder favourite: ConWidget, Calendar, Clock and a real Stopwatch widget; its id. */
    int saveTheUsersFolder() throws JSONException {
        Notifications.noClock();
        int id = widgets.stopwatches(1).get(0);
        assertTrue("folder fixture saved", ganimede.seed().putString("fav", "f:wid")
                .putString("folder:wid", folder("ConWidget", APPS, List.of(String.valueOf(id)))).commit());
        return id;
    }

    static List<String> entries(List<Integer> ids) {
        List<String> out = new ArrayList<>();
        for (int id : ids) out.add(String.valueOf(id));
        return out;
    }

    /** Every app of this phone's own profile a launcher lists, as folders store them, the launcher itself left out. */
    List<String> launchable() {
        List<String> out = new ArrayList<>();
        for (LauncherActivityInfo info : app.getSystemService(LauncherApps.class).getActivityList(null, Process.myUserHandle()))
            if (!info.getComponentName().getPackageName().equals(GanimedeRule.PKG)) out.add(info.getComponentName().flattenToString());
        Collections.sort(out);
        return out;
    }

    // ---- the Home and a folder's pop-up

    /** The Home once the first folder favourite's miniature icons are drawn (they come with the asynchronous app load). */
    void launchHome() {
        launchHome(2);
    }

    /** The same for a first folder favourite of {@code icons} miniature icons (0: a folder of no apps). */
    void launchHome(int icons) {
        if (home != null) WidgetPanelKit.destroyForRelaunch(home);
        home = WidgetPanelKit.launchHome();
        ViewConditionIdlingResource.await("the folder's apps loaded", WidgetPanelKit.capture(R.id.home_screen), v -> {
            View row = v.findViewById(R.id.folder_row);
            return row != null && WidgetPanelKit.descendants(row, ImageView.class).size() >= icons;
        });
    }

    /** The folder favourite {@code id}'s row on the Home (a folder can also be a row of the A-Z list). */
    static Matcher<View> folderRow(String id) {
        return allOf(WidgetPanelKit.entry(R.id.folder_row, "f:" + id), isDescendantOfA(withId(R.id.home_favourites_panel)));
    }

    /** Opens the favourite folder {@code id} and returns its pop-up, open and at rest. */
    static View openFolder(String id) {
        View homeView = WidgetPanelKit.awaitHomeFocus();
        onView(folderRow(id)).inRoot(withDecorView(is(homeView.getRootView()))).perform(click());
        View popup = WidgetPanelKit.captureInDialog(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder opening", popup, v -> v.hasWindowFocus()
                && v.isLaidOut() && v.getScaleX() == 1 && v.getScaleY() == 1 && v.getAlpha() == 1);
        return popup;
    }

    /** Back closes the open pop-up; the Home has the focus again. */
    static void closeFolder(View popup) {
        pressBack();
        ViewConditionIdlingResource.await("Back closed the pop-up", popup, v -> !v.isAttachedToWindow());
        WidgetPanelKit.awaitHomeFocus();
    }

    /** The folder favourite {@code id}'s menu ("Edit pop-up"): a long press on its row on the Home. */
    static void openFolderMenu(String id) {
        View homeView = WidgetPanelKit.awaitHomeFocus();
        onView(folderRow(id)).inRoot(withDecorView(is(homeView.getRootView()))).perform(longClick());
        WidgetPanelKit.awaitSheet(R.id.menu_sheet);
    }

    /**
     * Whether the folder {@code id}'s apps alone pass the X rows a folder's card holds (a precondition, read from the views):
     * saved with ALL_ROWS, its card is the tallest a folder's is, and the list still scrolls. Opens and closes its pop-up;
     * returns the list's height then, the room of X rows of apps (px).
     */
    static int roomOfXRows(String id) {
        View popup = openFolder(id);
        View scroll = popup.findViewById(R.id.folder_scroll);
        assertTrue("fixture: folder " + id + "'s apps do not fill its X rows (not enough apps on this device)",
                scroll.canScrollVertically(1));
        int room = scroll.getHeight();
        closeFolder(popup);
        return room;
    }

    /** The {@code index}-th widget of the open pop-up, in order. */
    static Matcher<View> folderWidget(int index) {
        return WidgetPanelKit.nth(R.id.folder_widget, R.id.folder_card, index);
    }

    /** A long press on the pop-up's {@code index}-th widget, and its menu open. */
    static void openWidgetMenu(int index) {
        onView(folderWidget(index)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).perform(longPressVisibleCenter());
        WidgetPanelKit.awaitSheet(R.id.menu_sheet);
    }

    /** Espresso's longClick wants 90% of the view shown; a finger presses any visible part, so a widget taller than its card is pressed where it shows. */
    private static ViewAction longPressVisibleCenter() {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "long press the visible centre"; }
            @Override public void perform(UiController ui, View view) {
                Tap.LONG.sendTap(ui, GeneralLocation.VISIBLE_CENTER.calculateCoordinates(view), Press.FINGER.describePrecision(), 0, 0);
            }
        };
    }

    /**
     * The real app widget a {@code folder_widget} view holds. In every pop-up, a folder's or the Ganimede button's, that id
     * names the widget's cell (WidgetColumn), with the AppWidgetHostView inside it, alone.
     */
    static AppWidgetHostView hostIn(View folderWidget) {
        assertTrue("folder_widget is the widget itself, not its cell", !(folderWidget instanceof AppWidgetHostView));
        List<AppWidgetHostView> hosts = WidgetPanelKit.descendants(folderWidget, AppWidgetHostView.class);
        assertTrue("a widget's cell holds its widget alone, found " + hosts.size(), hosts.size() == 1);
        return hosts.get(0);
    }

    /** The app widget ids the pop-up shows, top to bottom. */
    static List<Integer> shownWidgetIds(View popup) {
        List<Integer> out = new ArrayList<>();
        for (View cell : WidgetPanelKit.descendantsWithId(popup.findViewById(R.id.folder_card), R.id.folder_widget))
            out.add(hostIn(cell).getAppWidgetId());
        return out;
    }

    /** The host view of that app widget in the pop-up. */
    static AppWidgetHostView shownWidget(View popup, int appWidgetId) {
        for (View cell : WidgetPanelKit.descendantsWithId(popup.findViewById(R.id.folder_card), R.id.folder_widget))
            if (hostIn(cell).getAppWidgetId() == appWidgetId) return hostIn(cell);
        throw new AssertionError("widget " + appWidgetId + " is not in the open pop-up");
    }

    /** The height in dp the pop-up draws that app widget at. */
    int heightDp(View popup, int appWidgetId) {
        return Math.round(shownWidget(popup, appWidgetId).getHeight() / density());
    }

    /** The px the open one-column pop-up's apps take: each entry is a row. */
    static int appRowsPx(View popup) {
        int px = 0;
        for (View entry : WidgetPanelKit.descendantsWithId(popup.findViewById(R.id.folder_card), R.id.folder_entry)) px += entry.getHeight();
        return px;
    }

    /** The pop-up's widget handle is shown: "Resize" took effect. */
    static void awaitHandle(View popup) {
        ViewConditionIdlingResource.await("the pop-up focused, its widget with the panel's handle", popup, v -> {
            View handle = v.findViewById(R.id.widget_panel_handle);
            return v.hasWindowFocus() && handle != null && handle.isShown();
        });
    }

    // ---- "Move to…": the destination sheet

    /** Taps the {@code index}-th row with this id of the sheet that holds it, once that sheet has the focus. */
    static void tapRow(int id, int index) {
        Matcher<View> row = WidgetPanelKit.nth(id, R.id.menu_sheet, index);
        ViewConditionIdlingResource.await("the sheet with row " + id + " focused", WidgetPanelKit.capture(row), View::hasWindowFocus);
        onView(row).inRoot(WidgetPanelKit.dialogWith(id)).perform(click());
    }

    /** The open sheet that holds the row {@code id}, focused. */
    static View sheetWith(int id) {
        View row = WidgetPanelKit.capture(WidgetPanelKit.nth(id, R.id.menu_sheet, 0));
        View sheet = row;
        while (sheet.getId() != R.id.menu_sheet) sheet = (View) sheet.getParent();
        ViewConditionIdlingResource.await("the sheet with row " + id + " focused", sheet, View::hasWindowFocus);
        return sheet;
    }

    /** The sheet {@code sheet} has closed and the window {@code under} has the focus again: what the tap was going to do is done. */
    static void awaitClosed(View sheet, View under) {
        ViewConditionIdlingResource.await("the sheet closed", sheet, v -> !v.isAttachedToWindow());
        ViewConditionIdlingResource.await("the window under it focused again", under, View::hasWindowFocus);
    }

    /** The name Widgets.pick gives the thread that reads the providers before the widget list opens. */
    static final String PICKER_THREAD = "widget-picker";

    /**
     * Waits until the widget list's job has ended, if a tap started it: every live thread named {@link #PICKER_THREAD}
     * (lot 237 defect 5: by its exact name, not any "Thread-N"); a list it was going to open has been posted by then, and
     * Espresso's idle main thread shows it. Event-driven: a watcher joins the threads and wakes Espresso.
     */
    static void awaitWidgetPicker() {
        List<Thread> started = new ArrayList<>();
        for (Thread t : Thread.getAllStackTraces().keySet()) if (t.getName().equals(PICKER_THREAD)) started.add(t);
        androidx.test.espresso.IdlingResource done = new androidx.test.espresso.IdlingResource() {
            @Override public String getName() { return "the widget list's job ended"; }
            @Override public boolean isIdleNow() {
                for (Thread t : started) if (t.isAlive()) return false;
                return true;
            }
            @Override public void registerIdleTransitionCallback(ResourceCallback callback) {
                Thread watcher = new Thread(() -> {
                    for (Thread t : started) {
                        try { t.join(); } catch (InterruptedException e) { return; }
                    }
                    callback.onTransitionToIdle();
                }, "join the widget list's job");
                watcher.setDaemon(true);
                watcher.start();
            }
        };
        androidx.test.espresso.IdlingRegistry.getInstance().register(done);
        try {
            androidx.test.espresso.Espresso.onIdle();
        } finally {
            androidx.test.espresso.IdlingRegistry.getInstance().unregister(done);
        }
    }

    // ---- what is saved

    JSONObject saved(String id) throws JSONException {
        return new JSONObject(ganimede.prefs().getString("folder:" + id, "{}"));
    }

    /** A folder's saved widget entries ("id" or "id:height"), [] when it has none. */
    List<String> savedWidgets(String id) throws JSONException {
        List<String> out = new ArrayList<>();
        JSONArray w = saved(id).optJSONArray("widgets");
        if (w != null) for (int i = 0; i < w.length(); i++) out.add(w.getString(i));
        return out;
    }

    List<String> savedApps(String id) throws JSONException {
        List<String> out = new ArrayList<>();
        JSONArray a = saved(id).optJSONArray("apps");
        if (a != null) for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        return out;
    }

    /** Waits for the folder's saved widget entries to be {@code want}. */
    void awaitWidgets(String id, List<String> want) throws InterruptedException {
        ganimede.awaitPref("folder:" + id, "folder " + id + " with the widgets " + want, v -> {
            try { return savedWidgets(id).equals(want); } catch (JSONException e) { return false; }
        });
    }

    /** The ids the launcher's widget host (Widgets: host id 1024) still holds. */
    List<Integer> bound() {
        List<Integer> out = new ArrayList<>();
        for (int id : new AppWidgetHost(app, 1024).getAppWidgetIds()) out.add(id);
        return out;
    }

    /** The density of the screen, px a dp. */
    float density() {
        return app.getResources().getDisplayMetrics().density;
    }

    /** A height on the handle's 4 dp grid. */
    static int step(int dp) {
        return Math.round(dp / 4f) * 4;
    }
}
