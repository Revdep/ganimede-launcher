package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

import java.util.Arrays;

/** The "Words" clock: the time spelled out in English, Italian, French, Spanish and Portuguese. */
public class WordsTest {
    public static void testEnglishHoursAndMinutes() {
        eq("four", Words.hour(4), "an hour");
        eq("twelve", Words.hour(12), "the last hour on a 12 h clock");
        eq("o'clock", Words.minutes(0), "on the hour");
        eq("oh five", Words.minutes(5), "a single digit is spoken with an oh");
        eq("ten", Words.minutes(10), "ten has no oh");
        eq("fifteen", Words.minutes(15), "a quarter past");
        eq("twenty", Words.minutes(20), "a round tens");
        eq("forty-five", Words.minutes(45), "tens and ones are hyphenated");
    }

    public static void testItalianRoundsToFiveMinutePhrases() {
        eq(line("sono le", "quattro", "in punto"), Words.italian(4, 0), "on the hour");
        eq(line("sono le", "quattro", "e cinque"), Words.italian(4, 5), "five past");
        eq(line("sono le", "quattro", "e quindici"), Words.italian(4, 15), "a quarter past");
        eq(line("sono le", "quattro", "e trenta"), Words.italian(4, 30), "half past");
        eq(line("sono le", "quattro", "e quarantacinque"), Words.italian(4, 45), "a quarter to");
    }

    public static void testMidnightNoonAndOneOClock() {
        eq("midnight", Words.hour(0), "hour 0 in English");
        eq("twelve", Words.hour(12), "noon in English");
        eq("one", Words.hour(1), "one o'clock in English");
        eq(line("è", "mezzanotte", "in punto"), Words.italian(0, 0), "midnight in Italian is singular");
        eq(line("è l'", "una", "e dieci"), Words.italian(1, 10), "one o'clock in Italian is singular");
        eq(line("sono le", "dodici", "in punto"), Words.italian(12, 0), "noon in Italian");
    }

    public static void testNumbersUpToFiftyNine() {
        String[] en = {"nineteen", "twenty", "twenty-one", "thirty", "forty-two", "fifty", "fifty-nine"};
        String[] it = {"diciannove", "venti", "ventuno", "trenta", "quarantadue", "cinquanta", "cinquantanove"};
        int[] n = {19, 20, 21, 30, 42, 50, 59};
        for (int i = 0; i < n.length; i++) {
            eq(en[i], Words.number(n[i]), "English " + n[i]);
            eq(it[i], Words.itNumber(n[i]), "Italian " + n[i]);
        }
        eq("ventotto", Words.itNumber(28), "the vowel before otto drops");
        eq("trentuno", Words.itNumber(31), "the vowel before uno drops");
        eq("ventitré", Words.itNumber(23), "tre takes an accent after a tens");
        eq("tre", Words.itNumber(3), "a bare tre has none");
    }

    public static void testFrenchLines() {
        eq(line("il est", "minuit", "pile"), Words.french(0, 0), "midnight");
        eq(line("il est", "une heure", "un"), Words.french(1, 1), "one o'clock is singular");
        eq(line("il est", "quatre heures", "quinze"), Words.french(4, 15), "a quarter past");
        eq(line("il est", "vingt et une heures", "vingt et un"), Words.french(21, 21), "21 takes et and the feminine une");
        eq(line("il est", "douze heures", "dix-sept"), Words.french(12, 17), "noon, seventeen");
        eq("seize", Words.frNumber(16), "sixteen");
        eq("vingt-deux", Words.frNumber(22), "compounds take a hyphen");
        eq("trente et un", Words.frNumber(31), "thirty-one");
        eq("quarante et un", Words.frNumber(41), "forty-one");
        eq("cinquante et un", Words.frNumber(51), "fifty-one");
        eq("cinquante-neuf", Words.frNumber(59), "fifty-nine");
    }

    public static void testSpanishLines() {
        eq(line("es", "medianoche", "en punto"), Words.spanish(0, 0), "midnight is singular");
        eq(line("es la", "una", "y diez"), Words.spanish(1, 10), "one o'clock is singular");
        eq(line("son las", "cuatro", "y quince"), Words.spanish(4, 15), "a quarter past");
        eq(line("son las", "veintiuna", "y veintiuno"), Words.spanish(21, 21), "the hour 21 is feminine, the minute masculine");
        eq("dieciséis", Words.esNumber(16), "sixteen");
        eq("veintidós", Words.esNumber(22), "accent on veintidós");
        eq("veintinueve", Words.esNumber(29), "twenty-nine");
        eq("treinta", Words.esNumber(30), "thirty");
        eq("treinta y uno", Words.esNumber(31), "thirty-one");
        eq("cincuenta y nueve", Words.esNumber(59), "fifty-nine");
    }

    public static void testPortugueseLines() {
        eq(line("é", "meia-noite", "em ponto"), Words.portuguese(0, 0), "midnight is singular");
        eq(line("é", "uma", "e dez"), Words.portuguese(1, 10), "one o'clock is singular and feminine");
        eq(line("são", "duas", "e um"), Words.portuguese(2, 1), "hours feminine, minutes masculine");
        eq(line("são", "quatro", "e quinze"), Words.portuguese(4, 15), "a quarter past");
        eq(line("são", "vinte e uma", "e vinte e um"), Words.portuguese(21, 21), "21 hours feminine, 21 minutes masculine");
        eq(line("são", "vinte e duas", "e dois"), Words.portuguese(22, 2), "22 hours feminine");
        eq("dezesseis", Words.ptNumber(16), "sixteen, Brazilian spelling");
        eq("cinquenta e nove", Words.ptNumber(59), "fifty-nine");
    }

    public static void testWordsInPicksTheLanguageOrNull() {
        eq(Words.italian(4, 0), Words.in("it", 4, 0), "Italian");
        eq(Words.french(4, 0), Words.in("fr", 4, 0), "French");
        eq(Words.spanish(4, 0), Words.in("es", 4, 0), "Spanish");
        eq(Words.portuguese(4, 0), Words.in("pt", 4, 0), "Portuguese");
        eq(line("it's", "four", "o'clock"), Words.in("en", 4, 0), "English is the default");
        eq(line("it's", "four", "oh five"), Words.in("de", 4, 5), "a language the clock does not speak");
    }

    private static String[] line(String... s) {
        return Arrays.copyOf(s, s.length);
    }
}
