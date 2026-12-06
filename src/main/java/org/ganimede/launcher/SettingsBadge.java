package org.ganimede.launcher;

import org.ganimede.launcher.core.BadgeBands;
import org.ganimede.launcher.core.BadgeLook;
import org.ganimede.launcher.core.Choices;
import org.ganimede.launcher.core.Favourites;
import org.ganimede.launcher.core.FolderLook;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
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
    /** "Seconda di 4": a band's place among them, one line for each of BadgeBands.MAX. */
    private static final String[] PLACES = {"First of %d", "Second of %d", "Third of %d", "Fourth of %d", "Fifth of %d",
            "Sixth of %d", "Seventh of %d", "Eighth of %d"};

    private final SettingsKit kit;
    private List<Apps.Item> apps; // read off the main thread, again at each onResume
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

    /** The "Aspetto del badge" row of Notifiche, a badge counting 6 in the chosen look beside it (mock screen 02). */
    static void row(SettingsKit kit, LinearLayout card) {
        LinearLayout r = kit.link(card, "bell", kit.ui.tr("Badge look"), kit.ui.tr("Shape and colours"), () -> kit.open(Page.BADGE_LOOK));
        r.setId(R.id.settings_badge_look);
        r.addView(sample(kit, 6), r.getChildCount() - 1); // before the ›
    }

    /** A badge counting n in the chosen look, on its own, for a row's end. */
    private static FrameLayout sample(SettingsKit kit, int n) {
        FrameLayout sample = new FrameLayout(kit.activity());
        Entries.addBadge(sample, n, ROW_ICON_DP, kit.ui.badge);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMarginEnd(kit.ui.dp(8));
        sample.setLayoutParams(lp);
        return sample;
    }

    /** The app list is read again next time: an app may have come or gone while Settings was away. */
    void resume() { apps = null; }

    void page() {
        BadgeLook look = kit.ui.badge;
        LinearLayout c = kit.card();
        LinearLayout head = new LinearLayout(kit.activity());
        head.setGravity(Gravity.CENTER_VERTICAL);
        kit.sub(head, kit.ui.tr("Preview")).setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView live = kit.text(kit.ui.tr("Updates at once"), 13, kit.ui.accentText());
        live.setId(R.id.badge_preview_live);
        live.setPadding(0, kit.ui.dp(14), kit.ui.dp(20), kit.ui.dp(6));
        head.addView(live);
        c.addView(head);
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
        int chosen = Choices.index(BadgeLook.SHAPES, look.shape());
        LinearLayout strip = kit.tiles(c, shapes.length, chosen, shapes, shapes, i -> shape(new BadgeLook(BadgeLook.SHAPES[i],
                        look.bubble(), look.text(), look.byCount(), look.bands()).corners(kit.ui.dp(24), Ui.rtl(kit.activity())),
                        i == chosen ? kit.ui.accent : kit.ui.pal().subText),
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
        if (!look.byCount()) {
            kit.para(c, kit.ui.tr("The chosen colour applies to every badge."), 14, kit.ui.pal().subText).setId(R.id.badge_single_note);
            return;
        }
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
        LinearLayout add = kit.row(c, "plus", kit.ui.tr("Add band"), null, () -> saveBands(bands.add()));
        add.setId(R.id.badge_band_add);
        SettingsKit.usable(add, list.size() < BadgeBands.MAX);
    }

    /**
     * "Modifica fascia" (mock 05): the band and its place, its "Da" as the band before leaves it, its "A" with − and + (none
     * on the last), every band in a strip, its colour, Delete. − and + save without rebuilding the page (a hold keeps going),
     * so the texts that follow "A" are set again by {@code show}.
     */
    void band() {
        BadgeBands[] bands = {kit.ui.badge.bands()}; // as this page has saved them
        List<BadgeBands.Band> list = bands[0].list();
        band = Math.min(band, list.size() - 1); // a restore may have left fewer bands
        BadgeBands.Band b = list.get(band);
        TextView name = kit.text("", 17, kit.ui.pal().text);
        LinearLayout header = kit.row(kit.card(), null, 0, name, kit.summary(kit.ui.f(PLACES[band], list.size())), null);
        header.setId(R.id.badge_band_header);
        header.addView(sample(kit, b.from()));

        LinearLayout c = kit.card("Notification range");
        TextView from = kit.text(String.valueOf(b.from()), 17, kit.ui.accentText());
        from.setId(R.id.badge_band_from);
        from.setEnabled(false); // it follows the band before: no gaps, no overlaps
        kit.row(c, null, 0, kit.text(kit.ui.tr("From"), 17, kit.ui.pal().text),
                kit.summary(band == 0 ? null : kit.ui.f("Follows the band before (%s)", range(list.get(band - 1)))), null).addView(from);
        TextView next = band == list.size() - 1 ? null : kit.summary(" ");
        List<TextView> chips = new ArrayList<>();
        TextView gone = kit.summary(" ");
        TextView deleteTitle = kit.text(kit.ui.tr("Delete band"), 17, SettingsKit.BAD);
        LinearLayout last = new LinearLayout(kit.activity()); // Delete closes the page: built here for show, put at its end
        last.setOrientation(LinearLayout.VERTICAL);
        LinearLayout remove = kit.row(last, "trash", SettingsKit.BAD, deleteTitle, gone, () -> {
            kit.save(BadgeLook.BANDS_KEY, bands[0].remove(band).encode());
            kit.activity().onBackPressed(); // back on "Aspetto del badge", the band before lengthened
        });
        Runnable show = () -> {
            List<BadgeBands.Band> now = bands[0].list();
            name.setText(kit.ui.f("Band %s", range(now.get(band))));
            SettingsKit.describe(header, name, header.findViewById(R.id.settings_summary));
            if (next != null) next.setText(kit.ui.f("The next band starts from %d", now.get(band).to() + 1));
            for (int i = 0; i < chips.size(); i++) chips.get(i).setText(range(now.get(i)));
            gone.setText(now.size() == 1 ? kit.ui.tr("The only band stays") : band == 0 ? kit.ui.f("The next band starts from %d", 1) : band == now.size() - 1
                    ? kit.ui.tr("The band before becomes “and more”") : kit.ui.f("The band before grows up to %d", now.get(band).to()));
            SettingsKit.describe(remove, deleteTitle, gone);
        };
        if (next != null) kit.stepper(c, kit.ui.tr("To"), kit.ui.tr("End of band"), next, b.to(), d -> {
            bands[0] = bands[0].setTo(band, bands[0].list().get(band).to() + d);
            kit.save(BadgeLook.BANDS_KEY, bands[0].encode());
            show.run();
            return bands[0].list().get(band).to();
        }).setId(R.id.badge_band_to);
        kit.para(c, kit.ui.tr("The last band has no “To”: it means “and more”."), 14, kit.ui.pal().subText).setId(R.id.badge_band_last_note);

        LinearLayout strip = new LinearLayout(kit.activity());
        strip.setId(R.id.badge_band_strip);
        strip.setPadding(kit.ui.dp(16), kit.ui.dp(12), kit.ui.dp(16), kit.ui.dp(12));
        for (int i = 0; i < list.size(); i++) {
            TextView chip = kit.text("", 15, i == band ? kit.ui.pal().text : kit.ui.pal().subText);
            chip.setId(R.id.badge_band_chip);
            chip.setSelected(i == band);
            if (i == band) chip.setTypeface(Typeface.DEFAULT_BOLD);
            GradientDrawable dot = SettingsKit.oval(list.get(i).color());
            dot.setSize(kit.ui.dp(12), kit.ui.dp(12));
            chip.setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null);
            chip.setCompoundDrawablePadding(kit.ui.dp(6));
            chip.setPadding(kit.ui.dp(4), 0, kit.ui.dp(12), 0);
            strip.addView(chip);
            chips.add(chip);
        }
        HorizontalScrollView scroll = new HorizontalScrollView(kit.activity());
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(strip);
        kit.card("All bands, no gaps").addView(scroll);

        ids(FolderControls.swatches(kit, kit.card(), kit.ui.tr("Band colour"), BAND_COLOURS, bandNames(), Choices.index(BAND_COLOURS, b.color()),
                v -> v, v -> saveBands(bands[0].setColor(band, v))), R.id.badge_band_color);

        remove.setId(R.id.badge_band_remove);
        kit.card().addView(last);
        SettingsKit.usable(remove, list.size() > 1);
        show.run();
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
        out[3] = kit.ui.tr("Light red"); // the accents have a "Red" of their own (the user, 6/12)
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

    /** A shape tile's picture: a 24 dp bubble with those corners. */
    private View shape(float[] corners, int color) {
        View v = new View(kit.activity());
        v.setId(R.id.badge_shape_sample);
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
        List<Apps.Item> top = new ArrayList<>();
        for (String k : Favourites.mostUsed(keys, k -> kit.prefs().getInt("use:" + k, 0), COUNTS.length)) top.add(byKey.get(k));
        Context app = kit.activity().getApplicationContext();
        SharedPreferences prefs = kit.prefs();
        new Thread(() -> { // their icons are disk reads (a picked one, a pack's): off the main thread, as Apps.named reads the list
            for (Apps.Item it : top) Apps.resolveIcon(app, prefs, it);
            preview.post(() -> { // a page left meanwhile: its detached preview never runs this
                int size = kit.ui.dp(ICON_DP);
                for (int i = 0; i < top.size(); i++) {
                    Apps.Item it = top.get(i);
                    LinearLayout cell = new LinearLayout(kit.activity());
                    cell.setOrientation(LinearLayout.VERTICAL);
                    cell.setGravity(Gravity.CENTER_HORIZONTAL);
                    cell.setId(R.id.badge_preview_app);
                    cell.setTag(it.key);
                    ImageView icon = new ImageView(kit.activity());
                    icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    Icons.apply(icon, it.icon, it.fromPack, it.category, it.info.getUser(), kit.ui.look, kit.ui.pal().text, kit.ui.accent, size);
                    FrameLayout box = Entries.iconBox(icon, size, true);
                    Entries.addBadge(box, COUNTS[i], ICON_DP, look);
                    cell.addView(box);
                    TextView label = kit.text(Apps.label(prefs, it), 12, kit.ui.pal().subText);
                    label.setSingleLine(true);
                    label.setEllipsize(TextUtils.TruncateAt.END);
                    label.setGravity(Gravity.CENTER);
                    cell.addView(label, new LinearLayout.LayoutParams(-1, -2));
                    preview.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
                }
            });
        }, "ganimede-badge-icons").start();
    }
}
