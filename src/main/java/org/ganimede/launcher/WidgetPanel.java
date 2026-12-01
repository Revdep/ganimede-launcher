package org.ganimede.launcher;

import org.ganimede.launcher.core.FolderLook;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.Morph;
import org.ganimede.launcher.core.PanelFrame;
import org.ganimede.launcher.core.Snap;
import org.ganimede.launcher.core.WidgetPages;

import android.content.ClipData;
import android.content.res.ColorStateList;
import android.animation.ValueAnimator;
import android.animation.LayoutTransition;
import android.graphics.Color;
import android.widget.ScrollView;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.DragEvent;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.ViewGroup;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.Map;

/** The fixed-page widget carousel shown by {@link Motion#side}. */
final class WidgetPanel {
    static final int HEADER_DP = 72, BAR_DP = 60, GAP_DP = 20, CONTENT_PADDING_DP = 8;
    private static final int TOUCH_DP = WidgetPages.HANDLE_MIN_DP, HANDLE_BAR_DP = 28;

    private final Ui ui;
    private final Layout layout;
    private final Widgets widgets;
    private final QuickButton button;
    private Motion motion;
    private FrameLayout panel;
    private Carousel carousel;
    private LinearLayout pagesRow;
    private View firstHeader;
    private int screenWidth, firstOffset, currentPage, capacityDp;
    private View earlierEdge, laterEdge;
    private List<List<WidgetPages.Widget>> shownPages = List.of();
    private Map<String, Integer> naturalHeights;
    private String focusWidget;
    /** The widget being edited (long-pressed): it alone shows the remove button and the height handle. */
    private FrameLayout editing;

    WidgetPanel(Ui ui, Layout layout, Widgets widgets, QuickButton button) {
        this.ui = ui;
        this.layout = layout;
        this.widgets = widgets;
        this.button = button;
    }

    void show() {
        if (!Prefs.widgetPanelEnabled(ui.prefs)) return;
        if (motion != null && motion.isShowing() && !motion.closing()) return;
        android.os.Trace.beginSection("WidgetPanel.open");
        try {
            build();
            Motion m = Motion.side(ui, panel, firstHeader).themed().onBack(() -> {
                if (editing == null) return false;
                exitEdit();
                return true;
            });
            motion = m;
            m.frame(Widgets.panelFrame(ui.a));
            button.covered(true);
            m.setOnDismissListener(d -> { if (motion == m) detach(); }); // the old closing motion cannot tear down a new panel
            m.show();
        } finally { android.os.Trace.endSection(); }
    }

    void refreshIfOpen() {
        if (motion != null && motion.isShowing() && !motion.closing()) {
            if (!Prefs.widgetPanelEnabled(ui.prefs)) { motion.dismiss(); return; }
            motion.frame(Widgets.panelFrame(ui.a));
            rebuild();
        }
    }

    void saveState(Bundle state) {
        if (motion == null || !motion.isShowing() || motion.closing()) return;
        state.putInt("widget_panel_page", currentPage);
        if (!shownPages.get(currentPage).isEmpty())
            state.putString("widget_panel_anchor", shownPages.get(currentPage).get(0).id);
        if (editing != null) state.putString("widget_panel_editing", (String) editing.getTag());
    }

    void restoreState(Bundle state) {
        if (state == null || !state.containsKey("widget_panel_page")) return;
        show();
        if (panel == null) return;
        currentPage = state.getInt("widget_panel_page");
        focusWidget = state.getString("widget_panel_anchor");
        rebuild();
        restoreEditing(state.getString("widget_panel_editing"));
    }

    void destroy() {
        if (motion != null) motion.dismissNow();
    }

    private void build() {
        currentPage = 0;
        shownPages = List.of();
        editing = null;
        panel = new FrameLayout(ui.a);
        panel.setId(R.id.widget_panel);
        panel.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));

        carousel = new Carousel();
        carousel.setId(R.id.widget_panel_carousel);
        carousel.setHorizontalScrollBarEnabled(false);
        carousel.setOverScrollMode(View.OVER_SCROLL_NEVER);
        carousel.setFillViewport(true);
        pagesRow = new LinearLayout(ui.a);
        pagesRow.setOrientation(LinearLayout.HORIZONTAL);
        carousel.addView(pagesRow, new HorizontalScrollView.LayoutParams(-2, -1));
        panel.addView(carousel, new FrameLayout.LayoutParams(-1, -1));
        earlierEdge = edgeStrip(-1);
        laterEdge = edgeStrip(1);
        panel.addView(earlierEdge, new FrameLayout.LayoutParams(ui.dp(32), -1, Gravity.LEFT));
        panel.addView(laterEdge, new FrameLayout.LayoutParams(ui.dp(32), -1, Gravity.RIGHT));
        rebuild();
        FrameLayout builtPanel = panel;
        panel.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (panel != builtPanel || !builtPanel.isAttachedToWindow()) return;
            View content = builtPanel.findViewById(R.id.widget_panel_content);
            int room = Math.max(1, (int) (content.getHeight() / ui.a.getResources().getDisplayMetrics().density));
            if (r > l && (r - l != screenWidth || room != capacityDp)) builtPanel.post(() -> {
                if (panel == builtPanel) rebuild(r - l, room);
            });
        });
    }

    private void rebuild() {
        FrameLayout.LayoutParams frame = Widgets.panelFrame(ui.a);
        int width = ui.a.getResources().getDisplayMetrics().widthPixels;
        if (android.os.Build.VERSION.SDK_INT >= 30)
            width = ui.a.getWindowManager().getCurrentWindowMetrics().getBounds().width();
        int room = contentCapacity(frame.height);
        if (panel.getHeight() == frame.height && panel.getWidth() == width && pagesRow.getChildCount() > 1) {
            View content = pagesRow.getChildAt(1).findViewById(R.id.widget_panel_content);
            room = Math.max(1, (int) (content.getHeight() / ui.a.getResources().getDisplayMetrics().density));
        }
        rebuild(width, room);
    }

    private void rebuild(int width, int room) {
        String edited = editing == null ? null : (String) editing.getTag();
        String anchor = currentPage < shownPages.size() && !shownPages.get(currentPage).isEmpty()
                ? shownPages.get(currentPage).get(0).id : null;
        editing = null;
        pagesRow.removeAllViews();
        screenWidth = width;
        capacityDp = room;
        widgets.panelCapacity(capacityDp);
        int gap = ui.dp(GAP_DP);
        firstOffset = Math.max(0, screenWidth - gap);

        View dismiss = new View(ui.a);
        dismiss.setId(R.id.widget_panel_dismiss_page);
        dismiss.setBackgroundColor(Color.TRANSPARENT);
        dismiss.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); // Back closes it for screen readers
        dismiss.setOnClickListener(v -> motion.dismiss());
        pagesRow.addView(dismiss, new LinearLayout.LayoutParams(screenWidth, -1));

        List<List<WidgetPages.Widget>> saved = layout.widgetPages();
        naturalHeights = Widgets.naturalHeightsDp(ui.a, android.appwidget.AppWidgetManager.getInstance(ui.a), saved);
        List<List<WidgetPages.Widget>> present = WidgetPages.keepOnly(saved, naturalHeights.keySet());
        if (!WidgetPages.serialize(saved).equals(WidgetPages.serialize(present))) {
            layout.saveWidgetPages(present);
            saved = present;
        }
        shownPages = WidgetPages.spill(saved, naturalHeights, capacityDp);
        if (shownPages.isEmpty()) shownPages = List.of(List.of());
        String added = widgets.takeAddedPanelWidget();
        String focus = added != null ? added : focusWidget != null ? focusWidget : anchor;
        int destination = WidgetPages.shownPageOf(shownPages, focus);
        focusWidget = null;
        if (destination >= 0) currentPage = destination;
        currentPage = Math.max(0, Math.min(currentPage, shownPages.size() - 1));
        for (int page = 0; page < shownPages.size(); page++) {
            int savedPage = savedPage(saved, shownPages.get(page));
            View built = page(shownPages.get(page), page, shownPages.size(), savedPage);
            int pageWidth = page == 0 ? screenWidth - gap : screenWidth;
            pagesRow.addView(built, new LinearLayout.LayoutParams(pageWidth, -1));
        }
        if (motion != null && !motion.closing()) motion.header(firstHeader);
        restoreEditing(edited);
        applyLook();
        Carousel builtCarousel = carousel;
        builtCarousel.post(() -> {
            if (carousel == builtCarousel) builtCarousel.place(pageStart(currentPage), false);
        });
    }

    private void restoreEditing(String id) {
        if (id == null) return;
        for (int i = 1; i < pagesRow.getChildCount(); i++) {
            ViewGroup content = pagesRow.getChildAt(i).findViewById(R.id.widget_panel_content);
            for (int c = 0; c < content.getChildCount(); c++)
                if (id.equals(content.getChildAt(c).getTag())) { enter((FrameLayout) content.getChildAt(c)); return; }
        }
    }

    private int contentCapacity(int panelHeight) {
        return PanelFrame.capacityDp((int) (panelHeight / ui.a.getResources().getDisplayMetrics().density), HEADER_DP, BAR_DP);
    }

    private int pageStart(int page) { return firstOffset + page * screenWidth; }

    private void showPage(int page) {
        currentPage = Math.max(0, Math.min(page, shownPages.size() - 1));
        carousel.place(pageStart(currentPage), true);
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

        FrameLayout header = new FrameLayout(ui.a);
        header.setId(R.id.widget_panel_header);
        header.setPaddingRelative(ui.dp(24), 0, ui.dp(16), 0);
        if (page == 0) {
            TextView title = ui.text(22, true);
            title.setId(R.id.widget_panel_title);
            title.setText(ui.tr("Widget"));
            header.addView(title, new FrameLayout.LayoutParams(-2, -2, Gravity.START | Gravity.CENTER_VERTICAL));
        }
        root.addView(header, new LinearLayout.LayoutParams(-1, ui.dp(HEADER_DP)));
        if (page == 0) firstHeader = header;

        LinearLayout content = new EditableContent();
        content.setId(R.id.widget_panel_content);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPaddingRelative(ui.dp(CONTENT_PADDING_DP), 0, ui.dp(CONTENT_PADDING_DP), 0);
        int availableWidth = screenWidth - (page == 0 ? ui.dp(GAP_DP) : 0) - 2 * ui.dp(CONTENT_PADDING_DP);
        for (WidgetPages.Widget widget : widgetPage) {
            View view = widgets.panelView(widget, capacityDp, availableWidth);
            if (view != null) content.addView(cell(widget.id, view));
        }
        content.setOnClickListener(v -> exitEdit());
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

        FrameLayout bar = new FrameLayout(ui.a);
        bar.setId(R.id.widget_panel_bar);
        FrameLayout dots = new PageDots();
        dots.setId(R.id.widget_panel_dots);
        for (int i = 0; i < count; i++) {
            View dot = new View(ui.a);
            dot.setId(R.id.widget_panel_dot);
            dot.setSelected(i == page);
            dot.setContentDescription(String.format(ui.tr("Page %d of %d"), i + 1, count));
            int destination = i;
            dot.setOnClickListener(v -> showPage(destination));
            FrameLayout.LayoutParams target = new FrameLayout.LayoutParams(ui.dp(TOUCH_DP), ui.dp(TOUCH_DP));
            target.leftMargin = ui.dp(24 + 16 * i) - ui.dp(20);
            dots.addView(dot, target);
        }
        HorizontalScrollView indicators = new HorizontalScrollView(ui.a);
        indicators.setHorizontalScrollBarEnabled(false);
        indicators.addView(dots, new FrameLayout.LayoutParams(ui.dp(8 + TOUCH_DP + 16 * (count - 1)), ui.dp(TOUCH_DP)));
        FrameLayout.LayoutParams strip = new FrameLayout.LayoutParams(-1, ui.dp(TOUCH_DP));
        strip.rightMargin = ui.dp(128);
        bar.addView(indicators, strip);
        ImageView add = glyphView("panelPlus", ui.tr("Add widget"), 12, 12, false);
        add.setId(R.id.widget_panel_add);
        int targetPage = savedPage + 1;
        add.setOnClickListener(v -> widgets.pick(targetPage == 1 ? "stack" : "stack:" + targetPage));
        bar.addView(add, barTarget(116));
        ImageView settings = glyphView("panelGear", ui.tr("Settings"), 12, 12, false);
        settings.setId(R.id.widget_panel_settings);
        settings.setOnClickListener(v -> showLook());
        bar.addView(settings, barTarget(64));
        root.addView(bar, new LinearLayout.LayoutParams(-1, ui.dp(BAR_DP)));
        return root;
    }

    private FrameLayout.LayoutParams barTarget(int drawingOffset) {
        FrameLayout.LayoutParams target = new FrameLayout.LayoutParams(ui.dp(TOUCH_DP), ui.dp(TOUCH_DP), Gravity.RIGHT);
        target.rightMargin = ui.dp(drawingOffset) - ui.dp(TOUCH_DP) + ui.dp(2); // The disc starts 2 dp inside its target.
        return target;
    }

    /** Overlapping 48 dp targets at a 16 dp pitch: the nearest circle wins native hit testing. */
    private final class PageDots extends FrameLayout {
        private int nearest;

        PageDots() { super(ui.a); setChildrenDrawingOrderEnabled(true); }

        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) preferNearest(event.getX());
            return super.dispatchTouchEvent(event);
        }

        @Override protected boolean dispatchHoverEvent(MotionEvent event) {
            preferNearest(event.getX());
            return super.dispatchHoverEvent(event);
        }

        private void preferNearest(float x) {
            float distance = Float.MAX_VALUE;
            for (int i = 0; i < getChildCount(); i++) {
                View dot = getChildAt(i);
                float dx = Math.abs(x - (dot.getLeft() + dot.getRight()) / 2f);
                if (dx < distance) { distance = dx; nearest = i; }
            }
        }

        @Override protected int getChildDrawingOrder(int count, int position) {
            return position == count - 1 ? nearest : position < nearest ? position : position + 1;
        }
    }

    private FrameLayout cell(String id, View widget) {
        boolean reconfigurable = widgets.reconfigurable(id);
        FrameLayout cell = new FrameLayout(ui.a);
        cell.setId(R.id.widget_panel_cell);
        cell.setTag(id);
        cell.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        if (android.os.Build.VERSION.SDK_INT >= 28) cell.setScreenReaderFocusable(true);
        cell.setFocusable(true);
        if (widget instanceof android.appwidget.AppWidgetHostView host)
            cell.setContentDescription(host.getAppWidgetInfo().loadLabel(ui.a.getPackageManager()));
        widget.setLayoutParams(new FrameLayout.LayoutParams(widget.getLayoutParams().width,
                widget.getLayoutParams().height, Gravity.CENTER_HORIZONTAL));
        cell.addView(widget);
        cell.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_grow, ui.tr("Taller")));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_shrink, ui.tr("Shorter")));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_move_later, ui.tr("Move to the next page")));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_move_earlier, ui.tr("Move to the previous page")));
                if (host.getParent() instanceof ViewGroup content) {
                    int at = content.indexOfChild(host);
                    if (at > 0) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_move_up, ui.tr("Move up")));
                    if (at < content.getChildCount() - 1)
                        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_move_down, ui.tr("Move down")));
                }
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_remove_widget, ui.tr("Remove widget")));
                if (reconfigurable)
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_edit_widget, ui.tr("Edit widget")));
            }

            @Override
            public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action == R.id.action_grow || action == R.id.action_shrink) {
                    FrameLayout c = (FrameLayout) host;
                    resize(c, heightDp(c) + (action == R.id.action_grow ? 1 : -1) * WidgetPages.HANDLE_STEP_DP, true);
                } else if (action == R.id.action_move_later) move(host, 1);
                else if (action == R.id.action_move_earlier) move(host, -1);
                else if (action == R.id.action_remove_widget) confirmRemove((FrameLayout) host);
                else if (action == R.id.action_edit_widget) return widgets.reconfigure((String) host.getTag());
                else if (action == R.id.action_move_up || action == R.id.action_move_down) {
                    if (!(host.getParent() instanceof ViewGroup content)) return false;
                    int at = content.indexOfChild(host), to = at + (action == R.id.action_move_up ? -1 : 1);
                    if (to < 0 || to >= content.getChildCount()) return true;
                    View target = content.getChildAt(to);
                    if (reorder((FrameLayout) host, action == R.id.action_move_up ? target.getTop() : target.getBottom())) {
                        //noinspection AccessibilityFocus: keep TalkBack on the widget the user just moved
                        host.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
                        Ui.announce(host, ui.f("Position %1$d of %2$d", to + 1, content.getChildCount()));
                    }
                } else return super.performAccessibilityAction(host, action, args);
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
        int room = capacityDp;
        int height = WidgetPages.handleHeight(requestedDp, others, room);
        setHeightDp(cell, WidgetPages.shownHeight(height, Math.max(1, room - others)));
        if (save) {
            layout.resizeStackWidget((String) cell.getTag(), height);
            if (height + others > room) rebuild();
        }
    }

    private void setHeightDp(FrameLayout cell, int dp) {
        View widget = cell.getChildAt(0);
        ViewGroup.LayoutParams lp = widget.getLayoutParams();
        lp.height = ui.dp(dp);
        widget.setLayoutParams(lp);
    }

    private void move(View cell, int direction) {
        focusWidget = (String) cell.getTag();
        layout.moveStackWidget(focusWidget, direction, naturalHeights, capacityDp);
        rebuild();
    }

    /** Same-page drops and TalkBack use the same height-aware rule and saved-page slots. y is in content pixels. */
    private boolean reorder(FrameLayout cell, float y) {
        String id = (String) cell.getTag();
        int page = WidgetPages.shownPageOf(shownPages, id);
        if (page < 0) return false;
        List<List<WidgetPages.Widget>> updated = WidgetPages.reorderAt(shownPages, id,
                Math.round(y / ui.a.getResources().getDisplayMetrics().density), naturalHeights);
        List<WidgetPages.Widget> before = shownPages.get(page), after = updated.get(page);
        if (before.equals(after)) return false;
        layout.reorderStackWidgets(before, after);
        shownPages = updated;
        ViewGroup content = (ViewGroup) cell.getParent();
        int slot = 0;
        while (!after.get(slot).id.equals(id)) slot++;
        content.removeView(cell);
        content.addView(cell, slot);
        return true;
    }

    private void confirmRemove(FrameLayout cell) {
        ui.ask().setMessage(ui.tr("Remove this widget from the panel?"))
                .setNegativeButton(ui.tr("Cancel"), null)
                .setPositiveButton(ui.tr("Remove"), (d, which) -> remove(cell)).show();
    }

    private void enter(FrameLayout cell) {
        if (editing == cell) return;
        exitEdit();
        editing = cell;
        if (widgets.reconfigurable((String) cell.getTag())) {
            ImageView edit = glyphView("edit", ui.tr("Edit widget"), 12, 12, true);
            edit.setId(R.id.widget_panel_edit);
            edit.setOnClickListener(v -> widgets.reconfigure((String) cell.getTag()));
            headerOf(cell).addView(edit, new FrameLayout.LayoutParams(ui.dp(TOUCH_DP), ui.dp(TOUCH_DP),
                    Gravity.END | Gravity.CENTER_VERTICAL));
        }
        cell.setForeground(outline());
        float editorElevation = cell.getChildAt(0).getZ() + ui.dp(1); // editor controls must win hit testing over the host
        ImageView remove = glyphView("close", ui.tr("Remove widget"), 12, 12, true);
        remove.setId(R.id.widget_panel_remove);
        remove.setElevation(editorElevation);
        remove.setBackground(pageBackground(false));
        remove.setOnClickListener(v -> confirmRemove(cell));
        cell.addView(remove, new FrameLayout.LayoutParams(ui.dp(TOUCH_DP), ui.dp(TOUCH_DP), Gravity.TOP | Gravity.END));
        for (int direction : new int[]{-1, 1}) {
            ImageView move = glyphView("down", ui.tr(direction < 0 ? "Move to the previous page" : "Move to the next page"), 12, 12, true);
            move.setId(direction < 0 ? R.id.widget_panel_move_earlier : R.id.widget_panel_move_later);
            move.setElevation(editorElevation);
            // Rotate only the drawing: transforming the View would move it away from its LayoutParams touch target.
            ((Glyph) move.getDrawable()).setRotationDegrees(direction < 0 ? 90 : -90);
            move.setBackground(pageBackground(false));
            move.setOnClickListener(v -> move(cell, direction));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ui.dp(TOUCH_DP), ui.dp(TOUCH_DP), Gravity.TOP | Gravity.END);
            lp.setMarginEnd(ui.dp(TOUCH_DP * (direction < 0 ? 2 : 1)));
            cell.addView(move, lp);
        }
        View handle = new View(ui.a);
        handle.setId(R.id.widget_panel_handle);
        handle.setElevation(editorElevation);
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
        ViewGroup header = headerOf(editing);
        View edit = header.findViewById(R.id.widget_panel_edit);
        if (edit != null) header.removeView(edit);
        editing.setForeground(null);
        editing.removeViews(1, editing.getChildCount() - 1);
        editing = null;
    }

    private ViewGroup headerOf(FrameLayout cell) {
        return ((ViewGroup) cell.getParent().getParent()).findViewById(R.id.widget_panel_header);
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

    /** A drag at either edge previews the neighbouring page; dropping uses the same rule as the move buttons. */
    private View edgeStrip(int direction) {
        View strip = new View(ui.a);
        strip.setVisibility(View.GONE); // shown only while a widget is dragged, before the drag starts so it hears of it
        strip.setOnDragListener((v, e) -> {
            if (!(e.getLocalState() instanceof FrameLayout dragged)) return false;
            switch (e.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED:
                case DragEvent.ACTION_DRAG_EXITED: v.setBackgroundColor(Colors.alpha(ui.accent, 0x40)); break;
                case DragEvent.ACTION_DRAG_ENTERED:
                    v.setBackgroundColor(Colors.alpha(ui.accent, 0xA0));
                    showPage(currentPage + direction);
                    break;
                case DragEvent.ACTION_DROP:
                    // Finish the system drag before replacing its source view's parent.
                    v.post(() -> move(dragged, direction));
                    break;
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
        earlierEdge.setVisibility(View.VISIBLE);
        laterEdge.setVisibility(View.VISIBLE);
        if (cell.startDragAndDrop(ClipData.newPlainText("widget", (String) cell.getTag()), new View.DragShadowBuilder(cell), cell, 0))
            cell.setAlpha(0.25f);
        else {
            earlierEdge.setVisibility(View.GONE);
            laterEdge.setVisibility(View.GONE);
        }
    }

    /**
     * A page's widgets. A long-press on one opens its edit mode (the gestures of its own view never reach a long-click
     * listener); moving on picks it up for a same-page drop or the edge strips. Once editing, a fresh drag also picks it up.
     */
    private final class EditableContent extends LinearLayout {
        private final GestureDetector detector;
        private FrameLayout held;
        private float downX, downY;

        EditableContent() {
            super(ui.a);
            if (Anim.on()) {
                LayoutTransition transition = new LayoutTransition();
                transition.disableTransitionType(LayoutTransition.APPEARING);
                transition.disableTransitionType(LayoutTransition.DISAPPEARING);
                transition.setDuration(Morph.SNAP_MS);
                transition.setAnimateParentHierarchy(false);
                transition.setInterpolator(LayoutTransition.CHANGE_APPEARING, Anim.EASE);
                transition.setInterpolator(LayoutTransition.CHANGE_DISAPPEARING, Anim.EASE);
                setLayoutTransition(transition);
            }
            setOnDragListener((v, event) -> {
                if (!(event.getLocalState() instanceof FrameLayout source) || source.getParent() != this) return false;
                if (event.getAction() == DragEvent.ACTION_DROP) {
                    float y = event.getY();
                    // Let the framework finish the drag before reparenting its source.
                    post(() -> reorder(source, y));
                }
                return true;
            });
            detector = new GestureDetector(ui.a, new GestureDetector.SimpleOnGestureListener() {
                @Override public boolean onDown(MotionEvent e) { return true; }
                @Override
                public void onLongPress(MotionEvent e) {
                    for (int i = 0; i < getChildCount(); i++) {
                        View child = getChildAt(i);
                        if (e.getY() < child.getTop() || e.getY() >= child.getBottom()
                                || e.getX() < child.getLeft() || e.getX() >= child.getRight()) continue;
                        if (child == editing && editorControlAt((FrameLayout) child, e.getX(), e.getY())) return;
                        if (ui.haptics()) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                        enter((FrameLayout) child);
                        held = (FrameLayout) child;
                        // Remote widget children can disallow interception on DOWN; the held press now belongs here.
                        requestDisallowInterceptTouchEvent(false);
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return;
                    }
                }
            });
        }

        private boolean editorControlAt(FrameLayout cell, float x, float y) {
            float localX = x - cell.getLeft(), localY = y - cell.getTop();
            for (int i = 1; i < cell.getChildCount(); i++) {
                View control = cell.getChildAt(i);
                if (control.getVisibility() == View.VISIBLE && localX >= control.getLeft() && localX < control.getRight()
                        && localY >= control.getTop() && localY < control.getBottom()) return true;
            }
            return false;
        }

        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                held = null;
                downX = e.getRawX();
                downY = e.getRawY();
                // Once editing, a fresh drag starts on the widget body without needing a second long-press.
                if (editing != null && editing.getParent() == this && e.getX() >= editing.getLeft()
                        && e.getX() < editing.getRight() && e.getY() >= editing.getTop() && e.getY() < editing.getBottom()
                        && !editorControlAt(editing, e.getX(), e.getY())) {
                    held = editing;
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
            }
            // Exactly one stream, including when padding handles DOWN or a widget disallows interception.
            detector.onTouchEvent(e);
            return super.dispatchTouchEvent(e);
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            return held != null; // editing owns this stream: the remote widget gets no click
        }

        //noinspection ClickableViewAccessibility: edit-mode dragging; other touches go to super, controls have accessible actions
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
    private ImageView glyphView(String name, String description, int h, int v, boolean halo) {
        ImageView view = new ImageView(ui.a);
        Glyph glyph = new Glyph(name, look().text());
        glyph.setHalo(halo);
        view.setImageDrawable(glyph);
        if (halo) view.setLayerType(View.LAYER_TYPE_SOFTWARE, null); // Paint shadows on paths need software rendering
        view.setPadding(ui.dp(h), ui.dp(v), ui.dp(h), ui.dp(v));
        view.setContentDescription(description);
        return view;
    }

    private InsetDrawable disc(int color, int diameterDp, int leftDp, int topDp) {
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(color);
        int target = ui.dp(TOUCH_DP), diameter = ui.dp(diameterDp), left = ui.dp(leftDp), top = ui.dp(topDp);
        // Derive trailing insets: rounding each side independently can turn a circle into an oval.
        return new InsetDrawable(circle, left, top, target - left - diameter, target - top - diameter);
    }

    private void barButtonLook(ImageView button, int color, FolderLook look) {
        ((Glyph) button.getDrawable()).setColor(color);
        int card = Colors.over(Colors.alpha(look.text(), 0x26), Colors.alpha(look.color(), 0xFF));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(Colors.alpha(look.text(), 0x33)),
                disc(card, 44, 2, 0), disc(Color.WHITE, 44, 2, 0)));
        int target = ui.dp(TOUCH_DP), glyph = ui.dp(24), left = ui.dp(12), top = ui.dp(10);
        button.setPadding(left, top, target - left - glyph, target - top - glyph);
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
            FolderControls.panel(kit, card, this::applyLook);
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
            if (title != null) textLook(title, look.text());
            ViewGroup dots = page.findViewById(R.id.widget_panel_dots);
            for (int d = 0; d < dots.getChildCount(); d++) {
                View dot = dots.getChildAt(d);
                dot.setBackground(disc(dot.isSelected() ? ui.accent : Colors.alpha(look.text(), 0x44), 8, 20, 18));
            }
            barButtonLook(page.findViewById(R.id.widget_panel_add), ui.accent, look);
            barButtonLook(page.findViewById(R.id.widget_panel_settings), Colors.alpha(look.text(), 0xAA), look);
            for (int id : new int[]{R.id.widget_panel_edit, R.id.widget_panel_remove,
                    R.id.widget_panel_move_earlier, R.id.widget_panel_move_later}) {
                ImageView glyph = page.findViewById(id);
                if (glyph != null) ((Glyph) glyph.getDrawable()).setColor(look.text());
            }
        }
    }

    private void textLook(TextView text, int color) {
        text.setTextColor(color);
        text.setShadowLayer(ui.dp(3), 0, 0, Colors.on(color));
    }

    private GradientDrawable pageBackground(boolean rounded) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(look().color());
        if (rounded) {
            float r = ui.dp(PanelFrame.CORNER_DP);
            background.setCornerRadii(new float[]{r, r, 0, 0, 0, 0, r, r});
        }
        return background;
    }

    private void snap(float velocity) {
        if (carousel == null || motion == null || motion.closing()) return;
        int[] starts = new int[Math.max(1, pagesRow.getChildCount())];
        starts[0] = 0;
        for (int i = 1; i < starts.length; i++) starts[i] = pageStart(i - 1);
        int min = ViewConfiguration.get(ui.a).getScaledMinimumFlingVelocity();
        // A flick turns one page from where it began, even if the finger has already crossed the midpoint.
        int x = Math.abs(velocity) > min ? carousel.downScrollX : carousel.getScrollX();
        int destination = Snap.page(starts, x, velocity, min);
        if (destination == 0) motion.dismiss();
        else showPage(destination - 1);
    }

    private final class Carousel extends HorizontalScrollView {
        int downScrollX;
        boolean flung;
        ValueAnimator settling;

        Carousel() { super(ui.a); }

        void place(int x, boolean animate) {
            if (settling != null) settling.cancel();
            settling = null;
            if (!animate || !Anim.on() || x == getScrollX()) { scrollTo(x, 0); return; }
            settling = Anim.run(getScrollX(), x, Morph.SNAP_MS, Anim.EASE,
                    value -> scrollTo(Math.round(value), 0), () -> settling = null);
            settling.start();
        }

        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                if (settling != null) settling.cancel();
                settling = null;
                downScrollX = pageStart(currentPage);
            }
            return super.dispatchTouchEvent(e);
        }

        @Override public void fling(int velocityX) {
            flung = true;
            snap(velocityX);
        }

        //noinspection ClickableViewAccessibility: page swipes; dots provide the corresponding accessible clicks
        @Override public boolean onTouchEvent(MotionEvent e) {
            flung = false;
            boolean handled = super.onTouchEvent(e);
            if (e.getActionMasked() == MotionEvent.ACTION_UP && !flung) {
                int distance = getScrollX() - downScrollX;
                int min = ViewConfiguration.get(ui.a).getScaledMinimumFlingVelocity();
                snap(Math.abs(distance) >= ui.dp(48) ? Math.copySign(min + 1, distance) : 0);
            } else if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) snap(0);
            return handled;
        }
    }

    private void detach() {
        if (pagesRow != null) pagesRow.removeAllViews();
        motion = null;
        earlierEdge = laterEdge = null;
        widgets.panelCapacity(0);
        button.covered(false);
        editing = null;
        panel = null;
        carousel = null;
        pagesRow = null;
        firstHeader = null;
        shownPages = List.of();
    }
}
