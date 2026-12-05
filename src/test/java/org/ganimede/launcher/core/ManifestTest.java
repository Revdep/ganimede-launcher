package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The Home activity as the manifest declares it (the tests run from the module's directory). */
public class ManifestTest {
    /** MainActivity's android:configChanges, as a set of names. */
    private static Set<String> homeConfigChanges() throws IOException {
        String manifest = Files.readString(Path.of("src/main/AndroidManifest.xml"), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("<activity\\s[^>]*android:name=\"\\.MainActivity\"[^>]*>").matcher(manifest);
        if (!m.find()) throw new AssertionError("MainActivity is declared in the manifest");
        Matcher c = Pattern.compile("android:configChanges=\"([^\"]*)\"").matcher(m.group());
        return c.find() ? new TreeSet<>(Set.of(c.group(1).split("\\|"))) : Set.of();
    }

    /**
     * Issue 220: a SIM change (mcc, mnc), a keyboard or d-pad (navigation) and a fold or window resize (smallestScreenSize)
     * do not destroy and rebuild the Home; language, font size and display size still do (they are not listed).
     */
    public static void testHomeSurvivesSimNavigationAndScreenChanges() throws IOException {
        Set<String> have = homeConfigChanges();
        Set<String> missing = new TreeSet<>(Set.of("mcc", "mnc", "navigation", "smallestScreenSize",
                "orientation", "screenSize", "screenLayout", "keyboard", "keyboardHidden", "uiMode"));
        missing.removeAll(have);
        eq(Set.of(), missing, "configChanges MainActivity handles itself");
        Set<String> rebuilt = new TreeSet<>(have);
        rebuilt.retainAll(Set.of("locale", "layoutDirection", "fontScale", "density", "fontWeightAdjustment"));
        eq(Set.of(), rebuilt, "changes that must still rebuild the Home");
    }
}
