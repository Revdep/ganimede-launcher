package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.IconRenderTest.BUILTIN;
import static org.ganimede.launcher.IconsCardFlow.tap;
import static org.ganimede.launcher.IconsCardFlow.themes;
import static org.ganimede.launcher.Pictures.diff;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.Adapter;
import android.widget.AdapterView;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.ViewAssertion;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import org.hamcrest.Matcher;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * F35, picking an entry's own icon and what keeps it (was the steps "Picker reaches icons past 4000" of
 * e2e/sections/18-icons-a.sh, "Remove from favourites also drops the shortcut's picked icon" and "Icon pack change with a
 * customised icon asks first" of 18-icons-b.sh, "Icon picker: in landscape the search and Cancel stay on the screen" of
 * 18-icons-c.sh). The search and the pack change's rules are core's (IconSetTest); here the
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
 * In landscape the picker's search and Annulla stay on the screen (issue 064)      inLandscapeThePickersSearchAndCancelStayOnTheScreen
 *   (the fixture, an icon pack, as the favourite) Icona dell'app…, All icon packs      tapped by id in the menu and the icon sheet
 *   Annulla shown                                                                     the dialog's ask_negative reads Annulla
 *   the screen turned                                                                 until the picker's resources are landscape, laid out
 *   the search field and Annulla both on the screen                                   both isDisplayed in the landscape dialog
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class IconPickerFlow {
    private static final String CAL = "com.google.android.calendar/com.android.calendar.AllInOneActivity";
    private static final String PICKED = "icon:" + CAL, OKAY = BUILTIN + "|okay";
    private static final String ASK = "Vuoi sovrascrivere le icone che hai personalizzato col nuovo icon pack?";
    private static final String BACKUP = "/sdcard/Download/ganimede-backup.json";
    private static final long PICKER_MS = 10_000;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());

    @Test
    public void pickerReachesIconsPast4000() throws Exception {
        assertTrue(ganimede.seed().putString("icon_pack", BUILTIN).putInt("icon_size", 80).putBoolean("hide_labels", true).commit());
        ganimede.launchHome();
        Bitmap before = calendarIcon();
        pickOkay();
        ganimede.awaitPref(PICKED, OKAY);
        ganimede.launchHome();
        assertTrue("the pick leaves Calendar's icon unchanged", diff(before, calendarIcon()) > 0);
    }

    /** Fable c3 P2-1: a pinned shortcut taken out of the favourites takes its picked icon with it, or the 4 MB set stays needed. */
    @Test
    public void removeFromFavouritesDropsThePickedIcon() throws Exception {
        String shortcut = "s:org.ganimede.e2e|zz1|Zz Posta", key = "icon:" + shortcut;
        assertTrue(ganimede.seed().putString("fav", shortcut).putString(key, OKAY).commit());
        assertEquals("the seeded pick is not stored", OKAY, pref(key));
        ganimede.launchHome();
        onView(WidgetPanelKit.entry(View.NO_ID, shortcut)).perform(longClick());
        onView(withId(R.id.menu_favourite)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).perform(click());
        ViewConditionIdlingResource.await("the shortcut is still in the list", WidgetPanelKit.awaitHomeFocus(),
                home -> WidgetPanelKit.entryIn(home, View.NO_ID, shortcut) == null);
        onView(WidgetPanelKit.entry(View.NO_ID, shortcut)).check(doesNotExist());
        ganimede.awaitPref(key, "the picked icon is still stored after Rimuovi dai preferiti", v -> v == null);
    }

    @Test
    public void packChangeAsksFirst() throws Exception {
        assertTrue(ganimede.seed().commit());
        ganimede.launchHome();
        pickOkay();
        ganimede.awaitPref(PICKED, "Calendar's icon could not be customised", OKAY::equals);
        themes(ganimede);
        tap(withId(R.id.settings_pack_builtin));
        asked();
        onView(withId(android.R.id.button1)).inRoot(isDialog()).check(text("Sì"));
        onView(withId(android.R.id.button2)).inRoot(isDialog()).check(text("No"));
        onView(withId(android.R.id.button3)).inRoot(isDialog()).check(text("Fai un backup"));
        assertTrue("the pack changed before an answer: icon_pack=" + pref("icon_pack"), noPack() && okayKept());

        Shell.rotationLocked(() -> {
            turnedTo(1, android.content.res.Configuration.ORIENTATION_LANDSCAPE);
            turnedTo(0, android.content.res.Configuration.ORIENTATION_PORTRAIT);
        });

        View ask = WidgetPanelKit.captureInDialog(android.R.id.message);
        pressBack();
        ViewConditionIdlingResource.await("back: the question stays", ask, v -> !v.isAttachedToWindow());
        assertTrue("back: icon_pack=" + pref("icon_pack") + ", or the customised icon went", noPack() && okayKept());

        tap(withId(R.id.settings_pack_builtin));
        asked();
        onView(withId(android.R.id.button2)).inRoot(isDialog()).perform(click());
        ganimede.awaitPref("icon_pack", "No: the built-in pack, the customised icon kept", v -> BUILTIN.equals(v) && okayKept());

        tap(withId(R.id.settings_pack_none));
        asked();
        shell("rm -f " + BACKUP);
        try {
            ask = WidgetPanelKit.captureInDialog(android.R.id.message);
            onView(withId(android.R.id.button3)).inRoot(isDialog()).perform(click());
            save("Fai un backup: no Save picker");
            // Back once the picker has the focus: one sent before it went to the question and closed it (CI)
            ViewConditionIdlingResource.await("the Save picker never took the focus", ask, v -> !v.hasWindowFocus());
            device.pressBack();
            asked();
            assertTrue("picker cancelled: icon_pack=" + pref("icon_pack") + ", or the customised icon went", BUILTIN.equals(pref("icon_pack")) && okayKept());
            onView(withId(android.R.id.button3)).inRoot(isDialog()).perform(click());
            save("Fai un backup again: no Save picker").click();
            asked(); // asked again once the file is written (SettingsPages.fileResult)
            String saved = shell("cat " + BACKUP);
            assertTrue("no backup file, or it lacks " + PICKED + ": " + saved.length() + " bytes",
                    saved.contains("\"" + PICKED.replace("/", "\\/") + "\"")); // org.json writes / as \/
        } finally {
            shell("rm -f " + BACKUP);
        }
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
        ganimede.awaitPref("icon_pack", "Sì: no pack, the customised icon replaced", v -> "".equals(v) && !ganimede.prefs().contains(PICKED));
    }

    @Test
    public void inLandscapeThePickersSearchAndCancelStayOnTheScreen() throws Exception {
        // rotate: the picker is a dialog of the home, which stays upright unless its rotation is allowed (HomeLook)
        assertTrue(ganimede.seed().putString("fav", IconRenderTest.FIXTURE).putBoolean("hide_labels", false)
                .putBoolean("rotate", true).commit());
        ganimede.launchHome();
        WidgetPanelKit.awaitHomeFocus();
        onView(firstFavourite()).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_app_icon);
        WidgetPanelKit.tapInSheet(R.id.menu_icon_all_packs);
        View search = WidgetPanelKit.captureInDialog(R.id.icon_picker_search);
        onView(withId(R.id.ask_negative)).inRoot(isDialog()).check(text("Annulla"));
        Shell.rotationLocked(() -> {
            shell("settings put system user_rotation 1");
            // the home handles the turn itself (configChanges): the same dialog is laid out again for the new screen
            ViewConditionIdlingResource.await("the screen did not turn", search, v -> v.hasWindowFocus()
                    && v.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                    && !v.getRootView().isLayoutRequested());
            onView(withId(R.id.icon_picker_search)).inRoot(isDialog()).check(matches(isDisplayed()));
            onView(withId(R.id.ask_negative)).inRoot(isDialog()).check(text("Annulla")).check(matches(isDisplayed()));
        });
    }

    /**
     * Issue 062: icons are decoded off the main thread while the grid scrolls. The grid jumps to its end in one layout
     * (GridView.setSelection, as onData scrolls): the cells that layout binds carry no icon yet, none decoded by getView on
     * the main thread, nor one left from a recycled cell; each gets its own once decoded, waited for by the grid's redraws.
     */
    @Test
    public void scrolledCellsGetTheirIconsOffTheMainThread() throws Exception {
        assertTrue(ganimede.seed().commit());
        ganimede.launchHome();
        WidgetPanelKit.awaitHomeFocus();
        onView(firstFavourite()).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_app_icon);
        WidgetPanelKit.tapInSheet(R.id.menu_icon_builtin);
        onView(withId(R.id.icon_picker_search)).inRoot(isDialog()).perform(replaceText("")); // every icon of the set
        GridView grid = (GridView) WidgetPanelKit.captureInDialog(R.id.icon_picker_grid);
        ViewConditionIdlingResource.await("the built-in set never filled the grid", grid, g -> grid.getCount() > 4000 && !g.isLayoutRequested());
        List<String> decoded = new ArrayList<>();
        onView(withId(R.id.icon_picker_grid)).inRoot(isDialog()).perform(new ViewAction() {
            @Override public Matcher<View> getConstraints() { return isDisplayed(); }
            @Override public String getDescription() { return "jump to the last icon in one layout, reading the cells it binds"; }
            @Override public void perform(UiController ui, View view) {
                int last = grid.getCount() - 1;
                ViewTreeObserver.OnGlobalLayoutListener bound = new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override public void onGlobalLayout() {
                        if (grid.getLastVisiblePosition() != last) return;
                        grid.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                        for (int i = 0; i < grid.getChildCount(); i++) {
                            ImageView cell = (ImageView) grid.getChildAt(i);
                            if (cell.getDrawable() != null) decoded.add(String.valueOf(cell.getContentDescription()));
                        }
                    }
                };
                grid.getViewTreeObserver().addOnGlobalLayoutListener(bound);
                grid.setSelection(last);
                ui.loopMainThreadUntilIdle();
                grid.getViewTreeObserver().removeOnGlobalLayoutListener(bound);
            }
        });
        assertEquals("cells bound with an icon already there (decoded on the main thread, or a recycled cell's)", "[]", decoded.toString());
        ViewConditionIdlingResource.await("the cells scrolled to never got their icons", grid, g -> {
            if (grid.getLastVisiblePosition() != grid.getCount() - 1 || grid.getChildCount() == 0) return false;
            for (int i = 0; i < grid.getChildCount(); i++) if (((ImageView) grid.getChildAt(i)).getDrawable() == null) return false;
            return true;
        });
    }

    /**
     * lib.sh pick_okay: long-press Calendar on the home, Icona dell'app…, the built-in set, search "okay" (far past its 4000th
     * name), tap it. The field starts with the app's name; the search runs off the main thread, so the cell is waited for.
     */
    private void pickOkay() {
        WidgetPanelKit.awaitHomeFocus();
        onView(firstFavourite()).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_app_icon);
        WidgetPanelKit.tapInSheet(R.id.menu_icon_builtin);
        onView(withId(R.id.icon_picker_search)).check(text("calendar"));
        onView(withId(R.id.icon_picker_search)).perform(replaceText("okay"));
        ViewConditionIdlingResource.await("searching okay finds no okay icon", WidgetPanelKit.captureInDialog(R.id.icon_picker_grid), grid -> {
            Adapter items = ((AdapterView<?>) grid).getAdapter();
            if (!grid.hasWindowFocus() || items == null) return false;
            for (int i = 0; i < items.getCount(); i++) if (OKAY.equals(items.getItem(i))) return true;
            return false;
        });
        onData(equalTo((Object) OKAY)).inAdapterView(withId(R.id.icon_picker_grid)).perform(click());
    }

    /** Calendar's favourite row, the first of the seeded favourites. */
    private static Matcher<View> firstFavourite() {
        return WidgetPanelKit.nth(R.id.favourite_row, R.id.home_screen, 0);
    }

    /** The first favourite as it draws itself once its final icon is shown. */
    private static Bitmap calendarIcon() {
        ViewConditionIdlingResource.await("Calendar is not shown with its final icon", WidgetPanelKit.capture(firstFavourite()),
                v -> Pictures.settled(v, true));
        Bitmap[] drawn = new Bitmap[1];
        onView(firstFavourite()).check((row, missing) -> {
            if (missing != null) throw missing;
            drawn[0] = Pictures.draw(row);
        });
        return drawn[0];
    }

    /** The pack question, shown in a focused window. */
    private static void asked() {
        onView(withId(android.R.id.message)).inRoot(isDialog()).check(text(ASK)).check(matches(isDisplayed()));
    }

    /** Turns the screen; the question is shown again by the screen built for that orientation (not the old one). */
    private void turnedTo(int rotation, int orientation) throws IOException {
        View old = WidgetPanelKit.captureInDialog(android.R.id.message);
        shell("settings put system user_rotation " + rotation);
        ViewConditionIdlingResource.await("the screen is built again", old, v -> !v.isAttachedToWindow());
        onView(withId(android.R.id.message)).inRoot(isDialog()).check(text(ASK)).check((ask, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the question is not shown by a screen of that orientation", orientation, ask.getResources().getConfiguration().orientation);
        });
    }

    private static ViewAssertion text(String expected) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            assertEquals(expected, view instanceof TextView t ? t.getText().toString() : null);
        };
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
}
