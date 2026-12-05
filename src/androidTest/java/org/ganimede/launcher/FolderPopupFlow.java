package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.FolderReorderFlow.inPopup;
import static org.hamcrest.Matchers.anything;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.view.View;
import android.widget.Adapter;
import android.widget.AdapterView;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * What changes an open folder pop-up, and what closes it (were steps of e2e/sections/12-folders-b.sh). Each check, and the
 * assertion that replaced it:
 * <pre>
 * Folders: an icon's menu in the pop-up takes it out with Rimuovi dalla cartella, an app or a pinned shortcut (082)
 *   the shortcut's menu has Rimuovi dalla cartella               removeFromFolderTakesOutAShortcutThenAnApp: the row tapped by id
 *   the shortcut is no longer stored                             until folder:sc lacks zz1
 *   the pop-up shows it gone, Clock still there                  until the open pop-up has no Zz Posta entry and has Clock's
 *   Clock's menu has Rimuovi dalla cartella                      the row tapped by id
 *   Clock is no longer stored                                    until folder:sc lacks deskclock (and the pop-up drops Clock)
 *   the icon picked from the in-folder menu is saved             anIconPickedFromTheEntryMenuIsDrawnByTheOpenPopUp: until icon:Calendar is stored
 *   the open pop-up draws the new icon                           the picker gone, the same pop-up's card built again, Calendar's icon drawn differently
 *   renamed from the in-folder menu: the open pop-up shows it    aRenameFromTheEntryMenuShowsInTheOpenPopUp: until rn:Calendar is
 *                                                                AgendaZz and the open pop-up's Calendar label says it
 * </pre>
 */
@RunWith(AndroidJUnit4.class)
public final class FolderPopupFlow {
    private static final String CALENDAR = "com.google.android.calendar/com.android.calendar.AllInOneActivity";
    private static final String CLOCK = "com.google.android.deskclock/com.android.deskclock.DeskClock";
    private static final String SHORTCUT = "s:org.ganimede.e2e|zz1|Zz Posta";
    /** Clock, a pinned shortcut and Calendar, the folder Scorciatoie on the favourites. */
    private static final String SC = "{\"name\":\"Scorciatoie\",\"where\":\"fav\",\"apps\":[\"" + CLOCK + "\",\"" + SHORTCUT
            + "\",\"" + CALENDAR + "\"]}";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void removeFromFolderTakesOutAShortcutThenAnApp() throws Exception {
        View popup = start(SHORTCUT);

        inPopup(SHORTCUT).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_remove_from_folder);
        ganimede.awaitPref("folder:sc", "the shortcut no longer stored", v -> v != null && !v.toString().contains("zz1"));
        ViewConditionIdlingResource.await("the pop-up shows the shortcut gone, Clock still there", popup, p -> p.hasWindowFocus()
                && entry(p, SHORTCUT) == null && entry(p, CLOCK) != null);
        inPopup(CLOCK).check(matches(isDisplayed()));

        inPopup(CLOCK).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_remove_from_folder);
        ganimede.awaitPref("folder:sc", "Clock no longer stored", v -> v != null && !v.toString().contains("deskclock"));
        ViewConditionIdlingResource.await("the pop-up shows Clock gone, Calendar still there", popup, p -> p.hasWindowFocus()
                && entry(p, CLOCK) == null && entry(p, CALENDAR) != null);
        inPopup(CALENDAR).check(matches(isDisplayed()));
    }

    @Test
    public void anIconPickedFromTheEntryMenuIsDrawnByTheOpenPopUp() throws Exception {
        View popup = start(CALENDAR);
        View card = popup.findViewById(R.id.folder_card);
        Bitmap before = calendarIcon(popup);

        inPopup(CALENDAR).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_app_icon);
        WidgetPanelKit.tapInSheet(R.id.menu_icon_builtin);
        // the search starts with the app's name: its first result, whichever icon the built-in set ranks first
        View grid = WidgetPanelKit.captureInDialog(R.id.icon_picker_grid);
        ViewConditionIdlingResource.await("the picker shows results for Calendar", grid, g -> {
            Adapter items = ((AdapterView<?>) g).getAdapter();
            return g.hasWindowFocus() && items != null && items.getCount() > 0;
        });
        onData(anything()).inAdapterView(withId(R.id.icon_picker_grid)).atPosition(0).perform(click());

        ganimede.awaitPref("icon:" + CALENDAR, "an icon saved for Calendar", v -> v != null);
        ViewConditionIdlingResource.await("the picker closed", grid, g -> !g.isAttachedToWindow());
        ViewConditionIdlingResource.await("the open pop-up built again", popup, p -> p.hasWindowFocus() && !card.isAttachedToWindow());
        assertNotEquals("the open pop-up still draws Calendar's old icon", 0, Pictures.diff(before, calendarIcon(popup)));
    }

    @Test
    public void aRenameFromTheEntryMenuShowsInTheOpenPopUp() throws Exception {
        View popup = start(CALENDAR);

        inPopup(CALENDAR).perform(longClick());
        WidgetPanelKit.tapInSheet(R.id.menu_rename);
        WidgetPanelKit.inFocusedDialog(R.id.ask_input).perform(replaceText("AgendaZz"));
        WidgetPanelKit.tapInSheet(R.id.ask_positive);

        ganimede.awaitPref("rn:" + CALENDAR, "AgendaZz");
        ViewConditionIdlingResource.await("the open pop-up shows AgendaZz", popup, p -> {
            View calendar = entry(p, CALENDAR);
            TextView label = calendar == null ? null : calendar.findViewById(R.id.entry_label);
            return p.hasWindowFocus() && label != null && "AgendaZz".contentEquals(label.getText());
        });
    }

    /** The Home with folder Scorciatoie on the favourites, its pop-up open with {@code key} shown. */
    private View start(String key) throws InterruptedException {
        assertTrue(ganimede.seed().putString("folder:sc", SC).putString("fav", "f:sc").commit());
        ganimede.launchHome();
        return FolderReorderFlow.open(key);
    }

    private static View entry(View popup, String key) {
        return WidgetPanelKit.entryIn(popup, R.id.folder_entry, key);
    }

    /** Calendar's icon in the pop-up, drawn once it shows its final picture. */
    private static Bitmap calendarIcon(View popup) {
        ViewConditionIdlingResource.await("Calendar's icon in the pop-up is final", popup, p -> {
            View calendar = entry(p, CALENDAR);
            return calendar != null && Pictures.settled(calendar.findViewById(R.id.entry_icon), true);
        });
        Bitmap[] drawn = new Bitmap[1];
        inPopup(CALENDAR).check((calendar, missing) -> {
            if (missing != null) throw missing;
            drawn[0] = Pictures.draw(calendar.findViewById(R.id.entry_icon));
        });
        return drawn[0];
    }
}
