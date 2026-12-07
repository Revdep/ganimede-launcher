package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.List;
import java.util.Map;

/** Issue 220: a return to Home redoes only what changed (MainActivity.onResume and showHome). */
public class HomeRefreshTest {
    /** UI_MODE_TYPE_NORMAL (0x01) with UI_MODE_NIGHT_YES (0x20) or UI_MODE_NIGHT_NO (0x10), as Configuration.uiMode holds them. */
    private static final int DARK = 0x21, LIGHT = 0x11;
    /** PlaybackState.STATE_PLAYING. */
    private static final int PLAYING = 3;
    /** ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED and SCREEN_ORIENTATION_PORTRAIT: the two values "rotate" sets. */
    private static final int UNSPECIFIED = -1, PORTRAIT = 1;

    /**
     * Rule 25, the test Home (no personal data): four app favourites, the "work" folder with three apps, a pinned shortcut,
     * a song playing, weather and battery shown, smart sort and suggestions on, the Home dimmed and blurred.
     */
    private static final Map<String, Object> TEST_HOME = Map.ofEntries(
            Map.entry("fav", "com.a/com.a.Main\ncom.b/com.b.Main\ncom.c/com.c.Main\ncom.d/com.d.Main\nf:work\ns:com.e|nota|Nota"),
            Map.entry("folder:work", "{\"name\":\"work\",\"apps\":[\"com.f/com.f.Main\",\"com.g/com.g.Main\",\"com.h/com.h.Main\"]}"),
            Map.entry("media_player", true), Map.entry("show_weather", true), Map.entry("show_battery", true),
            Map.entry("smart_sort", true), Map.entry("suggest", true), Map.entry("dim_home", 40), Map.entry("blur_home", 20),
            Map.entry(Backup.WEATHER, "{\"src\":\"Breezy Weather\",\"t\":12.0,\"time\":1764936000000}"));

    /**
     * The first test of issue 220 (rule 25): on the test Home, open an app from Ganimede (its open count is written) while
     * Breezy refreshes the weather, then come back. Nothing the Home draws changed: no look applied again, the same player
     * row, the same battery text.
     */
    public static void testReturnFromAnAppOnTheTestHomeRebuildsNothing() {
        int builtAt = 7, prefChanges = builtAt; // refreshAll ran at the 7th setting written
        boolean smartSort = (Boolean) TEST_HOME.get("smart_sort"), suggest = (Boolean) TEST_HOME.get("suggest");
        for (String written : List.of("use:com.a/com.a.Main", Backup.WEATHER))
            if (Preferences.rebuildsHome(written, smartSort, suggest)) prefChanges++; // MainActivity.prefWatch
        eq(builtAt, prefChanges, "settings written while away that the Home does not draw");
        yes(!HomeRefresh.needsLook(builtAt, prefChanges, DARK, DARK, true, true), "back from an app: HomeLook.apply is not run again");
        Object session = new Object(); // the same MediaSession.Token before and after
        eq(MediaSignature.of(session, "Brano di prova", "Artista di prova", PLAYING, false),
                MediaSignature.of(session, new StringBuilder("Brano di prova"), "Artista di prova", PLAYING, false),
                "the same song still playing (metadata reads a new CharSequence each time): the player row stays");
        yes(!HomeRefresh.changed("sab 5 dic  87%", "sab 5 dic  87%"), "the same battery and date: no setText");
    }

    public static void testResumeNeedsApplyLookOnlyWhenPrefsMoved() {
        yes(!HomeRefresh.needsLook(3, 3, DARK, DARK, false, false), "nothing written, same theme and clock format: no look");
        yes(HomeRefresh.needsLook(3, 4, DARK, DARK, false, false), "a drawn setting written since the last build");
        yes(HomeRefresh.needsLook(3, 3, DARK, LIGHT, false, false), "the system switched dark/light mode");
        yes(HomeRefresh.needsLook(3, 3, DARK, DARK, false, true), "the system switched to the 24-hour format");
        yes(HomeRefresh.needsLook(-1, 0, -1, DARK, false, false), "never built yet (cold start): the look is applied");
    }

    public static void testShowHomeClearsOnlyANonEmptySearch() {
        yes(!HomeRefresh.changed("", ""), "an empty search field: no setText(\"\") (it would refilter the list)");
        yes(HomeRefresh.changed("ab", ""), "a search typed before going Home is cleared");
    }

    public static void testOrientationAndBarOnlyOnChange() {
        yes(!HomeRefresh.changed(UNSPECIFIED, UNSPECIFIED), "rotate unchanged: no setRequestedOrientation");
        yes(HomeRefresh.changed(UNSPECIFIED, PORTRAIT), "rotate switched off: portrait requested");
        yes(HomeRefresh.changed(null, UNSPECIFIED), "not applied yet in this activity: requested once");
        yes(!HomeRefresh.changed(true, true), "status bar still hidden: no hide() call");
        yes(HomeRefresh.changed(false, true), "hide_status_bar switched on");
        yes(HomeRefresh.changed(null, false), "bar state not applied yet: applied once");
    }

    public static void testBatteryLevelFromTheStickyIntentExtras() {
        eq(87, HomeRefresh.batteryPercent(87, 100), "EXTRA_LEVEL 87 of EXTRA_SCALE 100");
        eq(86, HomeRefresh.batteryPercent(43, 50), "a scale other than 100");
        eq(66, HomeRefresh.batteryPercent(2, 3), "rounded down, as the status bar shows it (66.7 is 66)");
        eq(0, HomeRefresh.batteryPercent(-1, 100), "level not reported: 0, so no % is shown (as today)");
        eq(0, HomeRefresh.batteryPercent(50, 0), "scale 0 (a broken intent): 0, never a division by zero");
    }

    public static void testBatteryReceiverOnlyWhenShown() {
        List<String> time = List.of("android.intent.action.TIME_TICK", "android.intent.action.TIME_SET",
                "android.intent.action.TIMEZONE_CHANGED");
        String battery = "android.intent.action.BATTERY_CHANGED";
        yes(HomeRefresh.tickActions(false).containsAll(time), "the clock's three actions with the battery hidden");
        yes(!HomeRefresh.tickActions(false).contains(battery), "battery hidden: BATTERY_CHANGED (sticky) is not registered");
        yes(HomeRefresh.tickActions(true).containsAll(time), "the clock's three actions with the battery shown");
        yes(HomeRefresh.tickActions(true).contains(battery), "battery shown: BATTERY_CHANGED registered");
    }

    /**
     * Lot-perf1, defect 5: showHome hides the keyboard when the insets say it is up, but also while the search field has
     * the focus or a search is on (read before showHome clears it): the search tapped and Home pressed at once, before the
     * insets report the keyboard, left it over the Home.
     */
    public static void testKeyboardHiddenWhileTheSearchHasTheFocus() {
        yes(!HomeRefresh.hidesKeyboard(false, false, false), "no keyboard, no focus, no search: no hideSoftInputFromWindow");
        yes(HomeRefresh.hidesKeyboard(true, false, false), "the insets show the keyboard");
        yes(HomeRefresh.hidesKeyboard(false, true, false), "the search field just tapped, the insets not updated yet");
        yes(HomeRefresh.hidesKeyboard(false, false, true), "a search on (list.searching), the focus already moved");
    }

    /**
     * Lot-perf1, defect 9: back from an app, new open counts that change only the suggestions redraw the list part of the
     * column (refreshList), not the whole Home; with suggestions off the suggestions (and the sorted app list they need,
     * Apps.visible) are not even worked out.
     */
    public static void testNewSuggestionsRefreshOnlyTheList() {
        int[] asked = {0};
        java.util.function.BooleanSupplier moved = () -> { asked[0]++; return true; }, still = () -> { asked[0]++; return false; };
        eq(HomeRefresh.Resume.REBUILD, HomeRefresh.resume(true, true, true, moved), "a drawn setting written: the whole Home (refreshAll)");
        eq(HomeRefresh.Resume.LIST, HomeRefresh.resume(false, true, true, moved), "only the suggestions moved: refreshList");
        eq(HomeRefresh.Resume.LIVE, HomeRefresh.resume(false, true, true, still), "an app opened, the suggestions the same: refreshLive");
        asked[0] = 0;
        eq(HomeRefresh.Resume.LIVE, HomeRefresh.resume(false, true, false, moved), "smart sort on, suggestions off: refreshLive");
        eq(0, asked[0], "suggestions off: the suggestions are not worked out");
        eq(HomeRefresh.Resume.LIVE, HomeRefresh.resume(false, false, true, moved), "no app opened since (usesMoved false): refreshLive");
        eq(HomeRefresh.Resume.REBUILD, HomeRefresh.resume(true, true, true, moved), "a setting written and an app opened: refreshAll");
        eq(0, asked[0], "no app opened, or a rebuild anyway: the suggestions are not worked out");
    }
}
