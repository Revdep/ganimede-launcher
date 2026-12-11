package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.near;
import static org.ganimede.launcher.Expect.yes;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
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

    /** The word the panel writes before the user's own lines, as T gives it in Italian. */
    private static final String YOU = "Tu";

    /** A chat's pieces joined, with no name for the user (android.messagingUser) but the null sender. */
    private static String chat(boolean group, List<CharSequence[]> messages) {
        return joined(Inbox.fullText(messages, null, group, YOU, null, null, null, null));
    }

    private static CharSequence[] m(CharSequence who, CharSequence what) {
        return new CharSequence[] {who, what};
    }

    /**
     * Issue 268, the user's Home (rule 25, invented names): a chat of two with Giulia, three messages of hers. The card's title
     * is already «Giulia» (android.title): its lines are only the texts, today each starts again with «Giulia: ».
     */
    public static void testOneToOneChatLinesCarryNoSender() {
        eq("Ci vediamo stasera?\nPorto io il vino\nTu pensa al dolce",
                chat(false, msgs(m("Giulia", "Ci vediamo stasera?"), m("Giulia", "Porto io il vino"), m("Giulia", "Tu pensa al dolce"))),
                "a chat of two (android.isGroupConversation false): the other person's lines are the bare texts, no «Giulia: »");
    }

    /** Issue 268, the user's Home: the group «Gita in montagna», Luca then Sara. Each line keeps its sender, as its own piece, no ": ". */
    public static void testGroupChatLinesKeepEachSender() {
        CharSequence luca = new StringBuilder("Luca"), sara = new StringBuilder("Sara");
        List<CharSequence> parts = Inbox.fullText(msgs(m(luca, "Partiamo alle 8 da piazza Duomo?"), m(sara, "Io porto il caffè")),
                null, true, YOU, null, null, null, null);
        eq("Luca Partiamo alle 8 da piazza Duomo?\nSara Io porto il caffè", joined(parts),
                "a group: each line is its sender, a space, its text");
        eq(true, parts.get(0) == luca, "the sender is a piece of its own, the caller's object, so the panel can draw it semibold");
        eq(false, parts.stream().anyMatch(p -> p.toString().contains(":")), "no \": \" between sender and text");
    }

    /** Issue 268 point 6: the user's own lines (null sender, or the sender named as android.messagingUser) start with «Tu». */
    public static void testTheUsersOwnLinesStartWithYou() {
        List<CharSequence[]> talk = msgs(m("Giulia", "A che ora?"), m(null, "Alle 8"), m("Io", "Porto il dolce"));
        eq("A che ora?\nTu Alle 8\nTu Porto il dolce", joined(Inbox.fullText(talk, new Inbox.User(new StringBuilder("Io"), null), false, YOU, null, null, null, null)),
                "a chat of two: the user's lines, by null sender or by the messaging user's name, start with «Tu»");
        eq("Giulia A che ora?\nTu Alle 8\nTu Porto il dolce", joined(Inbox.fullText(talk, new Inbox.User(new StringBuilder("Io"), null), true, YOU, null, null, null, null)),
                "a group: the user's lines are «Tu», not the user's own name");
    }

    /** Issue 268 point 10: Giulia, Giulia, the user, Giulia in a chat of two: three runs of bubbles, no name over any. */
    public static void testConsecutiveMessagesOfOneSenderShareARun() {
        List<Inbox.Line> two = Inbox.chat(msgs(m("Giulia", "a"), m("Giulia", "b"), m(null, "c"), m("Giulia", "d")), null, false, YOU);
        eq(List.of(true, false, true, true), two.stream().map(Inbox.Line::first).toList(), "a run starts at each change of sender: 2, 1, 1");
        eq(Arrays.asList(null, null, null, null), two.stream().map(Inbox.Line::label).toList(), "a chat of two: no name over any bubble");

        List<Inbox.Line> group = Inbox.chat(msgs(m("Luca", "a"), m("Luca", "b"), m("Sara", "c"), m("Luca", "d")), null, true, YOU);
        eq(List.of(true, false, true, true), group.stream().map(Inbox.Line::first).toList(), "Luca, Luca, Sara, Luca: runs of 2, 1, 1");
        eq(Arrays.asList("Luca", null, "Sara", "Luca"), group.stream().map(l -> l.label() == null ? null : l.label().toString()).toList(),
                "a group: the sender's name over the first bubble of each of its runs only");
    }

    /** Issue 268 point 10: the pop-up draws the user's own messages on the right, with no name over them, in a group too. */
    public static void testTheUsersOwnMessagesSitOnTheRight() {
        List<Inbox.Line> group = Inbox.chat(msgs(m("Luca", "a"), m(null, "b"), m("Io", "c"), m("Sara", "d")), new Inbox.User("Io", null), true, YOU);
        eq(List.of(false, true, true, false), group.stream().map(Inbox.Line::own).toList(),
                "own: a null sender or the messaging user's name; the others are on the left");
        eq(List.of(true, true, false, true), group.stream().map(Inbox.Line::first).toList(), "the user's two messages are one run");
        eq(Arrays.asList("Luca", null, null, "Sara"), group.stream().map(l -> l.label() == null ? null : l.label().toString()).toList(),
                "no name over the user's own bubbles");
        eq(List.of("a", "b", "c", "d"), group.stream().map(l -> l.text().toString()).toList(), "each bubble holds its message's text");
    }

    public static void testPiecesAreTheCallersOwnObjects() {
        CharSequence who = new StringBuilder("Ann"), what = new StringBuilder("hi"), big = new StringBuilder("big");
        eq(true, Inbox.fullText(msgs(m(who, what)), null, true, YOU, null, null, null, null).get(0) == who, "sender piece is the original, formatting intact");
        eq(true, Inbox.fullText(null, null, true, YOU, null, big, null, null).get(0) == big, "expanded text is returned as is");
    }

    public static void testChatMessagesKeepSendersAndSkipEmptyOnes() {
        eq("Ann hi\nTu bye", chat(true, msgs(m("Ann", "hi"), m("Bob", null), m(null, "bye"))),
                "a group: a null text is skipped, a sender comes before its text with no \": \", a null sender is the user");
    }

    public static void testFullTextFallsThroughInOrder() {
        eq("l1\nl2", joined(Inbox.fullText(msgs(m("x", null)), null, false, YOU, new CharSequence[] {"l1", "l2"}, "big", "t", "s")), "no usable message -> lines");
        eq("big", joined(Inbox.fullText(null, null, false, YOU, new CharSequence[0], "big", "t", "s")), "bigText before text");
        eq("t", joined(Inbox.fullText(null, null, false, YOU, null, null, "t", "s")), "text before subText");
        eq("s", joined(Inbox.fullText(null, null, false, YOU, null, null, null, "s")), "subText last");
        eq(List.of(), Inbox.fullText(null, null, false, YOU, null, null, null, null), "nothing at all");
    }

    /** Issue 268 point 5: the time beside a card, in the pop-up and under a favourite reads «12 min», «3 h»: no «fa», no "ago". */
    public static void testAgoIsTheBareAmount() {
        eq("12 min", String.format(Locale.ROOT, Inbox.ago(12).format(), Inbox.ago(12).n()), "12 minutes");
        eq("3 h", String.format(Locale.ROOT, Inbox.ago(3 * 60 + 20).format(), Inbox.ago(3 * 60 + 20).n()), "3 hours 20 minutes");
    }

    /**
     * Issue 268 point 11: the whole pop-up is at most 70 % of the screen; only its messages give way (they scroll). Screen
     * 2400 px: at most 1680.
     */
    public static void testThePopUpsMessagesGiveWayAtSeventyPercentOfTheScreen() {
        eq(600, Inbox.popupList(1000, 600, 2400), "a short chat (1000 of 1680) keeps all its 600");
        eq(960, Inbox.popupList(2400, 1680, 2400), "37 messages: the pop-up would be 2400, the list loses the 720 over 1680");
        eq(1080, Inbox.popupList(1680, 1080, 2400), "exactly 70 %: nothing cut");
        eq(0, Inbox.popupList(1800, 100, 2400), "head and button alone past 70 %: the list is 0, never negative");
        eq(600, Inbox.popupList(1000, 600, 0), "screen not measured yet (0): nothing cut");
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

    /** A message with the sender's Person key (android.messages' sender_person), as the third piece. */
    private static CharSequence[] m(CharSequence who, CharSequence what, String key) {
        return new CharSequence[] {who, what, key};
    }

    private static List<String> texts(List<Inbox.Line> lines) {
        return lines.stream().map(l -> l.text().toString()).toList();
    }

    /**
     * Issue 268 R3: an app that does not set android.isGroupConversation still has a group when two other people write in it;
     * one other person and the user (by null sender or by name, as text of any kind) stay a chat of two.
     */
    public static void testTwoOtherSendersMakeAGroupWithoutTheFlag() {
        List<CharSequence[]> trip = msgs(m("Luca", "Partiamo alle 8?"), m("Sara", "Io porto il caffè"));
        eq("Luca Partiamo alle 8?\nSara Io porto il caffè", joined(Inbox.fullText(trip, null, false, YOU, null, null, null, null)),
                "Luca and Sara with no group flag: each line keeps its sender");
        eq(Arrays.asList("Luca", "Sara"), Inbox.chat(trip, null, false, YOU).stream().map(l -> l.label() == null ? null : l.label().toString()).toList(),
                "Luca and Sara with no group flag: the pop-up names each over their bubble");
        List<CharSequence[]> two = msgs(m("Giulia", "a"), m(new StringBuilder("Giulia"), "b"), m(null, "c"), m("Marco", "d"));
        eq("a\nb\nTu c\nTu d", joined(Inbox.fullText(two, new Inbox.User("Marco", null), false, YOU, null, null, null, null)),
                "Giulia (as two kinds of text) and the user (null sender, or named as the messaging user): one other person, a chat of two");
    }

    /**
     * Issue 268 P7: the user's own messages are known by the Person key when both the message and android.messagingUser carry
     * one, by name only when they do not: a contact who shares the user's name is not the user, a renamed user still is.
     */
    public static void testOwnMessagesAreKnownByTheUsersKeyBeforeTheirName() {
        Inbox.User me = new Inbox.User("Marco", "k-me");
        List<CharSequence[]> talk = msgs(m("Marco", "a", "k-other"), m("Io", "b", "k-me"), m("Marco", "c"), m(null, "d"));
        eq(List.of(false, true, true, true), Inbox.chat(talk, me, false, YOU).stream().map(Inbox.Line::own).toList(),
                "another key named Marco: not own; the user's key named Io: own; no key: by name; no sender: own");
        eq("a\nTu b\nTu c\nTu d", joined(Inbox.fullText(talk, me, false, YOU, null, null, null, null)),
                "the panel writes «Tu» before the same three");
    }

    /** Issue 268 P5: a chat of 60 messages shows its last 50, in the panel and in the opened message. */
    public static void testAtMostTheLastFiftyMessagesAreShown() {
        CharSequence[][] sixty = new CharSequence[60][];
        for (int i = 0; i < 60; i++) sixty[i] = m("Giulia", String.valueOf(i + 1));
        List<CharSequence[]> talk = List.of(sixty);
        List<Inbox.Line> lines = Inbox.chat(talk, null, false, YOU);
        eq(50, lines.size(), "the opened message: 50 bubbles");
        eq("11", lines.get(0).text().toString(), "the first bubble is the 11th message: the 10 oldest are left out");
        eq("60", lines.get(49).text().toString(), "the last bubble is the newest");
        String panel = joined(Inbox.fullText(talk, null, false, YOU, null, null, null, null));
        eq(50, panel.split("\n").length, "the panel: 50 lines");
        yes(panel.startsWith("11\n") && panel.endsWith("\n60"), "the panel's lines are the 11th to the 60th: " + panel.substring(0, 6));
    }

    /**
     * Issue 268 R5: the opened message draws chat bubbles only when a message has words; a chat whose texts are all missing
     * shows its plain text, as the panel does, never an empty pop-up.
     */
    public static void testTheOpenedMessageShowsBubblesOnlyWhenAMessageHasText() {
        eq(false, Inbox.bubbles(msgs(m("Giulia", null), m(null, null))), "every text missing: plain text, not an empty list of bubbles");
        eq(false, Inbox.bubbles(List.of()), "no messages: plain text");
        eq(true, Inbox.bubbles(msgs(m("Giulia", null), m("Giulia", "Ci sei?"))), "one message with words: bubbles");
    }

    private static String hex(int argb) {
        return String.format(Locale.ROOT, "%08X", argb);
    }

    private static boolean refused(Inbox.Ago ago) {
        try {
            ago.format();
            return false;
        } catch (IllegalStateException expected) {
            return true;
        }
    }

    /** Issue 268 R8: now and a date have no «%d» text; asking one is a caller's mistake, said at once, not a null to format. */
    public static void testAgoHasNoAmountTextForNowOrADate() {
        yes(refused(Inbox.ago(0)), "under a minute («ora»): format() throws IllegalStateException");
        yes(refused(Inbox.ago(24 * 60)), "a day or more (a date): format() throws IllegalStateException");
    }

    /**
     * Issue 268 R1 (rule 27: NotificationPopupFlow.theNotificationsPageSetsThePanelsLook's check): every label of the panel
     * and of the opened message is its size times Settings › Notifiche's text size in %.
     */
    public static void testThePanelsTextFollowsTheChosenSize() {
        near(21f, Inbox.textSp(20, 105), "the title, 20 sp at 105 %");
        near(15f, Inbox.textSp(15, 100), "a card's title at the default 100 %");
        near(30f, Inbox.textSp(20, 150), "the title at the largest step, 150 %");
    }

    /** Issue 268 P9: at the smallest step (60 %) the 12-15 sp labels would be 7-9 sp: none goes under 10 sp. */
    public static void testSmallLabelsNeverGoUnderTenSp() {
        near(10f, Inbox.textSp(12, 60), "the time, 12 sp at 60 % (7.2): 10 sp");
        near(10f, Inbox.textSp(15, 60), "a card's title, 15 sp at 60 % (9): 10 sp");
        near(10.5f, Inbox.textSp(15, 70), "15 sp at 70 % is 10.5: above the floor, as computed");
        near(12f, Inbox.textSp(20, 60), "the title, 20 sp at 60 %: 12 sp");
    }

    /**
     * Issue 268 R1 (rule 27): the panel's ground is Settings › Notifiche's colour at its opacity, Automatic being black on a
     * dark system and white on a light one. 40 % = round(102) = 0x66, 94 % = 0xF0, 96 % = 0xF5.
     */
    public static void testThePanelsGroundIsTheChosenColourAtTheChosenOpacity() {
        eq(hex(0x66FFFFFF), hex(Inbox.ground(0xFFFFFFFF, 40, false, true)), "white at 40 %");
        eq(hex(0xF0000000), hex(Inbox.ground(FolderLook.DEFAULT_BACKGROUND, 94, false, true)), "Automatic on a dark system at 94 %: black");
        eq(hex(0xF5FFFFFF), hex(Inbox.ground(FolderLook.DEFAULT_BACKGROUND, 96, false, false)), "Automatic on a light system at 96 %: white");
        eq(hex(0x008AB4F8), hex(Inbox.ground(0xFF8AB4F8, 0, false, true)), "a theme colour at 0 %: fully clear");
    }

    /** Issue 268 P3 (the user, 11/12): the opened message takes the panel's colour but is always opaque, whatever its opacity. */
    public static void testTheOpenedMessageIsOpaqueInThePanelsColour() {
        eq(hex(0xFFFFFFFF), hex(Inbox.ground(0xFFFFFFFF, 40, true, true)), "white chosen, panel at 40 %: the pop-up is opaque white");
        eq(hex(0xFF000000), hex(Inbox.ground(FolderLook.DEFAULT_BACKGROUND, 10, true, true)), "Automatic on a dark system: opaque black");
        eq(hex(0xFFFFFFFF), hex(Inbox.ground(FolderLook.DEFAULT_BACKGROUND, 10, true, false)), "Automatic on a light system: opaque white");
        eq(hex(0xFF8AB4F8), hex(Inbox.ground(0xFF8AB4F8, 0, true, true)), "a theme colour, panel at 0 %: the pop-up is that colour, opaque");
    }

    /**
     * Issue 268 P2: the text colours come from the ground as it is seen, drawn over the black dim, not from its colour at
     * full opacity: white at 10 % over black is nearly black (26, 26, 26), so its text is white.
     */
    public static void testTheTextColourFollowsTheGroundAsSeenOverTheDim() {
        eq(hex(Colors.WHITE), hex(Inbox.palette(0x1AFFFFFF).text), "white at 10 %: seen as near black, light text");
        eq(hex(Colors.WHITE), hex(Inbox.palette(0x00FFFFFF).text), "white at 0 %: only the dim is seen, light text");
        eq(hex(Colors.INK), hex(Inbox.palette(0xF5FFFFFF).text), "white at 96 %: seen as near white, dark text");
        eq(hex(Colors.WHITE), hex(Inbox.palette(0xF0000000).text), "black at 94 %: light text");
        eq(hex(Colors.INK), hex(Inbox.palette(0xFFFFFFFF).text), "the opaque white pop-up: dark text");
    }
}
