package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.MotionEvents;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.espresso.matcher.ViewMatchers.Visibility;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.ganimede.launcher.core.MediaLayout;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Issue 184 "Magneti", the editor in Customize's preview (spec 1-5, 8, 11, 13), on the start arrangement a fresh install
 * gets (spec 187: the clock and the date and weather line side by side at the top, the events 8 to 11 dp under the
 * clock, then, at the bottom, the player and the favourites). Geometry is read from the device: the parts' boxes on screen and their saved places m_<part>_x/y in dp.
 * Ids: preview_clock_mark, preview_line, preview_event, preview_event_mark, preview_media_mark,
 * settings_preview_favourite_rows (the preview's parts and their boxes); magnet_outline (its parent is the editing layer,
 * over the Home area), magnet_handle, magnet_guide_x, magnet_hint, magnet_title, magnet_size_minus/plus/value, settings_position_*
 * (the sheet); settings_brick_clock and its page's first settings_tile row (Allinea); settings_undo, settings_reset (the top bar); home_screen, home_clock, home_weather (its parent is the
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
    /** A finger held down by {@link #press}, and where it is now. */
    private MotionEvent finger;
    private float[] at;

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
        onView(withId(R.id.magnet_title)).check(matches(withText("Dimensione")));
        onView(withId(R.id.magnet_size_value)).check(matches(withText(p.getInt("clock_dp", 0) + " dp")));
        onView(withId(R.id.settings_position_value)).check(matches(withText(xy("clock"))));
        for (int id : sheetButtons()) onView(withId(id)).check(matches(isEnabled()));

        Rect area = area(), events = box(R.id.preview_event_mark), player = box(R.id.preview_media_mark);
        float dp = dpOnScreen();
        assertTrue("fixture: free room between the events and the player to touch nothing: " + events + ", " + player,
                player.top - events.bottom >= 24 * dp);
        onView(withId(R.id.settings_preview)).perform(WidgetPanelKit.clickAt(area.exactCenterX(), (events.bottom + player.top) / 2f));
        settle();
        onView(withId(R.id.magnet_outline)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        onView(withId(R.id.magnet_handle)).check(matches(withEffectiveVisibility(Visibility.GONE)));
        onView(withId(R.id.magnet_size_value)).check(matches(withText("–")));
        for (int id : sheetButtons()) onView(withId(id)).check(matches(not(isEnabled())));
    }

    /** Spec 11 and 12 (giro 3, defect 3): after the button's page is open, a tap on another part still picks it and shows its sheet. */
    @Test public void aTapOnAPartAfterTheButtonsPagePicksItAndShowsItsSheet() {
        ganimede.seed().putBoolean("fab", true).commit();
        open();
        onView(withId(R.id.preview_button_mark)).perform(SettingsPress.tap());
        SettingsPress.awaitReady(withId(R.id.settings_button_toggle));
        onView(withId(R.id.preview_clock_mark)).perform(SettingsPress.tap());
        SettingsPress.awaitReady(withId(R.id.settings_position_value));
        onView(withId(R.id.settings_position_value)).check(matches(allOf(isDisplayed(), withText(xy("clock")))));
        onView(withId(R.id.settings_brick_clock)).check(SettingsPress.selected(true));
    }

    @Test public void aDragMovesThePartOnTheGridAndNothingElse() {
        ganimede.seed().commit();
        open();
        Map<String, Object> before = places();
        int y0 = (Integer) before.get("m_media_y");
        Rect player = box(R.id.preview_media_mark);
        assertTrue("fixture: room above the player to drag it up 40 dp", player.top - box(R.id.preview_event_mark).bottom >= 56 * dpOnScreen());
        drag(player, player.exactCenterX(), player.exactCenterY() - 40 * dpOnScreen());
        SharedPreferences p = ganimede.prefs();
        int x = p.getInt("m_media_x", -1), y = p.getInt("m_media_y", -1);
        assertTrue("the player went up: y " + y0 + " → " + y, y < y0);
        assertEquals("x on the 4 dp grid: " + x, 0, x % 4);
        assertEquals("y on the 4 dp grid: " + y, 0, y % 4);
        assertEquals("the other parts did not move, no size changed", without(before, "media"), without(places(), "media"));
        onView(withId(R.id.settings_position_value)).check(matches(withText(xy("media"))));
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
        justAboveTheEvents();
        SharedPreferences p = ganimede.prefs();
        int start = p.getInt("clock_dp", 0);
        for (int i = 0; i <= (160 - start) / 4 && !text(R.id.magnet_hint).startsWith(BLOCKED); i++)
            onView(withId(R.id.magnet_size_plus)).perform(SettingsPress.tap()); // + repeats while held: one timed stream, not click()
        onView(withId(R.id.magnet_hint)).check(matches(withText(startsWith(BLOCKED))));
        int stopped = p.getInt("clock_dp", 0);
        onView(withId(R.id.magnet_size_plus)).perform(SettingsPress.tap());
        assertEquals("a refused step leaves the size", stopped, p.getInt("clock_dp", 0));
        settle();
        Rect clock = box(R.id.preview_clock_mark);
        assertFalse("the clock does not reach the line", Rect.intersects(clock, box(R.id.preview_line)));
        assertFalse("the clock does not reach the events", Rect.intersects(clock, box(R.id.preview_event_mark)));
        onView(withId(R.id.magnet_size_value)).check(matches(withText(stopped + " dp")));

        onView(withId(R.id.magnet_size_minus)).perform(SettingsPress.tap());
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
        justAboveTheEvents();
        SharedPreferences p = ganimede.prefs();
        int x0 = p.getInt("m_clock_x", -1), y0 = p.getInt("m_clock_y", -1);
        Rect before = box(R.id.preview_clock_mark);
        onView(withId(R.id.settings_position_down)).perform(SettingsPress.tap());
        settle();
        assertEquals("↓ moves 4 dp", y0 + 4, p.getInt("m_clock_y", -1));
        assertEquals("↓ keeps x", x0, p.getInt("m_clock_x", -1));
        onView(withId(R.id.settings_position_value)).check(matches(withText(SettingsPress.position(x0, y0 + 4))));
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
        assertTrue("the outline goes round the clock in left-hand use too: " + outline + " around " + clock, outline.contains(clock));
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

    /** The handle pulled with the finger: the size goes by steps, down and up, until a neighbour stops it (spec 4). */
    @Test public void theHandlePulledByTheFingerSizesInStepsUntilANeighbour() {
        ganimede.seed().commit();
        open();
        onView(withId(R.id.preview_clock_mark)).perform(SettingsPress.tap());
        settle();
        justAboveTheEvents();
        SharedPreferences p = ganimede.prefs();
        int start = p.getInt("clock_dp", 0);
        float dp = dpOnScreen();
        Rect handle = box(R.id.magnet_handle);
        drag(handle, handle.exactCenterX() - 20 * dp, handle.exactCenterY() - 20 * dp); // up and toward the start: smaller
        int smaller = p.getInt("clock_dp", 0);
        assertTrue("the handle pulled in made the clock smaller: " + start + " → " + smaller, smaller < start);
        assertEquals("by whole steps of 4", 0, (start - smaller) % 4);
        onView(withId(R.id.magnet_size_value)).check(matches(withText(smaller + " dp")));

        handle = box(R.id.magnet_handle);
        drag(handle, handle.exactCenterX() + 100 * dp, handle.exactCenterY() + 100 * dp); // far out: the line and the events are in the way
        int stopped = p.getInt("clock_dp", 0);
        assertTrue("the handle pulled out made it bigger again: " + smaller + " → " + stopped, stopped > smaller);
        assertEquals("by whole steps of 4", 0, (stopped - smaller) % 4);
        onView(withId(R.id.magnet_hint)).check(matches(withText(startsWith(BLOCKED))));
        Rect clock = box(R.id.preview_clock_mark);
        assertFalse("the clock stopped before the line", Rect.intersects(clock, box(R.id.preview_line)));
        assertFalse("and before the events", Rect.intersects(clock, box(R.id.preview_event_mark)));
    }

    /**
     * Issue 062 (user, 6/12): a pull of the handle is saved once, when the finger lifts, and Undo takes it back in one step.
     * While the finger holds, the preview follows it from memory: the clock is drawn smaller, nothing written yet.
     */
    @Test public void aPullOfTheHandleIsSavedOnceAtReleaseAndUndoneInOneStep() {
        ganimede.seed().commit();
        open();
        onView(withId(R.id.preview_clock_mark)).perform(SettingsPress.tap());
        settle();
        SharedPreferences p = ganimede.prefs();
        int start = p.getInt("clock_dp", 0);
        float dp = dpOnScreen();
        Rect handle = box(R.id.magnet_handle);
        View clock = WidgetPanelKit.capture(R.id.preview_clock_mark), preview = WidgetPanelKit.capture(R.id.settings_preview);
        int tall = PreviewFrame.bounds(clock).height();
        AtomicInteger writes = ganimede.writesOf("clock_dp");
        onView(withId(R.id.settings_preview)).perform(Hand.gesture("pull the clock's handle in by 20 dp, then lift", hand -> {
            hand.downAt(handle.exactCenterX(), handle.exactCenterY());
            hand.moveTo(handle.exactCenterX() - 20 * dp, handle.exactCenterY() - 20 * dp, 600); // up and toward the start: smaller
            hand.await("the preview laid out under the held finger", preview, v -> !v.getRootView().isLayoutRequested());
            assertTrue("the preview does not follow the held finger: the clock is still " + tall + " px tall",
                    PreviewFrame.bounds(clock).height() < tall);
            assertEquals("clock_dp written while the finger still holds the handle", 0, writes.get());
            hand.release();
        }));
        settle();
        assertEquals("one write of clock_dp, at release", 1, writes.get());
        int smaller = p.getInt("clock_dp", 0);
        assertTrue("the pull made the clock smaller: " + start + " → " + smaller, smaller < start);
        onView(withId(R.id.magnet_size_value)).check(matches(withText(smaller + " dp")));
        onView(withId(R.id.settings_undo)).check(matches(isDisplayed())).perform(click());
        settle();
        assertEquals("Undo takes the pull back", start, p.getInt("clock_dp", 0));
        onView(withId(R.id.settings_undo)).check(matches(not(isDisplayed()))); // the pull was the only step
    }

    /**
     * Issue 062, defect 2 (user, 6/12: "Torna a prima"): a pull of the handle the system interrupts (ACTION_CANCEL) saves
     * nothing, and the preview draws the clock as before the pull.
     */
    @Test public void aCancelledPullOfTheHandleSavesNothing() {
        ganimede.seed().commit();
        open();
        onView(withId(R.id.preview_clock_mark)).perform(SettingsPress.tap());
        settle();
        SharedPreferences p = ganimede.prefs();
        int start = p.getInt("clock_dp", 0);
        float dp = dpOnScreen();
        Rect handle = box(R.id.magnet_handle);
        View clock = WidgetPanelKit.capture(R.id.preview_clock_mark), preview = WidgetPanelKit.capture(R.id.settings_preview);
        int tall = PreviewFrame.bounds(clock).height();
        AtomicInteger writes = ganimede.writesOf("clock_dp");
        onView(withId(R.id.settings_preview)).perform(Hand.gesture("pull the clock's handle in by 20 dp, then cancel", hand -> {
            hand.downAt(handle.exactCenterX(), handle.exactCenterY());
            hand.moveTo(handle.exactCenterX() - 20 * dp, handle.exactCenterY() - 20 * dp, 600);
            hand.await("the preview laid out under the held finger", preview, v -> !v.getRootView().isLayoutRequested());
            assertTrue("fixture: the held pull drew the clock smaller than " + tall + " px", PreviewFrame.bounds(clock).height() < tall);
            hand.cancel();
        }));
        settle();
        assertEquals("a cancelled pull writes clock_dp no time", 0, writes.get());
        assertEquals("the saved size is the one before the pull", start, p.getInt("clock_dp", 0));
        assertEquals("the preview draws the clock as before the pull", tall, PreviewFrame.bounds(clock).height());
    }

    /**
     * Issue 062, defect 11 (CI 47659469851): Customize opened before the Home saved the start arrangement (a fresh seed)
     * saves it at the preview's first layout; that save is not the user's, so Undo has nothing to take back yet. The pull
     * tests above count on it ("the pull was the only step").
     */
    @Test public void customizeOpenedBeforeTheHomeSavedTheStartHasNothingToUndo() {
        ganimede.seed().commit();
        open();
        assertTrue("fixture: the preview's first layout saved the start arrangement", ganimede.prefs().getBoolean("m_placed", false));
        onView(withId(R.id.settings_undo)).check(matches(not(isDisplayed())));
    }

    /**
     * Issue 062, defect 4 (as MagnetsTest#testPlayerSizePushesAndPullsOnlyThePiecesBelow states for − / +): the player's
     * handle pulled smaller pulls the part below it up by as much as the player lost; the gap between them stays.
     */
    @Test public void aPullOfThePlayersHandleSmallerPullsThePartBelowUpByAsMuch() {
        pullThePlayer(-1);
    }

    /** Issue 062, defect 4: the player's handle pulled bigger pushes the part below it down by as much as the player grew. */
    @Test public void aPullOfThePlayersHandleBiggerPushesThePartBelowDownByAsMuch() {
        pullThePlayer(1);
    }

    /**
     * While the finger holds a part within 6 dp of a neighbour's edge, a green guide marks that edge and the hint names
     * the neighbour (spec 2); left-handed, the guide is mirrored with the preview (spec 13).
     */
    @Test public void aHeldDragShowsTheGuideOnTheEdgeItSnapsTo() {
        ganimede.seed().putBoolean("left_handed", true).commit();
        open();
        SharedPreferences p = ganimede.prefs();
        int x = p.getInt("m_event_x", -1), clockX = p.getInt("m_clock_x", -2);
        assertEquals("fixture: the events and the clock start on one column", clockX, x);
        Rect area = area(), events = box(R.id.preview_event_mark);
        float dp = dpOnScreen(), centredX = (area.width() - events.width()) / 2f / dp;
        assertTrue("fixture: room under the events to drag them down 20 dp", box(R.id.preview_media_mark).top - events.bottom >= 32 * dp);
        assertTrue("fixture: the events' column is not the centre: " + centredX + " dp", Math.abs(centredX - x) > 2);

        // straight down: x stays on the clock's edge, 0 dp from it, which wins the snap
        onView(withId(R.id.settings_preview)).perform(press(events.exactCenterX(), events.exactCenterY()));
        onView(withId(R.id.settings_preview)).perform(moveTo(events.exactCenterX(), events.exactCenterY() + 20 * dp));
        settle();
        onView(withId(R.id.magnet_guide_x)).check(matches(isDisplayed()));
        Rect guide = box(R.id.magnet_guide_x);
        assertEquals("the guide is on the edge it snaps to, " + clockX + " dp from the right edge: " + guide + " in " + area,
                area.right - clockX * dp, guide.exactCenterX(), 3);
        onView(withId(R.id.magnet_hint)).check(matches(withText(containsString("agganciato a «"))));
        onView(withId(R.id.settings_preview)).perform(lift());
        settle();
        onView(withId(R.id.magnet_guide_x)).check(matches(withEffectiveVisibility(Visibility.GONE)));
    }

    /** "Allinea" Left and Right are the screen's: left-handed, Left still puts the clock at the left edge. */
    @Test public void lineItUpLeftAndRightAreTheScreensInLeftHandUse() {
        // the date and weather line off: it starts beside the clock (spec 187) and would stop the clock short of the edge
        ganimede.seed().putBoolean("left_handed", true).putBoolean("show_date", false).putBoolean("show_weather", false).commit();
        open();
        onView(withId(R.id.settings_brick_clock)).perform(scrollTo(), click());
        settle();
        float dp = dpOnScreen();
        SettingsPress.openMore();

        onView(clockTile(0)).perform(scrollTo(), click()); // Sinistra
        SettingsPress.closeMore(); // the sheet's window has the focus: the preview is read once it is closed
        settle();
        Rect area = area(), clock = box(R.id.preview_clock_mark);
        assertTrue("Left: the clock at the left edge on screen, within 8 dp: " + clock + " in " + area,
                clock.left - area.left <= 8 * dp + 2);

        SettingsPress.openMore();
        onView(clockTile(2)).perform(scrollTo(), click()); // Destra
        SettingsPress.closeMore();
        settle();
        clock = box(R.id.preview_clock_mark);
        assertTrue("Right: the clock at the right edge on screen, within 8 dp: " + clock + " in " + area,
                area.right - clock.right <= 8 * dp + 2);
    }

    /**
     * Issue 187, spec point 1 (img/187-1.png): Day of week chosen on the start arrangement, the clock keeps its place at
     * the largest size that fits there (its 144 dp at 72 would reach the events 8 to 11 dp under the 107 dp Overlap), and
     * no other part moves; before, the parts it hit were pushed away and the favourites ended above the clock.
     */
    @Test public void aNewClockStyleKeepsEveryPlaceAndShrinksTheClockToFit() {
        ganimede.seed().commit();
        open();
        Map<String, Object> before = places();
        onView(withId(R.id.settings_brick_clock)).perform(scrollTo(), click());
        settle();
        SettingsPress.openMore();
        onView(clockTile(3 + 2)).perform(scrollTo(), click()); // after Allinea's three: Overlap, Basic, Day of week
        SettingsPress.closeMore();
        settle();
        assertEquals("fixture: the style taken", "dayofweek", ganimede.prefs().getString("clock_style", null));
        Map<String, Object> after = places();
        assertTrue("the clock got smaller to keep its place: " + before + " → " + after,
                (Integer) after.get("clock_dp") < (Integer) before.get("clock_dp"));
        before.remove("clock_dp");
        after.remove("clock_dp");
        assertEquals("no place and no other size changed", before, after);
        noOverlap(boxes());
        assertTrue("the favourites stay under the clock",
                box(R.id.settings_preview_favourite_rows).top > box(R.id.preview_clock_mark).bottom);
    }

    /** Issue 219: the real style choices enlarge the four narrow clocks while keeping the user's size. */
    @Test public void choosingANarrowStyleKeepsTheNormalWidthAndTheUsersSize() {
        PlaceholderKit.place(ganimede.seed().putString("clock_style", "basic").putInt("clock_dp", 40)
                .putBoolean("show_date", false).putBoolean("show_weather", false).putBoolean("event_preview", false)
                .putBoolean("media_player", false).putBoolean("music_on_headset", false).putBoolean("alpha_home", false),
                "clock", 16, 16).commit();
        open();
        onView(withId(R.id.settings_brick_clock)).perform(scrollTo(), click());
        settle();
        int normalWidth = box(R.id.preview_clock_mark).width();
        for (String style : new String[]{"big3", "ios4", "ios5", "ios6", "basic"}) {
            SettingsPress.openMore();
            int index = java.util.Arrays.asList(ClockView.STYLES).indexOf(style);
            onView(clockTile(3 + index)).perform(scrollTo(), click());
            SettingsPress.closeMore();
            settle();
            assertEquals("the chosen style is saved", style, ganimede.prefs().getString("clock_style", null));
            assertEquals(style + " has Basic's width in the miniature", normalWidth, box(R.id.preview_clock_mark).width(), 2f);
            assertEquals(style + " keeps the user's size", 40, ganimede.prefs().getInt("clock_dp", -1));
            assertEquals(style + " remembers the same chosen size", 40, ganimede.prefs().getInt("clock_dp_chosen", -1));
        }
    }

    /** A part at the end limit, picked: its handle's 48 dp touch area stays inside the preview's frame. */
    @Test public void theHandleOfAPartAtTheEndEdgeStaysInsideThePreview() {
        PlaceholderKit.place(ganimede.seed(), "clock", 1000, 4).commit(); // past the end: drawn at the end limit
        open();
        Rect area = area(), clock = box(R.id.preview_clock_mark);
        assertTrue("fixture: the clock at the end limit: " + clock + " in " + area, area.right - clock.right <= 8 * dpOnScreen() + 2);
        onView(withId(R.id.preview_clock_mark)).perform(SettingsPress.tap());
        settle();
        float[] f = PreviewFrame.frame(WidgetPanelKit.capture(R.id.settings_preview));
        Rect handle = box(R.id.magnet_handle);
        assertTrue("the handle lies inside the preview's frame " + java.util.Arrays.toString(f) + ": " + handle,
                handle.left >= f[0] - 1 && handle.top >= f[1] - 1 && handle.right <= f[0] + f[2] + 1 && handle.bottom <= f[1] + f[3] + 1);
    }

    /**
     * Saved places are the user's: a layout only draws. Two parts saved on one another (as an old file or another area
     * leaves them) are drawn apart on the Home, and the saved m_ keys stay exactly as they were.
     */
    @Test public void aLayoutNeverRewritesTheSavedPlaces() {
        SharedPreferences.Editor e = ganimede.seed();
        PlaceholderKit.place(e, "clock", 24, 200);
        PlaceholderKit.place(e, "line", 24, 200).commit();
        Map<String, Object> seeded = saved();
        home = WidgetPanelKit.launchHome();
        View screen = WidgetPanelKit.capture(R.id.home_screen);
        ViewConditionIdlingResource.await("the Home laid out", screen, v -> !v.getRootView().isLayoutRequested());
        View clock = WidgetPanelKit.capture(R.id.home_clock), line = (View) WidgetPanelKit.capture(R.id.home_weather).getParent();
        assertTrue("fixture: the clock and the line are drawn", clock.isShown() && line.isShown());
        View[] parts = {clock, line, WidgetPanelKit.capture(R.id.home_favourites_panel),
                (View) WidgetPanelKit.capture(R.id.home_media_row).getParent(), WidgetPanelKit.capture(R.id.home_event_list)};
        for (int i = 0; i < parts.length; i++)
            for (int j = i + 1; j < parts.length; j++) {
                if (!parts[i].isShown() || !parts[j].isShown()) continue;
                Rect a = WidgetPanelKit.bounds(parts[i]), b = WidgetPanelKit.bounds(parts[j]);
                assertFalse("nothing drawn on the Home overlaps: " + a + " and " + b, Rect.intersects(a, b));
            }
        assertEquals("a layout draws, it never saves: the saved places are the seeded ones", seeded, saved());
    }

    // ---- helpers

    /**
     * The player at x 8, y 300 (clear of the start's top group) at its default size, the favourites 48 dp under it, far
     * from the bottom; the player's handle pulled 25 dp out ({@code way} 1: three sizes bigger) or in (-1: three smaller).
     */
    private void pullThePlayer(int way) {
        SharedPreferences.Editor e = ganimede.seed();
        PlaceholderKit.place(e, "media", 8, 300);
        PlaceholderKit.place(e, "apps", 60, 460).commit();
        open();
        onView(withId(R.id.preview_media_mark)).perform(SettingsPress.tap());
        settle();
        SharedPreferences p = ganimede.prefs();
        int y0 = p.getInt("m_apps_y", -1);
        float dp = dpOnScreen();
        Rect player = box(R.id.preview_media_mark), apps = box(R.id.settings_preview_favourite_rows);
        int gap = apps.top - player.bottom;
        assertTrue("fixture: the favourites lie under the player, " + gap + " px apart", gap > 8 * dp);
        Rect handle = box(R.id.magnet_handle);
        drag(handle, handle.exactCenterX() + way * 25 * dp, handle.exactCenterY() + way * 25 * dp);
        Rect pulled = box(R.id.preview_media_mark), below = box(R.id.settings_preview_favourite_rows);
        assertTrue("fixture: the pull changed the player's height: " + player.height() + " → " + pulled.height() + " px",
                way * (pulled.height() - player.height()) > 8 * dp);
        assertEquals("the favourites keep their gap under the player on screen", gap, below.top - pulled.bottom, 3);
        boolean music = p.getBoolean("music_on_headset", true);
        int grew = MediaLayout.at(p.getInt("media_size", -1)).height(music) - MediaLayout.at(15).height(music); // 15: the default size, none seeded
        assertEquals("their saved place moves by the player's change in height, dp", y0 + grew, p.getInt("m_apps_y", -1));
    }

    /** The clock page's tiles: "Allinea" (Left, Centre, Right), then the styles in ClockView.STYLES's order. */
    private static Matcher<View> clockTile(int index) {
        return allOf(withId(R.id.settings_tile), new TypeSafeMatcher<View>() {
            @Override protected boolean matchesSafely(View v) {
                return WidgetPanelKit.descendantsWithId(v.getRootView(), R.id.settings_tile).indexOf(v) == index;
            }
            @Override public void describeTo(Description d) { d.appendText("the clock page's tile number " + index); }
        });
    }

    /** A finger put down at (x, y) on screen and kept there, for checks while it holds. */
    private ViewAction press(float x, float y) {
        return action("finger down and held", ui -> {
            at = new float[]{x, y};
            finger = MotionEvents.sendDown(ui, at, Press.FINGER.describePrecision()).down;
        });
    }

    /** The held finger carried to (x, y) in steps, still down. */
    private ViewAction moveTo(float x, float y) {
        return action("held finger moved", ui -> {
            float[] from = at;
            for (int i = 1; i <= 10; i++) {
                at = new float[]{from[0] + (x - from[0]) * i / 10, from[1] + (y - from[1]) * i / 10};
                assertTrue("Espresso injected MOVE", MotionEvents.sendMovement(ui, finger, at));
                ui.loopMainThreadUntilIdle();
            }
        });
    }

    private ViewAction lift() {
        return action("held finger lifted", ui -> {
            assertTrue("Espresso injected UP", MotionEvents.sendUp(ui, finger, at));
            finger.recycle();
            finger = null;
        });
    }

    private static ViewAction action(String what, java.util.function.Consumer<UiController> work) {
        return new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return what; }
            @Override public void perform(UiController ui, View view) { work.accept(ui); }
        };
    }

    /** The saved places only: m_<part>_x/y. */
    private Map<String, Object> saved() {
        Map<String, Object> m = new TreeMap<>();
        for (Map.Entry<String, ?> e : ganimede.prefs().getAll().entrySet())
            if (e.getKey().matches("m_[a-z]+_[xy]")) m.put(e.getKey(), e.getValue());
        return m;
    }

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

    /** The start arrangement puts the clock 8 to 11 dp above the events (Magnets.start): what the next steps rely on. */
    private static void justAboveTheEvents() {
        Rect clock = box(R.id.preview_clock_mark), events = box(R.id.preview_event_mark);
        float gap = (events.top - clock.bottom) / dpOnScreen();
        assertTrue("fixture: the clock 8 to 11 dp above the events, it is " + gap, gap > 7 && gap < 12);
        assertTrue("fixture: the clock is over the events", clock.left < events.right && events.left < clock.right);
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
        return SettingsPress.position(p.getInt("m_" + part + "_x", -1), p.getInt("m_" + part + "_y", -1));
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
