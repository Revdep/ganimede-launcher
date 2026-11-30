package org.ganimede.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Rect;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * F21, reordering a pop-up folder's icons by long-press and drag (was e2e/sections/12-folders-b.sh "Folders: long-press and
 * drag reorders the icons inside the pop-up, never out of it (082)"), in its two variants: one column, and
 * two (Calendar and Contacts on different rows). The order rules are core's FolderOrderTest; here the real
 * touches. Each check of the shell step (every variant), and the assertion that replaced it:
 * <pre>
 * sees “Contacts”                                                         open(): Contacts shown in the pop-up
 * starting order stored                                                   assertEquals(START, order())
 * dragging Calendar onto Contacts' place saved the new order              until order() is deskclock,contacts,calendar
 * the pop-up stays open after the drop                                    popupOpen() with Contacts
 * the pop-up's views (TalkBack's reading order) follow the saved order    until shown() equals order()
 * the moved Calendar answers a long-press: dragged back first             until order() is START again
 * views follow the saved order again                                      until shown() equals order()
 * a tap on the moved Calendar opens it                                    Calendar's package in front (UI Automator)
 * dragged to the screen corner, every app is still in the folder          sorted(order()) is calendar,contacts,deskclock
 * the icons are still in the open pop-up                                  popupOpen() with Contacts and Calendar
 * nothing dropped on the home                                             fav is still f:ord
 * a cancelled drag keeps the stored order                                 assertEquals(stored, order()) once the pop-up closed
 * the pop-up opens again with all its icons, nothing left floating        open(): all three shown in the new pop-up, at rest
 * long-press in place opens Calendar's menu, with Rimuovi dalla cartella  until the menu shows Rimuovi dalla cartella
 * long-press without moving keeps the order                               assertEquals(still, order())
 * menu closed, all apps still in the open pop-up                          until the menu is gone; popupOpen() with all three
 * </pre>
 * A long pop-up reorders past its first screen, the drag scrolls it near the edge (was 12-folders-a.sh, same name):
 * <pre>
 * n launcher activities: enough for a pop-up longer than the screen (n ≥ 12)   launcherApps less Ganimede ≥ 12
 * the first entry was carried to the last place: the drag scrolled the pop-up  held at the edge until the pop-up can't scroll further; then
 *                                                                              awaitPref: folder:long's last entry is the first one
 * “label” is drawn in the last row of the scrolled pop-up                      until its label's centre is below the pop-up's middle
 * </pre>
 * The cancelled drag's Back waits for the pop-up to have the window focus again: the menu closing as the icon is picked up
 * hands the focus back through Android, and a Back sent in between went to the menu's removed window and was dropped
 * (run 46270102899, folders-b: "InputDispatcher: Not creating InputTarget for … MainActivity, no input channel" at the Back;
 * the drag went on and its lift saved deskclock,calendar,contacts).
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector (29), getCurrentWindowMetrics (30)
public final class FolderReorderFlow {
    private static final String MENU = "Rimuovi dalla cartella", CALENDAR_PKG = "com.google.android.calendar";
    private static final List<String> START = Arrays.asList("calendar", "deskclock", "contacts");

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private View popup; // the open pop-up's window

    @Test
    public void listOneColumn() throws Exception {
        reorders(1);
    }

    @Test
    public void listTwoColumns() throws Exception {
        reorders(2);
    }

    @Test
    public void aLongPopUpReordersPastItsFirstScreen() throws Exception {
        List<String> apps = new ArrayList<>();
        for (String a : FolderLookFlow.launcherApps(Integer.MAX_VALUE)) if (!a.startsWith(GanimedeRule.PKG + "/") && apps.size() < 24) apps.add(a);
        assertTrue("only " + apps.size() + " launcher activities: the pop-up would not need to scroll", apps.size() >= 12);
        ganimede.seed().putString("fav", "f:long")
                .putString("folder:long", "{\"name\":\"Lunga\",\"where\":\"fav\",\"cols\":1,\"apps\":" + new JSONArray(apps) + "}").commit();
        ganimede.launchHome();
        Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
        float[] folder = Windows.centreOf("Lunga");
        finger.tap(folder[0], folder[1]);
        Windows.until(() -> "the pop-up did not open", () -> {
            popup = Windows.popupWith("Lunga");
            return popup != null && popup.hasWindowFocus();
        });
        // the first row's label: the first text after the pop-up's title
        TextView first = Windows.onMain(() -> {
            List<View> texts = Windows.all(popup, v -> v instanceof TextView && ((TextView) v).getText().length() > 0);
            for (int i = 0; i < texts.size() - 1; i++) if ("Lunga".contentEquals(((TextView) texts.get(i)).getText())) return (TextView) texts.get(i + 1);
            throw new AssertionError("no row after the pop-up's title");
        });
        String label = String.valueOf(first.getText());
        android.widget.ScrollView scroll = Windows.onMain(() -> (android.widget.ScrollView) Windows.all(popup, v -> v instanceof android.widget.ScrollView).get(0));
        Rect card = Windows.onMain(() -> {
            Rect r = new Rect();
            scroll.getGlobalVisibleRect(r);
            return r;
        });
        float[] at = Windows.centreAtRest(() -> first);
        int bottom = app.getSystemService(WindowManager.class).getCurrentWindowMetrics().getBounds().bottom;
        // picked up, carried below the pop-up's bottom edge and held there, as a person would, until the autoscroll reaches the end
        finger.down(at[0], at[1]);
        Windows.until(() -> "the long-press on " + label + " opened no menu", () -> Windows.text(MENU) != null);
        finger.still();
        finger.moveTo(at[0], at[1] + 40 * dp(), 0); // past the slop: picked up
        finger.moveTo(at[0], bottom - 24 * dp(), 300);
        Windows.until(30, () -> "the pop-up still scrolls, at " + scroll.getScrollY(), () -> !scroll.canScrollVertically(1));
        finger.still();
        finger.up();
        String last = apps.get(0);
        ganimede.awaitPref("folder:long", "the first entry last", v -> {
            try {
                JSONArray stored = new JSONObject(String.valueOf(v)).getJSONArray("apps");
                return last.equals(stored.getString(stored.length() - 1));
            } catch (JSONException e) {
                return false;
            }
        });
        Windows.until(() -> "“" + label + "” is not in the pop-up's last row", () -> {
            TextView l = Windows.text(label);
            return l != null && Windows.centre(l)[1] > card.centerY();
        });
    }

    private void reorders(int cols) throws Exception {
        String variant = cols + " col: ";
        ganimede.seed().putString("fav", "f:ord").putString("folder:ord", "{\"name\":\"Ordine\",\"where\":\"fav\",\"cols\":" + cols
                + ",\"apps\":[\"com.google.android.calendar/com.android.calendar.AllInOneActivity\","
                + "\"com.google.android.deskclock/com.android.deskclock.DeskClock\","
                + "\"com.google.android.contacts/com.android.contacts.activities.PeopleActivity\"]}").commit();
        ganimede.launchHome();
        open(variant);
        assertEquals(variant + "starting order", START, order());

        drag("Calendar", "Contacts");
        List<String> reordered = Arrays.asList("deskclock", "contacts", "calendar");
        Windows.until(() -> variant + "dragging Calendar onto Contacts' place saved " + order(), () -> order().equals(reordered));
        assertTrue(variant + "the pop-up closed after the drop", Windows.onMain(() -> popupOpen("Contacts")));
        Windows.until(() -> variant + "views in the order " + shown() + ", saved " + order(), () -> shown().equals(order()));

        // the moved icons still answer: in 2 columns Calendar changed row, and a view moved only by translation can't be touched
        drag("Calendar", "Clock");
        Windows.until(() -> variant + "the moved Calendar ignored the long-press drag, order " + order(), () -> order().equals(START));
        Windows.until(() -> variant + "views in the order " + shown() + ", saved " + order(), () -> shown().equals(order()));
        // once the pop-up has the focus back and the dropped icon is at rest: a tap right after the drop opened nothing (local, 1 in 10)
        Windows.until(() -> variant + "the pop-up never got the focus back after the drag", popup::hasWindowFocus);
        float[] moved = Windows.centreAtRest(() -> Windows.texts(popup, "Calendar").get(0));
        Shell.run("logcat -c");
        finger.tap(moved[0], moved[1]);
        // the launch itself: Google Calendar without an account hands over to Play services at once, so its window may never
        // be the one on screen when looked for (local run: Calendar displayed, then gms ErrorActivity on top)
        assertTrue(variant + "a tap on the moved Calendar did not open it", launched(CALENDAR_PKG));
        // and it is up (the home lost the focus to it); then stopped: without an account it keeps starting Play services
        // screens of its own, which came back over the home after the Home below (local: 2 in 20 before)
        Windows.until(() -> variant + "Calendar never came over the home", () -> !Windows.activityFocused());
        Shell.run("am force-stop " + CALENDAR_PKG);

        ganimede.pressHome();
        open(variant);
        Rect screen = app.getSystemService(WindowManager.class).getCurrentWindowMetrics().getBounds();
        drag("Clock", screen.right - 4, screen.bottom - 4);
        Windows.until(() -> variant + "views in the order " + shown() + ", saved " + order(), () -> shown().equals(order()));
        List<String> kept = new ArrayList<>(order());
        Collections.sort(kept);
        assertEquals(variant + "apps after the drag to the corner", Arrays.asList("calendar", "contacts", "deskclock"), kept);
        assertTrue(variant + "the pop-up lost its icons", Windows.onMain(() -> popupOpen("Contacts", "Calendar")));
        assertEquals(variant + "something was dropped on the home", "f:ord", ganimede.prefs().getString("fav", null));

        // a drag cut short (the pop-up closed under the finger) saves nothing and leaves no floating icon behind
        List<String> stored = order();
        float[] calendar = icon("Calendar"), clock = icon("Clock");
        finger.down(calendar[0], calendar[1]);
        Windows.until(() -> variant + "the long-press did not take (no menu)", () -> Windows.text(MENU) != null);
        finger.still();
        finger.moveTo(calendar[0], calendar[1] + 16 * dp(), 0); // past the touch slop: the menu closes, the drag runs towards Clock
        finger.moveTo(clock[0], clock[1], 0);
        Windows.until(() -> variant + "the menu did not close, or the pop-up did not get the focus back",
                () -> Windows.text(MENU) == null && popup.hasWindowFocus());
        finger.back(); // Back cancels the drag with the finger still down; the lift then drops nothing
        finger.up();
        Windows.until(() -> variant + "Back did not close the pop-up", () -> !popup.isAttachedToWindow());
        assertEquals(variant + "order after the cancelled drag", stored, order());

        open(variant);
        Windows.until(() -> variant + "the reopened pop-up lost an icon", () -> popupOpen("Calendar", "Clock", "Contacts"));

        // pressed and released in place: the icon's menu, as on the home, with "Rimuovi dalla cartella"; nothing is taken out
        List<String> still = order();
        calendar = icon("Calendar");
        finger.down(calendar[0], calendar[1]);
        Windows.until(() -> variant + "no menu after a long-press in place", () -> Windows.text(MENU) != null);
        finger.still();
        assertTrue(variant + "the lift after the long-press in place was not delivered", finger.up());
        assertEquals(variant + "order after a still long-press", still, order());
        Windows.until(() -> variant + "the menu never got the focus", () -> Windows.text(MENU) != null && Windows.text(MENU).hasWindowFocus());
        finger.back();
        Windows.until(() -> variant + "Back did not close the menu", () -> Windows.text(MENU) == null);
        assertTrue(variant + "the pop-up lost an icon or closed", Windows.onMain(() -> popupOpen("Calendar", "Clock", "Contacts")));
    }

    /** Polled off the main thread (a shell call per check): the system started an activity of that package since logcat -c. */
    private static boolean launched(String pkg) throws InterruptedException {
        for (long end = System.currentTimeMillis() + 10_000; System.currentTimeMillis() < end; Thread.sleep(200)) {
            if (Shell.run("logcat -d -s ActivityTaskManager:I").contains("cmp=" + pkg + "/")) return true;
        }
        return false;
    }

    /**
     * Taps the folder on the home and waits for its pop-up with Contacts, the icons at rest (none carried, none gliding). The tap
     * waits for the home to have the window focus: a launch or Home returns once the activity is resumed, before Android
     * routes input to its window (run 46272718833, repeat 3: the tap right after the launch opened no pop-up).
     */
    private void open(String variant) throws InterruptedException {
        Windows.until(() -> variant + "the home never got the window focus", Windows::activityFocused);
        float[] folder = Windows.centreOf("Ordine");
        finger.tap(folder[0], folder[1]);
        Windows.until(() -> variant + "the pop-up did not show Contacts", () -> {
            TextView contacts = Windows.text("Contacts");
            popup = contacts == null ? null : contacts.getRootView();
            return popup != null && popup != Windows.activityWindow();
        });
        Windows.until(() -> variant + "the pop-up's icons never came to rest", () -> {
            for (View v : labels())
                for (View p = v; p != popup; p = (View) p.getParent())
                    if (p.getTranslationX() != 0 || p.getTranslationY() != 0 || p.getTranslationZ() != 0) return false;
            return true;
        });
    }

    /** Main thread: the pop-up is still on screen and shows each of these icons. */
    private boolean popupOpen(String... names) {
        if (!popup.isAttachedToWindow() || !popup.isShown()) return false;
        for (String n : names) if (Windows.all(popup, v -> v instanceof TextView && n.contentEquals(((TextView) v).getText())).isEmpty()) return false;
        return true;
    }

    /** Long-press on the icon, held until its menu shows, then carried to the other icon's place and lifted there. */
    private void drag(String from, String to) throws InterruptedException {
        float[] t = icon(to);
        drag(from, t[0], t[1]);
    }

    private void drag(String from, float toX, float toY) throws InterruptedException {
        float[] a = icon(from);
        finger.down(a[0], a[1]);
        Windows.until(() -> "the long-press on " + from + " opened no menu", () -> Windows.text(MENU) != null);
        finger.still();
        finger.moveTo(toX, toY, 1500);
        assertTrue("the lift of " + from + " was not delivered", finger.up());
    }

    /** The centre of an icon's label in the pop-up. */
    private float[] icon(String name) {
        return Windows.onMain(() -> {
            List<View> v = Windows.all(popup, x -> x instanceof TextView && name.contentEquals(((TextView) x).getText()));
            assertTrue(name + " is not in the pop-up", !v.isEmpty());
            return Windows.centre(v.get(0));
        });
    }

    private List<View> labels() {
        return Windows.all(popup, v -> v instanceof TextView && Arrays.asList("Calendar", "Clock", "Contacts").contains(String.valueOf(((TextView) v).getText())));
    }

    /** Main thread: the pop-up's icons in view-tree order (TalkBack's), as short names. */
    private List<String> shown() {
        List<String> out = new ArrayList<>();
        for (View v : labels()) {
            String label = String.valueOf(((TextView) v).getText());
            out.add(label.equals("Clock") ? "deskclock" : label.toLowerCase(java.util.Locale.ROOT));
        }
        return out;
    }

    /** The order the folder has stored, as short names (each app's package's last part). */
    private List<String> order() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray apps = new JSONObject(ganimede.prefs().getString("folder:ord", "{}")).optJSONArray("apps");
            for (int i = 0; apps != null && i < apps.length(); i++) {
                String pkg = apps.getString(i).split("/")[0];
                out.add(pkg.substring(pkg.lastIndexOf('.') + 1));
            }
        } catch (JSONException e) {
            throw new AssertionError("folder:ord is not JSON: " + ganimede.prefs().getString("folder:ord", null), e);
        }
        return out;
    }

    private float dp() {
        return app.getResources().getDisplayMetrics().density;
    }
}
