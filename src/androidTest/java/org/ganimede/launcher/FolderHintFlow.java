package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static org.junit.Assert.assertTrue;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;

import android.app.Activity;
import android.content.Intent;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Issue 112: the explanation of pop-up folders is in Customize > Folders, the one page about folders, and not in Calendar & productivity. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class FolderHintFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    private static ActivityScenario<Activity> settings() {
        return ActivityScenario.launch(new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity"));
    }

    /** Issue 201: Cartelle opens the folders' Fader sheet; the explanation goes with it, in the sheet. */
    @Test public void foldersSheetExplainsPopUpFolders() {
        try (ActivityScenario<Activity> s = FolderFaderKit.openGlobal()) {
            onView(withId(R.id.folder_hint)).perform(scrollTo()).check(matches(isDisplayed()));
            assertTrue("the explanation is in the folders' sheet", FolderFaderKit.root().findViewById(R.id.folder_hint) != null);
        }
    }

    @Test public void calendarPageDoesNotExplainPopUpFolders() {
        try (ActivityScenario<Activity> s = settings()) {
            onView(withId(R.id.settings_calendar)).perform(scrollTo(), click());
            onView(withId(R.id.settings_calendar)).check(doesNotExist()); // the settings home is gone: the page is open
            onView(withId(R.id.folder_hint)).check(doesNotExist());
        }
    }
}
