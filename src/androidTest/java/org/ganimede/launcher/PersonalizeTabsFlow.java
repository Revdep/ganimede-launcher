package org.ganimede.launcher;

import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 260: Customize's tab strip (settings_brick_*) is built again at each tap on a tab; the new strip must draw its first
 * frame scrolled where the picked tab shows, as the old one was, never at its start (the scroll came with a post, a frame late).
 */
@RunWith(AndroidJUnit4.class)
public final class PersonalizeTabsFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings;

    @After public void close() {
        if (settings != null) settings.close();
    }

    /** A frame of the strip that holds Temi: the strip then, its scroll, Temi's edges in it and its width (px). */
    private record Strip(View strip, int scrollX, int left, int right, int width) {
        boolean showsTemi() { return left - scrollX >= 0 && right - scrollX <= width; }
    }

    @Test
    public void aLateTabKeepsTheStripInPlace() {
        ganimede.seed().commit();
        settings = SettingsPress.openCustomize();
        SettingsPress.awaitReady(withId(R.id.settings_brick_screen));
        View old = strip(WidgetPanelKit.capture(R.id.settings_brick_look));
        View root = old.getRootView();
        try (Drawn<Strip> drawn = new Drawn<>(root, () -> {
            View temi = root.findViewById(R.id.settings_brick_look);
            View strip = temi == null ? null : strip(temi);
            return strip == null ? new Strip(null, 0, 0, 0, 0)
                    : new Strip(strip, strip.getScrollX(), temi.getLeft(), temi.getRight(), strip.getWidth());
        })) {
            SettingsPress.pickTab(R.id.settings_brick_look); // scrolled to Temi on the old strip, then tapped
            assertNotSame("fixture: a tap on a tab builds the strip again", old, strip(WidgetPanelKit.capture(R.id.settings_brick_look)));
            Strip first = drawn.first("the strip built again", f -> f.strip() != null && f.strip() != old);
            assertTrue("first frame of the strip built again after the tap on Temi: scrolled " + first.scrollX() + " px, so Temi"
                    + " spans " + (first.left() - first.scrollX()) + ".." + (first.right() - first.scrollX()) + " px of the strip's 0.."
                    + first.width() + ": expected in view, as on the strip tapped (not the strip's start)", first.showsTemi());
        }
    }

    /** The sideways-scrolling strip a tab sits in (the tab's row, inside its HorizontalScrollView). */
    private static View strip(View tab) {
        return (View) tab.getParent().getParent();
    }
}
