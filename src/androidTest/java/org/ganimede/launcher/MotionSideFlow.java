package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.swipeDown;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.Gravity;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.action.Swipe;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Motion.side enters from the right and only its header can pull the panel down. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInsets.Type
public final class MotionSideFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final int panelId = View.generateViewId();
    private final int headerId = View.generateViewId();
    private final int contentId = View.generateViewId();

    @Test
    public void sidePanelGeometryAndWaysToClose() throws Exception {
        ganimede.seed().commit();
        Intent home = new Intent(Intent.ACTION_MAIN).setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".MainActivity");
        try (ActivityScenario<Activity> ignored = ActivityScenario.launch(home)) {
            Shown back = open();
            assertGeometry(back);
            pressBack();
            awaitDetached(back.panel);

            Shown outside = open();
            onView(withId(android.R.id.content)).inRoot(isDialog()).perform(click());
            awaitDetached(outside.panel);

            Shown pull = open();
            onView(withId(contentId)).perform(swipeDown());
            onView(withId(panelId)).check((view, missing) -> {
                if (missing != null) throw missing;
                assertTrue("the side panel content is not displayed", isDisplayed().matches(view));
                assertFalse("a swipe outside the header started closing the side panel", pull.motion.closing());
            });

            onView(withId(headerId)).perform(dragDownFromHeader());
            awaitDetached(pull.panel);
        }
    }

    /** A drag that starts in the header and goes on down the screen: past a quarter of the panel the pull closes it, whatever the speed. */
    private static ViewAction dragDownFromHeader() {
        return new GeneralSwipeAction(Swipe.FAST, GeneralLocation.CENTER, view -> {
            int[] at = new int[2];
            view.getLocationOnScreen(at);
            return new float[]{at[0] + view.getWidth() / 2f, view.getRootView().getHeight() * 0.7f};
        }, Press.FINGER);
    }

    private Shown open() {
        Shown[] result = new Shown[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Activity activity = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                    .iterator().next();
            Ui ui = new Ui(activity, ganimede.prefs());
            LinearLayout panel = new LinearLayout(activity);
            panel.setId(panelId);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setBackgroundColor(Color.rgb(32, 26, 51));
            panel.setLayoutParams(new FrameLayout.LayoutParams(activity.getWindow().getDecorView().getWidth() / 3, -1));

            TextView header = new TextView(activity);
            header.setId(headerId);
            header.setGravity(Gravity.CENTER);
            panel.addView(header, new LinearLayout.LayoutParams(-1, ui.dp(96)));
            FrameLayout content = new FrameLayout(activity);
            content.setId(contentId);
            panel.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));

            int[] first = {-1, -1, -1, -1};
            panel.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    panel.getViewTreeObserver().removeOnPreDrawListener(this);
                    copy(bounds(panel), first);
                    return true;
                }
            });
            Motion motion = Motion.side(ui, panel, header);
            motion.show();
            result[0] = new Shown(motion, panel, first);
        });
        await(result[0].panel, "Motion.side opening", MotionSideFlow::atRightEdge);
        onView(withId(panelId)).inRoot(isDialog()).check(matches(isDisplayed())); // Espresso waits for the dialog window to exist
        return result[0];
    }

    private void assertGeometry(Shown shown) {
        onView(withId(panelId)).check((view, missing) -> {
            if (missing != null) throw missing;
            Rect panel = bounds(view);
            View root = view.getRootView();
            WindowInsets insets = root.getRootWindowInsets();
            assertTrue("the side panel did not start outside the right edge: " + shown.first[0]
                    + " < " + root.getWidth(), shown.first[0] >= root.getWidth());
            assertEquals("the side panel is not attached to the right edge", root.getWidth(), panel.right);
            assertEquals("the side panel does not start below the status bar",
                    insets.getInsets(WindowInsets.Type.statusBars()).top, panel.top);
            assertEquals("the side panel does not stop above the navigation bar",
                    root.getHeight() - insets.getInsets(WindowInsets.Type.navigationBars()).bottom, panel.bottom);
        });
    }

    private static boolean atRightEdge(View panel) {
        Rect bounds = bounds(panel);
        return panel.isAttachedToWindow() && bounds.left < bounds.right
                && bounds.right == panel.getRootView().getWidth();
    }

    private void awaitDetached(View panel) {
        await(panel, "Motion.side closing", view -> !view.isAttachedToWindow());
        onView(withId(panelId)).check(doesNotExist());
    }

    private static void await(View view, String name, java.util.function.Predicate<View> condition) {
        ViewConditionIdlingResource.await(name, view, condition);
    }

    private static Rect bounds(View view) {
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

    private record Shown(Motion motion, View panel, int[] first) {}
}
