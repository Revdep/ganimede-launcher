package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isRoot;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withParent;
import static org.ganimede.launcher.IconRenderTest.ACCENT;
import static org.ganimede.launcher.IconRenderTest.BUILTIN;
import static org.ganimede.launcher.IconRenderTest.assertCentred;
import static org.ganimede.launcher.IconRenderTest.model;
import static org.ganimede.launcher.Pictures.RED;
import static org.ganimede.launcher.Pictures.WHITE;
import static org.ganimede.launcher.Pictures.box;
import static org.ganimede.launcher.Pictures.centred;
import static org.ganimede.launcher.Pictures.diff;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.test.espresso.ViewAssertion;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.ganimede.launcher.core.IconLook;
import org.hamcrest.Description;
import org.hamcrest.Matcher;
import org.hamcrest.TypeSafeMatcher;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * F34, the Icons card of Customize > Themes: the icon pack choice and the tiles of the icon model (was the steps "Built-in
 * Arcticons pack: offered in the Icon pack card" of e2e/sections/18-icons-a.sh and "Icons card: tiles differ and a tap saves"
 * of 18-icons-b.sh). Which rows show is core's IconLookTest.testRowsTheIconsCardShows; here the real page. Each check, and
 * the assertion that replaced it:
 * <pre>
 * Built-in Arcticons pack: offered in the Icon pack card                       builtinPackOffered
 *   choosing it stores icon_pack=builtin:arcticons                               icon_pack is builtin:arcticons
 *   choosing the built-in set keeps the icon style Original                      icon_glyph unset or original
 *   with the built-in set the Icons card still offers Original                   the Original tile shown, named “Stile delle icone: Originale”
 *   (a ko) the built-in set: no Category icons row                               the Category icons row is clicked (Espresso fails without it)
 *   a tap on Category icons saves icon_category = false                          icon_category is false
 *   back to no pack: the icon style is still Original                            icon_pack is "", icon_glyph unset or original
 * Icons card: tiles differ and a tap saves                                      tilesDifferAndATapSaves
 *   sees the $tile tile (6)                                                      its accessible name “Stile delle icone: $tile”; its icon drawn, once final
 *   Icon style: no Cutout tile                                                   no Cutout/Ritaglio text on the whole page
 *   Original, Line, Bold, Sharp, Duotone, Hollow tiles all differ                6 different pictures
 *   built-in glyph centred on its plate                                          assertCentred on the Line tile
 *   glyph's longer side 26/48 of the plate                                       within 3 px of plate width * 26 / 48
 *   Original: no Fill, no Colour row on screen                                   no Fill and no Colour tile row on the page
 *   the Bold tile saves icon_glyph = bold                                        icon_glyph is bold
 *   (a ko) No plate saved nothing                                                icon_container is none
 *   the Text colour tile saves icon_color = text                                 icon_color is text
 *   (a ko) Dots saved nothing                                                    icon_glyph is dot
 *   no Cutout, Tinted or Monochrome anywhere on the page                         no such text on the whole page
 * </pre>
 * The page's views are all built (only scrolled), so "anywhere on the page" reads every view instead of scrolling the
 * screen; a tile's icon is its own view drawn on a Bitmap (Pictures) instead of a crop of the screenshot.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class IconsCardFlow {
    private static final String S = "Stile delle icone: ", P = "Piastra: ", C = "Colore: ";
    private static final String[] STYLES = {"Originale", "Linea", "Marcato", "Spigoloso", "Bicolore", "Contorno"};
    private static final Pattern CUTOUT = Pattern.compile("(?i)Cutout|Ritaglio");
    private static final Pattern OLD = Pattern.compile("(?i)Cutout|Ritaglio|Colorata|Monocromatica|Tinted|Monochrome");

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void builtinPackOffered() throws Exception {
        assertTrue(ganimede.seed().commit());
        ganimede.launchHome();
        themes(ganimede);
        tap(withId(R.id.settings_pack_builtin));
        ganimede.awaitPref("icon_pack", BUILTIN);
        assertTrue("choosing the built-in set changed icon_glyph to " + pref("icon_glyph"), originalKept());
        onView(glyphTile("original")).perform(centred()).check(matches(isDisplayed())).check(named(S + "Originale"));
        tap(withId(R.id.settings_icon_category));
        ganimede.awaitPref("icon_category", false);
        tap(withId(R.id.settings_pack_none));
        ganimede.awaitPref("icon_pack", "no pack and icon_glyph unset or original", v -> "".equals(v) && originalKept());
    }

    @Test
    public void tilesDifferAndATapSaves() throws Exception {
        assertTrue(model(ganimede.seed().putInt("accent", ACCENT), "original", "circle", "solid", "accent").commit());
        ganimede.launchHome();
        themes(ganimede);
        List<Bitmap> tiles = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            onView(glyphTile(IconLook.GLYPHS[i])).perform(centred()).check(named(S + STYLES[i]));
            tiles.add(tileIcon(IconLook.GLYPHS[i]));
        }
        assertFalse("a Cutout tile is still offered", pageHas(CUTOUT));
        int different = 0;
        for (int i = 0; i < tiles.size(); i++) {
            boolean seen = false;
            for (int j = 0; j < i; j++) seen |= diff(tiles.get(i), tiles.get(j)) == 0;
            if (!seen) different++;
        }
        assertEquals("different tiles of 6", 6, different);
        Bitmap line = tiles.get(1);
        assertCentred("Line tile: built-in glyph", line);
        Rect glyph = box(line, WHITE), plate = box(line, RED);
        int longer = Math.max(glyph.width(), glyph.height()), expected = plate.width() * 26 / 48;
        assertTrue("glyph " + glyph.width() + " x " + glyph.height() + " on a " + plate.width() + " plate, expected a longer side of " + expected,
                Math.abs(longer - expected) <= 3);
        onView(withId(R.id.settings_icon_fill)).check(doesNotExist()); // the rule: IconLookTest; this is the rendering
        onView(withId(R.id.settings_icon_color)).check(doesNotExist());

        tapNamed(glyphTile("bold"), S + "Marcato");
        ganimede.awaitPref("icon_glyph", "bold");
        tapNamed(tile(R.id.settings_icon_container, IconLook.CONTAINERS, "none"), P + "Nessuna piastra");
        ganimede.awaitPref("icon_container", "none");
        tapNamed(tile(R.id.settings_icon_color, IconLook.COLORS, "text"), C + "Colore del testo");
        ganimede.awaitPref("icon_color", "text");
        tapNamed(glyphTile("dot"), S + "Puntini (minimal)");
        ganimede.awaitPref("icon_glyph", "dot");
        assertFalse("an old icon style is still offered", pageHas(OLD));
    }

    /** Settings > Personalizza > the Temi tab > its options button (the icon card), as the shell's pg_settings, stap and pill did. */
    static void themes(GanimedeRule ganimede) throws InterruptedException {
        ganimede.openSettings();
        tap(withId(R.id.settings_customize));
        SettingsPress.openFromTab(R.id.settings_brick_look); // issue 238
        onView(withId(R.id.settings_pack_none)).perform(centred()).check(matches(isDisplayed()));
    }

    /** A tile is named for TalkBack "group: choice" (rows share their choices' names): its accessible name is checked, then it is tapped. */
    private static void tapNamed(Matcher<View> tile, String name) {
        onView(tile).perform(centred()).check(named(name));
        tap(tile);
    }

    private static ViewAssertion named(String name) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the tile's accessible name", name, String.valueOf(view.getContentDescription()));
        };
    }

    static void tap(Matcher<View> view) {
        onView(view).perform(centred(), click());
    }

    /** The tile of that value in the row of tiles with that id. */
    private static Matcher<View> tile(int row, String[] values, String value) {
        int index = List.of(values).indexOf(value);
        assertTrue("no " + value + " among the tiles", index >= 0);
        return tileAt(row, index);
    }

    /** The tile at that position in the row of tiles with that id. */
    static Matcher<View> tileAt(int row, int index) {
        return allOf(withId(R.id.settings_tile), withParent(withId(row)), new TypeSafeMatcher<View>() {
            @Override protected boolean matchesSafely(View view) {
                return ((ViewGroup) view.getParent()).indexOfChild(view) == index;
            }
            @Override public void describeTo(Description description) { description.appendText("child " + index); }
        });
    }

    private static Matcher<View> glyphTile(String value) {
        return tile(R.id.settings_icon_glyph, IconLook.GLYPHS, value);
    }

    /** The tile's icon (its 44 dp picture, the shell's crop), drawn once final. */
    private static Bitmap tileIcon(String value) {
        Matcher<View> tile = glyphTile(value);
        ViewConditionIdlingResource.await("no " + value + " tile with its final icon", WidgetPanelKit.capture(tile),
                v -> Pictures.settled(v, true));
        Bitmap[] drawn = new Bitmap[1];
        onView(tile).check((view, missing) -> {
            if (missing != null) throw missing;
            drawn[0] = Pictures.draw(WidgetPanelKit.descendants(view, ImageView.class).get(0));
        });
        return drawn[0];
    }

    /** Some text on the Settings page, shown or only scrolled away, matches. */
    private static boolean pageHas(Pattern p) {
        boolean[] found = new boolean[1];
        onView(isRoot()).check((root, missing) -> {
            if (missing != null) throw missing;
            found[0] = WidgetPanelKit.descendants(root, TextView.class).stream().anyMatch(t -> p.matcher(t.getText()).find());
        });
        return found[0];
    }

    private String pref(String key) {
        return ganimede.prefs().getString(key, null);
    }

    /** icon_glyph unset (or empty), or Original. */
    private boolean originalKept() {
        String g = pref("icon_glyph");
        return g == null || g.isEmpty() || g.equals("original");
    }
}
