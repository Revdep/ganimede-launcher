package org.ganimede.launcher.core;

/** The time spelled out for the "Words" clock ("it's / four / fifteen"). Plain Java so it can be checked off-device. */
public final class Words {
    private static final String[] ONES = {"o'clock", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
            "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
    private static final String[] TENS = {"", "", "twenty", "thirty", "forty", "fifty"};

    public static String hour(int h) {
        return h == 0 ? "midnight" : number(h);
    }

    public static String minutes(int m) {
        if (m == 0) return "o'clock";
        if (m < 10) return "oh " + ONES[m];
        return number(m);
    }

    public static String number(int n) {
        if (n < 20) return ONES[n];
        return TENS[n / 10] + (n % 10 == 0 ? "" : "-" + ONES[n % 10]);
    }

    private static final String[] IT_ONES = {"zero", "uno", "due", "tre", "quattro", "cinque", "sei", "sette", "otto", "nove",
            "dieci", "undici", "dodici", "tredici", "quattordici", "quindici", "sedici", "diciassette", "diciotto", "diciannove"};
    private static final String[] IT_TENS = {"", "", "venti", "trenta", "quaranta", "cinquanta"};

    /** Italian number words: "ventuno", "trentotto", "quarantatré". */
    public static String itNumber(int n) {
        if (n < 20) return IT_ONES[n];
        String tens = IT_TENS[n / 10];
        int u = n % 10;
        if (u == 0) return tens;
        if (u == 1 || u == 8) tens = tens.substring(0, tens.length() - 1);
        return tens + (u == 3 ? "tré" : IT_ONES[u]);
    }

    /** The three lines of the Words clock in Italian: "sono le" / "quattro" / "e quindici". */
    public static String[] italian(int h, int m) {
        String first = h == 1 ? "è l'" : h == 0 ? "è" : "sono le";
        String hour = h == 0 ? "mezzanotte" : h == 1 ? "una" : itNumber(h);
        return new String[]{first, hour, m == 0 ? "in punto" : "e " + itNumber(m)};
    }

    private static final String[] FR_ONES = {"zéro", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "onze",
            "douze", "treize", "quatorze", "quinze", "seize", "dix-sept", "dix-huit", "dix-neuf"};
    private static final String[] FR_TENS = {"", "", "vingt", "trente", "quarante", "cinquante"};

    /** French number words: "vingt et un", "vingt-deux", "cinquante et un". */
    public static String frNumber(int n) {
        if (n < 20) return FR_ONES[n];
        int u = n % 10;
        return FR_TENS[n / 10] + (u == 0 ? "" : u == 1 ? " et un" : "-" + FR_ONES[u]);
    }

    /** The three lines of the Words clock in French: "il est" / "quatre heures" / "quinze". */
    public static String[] french(int h, int m) {
        String hour = h == 0 ? "minuit" : h == 1 ? "une heure" : (h == 21 ? "vingt et une" : frNumber(h)) + " heures";
        return new String[]{"il est", hour, m == 0 ? "pile" : frNumber(m)};
    }

    private static final String[] ES_ONES = {"cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once",
            "doce", "trece", "catorce", "quince", "dieciséis", "diecisiete", "dieciocho", "diecinueve", "veinte", "veintiuno", "veintidós",
            "veintitrés", "veinticuatro", "veinticinco", "veintiséis", "veintisiete", "veintiocho", "veintinueve"};
    private static final String[] ES_TENS = {"", "", "", "treinta", "cuarenta", "cincuenta"};

    /** Spanish number words: "veintiuno", "treinta y uno". */
    public static String esNumber(int n) {
        return n < 30 ? ES_ONES[n] : ES_TENS[n / 10] + (n % 10 == 0 ? "" : " y " + ES_ONES[n % 10]);
    }

    /** The three lines of the Words clock in Spanish: "son las" / "cuatro" / "y quince". */
    public static String[] spanish(int h, int m) {
        String first = h == 1 ? "es la" : h == 0 ? "es" : "son las";
        String hour = h == 0 ? "medianoche" : h == 1 ? "una" : h == 21 ? "veintiuna" : esNumber(h);
        return new String[]{first, hour, m == 0 ? "en punto" : "y " + esNumber(m)};
    }

    private static final String[] PT_ONES = {"zero", "um", "dois", "três", "quatro", "cinco", "seis", "sete", "oito", "nove", "dez", "onze",
            "doze", "treze", "catorze", "quinze", "dezesseis", "dezessete", "dezoito", "dezenove"};
    private static final String[] PT_TENS = {"", "", "vinte", "trinta", "quarenta", "cinquenta"};

    /** Brazilian Portuguese number words, masculine: "vinte e um", "cinquenta e nove". */
    public static String ptNumber(int n) {
        return n < 20 ? PT_ONES[n] : PT_TENS[n / 10] + (n % 10 == 0 ? "" : " e " + PT_ONES[n % 10]);
    }

    /** The three lines of the Words clock in Brazilian Portuguese: "são" / "quatro" / "e quinze"; hours are feminine. */
    public static String[] portuguese(int h, int m) {
        String n = ptNumber(h), hour = h == 0 ? "meia-noite" : n.endsWith("um") ? n + "a" : n.endsWith("dois") ? n.replaceFirst("dois$", "duas") : n;
        return new String[]{h <= 1 ? "é" : "são", hour, m == 0 ? "em ponto" : "e " + ptNumber(m)};
    }

    /** The Words clock's three lines in the language; English ("it's" / "four" / "fifteen") for any other. */
    public static String[] in(String language, int h, int m) {
        return switch (language) {
            case "it" -> italian(h, m);
            case "fr" -> french(h, m);
            case "es" -> spanish(h, m);
            case "pt" -> portuguese(h, m);
            default -> new String[]{"it's", hour(h), minutes(m)};
        };
    }

    private Words() {}
}
