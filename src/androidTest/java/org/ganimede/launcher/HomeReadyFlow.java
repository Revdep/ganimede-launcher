package org.ganimede.launcher;

import static org.junit.Assert.assertTrue;

import android.os.Handler;
import android.os.Looper;
import android.view.FrameMetrics;
import android.view.Window;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Issue 232: the shared Home wait (WidgetPanelKit.awaitHomeFocus) returns only once what the Home draws is on screen, so the
 * first gesture after it reaches the Home. Run 47678275598 (PopupVeilFlow): the Home's first draw missed Android's 1 s draw
 * sync, so Android showed its window empty and gave it the focus; the tap on folder_row came 4 ms before that frame was on
 * screen and went to the activity's input sink (NO_INPUT_CHANNEL). Focus and RESUMED do not tell; a frame the window reports
 * through Window.addOnFrameMetricsAvailableListener does: Android reports it once SurfaceFlinger has shown it.
 * Its configuration is the failed run's (blur on at 50, blur_home 30, dim_home 20).
 */
@RunWith(AndroidJUnit4.class)
public final class HomeReadyFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void theHomeWaitReturnsOnceAFrameTheHomeDrewAfterItBeganIsOnScreen() throws Exception {
        assertTrue(ganimede.seed().putBoolean("blur_on", true).putInt("blur", 50).putInt("blur_home", 30).putInt("dim_home", 20)
                .commit());
        ganimede.launchHome();
        Window window = WidgetPanelKit.homeActivity().getWindow();
        AtomicInteger shown = new AtomicInteger();
        long began = System.nanoTime(); // FrameMetrics' timestamps are System.nanoTime()'s
        // The main thread's Handler: Espresso's wait ends with the main thread idle, so a frame reported before it ends is counted.
        Window.OnFrameMetricsAvailableListener count = (w, frame, dropped) -> {
            if (frame.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP) >= began) shown.incrementAndGet();
        };
        InstrumentationRegistry.getInstrumentation().runOnMainSync(
                () -> window.addOnFrameMetricsAvailableListener(count, new Handler(Looper.getMainLooper())));
        try {
            WidgetPanelKit.awaitHomeFocus();
            assertTrue("the Home wait returned before a frame the Home drew after it began was on screen: the first gesture can "
                    + "go to Android's input sink instead of the Home", shown.get() > 0);
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> window.removeOnFrameMetricsAvailableListener(count));
        }
    }
}
