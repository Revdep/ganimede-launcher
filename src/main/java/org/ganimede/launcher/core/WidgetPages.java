package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The widget pages stored in {@code stack}; height 0 means the provider's natural height. */
public final class WidgetPages {
    public static final String BACKGROUND_KEY = "panel_bg", ALPHA_KEY = "panel_alpha";
    public static final int HANDLE_STEP_DP = 4;

    public static final class Widget {
        public final String id;
        public final int height;

        private Widget(String id, int height) {
            this.id = id;
            this.height = height;
        }
    }

    /** Reads comma-separated widgets, pipe-separated pages, and an optional {@code :height} on each widget. */
    public static List<List<Widget>> parse(String stored) {
        List<List<Widget>> pages = new ArrayList<>();
        if (stored == null || stored.isEmpty()) return pages;
        for (String savedPage : stored.split("\\|", -1)) {
            List<Widget> page = new ArrayList<>();
            for (String savedWidget : savedPage.split(",", -1)) {
                Widget widget = parseWidget(savedWidget);
                if (widget != null) page.add(widget);
            }
            if (!page.isEmpty()) pages.add(page);
        }
        return pages;
    }

    /** Writes the canonical stored form, omitting empty pages and pieces. */
    public static String serialize(List<List<Widget>> pages) {
        List<String> savedPages = new ArrayList<>();
        if (pages == null) return "";
        for (List<Widget> page : pages) {
            List<String> savedWidgets = new ArrayList<>();
            if (page != null) for (Widget widget : page) if (widget != null && !widget.id.isEmpty())
                savedWidgets.add(widget.id + (widget.height > 0 ? ":" + widget.height : ""));
            if (!savedWidgets.isEmpty()) savedPages.add(String.join(",", savedWidgets));
        }
        return String.join("|", savedPages);
    }

    /** Zero-based stack page named by the target, or -1 when the target is a folder. */
    public static int pageOf(String target) {
        if ("stack".equals(target)) return 0;
        if (target == null || !target.startsWith("stack:")) return -1;
        try {
            int page = Integer.parseInt(target.substring(6));
            return page > 0 ? page - 1 : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Adds a natural-height widget to a page; a page no longer present becomes the new last page. */
    public static List<List<Widget>> add(List<List<Widget>> pages, int page, String id) {
        List<List<Widget>> out = copy(pages);
        if (page < 0 || id == null || id.trim().isEmpty()) return out;
        Widget widget = new Widget(id.trim(), 0);
        if (out.isEmpty() || page >= out.size()) out.add(new ArrayList<>(List.of(widget)));
        else out.get(page).add(widget);
        return out;
    }

    /**
     * Adds a natural-height widget to the requested saved page when it fits. Otherwise a saved page containing only
     * that widget is inserted immediately afterwards. A page no longer present becomes the new last page.
     */
    public static List<List<Widget>> add(List<List<Widget>> pages, int page, String id,
                                         Map<String, Integer> naturalHeights, int capacity) {
        List<List<Widget>> out = copy(pages);
        if (page < 0 || id == null || id.trim().isEmpty()) return out;
        Widget widget = new Widget(id.trim(), 0);
        if (out.isEmpty() || page >= out.size()) {
            out.add(new ArrayList<>(List.of(widget)));
            return out;
        }
        long used = 0;
        for (Widget present : out.get(page)) {
            Integer natural = naturalHeights == null ? null : naturalHeights.get(present.id);
            used += present.height > 0 ? present.height : Math.max(0, natural == null ? 0 : natural);
        }
        Integer natural = naturalHeights == null ? null : naturalHeights.get(widget.id);
        int height = Math.max(0, natural == null ? 0 : natural);
        if (capacity > 0 && used + height <= capacity) out.get(page).add(widget);
        else out.add(page + 1, new ArrayList<>(List.of(widget)));
        return out;
    }

    /** Removes a widget and any page left empty by the removal. */
    public static List<List<Widget>> remove(List<List<Widget>> pages, String id) {
        List<List<Widget>> out = copy(pages);
        if (id == null) return out;
        for (List<Widget> page : out) page.removeIf(widget -> widget.id.equals(id));
        out.removeIf(List::isEmpty);
        return out;
    }

    /** Moves a widget, with its chosen height, into a new page immediately after its current page. */
    public static List<List<Widget>> moveToNewPage(List<List<Widget>> pages, String id) {
        List<List<Widget>> out = copy(pages);
        if (id == null) return out;
        for (int page = 0; page < out.size(); page++) {
            List<Widget> widgets = out.get(page);
            for (int at = 0; at < widgets.size(); at++) if (widgets.get(at).id.equals(id)) {
                Widget moved = widgets.remove(at);
                int destination = page + 1;
                if (widgets.isEmpty()) { out.remove(page); destination--; }
                out.add(destination, new ArrayList<>(List.of(moved)));
                return out;
            }
        }
        return out;
    }

    /** Gives a widget the height chosen with its handle; 0 returns it to its natural height. */
    public static List<List<Widget>> resize(List<List<Widget>> pages, String id, int height) {
        List<List<Widget>> out = copy(pages);
        for (List<Widget> page : out) for (int at = 0; at < page.size(); at++) if (page.get(at).id.equals(id))
            page.set(at, new Widget(id, Math.max(0, height)));
        return out;
    }

    /** The handle's height: the finger's {@code requested} dp on a 4 dp step, one step at least, and no lower than the page bottom. */
    public static int handleHeight(int requested, int others, int capacity) {
        int bottom = Math.max(HANDLE_STEP_DP, capacity - others);
        return Math.min(bottom, Math.max(HANDLE_STEP_DP, Snap.grid(requested, HANDLE_STEP_DP)));
    }

    /**
     * Pages to display at this capacity. Saved page boundaries stay boundaries; overflowing widgets move whole into
     * following display-only pages. A widget taller than the capacity occupies a page by itself.
     */
    public static List<List<Widget>> spill(List<List<Widget>> pages, Map<String, Integer> naturalHeights, int capacity) {
        List<List<Widget>> shown = new ArrayList<>();
        for (List<Widget> saved : copy(pages)) {
            List<Widget> page = new ArrayList<>();
            long used = 0;
            for (Widget widget : saved) {
                Integer natural = naturalHeights == null ? null : naturalHeights.get(widget.id);
                int height = widget.height > 0 ? widget.height : Math.max(0, natural == null ? 0 : natural);
                if (!page.isEmpty() && (capacity <= 0 || used + height > capacity)) {
                    shown.add(page);
                    page = new ArrayList<>();
                    used = 0;
                }
                page.add(widget);
                used += height;
            }
            if (!page.isEmpty()) shown.add(page);
        }
        return shown;
    }

    /** All ids in stored page order, for callers that do not draw pages yet. */
    public static List<String> ids(List<List<Widget>> pages) {
        List<String> ids = new ArrayList<>();
        for (List<Widget> page : copy(pages)) for (Widget widget : page) ids.add(widget.id);
        return ids;
    }

    private static Widget parseWidget(String stored) {
        String piece = stored == null ? "" : stored.trim();
        if (piece.isEmpty()) return null;
        int colon = piece.indexOf(':');
        String id = (colon < 0 ? piece : piece.substring(0, colon)).trim();
        if (id.isEmpty()) return null;
        int height = 0;
        if (colon >= 0) try {
            height = Integer.parseInt(piece.substring(colon + 1).trim());
            if (height < 1) height = 0;
        } catch (NumberFormatException ignored) {
            // A valid id with a damaged height still has its natural height.
        }
        return new Widget(id, height);
    }

    private static List<List<Widget>> copy(List<List<Widget>> pages) {
        List<List<Widget>> out = new ArrayList<>();
        if (pages != null) for (List<Widget> page : pages) if (page != null && !page.isEmpty())
            out.add(new ArrayList<>(page));
        return out;
    }

    private WidgetPages() {}
}
