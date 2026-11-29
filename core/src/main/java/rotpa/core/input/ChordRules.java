package rotpa.core.input;

import java.util.List;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Predicate;

/**
 * Whether a mod key may take a chord the player chose (docs/keymap.md
 * "Rules": a rebinding rejects conflicts with other mod keys and with the
 * game's hotkeys). A proposed chord is refused when:
 * <ul>
 * <li>another mod key already answers it in a situation both keys are live
 * in ({@link KeyContexts#overlap}). The one exception is a clash the default
 * table itself makes on purpose (the map cursor's arrows over the list
 * arrows): both keys on their own default chord.</li>
 * <li>it is not one of the key's own default chords (those the owner
 * approved, overrides included) and the game gives it a meaning of its own
 * on a screen where the key is live ({@link GameKeys}). A chord the game only
 * reads as its bare key (Ctrl+C acting as C) loses nothing and is allowed.</li>
 * </ul>
 * Digits families ("Shift+1 to 9") clash with each digit key at the same
 * modifiers.
 */
public final class ChordRules {
    /** Why a chord was refused, or that it was accepted. */
    public static final class Verdict {
        public enum Kind { OK, MOD_KEY, GAME_KEY }

        public final Kind kind;
        /** The refused chord. */
        public final KeyChord chord;
        /** For MOD_KEY: the mod key that has it. */
        public final InputAction other;
        /** For GAME_KEY: the game screen's name key. */
        public final String screenKey;

        private Verdict(Kind kind, KeyChord chord, InputAction other, String screenKey) {
            this.kind = kind;
            this.chord = chord;
            this.other = other;
            this.screenKey = screenKey;
        }

        public boolean ok() {
            return kind == Kind.OK;
        }

        static final Verdict OK = new Verdict(Kind.OK, null, null, null);

        @Override
        public String toString() {
            return kind == Kind.OK ? "ok" : kind + " " + chord + (other != null ? " (" + other.id + ")" : "")
                    + (screenKey != null ? " (" + screenKey + ")" : "");
        }
    }

    private final InputRegistry keys;
    private final KeyContexts contexts;
    private final Function<InputAction, String> contextOf;
    private final GameKeys game;
    private final IntPredicate digitKey;
    private final int[] digitCodes;

    /**
     * contextOf: each key's context in contexts; digitKey / digitCodes: which
     * keycodes the digits family stands for.
     */
    public ChordRules(InputRegistry keys, KeyContexts contexts, Function<InputAction, String> contextOf,
            GameKeys game, IntPredicate digitKey, int[] digitCodes) {
        this.keys = keys;
        this.contexts = contexts;
        this.contextOf = contextOf;
        this.game = game;
        this.digitKey = digitKey;
        this.digitCodes = digitCodes.clone();
    }

    /**
     * The verdict on giving action these chords. family: keys that move with
     * action (a click key's modified variants), never counted against it.
     */
    public Verdict check(InputAction action, List<KeyChord> proposed, Predicate<InputAction> family) {
        String mine = contextOf.apply(action);
        List<KeyChord> myDefaults = action.defaultChords();
        for (KeyChord chord : proposed) {
            boolean myDefault = contains(myDefaults, chord);
            for (InputAction other : keys.actions()) {
                if (other == action || (family != null && family.test(other))) {
                    continue;
                }
                if (!contexts.overlap(mine, contextOf.apply(other))) {
                    continue;
                }
                for (KeyChord theirs : other.allChords()) {
                    if (!chord.overlaps(theirs, digitKey)) {
                        continue;
                    }
                    boolean designed = myDefault && other.hasDefaultChords() && contains(other.defaultChords(), theirs);
                    if (!designed) {
                        return new Verdict(Verdict.Kind.MOD_KEY, chord, other, null);
                    }
                }
            }
            if (myDefault) {
                continue; // approved with the key table
            }
            for (String situation : contexts.situations(mine)) {
                GameKeys.Binding b = gameBinding(situation, chord);
                if (b != null) {
                    return new Verdict(Verdict.Kind.GAME_KEY, chord, null, b.screenKey);
                }
            }
        }
        return Verdict.OK;
    }

    private GameKeys.Binding gameBinding(String situation, KeyChord chord) {
        if (!chord.isDigits()) {
            return game.find(situation, chord.keycode, chord.shift, chord.ctrl, chord.alt);
        }
        for (int code : digitCodes) {
            GameKeys.Binding b = game.find(situation, code, chord.shift, chord.ctrl, chord.alt);
            if (b != null) {
                return b;
            }
        }
        return null;
    }

    private static boolean contains(List<KeyChord> list, KeyChord c) {
        for (KeyChord k : list) {
            if (k.sameChord(c)) {
                return true;
            }
        }
        return false;
    }
}
