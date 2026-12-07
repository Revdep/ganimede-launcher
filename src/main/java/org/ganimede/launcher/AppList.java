package org.ganimede.launcher;

import org.ganimede.launcher.Apps.Item;
import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.Search;

import android.Manifest;
import android.app.SearchManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Process;
import android.os.UserHandle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** All apps: the search field on top, then the A–Z list, or what the search found. */
final class AppList {
    /** A search result that isn't an app: a contact, a web search, a suggestion. */
    static final class Extra {
        final String label, glyph;
        final Runnable action;
        final List<Button> buttons = new ArrayList<>(); // small action buttons on the right
        Extra(String glyph, String label, Runnable action) { this.glyph = glyph; this.label = label; this.action = action; }
        Extra button(String glyph, String description, Runnable r) { buttons.add(new Button(glyph, description, r)); return this; }
    }

    /** A glyph-only button, so TalkBack reads its description ("Call Anna") instead of the glyph. */
    private record Button(String glyph, String description, Runnable action) {}

    /** The line between the last app and the folders. */
    private static final Object DIVIDER = new Object();

    static final class FolderRow {
        final String id;
        FolderRow(String id) { this.id = id; }
    }

    private final Ui ui;
    private final Apps apps;
    private final Layout layout;
    private final Entries entries;
    private final Launcher launcher;
    private final Handler handler;
    private final BooleanSupplier shown;
    private final Runnable onSearch;
    boolean searching;
    final LinearLayout pane;
    final EditText search;
    final ListView list;
    private final List<Object> rows = new ArrayList<>();
    private final BaseAdapter adapter = new RowsAdapter();
    /**
     * Rows are built once and kept until something they show changes (clearCache), so scrolling the list never
     * builds views: no hitches.
     */
    private final Map<Object, View> rowCache = new HashMap<>();
    /** The apps shown, in order: kept while typing, dropped when the search is empty or clearCache runs. */
    private List<Item> visibleCache;
    private final ContactSearch contacts;
    /** The query whose contacts are all shown ("Show all" tapped); any other query shows the first few. */
    private String contactsAll = "";

    AppList(Ui ui, Apps apps, Layout layout, Entries entries, Launcher launcher, Handler handler, BooleanSupplier shown, Runnable onSearch) {
        this.ui = ui;
        this.apps = apps;
        this.layout = layout;
        this.entries = entries;
        this.launcher = launcher;
        this.handler = handler;
        this.shown = shown;
        this.onSearch = onSearch;
        contacts = new ContactSearch(ui, handler);
        pane = new LinearLayout(ui.a);
        pane.setId(R.id.app_list_screen);
        pane.setFocusableInTouchMode(true);
        pane.setOrientation(LinearLayout.VERTICAL);
        pane.setPaddingRelative(ui.dp(Gestures.ALPHABET_ZONE_DP), ui.dp(16), ui.dp(64), 0);
        pane.setVisibility(View.GONE);
        LinearLayout bar = new LinearLayout(ui.a);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        search = new EditText(ui.a);
        search.setId(R.id.app_search);
        search.setSaveEnabled(false); // The Home retains the live query only across configuration rebuilds.
        search.setHint(ui.tr("Search apps, contacts, shortcuts…"));
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_GO);
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(0x33FFFFFF);
        pill.setCornerRadius(ui.dp(24));
        search.setBackground(pill);
        search.setPaddingRelative(ui.dp(18), ui.dp(10), ui.dp(18), ui.dp(10));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                if (!empty()) startSearch(); else rebuild();
            }
        });
        search.setOnFocusChangeListener((view, focused) -> { if (focused) startSearch(); });
        search.setOnEditorActionListener((v, id, ev) -> { // "Go" opens the first result; with nothing typed, nothing (issue 236)
            if (Search.shown(search.getText().toString(), searching) != Search.Shown.RESULTS) return false; // as rebuild decides
            for (Object r : rows) {
                if (r instanceof Item) { launcher.launch((Item) r, v); return true; }
                if (r instanceof Extra) { ((Extra) r).action.run(); return true; }
            }
            return false;
        });
        bar.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        TextView gear = ui.text(22, false);
        gear.setText("⚙");
        gear.setPaddingRelative(ui.dp(14), ui.dp(8), ui.dp(4), ui.dp(8));
        gear.setContentDescription(ui.tr("Launcher settings"));
        gear.setOnClickListener(v -> ui.settings());
        bar.addView(gear);
        pane.addView(bar);
        list = new ListView(ui.a);
        list.setId(R.id.app_list);
        list.setDivider(null);
        list.setVerticalScrollBarEnabled(false);
        list.setClipToPadding(false);
        list.setPaddingRelative(0, ui.dp(8), 0, ui.dp(24));
        list.setAdapter(adapter);
        pane.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    /** Labels, icons or notifications may have changed: rows are built again. */
    void clearCache() {
        rowCache.clear();
        visibleCache = null;
    }

    int indexOf(String letter) {
        return rows.indexOf(letter);
    }

    boolean empty() {
        return search.getText().length() == 0;
    }

    void startSearch() {
        searching = true;
        onSearch.run();
        rebuild();
    }

    void rebuild() {
        rows.clear();
        String q = search.getText().toString().trim();
        String ql = q.toLowerCase(Locale.ROOT);
        if (q.isEmpty()) { contacts.closed(); visibleCache = null; }
        if (!Search.showAllHolds(contactsAll, q)) contactsAll = ""; // another text, or search closed: the first few again
        if (visibleCache == null) visibleCache = apps.visible(); // reordered once, not at every key
        List<Item> visible = visibleCache;
        Search.Shown what = Search.shown(q, searching);
        if (what == Search.Shown.RESULTS) {
            JSONArray links = Sunflower.links(ui.a); // parsed once per key
            // Ranked by the search score, worked out once per app; ties go to the app you open most.
            rows.addAll(Search.rank(visible, apps::label, apps::uses, ql));
            // Hidden apps still turn up when searched for by name.
            List<Item> hiddenHits = new ArrayList<>();
            Set<String> hidden = apps.hidden();
            for (Item it : apps.all()) if (hidden.contains(it.key) && Search.score(apps.label(it), ql) > 0) hiddenHits.add(it);
            if (!hiddenHits.isEmpty()) { rows.add(ui.tr("Hidden")); rows.addAll(hiddenHits); }
            if (ui.prefs.getBoolean("contacts_search", false) && q.length() >= 2) addContacts(q); // one letter matches nearly everyone
            addSunflower(q, visible, links);
            rows.add(ui.tr("Web"));
            String[] engine = Search.engine(ui.prefs.getString("engine", "DuckDuckGo"));
            rows.add(new Extra("⌕", ui.f("Search %s for “%s”", engine[0], q), () -> web(q)));
            // Search shortcuts: my links with %s become "search there for what I typed".
            for (Sunflower.Hit h : Sunflower.searches(ui.a, links, q)) rows.add(new Extra("⌕", h.label, () -> Sunflower.open(ui.a, h)));
        } else {
            Map<String, String> folderNames = new LinkedHashMap<>(); // id → name, each folder read once
            for (String id : layout.folderIds()) folderNames.put(id, layout.folderName(id, ""));
            List<Item> shown = what == Search.Shown.FOLDERS ? List.of() : visible; // an empty search lists the folders only (164: no apps)
            List<String> names = new ArrayList<>();
            for (Item it : shown) names.add(apps.label(it));
            for (Search.Row r : Search.drawerRows(names, Search.foldersFor(what, folderNames, layout.favourites()))) {
                if (r.letter() != null) rows.add(r.letter());
                else if (r.isLine()) rows.add(DIVIDER);
                else if (r.folder() != null) rows.add(new FolderRow(r.folder()));
                else rows.add(shown.get(r.apps().get(0)));
            }
            List<Long> installs = new ArrayList<>();
            List<Boolean> system = new ArrayList<>();
            List<Boolean> personal = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            UserHandle me = Process.myUserHandle();
            for (Item it : visible) { installs.add(it.firstInstall); system.add(it.system); personal.add(it.info.getUser().equals(me)); labels.add(apps.label(it)); }
            List<Integer> recent = Search.recentlyInstalled(what, installs, system, personal, labels, System.currentTimeMillis());
            if (!recent.isEmpty()) rows.add(ui.tr("Recently installed apps")); // under the folders, only with apps under it
            for (int i : recent) rows.add(visible.get(i));
        }
        adapter.notifyDataSetChanged();
    }

    /** Contacts for the query: from the cache, or read on a background thread and shown when ready. */
    private void addContacts(String q) {
        if (ui.a.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return;
        ContactSearch.Hits known = contacts.get(q);
        boolean all = Search.showAllHolds(contactsAll, q);
        int n = known == null ? 0 : Search.shownContacts(known.count, all);
        if (known == null || known.people.size() < n) contacts.read(q, all, () -> { if (shown.getAsBoolean() && q.equals(search.getText().toString().trim())) rebuild(); }); // the first read, or the rest after Show all
        if (known == null || known.count == 0) return;
        n = Math.min(n, known.people.size());
        rows.add(ui.tr("Contacts"));
        rows.addAll(known.people.subList(0, n));
        if (n < known.count) rows.add(new Extra("…", ui.f("Show all (%d)", known.count), () -> { contactsAll = q; rebuild(); }));
    }

    /** Search results beyond apps: my links, quick actions, shortcuts inside apps, settings pages. All offline. */
    private void addSunflower(String q, List<Item> visible, JSONArray links) {
        // QuickSearch: "<app name> <words>" searches inside that app, when the app accepts searches.
        String[] nt = Search.quick(q);
        if (nt != null) {
            String name = nt[0], terms = nt[1];
            for (Item it : visible) {
                if (!Search.startsWith(apps.label(it), name)) continue; // typed from the name's start
                Intent si = new Intent(Intent.ACTION_SEARCH).setPackage(it.pkg);
                if (!Sunflower.opens(ui.a, si)) continue; // asked without the words, so the answer is kept
                si.putExtra(SearchManager.QUERY, terms);
                rows.add(new Extra("⌕", ui.f("Search “%s” in %s", terms, apps.label(it)), () -> ui.open(si)));
                break;
            }
        }
        List<Sunflower.Hit> actions = Sunflower.actions(ui.a, q);
        if (!actions.isEmpty()) {
            rows.add(ui.tr("Quick actions"));
            for (Sunflower.Hit h : actions) rows.add(new Extra("✦", h.label, () -> Sunflower.open(ui.a, h)));
        }
        List<Sunflower.Hit> mine = Sunflower.custom(links, q);
        List<Sunflower.Hit> inApps = ui.prefs.getBoolean("search_shortcuts", true) ? Sunflower.shortcuts(q, pkg -> {
            Item a = apps.byPackage(pkg);
            return a == null ? null : apps.label(a);
        }) : List.of();
        if (!mine.isEmpty() || !inApps.isEmpty()) {
            rows.add(ui.tr("Shortcuts"));
            for (Sunflower.Hit h : mine) rows.add(new Extra("★", h.label, () -> Sunflower.open(ui.a, h)));
            for (Sunflower.Hit h : inApps) rows.add(new Extra("↪", h.label + (h.detail == null ? "" : "  · " + h.detail), () -> Sunflower.open(ui.a, h)));
        }
        if (ui.prefs.getBoolean("search_settings", true)) {
            List<Sunflower.Hit> pages = Sunflower.settings(ui.a, q);
            if (!pages.isEmpty()) {
                rows.add(ui.tr("Settings pages"));
                for (Sunflower.Hit h : pages) rows.add(new Extra("⚙", h.label, () -> Sunflower.open(ui.a, h)));
            }
        }
    }

    private void web(String q) {
        try {
            ui.open(new Intent(Intent.ACTION_VIEW, Uri.parse(Search.engine(ui.prefs.getString("engine", "DuckDuckGo"))[1]
                    + URLEncoder.encode(q, "UTF-8"))));
        } catch (Exception e) {
            ui.toast(ui.tr("No browser found"));
        }
    }

    // ---- rows

    private View extraRow(Extra e) {
        LinearLayout row = new LinearLayout(ui.a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPaddingRelative(0, ui.dp(9), 0, ui.dp(9));
        row.setMinimumHeight(ui.dp(Bricks.TARGET));
        int size = layout.iconSize(); // a contact or an action is drawn as big as an app's icon
        TextView g = ui.text(20 * size / 44f, true);
        g.setGravity(Gravity.CENTER);
        g.setText(e.glyph);
        row.addView(g, new LinearLayout.LayoutParams(ui.dp(size), ui.dp(size)));
        TextView t = ui.text(18, false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setText(e.label);
        t.setPaddingRelative(ui.dp(20), 0, 0, 0);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        for (Button button : e.buttons) {
            TextView b = ui.text(20, false);
            b.setGravity(Gravity.CENTER);
            b.setText(button.glyph());
            b.setContentDescription(button.description());
            b.setOnClickListener(v -> button.action().run());
            row.addView(b, new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
        }
        row.setOnClickListener(v -> e.action.run());
        return row;
    }

    private final class RowsAdapter extends BaseAdapter {
        public int getCount() { return rows.size(); }
        public Object getItem(int i) { return rows.get(i); }
        public long getItemId(int i) { return i; }
        public int getViewTypeCount() { return 5; }
        public boolean areAllItemsEnabled() { return false; }
        public boolean isEnabled(int i) { return rows.get(i) != DIVIDER; }
        public int getItemViewType(int i) {
            Object r = rows.get(i);
            return r instanceof String ? 0 : r instanceof Item ? 1 : r instanceof Extra ? 2 : r == DIVIDER ? 4 : 3;
        }

        public View getView(int i, View old, ViewGroup parent) {
            Object r = rows.get(i);
            Object key = r instanceof FolderRow ? "f:" + ((FolderRow) r).id : r;
            View cached = r instanceof Extra ? null : rowCache.get(key);
            if (cached != null && cached.getParent() == null) return cached;
            View v;
            if (r instanceof Item) v = entries.appRow((Item) r, false);
            else if (r instanceof Extra) return extraRow((Extra) r);
            else if (r instanceof FolderRow) v = entries.folderRow(((FolderRow) r).id, false);
            else if (r == DIVIDER) v = dash();
            else v = sectionRow((String) r);
            rowCache.put(key, v);
            return v;
        }
    }

    /** A section letter ("Hidden", "Recently installed apps" and "Web" too) in the accent. */
    private TextView sectionRow(String text) {
        TextView h = ui.text(15, true);
        h.setId(ui.tr("Hidden").equals(text) ? R.id.app_hidden_section
                : ui.tr("Recently installed apps").equals(text) ? R.id.app_recent_section : R.id.section_letter);
        h.setTextColor(Colors.sectionColour(ui.accent));
        h.setText(text);
        h.setPaddingRelative(ui.dp(14), ui.dp(18), 0, ui.dp(4));
        return h;
    }

    /** The row before the folders: as tall as a letter's, with a short dash under the letters' own column, as wide as the narrowest letter. */
    private View dash() {
        TextView ruler = sectionRow(""); // gives the row a letter's height and the dash its width and left edge
        View bar = new View(ui.a);
        bar.setId(R.id.folder_divider);
        bar.setBackgroundColor(Colors.sectionColour(ui.accent));
        FrameLayout row = new FrameLayout(ui.a);
        ruler.setId(View.NO_ID); // not a letter to look up
        row.addView(ruler);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams((int) ruler.getPaint().measureText("I"), ui.dp(2), Gravity.START | Gravity.CENTER_VERTICAL);
        p.setMarginStart(ruler.getPaddingStart());
        p.topMargin = ui.dp(14); // the text's line, not the row, is what the dash sits on: the letter's 18 dp above less its 4 below
        row.addView(bar, p);
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return row;
    }
}
