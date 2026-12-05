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
}
