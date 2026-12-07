package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

import java.util.List;

import org.ganimede.launcher.core.MediaPages.Session;

/**
 * Issue 240: the Home player's pages, one per media session, as the system's media carousel (Specifica approvata 2-6, 9).
 * Sessions are listed in the system's order (getActiveSessions); keys stand for their MediaSession.Tokens.
 */
public class MediaPagesTest {
    /** PlaybackState.STATE_NONE, STATE_STOPPED, STATE_PAUSED and STATE_PLAYING. */
    private static final int NONE = 0, STOPPED = 1, PAUSED = 2, PLAYING = 3;
    /** PlaybackState.STATE_BUFFERING, STATE_CONNECTING, STATE_SKIPPING_TO_PREVIOUS, _TO_NEXT and _TO_QUEUE_ITEM: passing states. */
    private static final int BUFFERING = 6, CONNECTING = 8, SKIPPING_TO_PREVIOUS = 9, SKIPPING_TO_NEXT = 10, SKIPPING_TO_QUEUE_ITEM = 11;
    private static final boolean TRACK = true, NO_TRACK = false, FORWARD = true, BACK = false;

    private static Session<String> s(String key, int state, boolean track) {
        return new Session<>(key, state, track);
    }

    /** Spec 2 and 3: the paused one listed first by the system stays first. */
    public static void testPlayingAndPausedWithATrackAreTwoPagesInTheSystemOrder() {
        eq(List.of("a", "b"), MediaPages.pages(List.of(s("a", PAUSED, TRACK), s("b", PLAYING, TRACK))),
                "an app paused on a track and one playing: two pages, in the order the system lists them");
    }

    public static void testEveryPlayingOrPausedSessionCountsWithNoLimit() {
        eq(List.of("a", "b", "c", "d", "e"), MediaPages.pages(List.of(s("a", PLAYING, TRACK), s("b", PAUSED, TRACK),
                        s("c", PAUSED, TRACK), s("d", PLAYING, TRACK), s("e", PAUSED, TRACK))),
                "five apps playing or paused on a track: five pages, none dropped");
    }

    /** As today's player: a paused session needs a track; a playing one counts even before its metadata arrives. */
    public static void testPausedWithoutATrackStoppedAndNoneAreNoPage() {
        eq(List.of("d"), MediaPages.pages(List.of(s("a", PAUSED, NO_TRACK), s("b", STOPPED, TRACK), s("c", NONE, TRACK),
                        s("d", PLAYING, NO_TRACK))),
                "paused without a track, stopped and no state are no page; playing without metadata yet is one");
    }

    public static void testOneSessionIsOnePageAndNoSessionNoPage() {
        eq(List.of("a"), MediaPages.pages(List.of(s("a", PLAYING, TRACK))), "one app playing: one page, the player as today");
        eq(List.of(), MediaPages.pages(List.of()), "no session: no page, no player");
    }

    /** Spec 4: back on Home the choice is forgotten (shown null): the app that plays, else the first page. */
    public static void testBackOnHomeShowsTheAppThatPlays() {
        List<Session<String>> now = List.of(s("a", PAUSED, TRACK), s("b", PLAYING, TRACK));
        eq("b", MediaPages.shown(now, now, null), "back on Home with a paused app listed first: the one playing is shown");
        List<Session<String>> paused = List.of(s("a", PAUSED, TRACK), s("b", PAUSED, TRACK));
        eq("a", MediaPages.shown(paused, paused, null), "back on Home with none playing: the first page is shown");
    }

    /** The swipe itself must hold: another app that simply keeps playing does not pull the player back. */
    public static void testThePageSwipedToStaysWhileAnotherAppKeepsPlaying() {
        List<Session<String>> now = List.of(s("a", PLAYING, TRACK), s("b", PAUSED, TRACK));
        eq("b", MediaPages.shown(now, now, "b"), "swiped to the paused app while the other plays on: the paused one stays shown");
    }

    /** Spec 5: music starting in another app, a session already there or a new one, takes the player. */
    public static void testMusicStartingInAnotherAppShowsIt() {
        eq("b", MediaPages.shown(List.of(s("a", PAUSED, TRACK), s("b", PAUSED, TRACK)),
                        List.of(s("a", PAUSED, TRACK), s("b", PLAYING, TRACK)), "a"),
                "watching paused a, b starts playing: the player turns to b");
        eq("c", MediaPages.shown(List.of(s("a", PLAYING, TRACK), s("b", PAUSED, TRACK)),
                        List.of(s("a", PLAYING, TRACK), s("b", PAUSED, TRACK), s("c", PLAYING, TRACK)), "b"),
                "watching b, a new app c starts playing (listed after a, which plays on): the player turns to c, not to a");
    }

    public static void testTheShownAppStartingToPlayStaysShown() {
        eq("b", MediaPages.shown(List.of(s("a", PLAYING, TRACK), s("b", PAUSED, TRACK)),
                        List.of(s("a", PAUSED, TRACK), s("b", PLAYING, TRACK)), "b"),
                "play pressed on the page shown: it stays shown");
    }

    /** Spec 6: the page shown goes, the next one takes its place. */
    public static void testTheShownAppClosingShowsTheNextPage() {
        eq("c", MediaPages.shown(List.of(s("a", PLAYING, TRACK), s("b", PAUSED, TRACK), s("c", PAUSED, TRACK)),
                        List.of(s("a", PLAYING, TRACK), s("c", PAUSED, TRACK)), "b"),
                "b, between a playing and c, closes: the page next to it, c, is shown (not a, the one playing)");
    }

    public static void testTheShownAppLosingItsTrackShowsTheNextPage() {
        eq("c", MediaPages.shown(List.of(s("a", PLAYING, TRACK), s("b", PAUSED, TRACK), s("c", PAUSED, TRACK)),
                        List.of(s("a", PLAYING, TRACK), s("b", PAUSED, NO_TRACK), s("c", PAUSED, TRACK)), "b"),
                "b, paused, loses its track: the page next to it, c, is shown");
    }

    /** Spec 6 with spec 9: the next page after the last is the first. */
    public static void testTheLastPageClosingShowsTheFirst() {
        eq("a", MediaPages.shown(List.of(s("a", PAUSED, TRACK), s("b", PLAYING, TRACK), s("c", PAUSED, TRACK)),
                        List.of(s("a", PAUSED, TRACK), s("b", PLAYING, TRACK)), "c"),
                "c, the last page, closes: round the end to the first page, a (not b, the one playing)");
    }

    public static void testOneAppLeftIsThePlayerAsToday() {
        eq("a", MediaPages.shown(List.of(s("a", PLAYING, TRACK), s("b", PAUSED, TRACK)), List.of(s("a", PLAYING, TRACK)), "b"),
                "b closes and only a is left: a is shown");
        eq(null, MediaPages.shown(List.of(s("a", PLAYING, TRACK)), List.of(), "a"), "the last app closes: nothing is shown");
    }

    /** Spec 9: a swipe turns one page, round the ends in both directions. */
    public static void testASwipeTurnsOnePageRoundTheEnds() {
        List<String> three = List.of("a", "b", "c");
        eq("b", MediaPages.step(three, "a", FORWARD), "forward from the first page: the second");
        eq("a", MediaPages.step(three, "c", FORWARD), "forward from the last page: round to the first");
        eq("c", MediaPages.step(three, "a", BACK), "back from the first page: round to the last");
        eq("a", MediaPages.step(three, "b", BACK), "back from the second page: the first");
    }

    public static void testWithTwoPagesBothDirectionsShowTheOther() {
        List<String> two = List.of("a", "b");
        eq("b", MediaPages.step(two, "a", FORWARD), "two apps, forward: the other one");
        eq("b", MediaPages.step(two, "a", BACK), "two apps, back: the other one too");
        eq("a", MediaPages.step(two, "b", FORWARD), "and forward again: back to the first");
    }

    /** Spec 15: an app passing through loading, connecting or a skip keeps its page, in its place. */
    public static void testAPassingStateKeepsTheAppsPageInItsPlace() {
        for (int passing : new int[]{BUFFERING, CONNECTING, SKIPPING_TO_PREVIOUS, SKIPPING_TO_NEXT, SKIPPING_TO_QUEUE_ITEM})
            eq(List.of("a", "b", "c"), MediaPages.pages(List.of(s("a", PLAYING, TRACK), s("b", passing, TRACK), s("c", PAUSED, TRACK))),
                    "b in passing state " + passing + " between a and c: still three pages, b second");
    }

    /** Spec 15, minimal: a passing state counts as a page only with a track, as a paused app does. */
    public static void testAPassingStateWithoutATrackIsNoPage() {
        eq(List.of("a"), MediaPages.pages(List.of(s("a", PLAYING, TRACK), s("b", BUFFERING, NO_TRACK))),
                "b loading with no metadata yet: no page");
    }

    /** Spec 15: the shown app loading does not move the player. */
    public static void testTheShownAppLoadingStaysShown() {
        eq("b", MediaPages.shown(List.of(s("a", PLAYING, TRACK), s("b", PAUSED, TRACK)),
                        List.of(s("a", PLAYING, TRACK), s("b", BUFFERING, TRACK)), "b"),
                "b shown goes from paused to loading while a plays: b stays shown");
    }

    public static void testTheShownAppSkippingStaysShown() {
        eq("a", MediaPages.shown(List.of(s("a", PLAYING, TRACK), s("b", PAUSED, TRACK)),
                        List.of(s("a", SKIPPING_TO_NEXT, TRACK), s("b", PAUSED, TRACK)), "a"),
                "a shown skips to its next track: a stays shown, b is not shown in the meantime");
    }

    /** Spec 15 with spec 5: an app that was playing and comes back from a skip has not started music: no pull. */
    public static void testAnotherAppSkippingAndPlayingOnDoesNotTakeThePlayer() {
        List<Session<String>> skipping = List.of(s("a", SKIPPING_TO_NEXT, TRACK), s("b", PAUSED, TRACK));
        eq("b", MediaPages.shown(List.of(s("a", PLAYING, TRACK), s("b", PAUSED, TRACK)), skipping, "b"),
                "swiped to b, a skips to its next track: b stays shown");
        eq("b", MediaPages.shown(skipping, List.of(s("a", PLAYING, TRACK), s("b", PAUSED, TRACK)), "b"),
                "a plays its next track: it only went on playing, b stays shown");
    }

    // ---- Review of issue 240: the swipe's release, the automatic turn and the page beside, decided in plain values.
    // Release: a page 1000 px wide, the minimum fling speed 100 px/s; offset negative = moved left, toward the next page.

    /** Spec 8: lifted without a fling, the nearest page: it turns only past half the width, a slow lift is no flick. */
    public static void testASlowReleaseTurnsOnlyPastHalfTheWidth() {
        eq(1, MediaPages.turn(-501, 1000, 0, 100, 3), "lifted 501 px toward the next page: the next page");
        eq(0, MediaPages.turn(-499, 1000, 0, 100, 3), "lifted 499 px toward the next page: back to the page shown");
        eq(-1, MediaPages.turn(501, 1000, 0, 100, 3), "lifted 501 px toward the previous page: the previous page");
        eq(0, MediaPages.turn(499, 1000, 0, 100, 3), "lifted 499 px toward the previous page: back to the page shown");
        eq(1, MediaPages.turn(-700, 1000, 50, 100, 3), "700 px toward the next page, lifted at 50 px/s (no flick): the next page");
    }

    public static void testAFlickTurnsTowardTheSideThePageMoved() {
        eq(1, MediaPages.turn(-100, 1000, -2000, 100, 3), "100 px toward the next page and flicked left: the next page");
        eq(-1, MediaPages.turn(100, 1000, 2000, 100, 3), "100 px toward the previous page and flicked right: the previous page");
    }

    /** U§4: a flick back never lands across, on the page on the other side of the one shown. */
    public static void testAFlickBackSettlesOnThePageShown() {
        eq(0, MediaPages.turn(-300, 1000, 2000, 100, 3),
                "[a, b, c] showing a, dragged 300 px toward b, then flicked back right: a again, not c");
        eq(0, MediaPages.turn(300, 1000, -2000, 100, 3),
                "[a, b, c] showing a, dragged 300 px toward c, then flicked back left: a again, not b");
        eq(0, MediaPages.turn(-700, 1000, 2000, 100, 3), "dragged past half way toward b, then flicked back right: a again");
    }

    public static void testWithOnePageOrNoWidthNothingTurns() {
        eq(0, MediaPages.turn(-600, 1000, -2000, 100, 1), "the other app ended during the swipe, one page left: it stays");
        eq(0, MediaPages.turn(0, 0, 0, 100, 3), "the player not laid out yet (width 0): it stays");
    }

    /** Spec 5, 6, 8: an automatic turn slides as the swipe that would reach that page. */
    public static void testAnAutomaticTurnToTheNextOrPreviousPageSlidesThatWay() {
        List<String> three = List.of("a", "b", "c");
        eq(1, MediaPages.towards(three, "a", "b"), "a shown, b starts playing: b comes in as the next page, from the right");
        eq(-1, MediaPages.towards(three, "b", "a"), "b shown, a starts playing: a comes in as the previous page, from the left");
    }

    /** Spec 9: the pages go round, so the first is the page after the last. */
    public static void testAnAutomaticTurnRoundTheEndSlidesAsTheSwipeRoundTheEnd() {
        List<String> three = List.of("a", "b", "c");
        eq(1, MediaPages.towards(three, "c", "a"), "c shown, a starts playing: a is the page after c, it comes in from the right");
        eq(-1, MediaPages.towards(three, "a", "c"), "a shown, c starts playing: c is the page before a, it comes in from the left");
    }

    /** Spec 6: the page shown closed, the next page takes its place, as a swipe to the next page. */
    public static void testAnAutomaticTurnAfterTheShownAppClosedSlidesForward() {
        eq(1, MediaPages.towards(List.of("a", "c"), "b", "c"), "b shown closes, c takes its place: from the right");
        eq(1, MediaPages.towards(List.of("a", "b"), "c", "a"), "c, the last, closes, round to a: from the right");
    }

    /** Spec 8: while the finger moves the page shown, the next page waits on the right, the previous one on the left. */
    public static void testDuringASwipeTheNextOrPreviousPageIsBeside() {
        List<String> three = List.of("a", "b", "c");
        eq("b", MediaPages.beside(three, "a", -10, null), "a moved left: b beside it");
        eq("c", MediaPages.beside(three, "a", 10, null), "a moved right: c beside it, round the end");
        eq(null, MediaPages.beside(three, "a", 0, null), "a at rest: nothing beside");
        eq(null, MediaPages.beside(List.of("a"), "a", -10, null), "the other apps ended during the swipe: nothing beside");
    }

    /** Spec 6 and 8: the automatic turn slides even when the page it turns to is the only one left. */
    public static void testAnAutomaticTurnToTheOnlyPageLeftDrawsItBeside() {
        eq("b", MediaPages.beside(List.of("b"), "a", -10, "b"),
                "[a shown, b], a closes: b, the one page left, slides in beside a's page (not an empty slot)");
    }

    /** A page that ended between the start of an automatic turn and its frame has nothing to draw (no crash). */
    public static void testAnAutomaticTurnToAPageThatEndedDrawsNothingBeside() {
        eq(null, MediaPages.beside(List.of("a", "c"), "a", -10, "b"), "turning from a to b, b ends meanwhile: nothing beside");
    }

    /** Spec 8 and 9: the swipe settles one page along. */
    public static void testASwipeSettlesOnePageAlong() {
        List<String> three = List.of("a", "b", "c");
        eq("b", MediaPages.settled(three, three, "a", "a", 1), "[a, b, c] swiped from a to the next page: b");
        eq("c", MediaPages.settled(three, three, "a", "a", -1), "swiped from a to the previous page: c, round the end");
        eq("a", MediaPages.settled(three, three, "a", "a", 0), "swiped back: a");
        eq("c", MediaPages.settled(three, List.of("a", "c"), "a", "a", 1), "b, the page swiped to, ended meanwhile: c, the next");
        eq(null, MediaPages.settled(List.of("a", "b"), List.of(), "a", null, 1), "every app ended meanwhile: nothing");
    }

    /** Spec 5: music starting in another app during the swipe takes the player, as at rest. */
    public static void testMusicStartingDuringASwipeTakesThePlayer() {
        List<String> three = List.of("a", "b", "c");
        eq("c", MediaPages.settled(three, three, "a", "c", 1), "swiping from a to b, c starts playing meanwhile: c is shown");
    }

    /** Spec 6 and 9: the page shown ending during the swipe, the swipe turns from its place in the order. */
    public static void testTheShownAppEndingDuringASwipeTurnsFromItsPlace() {
        List<String> before = List.of("a", "b", "c"), now = List.of("a", "c");
        eq("c", MediaPages.settled(before, now, "b", "c", 1), "[a, b, c] swiping from b to the next, b ends meanwhile: c, not a");
        eq("a", MediaPages.settled(before, now, "b", "c", -1), "swiping from b to the previous, b ends meanwhile: a");
    }
}
