package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

import java.util.Map;

public class PreferencesTest {
    public static void testTheWidgetPanelDefaultsOnButAnExplicitOffWins() {
        eq(true, Preferences.widgetPanelEnabled((Object) null), "an absent value keeps the panel");
        eq(true, Preferences.widgetPanelEnabled(Boolean.TRUE), "on without copying all preferences");
        eq(false, Preferences.widgetPanelEnabled(Boolean.FALSE), "off without copying all preferences");
        eq("panel_enabled", Preferences.WIDGET_PANEL_KEY, "one shared key for Settings, wizard and backup");
        eq(true, Preferences.widgetPanelEnabled(Map.of()), "existing installs keep their panel");
        eq(true, Preferences.widgetPanelEnabled(Map.of(Preferences.WIDGET_PANEL_KEY, true)), "explicitly on");
        eq(false, Preferences.widgetPanelEnabled(Map.of(Preferences.WIDGET_PANEL_KEY, false)),
                "off gates both the Home swipe and the widgets action");
    }

    public static void testFreshInstallOnlyRecordsTheMigration() {
        eq(Map.of(Preferences.LINE_MIGRATED, true), Preferences.lineMigration(Map.of()),
                "a fresh install has no clock positions to copy");
    }

    public static void testLinePositionStartsWhereTheClockWas() {
        eq(Map.of("line_offset", 76, "list_line_y", -28, Preferences.LINE_MIGRATED, true),
                Preferences.lineMigration(Map.of("clock_offset", 76, "list_clock_y", -28)),
                "an existing List layout keeps its clock and line together after the update");
    }

    public static void testLineMigrationNeverOverwritesItsOwnPosition() {
        eq(Map.of(Preferences.LINE_MIGRATED, true), Preferences.lineMigration(Map.of(
                        "clock_offset", 76, "list_clock_y", -28,
                        "line_offset", 120, "list_line_y", 44)),
                "a line already moved independently stays where it was");
        eq(Map.of("list_line_y", -28, Preferences.LINE_MIGRATED, true), Preferences.lineMigration(Map.of(
                        "clock_offset", 76, "list_clock_y", -28, "line_offset", 120)),
                "each missing line axis is migrated independently");
    }

    public static void testLineMigrationRunsOnlyOnce() {
        eq(Map.of(), Preferences.lineMigration(Map.of(
                        "clock_offset", 76, "list_clock_y", -28, Preferences.LINE_MIGRATED, true)),
                "resetting either line axis later is not mistaken for an old installation");
    }

    /** Issue 111: the next event used to sit in the line's block (line_offset, list_line_y); its own keys start there. */
    public static void testFreshInstallOnlyRecordsTheEventMigration() {
        eq(Map.of(Preferences.EVENT_MIGRATED, true), Preferences.eventMigration(Map.of()),
                "a fresh install has no line position to copy");
    }

    public static void testTheCalendarSectionStartsWhereTheLineWas() {
        eq(Map.of("event_offset", 76, "list_event_y", -28, Preferences.EVENT_MIGRATED, true),
                Preferences.eventMigration(Map.of("line_offset", 76, "list_line_y", -28)),
                "an existing List layout keeps its event under the line after the update");
    }

    public static void testEventMigrationNeverOverwritesItsOwnPosition() {
        eq(Map.of(Preferences.EVENT_MIGRATED, true), Preferences.eventMigration(Map.of(
                        "line_offset", 76, "list_line_y", -28, "event_offset", 120, "list_event_y", 44)),
                "a section already moved on its own stays where it was");
        eq(Map.of("list_event_y", -28, Preferences.EVENT_MIGRATED, true), Preferences.eventMigration(Map.of(
                        "line_offset", 76, "list_line_y", -28, "event_offset", 120)),
                "each missing axis is migrated on its own");
    }

    public static void testEventMigrationRunsOnlyOnce() {
        eq(Map.of(), Preferences.eventMigration(Map.of(
                        "line_offset", 76, "list_line_y", -28, Preferences.EVENT_MIGRATED, true)),
                "resetting the section later is not mistaken for an old installation");
    }

    public static void testThemeCarriesTheIconModel() {
        java.util.List<String> keys = java.util.List.of(Preferences.THEME_KEYS);
        for (String k : new String[]{"icon_glyph", "icon_container", "icon_fill", "icon_color"})
            org.ganimede.launcher.Expect.yes(keys.contains(k), k + " is part of a theme");
        org.ganimede.launcher.Expect.yes(!keys.contains("icon_shape") && !keys.contains("themed_shape"), "the old keys are not");
    }

    public static void testEveryPresetTouchesOnlyThemeKeysOfTheRightType() {
        java.util.List<String> keys = java.util.List.of(Preferences.THEME_KEYS);
        for (Object[] p : Preferences.PRESETS)
            for (int i = 2; i < p.length; i += 2) {
                String k = (String) p[i];
                org.ganimede.launcher.Expect.yes(keys.contains(k), p[0] + ": " + k + " is a theme key (Cancel covers it)");
                org.ganimede.launcher.Expect.yes(Backup.fits(k, p[i + 1]), p[0] + ": " + k + " has the type the app reads");
            }
    }

    public static void testMistyForestIsTheTallVerticalClockInCondensed() {
        for (Object[] p : Preferences.PRESETS)
            if (p[0].equals("Misty forest")) {
                java.util.List<Object> kv = java.util.Arrays.asList(p).subList(2, p.length);
                org.ganimede.launcher.Expect.eq("vertical", kv.get(kv.indexOf("clock_style") + 1), "clock vertical");
                org.ganimede.launcher.Expect.eq("sans-serif-condensed", kv.get(kv.indexOf("font") + 1), "font condensed");
                return;
            }
        org.ganimede.launcher.Expect.yes(false, "Misty forest exists");
    }

    public static void testKeysTheHomeDoesNotDrawDoNotRebuildIt() {
        for (String k : new String[]{"summary_held", "summary_last", "summary_count", "icon_pack_loaded", "return_to_settings",
                "pending_widget", "pending_widget_for", "stack"})
            org.ganimede.launcher.Expect.yes(!Preferences.rebuildsHome(k, true, true), k + " alone never rebuilds the home");
    }

    public static void testRemovedHomeWidgetLayoutSettingsAreNotPartOfCustomizeUndo() {
        for (String key : new String[]{"widget_below", "list_widget_x", "list_widget_y", "list_widget_h"})
            org.ganimede.launcher.Expect.yes(!Preferences.UNDO_KEYS.contains(key), key + " is no longer a Home setting");
    }

    public static void testTheQuickButtonPositionRebuildsTheHome() {
        for (String k : new String[]{"fab_left", "fab_y"})
            org.ganimede.launcher.Expect.yes(Preferences.rebuildsHome(k, false, false), k + " is drawn by QuickButton.style");
    }

    public static void testOpeningAnAppRebuildsOnlyWhenUsageIsShown() {
        org.ganimede.launcher.Expect.yes(!Preferences.rebuildsHome("use:a/b", false, false), "usage counts are not drawn");
        org.ganimede.launcher.Expect.yes(Preferences.rebuildsHome("use:a/b", true, false), "smart sort orders the list by them");
        org.ganimede.launcher.Expect.yes(Preferences.rebuildsHome("use:a/b", false, true), "suggestions come from them");
    }

    public static void testOtherKeysAndAClearedFileRebuild() {
        org.ganimede.launcher.Expect.yes(Preferences.rebuildsHome("accent", false, false), "a setting the home draws");
        org.ganimede.launcher.Expect.yes(Preferences.rebuildsHome("a_new_key", false, false), "an unknown key rebuilds by default");
        org.ganimede.launcher.Expect.yes(Preferences.rebuildsHome(null, false, false), "clear() passes no key");
    }

    public static void testFolderIconSizeIsUndoneAndCarriedByATheme() {
        org.ganimede.launcher.Expect.yes(Preferences.UNDO_KEYS.contains(FolderLook.ICON_KEY), "Customize's Undo takes the folders' icon size back");
        org.ganimede.launcher.Expect.yes(java.util.List.of(Preferences.THEME_KEYS).contains(FolderLook.ICON_KEY),
                "the folders' icon size travels with a theme like the rest of the folder look");
    }

    public static void testTheRemovedClassicHomeLeavesNoSettingBehind() {
        Map<String, Object> saved = new java.util.HashMap<String, Object>(Map.<String, Object>of("mode", "classic", "grid", "{}", "dock", "a", "blocks", "[]",
                "grid_cols", 5, "classic_pad_l", 4, "drawer_icon_glyph", "line", "drawer_follow", true, "fav", "a", "icon_size", 56));
        Map<String, Object> drop = Preferences.classicDiscard(saved);
        for (String k : new String[]{"mode", "grid", "dock", "blocks", "grid_cols", "classic_pad_l", "drawer_icon_glyph", "drawer_follow"})
            org.ganimede.launcher.Expect.yes(drop.containsKey(k) && drop.get(k) == null, k + " is removed");
        org.ganimede.launcher.Expect.yes(!drop.containsKey("fav") && !drop.containsKey("icon_size"), "the List's settings stay");
        eq(Map.<String, Object>of(), Preferences.classicDiscard(Map.<String, Object>of("fav", "a", "icon_size", 56)), "nothing to remove on a List-only file");
    }

    public static void testAWidgetPendingForAClassicPageIsForgotten() {
        Map<String, Object> pending = Map.<String, Object>of("pending_widget", 12, "pending_widget_for", "classic:2");
        Map<String, Object> drop = Preferences.classicDiscard(pending);
        org.ganimede.launcher.Expect.yes(drop.containsKey("pending_widget") && drop.containsKey("pending_widget_for"), "no orphan folder is made for it");
        eq(Map.<String, Object>of(), Preferences.classicDiscard(Map.<String, Object>of("pending_widget", 12, "pending_widget_for", "stack")),
                "a widget pending for the stack or a folder is kept");
    }

    // Issue 168: the media player stops being part of the line's block; it starts where the line is, once.
    public static void testMediaPlayerStartsWhereTheLineWas() {
        eq(Map.of("media_offset", 76, "list_media_y", -28, Preferences.MEDIA_MIGRATED, true),
                Preferences.mediaMigration(Map.of("line_offset", 76, "list_line_y", -28)),
                "the player keeps its place under the line after the update");
        eq(Map.of(Preferences.MEDIA_MIGRATED, true), Preferences.mediaMigration(Map.of()), "a fresh install only records the migration");
        eq(Map.of("list_media_y", -28, Preferences.MEDIA_MIGRATED, true),
                Preferences.mediaMigration(Map.of("line_offset", 76, "list_line_y", -28, "media_offset", 120)),
                "an axis already set is never overwritten");
        eq(Map.of(), Preferences.mediaMigration(Map.of("line_offset", 76, Preferences.MEDIA_MIGRATED, true)), "it runs only once");
    }

    // Issue 170: the Weekday clock used to be drawn centred in a view as wide as its column (offset to the column's end);
    // now the view is as wide as the drawing, so its offset becomes where the drawing was: offset + (view - drawn) / 2 dp,
    // on the 4 dp steps, inside the clock's x limits (4..240). viewDp: the old view's width, drawnDp: the drawing's.
    public static void testWeekdayClockKeepsItsPlace() {
        eq(Map.of("clock_offset", 100, Preferences.CLOCK_PLACED, true),
                Preferences.clockPlaceMigration(Map.of("clock_style", "dayofweek", "clock_offset", 40), 320, 200),
                "40 + (320 - 200) / 2 = 100");
        eq(Map.of("clock_offset", 100, Preferences.CLOCK_PLACED, true),
                Preferences.clockPlaceMigration(Map.of("clock_style", "dayofweek"), 320, 200), "no clock_offset yet: the 40 dp default counts");
        eq(Map.of("clock_offset", 100, Preferences.CLOCK_PLACED, true),
                Preferences.clockPlaceMigration(Map.of("clock_style", "dayofweek", "clock_offset", 40), 322, 200), "40 + 61 = 101 lands on 100");
        eq(Map.of("clock_offset", 240, Preferences.CLOCK_PLACED, true),
                Preferences.clockPlaceMigration(Map.of("clock_style", "dayofweek", "clock_offset", 40), 700, 100), "never past the x limit");
        eq(Map.of("clock_offset", 4, Preferences.CLOCK_PLACED, true),
                Preferences.clockPlaceMigration(Map.of("clock_style", "dayofweek", "clock_offset", 8), 100, 200), "never closer than 4 dp to the edge");
    }

    public static void testOtherClockStylesAreNotMoved() {
        eq(Map.of(Preferences.CLOCK_PLACED, true), Preferences.clockPlaceMigration(Map.of("clock_style", "basic", "clock_offset", 40), 320, 200),
                "a style drawn from its edge keeps its offset");
        eq(Map.of(Preferences.CLOCK_PLACED, true), Preferences.clockPlaceMigration(Map.of(), 320, 200), "no style: the default overlap one is not centred either");
    }

    public static void testWeekdayClockMigrationRunsOnlyOnce() {
        eq(Map.of(), Preferences.clockPlaceMigration(Map.of("clock_style", "dayofweek", "clock_offset", 100, Preferences.CLOCK_PLACED, true), 320, 200),
                "once recorded, nothing moves again");
    }
}
