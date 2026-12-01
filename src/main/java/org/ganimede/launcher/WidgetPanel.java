package org.ganimede.launcher;

import org.ganimede.launcher.core.FolderLook;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.WidgetPages;

import android.content.ClipData;
import android.graphics.Color;
import android.widget.ScrollView;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Bundle;
import android.view.DragEvent;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.ViewGroup;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The fixed-page widget carousel shown by {@link Motion#side}. */
final class WidgetPanel {
    static final int HEADER_DP = 72, BAR_DP = 64;
    private static final int GAP_DP = 20, TOUCH_DP = WidgetPages.HANDLE_MIN_DP, HANDLE_BAR_DP = 28;

    private final Ui ui;
    private final Layout layout;
    private final Widgets widgets;
    private Motion motion;
    private FrameLayout panel;
    private HorizontalScrollView carousel;
    private LinearLayout pagesRow;
    private View firstHeader;
    private int screenWidth, firstOffset;
    private View edge;
    /** The widget being edited (long-pressed): it alone shows the remove button and the height handle. */
    private FrameLayout editing;

    WidgetPanel(Ui ui, Layout layout, Widgets widgets) {
        this.ui = ui;
        this.layout = layout;
        this.widgets = widgets;
    }

    void show() {
        if (motion != null && motion.isShowing() && !motion.closing()) return;
        build();
        Motion m = Motion.side(ui, panel, firstHeader).themed().onBack(() -> {
            if (editing == null) return false;
            exitEdit();
            return true;
        });
        motion = m;
        m.setOnDismissListener(d -> { if (motion == m) detach(); }); // a newer panel's own motion is not this one's to tear down
        m.show();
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
        edge = edgeStrip();
        panel.addView(edge, new FrameLayout.LayoutParams(ui.dp(32), -1, Gravity.END));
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
        editing = null;
        pagesRow.removeAllViews();
        int gap = ui.dp(GAP_DP);
        firstOffset = Math.max(0, screenWidth - gap);

        View dismiss = new View(ui.a);
        dismiss.setId(R.id.widget_panel_dismiss_page);
        dismiss.setBackgroundColor(Color.TRANSPARENT);
        dismiss.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); // Back closes it for screen readers
        dismiss.setOnClickListener(v -> motion.dismiss());
        pagesRow.addView(dismiss, new LinearLayout.LayoutParams(screenWidth, -1));

        List<List<WidgetPages.Widget>> saved = layout.widgetPages();
        Map<String, Integer> heights = Widgets.naturalHeightsDp(ui.a, android.appwidget.AppWidgetManager.getInstance(ui.a), saved);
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

        LinearLayout content = new EditableContent();
        content.setId(R.id.widget_panel_content);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPaddingRelative(ui.dp(16), 0, ui.dp(16), 0);
        for (WidgetPages.Widget widget : widgetPage) {
            View view = widgets.panelView(widget);
            if (view != null) content.addView(cell(widget.id, view));
        }
        content.setOnClickListener(v -> exitEdit());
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
        ImageView add = button("plus", ui.tr("Add widget"));
        add.setId(R.id.widget_panel_add);
        int targetPage = savedPage + 1;
        add.setOnClickListener(v -> widgets.pick(targetPage == 1 ? "stack" : "stack:" + targetPage));
        bar.addView(add, new LinearLayout.LayoutParams(ui.dp(56), -1));
        ImageView settings = button("gear", ui.tr("Settings"));
        settings.setId(R.id.widget_panel_settings);
        settings.setOnClickListener(v -> showLook());
        bar.addView(settings, new LinearLayout.LayoutParams(ui.dp(56), -1));
        root.addView(bar, new LinearLayout.LayoutParams(-1, ui.dp(BAR_DP)));
        return root;
    }
    private FrameLayout cell(String id, View widget) {
        FrameLayout cell = new FrameLayout(ui.a);
        cell.setId(R.id.widget_panel_cell);
        cell.setTag(id);
        cell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        widget.setLayoutParams(new FrameLayout.LayoutParams(-1, widget.getLayoutParams().height));
        cell.addView(widget);
        cell.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_grow, ui.tr("Taller")));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_shrink, ui.tr("Shorter")));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_move_later, ui.tr("Move to the next page")));
            }

            @Override
            public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action == R.id.action_grow || action == R.id.action_shrink) {
                    FrameLayout c = (FrameLayout) host;
                    resize(c, heightDp(c) + (action == R.id.action_grow ? 1 : -1) * WidgetPages.HANDLE_STEP_DP, true);
                } else if (action == R.id.action_move_later) moveToNewPage(host);
                else return super.performAccessibilityAction(host, action, args);
                return true;
            }
        });
        return cell;
    }

    private static int heightDp(FrameLayout cell) {
        return Math.round(cell.getChildAt(0).getLayoutParams().height
                / cell.getResources().getDisplayMetrics().density);
    }

    /** Gives the widget the handle's height for a finger at {@code requestedDp}; saves it when {@code save}. */
    private void resize(FrameLayout cell, int requestedDp, boolean save) {
        int others = 0;
        ViewGroup page = (ViewGroup) cell.getParent();
        for (int i = 0; i < page.getChildCount(); i++)
            if (page.getChildAt(i) != cell) others += heightDp((FrameLayout) page.getChildAt(i));
        // the page's real room: the stop is the bottom of what is drawn, whatever the system bars take
        int room = (int) (page.getHeight() / cell.getResources().getDisplayMetrics().density);
        int height = WidgetPages.handleHeight(requestedDp, others, room);
        setHeightDp(cell, height);
        if (save) layout.resizeStackWidget((String) cell.getTag(), height);
    }

    private void setHeightDp(FrameLayout cell, int dp) {
        View widget = cell.getChildAt(0);
        ViewGroup.LayoutParams lp = widget.getLayoutParams();
        lp.height = ui.dp(dp);
        widget.setLayoutParams(lp);
    }

    private void moveToNewPage(View cell) {
        layout.moveStackWidgetToNewPage((String) cell.getTag());
        cell.post(this::rebuild);
    }

    private void enter(FrameLayout cell) {
        if (editing == cell) return;
        exitEdit();
        editing = cell;
        cell.setForeground(outline());
        ImageView remove = glyphView("close", ui.tr("Remove widget"), 12, 12);
        remove.setId(R.id.widget_panel_remove);
        remove.setBackground(pageBackground(false));
        remove.setOnClickListener(v -> ui.ask().setMessage(ui.tr("Remove this widget from the panel?"))
                .setNegativeButton(ui.tr("Cancel"), null)
                .setPositiveButton(ui.tr("Remove"), (d, which) -> remove(cell)).show());
        cell.addView(remove, new FrameLayout.LayoutParams(ui.dp(TOUCH_DP), ui.dp(TOUCH_DP), Gravity.TOP | Gravity.END));
        View handle = new View(ui.a);
        handle.setId(R.id.widget_panel_handle);
        handle.setBackground(new InsetDrawable(handleLook(), 0, ui.dp(TOUCH_DP - HANDLE_BAR_DP), 0, 0)); // the bar sits at the bottom
        //noinspection ClickableViewAccessibility: a drag; Taller and Shorter are its accessibility actions
        handle.setOnTouchListener(new View.OnTouchListener() {
            private float downY;
            private int startDp;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                int action = e.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    downY = e.getRawY();
                    startDp = heightDp(cell);
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                } else if (action == MotionEvent.ACTION_CANCEL) setHeightDp(cell, startDp); // the system took the gesture: nothing saved
                else if (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP)
                    resize(cell, startDp + Math.round((e.getRawY() - downY) / v.getResources().getDisplayMetrics().density),
                            action == MotionEvent.ACTION_UP);
                return true;
            }
        });
        cell.addView(handle, new FrameLayout.LayoutParams(-1, ui.dp(TOUCH_DP), Gravity.BOTTOM));
    }

    private void exitEdit() {
        if (editing == null) return;
        editing.setForeground(null);
        editing.removeViewAt(2);
        editing.removeViewAt(1);
        editing = null;
    }

    private void remove(FrameLayout cell) {
        String id = (String) cell.getTag();
        layout.removeStackWidget(id);
        widgets.delete(id);
        rebuild();
    }

    private GradientDrawable outline() {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(ui.dp(12));
        g.setStroke(ui.dp(2), ui.accent);
        return g;
    }

    private GradientDrawable handleLook() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Colors.alpha(ui.accent, 0xB0));
        g.setCornerRadii(new float[]{0, 0, 0, 0, ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12)});
        return g;
    }

    /** The strip along the right edge that a widget being dragged is dropped on to get a page of its own. */
    private View edgeStrip() {
        View strip = new View(ui.a);
        strip.setVisibility(View.GONE); // shown only while a widget is dragged, before the drag starts so it hears of it
        strip.setOnDragListener((v, e) -> {
            if (!(e.getLocalState() instanceof FrameLayout)) return false;
            switch (e.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED:
                case DragEvent.ACTION_DRAG_EXITED: v.setBackgroundColor(Colors.alpha(ui.accent, 0x40)); break;
                case DragEvent.ACTION_DRAG_ENTERED: v.setBackgroundColor(Colors.alpha(ui.accent, 0xA0)); break;
                case DragEvent.ACTION_DROP: moveToNewPage((View) e.getLocalState()); break;
                case DragEvent.ACTION_DRAG_ENDED:
                    v.setVisibility(View.GONE);
                    ((View) e.getLocalState()).setAlpha(1);
                    break;
            }
            return true;
        });
        return strip;
    }

    private void drag(FrameLayout cell) {
        edge.setVisibility(View.VISIBLE);
        if (cell.startDragAndDrop(ClipData.newPlainText("widget", (String) cell.getTag()), new View.DragShadowBuilder(cell), cell, 0))
            cell.setAlpha(0.25f);
        else edge.setVisibility(View.GONE);
    }

    /**
     * A page's widgets. A long-press on one opens its edit mode (the gestures of its own view never reach a long-click
     * listener); the finger still down, moving on picks the widget up to drop on the edge strip.
     */
    private final class EditableContent extends LinearLayout {
        private final GestureDetector detector;
        private FrameLayout held;
        private float downX, downY;

        EditableContent() {
            super(ui.a);
            detector = new GestureDetector(ui.a, new GestureDetector.SimpleOnGestureListener() {
                @Override
                public void onLongPress(MotionEvent e) {
                    for (int i = 0; i < getChildCount(); i++) {
                        View child = getChildAt(i);
                        if (e.getY() < child.getTop() || e.getY() >= child.getBottom()) continue;
                        if (ui.haptics()) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                        enter((FrameLayout) child);
                        held = (FrameLayout) child;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return;
                    }
                }
            });
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            detector.onTouchEvent(e);
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { held = null; downX = e.getRawX(); downY = e.getRawY(); }
            return held != null; // the long-press is taken: the widget's own view gets a cancel and no click
        }

        //noinspection ClickableViewAccessibility: it only follows a held long-press; every other touch goes to super
        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (held == null) return super.onTouchEvent(e);
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_MOVE && Gestures.pickedUp(e.getRawX() - downX, e.getRawY() - downY, ui.slop())) {
                FrameLayout picked = held;
                held = null;
                drag(picked);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) held = null;
            return true;
        }
    }

    /** A Glyph in the panel's text colour (applyLook recolours it), padded {@code h} dp sideways and {@code v} up and down. */
    private ImageView glyphView(String name, String description, int h, int v) {
        ImageView view = new ImageView(ui.a);
        view.setImageDrawable(new Glyph(name, look().text()));
        view.setPadding(ui.dp(h), ui.dp(v), ui.dp(h), ui.dp(v));
        view.setContentDescription(description);
        return view;
    }

    private ImageView button(String glyph, String description) {
        ImageView button = glyphView(glyph, description, 16, 20);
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
            TextView title = page.findViewById(R.id.widget_panel_title);
            if (title != null) title.setTextColor(look.text());
            for (int id : new int[]{R.id.widget_panel_add, R.id.widget_panel_settings, R.id.widget_panel_remove}) {
                ImageView glyph = page.findViewById(id);
                if (glyph != null) ((Glyph) glyph.getDrawable()).setColor(look.text());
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
        edge = null;
        editing = null;
        panel = null;
        carousel = null;
        pagesRow = null;
        firstHeader = null;
    }
}
