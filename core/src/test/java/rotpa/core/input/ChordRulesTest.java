package rotpa.core.input;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The rebinding rules: a chord is refused when another mod key answers it in a
// situation both are live in (unless the default table pairs them on purpose),
// or when the game gives it a meaning of its own where the key is live (unless
// it is the key's own approved default).
class ChordRulesTest {
    private static final int UP = 38;
    private static final int K = 75;
    private static final int S = 83;
    private static final int C = 67;
    private static final int D1 = 49;
    private static final int D2 = 50;
    private static final int Q = 81;

    private final InputRegistry keys = new InputRegistry();
    private final Map<String, String> contextOf = new HashMap<String, String>();
    private final KeyContexts contexts = new KeyContexts()
            .define("screen", "front", "map_cursor", "map_panel", "history")
            .define("ingame", "map_cursor", "map_panel", "history")
            .define("map", "map_cursor")
            .define("history", "history");
    private final GameKeys game = new GameKeys();

    private InputAction add(String id, String context, KeyChord chord) {
        InputAction a = keys.register(InputAction.of(id, "l").bind(chord).when(() -> true));
        contextOf.put(id, context);
        return a;
    }

    private ChordRules rules() {
        return new ChordRules(keys, contexts, a -> contextOf.get(a.id), game,
                code -> code >= D1 && code <= D1 + 8, new int[] {D1, D2, D1 + 2, D1 + 3, D1 + 4, D1 + 5, D1 + 6,
                        D1 + 7, D1 + 8});
    }

    private static List<KeyChord> one(KeyChord c) {
        return Collections.singletonList(c);
    }

    private static KeyChord key(int code) {
        return KeyChord.of(code, "key");
    }

    @Test
    void anotherKeyInTheSameContextIsAClash() {
        InputAction turn = add("glance.turn", "ingame", key(K).ctrl());
        InputAction capital = add("map.capital", "map", key(C).ctrl());
        ChordRules.Verdict v = rules().check(capital, one(key(K).ctrl()), null);
        assertEquals(ChordRules.Verdict.Kind.MOD_KEY, v.kind);
        assertSame(turn, v.other);
    }

    @Test
    void contextsThatAreNeverLiveTogetherShareChords() {
        add("history.capital", "history", key(Q).shift());
        InputAction capital = add("map.capital", "map", key(C).ctrl());
        assertTrue(rules().check(capital, one(key(Q).shift()), null).ok());
    }

    @Test
    void theDefaultTablesOwnShadowsStand() {
        // The map cursor's Up over the list's Up: both on their defaults.
        InputAction listUp = add("nav.UP", "screen", key(UP));
        InputAction mapUp = add("map.up", "map", key(UP));
        assertTrue(rules().check(mapUp, one(key(UP)), null).ok());
        assertTrue(rules().check(listUp, one(key(UP)), null).ok());
    }

    @Test
    void aShadowTheDefaultsDoNotMakeIsAClash() {
        InputAction listUp = add("nav.UP", "screen", key(UP));
        InputAction capital = add("map.capital", "map", key(C).ctrl());
        // Up is not the capital key's default: taking it would hide the list's Up.
        ChordRules.Verdict v = rules().check(capital, one(key(UP)), null);
        assertEquals(ChordRules.Verdict.Kind.MOD_KEY, v.kind);
        assertSame(listUp, v.other);
    }

    @Test
    void aMovedKeyNoLongerCountsAsADefaultPair() {
        InputAction mapUp = add("map.up", "map", key(UP));
        InputAction capital = add("map.capital", "map", key(C).ctrl());
        mapUp.rebind(one(key(Q)));
        // Another key moved onto Up (as a hand-edited file could): Up is
        // mapUp's default, but this pair is not the table's own.
        capital.rebind(one(key(UP)));
        ChordRules.Verdict v = rules().check(mapUp, one(key(UP)), null);
        assertEquals(ChordRules.Verdict.Kind.MOD_KEY, v.kind);
        assertSame(capital, v.other);
    }

    @Test
    void aGameKeyWithItsOwnMeaningIsRefused() {
        game.screen("keys.screen.map", "map_cursor", "map_panel").mods(S, GameKeys.BARE, GameKeys.SHIFT);
        InputAction capital = add("map.capital", "map", key(C).ctrl());
        ChordRules.Verdict v = rules().check(capital, one(key(S).shift()), null);
        assertEquals(ChordRules.Verdict.Kind.GAME_KEY, v.kind);
        assertEquals("keys.screen.map", v.screenKey);
    }

    @Test
    void aModifierTheGameIgnoresLosesNothing() {
        game.screen("keys.screen.map", "map_cursor").bare(C);
        InputAction capital = add("map.capital", "map", key(K).alt());
        assertTrue(rules().check(capital, one(key(C).ctrl()), null).ok());
        assertEquals(ChordRules.Verdict.Kind.GAME_KEY, rules().check(capital, one(key(C)), null).kind);
    }

    @Test
    void gameKeysCountOnlyWhereTheKeyIsLive() {
        game.screen("keys.screen.history", "history").bare(S);
        InputAction capital = add("map.capital", "map", key(C).ctrl());
        assertTrue(rules().check(capital, one(key(S)), null).ok());
        InputAction glance = add("glance.x", "ingame", key(K).ctrl());
        assertEquals(ChordRules.Verdict.Kind.GAME_KEY, rules().check(glance, one(key(S)), null).kind);
    }

    @Test
    void anApprovedDefaultOverGameKeyStaysAllowed() {
        game.screen("keys.screen.map", "map_cursor").any(UP);
        InputAction mapUp = add("map.up", "map", key(UP));
        assertTrue(rules().check(mapUp, one(key(UP)), null).ok());
        mapUp.rebind(one(key(K)));
        // Still its default, so going back is allowed though the game binds it.
        assertTrue(rules().check(mapUp, one(key(UP)), null).ok());
    }

    @Test
    void digitsFamiliesClashWithEachDigit() {
        InputAction jump = add("map.bookmark.jump", "map", KeyChord.digits().ctrl());
        InputAction capital = add("map.capital", "map", key(C).ctrl());
        ChordRules.Verdict v = rules().check(capital, one(key(D2).ctrl()), null);
        assertEquals(ChordRules.Verdict.Kind.MOD_KEY, v.kind);
        assertSame(jump, v.other);
        game.screen("keys.screen.map", "map_cursor").mods(D1 + 6, GameKeys.SHIFT);
        InputAction set = add("map.bookmark.set", "map", KeyChord.digits().alt());
        assertEquals(ChordRules.Verdict.Kind.GAME_KEY,
                rules().check(set, one(KeyChord.digits().shift()), null).kind);
        assertTrue(rules().check(set, one(KeyChord.digits().ctrl().alt()), null).ok());
    }

    @Test
    void aKeysOwnFamilyIsNotAClash() {
        InputAction left = add("click.left", "screen", key(K));
        final InputAction modified = add("click.left.modified", "screen", key(Q).ctrl());
        assertTrue(rules().check(left, Arrays.asList(key(Q), key(Q).ctrl()), a -> a == modified).ok());
        assertFalse(rules().check(left, Arrays.asList(key(Q), key(Q).ctrl()), null).ok());
    }

    @Test
    void undeclaredContextsAreAnError() {
        InputAction stray = add("stray", "nowhere", key(K));
        assertThrows(IllegalArgumentException.class, () -> rules().check(stray, one(key(Q)), null));
    }

    @Test
    void rebindingChangesWhatAPressMatches() {
        InputAction capital = add("map.capital", "map", key(C).ctrl());
        capital.rebind(one(key(Q).alt()));
        assertSame(capital, keys.match(Q, -1, false, false, true));
        assertEquals(null, keys.match(C, -1, false, true, false));
        assertFalse(capital.hasDefaultChords());
        capital.resetChords();
        assertSame(capital, keys.match(C, -1, false, true, false));
        assertTrue(capital.hasDefaultChords());
    }

    @Test
    void chordsReadBackAsWritten() {
        ChordText.Names names = new ChordText.Names() {
            @Override
            public String token(int keycode) {
                return keycode == K ? "k" : keycode == UP ? "up" : null;
            }

            @Override
            public int code(String token) {
                return token.equals("k") ? K : token.equals("up") ? UP : -1;
            }

            @Override
            public String nameKey(int keycode) {
                return "key." + token(keycode);
            }
        };
        List<KeyChord> chords = Arrays.asList(key(K).ctrl().shift(), KeyChord.digits().alt(), key(UP));
        String text = ChordText.write(chords, names);
        assertEquals("ctrl+shift+k alt+digits up", text);
        assertEquals(chords, ChordText.read(text, names));
        assertEquals("key.k", ChordText.read("CTRL+K", names).get(0).nameKey());
        assertThrows(IllegalArgumentException.class, () -> ChordText.read("ctrl+nope", names));
        assertThrows(IllegalArgumentException.class, () -> ChordText.read("meta+k", names));
        assertThrows(IllegalArgumentException.class, () -> ChordText.read("  ", names));
    }
}
