package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.typeText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withHint;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.Surface;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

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
@SdkSuppress(minSdkVersion = 30) // WindowInspector, MediaStore.Downloads
public final class SettingsPagesFlow {
    private static final String HINT = "Tocca una parte dell'anteprima per regolarla";
    private static final String CHROME = "com.android.chrome/com.google.android.apps.chrome.Main";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void customizeThemesFontsAndFolderPill() throws Exception {
        settings(ganimede.seed());
        open("Personalizza", "Tutto lo schermo");
        Tap.text("Temi");
        present("TEMI");
        changes("clock_style", "vertical", () -> Tap.text("Bosco nebbioso"));
        changes("font", "monospace", () -> Tap.text("Monospaziato"));
        back();

        Tap.text("Personalizza");
        Tap.text("Cartelle");
        for (String control : new String[]{"Colore dello sfondo", "Opacità dello sfondo (%)", "Colonne"}) present(control);
        back();
        Tap.text("Personalizza");
        Tap.text("Temi");
        present("TEMI");
        onView(withText("Colonne")).check(doesNotExist());
        onView(withText("Colore dello sfondo")).check(doesNotExist());
        back();
    }

    @Test
    public void customizeLinksTheButtonPage() throws Exception {
        settings(ganimede.seed().putBoolean("fab", false));
        open("Personalizza", "Tutto lo schermo");
        Tap.text("Tutto lo schermo");
        present("Uso con la mano sinistra (specchiato)");
        onView(withText("Mostra il pulsante Ganimede")).check(doesNotExist());
        onView(withText("Pulsante rapido")).check(doesNotExist());
        Tap.text("Pulsante Ganimede");
        present("Mostra il pulsante Ganimede");
        backHome();

        open("Pulsante Ganimede", "Mostra il pulsante Ganimede");
        changes("fab", true, () -> Tap.text("Mostra il pulsante Ganimede"));
        changes("fab_double", "popup", () -> {
            Tap.text("Doppio tocco");
            onView(withText("Apri il pop-up del pulsante")).perform(click());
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
        ganimede.openSettings(a -> { // the page's first layout: shown, and before anything posted meanwhile has run
            View page = a.getWindow().getDecorView();
            page.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                @Override public void onGlobalLayout() {
                    page.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    Windows.texts(page, "Personalizza").forEach(v -> row[0] = v); // here a throw would kill the app: checked below
                    iconsAtFirstLayout[0] = !Windows.texts(page, "Calendar").isEmpty(); // a favourite of the seed: shown once its app is read
                }
            });
        });
        Windows.until(() -> "no Personalizza row on the first layout of Settings", () -> row[0] != null);
        assertTrue("the preview already had its apps on the first layout", !iconsAtFirstLayout[0]);
        Windows.until(() -> "the preview never showed the favourite Calendar", () -> !Windows.texts(Windows.activityWindow(), "Calendar").isEmpty());
        assertTrue("the settings home was built again when the preview got its icons", Windows.onMain(() -> row[0].isAttachedToWindow()));
    }

    @Test
    public void weather() throws Exception {
        settings(ganimede.seed());
        open("Meteo", "Mostra °F invece di °C");
        changes("fahrenheit", true, () -> Tap.text("Mostra °F invece di °C"));
        back();
    }

    @Test
    public void calendar() throws Exception {
        settings(ganimede.seed());
        open("Calendario e produttività", "Mostra il prossimo evento nella schermata Home");
        changes("event_preview", false, () -> Tap.text("Mostra il prossimo evento nella schermata Home"));
        back();
    }

    @Test
    public void gestures() throws Exception {
        settings(ganimede.seed());
        open("Gesti", "Vibrazione al tocco");
        changes("haptics", false, () -> Tap.text("Vibrazione al tocco"));
        back();
    }

    @Test
    public void wellbeing() throws Exception {
        Notifications.listenerOn(); // access granted: the toggles turn on with no explanation
        settings(ganimede.seed());
        open("Notifiche e benessere", "Riepilogo notifiche");
        changes("summary", true, () -> Tap.text("Riepilogo notifiche"));
        changes("notif_preview", true, () -> Tap.text("Anteprima delle notifiche sotto i preferiti"));
        back();
    }

    @Test
    public void searchShortcutsSurviveAFontScaleRebuild() throws Exception {
        settings(ganimede.seed());
        open("Ricerca e scorciatoie", "Scorri in su nella schermata Home per cercare");
        changes("engine", "Brave Search", () -> Tap.text("Brave Search"));
        Tap.text("Le mie scorciatoie");
        present("Aggiungi una scorciatoia");
        String scale = Shell.run("settings get system font_scale").trim();
        try {
            // a configuration change makes Android build the settings again: they reopen where they were
            rebuilt("settings put system font_scale 1.15");
            present("Aggiungi una scorciatoia");
            rebuilt(restore(scale));
            present("Aggiungi una scorciatoia");
            // the add form, and what is typed in it, outlive a rebuild of the screen (issue 063)
            Tap.text("Aggiungi una scorciatoia");
            onView(withHint("Nome, per esempio Casa")).perform(typeText("Rotta"));
            rebuilt("settings put system font_scale 1.15");
            rebuilt(restore(scale));
            present("Rotta");
        } finally {
            Shell.run(restore(scale));
        }
        // the form rebuilt by Android is a window Espresso doesn't pick as its root: Back by key, once the form has the focus
        Finger finger = new Finger();
        View[] form = {null};
        Windows.until(() -> "the shortcut form never got the focus", () -> {
            form[0] = Windows.popupWith("Rotta");
            return form[0] != null && form[0].hasWindowFocus();
        });
        // Back hides the keyboard if it is up, else closes the form: each Back is followed by the state it led to (insets can
        // still say the keyboard is up when it no longer takes the Back: a second Back then left the page too)
        finger.back();
        Windows.until(() -> "Back neither hid the keyboard nor closed the form", () -> !form[0].isAttachedToWindow() || !imeShown(form[0]));
        if (Windows.onMain(() -> form[0].isAttachedToWindow())) {
            Windows.until(() -> "the form never got the focus back", form[0]::hasWindowFocus);
            finger.back();
        }
        Windows.until(() -> "the shortcut form did not close", () -> !form[0].isAttachedToWindow());
        Windows.until(() -> "Settings never got the focus back", Windows::activityFocused);
        // the keyboard goes with the form's field: once it is gone, Back is the page's (a Back sent while it was still
        // leaving went to the page, and the next one left the search page too)
        Windows.until(() -> "the keyboard stayed up after the form closed", () -> !imeShown(Windows.activityWindow()));
        finger.back();
        present("Scorri in su nella schermata Home per cercare");
        back();
    }

    @Test
    public void hiddenApps() throws Exception {
        settings(ganimede.seed().putStringSet("hidden", Set.of(CHROME)));
        open("App nascoste", "Mostra di nuovo");
        present("Chrome");
        onView(withText("Mostra di nuovo")).perform(click());
        present("Nessuna app nascosta");
        back();
    }

    @Test
    public void privacyRows() throws Exception {
        settings(ganimede.seed());
        open("Privacy e permessi", "App Home predefinita");
        for (String row : new String[]{"Accesso alle notifiche", "Calendario", "Contatti", "Info app"}) present(row);
        back();
    }

    @Test
    public void language() throws Exception {
        settings(ganimede.seed());
        open("Lingua", "Tutto il launcher cambia lingua all'istante.");
        changes("lang", "en", () -> Tap.text("English"));
        present("The whole launcher switches language right away.");
        changes("lang", "it", () -> Tap.text("Italiano"));
        present("Tutto il launcher cambia lingua all'istante.");
        back();
    }

    @Test
    public void backupRestoreConfirmationSurvivesARotation() throws Exception {
        ganimede.download("ganimede-rot.json", "application/json", out -> out.write("{}".getBytes(StandardCharsets.UTF_8)));
        settings(ganimede.seed());
        open("Backup e ripristino", "Crea un backup");
        ganimede.awaitResumed(ganimede.settingsClass(), () -> {
            Tap.text("Ripristina un backup");
            Picker.pick("ganimede-rot.json");
        });
        Windows.until(() -> "no restore confirmation to rotate", () -> Windows.text("Ripristinare il backup?") != null);
        String auto = Shell.run("settings get system accelerometer_rotation").trim(), user = Shell.run("settings get system user_rotation").trim();
        Shell.run("settings put system accelerometer_rotation 0");
        try {
            Activity turned = ganimede.awaitResumed(ganimede.settingsClass(), () -> Shell.run("settings put system user_rotation 1"));
            int rotation = Windows.onMain(() -> turned.getDisplay().getRotation());
            assertTrue("the screen did not turn (rotation " + rotation + ")", rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270);
            Windows.until(() -> "the restore confirmation vanished on rotation", () -> Windows.text("Ripristinare il backup?") != null);
            // turned back before the next check or test: Settings is built again for it
            ganimede.awaitResumed(ganimede.settingsClass(), () -> Shell.run(put("user_rotation", user, "0")));
        } finally {
            Shell.run(put("user_rotation", user, "0"));
            Shell.run(put("accelerometer_rotation", auto, "1"));
        }
        // turned back, Settings and its dialog are built again: Espresso picks the dialog's root only once it has the focus
        Windows.until(() -> "the confirmation is not back after the turn back", () -> {
            View t = Windows.text("Ripristinare il backup?");
            return t != null && t.hasWindowFocus();
        });
        onView(withText("Annulla")).inRoot(isDialog()).perform(click());
        onView(withText("Ripristinare il backup?")).check(doesNotExist());
        back();
    }

    @Test
    public void aboutRedoesTheGuidedSetup() throws Exception {
        settings(ganimede.seed());
        open("Informazioni", "Rifai la configurazione guidata");
        Tap.text("Rifai la configurazione guidata");
        present("Benvenuto");
        onView(withText(HINT)).check(doesNotExist());
    }

    @Test
    public void settingsHomeHasNoNotificationAccessRow() throws Exception {
        Notifications.listenerOff();
        settings(ganimede.seed());
        onView(withText("Accesso alle notifiche")).check(doesNotExist());
    }

    @Test
    public void mediaPlayerButtonsAreDescribed() throws Exception { // issue 064: TalkBack announces them
        ganimede.seed().commit();
        Notifications.listenerOn();
        try {
            Shell.run("am broadcast -n " + Notifications.FIXTURE + "/.Media");
            ganimede.launchHome();
            Windows.until(() -> "no media button described “Pausa”", () -> described("Pausa"));
            assertTrue("Precedente is not described", Windows.onMain(() -> described("Precedente")));
            assertTrue("Avanti is not described", Windows.onMain(() -> described("Avanti")));
        } finally {
            Notifications.listenerOff();
            Shell.run("am force-stop " + Notifications.FIXTURE);
        }
    }

    /** Main thread: the first texts of the windows on screen, for a failure. */
    private static String shownTexts() {
        StringBuilder out = new StringBuilder();
        for (View root : Windows.roots())
            for (View v : Windows.all(root, x -> x instanceof android.widget.TextView && ((android.widget.TextView) x).length() > 0))
                if (out.length() < 400) out.append('“').append(((android.widget.TextView) v).getText()).append("” ");
        return out.toString();
    }

    /** Main thread: the keyboard is over the window (no insets yet: none). */
    private static boolean imeShown(View window) {
        WindowInsets in = window.getRootWindowInsets();
        return in != null && in.isVisible(WindowInsets.Type.ime());
    }

    /** Main thread: a shown view of the home carries this description. */
    private static boolean described(String description) {
        android.view.View home = Windows.activityWindow();
        return home != null && !Windows.all(home, v -> description.contentEquals(String.valueOf(v.getContentDescription()))).isEmpty();
    }

    /** Settings opened fresh on the settings home, once these prefs are written. */
    private void settings(android.content.SharedPreferences.Editor prefs) throws InterruptedException {
        assertTrue(prefs.commit());
        ganimede.openSettings();
        onView(withText(HINT)).check(matches(isDisplayed()));
    }

    /** Opens the page from its row on the settings home and checks something only the page has. */
    private static void open(String row, String content) throws InterruptedException {
        Tap.text(row);
        present(content);
    }

    /** A shown text starts so (the shell suite's `has`) on the page showing now or a dialog over it, scrolled into view or not. */
    private static void present(String text) throws InterruptedException {
        Windows.until(() -> "“" + text + "” is not on the page, which shows " + shownTexts(), () -> Windows.popupWhere(v -> v instanceof android.widget.TextView
                && ((android.widget.TextView) v).getText().toString().startsWith(text)) != null
                || Windows.hasPrefix(Windows.activityWindow(), text));
    }

    /** Back, one level up: the settings home, its title. */
    private static void back() throws InterruptedException {
        pressBack();
        Windows.until(() -> "Back did not return to the settings home", () -> !Windows.texts(Windows.activityWindow(), "Impostazioni").isEmpty());
    }

    /** Back from a page opened from another page: twice, the settings home again. */
    private static void backHome() throws InterruptedException {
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
    private void rebuilt(String command) throws InterruptedException {
        ganimede.awaitResumed(ganimede.settingsClass(), () -> Shell.run(command));
    }

    private static String restore(String scale) {
        return scale.equals("null") ? "settings put system font_scale 1.0" : "settings put system font_scale " + scale;
    }

    private static String put(String key, String was, String otherwise) {
        return "settings put system " + key + " " + (was.equals("null") ? otherwise : was);
    }
}
