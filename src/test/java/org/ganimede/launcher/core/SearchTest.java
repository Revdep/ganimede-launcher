package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.util.List;
import java.util.Map;

public class SearchTest {
    public static void testDrawerRowsPutsAListFolderUnderItsLetter() {
        List<Search.Row> rows = Search.drawerRows(List.of("Alpha", "Beta", "Bravo"), Map.of("f1", "B"), false, 4);
        eq(List.of(new Search.Row("A", null, List.of()), new Search.Row(null, null, List.of(0)),
                new Search.Row("B", null, List.of()), new Search.Row(null, "f1", List.of()),
                new Search.Row(null, null, List.of(1)), new Search.Row(null, null, List.of(2))), rows, "list: letter, folder under it, one app per row");
    }

    public static void testDrawerRowsKeepsAListFolderWhoseLetterHasNoApps() {
        List<Search.Row> rows = Search.drawerRows(List.of("Alpha", "Zulu"), Map.of("f1", "M", "f2", "Y", "f3", "#"), false, 4);
        eq(List.of(new Search.Row("#", null, List.of()), new Search.Row(null, "f3", List.of()),
                new Search.Row("A", null, List.of()), new Search.Row(null, null, List.of(0)),
                new Search.Row("M", null, List.of()), new Search.Row(null, "f1", List.of()),
                new Search.Row("Y", null, List.of()), new Search.Row(null, "f2", List.of()),
                new Search.Row("Z", null, List.of()), new Search.Row(null, null, List.of(1))), rows, "an empty letter still shows its folder, in alphabet order");
        eq(List.of(new Search.Row("Z", null, List.of()), new Search.Row(null, "f1", List.of())), Search.drawerRows(List.of(), Map.of("f1", "Z"), false, 4), "no apps at all");
    }

    public static void testDrawerRowsWrapsAGridLetterByColumns() {
        List<String> seven = List.of("A1", "A2", "A3", "A4", "A5", "A6", "A7", "B1");
        List<Search.Row> rows = Search.drawerRows(seven, Map.of(), true, 5);
        eq(List.of(new Search.Row("A", null, List.of()), new Search.Row(null, null, List.of(0, 1, 2, 3, 4)),
                new Search.Row(null, null, List.of(5, 6)), new Search.Row("B", null, List.of()), new Search.Row(null, null, List.of(7))), rows,
                "7 apps on 5 columns: 5 + 2, and the next letter starts a new row");
    }

    public static void testQuickSplitsTheAppFromItsTerms() {
        eq(null, Search.quick("maps "), "no terms yet");
        eq(null, Search.quick("maps"), "one word");
        eq(List.of("maps", "roma"), List.of(Search.quick("maps roma")), "app and terms");
        eq(List.of("maps", "via roma"), List.of(Search.quick("maps via roma")), "terms keep their spaces");
    }

    public static void testLetterAndEngine() {
        yes(Search.letter("Éclair").equals("E") && Search.letter("7zip").equals("#") && Search.letter("files").equals("F"), "sections");
        eq("DuckDuckGo", Search.engine("nope")[0], "an unknown engine falls back to the first");
    }

    public static void testSortByScoreKeepsEveryItemBestNameFirst() {
        java.util.ArrayList<String> hits = new java.util.ArrayList<>(List.of("Zoom", "Inbox", "Camera", "Calendar"));
        Search.sortByScore(hits, s -> s, "ca");
        eq(List.of("Camera", "Calendar", "Zoom", "Inbox"), hits, "chosen for another reason: kept, after the matches, in order");
    }

    public static void testRankByScoreThenMostUsed() {
        Map<String, Integer> uses = Map.of("Camera", 1, "Calendar", 9, "Calculator", 5);
        List<String> apps = List.of("Zoom", "Camera", "Calendar", "Calculator", "Clock");
        eq(List.of("Calendar", "Calculator", "Camera"), Search.rank(apps, s -> s, s -> uses.getOrDefault(s, 0), "ca"),
                "same score: most used first; no match left out");
        eq(List.of("Calendar", "Calculator", "My Calendar"), Search.rank(List.of("My Calendar", "Calendar", "Calculator"), s -> s,
                s -> s.equals("My Calendar") ? 20 : uses.getOrDefault(s, 0), "cal"), "a better score first, however little used");
    }

    public static void testRankHandlesExtremeUseCounts() {
        Map<String, Integer> uses = Map.of("Low", Integer.MIN_VALUE, "High", Integer.MAX_VALUE);
        eq(List.of("High", "Low"), Search.rank(List.of("Low", "High"), s -> "App", uses::get, "a"),
                "integer extremes stay in comparator order");
    }

    public static void testEmptyQueryScoresNothing() {
        eq(0, Search.score("Calculator", ""), "an empty query");
        eq(0, Search.score("Calculator", "   "), "a query of spaces only");
        eq(0, Search.score("", "a"), "an empty name");
        eq(0, Search.score("Ca", "cal"), "a query longer than the name");
        eq(List.of(), Search.rank(List.of("Camera"), s -> s, s -> 0, ""), "nothing is found for an empty query");
    }

    public static void testAccentsAndCaseAreIgnored() {
        eq(Search.score("Calculator", "calc"), Search.score("CALCULATOR", "CALC"), "case on both sides");
        eq(Search.score("Meteo", "meteo"), Search.score("Météo", "meteo"), "accent in the name");
        eq(Search.score("Meteo", "meteo"), Search.score("Meteo", "méteo"), "accent in the query");
        yes(Search.score("Caffè", "caffe") > 0, "a grave accent");
        eq(Search.score("Cafe", "cafe"), Search.score("Cafe\u0301", "cafe"), "an accent already split off the letter");
        yes(Search.score("Ølstue", "øl") > 0 && Search.score("日本語", "日") > 0, "letters with no accent to strip still match");
        eq(0, Search.score("Ølstue", "ol"), "a letter that is not an accented o is not an o");
        eq(Search.score("Calc ulator", "calc ul"), Search.score("Calc ulator", " calc   ul "), "extra spaces in the query are ignored");
        eq("E", Search.letter("élan"), "a lower-case accented first letter sorts under its base letter");
        eq("#", Search.letter(""), "an empty name sorts under #");
    }

    public static void testOrderIsLetterThenMostUsedThenName() {
        Map<String, Integer> uses = Map.of("Bank", 1, "Camera", 9, "Calendar", 2, "apple", 0, "7zip", 50, "Éclair", 3);
        List<String> apps = List.of("Camera", "Bank", "7zip", "Calendar", "Éclair", "apple");
        eq(List.of("7zip", "apple", "Bank", "Calendar", "Camera", "Éclair"), Search.order(apps, s -> s, uses::get, false),
                "not smart: by section letter (# first), then name ignoring case, use counts ignored");
        eq(List.of("7zip", "apple", "Bank", "Camera", "Calendar", "Éclair"), Search.order(apps, s -> s, uses::get, true),
                "smart: a letter's most used first (Camera before Calendar)");
        eq(List.of("Cab", "Cob"), Search.order(List.of("Cob", "Cab"), s -> s, s -> 4, true), "equal use: by name");
        eq(List.of("Cab", "Cob"), Search.order(List.of("Cob", "Cab"), s -> s, s -> 0, true), "unused: by name");
        eq(List.of("apple", "Bank", "Cab"), Search.order(List.of("Cab", "Bank", "apple"), s -> s, s -> 0, false), "A to Z ignoring case across letters");
        eq(List.of("Cab", "cab"), Search.order(List.of("Cab", "cab"), s -> s, s -> 0, false), "the same name ignoring case: the order given stays");
        eq(List.of("cab", "Cab"), Search.order(List.of("cab", "Cab"), s -> s, s -> 0, true), "also with smart sorting and equal use");
    }

    public static void testContactsShowAllAfterFive() {
        eq(5, Search.shownContacts(5, false), "5 found: all 5 shown, no Show all row");
        eq(5, Search.shownContacts(6, false), "6 found: 5 shown, then Show all (6)");
        eq(6, Search.shownContacts(6, true), "after Show all: every one");
        eq(2, Search.shownContacts(2, false), "fewer than 5: all");
    }

    public static void testChatContactsAreNotASecondRow() {
        List<Long> found = List.of(1L, 2L, 3L);
        List<String> names = List.of("Anna Rossi", "Anna Verdi", "Anna Neri");
        java.util.Set<Long> phoneless = java.util.Set.of(2L, 3L); // 2 and 3 have no number
        eq(List.of(1L, 3L), Search.keptContacts(found, phoneless, java.util.Set.of(3L), names, Map.of(), "anna"),
                "a chat contact with neither number nor email is skipped; with an email it stays");
        eq(List.of(1L), Search.keptContacts(found, phoneless, java.util.Set.of(), names, Map.of(), "anna"), "no email: only the one with a number");
        eq(List.of(1L), Search.keptContacts(found, phoneless, java.util.Set.of(3L), names, Map.of(3L, List.of("x@y.org")), "rossi"),
                "the name filter drops the provider's mid-word matches");
        eq(List.of(1L, 2L), Search.keptContacts(List.of(1L, 2L), java.util.Set.of(), java.util.Set.of(), List.of("A", "B"), Map.of(), "347 12"),
                "a number query is not name filtered");
    }

    public static void testShowAllHoldsOnlyForTheTappedText() {
        yes(Search.showAllHolds("ann", "ann"), "same text: still all");
        yes(!Search.showAllHolds("ann", "anna"), "text changed: the first few again");
        yes(!Search.showAllHolds("ann", ""), "search closed");
        List<Long> ids = new java.util.ArrayList<>();
        List<String> names = new java.util.ArrayList<>();
        for (long i = 1; i <= 8; i++) { ids.add(i); names.add("Anna " + i); }
        int kept = Search.keptContacts(ids, java.util.Set.of(), java.util.Set.of(), names, Map.of(), "anna").size();
        eq(8, kept, "8 found");
        eq(5, Search.shownContacts(kept, Search.showAllHolds("anna", "annaa")), "5 shown and Show all (8) after the text changed");
    }

    public static void testScoresAreExact() {
        eq(0, Search.score("Calculator", "zz"), "letters not in the name");
        yes(Search.score("Calculator", "cal") > Search.score("Contacts Calendar", "cal"), "the name's start wins over a later word");
        eq(2, Search.score("Calculator", "c"), "the first letter is the name's start");
        eq(2, Search.score("Calculator", "calc"), "the name begins with the text");
        eq(2, Search.score("Posta Italiana", "posta ita"), "the name begins with the whole text, spaces included");
        eq(1, Search.score("Organic Maps", "maps"), "a later word begins with the text");
        eq(1, Search.score("a b c d e f g h i j k", "k"), "the same however many words come before");
        eq(0, Search.score("Calculator", "a"), "inside a word");
    }

    public static void testOnlyWordStartsMatch() {
        eq(List.of("Teams"), Search.rank(List.of("Teams", "Streamflix", "Steam", "Telepass", "Fotocamera"), s -> s, s -> 0, "tea"),
                "tea: only the name with a word starting tea");
    }

    public static void testScatteredLettersAndMidWordDoNotMatch() {
        eq(0, Search.score("Ente Auth", "tea"), "te inside Ente, a starting Auth");
        eq(0, Search.score("Steam", "tea"), "mid-word");
        eq(0, Search.score("Calendar", "cl"), "scattered letters");
        eq(0, Search.score("Organic Maps", "om"), "initials");
        eq(0, Search.score("Camera", "cmr"), "letters in order, not together");
    }

    public static void testTeamFindsTeamsAndTeamViewer() {
        Map<String, Integer> uses = Map.of("TeamViewer", 3, "Teams", 1);
        eq(List.of("TeamViewer", "Teams"), Search.rank(List.of("Teams", "TeamViewer", "Steam", "Telepass"), s -> s,
                s -> uses.getOrDefault(s, 0), "team"), "both start with team: most used first; Steam left out");
    }

    public static void testCamelCaseStartsAWord() {
        yes(Search.score("TeamViewer", "viewer") > 0, "Viewer starts after the lower-to-upper change");
    }

    public static void testWordStartInAcronymsAndIdeographs() {
        yes(Search.score("PDFReader", "reader") > 0, "Reader starts after the capitals PDF");
        yes(Search.score("GMaps", "maps") > 0, "Maps starts after the capital G");
        eq(0, Search.score("PDFReader", "dfr"), "inside the capitals stays out");
        yes(Search.score("微信支付", "支付") > 0, "every ideograph starts a word: no spaces in Chinese");
        eq(0, Search.score("שלום", "לום"), "other scripts' letters (Hebrew) are not each a word start");
    }

    public static void testEveryTypedWordStartsADifferentWord() {
        yes(Search.score("Posta Italiana", "pos ita") > 0, "in the name's order");
        yes(Search.score("Posta Italiana", "ita pos") > 0, "in any order");
        eq(0, Search.score("Posta Italiana", "pos pos"), "two typed words cannot share one word of the name");
        yes(Search.score("Poste Pay", "p pos") > 0, "the short p takes Pay, leaving Poste to pos");
    }

    public static void testDigitBoundaryStartsAWord() {
        yes(Search.score("App2FA", "2fa") > 0, "a digit after a letter starts a word");
        yes(Search.score("App2FA", "fa") > 0, "a letter after a digit starts a word");
        eq(0, Search.score("App2FA", "p2"), "p is inside App");
    }

    public static void testNameStartFirstThenUsage() {
        Map<String, Integer> uses = Map.of("A B C Tea", 5, "Mio Tea", 1, "Tea Shop", 0);
        eq(List.of("Tea Shop", "A B C Tea", "Mio Tea"), Search.rank(List.of("A B C Tea", "Mio Tea", "Tea Shop"), s -> s, uses::get, "tea"),
                "the name starting with tea first; the others by use, however many words come before");
    }

    public static void testAlphabetLettersAreTheSectionsOfTheNamesInOrder() {
        eq(List.of("#", "A", "Z"), new java.util.ArrayList<>(Search.sections(List.of("Zz Prova", "alfa", "Àlpha", "9 Nove"))), "sorted, once each, # first");
    }

    public static void testContactStaysOnAnyEntryWithAWordStartingWithTheText() {
        java.util.List<String> other = java.util.List.of("anna@acme.com", "Acme Srl", "Boss");
        yes(Search.contactMatches("Zz Prova", other, "acme"), "company or email word");
        yes(Search.contactMatches("Zz Prova", other, "boss"), "nickname");
        yes(Search.contactMatches("Zz Prova", other, "pro"), "the name");
        yes(Search.contactMatches("Mario Rossi", java.util.List.of("Acme Srl"), "mario acme"), "words typed may sit in different entries of the contact");
        yes(Search.contactMatches("Zz Prova", java.util.List.of("zz.prova@example.org"), "pro pro"), "two words, the name's and the email's");
        yes(!Search.contactMatches("Zz Prova", java.util.List.of("Boss"), "pro pro"), "one word cannot serve two typed words");
        yes(!Search.contactMatches("Zz Prova", java.util.List.of("anna@gmail.com"), "gm"), "an email's domain is not words: gm does not find @gmail");
        yes(!Search.contactMatches("Zz Prova", java.util.List.of("zz.prova@example.org"), "example"), "nor example");
        yes(Search.contactMatches("Mario", java.util.List.of("anna.verdi@gmail.com"), "verdi"), "its local part is");
        yes(!Search.contactMatches("Zz Prova", other, "cme"), "letters mid-word stay out");
        yes(!Search.contactMatches("Zz Prova", java.util.List.of(), "rova"), "no other entries, mid-word name");
    }

    public static void testNumberQueryNeedsThreeDigitsAndNothingElse() {
        yes(Search.isNumberQuery("347 12"), "digits and a space");
        yes(Search.isNumberQuery("+39 347-1"), "plus and dash are allowed");
        yes(!Search.isNumberQuery("34"), "two digits are too few");
        yes(!Search.isNumberQuery("rossi 347"), "a name keeps the name search");
        yes(!Search.isNumberQuery(""), "empty");
    }

    public static void testNumberMatchesOnDigitsOnly() {
        yes(Search.numberMatches("+39 347 1234567", "347 12"), "spaces ignored");
        yes(Search.numberMatches("+39 347 1234567", "34712"), "same digits");
        yes(Search.numberMatches("0039 347-1234567", "39 347"), "international prefix");
        yes(Search.numberMatches("347 1234567", "+39 347 1234567"), "whole number typed with +39, saved without prefix");
        yes(Search.numberMatches("347 1234567", "0039 347-1234567"), "typed with 0039, saved without prefix");
        yes(Search.numberMatches("347 1234567", "+39 347"), "piece typed with the prefix, saved without");
        yes(Search.numberMatches("+39 347 1234567", "+39 347 1234567"), "both with the prefix");
        yes(Search.numberMatches("0039 347-1234567", "347 1234567"), "typed without, saved with 0039");
        yes(Search.numberMatches("+1 347 1234567", "+1 347 12"), "one-digit prefix");
        yes(Search.numberMatches("347 1234567", "+353 347 1234567"), "three-digit prefix");
        yes(!Search.numberMatches("347 1234567", "+39 348 1234567"), "prefix does not make other digits match");
        yes(Search.numberMatches("+39 347 1234567", "0039 347"), "typed with 0039, saved with +39");
        yes(Search.numberMatches("+39 347 1234567", "0039 347 1234567"), "whole number typed with 0039, saved with +39");
        yes(!Search.numberMatches("+39 347 1234567", "0039 348"), "0039 against +39: other digits stay out");
        yes(!Search.numberMatches("347 1234567", "+39 99"), "what is left of the prefix needs 3 digits");
        yes(!Search.numberMatches("02 5471 000", "+39 3471"), "after a prefix the rest starts the number, not any place in it");
        yes(!Search.numberMatches("02 5471 000", "0039 471"), "same with 0039");
        yes(Search.numberMatches("02 5471 000", "+39 254"), "the rest at the start of the number");
        yes(Search.numberMatches("01 234 5678", "+353 01 234"), "the zero typed after the prefix is the trunk prefix, as in the saved number");
        yes(Search.numberMatches("933 123 456", "+1 933"), "a one-digit country code: only 1 and 7 are");
        yes(!Search.numberMatches("933 123 456", "+3933"), "3 starts no one-digit country code: +3933 is not 933");
        yes(!Search.numberMatches("+39 347 1234567", "348"), "other digits");
        yes(!Search.numberMatches(null, "347"), "no number");
    }
}
