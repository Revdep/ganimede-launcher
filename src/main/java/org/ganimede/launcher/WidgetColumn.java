package org.ganimede.launcher;

import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.Morph;
import org.ganimede.launcher.core.WidgetPages;

import android.animation.LayoutTransition;
import android.content.ClipData;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.os.Bundle;
import android.view.DragEvent;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.List;
import java.util.function.Predicate;

/**
 * Hosted widgets one above the other, each in a cell: a page of the widget panel. A long press, then a drag that reorders
 * them; the edit mode's outline and bottom height handle; their TalkBack actions. Its {@link Owner} saves what changes.
 */
final class WidgetColumn {
    private static final int TOUCH_DP = WidgetPages.HANDLE_MIN_DP, HANDLE_BAR_DP = 28;

    /** What the column's widgets are part of: it decides and saves. */
    interface Owner {
        /** A long press on {@code cell}. */
        void held(FrameLayout cell);

        /** A cell is about to be dragged (true), or its drag did not start (false). */
        void dragging(boolean started);

        /** Saves {@code cell} dropped at {@code y} px in its column; its new slot there, or -1 when nothing changed. */
        int reorder(FrameLayout cell, float y);

        /** Gives the widget the handle's height for a finger at {@code requestedDp}; saves it when {@code save}. */
        void resize(FrameLayout cell, int requestedDp, boolean save);

        /** The height of {@code cell} is about to change: a finger down on its handle, or TalkBack's Taller or Shorter. */
        default void resizeStarts(FrameLayout cell) { }

        /** The finger left the handle: lifted, or the gesture taken by the system. */
        default void resizeEnded() { }

        /** "Remove widget". */
        void remove(FrameLayout cell);
    }

    /** A TalkBack action of the owner's own: its id, label, and what it does to the cell (false: not taken). */
    record Action(int id, String label, Predicate<FrameLayout> run) { }

    private final Ui ui;
    private final Owner owner;
    /** The widget being edited (long-pressed): it alone shows the outline, the owner's controls and the height handle. */
    FrameLayout editing;
    /** A finger is on the height handle. */
    boolean resizing;
    private View handle;    // the edited cell's height handle
    private int controlsPx; // how far in from the cell's top end its controls reach

    WidgetColumn(Ui ui, Owner owner) {
        this.ui = ui;
        this.owner = owner;
    }

    /** An empty column, for {@link #cell}s. */
    LinearLayout content() {
        return new EditableContent();
    }

    /** The cell, with view id {@code viewId}, of the widget {@code id} ({@code widget}, its host view), with the owner's {@code actions}. */
    FrameLayout cell(int viewId, String id, View widget, List<Action> actions) {
        FrameLayout cell = new FrameLayout(ui.a);
        cell.setId(viewId);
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
                if (host.getParent() instanceof ViewGroup content) { // only where there is a widget to pass
                    int at = content.indexOfChild(host);
                    if (at > 0) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_move_up, ui.tr("Move up")));
                    if (at < content.getChildCount() - 1)
                        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_move_down, ui.tr("Move down")));
                }
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_remove_widget, ui.tr("Remove widget")));
                for (Action a : actions) info.addAction(new AccessibilityNodeInfo.AccessibilityAction(a.id(), a.label()));
            }

            @Override
            public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action == R.id.action_grow || action == R.id.action_shrink) {
                    FrameLayout c = (FrameLayout) host;
                    owner.resizeStarts(c);
                    owner.resize(c, heightDp(c) + (action == R.id.action_grow ? 1 : -1) * WidgetPages.HANDLE_STEP_DP, true);
                } else if (action == R.id.action_remove_widget) owner.remove((FrameLayout) host);
                else if (action == R.id.action_move_up || action == R.id.action_move_down) {
                    if (!(host.getParent() instanceof ViewGroup content)) return false;
                    int at = content.indexOfChild(host), to = at + (action == R.id.action_move_up ? -1 : 1);
                    if (to < 0 || to >= content.getChildCount()) return false;
                    View target = content.getChildAt(to);
                    if (reorder((FrameLayout) host, action == R.id.action_move_up ? target.getTop() : target.getBottom())) {
                        //noinspection AccessibilityFocus: keep TalkBack on the widget the user just moved
                        host.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
                        Ui.announce(host, ui.f("Position %1$d of %2$d", to + 1, content.getChildCount()));
                    }
                } else {
                    for (Action a : actions) if (a.id() == action) return a.run().test((FrameLayout) host);
                    return super.performAccessibilityAction(host, action, args);
                }
                return true;
            }
        });
        return cell;
    }

    static int heightDp(FrameLayout cell) {
        return Math.round(cell.getChildAt(0).getLayoutParams().height
                / cell.getResources().getDisplayMetrics().density);
    }

    void setHeightDp(FrameLayout cell, int dp) {
        View widget = cell.getChildAt(0);
        ViewGroup.LayoutParams lp = widget.getLayoutParams();
        lp.height = ui.dp(dp);
        widget.setLayoutParams(lp);
        if (cell == editing) clearOfControls(dp);
    }

    /** A cell under two touch targets tall: its handle stops short of the controls at its top end, never under them. */
    private void clearOfControls(int dp) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) handle.getLayoutParams();
        int end = dp < 2 * TOUCH_DP ? controlsPx : 0;
        if (lp.getMarginEnd() == end) return;
        lp.setMarginEnd(end);
        handle.setLayoutParams(lp);
    }

    /** Same-column drops and TalkBack use the owner's rule; the cell then takes its new slot. y is in content pixels. */
    private boolean reorder(FrameLayout cell, float y) {
        int slot = owner.reorder(cell, y);
        if (slot < 0) return false;
        ViewGroup content = (ViewGroup) cell.getParent();
        content.removeView(cell);
        content.addView(cell, slot);
        return true;
    }

    /** Edit mode for {@code cell}: the outline, the owner's {@code controls} (with their layout), then the height handle. */
    void edit(FrameLayout cell, List<View> controls) {
        editing = cell;
        cell.setForeground(outline());
        float editorElevation = cell.getChildAt(0).getZ() + ui.dp(1); // editor controls must win hit testing over the host
        controlsPx = 0;
        for (View control : controls) {
            control.setElevation(editorElevation);
            cell.addView(control);
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) control.getLayoutParams();
            controlsPx = Math.max(controlsPx, lp.getMarginEnd() + lp.width);
        }
        View handle = this.handle = new View(ui.a);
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
                resizing = action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE;
                if (action == MotionEvent.ACTION_DOWN) {
                    downY = e.getRawY();
                    startDp = heightDp(cell);
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    owner.resizeStarts(cell);
                } else if (action == MotionEvent.ACTION_CANCEL) setHeightDp(cell, startDp); // the system took the gesture: nothing saved
                else if (action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP)
                    owner.resize(cell, startDp + Math.round((e.getRawY() - downY) / v.getResources().getDisplayMetrics().density),
                            action == MotionEvent.ACTION_UP);
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) owner.resizeEnded();
                return true;
            }
        });
        cell.addView(handle, new FrameLayout.LayoutParams(-1, ui.dp(TOUCH_DP), Gravity.BOTTOM));
        clearOfControls(heightDp(cell));
    }

    /** Ends the edit mode: the cell holds its widget alone again. */
    void exit() {
        if (editing == null) return;
        editing.setForeground(null);
        editing.removeViews(1, editing.getChildCount() - 1);
        editing = null;
        handle = null;
        resizing = false;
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

    private void drag(FrameLayout cell) {
        owner.dragging(true);
        if (cell.startDragAndDrop(ClipData.newPlainText("widget", (String) cell.getTag()), new View.DragShadowBuilder(cell), cell, 0))
            cell.setAlpha(0.25f);
        else owner.dragging(false);
    }

    /**
     * The column's widgets. A long press on one goes to the owner (the gestures of its own view never reach a long-click
     * listener); moving on picks it up for a drop in the column (or where the owner takes it). Once editing, a fresh drag
     * also picks it up.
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
                } else if (event.getAction() == DragEvent.ACTION_DRAG_ENDED) source.setAlpha(1); // nothing rebuilds a folder's column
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
                        owner.held((FrameLayout) child);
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
            boolean handled = super.dispatchTouchEvent(e);
            // After super: the intercept that cancels a remote child swallows that event before onTouchEvent.
            if (held != null) {
                int action = e.getActionMasked();
                if (action == MotionEvent.ACTION_MOVE && Gestures.pickedUp(e.getRawX() - downX, e.getRawY() - downY, ui.slop())) {
                    FrameLayout picked = held;
                    held = null;
                    drag(picked);
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) held = null;
            }
            return handled;
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            return held != null; // editing owns this stream: the remote widget gets no click
        }

        //noinspection ClickableViewAccessibility: edit-mode dragging; other touches go to super, controls have accessible actions
        @Override
        public boolean onTouchEvent(MotionEvent e) {
            return held != null || super.onTouchEvent(e);
        }
    }
}
