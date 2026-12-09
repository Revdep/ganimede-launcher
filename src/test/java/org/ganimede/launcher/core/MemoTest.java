package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

/**
 * Issue 220: the stored weather is parsed once until its key changes (DateWeatherLine), and the clock's weekly box is
 * measured once per key (ClockView.box: today a single entry, so two sizes in turn measure 336 drawings each time).
 */
public class MemoTest {
    private static int computed;

    private static StringBuilder parse(String raw) {
        computed++;
        return raw.isEmpty() ? null : new StringBuilder(raw); // as WeatherStore.current: nothing stored reads as null
    }

    public static void testParsedOnceUntilKeyChanges() {
        Memo<String, StringBuilder> weather = new Memo<>();
        StringBuilder first = weather.get("{\"t\":12}", MemoTest::parse);
        yes(first == weather.get("{\"t\":12}", MemoTest::parse), "the same stored text: the same parsed object, not parsed again");
        StringBuilder next = weather.get("{\"t\":13}", MemoTest::parse);
        yes(next != first && "{\"t\":13}".contentEquals(next), "a new reading: parsed anew");
        eq(null, weather.get("", MemoTest::parse), "no weather stored: null, no exception");
        weather.clear(); // prefWatch saw the weather key
        yes(first != weather.get("{\"t\":12}", MemoTest::parse), "after clear the text is parsed again");
    }

    public static void testBoxMapKeepsEveryKey() {
        Memo<String, int[]> boxes = new Memo<>();
        computed = 0;
        for (String key : new String[]{"basic|24|sans|it|1.0|1080", "basic|24|sans|it|1.2|1080",
                "basic|24|sans|it|1.0|1080", "basic|24|sans|it|1.2|1080"})
            boxes.get(key, k -> { computed++; return new int[]{k.length(), 70}; });
        eq(2, computed, "two clock sizes in turn (Customize's preview and the Home): each measured once");
        computed = 0;
        Memo<String, int[]> one = new Memo<>();
        one.get("vertical|12|serif|en|1.0|720", k -> { computed++; return new int[]{1, 2}; });
        one.get("vertical|12|serif|en|1.0|720", k -> { computed++; return new int[]{1, 2}; });
        eq(1, computed, "the same key twice: measured once");
    }

    /**
     * Issue 222: Layout.folder reads each folder through the cache, valid while the stored text is the same: saving,
     * deleting, a restore or clear() cannot leave an old folder behind, and there is no invalidate to forget.
     */
    public static void testParsedOnceWhileTheStoredTextIsTheSame() {
        Memo<String, StringBuilder> folders = new Memo<>();
        computed = 0;
        StringBuilder first = folders.get("folder:1", "{\"name\":\"work\"}", MemoTest::parse);
        yes(first == folders.get("folder:1", "{\"name\":\"work\"}", MemoTest::parse), "the same folder text: the same object");
        eq(1, computed, "parsed once in two reads");
        StringBuilder saved = folders.get("folder:1", "{\"name\":\"job\"}", MemoTest::parse);
        eq(2, computed, "the folder was saved with a new name: parsed again");
        yes("{\"name\":\"job\"}".contentEquals(saved), "and the new text is what is read");
    }

    public static void testFoldersDoNotEvictEachOther() {
        Memo<String, StringBuilder> folders = new Memo<>();
        computed = 0;
        for (String id : new String[]{"folder:1", "folder:2", "folder:1", "folder:2"})
            folders.get(id, "{\"name\":\"" + id + "\"}", MemoTest::parse);
        eq(2, computed, "two folders read in turn (a refreshAll row each): each parsed once");
    }

    public static void testADeletedFolderReadsAsNullAndIsForgotten() {
        Memo<String, StringBuilder> folders = new Memo<>();
        computed = 0;
        folders.get("folder:1", "{\"name\":\"work\"}", MemoTest::parse);
        eq(null, folders.get("folder:1", null, MemoTest::parse), "no stored text (folder deleted): null, no exception");
        folders.get("folder:1", "{\"name\":\"work\"}", MemoTest::parse);
        eq(2, computed, "the deleted folder's entry was dropped: a folder saved again with the same text is parsed anew");
    }

    /**
     * Issue 252 D8: the player's cover is read (its pixels, for the ring's colour and the veil) once per cover, not at each
     * drawing of the row: a one-slot memo, worked out again only when the cover is another; the one before is not kept.
     */
    public static void testTheLastCoverIsReadOncePerCover() {
        Memo.Last<Object, StringBuilder> covers = new Memo.Last<>();
        Object one = new Object(), two = new Object();
        computed = 0;
        StringBuilder first = covers.get(one, c -> parse("one"));
        yes(first == covers.get(one, c -> parse("one")), "the same cover drawn again: the pixels read before");
        eq(1, computed, "read once for the same cover");
        covers.get(two, c -> parse("two"));
        eq(2, computed, "another cover: read");
        covers.get(one, c -> parse("one"));
        eq(3, computed, "one slot: the cover before the last is read again, not held");
    }
}
