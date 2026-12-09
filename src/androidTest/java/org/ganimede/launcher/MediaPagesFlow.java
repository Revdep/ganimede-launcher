package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Rect;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.Gestures;

import org.hamcrest.Matcher;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue 240: with two or more apps playing or paused on a track, a sideways swipe on the Home player turns to the other
 * app, and its keys command the app shown. The apps are MediaSessions of this process with invented tracks; the first
 * plays, the second is paused, so back on Home the first is shown (spec 4). The decisions are MediaPagesTest's and
 * GesturesTest's; these check the wiring.
 */
@RunWith(AndroidJUnit4.class)
public final class MediaPagesFlow {
    private static final String FIRST = "Primo brano e2e", SECOND = "Secondo brano e2e", THIRD = "Terzo brano e2e";
    /**
     * From the middle of the player, fast as a flick: Espresso's swipeRight starts 8 % into the row, which on the user's
     * Home (player at x 4 dp) is the strip opposite the alphabet, whose swipes stay as today (spec 11).
     */
    private static final ViewAction LEFT = WidgetPanelKit.SWIPE_LEFT_FROM_EMPTY_HOME,
            RIGHT = new GeneralSwipeAction(Swipe.FAST, GeneralLocation.CENTER, GeneralLocation.CENTER_RIGHT, Press.FINGER);

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final List<MediaSession> sessions = new ArrayList<>();
    private final MediaKit.Heard second = new MediaKit.Heard();
    private ActivityScenario<Activity> home;

    @After public void close() {
        if (home != null) home.close();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> sessions.forEach(MediaSession::release));
        Notifications.listenerOff();
    }

    /** Rule 25: the user's Home of issue 223 (player at 12 sp, at x 4 dp); spec 1 and 10: the swipe never opens the widget panel. */
    @Test public void leftSwipeOnThePlayerShowsTheOtherApp() throws Exception {
        MediaGeometryFlow.usersHome(ganimede, 12).putBoolean("media_player", true).commit();
        View row = homeWithTwoApps();
        MediaGeometryFlow.screenshot("player-pages-before.png"); // before and after, for the user (rule 26)
        onView(withId(R.id.home_media_row)).perform(LEFT);
        awaitShown(row, SECOND);
        MediaGeometryFlow.screenshot("player-pages-after.png");
        onView(withId(R.id.widget_panel)).check(doesNotExist());
    }

    /** Spec 17: on the user's Home the cover lies in the strip opposite the alphabet; a sideways swipe from it turns the page. */
    @Test public void swipeFromTheCoverInTheOppositeStripShowsTheOtherApp() {
        MediaGeometryFlow.usersHome(ganimede, 12).putBoolean("media_player", true).commit();
        View row = homeWithTwoApps();
        onView(allOf(withId(R.id.media_artwork), isDisplayed())).check((cover, missing) -> {
            if (missing != null) throw missing;
            Rect r = new Rect();
            cover.getGlobalVisibleRect(r);
            float zone = Gestures.ALPHABET_ZONE_DP * cover.getResources().getDisplayMetrics().density;
            assertTrue("fixture: the cover's middle (x " + r.centerX() + " px) is in the strip opposite the alphabet, on the left",
                    r.centerX() <= zone);
        });
        onView(allOf(withId(R.id.media_artwork), isDisplayed())).perform(new GeneralSwipeAction(Swipe.FAST, GeneralLocation.CENTER,
                view -> { // 200 dp to the right of the cover's middle, flat
                    float[] at = GeneralLocation.CENTER.calculateCoordinates(view);
                    return new float[]{at[0] + 200 * view.getResources().getDisplayMetrics().density, at[1]};
                }, Press.FINGER));
        awaitShown(row, SECOND);
    }

    /** Spec 10: right as well as left. */
    @Test public void rightSwipeOnThePlayerShowsTheOtherAppToo() {
        ganimede.seed().commit();
        View row = homeWithTwoApps();
        onView(withId(R.id.home_media_row)).perform(RIGHT);
        awaitShown(row, SECOND);
    }

    /** Spec 1: the keys command the app shown; the second app, paused, hears play from its cover (issue 252). */
    @Test public void playPauseCommandsTheAppShown() {
        ganimede.seed().commit();
        View row = homeWithTwoApps();
        onView(withId(R.id.home_media_row)).perform(LEFT);
        awaitShown(row, SECOND);
        onView(allOf(withId(R.id.media_artwork), isDisplayed())).perform(click()); // issue 252: the cover plays and pauses
        assertEquals("play/pause on the second app's page reaches the second app", "play", second.awaitCommand());
    }

    /** Spec 5: music starting in another app turns the player to it, from the page the user swiped to. */
    @Test public void musicStartingInAnotherAppShowsIt() {
        ganimede.seed().commit();
        View row = homeWithTwoApps();
        onView(withId(R.id.home_media_row)).perform(LEFT);
        awaitShown(row, SECOND);
        session("third", THIRD, PlaybackState.STATE_PLAYING, null);
        awaitShown(row, THIRD);
    }

    /** Spec 4: the choice made with the swipe is not kept; back on Home from another screen, the app that plays is shown. */
    @Test public void backOnHomeShowsTheAppThatPlays() throws Exception {
        ganimede.seed().commit();
        View row = homeWithTwoApps();
        onView(withId(R.id.home_media_row)).perform(LEFT);
        awaitShown(row, SECOND);
        ganimede.openSettings();
        ganimede.pressHome();
        awaitShown(WidgetPanelKit.capture(R.id.home_media_row), FIRST);
    }

    /**
     * Spec 13: TalkBack's two actions, in Italian, on the node TalkBack puts its focus on when it reads the player's title
     * (review 1: actions on a node TalkBack never focuses reach no one); «Lettore successivo» there turns to the other app.
     */
    @Test public void talkBackNextPlayerShowsTheOtherApp() {
        ganimede.seed().putString("lang", "it").commit();
        View row = homeWithTwoApps();
        onView(allOf(withId(R.id.media_title), isDisplayed())).check((title, missing) -> {
            if (missing != null) throw missing;
            String next = null, previous = null;
            for (AccessibilityNodeInfo.AccessibilityAction a : talkBackFocus(title).createAccessibilityNodeInfo().getActionList()) {
                if (a.getId() == R.id.action_next_player) next = String.valueOf(a.getLabel());
                if (a.getId() == R.id.action_previous_player) previous = String.valueOf(a.getLabel());
            }
            assertEquals("TalkBack's next player action, on the node it focuses for the title", "Lettore successivo", next);
            assertEquals("TalkBack's previous player action, on the node it focuses for the title", "Lettore precedente", previous);
        });
        onView(allOf(withId(R.id.media_title), isDisplayed())).perform(new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "TalkBack's next player action on the node it focuses for the title"; }
            @Override public void perform(UiController ui, View title) {
                assertTrue("the focused node took the action", talkBackFocus(title).performAccessibilityAction(R.id.action_next_player, null));
            }
        });
        awaitShown(row, SECOND);
    }

    /** Review 6: flicked back while the first flick still slides, the player returns to the first app; the first turn is not lost. */
    @Test public void aFlickBackWhileThePageSlidesReturnsToTheFirstApp() {
        ganimede.seed().commit();
        View row = homeWithTwoApps();
        Rect player = WidgetPanelKit.bounds(row); // at rest the page shown fills the player's room
        AnimatorKit.slow(() -> {
            onView(withId(R.id.home_media_row)).perform(LEFT); // the page slides toward the second app, ten times slower
            onView(withId(R.id.home_screen)).perform(flick(player, 0.3f, 0.7f));
            awaitShown(row, FIRST);
        });
    }

    /**
     * Review 7: while the page slides, the part of the player it has left still is the player: a left swipe there turns
     * the page (spec 10), it never opens the widget panel.
     */
    @Test public void aSwipeOnThePlayerWhileItSlidesNeverOpensTheWidgetPanel() {
        ganimede.seed().commit();
        View row = homeWithTwoApps();
        Rect player = WidgetPanelKit.bounds(row);
        AnimatorKit.slow(() -> {
            onView(withId(R.id.home_media_row)).perform(LEFT); // the page shown moves left, off the player's right part
            onView(withId(R.id.home_screen)).perform(flick(player, 0.75f, 0.25f));
            onView(withId(R.id.widget_panel)).check(doesNotExist());
        });
    }

    /** Review 8 and spec 4, 8: back on Home after a swipe, the app that plays is drawn in place; only spec 5 and 6 slide. */
    @Test public void backOnHomeTheAppThatPlaysShowsWithoutASlide() throws Exception {
        ganimede.seed().commit();
        View row = homeWithTwoApps();
        onView(withId(R.id.home_media_row)).perform(LEFT);
        awaitShown(row, SECOND);
        ganimede.openSettings(); // its own task: the Home stays, and the scale reaches the process through this window
        AnimatorKit.slow(() -> {
            AnimatorKit.Frames moved = new AnimatorKit.Frames(row, () -> Math.round(row.getTranslationX()));
            try {
                ganimede.pressHome();
                awaitShown(row, FIRST);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            } finally {
                moved.stop();
            }
            for (int x : moved.values)
                assertEquals("back on Home the player stays in place on every frame: offsets " + moved.values, 0, x);
        });
    }

    /** Spec 10: off the player, the left swipe still opens the widget panel with two apps. */
    @Test public void leftSwipeOffThePlayerStillOpensTheWidgetPanel() {
        ganimede.seed().commit();
        homeWithTwoApps();
        onView(withId(R.id.home_screen)).check((screen, missing) -> {
            if (missing != null) throw missing;
            Rect player = new Rect(), whole = new Rect();
            screen.findViewById(R.id.home_media_row).getGlobalVisibleRect(player);
            screen.getGlobalVisibleRect(whole);
            assertFalse("fixture: the swipe from the Home's middle starts off the player", player.contains(whole.centerX(), whole.centerY()));
        });
        WidgetPanelKit.openFromEmptyHome();
    }

    /** Spec 10: with one app, the left swipe on the player opens the widget panel, as today. */
    @Test public void withOneAppALeftSwipeOnThePlayerOpensTheWidgetPanel() {
        ganimede.seed().commit();
        session("first", FIRST, PlaybackState.STATE_PLAYING, null);
        View row = launchHome();
        awaitShown(row, FIRST);
        onView(withId(R.id.home_media_row)).perform(LEFT);
        WidgetPanelKit.awaitPanel();
    }

    /** A fast flat flick on the Home across the player's room {@code player} (screen px), from and to these fractions of its width. */
    private static ViewAction flick(Rect player, float from, float to) {
        return new GeneralSwipeAction(Swipe.FAST, v -> new float[]{player.left + from * player.width(), player.exactCenterY()},
                v -> new float[]{player.left + to * player.width(), player.exactCenterY()}, Press.FINGER);
    }

    /** The view TalkBack focuses to read {@code v}: its nearest actionable ancestor, else itself (TalkBack's focus rule). */
    private static View talkBackFocus(View v) {
        for (View at = v; at != null; at = at.getParent() instanceof View ? (View) at.getParent() : null) {
            AccessibilityNodeInfo n = at.createAccessibilityNodeInfo();
            if (n.isClickable() || n.isLongClickable() || n.isFocusable() || n.isScreenReaderFocusable()) return at;
        }
        return v;
    }

    /** The first app playing, the second paused on its track (heard by {@link #second}); the Home's player once it shows the first. */
    private View homeWithTwoApps() {
        session("second", SECOND, PlaybackState.STATE_PAUSED, second);
        session("first", FIRST, PlaybackState.STATE_PLAYING, null);
        View row = launchHome();
        awaitShown(row, FIRST); // spec 4: the app playing
        return row;
    }

    private View launchHome() {
        home = WidgetPanelKit.launchHome();
        View row = WidgetPanelKit.capture(R.id.home_media_row);
        MediaKit.awaitHomeRow(row);
        return row;
    }

    /** An active session of this process with an invented track in this state, its commands heard by {@code heard} if not null. */
    private void session(String tag, String title, int state, MediaKit.Heard heard) {
        Notifications.listenerOn();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            MediaSession s = new MediaSession(InstrumentationRegistry.getInstrumentation().getTargetContext(), "pages-e2e-" + tag);
            if (heard != null) s.setCallback(heard);
            s.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title)
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, 100_000).build());
            s.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_PLAY
                    | PlaybackState.ACTION_PAUSE).setState(state, 30_000, 1f).build());
            s.setActive(true);
            sessions.add(s);
        });
    }

    /** The player settled on {@code title}: one title on screen, the others' pages (if drawn) out of sight, no layout pending. */
    private static void awaitShown(View row, String title) {
        ViewConditionIdlingResource.await("the player settled on " + title, row,
                v -> title.equals(shownTitle(v)) && !v.getRootView().isLayoutRequested());
    }

    /** The only title of the player on screen; null while none or several (a page turning) are. */
    private static String shownTitle(View row) {
        List<TextView> onScreen = new ArrayList<>();
        for (TextView t : WidgetPanelKit.<TextView>descendantsWithId(row, R.id.media_title))
            if (t.isShown() && t.getGlobalVisibleRect(new Rect())) onScreen.add(t);
        return onScreen.size() == 1 ? onScreen.get(0).getText().toString() : null;
    }
}
