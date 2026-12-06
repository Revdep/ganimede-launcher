package org.ganimede.launcher;

import static org.ganimede.launcher.Sheets.item;

import android.app.Dialog;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;

import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.IconSet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * "Icon…" for any entry (app, folder, shortcut): every icon of the built-in set and of every installed icon pack in one searchable grid
 * (loaded in the background so it opens at once), each pack on its own, or back to the original icon.
 */
final class IconPicker {
    private final Ui ui;
    private final Sheets sheets;
    private final Handler handler;
    private final Function<String, String> entryName;
    private final Runnable refresh, reloadApps;
    private Dialog open; // the grid, so a dying screen can close it

    IconPicker(Ui ui, Sheets sheets, Handler handler, Function<String, String> entryName, Runnable refresh, Runnable reloadApps) {
        this.ui = ui;
        this.sheets = sheets;
        this.handler = handler;
        this.entryName = entryName;
        this.refresh = refresh;
        this.reloadApps = reloadApps;
    }

    /** The screen is going: the grid goes with it, or the picker count stays up and a trim never frees the 4 MB set. */
    void close() {
        if (open != null) open.dismiss();
    }

    void choose(String entry) {
        Map<String, String> packs = new LinkedHashMap<>(); // the built-in set first: it is always there (issue 081)
        packs.put(IconSet.PACK, ui.tr("Arcticons (built-in)"));
        packs.putAll(IconPacks.packs(ui.a));
        List<Sheets.Row> rows = new ArrayList<>();
        boolean picked = ui.prefs.contains(IconSet.pickedKey(entry));
        rows.add(item(picked ? "reset" : "check", ui.tr("Original icon"), () -> apply(entry, null)));
        rows.add(item(R.id.menu_icon_all_packs, "search", ui.tr("All icon packs"), () -> grid(entry, new ArrayList<>(packs.keySet()), ui.tr("All icon packs"))));
        for (Map.Entry<String, String> e : packs.entrySet())
            rows.add(item(e.getKey().equals(IconSet.PACK) ? R.id.menu_icon_builtin : View.NO_ID, "image", e.getValue(),
                    () -> grid(entry, List.of(e.getKey()), e.getValue())));
        sheets.show(ui.f("Icon for %s", entryName.apply(entry)), rows);
    }

    /** Saves the picked icon ("pack|drawable", or null for the original) and shows it everywhere at once. */
    private void apply(String entry, String pick) {
        if (pick == null) ui.prefs.edit().remove(IconSet.pickedKey(entry)).apply();
        else ui.prefs.edit().putString(IconSet.pickedKey(entry), pick).apply();
        if (entry.startsWith("f:") || entry.startsWith("s:")) refresh.run(); else reloadApps.run(); // apps cache their icon
    }

    private void grid(String entry, List<String> packs, String title) {
        LinearLayout box = new LinearLayout(ui.a);
        box.setOrientation(LinearLayout.VERTICAL);
        EditText find = new EditText(ui.dialogContext());
        find.setId(R.id.icon_picker_search);
        find.setHint(ui.tr("Search icons"));
        find.setSingleLine(true);
        // An app's own icons first; a folder's name rarely matches a drawable, so it starts with every icon.
        if (!entry.startsWith("f:")) find.setText(entryName.apply(entry).split(" ")[0].toLowerCase(Locale.ROOT));
        box.addView(find, new LinearLayout.LayoutParams(-1, -2));
        GridView grid = new GridView(ui.a);
        grid.setId(R.id.icon_picker_grid);
        grid.setNumColumns(5);
        grid.setVerticalSpacing(ui.dp(12));
        grid.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));
        box.addView(grid, new LinearLayout.LayoutParams(-1, Math.min(ui.dp(420), ui.a.getResources().getDisplayMetrics().heightPixels / 2))); // half the screen at most: landscape or split screen keep the search and Cancel in view
        List<String> all = new ArrayList<>(), shown = new ArrayList<>(); // "pack|drawable"
        LruCache<String, Drawable> loaded = new LruCache<>(240);
        int tint = Colors.lineIcon(ui.accent, ui.pal().text); // built-in ones on the dialog
        ExecutorService decoder = Executors.newSingleThreadExecutor(); // icons decoded off the main thread while the grid scrolls (issue 062)
        BaseAdapter ad = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) {
                ImageView iv = old instanceof ImageView ? (ImageView) old : null;
                if (iv == null) {
                    iv = new ImageView(ui.a);
                    // Only on a new cell: new params on a reused one drop GridView's own flags, and the cell GridView
                    // measured first is then attached without a window, unseen by accessibility (TalkBack, uiautomator).
                    iv.setLayoutParams(new AbsListView.LayoutParams(-1, ui.dp(52)));
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                }
                String k = shown.get(i);
                Drawable d = loaded.get(k);
                iv.setImageDrawable(d); // none until decoded: never a recycled cell's icon
                iv.setTag(k);
                iv.setContentDescription(k.substring(k.indexOf('|') + 1).replace('_', ' '));
                if (d == null && !decoder.isShutdown()) {
                    ImageView cell = iv;
                    decoder.execute(() -> {
                        if (!k.equals(cell.getTag())) return; // scrolled past before its turn
                        Drawable got = loaded.get(k), raw = got == null ? IconPacks.named(ui.a, k) : null;
                        if (raw != null) loaded.put(k, got = Icons.plain(raw, tint));
                        Drawable icon = got;
                        if (icon != null) handler.post(() -> { if (k.equals(cell.getTag())) cell.setImageDrawable(icon); });
                    });
                }
                return iv;
            }
        };
        grid.setAdapter(ad);
        // Tens of thousands of names ranked on every key: off the main thread, one at a time, a newer key makes the older ones give up.
        AtomicInteger searches = new AtomicInteger();
        ExecutorService searcher = Executors.newSingleThreadExecutor();
        Runnable filter = () -> {
            if (searcher.isShutdown()) return; // closed before the packs were read
            int mine = searches.incrementAndGet();
            String query = find.getText().toString();
            List<String> keys = new ArrayList<>(all);
            searcher.execute(() -> {
                if (mine != searches.get()) return;
                List<String> found = IconSet.search(keys, query);
                handler.post(() -> {
                    if (mine != searches.get()) return;
                    shown.clear();
                    shown.addAll(found);
                    ad.notifyDataSetChanged();
                });
            });
        };
        find.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { filter.run(); }
        });
        Dialog dlg = ui.ask()
                .setTitle(title).setView(box).setNegativeButton(ui.tr("Cancel"), null).create();
        grid.setOnItemClickListener((p, v, i, id) -> {
            apply(entry, shown.get(i));
            dlg.dismiss();
        });
        open = dlg;
        dlg.setOnDismissListener(d -> {
            searcher.shutdown();
            decoder.shutdownNow(); // the icons still queued are for a grid gone
        });
        dlg.show();
        new Thread(() -> {
            List<String> got = new ArrayList<>();
            for (String pack : packs) for (String n : IconPacks.packIcons(ui.a, pack)) got.add(pack + "|" + n);
            handler.post(() -> { all.addAll(got); filter.run(); });
        }).start();
    }
}
