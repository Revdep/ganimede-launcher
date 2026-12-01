package org.ganimede.launcher.core;

/** Host width and provider height, in the same units as the host's available space. */
public record WidgetSize(int width, int height) {
    /** Width fills the page; four square cells across the portrait window determine the target rows' natural height. */
    public static WidgetSize natural(int minWidth, int minHeight, int columns, int rows, int portraitWidth,
                                     int paddingX, int paddingY, int maxResizeWidth, int availableWidth) {
        int cell = Math.max(1, portraitWidth / 4);
        int height = Math.max(Math.max(1, minHeight + paddingY), rows * cell);
        int limit = maxResizeWidth > 0 && maxResizeWidth >= minWidth
                ? Math.min(availableWidth, maxResizeWidth + paddingX) : availableWidth;
        return new WidgetSize(Math.max(1, limit), height);
    }

    /** RemoteViews relayout rather than scale: each axis has its own limit. */
    public WidgetSize fit(int availableWidth, int availableHeight) {
        return new WidgetSize(Math.max(1, Math.min(width, availableWidth)),
                Math.max(1, Math.min(height, availableHeight)));
    }
}
