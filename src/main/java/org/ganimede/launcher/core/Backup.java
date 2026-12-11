package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Which settings a backup file or a pasted theme may bring back, and the values that are safe to keep. */
public final class Backup {
    public static final String WEATHER = "wx"; // the stored weather, never backed up
    /** Numbers the home screen sizes things by: a value outside these could crash it or exhaust memory. */
    private static final Map<String, int[]> RANGES = new HashMap<>();
    /** The type each restorable setting is read as ("s" text, "b" switch, "i" number, "f", "l", "set"). */
    private static final Map<String, String> TYPES = new HashMap<>();

    static {
        int[][] r = {{25, 300}, {5, 100}, {0, 95}, {0, 95}, {0, 100}, {0, 100}, {0, 32}};
        String[] k = {"label_scale", "list_apps_h", "dim", "dim_home", "blur_home", "blur", "fav_gap"};
        for (int i = 0; i < k.length; i++) RANGES.put(k[i], r[i]);
        RANGES.put(FolderLook.ALPHA_KEY, new int[]{0, 100});
        RANGES.put(WidgetPages.ALPHA_KEY, new int[]{0, 100});
        RANGES.put(EventList.ALPHA_KEY, new int[]{0, 100});
        RANGES.put(MediaLayout.ALPHA_KEY, new int[]{0, 100});
        RANGES.put(Inbox.ALPHA_KEY, new int[]{0, 100});
        RANGES.put(Inbox.TEXT_KEY, new int[]{FolderLook.LABEL_MIN, FolderLook.LABEL_MAX});
        RANGES.put(FolderLook.COLUMNS_KEY, new int[]{1, 5});
        RANGES.put(FolderLook.ICON_KEY, new int[]{Bricks.ICON_MIN, Bricks.ICON_MAX});
        RANGES.put(FolderLook.LABEL_KEY, new int[]{0, FolderLook.LABEL_MAX});
        // Rows up to what the saving screen held (48 dp rows: fewer than 100 on any); the restoring one cuts them to its own
        RANGES.put(FolderLook.ROWS_KEY, new int[]{0, 100});
        // Where Customize puts each part (dp in the Home area, on any phone up to a tablet) and its sizes.
        for (Bricks.Spec s : Bricks.of()) {
            RANGES.put(s.kx(), new int[]{0, 4000});
            RANGES.put(s.ky(), new int[]{0, 4000});
            RANGES.put(s.ksize(), new int[]{s.smin(), s.smax()});
            TYPES.put(s.kx(), "i");
            TYPES.put(s.ky(), "i");
        }
        for (String place : new String[]{ButtonPlace.X, ButtonPlace.Y}) { // the button's place, as the parts' (issue 229)
            RANGES.put(place, new int[]{0, 4000});
            TYPES.put(place, "i");
        }
        RANGES.put(Bricks.CLOCK_CHOSEN, RANGES.get(Bricks.find("clock").ksize()));
        TYPES.put(Bricks.CLOCK_CHOSEN, "i");
        RANGES.put(IconLook.SIZE_KEY, new int[]{Bricks.ICON_MIN, Bricks.ICON_MAX});
        RANGES.put(ButtonSize.KEY, new int[]{ButtonSize.MIN, ButtonSize.MAX});
        String[] t = {
            "fav", "s", "hidden", "set", "unsuggested", "set", "custom_shortcuts", "s",
            "clock_style", "s", "clock24", "b", "font", "s", "text_color", "s", "accent", "i", "icon_shape", "s", "themed_shape", "s",
            FolderLook.BACKGROUND_KEY, "i", FolderLook.ALPHA_KEY, "i", FolderLook.COLUMNS_KEY, "i", FolderLook.ICON_KEY, "i",
            FolderLook.LABEL_KEY, "i", FolderLook.ROWS_KEY, "i",
            WidgetPages.BACKGROUND_KEY, "i", WidgetPages.ALPHA_KEY, "i",
            EventList.BACKGROUND_KEY, "i", EventList.ALPHA_KEY, "i",
            MediaLayout.BACKGROUND_KEY, "i", MediaLayout.ALPHA_KEY, "i", MediaLayout.TEXT_KEY, "i", MediaLayout.OUTLINE_KEY, "i",
            Inbox.BACKGROUND_KEY, "i", Inbox.ALPHA_KEY, "i", Inbox.TEXT_KEY, "i",
            Preferences.WIDGET_PANEL_KEY, "b",
            BadgeLook.SHAPE_KEY, "s", BadgeLook.BUBBLE_KEY, "i", BadgeLook.TEXT_KEY, "i", BadgeLook.BY_COUNT_KEY, "b", BadgeLook.BANDS_KEY, "s",
            "icon_size", "i", "icon_pack", "s", "icon_category", "b", "hide_labels", "b", "icon_glyph", "s", "icon_container", "s", "icon_fill", "s", "icon_color", "s",
            "label_scale", "i", "show_date", "b",
            "show_battery", "b", "show_weather", "b", "alpha_home", "b", "alpha_tint", "i", "alpha_size", "i",
            "line_size", "i", "media_size", "i", "event_size", "i", "clock_dp", "i", "left_handed", "b",
            "m_placed", "b", "m_media_centred", "b",
            "fab", "b", "fab_icon", "s", "fab_tap", "s", "fab_double", "s", "fab_triple", "s", "fab_long", "s", "fab_left", "b",
            "fab_y", "f", ButtonSize.KEY, "i", "dim", "i", "dim_home", "i", "blur_home", "i", "blur_on", "b", "blur", "i", "rotate", "b", "fahrenheit", "b", "wx_tap", "s", "agenda", "b",
            "event_preview", "b", "cal_hidden", "set", "media_player", "b", "music_on_headset", "b",
            "music_hearing_aids", "b", "music_apps", "set", "suggest", "b", "smart_sort", "b", "swipe_search", "b", "swipe_quick_settings", "b",
            "contacts_search", "b", "search_shortcuts", "b", "search_settings", "b", "engine", "s",
            "quick_lock", "b", "haptics", "b", "notif_preview", "b", "summary", "b", "summary_skip_chats", "b", "summary_silent", "b",
            "summary_apps", "set", "breaker_min", "i", "breaker_apps", "set", "lang", "s", "onboarded", "b",
            "list_apps_h", "i", "fav_gap", "i"};
        for (int i = 0; i < t.length; i += 2) TYPES.put(t[i], t[i + 1]);
    }

    /** The prefixes of per-app and per-folder keys (a rename, a picked icon, a folder): one key per entry. */
    private static final String[] PER_ENTRY = {"rn:", "icon:", "folder:"};

    /** The type a setting must have; per-app and per-folder keys by their prefix; null for one we don't know. */
    public static String typeOf(String k) {
        for (String p : PER_ENTRY) if (k.startsWith(p)) return "s";
        return TYPES.get(k);
    }

    /**
     * Whether a restore's values stay far inside any real Home (issue 269): past one of these limits the file is refused
     * whole, as a broken one, or every start of the Home would be slow until its data is cleared.
     */
    public static boolean withinLimits(Map<String, ?> restored) {
        int[] keys = new int[PER_ENTRY.length];
        for (Map.Entry<String, ?> e : restored.entrySet()) {
            String k = e.getKey();
            if (k.length() > 512 || e.getValue() instanceof Set<?> s && s.size() > 2048) return false;
            if (k.equals("fav") && e.getValue() instanceof String v && v.split("\n").length > 1024) return false; // rows as Layout reads them
            for (int i = 0; i < PER_ENTRY.length; i++) if (k.startsWith(PER_ENTRY[i]) && ++keys[i] > 2048) return false;
        }
        return true;
    }

    /**
     * An app's rename or a folder's name from a file, as the screen may show it: at most 64 characters, cut rather than
     * refused (the Rename dialog has no cap); null when nothing printable is left (the app keeps its own, the folder its default).
     */
    public static String name(String fromFile) {
        String n = Safe.printable(fromFile, 64);
        return n.isEmpty() ? null : n;
    }

    /** Only Ganimede's own settings come back from a file. */
    public static boolean restorable(String k) {
        return typeOf(k) != null;
    }

    /** An older version's value brought into today's range where that is all it takes: a part's size from wider limits (issue 184). */
    public static Object older(String k, Object v) {
        if (!(v instanceof Integer)) return v;
        for (Bricks.Spec s : Bricks.of()) {
            if (s.ksize().equals(k)) return Bricks.clampSize(s, (Integer) v);
            if (s.kx().equals(k) || s.ky().equals(k)) return Magnets.round((Integer) v); // places are on the 4 dp grid
        }
        return v;
    }

    /** Whether a value is safe to keep: the type the app reads it as, inside the limits above. */
    public static boolean fits(String k, Object v) {
        String t = typeOf(k);
        boolean typed = t != null && (t.equals("s") ? v instanceof String : t.equals("b") ? v instanceof Boolean
                : t.equals("i") ? v instanceof Integer : t.equals("f") ? v instanceof Float
                : t.equals("l") ? v instanceof Long : v instanceof Set);
        if (!typed) return false; // unknown key or wrong type: the screen that reads it would crash
        int[] r = RANGES.get(k);
        if (r != null && ((Integer) v < r[0] || (Integer) v > r[1])) return false;
        if (v instanceof Float && !(((Float) v) >= 0 && ((Float) v) <= 1)) return false; // fab_y, a fraction of the height; rejects NaN too
        if (k.startsWith("icon:") && !((String) v).matches("([\\w.]+|" + IconSet.PACK + ")\\|\\w+")) return false; // "pack|drawable", as the picker saves it
        if (v instanceof String && ((String) v).length() > 64 * 1024) return false; // a real setting is far smaller
        if (v instanceof String && !IconLook.allows(k, (String) v)) return false; // e.g. the removed "cutout"
        if (v instanceof String && !BadgeLook.allows(k, (String) v)) return false; // a shape or bands the badge can't draw
        return !k.equals("fab_icon") || List.of(Preferences.BUTTON_ICONS).contains(v) || Preferences.removedButtonIcon(v); // an old file's Colori reaches the upgrade
    }

    /**
     * This phone's own state in the settings file, kept through a restore: List widget ids and permissions asked. Launch
     * counts, weather and summary state live in the small file ({@link LivePrefs}), which a restore does not clear.
     */
    public static Map<String, Object> kept(Map<String, ?> old) {
        Map<String, Object> keep = new HashMap<>();
        for (String k : old.keySet()) {
            Object v = old.get(k);
            if (k.equals("stack") && v instanceof String || k.startsWith("asked:") && v instanceof Boolean) keep.put(k, v);
        }
        return keep;
    }

    /** Only a Ganimede file of this format version or older may be restored. */
    public static boolean accepts(String app, int version) { return "ganimede-launcher".equals(app) && version <= 1; }

    /** A file value read as its tag says (what org.json would coerce); an unknown tag is text. Throws if raw is not that type. */
    public static Object untag(String t, Object raw) {
        switch (t) {
            case "set": {
                Set<String> s = new HashSet<>();
                for (Object o : (List<?>) raw) s.add(String.valueOf(o));
                return s;
            }
            case "b":
                if (raw instanceof Boolean) return raw;
                if ("true".equalsIgnoreCase(String.valueOf(raw))) return true;
                if ("false".equalsIgnoreCase(String.valueOf(raw))) return false;
                throw new IllegalArgumentException("not a switch: " + raw);
            case "i": return (int) number(raw);
            case "l": return (long) number(raw);
            case "f": return (float) number(raw);
            default: return String.valueOf(raw);
        }
    }

    private static double number(Object raw) {
        return raw instanceof Number ? ((Number) raw).doubleValue() : Double.parseDouble(String.valueOf(raw));
    }

    /** The tag a value is written with; text for anything else. */
    public static String tag(Object v) {
        return v instanceof Set ? "set" : v instanceof Boolean ? "b" : v instanceof Integer ? "i"
                : v instanceof Long ? "l" : v instanceof Float ? "f" : "s";
    }

    /** A fab key's value as it may come back from a file: a link only with a travelling uri (else null). */
    public static String fabLinkTravels(String key, String v) {
        if (!key.startsWith("fab_") || !v.startsWith("link:")) return v;
        String[] parts = v.substring(5).split("\\|", 2);
        return parts.length == 2 && Safe.restorableLink(parts[1]) ? v : null;
    }

    /** The widget ids of this phone's folders from their saved entries ("id" or "id:height"; null: a broken folder, skipped; no id or negative: not a widget). */
    public static List<Integer> folderWidgetIds(List<List<String>> folders) {
        List<Integer> ids = new ArrayList<>();
        for (List<String> f : folders)
            if (f != null) for (String entry : f) { int id = WidgetPages.appWidgetId(entry); if (id >= 0) ids.add(id); }
        return ids;
    }

    /** Written to a backup file: what a restore reads back, minus the old icon keys (read from an old file only). */
    public static boolean travels(String k) { return restorable(k) && !List.of(IconLook.LEGACY).contains(k); }

    private Backup() {}
}
