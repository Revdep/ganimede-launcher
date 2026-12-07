package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;

import org.hamcrest.Matcher;

import java.util.List;
import java.util.function.Predicate;

/**
 * Issue 201: the "Personalizza cartella" Fader sheet, opened for one folder from the Home or for every folder from
 * Settings › Personalizza › the Cartelle tab › its options button (issue 238). Views by id, read from the sheet's own window, so a rebuilt content is read
 * afresh; waits by ViewConditionIdlingResource.
 */
final class FolderFaderKit {
    static final int[] TILES = {R.id.folder_fader_opacity, R.id.folder_fader_columns, R.id.folder_fader_rows,
            R.id.folder_fader_label, R.id.folder_fader_icon};
    static final String[] NAMES = {"Opacità", "Colonne", "Righe", "Etichette", "Icone"};

    /** Settings › Personalizza › the Cartelle tab (48 dp) › its options button: the sheet on the folders' global values, open and at rest. */
    static ActivityScenario<Activity> openGlobal() {
        ActivityScenario<Activity> settings = SettingsPress.openCustomize();
        onView(withId(R.id.settings_brick_folders)).check((tab, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the Cartelle tab is a 48 dp touch target", tab.getHeight() >= 48 * tab.getResources().getDisplayMetrics().density - 1);
        });
        SettingsPress.openFromTab(R.id.settings_brick_folders);
        ready();
        return settings;
    }

    /** The Home's folder at {@code index} (among folder rows): long press, "Personalizza cartella", the sheet at rest. */
    static void customize(int index) {
        View home = WidgetPanelKit.awaitHomeFocus();
        // held until the menu is up: Espresso's longClick lifts at a fixed time, a slow frame turns it into a tap
        onView(FolderLookFlow.at(R.id.folder_row, R.id.home_screen, index)).perform(Hand.gesture("hold the folder until its menu opens", hand -> {
            hand.press();
            hand.awaitMenu(home, R.id.menu_customize_folder);
            hand.release();
        }));
        WidgetPanelKit.inFocusedDialog(R.id.menu_customize_folder).perform(scrollTo(), click()); // a short landscape window at 200 % scrolls the menu
        ready();
    }

    /**
     * Back from the folders' sheet (Specifica 14: to Personalizza), then out of Settings by Back to the Home underneath, the
     * same live Home, which must show the new values without a new launch.
     */
    static void leaveGlobal(ActivityScenario<Activity> settings) {
        close();
        WidgetPanelKit.backFromSettingsPage(settings);
    }

    /** Back closes the sheet: its window goes. */
    static void close() {
        View window = root();
        pressBack();
        ViewConditionIdlingResource.await("the sheet closed", window, v -> !v.isAttachedToWindow());
    }

    /** The sheet open, at rest and laid out: its column has the focus of its window and nothing moves. */
    static void ready() { SettingsPress.awaitReady(withId(R.id.folder_rail)); }

    /** The sheet's window. */
    static View root() { return WidgetPanelKit.capture(R.id.folder_look_content).getRootView(); }

    static void awaitSheet(String what, Predicate<View> onRoot) { ViewConditionIdlingResource.await(what, root(), onRoot); }

    static View in(View root, int scope, int id) {
        View s = root.findViewById(scope);
        return s == null ? null : s.findViewById(id);
    }

    static Matcher<View> rail(int id) { return allOf(withId(id), isDescendantOfA(withId(R.id.folder_rail))); }

    static String text(View v) { return v instanceof TextView t ? t.getText().toString() : null; }

    static String figure(View root) { return text(in(root, R.id.folder_rail, R.id.magnet_size_value)); }

    static String railTitle(View root) { return text(in(root, R.id.folder_rail, R.id.magnet_title)); }

    /** A tile's value (its first text) or short name (its last, "✓ " in front when picked). */
    static String tile(View root, int id, boolean value) {
        View t = root.findViewById(id);
        if (t == null) return null;
        List<TextView> texts = WidgetPanelKit.descendants(t, TextView.class);
        return texts.isEmpty() ? null : texts.get(value ? 0 : texts.size() - 1).getText().toString();
    }

    /** The column's ↻ key is there and on. */
    static boolean resetOn(View root) {
        View reset = in(root, R.id.folder_rail, R.id.settings_position_reset);
        return reset != null && reset.isEnabled();
    }

    static boolean checked(View v) { return v != null && v.createAccessibilityNodeInfo().isChecked(); }

    /** A tap on a tile: it is the picked one and the column names it. */
    static void pick(int tile) {
        String name = NAMES[indexOf(tile)];
        onView(withId(tile)).perform(click());
        awaitSheet("the column edits " + name, r -> name.equals(railTitle(r)) && checked(r.findViewById(tile)));
    }

    private static int indexOf(int tile) {
        for (int i = 0; i < TILES.length; i++) if (TILES[i] == tile) return i;
        throw new IllegalArgumentException("not a fader tile: " + tile);
    }

    static void plus() { onView(rail(R.id.magnet_size_plus)).perform(SettingsPress.tap()); }

    static void minus() { onView(rail(R.id.magnet_size_minus)).perform(SettingsPress.tap()); }

    /** {@code count} taps on + or − for {@code tile}, each one waited for (the column's figure changes). */
    static void step(int tile, boolean more, int count) {
        pick(tile);
        for (int i = 0; i < count; i++) {
            String before = figure(root());
            if (more) plus(); else minus();
            awaitSheet("one tap, one step from " + before, r -> figure(r) != null && !figure(r).equals(before));
        }
    }

    /** After a step: the column's figure and the picked tile's value both show {@code shown}. */
    static void awaitShown(int tile, String shown) {
        awaitSheet("column and tile show " + shown, r -> shown.equals(figure(r)) && shown.equals(tile(r, tile, true)));
    }

    /** A colour tile of the strip picked: it carries the tick. */
    static void colour(int id) {
        onView(withId(id)).perform(scrollTo(), click());
        awaitSheet("colour tile picked", r -> checked(r.findViewById(id)));
    }

    /** ↻ asks first, as today (Specifica 13): "Vuoi impostare la dimensione di default?", answered yes or no. */
    static void reset(boolean yes) {
        View window = root();
        onView(rail(R.id.settings_position_reset)).perform(click());
        WidgetPanelKit.inFocusedDialog(android.R.id.message).check((v, e) -> {
            if (e != null) throw e;
            assertEquals("the reset asks first", "Vuoi impostare la dimensione di default?", ((TextView) v).getText().toString());
        });
        WidgetPanelKit.answerConfirmation(yes ? R.id.ask_positive : R.id.ask_negative, android.R.id.message, window);
    }

    private FolderFaderKit() {}
}
