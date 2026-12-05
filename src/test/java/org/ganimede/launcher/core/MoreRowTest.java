package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.nio.file.Path;

public class MoreRowTest {
    /** The complete text's width at {@code px}, measured with the carried Roboto, without Android or a system font fallback. */
    private static float width(String text, float px) throws Exception {
        Font font = Font.createFont(Font.TRUETYPE_FONT, Path.of("src/main/assets/fonts/Roboto.ttf").toFile());
        return (float) font.deriveFont(px).getStringBounds(text, new FontRenderContext(null, true, true)).getWidth();
    }

    public static void testItalianButtonMoreKeepsTitleAndSummaryWholeAtLargestFont() throws Exception {
        float scale = 2f;
        float title = width("Altro per Pulsante Ganimede", 16 * scale);
        float summary = width("Icona · Gesti", 13 * scale);
        int phoneWidth = 360;
        yes(MoreRow.stacked(title, summary, 12, phoneWidth),
                "at 200% even the whole 360 dp window cannot hold both texts: give the summary its own line");
        yes(MoreRow.stacked(title, summary, 12, phoneWidth - 32),
                "page padding and the chevron cannot make the texts fit side by side");
        int enoughForBoth = (int) Math.ceil(title + summary + 12);
        yes(!MoreRow.stacked(title, summary, 12, enoughForBoth),
                "keep both texts on one row when their complete widths fit");
    }

    public static void testOnlyWrapsWhenTheCompleteTextsAndSpacingDoNotFit() {
        eq(false, MoreRow.stacked(200, 148, 12, 360), "an exact fit stays on one row");
        eq(true, MoreRow.stacked(200, 148.25f, 12, 360), "even fractional overflow needs two rows");
        eq(false, MoreRow.stacked(200, 148.25f, 12, 361), "a wider row fits both whole texts");
    }

    /**
     * Issue 201, Specifica 12 (rule 27: was the last check of FolderCustomizeFaderFlow.atTheLargestFontTheTilesWrapThreeAndTwo):
     * the "Personalizza cartella" sheet's two pills, SettingsKit.pill (13 sp, letter spacing 0.04 em, 18 dp padding each side),
     * stand one above the other when MoreRow.stacked says they do not fit side by side, 8 dp apart, in the sheet's content
     * width (the window less 32 dp: 380 dp on a 412 dp phone, 328 dp on a 360 dp one). All in dp at the font's scale.
     */
    private static float pill(String text, float scale) throws Exception {
        float px = 13 * scale;
        return width(text, px) + 0.04f * px * text.length() + 2 * 18;
    }

    public static void testFolderSheetPillsStandOneAboveTheOtherAtTheLargestFont() throws Exception {
        float defaults = pill("Usa i valori predefiniti", 2), close = pill("Chiudi", 2);
        yes(MoreRow.stacked(defaults, close, 8, 412 - 32),
                "at 200 % \"Usa i valori predefiniti\" (" + defaults + " dp) and \"Chiudi\" (" + close + " dp) do not fit the 380 dp of a 412 dp phone: one above the other");
    }

    public static void testFolderSheetPillsStaySideBySideAtTheNormalFont() throws Exception {
        float defaults = pill("Usa i valori predefiniti", 1), close = pill("Chiudi", 1);
        yes(!MoreRow.stacked(defaults, close, 8, 360 - 32),
                "at 100 % both pills (" + defaults + " + " + close + " dp) fit side by side even in the 328 dp of a 360 dp phone");
        yes(!MoreRow.stacked(defaults, close, 8, 412 - 32), "and in the 380 dp of a 412 dp phone");
    }
}
