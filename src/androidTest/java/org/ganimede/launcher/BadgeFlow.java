package org.ganimede.launcher;

import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * F12, notification badges on the home (was e2e/sections/09-notices.sh, its last three steps). The rules (what counts, the
 * sum, the cap) are core's BadgeTest; here the real cells' clipping, TalkBack's description, and a folder following the posts.
 * Each check of the shell steps, and the assertion that replaced it:
 * <pre>
 * A folder's badge is the sum of its apps' (Fixture + Clock); it drops when one is dismissed, none at zero   folderBadgeIsTheSumOfItsApps
 *   fixture app built and installed                                                tools/instrument.sh installs it
 *   (no count on Clock in the pop-up)                                              k read from Clock's description in the folder's pop-up
 *   the folder counts Clock's k                                                    until the folder is described “Somma, k notific…”
 *   two fixture posts: the folder says k+2                                         until “Somma, k+2 notific…”
 *   the folder's badge shows k+2                                                   a badge “k+2” on the home
 *   one dismissed: the folder drops to k+1                                         until “Somma, k+1 notific…”
 *   List: the folder row says k+1                                                  mode list, home again: until “Somma, k+1 notific…”
 *   nothing left: the folder has no count                                          fixture cancelled, Clock cleared: until described “Somma”
 * </pre>
 * The shell waited for the app's “badges shown n” log line; here for the badges themselves.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class BadgeFlow {
    private static final String DESKCLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    private static final Pattern COUNT = Pattern.compile("[0-9]+\\+?");

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();

    @After
    public void clean() {
        Notifications.noClock();
        Notifications.fixture("--ei id 1 --ez cancel true");
        Notifications.fixture("--ei id 2 --ez cancel true");
    }

    @Test
    public void folderBadgeIsTheSumOfItsApps() throws Exception { // issue 093
        String fixture = Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open";
        ganimede.seed().putString("fav", "f:sum")
                .putString("folder:sum", "{\"name\":\"Somma\",\"where\":\"fav\",\"apps\":[\"" + fixture + "\",\"" + DESKCLOCK + "\"]}").commit();
        Notifications.listenerOn();
        Notifications.timer();
        ganimede.launchHome();
        // Clock's own count, as its icon in the folder's pop-up says it (the timer may post more than one notification)
        Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
        float[] folder = Windows.centreOf("Somma");
        finger.tap(folder[0], folder[1]);
        int[] k = {0};
        Windows.until(() -> "no count on Clock in the pop-up: the timer posted nothing that counts", () -> {
            View popup = Windows.popupWith("Clock");
            if (popup == null) return false;
            for (View v : Windows.all(popup, x -> x.getContentDescription() != null)) {
                Matcher m = Pattern.compile("Clock, ([0-9]+) notific.*").matcher(v.getContentDescription());
                if (m.matches()) { k[0] = Integer.parseInt(m.group(1)); return true; }
            }
            return false;
        });
        View popup = Windows.onMain(() -> Windows.popupWith("Clock"));
        Windows.until(() -> "the pop-up never got the focus", popup::hasWindowFocus);
        finger.back();
        Windows.until(() -> "Back did not close the pop-up", () -> !popup.isAttachedToWindow());

        says(k[0]);
        Notifications.fixture("--ei id 1");
        Notifications.fixture("--ei id 2");
        says(k[0] + 2);
        String shown = String.valueOf(k[0] + 2); // k is 1 or 2: under the cap of 9
        assertTrue("no badge “" + shown + "” on the folder", Windows.onMain(() -> badges().stream().anyMatch(b -> shown.contentEquals(b.getText()))));
        Notifications.fixture("--ei id 2 --ez cancel true");
        says(k[0] + 1);
        ganimede.launchHome();
        says(k[0] + 1);
        Notifications.fixture("--ei id 1 --ez cancel true");
        Notifications.noClock();
        Windows.until(() -> "the folder is described " + folderDescriptions() + ", expected “Somma”", () -> !described("Somma").isEmpty());
    }

    /** Waits for the folder's description to hold n. */
    private static void says(int n) throws InterruptedException {
        Windows.until(() -> "the folder is described " + folderDescriptions() + ", expected “Somma, " + n + " notific…”",
                () -> !described("Somma, " + n + " notific.*").isEmpty());
    }

    private static List<String> folderDescriptions() {
        List<String> out = new ArrayList<>();
        for (View v : described("Somma.*")) out.add(String.valueOf(v.getContentDescription()));
        return out;
    }

    /** Main thread: the home's shown views whose description matches. */
    private static List<View> described(String regex) {
        View w = Windows.activityWindow();
        if (w == null) return List.of();
        return Windows.all(w, v -> v.getContentDescription() != null && v.getContentDescription().toString().matches(regex));
    }

    /** Main thread: the badges a person sees on the home: numbers (9+ at the cap). */
    private static List<TextView> badges() {
        View w = Windows.activityWindow();
        List<TextView> out = new ArrayList<>();
        if (w == null) return out;
        for (View v : Windows.all(w, x -> x instanceof TextView && COUNT.matcher(((TextView) x).getText()).matches() && Windows.visibleToUser(x)))
            out.add((TextView) v);
        return out;
    }
}
