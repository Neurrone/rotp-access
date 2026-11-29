package rotpa.module;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import rotpa.core.loc.FlatJson;
import rotpa.core.loc.PluralRules;

/**
 * The locale lint (plan 4.2): over every locale/&lt;lang&gt;/ui.json the module
 * ships,
 * <ul>
 * <li>every key the code names (Loc.get, Loc.plural, Loc.getOrDefault,
 * Setting.loc, a key chord's or key action's name, a usage hint's key) is
 * in English;</li>
 * <li>every key built from a literal prefix ("part." + p) has at least one
 * English key under that prefix;</li>
 * <li>a translation has only keys English has, with the same placeholders;</li>
 * <li>plural forms (".one", ".few") have their plain key and occur only in a
 * language whose plural rules have that form;</li>
 * <li>no English key is dead: each is named by the code, or lies under a
 * prefix the code builds keys from, or is a plural form of a used key.</li>
 * </ul>
 */
class LocLintTest {
    private static final File MODULE_SRC = new File("src/main/java");
    private static final File CORE_SRC = new File("../core/src/main/java");
    private static final File LOCALES = new File("src/main/resources/locale");

    // A call that takes a "ui" key: the key is its first argument (Loc's after the table).
    private static final Pattern[] KEY_CALLS = {
            Pattern.compile("Loc\\.(?:get|plural|getOrDefault)\\(\\s*(?:\"ui\"|TABLE)\\s*,\\s*"),
            Pattern.compile("Setting\\.loc\\(\\s*"),
            Pattern.compile("\\.add\\(\\s*(?=\"hint\\.)"),
    };
    // Calls whose second argument is a "ui" key.
    private static final Pattern[] SECOND_ARG_CALLS = {
            Pattern.compile("KeyChord\\.of\\("),
            Pattern.compile("InputAction\\.(?:of|nav)\\("),
    };
    private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern VAR = Pattern.compile("\\{(\\w+)\\}");
    private static final Pattern KEYLIKE = Pattern.compile("[a-z][a-z0-9_]*(\\.[A-Za-z0-9_]+)+");
    private static final Pattern PREFIXLIKE = Pattern.compile("[a-z][a-z0-9_]*(\\.[A-Za-z0-9_]+)*\\.");

    private static String source;

    private static String sources() throws IOException {
        if (source == null) {
            StringBuilder sb = new StringBuilder();
            for (File root : new File[] {MODULE_SRC, CORE_SRC}) {
                try (Stream<Path> files = Files.walk(root.toPath())) {
                    for (Path p : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".java"))::iterator) {
                        sb.append(new String(Files.readAllBytes(p), StandardCharsets.UTF_8)).append('\n');
                    }
                }
            }
            source = sb.toString();
        }
        return source;
    }

    private static Map<String, String> table(String lang) throws IOException {
        File f = new File(new File(LOCALES, lang), "ui.json");
        return FlatJson.parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
    }

    // The argument text from start to its end (the first top-level comma or closing parenthesis).
    private static String argument(String s, int start) {
        int depth = 0;
        boolean inString = false;
        for (int i = start; i < s.length(); i++) {
            char c = s.charAt(i);
            if (inString) {
                if (c == '\\') {
                    i++;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (c == '"') {
                inString = true;
            } else if (c == '(') {
                depth++;
            } else if (c == ')') {
                if (depth == 0) {
                    return s.substring(start, i);
                }
                depth--;
            } else if (c == ',' && depth == 0) {
                return s.substring(start, i);
            }
        }
        return s.substring(start);
    }

    /** Keys named whole, and prefixes keys are built from ("part." + p), as the code names them. */
    private static void named(Set<String> keys, Set<String> prefixes) throws IOException {
        String s = sources();
        List<String> args = new ArrayList<String>();
        for (Pattern p : KEY_CALLS) {
            Matcher m = p.matcher(s);
            while (m.find()) {
                args.add(argument(s, m.end()));
            }
        }
        for (Pattern p : SECOND_ARG_CALLS) {
            Matcher m = p.matcher(s);
            while (m.find()) {
                String first = argument(s, m.end());
                int at = m.end() + first.length();
                if (at < s.length() && s.charAt(at) == ',') {
                    args.add(argument(s, at + 1));
                }
            }
        }
        for (String arg : args) {
            Matcher lit = LITERAL.matcher(arg);
            while (lit.find()) {
                String text = lit.group(1);
                // A literal followed by + is a prefix the key is built from; one after + a suffix.
                String after = arg.substring(lit.end()).trim();
                String before = arg.substring(0, lit.start()).trim();
                if (before.endsWith("+") || text.startsWith(".") || text.startsWith("_")) {
                    continue; // a suffix appended to a key, not a key
                }
                if (after.startsWith("+")) {
                    prefixes.add(text);
                } else if (!text.isEmpty()) {
                    keys.add(text);
                }
            }
        }
    }

    /** The bases the code counts with Loc.plural: their ".one" / ".few" keys are plural forms. */
    private static Set<String> pluralBases() throws IOException {
        String s = sources();
        Set<String> out = new TreeSet<String>();
        Matcher m = Pattern.compile("Loc\\.plural\\(\\s*(?:\"ui\"|TABLE)\\s*,\\s*").matcher(s);
        while (m.find()) {
            Matcher lit = LITERAL.matcher(argument(s, m.end()));
            while (lit.find()) {
                out.add(lit.group(1));
            }
        }
        return out;
    }

    /** Literals appended to a key ("_short", ".none"). */
    private static Set<String> suffixes() throws IOException {
        Set<String> out = new TreeSet<String>();
        Matcher m = Pattern.compile("\\+\\s*\"([._][A-Za-z0-9_.]+)\"").matcher(sources());
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }

    @Test
    void everyKeyTheCodeNamesIsInEnglish() throws IOException {
        Map<String, String> en = table("en");
        Set<String> keys = new TreeSet<String>();
        Set<String> prefixes = new TreeSet<String>();
        named(keys, prefixes);
        assertTrue(keys.size() > 500, "the scan found too few keys (" + keys.size() + "): the patterns broke");
        List<String> missing = new ArrayList<String>();
        for (String k : keys) {
            if (!en.containsKey(k)) {
                missing.add(k);
            }
        }
        for (String p : prefixes) {
            boolean any = false;
            for (String k : en.keySet()) {
                if (k.startsWith(p)) {
                    any = true;
                    break;
                }
            }
            if (!any) {
                missing.add(p + "*");
            }
        }
        assertTrue(missing.isEmpty(), "keys the code names but English lacks: " + missing);
    }

    @Test
    void noEnglishKeyIsDead() throws IOException {
        Map<String, String> en = table("en");
        Set<String> keys = new TreeSet<String>();
        Set<String> prefixes = new TreeSet<String>();
        named(keys, prefixes);
        // Any key-like literal anywhere (ids passed on to a Loc call, labels in tables) counts as a use.
        Matcher lit = LITERAL.matcher(sources());
        while (lit.find()) {
            String t = lit.group(1);
            if (PREFIXLIKE.matcher(t).matches()) {
                prefixes.add(t);
            } else if (KEYLIKE.matcher(t).matches()) {
                keys.add(t);
            }
        }
        Set<String> plurals = pluralBases();
        Set<String> suffixes = suffixes();
        List<String> dead = new ArrayList<String>();
        for (String k : en.keySet()) {
            String base = pluralForm(k) && plurals.contains(k.substring(0, k.length() - 4))
                    ? k.substring(0, k.length() - 4) : k;
            if (keys.contains(k) || keys.contains(base) || underPrefix(k, prefixes) || suffixed(k, keys, suffixes)) {
                continue;
            }
            dead.add(k);
        }
        assertTrue(dead.isEmpty(), "English keys nothing uses (" + dead.size() + "): " + dead);
    }

    private static boolean pluralForm(String k) {
        return k.endsWith(".one") || k.endsWith(".few");
    }

    private static boolean suffixed(String k, Set<String> keys, Set<String> suffixes) {
        for (String s : suffixes) {
            if (k.endsWith(s) && keys.contains(k.substring(0, k.length() - s.length()))) {
                return true;
            }
        }
        return false;
    }

    private static boolean underPrefix(String k, Set<String> prefixes) {
        for (String p : prefixes) {
            if (k.startsWith(p)) {
                return true;
            }
        }
        return false;
    }

    @Test
    void translationsMatchEnglish() throws IOException {
        Map<String, String> en = table("en");
        File[] dirs = LOCALES.listFiles(File::isDirectory);
        assertTrue(dirs != null && dirs.length > 0, "no locale folders under " + LOCALES.getAbsolutePath());
        Map<String, List<String>> problems = new TreeMap<String, List<String>>();
        Set<String> plurals = pluralBases();
        for (File dir : dirs) {
            String lang = dir.getName();
            if (!new File(dir, "ui.json").isFile()) {
                problems.computeIfAbsent(lang, x -> new ArrayList<String>()).add("no ui.json");
                continue;
            }
            Map<String, String> t = table(lang);
            boolean hasOne = false;
            boolean hasFew = false;
            for (int n = 0; n <= 200; n++) {
                PluralRules.Form f = PluralRules.of(lang, n);
                hasOne |= f == PluralRules.Form.ONE;
                hasFew |= f == PluralRules.Form.FEW;
            }
            for (Map.Entry<String, String> e : t.entrySet()) {
                String k = e.getKey();
                List<String> out = problems.computeIfAbsent(lang, x -> new ArrayList<String>());
                // A ".one" / ".few" key is a plural form only of a base the code counts with.
                String cut = pluralForm(k) ? k.substring(0, k.length() - 4) : k;
                boolean one = k.endsWith(".one") && plurals.contains(cut);
                boolean few = k.endsWith(".few") && plurals.contains(cut);
                String base = one || few ? cut : k;
                if ((one || few) && !t.containsKey(base)) {
                    out.add(k + ": a plural form without its plain key");
                }
                if (one && !hasOne || few && !hasFew) {
                    out.add(k + ": " + lang + " has no " + (one ? "singular" : "few") + " form");
                }
                String ref = one || few ? en.get(base) : en.get(k);
                if (ref == null) {
                    out.add(k + ": not an English key");
                    continue;
                }
                Set<String> want = vars(ref);
                Set<String> have = vars(e.getValue());
                if (one || few) {
                    // A form may drop {count} ("one ship") but may not bring a new placeholder.
                    want.add("count");
                    if (!want.containsAll(have)) {
                        out.add(k + ": placeholders " + have + " not in " + want);
                    }
                } else if (!want.equals(have)) {
                    out.add(k + ": placeholders " + have + ", English has " + want);
                }
            }
        }
        problems.values().removeIf(List::isEmpty);
        assertTrue(problems.isEmpty(), "locale problems: " + problems);
    }

    private static Set<String> vars(String template) {
        Set<String> out = new TreeSet<String>();
        Matcher m = VAR.matcher(template);
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }
}
