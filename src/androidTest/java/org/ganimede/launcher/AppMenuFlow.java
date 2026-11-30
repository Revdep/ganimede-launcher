package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Set;

/**
 * F19, an app's menu and the hidden-apps round trip (was e2e/sections/12-folders-a.sh, its app-menu steps).
 * Each check of the shell steps, and the assertion that replaced it:
 * <pre>
 * App menu from the drawer (List): add to favourites                          drawerMenuAddsToFavourites
 *   sees “Aggiungi ai preferiti”                                              press(): the menu shows it, tapped
 *   Settings is in the favourites pref                                        awaitPref(fav, contains com.android.settings)
 *   the search is still open behind the menu                                  until the field's “sett” is shown again with the focus
 *   (Back closes the search)                                                  until no “sett”
 *   Settings appears on the home screen                                       until Settings seen on the home
 * App menu: Hide leaves the list, search finds it under Nascoste              hideLeavesTheListSearchFindsItUnderHidden
 *   visible app: no “Nascoste” section                                        Settings found, no Nascoste
 *   sees “Rimuovi dai preferiti” (then Nascondi)                              press(): the menu shows it; Nascondi tapped
 *   the search is still open behind the menu                                  until the menu is gone and “sett” shown with the focus
 *   after Hide a search shows the “Nascoste” section; it still finds Settings   search again: Nascoste and Settings seen
 *   after the home restarted the app is still hidden                          home launched again: Nascoste seen
 *   Settings left the home screen                                             search closed: Settings not seen on the home
 * App menu: Unhide from Settings                                              unhideFromSettings
 *   sees “Settings” (on the hidden apps page)                                 Settings displayed on App nascoste
 *   (Mostra di nuovo empties the page)                                        Mostra di nuovo doesNotExist after the tap
 *   after Unhide a search lists it normally                                   home launched again, search: Settings seen, no Nascoste
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30) // WindowInspector
public final class AppMenuFlow {
    private static final String SEED_FAV = "com.google.android.calendar/com.android.calendar.AllInOneActivity\n"
            + "com.google.android.deskclock/com.android.deskclock.DeskClock\n"
            + "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final Finger finger = new Finger();
    private final Home home = new Home(finger);

    @Test
    public void drawerMenuAddsToFavourites() throws Exception {
        ganimede.seed().commit();
        ganimede.launchHome();
        home.search("sett");
        Windows.until(() -> "the search does not list Settings", () -> seen("Settings"));
        home.hold(Windows.centreOf("Settings"), "Aggiungi ai preferiti");
        ganimede.awaitPref("fav", "a favourite com.android.settings", v -> v != null && v.toString().contains("com.android.settings"));
        searchStillOpen();
        finger.back(); // the menu took the keyboard down: one Back closes the search
        Windows.until(() -> "Back did not close the search", () -> Windows.text("sett") == null);
        Windows.until(() -> "no Settings on the home", () -> seen("Settings"));
    }

    @Test
    public void hideLeavesTheListSearchFindsItUnderHidden() throws Exception {
        ganimede.seed().putString("fav", SEED_FAV + "\n" + settings()).commit(); // Settings is a favourite, as after the test above
        ganimede.launchHome();
        home.search("sett");
        Windows.until(() -> "the search does not list Settings", () -> seen("Settings") && Windows.text("sett") != null);
        assertTrue("Settings listed as hidden before hiding", Windows.onMain(() -> !seen("Nascoste")));
        home.press(Windows.centreOf("Settings"), "Rimuovi dai preferiti");
        home.tapInPopup("Nascondi");
        Windows.until(() -> "the menu did not close", () -> Windows.popupWith("Rimuovi dai preferiti") == null);
        searchStillOpen();
        finger.back();
        Windows.until(() -> "Back did not close the search", () -> Windows.text("sett") == null);

        home.search("sett");
        Windows.until(() -> "after Hide no Nascoste section", () -> seen("Nascoste"));
        assertTrue("Settings not found in search once hidden", Windows.onMain(() -> seen("Settings")));
        ganimede.launchHome();
        home.search("sett");
        Windows.until(() -> "Hide was not saved (no Nascoste after the home restarted)", () -> seen("Nascoste"));
        ganimede.pressHome();
        Windows.until(() -> "the search did not close", () -> Windows.text("sett") == null);
        assertTrue("the hidden app is still on the home screen", Windows.onMain(() -> !seen("Settings")));
    }

    @Test
    public void unhideFromSettings() throws Exception {
        ganimede.seed().putStringSet("hidden", Set.of(settings())).commit();
        ganimede.launchHome();
        ganimede.awaitResumed(ganimede.settingsClass(), () -> {
            try {
                home.menu("Impostazioni Ganimede");
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        });
        Tap.text("App nascoste");
        onView(withText("Settings")).check(matches(isDisplayed()));
        Tap.text("Mostra di nuovo");
        onView(withText("Mostra di nuovo")).check(doesNotExist());

        ganimede.launchHome();
        home.search("sett");
        Windows.until(() -> "the search does not list Settings", () -> seen("Settings"));
        assertTrue("still under Nascoste after Unhide", Windows.onMain(() -> !seen("Nascoste")));
    }

    /** After the menu: the search's field still shows what was typed, and the home has the focus again. */
    private static void searchStillOpen() throws InterruptedException {
        Windows.until(() -> "the menu closed the search", () -> Windows.popupWith("Nascondi") == null
                && Windows.text("sett") != null && Windows.activityFocused());
    }

    private static void focused() throws InterruptedException {
        Windows.until(() -> "the home never got the window focus", Windows::activityFocused);
    }

    /** Main thread: a person sees this label on the home. */
    private static boolean seen(String text) {
        View w = Windows.activityWindow();
        return w != null && !Windows.seen(w, text).isEmpty();
    }

    /** Settings' key, as favourites and the hidden set store it: package/activity of its launcher entry. */
    private static String settings() {
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        for (ResolveInfo r : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
            if (r.activityInfo.packageName.equals("com.android.settings")) return r.activityInfo.packageName + "/" + r.activityInfo.name;
        throw new AssertionError("no launcher entry of com.android.settings");
    }
}
