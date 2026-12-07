package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.UiPalette;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue 238, Specifica approvata: Customize's "More for" row becomes a filled options button in the launcher's accent
 * (personalize_more, same id and place), titled "Opzioni" + the piece; Cartelle and Temi are tabs again
 * (settings_brick_folders, settings_brick_look), whose button opens the folders' sheet / the Themes page; the Whole screen
 * sheet loses its Themes and Folders rows and keeps the rest in order. On the user's configuration (SEED194, rule 25).
 */
@RunWith(AndroidJUnit4.class)
public final class PersonalizeOptionsButtonFlow {
    /** Two accents of the palette the user picks from (SettingsLook.accents), far apart in hue: amber ~36°, blue ~217°. */
    private static final int AMBER = 0xFFF6C177, BLUE = 0xFF8AB4F8;
    /** The palette's White accent (SettingsLook "White", Colors.accents' last): on the day theme's light page. */
    private static final int WHITE = 0xFFF0F0F0;
    /** Every tab of the user's configuration, in the strip's order (SettingsPagesFlow.customizePillsAreAlphabetical). */
    private static final int[] TABS = {R.id.settings_brick_screen, R.id.settings_brick_alpha, R.id.settings_brick_apps,
            R.id.settings_brick_folders, R.id.settings_brick_line, R.id.settings_brick_media, R.id.settings_brick_clock,
            R.id.settings_brick_event, R.id.settings_brick_look};

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> settings;

    @After public void close() {
        if (settings != null) settings.close();
    }

    /** Spec 1: the full width less 16 dp a side, 80 dp tall (today a 48 dp row as wide as the page). */
    @Test public void buttonIs80dpTallAndThePageWideLess16dpEachSide() {
        open(AMBER);
        SettingsPress.pickTab(R.id.settings_brick_clock);
        View button = WidgetPanelKit.capture(R.id.personalize_more);
        float dp = button.getResources().getDisplayMetrics().density;
        Rect b = WidgetPanelKit.bounds(button), page = WidgetPanelKit.bounds(button.getRootView().findViewById(android.R.id.content));
        assertEquals("the options button is 80 dp tall: " + b, 80 * dp, b.height(), 1);
        assertEquals("it starts 16 dp in from the page's start " + page + ": " + b, page.left + 16 * dp, b.left, 1);
        assertEquals("it ends 16 dp in from the page's end " + page + ": " + b, page.right - 16 * dp, b.right, 1);
    }

    /**
     * Defect D1 (review of round 1): on a 360 dp phone at the largest font (200 %) the title and the summary wrap; the
     * button is never under 80 dp and grows with them, so every line of every tab's button shows whole inside it (today
     * it stays 80 dp and cuts them). At the normal font it stays 80 dp (buttonIs80dpTallAndThePageWideLess16dpEachSide).
     */
    @Test public void atTheLargestFontOnA360dpPhoneTheButtonGrowsWithItsWords() {
        android.util.DisplayMetrics screen = InstrumentationRegistry.getInstrumentation().getTargetContext().getResources().getDisplayMetrics();
        ganimede.density(Math.round(Math.min(screen.widthPixels, screen.heightPixels) * 160f / 360)); // as MediaSeekFlow.narrowHome
        ganimede.fontScale(2f);
        open(AMBER);
        for (int tab : TABS) {
            SettingsPress.pickTab(tab);
            View button = WidgetPanelKit.capture(R.id.personalize_more);
            float dp = button.getResources().getDisplayMetrics().density;
            Rect b = WidgetPanelKit.bounds(button);
            assertTrue("never under 80 dp: " + b, b.height() >= 80 * dp - 1);
            for (TextView t : WidgetPanelKit.descendants(button, TextView.class)) {
                int whole = t.getLayout().getHeight() + t.getCompoundPaddingTop() + t.getCompoundPaddingBottom();
                Rect r = WidgetPanelKit.bounds(t);
                assertTrue("“" + t.getText() + "” shows its " + t.getLineCount() + " lines whole: " + t.getHeight() + " of " + whole
                        + " px, in a button " + b.height() + " px tall", t.getHeight() >= whole);
                assertTrue("“" + t.getText() + "” lies inside the button " + b + ": " + r, b.contains(r));
            }
        }
    }

    /**
     * Defect D2 (user, 7/12: the 80 dp button, without the 8 dp the dev put above and below it): the button starts where
     * the tabs end and the controls pinned under the preview end where it ends, as the old row did (no vertical margin).
     */
    @Test public void buttonSitsRightUnderTheTabsWithNoMarginAboveOrBelow() {
        open(AMBER);
        SettingsPress.pickTab(R.id.settings_brick_clock);
        View button = WidgetPanelKit.capture(R.id.personalize_more);
        View tabs = (View) WidgetPanelKit.capture(R.id.settings_brick_clock).getParent().getParent(); // tab → strip → its scroll box
        View pinned = (View) button.getParent();
        Rect b = WidgetPanelKit.bounds(button), t = WidgetPanelKit.bounds(tabs), p = WidgetPanelKit.bounds(pinned);
        assertEquals("the button starts where the tabs end, no margin above: tabs " + t + ", button " + b, t.bottom, b.top);
        assertEquals("the pinned controls " + p + " end where the button ends, no margin below: " + b,
                p.bottom - pinned.getPaddingBottom(), b.bottom);
    }

    /**
     * Defect D3: the White accent on the day theme's light page. Both fills, the button's and its 40 dp circle's, stand out
     * of the page's ground at least as much as the palette's faintest fill (UiPalette.faint, the unchosen tiles), read from
     * the drawables and the page's colour (not pixels), over either backdrop under the near-opaque page. Today they are
     * the White accent at 0x33 over a white page: 1.01:1.
     */
    @Test public void withTheWhiteAccentByDayBothFillsStandOutOfThePage() {
        ganimede.night(false);
        open(WHITE);
        SettingsPress.pickTab(R.id.settings_brick_clock);
        View button = WidgetPanelKit.capture(R.id.personalize_more), circle = null;
        for (View v : WidgetPanelKit.descendants(button, View.class))
            if (v != button && v.getBackground() != null) circle = v; // the only child with a ground: the icon's circle
        assertNotNull("the button has its icon's circle", circle);
        Integer buttonFill = fillOf(button.getBackground(), button.getDrawableState()), circleFill = fillOf(circle.getBackground(), circle.getDrawableState());
        assertNotNull("the button's fill is readable from its drawable", buttonFill);
        assertNotNull("the circle's fill is readable from its drawable", circleFill);
        Drawable pageGround = ((View) button.getParent()).getBackground();
        assertTrue("the page's ground is a colour: " + pageGround, pageGround instanceof ColorDrawable);
        int page = ((ColorDrawable) pageGround).getColor();
        for (int backdrop : new int[]{Color.WHITE, Color.BLACK}) {
            int ground = Colors.over(page, backdrop);
            double least = Colors.contrast(Colors.over(UiPalette.of(false).faint, ground), ground);
            for (int i = 0; i < 2; i++) {
                int fill = i == 0 ? buttonFill : circleFill, shown = Colors.over(fill, ground);
                assertTrue(String.format("White accent by day: the %s's fill %s shows %s on the page %s, %.3f:1, under the faint fill's %.3f:1",
                        i == 0 ? "button" : "circle", hex(fill), hex(shown), hex(ground), Colors.contrast(shown, ground), least),
                        Colors.contrast(shown, ground) >= least);
            }
        }
    }

    /** Spec 1: the button's ground is a fill in the accent the user chose (read from its drawable), and follows another accent. */
    @Test public void buttonIsFilledInTheChosenAccentAndFollowsAnother() {
        int amber = fill(AMBER), blue = fill(BLUE);
        assertNotEquals("another accent, another fill: " + hex(amber), amber, blue);
        nearer("amber accent", amber, AMBER, BLUE);
        nearer("blue accent", blue, BLUE, AMBER);
    }

    /** Spec 2: "Opzioni" + the piece with its Italian article, for every piece; TalkBack reads title and summary, the summary as today. */
    @Test public void buttonTitleIsOptionsOfThePieceInItalian() {
        open(AMBER);
        title(R.id.settings_brick_clock, "Opzioni dell'orologio", "Stile · Allinea · 24 ore");
        title(R.id.settings_brick_apps, "Opzioni delle app", "Spazio · Nomi · Colonna");
        title(R.id.settings_brick_screen, "Opzioni dello schermo", "Mano · Barra di stato · Sfondo");
        title(R.id.settings_brick_line, "Opzioni di data e meteo", "Data · Meteo · Batteria");
        title(R.id.settings_brick_media, "Opzioni del lettore musicale", "Lettore · App musicali");
        title(R.id.settings_brick_event, "Opzioni dei prossimi eventi", "Calendario · Sfondo");
        title(R.id.settings_brick_alpha, "Opzioni dell'alfabeto", "Mostra · Colore lettere");
    }

    /** Spec 5: the Cartelle tab is picked (underlined) and its button, "Opzioni delle cartelle", opens the folders' sheet; Back: Customize, still on Cartelle. */
    @Test public void foldersTabButtonOpensTheFoldersSheetAndBackReturnsToCustomize() {
        open(AMBER);
        SettingsPress.pickTab(R.id.settings_brick_folders);
        onView(withId(R.id.settings_brick_folders)).check(SettingsPress.selected(true));
        named("Opzioni delle cartelle");
        onView(withId(R.id.personalize_more)).perform(click());
        FolderFaderKit.ready();
        FolderFaderKit.close();
        SettingsPress.awaitReady(withId(R.id.personalize_more));
        onView(withId(R.id.settings_brick_folders)).check(SettingsPress.selected(true)); // back on Customize, still on Cartelle
    }

    /** Spec 5: the Temi tab is picked (underlined) and its button, "Opzioni dei temi", opens the Themes page; Back: Customize, still on Temi. */
    @Test public void themesTabButtonOpensTheThemesPageAndBackReturnsToCustomize() {
        open(AMBER);
        SettingsPress.pickTab(R.id.settings_brick_look);
        onView(withId(R.id.settings_brick_look)).check(SettingsPress.selected(true));
        named("Opzioni dei temi");
        onView(withId(R.id.personalize_more)).perform(click());
        SettingsPress.awaitReady(withId(R.id.settings_themes_title));
        pressBack();
        SettingsPress.awaitReady(withId(R.id.personalize_more));
        onView(withId(R.id.settings_brick_look)).check(SettingsPress.selected(true)); // back on Customize, still on Temi
    }

    /** Spec 5: with Cartelle or Temi no piece is picked in the preview, and the right column is off, as with Schermo. */
    @Test public void foldersAndThemesTabsPickNoPieceAndTurnTheColumnOff() {
        open(AMBER);
        for (int tab : new int[]{R.id.settings_brick_folders, R.id.settings_brick_look}) {
            SettingsPress.pickTab(R.id.settings_brick_clock); // a piece picked first: the column is on
            onView(withId(R.id.settings_position_right)).check(matches(isEnabled()));
            SettingsPress.pickTab(tab);
            onView(withId(R.id.settings_position_value)).check(matches(withText("")));
            onView(withId(R.id.settings_position_right)).check(matches(not(isEnabled())));
        }
    }

    /** Spec 3: the Whole screen sheet without Themes and Folders, every other row of today in today's order. */
    @Test public void wholeScreenSheetLosesThemesAndFoldersAndKeepsTheRestInOrder() {
        open(AMBER);
        SettingsPress.openMore(); // Customize opens on Schermo
        ViewGroup body = (ViewGroup) WidgetPanelKit.capture(SettingsPress.toggle("left_handed")).getParent();
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < body.getChildCount(); i++) rows.add(row(body.getChildAt(i)));
        List<String> today = Build.VERSION.SDK_INT >= 31 // issue 200: the blur controls are Android 12's; blur off, no strength slider
                ? List.of("toggle left_handed", "toggle hide_status_bar", "toggle rotate", "Scurisci lo sfondo della Home", "tiles",
                        "blur_home_control", "Scurisci lo sfondo dietro l'elenco app", "tiles", "toggle blur_on")
                : List.of("toggle left_handed", "toggle hide_status_bar", "toggle rotate", "Scurisci lo sfondo della Home", "tiles",
                        "Scurisci lo sfondo dietro l'elenco app", "tiles");
        assertEquals("the Whole screen sheet's rows, top to bottom", today, rows);
    }

    /** The user's configuration (SEED194 and the button, ButtonEditorKit) with {@code accent}, then Customize at rest. */
    private void open(int accent) {
        if (settings != null) settings.close();
        ButtonEditorKit.seed(ganimede);
        assertTrue(ganimede.prefs().edit().putInt("accent", accent).commit());
        settings = SettingsPress.openCustomize();
        SettingsPress.awaitReady(withId(R.id.personalize_more));
    }

    /** The colour the options button is filled with, Customize opened afresh with {@code accent} and the clock tab. */
    private int fill(int accent) {
        open(accent);
        SettingsPress.pickTab(R.id.settings_brick_clock);
        View button = WidgetPanelKit.capture(R.id.personalize_more);
        Integer fill = fillOf(button.getBackground(), button.getDrawableState());
        assertNotNull("the options button has a filled ground (a shape or colour under its ripple): " + button.getBackground(), fill);
        assertTrue("its fill is seen, not transparent: " + hex(fill), Color.alpha(fill) > 0);
        return fill;
    }

    /** The first fill under a ripple or layers (the ripple's mask is not drawn), or null: no fill. */
    private static Integer fillOf(Drawable d, int[] state) {
        if (d instanceof GradientDrawable g) return g.getColor() == null ? null : g.getColor().getColorForState(state, g.getColor().getDefaultColor());
        if (d instanceof ColorDrawable c) return c.getColor();
        if (d instanceof LayerDrawable l)
            for (int i = 0; i < l.getNumberOfLayers(); i++) {
                if (l.getId(i) == android.R.id.mask) continue;
                Integer c = fillOf(l.getDrawable(i), state);
                if (c != null) return c;
            }
        return null;
    }

    /** The fill's hue is the chosen accent's, nearer to it than to the other one (a soft accent keeps its hue). */
    private static void nearer(String what, int fill, int chosen, int other) {
        float[] f = hsv(fill);
        assertTrue(what + ": the fill " + hex(fill) + " has a colour, not a grey", f[1] > 0.05f);
        assertTrue(what + ": the fill " + hex(fill) + " is in the hue of " + hex(chosen) + ", not of " + hex(other),
                hueGap(f[0], hsv(chosen)[0]) < hueGap(f[0], hsv(other)[0]));
    }

    private static float[] hsv(int c) {
        float[] hsv = new float[3];
        Color.colorToHSV(c, hsv);
        return hsv;
    }

    private static float hueGap(float a, float b) {
        float d = Math.abs(a - b) % 360;
        return Math.min(d, 360 - d);
    }

    private static String hex(int c) { return String.format("#%08X", c); }

    /** The tab picked, then its button read: its title line and what TalkBack says (title. summary). */
    private static void title(int tab, String title, String summary) {
        SettingsPress.pickTab(tab);
        named(title);
        View button = WidgetPanelKit.capture(R.id.personalize_more);
        assertEquals("TalkBack reads the title and the summary", title + ". " + summary, String.valueOf(button.getContentDescription()));
    }

    /** The button shows {@code title} as a line of its own and TalkBack starts with it. */
    private static void named(String title) {
        View button = WidgetPanelKit.capture(R.id.personalize_more);
        boolean shown = false;
        for (TextView t : WidgetPanelKit.descendants(button, TextView.class)) shown |= title.contentEquals(t.getText());
        assertTrue("the button's title line reads “" + title + "”", shown);
        assertTrue("TalkBack starts with “" + title + "”: " + button.getContentDescription(),
                String.valueOf(button.getContentDescription()).startsWith(title + ". "));
    }

    /** A row of the sheet's body as a word: a switch by its key, a heading by its text, a tile row, else its id or class. */
    private static String row(View v) {
        if (v.getId() == R.id.settings_toggle) return "toggle " + v.getTag();
        if (v.getId() == R.id.blur_home_control) return "blur_home_control";
        if (!WidgetPanelKit.descendantsWithId(v, R.id.settings_tile).isEmpty()) return "tiles";
        if (v instanceof TextView t) return t.getText().toString();
        return v.getId() == View.NO_ID ? v.getClass().getSimpleName() : v.getResources().getResourceEntryName(v.getId());
    }
}
