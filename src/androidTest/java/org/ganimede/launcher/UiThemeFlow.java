package org.ganimede.launcher;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.view.View;
import android.view.ViewGroup;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.Backup;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Wx;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.List;
import java.util.function.Predicate;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 107: everything Ganimede draws (Settings, the home menus, the notification bubbles, the folder pop-up's Automatic
 * background) follows the system's light or dark theme, live; only the home text colour stays the user's. A view is read as
 * its text colour and the screen pixel at its top-left corner; light is a brightness over 0.6, dark under 0.3.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class UiThemeFlow {
    private static final String APPS = "\"com.google.android.calendar/com.android.calendar.AllInOneActivity\"";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();
    private final Home home = new Home(finger);

    @Test
    public void settingsFollowsSystemTheme() throws Exception {
        assertTrue(ganimede.seed().commit());
        try {
            Shell.run("cmd uimode night no");
            ganimede.openSettings();
            Shell.until(() -> "day: Settings is not light with dark text", () -> theme("Personalizza", false));
            Shell.run("cmd uimode night yes"); // Settings open, Ganimede not restarted
            Shell.until(() -> "night: Settings did not turn dark with light text", () -> theme("Personalizza", true));
            Shell.run("cmd uimode night no");
            Tap.text("Personalizza"); // a page with section labels, in the accent colour
            Tap.text("Cartelle");
            Shell.until(() -> "day: the section label “CARTELLE” is missing or under 4.5:1 on the page", () -> readable(text("CARTELLE"), 2));
        } finally {
            Shell.run("cmd uimode night auto");
        }
    }

    @Test
    public void homeMenuFollowsSystemTheme() throws Exception {
        try {
            for (String textColour : new String[]{"light", "dark"}) { // the home text colour must not matter
                assertTrue(ganimede.seed().putString("text_color", textColour).commit());
                Shell.run("cmd uimode night no");
                ganimede.launchHome();
                home.press(home.emptySpot(), "Notifiche");
                Shell.until(() -> "day, " + textColour + " text: the menu is not light with dark text", () -> theme("Notifiche", false));
                Shell.run("cmd uimode night yes"); // the open menu, without restarting Ganimede
                Shell.until(() -> "night, " + textColour + " text: the open menu stayed light", () -> theme("Notifiche", true));
                finger.back();
            }
        } finally {
            Shell.run("cmd uimode night auto");
        }
    }

    @Test
    public void notificationBubbleFollowsSystemTheme() throws Exception {
        // a bubble appears only under a favourite app with a notification: the fixture app, pinned, posts one from "Anna"
        assertTrue(ganimede.seed().putBoolean("notif_preview", true)
                .putString("fav", Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open").commit());
        Notifications.listenerOn();
        Notifications.fixture("--ei id 1");
        try {
            Shell.run("cmd uimode night no");
            ganimede.launchHome();
            Shell.until(() -> "day: bubble not found, or not a light card with dark text", () -> theme("Anna", false));
            Shell.run("cmd uimode night yes");
            Shell.until(() -> "night: bubble not found, or not a dark card with light text", () -> theme("Anna", true));
        } finally {
            Shell.run("cmd uimode night auto");
            Notifications.fixture("--ei id 1 --ez cancel true");
        }
    }

    @Test
    public void folderAutomaticBackgroundFollowsSystemTheme() throws Exception {
        assertTrue(ganimede.seed().putString("fav", "f:look").putInt("folder_alpha", 100).putString("text_color", "light")
                .putString("folder:look", "{\"name\":\"Tre\",\"where\":\"fav\",\"apps\":[" + APPS + "]}").commit());
        try {
            Shell.run("cmd uimode night no"); // "Automatic" (folder_bg unset) with the default light home text
            ganimede.launchHome();
            float[] at = Windows.centreOf("Tre");
            finger.tap(at[0], at[1]);
            Shell.until(() -> "day: Automatic is not a light pop-up", () -> theme("Tre", false));
            Shell.until(() -> "day: the accent “Modifica pop-up” is under 4.5:1 on the light pop-up", () -> readable(text("✎ Modifica pop-up"), 2));
            Shell.run("cmd uimode night yes");
            Shell.until(() -> "night: Automatic is not a dark pop-up", () -> theme("Tre", true));
        } finally {
            Shell.run("cmd uimode night auto");
        }
    }

    @Test
    public void askDialogsFollowSystemTheme() throws Exception {
        try {
            Shell.run("cmd uimode night no");
            openFolderRow("Rinomina", false);
            Shell.until(() -> "day: the Rename field's text is under 4.5:1 on the dialog card", () -> {
                View card = Windows.onMain(() -> Windows.popupWhere(v -> v instanceof EditText));
                return card != null && readable(Windows.onMain(() -> (TextView) Windows.all(card, v -> v instanceof EditText).get(0)), -4);
            });
        } finally {
            Shell.run("cmd uimode night auto");
        }
    }

    @Test
    public void askListFollowsSystemTheme() throws Exception {
        try {
            Shell.run("cmd uimode night no");
            openFolderRow("Scegli app", false);
            Shell.until(() -> "day: a row of the app list is under 4.5:1 on the dialog card", () -> {
                TextView row = Windows.onMain(() -> {
                    View list = Windows.popupWhere(v -> v instanceof ListView);
                    return list == null ? null : (TextView) Windows.all(list, v -> v instanceof TextView && v.getParent() instanceof ListView).get(0);
                });
                return readable(row, 2);
            });
        } finally {
            Shell.run("cmd uimode night auto");
        }
    }

    @Test
    public void forecastFollowsSystemTheme() throws Exception {
        String wx = new JSONObject().put("k", 0).put("t", 21).put("time", System.currentTimeMillis()).put("place", "Prova")
                .put("src", "Prova").put("days", new JSONArray().put(new JSONObject().put("k", 0).put("max", 22).put("min", 12))).toString();
        assertTrue(ganimede.seed().putString(Backup.WEATHER, wx).commit());
        try {
            Shell.run("cmd uimode night no");
            ganimede.launchHome();
            float[] at = Windows.centreOf(Wx.sym(0) + " 21°");
            finger.tap(at[0], at[1]);
            Shell.until(() -> "day: the forecast's day row is missing or under 4.5:1 on the dialog card", () -> readable(Windows.onMain(() -> {
                Predicate<View> day = v -> v instanceof TextView && ((TextView) v).getText().toString().endsWith("22° / 12°");
                View p = Windows.popupWhere(day);
                return p == null ? null : (TextView) Windows.all(p, day).get(0);
            }), 2));
        } finally {
            Shell.run("cmd uimode night auto");
        }
    }

    @Test
    public void settingsAccentIconsReadByDay() throws Exception {
        assertTrue(ganimede.seed().putString("custom_shortcuts", "[{\"name\":\"Prova\",\"uri\":\"https://example.org\"}]").commit());
        try {
            Shell.run("cmd uimode night no");
            ganimede.openSettings();
            Tap.text("Ricerca e scorciatoie");
            Tap.text("Le mie scorciatoie");
            Shell.until(() -> "day: the star of a saved shortcut is under 3:1 on its card", () -> iconReads(Windows.onMain(() -> {
                List<View> rows = Windows.all(Windows.activityWindow(), v -> String.valueOf(v.getContentDescription()).startsWith("Prova"));
                return rows.isEmpty() ? null : ((ViewGroup) rows.get(0)).getChildAt(0);
            })));
            Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
            ganimede.awaitResumed(ganimede.settingsClass(), () -> app.startActivity(new Intent().setClassName(app, ganimede.settingsClass())
                    .putExtra("wizard", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
            Shell.until(() -> "day: the wizard page's icon is under 3:1 on the page", () -> iconReads(Windows.onMain(() -> {
                List<View> icons = Windows.all(Windows.activityWindow(), v -> v.getBackground() instanceof Glyph);
                return icons.isEmpty() ? null : icons.get(0);
            })));
        } finally {
            Shell.run("cmd uimode night auto");
        }
    }

    @Test
    public void renameDialogKeepsItsTextWhenTheScreenRotates() throws Exception {
        try {
            openFolderRow("Rinomina", true);
            float[] field = Windows.centreAtRest(() -> { // a tap on the field, as a person does: the dialog doesn't focus it by itself
                View p = Windows.popupWhere(v -> v instanceof EditText);
                return p == null || !p.hasWindowFocus() ? null : Windows.all(p, v -> v instanceof EditText).get(0);
            });
            finger.tap(field[0], field[1]);
            Windows.until(() -> "the Rename field never got the focus", () -> renameField() != null && renameField().isFocused());
            InstrumentationRegistry.getInstrumentation().sendStringSync("Zq");
            Windows.until(() -> "the typed text never reached the Rename field", () -> renameField().getText().toString().contains("Zq"));
            Shell.run("settings put system accelerometer_rotation 0");
            Shell.run("settings put system user_rotation 1");
            Shell.until(() -> "the screen did not turn landscape", () -> Windows.onMain(() -> Windows.activityWindow().getWidth() > Windows.activityWindow().getHeight()));
            Shell.until(() -> "the Rename dialog closed or lost the typed text on rotation", () -> Windows.onMain(() -> {
                EditText f = renameField();
                return f != null && f.getText().toString().contains("Zq");
            }));
        } finally {
            Shell.run("settings put system user_rotation 0");
            Shell.run("settings put system accelerometer_rotation 1");
        }
    }

    /** Main thread: the text field of the dialog over the home, or null. */
    private static EditText renameField() {
        View p = Windows.popupWhere(v -> v instanceof EditText);
        return p == null ? null : (EditText) Windows.all(p, v -> v instanceof EditText).get(0);
    }

    /** The folder "Tre" on the favourites; its pop-up, "Modifica pop-up", then the row of its menu. */
    private void openFolderRow(String row, boolean rotate) throws Exception {
        assertTrue(ganimede.seed().putString("fav", "f:look").putInt("folder_alpha", 100).putBoolean("rotate", rotate)
                .putString("folder:look", "{\"name\":\"Tre\",\"where\":\"fav\",\"apps\":[" + APPS + "]}").commit());
        ganimede.launchHome();
        float[] at = Windows.centreOf("Tre");
        finger.tap(at[0], at[1]);
        home.tapInPopup("✎ Modifica pop-up");
        home.tapInPopup(row);
    }

    /** Off the main thread: the last window showing `label` as a title or row is on a dark ground (night) or a light one, light text on dark, with 4.5:1 text. */
    private static boolean theme(String label, boolean night) {
        TextView t = text(label);
        if (t == null) return false;
        int ground = ground(t, 2);
        int ink = Windows.onMain(t::getCurrentTextColor) | 0xFF000000;
        float ground_ = Colors.luminance(ground);
        return (night ? ground_ < 0.3f : ground_ > 0.6f) && night == light(t) && Colors.contrast(ink, ground) >= 4.5;
    }

    /** Off the main thread: the view's text has 4.5:1 on the screen pixel `inset` px in from its top-left corner (negative: outside it, on its card). */
    private static boolean readable(TextView t, int inset) {
        return t != null && Colors.contrast(Windows.onMain(t::getCurrentTextColor) | 0xFF000000, ground(t, inset)) >= 4.5;
    }

    /** Off the main thread: the icon's strongest pixel reads at 3:1 (non-text contrast) on the ground at its top-left corner. */
    private static boolean iconReads(View icon) {
        if (icon == null) return false;
        int[] box = Windows.onMain(() -> {
            int[] p = new int[2];
            icon.getLocationOnScreen(p);
            return new int[]{p[0], p[1], icon.getWidth(), icon.getHeight()};
        });
        Bitmap screen = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
        try {
            int ground = screen.getPixel(box[0] + 1, box[1] + 1) | 0xFF000000;
            double best = 0;
            for (int y = box[1]; y < box[1] + box[3]; y++)
                for (int x = box[0]; x < box[0] + box[2]; x++) best = Math.max(best, Colors.contrast(screen.getPixel(x, y) | 0xFF000000, ground));
            return best >= 3;
        } finally {
            screen.recycle();
        }
    }

    private static int ground(TextView t, int inset) {
        int[] xy = Windows.onMain(() -> {
            int[] p = new int[2];
            t.getLocationOnScreen(p);
            return p;
        });
        Bitmap screen = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
        try {
            return screen.getPixel(xy[0] + inset, xy[1] + inset) | 0xFF000000;
        } finally {
            screen.recycle();
        }
    }

    private static TextView text(String label) {
        return Windows.onMain(() -> Windows.text(label));
    }

    private static boolean light(TextView t) {
        return Colors.luminance(Windows.onMain(t::getCurrentTextColor)) > 0.6f;
    }
}
