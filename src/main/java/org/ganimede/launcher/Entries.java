package org.ganimede.launcher;

import org.ganimede.launcher.Apps.Item;
import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Badge;
import org.ganimede.launcher.core.BadgeLook;
import org.ganimede.launcher.core.Entry;
import org.ganimede.launcher.core.FavouriteRow;
import org.ganimede.launcher.core.FolderLook;
import org.ganimede.launcher.core.IconLook;
import org.ganimede.launcher.core.NotificationDiff;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Everything on a home screen is an entry: an app ("component", "component#user"), a pop-up folder ("f:id") or a
 * pinned shortcut / web app ("s:pkg|id|name"). Its name, icon (with the icon picked for it from an icon pack), badge,
 * tap and long-press live here once; rows and pop-up cells only lay the same piece out differently.
 */
final class Entries {
    /** Marks the exact square Android's launch and return animations target, including a whole folder tile. */
    static final Object LAUNCH_ICON = new Object();

    private final Ui ui;
    private final Apps apps;
    private final Layout layout;
    private final Launcher launcher;
    private final Notices notices;
    private final BiConsumer<String, View> showFolder;
    private final Consumer<String> menu;
    private final List<WeakReference<FrameLayout>> notificationViews = new ArrayList<>();

    /** An entry whose badge follows the notifications: an app (with its preview, if any) or a folder (app null). */
    private static final class NotificationView {
        final String entry;
        final Item app;
        final String name;
        final LinearLayout messages;
        final int iconDp, accent; // the size and accent (its message bubble's) it was built with: a pop-up card's, not the Home's at a refresh
        /** What this row's badge and bubble show now: a refresh redraws it only when that differs (main thread). */
        NotificationDiff.Row drawn;
        NotificationView(String entry, Item app, String name, LinearLayout messages, int iconDp, int accent) {
            this.iconDp = iconDp;
            this.accent = accent;
            this.entry = entry;
            this.app = app;
            this.name = name;
            this.messages = messages;
        }
    }

    Entries(Ui ui, Apps apps, Layout layout, Launcher launcher, Notices notices,
            BiConsumer<String, View> showFolder, Consumer<String> menu) {
        this.ui = ui;
        this.apps = apps;
        this.layout = layout;
        this.launcher = launcher;
        this.notices = notices;
        this.showFolder = showFolder;
        this.menu = menu;
    }

    /** A pinned shortcut's name ("s:pkg|id|name"). */
    static String shortcutName(String entry) {
        return Entry.shortcutName(entry);
    }

    String name(String entry) {
        Entry.Kind kind = Entry.kind(entry);
        if (kind == Entry.Kind.FOLDER) return layout.folderName(Entry.folderId(entry), ui.tr("Folder"));
        if (kind == Entry.Kind.SHORTCUT) return shortcutName(entry);
        Item it = apps.find(entry);
        return it == null ? "" : apps.label(it);
    }

    boolean exists(String entry) {
        return layout.entryExists(entry, k -> apps.find(k) != null);
    }

    /** The entry's icon at this size: an app's own (or picked) icon, a folder tile, a shortcut's icon; find: the apps known. */
    private View icon(String entry, int size, Function<String, Item> find) {
        IconLook look = ui.look;
        Entry.Kind kind = Entry.kind(entry);
        if (kind == Entry.Kind.APP) {
            Item it = find.apply(entry);
            return it == null ? null : ui.icon(it, size, look); // Apps.load already applied a picked icon
        }
        Drawable picked = IconPacks.picked(ui.a, ui.prefs, entry);
        if (picked != null) return ui.icon(picked, true, size, look);
        if (kind == Entry.Kind.FOLDER) return folderTile(ui.a, layout, find, Entry.folderId(entry), size, look, ui.fg, ui.accent);
        String[] p = Entry.shortcut(entry);
        Drawable d = p.length > 1 ? apps.shortcutIcon(p[0], p[1]) : null;
        return d != null ? ui.icon(d, false, size, look) : folderTile(ui.a, layout, apps::find, null, size, look, ui.fg, ui.accent);
    }

    /**
     * On Apps.load's thread, before the first bind: the favourite apps' and folders' icons drawn into the icon cache
     * (Icons draws there off the main thread), so the rows come in with their own icons. find: the apps read so far.
     */
    void warm(Function<String, Item> find) {
        int size = ui.dp(layout.iconSize());
        for (String entry : layout.favourites()) if (Entry.kind(entry) != Entry.Kind.SHORTCUT) icon(entry, size, find); // a shortcut's icon is asked of the system at the bind
    }

    /** A folder's icon: a soft tile with the first four apps inside, two by two, in the look of the page it is on (or a folder mark). */
    static View folderTile(Context a, Layout layout, Function<String, Item> find, String id, int size, IconLook look, int fg, int accent) {
        LinearLayout g = new LinearLayout(a);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setGravity(Gravity.CENTER);
        int pad = size / 12, mini = (size - pad * 3) / 2;
        g.setPadding(pad, pad, pad, pad);
        g.setBackground(Icons.softTile(size));
        List<Item> inside = new ArrayList<>();
        for (String k : id == null ? List.<String>of() : layout.folderApps(id)) {
            Item it = find.apply(k);
            if (it != null) inside.add(it);
            if (inside.size() == 4) break;
        }
        if (inside.isEmpty()) g.setBackground(Icons.markedTile(id == null ? "link" : "folder", size, fg));
        for (int r = 0; r < 2 && r * 2 < inside.size(); r++) {
            LinearLayout line = new LinearLayout(a);
            for (int k = r * 2; k < Math.min(inside.size(), r * 2 + 2); k++) {
                ImageView iv = new ImageView(a);
                Item it = inside.get(k); // drawn in the look of the page the tile is on, the tile as its plate
                Icons.apply(iv, it.icon, it.fromPack, it, look.inFolder(), fg, accent, mini);
                LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(mini, mini);
                if (k % 2 == 1) ml.setMarginStart(pad);
                line.addView(iv, ml);
            }
            LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-2, -2);
            if (r == 1) ll.topMargin = pad;
            g.addView(line, ll);
        }
        return g;
    }

    /** Opens an entry: an app from its icon (so it can close back onto it), a folder's pop-up, a shortcut. */
    void open(String entry, View from) {
        Entry.Kind kind = Entry.kind(entry);
        if (kind == Entry.Kind.FOLDER) { showFolder.accept(Entry.folderId(entry), from); return; }
        if (kind == Entry.Kind.SHORTCUT) { launcher.openShortcut(entry, from); return; }
        Item it = apps.find(entry);
        if (it != null) launcher.launch(it, from);
    }

    /**
     * One entry as a view: icon with its unread count, the name (beside it in a row, under it in a pop-up's cell), the
     * newest message under the name in a row (preview); tap opens it, long-press its menu.
     */
    private View view(String entry, boolean big, boolean label, boolean preview) {
        return view(entry, false, big, label, preview, 0, 0, 0);
    }

    private View view(String entry, boolean vertical, boolean big, boolean label, boolean preview,
            int iconDp, float labelBase, int gapDp) { // 0 = the usual size, label size or gap
        boolean app = Entry.kind(entry) == Entry.Kind.APP;
        Item it = app ? apps.find(entry) : null;
        if (app && it == null) return null;
        int iconDpNow = iconDp > 0 ? iconDp : layout.iconSize();
        int size = ui.dp(iconDpNow);
        View icon = icon(entry, size, apps::find);
        if (icon == null) return null;
        icon.setTag(LAUNCH_ICON);
        icon.setId(R.id.entry_icon);
        int count = count(entry, it, layout, apps::find);
        FrameLayout iconBox = iconBox(icon, size, vertical);
        addBadge(iconBox, count, iconDpNow, ui.badge);
        String name = name(entry);
        LinearLayout v = frame(ui, iconBox, label ? name : null, vertical, big, iconDpNow, labelBase, gapDp);
        LinearLayout messages = null;
        StatusBarNotification sbn = count > 0 && it != null ? NotifService.latest(it.notifGroup) : null;
        if (preview && it != null && !vertical && v.getChildCount() > 1) { // a folder's count has no message of its own to preview
            LinearLayout col = (LinearLayout) v.getChildAt(1); // under the name
            if (sbn != null) col.addView(notices.bubble(sbn, it, count, ui.accent));
            messages = col;
        }
        if (it != null || entry.startsWith("f:")) { // tracked even before the listener binds: onResume no longer rebuilds, the callback's refresh must reach it
            NotificationView row = new NotificationView(entry, it, name, messages, iconDpNow, ui.accent);
            row.drawn = shown(count, sbn);
            iconBox.setTag(row);
            notificationViews.removeIf(r -> r.get() == null); // views of earlier rebuilds, collected: the list stays as long as the live ones
            notificationViews.add(new WeakReference<>(iconBox));
        }
        v.setTag(R.id.entry_key, entry);
        v.setContentDescription(described(name, count));
        v.setOnClickListener(x -> open(entry, x));
        ui.onLongPress(v, x -> { menu.accept(entry); return true; });
        return v;
    }

    /**
     * An entry's layout: {@code iconBox}, then {@code name} (null: none) beside it in a row, with a column under the name for
     * the newest message (the entry's second child), or under it in a pop-up's cell ({@code vertical}).
     */
    private static LinearLayout frame(Ui ui, FrameLayout iconBox, String name, boolean vertical, boolean big,
            int iconDpNow, float labelBase, int gapDp) {
        int reach = ui.dp(Badge.OVERHANG_DP);
        LinearLayout v = new LinearLayout(ui.a);
        v.addView(iconBox);
        TextView nameView = null;
        if (name != null) {
            nameView = vertical ? new TextView(ui.a) : ui.text(ui.labelSp(labelBase > 0 ? labelBase : big ? 22 : FolderLook.LABEL_SP), big);
            nameView.setId(R.id.entry_label);
            if (vertical) { // a grid name wraps once, between whole words (no hyphenation: API 26-28's default), then ends in an ellipsis
                nameView.setMaxLines(2);
                nameView.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
            } else nameView.setSingleLine(true);
            nameView.setEllipsize(TextUtils.TruncateAt.END);
            nameView.setText(name);
        }
        if (vertical) { // a pop-up cell: icon over its name
            v.setOrientation(LinearLayout.VERTICAL);
            v.setGravity(Gravity.CENTER);
            v.setMinimumHeight(ui.dp(Bricks.TARGET)); // a touch target, names or not
            v.setPaddingRelative(ui.dp(2), ui.dp(6), ui.dp(2), ui.dp(6));
            if (nameView != null) {
                nameView.setTextSize(ui.labelSp(labelBase));
                nameView.setTextColor(ui.fg);
                nameView.setTypeface(ui.face);
                if (ui.light()) nameView.setShadowLayer(ui.dp(3), 0, ui.dp(1), 0x99000000);
                nameView.setGravity(Gravity.CENTER);
                nameView.setPaddingRelative(0, ui.dp(gapDp > 0 ? gapDp : 7), 0, 0);
                v.addView(nameView, new LinearLayout.LayoutParams(-1, -2));
            }
        } else { // a row: icon, then the name, with the newest message under it
            v.setGravity(Gravity.CENTER_VERTICAL);
            int spaceDp = big ? ui.prefs.getInt("fav_gap", 8) : 7; // favourites: the spacing chosen in Settings
            // The row is as tall as the Settings preview's (FavouriteRow); the 48 dp touch target is RowTargets', but a drawer row keeps it as height.
            int rowDp = FavouriteRow.rowHeightDp(iconDpNow, spaceDp);
            v.setMinimumHeight(ui.dp(big ? rowDp : Bricks.target(rowDp)));
            // The spacing is room around the content, names or not; the badge's room above the icon is part of it.
            if (big) v.setPadding(0, ui.dp(FavouriteRow.topPaddingDp(spaceDp)), 0, ui.dp(spaceDp));
            if (nameView != null || !big) { // a small row is a pop-up's: its messages stay without the name (197); hide_labels takes a big row's
                LinearLayout col = new LinearLayout(ui.a);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPaddingRelative(ui.dp(big ? 14 : 8), reach, 0, 0); // the name keeps the icon's centre line, the box's room above it counted
                if (nameView != null) col.addView(nameView);
                v.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
            }
        }
        return v;
    }

    /** Updates only the unread badge and newest-message preview of every live app entry. */
    void refreshNotifications() {
        if (!NotifService.link.connected()) {
            Log.i("Ganimede", "badges not shown: listener not connected"); // the e2e suite reads the badge lines (09-notices)
            notificationViews.clear();
            return;
        }
        // Each entry read once; only the rows whose count or newest message differ from what that row drew are redrawn.
        Map<String, NotificationDiff.Row> now = new HashMap<>();
        Map<String, StatusBarNotification> latestOf = new HashMap<>();
        for (Iterator<WeakReference<FrameLayout>> it = notificationViews.iterator(); it.hasNext(); ) {
            FrameLayout iconBox = it.next().get();
            if (iconBox == null) { it.remove(); continue; }
            NotificationView row = (NotificationView) iconBox.getTag();
            if (now.containsKey(row.entry)) continue;
            int count = count(row.entry, row.app, layout, apps::find);
            StatusBarNotification latest = count > 0 && row.app != null ? NotifService.latest(row.app.notifGroup) : null;
            if (latest != null) latestOf.put(row.entry, latest);
            now.put(row.entry, shown(count, latest));
        }
        int shown = 0;
        for (WeakReference<FrameLayout> ref : notificationViews) {
            FrameLayout iconBox = ref.get();
            if (iconBox == null) continue;
            NotificationView row = (NotificationView) iconBox.getTag();
            NotificationDiff.Row show = now.get(row.entry);
            int count = show.count();
            if (count > 0) shown++;
            if (!NotificationDiff.redraws(row.drawn, show)) continue;
            row.drawn = show;
            if (iconBox.getChildCount() > 1) iconBox.removeViews(1, iconBox.getChildCount() - 1);
            addBadge(iconBox, count, row.iconDp, ui.badge);
            ((View) iconBox.getParent()).setContentDescription(described(row.name, count));
            if (row.messages == null) continue;
            int name = row.messages.findViewById(R.id.entry_label) != null ? 1 : 0; // a pop-up row may have none (197)
            row.messages.removeViews(name, row.messages.getChildCount() - name);
            StatusBarNotification latest = latestOf.get(row.entry);
            if (latest != null) row.messages.addView(notices.bubble(latest, row.app, count, row.accent));
        }
        Log.i("Ganimede", "badges shown " + shown);
    }

    /** What a row shows for a count and its newest notification (null: none), as compared by NotificationDiff. */
    private static NotificationDiff.Row shown(int count, StatusBarNotification latest) {
        return new NotificationDiff.Row(count, latest == null ? null : latest.getKey() + '@' + latest.getPostTime());
    }

    /** An entry's unread count: an app's own, a folder's the sum of its apps' (Badge.sum), a shortcut none. */
    static int count(String entry, Item app, Layout layout, Function<String, Item> find) {
        if (app != null) return NotifService.count(app.notifGroup);
        if (!entry.startsWith("f:")) return 0;
        return Badge.sum(folderGroups(entry, layout, find), NotifService::count);
    }

    /** A folder's notification groups, one per entry in it (null: a shortcut, no app): its badge and its panel (issue 254). */
    static List<String> folderGroups(String folder, Layout layout, Function<String, Item> find) {
        List<String> groups = new ArrayList<>();
        for (String k : layout.folderApps(folder.substring(2))) {
            Item in = find.apply(k);
            groups.add(in == null ? null : in.notifGroup);
        }
        return groups;
    }

    /** What TalkBack reads for an entry: its name, then the unread count the badge shows. */
    private String described(String name, int count) {
        return count == 0 ? name : count == 1 ? ui.f("%s, 1 notification", name) : ui.f("%s, %d notifications", name, count);
    }

    /** The icon and its badge room, shared with the Settings preview. */
    static FrameLayout iconBox(View icon, int size, boolean vertical) {
        float dp = icon.getResources().getDisplayMetrics().density;
        int reach = Math.round(Badge.OVERHANG_DP * dp), inset = Math.round(2 * dp);
        FrameLayout box = new FrameLayout(icon.getContext());
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(size, size,
                Gravity.TOP | (vertical ? Gravity.CENTER_HORIZONTAL : Gravity.START));
        at.topMargin = reach;
        if (!vertical) at.setMarginStart(inset);
        box.addView(icon, at);
        box.setLayoutParams(new LinearLayout.LayoutParams(size + (vertical ? 2 * reach : inset + reach),
                size + reach + (vertical ? 0 : Math.round(FavouriteRow.CELL_EXTRA_DP * dp))));
        return box;
    }

    /** The unread badge in that look on the icon's top corner, inside its box (the box has room for it, so no cell or row around it can cut it); none at 0. */
    static void addBadge(FrameLayout iconBox, int count, int iconDp, BadgeLook look) {
        String text = Badge.text(count);
        if (text == null) return;
        float dp = iconBox.getResources().getDisplayMetrics().density;
        int heightDp = Badge.heightDp(iconDp), height = Math.round(heightDp * dp);
        TextView badge = new TextView(iconBox.getContext());
        badge.setId(R.id.entry_badge);
        badge.setText(text);
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, heightDp * 0.6f); // dp keeps "99+" inside the proportional pill at any font scale
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        int fill = look.fill(count);
        badge.setTextColor(look.textOn(fill));
        badge.setGravity(Gravity.CENTER);
        badge.setSingleLine(true); // "99+" never wraps, even at a large font
        badge.setIncludeFontPadding(false);
        GradientDrawable bubble = new GradientDrawable(); // only a fill, no edge (issue 161)
        bubble.setCornerRadii(look.corners(height, Ui.rtl(iconBox.getContext())));
        bubble.setColor(fill);
        badge.setBackground(bubble);
        badge.setMinWidth(height);
        int padding = Math.round(heightDp * 0.25f * dp);
        badge.setPaddingRelative(padding, 0, padding, 0);
        iconBox.addView(badge, new FrameLayout.LayoutParams(-2, height, Gravity.TOP | Gravity.END));
    }

    private boolean hideLabels() {
        return ui.prefs.getBoolean("hide_labels", false);
    }

    /** A row of the app list, a folder or the suggestions (List mode): no swipe there, so always with its preview. */
    View appRow(Item it, boolean big) {
        View row = view(it.key, big, !(big && hideLabels()), true);
        if (row != null) row.setId(R.id.app_entry);
        return row;
    }

    /** A favourite's row: its preview only if chosen in Settings; a swipe on it shows the messages (DragDrop). */
    View favouriteRow(Item it) {
        View row = view(it.key, true, !hideLabels(), ui.prefs.getBoolean("notif_preview", false));
        row.setId(R.id.favourite_row);
        return row;
    }

    View folderRow(String id, boolean big) {
        View row = view("f:" + id, big, !(big && hideLabels()), true);
        row.setId(R.id.folder_row);
        return row;
    }

    View shortcutRow(String entry) {
        return view(entry, true, !hideLabels(), true);
    }

    /**
     * A row of a one-column folder pop-up, an app or a shortcut alike: an {@code iconDp} icon, its {@code labelBase} sp name
     * (times the label-size setting; 0: no name) and newest message.
     */
    View row(String entry, int iconDp, float labelBase) {
        return view(entry, false, false, labelBase > 0, true, iconDp, labelBase, 0);
    }

    /**
     * A pop-up's entry as card() draws it, a cell or a one-column row, with a plain {@code iconDp} tile for its icon, no badge
     * and a one-line {@code labelBase} sp name (0: none): what the Rows step measures and the folders' sheet shows (Settings).
     */
    static View sample(Ui ui, boolean cell, int iconDp, float labelBase, int gapDp) {
        View icon = new View(ui.a);
        icon.setBackground(Icons.softTile(ui.dp(iconDp)));
        return frame(ui, iconBox(icon, ui.dp(iconDp), cell), labelBase > 0 ? "App" : null, cell, false, iconDp, labelBase, gapDp);
    }

    /** A small cell (a folder pop-up's): an {@code iconDp} icon, a {@code labelBase} sp name (as row's), {@code gapDp} between. */
    View cell(String entry, int iconDp, float labelBase, int gapDp) {
        return view(entry, true, false, labelBase > 0, true, iconDp, labelBase, gapDp);
    }
}
