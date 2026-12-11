package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;
import static org.ganimede.launcher.Expect.yes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Every English text the screens look up through T / ui.tr / ui.f has an entry in every language (read from the sources). */
public class TranslationsTest {
    private static String read(Path p) throws IOException { return new String(Files.readAllBytes(p), java.nio.charset.StandardCharsets.UTF_8); } // Files.readString is not in the android.jar the tests compile against

    private static final Path MAIN = Path.of("src/main/java/org/ganimede/launcher");
    private static final Pattern PART = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");
    /** One literal, or several joined by "+", not continued by a computed part. */
    private static final String LIT = "((?:\"(?:[^\"\\\\]|\\\\.)*\"\\s*\\+\\s*)*\"(?:[^\"\\\\]|\\\\.)*\")(?!\\s*\\+\\s*[^\"\\s])";
    private static final Pattern USED = Pattern.compile("(?:\\bT\\.[tf]\\([^,()]+(?:\\(\\))?,|\\.(?:tr|f)\\()\\s*" + LIT);
    private static final Pattern CALL = Pattern.compile("\\.(?:tr|f)\\(");
    /** A text that is one branch of a ternary ("c ? \"a\" : c2 ? \"b\" : \"c\""). */
    private static final Pattern BRANCH = Pattern.compile("[?:]\\s*" + LIT + "\\s*(?=[:)])");
    private static final String[] LANGUAGES = {"it", "fr", "es", "pt"};
    private static final Pattern ENTRY = Pattern.compile("(?:\\bit|\\bfr|\\bes|\\bpt)\\(\\s*" + LIT + "\\s*,\\s*" + LIT + "\\s*\\)");
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:(\\d+)\\$)?[-#+ 0,(]*\\d*(?:\\.\\d+)?([a-zA-Z%])");

    /** The call that adds one entry of the language's table: it("English", "Italiano"), fr(…), es(…), pt(…). */
    private static Pattern key(String lang) { return Pattern.compile("\\b" + lang + "\\(\\s*" + LIT + "\\s*,"); }

    /** The files holding the language's table: Italian has the home screen's and the settings'. */
    private static String[] tableFiles(String lang) {
        return lang.equals("it") ? new String[]{"T.java", "ItSettings.java"} : new String[]{Character.toUpperCase(lang.charAt(0)) + lang.substring(1) + ".java"};
    }

    private static Set<String> have(String lang) throws IOException { return scan(key(lang), tableFiles(lang)); }

    private static String unescape(String s) {
        return s.replace("\\\"", "\"").replace("\\n", "\n").replace("\\\\", "\\");
    }

    private static Set<String> scan(Pattern p, String... files) throws IOException {
        Set<String> out = new TreeSet<>();
        try (Stream<Path> all = Files.list(MAIN)) {
            for (Path f : (Iterable<Path>) all.filter(x -> x.toString().endsWith(".java"))::iterator) {
                if (files.length > 0 && !Set.of(files).contains(f.getFileName().toString())) continue;
                Matcher m = p.matcher(read(f));
                while (m.find()) {
                    StringBuilder text = new StringBuilder();
                    Matcher part = PART.matcher(m.group(1));
                    while (part.find()) text.append(unescape(part.group(1)));
                    out.add(text.toString());
                }
            }
        }
        return out;
    }

    /** The ternary branches inside the arguments of ui.tr(...) / ui.f(...), whatever the nesting. */
    private static Set<String> branches() throws IOException {
        Set<String> out = new TreeSet<>();
        try (Stream<Path> all = Files.list(MAIN)) {
            for (Path f : (Iterable<Path>) all.filter(x -> x.toString().endsWith(".java"))::iterator) {
                String src = read(f);
                Matcher call = CALL.matcher(src);
                while (call.find()) {
                    int depth = 1, end = call.end();
                    for (; end < src.length() && depth > 0; end++) depth += src.charAt(end) == '(' ? 1 : src.charAt(end) == ')' ? -1 : 0;
                    Matcher b = BRANCH.matcher(src.substring(call.end() - 1, end));
                    while (b.find()) {
                        StringBuilder text = new StringBuilder();
                        Matcher part = PART.matcher(b.group(1));
                        while (part.find()) text.append(unescape(part.group(1)));
                        out.add(text.toString());
                    }
                }
            }
        }
        return out;
    }

    /** The licence asks for the credit: About names Arcticons, the licence, its URI and what was done, in English and in Italian. */
    public static void testAboutCreditsArcticonsUnderItsLicenceInBothLanguages() throws IOException {
        credit("SettingsPages.java", "Built-in icons: Arcticons", "converted and algorithmically restyled");
        credit("ItSettings.java", "Icone integrate: Arcticons", "convertite e ridisegnate in modo algoritmico");
    }

    private static void credit(String file, String start, String done) throws IOException {
        String line = read(MAIN.resolve(file)).lines().filter(l -> l.contains(start)).findFirst().orElse("");
        for (String part : new String[]{"CC BY-SA 4.0", "https://creativecommons.org/licenses/by-sa/4.0/", done})
            yes(line.contains(part), file + ": the Arcticons credit lacks \"" + part + "\"");
    }

    /** lot-1205c point 6: About credits every font the APK carries, with its licence, in English and in Italian. */
    public static void testAboutCreditsEveryBuiltInFontInBothLanguages() throws IOException {
        for (String[] where : new String[][]{{"SettingsPages.java", "Built-in fonts:"}, {"ItSettings.java", "Caratteri integrati:"}}) {
            String line = read(MAIN.resolve(where[0])).lines().filter(l -> l.contains(where[1])).findFirst().orElse("");
            for (String part : new String[]{"Roboto", "Roboto Mono", "Carrois Gothic SC", "Bebas Neue", "Blackout",
                    "Outward Block", "Tulpen One", "Saira ExtraCondensed ExtraBold", "SIL Open Font License 1.1", "Electroharmonix", "CC0"})
                yes(line.contains(part), where[0] + ": the fonts' credit lacks \"" + part + "\": " + line);
        }
    }

    /** Rule 27: replaces the shell's text polling at wizard step W_CLOCK. */
    public static void testWizardClockStepOffersAllSixteenStylesWithoutADescription() throws IOException {
        eq(16, ClockText.STYLES.length, "wizard offers sixteen styles, including No clock");
        eq(ClockText.STYLES.length, ClockText.NAMES.length, "one tile name per style");
        String wizard = read(MAIN.resolve("SettingsWizard.java"));
        String step = wizard.substring(wizard.indexOf("case W_CLOCK:"), wizard.indexOf("case W_BUTTON:"));
        yes(step.contains("hero(page, kit.ui.tr(\"Clock\"), null)"), "clock step has a title and no description");
        yes(step.contains("look.clockChoices(kit.card())"), "clock step offers the shared style choices");
        eq(false, read(MAIN.resolve("T.java")).contains("Sixteen styles"), "no Italian description left");
        eq(false, read(Path.of("e2e/sections/01-wizard.sh")).contains("expect \"Sedici stili\""), "the replaced shell check is removed");
    }

    /** Names Android shows in its own screens (Accessibility, Recents): the product name, or a translated string. */
    public static void testManifestLabelsAreTranslated() throws IOException {
        String manifest = read(Path.of("src/main/AndroidManifest.xml"));
        Set<String> en = resources("values"), wrong = new TreeSet<>();
        Matcher m = Pattern.compile("android:(?:label|description)=\"([^\"]*)\"").matcher(manifest);
        while (m.find()) {
            String v = m.group(1);
            if (v.startsWith("@string/") ? !en.contains(v.substring(8))
                    : !Set.of("Ganimede", "Ganimede Launcher").contains(v)) wrong.add(v);
        }
        eq(Set.of(), wrong, "manifest labels that are fixed English text");
        for (String lang : LANGUAGES) {
            Set<String> translated = resources("values-" + lang), untranslated = new TreeSet<>(en);
            untranslated.removeAll(translated);
            eq(Set.of(), untranslated, "strings.xml entries without a " + lang + " one");
        }
    }

    private static Set<String> resources(String dir) throws IOException {
        Set<String> names = new TreeSet<>();
        Matcher m = Pattern.compile("<string name=\"([^\"]+)\"").matcher(read(Path.of("src/main/res", dir, "strings.xml")));
        while (m.find()) names.add(m.group(1));
        return names;
    }

    public static void testEveryUsedEnglishTextHasATranslationInEveryLanguage() throws IOException {
        Set<String> used = scan(USED);
        used.addAll(branches());
        for (String lang : LANGUAGES) {
            Set<String> have = have(lang), missing = new TreeSet<>(used);
            yes(have.size() > 300, lang + ": the translation table was found");
            missing.removeAll(have);
            eq(Set.of(), missing, lang + ": English texts without an entry");
        }
    }

    /** Texts the sources pass through a variable (a title field, a constant) have an Italian entry; every language has all of them. */
    public static void testEveryLanguageHasEveryKeyOfTheItalianTable() throws IOException {
        Set<String> italian = have("it");
        for (String lang : LANGUAGES) {
            Set<String> missing = new TreeSet<>(italian);
            missing.removeAll(have(lang));
            eq(Set.of(), missing, lang + ": keys of the Italian table without an entry");
        }
    }

    /** Texts the sources pass through a variable (a name table, a title field), which the literal scan cannot see. */
    public static void testEveryTextHeldInATableHasATranslationInEveryLanguage() throws IOException {
        Set<String> held = new TreeSet<>();
        for (String[] names : new String[][]{Fonts.NAMES, ClockText.NAMES, IconLook.GLYPH_NAMES, IconLook.CONTAINER_NAMES, IconLook.FILL_NAMES,
                IconLook.COLOR_NAMES, Wx.TXT}) held.addAll(java.util.Arrays.asList(names));
        for (Bricks.Spec b : Bricks.of()) held.add(b.title());
        for (Object[] preset : Preferences.PRESETS) { held.add((String) preset[0]); held.add((String) preset[1]); }
        yes(held.size() > 40, "the tables were read");
        for (String lang : LANGUAGES) {
            Set<String> missing = new TreeSet<>(held);
            missing.removeAll(have(lang));
            eq(Set.of(), missing, lang + ": table texts without an entry");
        }
    }

    /** A translation keeps the English text's placeholders: same count and type, each position once (%1$s may move, %s may not). */
    public static void testTranslationsKeepThePlaceholdersOfTheEnglishText() throws IOException {
        for (String lang : LANGUAGES) {
            int seen = 0;
            for (String file : tableFiles(lang)) {
                Matcher m = ENTRY.matcher(read(MAIN.resolve(file)));
                while (m.find()) {
                    seen++;
                    String english = joined(m.group(1)), translated = joined(m.group(2));
                    eq(placeholders(english), placeholders(translated), lang + ": placeholders of \"" + english + "\" in \"" + translated + "\"");
                }
            }
            yes(seen > 300, lang + ": the entries were read");
        }
    }

    /** Badge appearance offers a colour by name (the bands' four, the accents' eight): no two share one, in any language. */
    public static void testTheBadgePagesTwelveColourNamesAreAllDifferentInEveryLanguage() throws IOException {
        Matcher accents = Pattern.compile("ACCENT_NAMES = \\{([^}]*)\\}").matcher(read(MAIN.resolve("SettingsLook.java")));
        yes(accents.find(), "the accent names were found");
        java.util.List<String> english = new java.util.ArrayList<>(java.util.List.of("Green", "Yellow", "Orange", "Light red"));
        Matcher name = PART.matcher(accents.group(1));
        while (name.find()) english.add(name.group(1));
        eq(12, english.size(), "four band colours and eight accents");
        for (String lang : new String[]{"en", "it", "fr", "es", "pt"}) {
            Set<String> seen = new TreeSet<>();
            for (String en : english) {
                String shown = lang.equals("en") ? en : table(lang).getOrDefault(en, en);
                yes(seen.add(shown), lang + ": \"" + shown + "\" names two colours of the badge page (" + en + ")");
            }
        }
    }

    /**
     * Issue 268 point 5 (user, 11/12: «Sì, ovunque»): how long ago a notification came reads «12 min», «3 h» in every
     * language, as in English: no «fa», «il y a», «hace», «há».
     */
    public static void testTheTimeSinceANotificationIsTheBareAmountInEveryLanguage() throws IOException {
        for (String lang : LANGUAGES) {
            java.util.Map<String, String> table = table(lang);
            for (long[] minutesAndShown : new long[][]{{12, 12}, {3 * 60 + 20, 3}}) {
                Inbox.Ago a = Inbox.ago(minutesAndShown[0]);
                String shown = String.format(java.util.Locale.ROOT, table.getOrDefault(a.format(), "(no entry for " + a.format() + ")"), a.n());
                eq(minutesAndShown[1] + (a.unit() == Inbox.Unit.MIN ? " min" : " h"), shown, lang + ": " + minutesAndShown[0] + " minutes ago");
            }
        }
    }

    /** The language's table as English text to its text. */
    private static java.util.Map<String, String> table(String lang) throws IOException {
        java.util.Map<String, String> out = new java.util.HashMap<>();
        for (String file : tableFiles(lang)) {
            Matcher m = ENTRY.matcher(read(MAIN.resolve(file)));
            while (m.find()) out.put(joined(m.group(1)), joined(m.group(2)));
        }
        return out;
    }

    private static String joined(String literals) {
        StringBuilder text = new StringBuilder();
        Matcher part = PART.matcher(literals);
        while (part.find()) text.append(unescape(part.group(1)));
        return text.toString();
    }

    /** Position (explicit, or in order) to conversion, plus how many literal percent signs. */
    private static java.util.Map<String, Integer> placeholders(String text) {
        java.util.Map<String, Integer> out = new java.util.TreeMap<>();
        Matcher m = PLACEHOLDER.matcher(text);
        int next = 1;
        while (m.find()) {
            String position = m.group(2).equals("%") ? "%%" : m.group(1) != null ? m.group(1) + "$" + m.group(2) : next++ + "$" + m.group(2);
            out.merge(position, 1, Integer::sum);
        }
        return out;
    }

    public static void testTheScansFoundTheTextsTheyAreMeantToCheck() throws IOException {
        yes(scan(USED).size() > 200, "the literal scan found the texts used by the screens");
    }

    /**
     * Issue 245, first round's defect 1 (user, 9/12): the own image's tile, the last of the button's icons, is "Choose image",
     * «Scegli immagine», not «Immagine personale…», which took three lines in the row of five tiles.
     */
    public static void testTheButtonsOwnImageTileIsChooseImage() throws IOException {
        String names = read(MAIN.resolve("ButtonIcon.java")).lines().filter(l -> l.contains(" NAMES = {")).findFirst().orElse("").trim();
        yes(names.endsWith(", \"Choose image\"};"), "ButtonIcon.NAMES ends with the own image's \"Choose image\": " + names);
        yes((read(MAIN.resolve("T.java")) + read(MAIN.resolve("ItSettings.java"))).contains("it(\"Choose image\", \"Scegli immagine\")"),
                "\"Choose image\" translates as «Scegli immagine»");
    }

    /**
     * Issue 248, spec 2: the button page's options button is "Ganimede button options", «Opzioni del pulsante Ganimede»; in
     * French, Spanish and Portuguese as the other options titles: the language's "Options" (the first word of its "Clock
     * options") and its name of the button.
     */
    public static void testTheButtonPagesOptionsTitleInEveryLanguage() throws IOException {
        eq("Opzioni del pulsante Ganimede", table("it").get("Ganimede button options"), "it: \"Ganimede button options\"");
        for (String lang : new String[]{"fr", "es", "pt"}) {
            java.util.Map<String, String> t = table(lang);
            String title = t.get("Ganimede button options"), options = t.get("Clock options").split(" ")[0], button = t.get("Ganimede button");
            yes(title != null, lang + ": \"Ganimede button options\" has an entry");
            yes(title.startsWith(options + " ") && title.toLowerCase(java.util.Locale.ROOT).contains(button.toLowerCase(java.util.Locale.ROOT)),
                    lang + ": \"" + title + "\" starts with \"" + options + "\" as the other options titles and names the button \"" + button + "\"");
        }
    }

    /**
     * Issue 251, spec 1 (user, 9/12: «Forecast diventa "Popup ganimede" "Apri Breezy Weather"»): the weather tap's tiles say
     * what they open, «Pop-up Ganimede» and «Apri Breezy Weather». French, Spanish and Portuguese name the pop-up with the
     * word of their other pop-ups (the last word of their "✎ Edit pop-up") and open Breezy Weather with the verb of their
     * "Open the button's pop-up".
     */
    public static void testTheWeatherTapTilesNameWhatTheyOpenInEveryLanguage() throws IOException {
        eq("Pop-up Ganimede", table("it").get("Ganimede pop-up"), "it: \"Ganimede pop-up\"");
        eq("Apri Breezy Weather", table("it").get("Open Breezy Weather"), "it: \"Open Breezy Weather\"");
        for (String lang : new String[]{"fr", "es", "pt"}) {
            java.util.Map<String, String> t = table(lang);
            String[] edit = t.get("✎ Edit pop-up").split(" ");
            String popup = t.get("Ganimede pop-up"), word = edit[edit.length - 1];
            yes(popup != null && popup.contains("Ganimede") && popup.toLowerCase(java.util.Locale.ROOT).contains(word.toLowerCase(java.util.Locale.ROOT)),
                    lang + ": \"Ganimede pop-up\" is \"" + popup + "\": it names Ganimede and the pop-up as \"" + word + "\", as its other pop-ups");
            String breezy = t.get("Open Breezy Weather"), open = t.get("Open the button's pop-up").split(" ")[0];
            yes(breezy != null && breezy.startsWith(open + " ") && breezy.contains(t.get("Breezy Weather")),
                    lang + ": \"Open Breezy Weather\" is \"" + breezy + "\": it starts with \"" + open + "\" and names Breezy Weather");
        }
    }

    /**
     * Issue 251, spec 2: "Get Breezy Weather"'s choice names its two builds «Versione standard» and «Versione FOSS»; French,
     * Spanish and Portuguese start both with the word of their "Version %s", the FOSS one keeps "FOSS", and the two differ.
     */
    public static void testGetBreezysChoiceNamesTheStandardAndTheFossVersionInEveryLanguage() throws IOException {
        eq("Versione standard", table("it").get("Standard version"), "it: \"Standard version\"");
        eq("Versione FOSS", table("it").get("FOSS version"), "it: \"FOSS version\"");
        for (String lang : new String[]{"fr", "es", "pt"}) {
            java.util.Map<String, String> t = table(lang);
            String standard = t.get("Standard version"), foss = t.get("FOSS version"), version = t.get("Version %s").split(" ")[0];
            yes(standard != null && standard.startsWith(version + " ") && !standard.equals(foss),
                    lang + ": \"Standard version\" is \"" + standard + "\": it starts with \"" + version + "\" and is not the FOSS one");
            yes(foss != null && foss.startsWith(version + " ") && foss.contains("FOSS"),
                    lang + ": \"FOSS version\" is \"" + foss + "\": it starts with \"" + version + "\" and says FOSS");
        }
    }

    /** Rule 27: the short tabs and full sheet titles retain the approved Italian names. */
    public static void testCustomizeShortTabsAndFullTitlesInItalian() throws IOException {
        String translations = read(MAIN.resolve("T.java")) + read(MAIN.resolve("ItSettings.java"));
        for (String[] pair : new String[][]{{Bricks.tabTitle("Whole screen"), "Schermo"},
                {Bricks.tabTitle(Bricks.find("line").title()), "Meteo"},
                {Bricks.find("line").title(), "Data e meteo"}, {Bricks.find("apps").title(), "App"}})
            yes(translations.contains("it(\"" + pair[0] + "\", \"" + pair[1] + "\")"),
                    pair[0] + " translates as " + pair[1]);
    }
}
