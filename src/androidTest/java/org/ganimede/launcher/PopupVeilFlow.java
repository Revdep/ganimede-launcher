package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.Morph;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Issue 221, Atteso 2: a pop-up's dim is a view of the pop-up's own window (popup_dim), not a drawable on the Home's, so the
 * Home draws nothing while it fades. Open, it has the alpha Morph.dim gives an open pop-up; Back takes it away with the pop-up.
 * The test configuration of rule 25: a folder of three apps on the favourites, "Sfocatura" on at 50, dim 40, blur_home 30,
 * dim_home 20. That the Home window gets no draw per frame is not something Espresso sees: dumpsys gfxinfo, on the phone.
 */
@RunWith(AndroidJUnit4.class)
public final class PopupVeilFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity";
    private static final String CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    private static final String CONTACTS = "com.google.android.contacts/com.android.contacts.activities.PeopleActivity";
    private static final String WORK = "{\"name\":\"work\",\"where\":\"fav\",\"apps\":[\"" + CALENDAR + "\",\"" + CLOCK + "\",\"" + CONTACTS + "\"]}";

    private static final float OPEN = Morph.dim(1) / 255f;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void theDimIsAViewOfThePopUpsWindowAndGoesWithIt() throws Exception {
        View popup = openFolder();
        View dim = WidgetPanelKit.captureInDialog(R.id.popup_dim);
        assertEquals("the dim is not in the pop-up's window", popup.getRootView(), dim.getRootView());
        onView(withId(R.id.popup_dim)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).check(matches(isDisplayed()))
                .check((v, missing) -> {
                    if (missing != null) throw missing;
                    assertEquals("the open pop-up's dim alpha", OPEN, v.getAlpha(), 0f);
                });

        pressBack();
        ViewConditionIdlingResource.await("Back closed the pop-up and its dim", dim, v -> !v.isAttachedToWindow());
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.popup_dim)).check(doesNotExist());
    }

    /**
     * Lot-perf2, defects 4 and 1: the folder's "Modifica" closes the folder under the menu it opens (Folders: dismiss, then menu).
     * While both are up, the menu's dim hangs in the folder's window, under the folder's card; once the folder is gone, in the
     * menu's own window, all there. The folder's window goes only after the menu's has delivered a frame with that dim: no frame
     * shows it doubled or missing. The frame-commit callback that tells is Android 10's (API 29); below, the next frame does.
     */
    @Test
    @SdkSuppress(minSdkVersion = 29)
    public void theFolderAndMenuDimsHangInTheFolderWindowThenMoveToTheMenus() throws Exception {
        View popup = openFolder();
        View folderDim = WidgetPanelKit.captureInDialog(R.id.popup_dim);
        AtomicReference<View> menuDim = new AtomicReference<>();
        AtomicBoolean committed = new AtomicBoolean(), committedAtFolderGone = new AtomicBoolean();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            ViewGroup content = popup.getRootView().findViewById(android.R.id.content);
            content.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
                @Override
                public void onChildViewAdded(View parent, View child) {
                    if (child.getId() != R.id.popup_dim || child == folderDim) return;
                    menuDim.set(child);
                    child.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                        @Override
                        public void onViewAttachedToWindow(View v) {
                            if (v.getRootView() != popup.getRootView()) // moved into the menu's window: its next frame shows it
                                v.getViewTreeObserver().registerFrameCommitCallback(() -> committed.set(true));
                        }

                        @Override
                        public void onViewDetachedFromWindow(View v) {}
                    });
                }

                @Override
                public void onChildViewRemoved(View parent, View child) {}
            });
            popup.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View v) {}

                @Override
                public void onViewDetachedFromWindow(View v) {
                    committedAtFolderGone.set(committed.get());
                }
            });
        });

        onView(withId(R.id.folder_edit)).inRoot(WidgetPanelKit.dialogWith(R.id.folder_popup)).perform(click());
        ViewConditionIdlingResource.await("the folder closed", popup, v -> !v.isAttachedToWindow());
        View menu = WidgetPanelKit.awaitSheet(R.id.menu_sheet);

        assertNotNull("the menu's dim was not hung in the folder's window, under its card", menuDim.get());
        assertEquals("the folder closed, the menu's dim is not in the menu's window", menu.getRootView(), menuDim.get().getRootView());
        onView(withId(R.id.popup_dim)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).check(matches(isDisplayed()))
                .check((v, missing) -> {
                    if (missing != null) throw missing;
                    assertEquals("the open menu's dim alpha", OPEN, v.getAlpha(), 0f);
                });
        assertTrue("the folder's window went before the menu's delivered a frame with the dim: for a frame it was doubled or missing",
                committedAtFolderGone.get());
    }

    /** The test configuration of rule 25, the Home, and the folder pop-up open, its dim all there. */
    private View openFolder() throws Exception {
        assertTrue(ganimede.seed().putString("folder:work", WORK).putString("fav", "f:work\n" + CALENDAR)
                .putBoolean("blur_on", true).putInt("blur", 50).putInt("dim", 40).putInt("blur_home", 30).putInt("dim_home", 20)
                .commit());
        ganimede.launchHome();
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.folder_row)).perform(click());
        View popup = WidgetPanelKit.captureInDialog(R.id.folder_popup);
        View dim = WidgetPanelKit.captureInDialog(R.id.popup_dim);
        ViewConditionIdlingResource.await("the folder pop-up open, its dim all there", dim, v -> popup.hasWindowFocus() && v.getAlpha() == OPEN);
        return popup;
    }
}
