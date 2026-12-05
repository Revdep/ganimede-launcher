package org.ganimede.launcher.core;

/** Keeps the complete title and summary side by side only when both fit. */
public final class MoreRow {
    /** All widths use the same unit; spacing includes the summary's horizontal padding. */
    public static boolean stacked(float titleWidth, float summaryWidth, int spacing, int availableWidth) {
        return titleWidth + summaryWidth + spacing > availableWidth;
    }

    private MoreRow() {}
}
