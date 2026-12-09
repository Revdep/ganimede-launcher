package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onIdle;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.typeText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isNotChecked;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withTagValue;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.Build;
import android.text.Layout;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.widget.TextView;

import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import androidx.test.espresso.ViewAssertion;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.Backup;
import org.hamcrest.Matcher;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * F28, the settings pages: each opens from its row on the settings home and one control on it changes its pref (was
 * e2e/sections/14-pages.sh, one ~370 s step that broke in cascade; here a test per page, each from its own state). The
 * section's Ganimede-button step is FabFlow. Each check of the shell section, and the assertion that replaced it:
 * <pre>
 * Customize: themes and fonts; the folder look is its own pill, Temi no longer carries it   customizeThemesFontsAndFolderPill
 *   “Personalizza” opens its page (“Tutto lo schermo”)                open("Personalizza", "Tutto lo schermo")
 *   Customize opens its Themes pill                                   Temi tab, its button tapped, “TEMI” present (issue 238)
 *   look: theme preset: clock_style = vertical (not before)           changes(clock_style, vertical): Bosco nebbioso
 *   look: font choice: font = monospace (not before)                  changes(font, monospace): Monospaziato
 *   back on the settings home (×3)                                    back(): the Customize row of the settings home displayed
 *   Customize has a Cartelle pill with the folder controls            Cartelle tab, its button; Colore dello sfondo, Opacità…, Colonne present
 *   Temi no longer shows the folder controls                          Temi tab, its button: Colonne, Colore dello sfondo doesNotExist (whole page)
 * Customize has no Ganimede button link or switch (issue 172); the button page toggles and its double tap   customizeHasNoButtonLink, buttonPageFromSettings
 *   “Personalizza” opens its page (“Tutto lo schermo”)             open("Personalizza", "Tutto lo schermo")
 *   sees “Uso con la mano sinistra (specchiato)”                      Tutto lo schermo tapped, the row present
 *   Customize has no second switch for the button                     Mostra il pulsante Ganimede, Pulsante rapido doesNotExist (whole page)
 *   Customize has no “Pulsante Ganimede” link                         only known screen controls, no extra clickable row
 *   “Pulsante Ganimede” opens its page from the settings home         open("Pulsante Ganimede", "Mostra il pulsante Ganimede")
 *   button: toggle: fab = true (not before)                           changes(fab, true)
 *   sees “Doppio tocco”; button: double-tap gesture: fab_double = popup   changes(fab_double, popup): Doppio tocco, Apri il pop-up del pulsante
 *   a tap on the button drawn in Customize's preview opens its page   previewButtonOpensItsPage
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
        SettingsPress.openFromTab(R.id.settings_brick_look); // issue 238: Temi is its own tab again, its button opens the page
        present(withId(R.id.settings_themes_title));
        ganimede.changes("clock_style", "vertical", () -> tap(allOf(withId(R.id.settings_preset), withTagValue(is((Object) "Misty forest")))));
        ganimede.changes("font", "monospace", () -> tap(choice("monospace")));
        pressBack(); // the Themes page is under Customize: back to it

        SettingsPress.openFromTab(R.id.settings_brick_folders); // issue 201: the folders' Fader sheet over Customize; 238: from its tab
        FolderFaderKit.ready();
        for (int control : new int[]{R.id.folder_background_automatic, R.id.folder_rail, R.id.folder_fader_columns}) present(withId(control));
        pressBack();
        SettingsPress.awaitReady(withId(R.id.personalize_more)); // Back closes the sheet: Customize again
        SettingsPress.openFromTab(R.id.settings_brick_look);
        present(withId(R.id.settings_themes_title));
        onView(withId(R.id.folder_fader_columns)).check(doesNotExist());
        onView(withId(R.id.folder_background_automatic)).check(doesNotExist());
        backHome();
    }

    /**
     * Issue 171: the strip of pills, read in the order it is drawn; "Tutto lo schermo" first, the rest sorted by the Italian names.
     * Issue 238 (spec 4): Cartelle and Temi are tabs again, at C and at T.
     */
    @Test
    public void customizePillsAreAlphabetical() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_customize), withId(R.id.settings_brick_screen));
        int[] expected = {R.id.settings_brick_screen, R.id.settings_brick_alpha, R.id.settings_brick_apps, R.id.settings_brick_folders,
                R.id.settings_brick_line, R.id.settings_brick_media, R.id.settings_brick_clock, R.id.settings_brick_event, R.id.settings_brick_look};
        onView(withId(R.id.settings_brick_screen)).check((first, missing) -> {
            if (missing != null) throw missing;
            ViewGroup strip = (ViewGroup) first.getParent();
            int[] shown = new int[strip.getChildCount()];
            for (int i = 0; i < shown.length; i++) {
                shown[i] = strip.getChildAt(i).getId();
                assertEquals("only the picked tab is underlined (selected)", shown[i] == R.id.settings_brick_screen, strip.getChildAt(i).isSelected());
            }
            assertEquals("Tutto lo schermo, Alfabeto, App, Cartelle, Data e meteo, Lettore musicale, Orologio, Prossimi eventi, Temi",
                    java.util.Arrays.toString(expected), java.util.Arrays.toString(shown));
        });
    }

    @Test
    public void customizeHasNoButtonLink() throws Exception {
        settings(ganimede.seed().putBoolean("fab", false));
        open(withId(R.id.settings_customize), withId(R.id.settings_brick_screen));
        tap(withId(R.id.settings_brick_screen));
        SettingsPress.openMore();
        present(SettingsPress.toggle("left_handed"));
        onView(withId(R.id.settings_button_toggle)).check(doesNotExist());
        // The real screen controls' card: a link is a clickable row, sliders/toggles have existing ids.
        onView(SettingsPress.toggle("left_handed")).check((view, missing) -> {
            if (missing != null) throw missing;
            ViewGroup card = (ViewGroup) view.getParent();
            ViewGroup page = (ViewGroup) card.getParent();
            boolean blur = Build.VERSION.SDK_INT >= 31; // issue 200: the blur controls are Android 12's
            assertEquals(blur
                    ? "the sheet's body from Android 12: the two switches, two headings, two tile rows, the wallpaper's blur slider and the blur switch (off: no strength slider, issue 200); Themes and Folders are tabs (issue 238)"
                    : "the sheet's body below Android 12: the two switches (the bottom edge slider is gone, spec 184 point 11), two headings, two tile rows; Themes and Folders are tabs (issue 238)",
                    blur ? 8 : 6, card.getChildCount());
            if (blur) assertEquals("the wallpaper's blur slider is a row of the sheet's body", card, ((View) page.findViewById(R.id.blur_home_control)).getParent());
            java.util.Set<String> keys = new java.util.HashSet<>();
            for (View row : WidgetPanelKit.<View>descendantsWithId(page, R.id.settings_toggle))
                keys.add(String.valueOf(row.getTag()));
            assertEquals(blur ? "only the whole-screen switches and, from Android 12, the blur switch" : "only the whole-screen switches",
                    blur ? Set.of("left_handed", "rotate", "blur_on") : Set.of("left_handed", "rotate"), keys);
            for (View child : WidgetPanelKit.descendants(page, View.class)) {
                if (!child.isClickable()) continue;
                assertTrue("Customize has an unexpected clickable row: " + child,
                        child.getId() == R.id.settings_toggle || child.getId() == R.id.settings_slider_less
                        || child.getId() == R.id.settings_slider_more || child.getId() == R.id.settings_slider_value
                        || child.getId() == R.id.settings_tile || child.getId() == R.id.settings_slider);
            }
        });
    }

    @Test
    public void buttonPageFromSettings() throws Exception {
        settings(ganimede.seed().putBoolean("fab", false));
        open(withId(R.id.settings_button), withId(R.id.settings_button_toggle));
        ganimede.changes("fab", true, () -> tap(withId(R.id.settings_button_toggle)));
        ButtonEditorKit.more();
        ganimede.changes("fab_double", "popup", () -> {
            tap(withId(R.id.settings_button_double));
            WidgetPanelKit.tapInSheet(R.id.settings_action_popup);
        });
        pressBack();
        SettingsPress.awaitReady(withId(R.id.button_more));
        back();
    }

    /** Issue 172: the button stays drawn in the preview (where the Home has it); a tap on its mark opens its page. Id: preview_button_mark. */
    @Test
    public void previewButtonOpensItsPage() throws Exception {
        settings(ganimede.seed().putBoolean("fab", true));
        tap(withId(R.id.settings_customize));
        onView(withId(R.id.preview_button_mark)).perform(click()); // the miniature is scaled: the mark takes the tap, as preview_event_mark
        present(withId(R.id.settings_button_toggle));
        onView(withId(R.id.settings_button_toggle)).check(matches(isDisplayed()));
    }

    @Test public void previewButtonHasACentred48dpTouchTarget() throws Exception {
        settings(ganimede.seed().putBoolean("fab", true));
        tap(withId(R.id.settings_customize));
        View button = WidgetPanelKit.capture(R.id.settings_preview_button);
        View mark = WidgetPanelKit.capture(R.id.preview_button_mark);
        SettingsPress.awaitReady(withId(R.id.preview_button_mark));
        android.graphics.Rect target = PreviewFrame.bounds(mark), drawing = PreviewFrame.bounds(button);
        float dp = FavouriteBounds.density(mark);
        assertTrue("button target is at least 48 dp wide", target.width() + 1 >= 48 * dp);
        assertTrue("button target is at least 48 dp tall", target.height() + 1 >= 48 * dp);
        assertEquals("target centred horizontally", drawing.exactCenterX(), target.exactCenterX(), 1f);
        assertEquals("target centred vertically", drawing.exactCenterY(), target.exactCenterY(), 1f);
        onView(withId(R.id.preview_button_mark)).perform(click());
        present(withId(R.id.settings_button_toggle));
    }

    @Test public void previewButtonCannotStackItsOwnPage() throws Exception {
        settings(ganimede.seed().putBoolean("fab", true));
        tap(withId(R.id.settings_button));
        for (int i = 0; i < 2; i++) {
            SettingsPress.awaitReady(withId(R.id.preview_button_mark));
            onView(withId(R.id.preview_button_mark)).perform(click());
        }
        pressBack();
        onView(withId(R.id.settings_customize)).check(matches(isDisplayed()));
        onView(withId(R.id.settings_button_toggle)).check(doesNotExist());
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
        open(withId(R.id.settings_weather), SettingsPress.toggle("fahrenheit"));
        ganimede.changes("fahrenheit", true, () -> tap(SettingsPress.toggle("fahrenheit")));
        back();
    }

    /** Issue 244: without Breezy Weather, one row "Scarica Breezy Weather" and no line under it (issue 251: it opens the choice of the build). */
    @Test
    public void weatherWithoutBreezyOffersOneGetRow() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_weather), withId(R.id.settings_get_breezy));
        onView(withId(R.id.settings_get_breezy)).check((row, missing) -> {
            if (missing != null) throw missing;
            assertEquals("its title alone, nothing said under it", "Scarica Breezy Weather", String.valueOf(row.getContentDescription()));
            assertTrue("no line under it", row.findViewById(R.id.settings_summary) == null);
        });
    }

    /**
     * Issue 251, spec 1: the tiles of "Toccando il meteo si apre" (their strip: settings_wx_tap) say what they open, «Pop-up
     * Ganimede» (was «Previsioni») and «Apri Breezy Weather» (was «Breezy Weather»), in this order.
     */
    @Test
    public void weatherTapTilesSayWhatTheyOpen() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_weather), withId(R.id.settings_wx_tap));
        onView(withId(R.id.settings_wx_tap)).check((strip, missing) -> {
            if (missing != null) throw missing;
            List<String> shown = new ArrayList<>();
            for (View tile : tiles(strip)) shown.add(name(tile).getText().toString().replaceFirst("^✓ ", ""));
            assertEquals("the tiles' names, in order (the chosen one's ✓ aside)", List.of("Pop-up Ganimede", "Apri Breezy Weather"), shown);
        });
    }

    /** Issue 251, spec 1: the renamed tiles store wx_tap as before, "breezy" and "forecast": no migration. */
    @Test
    public void weatherTapTilesStoreWxTapAsBefore() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_weather), withId(R.id.settings_wx_tap));
        ganimede.changes("wx_tap", "breezy", () -> tap(IconsCardFlow.tileAt(R.id.settings_wx_tap, 1)));
        ganimede.changes("wx_tap", "forecast", () -> tap(IconsCardFlow.tileAt(R.id.settings_wx_tap, 0)));
        back();
    }

    /** Issue 251, D2/D3: the tap tiles' names are whole, in Italian at the default font size (see tapTilesWhole). */
    @Test
    public void weatherTapTilesNamesAreWholeInItalian() throws Exception {
        tapTilesWhole("it", 1f, "Pop-up Ganimede", "Apri Breezy Weather");
    }

    /** D3: at Android's 200 % font «Apri Breezy Weather» was cut to «Apri Breezy…». */
    @Test
    public void weatherTapTilesNamesAreWholeInItalianAtTheLargestFont() throws Exception {
        tapTilesWhole("it", 2f, "Pop-up Ganimede", "Apri Breezy Weather");
    }

    /** D2: «✓ Ventana emergente de Ganimede», the chosen tile, was cut (two lines and an ellipsis in a 120 dp tile). */
    @Test
    public void weatherTapTilesNamesAreWholeInSpanish() throws Exception {
        tapTilesWhole("es", 1f, "Ventana emergente de Ganimede", "Abrir Breezy Weather");
    }

    @Test
    public void weatherTapTilesNamesAreWholeInSpanishAtTheLargestFont() throws Exception {
        tapTilesWhole("es", 2f, "Ventana emergente de Ganimede", "Abrir Breezy Weather");
    }

    /**
     * Issue 251, D2/D3: in that app language and at that Android font size, the names of the two tiles of "Toccando il meteo
     * si apre" are whole inside their tiles, with the pop-up chosen (the default: «✓ » before it) and then with the other
     * tile chosen («✓ » before Breezy's).
     */
    private void tapTilesWhole(String lang, float scale, String popup, String breezy) throws Exception {
        ganimede.fontScale(scale);
        settings(ganimede.seed().putString("lang", lang));
        open(withId(R.id.settings_weather), withId(R.id.settings_wx_tap));
        tilesWhole(List.of("✓ " + popup, breezy), 0, scale);
        ganimede.changes("wx_tap", "breezy", () -> tap(IconsCardFlow.tileAt(R.id.settings_wx_tap, 1)));
        tilesWhole(List.of(popup, "✓ " + breezy), 1, scale);
    }

    /**
     * The strip's tiles, once the chosen one is marked and laid out, say these names, each whole: no line ellipsized, every
     * character laid out, its lines within the label's width and height, the label within its tile. Read from the views.
     */
    private static void tilesWhole(List<String> names, int chosen, float scale) {
        ViewConditionIdlingResource.await("tile " + chosen + " marked chosen and laid out", WidgetPanelKit.capture(R.id.settings_wx_tap),
                strip -> !strip.isLayoutRequested() && name(tiles(strip).get(chosen)).getText().toString().startsWith("✓ "));
        onView(withId(R.id.settings_wx_tap)).check((strip, missing) -> {
            if (missing != null) throw missing;
            List<View> tiles = tiles(strip);
            assertEquals("two tiles", names.size(), tiles.size());
            for (int i = 0; i < tiles.size(); i++) {
                TextView name = name(tiles.get(i));
                String shown = "tile " + i + " «" + name.getText() + "»";
                assertEquals("tile " + i + "'s name, in the app's language", names.get(i), name.getText().toString());
                assertEquals("the font size reached the tile", scale, name.getResources().getConfiguration().fontScale, 0.001f);
                Layout l = name.getLayout();
                assertNotNull(shown + " is laid out", l);
                for (int line = 0; line < l.getLineCount(); line++) {
                    assertEquals(shown + " is ellipsized on line " + line, 0, l.getEllipsisCount(line));
                    assertTrue(shown + ": line " + line + " is wider than the label", l.getLineWidth(line)
                            <= name.getWidth() - name.getTotalPaddingLeft() - name.getTotalPaddingRight() + 1);
                }
                assertEquals(shown + ": every character laid out", name.length(), l.getLineEnd(l.getLineCount() - 1));
                assertTrue(shown + ": its lines are taller than the label", l.getHeight()
                        <= name.getHeight() - name.getTotalPaddingTop() - name.getTotalPaddingBottom());
                Rect tile = WidgetPanelKit.bounds(tiles.get(i)), label = WidgetPanelKit.bounds(name);
                assertTrue(shown + " is inside its tile: " + label + " in " + tile, tile.contains(label));
            }
        });
    }

    private static List<View> tiles(View strip) {
        return WidgetPanelKit.descendantsWithId(strip, R.id.settings_tile);
    }

    /** A tile's name: its last text. */
    private static TextView name(View tile) {
        List<TextView> texts = WidgetPanelKit.descendants(tile, TextView.class);
        return texts.get(texts.size() - 1);
    }

    /**
     * Issue 251, spec 2: without Breezy Weather, "Scarica Breezy Weather" opens a choice of two rows, «Versione standard»
     * (settings_breezy_standard) above «Versione FOSS» (settings_breezy_foss). D1: under each name its line, «Consigliata da
     * Breezy · IzzyOnDroid» and «Solo fonti libere · F-Droid» (the coordinator's answer to the spec's open point).
     */
    @Test
    public void weatherGetBreezyOffersTheStandardAndTheFossVersion() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_weather), withId(R.id.settings_get_breezy));
        tap(withId(R.id.settings_get_breezy));
        int standard = rowSays(R.id.settings_breezy_standard, "Versione standard", "Consigliata da Breezy · IzzyOnDroid"),
                foss = rowSays(R.id.settings_breezy_foss, "Versione FOSS", "Solo fonti libere · F-Droid");
        assertTrue("the standard version first, above the FOSS one (" + standard + " < " + foss + ")", standard < foss);
    }

    /** Issue 251, spec 2: «Versione standard» opens Breezy's page on IzzyOnDroid (written here by hand, as the spec says it). */
    @Test
    public void weatherGetBreezysStandardVersionOpensItsIzzyOnDroidPage() throws Exception {
        getBreezyOpens(R.id.settings_breezy_standard, "https://apt.izzysoft.de/fdroid/index/apk/org.breezyweather", "the standard version");
    }

    /** Issue 251, spec 2: «Versione FOSS» opens Breezy's page on F-Droid. */
    @Test
    public void weatherGetBreezysFossVersionOpensItsFDroidPage() throws Exception {
        getBreezyOpens(R.id.settings_breezy_foss, "https://f-droid.org/packages/org.breezyweather/", "the FOSS version");
    }

    /**
     * "Scarica Breezy Weather", then that build's row: the page it views, caught before it starts (CalendarHomeFlow.Opened:
     * no browser or store opens, nothing outside the app to read).
     */
    private void getBreezyOpens(int build, String page, String what) throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_weather), withId(R.id.settings_get_breezy));
        View settingsPage = WidgetPanelKit.capture(R.id.settings_get_breezy).getRootView();
        CalendarHomeFlow.Opened opened = new CalendarHomeFlow.Opened();
        android.app.Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        instrumentation.addMonitor(opened);
        try {
            tap(withId(R.id.settings_get_breezy));
            assertTrue("Scarica Breezy Weather opened a page at once, no choice: " + opened.intent, opened.intent == null);
            WidgetPanelKit.tapInSheet(build);
            ViewConditionIdlingResource.await(what + ": its row opened nothing", settingsPage, v -> opened.intent != null);
        } finally {
            instrumentation.removeMonitor(opened);
        }
        assertEquals(what + ": a page to view", android.content.Intent.ACTION_VIEW, opened.intent.getAction());
        assertEquals(what + ": Breezy's page in its repository", android.net.Uri.parse(page), opened.intent.getData());
    }

    /**
     * The row of the choice just opened says exactly its name and the line under it, the line below the name (its glyph is
     * drawn, not written: the texts saying something are these two); the row's top on the screen.
     */
    private static int rowSays(int row, String label, String under) {
        int[] xy = new int[2];
        WidgetPanelKit.inFocusedDialog(row).check((view, missing) -> {
            if (missing != null) throw missing;
            List<TextView> words = new ArrayList<>();
            List<String> texts = new ArrayList<>();
            for (TextView t : WidgetPanelKit.descendants(view, TextView.class))
                if (t.length() > 0) { words.add(t); texts.add(t.getText().toString()); }
            assertEquals("the row says its name, then the line under it", List.of(label, under), texts);
            Rect name = WidgetPanelKit.bounds(words.get(0)), line = WidgetPanelKit.bounds(words.get(1));
            assertTrue("«" + under + "» is below «" + label + "» (" + line.top + " >= " + name.bottom + ")", line.top >= name.bottom);
            view.getLocationOnScreen(xy);
        });
        return xy[1];
    }

    @Test
    public void calendar() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_calendar), SettingsPress.toggle("event_preview"));
        ganimede.changes("event_preview", false, () -> tap(SettingsPress.toggle("event_preview")));
        back();
    }

    @Test
    public void gestures() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_gestures), SettingsPress.toggle("haptics"));
        ganimede.changes("haptics", false, () -> tap(SettingsPress.toggle("haptics")));
        back();
    }

    /**
     * Issue 161, Specifica approvata: "Notifiche" is a row of its own on the settings home (id settings_notifications), apart
     * from "Benessere" (settings_wellbeing). Its page, top to bottom in the spec's order: "Aspetto del badge"
     * (settings_badge_look, with a sample badge counting 6 in it, mock screen 02), then the rows that exist today, moved as
     * they are: the switches summary, summary_skip_chats, summary_silent, the "App da riepilogare" row
     * (settings_summary_apps), the switch notif_preview, from Android 13 the "Invio notifiche" row (settings_post_notifications,
     * shown as in the mock, "Consentito" included) and the voice notes note (settings_voice_notes, from Privacy).
     */
    @Test
    public void notifications() throws Exception {
        Notifications.listenerOn(); // access granted: the toggles turn on with no explanation
        settings(ganimede.seed().putStringSet("breaker_apps", Set.of(CHROME)).putBoolean("badge_by_count", true)); // off by default since issue 230
        open(withId(R.id.settings_notifications), withId(R.id.settings_badge_look));
        List<Matcher<View>> order = new ArrayList<>(List.of(withId(R.id.settings_badge_look), SettingsPress.toggle("summary"),
                SettingsPress.toggle("summary_skip_chats"), SettingsPress.toggle("summary_silent"), withId(R.id.settings_summary_apps),
                SettingsPress.toggle("notif_preview")));
        if (Build.VERSION.SDK_INT >= 33) order.add(withId(R.id.settings_post_notifications));
        order.add(withId(R.id.settings_voice_notes));
        int above = Integer.MIN_VALUE;
        for (Matcher<View> row : order) {
            int top = top(row);
            assertTrue(row + " is not below the row before it (" + top + " <= " + above + ")", top > above);
            above = top;
        }
        onView(allOf(withId(R.id.entry_badge), isDescendantOfA(withId(R.id.settings_badge_look)))).check((badge, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the sample badge on “Aspetto del badge”", "6", ((TextView) badge).getText().toString());
            android.graphics.drawable.Drawable bubble = badge.getBackground();
            assertTrue("the sample's background is a GradientDrawable: " + bubble, bubble instanceof android.graphics.drawable.GradientDrawable);
            assertEquals("the sample follows the look: colour by count on, 6 in the default 4–8 band, yellow", Pictures.argb(0xFFF3D779),
                    Pictures.argb(((android.graphics.drawable.GradientDrawable) bubble).getColor().getDefaultColor()));
        });
        ganimede.changes("summary", true, () -> tap(SettingsPress.toggle("summary")));
        ganimede.changes("notif_preview", true, () -> tap(SettingsPress.toggle("notif_preview")));
        back();
    }

    /**
     * Issue 249, spec 1-2: on Notifiche, "Scorri giù a destra per le impostazioni rapide" (swipe_quick_settings) is a switch
     * of its own, off on a clean install; a tap stores it on. The shade it opens is not checked here: an emulator has one shade.
     */
    @Test
    public void notificationsQuickSettingsSwipeSwitch() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_notifications), withId(R.id.settings_badge_look));
        Matcher<View> row = SettingsPress.toggle("swipe_quick_settings");
        onView(allOf(withId(R.id.settings_toggle_switch), isDescendantOfA(row))).check(matches(isNotChecked()));
        ganimede.changes("swipe_quick_settings", true, () -> tap(row));
        back();
    }

    /**
     * Issue 161: "Benessere" keeps only the break reminders (the "Apps for break reminders" row, settings_breaker_apps, and
     * its minutes); nothing of the notifications is left on it. The user's decision (6/12): from Android 13, with an app
     * chosen for the reminders and Ganimede not allowed to post notifications, Benessere warns again: a permission row
     * (settings_breaker_notify) saying "Serve per mostrare i promemoria pausa"; allowed, it is not there. The test runs both
     * ways by the permission the test install has (CI: not granted, the package cleared before each test).
     */
    @Test
    public void wellbeingKeepsOnlyTheBreakReminders() throws Exception {
        Notifications.listenerOn();
        settings(ganimede.seed().putStringSet("breaker_apps", Set.of(CHROME)));
        open(withId(R.id.settings_wellbeing), withId(R.id.settings_breaker_apps));
        for (String key : new String[]{"summary", "notif_preview", "summary_skip_chats", "summary_silent"})
            onView(SettingsPress.toggle(key)).check(doesNotExist());
        for (int moved : new int[]{R.id.settings_summary_apps, R.id.settings_badge_look, R.id.settings_post_notifications, R.id.settings_voice_notes})
            onView(withId(moved)).check(doesNotExist());
        boolean warned = Build.VERSION.SDK_INT >= 33 && InstrumentationRegistry.getInstrumentation().getTargetContext()
                .checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED;
        if (warned) onView(SettingsPress.control(R.id.settings_breaker_notify, R.id.settings_summary)).check(text("Serve per mostrare i promemoria pausa"));
        else onView(withId(R.id.settings_breaker_notify)).check(doesNotExist());
        back();
    }

    /**
     * Issue 161, mock 01: "Benessere" opens the group of "Il telefono", with "Privacy e permessi", no longer the card of
     * "Gesti" and "Notifiche" (the rows' parent is their card).
     */
    @Test
    public void wellbeingSitsWithPrivacyApartFromNotifications() throws Exception {
        settings(ganimede.seed());
        View wellbeing = WidgetPanelKit.capture(R.id.settings_wellbeing), privacy = WidgetPanelKit.capture(R.id.settings_privacy),
                notifications = WidgetPanelKit.capture(R.id.settings_notifications);
        assertSame("Benessere is in the card of Privacy e permessi", privacy.getParent(), wellbeing.getParent());
        assertNotEquals("Benessere is no longer in the card of Notifiche", notifications.getParent(), wellbeing.getParent());
    }

    /**
     * Issue 161, mock 02: on Notifiche (Android 13 and later) the row is "Permesso notifiche", its line "<state> · promemoria
     * pausa", "Consentito · promemoria pausa" once allowed. Read from the row's TalkBack description (title. summary) and its
     * settings_summary.
     */
    @Test
    @SdkSuppress(minSdkVersion = 33)
    public void notificationsPostRowSaysItsStateAndWhatItIsFor() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_notifications), withId(R.id.settings_post_notifications));
        boolean allowed = InstrumentationRegistry.getInstrumentation().getTargetContext()
                .checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED;
        onView(withId(R.id.settings_post_notifications)).check((row, missing) -> {
            if (missing != null) throw missing;
            String said = String.valueOf(row.getContentDescription());
            assertTrue("the row is “Permesso notifiche”: " + said, said.startsWith("Permesso notifiche. "));
            String summary = ((TextView) row.findViewById(R.id.settings_summary)).getText().toString();
            if (allowed) assertEquals("allowed, as mock 02", "Consentito · promemoria pausa", summary);
            else assertTrue("its line ends with what it is for: " + summary, summary.endsWith(" · promemoria pausa"));
        });
    }

    @Test
    public void searchShortcutsSurviveAFontScaleRebuild() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_search), SettingsPress.toggle("swipe_search"));
        ganimede.changes("engine", "Brave Search", () -> tap(choice("Brave Search")));
        tap(withId(R.id.settings_shortcuts));
        present(withId(R.id.settings_shortcut_add));
        // a configuration change makes Android build the settings again: they reopen where they were
        rebuilt(1.15f);
        present(withId(R.id.settings_shortcut_add));
        rebuilt(1f);
        present(withId(R.id.settings_shortcut_add));
        // the add form, and what is typed in it, outlive a rebuild of the screen (issue 063)
        tap(withId(R.id.settings_shortcut_add));
        WidgetPanelKit.inFocusedDialog(R.id.shortcut_name).perform(typeText("Rotta"));
        rebuilt(1.15f);
        Activity page = rebuilt(1f);
        formShown();
        onView(withId(R.id.shortcut_name)).check(text("Rotta"));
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
        present(SettingsPress.toggle("swipe_search"));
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
        onView(withId(R.id.settings_voice_notes)).check(doesNotExist()); // issue 161: the voice notes note moved to Notifiche
        back();
    }

    /** Issue 207, spec point 3: the green "system app" dot in Permissions is for a privileged install only; the CI one is normal. */
    @Test
    public void privacyHasNoPrivilegedDotOnANormalInstall() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_privacy), withId(R.id.settings_app_info));
        onView(withId(R.id.settings_privileged_dot)).check(doesNotExist());
        back();
    }

    @Test
    public void language() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_language), choice("it"));
        for (String lang : T.LANGS) if (!lang.isEmpty()) chooseLanguage(lang); // each one offered, the seed's own "it" after "en"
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
        String user = Shell.run("settings get system user_rotation").trim();
        Shell.rotationLocked(() -> {
            Activity turned = ganimede.awaitResumed(ganimede.settingsClass(), () -> Shell.run("settings put system user_rotation 1"));
            int rotation = turned.getDisplay().getRotation();
            assertTrue("the screen did not turn (rotation " + rotation + ")", rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270);
            restoreAsked();
            // turned back before the next check or test: Settings is built again for it
            ganimede.awaitResumed(ganimede.settingsClass(), () -> Shell.restoreSetting("system", "user_rotation", user));
        });
        // turned back, Settings and its dialog are built again: Espresso picks the dialog's root only once it has the focus
        restoreAsked();
        View title = WidgetPanelKit.captureInDialog(android.R.id.message);
        onView(withId(android.R.id.button2)).inRoot(isDialog()).perform(click());
        ViewConditionIdlingResource.await("the restore confirmation closed", title, v -> !v.isAttachedToWindow());
        onView(withId(android.R.id.message)).check(doesNotExist());
        back();
    }

    private static final String COUNTED = "use:com.android.settings/com.android.settings.Settings";

    /** An older version's settings file: a launch count, the weather and the summary's state in it, beside a setting. */
    private SharedPreferences.Editor olderVersion() {
        return ganimede.seed().putInt(COUNTED, 7).putString(Backup.WEATHER, "{\"t\":18}").putLong("summary_last", 1733400000000L)
                .putInt("summary_count", 3).putStringSet("summary_held", Set.of("k1|5", "k2|5")).putInt("fav_gap", 12);
    }

    /**
     * Lot-perf4, defect 2 (issue 222): the first start after the update moves what an older version kept in the settings
     * file into the small file, each value with its type, and they leave the settings file; a setting stays where it was.
     */
    @Test
    public void anOlderVersionsLiveKeysMoveToTheSmallFileOnce() throws Exception {
        assertTrue(olderVersion().commit());
        ganimede.launchHome();
        SharedPreferences live = ganimede.live(), settings = ganimede.prefs();
        assertEquals("the launch count", 7, live.getInt(COUNTED, 0));
        assertEquals("the weather", "{\"t\":18}", live.getString(Backup.WEATHER, null));
        assertEquals("the summary's last time", 1733400000000L, live.getLong("summary_last", 0));
        assertEquals("the summary's count", 3, live.getInt("summary_count", 0));
        assertEquals("the held notifications", Set.of("k1|5", "k2|5"), live.getStringSet("summary_held", Set.of()));
        for (String k : new String[]{COUNTED, Backup.WEATHER, "summary_last", "summary_count", "summary_held"})
            assertFalse(k + " left the settings file", settings.contains(k));
        assertEquals("a setting stays in the settings file", 12, settings.getInt("fav_gap", 0));
        assertFalse("and does not go into the small file", live.contains("fav_gap"));
    }

    /** Lot-perf4, defect 2: a count the small file already holds is newer than the settings file's: the move keeps it. */
    @Test
    public void aValueAlreadyInTheSmallFileWinsTheMove() throws Exception {
        assertTrue(olderVersion().commit());
        assertTrue(ganimede.live().edit().putInt(COUNTED, 9).commit());
        ganimede.launchHome();
        assertEquals("the small file's count stays", 9, ganimede.live().getInt(COUNTED, 0));
        assertFalse("the settings file's older count is gone", ganimede.prefs().contains(COUNTED));
    }

    /**
     * Issue 204 (was e2e/sections/16-backup.sh, "a bad file leaves the first step in place" and "onboarded still absent
     * after a bad file"): a file that is not JSON, chosen and confirmed on the wizard's first step, goes through the real
     * restore and fails there; the wizard stays on its first step and no setting is written, onboarded included.
     */
    @Test
    public void aBrokenBackupFromTheWizardsFirstStepChangesNothing() throws Exception {
        ganimede.download("ganimede-bad.json", "application/json", out -> out.write("{broken".getBytes(StandardCharsets.UTF_8)));
        assertTrue(ganimede.prefs().edit().clear().putString("lang", "it").commit()); // a fresh install, Italiano chosen
        ganimede.startAndAwait(new android.content.Intent().setClassName(GanimedeRule.PKG, ganimede.settingsClass())
                .putExtra("wizard", true).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
        firstWizardStep("fixture: the wizard opens on its first step");
        ganimede.awaitResumed(ganimede.settingsClass(), () -> {
            tap(withId(R.id.settings_backup_restore));
            Picker.pick("ganimede-bad.json");
        });
        restoreAsked();
        java.util.Map<String, ?> before = new java.util.HashMap<>(ganimede.prefs().getAll());
        View question = WidgetPanelKit.captureInDialog(android.R.id.message);
        Shell.run("logcat -c");
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click()); // starts the restore on its own thread
        awaitFileJobEnded();
        ViewConditionIdlingResource.await("the restore confirmation closed", question, v -> !v.isAttachedToWindow());
        onView(withId(android.R.id.message)).check(doesNotExist());
        // the restore did run and failed on the file: without this the checks below would pass with no restore at all
        Shell.run("log -t RestoreBarrier done"); // the log is in arrival order: once this line is read, the job's line is before it
        Notifications.awaitSystem(() -> "the log never showed the barrier", () -> Shell.run("logcat -d -s RestoreBarrier:I").contains("done"));
        String log = Shell.run("logcat -d -s Ganimede:W");
        assertTrue("the restore did not fail on the broken file: " + log, log.contains("File job failed: org.json.JSONException"));
        firstWizardStep("a broken file leaves the wizard on its first step");
        assertEquals("a broken file writes no setting", before, ganimede.prefs().getAll());
        assertTrue("a broken file does not mark the wizard done", !ganimede.prefs().contains("onboarded"));
    }

    /**
     * Issue 245, point b: a backup of an older version with the removed Colori button (only today's keys besides it, so nothing
     * else asks for an upgrade), restored through the system's picker and the confirmation, brings Predefinita back; the rest of
     * the file comes back as it was.
     */
    @Test
    public void aBackupWithTheColoursButtonRestoresTheDefault() throws Exception {
        String file = "{\"app\":\"ganimede-launcher\",\"version\":1,\"values\":{\"lang\":{\"t\":\"s\",\"v\":\"it\"},"
                + "\"fab\":{\"t\":\"b\",\"v\":true},\"fab_tap\":{\"t\":\"s\",\"v\":\"popup\"},\"fab_icon\":{\"t\":\"s\",\"v\":\"colour\"}}}";
        ganimede.download("ganimede-colour.json", "application/json", out -> out.write(file.getBytes(StandardCharsets.UTF_8)));
        settings(ganimede.seed().putString("fab_icon", "gray"));
        open(withId(R.id.settings_backup), withId(R.id.settings_backup_create));
        ganimede.awaitResumed(ganimede.settingsClass(), () -> {
            tap(withId(R.id.settings_backup_restore));
            Picker.pick("ganimede-colour.json");
        });
        restoreAsked();
        View question = WidgetPanelKit.captureInDialog(android.R.id.message);
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click()); // starts the restore on its own thread
        awaitFileJobEnded();
        ViewConditionIdlingResource.await("the restore confirmation closed", question, v -> !v.isAttachedToWindow());
        assertEquals("the file's tap action came back", "popup", ganimede.prefs().getString("fab_tap", null));
        assertEquals("the file's Colori button came back as Predefinita", "default", ganimede.prefs().getString("fab_icon", null));
    }

    @Test
    public void aboutRedoesTheGuidedSetup() throws Exception {
        settings(ganimede.seed());
        open(withId(R.id.settings_about), withId(R.id.settings_wizard_restart));
        tap(withId(R.id.settings_wizard_restart));
        firstWizardStep("the wizard opens on its first step");
        onView(withId(R.id.settings_customize)).check(doesNotExist());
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
                    home -> described(home, R.id.media_artwork, "Pausa")); // issue 252: the cover is the play/pause key
            onView(withId(R.id.media_previous)).check(described("Precedente is not described", "Precedente"));
            onView(withId(R.id.media_next)).check(described("Avanti is not described", "Avanti"));
            // Issue 234: the fixture's session can seek; TalkBack tells the 10 s keys from "Precedente" and "Avanti".
            onView(withId(R.id.media_seek_back)).check(described("−10 s is not described", "Indietro di 10 secondi"));
            onView(withId(R.id.media_seek_forward)).check(described("+10 s is not described", "Avanti di 10 secondi"));
        } finally {
            Notifications.listenerOff();
            Shell.run("am force-stop " + Notifications.FIXTURE);
        }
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

    /** The wizard shows its first step, "Benvenuto in Ganimede". */
    private static void firstWizardStep(String what) {
        onView(withId(R.id.wizard_title)).check((title, missing) -> {
            if (missing != null) throw missing;
            assertTrue(what + ": " + ((TextView) title).getText(), ((TextView) title).getText().toString().startsWith("Benvenuto"));
        });
    }

    /** Espresso waits until no file job thread is alive; the job's end, posted to the main thread, Espresso runs before it goes on. */
    private static void awaitFileJobEnded() {
        IdlingResource ended = new IdlingResource() {
            @Override public String getName() { return "the file job thread " + SettingsPages.FILE_THREAD + " ended"; }
            @Override public boolean isIdleNow() { return fileJobs().isEmpty(); }
            @Override public void registerIdleTransitionCallback(ResourceCallback idle) {
                new Thread(() -> {
                    try {
                        for (Thread t : fileJobs()) t.join();
                    } catch (InterruptedException e) {
                        return; // Espresso gave up and names this resource in its timeout
                    }
                    idle.onTransitionToIdle();
                }, "file-job-watch").start();
            }
        };
        IdlingRegistry.getInstance().register(ended);
        try { onIdle(); } finally { IdlingRegistry.getInstance().unregister(ended); }
    }

    private static java.util.List<Thread> fileJobs() {
        return Thread.getAllStackTraces().keySet().stream().filter(t -> t.isAlive() && t.getName().equals(SettingsPages.FILE_THREAD)).toList();
    }

    /** The restore question, shown in a focused window. */
    private static void restoreAsked() {
        onView(withId(android.R.id.message)).inRoot(isDialog()).check(text(T.t(InstrumentationRegistry.getInstrumentation().getTargetContext(), "This replaces your current setup and can't be undone.")));
    }

    /** The language page after choosing that language: built again, its first row ("Phone language") said in it. */
    private void chooseLanguage(String lang) throws InterruptedException {
        View old = WidgetPanelKit.capture(choice(lang));
        ganimede.changes("lang", lang, () -> tap(choice(lang)));
        ViewConditionIdlingResource.await("the page is built again", old, v -> !v.isAttachedToWindow());
        String said = T.t(InstrumentationRegistry.getInstrumentation().getTargetContext(), "Phone language");
        if (!lang.equals("en")) assertNotEquals(lang + ": the English text is translated", "Phone language", said);
        onView(choice("")).check((row, missing) -> {
            if (missing != null) throw missing;
            assertEquals(lang + ": the page is said in it", said, WidgetPanelKit.descendants(row, TextView.class).get(0).getText().toString());
        });
    }

    /** Settings opened fresh on the settings home, once these prefs are written. */
    private void settings(android.content.SharedPreferences.Editor prefs) throws InterruptedException {
        assertTrue(prefs.commit());
        ganimede.openSettings();
        onHome();
    }

    private static void tap(Matcher<View> view) {
        IconsCardFlow.tap(view);
    }

    /** The view's top in the window, scrolled out or not: the order of a page's rows. */
    private static int top(Matcher<View> view) {
        int[] xy = new int[2];
        onView(view).check((found, missing) -> {
            if (missing != null) throw missing;
            found.getLocationInWindow(xy);
        });
        return xy[1];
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

    /** Back, one level up: the settings home, at the scroll it was left at, its Customize row scrolled to. */
    private static void back() {
        pressBack();
        onHome();
    }

    /** The settings home is showing: its Customize row, scrolled to (at Android's 200 % font it starts below the screen), displayed. */
    private static void onHome() {
        onView(withId(R.id.settings_customize)).perform(Pictures.centred()).check(matches(isDisplayed()));
    }

    /** Back from a page opened from another page: twice, the settings home again. */
    private static void backHome() {
        pressBack();
        back();
    }

    /** Changes the font size (a configuration change) and waits for the Settings Android builds again for it. */
    private Activity rebuilt(float scale) throws InterruptedException {
        return ganimede.awaitResumed(ganimede.settingsClass(), () -> ganimede.fontScale(scale));
    }
}
