package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

public class InboxTest {
    /** A notification: group (app, or app + work profile), post time. */
    private record N(String id, String group, long time) {}

    private static List<String> ids(List<N> l) {
        return l.stream().map(N::id).toList();
    }

    public static void testOnlyClearableNonOngoingNonSummaryAreShown() {
        eq(true, Inbox.shown(true, false, false), "a plain notification");
        eq(false, Inbox.shown(false, false, false), "not clearable");
        eq(false, Inbox.shown(true, true, false), "ongoing");
        eq(false, Inbox.shown(true, false, true), "group summary");
    }

    public static void testTheHomeHearsOfANoteItsFileArrivedFor() {
        String waiting = Inbox.seen("k", "Chat", "Voice message", new String[0]);
        eq(waiting, Inbox.seen("k", "Chat", "Voice message", new String[0]), "a download's progress re-post: nothing to tell");
        eq(false, waiting.equals(Inbox.seen("k", "Chat", "Voice message", new String[]{"content://t/1"})),
                "the same texts re-posted with the note's audio: the home hears it");
        eq(false, Inbox.seen("k", "Chat", "Voice message", new String[]{"content://t/1"})
                .equals(Inbox.seen("k", "Chat", "Voice message", new String[]{"content://t/2"})), "another note: the home hears it");
        eq(false, waiting.equals(Inbox.seen("k", "Chat", "Hi", new String[0])), "a new text: the home hears it");
    }

    public static void testInterleavedAppsKeepOneRunPerApp() {
        List<N> in = List.of(new N("a1", "A", 1), new N("b1", "B", 2), new N("a2", "A", 3));
        eq(List.of("a2", "a1", "b1"), ids(Inbox.order(in, N::group, N::time)), "A, B, A -> A, A, B");
    }

    public static void testNewestFirstAndAppsByTheirNewest() {
        List<N> in = List.of(new N("b1", "B", 10), new N("a1", "A", 5), new N("b2", "B", 20), new N("c1", "C", 30), new N("a2", "A", 25));
        eq(List.of("c1", "a2", "a1", "b2", "b1"), ids(Inbox.order(in, N::group, N::time)), "C(30), A(25), B(20)");
    }

    public static void testWorkProfileIsAnotherGroup() {
        List<N> in = List.of(new N("p1", "app", 1), new N("w1", "app@work", 2), new N("p2", "app", 3));
        eq(List.of("p2", "p1", "w1"), ids(Inbox.order(in, N::group, N::time)), "same app, two groups");
    }

    public static void testEmpty() {
        eq(List.of(), Inbox.order(List.<N>of(), N::group, N::time), "nothing");
    }

    /** Issue 254: a folder's notifications A@10, C@30, B@20, A@40; its groups A, B, a shortcut (no app: null), A again. */
    private static final List<N> FOLDER_IN = List.of(new N("a10", "A", 10), new N("c30", "C", 30), new N("b20", "B", 20), new N("a40", "A", 40));
    private static final List<String> FOLDER = Arrays.asList("A", "B", null, "A");

    public static void testFolderPanelKeepsOnlyItsAppsNewestFirst() {
        eq(List.of("a40", "a10", "b20"), ids(Inbox.within(Inbox.order(FOLDER_IN, N::group, N::time), N::group, FOLDER)),
                "only the folder's apps, each once, newest first: A(40, 10), then B(20); C is not in the folder");
    }

    public static void testFolderPanelCountMatchesBadgeSum() {
        eq(3, Inbox.within(FOLDER_IN, N::group, FOLDER).size(), "the panel's number: A's two and B's one");
        eq(3, Badge.sum(FOLDER, g -> (int) FOLDER_IN.stream().filter(n -> n.group().equals(g)).count()),
                "the folder's badge on the same groups says the same");
    }

    public static void testClearAllInAnAppPanelTakesOnlyThatApp() {
        eq(List.of("a10", "a40"), ids(Inbox.within(FOLDER_IN, N::group, List.of("A"))),
                "an app's panel lists, so Clear all dismisses, only A's; B and C stay");
    }

    public static void testThePanelOfAllKeepsEveryApp() {
        eq(List.of("a10", "c30", "b20", "a40"), ids(Inbox.within(FOLDER_IN, N::group, null)),
                "no groups given (the Home menu's panel): every notification");
    }

    /** An active notification as Android lists it: key, app group (app, or app + work profile), group key, summary, clearable. */
    private static Inbox.Active n(String key, String app, String groupKey, boolean summary, boolean clearable) {
        return new Inbox.Active(key, app, groupKey, summary, clearable);
    }

    private static Set<String> cleared(List<Inbox.Active> active, String... shown) {
        return Set.copyOf(Inbox.toClear(active, List.of(shown)));
    }

    public static void testClearingEveryChildOfAGroupTakesItsSummary() {
        List<Inbox.Active> active = List.of(n("s", "A", "g", true, true), n("c1", "A", "g", false, true), n("c2", "A", "g", false, true));
        eq(Set.of("c1", "c2", "s"), cleared(active, "c1", "c2"),
                "Clear all in A's panel takes both messages and the summary the app posted for them (WhatsApp, Gmail)");
    }

    public static void testASummaryStaysWhileAChildIsNotShown() {
        List<Inbox.Active> active = List.of(n("s", "A", "g", true, true), n("c1", "A", "g", false, true), n("late", "A", "g", false, true));
        eq(Set.of("c1"), cleared(active, "c1"), "a message the panel did not show (arrived after it opened) keeps its summary");
    }

    public static void testANonClearableSummaryIsNeverCancelled() {
        List<Inbox.Active> active = List.of(n("s", "A", "g", true, false), n("c1", "A", "g", false, true));
        eq(Set.of("c1"), cleared(active, "c1"), "a summary the app made not clearable stays, even with no message left");
    }

    public static void testOtherAppsAndTheWorkProfileKeepTheirSummaries() {
        List<Inbox.Active> active = List.of(n("sA", "A", "g", true, true), n("cA", "A", "g", false, true),
                n("sWork", "A@work", "g", true, true), n("sB", "B", "g", true, true));
        eq(Set.of("cA", "sA"), cleared(active, "cA"),
                "only A's summary goes: the same group name in A's work profile or in app B is another group");
    }

    public static void testASummaryOfAGroupThePanelDidNotTouchStays() {
        List<Inbox.Active> active = List.of(n("sG", "A", "g", true, true), n("cG", "A", "g", false, true), n("sH", "A", "h", true, true));
        eq(Set.of("cG", "sG"), cleared(active, "cG"), "A's other group h had nothing shown: its summary is not this Clear all's");
    }

    private static List<CharSequence[]> msgs(CharSequence[]... m) {
        return List.of(m);
    }

    private static String joined(List<CharSequence> parts) {
        return String.join("", parts);
    }

    public static void testPiecesAreTheCallersOwnObjects() {
        CharSequence who = new StringBuilder("Ann"), what = new StringBuilder("hi"), big = new StringBuilder("big");
        eq(true, Inbox.fullText(msgs(m(who, what)), null, null, null, null).get(0) == who, "sender piece is the original, formatting intact");
        eq(true, Inbox.fullText(null, null, big, null, null).get(0) == big, "expanded text is returned as is");
    }

    private static CharSequence[] m(CharSequence who, CharSequence what) {
        return new CharSequence[] {who, what};
    }

    public static void testChatMessagesKeepSendersAndSkipEmptyOnes() {
        eq("Ann: hi\nbye", joined(Inbox.fullText(msgs(m("Ann", "hi"), m("Bob", null), m(null, "bye")), null, null, null, null)),
                "a null text is skipped, a null sender has no \": \"");
    }

    public static void testFullTextFallsThroughInOrder() {
        eq("l1\nl2", joined(Inbox.fullText(msgs(m("x", null)), new CharSequence[] {"l1", "l2"}, "big", "t", "s")), "no usable message -> lines");
        eq("big", joined(Inbox.fullText(null, new CharSequence[0], "big", "t", "s")), "bigText before text");
        eq("t", joined(Inbox.fullText(null, null, null, "t", "s")), "text before subText");
        eq("s", joined(Inbox.fullText(null, null, null, null, "s")), "subText last");
        eq(List.of(), Inbox.fullText(null, null, null, null, null), "nothing at all");
    }

    public static void testAgoSwitchesUnitAtTheHourAndTheDay() {
        eq(Inbox.Unit.NOW, Inbox.ago(0).unit(), "under a minute");
        eq(1L, Inbox.ago(1).n(), "1 min");
        eq(Inbox.Unit.MIN, Inbox.ago(59).unit(), "59 min stays minutes");
        eq(Inbox.Unit.HOUR, Inbox.ago(60).unit(), "60 min is an hour");
        eq(1L, Inbox.ago(119).n(), "119 min is 1 h");
        eq(Inbox.Unit.HOUR, Inbox.ago(24 * 60 - 1).unit(), "just under a day");
        eq(Inbox.Unit.DATE, Inbox.ago(24 * 60).unit(), "a day is a date");
    }
}
