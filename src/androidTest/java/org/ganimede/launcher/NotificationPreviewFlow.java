package org.ganimede.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * F11, the notification previews of List (was e2e/sections/09-notices.sh, its first three steps; the badges are BadgeFlow).
 * Posts come from the shell and the Clock app's timer, whose notification has no title: a preview shows the app's name again,
 * so a row with a preview shows “Clock” twice. Each check of the shell steps, and the assertion that replaced it:
 * <pre>
 * Notifications pop-up shows a preview, doesn't open anything                 popUpShowsAPreviewAndOpensNothing
 *   sees “Anteprima”                                                           until “Anteprima” in a window over the home
 *   still on the home screen (preview, not opened)                             MainActivity still resumed with the window focus under it
 * List: a favourite's notifications open with a swipe; no preview under its name by default   favouriteSwipeOpensTheNotifications
 *   the badge counts the notification                                          until a badge (a number) on the home
 *   no preview under the name                                                  “Clock” seen once on the home
 *   swipe right from the overlapping left edge: the pop-up opened              swipeOpens(45 dp, +400): “Notifiche  ·  n” over the home
 *   ...: the notification is still there                                       the timer still listed after Back
 *   left-handed: swipe left from the overlapping right edge: opened / still there   left_handed, home again, swipeOpens(W - 45 dp, -400)
 *   search: the Clock row keeps its preview                                    “clo” typed: “Clock” seen twice
 *   search: a tap on the preview opens the pop-up                              tap at the preview's left + 10 px: “Notifiche” over the home
 * List: with the preview switched on it is under the name; a swipe on it opens the pop-up, a tap too   previewOnOpensWithASwipeAndATap
 *   the preview is under the name                                              “Clock” seen twice on the home
 *   swipe right on the preview: the pop-up opened / the notification is still there   swipeOpens(preview's left + 10 px, +400)
 *   a tap on the preview opens the pop-up                                      tap: “Notifiche” over the home
 *   the Clock app did not open                                                 MainActivity still resumed under it
 * </pre>
 * The search's “search did not settle” guard is gone: coordinates are read from the views themselves, at the frame they are used.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class NotificationPreviewFlow {
    private static final String CLOCK = "Clock", POPUP = "Notifiche";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();
    private final Home home = new Home(finger);

    @After
    public void noClock() {
        Notifications.noClock();
    }

    @Test
    public void popUpShowsAPreviewAndOpensNothing() throws Exception {
        ganimede.seed().commit();
        Notifications.listenerOn();
        Notifications.post("Prova", "e2etag", "Anteprima");
        ganimede.launchHome();
        home.menu(POPUP);
        Windows.until(() -> "the pop-up does not show “Anteprima”", () -> Windows.popupWith("Anteprima") != null);
        assertTrue("left the home screen", Windows.onMain(() -> Windows.activityWindow() != null)); // no app resumed over it
        close(() -> Windows.popupWith("Anteprima"));
    }

    @Test
    public void favouriteSwipeOpensTheNotifications() throws Exception {
        ganimede.seed().commit();
        Notifications.listenerOn();
        Notifications.timer();
        ganimede.launchHome();
        Windows.until(() -> "no badge on the home", () -> !Windows.all(Windows.activityWindow(),
                v -> v instanceof android.widget.TextView && ((android.widget.TextView) v).getText().toString().matches("[0-9]+\\+?")).isEmpty());
        assertEquals("a preview under the name (“Clock” seen that many times)", 1, (int) Windows.onMain(() -> clocks().size()));
        float y = Windows.centreOf(CLOCK)[1];
        swipeOpens("swipe right from the overlapping left edge", 45 * dp(), y, 400);

        ganimede.prefs().edit().putBoolean("left_handed", true).commit();
        ganimede.launchHome();
        y = Windows.centreOf(CLOCK)[1];
        float w = Windows.onMain(() -> (float) Windows.activityWindow().getWidth());
        swipeOpens("left-handed: swipe left from the overlapping right edge", w - 45 * dp(), y, -400);
        ganimede.prefs().edit().remove("left_handed").commit();
        ganimede.launchHome();
        Windows.centreOf(CLOCK); // the home drawn again

        // rows that aren't favourites (search, drawer, folders, suggestions) have no swipe: they keep the preview to reach the messages
        home.search("clo");
        Windows.until(() -> "search: no preview on the Clock row (“Clock” seen " + clocks().size() + " times)", () -> clocks().size() == 2);
        tapPreviewOpens("search");
    }

    @Test
    public void previewOnOpensWithASwipeAndATap() throws Exception {
        ganimede.seed().putBoolean("notif_preview", true).commit();
        Notifications.listenerOn();
        Notifications.timer();
        ganimede.launchHome();
        Windows.until(() -> "no preview under the name (“Clock” seen " + clocks().size() + " times)", () -> clocks().size() == 2);
        float[] preview = previewStart();
        swipeOpens("swipe right on the preview", preview[0], preview[1], 400);
        tapPreviewOpens("preview on");
    }

    /** Main thread: the “Clock” labels a person sees on the home (a row's name, its preview). */
    private static List<View> clocks() {
        View w = Windows.activityWindow();
        return w == null ? List.of() : Windows.seen(w, CLOCK);
    }

    /** The second “Clock”, the preview: 10 px inside its left edge, at its middle. */
    private float[] previewStart() {
        return Windows.onMain(() -> {
            View p = clocks().get(1);
            int[] at = new int[2];
            p.getLocationOnScreen(at);
            return new float[]{at[0] + 10, at[1] + p.getHeight() / 2f};
        });
    }

    /** A sideways swipe from (x, y) opens the pop-up, Back closes it, the notification stays. */
    private void swipeOpens(String what, float x, float y, float dx) throws InterruptedException {
        Windows.until(() -> what + ": the home never got the window focus", Windows::activityFocused);
        finger.swipe(x, y, x + dx, y, 300);
        Windows.until(() -> what + ": no pop-up", () -> Windows.popupStarting(POPUP) != null);
        close(() -> Windows.popupStarting(POPUP));
        assertTrue(what + ": the notification was dismissed", Notifications.timerUp());
    }

    /** A tap on the preview opens the pop-up, not the app. */
    private void tapPreviewOpens(String what) throws InterruptedException {
        float[] preview = previewStart();
        Windows.until(() -> what + ": the home never got the window focus", Windows::activityFocused);
        finger.tap(preview[0], preview[1]);
        Windows.until(() -> what + ": no pop-up after a tap on the preview", () -> Windows.popupStarting(POPUP) != null);
        assertTrue(what + ": it opened the app directly", Windows.onMain(() -> Windows.activityWindow() != null));
        close(() -> Windows.popupStarting(POPUP));
    }

    /** Back to the pop-up, once it has the focus; waits until it is gone. */
    private void close(java.util.function.Supplier<View> which) throws InterruptedException {
        View[] popup = {null};
        Windows.until(() -> "the pop-up never got the focus", () -> {
            popup[0] = which.get();
            return popup[0] != null && popup[0].hasWindowFocus();
        });
        finger.back();
        Windows.until(() -> "Back did not close the pop-up", () -> !popup[0].isAttachedToWindow());
    }

    private static float dp() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext().getResources().getDisplayMetrics().density;
    }
}
