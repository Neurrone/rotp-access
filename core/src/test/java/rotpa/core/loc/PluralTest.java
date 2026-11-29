package rotpa.core.loc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import rotpa.core.loc.PluralRules.Form;

class PluralTest {
    @Test
    void cldrFormsPerLanguage() {
        assertEquals(Form.ONE, PluralRules.of("en", 1));
        assertEquals(Form.MANY, PluralRules.of("en", 0));
        assertEquals(Form.MANY, PluralRules.of("en", 21));
        assertEquals(Form.ONE, PluralRules.of("fr", 0));
        assertEquals(Form.MANY, PluralRules.of("fr", 2));
        assertEquals(Form.ONE, PluralRules.of("ru", 21));
        assertEquals(Form.MANY, PluralRules.of("ru", 11));
        assertEquals(Form.FEW, PluralRules.of("ru", 23));
        assertEquals(Form.MANY, PluralRules.of("ru", 13));
        assertEquals(Form.MANY, PluralRules.of("pl", 21));
        assertEquals(Form.FEW, PluralRules.of("pl", 22));
        assertEquals(Form.FEW, PluralRules.of("sk", 3));
        assertEquals(Form.MANY, PluralRules.of("sk", 5));
        assertEquals(Form.FEW, PluralRules.of("ro", 0));
        assertEquals(Form.FEW, PluralRules.of("ro", 119));
        assertEquals(Form.MANY, PluralRules.of("ro", 20));
        assertEquals(Form.MANY, PluralRules.of("zh", 1));
        assertEquals(Form.ONE, PluralRules.of("en", -1));
        assertEquals(Form.ONE, PluralRules.of(null, 1));
    }

    private static Map<String, Map<String, String>> table(String... kv) {
        Map<String, String> ui = new HashMap<String, String>();
        for (int i = 0; i < kv.length; i += 2) {
            ui.put(kv[i], kv[i + 1]);
        }
        Map<String, Map<String, String>> t = new HashMap<String, Map<String, String>>();
        t.put("ui", ui);
        return t;
    }

    @Test
    void pluralPicksTheFormOfTheLanguageThatHasTheString() {
        Loc.installFallback(table("turns", "{count} turns", "turns.one", "{count} turn", "ships", "{count} ships of {who}"));
        Loc.install("en", Collections.<String, Map<String, String>>emptyMap());
        assertEquals("1 turn", Loc.plural("ui", "turns", 1));
        assertEquals("3 turns", Loc.plural("ui", "turns", 3));
        assertEquals("1 ships of Alkari", Loc.plural("ui", "ships", 1, "who", "Alkari")); // no .one: the plain key
        Loc.install("ru", table("turns", "{count} ходов", "turns.one", "{count} ход", "turns.few", "{count} хода"));
        assertEquals("21 ход", Loc.plural("ui", "turns", 21));
        assertEquals("23 хода", Loc.plural("ui", "turns", 23));
        assertEquals("25 ходов", Loc.plural("ui", "turns", 25));
        // A string the language lacks falls back to English, with English's rule.
        assertEquals("1 ships of x", Loc.plural("ui", "ships", 1, "who", "x"));
        Loc.install("en", Collections.<String, Map<String, String>>emptyMap());
    }
}
