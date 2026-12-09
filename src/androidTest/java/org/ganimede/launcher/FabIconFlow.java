package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.IconsCardFlow.tap;
import static org.ganimede.launcher.IconsCardFlow.tileAt;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertSame;
import static androidx.test.espresso.Espresso.onIdle;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.VectorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.test.espresso.ViewAssertion;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

import org.hamcrest.Matcher;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Random;
import java.util.List;
import java.util.function.Consumer;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

/** F39 / issue 196: the button icons in one row in More. Issue 245: the identity's five, Colori gone, never a star: Predefinita
 * (the logo, whatever the accent), Grigia, Grigia su nero, Colori su nero, each drawn by its vector ganimede_<value>, and the
 * person's own image.
 * Rule 23: inspect the view's drawable state (its own drawable drawn off screen beside the choice's vector, or the saved custom
 * bitmap), never screenshot pixels; asynchronous import completion is an event-driven IdlingResource.
 * The launcher-alias guard is core ManifestTest (issue 233); the vectors' colours are core IdentityIconsTest.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 29) // MediaStore.Downloads
public final class FabIconFlow {
    private static final String BUTTON = "Pulsante Ganimede", GROUP = "Icona del pulsante: ";
    private static final String PICKED = "ganimede-fab-test-picked.png", LARGE = "ganimede-fab-test-large.png";
    private static final int PICKED_COLOUR = 0xFF18C89A, AMBER = 0xFFF6C177; // amber: an accent of the palette (Colors.accents), not the default
    /** Issue 245: More's tiles in order; the first four are drawn (ganimede_<value>), the last is the person's own image. */
    static final String[] NAMES = {"Predefinita", "Grigia", "Grigia su nero", "Colori su nero", "Scegli immagine"};
    static final String[] DRAWN = {"default", "gray", "gray_black", "colour_black"};
    static final int OWN_IMAGE = 4;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void choosersOfferOnlyTheButtonIcon() throws Exception {
        ganimede.seed().commit();
        ganimede.launchHome();
        buttonPage();
        identityTiles(0);
        onView(withId(R.id.settings_button_icon_title)).perform(scrollTo()).check(matches(isDisplayed()));
        // the whole page's views, not only the screen: no chooser of the app's icon anywhere on it
        onView(withId(R.id.menu_sheet)).check((root, missing) -> {
            if (missing != null) throw missing;
            assertEquals("tiles on the page: only the button icon's", NAMES.length,
                    WidgetPanelKit.descendantsWithId(root, R.id.settings_tile).size());
        });
    }

    /**
     * Issue 245, decisions 3-4, points b and f: each drawn tile saves its value, and the Home's button then shows that choice's
     * vector with nothing written over it; Predefinita is the logo, not the accent (amber here, not the default accent).
     */
    @Test
    public void buttonIconsAreTheFiveOfTheIdentity() throws Exception {
        ganimede.seed().putInt("accent", AMBER).commit();
        ganimede.launchHome();
        for (int i = 0; i < DRAWN.length; i++) {
            int tile = i;
            buttonPage();
            ganimede.changes("fab_icon", DRAWN[tile], () -> tap(tileAt(R.id.settings_button_icons_1, tile)));
            ganimede.pressHome();
            onView(withId(R.id.ganimede_button)).check(drawnAs(DRAWN[tile]));
        }
    }

    /** Issue 245, point b: a phone whose only old setting is the removed Colori gets Predefinita at its first start after the update. */
    @Test
    public void coloursAloneIsMigratedOnUpdate() throws Exception {
        ganimede.seed().putString("fab_icon", "colour").commit(); // no other old key: Prefs.prepare must still upgrade it
        ganimede.launchHome();
        ganimede.awaitPref("fab_icon", "default");
        onView(withId(R.id.ganimede_button)).check(drawnAs("default"));
    }

    /** Issue 245, point f: the own image missing (a restore onto another phone), the button goes back to Predefinita, the logo. */
    @Test
    public void aMissingImageFallsBackToTheLogo() throws Exception {
        ganimede.seed().putString("fab_icon", "custom").commit(); // and no image: GanimedeRule removed it
        ganimede.launchHome();
        ganimede.awaitPref("fab_icon", "default");
        onView(withId(R.id.ganimede_button)).check(drawnAs("default"));
    }

    @Test
    public void pickedImageIsSavedAndDisplayed() throws Exception {
        ganimede.seed().putString("fab_icon", "default").commit();
        ganimede.download(PICKED, out -> {
            Bitmap b = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
            b.eraseColor(PICKED_COLOUR);
            assertTrue(b.compress(Bitmap.CompressFormat.PNG, 100, out));
        });
        ganimede.launchHome();

        choose("custom");
        ganimede.awaitResumed(ganimede.settingsClass(), () -> Picker.pick(PICKED));
        awaitCustom();

        ganimede.pressHome();
        onView(withId(R.id.ganimede_button)).check(customImage());
    }

    @Test
    public void slowImportUpdatesHomeWithoutAnotherAction() throws Exception {
        ganimede.seed().putString("fab_icon", "default").commit();
        ganimede.download(LARGE, out -> noisePng(out, 6000, 4000));
        ganimede.launchHome();

        choose("custom");
        // Android hands the picked file to Settings only once Settings is back in front: Home pressed before that starts no import
        ganimede.awaitResumed(ganimede.settingsClass(), () -> Picker.pick(LARGE));
        ganimede.pressHome(); // without waiting for the import: Home may come before or after its end, the checks hold either way
        awaitCustom();
        onView(withId(R.id.ganimede_button)).check(customImage());
    }

    @Test
    public void settingsPreviewDrawsTheHomeIcon() throws Exception {
        ganimede.seed().putString("fab_icon", "gray").commit();
        ganimede.launchHome();
        ganimede.openSettings();
        onView(withId(R.id.settings_preview_button)).check(drawnAs("gray"));
    }

    private void buttonPage() throws InterruptedException {
        ButtonEditorKit.open(ganimede);
        ButtonEditorKit.more();
    }

    private void choose(String choice) throws InterruptedException {
        buttonPage();
        tap(tile(choice));
    }

    /** The tile of that fab_icon value: all the choices share one row in More. */
    private static Matcher<View> tile(String choice) {
        int index = List.of(ButtonIcon.VALUES).indexOf(choice);
        assertTrue("no " + choice + " among the button icons", index >= 0);
        return tileAt(R.id.settings_button_icons_1, index);
    }

    /**
     * More's row of button icons: the identity's five tiles in order, each named for TalkBack, the one at {@code chosen} checked,
     * each drawn choice showing its own vector.
     */
    static void identityTiles(int chosen) {
        onView(withId(R.id.settings_button_icons_1)).perform(scrollTo()).check((row, missing) -> {
            if (missing != null) throw missing;
            List<String> want = new ArrayList<>(), said = new ArrayList<>();
            for (String name : NAMES) want.add(GROUP + name);
            for (View tile : WidgetPanelKit.descendantsWithId(row, R.id.settings_tile)) said.add(String.valueOf(tile.getContentDescription()));
            assertEquals("the button's icon choices, in order", want, said);
        });
        for (int i = 0; i < NAMES.length; i++) {
            int k = i;
            onView(tileAt(R.id.settings_button_icons_1, k)).perform(scrollTo()).check(matches(isDisplayed())).check((tile, missing) -> {
                if (missing != null) throw missing;
                assertEquals(NAMES[k] + " is the chosen tile", k == chosen, tile.createAccessibilityNodeInfo().isChecked());
                if (k >= DRAWN.length) return;
                View picture = ((ViewGroup) tile).getChildAt(0);
                assertTrue("the " + NAMES[k] + " tile shows a picture: " + picture, picture instanceof ImageView);
                assertDraws(picture, DRAWN[k], ((ImageView) picture).getDrawable(), "the " + NAMES[k] + " tile's picture");
            });
        }
    }

    /** The button shows that drawn choice: its ground the choice's vector (a plain view: nothing, like the old star, can be written over it). */
    static ViewAssertion drawnAs(String choice) {
        return button(b -> assertDraws(b, choice, b.getBackground(), "the " + choice + " button"));
    }

    /**
     * {@code shown}, the view's own drawable, draws exactly what the vector ganimede_<choice> draws at the view's size: a copy of it
     * and the vector, both drawn off screen (the view keeps its bounds).
     */
    private static void assertDraws(View view, String choice, Drawable shown, String what) {
        int id = view.getResources().getIdentifier("ganimede_" + choice, "drawable", GanimedeRule.PKG);
        assertTrue("the app has no drawable ganimede_" + choice, id != 0);
        Drawable want = view.getContext().getDrawable(id);
        assertTrue("ganimede_" + choice + " is a vector, sharp at every size: " + want, want instanceof VectorDrawable);
        assertTrue(what + " has a picture", shown != null && shown.getConstantState() != null);
        int w = view.getWidth(), h = view.getHeight();
        assertTrue(what + " draws ganimede_" + choice,
                drawn(shown.getConstantState().newDrawable(view.getResources()), w, h).sameAs(drawn(want, w, h)));
    }

    private static Bitmap drawn(Drawable d, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, w, h);
        d.draw(new Canvas(b));
        return b;
    }

    /** The button, named Pulsante Ganimede, as the check sees it. */
    private static ViewAssertion button(Consumer<View> check) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the button's name", BUTTON, String.valueOf(view.getContentDescription()));
            check.accept(view);
        };
    }

    /** A preference listener signals the actual import completion, even if it finished before registration. */
    private void awaitCustom() {
        SharedPreferences prefs = ganimede.prefs();
        final class Saved implements IdlingResource, SharedPreferences.OnSharedPreferenceChangeListener {
            private ResourceCallback callback;
            @Override public String getName() { return "custom button image saved"; }
            @Override public boolean isIdleNow() { return "custom".equals(prefs.getString("fab_icon", null)); }
            @Override public void registerIdleTransitionCallback(ResourceCallback c) { callback = c; }
            @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
                if (isIdleNow() && callback != null) callback.onTransitionToIdle();
            }
        }
        Saved saved = new Saved();
        prefs.registerOnSharedPreferenceChangeListener(saved);
        IdlingRegistry.getInstance().register(saved);
        try { onIdle(); } finally {
            IdlingRegistry.getInstance().unregister(saved);
            prefs.unregisterOnSharedPreferenceChangeListener(saved);
        }
        assertEquals("custom", prefs.getString("fab_icon", null));
    }

    /** The person's own image is on the button: decoded off the main thread at a first start, then set (a wait on the view's state). */
    static void awaitOwnImage() {
        ViewConditionIdlingResource.await("the own image on the button", WidgetPanelKit.capture(R.id.ganimede_button),
                b -> b.getBackground() instanceof BitmapDrawable d && ButtonIcon.cached() != null && d.getBitmap() == ButtonIcon.cached());
        onView(withId(R.id.ganimede_button)).check(customImage());
    }

    static ViewAssertion customImage() {
        return button(b -> {
            assertTrue("custom choice draws the saved image", b.getBackground() instanceof BitmapDrawable);
            assertTrue("saved image is available", ButtonIcon.cached() != null);
            assertSame("the saved custom bitmap is attached to the view", ButtonIcon.cached(), ((BitmapDrawable) b.getBackground()).getBitmap());
        });
    }

    /** A big 8-bit gray PNG of fixed noise (~24 MB that do not compress), written row by row: slow to import. */
    private static void noisePng(OutputStream out, int width, int height) throws IOException {
        DataOutputStream png = new DataOutputStream(out);
        png.write(new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'});
        chunk(png, "IHDR", ByteBuffer.allocate(13).putInt(width).putInt(height).put((byte) 8).put((byte) 0)
                .put((byte) 0).put((byte) 0).put((byte) 0).array());
        ByteArrayOutputStream pixels = new ByteArrayOutputStream();
        Random random = new Random(20);
        byte[] row = new byte[width + 1];
        try (DeflaterOutputStream z = new DeflaterOutputStream(pixels)) {
            for (int y = 0; y < height; y++) {
                random.nextBytes(row);
                row[0] = 0; // filter: none
                z.write(row);
            }
        }
        chunk(png, "IDAT", pixels.toByteArray());
        chunk(png, "IEND", new byte[0]);
        png.flush();
    }

    private static void chunk(DataOutputStream png, String type, byte[] data) throws IOException {
        byte[] t = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(t);
        crc.update(data);
        png.writeInt(data.length);
        png.write(t);
        png.write(data);
        png.writeInt((int) crc.getValue());
    }
}
