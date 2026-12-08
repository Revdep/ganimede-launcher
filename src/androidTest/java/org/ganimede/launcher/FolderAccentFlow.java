package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.ganimede.launcher.core.Colors;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

/**
 * Issue 162, the wiring: a folder pop-up on a light pastel card with a light accent draws its Edit link in an accent readable
 * on that card (4.5:1, core's ColorsTest) and keeps it when a notification arrives while it is open. Issue 161 (Specifica
 * approvata, "fill no longer takes the accent"): the badges are not in the accent any more, in the pop-up or on the home: they
 * take BadgeLook.fill(count): with "Colore per numero di notifiche" on (seeded: off by default since issue 230) the 1-3 band's green
 * 0xFF8AD5A3, and textOn(fill), black on it.
 * Colours are read from the views, never from pixels.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class FolderAccentFlow {
    private static final int SKY = 0xFF8AB4F8, LAVENDER = 0xFFB9A8F5, GREEN = 0xFF8AD5A3;
    private static final String FIXTURE = Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open";
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home;

    @After public void cleanUp() {
        for (int id = 1; id <= 2; id++) Notifications.fixture("--ei id " + id + " --ez cancel true");
        if (home != null) home.close();
    }

    @Test public void popupEditLinkReadsOnTheCardAndBadgesTakeTheirBandColour() throws Exception {
        ganimede.seed().putInt("accent", SKY).putBoolean("badge_by_count", true).putString("fav", "f:acc")
                .putString("folder:acc", "{\"name\":\"Acc\",\"where\":\"fav\",\"bg\":" + LAVENDER + ",\"alpha\":100,\"apps\":[\"" + FIXTURE + "\"]}").commit();
        Notifications.listenerOn();
        home = WidgetPanelKit.launchHome();
        onView(withId(R.id.folder_row)).perform(click());
        View popup = WidgetPanelKit.capture(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder opened", popup, v -> v.hasWindowFocus() && v.getScaleX() == 1 && v.getScaleY() == 1);
        View card = WidgetPanelKit.capture(R.id.folder_card);
        int cardColour = ((GradientDrawable) card.getBackground()).getColor().getDefaultColor() | 0xFF000000;
        assertEquals("the pop-up is on the pastel card", LAVENDER, cardColour);

        TextView edit = (TextView) WidgetPanelKit.capture(R.id.folder_edit);
        assertReadable("the Edit link", edit.getCurrentTextColor(), cardColour);

        Notifications.fixture("--ei id 1");
        awaitBadge(card, "1");
        assertBand("the pop-up's badge when the first notification arrives", card);
        Notifications.fixture("--ei id 2");
        awaitBadge(card, "2");
        assertBand("the pop-up's badge after a second refresh", card);
        assertReadable("the Edit link after the refresh", edit.getCurrentTextColor(), cardColour);

        pressBack();
        ViewConditionIdlingResource.await("folder closed", popup, v -> !v.isAttachedToWindow());
        View homeScreen = WidgetPanelKit.capture(R.id.home_screen);
        ViewConditionIdlingResource.await("the home's folder says 2", homeScreen, v -> !homeBadges(v).isEmpty());
        assertBand("the home's badge, the same look as the pop-up's", homeScreen);
    }

    private static void awaitBadge(View card, String count) {
        ViewConditionIdlingResource.await("a badge “" + count + "” in the pop-up", card, v -> {
            for (View b : WidgetPanelKit.descendantsWithId(v, R.id.entry_badge)) if (count.contentEquals(((TextView) b).getText())) return true;
            return false;
        });
    }

    private static List<View> homeBadges(View home) { return WidgetPanelKit.descendantsWithId(home, R.id.entry_badge); }

    /** The first badge in {@code in}: 1 or 2 notifications, the 1-3 band's green, black text (issue 161), not the accent. */
    private static void assertBand(String what, View in) {
        TextView badge = (TextView) WidgetPanelKit.descendantsWithId(in, R.id.entry_badge).get(0);
        assertEquals(what + ": the 1-3 band's green", Pictures.argb(GREEN), Pictures.argb(((GradientDrawable) badge.getBackground()).getColor().getDefaultColor()));
        assertEquals(what + ": Automatic text on it, black", Pictures.argb(0xFF000000), Pictures.argb(badge.getCurrentTextColor()));
    }

    private static void assertReadable(String what, int colour, int card) {
        assertTrue(what + " " + Integer.toHexString(colour) + " on the card " + Integer.toHexString(card) + ": " + Colors.contrast(colour, card) + ":1, 4.5 needed",
                Colors.contrast(colour, card) >= 4.5);
    }
}
