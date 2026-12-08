package org.ganimede.launcher.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * The badge's colour bands by count (issue 161, "Colore per numero di notifiche"): from 1 up, each band starting right after the
 * one before, none empty, the last open ("e oltre"). Immutable: every edit returns new bands that keep those rules.
 */
public final class BadgeBands {
    /** The last band's "A": it has no maximum. */
    public static final int OPEN = Integer.MAX_VALUE;
    /** The most bands there may be (the user, 6/12): Add stops there, a saved value with more is refused. */
    public static final int MAX = 8;
    /** The defaults' colours, from the approved mock (design/ganimede-notifiche.figcraft). */
    public static final int GREEN = 0xFF8AD5A3, YELLOW = 0xFFF3D779, ORANGE = 0xFFF5AD70, RED = 0xFFF28F98;

    /** One band: the counts from..to (to = OPEN for the last) take color. */
    public record Band(int from, int to, int color) {}

    /** Each band's "A" (rising, the last OPEN) and colour; a band's "Da" is the "A" before + 1. */
    private final int[] ends, colors;

    private BadgeBands(int[] ends, int[] colors) {
        this.ends = ends;
        this.colors = colors;
    }

    /** 1-3 green, 4-8 yellow, 9-12 orange, 13+ red. */
    public static BadgeBands defaults() {
        return new BadgeBands(new int[]{3, 8, 12, OPEN}, new int[]{GREEN, YELLOW, ORANGE, RED});
    }

    public List<Band> list() {
        List<Band> out = new ArrayList<>();
        for (int i = 0; i < ends.length; i++) out.add(new Band(from(i), ends[i], colors[i]));
        return out;
    }

    private int from(int i) { return i == 0 ? 1 : ends[i - 1] + 1; }

    /** The colour of the band the count falls in. */
    public int colorFor(int count) {
        int i = 0;
        while (count > ends[i]) i++; // the last end is OPEN: always stops
        return colors[i];
    }

    /** "+ Aggiungi fascia": the last band closes four numbers after its "Da", the new one follows it, open, in its colour; at MAX, nothing. */
    public BadgeBands add() {
        int n = ends.length, last = colors[n - 1];
        if (n == MAX) return this;
        int[] e = Arrays.copyOf(ends, n + 1), c = Arrays.copyOf(colors, n + 1);
        e[n - 1] = from(n - 1) + 3;
        e[n] = OPEN;
        c[n] = last;
        return new BadgeBands(e, c);
    }

    /** The bin: the band before takes the removed one's numbers (the next one, for the first); the only band stays. */
    public BadgeBands remove(int i) {
        if (ends.length == 1) return this;
        return new BadgeBands(without(ends, Math.max(i - 1, 0)), without(colors, i));
    }

    private static int[] without(int[] a, int i) {
        int[] out = new int[a.length - 1];
        System.arraycopy(a, 0, out, 0, i);
        System.arraycopy(a, i + 1, out, i, out.length - i);
        return out;
    }

    /** A band's "A", within its "Da" and one before the next band's "A" (neither may empty); the last stays open. */
    public BadgeBands setTo(int i, int to) {
        if (i == ends.length - 1) return this;
        int[] e = ends.clone();
        e[i] = Math.max(from(i), Math.min(ends[i + 1] - 1, to));
        return new BadgeBands(e, colors);
    }

    public BadgeBands setColor(int i, int color) {
        int[] c = colors.clone();
        c[i] = color;
        return new BadgeBands(ends, c);
    }

    /** As saved: "A:colour" per band, ";" between them, the last "A" as "+" (e.g. "3:ff8ad5a3;...;+:fff28f98"). */
    public String encode() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < ends.length; i++)
            s.append(i == 0 ? "" : ";").append(ends[i] == OPEN ? "+" : String.valueOf(ends[i])).append(':').append(Integer.toHexString(colors[i]));
        return s.toString();
    }

    /** The saved bands; nothing saved or a broken value reads as the defaults. */
    public static BadgeBands decode(String s) {
        return parse(s).orElseGet(BadgeBands::defaults);
    }

    /** The saved bands, or none when s is no bands (missing, garbled, gaps or an empty band, last not open, more than MAX). */
    static Optional<BadgeBands> parse(String s) {
        if (s == null) return Optional.empty();
        String[] parts = s.split(";", -1);
        if (parts.length > MAX) return Optional.empty();
        int[] e = new int[parts.length], c = new int[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) {
                String[] p = parts[i].split(":", -1);
                if (p.length != 2) return Optional.empty();
                boolean last = i == parts.length - 1;
                e[i] = last && p[0].equals("+") ? OPEN : Integer.parseInt(p[0]);
                c[i] = Integer.parseUnsignedInt(p[1], 16);
                if (e[i] < (i == 0 ? 1 : e[i - 1] + 1) || last != (e[i] == OPEN)) return Optional.empty();
            }
        } catch (NumberFormatException bad) {
            return Optional.empty();
        }
        return Optional.of(new BadgeBands(e, c));
    }
}
