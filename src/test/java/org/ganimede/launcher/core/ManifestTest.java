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
        Matcher m = Pattern.compile("<activity\\s[^>]*android:name=\"\\.MainActivity\"[^>]*>").matcher(manifest());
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

    private static String manifest() throws IOException {
        return Files.readString(Path.of("src/main/AndroidManifest.xml"), StandardCharsets.UTF_8);
    }

    /**
     * Issue 233 (was the e2e 20-appicon upgrade step): one app-drawer entry, the .IconDefault alias enabled in the
     * manifest, so an upgrade from any older build (which had IconGray/IconColour) leaves exactly one; MainActivity is HOME.
     */
    public static void testTheOnlyLauncherEntryIsTheEnabledDefaultAlias() throws IOException {
        String xml = manifest();
        Matcher m = Pattern.compile("(?s)<(activity|activity-alias)\\s[^>]*?(/>|>.*?</\\1>)").matcher(xml);
        Set<String> launchers = new TreeSet<>(), homes = new TreeSet<>();
        while (m.find()) {
            Matcher n = Pattern.compile("android:name=\"([^\"]*)\"").matcher(m.group());
            n.find();
            String component = m.group(1) + " " + n.group(1);
            if (m.group().contains("android.intent.category.LAUNCHER"))
                launchers.add(component + (m.group().contains("android:enabled=\"true\"") ? " enabled" : ""));
            if (m.group().contains("android.intent.category.HOME")) homes.add(component);
        }
        eq(Set.of("activity-alias .IconDefault enabled"), launchers, "the components with a LAUNCHER intent-filter");
        eq(Set.of("activity .MainActivity"), homes, "the components with a HOME intent-filter");
        eq(false, xml.contains("IconGray") || xml.contains("IconColour"), "IconGray or IconColour still declared");
    }

    /** Issue 233: after an upgrade, UpgradeReceiver (MY_PACKAGE_REPLACED, not exported) puts the launcher alias back. */
    public static void testTheUpgradeReceiverHearsOnlyOurOwnReplacement() throws IOException {
        Matcher m = Pattern.compile("(?s)<receiver\\s[^>]*android:name=\"\\.UpgradeReceiver\"[^>]*>.*?</receiver>").matcher(manifest());
        if (!m.find()) throw new AssertionError("UpgradeReceiver is declared with an intent-filter");
        eq(true, m.group().contains("android:exported=\"false\""), "UpgradeReceiver is not exported");
        eq(true, m.group().contains("android.intent.action.MY_PACKAGE_REPLACED"), "UpgradeReceiver hears MY_PACKAGE_REPLACED");
    }
}
