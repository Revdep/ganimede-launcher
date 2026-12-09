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

    /**
     * Issue 220: only a key the Home draws rebuilds it. The weather (DateWeatherLine.updateWeather is enough), the Ganimede
     * button's place (QuickButton.style, called by prefWatch) and the open counts (written at every launch) do not.
     */
    public static void testRebuildsHomeOnlyForDrawnKeys() {
        org.ganimede.launcher.Expect.yes(!Preferences.rebuildsHome(Backup.WEATHER, true, true),
                "a Breezy update only redraws the weather text, never the whole Home");
        for (String k : new String[]{"fab_left", "fab_y", "m_fab_x", "m_fab_y"})
            org.ganimede.launcher.Expect.yes(!Preferences.rebuildsHome(k, true, true), k + ": QuickButton.style moves the button, the Home stays");
        org.ganimede.launcher.Expect.yes(!Preferences.rebuildsHome("use:com.a/com.a.Main", true, true),
                "an app opened with smart sort and suggestions on: no rebuild at the next return");
        for (String k : new String[]{"clock_style", "fav", "icon_pack", "show_battery", "accent"})
            org.ganimede.launcher.Expect.yes(Preferences.rebuildsHome(k, false, false), k + " is drawn by the Home");
        org.ganimede.launcher.Expect.yes(Preferences.rebuildsHome("a_new_key", false, false), "an unknown key rebuilds by default");
        org.ganimede.launcher.Expect.yes(Preferences.rebuildsHome(null, false, false), "clear() passes no key (a restore)");
    }

    /** Issue 229: Undo takes back a move of the button, saved in dp, as it took back the old side and fraction. */
    public static void testTheButtonsPlaceIsAnUndoStep() {
        for (String k : new String[]{"m_fab_x", "m_fab_y", "fab_left", "fab_y"})
            org.ganimede.launcher.Expect.yes(Preferences.UNDO_KEYS.contains(k), k + " is taken back by Undo");
    }

    /** Issue 252 D16b: Customize's Undo takes the player's look back, as it does the Agenda's (event_bg, event_alpha). */
    public static void testThePlayersLookIsAnUndoStep() {
        for (String k : new String[]{MediaLayout.BACKGROUND_KEY, MediaLayout.ALPHA_KEY, MediaLayout.TEXT_KEY, MediaLayout.OUTLINE_KEY})
            org.ganimede.launcher.Expect.yes(Preferences.UNDO_KEYS.contains(k), k + ": Customize's Undo takes it back");
    }

    /** Issue 220: the open counts only order the list (smart sort) and pick the suggestions, refreshed lazily instead. */
    public static void testOpenCountsReorderTheListOnlyWhenShown() {
        org.ganimede.launcher.Expect.yes(Preferences.reordersList("use:com.a/com.a.Main", true, false), "smart sort orders the list by them");
        org.ganimede.launcher.Expect.yes(Preferences.reordersList("use:com.a/com.a.Main", false, true), "suggestions come from them");
        org.ganimede.launcher.Expect.yes(!Preferences.reordersList("use:com.a/com.a.Main", false, false), "neither on: the counts are not shown");
        org.ganimede.launcher.Expect.yes(!Preferences.reordersList("accent", true, true), "other keys go through rebuildsHome");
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

    /** Issue 184: no translator. The column Home's positions and its migration marks are dropped; the parts start again. */
    public static void testTheOldLayoutIsDroppedNotTranslated() {
        Map<String, Object> drop = Preferences.layoutDiscard(Map.of("clock_offset", 76, "list_clock_y", -28, "home_bottom", 64,
                "last_moved", "list_clock_y", "list_clock_size", 120, "line_positions_migrated", true, "icon_size", 32, "font", "x"));
        java.util.Set<String> gone = new java.util.HashSet<>(java.util.Arrays.asList("clock_offset", "list_clock_y", "home_bottom",
                "last_moved", "list_clock_size", "line_positions_migrated"));
        eq(gone, drop.keySet(), "each old layout key is removed");
        org.ganimede.launcher.Expect.yes(drop.values().stream().allMatch(java.util.Objects::isNull), "as removals");
        eq(Map.of(), Preferences.layoutDiscard(Map.of("icon_size", 32, "alpha_size", 12, "m_clock_x", 24)), "sizes and new places stay");
    }

    /** Issue 200, Specifica 8: Customize's Undo takes the blur back and a copied theme carries it, as "dim"/"dim_home". */
    public static void testTheBlurIsUndoneAndPartOfATheme() {
        java.util.List<String> theme = java.util.List.of(Preferences.THEME_KEYS);
        for (String k : new String[]{"blur_home", "blur_on", "blur"}) {
            org.ganimede.launcher.Expect.yes(Preferences.UNDO_KEYS.contains(k), k + ": Customize's Undo takes it back");
            org.ganimede.launcher.Expect.yes(theme.contains(k), k + ": a copied theme carries it");
        }
    }

    /**
     * Issue 233 (was the e2e 20-appicon upgrade step): a 0.0.14 user's file, upgraded, keeps what the user chose (the gray
     * button, the condensed font, the favourites) and drops the column Home's layout and its migration mark; its icons keep
     * the old 56 dp size. A 0.0.15 file has nothing to upgrade.
     */
    public static void testAnUpgradeKeepsTheChosenSettingsAndDropsTheOldLayout() {
        Map<String, Object> old = new java.util.HashMap<>(Map.of("fab_icon", "gray", "font", "sans-serif-condensed",
                "list_apps_y", -8, "line_positions_migrated", true, "fav", "a"));
        Map<String, Object> edits = new java.util.HashMap<>();
        edits.put("list_apps_y", null);
        edits.put("line_positions_migrated", null);
        edits.put("icon_size", 56);
        Map<String, Object> got = Preferences.upgrade(old);
        eq(edits, got, "the edits a 0.0.14 file gets (null removes)");

        got.forEach((k, v) -> { if (v == null) old.remove(k); else old.put(k, v); });
        eq(Map.of("fab_icon", "gray", "font", "sans-serif-condensed", "fav", "a", "icon_size", 56), old,
                "the upgraded file: gray button and condensed font kept, list_apps_y gone");

        eq(Map.of(), Preferences.upgrade(Map.of("fab_icon", "gray", "font", "sans-serif-condensed", "fav", "a", "icon_size", 44)),
                "a 0.0.15 file is left as it is");
    }

    /**
     * Issue 245, point b: the Colori tile is gone, its logo in colour is now Predefinita. A phone whose only old setting is
     * that choice gets exactly that edit; each choice of today is left as it is.
     */
    public static void testTheColoursButtonBecomesTheDefault() {
        eq(Map.of("fab_icon", "default"), Preferences.upgrade(Map.of("fab_icon", "colour")),
                "the edits of a phone whose only old setting is the Colori button");
        for (String today : new String[]{"default", "gray", "gray_black", "colour_black", "custom"})
            eq(Map.of(), Preferences.upgrade(Map.of("fab_icon", today)), today + " is a choice of today: no edit");
    }

    // ---- issue 237: "Move to..." the panel while it is off: "Yes" opens Settings and leaves a waiting move, done once on
    // the Home's return. Preferences.WaitingMove(folder, widget) stored under PENDING_MOVE_KEY; due(stored, panelOn,
    // widgetsOf) is the move to make now, or null; either way the caller then removes the key.

    public static void testAWaitingMoveHappensOnceAndOnlyWithThePanelOn() {
        Object stored = new Preferences.WaitingMove("wid", "12").stored();
        java.util.function.Function<String, java.util.List<String>> before =
                f -> f.equals("wid") ? java.util.List.of("12:200", "34") : java.util.List.of();
        // lot 237 defect 10: no move to make is Optional.empty(), not null
        eq(java.util.Optional.of(new Preferences.WaitingMove("wid", "12")), Preferences.due(stored, true, before),
                "panel turned on, widget 12 still in wid (with its height): it moves");
        eq(java.util.Optional.empty(), Preferences.due(stored, false, before), "panel left off: it stays in the folder");
        eq(java.util.Optional.empty(), Preferences.due(stored, true, f -> java.util.List.of("34")), "12 left the folder meanwhile: nothing happens");
        eq(java.util.Optional.empty(), Preferences.due(stored, true, f -> java.util.List.of()), "the folder is gone: nothing happens");
        eq(java.util.Optional.empty(), Preferences.due(null, true, before), "no waiting move");
        eq(java.util.Optional.empty(), Preferences.due("garbage", true, before), "a damaged value: nothing happens");
        eq(java.util.Optional.empty(), Preferences.due(5, true, before), "a value of the wrong type: nothing happens");
    }

    public static void testAWaitingMoveDoesNotRebuildTheHome() {
        eq(false, Preferences.rebuildsHome(Preferences.PENDING_MOVE_KEY, false, false),
                "writing or removing the waiting move draws nothing: no rebuild");
    }
}
