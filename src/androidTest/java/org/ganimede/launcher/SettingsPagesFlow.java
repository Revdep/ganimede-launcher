package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.typeText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isRoot;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withTagValue;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.widget.TextView;

import androidx.test.espresso.ViewAssertion;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.hamcrest.Matcher;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * F28, the settings pages: each opens from its row on the settings home and one control on it changes its pref (was
 * e2e/sections/14-pages.sh, one ~370 s step that broke in cascade; here a test per page, each from its own state). The
 * section's Ganimede-button step is FabFlow. Each check of the shell section, and the assertion that replaced it:
 * <pre>
 * Customize: themes and fonts; the folder look is its own pill, Temi no longer carries it   customizeThemesFontsAndFolderPill
 *   “Personalizza” opens its page (“Tutto lo schermo”)                open("Personalizza", "Tutto lo schermo")
 *   Customize opens its Themes pill                                   Temi tapped, “TEMI” present
 *   look: theme preset: clock_style = vertical (not before)           changes(clock_style, vertical): Bosco nebbioso
 *   look: font choice: font = monospace (not before)                  changes(font, monospace): Monospaziato
 *   back on the settings home (×3)                                    back(): the hint of the settings home displayed
 *   Customize has a Cartelle pill with the folder controls            Cartelle tapped; Colore dello sfondo, Opacità…, Colonne present
 *   Temi no longer shows the folder controls                          Temi tapped: Colonne, Colore dello sfondo doesNotExist (whole page)
 * Customize links to the Ganimede button page; the button page toggles and its double tap   customizeLinksTheButtonPage
 *   “Personalizza” opens its page (“Tutto lo schermo”)             open("Personalizza", "Tutto lo schermo")
 *   sees “Uso con la mano sinistra (specchiato)”                      Tutto lo schermo tapped, the row present
 *   Customize has no second switch for the button                     Mostra il pulsante Ganimede, Pulsante rapido doesNotExist (whole page)
 *   Customize's “Pulsante Ganimede” link opens the button page        link tapped, Mostra il pulsante Ganimede present
 *   Back returns to the settings home                                 backHome()
 *   “Pulsante Ganimede” opens its page                                open("Pulsante Ganimede", "Mostra il pulsante Ganimede")
 *   button: toggle: fab = true (not before)                           changes(fab, true)
 *   sees “Doppio tocco”; button: double-tap gesture: fab_double = popup   changes(fab_double, popup): Doppio tocco, Apri il pop-up del pulsante
 *   back on the settings home                                         back()
 * Weather, calendar, gestures and wellbeing pages: one control each changes its pref   weather, calendar, gestures, wellbeing
 *   “Meteo” opens its page; weather: unit: fahrenheit = true          weather: open, changes(fahrenheit, true), back()
 *   “Calendario e produttività” opens; calendar: event_preview = false   calendar: open, changes(event_preview, false), back()
 *   “Gesti” opens; gestures: vibration: haptics = false               gestures: open, changes(haptics, false), back()
 *   “Notifiche e benessere” opens (access granted)                    wellbeing: listener on, open
 *   wellbeing: summary = true; preview under favourites: notif_preview = true   changes(summary, true), changes(notif_preview, true), back()
 * Search page: the shortcuts page and its form survive a font-scale rebuild   searchShortcutsSurviveAFontScaleRebuild
 *   “Ricerca e scorciatoie” opens its page                            open(...)
 *   search: engine = Brave Search (not before)                        changes(engine, Brave Search)
 *   search → Le mie scorciatoie opens the shortcuts page              Aggiungi una scorciatoia present
 *   font scale 1.15 / back: still on the shortcuts page (×2)          rebuilt(): a new Settings resumed, Aggiungi una scorciatoia present
 *   the shortcut form keeps its typed name across a rebuild           Rotta typed, two rebuilds, Rotta present
 *   (the form closes with Back)                                       Rotta doesNotExist after Back
 *   Back from the shortcuts returns to the search page                Scorri in su… present
 *   back on the settings home                                         back()
 * Hidden apps, Privacy rows and the language page                     hiddenApps, privacyRows, language
 *   “App nascoste” opens; Chrome listed; Unhide empties the list      Chrome present; Mostra di nuovo tapped; Nessuna app nascosta present
 *   “Privacy e permessi” opens; sees Accesso alle notifiche, Calendario, Contatti, Info app   each present
 *   “Lingua” opens; language: English: lang = en; the page switched   changes(lang, en); The whole launcher… present
 *   language: back to Italian: lang = it; and back to Italian         changes(lang, it); Tutto il launcher… present
 *   back on the settings home (×3)                                    back()
 * Backup page: the restore confirmation survives a rotation (issue 063)   backupRestoreConfirmationSurvivesARotation
 *   “Backup e ripristino” opens its page                              open(...)
 *   (no restore confirmation to rotate / the screen did not turn)     Ripristinare il backup? shown; the display turned (rotation 90/270)
 *   the restore confirmation survives a rotation                      Ripristinare il backup? shown on the rebuilt Settings
 *   back on the settings home                                         back()
 * About: redo the guided setup opens the wizard                        aboutRedoesTheGuidedSetup
 *   “Informazioni” opens; the wizard opens, the settings hint gone    Benvenuto present, Tocca una parte… doesNotExist
 * Settings home: its rows outlive the preview's icons arriving         settingsHomeRowsOutliveThePreviewIcons
 * Settings home: no notification-access row on first run              settingsHomeHasNoNotificationAccessRow
 *   no “Accesso alle notifiche” row on the settings home              doesNotExist on the whole page, access off
 * Media player: its buttons have a content description                mediaPlayerButtonsAreDescribed
 *   fixture app built and installed                                   tools/instrument.sh installs it
 *   the playing session shows a Pause button with a description       Pausa described on the home
 *   Previous and Next are described too                               Precedente, Avanti described
 * </pre>
 * A whole page is checked at once here (its views, scrolled out or not): the shell's page_top/absent_on_page scrolling is gone.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // MediaStore.Downloads
public final class SettingsPagesFlow {
    private static final String CHROME = "com.android.chrome/com.google.android.apps.chrome.Main";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void customizeThemesFontsAndFolderPill() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_customize), withId(R.id.settings_brick_screen));
        tap(withId(R.id.settings_themes));
        present(withId(R.id.settings_themes_title));
        changes("clock_style", "vertical", () -> tap(allOf(withId(R.id.settings_preset), withTagValue(is((Object) "Misty forest")))));
        changes("font", "monospace", () -> tap(choice("monospace")));
        back();

        tap(withId(R.id.settings_customize));
        tap(withId(R.id.settings_folders));
        for (int control : new int[]{R.id.folder_background_automatic, R.id.folder_alpha_control, R.id.folder_columns_control}) present(withId(control));
        back();
        tap(withId(R.id.settings_customize));
        tap(withId(R.id.settings_themes));
        present(withId(R.id.settings_themes_title));
        onView(withId(R.id.folder_columns_control)).check(doesNotExist());
        onView(withId(R.id.folder_background_automatic)).check(doesNotExist());
        back();
    }

    /** Issue 171: the strip of pills, read in the order it is drawn; "Tutto lo schermo" first, the rest sorted by the Italian names. */
    @Test
    public void customizePillsAreAlphabetical() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_customize), withId(R.id.settings_brick_screen));
        int[] expected = {R.id.settings_brick_screen, R.id.settings_brick_alpha, R.id.settings_brick_apps, R.id.settings_folders,
                R.id.settings_brick_line, R.id.settings_brick_media, R.id.settings_brick_clock, R.id.settings_brick_event, R.id.settings_themes};
        onView(withId(R.id.settings_brick_screen)).check((first, missing) -> {
            if (missing != null) throw missing;
            ViewGroup strip = (ViewGroup) first.getParent();
            int[] shown = new int[strip.getChildCount()];
            for (int i = 0; i < shown.length; i++) shown[i] = strip.getChildAt(i).getId();
            assertEquals("Tutto lo schermo, Alfabeto, App, Cartelle, Data e meteo, Lettore musicale, Orologio, Prossimi eventi, Temi",
                    java.util.Arrays.toString(expected), java.util.Arrays.toString(shown));
        });
    }

    @Test
    public void customizeLinksTheButtonPage() throws Exception {
        settings(ganimede.seed().putBoolean("fab", false));
        open(withId(R.id.settings_customize), withId(R.id.settings_brick_screen));
        tap(withId(R.id.settings_brick_screen));
        present(toggle("left_handed"));
        onView(withId(R.id.settings_button_toggle)).check(doesNotExist());
        onView(isRoot()).check((root, missing) -> {
            if (missing != null) throw missing;
            for (View toggle : WidgetPanelKit.<View>descendantsWithId(root, R.id.settings_toggle))
                assertTrue("Customize has a second switch for the button: " + toggle.getTag(), !String.valueOf(toggle.getTag()).startsWith("fab"));
            for (TextView text : WidgetPanelKit.descendants(root, TextView.class))
                assertTrue("Customize still has the old “Pulsante rapido” section", !"Pulsante rapido".contentEquals(text.getText()));
        });
        tap(withId(R.id.settings_button_link));
        present(withId(R.id.settings_button_toggle));
        backHome();

        open(withId(R.id.settings_button), withId(R.id.settings_button_toggle));
        changes("fab", true, () -> tap(withId(R.id.settings_button_toggle)));
        changes("fab_double", "popup", () -> {
            tap(withId(R.id.settings_button_double));
            WidgetPanelKit.tapInSheet(R.id.settings_action_popup);
        });
        back();
    }

    /**
     * The preview reads the apps and their icons off the main thread and shows them a moment after Settings opens: only
     * the preview takes them, the rows of the page stay the views they were (they were all built again, and a tap on a row
     * that landed in that moment opened nothing).
     */
    @Test
    public void settingsHomeRowsOutliveThePreviewIcons() throws Exception {
        assertTrue(ganimede.seed().commit());
        View[] row = {null};
        boolean[] iconsAtFirstLayout = {false};
        Activity settings = ganimede.openSettings(a -> { // the page's first layout: shown, and before anything posted meanwhile has run
            View page = a.getWindow().getDecorView();
            page.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                @Override public void onGlobalLayout() {
                    page.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    row[0] = page.findViewById(R.id.settings_customize);
                    iconsAtFirstLayout[0] = previewHasFavourites(page); // a favourite of the seed: shown once its app is read
                }
            });
        });
        View page = settings.getWindow().getDecorView();
        ViewConditionIdlingResource.await("no Personalizza row on the first layout of Settings", page, v -> row[0] != null);
        assertTrue("the preview already had its apps on the first layout", !iconsAtFirstLayout[0]);
        ViewConditionIdlingResource.await("the preview never showed the favourite Calendar", page, SettingsPagesFlow::previewHasFavourites);
        onView(withId(R.id.settings_customize)).check((now, missing) -> {
            if (missing != null) throw missing;
            assertSame("the settings home was built again when the preview got its icons", row[0], now);
            assertTrue("the settings home row left the window", now.isAttachedToWindow());
        });
    }

    @Test
    public void weather() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_weather), toggle("fahrenheit"));
        changes("fahrenheit", true, () -> tap(toggle("fahrenheit")));
        back();
    }

    @Test
    public void calendar() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_calendar), toggle("event_preview"));
        changes("event_preview", false, () -> tap(toggle("event_preview")));
        back();
    }

    @Test
    public void gestures() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_gestures), toggle("haptics"));
        changes("haptics", false, () -> tap(toggle("haptics")));
        back();
    }

    @Test
    public void wellbeing() throws Exception {
        Notifications.listenerOn(); // access granted: the toggles turn on with no explanation
        settings(ganimede.seed());
        open(withId(R.id.settings_wellbeing), toggle("summary"));
        changes("summary", true, () -> tap(toggle("summary")));
        changes("notif_preview", true, () -> tap(toggle("notif_preview")));
        back();
    }

    @Test
    public void searchShortcutsSurviveAFontScaleRebuild() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_search), toggle("swipe_search"));
        changes("engine", "Brave Search", () -> tap(choice("Brave Search")));
        tap(withId(R.id.settings_shortcuts));
        present(withId(R.id.settings_shortcut_add));
        String scale = Shell.run("settings get system font_scale").trim();
        Activity page;
        try {
            // a configuration change makes Android build the settings again: they reopen where they were
            rebuilt("settings put system font_scale 1.15");
            present(withId(R.id.settings_shortcut_add));
            rebuilt(restore(scale));
            present(withId(R.id.settings_shortcut_add));
            // the add form, and what is typed in it, outlive a rebuild of the screen (issue 063)
            tap(withId(R.id.settings_shortcut_add));
            WidgetPanelKit.inFocusedDialog(R.id.shortcut_name).perform(typeText("Rotta"));
            rebuilt("settings put system font_scale 1.15");
            page = rebuilt(restore(scale));
            formShown();
            onView(withId(R.id.shortcut_name)).check(text("Rotta"));
        } finally {
            Shell.run(restore(scale));
        }
        // The keyboard comes back on its own after a rebuild, at a moment nothing in the form tells: a Back sent before it was up
        // closed the form, one sent as it came up only hid it and left the form open. So the keyboard is closed first, by
        // Espresso, which waits for it to be gone; the Back after that can only be the form's.
        View form = WidgetPanelKit.captureInDialog(R.id.shortcut_name);
        onView(withId(R.id.shortcut_name)).inRoot(isDialog()).perform(closeSoftKeyboard());
        ViewConditionIdlingResource.await("the keyboard stayed up over the form", form, v -> !imeShown(v));
        pressBack();
        ViewConditionIdlingResource.await("the shortcut form did not close", form, v -> !v.isAttachedToWindow());
        View settings = page.getWindow().getDecorView();
        ViewConditionIdlingResource.await("Settings never got the focus back", settings, View::hasWindowFocus);
        // the keyboard goes with the form's field: once it is gone, Back is the page's (a Back sent while it was still
        // leaving went to the page, and the next one left the search page too)
        ViewConditionIdlingResource.await("the keyboard stayed up after the form closed", settings, v -> !imeShown(v));
        pressBack();
        present(toggle("swipe_search"));
        back();
    }

    @Test
    public void hiddenApps() throws Exception {
        settings(ganimede.seed().putStringSet("hidden", Set.of(CHROME)));
        open(withId(R.id.settings_hidden_apps), withId(R.id.settings_unhide));
        onView(withId(R.id.settings_hidden_app)).check((row, missing) -> {
            if (missing != null) throw missing;
            CharSequence name = WidgetPanelKit.descendants(row, TextView.class).get(0).getText(); // the row's title, before its Unhide pill
            assertTrue("Chrome is not listed: " + name, name.toString().startsWith("Chrome"));
        });
        tap(withId(R.id.settings_unhide));
        present(withId(R.id.settings_hidden_none));
        back();
    }

    @Test
    public void privacyRows() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_privacy), withId(R.id.settings_permission_home));
        for (int row : new int[]{R.id.settings_permission_notifications, R.id.settings_permission_calendar,
                R.id.settings_permission_contacts, R.id.settings_app_info}) present(withId(row));
        back();
    }

    @Test
    public void language() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_language), withId(R.id.settings_language_note));
        languageNote("en", "The whole launcher switches language right away.");
        languageNote("it", "Tutto il launcher cambia lingua all'istante.");
        back();
    }

    @Test
    public void backupRestoreConfirmationSurvivesARotation() throws Exception {
        ganimede.download("ganimede-rot.json", "application/json", out -> out.write("{}".getBytes(StandardCharsets.UTF_8)));
        settings(ganimede.seed());
        open(withId(R.id.settings_backup), withId(R.id.settings_backup_create));
        ganimede.awaitResumed(ganimede.settingsClass(), () -> {
            tap(withId(R.id.settings_backup_restore));
            Picker.pick("ganimede-rot.json");
        });
        restoreAsked();
        String auto = Shell.run("settings get system accelerometer_rotation").trim(), user = Shell.run("settings get system user_rotation").trim();
        Shell.run("settings put system accelerometer_rotation 0");
        try {
            Activity turned = ganimede.awaitResumed(ganimede.settingsClass(), () -> Shell.run("settings put system user_rotation 1"));
            int rotation = turned.getDisplay().getRotation();
            assertTrue("the screen did not turn (rotation " + rotation + ")", rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270);
            restoreAsked();
            // turned back before the next check or test: Settings is built again for it
            ganimede.awaitResumed(ganimede.settingsClass(), () -> Shell.run(put("user_rotation", user, "0")));
        } finally {
            Shell.run(put("user_rotation", user, "0"));
            Shell.run(put("accelerometer_rotation", auto, "1"));
        }
        // turned back, Settings and its dialog are built again: Espresso picks the dialog's root only once it has the focus
        restoreAsked();
        View title = WidgetPanelKit.captureInDialog(android.R.id.message);
        onView(withId(android.R.id.button2)).inRoot(isDialog()).perform(click());
        ViewConditionIdlingResource.await("the restore confirmation closed", title, v -> !v.isAttachedToWindow());
        onView(withId(android.R.id.message)).check(doesNotExist());
        back();
    }

    @Test
    public void aboutRedoesTheGuidedSetup() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_about), withId(R.id.settings_wizard_restart));
        tap(withId(R.id.settings_wizard_restart));
        onView(withId(R.id.wizard_title)).check((title, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the wizard opens on its first step: " + ((TextView) title).getText(), ((TextView) title).getText().toString().startsWith("Benvenuto"));
        });
        onView(withId(R.id.settings_hint)).check(doesNotExist());
    }

    @Test
    public void settingsHomeHasNoNotificationAccessRow() throws Exception {
        Notifications.listenerOff();
        settings(ganimede.seed());
        onView(withId(R.id.settings_permission_notifications)).check(doesNotExist());
    }

    @Test
    public void mediaPlayerButtonsAreDescribed() throws Exception { // issue 064: TalkBack announces them
        ganimede.seed().commit();
        Notifications.listenerOn();
        try {
            Shell.run("am broadcast -n " + Notifications.FIXTURE + "/.Media");
            ganimede.launchHome();
            ViewConditionIdlingResource.await("no media button described “Pausa”", WidgetPanelKit.awaitHomeFocus(),
                    home -> described(home, R.id.media_play_pause, "Pausa"));
            onView(withId(R.id.media_previous)).check(described("Precedente is not described", "Precedente"));
            onView(withId(R.id.media_next)).check(described("Avanti is not described", "Avanti"));
        } finally {
            Notifications.listenerOff();
            Shell.run("am force-stop " + Notifications.FIXTURE);
        }
    }

    /** The settings switch of that pref key. */
    private static Matcher<View> toggle(String key) {
        return allOf(withId(R.id.settings_toggle), withTagValue(is((Object) key)));
    }

    /** The row of a choice among radio rows, by the value it stores. */
    private static Matcher<View> choice(String value) {
        return allOf(withId(R.id.settings_choice), withTagValue(is((Object) value)));
    }

    private static ViewAssertion text(String expected) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            assertEquals(expected, ((TextView) view).getText().toString());
        };
    }

    private static ViewAssertion described(String failure, String description) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            assertEquals(failure, description, String.valueOf(view.getContentDescription()));
        };
    }

    /** Main thread: that view of the home carries this description. */
    private static boolean described(View home, int id, String description) {
        return WidgetPanelKit.descendantsWithId(home, id).stream().anyMatch(v -> description.contentEquals(String.valueOf(v.getContentDescription())));
    }

    /** Main thread: the preview's list of favourites holds rows. */
    private static boolean previewHasFavourites(View page) {
        View rows = page.findViewById(R.id.settings_preview_favourite_rows);
        return rows instanceof ViewGroup group && group.getChildCount() > 0;
    }

    /** Main thread: the keyboard is over the window (no insets yet: none). */
    private static boolean imeShown(View window) {
        WindowInsets in = window.getRootWindowInsets();
        return in != null && in.isVisible(WindowInsets.Type.ime());
    }

    /** The shortcut form built again by Android, once its own window has the focus. */
    private static void formShown() {
        ViewConditionIdlingResource.await("the shortcut form never got the focus", WidgetPanelKit.captureInDialog(R.id.shortcut_name),
                View::hasWindowFocus);
    }

    /** The restore question, shown in a focused window. */
    private static void restoreAsked() {
        onView(withId(android.R.id.message)).inRoot(isDialog()).check(text(T.t(InstrumentationRegistry.getInstrumentation().getTargetContext(), "This replaces your current setup and can't be undone.")));
    }

    /** The language page after choosing that language: built again, its note said in it. */
    private void languageNote(String lang, String note) throws InterruptedException {
        View old = WidgetPanelKit.capture(R.id.settings_language_note);
        changes("lang", lang, () -> tap(choice(lang)));
        ViewConditionIdlingResource.await("the page is built again", old, v -> !v.isAttachedToWindow());
        onView(withId(R.id.settings_language_note)).check(text(note));
    }

    /** Settings opened fresh on the settings home, once these prefs are written. */
    private void settings(android.content.SharedPreferences.Editor prefs) throws InterruptedException {
        assertTrue(prefs.commit());
        ganimede.openSettings();
        onView(withId(R.id.settings_hint)).check(matches(isDisplayed()));
    }

    private static void tap(Matcher<View> view) {
        IconsCardFlow.tap(view);
    }

    /** Opens the page from its row on the settings home and checks something only the page has. */
    private static void open(Matcher<View> row, Matcher<View> content) {
        tap(row);
        present(content);
    }

    /** The view is on the page showing now or a dialog over it, scrolled into view or not. */
    private static void present(Matcher<View> view) {
        onView(view).check((found, missing) -> {
            if (missing != null) throw missing;
        });
    }

    /** Back, one level up: the settings home, at the scroll it was left at, its hint scrolled to. */
    private static void back() {
        pressBack();
        onView(withId(R.id.settings_hint)).perform(Pictures.centred()).check(matches(isDisplayed()));
    }

    /** Back from a page opened from another page: twice, the settings home again. */
    private static void backHome() {
        pressBack();
        back();
    }

    /** The action stores want under key, which did not hold it before (a read that beat the write would pass on the old value). */
    private void changes(String key, Object want, Runnable action) throws InterruptedException {
        assertNotEquals(key + " is already " + want + " before the action", want, ganimede.prefs().getAll().get(key));
        action.run();
        ganimede.awaitPref(key, want);
        assertEquals(want, ganimede.prefs().getAll().get(key));
    }

    /** Runs the shell command that changes the configuration and waits for the Settings Android builds again for it. */
    private Activity rebuilt(String command) throws InterruptedException {
        return ganimede.awaitResumed(ganimede.settingsClass(), () -> Shell.run(command));
    }

    private static String restore(String scale) {
        return scale.equals("null") ? "settings put system font_scale 1.0" : "settings put system font_scale " + scale;
    }

    private static String put(String key, String was, String otherwise) {
        return "settings put system " + key + " " + (was.equals("null") ? otherwise : was);
    }
}
