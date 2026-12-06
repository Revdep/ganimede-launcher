package org.ganimede.launcher;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.os.SystemClock;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.BySelector;
import androidx.test.uiautomator.StaleObjectException;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.regex.Pattern;

/**
 * The system's document picker (DocumentsUI), through UI Automator: another app's window. It opens on Recent or on its last
 * folder, with its roots drawer open or closed, and builds its views again as it loads: every tap waits for the picker to be
 * idle and finds its target afresh.
 */
final class Picker {
    private static final long PICKER_MS = 10_000;
    /** How long a root tap that was taken needs to close the drawer (its slide is about 250 ms). */
    private static final long DRAWER_MS = 2_000;

    private Picker() {}

    /** Downloads, then the file, by its name. */
    static void pick(String name) {
        UiDevice device = device();
        assertTrue("the file picker did not open, the screen was:\n" + screen(),
                device.wait(Until.hasObject(By.pkg(Pattern.compile(".*documentsui"))), PICKER_MS));
        device.waitForIdle();
        BySelector downloads = By.text("Downloads");
        BySelector drawer = By.res(Pattern.compile(".*documentsui:id/roots_list"));
        long end = SystemClock.uptimeMillis() + PICKER_MS;
        // the picker can drop a root tap while it reloads its roots (ProvidersCache): the drawer then stays open, so tap again
        do {
            if (!device.hasObject(downloads)) tap("the picker has no roots button", By.desc("Show roots"));
            tap("the picker has no Downloads", downloads);
        } while (!Boolean.TRUE.equals(device.wait(Until.gone(drawer), DRAWER_MS)) && SystemClock.uptimeMillis() < end);
        // a list row shows the name as text, a grid cell only in its description ("name, size, date")
        tap("the picker did not offer " + name, By.text(name), By.desc(Pattern.compile(Pattern.quote(name) + ", .*")));
    }

    /**
     * Waits for the first of these targets to show, then for the screen to be idle, then taps it, found afresh. The picker can
     * still rebuild the node after idle (Downloads loading, sorting): a stale node is found again, as StaleObjectException asks.
     */
    private static void tap(String failure, BySelector... targets) {
        UiDevice device = device();
        BySelector shown = device.wait(d -> {
            for (BySelector t : targets) if (d.hasObject(t)) return t;
            return null;
        }, PICKER_MS);
        assertNotNull(failure + ", the screen was:\n" + screen(), shown);
        device.waitForIdle();
        Boolean tapped = device.wait(d -> {
            UiObject2 target = d.findObject(shown);
            if (target == null) return null;
            try {
                target.click();
                return true;
            } catch (StaleObjectException rebuilt) {
                return null;
            }
        }, PICKER_MS);
        assertNotNull(failure + " once idle, the screen was:\n" + screen(), tapped);
    }

    /** What a failed wait saw: the windows on screen, as UI Automator reads them. */
    static String screen() {
        ByteArrayOutputStream dump = new ByteArrayOutputStream();
        try {
            device().dumpWindowHierarchy(dump);
        } catch (IOException e) {
            return "(no dump: " + e + ")";
        }
        return dump.toString();
    }

    private static UiDevice device() { return UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()); }
}
