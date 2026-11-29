package rotpa.module.keys;

import java.awt.event.InputEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import rotpa.contracts.ModLog;
import rotpa.core.input.ChordRules;
import rotpa.core.input.ChordText;
import rotpa.core.input.InputAction;
import rotpa.core.input.InputRegistry;
import rotpa.core.input.KeyChord;
import rotpa.core.input.KeyContexts;
import rotpa.core.loc.Loc;
import rotpa.core.settings.Settings;

/**
 * The player's key bindings: overrides of the key table's chords, saved in
 * settings.json as "keys.&lt;action id&gt;" = "ctrl+shift+k", applied live (the
 * key help reads the table, so it says the new chord at once), and checked
 * by {@link ChordRules} before they are taken. A saved binding that no
 * longer passes (a hand-edited file, a key that moved in an update) is
 * logged and left at the default.
 *
 * <p>The click keys (Enter, Delete, Backslash) forward the modifiers held
 * with them, so each is a family: the bare key and its seven modified
 * chords ("click.left.modified") move together, and take a key without
 * modifiers.</p>
 */
public final class KeyBindings {
    public static final String PREFIX = "keys.";

    private static KeyBindings current;

    private final InputRegistry keys;
    private final Settings settings;
    private final KeyContexts contexts = KeyTables.contexts();
    private final ChordRules rules;

    private KeyBindings(InputRegistry keys, Settings settings) {
        this.keys = keys;
        this.settings = settings;
        this.rules = new ChordRules(keys, contexts, KeyTables::contextOf, KeyTables.game(), KeyNames::digit,
                KeyNames.DIGIT_CODES);
    }

    public static KeyBindings get() {
        return current;
    }

    /** This generation's bindings: the saved overrides applied to the freshly built key table. */
    public static KeyBindings install(InputRegistry keys, Settings settings) {
        KeyBindings b = new KeyBindings(keys, settings);
        current = b;
        b.applySaved();
        rotpa.module.game.Hints.rebound = b::hintName;
        return b;
    }

    // The usage hints' chord names over the click and arrow keys:
    // each hint key's chords, as (action, Shift, Ctrl), and how they join.
    private static final Object[][] HINTS = {
            {"hint.enter", "or", "click.left", false, false},
            {"hint.ctrl_enter", "or", "click.left", false, true},
            {"hint.shift_enter", "or", "click.left", true, false},
            {"hint.ctrl_shift_enter", "or", "click.left", true, true},
            {"hint.backslash", "or", "click.right", false, false},
            {"hint.shift_backslash", "or", "click.right", true, false},
            {"hint.delete", "or", "click.middle", false, false},
            {"hint.ctrl_delete", "or", "click.middle", false, true},
            {"hint.enter_backslash", "or", "click.left", false, false, "click.right", false, false},
            {"hint.ctrl_click", "or", "click.left", false, true, "click.right", false, true},
            {"hint.ctrl_shift_click", "or", "click.left", true, true, "click.right", true, true},
            {"hint.arrows", "and", "nav.LEFT", false, false, "nav.RIGHT", false, false},
            {"hint.shift_arrows", "or", "adjust.large.down", false, false, "adjust.large.up", false, false},
    };

    /** A hint chord's name with the player's keys, or null while every key it names is the default. */
    String hintName(String hintKey) {
        for (Object[] h : HINTS) {
            if (!h[0].equals(hintKey)) {
                continue;
            }
            boolean rebound = false;
            List<String> names = new ArrayList<String>();
            for (int i = 2; i < h.length; i += 3) {
                InputAction a = keys.find((String) h[i]);
                if (a == null || a.chords().isEmpty()) {
                    return null;
                }
                rebound |= !a.hasDefaultChords();
                KeyChord c = a.chords().get(0);
                boolean shift = (Boolean) h[i + 1] || c.shift;
                boolean ctrl = (Boolean) h[i + 2] || c.ctrl;
                names.add(c.withModifiers(shift, ctrl, c.alt).display(9));
            }
            if (!rebound) {
                return null;
            }
            return names.size() == 1 ? names.get(0)
                    : Loc.get("ui", "hint.join_" + h[1], "a", names.get(0), "b", names.get(1));
        }
        return null;
    }

    private void applySaved() {
        for (Map.Entry<String, String> e : settings.extras(PREFIX).entrySet()) {
            String id = e.getKey().substring(PREFIX.length());
            InputAction a = keys.find(id);
            if (a == null || !rebindable(a)) {
                ModLog.error("settings: " + e.getKey() + " names no rebindable key; kept in the file, ignored", null);
                continue;
            }
            List<KeyChord> chords;
            try {
                chords = ChordText.read(e.getValue(), KeyNames.INSTANCE);
            } catch (IllegalArgumentException ex) {
                ModLog.error("settings: " + e.getKey() + " = \"" + e.getValue() + "\" ignored: " + ex.getMessage(),
                        null);
                continue;
            }
            List<KeyChord> full = expand(a, chords.get(0));
            ChordRules.Verdict v = full == null ? null : rules.check(a, full, family(a));
            if (v == null || !v.ok()) {
                ModLog.error("settings: " + e.getKey() + " = \"" + e.getValue() + "\" ignored: "
                        + (v == null ? "a click key takes a key without modifiers" : v), null);
                continue;
            }
            bind(a, full);
        }
    }

    /** Whether the settings page offers a key for rebinding. */
    public static boolean rebindable(InputAction a) {
        return !a.isFixed() && !a.id.endsWith(".modified") && !a.id.equals("nav.CANCEL");
    }

    /** The rebindable keys of a context, in table order. */
    public List<InputAction> inContext(String context) {
        List<InputAction> out = new ArrayList<InputAction>();
        for (InputAction a : keys.actions()) {
            if (rebindable(a) && KeyTables.contextOf(a).equals(context)) {
                out.add(a);
            }
        }
        return out;
    }

    public InputAction find(String id) {
        return keys.find(id);
    }

    /**
     * The verdict on giving a the captured chord, as one line to speak, or
     * null when it is taken (and saved).
     */
    public String offer(InputAction a, KeyChord captured) {
        List<KeyChord> full = expand(a, captured);
        if (full == null) {
            return Loc.get("ui", "keys.capture.click_bare");
        }
        ChordRules.Verdict v = rules.check(a, full, family(a));
        if (!v.ok()) {
            return refusal(v);
        }
        bind(a, full);
        if (a.hasDefaultChords()) {
            settings.putExtra(PREFIX + a.id, null);
        } else {
            settings.putExtra(PREFIX + a.id, ChordText.write(a.chords(), KeyNames.INSTANCE));
        }
        ModLog.info("key " + a.id + " bound to " + a.chords());
        return null;
    }

    private String refusal(ChordRules.Verdict v) {
        String chord = v.chord.display(9);
        if (v.kind == ChordRules.Verdict.Kind.MOD_KEY) {
            return Loc.get("ui", "keys.capture.taken", "chord", chord, "other", Loc.get("ui", v.other.labelKey),
                    "context", Loc.get("ui", "keys.context." + KeyTables.contextOf(v.other)));
        }
        return Loc.get("ui", "keys.capture.game", "chord", chord, "screen", Loc.get("ui", v.screenKey));
    }

    /** Back to the table's chords. */
    public void reset(InputAction a) {
        a.resetChords();
        InputAction f = follower(a);
        if (f != null) {
            f.resetChords();
        }
        settings.putExtra(PREFIX + a.id, null);
    }

    /** Every key back to the table's chords. */
    public void resetAll() {
        for (InputAction a : keys.actions()) {
            if (rebindable(a) && !a.hasDefaultChords()) {
                reset(a);
            }
        }
        for (String path : new ArrayList<String>(settings.extras(PREFIX).keySet())) {
            settings.putExtra(path, null); // overrides that applied to nothing
        }
    }

    /** Whether any key is rebound. */
    public boolean anyRebound() {
        for (InputAction a : keys.actions()) {
            if (rebindable(a) && !a.hasDefaultChords()) {
                return true;
            }
        }
        return false;
    }

    // ---- the click families ----

    private InputAction follower(InputAction a) {
        return a.id.startsWith("click.") ? keys.find(a.id + ".modified") : null;
    }

    private Predicate<InputAction> family(InputAction a) {
        final InputAction f = follower(a);
        return f == null ? null : x -> x == f;
    }

    private static final int[] MODIFIER_SETS = {
            InputEvent.SHIFT_DOWN_MASK, InputEvent.CTRL_DOWN_MASK, InputEvent.ALT_DOWN_MASK,
            InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK,
            InputEvent.SHIFT_DOWN_MASK | InputEvent.ALT_DOWN_MASK,
            InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK,
            InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK,
    };

    // The chords to check for a: the chord itself, and for a click key every
    // modified chord its family answers too. Null: a click key given modifiers.
    private List<KeyChord> expand(InputAction a, KeyChord chord) {
        if (follower(a) == null) {
            return Collections.singletonList(chord);
        }
        if (chord.hasModifiers()) {
            return null;
        }
        List<KeyChord> all = new ArrayList<KeyChord>();
        all.add(chord);
        all.addAll(modified(chord));
        return all;
    }

    private static List<KeyChord> modified(KeyChord bare) {
        List<KeyChord> out = new ArrayList<KeyChord>();
        for (int m : MODIFIER_SETS) {
            out.add(bare.withModifiers((m & InputEvent.SHIFT_DOWN_MASK) != 0, (m & InputEvent.CTRL_DOWN_MASK) != 0,
                    (m & InputEvent.ALT_DOWN_MASK) != 0));
        }
        return out;
    }

    private void bind(InputAction a, List<KeyChord> full) {
        KeyChord bare = full.get(0);
        if (matchesDefault(a, bare)) {
            a.resetChords();
        } else {
            a.rebind(Collections.singletonList(bare));
        }
        InputAction f = follower(a);
        if (f != null) {
            if (a.hasDefaultChords()) {
                f.resetChords();
            } else {
                f.rebind(modified(bare));
            }
        }
    }

    // A chord equal to the action's first default: binding it is resetting.
    private static boolean matchesDefault(InputAction a, KeyChord c) {
        List<KeyChord> d = a.defaultChords();
        return !d.isEmpty() && d.get(0).sameChord(c);
    }
}
