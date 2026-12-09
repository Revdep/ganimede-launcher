package org.ganimede.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.ComponentName;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Issue 245, rule 25: the user's configuration (ButtonEditorKit: SEED194 and their button, with their own image as on their
 * phone, here a test picture) after the update to the identity's icons. Black box: the drawer's icon as Android gives it to
 * any launcher (PackageManager), the button and its page by their ids. The vectors' colours are core IdentityIconsTest.
 */
@RunWith(AndroidJUnit4.class)
public final class IdentityIconsFlow {
    @Rule public final GanimedeRule ganimede = new GanimedeRule();

    @Test
    public void test00TheUsersConfigurationWithoutPersonalData() throws Exception {
        ButtonEditorKit.seed(ganimede);
        ganimede.launchHome();

        // the drawer's icon is the dark version: adaptive, on a full #2A1A14 ground, with the themed icon's layer
        Drawable icon = InstrumentationRegistry.getInstrumentation().getTargetContext().getPackageManager()
                .getActivityIcon(new ComponentName(GanimedeRule.PKG, GanimedeRule.PKG + ".IconDefault"));
        assertTrue("the drawer's icon is adaptive: " + icon, icon instanceof AdaptiveIconDrawable);
        Drawable ground = ((AdaptiveIconDrawable) icon).getBackground();
        assertTrue("the icon's ground is one full colour: " + ground, ground instanceof ColorDrawable);
        assertEquals("the icon's ground is the dark version's", Pictures.argb(0xFF2A1A14), Pictures.argb(((ColorDrawable) ground).getColor()));
        if (Build.VERSION.SDK_INT >= 33) assertNotNull("the icon has a themed layer", ((AdaptiveIconDrawable) icon).getMonochrome());

        // the Home's button keeps the user's own image, with nothing over it
        FabIconFlow.awaitOwnImage();

        // its page offers the identity's five choices, no Colori, the user's own image chosen
        ButtonEditorKit.open(ganimede);
        ButtonEditorKit.more();
        FabIconFlow.identityTiles(FabIconFlow.OWN_IMAGE);
    }
}
