package org.ganimede.launcher.core;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.ganimede.launcher.Expect.eq;

/** The unread counter on an icon. */
public class BadgeTest {
    private static final Map<String, Integer> UNREAD = Map.of("telegram@0", 2, "whatsapp@0", 3, "whatsapp@10", 4);

    private static int unread(String group) {
        return UNREAD.getOrDefault(group, 0);
    }

    public static void testAFolderShowsTheSumOfItsApps() {
        eq(5, Badge.sum(List.of("telegram@0", "whatsapp@0"), BadgeTest::unread), "Telegram 2 + WhatsApp 3");
        eq(2, Badge.sum(List.of("telegram@0", "quiet@0"), BadgeTest::unread), "an app without notifications adds nothing");
        eq(0, Badge.sum(List.of(), BadgeTest::unread), "an empty folder: 0");
    }

    public static void testOneAppCountsOnceHoweverManyOfItsIconsAreInside() {
        eq(3, Badge.sum(List.of("whatsapp@0", "whatsapp@0"), BadgeTest::unread),
                "two launcher icons of one app share its notifications: counted once");
    }

    public static void testTheSameAppInAnotherProfileIsAnotherApp() {
        eq(7, Badge.sum(List.of("whatsapp@0", "whatsapp@10"), BadgeTest::unread), "personal 3 + work 4");
    }

    public static void testAnEntryThatIsNoAppAddsNothing() {
        eq(2, Badge.sum(Arrays.asList("telegram@0", null), BadgeTest::unread), "a shortcut or an uninstalled app: no group");
    }

    public static void testTheBadgeTextIsExactUpTo99ThenNinetyNinePlus() {
        eq(null, Badge.text(0), "0: no badge");
        eq("1", Badge.text(1), "one");
        eq("9", Badge.text(9), "9 is no longer the cap");
        eq("10", Badge.text(10), "10 shown as it is");
        eq("99", Badge.text(99), "the cap itself is shown");
        eq("99+", Badge.text(100), "above the cap");
        eq("99+", Badge.text(123), "far above the cap");
    }

    public static void testOverhangIsFourDpAtEveryIconSize() {
        eq(4, Badge.OVERHANG_DP, "above the icon and past its end edge");
    }

    public static void testHeightFollowsHalfTheIconInFourDpStepsWithinTwelveToTwentyFour() {
        eq(12, Badge.heightDp(20), "smallest icon: minimum badge height");
        eq(16, Badge.heightDp(32), "half a 32 dp icon");
        eq(20, Badge.heightDp(44), "half a 44 dp icon: ties round down");
        eq(24, Badge.heightDp(56), "56 dp icon: maximum badge height");
        eq(24, Badge.heightDp(80), "largest icon: maximum badge height");
        eq(12, Badge.heightDp(28), "14 dp rounds down to 12");
        eq(16, Badge.heightDp(29), "14.5 dp rounds up to 16");
        eq(20, Badge.heightDp(43), "21.5 dp rounds down to 20");
        eq(24, Badge.heightDp(45), "22.5 dp rounds up to 24");
    }
}
