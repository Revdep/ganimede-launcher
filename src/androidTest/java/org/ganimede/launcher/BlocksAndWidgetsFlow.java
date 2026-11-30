package org.ganimede.launcher;


import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * F20 (part), widgets in a pop-up folder (was e2e/sections/12-folders-a.sh "Folders: a folder with a widget opens, loses an
 * app, opens again (the widget moves to the new pop-up)"); the blocks' resize steps join in phase 3. Each check of the shell
 * step, and the assertion that replaced it:
 * <pre>
 * sees “Clock · Stopwatch” (offered by Aggiungi widget)                  tapped in the widget list over the home
 * the widget is stored in the folder                                     awaitPref(folder:wid, holds "widgets")
 * the pop-up opens with its apps                                         until Contacts in the pop-up
 * the widget is drawn in the pop-up                                      until drawn(): the Stopwatch's dial covers ≥ 30 % of its view both ways
 * sees “Rimuovi dalla cartella”                                          the pop-up icon's menu shows it, tapped
 * the pop-up came back without Contacts, widget kept (launcher alive)    until a pop-up with Clock and no Contacts (this process is the launcher's)
 * the widget is drawn in the rebuilt pop-up                              until drawn()
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class BlocksAndWidgetsFlow {
    private static final String APPS = "\"com.google.android.calendar/com.android.calendar.AllInOneActivity\","
            + "\"com.google.android.deskclock/com.android.deskclock.DeskClock\","
            + "\"com.google.android.contacts/com.android.contacts.activities.PeopleActivity\"";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();
    private final Home home = new Home(finger);

    @Test
    public void aFolderWithAWidgetOpensLosesAnAppAndOpensAgain() throws Exception {
        Notifications.noClock();
        Shell.run("appwidget grantbind --package " + GanimedeRule.PKG);
        ganimede.seed().putString("fav", "f:wid")
                .putString("folder:wid", "{\"name\":\"ConWidget\",\"where\":\"fav\",\"apps\":[" + APPS + "]}").commit();
        ganimede.launchHome();
        focused();
        home.hold(Windows.centreOf("ConWidget"), "Aggiungi widget");
        home.tapInPopup("Clock · Stopwatch");
        ganimede.awaitPref("folder:wid", "a folder with widgets", v -> v != null && v.toString().contains("widgets"));

        focused();
        float[] f = Windows.centreOf("ConWidget");
        finger.tap(f[0], f[1]);
        Windows.until(() -> "the pop-up did not open with its apps", () -> Windows.popupWith("Contacts") != null);
        Shell.until(() -> "the widget's area in the pop-up is blank", BlocksAndWidgetsFlow::drawn);

        View popup = Windows.onMain(() -> Windows.popupWith("Contacts"));
        Windows.until(() -> "the pop-up never got the focus", popup::hasWindowFocus);
        home.hold(Windows.centreAtRest(() -> Windows.texts(popup, "Contacts").get(0)), "Rimuovi dalla cartella");
        Windows.until(() -> "the pop-up was not rebuilt without Contacts", () -> Windows.popupWith("Clock") != null && Windows.popupWith("Contacts") == null);
        Shell.until(() -> "the widget's area in the rebuilt pop-up is blank", BlocksAndWidgetsFlow::drawn);
    }

    /**
     * The Stopwatch's view, as on screen, is drawn: what differs from its corner's colour (12 % tolerance, the
     * shell's `magick -fuzz 12% -trim`) covers at least 30 % of its width and of its height. An unsized widget left it flat.
     */
    private static boolean drawn() {
        Rect r = Windows.onMain(() -> {
            Rect out = new Rect();
            for (View root : Windows.roots())
                for (View v : Windows.all(root, x -> "Stopwatch".contentEquals(String.valueOf(x.getContentDescription())) && Windows.visibleToUser(x)))
                    v.getGlobalVisibleRect(out);
            return out;
        });
        if (r.width() <= 0 || r.height() <= 0) return false;
        Bitmap screen = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
        try {
            int bg = screen.getPixel(r.left, r.top), left = r.right, right = r.left, top = r.bottom, bottom = r.top;
            for (int y = r.top; y < r.bottom; y++)
                for (int x = r.left; x < r.right; x++) {
                    int p = screen.getPixel(x, y);
                    if (Math.max(Math.abs(Color.red(p) - Color.red(bg)), Math.max(Math.abs(Color.green(p) - Color.green(bg)),
                            Math.abs(Color.blue(p) - Color.blue(bg)))) <= 31) continue;
                    left = Math.min(left, x);
                    right = Math.max(right, x + 1);
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y + 1);
                }
            return (right - left) * 100 >= 30 * r.width() && (bottom - top) * 100 >= 30 * r.height();
        } finally {
            screen.recycle();
        }
    }

    private static void focused() throws InterruptedException {
        Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
    }
}
