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
import android.view.ViewGroup;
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
 * Issue 162, the wiring: a folder pop-up on a light pastel card with a light accent draws its Edit link and its badges in an
 * accent readable on that card (4.5:1, core's ColorsTest), keeps it when a notification arrives while it is open, and the home
 * keeps the raw accent once it is closed. Colours are read from the views, never from pixels.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class FolderAccentFlow {
    private static final int SKY = 0xFF8AB4F8, LAVENDER = 0xFFB9A8F5;
    private static final String FIXTURE = Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open";
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> home;

    @After public void cleanUp() {
        for (int id = 1; id <= 2; id++) Notifications.fixture("--ei id " + id + " --ez cancel true");
        if (home != null) home.close();
    }

    @Test public void popupAccentReadsOnTheCardAndTheHomeKeepsItsOwn() throws Exception {
        ganimede.seed().putInt("accent", SKY).putString("fav", "f:acc")
                .putString("folder:acc", "{\"name\":\"Acc\",\"where\":\"fav\",\"bg\":" + LAVENDER + ",\"alpha\":100,\"apps\":[\"" + FIXTURE + "\"]}").commit();
        Notifications.listenerOn();
        home = WidgetPanelKit.launchHome();
        onView(withId(R.id.folder_row)).perform(click());
        View popup = WidgetPanelKit.capture(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder opened", popup, v -> v.hasWindowFocus() && v.getScaleX() == 1 && v.getScaleY() == 1);
        View card = WidgetPanelKit.capture(R.id.folder_card);
        int cardColour = ((GradientDrawable) card.getBackground()).getColor().getDefaultColor() | 0xFF000000;
        assertEquals("the pop-up is on the pastel card", LAVENDER, cardColour);

        TextView edit = (TextView) ((ViewGroup) card).getChildAt(((ViewGroup) card).getChildCount() - 1); // the last row: Edit pop-up
        assertReadable("the Edit link", edit.getCurrentTextColor(), cardColour);

        Notifications.fixture("--ei id 1");
        awaitBadge(card, "1");
        assertReadable("the badge when the first notification arrives", badgeColour(card), cardColour);
        Notifications.fixture("--ei id 2");
        awaitBadge(card, "2");
        assertReadable("the badge after a second refresh", badgeColour(card), cardColour);
        assertReadable("the Edit link after the refresh", edit.getCurrentTextColor(), cardColour);

        pressBack();
        ViewConditionIdlingResource.await("folder closed", popup, v -> !v.isAttachedToWindow());
        View homeScreen = WidgetPanelKit.capture(R.id.home_screen);
        ViewConditionIdlingResource.await("the home's folder says 2", homeScreen, v -> !homeBadges(v).isEmpty());
        assertEquals("the home keeps the raw accent", SKY, badgeColour(homeScreen));
    }

    private static void awaitBadge(View card, String count) {
        ViewConditionIdlingResource.await("a badge “" + count + "” in the pop-up", card, v -> {
            for (View b : WidgetPanelKit.descendantsWithId(v, R.id.entry_badge)) if (count.contentEquals(((TextView) b).getText())) return true;
            return false;
        });
    }

    private static List<View> homeBadges(View home) { return WidgetPanelKit.descendantsWithId(home, R.id.entry_badge); }

    private static int badgeColour(View in) {
        return ((GradientDrawable) WidgetPanelKit.descendantsWithId(in, R.id.entry_badge).get(0).getBackground()).getColor().getDefaultColor();
    }

    private static void assertReadable(String what, int colour, int card) {
        assertTrue(what + " " + Integer.toHexString(colour) + " on the card " + Integer.toHexString(card) + ": " + Colors.contrast(colour, card) + ":1, 4.5 needed",
                Colors.contrast(colour, card) >= 4.5);
    }
}
