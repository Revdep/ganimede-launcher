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

/** Every English text the screens look up through T / ui.tr / ui.f has an Italian entry (read from the sources). */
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
    private static final Pattern KEY = Pattern.compile("\\bit\\(\\s*" + LIT + "\\s*,");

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
    public static void testWizardClockStepDescribesAllSixteenStylesInBothLanguages() throws IOException {
        eq(16, ClockText.STYLES.length, "wizard offers sixteen styles, including No clock");
        eq(ClockText.STYLES.length, ClockText.NAMES.length, "one tile name per style");
        String summary = "Sixteen styles, from a simple time to words and a flip clock.";
        String wizard = read(MAIN.resolve("SettingsWizard.java"));
        String step = wizard.substring(wizard.indexOf("case W_CLOCK:"), wizard.indexOf("case W_BUTTON:"));
        yes(step.contains("kit.ui.tr(\"" + summary + "\")"), "clock step uses the matching description");
        yes(step.contains("look.clockChoices(kit.card())"), "clock step offers the shared style choices");
        yes(read(MAIN.resolve("T.java")).contains("it(\"" + summary
                + "\", \"Sedici stili, dall'ora semplice alle parole e all'orologio a palette.\")"), "Italian clock-step description");
        eq(false, read(Path.of("e2e/sections/01-wizard.sh")).contains("expect \"Sedici stili\""), "the replaced shell check is removed");
    }

    /** Names Android shows in its own screens (Accessibility, Recents): the product name, or a translated string. */
    public static void testManifestLabelsAreTranslated() throws IOException {
        String manifest = read(Path.of("src/main/AndroidManifest.xml"));
        Set<String> en = resources("values"), it = resources("values-it"), wrong = new TreeSet<>();
        Matcher m = Pattern.compile("android:(?:label|description)=\"([^\"]*)\"").matcher(manifest);
        while (m.find()) {
            String v = m.group(1);
            if (v.startsWith("@string/") ? !en.contains(v.substring(8)) || !it.contains(v.substring(8))
                    : !Set.of("Ganimede", "Ganimede Launcher").contains(v)) wrong.add(v);
        }
        eq(Set.of(), wrong, "manifest labels that are fixed English text or lack an Italian string");
        Set<String> untranslated = new TreeSet<>(en);
        untranslated.removeAll(it);
        eq(Set.of(), untranslated, "strings.xml entries without an Italian one");
    }

    private static Set<String> resources(String dir) throws IOException {
        Set<String> names = new TreeSet<>();
        Matcher m = Pattern.compile("<string name=\"([^\"]+)\"").matcher(read(Path.of("src/main/res", dir, "strings.xml")));
        while (m.find()) names.add(m.group(1));
        return names;
    }

    public static void testEveryUsedEnglishTextHasItalian() throws IOException {
        Set<String> have = scan(KEY, "T.java", "ItSettings.java");
        yes(have.size() > 300, "the translation tables were found");
        Set<String> missing = scan(USED);
        missing.addAll(branches());
        missing.removeAll(have);
        eq(Set.of(), missing, "English texts without an Italian entry");
    }

    /** Texts the sources pass through a variable (a name table, a title field), which the literal scan cannot see. */
    public static void testEveryTextHeldInATableHasItalian() throws IOException {
        Set<String> have = scan(KEY, "T.java", "ItSettings.java"), held = new TreeSet<>(), missing = new TreeSet<>();
        for (String[] names : new String[][]{Fonts.NAMES, ClockText.NAMES, IconLook.GLYPH_NAMES, IconLook.CONTAINER_NAMES, IconLook.FILL_NAMES,
                IconLook.COLOR_NAMES, Wx.TXT}) held.addAll(java.util.Arrays.asList(names));
        for (Bricks.Spec b : Bricks.of()) held.add(b.title());
        for (Object[] preset : Preferences.PRESETS) { held.add((String) preset[0]); held.add((String) preset[1]); }
        yes(held.size() > 40, "the tables were read");
        for (String h : held) if (!have.contains(h)) missing.add(h);
        eq(Set.of(), missing, "table texts without an Italian entry");
    }

    public static void testTheScansFoundTheTextsTheyAreMeantToCheck() throws IOException {
        yes(scan(USED).size() > 200, "the literal scan found the texts used by the screens");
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
