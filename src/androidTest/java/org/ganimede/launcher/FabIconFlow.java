package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.ganimede.launcher.IconsCardFlow.tap;
import static org.ganimede.launcher.IconsCardFlow.tileAt;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertSame;
import static androidx.test.espresso.Espresso.onIdle;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.view.View;
import android.widget.TextView;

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
import java.util.Random;
import java.util.List;
import java.util.function.Consumer;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

/** F39 / issue 196: the same four button icons, now in one row in More.
 * Rule 23: inspect the view's drawable state (the bundled gray bitmap or the saved custom bitmap),
 * never screenshot pixels; asynchronous import completion is an event-driven IdlingResource.
 * The launcher-alias upgrade guard remains in 20-appicon.sh.
 */
@RunWith(AndroidJUnit4.class)
@SdkSuppress(minSdkVersion = 29) // MediaStore.Downloads
public final class FabIconFlow {
    private static final String BUTTON = "Pulsante Ganimede", STAR = "✳", GROUP = "Icona del pulsante: ";
    private static final String PICKED = "ganimede-fab-test-picked.png", LARGE = "ganimede-fab-test-large.png";
    private static final int PICKED_COLOUR = 0xFF18C89A;

    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void choosersOfferOnlyTheButtonIcon() throws Exception {
        ganimede.seed().commit();
        ganimede.launchHome();
        buttonPage();
        String[] names = {"Predefinita", "Grigia", "Colori", "Immagine personale…"};
        for (int i = 0; i < ButtonIcon.VALUES.length; i++) {
            String name = GROUP + names[i];
            onView(tile(ButtonIcon.VALUES[i])).perform(scrollTo()).check(matches(isDisplayed())).check((tile, missing) -> {
                if (missing != null) throw missing;
                assertEquals("the tile's accessible name", name, String.valueOf(tile.getContentDescription()));
            });
        }
        onView(withId(R.id.settings_button_icon_title)).perform(scrollTo()).check(matches(isDisplayed()));
        // the whole page's views, not only the screen: no chooser of the app's icon anywhere on it
        onView(withId(R.id.menu_sheet)).check((root, missing) -> {
            if (missing != null) throw missing;
            assertEquals("tiles on the page: only the button icon's", ButtonIcon.VALUES.length,
                    WidgetPanelKit.descendantsWithId(root, R.id.settings_tile).size());
        });
    }

    @Test
    public void grayReplacesTheStarAndDefaultRestoresIt() throws Exception {
        ganimede.seed().putString("fab_icon", "default").commit();
        ganimede.launchHome();
        starShown();

        choose("gray");
        assertEquals("the gray tile did not save fab_icon", "gray", ganimede.prefs().getString("fab_icon", null));
        ganimede.pressHome();
        onView(withId(R.id.ganimede_button)).check(button(b -> assertNotEquals("the gray button still shows the star", STAR, b.getText().toString())));
        onView(withId(R.id.ganimede_button)).check(grayImage());

        choose("default");
        assertEquals("the default tile did not save fab_icon", "default", ganimede.prefs().getString("fab_icon", null));
        ganimede.pressHome();
        starShown();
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
        onView(withId(R.id.ganimede_button)).check(button(b -> assertNotEquals("the imported image did not replace the star", STAR, b.getText().toString())));
    }

    @Test
    public void settingsPreviewDrawsTheHomeIcon() throws Exception {
        ganimede.seed().putString("fab_icon", "gray").commit();
        ganimede.launchHome();
        ganimede.openSettings();
        onView(withId(R.id.settings_preview_button)).check(grayImage());
        onView(withId(R.id.settings_preview_button)).check(button(b -> assertNotEquals("the preview's gray button still shows the star", STAR, b.getText().toString())));
    }

    private void buttonPage() throws InterruptedException {
        ButtonEditorKit.open(ganimede);
        ButtonEditorKit.more();
    }

    private void choose(String choice) throws InterruptedException {
        buttonPage();
        tap(tile(choice));
    }

    /** The tile of that fab_icon value: all four choices share one row in More. */
    private static Matcher<View> tile(String choice) {
        int index = List.of(ButtonIcon.VALUES).indexOf(choice);
        assertTrue("no " + choice + " among the button icons", index >= 0);
        return tileAt(R.id.settings_button_icons_1, index);
    }

    private static void starShown() {
        onView(withId(R.id.ganimede_button)).check(matches(isDisplayed()))
                .check(button(b -> assertEquals("the button shows no star", STAR, b.getText().toString())));
    }

    /** The button, named Pulsante Ganimede, as the check sees it. */
    private static ViewAssertion button(Consumer<TextView> check) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            assertEquals("the button's name", BUTTON, String.valueOf(view.getContentDescription()));
            check.accept((TextView) view);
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

    private static ViewAssertion grayImage() {
        return button(b -> {
            assertTrue("gray choice draws an image", b.getBackground() instanceof BitmapDrawable);
            BitmapDrawable want = (BitmapDrawable) b.getResources().getDrawable(R.drawable.ganimede_gray, b.getContext().getTheme());
            assertSame("the actual bundled gray bitmap is attached to the view", want.getBitmap(), ((BitmapDrawable) b.getBackground()).getBitmap());
        });
    }

    private static ViewAssertion customImage() {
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
