package org.ganimede.launcher.core;

/** The colours of everything Ganimede draws as interface (not the home text over the wallpaper): one set per system theme. */
public final class UiPalette {
    /** Sheet and dialog ground, card on it, text, secondary text, ripple, veil over the wallpaper, sheet handle, faint fill, thin line, off switch thumb. */
    public final int sheet, card, text, subText, ripple, scrim, handle, faint, line, thumb;
    /** The veil over a wallpaper the colour of the text, the one text on the veil reads worst on (white at night, black by day). */
    public final int scrimWorst;
    /** Secondary text lying straight on the veil (the Settings hint): readable on the worst wallpaper, while subText keeps the hierarchy on sheets. */
    public final int veilText;

    private static final UiPalette NIGHT = new UiPalette(0xF5161322, 0xCC1E1A2E, Colors.WHITE, 0xB3FFFFFF, 0x33FFFFFF, 0x99000000, 0x55FFFFFF, 0x14FFFFFF, 0x33FFFFFF, 0xFFCFCBD8);
    private static final UiPalette DAY = new UiPalette(0xF5F6F2FB, 0xCCFFFFFF, Colors.INK, 0xCC1B1820, 0x33000000, 0x99FFFFFF, 0x55000000, 0x14000000, 0x33000000, 0xFF6B6578);

    public static UiPalette of(boolean night) {
        return night ? NIGHT : DAY;
    }

    private UiPalette(int sheet, int card, int text, int subText, int ripple, int scrim, int handle, int faint, int line, int thumb) {
        this.sheet = sheet;
        this.card = card;
        this.text = text;
        this.subText = subText;
        this.ripple = ripple;
        this.scrim = scrim;
        this.handle = handle;
        this.faint = faint;
        this.line = line;
        this.thumb = thumb;
        scrimWorst = Colors.over(scrim, Colors.luminance(text) > 0.5f ? Colors.WHITE : 0xFF000000);
        veilText = Colors.readableOn(Colors.over(subText, scrimWorst), scrimWorst);
    }
}
