package org.ganimede.launcher;

import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.ganimede.launcher.IconRenderTest.BUILTIN;
import static org.ganimede.launcher.IconRenderTest.CALENDAR;
import static org.ganimede.launcher.IconsCardFlow.tap;
import static org.ganimede.launcher.IconsCardFlow.themes;
import static org.ganimede.launcher.Pictures.diff;
import static org.ganimede.launcher.Pictures.icon;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.EditText;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.IOException;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

/**
 * F35, picking an entry's own icon and what keeps it (was the steps "Picker reaches icons past 4000" of
 * e2e/sections/18-icons-a.sh, "Remove from favourites also drops the shortcut's picked icon" and "Icon pack change with a
 * customised icon asks first" of 18-icons-b.sh). The search and the pack change's rules are core's (IconSetTest); here the
 * real long-press menu, picker, question, rotation and Save picker. Each check, and the assertion that replaced it:
 * <pre>
 * Picker reaches icons past 4000                                                    pickerReachesIconsPast4000
 *   searching okay shows the okay icon, far past the 4000th name                      pickOkay: the cell named okay shown, tapped
 *   the pick is saved by name (builtin:arcticons|okay)                                until icon:Calendar is builtin:arcticons|okay
 *   the picked icon replaces Calendar's on the home                                   diff(before, after the restart) > 0
 * Remove from favourites also drops the shortcut's picked icon                      removeFromFavouritesDropsThePickedIcon
 *   the picked icon is stored for the shortcut                                        the seeded key read back
 *   (a ko) the shortcut is not in the list / is still in the list                     until Zz Posta shown / gone
 *   the picked icon went with the shortcut                                            until the key is gone
 * Icon pack change with a customised icon asks first: turn, back, No, backup, Sì    packChangeAsksFirst
 *   Calendar's icon customised                                                        pickOkay, until icon:Calendar is saved
 *   the question offers Sì, No and Fai un backup                                      the four texts shown
 *   while it asks, the pack is unchanged                                              icon_pack unset or empty, the pick kept
 *   turned: the question is still there                                               until a landscape window shows it
 *   (a ko) upright again: the question is gone                                        until a portrait window shows it
 *   back: no change of pack, the customised icon stays                                until the question is gone; pack and pick unchanged
 *   No: the built-in pack is chosen, the customised icon stays                        until icon_pack is builtin, the pick kept
 *   Fai un backup opens the backup's Save picker                                      the picker's SAVE shown (UI Automator)
 *   picker cancelled: the same question again, nothing changed                        until the question; pack and pick unchanged
 *   (a ko) Fai un backup again: no Save picker                                        SAVE shown again
 *   the backup file is saved, with the customised icon                                Download/ganimede-backup.json holds icon:Calendar
 *   after the backup the same question again                                          until the question (asked once the file is written)
 *   Sì: no pack, and the customised icon is replaced                                  until icon_pack is "" and the pick is gone
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector (29), as Windows
public final class IconPickerFlow {
    private static final String CAL = "com.google.android.calendar/com.android.calendar.AllInOneActivity";
    private static final String PICKED = "icon:" + CAL, OKAY = BUILTIN + "|okay";
    private static final String ASK = "Vuoi sovrascrivere le icone che hai personalizzato col nuovo icon pack?";
    private static final String BACKUP = "/sdcard/Download/ganimede-backup.json";
    private static final long PICKER_MS = 10_000;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();
    private final UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());

    @Test
    public void pickerReachesIconsPast4000() throws Exception {
        assertTrue(ganimede.seed().putString("icon_pack", BUILTIN).putInt("icon_size", 80).putBoolean("hide_labels", true).commit());
        ganimede.launchHome();
        Bitmap before = icon(CALENDAR, true);
        pickOkay();
        until("the pick is not saved as " + OKAY + ": " + pref(PICKED), () -> OKAY.equals(pref(PICKED)));
        ganimede.launchHome();
        assertTrue("the pick leaves Calendar's icon unchanged", diff(before, icon(CALENDAR, true)) > 0);
    }

    /** Fable c3 P2-1: a pinned shortcut taken out of the favourites takes its picked icon with it, or the 4 MB set stays needed. */
    @Test
    public void removeFromFavouritesDropsThePickedIcon() throws Exception {
        String shortcut = "s:org.ganimede.e2e|zz1|Zz Posta", key = "icon:" + shortcut;
        assertTrue(ganimede.seed().putString("fav", shortcut).putString(key, OKAY).commit());
        assertEquals("the seeded pick is not stored", OKAY, pref(key));
        ganimede.launchHome();
        longPress(Windows.centreOf("Zz Posta"), "Rimuovi dai preferiti");
        tapText("Rimuovi dai preferiti");
        until("the shortcut is still in the list", () -> Windows.text("Zz Posta") == null);
        until("the picked icon is still stored after Rimuovi dai preferiti", () -> !ganimede.prefs().contains(key));
    }

    @Test
    public void packChangeAsksFirst() throws Exception {
        assertTrue(ganimede.seed().commit());
        ganimede.launchHome();
        pickOkay();
        until("Calendar's icon could not be customised", this::okayKept);
        themes(ganimede);
        tap(withText("Arcticons (integrato)"));
        asked();
        for (String b : new String[]{"Sì", "No", "Fai un backup"}) assertTrue("no " + b, Windows.onMain(() -> Windows.text(b) != null));
        assertTrue("the pack changed before an answer: icon_pack=" + pref("icon_pack"), noPack() && okayKept());

        try {
            shell("settings put system accelerometer_rotation 0");
            shell("settings put system user_rotation 1");
            until("turned: the question is gone", () -> askedIn(Configuration.ORIENTATION_LANDSCAPE));
            shell("settings put system user_rotation 0");
            until("upright again: the question is gone", () -> askedIn(Configuration.ORIENTATION_PORTRAIT));
        } finally {
            shell("settings put system user_rotation 0");
            shell("settings put system accelerometer_rotation 1");
        }

        asked();
        finger.back();
        until("back: the question stays", () -> Windows.text(ASK) == null);
        assertTrue("back: icon_pack=" + pref("icon_pack") + ", or the customised icon went", noPack() && okayKept());

        tap(withText("Arcticons (integrato)"));
        asked();
        tapText("No");
        until("No: icon_pack=" + pref("icon_pack") + ", or the customised icon went", () -> BUILTIN.equals(pref("icon_pack")) && okayKept());

        tap(withText("Nessuno (icone delle app)"));
        asked();
        shell("rm -f " + BACKUP);
        try {
            tapText("Fai un backup");
            save("Fai un backup: no Save picker");
            // Back once the picker has the focus: one sent before it went to the question and closed it (CI)
            until("the Save picker never took the focus", () -> Windows.text(ASK) == null || !Windows.text(ASK).hasWindowFocus());
            device.pressBack();
            asked();
            assertTrue("picker cancelled: icon_pack=" + pref("icon_pack") + ", or the customised icon went", BUILTIN.equals(pref("icon_pack")) && okayKept());
            tapText("Fai un backup");
            save("Fai un backup again: no Save picker").click();
            asked(); // asked again once the file is written (SettingsPages.fileResult)
            String saved = shell("cat " + BACKUP);
            assertTrue("no backup file, or it lacks " + PICKED + ": " + saved.length() + " bytes",
                    saved.contains("\"" + PICKED.replace("/", "\\/") + "\"")); // org.json writes / as \/
        } finally {
            shell("rm -f " + BACKUP);
        }
        tapText("Sì");
        until("Sì: icon_pack=" + pref("icon_pack") + ", or the customised icon stays", () -> "".equals(pref("icon_pack")) && !ganimede.prefs().contains(PICKED));
    }

    /**
     * lib.sh pick_okay: long-press Calendar on the home, Icona dell'app…, the built-in set, search "okay" (far past its 4000th
     * name), tap it. The field starts with the app's name; the search runs off the main thread, so the cell is waited for.
     */
    private void pickOkay() throws InterruptedException {
        Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
        // focus can come before the app list is loaded: wait for the Calendar cell itself
        Windows.until(() -> "the home shows no Calendar", () -> Pictures.described(CALENDAR) != null);
        float[] calendar = Windows.onMain(() -> Windows.centre(Pictures.described(CALENDAR)));
        longPress(calendar, "Icona dell'app…");
        tapText("Icona dell'app…");
        tapText("Arcticons (integrato)");
        until("the picker's search does not start with calendar", () -> "calendar".equals(String.valueOf(field() == null ? null : field().getText())));
        Windows.onMain(() -> { field().setText("okay"); return null; });
        until("searching okay finds no okay icon", () -> {
            View okay = Pictures.described("okay");
            return okay != null && okay.hasWindowFocus();
        });
        float[] okay = Windows.onMain(() -> Windows.centre(Pictures.described("okay")));
        finger.tap(okay[0], okay[1]);
    }

    /** Main thread: the picker's search field, or null. */
    private static EditText field() {
        View top = Windows.text("Arcticons (integrato)") == null ? null : Windows.text("Arcticons (integrato)").getRootView();
        if (top == null) return null;
        List<View> f = Windows.all(top, v -> v instanceof EditText);
        return f.isEmpty() ? null : (EditText) f.get(0);
    }

    /** Held until the menu shows that row, then lifted in place. */
    private void longPress(float[] at, String row) throws InterruptedException {
        Windows.until(() -> "the home never got the window focus", Windows::activityFocused); // a press before it is lost
        finger.down(at[0], at[1]);
        try {
            until("the long-press opened no menu with " + row, () -> Windows.text(row) != null);
        } catch (AssertionError e) { // what was on screen instead (CI only, 2 in 2 on t3)
            throw new AssertionError(e.getMessage() + " at " + at[0] + "," + at[1] + "; the screen:\n" + Picker.screen(), e);
        }
        finger.still();
        assertTrue("the lift after the long-press was not delivered", finger.up());
    }

    /** Taps a text in its window once that window has the focus (a tap before it is lost). */
    private void tapText(String text) throws InterruptedException {
        until("“" + text + "” is not shown in a focused window", () -> Windows.text(text) != null && Windows.text(text).hasWindowFocus());
        float[] c = Windows.onMain(() -> Windows.centre(Windows.text(text)));
        finger.tap(c[0], c[1]);
    }

    /** The pack question, shown in a focused window. */
    private void asked() throws InterruptedException {
        until("no pack question", () -> Windows.text(ASK) != null && Windows.text(ASK).hasWindowFocus());
    }

    /** Main thread: the question is shown by a screen laid out in that orientation (the rebuilt one, not the old). */
    private static boolean askedIn(int orientation) {
        View ask = Windows.text(ASK);
        return ask != null && ask.isAttachedToWindow() && ask.getResources().getConfiguration().orientation == orientation;
    }

    /** The backup's Save picker (DocumentsUI), its SAVE button once shown and idle. */
    private UiObject2 save(String failure) {
        Pattern save = Pattern.compile("(?i)save");
        assertTrue(failure, device.wait(Until.hasObject(By.text(save).pkg(Pattern.compile(".*documentsui"))), PICKER_MS));
        device.waitForIdle();
        return device.findObject(By.text(save).pkg(Pattern.compile(".*documentsui")));
    }

    private boolean okayKept() {
        return OKAY.equals(pref(PICKED));
    }

    private boolean noPack() {
        String p = pref("icon_pack");
        return p == null || p.isEmpty();
    }

    private String pref(String key) {
        return ganimede.prefs().getString(key, null);
    }

    private String shell(String command) throws IOException {
        return device.executeShellCommand(command);
    }

    private static void until(String failure, BooleanSupplier holds) throws InterruptedException {
        Windows.until(() -> failure, holds);
    }
}
