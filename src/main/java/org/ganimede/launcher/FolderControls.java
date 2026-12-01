package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Choices;
import org.ganimede.launcher.core.FolderLook;

import android.content.SharedPreferences;
import android.widget.LinearLayout;

import java.util.function.IntConsumer;

/** The folder-look controls shared by Settings, the home-side folder dialog and (without columns) the widget panel. */
final class FolderControls {
    /** The global folder look {background, opacity, columns}; a folder's own values override it. */
    static int[] defaults(SharedPreferences prefs, boolean lightText) {
        return new int[]{prefs.getInt(FolderLook.BACKGROUND_KEY, FolderLook.DEFAULT_BACKGROUND),
                prefs.getInt(FolderLook.ALPHA_KEY, FolderLook.defaultAlpha(lightText)),
                prefs.getInt(FolderLook.COLUMNS_KEY, FolderLook.DEFAULT_COLUMNS)};
    }

    static void add(SettingsKit kit, LinearLayout card, int background, int alpha, int columns,
            IntConsumer setBackground, IntConsumer setAlpha, IntConsumer setColumns) {
        int[] palette = FolderLook.palette(SettingsLook.accents()), colors = new int[palette.length + 1];
        System.arraycopy(palette, 0, colors, 1, palette.length);
        String[] names = new String[colors.length];
        names[0] = kit.ui.tr("Automatic");
        String[] accentNames = kit.tr(SettingsLook.accentNames());
        System.arraycopy(accentNames, 0, names, 1, accentNames.length);
        names[names.length - 1] = kit.ui.tr("Black");
        SettingsSamples samples = new SettingsSamples(kit);

        kit.sub(card, kit.ui.tr("Background colour"));
        kit.tiles(card, colors.length, FolderLook.automatic(background) ? 0 : Choices.index(colors, background), names,
                i -> samples.swatch(FolderLook.resolve(colors[i], 100, 1, FolderLook.DEFAULT_BACKGROUND, 100, 1,
                        kit.ui.systemDark()).color()),
                i -> setBackground.accept(colors[i]));
        // Stable ids on real colour tiles; the missing explicit choices are added in the green phase.
        android.view.ViewGroup strip = (android.view.ViewGroup) ((android.view.ViewGroup)
                card.getChildAt(card.getChildCount() - 1)).getChildAt(0);
        for (int i = 0; i < colors.length; i++) {
            if (FolderLook.automatic(colors[i])) strip.getChildAt(i).setId(R.id.folder_background_automatic);
            if (colors[i] == 0xFFFFFFFF) strip.getChildAt(i).setId(R.id.folder_background_white);
            if (colors[i] == 0xFF000000) strip.getChildAt(i).setId(R.id.folder_background_amoled);
            if (colors[i] == 0xFF201A33) strip.getChildAt(i).setId(R.id.folder_background_dark_blue);
        }
        kit.slider(card, kit.ui.tr("Background opacity (%)"), alpha, 0, 100, setAlpha);
        if (setColumns != null) kit.slider(card, kit.ui.tr("Columns"), columns, 1, 5, setColumns);
    }

    /** The folders' default icon size, or null while folders follow the general icon size. */
    static Integer iconDefault(SharedPreferences prefs) {
        return prefs.contains(FolderLook.ICON_KEY) ? prefs.getInt(FolderLook.ICON_KEY, 0) : null;
    }

    /** The icon size of a level ({@code own}, null when it inherits {@code inherited}); reset makes it inherit again. */
    static void iconSize(SettingsKit kit, LinearLayout card, Integer own, int inherited, IntConsumer set, Runnable reset) {
        kit.inheritingSlider(card, kit.ui.tr("Icon size"), own, inherited, Bricks.ICON_MIN, Bricks.ICON_MAX, Bricks.STEP, set, reset);
    }

    private FolderControls() {}
}
