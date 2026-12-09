package org.ganimede.launcher;

import org.ganimede.launcher.Apps.Item;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Gestures;

import android.content.ClipData;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Handler;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.function.Consumer;

/**
 * Edit mode: long-press a favourite and its menu opens at once; moving the finger then (past the touch slop) closes
 * the menu and picks the icon up, to drop it on another favourite or the bar that appears at the top (Remove, Uninstall).
 */
final class DragDrop {
    /** What is being dragged and from where ("fav:3"). */
    static final class Drag {
        final String entry, from;
        Drag(String entry, String from) { this.entry = entry; this.from = from; }
    }

    private final Ui ui;
    private final Sheets sheets;
    private final Layout layout;
    private final Apps apps;
    private final Launcher launcher;
    private final Notices notices;
    private final Handler handler;
    private final Consumer<String> favouriteMenu;
    private final Runnable refresh;
    /** The bar at the top while dragging: Remove and Uninstall targets. */
    final LinearLayout bar;

    DragDrop(Ui ui, Sheets sheets, Layout layout, Apps apps, Launcher launcher, Notices notices, Handler handler,
             Consumer<String> favouriteMenu, Runnable refresh) {
        this.ui = ui;
        this.sheets = sheets;
        this.layout = layout;
        this.apps = apps;
        this.launcher = launcher;
        this.notices = notices;
        this.handler = handler;
        this.favouriteMenu = favouriteMenu;
        this.refresh = refresh;
        bar = buildBar();
    }

    private LinearLayout buildBar() {
        LinearLayout bar = new LinearLayout(ui.a);
        bar.setGravity(Gravity.CENTER);
        bar.setVisibility(View.GONE);
        String[][] targets = {{"remove", "close", "Remove"}, {"uninstall", "trash", "Uninstall"}};
        for (String[] t : targets) {
            TextView b = ui.plain(15, true, ui.pal().text);
            b.setTag(t[0]);
            b.setText(ui.tr(t[2]));
            b.setGravity(Gravity.CENTER);
            Glyph gl = new Glyph(t[1], ui.pal().text);
            gl.setBounds(0, 0, ui.dp(22), ui.dp(22));
            b.setCompoundDrawablesRelative(gl, null, null, null);
            b.setCompoundDrawablePadding(ui.dp(8));
            b.setPaddingRelative(ui.dp(18), ui.dp(12), ui.dp(18), ui.dp(12));
            b.setOnDragListener((v, e) -> {
                if (!(e.getLocalState() instanceof Drag)) return false;
                switch (e.getAction()) {
                    case DragEvent.ACTION_DRAG_ENTERED: v.setBackground(outline(true)); break;
                    case DragEvent.ACTION_DRAG_EXITED:
                    case DragEvent.ACTION_DRAG_ENDED: v.setBackground(null); break;
                    case DragEvent.ACTION_DROP:
                        Drag d = (Drag) e.getLocalState();
                        handler.post(() -> dropFavourite(d, (String) v.getTag()));
                        break;
                }
                return true;
            });
            bar.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.pal().sheet);
        bg.setCornerRadius(ui.dp(24));
        bar.setBackground(bg);
        return bar;
    }

    /** A drop target's look while dragging: a faint cell, brighter under the finger. */
    Drawable outline(boolean hot) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(ui.dp(18));
        g.setColor(hot ? Colors.alpha(ui.accent, 0x40) : ui.pal().faint);
        g.setStroke(Math.max(1, ui.dp(1)), hot ? ui.accent : ui.pal().line);
        return new InsetDrawable(g, ui.dp(4));
    }

    private void start(View v, String entry, String from) {
        if (ui.haptics()) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        bar.setVisibility(View.VISIBLE); // before the drag starts, so its targets hear about it
        if (v.startDragAndDrop(ClipData.newPlainText("ganimede", entry), new View.DragShadowBuilder(v), new Drag(entry, from), 0)) v.setAlpha(0.25f);
        else bar.setVisibility(View.GONE); // the system refused: no drag will end to hide it
    }

    /**
     * What a long-press on an entry does, here and in a folder's pop-up (FolderDrag): a tick, its menu, and (when a finger
     * is down to drag with) the pages and the list doesn't scroll away with it.
     */
    static void longPressed(Ui ui, View x, Runnable openMenu, boolean fingerDown) {
        if (ui.haptics()) x.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        openMenu.run();
        if (fingerDown) x.getParent().requestDisallowInterceptTouchEvent(true);
    }

    /** Long-press opens the entry's menu and arms the drag. */
    private boolean[] arm(View v, Runnable openMenu) {
        boolean[] armed = new boolean[1];
        ui.onLongPress(v, x -> {
            longPressed(ui, x, openMenu, true);
            armed[0] = true;
            return true;
        });
        return armed;
    }

    /** While a long-press menu is open and the finger still down: a move past the slop turns it into a drag. */
    private boolean afterMenu(boolean[] armed, View v, MotionEvent e, float[] down, String entry, String where) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) { armed[0] = false; return false; }
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { armed[0] = false; return false; }
        if (a != MotionEvent.ACTION_MOVE || !armed[0]) return false;
        if (!Gestures.pickedUp(e.getRawX() - down[0], e.getRawY() - down[1], ui.slop())) return true;
        armed[0] = false;
        sheets.dismissLast();
        start(v, entry, where);
        return true;
    }

    /** A favourite: long-press for its menu, then move to drag it up or down the list; slide it sideways for notifications. */
    void favourite(View row, String entry, int index) {
        String where = "fav:" + index;
        row.setTag(where);
        boolean[] armed = arm(row, () -> favouriteMenu.accept(entry));
        // Slide a favourite sideways for its notifications: an app's, a folder's apps' (254); a shortcut has none.
        Item app = entry.startsWith("f:") || entry.startsWith("s:") ? null : apps.find(entry);
        List<String> groups = app != null ? List.of(app.notifGroup)
                : entry.startsWith("f:") ? Entries.folderGroups(entry, layout, apps::find) : null;
        View.OnTouchListener swipe = groups == null ? null : notices.swipeOpens(groups);
        if (groups != null) notices.accessibleOpens(row, groups);
        float[] down = new float[2];
        //noinspection ClickableViewAccessibility: drag and swipe only (the swipe is also an accessibility action); taps reach the click listener
        row.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { down[0] = e.getRawX(); down[1] = e.getRawY(); }
            if (afterMenu(armed, v, e, down, entry, where)) return true;
            return swipe != null && swipe.onTouch(v, e);
        });
        row.setOnDragListener((v, e) -> {
            if (!(e.getLocalState() instanceof Drag) || !((Drag) e.getLocalState()).from.startsWith("fav:")) return false;
            switch (e.getAction()) {
                case DragEvent.ACTION_DRAG_ENTERED: v.setBackground(outline(true)); break;
                case DragEvent.ACTION_DRAG_EXITED: v.setBackground(null); break;
                case DragEvent.ACTION_DROP:
                    Drag d = (Drag) e.getLocalState();
                    handler.post(() -> dropFavourite(d, where));
                    break;
                case DragEvent.ACTION_DRAG_ENDED:
                    v.setBackground(null);
                    v.setAlpha(1);
                    bar.setVisibility(View.GONE);
                    break;
            }
            return true;
        });
    }

    /** Favourites: dropped on another favourite it takes that place. */
    private void dropFavourite(Drag d, String target) {
        List<String> fav = layout.favourites();
        int from = Integer.parseInt(d.from.substring(4));
        if (target.equals(d.from)) return; // back on its own place: its menu already opened on the long-press
        if (from >= fav.size() || !fav.get(from).equals(d.entry)) return;
        if (target.equals("uninstall")) {
            Item it = apps.find(d.entry);
            if (it != null) launcher.uninstall(it);
            return;
        }
        fav.remove(from);
        if (target.startsWith("fav:")) fav.add(Math.min(fav.size(), Integer.parseInt(target.substring(4))), d.entry);
        layout.saveFavourites(fav);
        refresh.run();
    }
}
