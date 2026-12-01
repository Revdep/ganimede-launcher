package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.longClick;
import static androidx.test.espresso.action.ViewActions.swipeLeft;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.graphics.Rect;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.List;

/** #160. All app gestures use Espresso; UI Automator is confined to the fixture's external configuration. */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 28) // The provider's WIDGET_FEATURE_RECONFIGURABLE contract starts here.
public final class WidgetReconfigureFlow {
    private static final String FIXTURE = "org.ganimede.fixture";
    @Rule public final GanimedeRule ganimede = new GanimedeRule();
    private final WidgetPanelKit kit = new WidgetPanelKit();
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private ActivityScenario<Activity> home;

    @After public void close() {
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        UiObject2 cancel = device.findObject(By.res(FIXTURE, "configuration_cancel"));
        if (cancel != null) cancel.click(); // Also close an external configuration left open by a failed assertion.
        if (home != null) home.close();
        kit.close();
    }

    @Test public void longPressShowsA48dpPencilInTheHeaderOnlyForTheReconfigurableWidget() {
        List<Integer> ids = bindPair();
        int fixed = ids.get(0), editable = ids.get(1);
        open(fixed + ":112," + editable + ":160");
        assertPencilHidden();
        edit(editable);
        onView(pencil()).check(matches(isDisplayed())).check((pencil, missing) -> {
            if (missing != null) throw missing;
            float density = pencil.getResources().getDisplayMetrics().density;
            assertEquals("pencil touch width", 48, pencil.getWidth() / density, 1 / density);
            assertEquals("pencil touch height", 48, pencil.getHeight() / density, 1 / density);
            assertEquals("TalkBack name", "Modifica widget", String.valueOf(pencil.getContentDescription()));
            assertNotNull("pencil uses the existing vector Glyph", WidgetPanelKit.glyphOf(pencil));
        }).check(matches(isDescendantOfA(withId(R.id.widget_panel_header))));
        edit(fixed);
        assertPencilHidden();
        edit(editable);
        onView(pencil()).check(matches(isDisplayed()));
        pressBack();
        onView(withId(R.id.widget_panel)).check(matches(isDisplayed()));
        assertPencilHidden();
    }

    @Test public void configurationActivityWithoutTheReconfigurableFlagOffersNeitherPencilNorTalkBackEdit() {
        AppWidgetProviderInfo provider = WidgetPanelKit.fixtureProvider("FixedWidget");
        assertNotNull("negative fixture still has initial configuration", provider.configure);
        assertEquals("negative fixture has no reconfigurable flag", 0,
                provider.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE);
        assertIneligible(provider);
    }

    @Test public void providerWithoutConfigurationOffersNeitherPencilNorTalkBackEdit() {
        AppWidgetProviderInfo provider = WidgetPanelKit.fixtureProvider("WideWidget");
        assertEquals("fixture has no configure activity", null, provider.configure);
        assertTrue("a flag alone is insufficient without configure",
                (provider.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE) != 0);
        assertIneligible(provider);
    }

    private void assertIneligible(AppWidgetProviderInfo provider) {
        int id = kit.bind(provider, 1).get(0);
        open(id + ":160");
        edit(id);
        assertPencilHidden();
        onView(WidgetPanelKit.cell(id)).check((cell, missing) -> {
            if (missing != null) throw missing;
            assertFalse("ineligible widget has no TalkBack edit action", hasAction(cell, R.id.action_edit_widget));
            assertTrue("remove action is preserved", hasAction(cell, R.id.action_remove_widget));
        });
    }

    @Test public void pencilOkUpdatesTheSameIdOnTheSecondPageWithoutChangingItsHeightOrAllocatingIds() throws Exception {
        int id = openSecondPage();
        Snapshot before = snapshot(id);
        edit(id);
        onView(pencil()).perform(click());
        configure(id, true);
        assertReturned(id, before, "Seconda");
        // The provider reloads its saved choice for this id on a second real configuration launch.
        edit(id);
        onView(pencil()).perform(click());
        UiDevice device = configuration(id);
        assertTrue("the choice was saved for this widget id", control(device, "configuration_second").isChecked());
        control(device, "configuration_cancel").click();
        assertReturned(id, before, "Seconda");
    }

    @Test public void pencilCancelKeepsTheOriginalChoiceIdPageAndHeight() throws Exception {
        int id = openSecondPage();
        Snapshot before = snapshot(id);
        edit(id);
        onView(pencil()).perform(click());
        configure(id, false);
        assertReturned(id, before, "Prima");
        edit(id);
        onView(pencil()).perform(click());
        UiDevice device = configuration(id);
        assertTrue("cancel never saved the pending choice", control(device, "configuration_first").isChecked());
        control(device, "configuration_cancel").click();
        assertReturned(id, before, "Prima");
    }

    @Test public void recreatingHomeRestoresTheEditedSecondPageAndReconfiguresTheSameId() throws Exception {
        int id = openSecondPage();
        Snapshot before = snapshot(id);
        edit(id);
        home.recreate();
        WidgetPanelKit.awaitPanel();
        awaitSecondPage();
        onView(pencil()).check(matches(isDisplayed())).perform(click());
        configure(id, true);
        assertReturned(id, before, "Seconda");
    }

    @Test public void talkBackEditOpensTheSameConfigurationAndPreservesTheExistingActions() throws Exception {
        int id = openSecondPage();
        Snapshot before = snapshot(id);
        onView(WidgetPanelKit.cell(id)).check((cell, missing) -> {
            if (missing != null) throw missing;
            AccessibilityNodeInfo.AccessibilityAction edit = null;
            for (AccessibilityNodeInfo.AccessibilityAction action : cell.createAccessibilityNodeInfo().getActionList())
                if (action.getId() == R.id.action_edit_widget) edit = action;
            assertNotNull("TalkBack offers edit without needing a long press", edit);
            assertEquals("Modifica widget", String.valueOf(edit.getLabel()));
            for (int action : new int[]{R.id.action_remove_widget, R.id.action_move_earlier, R.id.action_move_later})
                assertTrue("existing TalkBack action " + action, hasAction(cell, action));
        }).perform(WidgetPanelKit.accessibility(R.id.action_edit_widget));
        configure(id, true);
        assertReturned(id, before, "Seconda");
    }

    private List<Integer> bindPair() {
        kit.bind(WidgetPanelKit.fixtureProvider("FixedWidget"), 1);
        AppWidgetProviderInfo editable = WidgetPanelKit.fixtureProvider("ChoiceWidget");
        assertNotNull("positive fixture has configuration", editable.configure);
        assertTrue("positive fixture declares reconfigurable",
                (editable.widgetFeatures & AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE) != 0);
        return kit.bind(editable, 1);
    }

    private void open(String stack) {
        ganimede.seed().putString("fav", "").putString("stack", stack).commit();
        home = WidgetPanelKit.launchHome();
        WidgetPanelKit.openFromEmptyHome();
    }

    private int openSecondPage() throws Exception {
        List<Integer> ids = bindPair();
        int id = ids.get(1);
        open(ids.get(0) + ":112|" + id + ":160");
        onView(withId(R.id.widget_panel_carousel)).perform(swipeLeft());
        awaitSecondPage();
        awaitValue(id, "Prima");
        return id;
    }

    private static void awaitSecondPage() {
        View carousel = WidgetPanelKit.capture(R.id.widget_panel_carousel);
        ViewConditionIdlingResource.await("second widget page settled", carousel, v -> {
            List<View> pages = WidgetPanelKit.pages(v);
            return pages.size() == 2 && WidgetPanelKit.bounds(pages.get(1)).right == v.getRootView().getWidth();
        });
    }

    private static void edit(int id) {
        onView(WidgetPanelKit.widget(id)).perform(longClick());
        View panel = WidgetPanelKit.capture(R.id.widget_panel);
        ViewConditionIdlingResource.await("widget entered edit mode", panel,
                v -> v.findViewById(R.id.widget_panel_remove) != null);
    }

    private static void assertPencilHidden() {
        onView(pencil()).check((view, missing) -> {
            if (view != null) assertFalse("pencil must be hidden", view.isShown());
            else assertNotNull("pencil is absent", missing);
        });
    }

    private static Matcher<View> pencil() {
        return allOf(withId(R.id.widget_panel_edit),
                isDescendantOfA(allOf(withId(R.id.widget_panel_header), isDisplayed())));
    }

    private static boolean hasAction(View cell, int id) {
        for (AccessibilityNodeInfo.AccessibilityAction action : cell.createAccessibilityNodeInfo().getActionList())
            if (action.getId() == id) return true;
        return false;
    }

    private record Snapshot(String stack, int[] allocated, Rect bounds, int page) {}

    private Snapshot snapshot(int id) {
        Snapshot[] before = new Snapshot[1];
        onView(WidgetPanelKit.widget(id)).check((view, missing) -> {
            if (missing != null) throw missing;
            View page = view;
            while (page.getId() != R.id.widget_panel_page) page = (View) page.getParent();
            View carousel = view.getRootView().findViewById(R.id.widget_panel_carousel);
            int[] allocated = new AppWidgetHost(app, 1024).getAppWidgetIds();
            Arrays.sort(allocated);
            before[0] = new Snapshot(ganimede.prefs().getString("stack", null), allocated,
                    WidgetPanelKit.bounds(view), WidgetPanelKit.pages(carousel).indexOf(page));
        });
        assertEquals("the tested widget really starts on the second page", 1, before[0].page);
        return before[0];
    }

    private void assertReturned(int id, Snapshot before, String value) throws Exception {
        View panel = WidgetPanelKit.awaitPanel();
        ViewConditionIdlingResource.await("panel regains focus after configuration", panel, View::hasWindowFocus);
        awaitValue(id, value);
        onView(WidgetPanelKit.widget(id)).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("same real appWidgetId", id, ((AppWidgetHostView) view).getAppWidgetId());
            assertEquals("same stack including order, page and saved height", before.stack, ganimede.prefs().getString("stack", null));
            assertEquals("same displayed height and position", before.bounds, WidgetPanelKit.bounds(view));
            int[] allocated = new AppWidgetHost(app, 1024).getAppWidgetIds();
            Arrays.sort(allocated);
            assertArrayEquals("no id was allocated or deleted", before.allocated, allocated);
            View carousel = view.getRootView().findViewById(R.id.widget_panel_carousel);
            View page = WidgetPanelKit.pages(carousel).get(before.page);
            assertTrue("same page still contains this host", WidgetPanelKit.descendants(page, AppWidgetHostView.class).contains(view));
            assertEquals("same page remains selected", carousel.getRootView().getWidth(), WidgetPanelKit.bounds(page).right);
        });
    }

    private void awaitValue(int id, String expected) throws Exception {
        int remoteId = app.getPackageManager().getResourcesForApplication(FIXTURE)
                .getIdentifier("choice_widget_value", "id", FIXTURE);
        assertTrue("fixture exports its RemoteViews value id", remoteId != 0);
        View host = WidgetPanelKit.capture(WidgetPanelKit.widget(id));
        ViewConditionIdlingResource.await("provider value becomes " + expected, host, v -> {
            TextView value = v.findViewById(remoteId);
            return value != null && value.isShown() && expected.contentEquals(value.getText());
        });
        Matcher<View> value = allOf(withId(remoteId), isDescendantOfA(WidgetPanelKit.widget(id)));
        onView(value).check(matches(isDisplayed())).check((view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("provider's actual displayed value", expected, ((TextView) view).getText().toString());
        });
    }

    // Outside Ganimede: only this fixture Activity uses UI Automator, with resource-id selectors.
    private static UiDevice configuration(int expectedId) {
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        control(device, "widget_configuration");
        assertEquals("configuration received the existing id", String.valueOf(expectedId),
                control(device, "configuration_widget_id").getText());
        return device;
    }

    private static void configure(int id, boolean save) {
        UiDevice device = configuration(id);
        assertTrue("fresh id starts with the first choice", control(device, "configuration_first").isChecked());
        control(device, "configuration_second").click();
        assertTrue("a different value was selected", device.wait(
                Until.hasObject(By.res(FIXTURE, "configuration_second").checked(true)), 10_000));
        control(device, save ? "configuration_ok" : "configuration_cancel").click();
    }

    private static UiObject2 control(UiDevice device, String name) {
        UiObject2 control = device.wait(Until.findObject(By.res(FIXTURE, name)), 10_000);
        assertNotNull("fixture configuration control " + name, control);
        return control;
    }
}
