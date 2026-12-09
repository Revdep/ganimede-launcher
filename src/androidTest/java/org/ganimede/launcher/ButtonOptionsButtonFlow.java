package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.OptionsButtonKit.AMBER;
import static org.ganimede.launcher.OptionsButtonKit.BLUE;
import static org.ganimede.launcher.OptionsButtonKit.hex;
import static org.ganimede.launcher.OptionsButtonKit.nearer;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.graphics.Rect;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 248, Specifica approvata 1-4: the Ganimede button page's "More options" row becomes Customize's options button (issue
 * 238), same id button_more: at least 80 dp tall, 16 dp in from each side, a soft fill in the accent, «Opzioni del pulsante
 * Ganimede» over «Icona · Gesti»; pinned right under the hint, in view without scrolling, the switch under it; it opens
 * today's sheet. On the user's configuration (ButtonEditorKit.seed: SEED194 and their button with their own image, rule 25).
 */
@RunWith(AndroidJUnit4.class)
public final class ButtonOptionsButtonFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    /** Spec 1: at least 80 dp tall, the page's width less 16 dp a side (today a 48 dp row as wide as the page). */
    @Test public void buttonIsAtLeast80dpTallAndThePageWideLess16dpEachSide() throws Exception {
        View button = open(AMBER);
        float dp = button.getResources().getDisplayMetrics().density;
        Rect b = WidgetPanelKit.bounds(button);
        assertTrue("the options button is at least 80 dp tall: " + b.height() / dp + " dp, " + b, b.height() >= 80 * dp - 1);
        OptionsButtonKit.pageWideLess16dpEachSide(button);
    }

    /** Spec 1: the button's ground is a fill in the accent the user chose (read from its drawable), and follows another accent. */
    @Test public void buttonIsFilledInTheChosenAccentAndFollowsAnother() throws Exception {
        int amber = OptionsButtonKit.fill(open(AMBER)), blue = OptionsButtonKit.fill(open(BLUE));
        assertNotEquals("another accent, another fill: " + hex(amber), amber, blue);
        nearer("amber accent", amber, AMBER, BLUE);
        nearer("blue accent", blue, BLUE, AMBER);
    }

    /** Spec 2: «Opzioni del pulsante Ganimede» (today «Altre opzioni: Pulsante Ganimede»); TalkBack reads it and the summary as today. */
    @Test public void buttonTitleIsGanimedeButtonOptionsInItalian() throws Exception {
        View button = open(AMBER);
        OptionsButtonKit.named(button, "Opzioni del pulsante Ganimede");
        assertEquals("TalkBack reads the title and the summary", "Opzioni del pulsante Ganimede. Icona · Gesti",
                String.valueOf(button.getContentDescription()));
    }

    /**
     * Spec 3: in the controls pinned under the preview with the hint, starting where the hint ends (as Customize's under its
     * tabs, no margin), whole on screen as the page opens, before any scroll; the switch is under it (today the row is in
     * the page that scrolls, under the switch), whole too: the preview gives it its room (defect D1, BricksTest.scrollFree).
     */
    @Test public void buttonIsPinnedRightUnderTheHintInViewAndTheSwitchUnderIt() throws Exception {
        View button = open(AMBER), hint = WidgetPanelKit.capture(R.id.button_hint), toggle = WidgetPanelKit.capture(R.id.settings_button_toggle);
        Rect b = WidgetPanelKit.bounds(button), h = WidgetPanelKit.bounds(hint), t = WidgetPanelKit.bounds(toggle);
        assertSame("the button is pinned with the hint, not in the page that scrolls: its parent " + button.getParent(), hint.getParent(), button.getParent());
        assertEquals("the button starts where the hint ends, no margin: hint " + h + ", button " + b, h.bottom, b.top);
        onView(withId(R.id.button_more)).check(matches(isCompletelyDisplayed()));
        assertTrue("the switch is under the button: button " + b + ", switch " + t, t.top >= b.bottom);
        onView(withId(R.id.settings_button_toggle)).check(matches(isCompletelyDisplayed()));
    }

    /** Spec 4: a tap on it, with no scroll, opens today's sheet: the button's icons, then its four gestures. */
    @Test public void buttonOpensTodaysSheetOfIconsAndGestures() throws Exception {
        open(AMBER);
        ButtonEditorKit.more();
        View sheet = WidgetPanelKit.capture(R.id.menu_sheet);
        for (int id : new int[]{R.id.settings_button_icon_title, R.id.settings_button_icons_1, R.id.settings_button_tap,
                R.id.settings_button_double, R.id.settings_button_triple, R.id.settings_button_long})
            assertEquals("today's row " + sheet.getResources().getResourceEntryName(id) + " is in the sheet, once", 1,
                    WidgetPanelKit.descendantsWithId(sheet, id).size());
    }

    /** The user's configuration with {@code accent}, Settings › Pulsante Ganimede as the user opens it, at rest: its options button. */
    private View open(int accent) throws InterruptedException {
        OptionsButtonKit.seed(ganimede, accent);
        ButtonEditorKit.open(ganimede);
        return WidgetPanelKit.capture(R.id.button_more);
    }
}
