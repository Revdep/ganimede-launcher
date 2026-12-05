package org.ganimede.launcher;

import org.ganimede.launcher.core.IconSet;
import static org.ganimede.launcher.Sheets.item;

import org.ganimede.launcher.Apps.Item;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Favourites;
import org.ganimede.launcher.core.FolderLook;
import org.ganimede.launcher.core.FolderLook.Knob;
import org.ganimede.launcher.core.FolderOrder;

import android.app.Dialog;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowMetrics;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToDoubleBiFunction;
import java.util.stream.IntStream;

/** Pop-up folders: creating one, putting things in, its menu, and the pop-up itself (its widgets, then its apps). */
final class Folders {
    private static final String BG = FolderLook.BG, ALPHA = Knob.OPACITY.key, COLUMNS = Knob.COLUMNS.key, ICON = Knob.ICON.key;

    private final Ui ui;
    private final Sheets sheets;
    private final Layout layout;
    private final Apps apps;
    private final Entries entries;
    private final Widgets widgets;
    private final IconPicker icons;
    private final Runnable refresh;
    /** The long-press menu of an entry inside a folder: (entry, folder id). */
    private final BiConsumer<String, String> entryMenu;
    private Motion popup;          // the pop-up last opened
    private FrameLayout popupRoot; // its root, whose card is made again by a rebuild (the list keeps its scroll position)
    private String popupId;        // its folder
    private Set<String> popupLook; // what it shows of each entry (see looks)
    private int popupIcon;         // its icons' size in dp, kept by a rebuild as the window keeps its width
    private FolderDrag popupDrag;  // its icons' touch handling: no rebuild under a finger

    Folders(Ui ui, Sheets sheets, Layout layout, Apps apps, Entries entries, Widgets widgets,
            IconPicker icons, Runnable refresh, BiConsumer<String, String> entryMenu) {
        this.ui = ui;
        this.sheets = sheets;
        this.layout = layout;
        this.apps = apps;
        this.entries = entries;
        this.widgets = widgets;
        this.icons = icons;
        this.refresh = refresh;
        this.entryMenu = entryMenu;
    }

    /** "Remove from this folder" in an entry's menu: out of the folder; the open pop-up follows (reshowIfChanged). */
    void remove(String id, String entry) {
        if (layout.editFolder(id, "apps", a -> { a.remove(entry); return a; })) refresh.run();
    }

    /** A folder's widget offers "Remove widget": its long-press menu (as an entry's) and a TalkBack action. */
    private void removable(View v, String id, String widget) {
        ui.onLongPress(v, x -> {
            sheets.show(ui.tr("Widget"), List.of(item(R.id.menu_remove_widget, "close", ui.tr("Remove widget"), () -> removeWidget(id, widget))));
            return true;
        });
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_remove_widget, ui.tr("Remove widget")));
            }

            @Override public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action != R.id.action_remove_widget) return super.performAccessibilityAction(host, action, args);
                removeWidget(id, widget);
                return true;
            }
        });
    }

    /** Once confirmed: out of the folder and freed at the host; the open pop-up follows (reshowIfChanged). */
    private void removeWidget(String id, String widget) {
        ui.confirmRemove(ui.tr("Remove this widget from the pop-up?"), () -> {
            if (!layout.editFolder(id, "widgets", w -> FolderOrder.withoutWidget(w, widget))) return;
            widgets.delete(widget);
            refresh.run();
        });
    }

    /**
     * What a pop-up draws (FolderOrder.looks). An app's icon is the one its Item was made with (Item.picked and
     * Item.installed): a newly picked icon or an update of that app counts once Apps.load has made the new Item, and
     * other apps' updates change nothing here. A shortcut draws its picked icon straight from the setting.
     */
    private Set<String> looks(String id) {
        JSONObject f = layout.folder(id);
        Set<String> out = new HashSet<>(FolderOrder.looks(Layout.strings(f.optJSONArray("apps")), Layout.strings(f.optJSONArray("widgets")), entries::name, k -> {
            if (k.startsWith("s:")) return ui.prefs.getString(IconSet.pickedKey(k), "");
            Item it = apps.find(k);
            return it == null ? null : FolderOrder.drawnIcon(it.picked, it.installed);
        }));
        out.add("background " + look(f).color()); // a day/night change of the system repaints an open pop-up
        return out;
    }

    /**
     * After any change (MainActivity.refreshAll) and whenever the open pop-up comes back in front (a menu, dialog or
     * other app on top closed): if its entries now look different (an entry taken out or uninstalled, renamed, a new icon) it
     * is built again. A reorder alone changes nothing here, the pop-up already shows it; an open menu or dialog is
     * waited for, so the new pop-up never covers it, and so is a finger on an icon (FolderDrag calls back once it
     * lifts).
     * The entry TalkBack was on keeps its focus.
     */
    void reshowIfChanged() {
        if (popup == null || !popup.isShowing() || popup.closing()) return; // closing: tapped away, or an app opening
        if (!popup.getWindow().getDecorView().hasWindowFocus()) return;
        if (popupDrag.busy() || looks(popupId).equals(popupLook)) return;
        String focused = popupDrag.focused();
        int scrolled = scroll(popupRoot).getScrollY();
        FrameLayout root = popupRoot; // the same window: only what it holds is made again
        // first: removing the card under a lifting finger sends its icon ACTION_CANCEL, whose FolderDrag.lifted calls back
        // here; seeing the new look it returns, instead of adding a second card
        popupLook = looks(popupId);
        release(root);
        root.addView(card(popupId, popupIcon, new Dialog[]{popup}, popupId.equals("button")), new FrameLayout.LayoutParams(-1, -2));
        ScrollView scroller = scroll(root);
        scroller.post(() -> scroller.scrollTo(0, scrolled));
        if (focused != null) popupDrag.focus(focused);
    }

    private void save(String id, JSONObject f) {
        layout.saveFolder(id, f);
        refresh.run();
    }

    private String defaultName(String id) {
        return id.equals("button") ? ui.tr("Ganimede button") : ui.tr("Folder");
    }

    /** The title; the button's pop-up drops the default name older builds saved for it ("Quick button"). */
    private String name(String id, JSONObject f) {
        String n = FolderOrder.title(id, f.optString("name", ""));
        return n.isEmpty() ? defaultName(id) : n;
    }

    /**
     * New folder: a name, then "add apps now?", and if yes the list of every app with check boxes.
     * firstItem: an app or shortcut to put in. favourite: it lands on the favourites (made from there or the home menu), else only in the list.
     */
    void create(String firstItem, boolean favourite) {
        EditText input = new EditText(ui.dialogContext());
        input.setId(R.id.ask_input);
        input.setHint(ui.tr("Folder name"));
        input.setSingleLine(true);
        ui.ask()
                .setTitle(ui.tr("Create pop-up folder"))
                .setView(input)
                .setPositiveButton(ui.tr("Create"), (d, w) -> {
                    String typed = input.getText().toString().trim(), name = typed.isEmpty() ? ui.tr("Folder") : typed;
                    String id = layout.newFolder(name, firstItem == null ? List.of() : List.of(firstItem));
                    if (id == null) return;
                    if (favourite) {
                        List<String> fav = layout.favourites();
                        fav.add("f:" + id);
                        layout.saveFavourites(fav);
                    }
                    refresh.run();
                    ui.ask()
                            .setTitle(name)
                            .setMessage(ui.tr("Add apps to this folder now?"))
                            .setPositiveButton(ui.tr("Yes, choose apps"), (x, y) -> chooseApps(id))
                            .setNegativeButton(ui.tr("Later"), (x, y) -> show(id, null))
                            .show();
                })
                .setNegativeButton(ui.tr("Cancel"), null)
                .show();
        input.requestFocus();
    }

    /** Puts an app (component key) or a shortcut ("s:…") into an existing folder or a new one. */
    void choose(String entry, boolean favourite) {
        List<Sheets.Row> rows = new ArrayList<>();
        rows.add(item(R.id.menu_new_folder, "plus", ui.tr("+ New folder").replace("+ ", ""), () -> create(entry, favourite)));
        for (String id : layout.folderIds()) {
            rows.add(item("folder", layout.folder(id).optString("name", ui.tr("Folder")), () -> {
                if (!layout.editFolder(id, "apps", a -> { if (!a.contains(entry)) a.add(entry); return a; })) return;
                refresh.run();
                ui.toast(ui.f("Added to %s", layout.folder(id).optString("name")));
            }));
        }
        sheets.show(ui.tr("Add to pop-up folder…"), rows);
    }

    void menu(String id) {
        List<Sheets.Row> rows = new ArrayList<>();
        boolean isFav = layout.favourites().contains("f:" + id);
        if (Favourites.canToggle("f:" + id)) rows.add(item(R.id.menu_favourite, "star", isFav ? ui.tr("Remove from favourites") : ui.tr("Add to favourites"), () -> {
            layout.toggleFavourite("f:" + id);
            refresh.run();
        }));
        rows.add(item(R.id.menu_choose_apps, "check", ui.tr("Choose apps"), () -> chooseApps(id)));
        rows.add(item(R.id.menu_add_widget, "widget", ui.tr("Add widget"), () -> widgets.pick(id)));
        rows.add(item("image", ui.tr("Icon…"), () -> icons.choose("f:" + id)));
        rows.add(item(R.id.menu_customize_folder, "gear", ui.tr("Customize folder"), () -> customize(id)));
        rows.add(item(R.id.menu_rename, "edit", ui.tr("Rename"), () -> {
            EditText input = new EditText(ui.dialogContext());
            input.setId(R.id.ask_input);
            input.setText(layout.folder(id).optString("name"));
            input.setSingleLine(true);
            ui.ask().setTitle(ui.tr("Rename")).setView(input)
                    .setPositiveButton(ui.tr("Save"), (d, w) -> {
                        JSONObject f = layout.folder(id);
                        try { f.put("name", input.getText().toString().trim()); } catch (Exception ignored) { return; }
                        save(id, f);
                    }).setNegativeButton(ui.tr("Cancel"), null).show();
        }));
        if (!id.equals("button")) rows.add(item("trash", ui.tr("Delete folder"), () -> {
            widgets.deleteAll(Layout.strings(layout.folder(id).optJSONArray("widgets")));
            layout.deleteFolder(id);
            refresh.run();
        }));
        sheets.show(name(id, layout.folder(id)), rows);
    }

    /** A folder's own look, in its JSON: the Fader sheet (FolderSheet); the Ganimede button's pop-up keeps its dialog (issue 201). */
    private void customize(String id) {
        Runnable[] draw = new Runnable[1];
        SettingsKit kit = new SettingsKit(ui.a, ui.prefs, () -> draw[0].run(), page -> {}, () -> {});
        FolderSheet.Level own = new FolderSheet.Level() {
            @Override public Integer own(String key) { return number(layout.folder(id), key); }

            @Override public void put(Integer value, String... keys) {
                JSONObject f = layout.folder(id);
                for (String key : keys) {
                    if (value == null) f.remove(key);
                    else try { f.put(key, value); } catch (JSONException ignored) { }
                }
                layout.saveFolder(id, f);
            }
        };
        if (!id.equals("button")) {
            FolderSheet.show(kit, ui.tr("Customize folder"), own, () -> preview(id), card -> maxRows(id, card));
            return;
        }
        kit.box.setOrientation(LinearLayout.VERTICAL);
        draw[0] = () -> { // a picked colour redraws the card so its tick moves; the sliders keep their own value
            kit.box.removeAllViews();
            Integer bg = own.own(BG);
            LinearLayout card = kit.card();
            card.setId(R.id.folder_look_content);
            FolderControls.add(kit, card, bg != null ? bg : FolderControls.defaults(ui.prefs, ui.light())[0],
                    value(ui, Knob.OPACITY, own::own, 0), value(ui, Knob.COLUMNS, own::own, 0),
                    v -> { own.put(v, BG); draw[0].run(); }, v -> own.put(v, ALPHA), v -> own.put(v, COLUMNS));
            FolderControls.iconSize(kit, card, own.own(ICON), value(ui, Knob.ICON, key -> null, layout.iconSize()),
                    v -> own.put(v, ICON), () -> { own.put(null, ICON); draw[0].run(); });
        };
        draw[0].run();
        ScrollView scroll = new ScrollView(ui.a);
        scroll.addView(kit.box);
        ui.ask().setTitle(ui.tr("Customize folder")).setView(scroll)
                .setNeutralButton(ui.tr("Use the defaults"), (d, w) -> own.put(null, FolderSheet.ALL))
                .setNegativeButton(ui.tr("Close"), null).show();
    }

    private static Integer number(JSONObject f, String key) {
        Object value = f.opt(key);
        return value instanceof Number ? ((Number) value).intValue() : null;
    }

    /**
     * The value of {@code k} for a folder whose own values {@code own} gives (by JSON key; null: it inherits): its own, else
     * every folder's, else Ganimede's; {@code general} is the general icon size. The Home, the sheet's tiles and its preview
     * all read it here.
     */
    static int value(Ui ui, Knob k, Function<String, Integer> own, int general) {
        Integer mine = own.apply(k.key), every = FolderControls.every(ui.prefs, k.key);
        int[] d = FolderControls.defaults(ui.prefs, ui.light());
        return switch (k) {
            case OPACITY -> mine != null ? mine : d[1];
            case COLUMNS -> mine != null ? mine : d[2];
            case ROWS -> FolderLook.rows(mine, every);
            case LABEL -> FolderLook.labelScale(mine, every);
            case ICON -> FolderLook.icon(mine, every, general);
        };
    }

    /** The folder {@code f}'s value of {@code k}. */
    private int value(Knob k, JSONObject f) { return value(ui, k, key -> number(f, key), layout.iconSize()); }

    /** A folder's background, opacity and columns resolved as value() resolves them, with a text colour readable on them. */
    private static FolderLook look(Ui ui, Function<String, Integer> own) {
        int[] d = FolderControls.defaults(ui.prefs, ui.light());
        return FolderLook.resolve(own.apply(BG), own.apply(ALPHA), own.apply(COLUMNS), d[0], d[1], d[2], ui.systemDark());
    }

    private FolderLook look(JSONObject f) { return look(ui, key -> number(f, key)); }

    /** The folder's pinned shortcuts, then every app, with check boxes: unchecking takes an entry out of the folder. */
    private void chooseApps(String id) {
        JSONObject f = layout.folder(id);
        List<String> inside = Layout.strings(f.optJSONArray("apps")), listed = new ArrayList<>(), names = new ArrayList<>();
        for (String k : inside) if (k.startsWith("s:")) { listed.add(k); names.add(Entries.shortcutName(k)); }
        for (Item it : apps.visible()) { listed.add(it.key); names.add(apps.label(it)); }
        boolean[] on = new boolean[listed.size()];
        for (int i = 0; i < on.length; i++) on[i] = inside.contains(listed.get(i));
        ui.ask().setTitle(ui.tr("Apps in this pop-up"))
                .setMultiChoiceItems(names.toArray(new String[0]), on, (d, w, c) -> on[w] = c)
                .setPositiveButton(ui.tr("Save"), (d, w) -> {
                    List<String> checked = new ArrayList<>();
                    for (int i = 0; i < on.length; i++) if (on[i]) checked.add(listed.get(i));
                    try {
                        if (!f.has("name")) f.put("name", defaultName(id));
                        f.put("apps", new JSONArray(FolderOrder.chosen(inside, listed, checked)));
                    } catch (Exception ignored) { return; }
                    save(id, f);
                    show(id, null); // show the result right away
                }).setNegativeButton(ui.tr("Cancel"), null).show();
    }

    /** CELL_PAD_DP: the side padding of Entries' small cell, inside which the icon must fit; TOP/BOTTOM: the card's. */
    private static final int GAP_DP = 3, PAD_DP = 14, CELL_PAD_DP = 2, TOP_DP = 12, BOTTOM_DP = 6;

    private static ScrollView scroll(View root) { return root.findViewById(R.id.folder_scroll); }

    /** Empties a pop-up: Widgets keeps its host views, so a closed or rebuilt card must not hold them. */
    private static void release(FrameLayout root) {
        ScrollView list = scroll(root);
        if (list != null) list.removeAllViews(); // an older pop-up that ended after its rebuild has no card left
        root.removeAllViews();
    }

    /** A pop-up: the folder's widgets on top, then its apps; it grows out of the icon in {@code from} (null: the button, a reopening). */
    void show(String id, View from) {
        if (popup != null && popup.isShowing()) popup.dismiss(); // "New folder" from inside one must not open a second over it
        Dialog[] dlg = new Dialog[1];
        boolean button = id.equals("button"); // not a folder for the user: centred and up to 60 %, as before
        int m = ui.dp(24); // Motion.pop's margin, so a tall card stays clear of the bars
        int window = window(ui);
        FrameLayout root = new FrameLayout(ui.a) {
            /** The card's margins once its height is known: lower than the centre, their sum kept (translation is Motion's). */
            @Override protected void onMeasure(int w, int h) {
                super.onMeasure(w, h);
                int[] tb = FolderLook.popupMargins(window, MeasureSpec.getSize(h) + 2 * m, getMeasuredHeight(), m, button);
                FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) getLayoutParams();
                p.topMargin = tb[0];
                p.bottomMargin = tb[1];
            }
        };
        root.setId(R.id.folder_popup);
        JSONObject f = layout.folder(id);
        FolderLook look = look(f);
        int icon = popupIcon(ui, value(Knob.ICON, f), look.columns());
        int width = FolderLook.cardWidth(ui.a.getResources().getDisplayMetrics().widthPixels);
        popupIcon = icon;
        root.addView(card(id, icon, dlg, button), new FrameLayout.LayoutParams(-1, -2));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(width, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.setMargins(m, m, m, m);
        root.setLayoutParams(lp);
        Motion shown = Motion.pop(ui, root, from == null ? null : Launcher.iconIn(from)); // out of the folder's icon, back into it
        dlg[0] = popup = shown;
        shown.setTitle(name(id, layout.folder(id))); // what TalkBack announces when the window opens
        shown.setOnDismissListener(x -> { // an older pop-up ending after its rebuild must not clear the new one
            release(root);
            if (popup == shown) { popup = null; popupId = null; popupLook = null; popupDrag = null; }
        });
        dlg[0].show();
        popupId = id;
        popupLook = looks(id);
        popupRoot = root;
        dlg[0].getWindow().getDecorView().getViewTreeObserver()
                .addOnWindowFocusChangeListener(has -> { if (has) reshowIfChanged(); });
    }

    /** The window's height, already laid out. */
    private static int window(Ui ui) {
        int home = ui.a.getWindow().getDecorView().getHeight();
        return home > 0 ? home : ui.a.getResources().getDisplayMetrics().heightPixels;
    }

    /** The icon in dp of a pop-up of {@code columns}: cells squeezed by the width draw a smaller icon, never a clipped one. */
    private static int popupIcon(Ui ui, int icon, int columns) {
        if (columns <= 1) return icon;
        DisplayMetrics screen = ui.a.getResources().getDisplayMetrics();
        return (int) (FolderLook.fitIcon(ui.dp(icon), FolderLook.cardWidth(screen.widthPixels), columns, ui.dp(PAD_DP),
                ui.dp(CELL_PAD_DP)) / screen.density);
    }

    /**
     * The "Rows" slider's last step (FolderLook.maxRows) for {@code icon} dp icons, names at {@code label} % and {@code
     * columns}: the card's fixed part and a row as card() lays them out on this screen, as Settings has no card to measure.
     */
    static int maxRows(Ui ui, int icon, int label, int columns) {
        int fixed = ui.dp(TOP_DP + BOTTOM_DP) + measured(title(ui, "Ag")) + measured(edit(ui));
        int row = measured(Entries.sample(ui, columns > 1, popupIcon(ui, icon, columns), FolderLook.LABEL_SP * label / 100f, GAP_DP));
        int[] room = room(ui);
        return FolderLook.maxRows(fixed, row, room[0], room[1], ui.dp(24));
    }

    /**
     * The folder {@code id}'s "Rows" last step (issue 212) from its sheet's preview {@code card} (preview()), measured
     * unscrolled at the Home's width: its rows of apps as drawn (names on two lines, a large font), the rest of the card and
     * the folder's widgets, which the preview does not draw, as its pop-up gives them their height.
     */
    private int maxRows(String id, View card) {
        Card c = (Card) card;
        c.measure(cardSpecs(ui)[0], View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); // no room: Card caps nothing
        int[] rowPx = c.rowPx(), room = room(ui);
        int fixed = c.getMeasuredHeight() - IntStream.of(rowPx).sum();
        for (View w : widgetViews(layout.folder(id)).values()) fixed += w.getLayoutParams().height; // the card's LinearLayout's exact height
        return FolderLook.maxRows(fixed, rowPx, room[0], room[1], ui.dp(24));
    }

    /** The window's height and the part of it between the bars, which the pop-up's window (fitsSystemWindows) keeps its card in. */
    private static int[] room(Ui ui) {
        if (Build.VERSION.SDK_INT >= 30) { // laid out or not, as Settings' first page is
            WindowMetrics w = ui.a.getWindowManager().getCurrentWindowMetrics();
            Insets in = w.getWindowInsets().getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            return new int[]{w.getBounds().height(), w.getBounds().height() - in.top - in.bottom};
        }
        int window = window(ui);
        WindowInsets in = ui.a.getWindow().getDecorView().getRootWindowInsets();
        return new int[]{window, window - (in == null ? 0 : in.getSystemWindowInsetTop() + in.getSystemWindowInsetBottom())};
    }

    /** The measure specs {width, height} the Home's pop-up gives a card: the preview measures it the same, then scales it. */
    static int[] cardSpecs(Ui ui) {
        return new int[]{View.MeasureSpec.makeMeasureSpec(FolderLook.cardWidth(ui.a.getResources().getDisplayMetrics().widthPixels), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(Math.max(0, room(ui)[1] - 2 * ui.dp(24)), View.MeasureSpec.AT_MOST)};
    }

    private static int measured(View v) {
        v.measure(0, 0); // unspecified both ways
        return v.getMeasuredHeight();
    }

    /** A card's title, one line. */
    private static TextView title(Ui ui, String name) {
        TextView title = ui.text(16, true);
        title.setId(R.id.folder_title);
        title.setText(name);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setPaddingRelative(0, 0, 0, ui.dp(6));
        return title;
    }

    /** A card's "Edit pop-up", a touch target. */
    private static TextView edit(Ui ui) {
        TextView edit = ui.text(13, true);
        edit.setId(R.id.folder_edit);
        edit.setText(ui.tr("✎ Edit pop-up"));
        edit.setTextColor(ui.accent);
        edit.setMinHeight(ui.dp(48)); // a touch target
        edit.setGravity(Gravity.CENTER_VERTICAL);
        return edit;
    }

    /**
     * The card: the title and "Edit pop-up" fixed and the widgets and apps between them scrolling past its height, the
     * folder's rows of apps (FolderLook.folderHeight; 60 % of the usable height for the button's).
     */
    private static final class Card extends LinearLayout {
        private final ScrollView scroll;
        private final int margin, window, maxRows;
        private final boolean button;
        final List<View> rows = new ArrayList<>(); // the rows of apps, in order

        Card(android.content.Context c, ScrollView scroll, int margin, int window, int maxRows, boolean button) {
            super(c);
            this.scroll = scroll;
            this.margin = margin;
            this.window = window;
            this.maxRows = maxRows;
            this.button = button;
        }

        @Override protected void onMeasure(int w, int h) {
            scroll.getLayoutParams().height = -2;
            super.onMeasure(w, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            int[] rowPx = rowPx();
            int whole = getMeasuredHeight(), usable = MeasureSpec.getSize(h) + 2 * margin, fixed = whole - IntStream.of(rowPx).sum();
            int capped = usable <= 2 * margin ? whole : button ? FolderLook.popupHeight(whole, usable, true)
                    : FolderLook.folderHeight(fixed, rowPx, maxRows, window, usable, margin);
            if (capped < whole) { // only the list gives way
                scroll.getLayoutParams().height = Math.max(0, scroll.getMeasuredHeight() - (whole - capped));
                super.onMeasure(w, h);
            }
        }

        /** Its rows of apps' heights as last measured, in order. */
        int[] rowPx() {
            int[] px = new int[rows.size()];
            for (int i = 0; i < px.length; i++) px[i] = rows.get(i).getMeasuredHeight();
            return px;
        }
    }

    /** What a pop-up holds: the title, the widgets, the apps ({@code icon} dp icons) and "Edit pop-up". Sets popupDrag. */
    private View card(String id, int icon, Dialog[] dlg, boolean button) {
        JSONObject f = layout.folder(id);
        FolderLook look = look(f);
        List<View> shown = new ArrayList<>();
        widgetViews(f).forEach((w, v) -> {
            v.setId(R.id.folder_widget);
            if (!button) removable(v, id, w);
            shown.add(v);
        });
        float labelSp = FolderLook.LABEL_SP * (button ? FolderLook.DEFAULT_LABEL : value(Knob.LABEL, f)) / 100f;
        return card(ui, name(id, f), look, button ? 0 : value(Knob.ROWS, f), button, shown, () -> {
            FolderDrag drag = popupDrag = new FolderDrag(ui, entry -> entryMenu.accept(entry, id), sheets::dismissLast,
                    this::reshowIfChanged, order -> {
                layout.editFolder(id, "apps", a -> FolderOrder.reorderShown(a, order));
                refresh.run();
            });
            return appViews(f, look.columns(), icon, labelSp, (k, v) -> {
                v.setOnClickListener(x -> { dlg[0].dismiss(); entries.open(k, x); }); // a tap closes the pop-up and opens it
                drag.add(v, k);
            });
        }, () -> { dlg[0].dismiss(); menu(id); });
    }

    /** The folder {@code f}'s widgets still bound, by stored id, in order, sized for its pop-up (Widgets.view). */
    private Map<String, View> widgetViews(JSONObject f) {
        Map<String, View> out = new LinkedHashMap<>();
        for (String w : Layout.strings(f.optJSONArray("widgets"))) {
            View v = widgets.view(w);
            if (v != null) out.put(w, v);
        }
        return out;
    }

    /** A preview's entries: cells when {@code columns} > 1, else rows, with {@code icon} dp icons and names at {@code labelSp}. */
    private interface Fill {
        List<View> apps(int columns, int icon, float labelSp);
    }

    /**
     * The "Customize folder" sheet's live preview (issue 201): the card that a folder named {@code name}, with the own values
     * {@code own} gives (value()), draws in its pop-up, without widgets; {@code fill} makes its entries.
     */
    private static View preview(Ui ui, String name, Function<String, Integer> own, int general, Fill fill) {
        FolderLook look = look(ui, own);
        int icon = popupIcon(ui, value(ui, Knob.ICON, own, general), look.columns());
        float labelSp = FolderLook.LABEL_SP * value(ui, Knob.LABEL, own, general) / 100f;
        return card(ui, name, look, value(ui, Knob.ROWS, own, general), false, List.of(), () -> fill.apps(look.columns(), icon, labelSp), null);
    }

    /** One folder's preview: its apps, as its pop-up draws them. */
    View preview(String id) {
        JSONObject f = layout.folder(id);
        return preview(ui, name(id, f), key -> number(f, key), layout.iconSize(),
                (columns, icon, labelSp) -> appViews(f, columns, icon, labelSp, (k, v) -> {}));
    }

    /**
     * The folders' sheet preview: a sample folder of blank apps filling its rows up to the screen's (sampleApps), drawn as a
     * folder without values of its own.
     */
    static View sample(Ui ui, int generalIcon) {
        Function<String, Integer> none = key -> null;
        return preview(ui, ui.tr("Folder"), none, generalIcon, (columns, icon, labelSp) -> {
            int screen = maxRows(ui, value(ui, Knob.ICON, none, generalIcon), value(ui, Knob.LABEL, none, generalIcon), columns);
            List<View> appViews = new ArrayList<>();
            for (int i = 0, n = FolderLook.sampleApps(value(ui, Knob.ROWS, none, generalIcon), columns, screen); i < n; i++) {
                View v = Entries.sample(ui, columns > 1, icon, labelSp, GAP_DP);
                v.setId(R.id.folder_entry);
                appViews.add(v);
            }
            return appViews;
        });
    }

    /**
     * A pop-up's card, the Home's and the customize sheet's preview alike: {@code name}, then {@code widgets} and the apps
     * {@code apps} makes (in the card's colours) in look.columns(), the first {@code maxRows} before the scroll, and "Edit
     * pop-up", which runs {@code edit} (null: a preview's, which does nothing and, drawing no widgets, never says it is empty).
     */
    private static View card(Ui ui, String name, FolderLook look, int maxRows, boolean button, List<View> widgets,
            Supplier<List<View>> apps, Runnable edit) {
        LinearLayout list = new LinearLayout(ui.a); // the widgets, then the apps
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(ui.a);
        scroll.setId(R.id.folder_scroll);
        scroll.addView(list);
        Card box = new Card(ui.a, scroll, ui.dp(24), window(ui), maxRows, button);
        box.setId(R.id.folder_card);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPaddingRelative(ui.dp(PAD_DP), ui.dp(TOP_DP), ui.dp(PAD_DP), ui.dp(BOTTOM_DP));
        GradientDrawable background = new GradientDrawable();
        background.setColor(look.color());
        background.setCornerRadius(ui.dp(22));
        box.setBackground(background);
        int homeText = ui.fg;
        int homeAccent = ui.accent;
        try {
            ui.fg = look.text(); // the title and entries built below read the card's text colour
            ui.accent = Colors.cardAccent(homeAccent, look.color()); // and its accent, readable on the card
            box.addView(title(ui, name));
            box.addView(scroll, new LinearLayout.LayoutParams(-1, -2));
            for (View v : widgets) list.addView(v);
            List<View> appViews = apps.get();
            if (look.columns() == 1) {
                for (View v : appViews) list.addView(v);
                box.rows.addAll(appViews);
            } else if (!appViews.isEmpty()) {
                if (!button) fitNames(ui, appViews, look.columns());
                LinearLayout grid = new LinearLayout(ui.a);
                grid.setOrientation(LinearLayout.VERTICAL);
                for (int from = 0; from < appViews.size(); from += look.columns()) {
                    LinearLayout row = new LinearLayout(ui.a);
                    row.setBaselineAligned(false);
                    for (int col = 0; col < look.columns(); col++) {
                        View v = from + col < appViews.size() ? appViews.get(from + col) : new View(ui.a);
                        row.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
                    }
                    grid.addView(row, new LinearLayout.LayoutParams(-1, -2));
                    box.rows.add(row);
                }
                list.addView(grid);
            }
            if (edit != null && widgets.isEmpty() && appViews.isEmpty()) {
                TextView e = ui.text(15, false);
                e.setText(ui.tr("This pop-up is empty. Add apps or a widget below."));
                e.setAlpha(0.8f);
                list.addView(e);
            }
            TextView editRow = edit(ui);
            if (edit != null) editRow.setOnClickListener(v -> edit.run());
            box.addView(editRow);
        } finally { // a throw while building must not leave the home with the card's colours
            ui.fg = homeText;
            ui.accent = homeAccent;
        }
        return box;
    }

    /**
     * The names of a folder's {@code cells} in {@code columns} at one size, the one each name's widest word fits its cell's
     * room in (FolderLook.nameSize, issue 205); a name whose word is still too wide there is one line ending in "…".
     */
    private static void fitNames(Ui ui, List<View> cells, int columns) {
        List<TextView> labels = new ArrayList<>();
        for (View v : cells) {
            TextView t = v.findViewById(R.id.entry_label);
            if (t != null) labels.add(t);
        }
        if (labels.isEmpty()) return; // names: None
        int room = FolderLook.cellRoom(FolderLook.cardWidth(ui.a.getResources().getDisplayMetrics().widthPixels), columns,
                ui.dp(PAD_DP), ui.dp(CELL_PAD_DP));
        Paint at = new Paint(labels.get(0).getPaint()); // the cells' typeface; its size is the sp one in px (Android 14+'s non-linear scale)
        ToDoubleBiFunction<String, Double> widthAt = (s, px) -> {
            at.setTextSize(px.floatValue());
            return at.measureText(s);
        };
        String[] names = new String[labels.size()];
        for (int i = 0; i < names.length; i++) names[i] = labels.get(i).getText().toString();
        float size = FolderLook.nameSize(names, widthAt, labels.get(0).getTextSize(), room);
        for (int i = 0; i < names.length; i++) {
            labels.get(i).setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
            if (!FolderLook.wordsFit(names[i], widthAt, size, room)) labels.get(i).setSingleLine(true); // its ellipsis END is frame()'s
        }
    }

    /** The folder's apps and shortcuts as card() lays them out, a cell or a row in one column, each given to {@code each}. */
    private List<View> appViews(JSONObject f, int columns, int icon, float labelSp, BiConsumer<String, View> each) {
        List<View> out = new ArrayList<>();
        for (String key : Layout.strings(f.optJSONArray("apps"))) {
            if (!key.startsWith("s:") && apps.find(key) == null) continue;
            View v = columns > 1 ? entries.cell(key, icon, labelSp, GAP_DP) : entries.row(key, icon, labelSp);
            v.setId(R.id.folder_entry);
            each.accept(key, v);
            out.add(v);
        }
        return out;
    }
}
