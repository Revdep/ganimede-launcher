package org.ganimede.launcher;

import org.ganimede.launcher.core.BadgeBands;
import org.ganimede.launcher.core.BadgeLook;
import org.ganimede.launcher.core.Choices;
import org.ganimede.launcher.core.Favourites;
import org.ganimede.launcher.core.FolderLook;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * "Aspetto del badge" and "Modifica fascia" (issue 161): the controls over BadgeLook and BadgeBands, which hold every rule,
 * with a live preview of the badge on the four most used apps.
 */
final class SettingsBadge {
    /** The preview's counts: one in each default band. */
    private static final int[] COUNTS = {2, 6, 11, 15};
    private static final int ICON_DP = 48, ROW_ICON_DP = 40;
    /** What a band's colour chooses from: the default bands' colours, then the accents. */
    private static final int[] BAND_COLOURS = bandColours();

    private final SettingsKit kit;
    private List<Apps.Item> apps; // read once, off the main thread
    private int band; // the band "Modifica fascia" edits

    SettingsBadge(SettingsKit kit) {
        this.kit = kit;
    }

    private static int[] bandColours() {
        int[] accents = SettingsLook.accents(), out = new int[accents.length + 4];
        out[0] = BadgeBands.GREEN;
        out[1] = BadgeBands.YELLOW;
        out[2] = BadgeBands.ORANGE;
        out[3] = BadgeBands.RED;
        System.arraycopy(accents, 0, out, 4, accents.length);
        return out;
    }

    private static BadgeLook look(SettingsKit kit) {
        return BadgeLook.read(kit.prefs().getAll());
    }

    /** The "Aspetto del badge" row of Notifiche, a badge counting 6 in the chosen look beside it (mock screen 02). */
    static void row(SettingsKit kit, LinearLayout card) {
        LinearLayout r = kit.link(card, "bell", kit.ui.tr("Badge look"), kit.ui.tr("Shape and colours"), () -> kit.open(Page.BADGE_LOOK));
        r.setId(R.id.settings_badge_look);
        FrameLayout sample = new FrameLayout(kit.activity());
        Entries.addBadge(sample, 6, ROW_ICON_DP, look(kit));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginEnd(kit.ui.dp(8));
        r.addView(sample, r.getChildCount() - 1, lp); // before the ›
    }

    void page() {
        BadgeLook look = look(kit);
        LinearLayout c = kit.card();
        kit.sub(c, kit.ui.tr("Preview"));
        LinearLayout preview = new LinearLayout(kit.activity());
        preview.setId(R.id.badge_preview);
        preview.setPadding(kit.ui.dp(8), 0, kit.ui.dp(8), kit.ui.dp(12));
        c.addView(preview, new LinearLayout.LayoutParams(-1, -2));
        if (apps != null) showApps(preview, look);
        else Apps.named(kit.activity(), l -> { // only the latest ask is answered: the page built last
            apps = l;
            showApps(preview, look);
        });

        kit.sub(c, kit.ui.tr("Shape"));
        String[] shapes = {kit.ui.tr("Round"), kit.ui.tr("Square"), kit.ui.tr("Teardrop")};
        LinearLayout strip = kit.tiles(c, shapes.length, Choices.index(BadgeLook.SHAPES, look.shape()), shapes, shapes,
                i -> shape(new BadgeLook(BadgeLook.SHAPES[i], look.bubble(), look.text(), look.byCount(), look.bands()).corners(kit.ui.dp(24), rtl()), look.fill(COUNTS[1])),
                i -> kit.put(BadgeLook.SHAPE_KEY, BadgeLook.SHAPES[i]), true);
        for (int i = 0; i < shapes.length; i++) {
            strip.getChildAt(i).setId(R.id.badge_shape);
            strip.getChildAt(i).setTag(BadgeLook.SHAPES[i]);
        }

        int[] colors = FolderControls.colours();
        String[] names = FolderControls.colourNames(kit);
        ids(FolderControls.swatches(kit, c, kit.ui.tr("Bubble colour"), colors, names, FolderControls.picked(colors, look.bubble()),
                v -> FolderLook.automatic(v) ? BadgeBands.RED : v, v -> kit.put(BadgeLook.BUBBLE_KEY, v)), R.id.badge_bubble);
        int automaticText = new BadgeLook(look.shape(), look.bubble(), 0, look.byCount(), look.bands()).textOn(look.fill(COUNTS[1]));
        ids(FolderControls.swatches(kit, c, kit.ui.tr("Text colour"), colors, names, FolderControls.picked(colors, look.text()),
                v -> FolderLook.automatic(v) ? automaticText : v, v -> kit.put(BadgeLook.TEXT_KEY, v)), R.id.badge_text);

        c = kit.card();
        kit.toggle(c, kit.ui.tr("Colour by count"), look.byCount() ? null : kit.ui.tr("Uses the bubble colour"), BadgeLook.BY_COUNT_KEY, true, kit::render);
        if (!look.byCount()) return;
        BadgeBands bands = look.bands();
        List<BadgeBands.Band> list = bands.list();
        String[] bandNames = bandNames();
        SettingsSamples samples = new SettingsSamples(kit);
        for (int i = 0; i < list.size(); i++) {
            int k = i;
            BadgeBands.Band b = list.get(i);
            TextView range = kit.text(range(b), 17, kit.ui.pal().text);
            range.setId(R.id.badge_band_range);
            int named = Choices.index(BAND_COLOURS, b.color());
            LinearLayout r = kit.row(c, null, 0, range, kit.summary(named < 0 ? null : bandNames[named]), null);
            r.setId(R.id.badge_band);
            r.setTag(i);
            LinearLayout.LayoutParams dot = new LinearLayout.LayoutParams(kit.ui.dp(24), kit.ui.dp(24));
            dot.setMarginEnd(kit.ui.dp(16));
            r.addView(samples.swatch(b.color()), 0, dot);
            FrameLayout bin = kit.glyphButton("trash", 0, kit.ui.tr("Delete band") + " " + range(b));
            bin.setId(R.id.badge_band_delete);
            bin.setOnClickListener(v -> saveBands(bands.remove(k)));
            SettingsKit.usable(bin, list.size() > 1); // the only band stays
            r.addView(bin);
            FrameLayout edit = kit.glyphButton("edit", 0, kit.ui.tr("Edit band") + " " + range(b));
            edit.setId(R.id.badge_band_edit);
            edit.setOnClickListener(v -> {
                band = k;
                kit.open(Page.BAND);
            });
            r.addView(edit);
        }
        kit.row(c, "plus", kit.ui.tr("Add band"), null, () -> saveBands(bands.add())).setId(R.id.badge_band_add);
    }

    /** "Modifica fascia": its "Da" as the band before leaves it, its "A" with − and + (none on the last), its colour, Delete. */
    void band() {
        List<BadgeBands.Band> list = look(kit).bands().list();
        band = Math.min(band, list.size() - 1); // a restore may have left fewer bands
        BadgeBands.Band b = list.get(band);
        LinearLayout c = kit.card("Notification range");
        TextView from = kit.text(String.valueOf(b.from()), 17, kit.ui.accentText());
        from.setId(R.id.badge_band_from);
        from.setEnabled(false); // it follows the band before: no gaps, no overlaps
        kit.row(c, null, 0, kit.text(kit.ui.tr("From"), 17, kit.ui.pal().text),
                kit.summary(band == 0 ? null : kit.ui.f("Follows the band before (%s)", range(list.get(band - 1)))), null).addView(from);
        if (band == list.size() - 1) kit.para(c, kit.ui.tr("The last band has no “To”: it means “and more”."), 14, kit.ui.pal().subText);
        else kit.stepper(c, kit.ui.tr("To"), b.to(), d -> {
            BadgeBands now = look(kit).bands(), next = now.setTo(band, now.list().get(band).to() + d);
            kit.save(BadgeLook.BANDS_KEY, next.encode()); // no page rebuild: the − or + being held stays
            return next.list().get(band).to();
        }).setId(R.id.badge_band_to);

        ids(FolderControls.swatches(kit, kit.card(), kit.ui.tr("Band colour"), BAND_COLOURS, bandNames(), Choices.index(BAND_COLOURS, b.color()),
                v -> v, v -> saveBands(look(kit).bands().setColor(band, v))), R.id.badge_band_color);

        LinearLayout remove = kit.row(kit.card(), "trash", kit.ui.tr("Delete band"), null, () -> {
            kit.save(BadgeLook.BANDS_KEY, look(kit).bands().remove(band).encode());
            kit.activity().onBackPressed(); // back on "Aspetto del badge", the band before lengthened
        });
        remove.setId(R.id.badge_band_remove);
        SettingsKit.usable(remove, list.size() > 1);
    }

    /** The band "Modifica fascia" shows, kept for the screen Android builds again (rotation). */
    void save(Bundle out) { out.putInt("badge_band", band); }

    void reopen(Bundle in) { band = in.getInt("badge_band"); }

    private void saveBands(BadgeBands bands) {
        kit.put(BadgeLook.BANDS_KEY, bands.encode());
    }

    private String[] bandNames() {
        String[] accents = kit.tr(SettingsLook.accentNames()), out = new String[accents.length + 4];
        out[0] = kit.ui.tr("Green");
        out[1] = kit.ui.tr("Yellow");
        out[2] = kit.ui.tr("Orange");
        out[3] = kit.ui.tr("Red");
        System.arraycopy(accents, 0, out, 4, accents.length);
        return out;
    }

    /** "1–3", the last "13+". */
    private static String range(BadgeBands.Band b) {
        return b.to() == BadgeBands.OPEN ? b.from() + "+" : b.from() + "–" + b.to();
    }

    private static void ids(LinearLayout strip, int id) {
        for (int i = 0; i < strip.getChildCount(); i++) strip.getChildAt(i).setId(id);
    }

    private boolean rtl() {
        return kit.activity().getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    /** A shape tile's picture: a 24 dp bubble with those corners. */
    private View shape(float[] corners, int color) {
        View v = new View(kit.activity());
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadii(corners);
        g.setColor(color);
        v.setBackground(g);
        v.setLayoutParams(new LinearLayout.LayoutParams(kit.ui.dp(24), kit.ui.dp(24)));
        return v;
    }

    /** The four most used apps (the "use:" counts the A–Z list sorts by), most used first, each with a badge in this look. */
    private void showApps(LinearLayout preview, BadgeLook look) {
        Map<String, Apps.Item> byKey = new HashMap<>();
        List<String> keys = new ArrayList<>();
        for (Apps.Item it : Apps.visible(apps, kit.prefs())) {
            byKey.put(it.key, it);
            keys.add(it.key);
        }
        List<String> top = Favourites.mostUsed(keys, k -> kit.prefs().getInt("use:" + k, 0), COUNTS.length);
        int size = kit.ui.dp(ICON_DP);
        for (int i = 0; i < top.size(); i++) {
            Apps.Item it = byKey.get(top.get(i));
            LinearLayout app = new LinearLayout(kit.activity());
            app.setOrientation(LinearLayout.VERTICAL);
            app.setGravity(Gravity.CENTER_HORIZONTAL);
            app.setId(R.id.badge_preview_app);
            app.setTag(it.key);
            ImageView icon = new ImageView(kit.activity());
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            // shortcut: four icons resolved on the main thread (a picked icon is a disk read); off it if this page ever shows more
            Apps.resolveIcon(kit.activity(), kit.prefs(), it);
            Icons.apply(icon, it.icon, it.fromPack, it.category, it.info.getUser(), kit.ui.look, kit.ui.pal().text, kit.ui.accent, size);
            FrameLayout box = Entries.iconBox(icon, size, true);
            Entries.addBadge(box, COUNTS[i], ICON_DP, look);
            app.addView(box);
            TextView name = kit.text(Apps.label(kit.prefs(), it), 12, kit.ui.pal().subText);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setGravity(Gravity.CENTER);
            app.addView(name, new LinearLayout.LayoutParams(-1, -2));
            preview.addView(app, new LinearLayout.LayoutParams(0, -2, 1));
        }
    }
}
