package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

import java.util.List;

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
