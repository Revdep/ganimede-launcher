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
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Notification badges keep their geometry and folders expose the sum of their apps. */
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
        Rect pill = rect(badge), window = rect(badge.getRootView());
        assertTrue("the text “12” is wider than its pill: " + badge.getLayout().getLineWidth(0)
                        + " of " + badge.getWidth() + " px",
                badge.getLayout().getLineWidth(0) <= badge.getWidth());
        assertTrue("the pill " + pill + " leaves the screen " + window, window.contains(pill));
        onView(withId(R.id.favourite_row)).check((row, missing) -> {
            if (missing != null) throw missing;
            for (TextView name : BadgeFlow.<TextView>views(row, R.id.entry_label))
                assertTrue("the pill " + pill + " covers the name " + rect(name),
                        !"Fixture".contentEquals(name.getText()) || !Rect.intersects(pill, rect(name)));
        });
    }

    @Test
    public void badgeStaysOnOneLineAtFontScale13() {
        String scale = Shell.run("settings get system font_scale").trim();
        try {
            Shell.run("settings put system font_scale 1.3");
            start(ganimede.seed().putString("fav", Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open")
                    .putInt("icon_size", 20));
            for (int id = 1; id <= 12; id++) Notifications.fixture("--ei id " + id);
            TextView badge = awaitBadge("12");
            assertEquals("the badge breaks into " + badge.getLineCount() + " lines", 1, badge.getLineCount());
            assertTrue("the text is " + badge.getLayout().getHeight() + " px tall in a pill of " + badge.getHeight(),
                    badge.getLayout().getHeight() <= badge.getHeight());
        } finally {
            Shell.run(scale.equals("null") ? "settings delete system font_scale"
                    : "settings put system font_scale " + scale);
        }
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
                view -> view.hasWindowFocus() && view.findViewById(R.id.folder_clock_icon) != null);
        int[] count = new int[1];
        onView(withId(R.id.folder_clock_icon)).check((clock, missing) -> {
            if (missing != null) throw missing;
            View entry = entryOf(clock);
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

    private void start(SharedPreferences.Editor prefs) {
        assertTrue(prefs.commit());
        Notifications.noClock();
        scenario = WidgetPanelKit.launchHome();
        homeView = WidgetPanelKit.capture(R.id.home_screen);
        Notifications.listenerOn();
        ViewConditionIdlingResource.await("notification listener binding", homeView,
                view -> NotifService.connected);
    }

    private TextView awaitBadge(String text) {
        TextView[] found = new TextView[1];
        ViewConditionIdlingResource.await("badge “" + text + "” on Home", homeView, view -> {
            for (TextView badge : BadgeFlow.<TextView>views(view, R.id.entry_badge))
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

    private static View entryOf(View view) {
        for (View current = view; ; current = (View) current.getParent())
            if (current.getId() == R.id.folder_entry) return current;
    }

    private static Rect rect(View view) {
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        return new Rect(at[0], at[1], at[0] + view.getWidth(), at[1] + view.getHeight());
    }

    private static <T extends View> List<T> views(View root, int id) {
        List<T> found = new ArrayList<>();
        collect(root, id, found);
        return found;
    }

    @SuppressWarnings("unchecked")
    private static <T extends View> void collect(View view, int id, List<T> found) {
        if (view.getId() == id) found.add((T) view);
        if (view instanceof ViewGroup group)
            for (int i = 0; i < group.getChildCount(); i++) collect(group.getChildAt(i), id, found);
    }
}
