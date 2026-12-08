package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * F12, notification badges on the home (was e2e/sections/09-notices.sh, its last three steps). The rules (what counts, the
 * sum, the cap) are core's BadgeTest; here the real cells' clipping, TalkBack's description, and a folder following the posts.
 * Each check of the shell steps, and the assertion that replaced it:
 * <pre>
 * A folder's badge is the sum of its apps' (Fixture + Clock); it drops when one is dismissed, none at zero   folderBadgeIsTheSumOfItsApps
 *   fixture app built and installed                                                tools/instrument.sh installs it
 *   (no count on Clock in the pop-up)                                              k read from the description of Clock's entry (by its key) in the folder's pop-up
 *   the folder counts Clock's k                                                    until the folder row is described “Somma, k notific…”
 *   two fixture posts: the folder says k+2                                         until “Somma, k+2 notific…”
 *   the folder's badge shows k+2                                                   a badge “k+2” on the home
 *   one dismissed: the folder drops to k+1                                         until “Somma, k+1 notific…”
 *   the home started again: the folder row still says k+1                          home recreated: until “Somma, k+1 notific…”
 *   nothing left: the folder has no count                                          fixture cancelled, Clock cleared: until described “Somma”
 * Two digits fit their pill and leave the name                                      twoDigitBadgeFitsItsPillAndLeavesTheName
 *   the text “12” is not wider than its pill, the pill is on the screen             the badge's line width, its bounds inside the window
 *   the pill does not cover the Fixture name                                        the row's name label and the pill do not intersect
 * The badge stays on one line at font scale 1.3 and icon size 20                    badgeStaysOnOneLineAtFontScale13
 *   one line, its text no taller than its pill                                      the badge's line count and layout height
 * </pre>
 * The shell waited for the app's “badges shown n” log line; here for the badges themselves.
 * Issue 161, the badge's look on the home (the rules: core's BadgeLookTest and BadgeBandsTest), read from the badge's own
 * state: its background a GradientDrawable (fill getColor(), corners getCornerRadii(), or getCornerRadius() when all are
 * one), its text colour getCurrentTextColor(). The user's setup has no badge setting saved (the defaults: round, colour by
 * count off since issue 230, Automatic bubble and text): homeBadgeOnTheUsersSetup; the chosen shape and colours: homeBadgeTakesTheChosenShapeAndColours.
 */
@RunWith(AndroidJUnit4.class)
public final class BadgeFlow {
    private static final String DESKCLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    private static final Pattern CLOCK_COUNT = Pattern.compile("Clock, ([0-9]+) notific.*");

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private ActivityScenario<Activity> scenario;
    private View homeView;

    @After public void clean() {
        if (scenario != null) scenario.close();
        Notifications.noClock();
        for (int id = 1; id <= 12; id++) Notifications.fixture("--ei id " + id + " --ez cancel true");
    }

    @Test
    public void twoDigitBadgeFitsItsPillAndLeavesTheName() {
        start(ganimede.seed().putString("fav", Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open"));
        for (int id = 1; id <= 12; id++) Notifications.fixture("--ei id " + id);
        TextView badge = awaitBadge("12");
        Rect pill = WidgetPanelKit.bounds(badge), window = WidgetPanelKit.bounds(badge.getRootView());
        assertTrue("the text “12” is wider than its pill: " + badge.getLayout().getLineWidth(0)
                        + " of " + badge.getWidth() + " px",
                badge.getLayout().getLineWidth(0) <= badge.getWidth());
        assertTrue("the pill " + pill + " leaves the screen " + window, window.contains(pill));
        onView(withId(R.id.favourite_row)).check((row, missing) -> {
            if (missing != null) throw missing;
            for (TextView name : WidgetPanelKit.<TextView>descendantsWithId(row, R.id.entry_label))
                assertTrue("the pill " + pill + " covers the name " + WidgetPanelKit.bounds(name),
                        !"Fixture".contentEquals(name.getText()) || !Rect.intersects(pill, WidgetPanelKit.bounds(name)));
        });
    }

    @Test
    public void badgeStaysOnOneLineAtFontScale13() {
        ganimede.fontScale(1.3f);
        start(ganimede.seed().putString("fav", Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open")
                .putInt("icon_size", 20));
        for (int id = 1; id <= 12; id++) Notifications.fixture("--ei id " + id);
        TextView badge = awaitBadge("12");
        assertEquals("the badge breaks into " + badge.getLineCount() + " lines", 1, badge.getLineCount());
        assertTrue("the text is " + badge.getLayout().getHeight() + " px tall in a pill of " + badge.getHeight(),
                badge.getLayout().getHeight() <= badge.getHeight());
    }

    @Test
    public void folderBadgeIsTheSumOfItsApps() {
        String fixture = Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open";
        start(ganimede.seed().putString("fav", "f:sum")
                .putString("folder:sum", "{\"name\":\"Somma\",\"where\":\"fav\",\"apps\":[\""
                        + fixture + "\",\"" + DESKCLOCK + "\"]}"));
        Notifications.timer();
        ViewConditionIdlingResource.await("Clock count reached the folder", homeView,
                view -> description(view.findViewById(R.id.folder_row)).matches("Somma, [0-9]+ notific.*"));

        onView(withId(R.id.folder_row)).perform(click());
        View popup = WidgetPanelKit.captureInDialog(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder pop-up focused", popup,
                view -> view.hasWindowFocus() && !WidgetPanelKit.descendantsWithId(view, R.id.folder_entry).isEmpty());
        int[] count = new int[1];
        onView(WidgetPanelKit.entry(R.id.folder_entry, DESKCLOCK)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).check((entry, missing) -> {
            if (missing != null) throw missing;
            Matcher match = CLOCK_COUNT.matcher(description(entry));
            assertTrue("no count on Clock in the pop-up: " + description(entry), match.matches());
            count[0] = Integer.parseInt(match.group(1));
        });
        pressBack();
        ViewConditionIdlingResource.await("folder pop-up closed", popup, view -> !view.isAttachedToWindow());
        onView(withId(R.id.folder_popup)).check(doesNotExist());
        WidgetPanelKit.awaitHomeFocus();

        says(count[0]);
        Notifications.fixture("--ei id 1");
        Notifications.fixture("--ei id 2");
        says(count[0] + 2);
        String shown = String.valueOf(count[0] + 2);
        TextView folderBadge = awaitBadge(shown);
        assertEquals("no badge “" + shown + "” on the folder", shown, folderBadge.getText().toString());
        Notifications.fixture("--ei id 2 --ez cancel true");
        says(count[0] + 1);

        scenario.recreate();
        homeView = WidgetPanelKit.awaitHomeFocus();
        says(count[0] + 1);
        Notifications.fixture("--ei id 1 --ez cancel true");
        Notifications.noClock();
        says(0);
    }

    /**
     * Issues 161 and 230, the user's setup (no badge setting saved): "Colore per numero di notifiche" is off by default, so 2
     * notifications are the Automatico bubble's red, round, black text.
     */
    @Test
    public void homeBadgeOnTheUsersSetupIsARedPillWithBlackText() {
        start(ganimede.seed().putString("fav", Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open"));
        Notifications.fixture("--ei id 1");
        Notifications.fixture("--ei id 2");
        TextView badge = awaitBadge("2");
        GradientDrawable bubble = bubble(badge);
        assertEquals("colour by count off by default: 2 notifications take the Automatico bubble red 0xFFF28F98, not the 1-3 band's green",
                Pictures.argb(0xFFF28F98), Pictures.argb(bubble.getColor().getDefaultColor()));
        assertEquals("Automatic text on that red: black, the one that reads at 4.5:1", Pictures.argb(0xFF000000), Pictures.argb(badge.getCurrentTextColor()));
        float half = badge.getHeight() / 2f;
        assertEquals("Tonda: every corner half the badge's height", java.util.Arrays.toString(new float[]{half, half, half, half, half, half, half, half}),
                java.util.Arrays.toString(corners(bubble)));
    }

    /** Issue 161: Goccia, the switch off, a blue bubble and white text chosen: the badge takes them all. */
    @Test
    public void homeBadgeTakesTheChosenShapeAndColours() {
        start(ganimede.seed().putString("fav", Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open")
                .putString("badge_shape", "teardrop").putBoolean("badge_by_count", false)
                .putInt("badge_bubble", 0xFF7FB3FF).putInt("badge_text", 0xFFFFFFFF));
        Notifications.fixture("--ei id 1");
        Notifications.fixture("--ei id 2");
        TextView badge = awaitBadge("2");
        GradientDrawable bubble = bubble(badge);
        assertEquals("the switch off: the chosen bubble colour, whatever the count", Pictures.argb(0xFF7FB3FF), Pictures.argb(bubble.getColor().getDefaultColor()));
        assertEquals("the chosen text colour, kept as it is", Pictures.argb(0xFFFFFFFF), Pictures.argb(badge.getCurrentTextColor()));
        float half = badge.getHeight() / 2f;
        assertEquals("Goccia, left to right: the top-right corner sharp, the others half the height",
                java.util.Arrays.toString(new float[]{half, half, 0, 0, half, half, half, half}), java.util.Arrays.toString(corners(bubble)));
    }

    private static GradientDrawable bubble(TextView badge) {
        assertTrue("the badge's background is a GradientDrawable: " + badge.getBackground(), badge.getBackground() instanceof GradientDrawable);
        return (GradientDrawable) badge.getBackground();
    }

    /** The corners as setCornerRadii takes them; one radius for all when only setCornerRadius was used. */
    private static float[] corners(GradientDrawable bubble) {
        float[] radii = bubble.getCornerRadii();
        if (radii != null) return radii;
        float r = bubble.getCornerRadius();
        return new float[]{r, r, r, r, r, r, r, r};
    }

    private void start(SharedPreferences.Editor prefs) {
        assertTrue(prefs.commit());
        Notifications.noClock();
        scenario = WidgetPanelKit.launchHome();
        homeView = WidgetPanelKit.capture(R.id.home_screen);
        Notifications.listenerOn();
        ViewConditionIdlingResource.await("notification listener binding", homeView,
                view -> NotifService.link.connected());
    }

    private TextView awaitBadge(String text) {
        TextView[] found = new TextView[1];
        ViewConditionIdlingResource.await("badge “" + text + "” on Home", homeView, view -> {
            for (TextView badge : WidgetPanelKit.<TextView>descendantsWithId(view, R.id.entry_badge))
                if (badge.isShown() && text.contentEquals(badge.getText())) {
                    found[0] = badge;
                    return true;
                }
            return false;
        });
        return found[0];
    }

    private void says(int count) {
        String expected = count == 0 ? "Somma" : "Somma, " + count + " notific.*";
        ViewConditionIdlingResource.await("folder description “" + expected + "”", homeView, view -> {
            View folder = view.findViewById(R.id.folder_row);
            return folder != null && folder.isShown() && description(folder).matches(expected);
        });
        onView(withId(R.id.folder_row)).check(matches(isDisplayed())).check((folder, missing) -> {
            if (missing != null) throw missing;
            assertTrue("folder is described " + description(folder) + ", expected “" + expected + "”",
                    description(folder).matches(expected));
        });
    }

    private static String description(View view) {
        return view == null || view.getContentDescription() == null ? "" : view.getContentDescription().toString();
    }
}
