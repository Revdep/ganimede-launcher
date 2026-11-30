package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;

import androidx.test.espresso.ViewAssertion;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SdkSuppress;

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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.IntPredicate;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;

/**
 * F39, the Ganimede button's icon (was e2e/sections/20-appicon.sh; its upgrade-from-main step stays there, S1).
 * Each check of the shell section, and the assertion that replaced it:
 * <pre>
 * Icon choosers: only the button icon is offered, every tile has its group-qualified accessible name
 *   the tile is named 'Icona del pulsante: Predefinita|Grigia|Colori|Immagine personale…' (4)  choosersOfferOnlyTheButtonIcon: tile(...)
 *   the page offers Icona del pulsante                                                        ... withText("Icona del pulsante")
 *   the page has no Icona dell'app chooser                                                    ... doesNotExist on the whole page
 * Ganimede button icon: gray image replaces the star; default restores it
 *   the default button starts with ✳                       grayReplacesTheStarAndDefaultRestoresIt: star shown
 *   the button icon chooser offers gray                     ... tile "Grigia" clicked, fab_icon gray
 *   gray button icon no longer shows the ✳ text             ... no ✳ on the home
 *   gray button icon has a gray centre pixel                ... centre(GRAY)
 *   the button icon chooser offers default                  ... tile "Predefinita" clicked, fab_icon default
 *   after a visible gray icon, default brings ✳ back        ... star shown
 * Ganimede button icon: a picked image is saved and displayed
 *   the picked image saves fab_icon = custom                pickedImageIsSavedAndDisplayed: awaitCustom
 *   custom button centre matches the picked image colour    ... centre(PICKED)
 * Ganimede button icon: finishing a slow import updates Home without another action
 *   the import ended and saved fab_icon = custom            slowImportUpdatesHomeWithoutAnotherAction: awaitCustom (the pref's own event)
 *   the live Home button shows the imported image           ... no ✳ on the home
 * Ganimede button icon: the Settings preview draws the same icon as the home
 *   the preview's button is named Pulsante Ganimede         settingsPreviewDrawsTheHomeIcon: button found by description
 *   the preview's gray button has a gray centre pixel       ... centre(GRAY)
 *   the preview's gray button no longer shows the ✳ text    ... no ✳ in Settings
 * </pre>
 * The section's cleanup checks (alias, exact prefs, private image) stay with S1, the only step left that changes them;
 * here GanimedeRule starts each test from its own state.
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
        for (String choice : new String[]{"Predefinita", "Grigia", "Colori", "Immagine personale…"})
            onView(withContentDescription(GROUP + choice)).perform(scrollTo()).check(matches(isDisplayed()));
        onView(withText("Icona del pulsante")).perform(scrollTo()).check(matches(isDisplayed()));
        // the whole page's views, not only the screen: no chooser of the app's icon anywhere on it
        onView(withText("Icona dell'app")).check(doesNotExist());
        for (String choice : new String[]{"Predefinita", "Grigia", "Colori"})
            onView(withContentDescription("Icona dell'app: " + choice)).check(doesNotExist());
    }

    @Test
    public void grayReplacesTheStarAndDefaultRestoresIt() throws Exception {
        ganimede.seed().putString("fab_icon", "default").commit();
        ganimede.launchHome();
        starShown();

        choose("Grigia");
        assertEquals("the gray tile did not save fab_icon", "gray", ganimede.prefs().getString("fab_icon", null));
        ganimede.pressHome();
        onView(withText(STAR)).check(doesNotExist());
        onView(withContentDescription(BUTTON)).check(centre("gray button icon centre, expected gray", FabIconFlow::gray));

        choose("Predefinita");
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
        CountDownLatch custom = customSaved();

        choose("Immagine personale…");
        ganimede.awaitResumed(ganimede.settingsClass(), () -> Picker.pick(PICKED));
        awaitCustom(custom, 10);

        ganimede.pressHome();
        onView(withContentDescription(BUTTON)).check(centre("custom button centre, expected #18C89A", FabIconFlow::picked));
    }

    @Test
    public void slowImportUpdatesHomeWithoutAnotherAction() throws Exception {
        ganimede.seed().putString("fab_icon", "default").commit();
        ganimede.download(LARGE, out -> noisePng(out, 6000, 4000));
        ganimede.launchHome();
        CountDownLatch custom = customSaved();

        choose("Immagine personale…");
        // Android hands the picked file to Settings only once Settings is back in front: Home pressed before that starts no import
        ganimede.awaitResumed(ganimede.settingsClass(), () -> Picker.pick(LARGE));
        ganimede.pressHome(); // without waiting for the import: Home may come before or after its end, the checks hold either way
        awaitCustom(custom, 30);
        onView(withText(STAR)).check(doesNotExist());
    }

    @Test
    public void settingsPreviewDrawsTheHomeIcon() throws Exception {
        ganimede.seed().putString("fab_icon", "gray").commit();
        ganimede.launchHome();
        ganimede.openSettings();
        onView(withContentDescription(BUTTON)).check(centre("the preview's button centre, expected the gray image", FabIconFlow::gray));
        onView(withText(STAR)).check(doesNotExist());
    }

    private void buttonPage() throws InterruptedException {
        ganimede.openSettings();
        Tap.text(BUTTON);
        onView(withText("Mostra il pulsante Ganimede")).check(matches(isDisplayed()));
    }

    private void choose(String choice) throws InterruptedException {
        buttonPage();
        Tap.described(GROUP + choice);
    }

    private static void starShown() {
        onView(allOf(withContentDescription(BUTTON), withText(STAR))).check(matches(isDisplayed()));
    }

    /** Counts down when fab_icon becomes custom: the app's own event, observed in its process. */
    private CountDownLatch customSaved() {
        SharedPreferences prefs = ganimede.prefs();
        CountDownLatch saved = new CountDownLatch(1);
        listener = (p, key) -> {
            if ("custom".equals(p.getString("fab_icon", null))) saved.countDown();
        };
        prefs.registerOnSharedPreferenceChangeListener(listener); // held weakly by the prefs: kept in the field
        return saved;
    }

    private SharedPreferences.OnSharedPreferenceChangeListener listener;

    private void awaitCustom(CountDownLatch saved, int seconds) throws InterruptedException {
        try {
            assertTrue("fab_icon is '" + ganimede.prefs().getString("fab_icon", null) + "' " + seconds + " s after the pick, expected custom",
                    saved.await(seconds, TimeUnit.SECONDS));
        } finally {
            ganimede.prefs().unregisterOnSharedPreferenceChangeListener(listener);
        }
        assertEquals("custom", ganimede.prefs().getString("fab_icon", null));
    }

    /** The view's centre pixel as it draws itself. */
    private static ViewAssertion centre(String what, IntPredicate expected) {
        return (view, missing) -> {
            if (missing != null) throw missing;
            Bitmap b = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            view.draw(new Canvas(b));
            int p = b.getPixel(b.getWidth() / 2, b.getHeight() / 2);
            assertTrue(what + String.format(" (centre #%08X)", p), Color.alpha(p) == 255 && expected.test(p));
        };
    }

    /** The gray logo's core is a dark gray (#383838): no hue, neither black nor white. */
    private static boolean gray(int p) {
        int r = Color.red(p), g = Color.green(p), b = Color.blue(p);
        int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), avg = (r + g + b) / 3;
        return max - min <= 16 && avg >= 30 && avg <= 230;
    }

    private static boolean picked(int p) {
        return Math.abs(Color.red(p) - Color.red(PICKED_COLOUR)) <= 8 && Math.abs(Color.green(p) - Color.green(PICKED_COLOUR)) <= 8
                && Math.abs(Color.blue(p) - Color.blue(PICKED_COLOUR)) <= 8;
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
