package org.ganimede.launcher.core;

import java.util.Arrays;
import java.util.Set;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

public class VoiceTest {
    public static void testOnlyAudioSharedByAnApp() {
        yes(Voice.playable("audio/ogg", "content://chat.files/v/1.ogg"), "a voice note");
        yes(Voice.playable("Audio/AAC; codecs=mp4a", "content://chat.files/2"), "any case, with parameters");
        yes(!Voice.playable("image/jpeg", "content://chat.files/p.jpg"), "a photo");
        yes(!Voice.playable("audio/", "content://chat.files/3"), "no audio kind");
        yes(!Voice.playable("audio/ogg", "file:///data/data/org.ganimede.launcher/shared_prefs/p.xml"), "a file path: never");
        yes(!Voice.playable("audio/ogg", "https://example.org/v.ogg"), "the web: never");
        yes(!Voice.playable("audio/ogg", "CONTENT://chat.files/4"), "Android reads only content:// in lower case");
        yes(!Voice.playable(null, "content://chat.files/5") && !Voice.playable("audio/ogg", null), "missing values");
    }

    public static void testListsEveryVoiceNoteInOrder() {
        String[] types = {"audio/ogg", null, "audio/mp4", "image/png", "audio/ogg"};
        String[] uris = {"content://a/1", null, "content://a/2", "content://a/3", "file:///4"};
        eq("[0, 2]", Arrays.toString(Voice.all(types, uris)), "every playable one, skipping text, a photo and a file path");
        // The chat's own order (oldest first), not the times: a note with an equal or missing (0) time keeps its place.
        eq("[0, 1]", Arrays.toString(Voice.all(new String[]{"audio/ogg", "audio/ogg"},
                new String[]{"content://a/1", "content://a/2"})), "two notes: both, the first one first");
        eq("[]", Arrays.toString(Voice.all(new String[]{null}, new String[]{null})), "text only");
        eq("[]", Arrays.toString(Voice.all(new String[0], new String[0])), "no messages");
    }

    public static void testKeptCopiesAreNamedByHashesPerNotificationAndNote() {
        String a = Voice.keptName("0|org.telegram|1|null|10123", "content://chat.files/v/1.ogg");
        eq(a, Voice.keptName("0|org.telegram|1|null|10123", "content://chat.files/v/1.ogg"), "the same note: the same file");
        yes(!a.equals(Voice.keptName("0|org.telegram|2|null|10123", "content://chat.files/v/1.ogg")), "another notification: another file");
        yes(!a.equals(Voice.keptName("0|org.telegram|1|null|10123", "content://chat.files/v/2.ogg")), "another note: another file");
        yes(a.matches("[0-9a-f]{32}-[0-9a-f]{32}"), "only hex reaches the disk, no key nor address: " + a);
    }

    public static void testSweepSignatureChangesWithTheNotesOfAKeptKey() {
        String[] keys = {"k1", "k2"};
        String both = Voice.signature(keys, new String[][]{{"content://a/1", "content://a/2"}, {}});
        eq(both, Voice.signature(keys, new String[][]{{"content://a/1", "content://a/2"}, {}}), "nothing changed: the same");
        yes(!both.equals(Voice.signature(keys, new String[][]{{}, {}})), "the chat turned secret (same key, no notes): another");
        yes(!both.equals(Voice.signature(keys, new String[][]{{"content://a/1", "content://a/3"}, {}})), "another note: another");
        yes(!both.equals(Voice.signature(new String[]{"k1"}, new String[][]{{"content://a/1", "content://a/2"}})), "a notification less: another");
    }

    public static void testDropsTheCopiesOfGoneNotesAndStaleHalves() {
        String[] names = {"a", "b", "c.part", "d.part"};
        long now = 1_000_000;
        long[] modified = {now - 500_000, now - 500_000, now - Voice.COPY_MS + 1, now - Voice.COPY_MS - 1};
        // b is no longer in any notification; c is being written now; d was left by a copy cut off or a crash.
        eq("[b, d.part]", Voice.drop(names, modified, Set.of("a", "c", "d"), now, now).toString(), "gone, and a half older than a copy may take");
        eq("[a, b, d.part]", Voice.drop(names, modified, Set.of(), now, now).toString(), "no notification left: all but the half being written");
        eq("[a, b, c.part, d.part]", Voice.drop(names, modified, null, now, now).toString(), "no access: everything, a young half too");
    }

    public static void testSweepSparesOnlyACopyStartedSinceItsSnapshot() {
        long snap = 1_000_700;
        String[] names = {"old", "fresh"};
        long[] started = {snap - 10, snap}; // fresh's note was queued after the notifications were read: not in the snapshot
        eq("[old]", Voice.drop(names, started, Set.of(), snap, snap + 20).toString(), "only the copy started before the snapshot goes");
        eq("[old, fresh]", Voice.drop(names, started, null, snap, snap + 20).toString(), "no access: still everything");
    }

    public static void testAHungOpenIsGivenUpJustPastTheCutAndStrandsOnlyItsOwnApp() {
        yes(Voice.GIVE_UP_MS > Voice.COPY_MS && Voice.GIVE_UP_MS < 2 * Voice.COPY_MS, "the queue gives up at about 11 s, not at the open's own 20 s");
        yes(Voice.mayCopy(Set.of(), "chat"), "nothing stranded: copy");
        yes(!Voice.mayCopy(Set.of("chat"), "chat"), "the app whose open is still hung gets no other copy");
        yes(Voice.mayCopy(Set.of("chat"), "other"), "another app's notes are kept meanwhile");
        yes(!Voice.mayCopy(Set.of("chat", "other"), "third"), "no more than two apps strand a thread at once");
    }

    public static void testSweepDropsASlowCopyStartedBeforeItsSnapshotEvenInTheSameSecond() {
        long snap = 1_000_700; // started 200 ms before the read, the copy ends seconds later: its note was in the snapshot, and gone
        eq("[slow]", Voice.drop(new String[]{"slow"}, new long[]{1_000_500}, Set.of(), snap, snap + 5_000).toString(),
                "no later sweep comes for it: this one deletes it");
        eq("[earlier]", Voice.drop(new String[]{"earlier"}, new long[]{0}, Set.of(), snap, snap).toString(), "copied before this process: goes");
    }

    public static void testKeepsANoteOnlyIfAWholeOneStillFits() {
        yes(Voice.room(0), "empty");
        yes(Voice.room(Voice.KEPT_BYTES - Voice.NOTE_BYTES), "a largest note fills it exactly");
        yes(!Voice.room(Voice.KEPT_BYTES - Voice.NOTE_BYTES + 1), "one byte more: no copy, nothing written past the cap");
    }

    public static void testPlayerClock() {
        eq("0:00", Voice.clock(0), "start");
        eq("0:07", Voice.clock(7_999), "whole seconds, rounded down");
        eq("1:05", Voice.clock(65_000), "a minute and more");
        eq("72:00", Voice.clock(72 * 60_000), "long notes stay in minutes");
        eq("0:00", Voice.clock(-5), "an unknown length");
    }
}
