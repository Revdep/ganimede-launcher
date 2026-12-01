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
import android.view.WindowManager;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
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

/** Reordering a pop-up folder through its real entry views and Espresso-owned touch streams. */
@RunWith(AndroidJUnit4.class)
public final class FolderReorderFlow {
    private static final String CALENDAR_PKG = "com.google.android.calendar";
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

        View firstEntry = entryOf(WidgetPanelKit.capture(withId(R.id.folder_first_entry_icon)));
        TextView firstLabel = firstEntry.findViewById(R.id.entry_label);
        String label = firstLabel.getText().toString();
        Rect card = new Rect();
        assertTrue("the folder pop-up has no visible bounds", popup.getGlobalVisibleRect(card));
        int bottom = app.getSystemService(WindowManager.class).getCurrentWindowMetrics().getBounds().bottom;

        HeldDrag drag = new HeldDrag();
        onView(withId(R.id.folder_first_entry_icon)).perform(drag.hold());
        View menu = awaitEntryMenu();
        int[] first = centre(R.id.folder_first_entry_icon);
        onView(withId(R.id.folder_first_entry_icon)).perform(drag.moveTo(first[0], first[1] + 40 * density(), 0, false));
        ViewConditionIdlingResource.await("entry menu closed for the drag", menu, view -> !view.isAttachedToWindow());
        onView(withId(R.id.folder_first_entry_icon)).perform(drag.moveTo(first[0], bottom - 24 * density(), 300, false));
        ViewConditionIdlingResource.await("long folder scrolled to its end", popup,
                view -> !view.canScrollVertically(1));
        onView(withId(R.id.folder_first_entry_icon)).perform(drag.release());

        String last = apps.get(0);
        ganimede.awaitPref("folder:long", "the first entry last", value -> {
            try {
                JSONArray stored = new JSONObject(String.valueOf(value)).getJSONArray("apps");
                return last.equals(stored.getString(stored.length() - 1));
            } catch (JSONException e) {
                return false;
            }
        });
        ViewConditionIdlingResource.await("“" + label + "” is in the pop-up's last row", popup, view -> {
            View icon = view.findViewById(R.id.folder_first_entry_icon);
            View labelView = icon == null ? null : entryOf(icon).findViewById(R.id.entry_label);
            return labelView != null && bounds(labelView).centerY() > card.centerY();
        });
        onView(withId(R.id.folder_first_entry_icon)).check((icon, missing) -> {
            if (missing != null) throw missing;
            assertTrue("“" + label + "” is not in the pop-up's last row",
                    bounds(entryOf(icon).findViewById(R.id.entry_label)).centerY() > card.centerY());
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

        drag(R.id.folder_calendar_icon, R.id.folder_contacts_icon);
        List<String> reordered = Arrays.asList("deskclock", "contacts", "calendar");
        awaitOrder(variant + "dragging Calendar onto Contacts' place", reordered);
        assertEntries(variant + "the pop-up closed after the drop", R.id.folder_contacts_icon);
        awaitShown(variant, reordered);

        drag(R.id.folder_calendar_icon, R.id.folder_clock_icon);
        awaitOrder(variant + "the moved Calendar ignored the long-press drag", START);
        awaitShown(variant, START);

        Shell.run("logcat -c");
        onView(withId(R.id.folder_calendar_icon)).perform(click());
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
        Rect screen = app.getSystemService(WindowManager.class).getCurrentWindowMetrics().getBounds();
        drag(R.id.folder_clock_icon, screen.right - 4, screen.bottom - 4);
        awaitShown(variant, order());
        List<String> kept = new ArrayList<>(order());
        Collections.sort(kept);
        assertEquals(variant + "apps after the drag to the corner",
                Arrays.asList("calendar", "contacts", "deskclock"), kept);
        assertEntries(variant + "the pop-up lost its icons",
                R.id.folder_contacts_icon, R.id.folder_calendar_icon);
        assertEquals(variant + "something was dropped on the home", "f:ord",
                ganimede.prefs().getString("fav", null));

        List<String> stored = order();
        int[] calendar = centre(R.id.folder_calendar_icon), clock = centre(R.id.folder_clock_icon);
        HeldDrag cancelled = new HeldDrag();
        onView(withId(R.id.folder_calendar_icon)).perform(cancelled.hold());
        View menu = awaitEntryMenu();
        onView(withId(R.id.folder_calendar_icon))
                .perform(cancelled.moveTo(calendar[0], calendar[1] + 16 * density(), 0, false));
        onView(withId(R.id.folder_calendar_icon))
                .perform(cancelled.moveTo(clock[0], clock[1], 0, false));
        ViewConditionIdlingResource.await("entry menu closed and folder focus returned", menu,
                view -> !view.isAttachedToWindow() && popup.hasWindowFocus());
        onView(withId(R.id.folder_calendar_icon)).perform(cancelled.backAndRelease());
        ViewConditionIdlingResource.await("Back closed the folder pop-up", popup,
                view -> !view.isAttachedToWindow());
        assertEquals(variant + "order after the cancelled drag", stored, order());

        open();
        assertEntries(variant + "the reopened pop-up lost an icon",
                R.id.folder_calendar_icon, R.id.folder_clock_icon, R.id.folder_contacts_icon);

        List<String> still = order();
        onView(withId(R.id.folder_calendar_icon)).perform(longClick());
        menu = awaitEntryMenu();
        assertEquals(variant + "order after a still long-press", still, order());
        pressBack();
        ViewConditionIdlingResource.await("entry menu closed", menu,
                view -> !view.isAttachedToWindow() && popup.hasWindowFocus());
        onView(withId(R.id.menu_sheet)).check(doesNotExist());
        assertEntries(variant + "the pop-up lost an icon or closed",
                R.id.folder_calendar_icon, R.id.folder_clock_icon, R.id.folder_contacts_icon);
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
                view.hasWindowFocus() && view.findViewById(R.id.folder_contacts_icon) != null && entriesAtRest(view));
        onView(withId(R.id.folder_contacts_icon)).check(matches(isDisplayed()));
    }

    private void openLong() {
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.folder_row)).perform(click());
        popup = WidgetPanelKit.captureInDialog(R.id.folder_popup);
        ViewConditionIdlingResource.await("long folder opened with its first entry", popup, view ->
                view.hasWindowFocus() && view.findViewById(R.id.folder_first_entry_icon) != null && entriesAtRest(view));
        onView(withId(R.id.folder_first_entry_icon)).check(matches(isDisplayed()));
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
        onView(withId(R.id.menu_remove_from_folder)).check(matches(isDisplayed()));
        return menu;
    }

    private void drag(int fromId, int toId) {
        int[] target = centre(toId);
        drag(fromId, target[0], target[1]);
    }

    private void drag(int fromId, float toX, float toY) {
        HeldDrag drag = new HeldDrag();
        onView(withId(fromId)).perform(drag.hold());
        View menu = awaitEntryMenu();
        onView(withId(fromId)).perform(drag.moveTo(toX, toY, 1_500, true));
        ViewConditionIdlingResource.await("entry menu closed after drag", menu,
                view -> !view.isAttachedToWindow() && popup.hasWindowFocus());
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

    private void assertEntries(String failure, int... ids) {
        assertTrue(failure, popup.isAttachedToWindow() && popup.isShown());
        for (int id : ids) onView(withId(id)).check(matches(isDisplayed()));
    }

    private List<String> shown() {
        List<String> out = new ArrayList<>();
        for (View entry : allEntries(popup)) {
            View icon = entry.findViewById(R.id.folder_calendar_icon);
            if (icon != null) out.add("calendar");
            else if (entry.findViewById(R.id.folder_clock_icon) != null) out.add("deskclock");
            else if (entry.findViewById(R.id.folder_contacts_icon) != null) out.add("contacts");
        }
        return out;
    }

    private static List<View> allEntries(View root) {
        List<View> out = new ArrayList<>();
        collectEntries(root, out);
        return out;
    }

    private static void collectEntries(View view, List<View> out) {
        int id = view.getId();
        if (id == R.id.folder_entry) out.add(view);
        if (view instanceof ViewGroup group)
            for (int i = 0; i < group.getChildCount(); i++) collectEntries(group.getChildAt(i), out);
    }

    private List<String> order() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray apps = new JSONObject(ganimede.prefs().getString("folder:ord", "{}")).optJSONArray("apps");
            for (int i = 0; apps != null && i < apps.length(); i++) {
                String pkg = apps.getString(i).split("/")[0];
                out.add(pkg.substring(pkg.lastIndexOf('.') + 1));
            }
        } catch (JSONException e) {
            throw new AssertionError("folder:ord is not JSON: "
                    + ganimede.prefs().getString("folder:ord", null), e);
        }
        return out;
    }

    private static int[] centre(int id) {
        int[] result = new int[2];
        onView(withId(id)).check((view, missing) -> {
            if (missing != null) throw missing;
            Rect bounds = bounds(view);
            result[0] = bounds.centerX();
            result[1] = bounds.centerY();
        });
        return result;
    }

    private static Rect bounds(View view) {
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        return new Rect(at[0], at[1], at[0] + view.getWidth(), at[1] + view.getHeight());
    }

    private static View entryOf(View view) {
        for (View current = view; ; current = (View) current.getParent())
            if (current.getId() == R.id.folder_entry) return current;
    }

    private float density() {
        return app.getResources().getDisplayMetrics().density;
    }

    private static final class HeldDrag {
        private MotionEvent down;
        private float[] at;

        ViewAction hold() {
            return new ViewAction() {
                @Override public Matcher<View> getConstraints() { return isDisplayed(); }
                @Override public String getDescription() { return "press and hold the folder entry"; }
                @Override public void perform(UiController ui, View view) {
                    at = GeneralLocation.CENTER.calculateCoordinates(view);
                    down = MotionEvents.sendDown(ui, at, Press.FINGER.describePrecision()).down;
                    assertNotNull("Espresso injected DOWN", down);
                    ui.loopMainThreadForAtLeast(ViewConfiguration.getLongPressTimeout() + 100);
                }
            };
        }

        ViewAction moveTo(float x, float y, long duration, boolean release) {
            return new ViewAction() {
                @Override public Matcher<View> getConstraints() { return isDisplayed(); }
                @Override public String getDescription() { return "drag the held folder entry"; }
                @Override public void perform(UiController ui, View view) {
                    assertNotNull("there is a held DOWN", down);
                    int steps = duration == 0 ? 1 : 12;
                    float[] from = at.clone();
                    for (int step = 1; step <= steps; step++) {
                        at = new float[]{from[0] + (x - from[0]) * step / steps,
                                from[1] + (y - from[1]) * step / steps};
                        assertTrue("Espresso injected MOVE", MotionEvents.sendMovement(ui, down, at));
                        if (duration > 0) ui.loopMainThreadForAtLeast(duration / steps);
                        else ui.loopMainThreadUntilIdle();
                    }
                    if (release) release(ui);
                }
            };
        }

        ViewAction release() {
            return new ViewAction() {
                @Override public Matcher<View> getConstraints() { return isDisplayed(); }
                @Override public String getDescription() { return "release the held folder entry"; }
                @Override public void perform(UiController ui, View view) { release(ui); }
            };
        }

        ViewAction backAndRelease() {
            return new ViewAction() {
                @Override public Matcher<View> getConstraints() { return isDisplayed(); }
                @Override public String getDescription() { return "cancel the held drag with Back, then release"; }
                @Override public void perform(UiController ui, View view) {
                    long now = android.os.SystemClock.uptimeMillis();
                    try {
                        assertTrue("Espresso injected Back DOWN", ui.injectKeyEvent(
                                new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 0)));
                        assertTrue("Espresso injected Back UP", ui.injectKeyEvent(
                                new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK, 0)));
                    } catch (androidx.test.espresso.InjectEventSecurityException e) {
                        throw new AssertionError("Espresso could not inject Back", e);
                    }
                    release(ui);
                }
            };
        }

        private void release(UiController ui) {
            assertNotNull("there is a held DOWN", down);
            assertTrue("Espresso injected UP", MotionEvents.sendUp(ui, down, at));
            down.recycle();
            down = null;
        }
    }
}
