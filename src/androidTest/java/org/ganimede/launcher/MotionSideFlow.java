package org.ganimede.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Motion.side enters from the right and only its header can pull the panel down. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class MotionSideFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();

    @Test
    public void sidePanelGeometryAndWaysToClose() throws Exception {
        ganimede.seed().commit();
        ganimede.launchHome();

        Shown back = open();
        assertGeometry(back);
        finger.back();
        awaitClosed(back);

        Shown outside = open();
        Rect panel = atRest(outside);
        finger.tap(panel.left / 2f, panel.centerY());
        awaitClosed(outside);

        Shown pull = open();
        Rect body = bounds(pull.body);
        finger.swipe(body.centerX(), body.top + body.height() / 4f,
                body.centerX(), body.top + body.height() * 3f / 5f, 700);
        assertFalse("a swipe outside the header started closing the side panel",
                Windows.onMain(() -> pull.motion.closing() || !pull.content.isAttachedToWindow()));

        Rect header = bounds(pull.header);
        finger.swipe(header.centerX(), header.centerY(), header.centerX(), header.centerY() + panel.height() / 3f, 700);
        awaitClosed(pull);
    }

    private Shown open() throws InterruptedException {
        Shown shown = Windows.onMain(() -> {
            Activity activity = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    .iterator().next();
            Ui ui = new Ui(activity, ganimede.prefs());
            LinearLayout content = new LinearLayout(activity);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setBackgroundColor(Color.rgb(32, 26, 51));
            content.setLayoutParams(new FrameLayout.LayoutParams(activity.getWindow().getDecorView().getWidth() * 3 / 4, -1));

            TextView header = new TextView(activity);
            header.setText("Motion side header");
            header.setGravity(Gravity.CENTER);
            content.addView(header, new LinearLayout.LayoutParams(-1, ui.dp(96)));
            FrameLayout body = new FrameLayout(activity);
            body.setContentDescription("Motion side content");
            content.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));

            Motion motion = Motion.side(ui, content, header);
            motion.show();
            int[] first = {-1, -1, -1, -1};
            content.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    content.getViewTreeObserver().removeOnPreDrawListener(this);
                    copy(boundsOnMain(content), first);
                    return true;
                }
            });
            return new Shown(motion, content, header, body, first);
        });
        Windows.until(() -> "the side panel never drew its opening frame", () -> shown.first[0] >= 0);
        atRest(shown);
        return shown;
    }

    private void assertGeometry(Shown shown) {
        Rect panel = bounds(shown.content);
        int[] screen = Windows.onMain(() -> {
            View home = Windows.activityWindow();
            WindowInsets insets = home.getRootWindowInsets();
            return new int[]{home.getWidth(), insets.getInsets(WindowInsets.Type.statusBars()).top,
                    home.getHeight() - insets.getInsets(WindowInsets.Type.navigationBars()).bottom};
        });
        assertTrue("the side panel did not start outside the right edge: " + shown.first[0] + " < " + screen[0],
                shown.first[0] >= screen[0]);
        assertEquals("the side panel is not attached to the right edge", screen[0], panel.right);
        assertEquals("the side panel does not start below the status bar", screen[1], panel.top);
        assertEquals("the side panel does not stop above the navigation bar", screen[2], panel.bottom);
    }

    private static Rect atRest(Shown shown) throws InterruptedException {
        int width = Windows.onMain(() -> Windows.activityWindow().getWidth());
        Windows.until(() -> "the side panel never reached the right edge", () -> boundsOnMain(shown.content).right == width
                && boundsOnMain(shown.content).left < width);
        return bounds(shown.content);
    }

    private static void awaitClosed(Shown shown) throws InterruptedException {
        Windows.until(() -> "the side panel stayed open", () -> !shown.content.isAttachedToWindow());
    }

    private static Rect bounds(View view) {
        return Windows.onMain(() -> boundsOnMain(view));
    }

    private static Rect boundsOnMain(View view) {
        int[] xy = new int[2];
        view.getLocationOnScreen(xy);
        return new Rect(xy[0], xy[1], xy[0] + view.getWidth(), xy[1] + view.getHeight());
    }

    private static void copy(Rect from, int[] to) {
        to[0] = from.left;
        to[1] = from.top;
        to[2] = from.right;
        to[3] = from.bottom;
    }

    private static final class Shown {
        final Motion motion;
        final View content, header, body;
        final int[] first;

        Shown(Motion motion, View content, View header, View body, int[] first) {
            this.motion = motion;
            this.content = content;
            this.header = header;
            this.body = body;
            this.first = first;
        }
    }
}
