package org.ganimede.launcher;

import org.ganimede.launcher.core.WidgetPages;
import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Bundle;
import android.os.UserHandle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

/** App-widget hosting, picking and binding for the widget panel and pop-up folders. */
final class Widgets {
    private static final int REQ_BIND = 11, REQ_CONF = 12;

    private final Activity a;
    private final Ui ui;
    private final Layout layout;
    private final Runnable refresh;
    private final Handler handler;
    private final AppWidgetHost host;
    private final AppWidgetManager awm;
    private String target = "stack";
    private int pending = -1;
    /** One live host view per id: a rebuild moves these views instead of recreating their remote UI. */
    private final Map<String, AppWidgetHostView> views = new HashMap<>();

    Widgets(Activity a, Ui ui, Layout layout, Handler handler, Runnable refresh) {
        this.a = a;
        this.ui = ui;
        this.layout = layout;
        this.refresh = refresh;
        this.handler = handler;
        host = new AppWidgetHost(a, 1024);
        awm = AppWidgetManager.getInstance(a);
    }

    void start() {
        try {
            host.startListening();
        } catch (Exception ignored) {
            // Widget service restarting; widgets refresh on the next start.
        }
    }

    void stop() {
        try {
            host.stopListening();
        } catch (Exception ignored) {
            // Already stopped.
        }
    }

    List<String> stack() {
        return layout.widgetStack();
    }

    /** A stored widget id, or -1 when the text isn't one. */
    private static int id(String s) {
        if (s == null) return -1;
        int colon = s.indexOf(':');
        try { return Integer.parseInt((colon < 0 ? s : s.substring(0, colon)).trim()); }
        catch (NumberFormatException e) { return -1; }
    }

    /** A widget by its stored id, sized for a pop-up; null when it's gone or the id isn't one. */
    View view(String stored) {
        return view(stored, 0, false);
    }

    /** A widget page's host view, at its chosen height or its provider's natural height. */
    View panelView(WidgetPages.Widget widget) {
        return view(widget.id, widget.height, true);
    }

    private View view(String stored, int chosenHeightDp, boolean panel) {
        int id = id(stored);
        if (id < 0) return null;
        AppWidgetProviderInfo info = awm.getAppWidgetInfo(id);
        String key = String.valueOf(id);
        if (info == null) { views.remove(key); return null; }
        AppWidgetHostView v = views.get(key);
        if (v == null) {
            v = host.createView(a.getApplicationContext(), id, info);
            v.setAppWidget(id, info);
            // the provider draws for the size it is told (some draw nothing untold): wherever the view goes (the
            // stack, a pop-up), each new laid-out size is passed on
            v.addOnLayoutChangeListener((x, l, t, r, b, ol, ot, or, ob) -> {
                if (r - l != or - ol || b - t != ob - ot) x.post(() -> size(x, x.getWidth(), x.getHeight()));
            });
            views.put(key, v);
        }
        if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v); // shown once: moves to its new parent
        v.setId(panel ? R.id.widget_panel_widget : View.NO_ID);
        int h = chosenHeightDp > 0 ? ui.dp(chosenHeightDp) : naturalHeightPx(a, info);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, h));
        return v;
    }

    /** The natural height in dp of every widget in the pages whose provider is still installed. */
    static Map<String, Integer> naturalHeightsDp(Context context, AppWidgetManager manager,
                                                 List<List<WidgetPages.Widget>> pages) {
        Map<String, Integer> heights = new HashMap<>();
        for (List<WidgetPages.Widget> page : pages) for (WidgetPages.Widget widget : page) {
            AppWidgetProviderInfo info = manager.getAppWidgetInfo(id(widget.id));
            if (info != null) heights.put(widget.id, naturalHeightDp(context, info));
        }
        return heights;
    }

    private static int naturalHeightPx(Context context, AppWidgetProviderInfo info) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.min(Math.max(info.minHeight, Math.round(110 * density)), Math.round(280 * density));
    }

    static int naturalHeightDp(Context context, AppWidgetProviderInfo info) {
        return Math.max(1, Math.round(naturalHeightPx(context, info) / context.getResources().getDisplayMetrics().density));
    }

    static int panelCapacityDp(Activity activity) {
        return Math.max(1, activity.getResources().getConfiguration().screenHeightDp
                - WidgetPanel.HEADER_DP - WidgetPanel.BAR_DP);
    }

    private void size(View view, int width, int height) {
        if (!(view instanceof AppWidgetHostView) || width <= 0 || height <= 0) return;
        float density = a.getResources().getDisplayMetrics().density;
        int w = Math.max(1, Math.round(width / density)), h = Math.max(1, Math.round(height / density));
        ((AppWidgetHostView) view).updateAppWidgetSize(new Bundle(), w, h, w, h);
    }

    /** Frees the widgets of a folder being deleted. */
    void deleteAll(List<String> stored) {
        for (String w : stored) if (id(w) >= 0) {
            views.remove(String.valueOf(id(w)));
            host.deleteAppWidgetId(id(w));
        }
    }

    /** Frees a widget taken off the stack, unless the stack still holds it. */
    void delete(String stored) {
        if (!stack().contains(stored) && id(stored) >= 0) {
            views.remove(String.valueOf(id(stored)));
            host.deleteAppWidgetId(id(stored));
        }
    }

    /**
     * Widget picker built from the installed providers (works on phones without a system picker). Their names are
     * read on a background thread (one package lookup each), then the list opens.
     */
    void pick(String forTarget) {
        new Thread(() -> {
            List<AppWidgetProviderInfo> l = new ArrayList<>();
            List<String> names = new ArrayList<>();
            PackageManager pm = a.getPackageManager();
            try {
                for (UserHandle u : a.getSystemService(LauncherApps.class).getProfiles()) l.addAll(awm.getInstalledProvidersForProfile(u));
            } catch (RuntimeException e) { // a profile going away right now: what was read is offered
                // keep the list read so far
            }
            for (AppWidgetProviderInfo info : l) {
                String app;
                try {
                    app = pm.getApplicationLabel(pm.getApplicationInfo(info.provider.getPackageName(), 0)).toString();
                } catch (Exception e) {
                    app = info.provider.getPackageName();
                }
                names.add(app + " · " + info.loadLabel(pm));
            }
            Integer[] order = new Integer[names.size()];
            for (int i = 0; i < order.length; i++) order[i] = i;
            Arrays.sort(order, (x, y) -> names.get(x).compareToIgnoreCase(names.get(y)));
            String[] sorted = new String[order.length];
            for (int i = 0; i < order.length; i++) sorted[i] = names.get(order[i]);
            handler.post(() -> {
                if (!a.isDestroyed()) ui.ask().setTitle(ui.tr("Add widget"))
                        .setItems(sorted, (d, w) -> bind(l.get(order[w]), forTarget)).show();
            });
        }).start();
    }

    private void bind(AppWidgetProviderInfo info, String forTarget) {
        target = forTarget;
        pending = host.allocateAppWidgetId();
        // Survives Android recreating the home while the permission or setup screen is open.
        ui.prefs.edit().putInt("pending_widget", pending).putString("pending_widget_for", target).apply();
        try {
            if (awm.bindAppWidgetIdIfAllowed(pending, info.getProfile(), info.provider, null)) {
                configure(pending);
                return;
            }
            a.startActivityForResult(new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.getProfile()), REQ_BIND);
        } catch (RuntimeException e) { // its app just went away, or this phone has no screen to allow it: the id is freed
            host.deleteAppWidgetId(pending);
            pending = -1;
            ui.prefs.edit().remove("pending_widget").remove("pending_widget_for").apply();
            Ui.cantOpen(a);
        }
    }

    private void configure(int id) {
        AppWidgetProviderInfo info = awm.getAppWidgetInfo(id);
        if (info != null && info.configure != null) {
            try {
                host.startAppWidgetConfigureActivityForResult(a, id, 0, REQ_CONF, null);
                return;
            } catch (Exception e) {
                // Some widgets can't be configured from outside; add them as they are.
            }
        }
        add(id);
    }

    private void add(int id) {
        pending = -1;
        target = ui.prefs.getString("pending_widget_for", target);
        ui.prefs.edit().remove("pending_widget").remove("pending_widget_for").apply();
        if (WidgetPages.isStack(target)) {
            List<List<WidgetPages.Widget>> pages = layout.widgetPages();
            Map<String, Integer> heights = naturalHeightsDp(a, awm, pages);
            AppWidgetProviderInfo info = awm.getAppWidgetInfo(id);
            if (info != null) heights.put(String.valueOf(id), naturalHeightDp(a, info));
            layout.addStackWidget(Math.max(0, WidgetPages.pageOf(target)), String.valueOf(id), heights, panelCapacityDp(a));
        } else {
            JSONObject f = layout.folder(target);
            List<String> w = Layout.strings(f.optJSONArray("widgets"));
            w.add(String.valueOf(id));
            try {
                if (!f.has("name") && !target.equals("button")) f.put("name", ui.tr("Folder")); // the button's pop-up takes its name from the app
                f.put("widgets", new JSONArray(w));
            } catch (Exception ignored) { return; }
            layout.saveFolder(target, f);
        }
        refresh.run();
    }

    /** The bind permission or the widget's own setup screen answered. */
    void onResult(int req, int res) {
        if (req != REQ_BIND && req != REQ_CONF) return;
        if (pending < 0) pending = ui.prefs.getInt("pending_widget", -1); // the home was recreated meanwhile
        if (pending < 0) return;
        if (res != Activity.RESULT_OK) { host.deleteAppWidgetId(pending); pending = -1; ui.prefs.edit().remove("pending_widget").remove("pending_widget_for").apply(); return; }
        if (req == REQ_BIND) configure(pending); else add(pending);
    }
}
