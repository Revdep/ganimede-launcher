package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.nio.file.Path;

public class MoreRowTest {
    public static void testItalianButtonMoreKeepsTitleAndSummaryWholeAtLargestFont() throws Exception {
        // Measure the complete Italian strings with the carried Roboto, without Android or a system font fallback.
        Font font = Font.createFont(Font.TRUETYPE_FONT, Path.of("src/main/assets/fonts/Roboto.ttf").toFile());
        FontRenderContext context = new FontRenderContext(null, true, true);
        float scale = 2f;
        float title = (float) font.deriveFont(16 * scale).getStringBounds("Altro per Pulsante Ganimede", context).getWidth();
        float summary = (float) font.deriveFont(13 * scale).getStringBounds("Icona · Gesti", context).getWidth();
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
}
