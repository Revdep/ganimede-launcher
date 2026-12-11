package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class BackupTest {
    public static void testTheWidgetPanelSwitchTravelsAndRestoresAsABoolean() {
        String key = Preferences.WIDGET_PANEL_KEY;
        eq("b", Backup.typeOf(key), "the widget panel switch is a known boolean preference");
        yes(Backup.travels(key) && Backup.restorable(key), "both enabled and disabled survive backup and restore");
        for (boolean enabled : new boolean[]{false, true}) {
            yes(Backup.fits(key, enabled), "a boolean value is accepted");
            Object restored = Backup.untag(Backup.tag(enabled), enabled);
            eq(enabled, Preferences.widgetPanelEnabled(Map.of(key, restored)), "restored choice controls the panel");
        }
        yes(!Backup.fits(key, "false") && !Backup.fits(key, 0), "text and numbers are not a switch");
    }

    public static void testTheCalendarSectionLookTravelsInItsRanges() {
        for (String k : new String[]{EventList.BACKGROUND_KEY, EventList.ALPHA_KEY}) {
            eq("i", Backup.typeOf(k), k + " is a number");
            yes(Backup.restorable(k), k + " comes back from a file");
        }
        yes(Backup.fits(EventList.ALPHA_KEY, 0) && Backup.fits(EventList.ALPHA_KEY, 100), "opacity 0 and 100 are accepted");
        yes(!Backup.fits(EventList.ALPHA_KEY, 101) && !Backup.fits(EventList.ALPHA_KEY, -1), "opacity 101 and -1 are refused");
        yes(!Backup.fits(EventList.ALPHA_KEY, "50"), "opacity as text is refused");
    }

    /** Issue 252 D16b: the player's look travels as the Agenda's does: four numbers (colours), the opacity 0-100. */
    public static void testThePlayersLookTravelsInItsRanges() {
        for (String k : new String[]{MediaLayout.BACKGROUND_KEY, MediaLayout.ALPHA_KEY, MediaLayout.TEXT_KEY, MediaLayout.OUTLINE_KEY}) {
            eq("i", Backup.typeOf(k), k + " is a number");
            yes(Backup.restorable(k), k + " comes back from a file");
        }
        yes(Backup.fits(MediaLayout.ALPHA_KEY, 0) && Backup.fits(MediaLayout.ALPHA_KEY, 100), "opacity 0 and 100 are accepted");
        yes(!Backup.fits(MediaLayout.ALPHA_KEY, 101) && !Backup.fits(MediaLayout.ALPHA_KEY, -1), "opacity 101 and -1 are refused");
        yes(!Backup.fits(MediaLayout.ALPHA_KEY, "50"), "opacity as text is refused");
    }

    /**
     * Issue 268 point 13: the notification panel's look (Settings › Notifiche) travels as the Agenda's: background colour and
     * opacity 0-100, plus its text size 60-150 % as the app names'. Settings, not Customize: Customize's Undo leaves them alone.
     */
    public static void testTheNotificationPanelsLookTravelsInItsRanges() {
        for (String k : new String[]{"notif_bg", "notif_alpha", "notif_text"}) {
            eq("i", Backup.typeOf(k), k + " is a number");
            yes(Backup.restorable(k) && Backup.travels(k), k + " is written to a backup and comes back from it");
            yes(!Preferences.UNDO_KEYS.contains(k), k + " is a setting of Settings, not of Customize's Undo");
        }
        yes(Backup.fits("notif_bg", 0) && Backup.fits("notif_bg", 0xFFE01010), "Automatico (0) and a chosen colour come back");
        yes(Backup.fits("notif_alpha", 0) && Backup.fits("notif_alpha", 100), "opacity 0 and 100 are accepted");
        yes(!Backup.fits("notif_alpha", 101) && !Backup.fits("notif_alpha", -1), "opacity 101 and -1 are refused");
        yes(Backup.fits("notif_text", 60) && Backup.fits("notif_text", 150), "text size 60 % and 150 % are accepted");
        yes(!Backup.fits("notif_text", 55) && !Backup.fits("notif_text", 155), "text size 55 % and 155 % are refused");
        yes(!Backup.fits("notif_alpha", "50"), "opacity as text is refused");
    }

    public static void testTypesByKeyAndPrefix() {
        eq("set", Backup.typeOf("hidden"), "a set");
        eq("set", Backup.typeOf("unsuggested"), "apps explicitly removed from favourites travel as a set");
        eq("b", Backup.typeOf("notif_preview"), "the preview under favourites travels with the backup");
        eq("s", Backup.typeOf("rn:com.a/.Main"), "a renamed app");
        eq("s", Backup.typeOf("icon:f:12"), "a picked icon");
        eq("s", Backup.typeOf("folder:12"), "a folder");
        eq("s", Backup.typeOf("themed_shape"), "the tinted icon plate travels with the theme");
        eq("s", Backup.typeOf("icon_shape"), "an old backup's icon shape still comes back");
        for (String k : new String[]{"icon_glyph", "icon_container", "icon_fill", "icon_color"}) {
            eq("s", Backup.typeOf(k), k + " travels with the backup");
        }
        for (String k : IconLook.LEGACY) yes(Backup.restorable(k) && !Backup.travels(k), k + " is read from an old backup, never written to a new one");
        eq("i", Backup.typeOf("folder_bg"), "default folder background colour");
        eq("i", Backup.typeOf("folder_alpha"), "default folder background opacity");
        eq("i", Backup.typeOf("folder_cols"), "default folder columns");
        eq("i", Backup.typeOf("folder_icon"), "default size of the icons inside folders");
        eq("i", Backup.typeOf("m_line_x"), "line horizontal position");
        eq("i", Backup.typeOf("m_line_y"), "line vertical position");
        eq(null, Backup.typeOf("stack"), "this phone's widgets never come back");
        yes(Backup.restorable("fav") && !Backup.restorable("weather_json"), "only known keys come back");
    }

    public static void testValuesMustHaveTheirType() {
        yes(Backup.fits("clock24", true), "boolean");
        yes(!Backup.fits("clock24", "true"), "text for a switch");
        yes(Backup.fits("fab_y", 0.5f) && !Backup.fits("fab_y", 0.5d), "only a float");
        yes(!Backup.fits("fab_y", Float.NaN) && !Backup.fits("fab_y", Float.POSITIVE_INFINITY), "no NaN or infinity");
        yes(Backup.fits("hidden", Set.of("a")), "a set");
        yes(!Backup.fits("nope", 1), "unknown key");
    }

    public static void testNumbersStayInTheirRange() {
        yes(Backup.fits("accent", -4_000_000), "numbers without a range");
        yes(Backup.fits("label_scale", 25) && Backup.fits("label_scale", 300) && !Backup.fits("label_scale", 24) && !Backup.fits("label_scale", 301), "the edges");
        yes(Backup.fits("fav_gap", 0) && Backup.fits("fav_gap", 32) && !Backup.fits("fav_gap", 33), "spacing between favourites");
    }

    /** Every number the home screen sizes things by: key, lowest and highest value kept. */
    private static final Object[][] LIMITS = {
        {"icon_size", 20, 80},
        {"alpha_size", 10, 20}, {"label_scale", 25, 300}, {"clock_dp", 40, 160}, {"clock_dp_chosen", 40, 160},
        {"list_apps_h", 5, 100}, {"dim", 0, 95}, {"dim_home", 0, 95}, {"blur_home", 0, 100}, {"blur", 0, 100},
        {"fav_gap", 0, 32}, {"folder_alpha", 0, 100}, {"folder_cols", 1, 5},
        {"folder_icon", 20, 80}, {"m_clock_x", 0, 4000}, {"m_clock_y", 0, 4000}, {"m_alpha_y", 0, 4000}};

    /** An Integer for a number setting; a table row of another type would make restore throw ClassCastException. */
    public static void testEveryLimitedSettingIsANumberWithItsOwnLimits() {
        for (Object[] row : LIMITS) {
            String k = (String) row[0];
            int lo = (Integer) row[1], hi = (Integer) row[2];
            eq("i", Backup.typeOf(k), k + " is read as a number");
            yes(Backup.fits(k, lo) && Backup.fits(k, hi), k + " keeps both edges " + lo + ".." + hi);
            yes(!Backup.fits(k, lo - 1) && !Backup.fits(k, hi + 1), k + " refuses just outside " + lo + ".." + hi);
        }
    }

    public static void testFolderLookNumbersStayInTheirRanges() {
        yes(Backup.fits("folder_bg", 0) && Backup.fits("folder_bg", 0xFFE01010),
                "automatic and explicit folder colours are integers");
        yes(!Backup.fits("folder_bg", "red"), "a folder colour is not text");
        yes(Backup.fits("folder_alpha", 0) && Backup.fits("folder_alpha", 100)
                && !Backup.fits("folder_alpha", -1) && !Backup.fits("folder_alpha", 101),
                "folder opacity is from zero to one hundred percent");
        yes(Backup.fits("folder_cols", 1) && Backup.fits("folder_cols", 5)
                && !Backup.fits("folder_cols", 0) && !Backup.fits("folder_cols", 6),
                "a folder has from one to five columns");
    }

    /**
     * Issue 197, Specifica 8: "Righe" goes up to the rows that fit the screen, no fixed 10, so a backup keeps them. A tablet in
     * portrait (window 1280 dp, usable 1230: L = 922 + 128 = 1050, less the 24 dp margin and about 100 fixed: 926 dp) with
     * 48 dp rows holds 19 rows; the restored phone cuts them to its own room (FolderLook.folderHeight).
     */
    public static void testFolderRowsTravelPastTheOldCapOfTen() {
        yes(Backup.fits("folder_rows", 0), "0, Automatico, comes back");
        yes(Backup.fits("folder_rows", 11), "11 rows, past the first round's 10, come back");
        yes(Backup.fits("folder_rows", 19), "a tablet's 19 rows come back");
        yes(!Backup.fits("folder_rows", -1), "a negative row count is refused");
    }

    public static void testWidgetPanelLookTravelsWithTheBackupInItsRanges() {
        eq("i", Backup.typeOf("panel_bg"), "the panel's background colour");
        eq("i", Backup.typeOf("panel_alpha"), "the panel's background opacity");
        yes(Backup.fits("panel_bg", 0) && Backup.fits("panel_bg", 0xFFE01010) && !Backup.fits("panel_bg", "red"),
                "automatic and explicit panel colours are integers");
        yes(Backup.fits("panel_alpha", 0) && Backup.fits("panel_alpha", 100)
                && !Backup.fits("panel_alpha", -1) && !Backup.fits("panel_alpha", 101),
                "panel opacity is from zero to one hundred percent");
        yes(Backup.restorable("panel_bg") && Backup.travels("panel_alpha"), "both come back from a file");
    }

    /**
     * Issue 222: launch counts, weather and summary state live in the small file (LivePrefs), which a restore never
     * clears: kept() no longer has to carry them through the clear() of the settings file.
     */
    public static void testRestoreLeavesTheLiveFileAlone() {
        eq(Map.of(), Backup.kept(Map.of("use:com.a/.Main", 7)), "a launch count is not in the settings file to keep");
        eq(Map.of(), Backup.kept(Map.of("wx", "{\"t\":20}")), "nor the weather");
        eq(Map.of(), Backup.kept(Map.of("summary_last", 123L, "summary_count", 4, "summary_held", Set.of("k|5"))), "nor the summary's timing and held notifications");
        eq(Map.of("stack", "7,9", "asked:notif", true), Backup.kept(Map.of("stack", "7,9", "asked:notif", true)),
                "panel widgets and asked permissions are still in the settings file and still kept");
    }

    /** Specification 5: a backup file of today restores as it is, and one made after the split restores on today's version. */
    public static void testBackupFormatUnchangedByTheSplit() {
        for (String k : new String[]{"use:com.a/.Main", "use:com.b/.Main#10", "wx", "summary_last", "summary_count", "summary_held"}) {
            yes(LivePrefs.isLive(k), k + " lives in the small file");
            yes(!Backup.travels(k), k + " was never written to a backup file and is not now");
            yes(!Backup.restorable(k), k + " in a file (an old version writing it by mistake) is ignored, as today");
        }
    }

    public static void testColoursHaveNoRange() {
        yes(Backup.fits("alpha_tint", 0xFFE01010) && Backup.fits("alpha_tint", 0), "any colour");
    }

    public static void testRemovedHomeWidgetLayoutSettingsCannotReturnFromABackup() {
        for (String key : new String[]{"widget_below", "list_widget_x", "list_widget_y", "list_widget_h"})
            yes(!Backup.restorable(key) && !Backup.travels(key), key + " no longer controls the Home");
    }

    public static void testTextIsAtMost64KB() {
        yes(Backup.fits("fav", "x".repeat(64 * 1024)), "the limit");
        yes(!Backup.fits("fav", "x".repeat(64 * 1024 + 1)) && !Backup.fits("rn:a/.B", "x".repeat(70_000)), "past it");
    }

    public static void testIconModelKeepsListedValues() {
        yes(!Backup.fits("icon_glyph", "cutout"), "Cutout was removed: a theme from someone else can't bring it");
        yes(Backup.fits("icon_container", "circle") && Backup.fits("icon_fill", "soft") && Backup.fits("icon_color", "text"), "listed values");
        yes(!Backup.fits("icon_color", "soft") && !Backup.fits("icon_container", "hexagon"), "unlisted values");
    }

    /** An old backup made on the Classic home: its Classic keys are skipped before they are read, so no value of theirs can fail the restore. */
    public static void testAnOldClassicBackupsClassicSettingsAreDiscarded() {
        for (String k : Preferences.CLASSIC_KEYS)
            yes(!Backup.restorable(k) && !Backup.travels(k), k + " does not come back from a file and is not written to one");
        yes(Backup.restorable("fav") && Backup.restorable("icon_size") && Backup.restorable("folder:1"), "the List's settings still do");
    }

    /** A backup made before the status bar option was removed: its key is skipped, the rest comes back, and it is not written to a new file. */
    public static void testTheRemovedHideStatusBarKeyIsSkipped() {
        yes(!Backup.restorable("hide_status_bar") && !Backup.travels("hide_status_bar"), "not restored from an old file, not written to a new one");
        yes(Backup.restorable("rotate"), "the settings beside it still travel");
    }

    /**
     * Issue 245, points b and h: a file may hold the two new choices on black; an old file's Colori is still read, so that it
     * reaches the upgrade that makes it Predefinita; a value no version wrote is refused.
     */
    public static void testButtonIconTakesTheIdentityChoices() {
        for (String today : new String[]{"default", "gray", "gray_black", "colour_black", "custom"})
            yes(Backup.fits("fab_icon", today), today + ": a choice of today comes back from a file");
        yes(Backup.fits("fab_icon", "colour"), "an old file's Colori is read, for the upgrade to make it Predefinita");
        for (String never : new String[]{"", "grey", "gray-black", "something-new"})
            yes(!Backup.fits("fab_icon", never), "“" + never + "” was written by no version: refused");
    }

    public static void testThisPhonesOwnStateSurvivesARestore() {
        Map<String, Object> old = new HashMap<>();
        old.put("stack", "7,9");
        old.put("wx", "{\"t\":20}");
        old.put("summary_last", 123L);
        old.put("summary_count", 4);
        old.put("asked:notif", true);
        old.put("fav", "a/.A");
        old.put("folder:1", "{}");
        old.put("onboarded", true);
        eq(Map.of("stack", "7,9", "asked:notif", true),
                Backup.kept(old), "panel widgets and asked permissions stay; weather and summary timing are in the small file (issue 222); the rest comes from the file");
        Map<String, Object> wrong = new HashMap<>();
        wrong.put("stack", 7);
        wrong.put("wx", true);
        wrong.put("summary_last", 1);
        wrong.put("summary_count", 1L);
        wrong.put("asked:notif", "yes");
        eq(Map.of(), Backup.kept(wrong), "a value of the wrong type is not carried over");
    }

    public static void testPanelWidgetsAndWeatherStayOffTheBackupAndFoldersAreReplaced() {
        yes(!Backup.travels("stack") && !Backup.travels("wx"), "panel widget ids and weather are not written to a backup");
        yes(Backup.travels("folder:3"), "folders are written (restore drops their widget ids)");
        yes(!Backup.kept(Map.of("folder:3", "{\"widgets\":[4]}")).containsKey("folder:3"), "this phone's folder is replaced by the file's");
        eq(List.of(4), Backup.folderWidgetIds(List.of(List.of("4"))), "and its widgets are freed");
    }

    /** Was the shell step "restore keeps this phone's stack": pages and heights, exactly as the panel stores them. */
    public static void testPanelPagesAndHeightsStayOnThisPhoneThroughARestore() {
        String stored = WidgetPages.serialize(WidgetPages.parse("101:180,103|102"));
        eq("101:180,103|102", stored, "the panel's stored form: pages by |, heights by :");
        eq(Map.of("stack", stored), Backup.kept(Map.of("stack", stored, "fav", "a/.A")), "pages and heights come through a restore untouched");
        yes(!Backup.restorable("stack") && !Backup.restorable("stack:2"), "and a file cannot bring a stack in");
    }

    public static void testFabYOutOfRangeRejected() {
        yes(Backup.fits("fab_y", 0f) && Backup.fits("fab_y", 0.5f) && Backup.fits("fab_y", 1f), "0 to 1 of the screen height");
        yes(!Backup.fits("fab_y", 1e9f) && !Backup.fits("fab_y", -0.1f) && !Backup.fits("fab_y", 1.01f), "off the screen");
    }

    public static void testIconKeyOnlyForIconPacks() {
        yes(Backup.fits("icon:f:12", "com.pack.icons|ic_phone_2"), "pack|drawable");
        yes(!Backup.fits("icon:f:12", "ic_phone") && !Backup.fits("icon:f:12", "|x") && !Backup.fits("icon:f:12", "com.a|"),
                "both halves are needed");
        yes(!Backup.fits("icon:f:12", "../x|y") && !Backup.fits("icon:f:12", "com.a|b|c") && !Backup.fits("icon:f:12", "com.a|b c"),
                "a package and a drawable name, nothing else");
    }

    /** Issue 081: an icon picked from the built-in set ("builtin:arcticons|name") travels in the backup like any other. */
    public static void testBuiltinIconPickRestored() {
        yes(Backup.fits("icon:f:12", "builtin:arcticons|okay"), "built-in set|name");
        yes(!Backup.fits("icon:f:12", "builtin:other|okay") && !Backup.fits("icon:f:12", "builtin:arcticons|a b"),
                "only the built-in set's own id, and a plain name");
    }

    public static void testOnlyRestorableSettingsAreWritten() {
        yes(!Backup.travels("asked:android.permission.X") && !Backup.travels("pending_widget_1") && !Backup.travels("icon_pack_loaded")
                && !Backup.travels("return_to_settings") && !Backup.travels("summary_last") && !Backup.travels("summary_count"),
                "this phone's bookkeeping stays home");
        yes(Backup.travels("fab_y"), "settings travel");
    }

    /** Every name of the real built-in set restores as a picked icon: a name outside \w would be dropped from a backup. */
    public static void testEveryBuiltInIconNameRestores() {
        for (String n : IconSetTest.load("src/main/assets/icons.bin").names())
            yes(Backup.fits("icon:f:12", "builtin:arcticons|" + n), "built-in icon name: " + n);
    }

    /** Issue 087: "Category icons" is a switch that travels with the backup. */
    public static void testCategoryIconsSwitchTravels() {
        eq("b", Backup.typeOf("icon_category"), "a switch");
        yes(Backup.travels("icon_category") && Backup.fits("icon_category", false) && !Backup.fits("icon_category", "x"),
                "false restores, a non-boolean is dropped");
        yes(Preferences.UNDO_KEYS.contains("icon_category"), "Customize's Undo takes it back like icon_pack");
    }

    /** Issue 249 spec 7: "Swipe down on the right for quick settings" is a switch that travels with the backup, off or on. */
    public static void testQuickSettingsSwipeSwitchTravelsAsABoolean() {
        String key = "swipe_quick_settings";
        eq("b", Backup.typeOf(key), "the quick settings swipe is a known boolean preference");
        yes(Backup.travels(key) && Backup.restorable(key), "it is written to a backup and comes back from one");
        for (boolean on : new boolean[]{false, true}) {
            yes(Backup.fits(key, on), on + " is accepted");
            Object restored = Backup.untag(Backup.tag(on), on);
            yes(Backup.fits(key, restored), on + " read back from the file is still a switch");
            eq(on, restored, on + " comes back as the same boolean");
        }
        yes(!Backup.fits(key, "true") && !Backup.fits(key, 1), "text and numbers are not a switch");
    }

    /** T3: the trust boundary of a backup file, decided in core. */
    public static void testOnlyOurFileOfVersionOneOrOlderIsAccepted() {
        yes(Backup.accepts("ganimede-launcher", 1) && Backup.accepts("ganimede-launcher", 0), "ours");
        yes(!Backup.accepts("other", 1) && !Backup.accepts(null, 1) && !Backup.accepts("ganimede-launcher", 2), "another app or a newer file");
    }

    public static void testTagsDecideTheTypeOfEachValue() {
        eq(true, Backup.untag("b", true), "switch");
        eq(12, Backup.untag("i", 12), "int");
        eq(7L, Backup.untag("l", 7), "long");
        eq(0.5f, Backup.untag("f", 0.5), "float, from the double JSON holds");
        eq("x", Backup.untag("s", "x"), "text");
        eq("zzz", Backup.untag("zzz", "zzz"), "an unknown tag is text");
        eq(Set.of("a", "b"), Backup.untag("set", List.of("a", "b")), "set");
        eq(12, Backup.untag("i", "12"), "a number written as text, as org.json reads it");
        eq(true, Backup.untag("b", "TRUE"), "a switch written as text");
        eq(false, Backup.untag("b", "false"), "a switch written as text, off");
        eq(12, Backup.untag("i", 12.9), "a fractional number keeps its whole part");
        eq(Integer.MAX_VALUE, Backup.untag("i", 1e99), "a huge number saturates; fits() then refuses it for a limited key");
        yes(!Backup.fits("icon_size", Integer.MAX_VALUE), "so a saturated number never reaches a limited setting");
        for (String bad : new String[]{"yes", "1", ""}) {
            boolean refused = false;
            try { Backup.untag("b", bad); } catch (RuntimeException e) { refused = true; }
            yes(refused, "'" + bad + "' is not a switch");
        }
        boolean threw = false;
        try { Backup.untag("i", "twelve"); } catch (RuntimeException e) { threw = true; }
        yes(threw, "a value that is not its type fails the restore");
        eq("set", Backup.tag(Set.of("a")), "tag set");
        eq("b", Backup.tag(false), "tag b");
        eq("i", Backup.tag(1), "tag i");
        eq("l", Backup.tag(1L), "tag l");
        eq("f", Backup.tag(1f), "tag f");
        eq("s", Backup.tag("x"), "tag s");
    }

    public static void testOnlyLinksThatMayTravelComeBack() {
        eq("link:Docs|https://x.org", Backup.fabLinkTravels("fab_tap", "link:Docs|https://x.org"), "a web link");
        eq(null, Backup.fabLinkTravels("fab_tap", "link:Docs|content://x/1"), "a content: link");
        eq(null, Backup.fabLinkTravels("fab_long", "link:no-separator"), "no uri part");
        eq("app:org.x", Backup.fabLinkTravels("fab_tap", "app:org.x"), "not a link at all");
        eq("link:a|content://x", Backup.fabLinkTravels("other", "link:a|content://x"), "only the fab keys");
    }

    private static Map<String, Object> roundTrip(Map<String, Object> original) {
        Map<String, Object> restored = new HashMap<>(Backup.kept(Map.of()));
        original.forEach((key, value) -> {
            if (Backup.travels(key) && Backup.restorable(key) && Backup.fits(key, value)) restored.put(key, value);
        });
        return restored;
    }

    /** Issue 184: an old backup's layout does not come back (the parts start again); its sizes come back inside today's limits. */
    public static void testAnOldBackupsLayoutIsLeftOutAndItsSizesClamped() {
        for (String k : Preferences.OLD_LAYOUT_KEYS) yes(!Backup.restorable(k), k + " is not restored");
        eq(20, Backup.older("alpha_size", 24), "the alphabet went up to 24 sp, now to 20");
        eq(12, Backup.older("alpha_size", 12), "a size inside the limits stays");
        eq(32, Backup.older("icon_size", 32), "icons 32 stay 32");
        Map<String, Object> restored = roundTrip(Map.of("m_clock_x", 24, "m_clock_y", 240, "clock_dp", 72));
        eq(Map.of("m_clock_x", 24, "m_clock_y", 240, "clock_dp", 72), restored, "a Magnets backup brings its places back");
    }

    /** Review 184 D12: a place from a file lands on the 4 dp grid, as the editor keeps it. */
    public static void testAPlaceFromAFileLandsOnTheGrid() {
        eq(8, Backup.older("m_clock_x", 7), "7 dp is 8");
        eq(240, Backup.older("m_line_y", 240), "a place on the grid stays");
    }

    /** Review 184 D6: an old file kept the icons at the old default when it had no icon size: they stay 56. */
    public static void testAnOldFileWithoutIconSizeKeepsTheOldDefault() {
        eq(Map.of("icon_size", 56), Preferences.oldDefaults(Set.of("clock_offset", "fav")), "an old layout key: an old file");
        eq(Map.of(), Preferences.oldDefaults(Set.of("clock_offset", "icon_size")), "its own size wins");
        eq(Map.of(), Preferences.oldDefaults(Set.of("m_placed", "fav")), "a Magneti file has its own");
    }

    /**
     * Issue 250 (D2): the mark of the centred player's update (m_media_centred) travels with the places it belongs to, as
     * m_placed: a new file brings it back, so its player's x is not centred a second time; an old file has none, and its x is
     * updated as on an update. A switch: on and off only.
     */
    public static void testTheCentredPlayersMarkTravelsWithThePlaces() {
        yes(Backup.travels("m_media_centred") && Backup.restorable("m_media_centred"), "written to a backup and read back");
        eq("b", Backup.typeOf("m_media_centred"), "a switch, as m_placed");
        yes(Backup.fits("m_media_centred", true) && Backup.fits("m_media_centred", false), "on and off both come back");
        yes(!Backup.fits("m_media_centred", "true") && !Backup.fits("m_media_centred", 1), "text or a number is refused");
    }

    /**
     * Issue 200, Specifica 8: the wallpaper blur ("blur_home", %), the blur switch ("blur_on") and its strength ("blur", %)
     * travel with a backup like "dim"/"dim_home" and come back with the type the app reads (the percentages' 0..100 is in LIMITS).
     */
    public static void testTheBlurSettingsTravelAndComeBackWithTheirType() {
        for (String k : new String[]{"blur_home", "blur_on", "blur"})
            yes(Backup.travels(k) && Backup.restorable(k), k + " is written to a backup and read back");
        eq("b", Backup.typeOf("blur_on"), "the blur switch is a switch");
        yes(Backup.fits("blur_on", true) && Backup.fits("blur_on", false), "on and off both come back");
        yes(!Backup.fits("blur_on", "true") && !Backup.fits("blur_on", 1), "text or a number is not the blur switch");
        yes(!Backup.fits("blur", "50") && !Backup.fits("blur_home", 50f), "a percentage as text or a fraction is refused");
    }
    /**
     * Issue 229: the button's place in dp travels like the parts' places (m_<id>_x / _y, 0 to 4000 dp: any phone up to a
     * tablet; the restoring Home brings it inside its own 4 dp edge), and an old file's side and fraction still come back.
     */
    public static void testTheButtonsPlaceTravelsInDpAndAnOldOneStillRestores() {
        for (String k : new String[]{"m_fab_x", "m_fab_y"}) {
            yes(Backup.travels(k), k + " goes into the backup");
            eq("i", Backup.typeOf(k), k + " is read back as whole dp");
            yes(Backup.fits(k, 0) && Backup.fits(k, 336) && Backup.fits(k, 4000), k + " from 0 to 4000 dp comes back");
            yes(!Backup.fits(k, -4) && !Backup.fits(k, 4001), k + " outside any Home area is refused");
            yes(!Backup.fits(k, Float.NaN) && !Backup.fits(k, 336f), k + " as NaN or a fraction is refused");
        }
        eq(Map.of("m_fab_x", 152, "m_fab_y", 372), roundTrip(Map.of("m_fab_x", 152, "m_fab_y", 372)), "a new file brings the place back");
        Map<String, Object> old = roundTrip(Map.of("fab_left", true, "fab_y", .5f));
        eq(Map.of("fab_left", true, "fab_y", .5f), old, "an old file still brings its side and fraction back");
        eq(new Magnets.Box(Magnets.BUTTON, 16, 372, 60, 60), ButtonPlace.place(old, List.of(), new Magnets.Area(400, 800),
                        new ButtonPlace.Window(0, 800, false)),
                "and the Home draws it as an old place: 16 dp from the left, .5 x 740 = 370, 372 on the grid");
    }

    // ---- issue 237: a folder's widgets are stored as "id" or "id:height"

    public static void testFolderWidgetIdsAreFreedWhateverTheirSavedHeight() {
        eq(List.of(12, 34), Backup.folderWidgetIds(List.of(List.of("12:200", "34"))),
                "a resized widget (12:200) is freed by a restore as a plain one (optInt read it as -1 and left it bound)");
        eq(List.of(12, 34, 9), Backup.folderWidgetIds(java.util.Arrays.asList(List.of("12:200", "34"), null, List.of("abc", "-1", "9"))),
                "a broken folder (null) is skipped, \"abc\" is no id, a negative one is no widget");
        eq(List.of(), Backup.folderWidgetIds(List.of()), "no folders: nothing to free");
    }

    // ---- issue 269: a file over any quantity limit is refused whole, as a broken one (the configuration stays). The limits
    // (issue's «Tetti»): 2048 keys per prefix rn:, icon:, folder:; a key of 512 characters; a set of 2048 entries; fav of
    // 1024 rows. Expected API: Backup.withinLimits(Map<String, ?> restored), asked once on the values a restore would keep.

    private static final String[] PREFIXES = {"rn:", "icon:", "folder:"};

    /** A value of the kind a restore keeps under this prefix: a name, a "pack|drawable", a folder. */
    private static Object valueOf(String prefix) {
        return prefix.equals("icon:") ? "com.pack.icons|ic_phone" : prefix.equals("folder:") ? "{\"name\":\"work\"}" : "Posta";
    }

    /** n distinct keys of one prefix: apps "com.app<i>/.Main" for rn: and icon:, folder ids for folder:. */
    private static Map<String, Object> many(String prefix, int n) {
        Map<String, Object> out = new HashMap<>();
        for (int i = 0; i < n; i++)
            out.put(prefix + (prefix.equals("folder:") ? String.valueOf(1733300000000L + i) : "com.app" + i + "/.Main"), valueOf(prefix));
        return out;
    }

    public static void testEachOfRnIconAndFolderKeepsUpTo2048Keys() {
        Map<String, Object> full = new HashMap<>(Map.of("icon_size", 32, "icon_pack", "com.pack.icons", "icon_category", true,
                "folder_cols", 4, "folder_alpha", 80));
        for (String p : PREFIXES) full.putAll(many(p, 2048));
        yes(Backup.withinLimits(full), "2048 renames, 2048 picked icons and 2048 folders, each prefix at its own limit, with icon_size"
                + " and folder_cols beside them (not icon: or folder: keys): the file comes back");
        for (String p : PREFIXES) {
            Map<String, Object> over = new HashMap<>(full);
            over.putAll(many(p, 2049));
            yes(!Backup.withinLimits(over), "2049 keys starting with " + p + ": the whole file is refused");
        }
    }

    public static void testAKeyIsAtMost512Characters() {
        for (String p : PREFIXES) {
            String at = p + "a".repeat(512 - p.length());
            yes(Backup.withinLimits(Map.of(at, valueOf(p))), "a " + p + " key of 512 characters comes back");
            yes(!Backup.withinLimits(Map.of(at + "a", valueOf(p))), "a " + p + " key of 513 characters: the whole file is refused");
        }
    }

    /** n app entries, as the sets of apps hold them. */
    private static Set<String> apps(int n) {
        Set<String> out = new java.util.HashSet<>();
        for (int i = 0; i < n; i++) out.add("com.app" + i + "/.Main");
        return out;
    }

    public static void testASetHoldsAtMost2048Entries() {
        for (String k : new String[]{"hidden", "summary_apps"}) {
            yes(Backup.withinLimits(Map.of(k, apps(2048))), k + " with 2048 entries comes back");
            yes(!Backup.withinLimits(Map.of(k, apps(2049))), k + " with 2049 entries: the whole file is refused");
        }
    }

    /** n favourites, one per line as Layout stores them; pinned shortcuts ("s:pkg|id|label"), which the Home keeps without asking. */
    private static String favourites(int n) {
        List<String> rows = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) rows.add("s:com.app|id" + i + "|Shortcut " + i);
        return String.join("\n", rows);
    }

    public static void testFavouritesHoldAtMost1024Rows() {
        yes(Backup.fits("fav", favourites(1025)), "1025 rows pass the check of one value (64 KB of text): only the row limit refuses them");
        yes(Backup.withinLimits(Map.of("fav", favourites(1024))), "1024 favourites, one per line: the file comes back");
        yes(!Backup.withinLimits(Map.of("fav", favourites(1025))), "1025 favourites: the whole file is refused");
    }

    /** Rule 25: the issue's test Home (5 favourites, a folder, a picked icon, a rename; no personal data) is far inside every limit. */
    public static void testTheTestHomeIsInsideTheLimits() {
        yes(Backup.withinLimits(LivePrefsTest.SETTINGS), "a real-sized backup comes back whole");
    }

    // ---- issue 269 round 2, defect 3 (with 270 point 2): an app's rename (rn:) and a folder's name come back from a file as
    // Safe.printable shows them, at most 64 characters: cut, not refused (the person's own long rename, which the Rename
    // dialog does not cap, comes back shortened); nothing printable left: no name (the app keeps its own, the folder its
    // default). Expected API: Backup.name(String fromFile), asked by the restore for each rn: value (null: the key is left out)
    // and by portableFolder for each folder's "name" (null: no name).

    public static void testARestoredNameLosesDirectionMarksAndControls() {
        eq("Posta", Backup.name("‮Posta‬"), "a right-to-left override around a rename: removed, the letters stay in their order");
        eq("Mail", Backup.name("⁧Mail⁩‏"), "an isolate and a direction mark: removed");
        eq("Banca finta", Backup.name("Banca\nfinta"), "a line break inside a name: a space, the row stays one line");
    }

    public static void testARestoredNameIsCutAt64Characters() {
        String at = "a".repeat(64);
        eq(at, Backup.name(at), "a name of 64 characters comes back whole");
        eq(at, Backup.name(at + "b"), "65 characters: cut to the first 64, the name is kept");
        yes(Backup.fits("rn:com.a/.Main", "a".repeat(64 * 1024)), "64 KB of name pass the check of one value");
        eq(at, Backup.name("a".repeat(64 * 1024)), "so 64 KB comes back as 64 characters, not measured and sorted on every row");
    }

    public static void testANameWithNothingPrintableComesBackAsNoName() {
        eq(null, Backup.name("‮‬‏"), "only direction marks: no name, the app keeps its own");
        eq(null, Backup.name(" \n\t "), "only spaces and controls: no name");
        eq(null, Backup.name(""), "an empty name: no name");
    }

    public static void testARealNameComesBackAsItIs() {
        eq("Posta", Backup.name("Posta"), "the test Home's rename (LivePrefsTest.SETTINGS, rule 25)");
        eq("work", Backup.name("work"), "the test Home's folder name");
        eq("Città e più", Backup.name("Città e più"), "accents and inner spaces stay");
        eq("بريد", Backup.name("بريد"), "a right-to-left name: its letters are not direction marks, it stays");
    }

    public static void testAWaitingMoveNeitherTravelsNorOutlivesARestore() {
        String k = Preferences.PENDING_MOVE_KEY;
        yes(!Backup.travels(k), k + ": a move waiting for the panel is never written to a backup file");
        yes(!Backup.restorable(k), k + ": nor read from one");
        yes(!Backup.kept(Map.of(k, new Preferences.WaitingMove("wid", "12").stored())).containsKey(k),
                k + ": a restore drops it, as it frees the folder's widget it names");
    }
}
