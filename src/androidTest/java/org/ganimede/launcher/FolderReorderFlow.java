package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.graphics.Rect;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.ViewInteraction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.platform.view.inspector.WindowInspectorCompat;
import androidx.test.uiautomator.Condition;
import androidx.test.uiautomator.UiDevice;

import org.hamcrest.Matcher;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Reordering a pop-up folder through its real entry views and Espresso-owned touch streams. */
@RunWith(AndroidJUnit4.class)
public final class FolderReorderFlow {
    private static final String CALENDAR_PKG = "com.google.android.calendar";
    private static final String CALENDAR = CALENDAR_PKG + "/com.android.calendar.AllInOneActivity";
    private static final String CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    private static final String CONTACTS = "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";
    private static final List<String> START = Arrays.asList("calendar", "deskclock", "contacts");

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private ActivityScenario<Activity> scenario;
    private View homeView;
    private View popup;

    @After public void closeHome() {
        if (scenario != null) scenario.close();
    }

    @Test public void listOneColumn() throws Exception { reorders(1); }
    @Test public void listTwoColumns() throws Exception { reorders(2); }

    @Test
    public void aLongPopUpReordersPastItsFirstScreen() throws Exception {
        List<String> apps = new ArrayList<>();
        for (String activity : FolderLookFlow.launcherApps(Integer.MAX_VALUE))
            if (!activity.startsWith(GanimedeRule.PKG + "/") && apps.size() < 24) apps.add(activity);
        assertTrue("only " + apps.size() + " launcher activities: the pop-up would not need to scroll",
                apps.size() >= 12);
        start(ganimede.seed().putString("fav", "f:long")
                .putString("folder:long", "{\"name\":\"Lunga\",\"where\":\"fav\",\"cols\":1,\"apps\":"
                        + new JSONArray(apps) + "}"));
        openLong();

        String first = apps.get(0);
        View firstEntry = WidgetPanelKit.capture(entry(first));
        TextView firstLabel = firstEntry.findViewById(R.id.entry_label);
        String label = firstLabel.getText().toString();
        Rect card = new Rect();
        assertTrue("the folder pop-up has no visible bounds", popup.getGlobalVisibleRect(card));
        int bottom = WidgetPanelKit.bounds(homeView.getRootView()).bottom;

        inPopup(first).perform(gesture("carry the first entry below the pop-up and hold it there", hand -> {
            hand.press();
            hand.awaitMenu();
            float[] at = hand.at();
            hand.moveTo(at[0], at[1] + 40 * density(), 0);
            hand.await("entry menu closed for the drag", hand.menu, view -> !view.isAttachedToWindow());
            hand.moveTo(at[0], bottom - 24 * density(), 300);
            hand.await("long folder scrolled to its end", popup, view -> !view.canScrollVertically(1));
            hand.release();
        }));

        String last = first;
        ganimede.awaitPref("folder:long", "the first entry last", value -> {
            try {
                JSONArray stored = new JSONObject(String.valueOf(value)).getJSONArray("apps");
                return last.equals(stored.getString(stored.length() - 1));
            } catch (JSONException e) {
                return false;
            }
        });
        ViewConditionIdlingResource.await("“" + label + "” is in the pop-up's last row", popup, view -> {
            View moved = WidgetPanelKit.entryIn(view, R.id.folder_entry, first);
            View labelView = moved == null ? null : moved.findViewById(R.id.entry_label);
            return labelView != null && WidgetPanelKit.bounds(labelView).centerY() > card.centerY();
        });
        inPopup(first).check((moved, missing) -> {
            if (missing != null) throw missing;
            assertTrue("“" + label + "” is not in the pop-up's last row",
                    WidgetPanelKit.bounds(moved.findViewById(R.id.entry_label)).centerY() > card.centerY());
        });
    }

    private void reorders(int cols) throws Exception {
        String variant = cols + " col: ";
        start(ganimede.seed().putString("fav", "f:ord")
                .putString("folder:ord", "{\"name\":\"Ordine\",\"where\":\"fav\",\"cols\":" + cols
                        + ",\"apps\":[\"com.google.android.calendar/com.android.calendar.AllInOneActivity\","
                        + "\"com.google.android.deskclock/com.android.deskclock.DeskClock\","
                        + "\"com.google.android.contacts/com.android.contacts.activities.PeopleActivity\"]}"));
        open();
        assertEquals(variant + "starting order", START, order());

        drag(CALENDAR, CONTACTS);
        List<String> reordered = Arrays.asList("deskclock", "contacts", "calendar");
        awaitOrder(variant + "dragging Calendar onto Contacts' place", reordered);
        assertEntries(variant + "the pop-up closed after the drop", CONTACTS);
        awaitShown(variant, reordered);

        drag(CALENDAR, CLOCK);
        awaitOrder(variant + "the moved Calendar ignored the long-press drag", START);
        awaitShown(variant, START);

        Shell.run("logcat -c");
        inPopup(CALENDAR).perform(click());
        Condition<UiDevice, Boolean> launched = device ->
                Shell.run("logcat -d -s ActivityTaskManager:I").contains("cmp=" + CALENDAR_PKG + "/");
        assertTrue(variant + "a tap on the moved Calendar did not open it",
                UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).wait(launched, 10_000));
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        assertTrue(variant + "Calendar never came over the home",
                device.wait(d -> !GanimedeRule.PKG.equals(d.getCurrentPackageName()), 10_000));
        Shell.run("am force-stop " + CALENDAR_PKG);

        ganimede.pressHome();
        homeView = WidgetPanelKit.awaitHomeFocus();
        open();
        Rect screen = WidgetPanelKit.bounds(homeView.getRootView());
        drag(CLOCK, screen.right - 4, screen.bottom - 4);
        awaitShown(variant, order());
        List<String> kept = new ArrayList<>(order());
        Collections.sort(kept);
        assertEquals(variant + "apps after the drag to the corner",
                Arrays.asList("calendar", "contacts", "deskclock"), kept);
        assertEntries(variant + "the pop-up lost its icons",
                CONTACTS, CALENDAR);
        assertEquals(variant + "something was dropped on the home", "f:ord",
                ganimede.prefs().getString("fav", null));

        List<String> stored = order();
        int[] calendar = centre(CALENDAR), clock = centre(CLOCK);
        inPopup(CALENDAR).perform(gesture("pick Calendar up, then cancel the drag with Back", hand -> {
            hand.press();
            hand.awaitMenu();
            hand.moveTo(calendar[0], calendar[1] + 16 * density(), 0);
            hand.moveTo(clock[0], clock[1], 0);
            hand.await("entry menu closed and folder focus returned", hand.menu,
                    view -> !view.isAttachedToWindow() && popup.hasWindowFocus());
            hand.backAndRelease();
        }));
        ViewConditionIdlingResource.await("Back closed the folder pop-up", popup,
                view -> !view.isAttachedToWindow());
        assertEquals(variant + "order after the cancelled drag", stored, order());

        open();
        assertEntries(variant + "the reopened pop-up lost an icon",
                CALENDAR, CLOCK, CONTACTS);

        List<String> still = order();
        inPopup(CALENDAR).perform(longClick());
        View menu = awaitEntryMenu();
        assertEquals(variant + "order after a still long-press", still, order());
        pressBack();
        ViewConditionIdlingResource.await("entry menu closed", menu,
                view -> !view.isAttachedToWindow() && popup.hasWindowFocus());
        onView(withId(R.id.menu_sheet)).check(doesNotExist());
        assertEntries(variant + "the pop-up lost an icon or closed",
                CALENDAR, CLOCK, CONTACTS);
    }

    private void start(android.content.SharedPreferences.Editor prefs) {
        assertTrue(prefs.commit());
        scenario = WidgetPanelKit.launchHome();
        homeView = WidgetPanelKit.capture(R.id.home_screen);
    }

    private void open() {
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.folder_row)).perform(click());
        popup = WidgetPanelKit.captureInDialog(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder opened with its entries at rest", popup, view ->
                view.hasWindowFocus() && WidgetPanelKit.entryIn(view, R.id.folder_entry, CONTACTS) != null && entriesAtRest(view));
        inPopup(CONTACTS).check(matches(isDisplayed()));
    }

    private void openLong() {
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.folder_row)).perform(click());
        popup = WidgetPanelKit.captureInDialog(R.id.folder_popup);
        ViewConditionIdlingResource.await("long folder opened with its first entry", popup, view ->
                view.hasWindowFocus() && !WidgetPanelKit.descendantsWithId(view, R.id.folder_entry).isEmpty() && entriesAtRest(view));
        onView(WidgetPanelKit.nth(R.id.folder_entry, R.id.folder_popup, 0)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).check(matches(isDisplayed()));
    }

    private static boolean entriesAtRest(View root) {
        for (View entry : allEntries(root))
            if (entry.getTranslationX() != 0 || entry.getTranslationY() != 0 || entry.getTranslationZ() != 0)
                return false;
        return true;
    }

    private View awaitEntryMenu() {
        View menu = WidgetPanelKit.captureInDialog(R.id.menu_sheet);
        ViewConditionIdlingResource.await("folder entry menu focused", menu,
                view -> view.hasWindowFocus() && view.findViewById(R.id.menu_remove_from_folder) != null);
        onView(withId(R.id.menu_remove_from_folder)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).check(matches(isDisplayed()));
        return menu;
    }

    private void drag(String from, String to) {
        int[] target = centre(to);
        drag(from, target[0], target[1]);
    }

    private void drag(String from, float toX, float toY) {
        inPopup(from).perform(gesture("drag the entry to its target", hand -> {
            hand.press();
            hand.awaitMenu();
            hand.moveTo(toX, toY, 1_500);
            hand.release();
            hand.await("entry menu closed after drag", hand.menu, view -> !view.isAttachedToWindow() && popup.hasWindowFocus());
        }));
    }

    private void awaitOrder(String what, List<String> expected) throws InterruptedException {
        ganimede.awaitPref("folder:ord", what + " " + expected, value -> order().equals(expected));
        assertEquals(what, expected, order());
    }

    private void awaitShown(String variant, List<String> expected) {
        ViewConditionIdlingResource.await(variant + "views follow the saved order", popup,
                view -> entriesAtRest(view) && shown().equals(expected));
        assertEquals(variant + "views in the order " + shown() + ", saved " + expected, expected, shown());
    }

    private void assertEntries(String failure, String... keys) {
        assertTrue(failure, popup.isAttachedToWindow() && popup.isShown());
        for (String key : keys) inPopup(key).check(matches(isDisplayed()));
    }

    private List<String> shown() {
        List<String> out = new ArrayList<>();
        for (View entry : allEntries(popup)) out.add(shortName((String) entry.getTag(R.id.entry_key)));
        return out;
    }

    private static List<View> allEntries(View root) {
        return WidgetPanelKit.descendantsWithId(root, R.id.folder_entry);
    }

    /** The folder entry in the pop-up's own dialog: a held entry's menu takes the window focus, and Espresso's default root follows it. */
    private static ViewInteraction inPopup(String key) {
        return onView(entry(key)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup));
    }

    private static Matcher<View> entry(String key) {
        return WidgetPanelKit.entry(R.id.folder_entry, key);
    }

    /** The package's last word: "calendar" for com.google.android.calendar/... */
    private static String shortName(String key) {
        String pkg = key.split("/")[0];
        return pkg.substring(pkg.lastIndexOf('.') + 1);
    }

    private List<String> order() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray apps = new JSONObject(ganimede.prefs().getString("folder:ord", "{}")).optJSONArray("apps");
            for (int i = 0; apps != null && i < apps.length(); i++) {
                out.add(shortName(apps.getString(i)));
            }
        } catch (JSONException e) {
            throw new AssertionError("folder:ord is not JSON: "
                    + ganimede.prefs().getString("folder:ord", null), e);
        }
        return out;
    }

    private static int[] centre(String key) {
        int[] result = new int[2];
        inPopup(key).check((view, missing) -> {
            if (missing != null) throw missing;
            Rect bounds = WidgetPanelKit.bounds(view);
            result[0] = bounds.centerX();
            result[1] = bounds.centerY();
        });
        return result;
    }

    private float density() {
        return app.getResources().getDisplayMetrics().density;
    }

    /** The whole touch, in one ViewAction: the menu that a long-press opens takes the window focus, and Espresso picks the root once, at the start. */
    private ViewAction gesture(String description, Consumer<Hand> script) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return description; }
            @Override public void perform(UiController ui, View entry) { script.accept(new Hand(ui, entry)); }
        };
    }

    /** One finger on one folder entry, with Espresso's touch injection; its menu is the window the long-press opened. */
    private final class Hand {
        private final UiController ui;
        private final View entry;
        private MotionEvent down;
        private float[] at;
        private View menu;

        Hand(UiController ui, View entry) {
            this.ui = ui;
            this.entry = entry;
        }

        float[] at() { return at.clone(); }

        void press() {
            at = GeneralLocation.CENTER.calculateCoordinates(entry);
            down = MotionEvents.sendDown(ui, at, Press.FINGER.describePrecision()).down;
            assertNotNull("Espresso injected DOWN", down);
            ui.loopMainThreadForAtLeast(ViewConfiguration.getLongPressTimeout() + 100);
        }

        /** Waits for the entry's menu: its window focused, with Rimuovi dalla cartella shown. */
        void awaitMenu() {
            await("folder entry menu focused", popup, view -> {
                menu = menuSheet();
                return menu != null && menu.hasWindowFocus() && menu.findViewById(R.id.menu_remove_from_folder) != null
                        && menu.findViewById(R.id.menu_remove_from_folder).isShown();
            });
        }

        void await(String what, View anchor, Predicate<View> condition) {
            ViewConditionIdlingResource.await(ui, what, anchor, condition);
        }

        void moveTo(float x, float y, long duration) {
            assertNotNull("there is a held DOWN", down);
            int steps = duration == 0 ? 1 : 12;
            float[] from = at.clone();
            for (int step = 1; step <= steps; step++) {
                at = new float[]{from[0] + (x - from[0]) * step / steps, from[1] + (y - from[1]) * step / steps};
                assertTrue("Espresso injected MOVE", MotionEvents.sendMovement(ui, down, at));
                if (duration > 0) ui.loopMainThreadForAtLeast(duration / steps);
                else ui.loopMainThreadUntilIdle();
            }
        }

        void backAndRelease() {
            long now = android.os.SystemClock.uptimeMillis();
            try {
                assertTrue("Espresso injected Back DOWN", ui.injectKeyEvent(
                        new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0)));
                assertTrue("Espresso injected Back UP", ui.injectKeyEvent(
                        new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0)));
            } catch (androidx.test.espresso.InjectEventSecurityException e) {
                throw new AssertionError("Espresso could not inject Back", e);
            }
            release();
        }

        void release() {
            assertNotNull("there is a held DOWN", down);
            assertTrue("Espresso injected UP", MotionEvents.sendUp(ui, down, at));
            down.recycle();
            down = null;
        }
    }

    /** Espresso's window lookup also supports API 26–28 while a ViewAction holds the touch stream. */
    private static View menuSheet() {
        try {
            for (View root : WindowInspectorCompat.getGlobalWindowViews()) {
                View sheet = root.findViewById(R.id.menu_sheet);
                if (sheet != null) return sheet;
            }
        } catch (WindowInspectorCompat.ViewRetrievalException e) {
            throw new AssertionError("could not find the entry menu's window", e);
        }
        return null;
    }
}
