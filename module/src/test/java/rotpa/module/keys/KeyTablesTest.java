package rotpa.module.keys;

import static java.awt.event.KeyEvent.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Map;

import org.junit.jupiter.api.Test;

import rotpa.core.input.ChordRules;
import rotpa.core.input.ChordText;
import rotpa.core.input.GameKeys;
import rotpa.core.input.InputAction;
import rotpa.core.input.InputRegistry;
import rotpa.core.input.KeyChord;
import rotpa.core.input.KeyContexts;
import rotpa.core.loc.FlatJson;

// The rebinding tables against docs/chord-conflicts.md: where each key is
// live, and what the game binds on each screen.
class KeyTablesTest {
    private final GameKeys game = KeyTables.game();

    private GameKeys.Binding on(String situation, int code, boolean shift, boolean ctrl, boolean alt) {
        return game.find(situation, code, shift, ctrl, alt);
    }

    @Test
    void theAuditsDistinctGameChordsAreBindings() {
        // Corrections 1-7 of the audit.
        assertNotNull(on(KeyTables.MAP_CURSOR, VK_F, true, true, false), "Ctrl+Shift+F: flag colour backwards");
        assertNotNull(on(KeyTables.MAP_CURSOR, VK_HOME, false, false, true), "Alt+Home: auto flag on all");
        assertNotNull(on(KeyTables.MAP_CURSOR, VK_TAB, false, false, false), "Tab: next destination");
        assertNotNull(on(KeyTables.MAP_CURSOR, VK_SPACE, false, false, false), "Space: next idle fleet");
        assertNotNull(on(KeyTables.MAP_CURSOR, VK_7, true, false, false), "Shift+7: reverse flag loop");
        assertNotNull(on(KeyTables.MAP_CURSOR, VK_8, false, true, false), "Ctrl+8: same-colour flag loop");
        assertNotNull(on(KeyTables.HISTORY, VK_3, true, false, false), "Shift+digit: replay pace x10");
        assertNotNull(on(KeyTables.FRONT, VK_LEFT, false, true, false), "Ctrl+Left: listing width");
        assertNotNull(on(KeyTables.MAP_CURSOR, VK_MINUS, false, false, true), "Alt+-: full galaxy view");
        assertNotNull(on(KeyTables.MAP_PROMPT, VK_E, true, false, false), "combat prompt Shift+E");
        assertNotNull(on(KeyTables.COMBAT, VK_A, true, false, false), "combat Shift+A");
    }

    @Test
    void chordsTheGameOnlyRepeatsAreFree() {
        assertNull(on(KeyTables.MAP_CURSOR, VK_C, false, true, false), "Ctrl+C acts as C");
        assertNull(on(KeyTables.MAP_CURSOR, VK_C, true, false, false), "Shift+C acts as C");
        assertNull(on(KeyTables.MAP_CURSOR, VK_B, false, true, false), "Ctrl+B acts as B");
        assertNull(on(KeyTables.MAP_CURSOR, VK_PAGE_UP, false, true, false), "Ctrl+PgUp acts as PgUp");
        assertNull(on(KeyTables.MAP_CURSOR, VK_W, true, false, false), "Shift+W acts as W");
        assertNull(on(KeyTables.MAP_CURSOR, VK_7, false, false, true), "Alt+7 acts as 7");
    }

    @Test
    void keysNoScreenBindsAreFreeEverywhere() {
        int[] free = {VK_K, VK_SLASH, VK_BACK_SLASH, VK_OPEN_BRACKET, VK_CLOSE_BRACKET, VK_SEMICOLON, VK_QUOTE,
                VK_COMMA, VK_PERIOD, VK_BACK_QUOTE};
        for (String s : new String[] {KeyTables.FRONT, KeyTables.MAP_CURSOR, KeyTables.MAP_PANEL,
                KeyTables.MAP_PROMPT, KeyTables.EMPIRE_MAP, KeyTables.HISTORY, KeyTables.COMBAT, KeyTables.OTHER}) {
            for (int code : free) {
                for (int m = 0; m < 8; m++) {
                    boolean shift = (m & 1) != 0;
                    if (code == VK_SLASH && shift) {
                        continue; // '?' is help on several screens
                    }
                    assertNull(on(s, code, shift, (m & 2) != 0, (m & 4) != 0), s + " " + code + " mods " + m);
                }
            }
        }
    }

    @Test
    void everyKeyHasItsContext() {
        KeyContexts c = KeyTables.contexts();
        for (String ctx : KeyTables.CONTEXT_ORDER) {
            assertTrue(c.has(ctx), ctx);
        }
        assertEquals(KeyTables.MAP, KeyTables.contextOf(InputAction.of("map.up", "l")));
        assertEquals(KeyTables.MAP_EXAMINE, KeyTables.contextOf(InputAction.of("map.examine.leave", "l")));
        assertEquals(KeyTables.MAP_TARGET, KeyTables.contextOf(InputAction.of("map.target.preview", "l")));
        assertEquals(KeyTables.BATTLE_GRID, KeyTables.contextOf(InputAction.of("combat.preview", "l")));
        assertEquals(KeyTables.BATTLE, KeyTables.contextOf(InputAction.of("combat.scan.jump", "l")));
        assertEquals(KeyTables.LISTS, KeyTables.contextOf(InputAction.of("nav.UP", "l")));
        assertEquals(KeyTables.IN_GAME, KeyTables.contextOf(InputAction.of("glance.turn", "l")));
        assertEquals(KeyTables.HISTORY_MAP, KeyTables.contextOf(InputAction.of("history.up", "l")));
        assertEquals(KeyTables.FLEETS_MAP, KeyTables.contextOf(InputAction.of("fleets.box.start", "l")));
        assertTrue(c.overlap(KeyTables.FLEETS_MAP, KeyTables.MAP));
        assertTrue(!c.overlap(KeyTables.FLEETS_MAP, KeyTables.EMPIRE));
        assertTrue(c.overlap(KeyTables.IN_GAME, KeyTables.MAP));
        assertTrue(c.overlap(KeyTables.LISTS, KeyTables.MAP));
        assertTrue(!c.overlap(KeyTables.MAP, KeyTables.HISTORY_MAP));
        assertTrue(!c.overlap(KeyTables.SLIDERS, KeyTables.BATTLE_GRID));
    }

    private static KeyChord key(int code) {
        return KeyChord.of(code, KeyNames.INSTANCE.nameKey(code));
    }

    @Test
    void rebindingTheMapsKeys() {
        InputRegistry keys = new InputRegistry();
        keys.register(InputAction.of("glance.turn", "l").bind(key(VK_K).ctrl()).when(() -> true));
        keys.register(InputAction.nav(rotpa.core.nav.NavAction.UP, "l").bind(key(VK_UP)));
        InputAction mapUp = keys.register(InputAction.of("map.up", "l").bind(key(VK_UP)).when(() -> true));
        InputAction capital = keys.register(InputAction.of("map.capital", "l").bind(key(VK_C).ctrl())
                .when(() -> true));
        keys.register(InputAction.of("history.home", "l").bind(key(VK_C).ctrl()).when(() -> true));
        ChordRules rules = new ChordRules(keys, KeyTables.contexts(), KeyTables::contextOf, game, KeyNames::digit,
                KeyNames.DIGIT_CODES);
        assertEquals(ChordRules.Verdict.Kind.MOD_KEY,
                rules.check(capital, Collections.singletonList(key(VK_K).ctrl()), null).kind);
        assertEquals(ChordRules.Verdict.Kind.GAME_KEY,
                rules.check(capital, Collections.singletonList(key(VK_W).alt()), null).kind);
        assertTrue(rules.check(capital, Collections.singletonList(key(VK_J).ctrl()), null).ok());
        assertTrue(rules.check(mapUp, Collections.singletonList(key(VK_UP)), null).ok(), "its approved default");
        // The History map's Ctrl+C is never live with the galaxy map's.
        assertTrue(rules.check(capital, Collections.singletonList(key(VK_C).ctrl()), null).ok());
    }

    @Test
    void everyBindableKeyHasANameAndReadsBack() throws Exception {
        File f = new File("src/main/resources/locale/en/ui.json");
        Map<String, String> en = FlatJson.parse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
        for (int code : KeyNames.INSTANCE.all()) {
            String token = KeyNames.INSTANCE.token(code);
            assertEquals(code, KeyNames.INSTANCE.code(token), token);
            assertTrue(en.containsKey(KeyNames.INSTANCE.nameKey(code)), "no name for " + token);
            KeyChord c = KeyChord.of(code, KeyNames.INSTANCE.nameKey(code)).ctrl().shift();
            String text = ChordText.write(Collections.singletonList(c), KeyNames.INSTANCE);
            assertEquals(c, ChordText.read(text, KeyNames.INSTANCE).get(0));
        }
        assertNull(KeyNames.INSTANCE.token(VK_SHIFT), "a modifier alone cannot be bound");
        assertNull(KeyNames.INSTANCE.token(VK_ADD), "the numpad stays the game's");
    }
}
