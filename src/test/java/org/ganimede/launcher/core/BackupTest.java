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
        eq("i", Backup.typeOf("line_offset"), "line horizontal position");
        eq("i", Backup.typeOf("list_line_y"), "line vertical position");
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
        {"alpha_size", 12, 24}, {"label_scale", 25, 300}, {"list_clock_size", 40, 160},
        {"list_apps_h", 5, 100}, {"dim", 0, 95}, {"dim_home", 0, 95}, {"alpha_offset", -20, 20},
        {"alpha_y", -160, 160}, {"clock_offset", 4, 240}, {"line_offset", 4, 240}, {"apps_offset", 4, 240},
        {"home_bottom", 4, 420}, {"fav_gap", 0, 32}, {"folder_alpha", 0, 100}, {"folder_cols", 1, 5},
        {"folder_icon", 20, 80}, {"list_clock_y", -600, 600},
        {"list_line_y", -600, 600}, {"list_apps_y", -600, 600}};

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

    public static void testLaunchCountsStayOnThePhone() {
        yes(!Backup.travels("use:com.a/.Main") && !Backup.restorable("use:com.a/.Main"), "how often each app is opened never leaves the phone");
        yes(Backup.kept(java.util.Map.of("use:com.a/.Main", 7)).get("use:com.a/.Main").equals(7), "a restore keeps this phone's own counts");
    }

    public static void testAnOlderAlphabetEdgeIsClampedNotDropped() {
        eq(20, Backup.older("alpha_offset", 35), "an old 35 dp edge comes back as the 20 dp the zone allows");
        eq(-20, Backup.older("alpha_offset", -20), "inside the range: kept");
        eq(41, Backup.older("alpha_offset", 41), "never allowed: left to fits(), which drops it");
        yes(Backup.fits("alpha_offset", (Integer) Backup.older("alpha_offset", 35)), "and the clamped value fits");
    }

    public static void testLayoutNumbersStayInTheRangesSettingsOffer() {
        yes(!Backup.fits("list_apps_y", -601), "past the List vertical range");
        yes(Backup.fits("alpha_y", 160) && !Backup.fits("alpha_y", 161), "the alphabet moves less");
        yes(Backup.fits("alpha_offset", -20) && !Backup.fits("alpha_offset", 21), "the alphabet's edge, inside its 58 dp zone");
        yes(Backup.fits("clock_offset", 4) && !Backup.fits("apps_offset", 3) && !Backup.fits("apps_offset", 241), "from the edge");
        yes(Backup.fits("line_offset", 4) && Backup.fits("line_offset", 240)
                && !Backup.fits("line_offset", 3) && !Backup.fits("line_offset", 241), "line from the edge");
        yes(Backup.fits("list_line_y", -600) && Backup.fits("list_line_y", 600)
                && !Backup.fits("list_line_y", -601) && !Backup.fits("list_line_y", 601), "line vertically");
        yes(Backup.fits("home_bottom", 420) && !Backup.fits("home_bottom", 421), "the lifted home");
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

    public static void testFabIconIsOneOfTheFourSupportedValues() {
        yes(Backup.fits("fab_icon", "default") && Backup.fits("fab_icon", "gray")
                && Backup.fits("fab_icon", "colour") && Backup.fits("fab_icon", "custom"),
                "all four button icons can be restored");
        yes(!Backup.fits("fab_icon", "") && !Backup.fits("fab_icon", "grey")
                && !Backup.fits("fab_icon", "something-new"),
                "unsupported button icons are rejected");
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
        eq(Map.of("stack", "7,9", "wx", "{\"t\":20}", "summary_last", 123L, "summary_count", 4, "asked:notif", true),
                Backup.kept(old), "panel widgets, weather, summary timing and asked permissions stay; the rest comes from the file");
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
        eq(List.of(4), Backup.folderWidgets(List.of(new int[]{4})), "and its widgets are freed");
    }

    /** Was the shell step "restore keeps this phone's stack": pages and heights, exactly as the panel stores them. */
    public static void testPanelPagesAndHeightsStayOnThisPhoneThroughARestore() {
        String stored = WidgetPages.serialize(WidgetPages.parse("101:180,103|102"));
        eq("101:180,103|102", stored, "the panel's stored form: pages by |, heights by :");
        eq(Map.of("stack", stored), Backup.kept(Map.of("stack", stored, "fav", "a/.A")), "pages and heights come through a restore untouched");
        yes(!Backup.restorable("stack") && !Backup.restorable("stack:2"), "and a file cannot bring a stack in");
    }

    public static void testHeldNotificationsStayOnThisPhone() {
        yes(!Backup.travels("summary_held"), "held keys are this phone's: not written to a backup");
        eq(Map.of("summary_held", java.util.Set.of("k|5")), Backup.kept(Map.of("summary_held", java.util.Set.of("k|5"))), "and kept through a restore");
        eq(Map.of(), Backup.kept(Map.of("summary_held", "k|5")), "only as a set");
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

    public static void testABrokenFolderDoesNotStopTheOthersWidgetsBeingFreed() {
        eq(List.of(3, 4, 9), Backup.folderWidgets(java.util.Arrays.asList(new int[]{3, 4}, null, new int[]{-1, 9})),
                "the broken folder is skipped, a negative id is not a widget");
        eq(List.of(), Backup.folderWidgets(List.of()), "no folders");
    }

    public static void testAnOldClockOnlyFileGetsItsLineAfterTheRestore() {
        // this phone already migrated and has its own line; the file was written before the line had its own position
        Map<String, Object> values = Backup.kept(Map.of(Preferences.LINE_MIGRATED, true, "line_offset", 120, "list_line_y", 44));
        Map<String, Object> file = Map.of("clock_offset", 76, "list_clock_y", -28);
        file.forEach((k, v) -> { if (Backup.restorable(k) && Backup.fits(k, v)) values.put(k, v); });
        yes(!Backup.restorable(Preferences.LINE_MIGRATED), "the migration mark never comes from a file");
        Map<String, Object> added = Preferences.lineMigration(values); // what Prefs.prepare adds after the restore's clear
        eq(76, added.get("line_offset"), "the old clock x is copied to the line");
        eq(-28, added.get("list_line_y"), "and its old y");
    }
    private static Map<String, Object> roundTrip(Map<String, Object> original) {
        Map<String, Object> restored = new HashMap<>(Backup.kept(Map.of()));
        original.forEach((key, value) -> {
            if (Backup.travels(key) && Backup.restorable(key) && Backup.fits(key, value)) restored.put(key, value);
        });
        return restored;
    }

    public static void testRestoredWeekdayClockIsNotPlacedAgain() {
        Map<String, Object> restored = roundTrip(Map.of("clock_style", "dayofweek", "clock_offset", 100,
                Preferences.CLOCK_PLACED, true));
        eq(Map.of(), Preferences.clockPlaceMigration(restored, 300, 180), "a restored placed clock must not move right a second time");
        eq("b", Backup.typeOf(Preferences.CLOCK_PLACED), "placement flag travels as a boolean");
        yes(!Backup.fits(Preferences.CLOCK_PLACED, "true"), "a file cannot bring a text flag");
    }

    public static void testRestoredMediaDefaultsDoNotInheritTheLinesPositionAgain() {
        Map<String, Object> restored = roundTrip(Map.of("line_offset", 160, "list_line_y", -40, Preferences.MEDIA_MIGRATED, true));
        eq(Map.of(), Preferences.mediaMigration(restored), "missing media keys mean defaults after migration, not another copy of the line");
        eq("b", Backup.typeOf(Preferences.MEDIA_MIGRATED), "media migration flag travels");
    }

    public static void testRestoredEventDefaultsDoNotInheritTheLinesPositionAgain() {
        Map<String, Object> restored = roundTrip(Map.of("line_offset", 160, "list_line_y", -40, Preferences.EVENT_MIGRATED, true));
        eq(Map.of(), Preferences.eventMigration(restored), "missing event keys mean defaults after migration");
        eq("b", Backup.typeOf(Preferences.EVENT_MIGRATED), "event migration flag travels");
    }

    public static void testOldBackupsStillMigrateMediaAndEvents() {
        Map<String, Object> restored = roundTrip(Map.of("line_offset", 76, "list_line_y", -28));
        eq(Map.of("media_offset", 76, "list_media_y", -28, Preferences.MEDIA_MIGRATED, true), Preferences.mediaMigration(restored), "old file without a flag still migrates media");
        eq(Map.of("event_offset", 76, "list_event_y", -28, Preferences.EVENT_MIGRATED, true), Preferences.eventMigration(restored), "old file without a flag still migrates events");
    }

}
