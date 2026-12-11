package org.ganimede.launcher;

import static androidx.test.espresso.action.ViewActions.click;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.PatternMatcher;
import android.view.View;
import android.widget.ListAdapter;
import android.widget.ListView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;
import androidx.test.uiautomator.UiDevice;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Issue 261, approved spec: an app opened from the A–Z list has the list under it until it covers the screen (the Home stops),
 * not for a fixed time; under an app that leaves the Home in sight the list stays, and closing it finds the list again. The
 * apps are the fixture's Slow (its first frame a second late, as Contacts at a cold start) and Small (a small window closed
 * after a second), launcher entries shown only here.
 */
@RunWith(AndroidJUnit4.class)
public final class ListLaunchFlow {
    static final String FIXTURE = FolderPopupFlow.FIXTURE_PKG, SLOW = FIXTURE + "/" + FIXTURE + ".Slow",
            SMALL = FIXTURE + "/" + FIXTURE + ".Small";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @After public void hideEntries() throws InterruptedException {
        entries(false);
    }

    /**
     * The fixture's Slow and Small in the app list, or not (as for every other test), once Android has told it (PACKAGE_CHANGED
     * comes about a second after the change): the Home's reload for it never lands in the middle of a test.
     */
    static void entries(boolean on) throws InterruptedException {
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        boolean shown = app.getPackageManager().getComponentEnabledSetting(ComponentName.unflattenFromString(SLOW))
                == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        if (shown == on) return; // nothing changes: no broadcast to wait for
        CountDownLatch told = new CountDownLatch(1);
        BroadcastReceiver changed = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { told.countDown(); }
        };
        IntentFilter fixture = new IntentFilter(Intent.ACTION_PACKAGE_CHANGED);
        fixture.addDataScheme("package");
        fixture.addDataSchemeSpecificPart(FIXTURE, PatternMatcher.PATTERN_LITERAL);
        app.registerReceiver(changed, fixture, Context.RECEIVER_NOT_EXPORTED);
        try {
            Shell.run("am broadcast -n " + FIXTURE + "/.Entries --ez on " + on);
            assertTrue("Android never told that the fixture's entries changed", told.await(15, TimeUnit.SECONDS));
        } finally {
            app.unregisterReceiver(changed);
        }
    }

    /** A frame of the Home's window: whether it showed the list, and where the Home was in its lifecycle. */
    private record Frame(boolean list, Stage home) {}

    @Test
    public void theListStaysUnderAnAppStillOpening() throws Exception {
        Activity home = listWith(SLOW);
        View pane = WidgetPanelKit.capture(R.id.app_list_screen);
        try (Drawn<Frame> drawn = new Drawn<>(pane, () -> new Frame(pane.isShown(),
                ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(home)))) {
            ganimede.awaitStage(ganimede.mainClass(), Stage.STOPPED, () -> FolderOutsideFavouritesFlow.app(SLOW).perform(click()), a -> {});
            for (Frame f : drawn.frames())
                assertTrue("the Home drew a frame without the list while the app opened from it did not cover the screen yet"
                        + " (Home " + f.home() + "); frames: " + drawn.frames(), f.list());
        }
        boolean[] list = new boolean[1];
        ganimede.awaitResumed(ganimede.mainClass(), () -> UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack(),
                a -> list[0] = pane.getVisibility() == View.VISIBLE);
        assertFalse("back from the app that covered the screen: the Home shows the Home, not the list", list[0]);
    }

    @Test
    public void theListStaysUnderAWindowThatLeavesTheHomeInSight() throws Exception {
        listWith(SMALL);
        View pane = WidgetPanelKit.capture(R.id.app_list_screen);
        boolean[] list = new boolean[1];
        ganimede.awaitResumed(ganimede.mainClass(), () -> FolderOutsideFavouritesFlow.app(SMALL).perform(click()),
                a -> list[0] = pane.getVisibility() == View.VISIBLE); // Small closes itself after a second
        assertTrue("the small window opened from the list closed: the Home shows the list again, as it was under it", list[0]);
    }

    /** The fixture's app enabled, the Home open on the full list with that app in it. */
    private Activity listWith(String app) throws InterruptedException {
        entries(true);
        ganimede.seed().commit();
        ganimede.launchHome();
        ListView rows = (ListView) WidgetPanelKit.capture(R.id.app_list);
        ViewConditionIdlingResource.await("the list has " + app, rows, v -> {
            ListAdapter adapter = ((ListView) v).getAdapter();
            for (int i = 0; i < adapter.getCount(); i++)
                if (adapter.getItem(i) instanceof Apps.Item item && item.key.equals(app)) return true;
            return false;
        });
        FolderOutsideFavouritesFlow.openFullList();
        return WidgetPanelKit.homeActivity();
    }
}
