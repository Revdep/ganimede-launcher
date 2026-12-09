package org.ganimede.launcher.core;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Pure preference migrations applied before a screen reads its settings. */
public final class Preferences {
    /**
     * The layout of the column Home before Magnets (issue 184), and the marks of its migrations: an old install or backup
     * may hold them; they are dropped, and the parts start again from the start arrangement. No translation.
     */
    public static final Set<String> OLD_LAYOUT_KEYS = Set.of("clock_offset", "line_offset", "media_offset", "event_offset",
            "apps_offset", "alpha_offset", "list_clock_y", "list_line_y", "list_media_y", "list_event_y", "list_apps_y", "alpha_y",
            "list_clock_size", "last_moved", "home_bottom", "line_positions_migrated", "event_positions_migrated",
            "media_positions_migrated", "clock_placed_migrated");
    public static final String WIDGET_PANEL_KEY = "panel_enabled";
    /** Issue 237: a widget waiting to move into the panel once it is on. */
    public static final String PENDING_MOVE_KEY = "pending_move";

    /** "Move to…" the panel while it was off: {@code widget} of {@code folder} goes there once the panel is on. */
    public record WaitingMove(String folder, String widget) {
        /** As saved under PENDING_MOVE_KEY: the folder, then the widget, on two lines. */
        public String stored() {
            return folder + "\n" + widget;
        }
    }

    /**
     * The waiting move to make now, back on the Home: once only (the caller removes it whatever this says), with the panel on,
     * and with the widget still in its folder ({@code widgetsOf}: a folder's saved widgets); else empty.
     */
    public static Optional<WaitingMove> due(Object stored, boolean panelOn, java.util.function.Function<String, java.util.List<String>> widgetsOf) {
        if (!panelOn || !(stored instanceof String s)) return Optional.empty();
        int at = s.lastIndexOf('\n');
        if (at < 0) return Optional.empty();
        WaitingMove m = new WaitingMove(s.substring(0, at), s.substring(at + 1));
        for (WidgetPages.Widget w : FolderOrder.widgets(widgetsOf.apply(m.folder()))) if (w.id.equals(m.widget())) return Optional.of(m);
        return Optional.empty();
    }

    /** Existing installs and backups without a choice keep their widget panel. */
    public static boolean widgetPanelEnabled(Map<String, ?> current) {
        return widgetPanelEnabled(current.get(WIDGET_PANEL_KEY));
    }

    /** The stored value alone avoids copying all preferences for a panel availability check. */
    public static boolean widgetPanelEnabled(Object value) {
        return !Boolean.FALSE.equals(value);
    }

    /** The settings Customize changes: what its Undo takes back. */
    public static final Set<String> UNDO_KEYS = Set.of(
            "m_clock_x", "m_clock_y", "clock_dp", Bricks.CLOCK_CHOSEN, "m_line_x", "m_line_y", "line_size", "m_media_x", "m_media_y", "media_size", "music_on_headset", "music_hearing_aids", "music_apps", "clock_style", "clock24", "show_date", "show_weather", "show_battery",
            "event_preview", "m_event_x", "m_event_y", "event_size", EventList.BACKGROUND_KEY, EventList.ALPHA_KEY, "media_player",
            MediaLayout.BACKGROUND_KEY, MediaLayout.ALPHA_KEY, MediaLayout.TEXT_KEY, MediaLayout.OUTLINE_KEY,
            "m_apps_x", "m_apps_y", "list_apps_h", "icon_size", "fav_gap", "hide_labels", "label_scale",
            "alpha_home", "m_alpha_x", "m_alpha_y", "alpha_size", "alpha_tint", "left_handed", "fab",
            ButtonPlace.X, ButtonPlace.Y, "fab_left", "fab_y", ButtonSize.KEY, "fab_icon", "fab_tap", "fab_double", "fab_triple", "fab_long",
            "rotate", "dim", "dim_home", "blur_home", "blur_on", "blur",
            "font", "text_color", "accent", "icon_glyph", "icon_container", "icon_fill", "icon_color", "icon_pack", "icon_category",
            FolderLook.BACKGROUND_KEY, FolderLook.ALPHA_KEY, FolderLook.COLUMNS_KEY, FolderLook.ICON_KEY,
            FolderLook.LABEL_KEY, FolderLook.ROWS_KEY);

    /**
     * Whether a change of {@code key} is an undo step now: a Customize setting changed with no finger holding a control (a
     * slider's bar, a dragged or pulled part); a held one is one step, taken when the finger lifts (issue 222).
     */
    public static boolean undoStep(String key, boolean held) {
        return !held && UNDO_KEYS.contains(key);
    }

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
            "hide_labels", "show_battery", "show_date", "alpha_home", "fab", "dim", "dim_home", "blur_home", "blur_on", "blur",
            FolderLook.BACKGROUND_KEY, FolderLook.ALPHA_KEY, FolderLook.COLUMNS_KEY, FolderLook.ICON_KEY,
            FolderLook.LABEL_KEY, FolderLook.ROWS_KEY};

    /** Theme presets: name, description, then setting/value pairs. */
    public static final Object[][] PRESETS = {
            {"Lavender wave", "Overlapping clock, round coloured icons", "clock_style", "overlap", "font", "sans-serif",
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

    /**
     * Not drawn by the rebuilt home: written by the app itself, the weather (DateWeatherLine.updateWeather redraws it) and
     * the Ganimede button's place (QuickButton.style moves it). A change in these needs no rebuild.
     */
    private static final Set<String> NOT_DRAWN = Set.of("summary_held", "summary_last", "summary_count", "icon_pack_loaded",
            "return_to_settings", "pending_widget", "pending_widget_for", PENDING_MOVE_KEY, "stack", Backup.WEATHER, ButtonPlace.X, ButtonPlace.Y,
            "fab_left", "fab_y");

    /** Whether a written setting changes what the home draws. Unknown keys do, so a forgotten one costs a rebuild, never a stale screen. */
    public static boolean rebuildsHome(String key, boolean smartSort, boolean suggest) {
        if (key == null) return true; // the whole file was cleared
        if (key.startsWith("use:")) return false; // the open counts: reordersList
        return !NOT_DRAWN.contains(key);
    }

    /** Whether an open count ("use:") reorders what is shown: the list with smart sort, the suggestions; both refreshed lazily. */
    public static boolean reordersList(String key, boolean smartSort, boolean suggest) {
        return key != null && key.startsWith("use:") && (smartSort || suggest);
    }

    /** The old layout settings present in these preferences, as removals (null values). */
    public static Map<String, Object> layoutDiscard(Map<String, ?> current) {
        Map<String, Object> drop = new HashMap<>();
        for (String k : OLD_LAYOUT_KEYS) if (current.containsKey(k)) drop.put(k, null);
        return drop;
    }

    /** The icon size an old version drew when none was saved; the Magneti default is the prototype's 44. */
    public static final int OLD_ICON_SIZE = 56;

    /**
     * What an old install or an old file (it has old layout keys) meant by a setting it did not save, where today's
     * default differs: its icons stay as they were (spec 0, review 184 D6).
     */
    public static Map<String, Object> oldDefaults(Set<String> keys) {
        boolean old = false;
        for (String k : OLD_LAYOUT_KEYS) old |= keys.contains(k);
        return old && !keys.contains(IconLook.SIZE_KEY) ? Map.of(IconLook.SIZE_KEY, OLD_ICON_SIZE) : Map.of();
    }

    /** The Ganimede button's icon choices (fab_icon), in the order of More's tiles: issue 245. */
    public static final String[] BUTTON_ICONS = {"default", "gray", "gray_black", "colour_black", "custom"};

    /** Issue 245, point b: the removed Colori; its logo in colour is Predefinita now, so the upgrade makes it that. */
    public static boolean removedButtonIcon(Object fabIcon) {
        return "colour".equals(fabIcon);
    }

    /** The edits an old install or an old file needs before it is read (null removes): issue 233. */
    public static Map<String, Object> upgrade(Map<String, ?> all) {
        Map<String, Object> edits = new HashMap<>(IconLook.migrate(all));
        if (removedButtonIcon(all.get("fab_icon"))) edits.put("fab_icon", "default");
        edits.putAll(oldDefaults(all.keySet())); // an old install keeps the icons it had
        edits.putAll(layoutDiscard(all)); // issue 184: the column's layout is dropped, the parts start again
        edits.putAll(classicDiscard(all)); // last: the removed Classic keys go whatever the icon migration added
        return edits;
    }

    private Preferences() {}
}
