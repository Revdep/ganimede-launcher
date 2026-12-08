package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

import java.util.List;

/** What the Privacy line on the settings home says about the permissions that are switched on but not allowed. */
public class PermissionSummaryTest {
    public static void testNoMissingPermissionSaysEverythingIsAllowed() {
        eq("All allowed", PermissionSummary.text(List.of()), "text for none");
    }

    public static void testOneMissingPermissionIsSingular() {
        eq("Missing permission: %s", PermissionSummary.text(List.of("Contacts")), "text for one");
    }

    public static void testSeveralMissingPermissionsArePlural() {
        List<String> two = List.of("Default home app", "Contacts");
        eq("Missing permissions: %s", PermissionSummary.text(two), "text for two");
    }
}
