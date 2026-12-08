package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.SizeF;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.action.GeneralLocation;
import androidx.test.espresso.action.GeneralSwipeAction;
import androidx.test.espresso.action.Press;
import androidx.test.espresso.action.Swipe;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;

import org.ganimede.launcher.core.FolderLook;
import org.ganimede.launcher.core.Preferences;
import org.ganimede.launcher.core.WidgetPages;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;

/** #153–157, RED phase. Orchestrator clears the app between tests (build.gradle / tools/instrument.sh). */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 31) // OPTION_APPWIDGET_SIZES is the provider contract checked here.
public final class WidgetPanel2Flow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final WidgetPanelKit kit = new WidgetPanelKit();
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private ActivityScenario<Activity> home, settings;

    @After public void closeActivitiesAndWidgets() {
        if (settings != null) settings.close();
        if (home != null) home.close();
        kit.close();
    }

    @Test public void automaticPanelUsesWhiteInALightTheme() {
        assertAutomaticBackground(false, false);
    }

    @Test public void automaticPanelUsesAmoledInADarkTheme() {
        assertAutomaticBackground(true, false);
    }

    @Test public void automaticFolderUsesWhiteInALightTheme() {
        assertAutomaticBackground(false, true);
    }

    @Test public void automaticFolderUsesAmoledInADarkTheme() {
        assertAutomaticBackground(true, true);
    }

    private void assertAutomaticBackground(boolean dark, boolean folder) {
        ganimede.night(dark);
        ganimede.seed().putString("fav", "f:colour").putString("fab_tap", "widgets")
                .putString("folder:colour", "{\"name\":\"Colour\",\"where\":\"fav\",\"apps\":[]}")
                .putInt(WidgetPages.BACKGROUND_KEY, 0).putInt(WidgetPages.ALPHA_KEY, 100)
                .putInt(FolderLook.BACKGROUND_KEY, 0).putInt(FolderLook.ALPHA_KEY, 100).commit();
        home = WidgetPanelKit.launchHome();
        View homeView = WidgetPanelKit.capture(R.id.home_screen);
        ViewConditionIdlingResource.await("Home received the pinned theme", homeView,
                v -> (v.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                        == (dark ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO));
        int color = dark ? 0xFF000000 : 0xFFFFFFFF;
        if (folder) {
            onView(withId(R.id.folder_row)).perform(click());
            View card = WidgetPanelKit.capture(R.id.folder_card);
            ViewConditionIdlingResource.await("folder card laid out", card, v -> v.isShown() && v.getWidth() > 0);
            assertBackgroundColor(R.id.folder_card, color);
        } else {
            onView(withId(R.id.ganimede_button)).perform(click());
            View panel = WidgetPanelKit.awaitPanel();
            onView(withId(R.id.widget_panel_settings)).perform(click());
            onView(withId(R.id.folder_background_automatic)).perform(scrollTo(), click());
            assertEquals("Automatic is saved as 0", 0, ganimede.prefs().getInt(WidgetPages.BACKGROUND_KEY, -1));
            WidgetPanelKit.backFromDialog(R.id.widget_panel_look, panel);
            assertBackgroundColor(R.id.widget_panel_page, color);
        }
    }

    @Test public void backgroundChoicesAreAutomaticWhiteAmoledDarkBlueThenThemeColours() {
        ganimede.seed().putString("fav", "").commit();
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();
        onView(withId(R.id.widget_panel_settings)).perform(click());
        onView(withId(R.id.folder_background_automatic)).check((tile, missing) -> {
            if (missing != null) throw missing;
            ViewGroup strip = (ViewGroup) tile.getParent();
            int[] ids = {R.id.folder_background_automatic, R.id.folder_background_white,
                    R.id.folder_background_amoled, R.id.folder_background_dark_blue};
            String[] names = {"Automatico", "Bianco", "Nero AMOLED", "Blu scuro"};
            assertTrue("theme colours follow the four leading choices", strip.getChildCount() > ids.length);
            for (int i = 0; i < ids.length; i++) {
                View choice = strip.getChildAt(i);
                assertEquals("choice position " + i, ids[i], choice.getId());
                assertEquals("TalkBack name at position " + i, names[i], String.valueOf(choice.getContentDescription()));
                if (i > 0) assertTrue("choices follow their visual order",
                        strip.getChildAt(i - 1).getRight() <= choice.getLeft());
            }
        });
    }

    @Test public void choosingWhiteByIdSavesAndKeepsPureWhiteOnThePanel() {
        chooseBackground(R.id.folder_background_white, 0xFFFFFFFF, "Bianco", 1);
    }

    @Test public void theThemeLightColourHasADistinctNameAndKeepsItsSavedValue() {
        ganimede.seed().putString("fav", "").commit();
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();
        onView(withId(R.id.widget_panel_settings)).perform(click());
        onView(withId(R.id.folder_background_theme_light)).perform(scrollTo(), click()).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the theme light colour is distinct from Bianco", "Grigio chiaro", String.valueOf(view.getContentDescription()));
            assertEquals("renaming never changes the saved colour", 0xFFF0F0F0,
                    ganimede.prefs().getInt(WidgetPages.BACKGROUND_KEY, 0));
        });
    }

    @Test public void aDisabledPanelDoesNotOfferTheHomeTalkBackWidgetsAction() {
        ganimede.seed().putBoolean(Preferences.WIDGET_PANEL_KEY, false).commit();
        home = WidgetPanelKit.launchHome();
        onView(withId(R.id.home_screen)).check((view, missing) -> {
            if (missing != null) throw missing;
            for (AccessibilityNodeInfo.AccessibilityAction action : view.createAccessibilityNodeInfo().getActionList())
                assertTrue("disabled widgets action must not be offered", action.getId() != R.id.action_widgets);
        });
    }

    @Test public void theEnabledWidgetCategoryUsesAttivoToMatchDisattivato() {
        ganimede.seed().putBoolean(Preferences.WIDGET_PANEL_KEY, true).commit();
        openSettings(false);
        onView(withId(R.id.settings_widgets)).perform(scrollTo()).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("symmetric enabled/disabled wording", "Widget. Attivo", String.valueOf(view.getContentDescription()));
        });
    }

    @Test public void choosingNeroAmoledByIdSetsAndKeepsPureBlackOnThePanel() {
        chooseBackground(R.id.folder_background_amoled, 0xFF000000, "Nero AMOLED", 2);
    }

    @Test public void choosingDarkBlueByIdSavesAndKeepsTheFormerAutomaticColour() {
        chooseBackground(R.id.folder_background_dark_blue, 0xFF201A33, "Blu scuro", 3);
    }

    private void chooseBackground(int tileId, int color, String accessibleName, int position) {
        ganimede.seed().putString("fav", "").putInt(WidgetPages.BACKGROUND_KEY, 0)
                .putInt(WidgetPages.ALPHA_KEY, 100).commit();
        home = WidgetPanelKit.launchHome();
        View panel = WidgetPanelKit.openFromEmptyHome();
        onView(withId(R.id.widget_panel_settings)).perform(click());
        // scrollTo handles the real horizontal colour strip, without a screen coordinate or a text lookup.
        onView(withId(tileId)).perform(scrollTo(), click());
        onView(withId(tileId)).check((tile, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the background choice's TalkBack name", accessibleName, String.valueOf(tile.getContentDescription()));
            assertEquals("the background choice's position", position, ((ViewGroup) tile.getParent()).indexOfChild(tile));
            AccessibilityNodeInfo node = tile.createAccessibilityNodeInfo();
            assertTrue("the chosen colour is checked", node.isCheckable() && node.isChecked());
        });
        assertEquals("the explicit colour is saved", color, ganimede.prefs().getInt(WidgetPages.BACKGROUND_KEY, 0));
        WidgetPanelKit.backFromDialog(R.id.widget_panel_look, panel);
        assertBackgroundColor(R.id.widget_panel_page, color);
        pressBack(); // panel
        ViewConditionIdlingResource.await("panel closed before reopening", panel, v -> !v.isAttachedToWindow());
        WidgetPanelKit.openFromEmptyHome();
        assertBackgroundColor(R.id.widget_panel_page, color);
    }

    private static void assertBackgroundColor(int viewId, int expected) {
        onView(withId(viewId)).check((page, missing) -> {
            if (missing != null) throw missing;
            assertTrue("the view owns its background", page.getBackground() instanceof GradientDrawable);
            GradientDrawable background = (GradientDrawable) page.getBackground();
            assertNotNull("background colour", background.getColor());
            assertEquals("the view's actual colour, including opacity", expected, background.getColor().getDefaultColor());
        });
    }

    @Test public void hostFillsThePageWithOneEightDpInsetAndReportsItsActualSizeToTheProvider() {
        int id = openWideWidget();
        assertHostFillsPage(id);
        assertProviderReceivesHostSize(id);
    }

    @Test public void aProviderWiderThanThePageKeepsItsNaturalHeightAndAllChildrenInsideTheHost() throws Exception {
        int id = openWideWidget();
        AppWidgetHostView host = host(id);
        int remoteId = app.getPackageManager().getResourcesForApplication("org.ganimede.fixture")
                .getIdentifier("wide_widget_content", "id", "org.ganimede.fixture");
        assertTrue("the real fixture content has an id", remoteId != 0);
        ViewConditionIdlingResource.await("the provider's RemoteViews are laid out", host,
                v -> v.findViewById(remoteId) != null && v.findViewById(remoteId).getHeight() > 0);
        onView(withId(R.id.widget_panel_content)).check((content, missing) -> {
            if (missing != null) throw missing;
            AppWidgetProviderInfo info = host.getAppWidgetInfo();
            Rect padding = AppWidgetHostView.getDefaultPaddingForWidget(app, info.provider, null);
            float density = content.getResources().getDisplayMetrics().density;
            int portraitCell = Math.max(1, Math.round(content.getResources().getConfiguration().smallestScreenWidthDp * density) / 4);
            int naturalWidth = Math.max(info.minWidth, info.targetCellWidth * portraitCell) + padding.left + padding.right;
            int naturalHeight = Math.max(info.minHeight, info.targetCellHeight * portraitCell) + padding.top + padding.bottom;
            assertTrue("fixture provider is wider than the useful page", naturalWidth > content.getWidth() - 2 * Math.round(8 * density));
            assertTrue("fixture natural height fits page capacity", naturalHeight <= content.getHeight());
            Rect actual = WidgetPanelKit.bounds(host);
            assertTrue("width must not reduce natural height: host " + actual + ", natural height " + naturalHeight,
                    actual.height() >= naturalHeight);
            for (View child : WidgetPanelKit.descendants(host, View.class))
                if (child != host && child.isShown()) assertTrue("RemoteViews child extends outside host: " + WidgetPanelKit.bounds(child),
                        actual.contains(WidgetPanelKit.bounds(child)));
        });
        assertHostFillsPage(id); // the #154 width contract applies to the same natural-height host
        assertProviderReceivesHostSize(id);
    }

    private int openWideWidget() {
        ComponentName component = new ComponentName("org.ganimede.fixture", "org.ganimede.fixture.WideWidget");
        AppWidgetProviderInfo provider = null;
        for (AppWidgetProviderInfo info : AppWidgetManager.getInstance(app).getInstalledProviders())
            if (component.equals(info.provider)) provider = info;
        assertNotNull("install the e2e fixture APK containing WideWidget", provider);
        int id = kit.bind(provider, 1).get(0);
        ganimede.seed().putString("fav", "").putString("stack", String.valueOf(id)).commit(); // no chosen height
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();
        return id;
    }

    private static void assertHostFillsPage(int id) {
        AppWidgetHostView host = host(id);
        onView(withId(R.id.widget_panel_content)).check((view, missing) -> {
            if (missing != null) throw missing;
            int inset = Math.round(8 * view.getResources().getDisplayMetrics().density);
            Rect pageBounds = WidgetPanelKit.bounds(view), hostBounds = WidgetPanelKit.bounds(host);
            assertEquals("only one launcher inset on the left", pageBounds.left + inset, hostBounds.left);
            assertEquals("only one launcher inset on the right", pageBounds.right - inset, hostBounds.right);
            assertEquals("the host fills the useful page width", view.getWidth() - 2 * inset, host.getWidth());
        });
    }

    private void assertProviderReceivesHostSize(int id) {
        View content = WidgetPanelKit.capture(R.id.widget_panel_content);
        AppWidgetHostView host = host(id);
        AppWidgetManager manager = AppWidgetManager.getInstance(app);
        Rect padding = AppWidgetHostView.getDefaultPaddingForWidget(app, host.getAppWidgetInfo().provider, null);
        float density = content.getResources().getDisplayMetrics().density;
        // updateAppWidgetSize(SizeF) receives full host bounds; Android subtracts this padding exactly once.
        SizeF expected = new SizeF((host.getWidth() - padding.left - padding.right) / density,
                (host.getHeight() - padding.top - padding.bottom) / density);
        WidgetPanelKit.awaitOrFail("provider received the laid-out host size", content,
                v -> List.of(expected).equals(providerSizes(manager, id)),
                v -> "host " + WidgetPanelKit.bounds(host) + ", padding " + padding
                        + ", expected dp " + expected + ", received " + providerSizes(manager, id));
        onView(WidgetPanelKit.widget(id)).check((view, missing) -> {
            if (missing != null) throw missing;
            Bundle options = manager.getAppWidgetOptions(id);
            assertEquals("provider size list", List.of(expected), providerSizes(manager, id));
            assertEquals("provider minimum width", (int) expected.getWidth(), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH));
            assertEquals("provider maximum width", (int) expected.getWidth(), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH));
            assertEquals("provider minimum height", (int) expected.getHeight(), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT));
            assertEquals("provider maximum height", (int) expected.getHeight(), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT));
        });
    }

    private static ArrayList<SizeF> providerSizes(AppWidgetManager manager, int id) {
        return manager.getAppWidgetOptions(id).getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
    }

    @Test public void talkBackMoveDownAndUpSaveTheStackAndReorderTheRealBounds() {
        List<Integer> ids = openTwoWidgets();
        int first = ids.get(0), second = ids.get(1);
        onView(WidgetPanelKit.cell(first)).perform(WidgetPanelKit.accessibility(R.id.action_move_down));
        View carousel = WidgetPanelKit.capture(R.id.widget_panel_carousel);
        WidgetPanelKit.awaitOrFail("TalkBack moved the first widget down", carousel,
                v -> (second + ":160," + first + ":112").equals(ganimede.prefs().getString("stack", null))
                        && secondIsAboveFirst(v, first, second), v -> ganimede.prefs().getString("stack", null));
        onView(WidgetPanelKit.cell(first)).perform(WidgetPanelKit.accessibility(R.id.action_move_up));
        WidgetPanelKit.awaitOrFail("TalkBack moved it back up", carousel,
                v -> (first + ":112," + second + ":160").equals(ganimede.prefs().getString("stack", null))
                        && secondIsAboveFirst(v, second, first), v -> ganimede.prefs().getString("stack", null));
        onView(WidgetPanelKit.widget(first)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("TalkBack preserved the chosen height", Math.round(112 * view.getResources().getDisplayMetrics().density), view.getHeight());
        });
    }

    /** Lot 237 defect 4: on a page, "Move up" only below its first widget, "Move down" only above its last one. */
    @Test public void talkBackOffersNoMoveUpOnTheTopWidgetNorMoveDownOnTheBottomOne() {
        List<Integer> ids = openTwoWidgets();
        List<Integer> top = WidgetPanelKit.actions(WidgetPanelKit.cell(ids.get(0))), bottom = WidgetPanelKit.actions(WidgetPanelKit.cell(ids.get(1)));
        assertTrue("the top widget offers Move up", !top.contains(R.id.action_move_up));
        assertTrue("the top widget lost Move down", top.contains(R.id.action_move_down));
        assertTrue("the bottom widget offers Move down", !bottom.contains(R.id.action_move_down));
        assertTrue("the bottom widget lost Move up", bottom.contains(R.id.action_move_up));
    }

    @Test public void draggingTheFirstWidgetBelowTheSecondSavesTheOrderAndSwapsTheirBounds() {
        List<Integer> ids = openTwoWidgets();
        int first = ids.get(0), second = ids.get(1);
        Rect beforeFirst = WidgetPanelKit.bounds(host(first)), beforeSecond = WidgetPanelKit.bounds(host(second));
        assertTrue("fixture: both widgets are on the same page in the initial order", beforeFirst.bottom <= beforeSecond.top);
        onView(WidgetPanelKit.widget(first)).perform(longClick());
        View carousel = WidgetPanelKit.capture(R.id.widget_panel_carousel);
        ViewConditionIdlingResource.await("first widget is being edited", carousel,
                v -> v.findViewById(R.id.widget_panel_remove) != null);
        View target = host(second);
        onView(WidgetPanelKit.widget(first)).perform(new GeneralSwipeAction(Swipe.SLOW, GeneralLocation.CENTER,
                v -> GeneralLocation.BOTTOM_CENTER.calculateCoordinates(target), Press.FINGER));
        String reordered = second + ":160," + first + ":112";
        WidgetPanelKit.awaitOrFail("drop saves the reordered stack and lays it out", carousel,
                v -> reordered.equals(ganimede.prefs().getString("stack", null)) && secondIsAboveFirst(v, first, second),
                v -> "stack " + ganimede.prefs().getString("stack", null));
        onView(WidgetPanelKit.widget(second)).check((view, missing) -> {
            if (missing != null) throw missing;
            Rect after = WidgetPanelKit.bounds(view);
            assertEquals("the second widget takes the first slot", beforeFirst.top, after.top);
            assertEquals("the second widget keeps its height", beforeSecond.height(), after.height());
        });
        onView(WidgetPanelKit.widget(first)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the first widget keeps its chosen height", beforeFirst.height(), view.getHeight());
        });
        // Recreate the Home as well: the asserted order must come from saved stack, not a transient translation.
        WidgetPanelKit.destroyForRelaunch(home);
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();
        onView(withId(R.id.widget_panel_carousel)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("stack survives reopening", reordered, ganimede.prefs().getString("stack", null));
            assertTrue("the saved order is rendered", secondIsAboveFirst(view, first, second));
        });
    }

    private static boolean secondIsAboveFirst(View carousel, int first, int second) {
        List<AppWidgetHostView> hosts = WidgetPanelKit.descendants(carousel, AppWidgetHostView.class);
        AppWidgetHostView a = null, b = null;
        for (AppWidgetHostView host : hosts) {
            if (host.getAppWidgetId() == first) a = host;
            if (host.getAppWidgetId() == second) b = host;
        }
        return a != null && b != null && a.getWidth() > 0 && b.getHeight() > 0
                && WidgetPanelKit.bounds(b).bottom <= WidgetPanelKit.bounds(a).top;
    }

    @Test public void settingsWidgetSwitchDisablesTheHomeSwipeAndEnablesItAgain() {
        ganimede.seed().putString("fav", "").commit();
        home = WidgetPanelKit.launchHome();
        openSettings(false);
        onView(withId(R.id.settings_widgets)).perform(scrollTo(), click());
        onView(withId(R.id.widget_panel_enabled)).perform(scrollTo(), click());
        assertSwitchSaved(R.id.widget_panel_enabled, false);
        WidgetPanelKit.backFromSettingsPage(settings);
        settings = null;
        onView(withId(R.id.home_screen)).perform(WidgetPanelKit.SWIPE_LEFT_FROM_EMPTY_HOME);
        onView(withId(R.id.widget_panel)).check(doesNotExist());
        onView(withId(R.id.home_screen)).check(matches(isDisplayed()));

        openSettings(false);
        onView(withId(R.id.settings_widgets)).perform(scrollTo(), click());
        onView(withId(R.id.widget_panel_enabled)).perform(scrollTo(), click());
        assertSwitchSaved(R.id.widget_panel_enabled, true);
        WidgetPanelKit.backFromSettingsPage(settings);
        settings = null;
        WidgetPanelKit.openFromEmptyHome();
    }

    @Test public void aDisabledPanelIsNotOfferedInTheButtonActionPicker() {
        openButtonActionPicker(false);
        WidgetPanelKit.inFocusedDialog(R.id.menu_sheet).check(matches(isDisplayed()));
        onView(withId(R.id.settings_action_widgets)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet)).check(doesNotExist());
    }

    @Test public void anEnabledPanelCanBeChosenInTheButtonActionPicker() {
        openButtonActionPicker(true);
        WidgetPanelKit.tapInSheet(R.id.settings_action_widgets);
        assertEquals("the chosen action is saved", "widgets", ganimede.prefs().getString("fab_tap", null));
    }

    private void openButtonActionPicker(boolean enabled) {
        ganimede.seed().putBoolean(Preferences.WIDGET_PANEL_KEY, enabled).commit();
        openSettings(false);
        onView(withId(R.id.settings_button)).perform(scrollTo(), click());
        ButtonEditorKit.more();
        onView(withId(R.id.settings_button_tap)).perform(scrollTo(), click());
    }

    @Test public void aSavedOffChoiceBlocksTheHomeSwipe() {
        ganimede.seed().putString("fav", "").putBoolean(Preferences.WIDGET_PANEL_KEY, false).commit();
        home = WidgetPanelKit.launchHome();
        onView(withId(R.id.home_screen)).perform(WidgetPanelKit.SWIPE_LEFT_FROM_EMPTY_HOME);
        onView(withId(R.id.widget_panel)).check(doesNotExist());
        onView(withId(R.id.home_screen)).check(matches(isDisplayed()));
    }

    @Test public void aSavedOffChoiceAlsoBlocksTheWidgetsAction() {
        ganimede.seed().putString("fav", "").putString("fab_tap", "widgets")
                .putBoolean(Preferences.WIDGET_PANEL_KEY, false).commit();
        home = WidgetPanelKit.launchHome();
        onView(withId(R.id.ganimede_button)).perform(click());
        onView(withId(R.id.widget_panel)).check(doesNotExist());
        onView(withId(R.id.home_screen)).check(matches(isDisplayed()));
    }

    @Test public void firstRunWidgetChoiceSavesOffAndOnBeforeCompletingSetup() {
        ganimede.seed().putString("fav", "").putBoolean("onboarded", false).commit();
        openSettings(true);
        // W_LANG, W_HOME, W_CUSTOM, W_FAVS, W_ICONS, W_FONT, W_CLOCK, W_BUTTON → W_DONE.
        // The choice belongs to the existing final step of this full setup route.
        for (int step = 0; step < 8; step++) onView(withId(R.id.wizard_next)).perform(click());
        onView(withId(R.id.wizard_widget_panel_enabled)).perform(scrollTo(), click());
        assertSwitchSaved(R.id.wizard_widget_panel_enabled, false);
        onView(withId(R.id.wizard_widget_panel_enabled)).perform(click());
        assertSwitchSaved(R.id.wizard_widget_panel_enabled, true);
        onView(withId(R.id.wizard_widget_panel_enabled)).perform(click());
        assertSwitchSaved(R.id.wizard_widget_panel_enabled, false);
        onView(withId(R.id.wizard_next)).perform(click());
        View homeView = WidgetPanelKit.capture(R.id.home_screen);
        ViewConditionIdlingResource.await("wizard completed with the chosen preference", homeView,
                v -> ganimede.prefs().getBoolean("onboarded", false));
        assertEquals("finishing setup keeps the off choice", Boolean.FALSE, ganimede.prefs().getAll().get(Preferences.WIDGET_PANEL_KEY));
        onView(withId(R.id.home_screen)).perform(WidgetPanelKit.SWIPE_LEFT_FROM_EMPTY_HOME);
        onView(withId(R.id.widget_panel)).check(doesNotExist());
    }

    private void assertSwitchSaved(int id, boolean expected) {
        onView(withId(id)).check((view, missing) -> {
            if (missing != null) throw missing;
            AccessibilityNodeInfo node = view.createAccessibilityNodeInfo();
            assertTrue("the real switch row is checkable", node.isCheckable());
            assertEquals("switch state", expected, node.isChecked());
            assertEquals("the choice is stored as a boolean", expected, ganimede.prefs().getAll().get(Preferences.WIDGET_PANEL_KEY));
        });
    }

    private void openSettings(boolean wizard) {
        settings = ActivityScenario.launch(new Intent().setClassName(GanimedeRule.PKG, GanimedeRule.PKG + ".SettingsActivity")
                .putExtra("wizard", wizard));
    }

    private List<Integer> openTwoWidgets() {
        List<Integer> ids = kit.stopwatches(2);
        ganimede.seed().putString("fav", "").putString("stack", ids.get(0) + ":112," + ids.get(1) + ":160").commit();
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();
        onView(withId(R.id.widget_panel_carousel)).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("fixture: both real widgets fit on one page", 1, WidgetPanelKit.pages(view).size());
        });
        return ids;
    }

    private static AppWidgetHostView host(int id) {
        AppWidgetHostView[] found = new AppWidgetHostView[1];
        onView(WidgetPanelKit.widget(id)).check((view, missing) -> {
            if (missing != null) throw missing;
            found[0] = (AppWidgetHostView) view;
        });
        return found[0];
    }
}
