package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

/** Customize's Undo. */
public class BricksTest {
    /** Rule 27, CI 47576681716: the tabs use short names; the sheet keeps the full part title. */
    public static void testTabsHaveShortNamesAndTheSheetTheFullName() {
        eq("Screen", Bricks.tabTitle("Whole screen"), "short screen tab");
        eq("Weather", Bricks.tabTitle(Bricks.find("line").title()), "issue 217 approved weather tab");
        eq("Date and weather", Bricks.find("line").title(), "full weather sheet title");
        eq("Apps", Bricks.tabTitle(Bricks.find("apps").title()), "apps tab");
        eq("Apps", Bricks.find("apps").title(), "full apps sheet title");
        for (Bricks.Spec s : Bricks.of())
            if (!s.id().equals("line")) eq(s.title(), Bricks.tabTitle(s.title()), s.id() + " keeps its name");
    }

    public static void testCancelRestoresEveryThemeKey() {
        for (String k : Preferences.THEME_KEYS) yes(Preferences.UNDO_KEYS.contains(k), "undo covers theme key " + k);
    }

    private static Bricks.Spec spec(String id) {
        for (Bricks.Spec s : Bricks.of()) if (s.id().equals(id)) return s;
        throw new AssertionError("no brick " + id);
    }

    /** Issue 194: the percent steppers go by 5 within their limits and land on multiples of 5. */
    public static void testStepperFivesWithinRange() {
        eq(150, Bricks.step(150, 1, 5, 60, 150), "names at 150 % stay there on +");
        eq(60, Bricks.step(60, -1, 5, 60, 150), "names at 60 % stay there on -");
        eq(25, Bricks.step(20, 1, 5, 20, 95), "column height 20 % goes to 25 on +");
        eq(105, Bricks.step(103, 1, 5, 60, 150), "103 + goes to the next multiple of 5");
        eq(100, Bricks.step(103, -1, 5, 60, 150), "103 - goes to the previous multiple of 5");
    }

    public static void testTable() {
        eq("clock", Bricks.of()[0].id(), "the home starts with the clock");
        eq(6, Bricks.of().length, "clock, date and weather, next events, media player, apps, alphabet");
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (Bricks.Spec s : Bricks.of()) ids.add(s.id());
        eq(Magnets.IDS, ids, "the parts, top to bottom as they start");
    }

    /** Issue 184 spec 6: the prototype's sizes, steps and limits; places in m_<part>_x/y. */
    public static void testThePrototypesSizes() {
        Object[][] want = {{"clock", "clock_dp", 40, 160, 72, 4}, {"line", "line_size", 12, 30, 16, 1}, {"event", "event_size", 12, 24, 16, 1},
                {"media", "media_size", 12, 24, 15, 1}, {"apps", "icon_size", 20, 80, 44, 4}, {"alpha", "alpha_size", 10, 20, 12, 1}};
        for (Object[] w : want) {
            Bricks.Spec s = spec((String) w[0]);
            eq(w[1], s.ksize(), w[0] + " size key");
            eq(new int[]{(int) w[2], (int) w[3], (int) w[4], (int) w[5]}, new int[]{s.smin(), s.smax(), s.sdef(), s.sstep()}, w[0] + " min, max, start, step");
            eq("m_" + w[0] + "_x", s.kx(), w[0] + " x key");
            eq("m_" + w[0] + "_y", s.ky(), w[0] + " y key");
        }
    }

    /** What a backup accepts is what Settings offers: a restored file cannot reach a size the editor cannot. */
    public static void testBackupLimitsAreTheLimitsSettingsOffers() {
        for (Bricks.Spec s : Bricks.of()) limits(s.ksize(), s.smin(), s.smax());
        limits("icon_size", Bricks.ICON_MIN, Bricks.ICON_MAX);
    }

    private static void limits(String key, int lo, int hi) {
        yes(Backup.fits(key, lo) && Backup.fits(key, hi), key + " accepts both ends of what Settings offers");
        yes(!Backup.fits(key, lo - 1) && !Backup.fits(key, hi + 1), key + " refuses what Settings cannot reach");
    }

    private static java.util.List<String> pillIds(java.util.Map<String, String> names, java.util.Locale locale) {
        java.util.List<String> ids = new java.util.ArrayList<>();
        for (String[] p : Bricks.pills(t -> names.getOrDefault(t, t), locale)) ids.add(p[0]);
        return ids;
    }

    private static final java.util.Map<String, String> ITALIAN = java.util.Map.of("Whole screen", "Tutto lo schermo", "Clock", "Orologio",
            "Date and weather", "Data e meteo", "Media player", "Lettore musicale", "Next events", "Prossimi eventi", "Apps", "App",
            "Alphabet", "Alfabeto", "Folders", "Cartelle", "Themes", "Temi");

    /**
     * Issue 171: the strip is sorted by the name shown, "Whole screen" (not a part, the screen itself) stays first. Issue 238
     * (spec 4): Cartelle and Temi are tabs again, at C and at T.
     */
    public static void testPillsInAlphabeticalOrderItalian() {
        eq(java.util.List.of("screen", "alpha", "apps", "folders", "line", "media", "clock", "event", "look"), pillIds(ITALIAN, java.util.Locale.ITALIAN),
                "Alfabeto, App, Cartelle, Data e meteo, Lettore musicale, Orologio, Prossimi eventi, Temi after Tutto lo schermo");
    }

    public static void testPillsInAlphabeticalOrderEnglish() {
        eq(java.util.List.of("screen", "alpha", "apps", "clock", "line", "folders", "media", "event", "look"), pillIds(java.util.Map.of(), java.util.Locale.ENGLISH),
                "Alphabet, Apps, Clock, Date and weather, Folders, Media player, Next events, Themes after Whole screen");
    }

    /** The order is the locale's (case and accents folded), not the code points': "abc" < "Alphabet", "Écoute" between "Date" and "Fiche". */
    public static void testPillsSortByTheLocalesRulesNotByCodePoints() {
        eq(java.util.List.of("screen", "apps", "alpha", "line", "clock", "folders", "media", "event", "look"),
                pillIds(java.util.Map.of("Apps", "abc", "Clock", "Écoute"), java.util.Locale.ENGLISH),
                "abc, Alphabet, Date and weather, Écoute, Folders, Media player, Next events, Themes");
    }

    /** What the home stacks does not change: only the strip is sorted. */
    public static void testThePartsKeepTheHomesOrderWhileThePillsAreSorted() {
        pillIds(java.util.Map.of(), java.util.Locale.ENGLISH);
        eq("clock", Bricks.of()[0].id(), "of() stays top to bottom");
        eq("alpha", Bricks.of()[Bricks.of().length - 1].id(), "of() stays top to bottom");
    }

    /** A part Customize moves must be taken back by its Undo: every key of every part is in UNDO_KEYS. */
    public static void testUndoCoversEveryKeyOfEveryPart() {
        for (Bricks.Spec s : Bricks.of()) {
            yes(Preferences.UNDO_KEYS.contains(s.kx()), "undo covers " + s.kx());
            yes(Preferences.UNDO_KEYS.contains(s.ky()), "undo covers " + s.ky());
            yes(Preferences.UNDO_KEYS.contains(s.ksize()), "undo covers " + s.ksize());
        }
        yes(Preferences.UNDO_KEYS.contains("music_on_headset"), "the music apps switch moved into the media player's page: undo covers it");
    }

    /** Fable c5 M1: a touch target is never under 48 dp, whatever its icon. */
    public static void testATargetIsAtLeast48Dp() {
        eq(48, Bricks.target(40), "a dock slot of a 20 dp icon (20 + 20)");
        eq(48, Bricks.target(44), "a list row of a 20 dp icon");
        eq(72, Bricks.target(72), "a taller content keeps its height");
    }

    public static void testUndoCoversHearingAidsChangedOnTheMediaPage() {
        yes(Preferences.UNDO_KEYS.contains("music_hearing_aids"), "Customize Undo must restore hearing aids too");
    }

    public static void testUndoCoversTheMusicAppsChosenOnTheMediaPage() {
        yes(Preferences.UNDO_KEYS.contains("music_apps"), "Customize Undo must restore the chosen music app set too");
    }

    /**
     * Spec 184: the sheet under the preview stays whole on a 360 dp phone at the largest font (CI 47219863413: in Italian
     * the Move row got 63 of its 126 px). The preview (2/5 of a 2424 px screen: 969 px) gives the sheet what it lacks and
     * takes back, up to its own height, what the page leaves free.
     */
    public static void testThePreviewGivesThePinnedSheetTheRoomItLacks() {
        eq(969, Bricks.previewHeight(969, 969, 300, 0), "room enough: the preview keeps its height");
        eq(969 - 107, Bricks.previewHeight(969, 969, 0, 107), "the sheet lacks 107 px: the preview is 107 px shorter");
        eq(862, Bricks.previewHeight(969, 862, 0, 0), "once the sheet fits it stays so");
        eq(862 + 50, Bricks.previewHeight(969, 862, 50, 0), "a shorter sheet leaves 50 px: the preview takes them back");
        eq(969, Bricks.previewHeight(969, 862, 400, 0), "never taller than its own height");
        eq(0, Bricks.previewHeight(969, 100, 0, 500), "never below nothing");
    }

    /**
     * Rule 27, issue 238 (PersonalizeFaderLayoutFlow.previewLeftControlsRight, CI 47908510735): Customize's preview asks for
     * the height of a miniature min(268 dp, window − 144 dp) wide (the 96 dp column and the margins beside it) in the
     * phone's shape; dp rounded to px as Ui.dp does. The CI phone: 1080 × 2424 px at 2.625 (268 dp = 704 px, 144 dp = 378 px).
     */
    public static void testCustomizesPreviewAsksFor268DpOrWhatTheColumnAndMarginsLeave() {
        eq(1576, Bricks.customizeHeight(1080, 1080, 2424, 2.625f), "the CI phone: 1080 − 378 = 702 px < 704 wide, 702 × 2424 / 1080 = 1575.6 px tall");
        eq(858, Bricks.customizeHeight(1600, 1600, 2560, 2f), "a tablet: 268 dp = 536 px < 1600 − 288, 536 × 2560 / 1600 = 857.6 px tall");
        eq(1404, Bricks.customizeHeight(1080, 1080, 2340, 3f), "a 360 dp phone: 1080 − 432 = 648 px < 804 wide, 648 × 2340 / 1080 = 1404 px tall");
        eq(1576, Bricks.customizeHeight(0, 1080, 2424, 2.625f), "a window not laid out yet (width 0): the screen's width");
        eq(0, Bricks.customizeHeight(300, 1080, 2424, 2.625f), "a window narrower than the column and the margins (300 < 378 px): no preview, never a negative height");
    }

    /**
     * Rule 27, issue 238 (user, 7/12: the 80 dp button stays, the preview is shorter by about 32 dp and that is accepted):
     * the miniature keeps the phone's shape, so the height the pinned controls leave it limits its width too.
     */
    public static void testThePreviewShortenedForThePinnedControlsIsNarrowerInThePhonesShape() {
        eq(702, Bricks.previewWidth(1576, 1080, 2424), "at its full height on the CI phone: 1576 × 1080 / 2424 = 702.2 px, min(268, window − 144) dp");
        eq(665, Bricks.previewWidth(Bricks.previewHeight(1576, 1576, 0, 84), 1080, 2424),
                "the controls lack 32 dp = 84 px: 1492 px tall, 1492 × 1080 / 2424 = 664.8 px wide, narrower than 702");
        eq(536, Bricks.previewWidth(858, 1600, 2560), "the tablet: 858 × 1600 / 2560 = 536.25 px, its 268 dp");
        eq(0, Bricks.previewWidth(0, 1080, 2424), "no height left: no width");
    }

    /*
     * Issue 248, defect D1 (CI 48307409413: ButtonFaderLayoutFlow.switchedOffTheColumnIsOffAndTheButtonHidden and
     * SettingsPagesFlow.buttonPageFromSettings, "settings_button_toggle" not displayed). Spec 3: on the button page the
     * preview gives up the height the part that scrolls under the pinned controls needs for its rows, so the switch row
     * "Mostra il pulsante Ganimede" is whole without a scroll; Customize's part that scrolls has no rows and asks nothing.
     * Bricks.scrollFree(has, needs, rows) is what that part leaves the preview, Bricks.previewHeight's free: what it has
     * less what its rows need with the box's padding (negative: what they lack), all it has when it has no rows.
     * The CI phone, 1080 x 2424 px at 2.625 (Ui.dp rounds): the switch row is 56 dp = 147 px (the title, 17 sp on one line,
     * is 52 px + 2 x 12 dp padding = 116 px, under the row's least), the box's padding 12 + 24 dp = 32 + 63 = 95 px: 242 px.
     */

    /**
     * The CI phone leaves the part that scrolls 8 dp = 21 px (the preview at its 1576 px); the platform's cases leave it
     * nothing: landscape 800 x 360 dp (2100 x 945 px, a preview of 704 x 945 / 2100 = 316.8 px), a 360 x 640 dp phone
     * (945 x 1680 px, 567 x 1680 / 945 = 1008 px) and the CI phone at Android's 200 % font, where the title, 17 sp = 29 dp
     * on the non-linear scale (76.125 px), is 970 px of Roboto in less than 869 px (1080 less the box's 2 x 42, the row's
     * 53 + 42 and the switch's 32 px margin): two lines of 71 + 19 = 90 px, a row of 2 x 90 + 64 = 244 px, 339 px with
     * the padding.
     */
    public static void testThePreviewGivesTheButtonPagesSwitchRowWhatItLacks() {
        eq(-221, Bricks.scrollFree(21, 242, 1), "the CI phone: the switch row and the padding need 242 px, the part that scrolls has 21: it lacks 221");
        eq(1355, Bricks.previewHeight(1576, 1576, Bricks.scrollFree(21, 242, 1), 0), "the CI phone: the preview gives those 221 px, 1576 − 221");
        eq(-242, Bricks.scrollFree(0, 242, 1), "landscape and the 360 x 640 dp phone: nothing left, the row and the padding lack all their 242 px");
        eq(75, Bricks.previewHeight(317, 317, Bricks.scrollFree(0, 242, 1), 0), "landscape 800 x 360 dp: 317 − 242");
        eq(766, Bricks.previewHeight(1008, 1008, Bricks.scrollFree(0, 242, 1), 0), "a 360 x 640 dp phone: 1008 − 242");
        eq(-339, Bricks.scrollFree(0, 339, 1), "the 200 % font: the two-line row and the padding lack 339 px");
        eq(1237, Bricks.previewHeight(1576, 1576, Bricks.scrollFree(0, 339, 1), 0), "the 200 % font on the CI phone: 1576 − 339");
    }

    /** Once the switch row is whole the preview stays; more room (a taller window) goes back to it past the row's need only. */
    public static void testOnceTheSwitchRowIsWholeThePreviewTakesBackOnlyWhatTheRowLeaves() {
        eq(0, Bricks.scrollFree(242, 242, 1), "the part that scrolls has the row's 242 px: nothing to give, nothing to take");
        eq(1355, Bricks.previewHeight(1576, 1355, Bricks.scrollFree(242, 242, 1), 0), "so the shortened preview keeps its 1355 px");
        eq(58, Bricks.scrollFree(300, 242, 1), "300 px for a 242 px need: 58 px spare");
        eq(1413, Bricks.previewHeight(1576, 1355, Bricks.scrollFree(300, 242, 1), 0), "the preview takes back those 58 px, not the row's");
    }

    /**
     * Customize's part that scrolls is its box with no rows, 12 + 24 dp of padding (95 px): it asks nothing, the preview
     * takes all it has as before (issue 238: on the CI phone the pinned controls lack 84 px, the preview is 1492 px).
     */
    public static void testCustomizesPartThatScrollsHasNoRowsAndAsksNothing() {
        eq(0, Bricks.scrollFree(0, 95, 0), "nothing left and no rows: its padding is no need, nothing lacks");
        eq(1492, Bricks.previewHeight(1576, 1576, Bricks.scrollFree(0, 95, 0), 84), "Customize's preview stays 1576 − 84, as in issue 238");
        eq(21, Bricks.scrollFree(21, 95, 0), "21 px and no rows: all 21 are the preview's to take back");
    }

    /** Rule 27: SettingsPagesFlow.previewButtonCannotLeaveTheWizard, without a tap on the small preview. */
    public static void testPreviewButtonCannotLeaveTheWizard() {
        eq(false, Bricks.openButtonFromPreview(3, false), "W_FAVS keeps the wizard");
        eq(false, Bricks.openButtonFromPreview(4, false), "W_ICONS keeps the wizard");
        eq(false, Bricks.openButtonFromPreview(5, false), "W_FONT keeps the wizard");
        eq(false, Bricks.openButtonFromPreview(6, false), "W_CLOCK keeps the wizard");
        eq(false, Bricks.openButtonFromPreview(7, false), "W_BUTTON is still a wizard step, not the button settings page");
    }

    public static void testPreviewButtonOpensItsSettingsPageOnlyOnceOutsideTheWizard() {
        eq(true, Bricks.openButtonFromPreview(-1, false), "a settings preview opens the button page");
        eq(false, Bricks.openButtonFromPreview(-1, true), "the button page cannot stack itself");
    }

    /**
     * Issue 188, spec 1: on the wizard's favourites step the list has at least 2/5 of the screen. A 2400 px screen: the
     * preview asks for 960 px (2/5, as the other steps) and gives up what the list lacks of its 960 px.
     */
    public static void testPreviewHeightFavouritesStep() {
        eq(960, Bricks.favouritesPreview(960, 960, 1000, 2400), "the list has 1000 px, more than 960: the preview keeps 960");
        eq(400, Bricks.favouritesPreview(960, 960, 400, 2400), "the list has 400 px: the preview gives it 560 and keeps 400");
        eq(400, Bricks.favouritesPreview(960, 400, 960, 2400), "once the list has its 960 px the preview stays at 400");
        eq(100, Bricks.favouritesPreview(960, 960, 100, 2400), "the list has 100 px: the preview gives it 860 and keeps 100");
        eq(0, Bricks.favouritesPreview(960, 900, 0, 2400), "the list starts at the bottom edge: the whole preview is not enough, never below nothing");
    }


    /**
     * Spec 184 point 7, CI 47243979240: the events' three rows and the date line fit their box in pixels as the layout
     * rounds them: the line in whole pixels (Roboto: ascent 0.9277 em, descent 0.2441 em, each rounded as
     * Paint.getFontMetricsInt does), each 4 dp padding rounded to pixels, the box's dp rounded up to pixels. With no
     * more than one dp spare.
     */
    public static void testTextRowsFitTheirBoxInPixels() {
        java.util.List<String> cramped = new java.util.ArrayList<>(), loose = new java.util.ArrayList<>();
        for (float d : new float[]{1, 1.5f, 2, 2.625f, 3, 3.5f})
            for (int sp = 12; sp <= 30; sp++)
                for (int rows : new int[]{1, 3}) {
                    float em = sp * d;
                    int line = Math.round(0.9277f * em) + Math.round(0.2441f * em);
                    int need = rows * (line + 2 * Math.round(Bricks.TEXT_PAD * d)), dp = Bricks.textRowsDp(rows, line, d);
                    String at = rows + "x" + sp + "sp@" + d + ": " + need + "px in " + dp + "dp";
                    if ((int) Math.ceil(dp * d) < need) cramped.add(at);
                    if ((dp - 1) * d >= need) loose.add(at);
                }
        eq(java.util.List.of(), cramped, "boxes shorter than their rows");
        eq(java.util.List.of(), loose, "boxes with more than one dp spare");
    }

    /**
     * CI 47551479081, the wizard's favourites step never idle. Pixel 9 numbers of its screenshot: screen 2424 px, the list
     * needs 969 (2/5), 738 px between the preview and the list, a 1975 px page. When the list's top follows the height the
     * preview was given, the step settles at once (268 px, and 268 again). When the preview also counts a mark placed one
     * layout late (the button's 48 dp target hanging 63 px past a small miniature), the list's top lags and the height
     * keeps changing frame after frame; hence SettingsPreview takes the miniature's height alone.
     */
    public static void testTheFavouritesStepSettlesWhenTheListFollowsThePreviewsHeight() {
        int screen = 2424, want = screen * 2 / 5, above = 738, page = 1975;
        int p = Bricks.favouritesPreview(want, want, page - (above + want), screen);
        eq(268, p, "one step: the list gets its 969 px");
        eq(268, Bricks.favouritesPreview(want, p, page - (above + p), screen), "and the next frame changes nothing");
        int now = want, before = want;
        java.util.Set<Integer> late = new java.util.TreeSet<>();
        for (int frame = 0; frame < 200; frame++) {
            int top = above + Math.max(now, before + 63 - Math.round(0.067f * before)); // the mark of the layout before
            before = now;
            now = Bricks.favouritesPreview(want, now, page - top, screen);
            if (frame >= 150) late.add(now);
        }
        yes(late.size() > 1, "with the late mark it still changes after 150 frames: " + late);
    }

    /**
     * lot-1205c point 17, CI 47558782031: the preview keeps main's padding (4 dp above, 8 below the miniature), so its
     * height and every layout under it are main's; a mark whose 48 dp target pokes out of it (the button's, centred near
     * the bottom of a small miniature) is reached through its parent (a TouchDelegate on the part outside), never by a
     * bigger preview. Wizard numbers of the CI screenshot: preview 1080 x 278 px, the button's target 460, 211 to 586, 337.
     */
    public static void testThePreviewKeepsMainsHeightAndTheButtonsWholeTargetIsReached() {
        eq(4, Bricks.PREVIEW_PAD_TOP, "main's padding above the miniature (dp)");
        eq(8, Bricks.PREVIEW_PAD_BOTTOM, "and below it (dp)");
        yes(Bricks.pokesOut(460, 211, 586, 337, 1080, 278), "the target ends 59 px under the preview: its parent hands those touches to it");
        yes(!Bricks.pokesOut(460, 100, 586, 226, 1080, 278), "a target inside the preview needs no help");
        yes(Bricks.pokesOut(-10, 100, 116, 226, 1080, 278) && Bricks.pokesOut(460, -5, 586, 121, 1080, 278), "past the start or the top too");
    }

    /**
     * lot-1205c point 16b, rule 27 (WizardFavouritesFlow.scrolledTheListTakesTheScreenUnderTheSearch, CI 47555221976:
     * swipeUp refused, the list is taller than the screen): spec 188 point 2 on the page's numbers. The list is never
     * shorter than the page under the bar, so the page scrolls far enough for the bar to reach the top; scrolled past its
     * place the bar moves down with the page and stays at its top, and the list fills the page under it.
     */
    public static void testScrolledTheFavouritesListTakesThePageUnderTheSearch() {
        int page = 1975, barTop = 900, bar = 150;
        for (int rows : new int[]{700, 3000}) { // a short list (or a search that keeps few rows) and a long one
            int list = Math.max(rows, Bricks.listLeast(page, bar)), maxScroll = barTop + bar + list - page;
            yes(maxScroll >= barTop, rows + " px of rows: the page scrolls the bar to the top: " + maxScroll + " >= " + barTop);
            for (int scroll : new int[]{barTop, (barTop + maxScroll) / 2, maxScroll}) {
                eq(0, barTop - scroll + Bricks.searchShift(scroll, barTop), rows + " px, scrolled " + scroll + ": the bar at the page's top");
                yes(barTop + bar - scroll + list >= page, rows + " px, scrolled " + scroll + ": the list reaches the page's bottom");
            }
        }
        eq(0, Bricks.searchShift(100, barTop), "not scrolled to it yet: the bar stays in its place");
    }
}
