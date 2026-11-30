package org.ganimede.launcher.core;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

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

    public static void testStaysReadableOnTheSmallestIcon() {
        yes(Badge.TEXT_SP >= 10, "text of at least 10 sp");
        eq(20, Badge.HEIGHT_DP, "the counter keeps its size");
    }

    public static void testSmallIconsLetItStickOut() {
        eq(8, Badge.overhangDp(Bricks.ICON_MIN), "on a 20 dp icon the counter sticks out by 8 dp");
        eq(0, Badge.overhangDp(32), "from 32 dp up it sits inside, as before");
        eq(0, Badge.overhangDp(48), "a usual icon");
        for (int d = Bricks.ICON_MIN; d < Bricks.ICON_MAX; d++) yes(Badge.overhangDp(d) >= Badge.overhangDp(d + 1), "never grows with the icon: " + d);
    }
}
