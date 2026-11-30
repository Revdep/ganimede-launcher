package org.ganimede.launcher;

import org.ganimede.launcher.core.FolderLook;
import org.ganimede.launcher.core.WidgetPages;

import android.graphics.Color;
import android.widget.ScrollView;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The fixed-page widget carousel shown by {@link Motion#side}. */
final class WidgetPanel {
    static final int HEADER_DP = 72, BAR_DP = 64;
    private static final int GAP_DP = 20;

    private final Ui ui;
    private final Layout layout;
    private final Widgets widgets;
    private Motion motion;
    private FrameLayout panel;
    private HorizontalScrollView carousel;
    private LinearLayout pagesRow;
    private View firstHeader;
    private int screenWidth, firstOffset;

    WidgetPanel(Ui ui, Layout layout, Widgets widgets) {
        this.ui = ui;
        this.layout = layout;
        this.widgets = widgets;
    }

    void show() {
        if (motion != null && motion.isShowing() && !motion.closing()) return;
        build();
        motion = Motion.side(ui, panel, firstHeader).themed();
        motion.setOnDismissListener(d -> detach());
        motion.show();
    }

    void refreshIfOpen() {
        if (motion != null && motion.isShowing() && !motion.closing()) rebuild();
    }

    private void build() {
        screenWidth = ui.a.getResources().getDisplayMetrics().widthPixels;
        panel = new FrameLayout(ui.a);
        panel.setId(R.id.widget_panel);
        panel.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));

        carousel = new HorizontalScrollView(ui.a);
        carousel.setId(R.id.widget_panel_carousel);
        carousel.setHorizontalScrollBarEnabled(false);
        carousel.setOverScrollMode(View.OVER_SCROLL_NEVER);
        carousel.setFillViewport(true);
        pagesRow = new LinearLayout(ui.a);
        pagesRow.setOrientation(LinearLayout.HORIZONTAL);
        carousel.addView(pagesRow, new HorizontalScrollView.LayoutParams(-2, -1));
        panel.addView(carousel, new FrameLayout.LayoutParams(-1, -1));
        rebuild();

        //noinspection ClickableViewAccessibility: it only chooses the nearest fixed page after the scroll view swiped
        carousel.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_UP) v.post(this::snap);
            return false;
        });
        carousel.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r > l && (ol == or || r - l != or - ol)) carousel.scrollTo(firstOffset, 0);
        });
    }

    private void rebuild() {
        pagesRow.removeAllViews();
        int gap = ui.dp(GAP_DP);
        firstOffset = Math.max(0, screenWidth - gap);

        View dismiss = new View(ui.a);
        dismiss.setId(R.id.widget_panel_dismiss_page);
        dismiss.setBackgroundColor(Color.TRANSPARENT);
        dismiss.setOnClickListener(v -> motion.dismiss());
        pagesRow.addView(dismiss, new LinearLayout.LayoutParams(screenWidth, -1));

        List<List<WidgetPages.Widget>> saved = layout.widgetPages();
        Map<String, Integer> heights = widgets.naturalHeightsDp(saved);
        List<List<WidgetPages.Widget>> shown = WidgetPages.spill(saved, heights, Widgets.panelCapacityDp(ui.a));
        if (shown.isEmpty()) shown = new ArrayList<>(List.of(new ArrayList<>()));
        for (int page = 0; page < shown.size(); page++) {
            int savedPage = savedPage(saved, shown.get(page));
            View built = page(shown.get(page), page, shown.size(), savedPage);
            int width = page == 0 ? screenWidth - gap : screenWidth;
            pagesRow.addView(built, new LinearLayout.LayoutParams(width, -1));
        }
        applyLook();
        carousel.post(() -> carousel.scrollTo(firstOffset, 0));
    }

    private static int savedPage(List<List<WidgetPages.Widget>> saved, List<WidgetPages.Widget> shown) {
        if (shown.isEmpty()) return 0;
        for (int page = 0; page < saved.size(); page++) if (saved.get(page).contains(shown.get(0))) return page;
        return saved.size();
    }

    private View page(List<WidgetPages.Widget> widgetPage, int page, int count, int savedPage) {
        LinearLayout root = new LinearLayout(ui.a);
        root.setId(R.id.widget_panel_page);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground(page == 0));
        root.setClipToOutline(page == 0);

        LinearLayout header = new LinearLayout(ui.a);
        header.setId(R.id.widget_panel_header);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPaddingRelative(ui.dp(24), 0, ui.dp(16), 0);
        if (page == 0) {
            TextView title = ui.text(22, true);
            title.setId(R.id.widget_panel_title);
            title.setText(ui.tr("Widget"));
            header.addView(title);
        }
        root.addView(header, new LinearLayout.LayoutParams(-1, ui.dp(HEADER_DP)));
        if (page == 0) firstHeader = header;

        LinearLayout content = new LinearLayout(ui.a);
        content.setId(R.id.widget_panel_content);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPaddingRelative(ui.dp(16), 0, ui.dp(16), 0);
        for (WidgetPages.Widget widget : widgetPage) {
            View view = widgets.panelView(widget);
            if (view != null) content.addView(view);
        }
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bar = new LinearLayout(ui.a);
        bar.setId(R.id.widget_panel_bar);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout dots = new LinearLayout(ui.a);
        dots.setId(R.id.widget_panel_dots);
        dots.setGravity(Gravity.CENTER);
        for (int i = 0; i < count; i++) {
            View dot = new View(ui.a);
            dot.setId(R.id.widget_panel_dot);
            dot.setSelected(i == page);
            GradientDrawable shape = new GradientDrawable();
            shape.setShape(GradientDrawable.OVAL);
            shape.setColor(i == page ? ui.accent : 0x66999999);
            dot.setBackground(shape);
            LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(ui.dp(8), ui.dp(8));
            dotLp.setMargins(ui.dp(5), 0, ui.dp(5), 0);
            dots.addView(dot, dotLp);
        }
        bar.addView(dots, new LinearLayout.LayoutParams(0, -1, 1));
        TextView add = button("+", ui.tr("Add widget"));
        add.setId(R.id.widget_panel_add);
        int targetPage = savedPage + 1;
        add.setOnClickListener(v -> widgets.pick(targetPage == 1 ? "stack" : "stack:" + targetPage));
        bar.addView(add, new LinearLayout.LayoutParams(ui.dp(56), -1));
        TextView settings = button("⚙", ui.tr("Settings"));
        settings.setId(R.id.widget_panel_settings);
        settings.setOnClickListener(v -> showLook());
        bar.addView(settings, new LinearLayout.LayoutParams(ui.dp(56), -1));
        root.addView(bar, new LinearLayout.LayoutParams(-1, ui.dp(BAR_DP)));
        return root;
    }

    private TextView button(String glyph, String description) {
        TextView button = ui.text(28, false);
        button.setGravity(Gravity.CENTER);
        button.setText(glyph);
        button.setContentDescription(description);
        button.setBackground(ui.a.getDrawable(android.R.drawable.list_selector_background));
        return button;
    }

    private FolderLook look() {
        return FolderLook.resolve(ui.prefs.getInt(WidgetPages.BACKGROUND_KEY, FolderLook.DEFAULT_BACKGROUND),
                ui.prefs.getInt(WidgetPages.ALPHA_KEY, FolderLook.defaultAlpha(ui.light())), null,
                FolderLook.DEFAULT_BACKGROUND, 0, FolderLook.DEFAULT_COLUMNS, ui.systemDark());
    }

    /** The gear's pop-up: the folders' colour and opacity controls, no columns; every change restyles the open pages. */
    private void showLook() {
        Runnable[] draw = new Runnable[1];
        SettingsKit kit = new SettingsKit(ui.a, ui.prefs, () -> draw[0].run(), page -> {}, () -> {});
        kit.box.setOrientation(LinearLayout.VERTICAL);
        draw[0] = () -> {
            applyLook();
            kit.box.removeAllViews();
            LinearLayout card = kit.card();
            card.setId(R.id.widget_panel_look);
            FolderControls.add(kit, card, ui.prefs.getInt(WidgetPages.BACKGROUND_KEY, FolderLook.DEFAULT_BACKGROUND),
                    ui.prefs.getInt(WidgetPages.ALPHA_KEY, FolderLook.defaultAlpha(ui.light())), 0,
                    v -> kit.put(WidgetPages.BACKGROUND_KEY, v), v -> { kit.save(WidgetPages.ALPHA_KEY, v); applyLook(); }, null);
        };
        draw[0].run();
        ScrollView scroll = new ScrollView(ui.a);
        scroll.addView(kit.box);
        ui.ask().setTitle(ui.tr("Settings")).setView(scroll).setNegativeButton(ui.tr("Close"), null).show();
    }

    private void applyLook() {
        if (pagesRow == null) return;
        FolderLook look = look();
        for (int i = 1; i < pagesRow.getChildCount(); i++) {
            View page = pagesRow.getChildAt(i);
            page.setBackground(pageBackground(i == 1));
            for (int id : new int[]{R.id.widget_panel_title, R.id.widget_panel_add, R.id.widget_panel_settings}) {
                TextView text = page.findViewById(id);
                if (text != null) text.setTextColor(look.text());
            }
        }
    }

    private GradientDrawable pageBackground(boolean rounded) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(look().color());
        if (rounded) {
            float r = ui.dp(28);
            background.setCornerRadii(new float[]{r, r, 0, 0, 0, 0, r, r});
        }
        return background;
    }

    private void snap() {
        int x = carousel.getScrollX();
        int closest = 0, distance = Math.abs(x);
        int[] starts = new int[Math.max(1, pagesRow.getChildCount())];
        starts[0] = 0;
        if (starts.length > 1) starts[1] = firstOffset;
        for (int i = 2; i < starts.length; i++) starts[i] = screenWidth + (screenWidth - ui.dp(GAP_DP)) + (i - 2) * screenWidth;
        for (int start : starts) if (Math.abs(x - start) < distance) {
            closest = start;
            distance = Math.abs(x - start);
        }
        if (closest == 0) motion.dismiss();
        else carousel.smoothScrollTo(closest, 0);
    }

    private void detach() {
        if (pagesRow != null) pagesRow.removeAllViews();
        motion = null;
        panel = null;
        carousel = null;
        pagesRow = null;
        firstHeader = null;
    }
}
