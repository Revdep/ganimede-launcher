package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Choices;
import org.ganimede.launcher.core.FolderLook;
import org.ganimede.launcher.core.WidgetPages;

import android.content.SharedPreferences;
import android.widget.LinearLayout;

import java.util.function.IntConsumer;
import java.util.function.IntUnaryOperator;

/** The folder-look controls shared by the folder sheet (FolderSheet), the Ganimede button's dialog and (without columns) the widget panel. */
final class FolderControls {
    /** The global folder look {background, opacity, columns}; a folder's own values override it. */
    static int[] defaults(SharedPreferences prefs, boolean lightText) {
        return new int[]{prefs.getInt(FolderLook.BACKGROUND_KEY, FolderLook.DEFAULT_BACKGROUND),
                prefs.getInt(FolderLook.ALPHA_KEY, FolderLook.defaultAlpha(lightText)),
                prefs.getInt(FolderLook.COLUMNS_KEY, FolderLook.DEFAULT_COLUMNS)};
    }

    static void add(SettingsKit kit, LinearLayout card, int background, int alpha, int columns,
            IntConsumer setBackground, IntConsumer setAlpha, IntConsumer setColumns) {
        colours(kit, card, background, setBackground);
        kit.slider(card, kit.ui.tr("Background opacity (%)"), alpha, 0, 100, setAlpha);
        card.getChildAt(card.getChildCount() - 1).setId(R.id.folder_alpha_control);
        if (setColumns != null) {
            kit.slider(card, kit.ui.tr("Columns"), columns, 1, 5, setColumns);
            card.getChildAt(card.getChildCount() - 1).setId(R.id.folder_columns_control);
        }
    }

    /** "Background colour": Automatic, white, AMOLED black, dark blue and the accents as tiles, {@code background} picked. */
    static void colours(SettingsKit kit, LinearLayout card, int background, IntConsumer setBackground) {
        int[] colors = colours();
        LinearLayout strip = swatches(kit, card, kit.ui.tr("Background colour"), colors, colourNames(kit), picked(colors, background),
                c -> FolderLook.resolve(c, 100, 1, FolderLook.DEFAULT_BACKGROUND, 100, 1, kit.ui.systemDark()).color(), setBackground);
        int[] ids = {R.id.folder_background_automatic, R.id.folder_background_white,
                R.id.folder_background_amoled, R.id.folder_background_dark_blue};
        for (int i = 0; i < ids.length; i++) strip.getChildAt(i).setId(ids[i]);
        for (int i = ids.length; i < colors.length; i++) {
            if (colors[i] == org.ganimede.launcher.core.Colors.ACCENT) strip.getChildAt(i).setId(R.id.folder_background_lavender);
            if (colors[i] == 0xFF8AB4F8) strip.getChildAt(i).setId(R.id.folder_background_sky);
            if (colors[i] == 0xFFF0F0F0) strip.getChildAt(i).setId(R.id.folder_background_theme_light);
        }
    }

    /** Automatic (0), white, AMOLED black, dark blue and the accents: what a folder's background and the badge's colours choose from. */
    static int[] colours() {
        int[] palette = FolderLook.palette(SettingsLook.accents()), colors = new int[palette.length + 1];
        System.arraycopy(palette, 0, colors, 1, palette.length);
        return colors;
    }

    /** The names of colours(), in the language shown. */
    static String[] colourNames(SettingsKit kit) {
        int[] colors = colours();
        String[] names = new String[colors.length];
        String[] leadingNames = kit.tr(new String[]{"Automatic", "White", "AMOLED black", "Dark blue"});
        System.arraycopy(leadingNames, 0, names, 0, leadingNames.length);
        String[] accentNames = kit.tr(SettingsLook.accentNames());
        System.arraycopy(accentNames, 0, names, leadingNames.length, accentNames.length);
        names[Choices.index(colors, 0xFFF0F0F0)] = kit.ui.tr("Light grey");
        return names;
    }

    /** The tile of colours() a chosen colour picks: 0 for any Automatic value, -1 for a colour of its own. */
    static int picked(int[] colors, int chosen) {
        return FolderLook.automatic(chosen) ? 0 : Choices.index(colors, chosen);
    }

    /**
     * A titled strip of colour tiles: colors[i] named names[i], drawn as {@code shown} makes it and tagged with it (an
     * Integer), the tile at {@code at} picked; a tap gives its colour to {@code pick}.
     */
    static LinearLayout swatches(SettingsKit kit, LinearLayout card, String title, int[] colors, String[] names, int at,
            IntUnaryOperator shown, IntConsumer pick) {
        SettingsSamples samples = new SettingsSamples(kit);
        kit.sub(card, title);
        LinearLayout strip = kit.tiles(card, colors.length, at, names, i -> samples.swatch(shown.applyAsInt(colors[i])), i -> pick.accept(colors[i]));
        for (int i = 0; i < colors.length; i++) strip.getChildAt(i).setTag(colors[i]);
        return strip;
    }

    /** Every tile of a strip under one id, its colour in its tag (the badge's colour rows, the player's: tests find them so). */
    static void ids(LinearLayout strip, int id) {
        for (int i = 0; i < strip.getChildCount(); i++) strip.getChildAt(i).setId(id);
    }

    /** The panel gear and Settings share the same background and opacity controls. */
    static void panel(SettingsKit kit, LinearLayout card, Runnable changed) {
        keyed(kit, card, WidgetPages.BACKGROUND_KEY, WidgetPages.ALPHA_KEY, FolderLook.defaultAlpha(kit.ui.light()), changed);
    }

    /** Background and opacity (no columns) of a part that keeps them under its own two settings. */
    static void keyed(SettingsKit kit, LinearLayout card, String backgroundKey, String alphaKey, int defaultAlpha, Runnable changed) {
        add(kit, card, kit.prefs().getInt(backgroundKey, FolderLook.DEFAULT_BACKGROUND), kit.prefs().getInt(alphaKey, defaultAlpha), 0,
                v -> { kit.save(backgroundKey, v); changed.run(); },
                v -> { kit.save(alphaKey, v); changed.run(); }, null);
    }

    /** Every folder's value under a folder's JSON {@code key} (the setting "folder_" + key), or null while folders follow Ganimede's. */
    static Integer every(SharedPreferences prefs, String key) {
        return prefs.contains("folder_" + key) ? prefs.getInt("folder_" + key, 0) : null;
    }

    /** The icon size of a level ({@code own}, null when it inherits {@code inherited}); reset makes it inherit again. */
    static void iconSize(SettingsKit kit, LinearLayout card, Integer own, int inherited, IntConsumer set, Runnable reset) {
        kit.inheritingSlider(card, kit.ui.tr("Icon size"), own, inherited, Bricks.ICON_MIN, Bricks.ICON_MAX, Bricks.STEP, set, reset);
        card.getChildAt(card.getChildCount() - 1).setId(R.id.folder_icon_control);
    }

    private FolderControls() {}
}
