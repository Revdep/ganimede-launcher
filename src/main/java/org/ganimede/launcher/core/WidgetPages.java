package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The widget pages stored in {@code stack}; height 0 means the provider's natural height. */
public final class WidgetPages {
    public static final String BACKGROUND_KEY = "panel_bg", ALPHA_KEY = "panel_alpha";
    public static final int HANDLE_STEP_DP = 4, HANDLE_MIN_DP = 48;

    /** A shown page can be part of a spilled saved page: replace only its own slots, preserving heights. */
    public static List<List<Widget>> reorderShownPage(List<List<Widget>> saved, List<Widget> before, List<Widget> after) {
        Set<String> visible = new java.util.HashSet<>(ids(List.of(before)));
        List<List<Widget>> out = copy(saved);
        int next = 0;
        for (List<Widget> page : out) for (int i = 0; i < page.size(); i++)
            if (visible.contains(page.get(i).id)) page.set(i, after.get(next++));
        return out;
    }

    /**
     * Reorders within the source's page. dropY is relative to the page content;
     * insertion compares it with the other widgets' midpoints at their current positions, before removing the source.
     */
    public static List<List<Widget>> reorderAt(List<List<Widget>> pages, String id, int dropY,
                                              Map<String, Integer> naturalHeights) {
        List<List<Widget>> out = copy(pages);
        for (List<Widget> page : out) {
            Widget source = null;
            for (Widget widget : page) if (widget.id.equals(id)) { source = widget; break; }
            if (source == null) continue;
            long top = 0;
            int slot = 0;
            for (Widget widget : page) {
                int height = heightOf(widget, naturalHeights);
                if (widget != source && 2L * dropY >= 2 * top + height) slot++;
                top += height;
            }
            page.remove(source);
            page.add(slot, source);
            break;
        }
        return out;
    }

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

    /** The app widget id of a stored widget ("id" or "id:height"), or -1 when the text isn't one. */
    public static int appWidgetId(String stored) {
        if (stored == null) return -1;
        int colon = stored.indexOf(':');
        try { return Integer.parseInt((colon < 0 ? stored : stored.substring(0, colon)).trim()); }
        catch (NumberFormatException e) { return -1; }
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
        if (fits(out.get(page), widget, naturalHeights, capacity)) out.get(page).add(widget);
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

    /**
     * The handle's height: the finger's {@code requested} dp on a 4 dp step, never under the handle's own 48 dp, and no
     * lower than the page bottom. With less than 48 dp free it stays 48 so the handle can be pressed; the display then
     * moves the widget whole to its own page ({@link #spill}), so nothing is ever cut.
     */
    public static int handleHeight(int requested, int others, int capacity) {
        int bottom = Math.max(HANDLE_MIN_DP, capacity - others);
        return Math.min(bottom, Math.max(HANDLE_MIN_DP, Snap.grid(requested, HANDLE_STEP_DP)));
    }

    /** Whether the target is a stack page ("stack", "stack:N", even damaged) rather than a folder or the button. */
    public static boolean isStack(String target) {
        return target != null && (target.equals("stack") || target.startsWith("stack:"));
    }

    /** The height a widget is drawn at: its own, but never more than the page; capacity 0 (not laid out) changes nothing. */
    public static int shownHeight(int height, int capacity) {
        return capacity > 0 ? Math.min(height, capacity) : height;
    }

    /** The widgets whose id is in {@code present}, in order; a page left empty goes. */
    public static List<List<Widget>> keepOnly(List<List<Widget>> pages, Set<String> present) {
        List<List<Widget>> out = copy(pages);
        for (List<Widget> page : out) page.removeIf(widget -> !present.contains(widget.id));
        out.removeIf(List::isEmpty);
        return out;
    }

    /** Index in the displayed pages (from {@link #spill}) of the page holding the widget, or -1. */
    public static int shownPageOf(List<List<Widget>> shown, String id) {
        if (id == null || shown == null) return -1;
        for (int page = 0; page < shown.size(); page++) for (Widget widget : shown.get(page))
            if (widget.id.equals(id)) return page;
        return -1;
    }

    /**
     * Moves a widget, with its height, to the next (direction +1) or previous (-1) saved page when it fits there,
     * else into a new page right after (+1) or right before (-1) its own. A page emptied by the move goes; the first
     * page has no previous one.
     */
    public static List<List<Widget>> moveToNeighbour(List<List<Widget>> pages, String id, int direction,
                                                      Map<String, Integer> naturalHeights, int capacity) {
        List<List<Widget>> out = copy(pages);
        if (id == null || (direction != 1 && direction != -1)) return out;
        for (int page = 0; page < out.size(); page++) {
            List<Widget> widgets = out.get(page);
            for (int at = 0; at < widgets.size(); at++) if (widgets.get(at).id.equals(id)) {
                int target = page + direction;
                if (target < 0) return out;
                Widget moved = widgets.remove(at);
                if (target < out.size() && fits(out.get(target), moved, naturalHeights, capacity)) out.get(target).add(moved);
                else out.add(direction > 0 ? target : page, new ArrayList<>(List.of(moved)));
                out.removeIf(List::isEmpty);
                return out;
            }
        }
        return out;
    }

    /** The height a widget takes: its chosen one, else its natural one (0 when unknown). */
    public static int heightOf(Widget widget, Map<String, Integer> naturalHeights) {
        Integer natural = naturalHeights == null ? null : naturalHeights.get(widget.id);
        return widget.height > 0 ? widget.height : Math.max(0, natural == null ? 0 : natural);
    }

    private static boolean fits(List<Widget> page, Widget widget, Map<String, Integer> naturalHeights, int capacity) {
        long used = heightOf(widget, naturalHeights);
        for (Widget present : page) used += heightOf(present, naturalHeights);
        return capacity > 0 && used <= capacity;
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
                int height = heightOf(widget, naturalHeights);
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

    /** All ids in stored page order. */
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

    /** A move's outcome: the source and the destination stored again. */
    public record Moved(String from, String to) { }

    /**
     * The widget {@code id}, with its height, out of {@code from} and first into {@code to} (stored pages: the panel's, or a
     * folder's as one page). A page it leaves empty goes; one already in {@code to} (a write cut short) is there once; one no
     * longer in {@code from} is not moved: empty, nothing to write and nothing to say.
     */
    public static Optional<Moved> moved(String from, String to, String id) {
        List<List<Widget>> source = parse(from), target = parse(to);
        Widget moved = null;
        for (List<Widget> page : source) for (Widget widget : page) if (widget.id.equals(id)) moved = widget;
        if (moved == null) return Optional.empty();
        target = remove(target, id);
        if (target.isEmpty()) target.add(new ArrayList<>());
        target.get(0).add(0, moved);
        return Optional.of(new Moved(serialize(remove(source, id)), serialize(target)));
    }

    private WidgetPages() {}
}
