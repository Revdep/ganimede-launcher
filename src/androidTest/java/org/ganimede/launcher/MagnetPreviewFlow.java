package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Issue 184 "Magneti", the editor in Customize's preview (spec 1-5, 8, 11, 13), on the start arrangement a fresh install
 * gets (the clock on top, 8 to 11 dp above the date and weather line and the events side by side, then the player and the
 * favourites). Geometry is read from the device: the parts' boxes on screen and their saved places m_<part>_x/y in dp.
 * Ids: preview_clock_mark, preview_line, preview_event, preview_event_mark, preview_media_mark,
 * settings_preview_favourite_rows (the preview's parts and their boxes); magnet_outline (its parent is the editing layer,
 * over the Home area), magnet_handle, magnet_hint, magnet_title, magnet_size_minus/plus/value, settings_position_*
 * (the sheet); settings_undo, settings_reset (the top bar); home_screen, home_clock, home_weather (its parent is the
 * line), home_event_list, home_favourites_panel (the Home).
 */
@RunWith(AndroidJUnit4.class)
public final class MagnetPreviewFlow {
    private static final Set<String> SIZES = Set.of("clock_dp", "line_size", "event_size", "media_size", "icon_size", "alpha_size");
    /** The parts' boxes in the preview: each view (or mark) is exactly its part's box. */
    private static final int[] PARTS = {R.id.preview_clock_mark, R.id.preview_line, R.id.preview_event_mark,
            R.id.preview_media_mark, R.id.settings_preview_favourite_rows};
    private static final String DONE = "Fatto: gli altri pezzi non si sono mossi.", BLOCKED = "Bloccato: toccherebbe «";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings, home;

    @After public void close() {
        if (settings != null) settings.close();
        if (home != null) home.close();
    }

    @Test public void aTapPicksAPartAndATapOnNothingLetsGo() {
        ganimede.seed().commit();
        open();
        onView(withId(R.id.magnet_outline)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        onView(withId(R.id.preview_clock_mark)).perform(SettingsPress.tap());
        settle();
        onView(withId(R.id.magnet_outline)).check(matches(isDisplayed()));
        onView(withId(R.id.magnet_handle)).check(matches(isDisplayed()));
        Rect outline = box(R.id.magnet_outline), handle = box(R.id.magnet_handle), clock = box(R.id.preview_clock_mark);
        assertTrue("the outline goes round the clock: " + outline + " around " + clock, outline.contains(clock));
        assertEquals("the handle's centre is on the outline's end edge", outline.right, handle.exactCenterX(), 2);
        assertEquals("the handle's centre is on the outline's bottom", outline.bottom, handle.exactCenterY(), 2);
        SharedPreferences p = ganimede.prefs();
        onView(withId(R.id.magnet_title)).check(matches(withText("Orologio")));
        onView(withId(R.id.magnet_size_value)).check(matches(withText(p.getInt("clock_dp", 0) + " dp")));
        onView(withId(R.id.settings_position_value)).check(matches(withText(xy("clock"))));
        for (int id : sheetButtons()) onView(withId(id)).check(matches(isEnabled()));

        Rect area = area();
        float dp = dpOnScreen();
        assertTrue("fixture: free room above the clock to touch nothing: " + area + ", clock " + clock, clock.top - area.top >= 24 * dp);
        onView(withId(R.id.settings_preview)).perform(WidgetPanelKit.clickAt(area.exactCenterX(), (area.top + clock.top) / 2f));
        settle();
        onView(withId(R.id.magnet_outline)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        onView(withId(R.id.magnet_handle)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        onView(withId(R.id.magnet_title)).check(matches(withText("Tocca un pezzo")));
        for (int id : sheetButtons()) onView(withId(id)).check(matches(not(isEnabled())));
    }

    @Test public void aDragMovesThePartOnTheGridAndNothingElse() {
        ganimede.seed().commit();
        open();
        Map<String, Object> before = places();
        int y0 = (Integer) before.get("m_clock_y");
        assertTrue("fixture: room above the clock to drag it up 40 dp: y " + y0, y0 >= 48);
        Rect clock = box(R.id.preview_clock_mark);
        drag(clock, clock.exactCenterX(), clock.exactCenterY() - 40 * dpOnScreen());
        SharedPreferences p = ganimede.prefs();
        int x = p.getInt("m_clock_x", -1), y = p.getInt("m_clock_y", -1);
        assertTrue("the clock went up: y " + y0 + " → " + y, y < y0);
        assertEquals("x on the 4 dp grid: " + x, 0, x % 4);
        assertEquals("y on the 4 dp grid: " + y, 0, y % 4);
        assertEquals("the other parts did not move, no size changed", without(before, "clock"), without(places(), "clock"));
        onView(withId(R.id.settings_position_value)).check(matches(withText(xy("clock"))));
        noOverlap(boxes());
    }

    @Test public void aPartDroppedOnAnotherLandsOnTheNearestFreePlace() {
        ganimede.seed().commit();
        open();
        Map<String, Object> before = places();
        Rect line = box(R.id.preview_line), clock = box(R.id.preview_clock_mark);
        drag(line, clock.exactCenterX(), clock.exactCenterY());
        onView(withId(R.id.magnet_hint)).check(matches(withText(DONE)));
        Map<String, Object> after = places();
        assertFalse("the line left its place: " + after, before.get("m_line_x").equals(after.get("m_line_x"))
                && before.get("m_line_y").equals(after.get("m_line_y")));
        assertEquals("the other parts did not move, no size changed", without(before, "line"), without(after, "line"));
        noOverlap(boxes());
    }

    @Test public void theSizeStopsBeforeTouchingANeighbour() {
        ganimede.seed().commit();
        open();
        onView(withId(R.id.preview_clock_mark)).perform(SettingsPress.tap());
        settle();
        justAboveTheLine();
        SharedPreferences p = ganimede.prefs();
        int start = p.getInt("clock_dp", 0);
        for (int i = 0; i <= (160 - start) / 4 && !text(R.id.magnet_hint).startsWith(BLOCKED); i++)
            onView(withId(R.id.magnet_size_plus)).perform(click());
        onView(withId(R.id.magnet_hint)).check(matches(withText(startsWith(BLOCKED))));
        int stopped = p.getInt("clock_dp", 0);
        onView(withId(R.id.magnet_size_plus)).perform(click());
        assertEquals("a refused step leaves the size", stopped, p.getInt("clock_dp", 0));
        settle();
        Rect clock = box(R.id.preview_clock_mark);
        assertFalse("the clock does not reach the line", Rect.intersects(clock, box(R.id.preview_line)));
        assertFalse("the clock does not reach the events", Rect.intersects(clock, box(R.id.preview_event_mark)));
        onView(withId(R.id.magnet_size_value)).check(matches(withText(stopped + " dp")));

        onView(withId(R.id.magnet_size_minus)).perform(click());
        settle();
        assertEquals("Size − takes one step", stopped - 4, p.getInt("clock_dp", 0));
        onView(withId(R.id.magnet_size_value)).check(matches(withText((stopped - 4) + " dp")));
        assertTrue("the clock got smaller on screen", box(R.id.preview_clock_mark).height() < clock.height());
    }

    @Test public void anArrowMovesFourDpUntilANeighbourAndUndoTakesItBack() {
        ganimede.seed().commit();
        open();
        onView(withId(R.id.preview_clock_mark)).perform(SettingsPress.tap());
        settle();
        justAboveTheLine();
        SharedPreferences p = ganimede.prefs();
        int x0 = p.getInt("m_clock_x", -1), y0 = p.getInt("m_clock_y", -1);
        Rect before = box(R.id.preview_clock_mark);
        onView(withId(R.id.settings_position_down)).perform(SettingsPress.tap());
        settle();
        assertEquals("↓ moves 4 dp", y0 + 4, p.getInt("m_clock_y", -1));
        assertEquals("↓ keeps x", x0, p.getInt("m_clock_x", -1));
        onView(withId(R.id.settings_position_value)).check(matches(withText("x " + x0 + " · y " + (y0 + 4))));
        assertEquals("and 4 dp on screen", 4 * dpOnScreen(), box(R.id.preview_clock_mark).top - before.top, 2);

        onView(withId(R.id.settings_position_down)).perform(SettingsPress.tap()); // 8 to 11 dp less 4: it would touch
        settle();
        onView(withId(R.id.magnet_hint)).check(matches(withText(startsWith(BLOCKED))));
        assertEquals("the refused arrow leaves the clock", y0 + 4, p.getInt("m_clock_y", -1));

        onView(withId(R.id.settings_undo)).check(matches(isDisplayed())).perform(click());
        settle();
        assertEquals("Undo puts the clock back", y0, p.getInt("m_clock_y", -1));
        assertEquals(x0, p.getInt("m_clock_x", -1));
        onView(withId(R.id.magnet_hint)).check(matches(withText("Annullato.")));
    }

    @Test public void resetPutsBackTheStartAndUndoTakesItBack() {
        ganimede.seed().commit();
        home = WidgetPanelKit.launchHome(); // a fresh install: the Home takes the start arrangement
        View panel = WidgetPanelKit.capture(R.id.home_favourites_panel);
        ViewConditionIdlingResource.await("the Home laid out", panel, v -> !v.getRootView().isLayoutRequested());
        Map<String, Object> start = places();
        home.close();
        home = null;
        assertTrue("fixture: the start saved the clock's place: " + start, start.containsKey("m_clock_y"));
        SharedPreferences.Editor e = ganimede.seed();
        for (Map.Entry<String, Object> k : start.entrySet()) e.putInt(k.getKey(), (Integer) k.getValue());
        // the clock moved to the top and one step bigger: far from the rest
        e.putBoolean("m_placed", true).putInt("m_clock_y", 4).putInt("clock_dp", (Integer) start.get("clock_dp") + 4).commit();
        open();
        Map<String, Object> moved = places();
        assertNotEquals("fixture: not the start arrangement", start, moved);

        onView(withId(R.id.settings_reset)).perform(click());
        settle();
        assertEquals("Reset puts back the start places and sizes", start, places());
        onView(withId(R.id.settings_undo)).check(matches(isDisplayed())).perform(click());
        settle();
        assertEquals("Undo takes the Reset back", moved, places());
    }

    @Test public void leftHandUseMirrorsThePreviewTheHandleAndTheArrows() {
        ganimede.seed().putBoolean("left_handed", true).commit();
        open();
        SharedPreferences p = ganimede.prefs();
        int x = p.getInt("m_clock_x", -1);
        Rect area = area(), clock = box(R.id.preview_clock_mark);
        float dp = dpOnScreen();
        assertEquals("x counts from the right edge: " + clock + " in " + area, x * dp, area.right - clock.right, 2);
        onView(withId(R.id.preview_clock_mark)).perform(SettingsPress.tap());
        settle();
        Rect outline = box(R.id.magnet_outline), handle = box(R.id.magnet_handle);
        assertEquals("the handle sits on the outline's left edge", outline.left, handle.exactCenterX(), 2);
        assertEquals("at its bottom", outline.bottom, handle.exactCenterY(), 2);

        onView(withId(R.id.settings_position_right)).perform(SettingsPress.tap());
        settle();
        assertEquals("→ moves the clock right on screen: 4 dp less from the right edge", x - 4, p.getInt("m_clock_x", -1));
        assertEquals("→ is right on screen", 4 * dp, box(R.id.preview_clock_mark).left - clock.left, 2);
    }

    @Test public void emptyEventsKeepTheirBoxInThePreviewAndOnTheHome() throws Exception {
        ganimede.seed().putBoolean("event_preview", true).commit();
        open();
        onView(withId(R.id.preview_event)).check(matches(not(isDisplayed()))); // no calendar read: nothing to list
        onView(withId(R.id.preview_event_mark)).check(matches(isDisplayed()));
        Rect[] parts = boxes();
        assertFalse("the faint box has its size", parts[2].isEmpty());
        noOverlap(parts);
        settings.close();
        settings = null;

        ganimede.launchHome();
        View screen = WidgetPanelKit.capture(R.id.home_screen), events = WidgetPanelKit.capture(R.id.home_event_list);
        ViewConditionIdlingResource.await("the Home laid out", screen, v -> !v.getRootView().isLayoutRequested());
        onView(withId(R.id.home_event_list)).check(matches(not(isDisplayed())));
        Rect reserved = reserved(screen, events);
        assertFalse("the events keep their box on the Home", reserved.isEmpty());
        View[] others = {WidgetPanelKit.capture(R.id.home_clock), (View) WidgetPanelKit.capture(R.id.home_weather).getParent(),
                WidgetPanelKit.capture(R.id.home_favourites_panel), (View) WidgetPanelKit.capture(R.id.home_media_row).getParent()};
        for (View o : others) {
            if (!o.isShown()) continue;
            Rect r = WidgetPanelKit.bounds(o);
            assertFalse("nothing on the Home lies on the events' box " + reserved + ": " + r, Rect.intersects(reserved, r));
        }
    }

    // ---- helpers

    /** Customize, its preview laid out with the seeded favourites loaded (their rows size the favourites' box). */
    private void open() {
        settings = SettingsPress.openCustomize();
        View rows = WidgetPanelKit.capture(R.id.settings_preview_favourite_rows);
        ViewConditionIdlingResource.await("the preview's favourites loaded", rows,
                v -> ((ViewGroup) v).getChildCount() == 3 && !v.getRootView().isLayoutRequested());
        settle();
    }

    /** The preview after a change: laid out again, its marks and the sheet on the new boxes. */
    private static void settle() {
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        ViewConditionIdlingResource.await("the preview laid out", preview, v -> v.isLaidOut() && !v.getRootView().isLayoutRequested());
    }

    /** A finger from the part's centre to (x, y) on screen, slowly, over the preview's editing layer. */
    private static void drag(Rect part, float x, float y) {
        float[] from = {part.exactCenterX(), part.exactCenterY()}, to = {x, y};
        onView(withId(R.id.settings_preview)).perform(new GeneralSwipeAction(Swipe.SLOW, v -> from, v -> to, Press.FINGER));
        settle();
    }

    /** The start arrangement puts the clock 8 to 11 dp above the line (Magnets.start): what the next steps rely on. */
    private static void justAboveTheLine() {
        Rect clock = box(R.id.preview_clock_mark), line = box(R.id.preview_line);
        float gap = (line.top - clock.bottom) / dpOnScreen();
        assertTrue("fixture: the clock 8 to 11 dp above the line, it is " + gap, gap > 7 && gap < 12);
        assertTrue("fixture: the clock is over the line", clock.left < line.right && line.left < clock.right);
    }

    private static Rect box(int id) {
        return PreviewFrame.bounds(WidgetPanelKit.capture(id));
    }

    private static Rect[] boxes() {
        Rect[] r = new Rect[PARTS.length];
        for (int i = 0; i < r.length; i++) r[i] = box(PARTS[i]);
        return r;
    }

    private static void noOverlap(Rect[] r) {
        for (int i = 0; i < r.length; i++)
            for (int j = i + 1; j < r.length; j++)
                assertFalse("no two parts overlap: " + r[i] + " and " + r[j], Rect.intersects(r[i], r[j]));
    }

    /** The Home area in the preview: the editing layer, which lies exactly over it. */
    private static Rect area() {
        return PreviewFrame.bounds((View) WidgetPanelKit.capture(R.id.magnet_outline).getParent());
    }

    /** One dp of the Home on the preview's screen. */
    private static float dpOnScreen() {
        View preview = WidgetPanelKit.capture(R.id.settings_preview);
        return FavouriteBounds.density(preview) * PreviewFrame.miniatureScale(preview);
    }

    private static int[] sheetButtons() {
        return new int[]{R.id.magnet_size_minus, R.id.magnet_size_plus, R.id.settings_position_left, R.id.settings_position_up,
                R.id.settings_position_down, R.id.settings_position_right};
    }

    private static String text(int id) {
        String[] t = new String[1];
        onView(withId(id)).check((v, missing) -> {
            if (missing != null) throw missing;
            t[0] = ((TextView) v).getText().toString();
        });
        return t[0];
    }

    /** The sheet's absolute place of a part, from its saved keys. */
    private String xy(String part) {
        SharedPreferences p = ganimede.prefs();
        return "x " + p.getInt("m_" + part + "_x", -1) + " · y " + p.getInt("m_" + part + "_y", -1);
    }

    /** Every saved place (m_<part>_x/y, dp) and size. */
    private Map<String, Object> places() {
        Map<String, Object> m = new TreeMap<>();
        for (Map.Entry<String, ?> e : ganimede.prefs().getAll().entrySet())
            if (e.getKey().matches("m_[a-z]+_[xy]") || SIZES.contains(e.getKey())) m.put(e.getKey(), e.getValue());
        return m;
    }

    private static Map<String, Object> without(Map<String, Object> places, String part) {
        Map<String, Object> m = new TreeMap<>(places);
        m.remove("m_" + part + "_x");
        m.remove("m_" + part + "_y");
        return m;
    }

    /** A part's box on the Home as the Home laid it out (its layout params), shown or not. */
    private static Rect reserved(View screen, View part) {
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) part.getLayoutParams();
        Rect h = WidgetPanelKit.bounds(screen);
        int left = h.left + lp.getMarginStart(), top = h.top + lp.topMargin;
        return new Rect(left, top, left + lp.width, top + lp.height);
    }
}
