package org.ganimede.launcher.core;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Pure preference migrations applied before a screen reads its settings. */
public final class Preferences {
    public static final String LINE_MIGRATED = "line_positions_migrated";
    public static final String EVENT_MIGRATED = "event_positions_migrated";
    public static final String MEDIA_MIGRATED = "media_positions_migrated";
    public static final String CLOCK_PLACED = "clock_placed_migrated";
    public static final String WIDGET_PANEL_KEY = "panel_enabled";

    /** Existing installs and backups without a choice keep their widget panel. */
    public static boolean widgetPanelEnabled(Map<String, ?> current) {
        return widgetPanelEnabled(current.get(WIDGET_PANEL_KEY));
    }

    /** The stored value alone avoids copying all preferences for a panel availability check. */
    public static boolean widgetPanelEnabled(Object value) {
        return !Boolean.FALSE.equals(value);
    }

    /** The settings Customize changes: what its Undo takes back. */
    public static final Set<String> UNDO_KEYS = Set.of("last_moved",
            "clock_offset", "list_clock_y", "list_clock_size", "line_offset", "list_line_y", "line_size", "media_offset", "list_media_y", "media_size", "music_on_headset", "music_hearing_aids", "music_apps", "clock_style", "clock24", "show_date", "show_weather", "show_battery",
            "event_preview", "event_offset", "list_event_y", "event_size", EventList.BACKGROUND_KEY, EventList.ALPHA_KEY, "media_player",
            "apps_offset", "list_apps_y", "list_apps_h", "icon_size", "fav_gap", "hide_labels", "label_scale",
            "alpha_home", "alpha_offset", "alpha_y", "alpha_size", "alpha_tint", "home_bottom", "left_handed", "fab",
            "hide_status_bar", "rotate", "dim", "dim_home",
            "font", "text_color", "accent", "icon_glyph", "icon_container", "icon_fill", "icon_color", "icon_pack", "icon_category",
            FolderLook.BACKGROUND_KEY, FolderLook.ALPHA_KEY, FolderLook.COLUMNS_KEY, FolderLook.ICON_KEY);

    /** The settings of the removed Classic home: an old install or backup may still hold them, and they are dropped unread. */
    public static final Set<String> CLASSIC_KEYS = Set.of("mode", "grid", "dock", "blocks", "grid_cols", "grid_rows", "grid_pages", "grid_icon",
            "dock_count", "dock_alpha", "dock_bg", "classic_grid_x", "classic_grid_y", "classic_dock_x", "classic_dock_y",
            "classic_pad_l", "classic_pad_r", "classic_pad_t", "classic_pad_b",
            "drawer", "drawer_follow", "drawer_cols", "drawer_labels", "drawer_font", "drawer_icon", "drawer_label_scale",
            "drawer_icon_glyph", "drawer_icon_container", "drawer_icon_fill", "drawer_icon_color", "drawer_icon_shape");

    /** The Classic settings present in these preferences, as removals (null values). */
    public static Map<String, Object> classicDiscard(Map<String, ?> current) {
        Map<String, Object> drop = new HashMap<>();
        for (String k : CLASSIC_KEYS) if (current.containsKey(k)) drop.put(k, null);
        if (pendingForClassic(current.get("pending_widget_for"))) { drop.put("pending_widget", null); drop.put("pending_widget_for", null); }
        return drop;
    }

    /** A widget that was being added to a Classic page ("classic:N"): it has no home any more and would be taken for a folder id. */
    public static boolean pendingForClassic(Object target) {
        return target instanceof String && ((String) target).startsWith("classic:");
    }

    /** Settings that make up a theme (shared with "copy theme"). */
    public static final String[] THEME_KEYS = {"clock_style", "font", "text_color", "accent",
            "icon_glyph", "icon_container", "icon_fill", "icon_color", "icon_size",
            "hide_labels", "show_battery", "show_date", "alpha_home", "fab", "dim", "dim_home", "hide_status_bar",
            FolderLook.BACKGROUND_KEY, FolderLook.ALPHA_KEY, FolderLook.COLUMNS_KEY, FolderLook.ICON_KEY};

    /** Theme presets: name, description, then setting/value pairs. */
    public static final Object[][] PRESETS = {
            {"Lavender wave", "Overlapping clock, round tinted icons", "clock_style", "overlap", "font", "sans-serif",
                    "text_color", "light", "accent", Colors.ACCENT,
                    "icon_glyph", "line", "icon_container", "circle", "icon_fill", "solid", "icon_color", "accent",
                    "hide_labels", false, "alpha_home", true, "fab", false},
            {"Night rain", "Weekday clock, white icons, no labels", "clock_style", "dayofweek", "font", "sans-serif-light",
                    "text_color", "light", "accent", 0xFFF0F0F0,
                    "icon_glyph", "line", "icon_container", "none", "icon_fill", "solid", "icon_color", "text",
                    "hide_labels", true, "alpha_home", false, "fab", false},
            {"Sakura", "Simple clock, red dots, Ganimede button", "clock_style", "basic", "font", "casual",
                    "text_color", "dark", "accent", 0xFFE01010,
                    "icon_glyph", "dot", "icon_container", "none", "icon_fill", "solid", "icon_color", "accent",
                    "hide_labels", false, "alpha_home", false, "fab", true, "show_battery", true},
            {"Misty forest", "Tall vertical clock, square icons", "clock_style", "vertical", "font", "sans-serif-condensed",
                    "text_color", "light", "accent", 0xFF9FD3C7,
                    "icon_glyph", "original", "icon_container", "square", "icon_fill", "solid", "icon_color", "accent",
                    "hide_labels", false, "alpha_home", false, "fab", false}};

    /** Written by the app itself, not drawn by the home: a change in these needs no rebuild. */
    private static final Set<String> NOT_DRAWN = Set.of("summary_held", "summary_last", "summary_count", "icon_pack_loaded",
            "return_to_settings", "pending_widget", "pending_widget_for", "stack");

    /** Whether a written setting changes what the home draws. Unknown keys do, so a forgotten one costs a rebuild, never a stale screen. */
    public static boolean rebuildsHome(String key, boolean smartSort, boolean suggest) {
        if (key == null) return true; // the whole file was cleared
        if (key.startsWith("use:")) return smartSort || suggest; // the open counts order the list and the suggestions
        return !NOT_DRAWN.contains(key);
    }

    /** New line positions inherit the old combined clock position, but only while each new key is missing. */
    public static Map<String, Object> lineMigration(Map<String, ?> current) {
        if (Boolean.TRUE.equals(current.get(LINE_MIGRATED))) return Map.of();
        Map<String, Object> additions = new HashMap<>();
        copyIfMissing(current, additions, "clock_offset", "line_offset");
        copyIfMissing(current, additions, "list_clock_y", "list_line_y");
        additions.put(LINE_MIGRATED, true);
        return additions;
    }

    /** The calendar section starts where the line it used to share a block with was: its own keys copy the line's, once. */
    public static Map<String, Object> eventMigration(Map<String, ?> current) {
        return copyOnce(current, EVENT_MIGRATED, "event_offset", "list_event_y");
    }

    /** The media player stops being part of the line's block and starts where the line is, once. */
    public static Map<String, Object> mediaMigration(Map<String, ?> current) {
        return copyOnce(current, MEDIA_MIGRATED, "media_offset", "list_media_y");
    }

    private static Map<String, Object> copyOnce(Map<String, ?> current, String done, String x, String y) {
        if (Boolean.TRUE.equals(current.get(done))) return Map.of();
        Map<String, Object> additions = new HashMap<>();
        copyIfMissing(current, additions, "line_offset", x);
        copyIfMissing(current, additions, "list_line_y", y);
        additions.put(done, true);
        return additions;
    }

    /**
     * The Weekday clock used to be drawn centred in a view as wide as its column (viewDp); now the view is as wide as the
     * drawing (drawnDp), so its offset becomes where the drawing was, on the arrows' steps and inside the clock's limits.
     * Other styles were drawn from their edge and keep their offset. Once.
     */
    public static Map<String, Object> clockPlaceMigration(Map<String, ?> current, int viewDp, int drawnDp) {
        if (Boolean.TRUE.equals(current.get(CLOCK_PLACED))) return Map.of();
        Map<String, Object> additions = new HashMap<>();
        if ("dayofweek".equals(current.get("clock_style"))) {
            Bricks.Spec clock = Bricks.of()[0];
            int offset = current.get(clock.kx()) instanceof Integer i ? i : clock.xdef();
            additions.put(clock.kx(), Bricks.clampX(clock, Snap.grid(offset + (viewDp - drawnDp) / 2, Bricks.STEP)));
        }
        additions.put(CLOCK_PLACED, true);
        return additions;
    }

    private static void copyIfMissing(Map<String, ?> current, Map<String, Object> additions, String from, String to) {
        Object value = current.get(from);
        if (!current.containsKey(to) && value instanceof Integer) additions.put(to, (Integer) value);
    }

    private Preferences() {}
}
