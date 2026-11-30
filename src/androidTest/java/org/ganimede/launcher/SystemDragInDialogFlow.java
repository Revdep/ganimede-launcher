package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Rect;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.action.CoordinatesProvider;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/** The risk of step 4: a system drag started inside the Dialog window of Motion.side reaches a listener in that window. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class SystemDragInDialogFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final int sourceId = View.generateViewId();
    private final int stripId = View.generateViewId();
    private final List<Integer> received = new ArrayList<>();

    @Test
    public void dragStartedInTheSidePanelDropsOnItsRightEdgeStrip() throws Exception {
        ganimede.seed().commit();
        Intent home = new Intent(Intent.ACTION_MAIN).setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".MainActivity");
        try (ActivityScenario<Activity> ignored = ActivityScenario.launch(home)) {
            View panel = open();
            ViewConditionIdlingResource.await("side panel opening", panel,
                    v -> v.isAttachedToWindow() && v.getWidth() > 0 && v.getRootView().getWidth() == bounds(v).right);

            onView(withId(sourceId)).perform(new GeneralSwipeAction(Swipe.SLOW, center(sourceId), center(stripId), Press.FINGER));
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();

            assertTrue("no drag event reached the strip: " + received, received.contains(DragEvent.ACTION_DRAG_STARTED));
            assertTrue("the strip never saw the finger: " + received, received.contains(DragEvent.ACTION_DRAG_ENTERED));
            assertEquals("the strip got no drop: " + received, 1, java.util.Collections.frequency(received, DragEvent.ACTION_DROP));
        }
    }

    private View open() {
        View[] result = new View[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Activity activity = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    .iterator().next();
            Ui ui = new Ui(activity, ganimede.prefs());
            FrameLayout panel = new FrameLayout(activity);
            panel.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
            View source = new View(activity);
            source.setId(sourceId);
            source.setBackgroundColor(0xff3366cc);
            //noinspection ClickableViewAccessibility: a probe that picks the view up as soon as the finger moves
            source.setOnTouchListener((v, e) -> {
                if (e.getActionMasked() == MotionEvent.ACTION_MOVE)
                    return v.startDragAndDrop(ClipData.newPlainText("probe", "probe"), new View.DragShadowBuilder(v), null, 0);
                return true;
            });
            panel.addView(source, new FrameLayout.LayoutParams(ui.dp(96), ui.dp(96), Gravity.CENTER));
            View strip = new View(activity);
            strip.setId(stripId);
            strip.setOnDragListener((v, e) -> {
                received.add(e.getAction());
                return true;
            });
            panel.addView(strip, new FrameLayout.LayoutParams(ui.dp(32), -1, Gravity.END));
            Motion.side(ui, panel, new View(activity)).show();
            result[0] = panel;
        });
        return result[0];
    }

    private static CoordinatesProvider center(int id) {
        return view -> {
            View target = view.getRootView().findViewById(id);
            Rect b = bounds(target);
            return new float[]{b.centerX(), b.centerY()};
        };
    }

    private static Rect bounds(View view) {
        int[] xy = new int[2];
        view.getLocationOnScreen(xy);
        return new Rect(xy[0], xy[1], xy[0] + view.getWidth(), xy[1] + view.getHeight());
    }
}
