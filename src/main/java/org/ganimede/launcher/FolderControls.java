package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Choices;
import org.ganimede.launcher.core.FolderLook;
import org.ganimede.launcher.core.WidgetPages;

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
        String[] leadingNames = kit.tr(new String[]{"Automatic", "White", "AMOLED black", "Dark blue"});
        System.arraycopy(leadingNames, 0, names, 0, leadingNames.length);
        String[] accentNames = kit.tr(SettingsLook.accentNames());
        System.arraycopy(accentNames, 0, names, leadingNames.length, accentNames.length);
        names[Choices.index(colors, 0xFFF0F0F0)] = kit.ui.tr("Light grey");
        SettingsSamples samples = new SettingsSamples(kit);

        kit.sub(card, kit.ui.tr("Background colour"));
        LinearLayout strip = kit.tiles(card, colors.length, FolderLook.automatic(background) ? 0 : Choices.index(colors, background), names,
                i -> samples.swatch(FolderLook.resolve(colors[i], 100, 1, FolderLook.DEFAULT_BACKGROUND, 100, 1,
                        kit.ui.systemDark()).color()),
                i -> setBackground.accept(colors[i]));
        int[] ids = {R.id.folder_background_automatic, R.id.folder_background_white,
                R.id.folder_background_amoled, R.id.folder_background_dark_blue};
        for (int i = 0; i < ids.length; i++) strip.getChildAt(i).setId(ids[i]);
        for (int i = ids.length; i < colors.length; i++) {
            if (colors[i] == org.ganimede.launcher.core.Colors.ACCENT) strip.getChildAt(i).setId(R.id.folder_background_lavender);
            if (colors[i] == 0xFF8AB4F8) strip.getChildAt(i).setId(R.id.folder_background_sky);
            if (colors[i] == 0xFFF0F0F0) strip.getChildAt(i).setId(R.id.folder_background_theme_light);
        }
        kit.slider(card, kit.ui.tr("Background opacity (%)"), alpha, 0, 100, setAlpha);
        card.getChildAt(card.getChildCount() - 1).setId(R.id.folder_alpha_control);
        if (setColumns != null) {
            kit.slider(card, kit.ui.tr("Columns"), columns, 1, 5, setColumns);
            card.getChildAt(card.getChildCount() - 1).setId(R.id.folder_columns_control);
        }
    }

    /**
     * Rows of apps before the scroll (0: Automatic, today's half height; up to what fits this screen with the level's
     * {@code icon} dp and {@code columns}) and the names' size in % (0: none) of a level.
     */
    static void rowsAndLabel(SettingsKit kit, LinearLayout card, int rows, int label, int icon, int columns,
            IntConsumer setRows, IntConsumer setLabel) {
        kit.slider(card, kit.ui.tr("Rows"), rows, 1, Folders.maxRows(kit.ui, icon, label, columns), 1, kit.ui.tr("Automatic"), setRows);
        card.getChildAt(card.getChildCount() - 1).setId(R.id.folder_rows_control);
        kit.slider(card, kit.ui.tr("Label size (%)"), label, FolderLook.LABEL_MIN, FolderLook.LABEL_MAX, FolderLook.LABEL_STEP,
                kit.ui.tr("None"), setLabel);
        card.getChildAt(card.getChildCount() - 1).setId(R.id.folder_label_control);
    }

    /** The panel gear and Settings share the same background and opacity controls. */
    static void panel(SettingsKit kit, LinearLayout card, Runnable changed) {
        keyed(kit, card, WidgetPages.BACKGROUND_KEY, WidgetPages.ALPHA_KEY, FolderLook.defaultAlpha(kit.ui.light()), changed);
    }

    /** Background and opacity (no columns) of a part that keeps them under its own two settings. */
    static void keyed(SettingsKit kit, LinearLayout card, String backgroundKey, String alphaKey, int defaultAlpha, Runnable changed) {
        add(kit, card, kit.prefs().getInt(backgroundKey, FolderLook.DEFAULT_BACKGROUND), kit.prefs().getInt(alphaKey, defaultAlpha), 0,
                v -> kit.put(backgroundKey, v),
                v -> { kit.save(alphaKey, v); changed.run(); }, null);
    }

    /** The folders' default icon size, or null while folders follow the general icon size. */
    static Integer iconDefault(SharedPreferences prefs) {
        return prefs.contains(FolderLook.ICON_KEY) ? prefs.getInt(FolderLook.ICON_KEY, 0) : null;
    }

    /** The icon size of a level ({@code own}, null when it inherits {@code inherited}); reset makes it inherit again. */
    static void iconSize(SettingsKit kit, LinearLayout card, Integer own, int inherited, IntConsumer set, Runnable reset) {
        kit.inheritingSlider(card, kit.ui.tr("Icon size"), own, inherited, Bricks.ICON_MIN, Bricks.ICON_MAX, Bricks.STEP, set, reset);
        card.getChildAt(card.getChildCount() - 1).setId(R.id.folder_icon_control);
    }

    private FolderControls() {}
}
