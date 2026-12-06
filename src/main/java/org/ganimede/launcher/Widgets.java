package org.ganimede.launcher;

import org.ganimede.launcher.core.WidgetPages;
import org.ganimede.launcher.core.WidgetSize;
import org.ganimede.launcher.core.PanelFrame;
import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Bundle;
import android.os.UserHandle;
import android.view.View;
import android.view.ViewGroup;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowInsets;
import android.util.SizeF;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** App-widget hosting, picking and binding for the widget panel and pop-up folders. */
final class Widgets {
    static final int REQ_RECONFIGURE = 14;
    private static final int REQ_BIND = 11, REQ_CONF = 12;
    private static final Executor UPDATES = Executors.newSingleThreadExecutor();

    private final Activity a;
    private final Ui ui;
    private final Layout layout;
    private final Runnable refresh;
    private final Handler handler;
    private final AppWidgetHost host;
    private final AppWidgetManager awm;
    private String target = "stack";
    private int pending = -1;
    private int panelCapacity;
    private String addedPanelWidget;
    /** One live host view per id: a rebuild moves these views instead of recreating their remote UI. */
    private final Map<String, AppWidgetHostView> views = new HashMap<>();

    Widgets(Activity a, Ui ui, Layout layout, Handler handler, Runnable refresh) {
        this.a = a;
        this.ui = ui;
        this.layout = layout;
        this.refresh = refresh;
        this.handler = handler;
        host = new AppWidgetHost(a, 1024) {
            @Override protected AppWidgetHostView onCreateView(Context context, int id, AppWidgetProviderInfo info) {
                AppWidgetHostView view = new HostView(context);
                view.setExecutor(UPDATES); // inflate RemoteViews and load their images off the opening frame
                return view;
            }
        };
        awm = AppWidgetManager.getInstance(a);
    }

    /**
     * A hosted widget whose long-click listener (a pop-up's "Remove widget") also fires over the widget's own buttons,
     * as Launcher3's widgets do; the rest of that touch is then taken from them, so no button is pressed. Without a
     * listener (the widget panel, which handles its own presses) it is a plain AppWidgetHostView.
     */
    private static final class HostView extends AppWidgetHostView {
        private final GestureDetector press;
        private boolean held; // a long press fired during this touch

        HostView(Context c) {
            super(c);
            press = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
                @Override public void onLongPress(MotionEvent e) {
                    held = performLongClick();
                    if (!held) return;
                    requestDisallowInterceptTouchEvent(false); // a widget's list may have disallowed it on DOWN
                    getParent().requestDisallowInterceptTouchEvent(true); // nor scrolls nor pulls the pop-up away
                }
            });
        }

        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) held = false;
            if (isLongClickable()) press.onTouchEvent(e);
            return super.dispatchTouchEvent(e);
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent e) {
            return held || super.onInterceptTouchEvent(e);
        }

        //noinspection ClickableViewAccessibility: the long press is detected in dispatchTouchEvent; TalkBack calls performLongClick
        @Override public boolean onTouchEvent(MotionEvent e) {
            return held || isLongClickable() || super.onTouchEvent(e); // long-clickable: keep the touch, press detects it
        }
    }

    /**
     * The Home is started; the host listens (a synchronous call into the system) only once a widget is on screen;
     * wanted: one was shown before the start (a panel rebuilt in onCreate).
     */
    private boolean started, listening, wanted;

    /**
     * The Home came to the front. A return with no widget showing makes no call: a widget shown later starts the
     * listening in {@link #view}, which delivers every update it missed (Android keeps them for the host's views).
     */
    void start() {
        started = true;
        boolean shown = wanted;
        for (AppWidgetHostView v : views.values()) shown |= v.isAttachedToWindow();
        wanted = false;
        if (shown) listen();
    }

    private void listen() {
        if (listening) return;
        if (!started) { wanted = true; return; }
        listening = true;
        try {
            host.startListening();
        } catch (Exception ignored) {
            // Widget service restarting; widgets refresh on the next start.
        }
    }

    void stop() {
        started = false;
        if (!listening) return;
        listening = false;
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
        return view(stored, 0, false, 0, a.getResources().getDisplayMetrics().widthPixels);
    }

    /** A widget page's host view, at its chosen height or its provider's natural height. */
    View panelView(WidgetPages.Widget widget, int capacityDp, int availableWidth) {
        return view(widget.id, widget.height, true, capacityDp, availableWidth);
    }

    private View view(String stored, int chosenHeightDp, boolean panel, int capacityDp, int availableWidth) {
        int id = id(stored);
        if (id < 0) return null;
        AppWidgetProviderInfo info = awm.getAppWidgetInfo(id);
        String key = String.valueOf(id);
        if (info == null) { views.remove(key); return null; }
        AppWidgetHostView v = views.get(key);
        if (v == null) {
            v = host.createView(a.getApplicationContext(), id, info);
            // the provider draws for the size it is told (some draw nothing untold): wherever the view goes (the
            // stack, a pop-up), each new laid-out size is passed on
            v.addOnLayoutChangeListener((x, l, t, r, b, ol, ot, or, ob) -> {
                if (r - l != or - ol || b - t != ob - ot) size(x, r - l, b - t);
            });
            views.put(key, v);
        }
        listen();
        if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v); // shown once: moves to its new parent
        v.setId(panel ? R.id.widget_panel_widget : View.NO_ID);
        WidgetSize natural = naturalSizePx(a, info, availableWidth);
        int h = chosenHeightDp > 0 ? chosenHeightDp : naturalHeightDp(a, info);
        h = WidgetPages.shownHeight(h, capacityDp);
        v.setLayoutParams(panel ? new FrameLayout.LayoutParams(natural.width(), ui.dp(h), Gravity.TOP | Gravity.CENTER_HORIZONTAL)
                : new LinearLayout.LayoutParams(-1, ui.dp(h)));
        return v;
    }

    /** The natural height in dp of every widget in the pages whose provider is still installed. */
    static Map<String, Integer> naturalHeightsDp(Context context, AppWidgetManager manager,
                                                 List<List<WidgetPages.Widget>> pages) {
        Map<String, Integer> heights = new HashMap<>();
        for (List<WidgetPages.Widget> page : pages) for (WidgetPages.Widget widget : page) {
            int widgetId = id(widget.id);
            AppWidgetProviderInfo info = widgetId < 0 ? null : manager.getAppWidgetInfo(widgetId);
            if (info != null) heights.put(widget.id, naturalHeightDp(context, info));
        }
        return heights;
    }

    private static WidgetSize naturalSizePx(Context context, AppWidgetProviderInfo info, int availableWidth) {
        float density = context.getResources().getDisplayMetrics().density;
        Rect padding = AppWidgetHostView.getDefaultPaddingForWidget(context, info.provider, null);
        int portraitWidth = Math.round(context.getResources().getConfiguration().smallestScreenWidthDp * density);
        return WidgetSize.natural(info.minWidth, info.minHeight,
                Build.VERSION.SDK_INT >= 31 ? info.targetCellWidth : 0,
                Build.VERSION.SDK_INT >= 31 ? info.targetCellHeight : 0, portraitWidth,
                padding.left + padding.right, padding.top + padding.bottom,
                Build.VERSION.SDK_INT >= 31 ? info.maxResizeWidth : 0,
                availableWidth);
    }

    static int naturalHeightDp(Context context, AppWidgetProviderInfo info) {
        return Math.max(1, (int) Math.ceil(naturalSizePx(context, info, context.getResources().getDisplayMetrics().widthPixels).height()
                / context.getResources().getDisplayMetrics().density));
    }

    /** The same frame for the live panel and pin requests, including bars/cut-outs and multi-window bounds. */
    static FrameLayout.LayoutParams panelFrame(Activity activity) {
        float density = activity.getResources().getDisplayMetrics().density;
        Rect bounds;
        int top = 0, bottom = 0;
        if (Build.VERSION.SDK_INT >= 30) {
            android.view.WindowMetrics metrics = activity.getWindowManager().getCurrentWindowMetrics();
            bounds = metrics.getBounds();
            android.graphics.Insets insets = metrics.getWindowInsets().getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            top = insets.top;
            bottom = insets.bottom;
        } else {
            View decor = activity.getWindow().getDecorView();
            bounds = new Rect(0, 0, decor.getHeight() > 0 ? decor.getWidth() : activity.getResources().getDisplayMetrics().widthPixels,
                    decor.getHeight() > 0 ? decor.getHeight() : activity.getResources().getDisplayMetrics().heightPixels);
            WindowInsets insets = decor.getRootWindowInsets();
            if (insets != null) { top = insets.getSystemWindowInsetTop(); bottom = insets.getSystemWindowInsetBottom(); }
        }
        int topGap = Math.max(Math.round(PanelFrame.topDp(0) * density), top);
        int bottomGap = Math.max(Math.round(PanelFrame.bottomGapDp(0) * density), bottom);
        FrameLayout.LayoutParams frame = new FrameLayout.LayoutParams(-1, Math.max(0, bounds.height() - topGap - bottomGap), Gravity.RIGHT | Gravity.TOP);
        frame.topMargin = topGap;
        frame.bottomMargin = bottomGap;
        return frame;
    }

    static int panelCapacityDp(Activity activity) {
        return PanelFrame.capacityDp((int) (panelFrame(activity).height / activity.getResources().getDisplayMetrics().density),
                WidgetPanel.HEADER_DP, WidgetPanel.BAR_DP);
    }

    void panelCapacity(int capacity) { panelCapacity = capacity; }

    String takeAddedPanelWidget() {
        String id = addedPanelWidget;
        addedPanelWidget = null;
        return id;
    }

    private void size(View view, int width, int height) {
        if (!(view instanceof AppWidgetHostView) || width <= 0 || height <= 0) return;
        float density = a.getResources().getDisplayMetrics().density;
        AppWidgetHostView hostView = (AppWidgetHostView) view;
        // Both framework overloads subtract their default padding themselves.
        if (Build.VERSION.SDK_INT >= 31)
            UPDATES.execute(() -> hostView.updateAppWidgetSize(new Bundle(), List.of(new SizeF(width / density, height / density))));
        else UPDATES.execute(() -> hostView.updateAppWidgetSize(new Bundle(), Math.round(width / density), Math.round(height / density),
                Math.round(width / density), Math.round(height / density)));
    }

    /** Frees the widgets of a folder being deleted. */
    void deleteAll(List<String> stored) {
        for (String w : stored) delete(w);
    }

    /** Frees a widget taken off the stack or out of a folder, unless the stack still holds it. */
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
            Map<AppWidgetProviderInfo, Drawable> previews = new HashMap<>();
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
                Drawable preview = null;
                try {
                    int dpi = a.getResources().getDisplayMetrics().densityDpi;
                    preview = info.loadPreviewImage(a, dpi);
                } catch (RuntimeException removed) { /* the app can disappear while the picker loads */ }
                if (preview == null) try { preview = info.loadIcon(a, a.getResources().getDisplayMetrics().densityDpi); }
                catch (RuntimeException removed) { /* use the default icon if the provider is gone */ }
                previews.put(info, preview == null ? pm.getDefaultActivityIcon() : preview);
            }
            Integer[] order = new Integer[names.size()];
            for (int i = 0; i < order.length; i++) order[i] = i;
            Arrays.sort(order, (x, y) -> names.get(x).compareToIgnoreCase(names.get(y)));
            List<AppWidgetProviderInfo> sorted = new ArrayList<>();
            Map<AppWidgetProviderInfo, String> labels = new HashMap<>();
            for (int i : order) { sorted.add(l.get(i)); labels.put(l.get(i), names.get(i)); }
            handler.post(() -> {
                if (a.isDestroyed()) return;
                ArrayAdapter<AppWidgetProviderInfo> adapter = new ArrayAdapter<>(ui.dialogContext(), 0, sorted) {
                    @Override public View getView(int position, View recycled, ViewGroup parent) {
                        LinearLayout row;
                        if (recycled instanceof LinearLayout) row = (LinearLayout) recycled;
                        else {
                            row = new LinearLayout(a);
                            row.setGravity(Gravity.CENTER_VERTICAL);
                            row.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8));
                            ImageView image = new ImageView(a);
                            image.setId(R.id.widget_picker_preview);
                            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                            image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                            row.addView(image, new LinearLayout.LayoutParams(ui.dp(88), ui.dp(64)));
                            TextView label = ui.plain(16, false, ui.pal().text);
                            label.setPadding(ui.dp(12), 0, 0, 0);
                            row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
                        }
                        AppWidgetProviderInfo info = getItem(position);
                        ((ImageView) row.getChildAt(0)).setImageDrawable(previews.get(info));
                        ((TextView) row.getChildAt(1)).setText(labels.get(info));
                        return row;
                    }
                };
                ui.ask().setTitle(ui.tr("Add widget"))
                        .setAdapter(R.id.widget_picker_list, adapter, (d, w) -> bind(adapter.getItem(w), forTarget)).show();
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

    boolean reconfigurable(String stored) {
        if (Build.VERSION.SDK_INT < 28) return false;
        AppWidgetProviderInfo info = awm.getAppWidgetInfo(id(stored));
        return info != null && info.configure != null
                && (info.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE) != 0;
    }

    boolean reconfigure(String stored) {
        if (!reconfigurable(stored)) return false;
        try {
            host.startAppWidgetConfigureActivityForResult(a, id(stored), 0, REQ_RECONFIGURE, null);
            return true;
        } catch (RuntimeException unavailable) {
            Ui.cantOpen(a);
            return false;
        }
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
            layout.addStackWidget(Math.max(0, WidgetPages.pageOf(target)), String.valueOf(id), heights,
                    panelCapacity > 0 ? panelCapacity : panelCapacityDp(a));
            addedPanelWidget = String.valueOf(id);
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
