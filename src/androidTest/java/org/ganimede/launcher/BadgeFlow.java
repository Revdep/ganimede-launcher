package org.ganimede.launcher;

import static org.junit.Assert.assertTrue;

import android.graphics.Rect;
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
        for (int id = 1; id <= 12; id++) Notifications.fixture("--ei id " + id + " --ez cancel true");
    }

    /** Issue 103: the count is exact up to 99 ("99+" is core's BadgeTest); two digits fit their pill, inside the screen, off the name. */
    @Test
    public void twoDigitBadgeFitsItsPillAndLeavesTheName() throws Exception {
        ganimede.seed().putString("fav", Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open").commit();
        Notifications.listenerOn();
        for (int id = 1; id <= 12; id++) Notifications.fixture("--ei id " + id);
        ganimede.launchHome();
        Windows.until(() -> "no badge “12” on the home, the badges say " + texts(badges()),
                () -> badges().stream().anyMatch(b -> "12".contentEquals(b.getText())));
        Windows.onMain(() -> {
            TextView badge = badges().stream().filter(b -> "12".contentEquals(b.getText())).findFirst().get();
            Rect pill = rect(badge), window = rect(badge.getRootView());
            assertTrue("the text “12” is wider than its pill: " + badge.getLayout().getLineWidth(0) + " of " + badge.getWidth() + " px",
                    badge.getLayout().getLineWidth(0) <= badge.getWidth());
            assertTrue("the pill " + pill + " leaves the screen " + window, window.contains(pill));
            for (View name : Windows.texts(badge.getRootView(), "Fixture"))
                assertTrue("the pill " + pill + " covers the name " + rect(name), !Rect.intersects(pill, rect(name)));
            return null;
        });
    }

    /**
     * Review of b15, a guard: at font scale 1.3 and icon 20 the badge stays on one line inside its pill. "99+" itself cannot be
     * posted: Android keeps 50 notifications per app, so the widest count a device reaches is two digits.
     */
    @Test
    public void badgeStaysOnOneLineAtFontScale13() throws Exception {
        String scale = Shell.run("settings get system font_scale").trim();
        try {
            Shell.run("settings put system font_scale 1.3");
            ganimede.seed().putString("fav", Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open").putInt("icon_size", 20).commit();
            Notifications.listenerOn();
            for (int id = 1; id <= 12; id++) Notifications.fixture("--ei id " + id);
            ganimede.launchHome();
            Windows.until(() -> "no badge “12” on the home, the badges say " + texts(badges()),
                    () -> badges().stream().anyMatch(b -> "12".contentEquals(b.getText())));
            Windows.onMain(() -> {
                TextView badge = badges().stream().filter(b -> "12".contentEquals(b.getText())).findFirst().get();
                assertTrue("the badge breaks into " + badge.getLineCount() + " lines", badge.getLineCount() == 1);
                assertTrue("the text is " + badge.getLayout().getHeight() + " px tall in a pill of " + badge.getHeight(), badge.getLayout().getHeight() <= badge.getHeight());
                return null;
            });
        } finally {
            Shell.run(scale.equals("null") ? "settings delete system font_scale" : "settings put system font_scale " + scale);
        }
    }

    private static Rect rect(View v) {
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        return new Rect(at[0], at[1], at[0] + v.getWidth(), at[1] + v.getHeight());
    }

    private static List<String> texts(List<TextView> views) {
        List<String> out = new ArrayList<>();
        for (TextView v : views) out.add(v.getText().toString());
        return out;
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
