package org.ganimede.launcher.core;

/** Provider dimensions and proportional fitting, in the same units as the host's available space. */
public record WidgetSize(int width, int height) {
    /** Four square cells across the portrait window give targetCellWidth/Height their launcher size. */
    public static WidgetSize natural(int minWidth, int minHeight, int columns, int rows, int portraitWidth,
                                     int paddingX, int paddingY, int maxResizeWidth, int availableWidth) {
        int cell = Math.max(1, portraitWidth / 4);
        int width = Math.max(Math.max(1, minWidth + paddingX), columns * cell);
        int height = Math.max(Math.max(1, minHeight + paddingY), rows * cell);
        int limit = maxResizeWidth > 0 && maxResizeWidth >= minWidth
                ? Math.min(availableWidth, maxResizeWidth + paddingX) : availableWidth;
        return new WidgetSize(width, height).fit(limit, height);
    }

    /** Fit the whole widget, preserving its natural ratio instead of stretching it across the page. */
    public WidgetSize fit(int availableWidth, int availableHeight) {
        float scale = Math.min(1, Math.min(Math.max(1, availableWidth) / (float) width,
                Math.max(1, availableHeight) / (float) height));
        return new WidgetSize(Math.max(1, Math.round(width * scale)), Math.max(1, Math.round(height * scale)));
    }
}
