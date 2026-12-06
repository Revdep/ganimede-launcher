package org.ganimede.launcher.core;

import java.util.Arrays;
import java.util.Map;

/**
 * "Aspetto del badge" (issue 161): its shape, bubble and text colour (alpha 0 = Automatico, as FolderLook.automatic) and
 * whether the bubble takes the colour of the count's band.
 */
public record BadgeLook(String shape, int bubble, int text, boolean byCount, BadgeBands bands) {
    public static final String SHAPE_KEY = "badge_shape", BUBBLE_KEY = "badge_bubble", TEXT_KEY = "badge_text",
            BY_COUNT_KEY = "badge_by_count", BANDS_KEY = "badge_bands";
    /** Tonda, Quadrata, Goccia; the first is the default. */
    public static final String[] SHAPES = {"round", "square", "teardrop"};

    /** The saved look; anything missing or unknown as the default: round, Automatic colours, one colour (by count only when saved on, issue 230), default bands. */
    public static BadgeLook read(Map<String, ?> prefs) {
        Object shape = prefs.get(SHAPE_KEY), bubble = prefs.get(BUBBLE_KEY), text = prefs.get(TEXT_KEY), bands = prefs.get(BANDS_KEY);
        return new BadgeLook(Arrays.asList(SHAPES).contains(shape) ? (String) shape : SHAPES[0],
                bubble instanceof Integer ? (Integer) bubble : 0, text instanceof Integer ? (Integer) text : 0,
                Boolean.TRUE.equals(prefs.get(BY_COUNT_KEY)), BadgeBands.decode(bands instanceof String ? (String) bands : null));
    }

    /** The five values as saved. */
    public Map<String, Object> prefs() {
        return Map.of(SHAPE_KEY, shape, BUBBLE_KEY, bubble, TEXT_KEY, text, BY_COUNT_KEY, byCount, BANDS_KEY, bands.encode());
    }

    /** The bubble's colour for a count: its band's, or with the switch off the bubble colour (Automatic: the bands' red). */
    public int fill(int count) {
        if (byCount) return bands.colorFor(count);
        return FolderLook.automatic(bubble) ? BadgeBands.RED : bubble;
    }

    /** The count's colour on that fill: the chosen one, or Automatic black or white, whichever reads better (always 4.5:1 or more). */
    public int textOn(int fill) {
        if (!FolderLook.automatic(text)) return text;
        return Colors.contrast(0xFF000000, fill) >= Colors.contrast(Colors.WHITE, fill) ? 0xFF000000 : Colors.WHITE;
    }

    /**
     * The bubble's corners for its height, in GradientDrawable.setCornerRadii's order (top-left, top-right, bottom-right,
     * bottom-left; x and y each): Tonda a pill, Quadrata a sixth of the height, Goccia a pill whose outer top corner (the
     * icon's top end, where the badge sits: right, or left right to left) is sharp. From the mock's 24 dp "Sagoma".
     */
    public float[] corners(float height, boolean rtl) {
        float[] out = new float[8];
        Arrays.fill(out, shape.equals("square") ? height / 6 : height / 2);
        if (shape.equals("teardrop")) {
            int at = rtl ? 0 : 2;
            out[at] = out[at + 1] = 0;
        }
        return out;
    }

    /** Whether a backup may bring the value back under the key: a listed shape, readable bands; other keys aren't ruled here. */
    static boolean allows(String key, String value) {
        if (key.equals(SHAPE_KEY)) return Arrays.asList(SHAPES).contains(value);
        return !key.equals(BANDS_KEY) || BadgeBands.parse(value).isPresent();
    }
}
