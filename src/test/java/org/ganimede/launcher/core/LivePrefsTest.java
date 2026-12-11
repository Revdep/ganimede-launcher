package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Issue 222: what the app writes often (launch counts, weather, summary timing and held notifications) lives in a small
 * file of its own, so a launch or a weather update no longer rewrites the whole settings file.
 * Expected API: LivePrefs.isLive(String key), LivePrefs.split(Map all) = the entries that leave the settings file,
 * LivePrefs.split(Map all, Set alreadyLive) = those written into the small file (lot-perf4, defect 2).
 */
public class LivePrefsTest {
    /**
     * Rule 25: the test configuration of the issue, without personal data; the settings file as an install of today holds it.
     * BackupTest checks it against a restore's limits (issue 269).
     */
    static final Map<String, Object> SETTINGS = new HashMap<>(), LIVE = new HashMap<>();

    static {
        SETTINGS.put("fav", "com.a/.Main\ncom.b/.Main\ncom.c/.Main\ncom.d/.Main\nf:1733300000000");
        SETTINGS.put("folder:1733300000000", "{\"name\":\"work\",\"apps\":[\"com.e/.Main\",\"com.f/.Main\",\"com.g/.Main\"],\"widgets\":[12]}");
        SETTINGS.put("smart_sort", true);
        SETTINGS.put("suggest", true);
        SETTINGS.put("summary", true);
        SETTINGS.put("icon:com.a/.Main", "builtin:arcticons|email");
        SETTINGS.put("font", "monospace");
        SETTINGS.put("blur_home", 30);
        SETTINGS.put("rn:com.a/.Main", "Posta");
        // 30 launch counts: 28 apps, com.a, and com.b's work-profile copy (user 10)
        for (int i = 1; i <= 28; i++) LIVE.put("use:com.app" + i + "/.Main", i);
        LIVE.put("use:com.a/.Main", 7);
        LIVE.put("use:com.b/.Main#10", 2);
        LIVE.put("wx", "{\"t\":18}");
        LIVE.put("summary_last", 1733400000000L);
        LIVE.put("summary_count", 3);
        LIVE.put("summary_held", Set.of("k1|5", "k2|5", "k3|6", "k4|6", "k5|7"));
    }

    public static void testWhichKeysLiveInTheSmallFile() {
        for (String k : new String[]{"use:com.a/.Main", "use:com.b/.Main#10", "wx", "summary_last", "summary_count", "summary_held"})
            yes(LivePrefs.isLive(k), k + " is written by the app itself, often: it lives in the small file");
        for (String k : new String[]{"summary", "summary_skip_chats", "summary_silent", "summary_apps", "rn:com.a/.Main",
                "icon:com.a/.Main", "fav", "folder:1", "stack", "asked:x", "blur_home"})
            yes(!LivePrefs.isLive(k), k + " is the user's setting or this phone's layout: it stays in the settings file");
        yes(!LivePrefs.isLive(null), "no key: not live, no exception");
    }

    public static void testMigrationMovesOnlyLiveKeysAndKeepsTheirTypes() {
        Map<String, Object> all = new HashMap<>(SETTINGS);
        all.putAll(LIVE);
        Map<String, ?> moved = LivePrefs.split(all);
        eq(LIVE, moved, "the 30 counts, the weather, summary timing and held notifications move; fav, folder, icon, font, blur and names stay");
        yes(moved.get("summary_last") instanceof Long, "summary_last moves as a Long, as NotifService reads it (getLong), not an Integer");
        yes(moved.get("summary_held") instanceof Set, "the held notifications move as a set");
        eq(Map.of(), LivePrefs.split(SETTINGS), "a second start finds nothing left to move: nothing lost, nothing duplicated");
    }

    /**
     * Lot-perf4, defect 2 (Prefs.moveLive): a key the small file already holds is newer than the settings file's copy (a
     * launch counted after the small file was saved, the process dying before the settings file let go of its keys): the
     * move does not overwrite it; every other live entry is written, with its type.
     */
    public static void testAValueAlreadyInTheSmallFileWins() {
        Map<String, Object> all = new HashMap<>(SETTINGS);
        all.putAll(LIVE);
        Map<String, Object> written = new HashMap<>(LIVE);
        written.remove("use:com.a/.Main");
        written.remove("wx");
        eq(written, LivePrefs.split(all, Set.of("use:com.a/.Main", "wx")),
                "com.a's count and the weather already in the small file stay as they are there; the other 28 + 1 counts and the summary state are written");
        eq(Map.of(), LivePrefs.split(all, LIVE.keySet()), "a small file holding every live key: nothing written over it");
    }
}
