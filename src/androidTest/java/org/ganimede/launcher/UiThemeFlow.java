package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.action.ViewActions.typeText;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.hamcrest.Matchers.anything;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.test.espresso.ViewAssertion;
import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import org.ganimede.launcher.core.Backup;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.Wx;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Issue 107: everything Ganimede draws (Settings, the home menus, the notification bubbles, the folder pop-up's Automatic
 * background) follows the system's light or dark theme, live; only the home text colour stays the user's. A view is read as
 * its text colour and the ground its ancestors' backgrounds draw under it, over the backdrop the text reads worst on (white
 * for light text, black for dark text), whatever the wallpaper; light is a brightness over 0.6, dark under 0.3.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 30)
public final class UiThemeFlow {
    private static final String APPS = "\"com.google.android.calendar/com.android.calendar.AllInOneActivity\"";

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    /**
     * Issue 225: the tests' night theme reaches Ganimede alone. The system's configuration, the one the device's own launcher
     * (HOME while the tests run) receives, keeps its night qualifier: that launcher does not restart while a test closes its
     * windows, which left every later window undrawn.
     */
    @Test
    public void nightThemeReachesGanimedeAndNotTheSystem() {
        boolean systemNight = systemNight();
        ganimede.night(!systemNight);
        assertEquals("the system's configuration turned " + (systemNight ? "day" : "night")
                + " with Ganimede's: the device's launcher restarts", systemNight, systemNight());
    }

    /** The night qualifier of the system's configuration, as `am get-config` prints it ("…-port-night-…" or "…-notnight-…"). */
    private static boolean systemNight() {
        String config = Shell.run("am get-config").lines().filter(l -> l.startsWith("config: ")).findFirst()
                .orElseThrow(() -> new AssertionError("am get-config printed no configuration"));
        return List.of(config.substring("config: ".length()).split("-")).contains("night");
    }

    @Test
    public void settingsFollowsSystemTheme() throws Exception {
        assertTrue(ganimede.seed().commit());
        ganimede.night(false);
        ganimede.openSettings();
        settled();
        onView(withId(R.id.settings_customize)).check(themed("day: Settings is not light with dark text", false, false));
        ganimede.awaitResumed(ganimede.settingsClass(), () -> ganimede.night(true)); // Settings open, Ganimede not restarted
        settled();
        onView(withId(R.id.settings_customize)).check(themed("night: Settings did not turn dark with light text", true, false));
        ganimede.awaitResumed(ganimede.settingsClass(), () -> ganimede.night(false));
        onView(withId(R.id.settings_customize)).perform(scrollTo(), click()); // a page with section labels, in the accent colour
        SettingsPress.openMore();
        onView(withId(R.id.settings_themes)).perform(scrollTo(), click()); // issue 201: Cartelle is a sheet now, Temi keeps a labelled page
        onView(withId(R.id.settings_themes_title)).check(readable("day: the section label “TEMI” is under 4.5:1 on the page", 2));
    }

    @Test
    public void homeMenuFollowsSystemTheme() throws Exception {
        for (String textColour : new String[]{"light", "dark"}) { // the home text colour must not matter
            assertTrue(ganimede.seed().putString("text_color", textColour).commit());
            ganimede.night(false);
            ganimede.launchHome();
            View menu = WidgetPanelKit.openHomeMenu();
            onMenu(R.id.menu_notifications).check(themed("day, " + textColour + " text: the menu is not light with dark text", false, true));
            ganimede.night(true); // the open menu, without restarting Ganimede
            ViewConditionIdlingResource.await("the menu is made again in the night theme", menu, v -> !v.isAttachedToWindow());
            menu = WidgetPanelKit.awaitSheet(R.id.menu_sheet);
            onMenu(R.id.menu_notifications).check(themed("night, " + textColour + " text: the open menu stayed light", true, true));
            pressBack();
            ViewConditionIdlingResource.await("the menu closed", menu, v -> !v.isAttachedToWindow());
        }
    }

    @Test
    public void notificationBubbleFollowsSystemTheme() throws Exception {
        // a bubble appears only under a favourite app with a notification: the fixture app, pinned, posts one from "Anna"
        assertTrue(ganimede.seed().putBoolean("notif_preview", true)
                .putString("fav", Notifications.FIXTURE + "/" + Notifications.FIXTURE + ".Open").commit());
        Notifications.listenerOn();
        Notifications.fixture("--ei id 1");
        try {
            ganimede.night(false);
            ganimede.launchHome();
            View home = WidgetPanelKit.awaitHomeFocus();
            ViewConditionIdlingResource.await("the bubble from Anna is not shown", home, v -> bubble(v) != null);
            onView(withId(R.id.home_notice_title)).check(themed("day: bubble not a light card with dark text", false, false));
            View old = bubble(home);
            ganimede.night(true);
            ViewConditionIdlingResource.await("the bubble is made again in the night theme", home,
                    v -> !old.isAttachedToWindow() && bubble(v) != null);
            onView(withId(R.id.home_notice_title)).check(themed("night: bubble not a dark card with light text", true, false));
        } finally {
            Notifications.fixture("--ei id 1 --ez cancel true");
        }
    }

    @Test
    public void folderAutomaticBackgroundFollowsSystemTheme() throws Exception {
        assertTrue(ganimede.seed().putString("fav", "f:look").putInt("folder_alpha", 100).putString("text_color", "light")
                .putString("folder:look", "{\"name\":\"Tre\",\"where\":\"fav\",\"apps\":[" + APPS + "]}").commit());
        ganimede.night(false); // "Automatic" (folder_bg unset) with the default light home text
        ganimede.launchHome();
        WidgetPanelKit.awaitHomeFocus();
        onView(WidgetPanelKit.nth(R.id.folder_row, R.id.home_screen, 0)).perform(click());
        View title = awaitPopup();
        onView(withId(R.id.folder_title)).check(themed("day: Automatic is not a light pop-up", false, false));
        onView(withId(R.id.folder_edit)).check(readable("day: the accent “Modifica pop-up” is under 4.5:1 on the light pop-up", 2));
        ganimede.night(true);
        ViewConditionIdlingResource.await("the pop-up is made again in the night theme", title, v -> !v.isAttachedToWindow());
        awaitPopup();
        onView(withId(R.id.folder_title)).check(themed("night: Automatic is not a dark pop-up", true, false));
    }

    @Test
    public void askDialogsFollowSystemTheme() throws Exception {
        ganimede.night(false);
        openFolderRow(R.id.menu_rename, false);
        onView(withId(R.id.ask_input)).check(readable("day: the Rename field's text is under 4.5:1 on the dialog card", -4));
    }

    @Test
    public void askListFollowsSystemTheme() throws Exception {
        ganimede.night(false);
        openFolderRow(R.id.menu_choose_apps, false);
        onData(anything()).inAdapterView(withId(R.id.ask_list)).atPosition(0)
                .check(readable("day: a row of the app list is under 4.5:1 on the dialog card", 2));
    }

    @Test
    public void forecastFollowsSystemTheme() throws Exception {
        String wx = new JSONObject().put("k", 0).put("t", 21).put("time", System.currentTimeMillis()).put("place", "Prova")
                .put("src", "Prova").put("days", new JSONArray().put(new JSONObject().put("k", 0).put("max", 22).put("min", 12).put("pp", 40))).toString();
        assertTrue(ganimede.seed().commit());
        assertTrue(ganimede.live().edit().putString(Backup.WEATHER, wx).commit()); // the weather is in the small file (issue 222)
        ganimede.night(false);
        ganimede.launchHome();
        WidgetPanelKit.awaitHomeFocus();
        onView(withId(R.id.home_weather)).check((weather, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the home's weather", Wx.sym(0) + " 21°", ((TextView) weather).getText().toString());
        }).perform(click());
        onView(withId(R.id.forecast_day)).check((day, missing) -> {
            if (missing != null) throw missing;
            List<String> texts = new ArrayList<>(); // the row (issue 202): name, symbol, rain, min, the week's bar, max
            for (TextView t : WidgetPanelKit.descendants(day, TextView.class)) if (t.getText().length() > 0) texts.add(t.getText().toString());
            assertEquals("the forecast's day row ends with its min and max: " + texts, List.of("12°", "22°"), texts.subList(Math.max(0, texts.size() - 2), texts.size()));
        }).check(everyTextReadsOnItsFills("day: a text of the forecast's day row (name, rain chance, min, max) is under 4.5:1 on its card"));
    }

    @Test
    public void settingsAccentIconsReadByDay() throws Exception {
        assertTrue(ganimede.seed().putString("custom_shortcuts", "[{\"name\":\"Prova\",\"uri\":\"https://example.org\"}]").commit());
        ganimede.night(false);
        ganimede.openSettings();
        onView(withId(R.id.settings_search)).perform(scrollTo(), click());
        onView(withId(R.id.settings_shortcuts)).perform(scrollTo(), click());
        onView(withId(R.id.settings_shortcut_row)).check(iconReads("day: the star of a saved shortcut is under 3:1 on its card", row -> ((ViewGroup) row).getChildAt(0)));
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        ganimede.awaitResumed(ganimede.settingsClass(), () -> app.startActivity(new Intent().setClassName(app, ganimede.settingsClass())
                .putExtra("wizard", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)));
        settled();
        onView(withId(R.id.wizard_page_icon)).check(iconReads("day: the wizard page's icon is under 3:1 on the page", icon -> icon));
    }

    @Test
    public void renameDialogKeepsItsTextWhenTheScreenRotates() throws Exception {
        View home = openFolderRow(R.id.menu_rename, true);
        View field = WidgetPanelKit.captureInDialog(R.id.ask_input);
        onView(withId(R.id.ask_input)).perform(click()); // a tap on the field, as a person does: the dialog doesn't focus it by itself
        ViewConditionIdlingResource.await("the Rename field never got the focus", field, View::isFocused);
        onView(withId(R.id.ask_input)).perform(typeText("Zq"));
        onView(withId(R.id.ask_input)).check(typed("the typed text never reached the Rename field"));
        Shell.rotationLocked(() -> {
            Shell.run("settings put system user_rotation 1");
            ViewConditionIdlingResource.await("the screen did not turn landscape", home, v -> v.getWidth() > v.getHeight());
            onView(withId(R.id.ask_input)).check(typed("the Rename dialog closed or lost the typed text on rotation"));
        });
    }

    /** The home, its folder "Tre" opened, "Modifica pop-up", then that row of its menu: the dialog it opens is shown. Returns the home. */
    private View openFolderRow(int row, boolean rotate) throws Exception {
        assertTrue(ganimede.seed().putString("fav", "f:look").putInt("folder_alpha", 100).putBoolean("rotate", rotate)
                .putString("folder:look", "{\"name\":\"Tre\",\"where\":\"fav\",\"apps\":[" + APPS + "]}").commit());
        ganimede.launchHome();
        View home = WidgetPanelKit.awaitHomeFocus();
        onView(WidgetPanelKit.nth(R.id.folder_row, R.id.home_screen, 0)).perform(click());
        awaitPopup();
        onView(withId(R.id.folder_edit)).perform(click());
        WidgetPanelKit.tapInSheet(row);
        View card = WidgetPanelKit.captureInDialog(row == R.id.menu_rename ? R.id.ask_input : R.id.ask_list);
        ViewConditionIdlingResource.await("the dialog is shown", card, v -> v.hasWindowFocus() && ((View) v.getParent()).getScaleX() == 1);
        return home;
    }

    private static ViewInteraction onMenu(int id) {
        return onView(withId(id)).inRoot(WidgetPanelKit.dialogWith(R.id.menu_sheet));
    }

    /** The folder's pop-up, open, focused and at rest; returns its title. */
    private static View awaitPopup() {
        View popup = WidgetPanelKit.captureInDialog(R.id.folder_popup);
        ViewConditionIdlingResource.await("folder pop-up open", popup, v -> v.hasWindowFocus() && v.getScaleX() == 1 && v.getScaleY() == 1);
        return popup.findViewById(R.id.folder_title);
    }

    /** Settings on screen, focused and laid out. */
    private void settled() {
        Activity[] top = new Activity[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (Activity a : ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED))
                if (a.getComponentName().getClassName().equals(ganimede.settingsClass())) top[0] = a;
        });
        assertNotNull("Settings is not resumed", top[0]);
        ViewConditionIdlingResource.await("Settings focused and laid out", top[0].getWindow().getDecorView(),
                v -> v.hasWindowFocus() && !v.isLayoutRequested());
    }

    /** The bubble's title shown on the home, or null. */
    private static View bubble(View home) {
        for (View title : WidgetPanelKit.descendantsWithId(home, R.id.home_notice_title))
            if (title.isShown() && "Anna".contentEquals(((TextView) title).getText())) return title;
        return null;
    }

    /** The view's text (the first, or the last when the view is a row ending in its label) sits on a ground of the theme's brightness, light on dark or dark on light, at 4.5:1. */
    private static ViewAssertion themed(String what, boolean night, boolean lastText) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            TextView t = text(view, lastText);
            int ink = t.getCurrentTextColor() | 0xFF000000;
            int ground = ground(t, ink, 2);
            float brightness = Colors.luminance(ground);
            assertTrue(what + String.format(" (text #%06X, ground #%06X, contrast %.1f)", ink & 0xFFFFFF, ground & 0xFFFFFF, Colors.contrast(ink, ground)),
                    (night ? brightness < 0.3f : brightness > 0.6f) && night == Colors.luminance(ink) > 0.6f && Colors.contrast(ink, ground) >= 4.5);
        };
    }

    /** The view's text has 4.5:1 on the ground `inset` px in from its top-left corner (negative: outside it, on its card). */
    private static ViewAssertion readable(String what, int inset) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            TextView t = text(view, false);
            int ink = t.getCurrentTextColor() | 0xFF000000;
            int ground = ground(t, ink, inset);
            assertTrue(what + String.format(" (text #%06X, ground #%06X, contrast %.1f)", ink & 0xFFFFFF, ground & 0xFFFFFF, Colors.contrast(ink, ground)),
                    Colors.contrast(ink, ground) >= 4.5);
        };
    }

    /**
     * Every text the view holds reads 4.5:1 on what is filled under it, all from view state (rule 23, no pixels): the text's
     * colour as it shows (its alpha over the ground) against the fills of its ancestors' backgrounds.
     */
    private static ViewAssertion everyTextReadsOnItsFills(String what) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            for (TextView t : WidgetPanelKit.descendants(view, TextView.class)) {
                if (t.getText().length() == 0) continue;
                int ground = filledUnder(t), ink = Colors.over(t.getCurrentTextColor(), ground);
                assertTrue(what + String.format(": “%s” (text #%08X shows #%06X on #%06X, contrast %.2f)", t.getText(), t.getCurrentTextColor(),
                        ink & 0xFFFFFF, ground & 0xFFFFFF, Colors.contrast(ink, ground)), Colors.contrast(ink, ground) >= 4.5);
            }
        };
    }

    /**
     * The opaque colour under a text: its ancestors' background colours (ColorDrawable, GradientDrawable), from the nearest
     * opaque one inwards, over the backdrop worst for the text when none is opaque (what lies under a translucent window is not
     * view state: black under dark text, white under light text). A background whose colour the view does not expose fails.
     */
    private static int filledUnder(TextView t) {
        List<Integer> fills = new ArrayList<>(); // outermost first
        for (Object p = t.getParent(); p instanceof View v; p = v.getParent()) {
            Drawable bg = v.getBackground();
            if (bg == null) continue;
            int c;
            if (bg instanceof ColorDrawable d) c = d.getColor();
            else if (bg instanceof GradientDrawable g && g.getColor() != null) c = g.getColor().getDefaultColor();
            else throw new AssertionError("the colour under “" + t.getText() + "” is not readable from the view state: "
                    + bg.getClass().getName() + " on " + v.getClass().getName());
            fills.add(0, c);
            if (c >>> 24 == 255) break;
        }
        int ground = Colors.luminance(t.getCurrentTextColor() | 0xFF000000) > 0.5f ? Colors.WHITE : 0xFF000000;
        for (int c : fills) ground = Colors.over(c, ground);
        return ground;
    }

    /** The icon (picked from the view) reads at 3:1 (non-text contrast): its strongest pixel against the ground at its top-left corner. */
    private static ViewAssertion iconReads(String what, Function<View, View> pick) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            View icon = pick.apply(view);
            Glyph glyph = WidgetPanelKit.glyphOf(icon);
            assertTrue(what + ": the view draws no glyph", glyph != null);
            Ground g = ground(icon, WidgetPanelKit.glyphColor(glyph) | 0xFF000000);
            Canvas canvas = new Canvas(g.bitmap);
            canvas.translate(g.x, g.y);
            icon.draw(canvas);
            int ground = g.bitmap.getPixel(clamp(g.x + 1, g.bitmap.getWidth()), clamp(g.y + 1, g.bitmap.getHeight())) | 0xFF000000;
            double best = 0;
            for (int y = clamp(g.y, g.bitmap.getHeight()); y < Math.min(g.bitmap.getHeight(), g.y + icon.getHeight()); y++)
                for (int x = clamp(g.x, g.bitmap.getWidth()); x < Math.min(g.bitmap.getWidth(), g.x + icon.getWidth()); x++)
                    best = Math.max(best, Colors.contrast(g.bitmap.getPixel(x, y) | 0xFF000000, ground));
            assertTrue(what + String.format(" (%.1f:1)", best), best >= 3);
        };
    }

    private static ViewAssertion typed(String what) {
        return (field, missing) -> {
            if (missing != null) throw missing;
            assertTrue(what, ((EditText) field).getText().toString().contains("Zq"));
        };
    }

    /** The view when it is a text, else the first (or the last) text it holds. */
    private static TextView text(View view, boolean last) {
        List<TextView> texts = new ArrayList<>();
        for (TextView t : WidgetPanelKit.descendants(view, TextView.class)) if (t.getText().length() > 0) texts.add(t);
        assertTrue("no text in the view", !texts.isEmpty());
        return last ? texts.get(texts.size() - 1) : texts.get(0);
    }

    private static int ground(TextView t, int ink, int inset) {
        Ground g = ground(t, ink);
        return g.bitmap.getPixel(clamp(g.x + inset, g.bitmap.getWidth()), clamp(g.y + inset, g.bitmap.getHeight())) | 0xFF000000;
    }

    private static int clamp(int at, int size) {
        return Math.max(0, Math.min(size - 1, at));
    }

    private static final class Ground {
        final Bitmap bitmap;
        final int x, y;

        Ground(Bitmap bitmap, int x, int y) {
            this.bitmap = bitmap;
            this.x = x;
            this.y = y;
        }
    }

    /**
     * What the view's ancestors draw under it, backgrounds only, over the backdrop that is the worst for `ink` (white under
     * light ink, black under dark): the window's own picture of it, in window coordinates, with the view's place in it.
     */
    private static Ground ground(View view, int ink) {
        List<View> chain = new ArrayList<>();
        for (Object v = view; v instanceof View; v = ((View) v).getParent()) chain.add(0, (View) v);
        View root = chain.get(0);
        Bitmap bitmap = Bitmap.createBitmap(Math.max(1, root.getWidth()), Math.max(1, root.getHeight()), Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Colors.luminance(ink) > 0.5f ? Colors.WHITE : 0xFF000000);
        Canvas canvas = new Canvas(bitmap);
        float x = 0, y = 0;
        for (int i = 0; i < chain.size() - 1; i++) {
            View ancestor = chain.get(i), child = chain.get(i + 1);
            Drawable background = ancestor.getBackground();
            if (background != null) {
                Rect bounds = background.copyBounds();
                if (bounds.isEmpty()) background.setBounds(0, 0, ancestor.getWidth(), ancestor.getHeight());
                canvas.save();
                canvas.translate(x, y);
                background.draw(canvas);
                canvas.restore();
                if (bounds.isEmpty()) background.setBounds(bounds);
            }
            x += child.getLeft() + child.getTranslationX() - ancestor.getScrollX();
            y += child.getTop() + child.getTranslationY() - ancestor.getScrollY();
        }
        return new Ground(bitmap, Math.round(x), Math.round(y));
    }
}
